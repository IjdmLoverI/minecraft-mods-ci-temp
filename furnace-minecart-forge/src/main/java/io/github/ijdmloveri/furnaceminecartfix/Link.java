package io.github.ijdmloveri.furnaceminecartfix;

import com.mojang.datafixers.util.Pair;
import java.lang.ref.WeakReference;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;
import net.minecraft.world.entity.vehicle.minecart.MinecartFurnace;
import net.minecraft.world.entity.vehicle.minecart.OldMinecartBehavior;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A cart that is pulled by the cart in front of it.
 *
 * <p>Vanilla pulls by copying the speed of the furnace cart to every cart it touches, up to 3 blocks per tick and in the direction
 * of the furnace cart, not of the rail. In a curve this throws carts backwards or off the rails, on a slope they stop touching or
 * drive through the furnace cart. A linked cart instead moves along its own rail, just far enough to stay behind its leader.
 */
public final class Link {
    /** Carts that can be pulled. Carts of other mods are left alone unless a data pack adds them. */
    private static final TagKey<EntityType<?>> PULLED = TagKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(FurnaceMinecartFix.ID, "pulled"));
    /** Distance between two carts of a train; they are 0.98 wide. */
    private static final double GAP = 1.0;
    /**
     * Carts nearer than this, sideways plus height, are driving through each other, which vanilla allows in curves. Neither is behind the
     * other. On a slope carts only touch when they are nearer sideways, that is why the height counts.
     */
    private static final double APART = 0.7;
    /** A leader further away than this, measured straight, has lost its cart. */
    private static final double LIMIT = 2.5;
    /** Vanilla only lets a cart push another one if it faces it at least this much. */
    public static final double FACING = 0.8;
    /** The weakest pull. */
    private static final double MIN_PULL = 0.4;

    /** The only part that is saved. */
    UUID leaderId;
    /** Weak, so that a cart in a frozen chunk does not keep a removed one in memory. */
    private WeakReference<AbstractMinecart> leader = new WeakReference<>(null);
    /** The furnace cart at the front of the train. Null while a part of the train is not loaded: then this is an ordinary cart. */
    private @Nullable UUID front;
    /** Travel direction along the rail; a waiting cart has no speed to read it from. */
    private @Nullable Vec3 heading;
    private Vec3 leaderCourse = Vec3.ZERO;
    /**
     * An outside push has to beat this to tear the cart off. Measured in vanilla: about twice the speed handed over, half per cart. Not
     * less than a step, or the animal in the next cart would push the last cart of a long train away.
     */
    private double pull;
    /** The speed after the last move. A difference to it is a push from outside. */
    private Vec3 ownSpeed = Vec3.ZERO;
    /**
     * Way along the rail to the leader. It is counted, not measured: in a tight turn the leader comes back on the line next to the
     * cart, where the straight distance says nothing.
     */
    private double gap;
    private @Nullable Vec3 leaderAt;
    /** Where the cart was before the move that is going on. */
    private @Nullable Vec3 from;

    Link(UUID leaderId) {
        this.leaderId = leaderId;
    }

    /**
     * The only place that sets a leader. Whoever is already behind the cart cannot become its leader, so links never form a ring,
     * not even with edited save files.
     */
    private boolean follow(AbstractMinecart cart, AbstractMinecart leader) {
        for (AbstractMinecart next = leader; next != null; next = get(next) instanceof Link link ? link.leader.get() : null) {
            if (next == cart) {
                return false;
            }
        }
        this.leaderId = leader.getUUID();
        this.leader = new WeakReference<>(leader);
        this.leaderAt = null;
        this.gap = 0;
        return true;
    }

    private static @Nullable Link get(AbstractMinecart cart) {
        return SavedLink.get(cart);
    }

    private static @Nullable Link end(AbstractMinecart cart) {
        SavedLink.set(cart, null);
        return null;
    }

    /** The working link of a cart, or null if it has to behave as in vanilla. Ends links that are over. */
    private static @Nullable Link check(AbstractMinecart cart) {
        Link link = get(cart);
        if (link == null) {
            return null;
        }
        link.front = null;
        if (!Hooks.complete()) {
            return null;
        }
        if (!canBePulled(cart) || !onRail(cart)) {
            return end(cart);
        }
        AbstractMinecart leader = link.leader.get();
        if (leader == null || leader.isRemoved() && leader.getRemovalReason().shouldSave()) {
            link.heading = null;
            if (!(cart.level().getEntity(link.leaderId) instanceof AbstractMinecart found)) {
                return null;
            }
            leader = found;
            if (isTaken(leader, cart) || !link.follow(cart, leader)) {
                return end(cart);
            }
        } else if (leader.isRemoved()) {
            // Broken. As in vanilla the next cart closes up to the one that was in front of it.
            leader = get(leader) instanceof Link broken ? broken.leader.get() : null;
            if (leader == null || !link.follow(cart, leader)) {
                return end(cart);
            }
        }
        if (leader.level() != cart.level() || !onRail(leader) || distance(cart, leader) > LIMIT) {
            return end(cart);
        }
        if (isFurnaceCart(leader)) {
            // Out of fuel it still has speed stored for a second. Vanilla takes over when it is down to the real one, else it would
            // throw the carts around in a curve.
            if (!hasDrive(leader) && horizontalSpeed(leader) < 0.2) {
                return end(cart);
            }
            link.front = leader.getUUID();
        } else if (get(leader) instanceof Link next) {
            link.front = next.front;
        } else {
            return end(cart);
        }
        if (link.front == null) {
            link.heading = null;
            return null;
        }
        return link;
    }

    /**
     * Two carts touch and vanilla is about to hand over speed between them.
     *
     * @return true if they belong to the same train, whose carts do not push each other
     */
    public static boolean onContact(AbstractMinecart a, AbstractMinecart b) {
        UUID front = front(a);
        return front != null && front.equals(front(b)) || join(a, b) || join(b, a);
    }

    /**
     * Two carts touch, and the first one does not face the other. A cart that was just placed faces east until it has moved, whatever
     * its rail. So on a north-south line vanilla never pulls it, on an east-west line it does. Here its rail says where it faces.
     *
     * @return true if one of them follows the other from now on
     */
    public static boolean onContactBeforeFirstMove(AbstractMinecart cart, AbstractMinecart other) {
        Vec3 rail = straightRail(cart);
        Vec3 otherRail = straightRail(other);
        if (rail == null || otherRail == null || rail.dot(otherRail) == 0) {
            // In a curve a cart can face anywhere, and the curve of a switch can lead from a passing train to a cart parked on the branch.
            return false;
        }
        Vec3 toOther = other.position().subtract(cart.position()).horizontal().normalize();
        double yaw = Math.toRadians(cart.getYRot());
        boolean turnedAcross = Math.abs(new Vec3(Math.cos(yaw), 0, Math.sin(yaw)).dot(rail)) < 0.1;
        return turnedAcross && Math.abs(toOther.dot(rail)) >= FACING && (join(cart, other) || join(other, cart));
    }

    /** One of the two directions of the rail under a cart; null in a curve or off the vanilla rails. */
    private static @Nullable Vec3 straightRail(AbstractMinecart cart) {
        if (!onRail(cart)) {
            return null;
        }
        Pair<Vec3i, Vec3i> ends = ends(cart, cart.getCurrentBlockPosOrRailBelow());
        return areJoined(ends.getFirst(), ends.getSecond()) ? flat(ends.getFirst()) : null;
    }

    private static @Nullable UUID front(AbstractMinecart cart) {
        return isFurnaceCart(cart) ? cart.getUUID() : get(cart) instanceof Link link ? link.front : null;
    }

    private static boolean join(AbstractMinecart cart, AbstractMinecart leader) {
        UUID front = front(leader);
        if (front == null || front(cart) != null || !canBePulled(cart) || !onRail(cart) || !onRail(leader)
                || !(cart.level().getEntity(front) instanceof AbstractMinecart furnace) || !hasDrive(furnace) || !Hooks.complete()) {
            return false;
        }
        Vec3 way = wayTo(leader, cart);
        if (way == null || isTaken(leader, cart)) {
            return false;
        }
        Link link = new Link(leader.getUUID());
        if (!link.follow(cart, leader)) {
            return false;
        }
        link.front = front;
        link.heading = way;
        link.ownSpeed = cart.getDeltaMovement().horizontal();
        SavedLink.set(cart, link);
        return true;
    }

    /**
     * The direction in which the cart has to start to get to its leader, or null if it does not stand behind the leader on the same
     * track. Follows the rails back from the leader: a cart on a siding, on the line next to it or pushed in front of it can be just
     * as near. Three rails are enough for two carts that touch.
     */
    private static @Nullable Vec3 wayTo(AbstractMinecart leader, AbstractMinecart cart) {
        Vec3 course = course(leader);
        Vec3 between = leader.position().subtract(cart.position());
        if (course.lengthSqr() < 1.0E-6 || between.horizontalDistance() + Math.abs(between.y) < APART) {
            return null;
        }
        BlockPos goal = cart.getCurrentBlockPosOrRailBelow();
        BlockPos pos = leader.getCurrentBlockPosOrRailBelow();
        if (pos.equals(goal)) {
            return between.dot(course) > 0 ? course.normalize() : null;
        }
        Pair<Vec3i, Vec3i> ends = ends(leader, pos);
        Vec3i back = flat(ends.getFirst()).dot(course) < flat(ends.getSecond()).dot(course) ? ends.getFirst() : ends.getSecond();
        for (int i = 0; i < 3; i++) {
            Vec3i step = back;
            BlockPos beside = pos.offset(step.getX(), 0, step.getZ());
            back = null;
            // The next rail is one higher or lower at the end of a slope.
            for (BlockPos next : new BlockPos[] {beside, beside.above(), beside.below()}) {
                if (back == null && isVanillaRail(leader.level().getBlockState(next))) {
                    ends = ends(leader, next);
                    pos = next;
                    back = areJoined(ends.getFirst(), step) ? ends.getSecond() : areJoined(ends.getSecond(), step) ? ends.getFirst() : null;
                }
            }
            if (back == null) {
                return null;
            }
            if (pos.equals(goal)) {
                return flat(step).scale(-1);
            }
        }
        return null;
    }

    private static Pair<Vec3i, Vec3i> ends(AbstractMinecart cart, BlockPos pos) {
        BlockState rail = cart.level().getBlockState(pos);
        return AbstractMinecart.exits(((BaseRailBlock) rail.getBlock()).getRailDirection(rail, cart.level(), pos, cart));
    }

    private static boolean areJoined(Vec3i end, Vec3i step) {
        return end.getX() == -step.getX() && end.getZ() == -step.getZ();
    }

    private static Vec3 flat(Vec3i end) {
        return new Vec3(end.getX(), 0, end.getZ());
    }

    /** Does another cart already follow this leader? A train must not become a tree. */
    private static boolean isTaken(AbstractMinecart leader, AbstractMinecart cart) {
        for (Entity e : leader.level().getEntities(leader, leader.getBoundingBox().inflate(LIMIT), e -> e instanceof AbstractMinecart)) {
            if (e != cart && get((AbstractMinecart) e) instanceof Link link && link.leaderId.equals(leader.getUUID())) {
                return true;
            }
        }
        return false;
    }

    /** Before the cart moves: is it still pulled, and which way does its rail go? */
    public static @Nullable Link beforeMove(AbstractMinecart cart) {
        if (isFurnaceCart(cart)) {
            // Writes the line in the log even if the hook that starts links is the missing one.
            Hooks.complete();
            return null;
        }
        Link link = check(cart);
        AbstractMinecart leader = link == null ? null : link.leader.get();
        if (leader == null) {
            return null;
        }
        if (link.from != null) {
            // Another mod stopped the last move half way. This cart is not ours to move.
            cart.setDeltaMovement(link.ownSpeed);
            return end(cart);
        }
        Vec3 course = course(leader);
        if (course.dot(link.leaderCourse) < -0.5 * course.length() * link.leaderCourse.length()) {
            // The leader comes back towards the cart: refuelled from the front, or pushed back.
            return end(cart);
        }
        if (course.lengthSqr() > 1.0E-6) {
            link.leaderCourse = course;
        }
        Vec3 speed = cart.getDeltaMovement().horizontal();
        if (link.heading == null) {
            // Loaded again. A slow cart may only have been nudged, so its speed says nothing about the way of the train.
            link.heading = (speed.length() < 0.1 ? leader.position().subtract(cart.position()).horizontal() : speed).normalize();
            link.ownSpeed = speed;
        }
        link.pull = get(leader) instanceof Link next ? Math.max(next.pull / 2, MIN_PULL) : 2 * horizontalSpeed(leader);
        double left = link.pull + speed.subtract(link.ownSpeed).dot(link.heading);
        if (left < 0) {
            // Somebody pushed the cart back harder than the train pulls.
            cart.setDeltaMovement(link.heading.scale(left));
            return end(cart);
        }
        // Vanilla turns this along the rail. It is long enough to win against the slope.
        cart.setDeltaMovement(link.heading);
        link.from = cart.position();
        return link;
    }

    /** Replaces the way vanilla would move the cart in this tick; its direction is already the one of the rail. */
    public Vec3 step(AbstractMinecart cart, Vec3 vanilla) {
        AbstractMinecart leader = this.leader.get();
        if (leader == null) {
            return vanilla;
        }
        Vec3 way = cart.getDeltaMovement().horizontal().normalize();
        Vec3 toLeader = leader.position().subtract(cart.position()).horizontal();
        double leaderMoved = this.leaderAt == null ? 0 : leader.position().subtract(this.leaderAt).horizontalDistance();
        this.leaderAt = leader.position();
        this.gap += leaderMoved;
        // One behind the other on a straight the distance is exact, and it is never longer than the way along the rail.
        if (this.gap < toLeader.length() || isAlong(way, toLeader) && isAlong(way, course(leader))) {
            this.gap = toLeader.length();
        }
        // The same step as the leader and half of the error: with all of it one jerk would run through the whole train.
        double limit = cart.getBehavior().getMaxSpeed((ServerLevel) cart.level());
        return way.scale(Math.clamp(leaderMoved + (this.gap - leaderMoved - GAP) / 2, 0, limit));
    }

    private static boolean isAlong(Vec3 way, Vec3 v) {
        return way.dot(v) > 0.999 * v.length();
    }

    /** After the move: the speed is the one the cart really had, so a cart that is let go just rolls on. */
    public void afterMove(AbstractMinecart cart) {
        Vec3 speed = cart.getDeltaMovement().horizontal();
        if (speed.lengthSqr() > 1.0E-6) {
            this.heading = speed.normalize();
        }
        double moved = cart.position().subtract(this.from).horizontalDistance();
        this.gap -= moved;
        this.ownSpeed = this.heading.scale(moved);
        this.from = null;
        cart.setDeltaMovement(this.ownSpeed);
        AbstractMinecart leader = this.leader.get();
        if (leader != null && isFurnaceCart(leader)) {
            // Pulling costs the furnace cart the same as in vanilla: 5 percent for each of the two pushes per tick.
            leader.setDeltaMovement(leader.getDeltaMovement().multiply(0.95 * 0.95, 1.0, 0.95 * 0.95));
        }
    }

    /** Sideways or in height, whichever is more, so that slopes count like the straight. */
    private static double distance(AbstractMinecart cart, AbstractMinecart leader) {
        Vec3 d = leader.position().subtract(cart.position());
        return Math.max(d.horizontalDistance(), Math.abs(d.y));
    }

    private static Vec3 course(AbstractMinecart cart) {
        return get(cart) instanceof Link link && link.heading != null ? link.heading : cart.getDeltaMovement().horizontal();
    }

    private static double horizontalSpeed(AbstractMinecart cart) {
        return cart.getDeltaMovement().horizontalDistance();
    }

    private static boolean isFurnaceCart(AbstractMinecart cart) {
        return cart.getType() == EntityTypes.FURNACE_MINECART && cart instanceof MinecartFurnace && hasVanillaPhysics(cart);
    }

    private static boolean canBePulled(AbstractMinecart cart) {
        return cart.getType().builtInRegistryHolder().is(PULLED) && !cart.isFurnace() && hasVanillaPhysics(cart);
    }

    /** Neither the minecart experiment nor the physics of another mod. */
    private static boolean hasVanillaPhysics(AbstractMinecart cart) {
        return cart.getBehavior().getClass() == OldMinecartBehavior.class;
    }

    private static boolean hasDrive(AbstractMinecart cart) {
        return cart instanceof MinecartFurnace furnace && furnace.push.lengthSqr() > 1.0E-7;
    }

    /** With Forge a mod can take a cart off the rail it stands on. */
    private static boolean onRail(AbstractMinecart cart) {
        return cart.canUseRail() && isVanillaRail(cart.level().getBlockState(cart.getCurrentBlockPosOrRailBelow()));
    }

    /** Rails of other mods can have their own shapes and speeds, so only the four vanilla ones count. */
    private static boolean isVanillaRail(BlockState state) {
        Block block = state.getBlock();
        return block == Blocks.RAIL || block == Blocks.POWERED_RAIL || block == Blocks.DETECTOR_RAIL || block == Blocks.ACTIVATOR_RAIL;
    }
}
