package net.voxelindustry.voidheart.common.content.underway;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.world.underway.UnderwayBalance;
import net.voxelindustry.voidheart.common.world.underway.UnderwayProp;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.BiConsumer;

/**
 * A length of the steam mains under a living level's vault. Cold in a dark section, it is under pressure while the section has power: it ticks and hisses faintly, and a blow, an arrow, a stray bolt
 * or a blast ruptures it. The whole run shudders a moment, its gauge spinning, then the main bursts where it was struck and fills a slab of the room with scalding steam ({@link SteamClouds}). The run
 * is spent after, and only hisses. Turning a run's valve wheel shuts it, even while it shudders; turned again, it opens.
 */
public class UnderwayMainBlock extends UnderwayPropBlock
{
    public static final EnumProperty<Pressure> PRESSURE = EnumProperty.create("pressure", Pressure.class);
    /** How often a shuddering run jolts from one place to the other. */
    private static final int JOLT_TICKS = 2;
    /** The most lengths a run is walked along from the one struck, each way. */
    private static final int MAX_WALK = 24;

    // When each struck main still shuddering bursts. Lost with the server, which only bursts it early: its scheduled tick is kept
    private static final Map<ServerLevel, Map<BlockPos, Long>> TELLS = new WeakHashMap<>();

    public UnderwayMainBlock(Properties properties, UnderwayProp prop)
    {
        super(properties, prop);
        registerDefaultState(defaultBlockState().setValue(PRESSURE, Pressure.COLD));
    }

    /** @return whether a prop is a length of the steam mains */
    public static boolean isMain(UnderwayProp prop)
    {
        return prop == UnderwayProp.MAIN || prop == UnderwayProp.MAIN_GAUGE || prop == UnderwayProp.MAIN_VALVE || prop == UnderwayProp.MAIN_END_WEST || prop == UnderwayProp.MAIN_END_EAST;
    }

    /** How wide a burst main's pipe is torn open, in pixels. */
    public static final int RENT = 4;

    /** @return the pixel along its run where a main's pipe tears, clear of its clamps and fittings */
    public static int rent(UnderwayProp prop)
    {
        return switch (prop)
        {
            case MAIN -> 2;
            case MAIN_END_WEST -> 9;
            case MAIN_END_EAST -> 3;
            default -> 10;
        };
    }

    /** @return every length of the run a main belongs to, from its west end, or nothing if it is not a main */
    public static List<BlockPos> run(LevelReader level, BlockPos pos)
    {
        var state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof UnderwayMainBlock))
            return List.of();
        var facing = state.getValue(FACING);
        // Its model's west is a quarter turn back from where it faces
        var west = facing.getCounterClockWise();
        var east = facing.getClockWise();
        var start = pos;
        for (int step = 0; step < MAX_WALK && !is(level, start, UnderwayProp.MAIN_END_WEST) && isSameRun(level, start.relative(west), facing); step++)
            start = start.relative(west);
        var run = new ArrayList<BlockPos>();
        var at = start;
        for (int step = 0; step <= 2 * MAX_WALK; step++)
        {
            run.add(at);
            if (is(level, at, UnderwayProp.MAIN_END_EAST) || !isSameRun(level, at.relative(east), facing))
                break;
            at = at.relative(east);
        }
        return run;
    }

    private static boolean isSameRun(LevelReader level, BlockPos pos, Direction facing)
    {
        var state = level.getBlockState(pos);
        return state.getBlock() instanceof UnderwayMainBlock && state.getValue(FACING) == facing;
    }

    private static boolean is(LevelReader level, BlockPos pos, UnderwayProp prop)
    {
        return level.getBlockState(pos).getBlock() instanceof UnderwayMainBlock main && main.prop() == prop;
    }

    /** Brings a main to whether its section has power: cold or under pressure. One shut, shuddering or burst keeps as it is. */
    public static void pressurise(ServerLevel level, BlockPos pos, boolean live)
    {
        var state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof UnderwayMainBlock))
            return;
        var pressure = state.getValue(PRESSURE);
        if (live && pressure == Pressure.COLD || !live && pressure == Pressure.LIVE)
            level.setBlock(pos, state.setValue(PRESSURE, live ? Pressure.LIVE : Pressure.COLD), Block.UPDATE_CLIENTS);
    }

    /**
     * Ruptures a main under pressure: its run shudders, then bursts where it was struck.
     *
     * @return whether it was under pressure
     */
    public static boolean rupture(ServerLevel level, BlockPos pos)
    {
        var state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof UnderwayMainBlock block) || state.getValue(PRESSURE) != Pressure.LIVE)
            return false;
        for (var length : run(level, pos))
            set(level, length, Pressure.LIVE, Pressure.TELL);
        TELLS.computeIfAbsent(level, key -> new HashMap<>()).put(pos.immutable(), level.getGameTime() + UnderwayBalance.STEAM_TELL_TICKS);
        level.scheduleTick(pos, block, JOLT_TICKS);
        level.playSound(null, pos, VoidHeartSounds.UNDERWAY_MAIN_STRAIN, SoundSource.BLOCKS, 1.0F, 1.0F);
        return true;
    }

    /** @return whether a main is shuddering, about to burst */
    public static boolean isTelling(BlockState state)
    {
        return state.getBlock() instanceof UnderwayMainBlock && (state.getValue(PRESSURE) == Pressure.TELL || state.getValue(PRESSURE) == Pressure.SHAKE);
    }

    private static void set(ServerLevel level, BlockPos pos, Pressure from, Pressure to)
    {
        var state = level.getBlockState(pos);
        if (state.getBlock() instanceof UnderwayMainBlock && state.getValue(PRESSURE) == from)
            level.setBlock(pos, state.setValue(PRESSURE, to), Block.UPDATE_CLIENTS);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random)
    {
        if (!isTelling(state))
            return;
        var tells = TELLS.get(level);
        var at = tells == null ? null : tells.get(pos);
        if (at == null || level.getGameTime() >= at)
        {
            if (tells != null)
                tells.remove(pos);
            burst(level, pos, state);
            return;
        }
        // The run jolts on its clamps, all of it at once
        var shook = state.getValue(PRESSURE);
        var next = shook == Pressure.TELL ? Pressure.SHAKE : Pressure.TELL;
        for (var length : run(level, pos))
            set(level, length, shook, next);
        if ((at - level.getGameTime()) % (2 * JOLT_TICKS) == 0)
            level.playSound(null, pos, VoidHeartSounds.UNDERWAY_MAIN_SHUDDER, SoundSource.BLOCKS, 0.9F, 0.9F + random.nextFloat() * 0.2F);
        level.scheduleTick(pos, this, JOLT_TICKS);
    }

    /** It bursts: the struck length is torn open, the rest of its run is spent, and its steam fills the room before it. */
    private static void burst(ServerLevel level, BlockPos pos, BlockState state)
    {
        for (var length : run(level, pos))
        {
            var other = level.getBlockState(length);
            if (other.getBlock() instanceof UnderwayMainBlock && other.getValue(PRESSURE) != Pressure.BURST)
                level.setBlock(length, other.setValue(PRESSURE, Pressure.SPENT), Block.UPDATE_CLIENTS);
        }
        level.setBlock(pos, level.getBlockState(pos).setValue(PRESSURE, Pressure.BURST), Block.UPDATE_CLIENTS);
        SteamClouds.burst(level, pos, state.getValue(FACING));
    }

    /** Shuts a run from its valve, even one shuddering, or opens a shut one again. */
    private static boolean turn(ServerLevel level, BlockPos valve)
    {
        var run = run(level, valve);
        var pressure = level.getBlockState(valve).getValue(PRESSURE);
        if (pressure == Pressure.SHUT)
        {
            var key = UnderwaySecurity.Key.at(valve);
            var security = UnderwaySecurity.of(level);
            boolean live = key != null && security != null && security.isLive(level, key);
            for (var length : run)
                set(level, length, Pressure.SHUT, live ? Pressure.LIVE : Pressure.COLD);
            return true;
        }
        if (pressure != Pressure.LIVE && pressure != Pressure.COLD && !isTelling(level.getBlockState(valve)))
            return false;
        var tells = TELLS.get(level);
        for (var length : run)
        {
            if (tells != null)
                tells.remove(length);
            var state = level.getBlockState(length);
            if (state.getBlock() instanceof UnderwayMainBlock && state.getValue(PRESSURE) != Pressure.BURST && state.getValue(PRESSURE) != Pressure.SPENT)
                level.setBlock(length, state.setValue(PRESSURE, Pressure.SHUT), Block.UPDATE_CLIENTS);
        }
        if (pressure != Pressure.COLD)
            level.playSound(null, valve, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.6F, 1.4F);
        return true;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit)
    {
        if (prop() != UnderwayProp.MAIN_VALVE)
            return InteractionResult.PASS;
        if (level instanceof ServerLevel server)
        {
            if (!turn(server, pos))
                return InteractionResult.PASS;
            server.playSound(null, pos, VoidHeartSounds.UNDERWAY_MAIN_VALVE, SoundSource.BLOCKS, 0.8F, 1.0F);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void attack(BlockState state, Level level, BlockPos pos, Player player)
    {
        if (level instanceof ServerLevel server && !player.isSpectator())
            rupture(server, pos);
        super.attack(state, level, pos, player);
    }

    @Override
    protected void onProjectileHit(Level level, BlockState state, BlockHitResult hit, Projectile projectile)
    {
        if (level instanceof ServerLevel server && projectile.mayInteract(server, hit.getBlockPos()))
            rupture(server, hit.getBlockPos());
    }

    @Override
    protected void onExplosionHit(BlockState state, ServerLevel level, BlockPos pos, Explosion explosion, BiConsumer<ItemStack, BlockPos> drops)
    {
        // The mains are as fast to the fort as its shell: a blast ruptures one, never blows it down
        rupture(level, pos);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random)
    {
        super.animateTick(state, level, pos, random);
        var facing = state.getValue(FACING);
        var pressure = state.getValue(PRESSURE);
        // Where the pipe runs: high in its block, against the wall, along the run
        var pipe = Vec3.atCenterOf(pos).add(0, 0.25, 0).relative(facing.getOpposite(), 0.31);
        var along = facing.getClockWise();
        switch (pressure)
        {
            case LIVE ->
            {
                // A seep at a joint now and then, the gauge ticking over
                if (random.nextInt(40) == 0)
                {
                    var seep = pipe.relative(along, (random.nextDouble() - 0.5) * 0.8);
                    level.addParticle(ParticleTypes.WHITE_SMOKE, seep.x, seep.y - 0.15, seep.z, 0, 0.01, 0);
                    level.playLocalSound(pos, VoidHeartSounds.UNDERWAY_MAIN_HISS, SoundSource.BLOCKS, 0.15F, 0.9F + random.nextFloat() * 0.3F, false);
                }
                if (prop() == UnderwayProp.MAIN_GAUGE && random.nextInt(8) == 0)
                    level.playLocalSound(pos, VoidHeartSounds.UNDERWAY_MAIN_TICK, SoundSource.BLOCKS, 0.12F, 1.0F, false);
            }
            case TELL, SHAKE ->
            {
                for (int puff = 0; puff < 2; puff++)
                {
                    var seam = pipe.relative(along, (random.nextDouble() - 0.5) * 0.9);
                    level.addParticle(ParticleTypes.CLOUD, seam.x, seam.y - 0.1, seam.z, facing.getStepX() * 0.05, -0.02, facing.getStepZ() * 0.05);
                }
            }
            case BURST ->
            {
                // A spent main only wisps from its rent, and hisses now and then
                var tear = pipe.relative(along, (rent(prop()) + RENT / 2.0) / 16 - 0.5 + (random.nextDouble() - 0.5) * RENT / 16);
                level.addParticle(ParticleTypes.WHITE_SMOKE, tear.x, tear.y - 0.2, tear.z, facing.getStepX() * 0.03, 0.02, facing.getStepZ() * 0.03);
                if (random.nextInt(30) == 0)
                    level.playLocalSound(pos, VoidHeartSounds.UNDERWAY_MAIN_HISS, SoundSource.BLOCKS, 0.3F, 0.7F + random.nextFloat() * 0.2F, false);
            }
            default ->
            {
            }
        }
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        super.createBlockStateDefinition(builder);
        builder.add(PRESSURE);
    }

    /** What a length of main holds. */
    public enum Pressure implements StringRepresentable
    {
        /** Its section is dark. */
        COLD,
        /** Its section has power. */
        LIVE,
        /** Struck, shuddering on its clamps: one place, then the other. */
        TELL,
        SHAKE,
        /** Torn open where it was struck. */
        BURST,
        /** The rest of a run that burst. */
        SPENT,
        /** Its valve was turned. */
        SHUT;

        @Override
        public String getSerializedName()
        {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }
}
