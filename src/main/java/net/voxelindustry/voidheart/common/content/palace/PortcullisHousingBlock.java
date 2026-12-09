package net.voxelindustry.voidheart.common.content.palace;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.AABB;

import java.util.Locale;

/**
 * The gilded housing over a doorway of a trapped palace room, holding a portcullis wound up inside it. Sprung by its room's trap, it grinds for
 * {@link #WARNING_TICKS} with dust sifting from its slot, then lets the bars down a row at a time until they meet the floor or something solid, shoving
 * whoever stands in the doorway out to the side they stood more on. The gate stays down {@link #DOWN_TICKS}, then winds back up a row at a time.
 * <p>
 * Its {@code facing} is the way through the doorway, which the bars stand across. It can't be broken while its gate is moving or down.
 * <p>
 * A Seneschal sealing the room {@link #hold holds} its gate: once down it then only waits {@link #HOLD_TICKS} at a time, rising unless the hold was
 * renewed meanwhile, so the gate stays down while the Seneschal keeps it and rises soon after it stops, whether it died, gave up or was taken away.
 */
public class PortcullisHousingBlock extends Block
{
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<Phase> PHASE = EnumProperty.create("phase", Phase.class);
    public static final BooleanProperty HELD = BooleanProperty.create("held");

    public static final int WARNING_TICKS = 10;
    public static final int ROW_TICKS = 2;
    public static final int DOWN_TICKS = 400;
    /** How long a held gate waits down before it rises, unless its hold is renewed. */
    public static final int HOLD_TICKS = 40;
    /** The most rows a gate drops, a doorway's height with room for one the void stretched. */
    public static final int MOST_ROWS = 6;
    private static final int DUST_PER_TICK = 2;

    public enum Phase implements StringRepresentable
    {
        RAISED,
        WARNING,
        LOWERING,
        DOWN,
        RAISING;

        @Override
        public String getSerializedName()
        {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public PortcullisHousingBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PHASE, Phase.RAISED).setValue(HELD, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(FACING, PHASE, HELD);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context)
    {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection());
    }

    /**
     * Starts the gate under {@code pos} on its way down, if it is wound up.
     *
     * @return whether it was
     */
    public static boolean spring(ServerLevel level, BlockPos pos)
    {
        var state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof PortcullisHousingBlock housing) || state.getValue(PHASE) != Phase.RAISED)
            return false;
        level.setBlock(pos, state.setValue(PHASE, Phase.WARNING), Block.UPDATE_CLIENTS);
        level.scheduleTick(pos, housing, WARNING_TICKS);
        level.playSound(null, pos, PalaceSounds.PORTCULLIS_GRIND, SoundSource.BLOCKS, 0.7F, 0.9F + level.getRandom().nextFloat() * 0.2F);
        return true;
    }

    /**
     * Drops the gate under {@code pos} if it is wound up, and holds it down: it stays down while the hold is renewed within {@link #HOLD_TICKS}. A gate
     * on its way back up can't be held until it is up again.
     *
     * @return whether the gate is now held
     */
    public static boolean hold(ServerLevel level, BlockPos pos)
    {
        var state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof PortcullisHousingBlock))
            return false;
        var phase = state.getValue(PHASE);
        if (phase == Phase.RAISING)
            return false;
        if (phase == Phase.RAISED)
        {
            spring(level, pos);
            state = level.getBlockState(pos);
        }
        if (!state.getValue(HELD))
            level.setBlock(pos, state.setValue(HELD, true), Block.UPDATE_CLIENTS);
        return true;
    }

    /** Lets go of a held gate: it rises at its next wait's end, within {@link #HOLD_TICKS} once down. */
    public static void release(ServerLevel level, BlockPos pos)
    {
        var state = level.getBlockState(pos);
        if (state.getBlock() instanceof PortcullisHousingBlock && state.getValue(HELD))
            level.setBlock(pos, state.setValue(HELD, false), Block.UPDATE_CLIENTS);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random)
    {
        switch (state.getValue(PHASE))
        {
            case WARNING ->
            {
                level.setBlock(pos, state.setValue(PHASE, Phase.LOWERING), Block.UPDATE_CLIENTS);
                lower(level, pos, state);
            }
            case LOWERING -> lower(level, pos, state);
            case DOWN ->
            {
                if (state.getValue(HELD))
                {
                    // Held: wait again, and rise next time unless the hold is renewed meanwhile
                    level.setBlock(pos, state.setValue(HELD, false), Block.UPDATE_CLIENTS);
                    level.scheduleTick(pos, this, HOLD_TICKS);
                    return;
                }
                level.setBlock(pos, state.setValue(PHASE, Phase.RAISING), Block.UPDATE_CLIENTS);
                level.scheduleTick(pos, this, ROW_TICKS);
                level.playSound(null, pos, PalaceSounds.PORTCULLIS_RAISE, SoundSource.BLOCKS, 0.7F, 0.9F + random.nextFloat() * 0.2F);
            }
            case RAISING -> raise(level, pos, state);
            default ->
            {
            }
        }
    }

    /** Lets the next row of bars down, or settles the gate once nothing more can drop. */
    private void lower(ServerLevel level, BlockPos pos, BlockState state)
    {
        var cursor = pos.below().mutable();
        int rows = 0;
        while (rows < MOST_ROWS && level.getBlockState(cursor).getBlock() instanceof PortcullisBlock)
        {
            cursor.move(Direction.DOWN);
            rows++;
        }
        if (rows >= MOST_ROWS || !canDropInto(level.getBlockState(cursor)))
        {
            level.setBlock(pos, state.setValue(PHASE, Phase.DOWN), Block.UPDATE_CLIENTS);
            level.scheduleTick(pos, this, state.getValue(HELD) ? HOLD_TICKS : DOWN_TICKS);
            level.playSound(null, cursor, PalaceSounds.PORTCULLIS_SLAM, SoundSource.BLOCKS, 0.8F, 0.85F + level.getRandom().nextFloat() * 0.2F);
            return;
        }

        var row = cursor.immutable();
        var facing = state.getValue(FACING);
        shoveOut(level, row, facing);
        level.setBlock(row, PalaceContent.PORTCULLIS.defaultBlockState().setValue(PortcullisBlock.AXIS, facing.getAxis()), Block.UPDATE_ALL);
        level.scheduleTick(pos, this, ROW_TICKS);
    }

    /**
     * Air, anything a placed block would take the place of, such as light or grass, or a carpet, which the bars crush, so they always meet the floor.
     */
    public static boolean canDropInto(BlockState state)
    {
        return state.isAir() || state.canBeReplaced() || state.is(BlockTags.WOOL_CARPETS);
    }

    /** Takes the lowest row of bars back up, or rests the gate once none is left. */
    private void raise(ServerLevel level, BlockPos pos, BlockState state)
    {
        var cursor = pos.below().mutable();
        if (!(level.getBlockState(cursor).getBlock() instanceof PortcullisBlock))
        {
            level.setBlock(pos, state.setValue(PHASE, Phase.RAISED), Block.UPDATE_CLIENTS);
            return;
        }
        int rows = 1;
        while (rows < MOST_ROWS && level.getBlockState(cursor.below()).getBlock() instanceof PortcullisBlock)
        {
            cursor.move(Direction.DOWN);
            rows++;
        }
        level.setBlock(cursor, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        level.scheduleTick(pos, this, ROW_TICKS);
    }

    /**
     * Moves everything standing where a row of bars drops out to whichever side of the bars its middle is on, clear of them, or to the other side when
     * something solid stands on that one. With both sides blocked it is left where it stands: the bars close round it, which is better than being set
     * inside a block, and they rise again before long.
     */
    public static void shoveOut(ServerLevel level, BlockPos row, Direction facing)
    {
        var axis = facing.getAxis();
        double middle = (axis == Direction.Axis.X ? row.getX() : row.getZ()) + 0.5;
        for (var entity : level.getEntitiesOfClass(Entity.class, new AABB(row), entity -> !entity.isSpectator() && entity.isAlive()))
        {
            double at = axis == Direction.Axis.X ? entity.getX() : entity.getZ();
            double to = PortcullisShove.landing(at, middle, facing, entity.getBbWidth());
            if (!fits(level, entity, axis, to - at))
            {
                to = PortcullisShove.otherSide(to, middle);
                if (!fits(level, entity, axis, to - at))
                    continue;
            }
            if (axis == Direction.Axis.X)
                entity.teleportTo(to, entity.getY(), entity.getZ());
            else
                entity.teleportTo(entity.getX(), entity.getY(), to);
        }
    }

    /** Whether the entity, moved this far along the doorway's axis, would stand clear of every solid block. */
    private static boolean fits(ServerLevel level, Entity entity, Direction.Axis axis, double by)
    {
        var moved = axis == Direction.Axis.X ? entity.getBoundingBox().move(by, 0, 0) : entity.getBoundingBox().move(0, 0, by);
        return level.noCollision(entity, moved);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston)
    {
        // A gate set down moving, with nothing to move it on, would hang that way for good
        if (!oldState.is(this) && state.getValue(PHASE) != Phase.RAISED && !level.isClientSide())
            level.scheduleTick(pos, this, ROW_TICKS);
    }

    @Override
    protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos)
    {
        return state.getValue(PHASE) == Phase.RAISED ? super.getDestroyProgress(state, player, level, pos) : 0;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random)
    {
        if (state.getValue(PHASE) != Phase.WARNING)
            return;
        var dust = new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.SAND.defaultBlockState());
        for (int i = 0; i < DUST_PER_TICK; i++)
            level.addParticle(dust, pos.getX() + random.nextDouble(), pos.getY() - 0.05, pos.getZ() + random.nextDouble(), 0, 0, 0);
    }
}
