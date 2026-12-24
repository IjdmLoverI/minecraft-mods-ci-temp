package io.github.ijdmloveri.furnaceminecartfix.test;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;
import net.minecraft.world.entity.vehicle.minecart.MinecartFurnace;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * Carts at a fixed place in the world. Their exact positions, speeds and rotations are written down every tick, so that two
 * versions of the game can be compared bit by bit.
 */
final class Scene {
    record Line(String track, Direction dir, int x, int y, int z) {}

    /** @param v start speed along the line; @param push pull of the furnace, 0 = no fuel; @param fuel ticks of fuel */
    record Cart(int line, double s, char type, double v, double push, int fuel) {}

    final String name;
    final List<Line> lines;
    final List<Cart> carts;
    final int ticks;
    final StringBuilder record = new StringBuilder();
    private final List<Track> tracks = new ArrayList<>();
    final List<AbstractMinecart> placed = new ArrayList<>();
    private int tick = -1;

    Scene(String name, int ticks, List<Line> lines, List<Cart> carts) {
        this.name = name;
        this.ticks = ticks;
        this.lines = lines;
        this.carts = carts;
    }

    static AbstractMinecart cart(ServerLevel level, char type, Vec3 p) {
        EntityType<? extends AbstractMinecart> t = switch (type) {
            case 'F' -> EntityTypes.FURNACE_MINECART;
            case 'c' -> EntityTypes.CHEST_MINECART;
            case 'h' -> EntityTypes.HOPPER_MINECART;
            case 't' -> EntityTypes.TNT_MINECART;
            case 'x' -> Foreign.cart;
            case 'y' -> Foreign.tagged;
            case 'X' -> Foreign.furnace;
            default -> EntityTypes.MINECART;
        };
        AbstractMinecart cart = AbstractMinecart.createMinecart(level, p.x, p.y, p.z, t, EntitySpawnReason.DISPENSER, ItemStack.EMPTY, null);
        level.addFreshEntity(cart);
        if (type == 'm') {
            Entity pig = EntityTypes.PIG.create(level, EntitySpawnReason.COMMAND);
            pig.snapTo(p.x, p.y, p.z, 0, 0);
            pig.setSilent(true);
            level.addFreshEntity(pig);
            pig.startRiding(cart);
        }
        return cart;
    }

    void build(ServerLevel level, BlockPos origin) {
        for (Line l : lines) {
            Track t = new Track(l.track, l.dir, origin.offset(l.x, l.y, l.z));
            tracks.add(t);
            t.cells.forEach(c -> level.setChunkForced(c.pos().getX() >> 4, c.pos().getZ() >> 4, true));
            t.clear(level);
        }
        tracks.forEach(t -> t.place(level));
    }

    boolean ready(ServerLevel level) {
        return tracks.stream().allMatch(t -> t.cells.stream().allMatch(c -> level.isPositionEntityTicking(c.pos())));
    }

    /** One server tick; true when finished. */
    boolean step(ServerLevel level) {
        if (tick < 0) {
            if (!ready(level)) {
                return false;
            }
            if (name.startsWith("foreign_rail")) {
                tracks.getFirst().cells.forEach(c -> level.setBlock(c.pos(), Foreign.railBlock().defaultBlockState().setValue(net.minecraft.world.level.block.RailBlock.SHAPE, c.shape()),
                        net.minecraft.world.level.block.Block.UPDATE_CLIENTS | net.minecraft.world.level.block.Block.UPDATE_KNOWN_SHAPE | net.minecraft.world.level.block.Block.UPDATE_SKIP_ON_PLACE));
            }
            for (Cart c : carts) {
                Track t = tracks.get(c.line);
                AbstractMinecart cart = cart(level, c.type, t.at(c.s));
                Vec3 along = Track.along(t.cell(c.s));
                if (!name.startsWith("fresh_")) {
                    // A cart that was just placed faces east, whatever the line.
                    cart.setYRot((float) (Math.atan2(along.z, along.x) * 180 / Math.PI));
                    cart.yRotO = cart.getYRot();
                }
                cart.setDeltaMovement(along.scale(c.v));
                if (c.push != 0) {
                    ((MinecartFurnace) cart).push = along.scale(c.push);
                    ((io.github.ijdmloveri.furnaceminecartfix.test.mixin.FuelAccessor) cart).setFuelTicks(c.fuel);
                }
                placed.add(cart);
            }
        }
        tick++;
        for (AbstractMinecart c : placed) {
            Vec3 v = c.getDeltaMovement();
            record.append(c.isRemoved() ? "gone" : Double.toHexString(c.getX()) + " " + Double.toHexString(c.getY()) + " " + Double.toHexString(c.getZ())
                    + " " + Double.toHexString(v.x) + " " + Double.toHexString(v.y) + " " + Double.toHexString(v.z) + " " + c.getYRot() + (c.isFlipped() ? "f" : "")).append('\t');
        }
        record.append('\n');
        if (tick < ticks) {
            return false;
        }
        for (AbstractMinecart c : placed) {
            c.getPassengers().forEach(Entity::discard);
            c.discard();
        }
        tracks.forEach(t -> t.remove(level));
        return true;
    }
}
