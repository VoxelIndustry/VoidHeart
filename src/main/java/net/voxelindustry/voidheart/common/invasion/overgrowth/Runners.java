package net.voxelindustry.voidheart.common.invasion.overgrowth;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.glebe.SickleItem;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;
import java.util.List;
import java.util.SplittableRandom;

/**
 * The runners a Monstrance at Eden throws, by the pure {@link RunnerRules}: each looks for open ground far off first, then grows there over the land hop by
 * hop, whoever is near its foot or its tip, and a daughter garden comes up where it roots. What stands of one in the world is a {@link RunnerStretch} for
 * each loaded piece, made again wherever it is missing.
 */
final class Runners
{
    private static final String THROWS_KEY = "voidheart.overgrowth.runner.throws";
    /** How often ground is looked for, and how many looks a place has to load in, in ticks and in all. */
    private static final int    SEEKS_EVERY = 20, SEEKS = 60;
    /** How far round a place open ground is looked for, in blocks, and how many chunks about it are loaded for that. */
    private static final int    ABOUT = 10, TICKET = 2;
    /** How much nearer another overgrowth may stand once it roots than when it was thrown, both having been set down on the open ground nearest, in blocks. */
    private static final int    NEARER = 30;
    /** How often what stands of one is gone over, and how often its tip is heard to creep, in ticks. */
    private static final int    GOES_OVER = 20, CREEPS = 50;

    private Runners()
    {
    }

    static void tick(ServerLevel level, OvergrowthState state, OvergrowthState.Overgrowth mother)
    {
        boolean watched = level.isPositionEntityTicking(mother.spot);
        if (watched && !mother.held && mother.graft == null && mother.age >= MonstranceOpening.ENDS)
        {
            int keeps = RunnerRules.keeps(mother.tally.kinds());
            if (keeps > 0 && mother.runnerIn > 0)
                mother.runnerIn--;
            else if (mother.runners.size() < keeps && level.getGameTime() % SEEKS_EVERY == 0)
                seek(level, state, mother);
        }
        for (var runner : List.copyOf(mother.runners))
            tick(level, state, mother, runner, watched);
    }

    // Throwing one

    /** Looks for ground for the next, a place at a time while each loads, and throws it once there is some. */
    private static void seek(ServerLevel level, OvergrowthState state, OvergrowthState.Overgrowth mother)
    {
        if (mother.seeks == null)
        {
            var offset = RunnerRules.site(new SplittableRandom(level.getRandom().nextLong()), others(mother));
            if (offset == null)
                return;
            var to = mother.spot.offset(offset[0], 0, offset[1]);
            if (!level.getWorldBorder().isWithinBounds(to) || crowded(state, mother, to, RunnerRules.NEAREST) || drowned(level, to))
                return;
            mother.seeks = to;
            mother.sought = 0;
        }
        if (!loaded(level, mother.seeks))
        {
            if (++mother.sought > SEEKS)
                mother.seeks = null;
            return;
        }
        var ground = ground(level, mother.seeks);
        mother.seeks = null;
        if (ground != null)
            send(level, mother, ground);
    }

    private static List<int[]> others(OvergrowthState.Overgrowth mother)
    {
        return mother.runners.stream().map(runner -> new int[] { runner.way.dx(), runner.way.dz() }).toList();
    }

    /** Whether another overgrowth or a bud stands too near a place, seen from above. */
    private static boolean crowded(OvergrowthState state, OvergrowthState.Overgrowth mother, BlockPos to, int within)
    {
        for (var other : state.overgrowths)
            if (other != mother && beside(other.spot, to) < within)
                return true;
        return state.buds.stream().anyMatch(bud -> beside(bud.spot, to) < within);
    }

    private static double beside(BlockPos one, BlockPos other)
    {
        return Math.hypot(one.getX() - other.getX(), one.getZ() - other.getZ());
    }

    /** Whether the land is under water at a place by its generation, which asks for none of it to be loaded. */
    private static boolean drowned(ServerLevel level, BlockPos at)
    {
        var generator = level.getChunkSource().getGenerator();
        var random = level.getChunkSource().randomState();
        return generator.getBaseHeight(at.getX(), at.getZ(), Heightmap.Types.WORLD_SURFACE_WG, level, random)
                > generator.getBaseHeight(at.getX(), at.getZ(), Heightmap.Types.OCEAN_FLOOR_WG, level, random);
    }

    /** Asks for the land about a place, and tells whether it is there yet. */
    private static boolean loaded(ServerLevel level, BlockPos at)
    {
        level.getChunkSource().addTicketWithRadius(TicketType.PORTAL, ChunkPos.containing(at), TICKET);
        for (int x = -ABOUT; x <= ABOUT; x += ABOUT)
            for (int z = -ABOUT; z <= ABOUT; z += ABOUT)
                if (level.getChunkSource().getChunkNow(at.getX() + x >> 4, at.getZ() + z >> 4) == null)
                    return false;
        return true;
    }

    /** The open ground nearest a place, or null with none about it. */
    static @Nullable BlockPos ground(ServerLevel level, BlockPos about)
    {
        BlockPos nearest = null;
        for (int x = -ABOUT; x <= ABOUT; x++)
            for (int z = -ABOUT; z <= ABOUT; z++)
            {
                var at = top(level, about.getX() + x, about.getZ() + z);
                if ((nearest == null || beside(at, about) < beside(nearest, about)) && roots(level, at))
                    nearest = at;
            }
        return nearest;
    }

    private static BlockPos top(ServerLevel level, int x, int z)
    {
        return new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
    }

    /** Whether one roots at a place: level land inside the world's border as the world made it, nothing standing on it and no ward over it. */
    private static boolean roots(ServerLevel level, BlockPos at)
    {
        return level.getWorldBorder().isWithinBounds(at) && natural(level.getBlockState(at.below())) && Suitors.lies(level, at, 1) && !Verdures.barred(level, at);
    }

    private static boolean natural(BlockState state)
    {
        return state.is(BlockTags.SUBSTRATE_OVERWORLD) || state.is(BlockTags.SAND) || state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(BlockTags.TERRACOTTA)
                || state.is(BlockTags.SNOW) || state.is(Blocks.GRAVEL);
    }

    /** Throws one to a place, which is told to everyone near its mother. */
    static OvergrowthState.Runner send(ServerLevel level, OvergrowthState.Overgrowth mother, BlockPos to)
    {
        int thirds = (int) mother.runners.stream().filter(runner -> runner.strain == 2).count();
        var way = new RunnerWay(level.getRandom().nextInt(), to.getX() - mother.spot.getX(), to.getZ() - mother.spot.getZ());
        var runner = new OvergrowthState.Runner(way, RunnerRules.third(mother.runners.size() - thirds, thirds) ? 2 : 1);
        mother.runners.add(runner);
        mother.runnerIn = RunnerRules.EVERY;
        OvergrowthState.get(level).setDirty();
        sound(level, Vec3.atBottomCenterOf(mother.spot), VoidHeartSounds.RUNNER_THROWS, 2);
        Monstrances.tell(level, mother.spot, THROWS_KEY);
        return runner;
    }

    // Growing

    private static void tick(ServerLevel level, OvergrowthState state, OvergrowthState.Overgrowth mother, OvergrowthState.Runner runner, boolean watched)
    {
        long now = level.getGameTime();
        float length = runner.way.length();
        if (runner.rooted == null && !runner.held)
        {
            var tip = column(mother, runner, runner.grown);
            if (runner.grown < length && (watched || level.isPositionEntityTicking(tip)))
            {
                runner.grown = Math.min(length, runner.grown + RunnerRules.PACE);
                state.setDirty();
            }
            var end = mother.spot.offset(runner.way.dx(), 0, runner.way.dz());
            if (runner.grown >= length && now % SEEKS_EVERY == 0 && loaded(level, end))
            {
                root(level, mother, runner, end);
                return;
            }
        }
        int growing = Math.min(runner.standing.length - 1, (int) (runner.grown / (RunnerWay.HOP * RunnerWay.STRETCH)));
        if (now % GOES_OVER == 0 || runner.standing[growing] == null)
            for (int i = 0; i <= growing; i++)
                if ((runner.standing[i] == null || runner.standing[i].isRemoved()) && stands(level, mother, runner, i))
                    runner.standing[i] = RunnerStretch.stand(level, mother, runner, i);
        for (int i = now % GOES_OVER == 0 ? 0 : growing; i <= growing; i++)
            if (runner.standing[i] != null)
                runner.standing[i].follow(runner);
        var tip = runner.standing[growing];
        if (runner.rooted == null && !runner.held && tip != null && !tip.isRemoved() && now % CREEPS == 0)
            sound(level, tip.headAt(), VoidHeartSounds.RUNNER_CREEPS, 1);
    }

    /** Whether the land under a piece of one is loaded, so that it can stand on it. */
    private static boolean stands(ServerLevel level, OvergrowthState.Overgrowth mother, OvergrowthState.Runner runner, int stretch)
    {
        float from = stretch * RunnerWay.STRETCH * RunnerWay.HOP;
        return level.isPositionEntityTicking(column(mother, runner, from))
                && level.isPositionEntityTicking(column(mother, runner, from + runner.way.hops(stretch) * RunnerWay.HOP));
    }

    private static BlockPos column(OvergrowthState.Overgrowth mother, OvergrowthState.Runner runner, float along)
    {
        return BlockPos.containing(mother.spot.getX() + 0.5 + runner.way.x(along), mother.spot.getY(), mother.spot.getZ() + 0.5 + runner.way.z(along));
    }

    /** At the end of its way: a daughter comes up there, unless it was built over since or another overgrowth came to stand there first. */
    private static void root(ServerLevel level, OvergrowthState.Overgrowth mother, OvergrowthState.Runner runner, BlockPos at)
    {
        var ground = top(level, at.getX(), at.getZ());
        if (roots(level, ground) && !crowded(OvergrowthState.get(level), mother, ground, RunnerRules.NEAREST - NEARER))
            Daughters.root(level, mother, runner, ground);
        else
            withers(level, mother, runner, 0);
    }

    // Ending

    /** A blow on the tip of one: only a player's tells. */
    static boolean struck(ServerLevel level, RunnerStretch struck, DamageSource source, float amount)
    {
        if (!(source.getEntity() instanceof ServerPlayer player) || amount <= 0)
            return false;
        for (var mother : OvergrowthState.get(level).overgrowths)
            for (var runner : List.copyOf(mother.runners))
                if (Arrays.asList(runner.standing).contains(struck))
                {
                    struck(level, mother, runner, struck, player, harm(player, source, amount));
                    return true;
                }
        return false;
    }

    private static void struck(ServerLevel level, OvergrowthState.Overgrowth mother, OvergrowthState.Runner runner, RunnerStretch struck, ServerPlayer player, float harm)
    {
        OvergrowthTruce.get(level).breaks(player);
        runner.harm += harm;
        var tip = struck.headAt();
        sound(level, tip, VoidHeartSounds.RUNNER_STRUCK, 1);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.MANGROVE_ROOTS.defaultBlockState()), tip.x, tip.y, tip.z, 8, 0.15, 0.15, 0.15, 0.05);
        if (runner.harm < RunnerRules.HEALTH)
            return;
        sound(level, tip, VoidHeartSounds.RUNNER_CUT, 1.6F);
        withers(level, mother, runner, 0);
    }

    /** How hard a player's blow is on what a sickle cuts best. */
    static float harm(ServerPlayer player, DamageSource source, float amount)
    {
        return source.getDirectEntity() == player && player.getMainHandItem().getItem() instanceof SickleItem ? amount * DaughterRules.SICKLE : amount;
    }

    /** Has one dry from its far end back to its mother, who throws no other for a while. */
    static void withers(ServerLevel level, OvergrowthState.Overgrowth mother, OvergrowthState.Runner runner, int after)
    {
        mother.runners.remove(runner);
        mother.runnerIn = Math.max(mother.runnerIn, RunnerRules.EVERY);
        OvergrowthState.get(level).setDirty();
        int last = Mth.clamp(Mth.ceil(runner.grown / RunnerWay.HOP), 1, runner.way.hops());
        for (int i = 0; i < runner.standing.length; i++)
            if (runner.standing[i] != null && !runner.standing[i].isRemoved())
                runner.standing[i].wither(after + Math.max(0, last - i * RunnerWay.STRETCH - runner.way.hops(i)) * RunnerRules.HOP_AFTER);
    }

    /** Takes one away as if it had never been thrown, for review. */
    static void forget(ServerLevel level, OvergrowthState.Overgrowth mother, OvergrowthState.Runner runner)
    {
        mother.runners.remove(runner);
        OvergrowthState.get(level).setDirty();
        for (var piece : runner.standing)
            if (piece != null)
                piece.discard();
    }

    private static void sound(ServerLevel level, Vec3 at, SoundEvent sound, float volume)
    {
        level.playSound(null, at.x, at.y, at.z, sound, SoundSource.HOSTILE, volume, 0.9F + level.getRandom().nextFloat() * 0.2F);
    }
}
