package net.voxelindustry.voidheart.common.content.underway;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.world.underway.UnderwayBalance;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.function.BiConsumer;

/**
 * A door of a flooded fort's bay that the water rose into, holding it full to its vault. It weeps at its seams and drips from its sill, and its gauge stands in the red. Opened by hand while its
 * section has power, or struck by a blast in any section, it shudders and roars a second, then bursts: its water runs out across the gallery and sweeps along it ({@link SurgeWaves}).
 * Two leaves side by side, three blocks tall, each block one piece of the door's face.
 */
public class UnderwaySurgeDoorBlock extends Block
{
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** Which leaf, 0 on the left as seen from the gallery. */
    public static final IntegerProperty LEAF = IntegerProperty.create("leaf", 0, 1);
    /** Which block of the leaf, 0 at the sill. */
    public static final IntegerProperty ROW = IntegerProperty.create("row", 0, 2);
    /** Whether its surge turns clockwise from the way it faces, rather than counter-clockwise. */
    public static final BooleanProperty SWEEPS_CLOCKWISE = BooleanProperty.create("sweeps_clockwise");
    /** Whether it is shuddering, about to burst. */
    public static final BooleanProperty BURSTING = BooleanProperty.create("bursting");
    /** The row its gauge is set in, on its left leaf. */
    public static final int GAUGE_ROW = 1;
    /** More blocks than a door holds, so a door set down by hand cannot take a wall of them with it. */
    private static final int MAX_BLOCKS = 6;
    /** Block updates that leave the water beside it as it stands, rather than letting it flow. */
    static final int STILL = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SKIP_ON_PLACE;

    public UnderwaySurgeDoorBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LEAF, 0).setValue(ROW, 0).setValue(SWEEPS_CLOCKWISE, false).setValue(BURSTING, false));
    }

    /** @return every block of the door one belongs to, in no order */
    public static List<BlockPos> door(LevelReader level, BlockPos start)
    {
        var found = new HashSet<BlockPos>();
        var open = new ArrayDeque<BlockPos>();
        found.add(start.immutable());
        open.add(start.immutable());
        while (!open.isEmpty() && found.size() < MAX_BLOCKS)
        {
            var at = open.poll();
            for (var direction : Direction.values())
            {
                var next = at.relative(direction);
                if (found.size() < MAX_BLOCKS && level.getBlockState(next).getBlock() instanceof UnderwaySurgeDoorBlock && found.add(next))
                    open.add(next);
            }
        }
        return new ArrayList<>(found);
    }

    /**
     * Starts a held door bursting: it shudders and roars, and bursts once its tell is over.
     *
     * @return whether it was held, and is bursting now
     */
    public static boolean burst(ServerLevel level, BlockPos pos)
    {
        var state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof UnderwaySurgeDoorBlock) || state.getValue(BURSTING))
            return false;
        var door = door(level, pos);
        for (var leaf : door)
            level.setBlock(leaf, level.getBlockState(leaf).setValue(BURSTING, true), STILL);
        var sill = sill(level, door);
        level.scheduleTick(sill, level.getBlockState(sill).getBlock(), UnderwayBalance.SURGE_TELL_TICKS);
        level.playSound(null, pos, VoidHeartSounds.UNDERWAY_SURGE_DOOR_GROAN, SoundSource.BLOCKS, 1.6F, 0.7F);
        level.playSound(null, pos, VoidHeartSounds.UNDERWAY_SURGE_DOOR_ROAR, SoundSource.BLOCKS, 1.4F, 0.8F);
        return true;
    }

    /** @return the block of a door's sill on the leaf its surge sweeps away from, where the water's frame starts */
    private static BlockPos sill(LevelReader level, List<BlockPos> door)
    {
        BlockPos sill = door.getFirst();
        for (var leaf : door)
        {
            if (leaf.getY() < sill.getY())
                sill = leaf;
        }
        var state = level.getBlockState(sill);
        var along = sweep(state);
        var behind = sill.relative(along.getOpposite());
        return door.contains(behind) ? behind : sill;
    }

    /** @return the way along its gallery a door's surge runs */
    public static Direction sweep(BlockState state)
    {
        var facing = state.getValue(FACING);
        return state.getValue(SWEEPS_CLOCKWISE) ? facing.getClockWise() : facing.getCounterClockWise();
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random)
    {
        if (!state.getValue(BURSTING))
            return;
        var door = door(level, pos);
        var sill = sill(level, door);
        var facing = state.getValue(FACING);
        var along = sweep(state);
        // Left as they stand, the water behind and the gallery's air take no notice until the surge is drawn
        for (var leaf : door)
            level.setBlock(leaf, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), STILL);
        SurgeWaves.release(level, sill, facing, along);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit)
    {
        if (!(level instanceof ServerLevel server) || !(player instanceof ServerPlayer visitor))
            return InteractionResult.SUCCESS;
        if (state.getValue(BURSTING))
            return InteractionResult.SUCCESS;
        var security = UnderwaySecurity.of(server);
        var key = UnderwaySecurity.Key.at(pos);
        if (security == null || key == null || !security.isLive(server, key))
        {
            visitor.sendOverlayMessage(Component.translatable("voidheart.underway_surge_door.dead"));
            level.playSound(null, pos, VoidHeartSounds.UNDERWAY_SURGE_DOOR_GROAN, SoundSource.BLOCKS, 0.8F, 1.1F);
            return InteractionResult.SUCCESS;
        }
        burst(server, pos);
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void onExplosionHit(BlockState state, ServerLevel level, BlockPos pos, Explosion explosion, BiConsumer<ItemStack, BlockPos> drops)
    {
        // A blast bursts it rather than breaking it
        burst(level, pos);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random)
    {
        super.animateTick(state, level, pos, random);
        var facing = state.getValue(FACING);
        int row = state.getValue(ROW);
        // Its face, out in the gallery
        double faceX = pos.getX() + 0.5 + facing.getStepX() * 0.53;
        double faceZ = pos.getZ() + 0.5 + facing.getStepZ() * 0.53;
        var across = facing.getClockWise();
        if (state.getValue(BURSTING))
        {
            for (int jet = 0; jet < 3; jet++)
            {
                double side = (random.nextDouble() - 0.5);
                level.addParticle(ParticleTypes.SPLASH, faceX + across.getStepX() * side, pos.getY() + random.nextDouble(), faceZ + across.getStepZ() * side,
                        facing.getStepX() * 0.2, 0.1, facing.getStepZ() * 0.2);
            }
            if (random.nextInt(3) == 0)
                level.addParticle(ParticleTypes.CLOUD, faceX, pos.getY() + random.nextDouble(), faceZ, facing.getStepX() * 0.1, 0, facing.getStepZ() * 0.1);
            return;
        }
        // Weeping at the seams: down the middle between the leaves and under the lintel
        if (random.nextInt(6) == 0)
        {
            double side = state.getValue(LEAF) == 0 ? 0.48 : -0.48;
            level.addParticle(ParticleTypes.DRIPPING_WATER, faceX + across.getStepX() * side, pos.getY() + 0.2 + random.nextDouble() * 0.7, faceZ + across.getStepZ() * side, 0, 0, 0);
        }
        if (row == 2 && random.nextInt(8) == 0)
        {
            double side = random.nextDouble() - 0.5;
            level.addParticle(ParticleTypes.DRIPPING_WATER, faceX + across.getStepX() * side, pos.getY() + 0.95, faceZ + across.getStepZ() * side, 0, 0, 0);
        }
        // Water runs from under its sill, so a held bay is never mistaken for a dry one
        if (row == 0)
        {
            if (random.nextInt(3) == 0)
            {
                double side = random.nextDouble() - 0.5;
                level.addParticle(ParticleTypes.FALLING_WATER, faceX + across.getStepX() * side, pos.getY() + 0.06, faceZ + across.getStepZ() * side, 0, 0, 0);
            }
            if (random.nextInt(40) == 0)
                level.playLocalSound(pos, VoidHeartSounds.UNDERWAY_SURGE_DOOR_WEEP, SoundSource.BLOCKS, 0.4F, 0.8F + random.nextFloat() * 0.3F, false);
            if (state.getValue(LEAF) == 0 && random.nextInt(160) == 0)
                level.playLocalSound(pos, VoidHeartSounds.UNDERWAY_SURGE_DOOR_GROAN, SoundSource.BLOCKS, 0.35F, 0.6F + random.nextFloat() * 0.2F, false);
        }
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(FACING, LEAF, ROW, SWEEPS_CLOCKWISE, BURSTING);
    }
}
