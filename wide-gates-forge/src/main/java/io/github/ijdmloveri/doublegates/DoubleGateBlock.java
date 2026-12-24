package io.github.ijdmloveri.doublegates;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.WoodType;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * One half of a double gate. The states are those of the original mod, so that its gates in an old world stay what they are.
 * The halves always have the same state except for {@link #PART}: whoever changes one half changes the other one too, because it copies its
 * partner in {@link #updateShape}, like the halves of a door.
 */
public class DoubleGateBlock extends FenceGateBlock {
    /** Seen in the direction of {@link #FACING}. Each half hangs on its post on that side, and its partner is on the other side. */
    public static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);
    /** Where the leaves point. This one counts. The game's own property "open" follows it, because the path finder of mobs asks for that. */
    public static final EnumProperty<OpenState> OPEN_STATE = EnumProperty.create("open_state", OpenState.class);

    public enum Part implements StringRepresentable {
        LEFT, RIGHT;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public enum OpenState implements StringRepresentable {
        CLOSED,
        /** In the direction of the facing. */
        OUTWARDS,
        /** Against the direction of the facing. */
        INWARDS;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** The outline of an open gate, by the direction in which the leaves point: the closed gate and all that is in front of it. */
    private static final Map<Direction, VoxelShape> SHAPES_OPEN = Shapes.rotateHorizontal(Block.boxZ(16.0, 0.0, 10.0));

    /** The gates that an explosion has opened or closed already. It hits both halves, but the gate moves once. */
    private static final Map<Explosion, Set<BlockPos>> MOVED = new WeakHashMap<>();

    private final Identifier id;
    private final WoodType type;

    public DoubleGateBlock(Identifier id, WoodType type, BlockBehaviour.Properties properties) {
        super(type, properties);
        this.id = id;
        this.type = type;
        registerDefaultState(defaultBlockState().setValue(PART, Part.LEFT).setValue(OPEN_STATE, OpenState.CLOSED));
    }

    /** The name of the block and of its item. */
    public Identifier id() {
        return id;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(PART, OPEN_STATE);
    }

    // ---- the two halves ----

    public static Direction toPartner(BlockState state) {
        Direction facing = state.getValue(FACING);
        return state.getValue(PART) == Part.LEFT ? facing.getClockWise() : facing.getCounterClockWise();
    }

    /** The state that belongs next to this one. */
    private static BlockState partnerOf(BlockState state) {
        return state.cycle(PART);
    }

    private boolean isPartner(BlockState other, Direction toOther) {
        return other.is(this) && toPartner(other) == toOther.getOpposite();
    }

    private boolean hasPartner(LevelReader level, BlockPos pos, BlockState state) {
        Direction side = toPartner(state);
        return isPartner(level.getBlockState(pos.relative(side)), side);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
            BlockPos neighbourPos, BlockState neighbour, RandomSource random) {
        Direction side = toPartner(state);
        if (direction == side) {
            if (!isPartner(neighbour, side)) {
                return Blocks.AIR.defaultBlockState();
            }
            state = partnerOf(neighbour);
        } else if (direction != side.getOpposite()) {
            return state;
        }
        return with(state, state.getValue(OPEN_STATE)).setValue(IN_WALL, isInWall(level, pos, side));
    }

    /** Whether there is a wall at one of the two ends of the whole gate. */
    private static boolean isInWall(LevelReader level, BlockPos pos, Direction side) {
        return level.getBlockState(pos.relative(side.getOpposite())).is(BlockTags.WALLS) || level.getBlockState(pos.relative(side, 2)).is(BlockTags.WALLS);
    }

    /** With the game's property too. The original forgot it when redstone or a wind charge opened the gate. */
    private static BlockState with(BlockState state, OpenState open) {
        return state.setValue(OPEN_STATE, open).setValue(OPEN, open != OpenState.CLOSED);
    }

    private static boolean isOpen(BlockState state) {
        return state.getValue(OPEN_STATE) != OpenState.CLOSED;
    }

    /** The original did not change the parts, so that a mirrored gate fell apart. */
    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return mirror == Mirror.NONE ? state : super.mirror(state, mirror).cycle(PART);
    }

    // ---- shapes, by OPEN_STATE and as high between walls as elsewhere ----

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        Direction facing = state.getValue(FACING);
        return switch (state.getValue(OPEN_STATE)) {
            case CLOSED -> super.getShape(state.setValue(IN_WALL, false), level, pos, context);
            case OUTWARDS -> SHAPES_OPEN.get(facing);
            case INWARDS -> SHAPES_OPEN.get(facing.getOpposite());
        };
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return super.getCollisionShape(state.setValue(OPEN, isOpen(state)), level, pos, context);
    }

    @Override
    protected VoxelShape getBlockSupportShape(BlockState state, BlockGetter level, BlockPos pos) {
        return super.getBlockSupportShape(state.setValue(OPEN, isOpen(state)), level, pos);
    }

    @Override
    protected VoxelShape getOcclusionShape(BlockState state) {
        return super.getOcclusionShape(state.setValue(IN_WALL, false));
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return super.isPathfindable(state.setValue(OPEN, isOpen(state)), type);
    }

    // ---- placing ----

    /** The clicked block becomes the left half and the right half goes to the player's right. Without room there, the gate is turned around. */
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        if (!mayBuild(context, pos)) {
            return null;
        }
        Direction looking = context.getHorizontalDirection();
        for (Direction facing : List.of(looking, looking.getOpposite())) {
            BlockPos other = pos.relative(facing.getClockWise());
            boolean powered = level.hasNeighborSignal(pos) || level.hasNeighborSignal(other);
            BlockState state = with(defaultBlockState(), powered ? OpenState.OUTWARDS : OpenState.CLOSED).setValue(FACING, facing)
                    .setValue(POWERED, powered).setValue(IN_WALL, isInWall(level, pos, facing.getClockWise()));
            if (hasRoom(context, other, partnerOf(state))) {
                return state;
            }
        }
        return null;
    }

    private static boolean hasRoom(BlockPlaceContext context, BlockPos pos, BlockState state) {
        Level level = context.getLevel();
        return mayBuild(context, pos) && level.getBlockState(pos).canBeReplaced(context)
                && level.isUnobstructed(state, pos, CollisionContext.placementContext(context.getPlayer()));
    }

    /** The game itself only asks this for the block that was clicked. */
    private static boolean mayBuild(BlockPlaceContext context, BlockPos pos) {
        Level level = context.getLevel();
        return level.isInWorldBounds(pos) && level.getWorldBorder().isWithinBounds(pos)
                && (context.getPlayer() == null || level.mayInteract(context.getPlayer(), pos));
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity by, ItemStack stack) {
        level.setBlockAndUpdate(pos.relative(toPartner(state)), partnerOf(state));
    }

    // ---- opening ----

    /** Away from the player. The gate itself does not turn around, as the gate of the game does. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        boolean open = !isOpen(state);
        boolean fromTheFront = state.getValue(FACING) == player.getDirection().getOpposite();
        level.setBlock(pos, with(state, !open ? OpenState.CLOSED : fromTheFront ? OpenState.INWARDS : OpenState.OUTWARDS), UPDATE_CLIENTS | UPDATE_IMMEDIATE);
        moved(player, level, pos, open);
        return InteractionResult.SUCCESS;
    }

    /** One sound and one event for the whole gate. */
    private void moved(@Nullable Player player, Level level, BlockPos pos, boolean open) {
        level.playSound(player, pos, open ? type.fenceGateOpen() : type.fenceGateClose(), SoundSource.BLOCKS, 1.0F, level.getRandom().nextFloat() * 0.1F + 0.9F);
        level.gameEvent(player, open ? GameEvent.BLOCK_OPEN : GameEvent.BLOCK_CLOSE, pos);
    }

    /** Power always opens outwards. A gate that a player has opened inwards then swings over. */
    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, @Nullable Orientation orientation, boolean movedByPiston) {
        if (level.isClientSide() || !hasPartner(level, pos, state)) {
            return;
        }
        boolean powered = level.hasNeighborSignal(pos) || level.hasNeighborSignal(pos.relative(toPartner(state)));
        if (state.getValue(POWERED) != powered) {
            level.setBlock(pos, with(state, powered ? OpenState.OUTWARDS : OpenState.CLOSED).setValue(POWERED, powered), UPDATE_CLIENTS);
            if (isOpen(state) != powered) {
                moved(null, level, pos, powered);
            }
        }
    }

    @Override
    protected void onExplosionHit(BlockState state, ServerLevel level, BlockPos pos, Explosion explosion, BiConsumer<ItemStack, BlockPos> onHit) {
        if (!explosion.canTriggerBlocks()) {
            super.onExplosionHit(state, level, pos, explosion, onHit);
            return;
        }
        Direction side = toPartner(state);
        BlockPos first = side.getAxisDirection() == Direction.AxisDirection.POSITIVE ? pos : pos.relative(side);
        if (!state.getValue(POWERED) && isFirstHit(explosion, first)) {
            boolean open = !isOpen(state);
            level.setBlockAndUpdate(pos, with(state, open ? OpenState.OUTWARDS : OpenState.CLOSED));
            moved(null, level, pos, open);
        }
    }

    private static boolean isFirstHit(Explosion explosion, BlockPos gate) {
        synchronized (MOVED) {
            return MOVED.computeIfAbsent(explosion, e -> new HashSet<>()).add(gate);
        }
    }

    // ---- breaking ----

    /**
     * The item falls out of the half that goes last. The first one drops nothing while its partner is still there, and the partner then breaks
     * in {@link #updateShape}. So it is one item for every way to remove a half, also for those that drop nothing themselves. The loot table is
     * the one of the original, which has the item in the left half.
     */
    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        Vec3 origin = params.getOptionalParameter(LootContextParams.ORIGIN);
        if (origin != null && hasPartner(params.getLevel(), BlockPos.containing(origin), state)) {
            return List.of();
        }
        return super.getDrops(state.setValue(PART, Part.LEFT), params);
    }

    /** A player takes both halves at once: the partner goes without an item, then the clicked half drops it, or not in creative mode. */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide() && hasPartner(level, pos, state)) {
            Direction side = toPartner(state);
            BlockPos other = pos.relative(side);
            BlockState air = Blocks.AIR.defaultBlockState();
            level.levelEvent(2001, other, getId(level.getBlockState(other)));
            // Without shape updates, or the clicked half would break here. All other neighbours are told below.
            level.setBlock(other, air, UPDATE_CLIENTS | UPDATE_KNOWN_SHAPE);
            for (Direction direction : Direction.values()) {
                if (direction != side.getOpposite()) {
                    level.neighborShapeChanged(direction.getOpposite(), other.relative(direction), other, air, UPDATE_ALL, UPDATE_LIMIT);
                }
            }
            level.updateNeighborsAt(other, this);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }
}
