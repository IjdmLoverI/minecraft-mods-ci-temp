package io.github.ijdmloveri.furnaceminecartfix.test;

import io.github.ijdmloveri.furnaceminecartfix.test.mixin.FuelAccessor;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Consumer;
import net.fabricmc.fabric.impl.attachment.AttachmentRegistryImpl;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;
import net.minecraft.world.entity.vehicle.minecart.MinecartFurnace;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** One line, some carts and a script that does something to them. */
final class Stage {
    private static final Identifier LINK = Identifier.parse("furnaceminecartfix:follows");
    private static int places;
    /** How far beside the first line chunks are kept loaded, for lines next to it. */
    private final int north;
    private final int south;

    final ServerLevel level;
    final GameTestHelper test;
    /** The line in use; {@link #line} changes it. */
    Track track;
    private final List<Track> lines = new ArrayList<>();
    private final List<Track> lineOf = new ArrayList<>();
    final List<UUID> ids = new ArrayList<>();
    final List<AbstractMinecart> last = new ArrayList<>();
    private final List<Vec3> before = new ArrayList<>();
    int tick = -1;
    /** Largest way of any cart in one tick. */
    double fastest;
    final StringBuilder trace = new StringBuilder();
    private final List<String> wrong = new ArrayList<>();

    private Stage(GameTestHelper test, String track, int north, int south) {
        this.north = north;
        this.south = south;
        this.test = test;
        this.level = test.getLevel();
        int place = places++;
        this.track = new Track(track, Direction.EAST, new BlockPos(80000 + place % 12 * 160, 250, 60008 + place / 12 * 160));
    }

    static MinecartGameTests.Case story(String name, String track, int ticks, Consumer<Stage> start, Consumer<Stage> everyTick, Consumer<Stage> end) {
        return story(name, track, 0, 0, ticks, start, everyTick, end);
    }

    static MinecartGameTests.Case story(String name, String track, int north, int south, int ticks, Consumer<Stage> start, Consumer<Stage> everyTick, Consumer<Stage> end) {
        return new MinecartGameTests.Case(name, 200000, t -> {
            Stage stage = new Stage(t, track, north, south);
            stage.line(stage.track);
            stage.load(true);
            t.startSequence().thenWaitUntil(() -> {
                if (stage.tick < 0) {
                    if (!stage.ready()) {
                        Rig.breathe();
                        t.assertTrue(false, "still loading");
                    }
                    stage.tick = 0;
                    start.accept(stage);
                }
                stage.tick++;
                stage.watch();
                everyTick.accept(stage);
                t.assertTrue(stage.tick >= ticks, "still running");
            }).thenExecute(() -> {
                String[] lines = stage.trace.toString().split("\n");
                MinecartGameTests.LOG.info("STORY {} {} fastest {} | {}", name, stage.wrong.isEmpty() ? "" : stage.wrong, String.format(Locale.ROOT, "%.2f", stage.fastest), lines[lines.length - 1].replace("\t", " | "));
                end.accept(stage);
                stage.carts().forEach(c -> {
                    c.getPassengers().forEach(p -> p.discard());
                    c.discard();
                });
                MinecartGameTests.write("story-" + name + ".tsv", stage.trace);
                if (!stage.wrong.isEmpty()) {
                    t.fail(String.join("; ", stage.wrong));
                }
            }).thenSucceed();
        });
    }

    /** Builds another line and uses it from now on. The offset counts from the start of the line that was in use. */
    void line(String words, Direction dir, int x, int z) {
        line(new Track(words, dir, track.cells.getFirst().pos().offset(x, 0, z)));
    }

    private void line(Track t) {
        t.clear(level);
        lines.forEach(l -> l.place(level));
        t.place(level);
        // Bumpers, so that nobody falls off the ends.
        Track.Cell first = t.cells.getFirst();
        Track.Cell end = t.cells.getLast();
        level.setBlock(first.pos().relative(first.in().getOpposite()), Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(end.pos().relative(end.out()), Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
        lines.add(t);
        track = t;
    }

    void load(boolean on) {
        for (int side = -north; side <= south; side += 16) {
            for (Track.Cell c : lines.getFirst().cells) {
                level.setChunkForced(c.pos().getX() >> 4, (c.pos().getZ() + side) >> 4, on);
            }
        }
    }

    boolean ready() {
        for (int side = -north; side <= south; side += 16) {
            for (Track.Cell c : lines.getFirst().cells) {
                if (!level.isPositionEntityTicking(c.pos().south(side))) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Set while chunks unload: every look at a block would load its chunk again. */
    boolean blind;

    private void watch() {
        if (blind) {
            return;
        }
        trace.append(tick);
        for (int i = 0; i < ids.size(); i++) {
            AbstractMinecart c = cart(i);
            Vec3 old = before.get(i);
            before.set(i, c == null ? null : c.position());
            if (c == null) {
                trace.append("\t-");
                continue;
            }
            last.set(i, c);
            if (old != null) {
                fastest = Math.max(fastest, c.position().subtract(old).horizontalDistance());
            }
            trace.append(String.format(Locale.ROOT, "\t%.3f y=%.2f v=%.3f%s", s(i), c.getY() - track.cells.getFirst().pos().getY(), c.getDeltaMovement().horizontalDistance(), linked(i) ? " linked" : ""));
        }
        trace.append('\n');
    }

    int put(char type, double s, double v) {
        AbstractMinecart cart = Scene.cart(level, type, track.at(s));
        Vec3 along = Track.along(track.cell(s));
        cart.setYRot((float) (Math.atan2(along.z, along.x) * 180 / Math.PI));
        cart.yRotO = cart.getYRot();
        cart.setDeltaMovement(along.scale(v));
        ids.add(cart.getUUID());
        last.add(cart);
        lineOf.add(track);
        before.add(cart.position());
        return ids.size() - 1;
    }

    void fuel(int i, double push, int ticks) {
        MinecartFurnace f = (MinecartFurnace) cart(i);
        f.push = Track.along(cell(i)).scale(push);
        ((FuelAccessor) f).setFuelTicks(ticks);
    }

    /** A furnace cart at s with carts behind it, one per block. */
    void train(double s, String carts, double push) {
        int first = put('F', s, 0);
        fuel(first, push, 3600);
        for (int i = 0; i < carts.length(); i++) {
            put(carts.charAt(i), s - i - 1, 0);
        }
    }

    AbstractMinecart cart(int i) {
        return level.getEntity(ids.get(i)) instanceof AbstractMinecart c && !c.isRemoved() ? c : null;
    }

    List<AbstractMinecart> carts() {
        List<AbstractMinecart> all = new ArrayList<>();
        for (int i = 0; i < ids.size(); i++) {
            if (cart(i) != null) {
                all.add(cart(i));
            }
        }
        return all;
    }

    Track.Cell cell(int i) {
        Integer at = lineOf.get(i).index.get(cart(i).getCurrentBlockPosOrRailBelow());
        return at == null ? null : lineOf.get(i).cells.get(at);
    }

    /** Position along the line, NaN when the cart is somewhere else. */
    double s(int i) {
        Track.Cell c = cart(i) == null ? null : cell(i);
        return c == null ? Double.NaN : lineOf.get(i).position(c, cart(i).position());
    }

    double speed(int i) {
        return cart(i).getDeltaMovement().horizontalDistance();
    }

    /** Saves a cart, writes something else into its link and loads it again. */
    void forge(int i, net.minecraft.nbt.Tag leader) {
        var out = net.minecraft.world.level.storage.TagValueOutput.createWithContext(net.minecraft.util.ProblemReporter.DISCARDING, level.registryAccess());
        cart(i).saveWithoutId(out);
        var tag = out.buildResult();
        var link = new net.minecraft.nbt.CompoundTag();
        if (leader != null) {
            link.put("leader", leader);
        }
        var all = new net.minecraft.nbt.CompoundTag();
        all.put("furnaceminecartfix:follows", link);
        tag.put("fabric:attachments", all);
        cart(i).load(net.minecraft.world.level.storage.TagValueInput.create(net.minecraft.util.ProblemReporter.DISCARDING, level.registryAccess(), tag));
    }

    static boolean linked(AbstractMinecart cart) {
        return cart.hasAttached(AttachmentRegistryImpl.get(LINK));
    }

    /** Whom does a cart follow? As it would be saved. */
    String leader(int i) {
        var out = net.minecraft.world.level.storage.TagValueOutput.createWithContext(net.minecraft.util.ProblemReporter.DISCARDING, level.registryAccess());
        cart(i).saveWithoutId(out);
        return String.valueOf(out.buildResult().getCompoundOrEmpty("fabric:attachments").get("furnaceminecartfix:follows"));
    }

    boolean linked(int i) {
        return cart(i) != null && linked(cart(i));
    }

    void shove(int i, double v) {
        cart(i).push(Track.along(cell(i)).scale(v));
    }

    void block(int cell, BlockState state) {
        level.setBlock(track.cells.get(cell).pos(), state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SKIP_ON_PLACE);
    }

    void check(boolean ok, String what) {
        if (!ok) {
            wrong.add(what + " (tick " + tick + ")");
        }
    }

    /** Carts first to last are one train in this order, all pulled, none over twice the usual distance. */
    void whole(int first, int last, String when) {
        for (int i = first; i <= last; i++) {
            check(cart(i) != null && !Double.isNaN(s(i)), "cart " + i + " gone " + when);
            if (cart(i) != null && i > first) {
                double gap = s(i - 1) - s(i);
                check(linked(i), "cart " + i + " not pulled " + when);
                check(gap > 0.7 && gap < 2.0, String.format(Locale.ROOT, "gap %.2f before cart %d %s", gap, i, when));
            }
        }
    }

    /** Nobody is lost, doubled or faster than vanilla allows. */
    void sane(int carts) {
        check(carts().size() == carts, carts().size() + " carts instead of " + carts);
        int near = level.getEntitiesOfClass(AbstractMinecart.class, new net.minecraft.world.phys.AABB(lines.getFirst().cells.getFirst().pos()).inflate(75, 330, 75)).size();
        check(near == carts, near + " carts in the area instead of " + carts);
        check(fastest < 0.57, String.format(Locale.ROOT, "a cart moved %.2f in one tick", fastest));
    }
}
