package net.voxelindustry.voidheart.common.content.forest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.voxelindustry.steamlayer.tile.TileBase;
import net.voxelindustry.voidheart.common.content.forest.TideClock.Stage;

import java.util.List;
import java.util.Set;

/**
 * Floods its pool out on {@link TideClock}'s clock. The server lays and lifts the flood a ring at a time; each client finds the same pool from the world and
 * bubbles and gurgles before the flood, so nothing is synced. The pool and its rings are found again whenever the pool lies low, so a pool a player has
 * dug round floods where the ground now lets it.
 */
public class TideSpringTile extends TileBase
{
    /** How far across from its spring, in x or z, a pool's surface is flooded from; a pool any wider is cut short there. */
    public static final int ANSWER_REACH = TideFlood.SPRING_REACH;
    /** How far across from its spring, in x or z, any cell it floods can lie: the surface's reach and the rings past it. */
    private static final int FLOOD_REACH = ANSWER_REACH + TideClock.REACH;
    private static final int REFRESH_TICKS = 200;

    private final long seed;
    private List<List<int[]>> rings;
    private Set<Long> flooded;
    private List<int[]> surface = List.of();
    private long foundAt = Long.MIN_VALUE;
    /** The rings the server last laid, or -2 before its first look, so it then lays or lifts every ring to match the clock. */
    private int laid = -2;

    public TideSpringTile(BlockPos pos, BlockState state)
    {
        super(ForestContent.TIDE_SPRING_TILE, pos, state);
        seed = TideClock.seed(pos);
    }

    public long seed()
    {
        return seed;
    }

    public List<List<int[]>> rings(Level level)
    {
        find(level, level.getGameTime());
        return rings;
    }

    public List<int[]> surface(Level level)
    {
        find(level, level.getGameTime());
        return surface;
    }

    void tick(Level level)
    {
        long time = level.getGameTime();
        int wanted = TideClock.rings(seed, time);
        if (wanted < 0 || rings == null)
            find(level, time);
        if (level.isClientSide())
        {
            effects(level, time);
            return;
        }
        if (wanted == laid)
            return;
        for (int ring = 0; ring < rings.size(); ring++)
        {
            boolean wet = ring <= wanted;
            boolean was = ring <= laid;
            if (laid == -2 || wet != was)
                lay(level, rings.get(ring), wet);
        }
        laid = wanted;
    }

    private void find(Level level, long time)
    {
        if (rings != null && time - foundAt < REFRESH_TICKS)
            return;
        var pos = getBlockPos();
        // Cut a pool short past the reach a stray flood block searches for its spring, so every cell laid is one the search finds again
        surface = TideFlood.nearSpring(TideFlood.surface((x, y, z) -> isWater(level, x, y, z), pos.getX(), pos.getY(), pos.getZ()), pos.getX(), pos.getZ());
        rings = TideFlood.rings(surface, (x, y, z) -> isOpen(level, x, y, z), (x, y, z) -> isGround(level, x, y, z), TideClock.REACH);
        flooded = TideFlood.keys(rings);
        foundAt = time;
    }

    private static void lay(Level level, List<int[]> ring, boolean wet)
    {
        var flood = ForestContent.TOXIC_FLOOD.defaultBlockState();
        for (var cell : ring)
        {
            var at = new BlockPos(cell[0], cell[1], cell[2]);
            var state = level.getBlockState(at);
            if (wet && state.isAir())
                level.setBlock(at, flood, Block.UPDATE_CLIENTS);
            else if (!wet && state.is(ForestContent.TOXIC_FLOOD))
                level.setBlock(at, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    private void effects(Level level, long time)
    {
        if (surface.isEmpty())
            return;
        var stage = TideClock.stage(seed, time);
        var random = level.getRandom();
        var middle = surface.get(surface.size() / 2);
        double mx = middle[0] + 0.5, my = middle[1] + 1, mz = middle[2] + 0.5;
        var before = TideClock.stage(seed, time - 1);
        if (stage == Stage.STIRRING)
        {
            if (before != Stage.STIRRING)
                level.playLocalSound(mx, my, mz, ForestSounds.TIDE_STIR, SoundSource.BLOCKS, 1.0F, 0.8F + random.nextFloat() * 0.2F, false);
            for (int i = 0; i < 3; i++)
            {
                var cell = surface.get(random.nextInt(surface.size()));
                level.addParticle(ParticleTypes.BUBBLE_POP, cell[0] + random.nextDouble(), cell[1] + 0.95, cell[2] + random.nextDouble(), 0, 0.04, 0);
            }
            if (random.nextInt(3) == 0)
            {
                var cell = surface.get(random.nextInt(surface.size()));
                level.addParticle(ParticleTypes.SPLASH, cell[0] + random.nextDouble(), cell[1] + 1, cell[2] + random.nextDouble(), 0, 0.1, 0);
            }
        }
        else if (stage == Stage.RISING && before != Stage.RISING)
            level.playLocalSound(mx, my, mz, ForestSounds.TIDE_RISE, SoundSource.BLOCKS, 1.0F, 0.7F, false);
        else if (stage == Stage.DRAINING && before != Stage.DRAINING)
            level.playLocalSound(mx, my, mz, ForestSounds.TIDE_DRAIN, SoundSource.BLOCKS, 0.9F, 0.8F, false);

        if (stage == Stage.RISING && rings != null)
        {
            int ring = TideClock.rings(seed, time);
            if (ring >= 0 && ring < rings.size() && !rings.get(ring).isEmpty())
            {
                var cell = rings.get(ring).get(random.nextInt(rings.get(ring).size()));
                level.addParticle(ParticleTypes.SPLASH, cell[0] + random.nextDouble(), cell[1] + 0.8, cell[2] + random.nextDouble(), 0, 0.1, 0);
            }
        }
    }

    /**
     * Whether a spring near this cell has it flooded now, so a flood block nothing answers for (its spring broken, its chunk left mid-tide) dries up.
     */
    public static boolean wanted(ServerLevel level, BlockPos pos)
    {
        return anySpring(level, pos, (spring, time) -> spring.flooded.contains(TideFlood.key(pos.getX(), pos.getZ())));
    }

    /**
     * Whether a spring near this cell has the ring holding exactly this cell wet right now, so whatever stood in the flood (a snare's tangle) gives the
     * cell back to it when it goes.
     */
    public static boolean floods(ServerLevel level, BlockPos pos)
    {
        return anySpring(level, pos, (spring, time) ->
        {
            int wet = TideClock.rings(spring.seed, time);
            for (int ring = 0; ring <= wet && ring < spring.rings.size(); ring++)
            {
                for (var cell : spring.rings.get(ring))
                {
                    if (cell[0] == pos.getX() && cell[1] == pos.getY() && cell[2] == pos.getZ())
                        return true;
                }
            }
            return false;
        });
    }

    private interface SpringTest
    {
        boolean test(TideSpringTile spring, long time);
    }

    /**
     * Tries every loaded spring whose tide is up and whose flood could reach this cell, searching the chunks as far out as {@link #FLOOD_REACH}.
     */
    private static boolean anySpring(ServerLevel level, BlockPos pos, SpringTest test)
    {
        long time = level.getGameTime();
        int fromX = SectionPos.blockToSectionCoord(pos.getX() - FLOOD_REACH), toX = SectionPos.blockToSectionCoord(pos.getX() + FLOOD_REACH);
        int fromZ = SectionPos.blockToSectionCoord(pos.getZ() - FLOOD_REACH), toZ = SectionPos.blockToSectionCoord(pos.getZ() + FLOOD_REACH);
        for (int cx = fromX; cx <= toX; cx++)
        {
            for (int cz = fromZ; cz <= toZ; cz++)
            {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null)
                    continue;
                for (var tile : chunk.getBlockEntities().values())
                {
                    if (!(tile instanceof TideSpringTile spring) || !reaches(spring.getBlockPos(), pos))
                        continue;
                    if (TideClock.rings(spring.seed, time) < 0)
                        continue;
                    spring.find(level, time);
                    if (test.test(spring, time))
                        return true;
                }
            }
        }
        return false;
    }

    /**
     * Whether a spring here could flood that cell: within {@link #FLOOD_REACH} across, and over it by no more than the deepest pool and its sheet.
     */
    private static boolean reaches(BlockPos spring, BlockPos cell)
    {
        int up = cell.getY() - spring.getY();
        return Math.abs(cell.getX() - spring.getX()) <= FLOOD_REACH && Math.abs(cell.getZ() - spring.getZ()) <= FLOOD_REACH
               && up >= 1 && up <= TideFlood.MOST_DEPTH + 1;
    }

    private static boolean isWater(Level level, int x, int y, int z)
    {
        var fluid = level.getFluidState(new BlockPos(x, y, z));
        return fluid.is(FluidTags.WATER) && fluid.isSource();
    }

    private static boolean isOpen(Level level, int x, int y, int z)
    {
        var state = level.getBlockState(new BlockPos(x, y, z));
        return state.isAir() || state.is(ForestContent.TOXIC_FLOOD);
    }

    private static boolean isGround(Level level, int x, int y, int z)
    {
        var at = new BlockPos(x, y, z);
        var state = level.getBlockState(at);
        return state.getFluidState().isEmpty() && state.isFaceSturdy(level, at, Direction.UP);
    }
}
