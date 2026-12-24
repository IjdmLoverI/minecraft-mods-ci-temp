package io.github.ijdmloveri.furnaceminecartfix.test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RailBlock;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.phys.Vec3;

/**
 * A rail line written as words: S12 = 12 straight, L / R = one curve, U5 / D5 = 5 slopes up / down, O = closed loop.
 * Positions along it are measured in blocks of horizontal rail length (a curve is 0.707 long).
 */
final class Track {
    record Cell(BlockPos pos, RailShape shape, Direction in, Direction out, char kind, double start, double length, int feature) {}

    final List<Cell> cells = new ArrayList<>();
    final Map<BlockPos, Integer> index = new HashMap<>();
    final boolean loop;
    final double length;
    final List<BlockPos> wall = new ArrayList<>();

    Track(String spec, Direction dir, BlockPos origin) {
        BlockPos pos = origin;
        double s = 0;
        boolean closed = false;
        int feature = 0;
        for (String word : spec.split(" ")) {
            char kind = word.charAt(0);
            int count = word.length() > 1 ? Integer.parseInt(word.substring(1)) : 1;
            if (kind == 'O') {
                closed = true;
                continue;
            }
            feature++;
            for (int i = 0; i < count; i++) {
                Direction in = dir;
                RailShape shape;
                switch (kind) {
                    case 'L' -> dir = dir.getCounterClockWise();
                    case 'R' -> dir = dir.getClockWise();
                    case 'D' -> pos = pos.below();
                    default -> { }
                }
                if (kind == 'L' || kind == 'R') {
                    shape = curve(in.getOpposite(), dir);
                } else if (kind == 'U') {
                    shape = ascending(dir);
                } else if (kind == 'D') {
                    shape = ascending(dir.getOpposite());
                } else {
                    shape = dir.getAxis() == Direction.Axis.X ? RailShape.EAST_WEST : RailShape.NORTH_SOUTH;
                }
                double length = in == dir ? 1.0 : Math.sqrt(0.5);
                if (index.put(pos, cells.size()) != null) {
                    throw new IllegalArgumentException("track crosses itself: " + spec);
                }
                cells.add(new Cell(pos, shape, in, dir, kind, s, length, feature));
                s += length;
                pos = pos.relative(dir);
                if (kind == 'U') {
                    pos = pos.above();
                }
            }
        }
        if (closed && !pos.equals(origin)) {
            throw new IllegalArgumentException("loop does not close: " + spec + " " + pos.subtract(origin));
        }
        loop = closed;
        length = s;
    }

    private static RailShape ascending(Direction dir) {
        return switch (dir) {
            case EAST -> RailShape.ASCENDING_EAST;
            case WEST -> RailShape.ASCENDING_WEST;
            case NORTH -> RailShape.ASCENDING_NORTH;
            default -> RailShape.ASCENDING_SOUTH;
        };
    }

    private static RailShape curve(Direction a, Direction b) {
        boolean north = a == Direction.NORTH || b == Direction.NORTH;
        boolean east = a == Direction.EAST || b == Direction.EAST;
        return north ? (east ? RailShape.NORTH_EAST : RailShape.NORTH_WEST) : (east ? RailShape.SOUTH_EAST : RailShape.SOUTH_WEST);
    }

    void build(ServerLevel level) {
        clear(level);
        place(level);
    }

    void clear(ServerLevel level) {
        for (Cell c : cells) {
            for (BlockPos p : BlockPos.betweenClosed(c.pos.offset(-2, -1, -2), c.pos.offset(2, 3, 2))) {
                if (!level.getBlockState(p).isAir()) {
                    // A mountain top of the test world is in the way.
                    level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                }
            }
        }
    }

    void place(ServerLevel level) {
        for (Cell c : cells) {
            level.setBlock(c.pos.below(), Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        // The shape is set directly, so the neighbours must not re-shape each other while the line is half built.
        int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SKIP_ON_PLACE;
        for (Cell c : cells) {
            level.setBlock(c.pos, Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, c.shape), flags);
        }
    }

    /** Checks that the rails are the ones that were asked for. */
    boolean intact(ServerLevel level) {
        return cells.stream().allMatch(c -> level.getBlockState(c.pos).is(Blocks.RAIL) && level.getBlockState(c.pos).getValue(RailBlock.SHAPE) == c.shape);
    }

    void deadEnd(ServerLevel level) {
        Cell c = cells.getFirst();
        wall.add(c.pos.relative(c.in.getOpposite()));
        wall.add(c.pos.relative(c.in.getCounterClockWise()));
        for (BlockPos p : wall) {
            level.setBlock(p, Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
    }

    void remove(ServerLevel level) {
        for (BlockPos p : wall) {
            level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
        for (Cell c : cells) {
            level.setBlock(c.pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
        for (Cell c : cells) {
            level.setBlock(c.pos.below(), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
    }

    Cell cell(double s) {
        for (Cell c : cells) {
            if (s < c.start + c.length) {
                return c;
            }
        }
        return cells.getLast();
    }

    /** Point on a flat part. */
    Vec3 at(double s) {
        Cell c = cell(s);
        return entry(c).add(Vec3.atLowerCornerOf(c.in.getUnitVec3i()).scale(s - c.start));
    }

    private static Vec3 entry(Cell c) {
        return Vec3.atBottomCenterOf(c.pos).subtract(Vec3.atLowerCornerOf(c.in.getUnitVec3i()).scale(0.5)).add(0, 0.0625, 0);
    }

    double position(Cell c, Vec3 p) {
        Vec3 from = entry(c);
        Vec3 to = Vec3.atBottomCenterOf(c.pos).add(Vec3.atLowerCornerOf(c.out.getUnitVec3i()).scale(0.5));
        double x = to.x - from.x;
        double z = to.z - from.z;
        return c.start + c.length * ((p.x - from.x) * x + (p.z - from.z) * z) / (x * x + z * z);
    }

    /** Unit vector of travel in this cell. */
    static Vec3 along(Cell c) {
        return Vec3.atLowerCornerOf(c.in.getUnitVec3i()).add(Vec3.atLowerCornerOf(c.out.getUnitVec3i())).normalize();
    }
}
