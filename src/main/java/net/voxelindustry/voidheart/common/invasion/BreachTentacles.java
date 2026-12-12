package net.voxelindustry.voidheart.common.invasion;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Each standing rib, not one struck down, sends out one tentacle once the flesh has reached as far as its ribs allow. It crawls over the ground to the nearest hollow it can
 * reach, or where the land is too flat to hold one, to a spot past its reach where it digs a bowl; then its tip fills the hollow with acid. Pools lie only on
 * dry land with no water beside them ({@link PoolContainment}); where a tentacle reaches only water it raises a cyst on it ({@link CystPlan}) and fills that.
 */
public final class BreachTentacles
{
    // The ground read round a rib's foot to plan its tentacle, in blocks from it
    private static final int HALF = InvasionBalance.TENTACLE_REACH + InvasionBalance.DIG_DISTANCE + 4;
    private static final int SIZE = HALF * 2 + 1;
    // Where it digs when nothing lies in reach: straight out from the tear, then turned this far either way, in degrees
    private static final int[] DIG_TURNS = { 0, 25, -25, 50, -50 };

    private BreachTentacles()
    {
    }

    /**
     * Plans what is due and does the next step of every tentacle at work, one step each per their stage's pace.
     *
     * @return whether anything changed
     */
    static boolean tick(ServerLevel level, BlockPos core, Breach breach, boolean hurry)
    {
        boolean changed = false;
        // Only once the flesh has caught up to the ribs' reach, so the pools lie in flesh
        boolean frontCaughtUp = breach.front() >= BreachShapes.front(breach).within(BreachGrowth.reach(breach.ribs()));
        if (frontCaughtUp)
        {
            for (int rib = 0; rib < breach.ribs(); rib++)
            {
                // A fallen rib sends none until it regrows
                if (breach.tentacle(rib) == null && !breach.siege().isBroken(rib))
                {
                    var planned = plan(level, core, breach, rib);
                    if (planned != null)
                    {
                        breach.addTentacle(planned);
                        changed = true;
                    }
                }
            }
        }

        long now = level.getGameTime();
        for (var tentacle : breach.tentacles())
        {
            int pace = switch (tentacle.stage())
            {
                case GROWING -> InvasionBalance.TENTACLE_TICKS;
                case DIGGING, BUILDING -> InvasionBalance.DIG_TICKS;
                case FILLING -> InvasionBalance.FILL_TICKS;
                case DONE -> 0;
            };
            // One already at work when its rib falls stops where it is, and goes on once the rib regrows
            if (pace == 0 || breach.siege().isBroken(tentacle.rib()) || (!hurry && (now + tentacle.rib()) % pace != 0))
                continue;
            int steps = hurry ? Integer.MAX_VALUE : 1;
            for (int step = 0; step < steps && tentacle.stage() != Tentacle.Stage.DONE; step++)
            {
                if (!work(level, tentacle))
                    break;
                changed = true;
            }
        }
        return changed;
    }

    /**
     * One step of a tentacle's current stage, or false while the spot it needs isn't loaded.
     */
    private static boolean work(ServerLevel level, Tentacle tentacle)
    {
        var list = tentacle.current();
        var pos = list.get(tentacle.progress());
        // Planned past the world's floor or ceiling, there is nothing to do there
        if (level.isOutsideBuildHeight(pos))
        {
            tentacle.advance();
            return true;
        }
        if (!level.isLoaded(pos))
            return false;
        var state = level.getBlockState(pos);
        boolean unbreakable = !state.isAir() && state.getDestroySpeed(level, pos) < 0;
        // A ward set over the bowl since it was planned keeps its ground undug and unfilled
        boolean warded = tentacle.stage() != Tentacle.Stage.GROWING && FleshBlocks.warded(level, pos.getX(), pos.getY(), pos.getZ());
        switch (tentacle.stage())
        {
            case GROWING ->
            {
                // It grows round the ribs and whatever can't be broken, never through them
                if (!unbreakable && !state.is(InvasionContent.RIB_BONE) && !state.is(InvasionContent.RIB_SINEW))
                {
                    var grown = InvasionContent.BREACH_TENTACLE.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axis(list, tentacle.progress()));
                    if (FleshBlocks.replace(level, pos, grown))
                        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, grown), pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 5, 0.3, 0.3, 0.3, 0.05);
                    else
                        BreachVeinBlock.cover(level, pos);
                    if (tentacle.progress() % 3 == 0)
                        level.playSound(null, pos, SoundEvents.SCULK_BLOCK_SPREAD, SoundSource.HOSTILE, 0.7F, 0.5F + level.getRandom().nextFloat() * 0.2F);
                }
            }
            case DIGGING ->
            {
                // A chest or a machine in the bowl stays, standing in the acid
                if (!unbreakable && !warded && !state.isAir() && !FleshBlocks.holdsEntity(state))
                {
                    level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 10, 0.3, 0.3, 0.3, 0.1);
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    if (tentacle.progress() % 2 == 0)
                        level.playSound(null, pos, SoundEvents.ROOTED_DIRT_BREAK, SoundSource.HOSTILE, 0.8F, 0.6F);
                }
            }
            case BUILDING ->
            {
                // A cyst's floor of flesh over the water, then its wall of gristle, round a chest or a machine in its way
                if (!unbreakable && !warded)
                {
                    var built = BreachFleshBlock.at(tentacle.isFloor(pos) ? InvasionContent.BREACH_FLESH.defaultBlockState()
                            : InvasionContent.BREACH_GRISTLE.defaultBlockState(), pos);
                    if (state != built && FleshBlocks.replace(level, pos, built))
                        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, built), pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 6, 0.3, 0.3, 0.3, 0.05);
                    if (tentacle.progress() % 3 == 0)
                        level.playSound(null, pos, SoundEvents.SCULK_BLOCK_SPREAD, SoundSource.HOSTILE, 0.8F, 0.4F + level.getRandom().nextFloat() * 0.2F);
                }
            }
            case FILLING ->
            {
                if (!warded && (state.isAir() || state.canBeReplaced() || state.getBlock() == InvasionContent.BREACH_ACID))
                {
                    level.setBlock(pos, InvasionContent.BREACH_ACID.defaultBlockState(), Block.UPDATE_ALL);
                    var tip = tentacle.body().getLast();
                    level.sendParticles(ParticleTypes.FALLING_DRIPSTONE_LAVA, tip.getX() + 0.5, tip.getY() + 0.1, tip.getZ() + 0.5, 3, 0.2, 0, 0.2, 0);
                    if (tentacle.progress() % 3 == 0)
                        level.playSound(null, pos, SoundEvents.BUCKET_EMPTY_LAVA, SoundSource.HOSTILE, 0.6F, 0.7F);
                }
            }
            case DONE ->
            {
            }
        }
        tentacle.advance();
        return true;
    }

    /**
     * The way a body block lies: along the step to the next one, or the last one's for the tip.
     */
    private static Direction.Axis axis(List<BlockPos> body, int index)
    {
        var from = body.get(index);
        var to = index + 1 < body.size() ? body.get(index + 1) : index > 0 ? body.get(index - 1) : from.above();
        if (to.getY() != from.getY() && to.getX() == from.getX() && to.getZ() == from.getZ())
            return Direction.Axis.Y;
        return Math.abs(to.getX() - from.getX()) >= Math.abs(to.getZ() - from.getZ()) ? Direction.Axis.X : Direction.Axis.Z;
    }

    /**
     * Works out where a rib's tentacle goes and what it does there, on the ground as it now lies.
     *
     * @return the tentacle, or null while the ground isn't all loaded, to try again later
     */
    static @org.jspecify.annotations.Nullable Tentacle plan(ServerLevel level, BlockPos core, Breach breach, int rib)
    {
        return plan(level, core, breach, rib, -1);
    }

    /**
     * @param replacing the index of a tentacle this one takes the place of, whose pool doesn't count as another's, or -1
     */
    static @org.jspecify.annotations.Nullable Tentacle plan(ServerLevel level, BlockPos core, Breach breach, int rib, int replacing)
    {
        double bearing = Math.toRadians(breach.yaw() + RibPlan.bearing(rib));
        double dirX = -Math.sin(bearing), dirZ = Math.cos(bearing);
        int startX = core.getX() + Mth.floor(dirX * InvasionBalance.TENTACLE_FROM + 0.5);
        int startZ = core.getZ() + Mth.floor(dirZ * InvasionBalance.TENTACLE_FROM + 0.5);
        int originX = startX - HALF, originZ = startZ - HALF;

        // Every chunk the square crosses, as one left unloaded between its corners would give heights that aren't the ground's
        for (int chunkX = originX >> 4; chunkX <= (originX + SIZE - 1) >> 4; chunkX++)
            for (int chunkZ = originZ >> 4; chunkZ <= (originZ + SIZE - 1) >> 4; chunkZ++)
                if (!level.isLoaded(new BlockPos(chunkX << 4, core.getY(), chunkZ << 4)))
                    return null;

        var heights = new int[SIZE * SIZE];
        var wet = new boolean[SIZE * SIZE];
        for (int z = 0; z < SIZE; z++)
            for (int x = 0; x < SIZE; x++)
            {
                int cell = x + z * SIZE;
                heights[cell] = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, originX + x, originZ + z) - 1;
                wet[cell] = wetTop(level, originX + x, heights[cell], originZ + z);
            }

        var claimed = claimed(breach, replacing);
        int reach = BreachGrowth.reach(breach.ribs());
        double cage = InvasionBalance.TENTACLE_FROM + 1;
        java.util.function.IntPredicate allowed = cell ->
        {
            int x = originX + cell % SIZE, z = originZ + cell / SIZE;
            double dx = x + 0.5 - core.getX() - 0.5, dz = z + 0.5 - core.getZ() - 0.5;
            double distance = Math.sqrt(dx * dx + dz * dz);
            return distance >= cage && distance <= reach && !claimed.contains(BlockPos.asLong(x, 0, z))
                    && !FleshBlocks.warded(level, x, heights[cell], z);
        };
        // A pool in the ground lies only where neither it nor anything beside it is water
        java.util.function.IntPredicate dryAllowed = cell -> allowed.test(cell) && PoolContainment.dry(wet, SIZE, cell);

        int fromX = HALF, fromZ = HALF;
        long seed = breach.seed() + rib;
        var pool = BasinFinder.find(heights, SIZE, fromX, fromZ, InvasionBalance.TENTACLE_REACH,
                InvasionBalance.POOL_MIN_VOLUME, InvasionBalance.POOL_MAX_VOLUME, dryAllowed);
        var dug = new ArrayList<BlockPos>();
        int[] floors = heights;
        if (pool == null)
        {
            for (int turn : DIG_TURNS)
            {
                double angle = bearing + Math.toRadians(turn);
                int cx = fromX + (int) Math.round(-Math.sin(angle) * InvasionBalance.DIG_DISTANCE);
                int cz = fromZ + (int) Math.round(Math.cos(angle) * InvasionBalance.DIG_DISTANCE);
                if (!dryAllowed.test(cx + cz * SIZE))
                    continue;
                var dig = BasinFinder.dig(heights, SIZE, cx, cz, InvasionBalance.DIG_RADIUS, InvasionBalance.DIG_DEPTH, seed, dryAllowed);
                if (dig == null)
                    continue;
                floors = heights.clone();
                for (int i = 0; i < dig.cells().size(); i++)
                {
                    int cell = dig.cells().getInt(i);
                    int x = originX + cell % SIZE, z = originZ + cell / SIZE;
                    for (int down = 0; down < dig.depths()[i]; down++)
                        dug.add(new BlockPos(x, heights[cell] - down, z));
                    floors[cell] = heights[cell] - dig.depths()[i];
                }
                pool = dig.pool();
                break;
            }
        }

        if (pool == null)
            return overWater(rib, heights, wet, allowed, originX, originZ, fromX, fromZ, bearing, dirX, dirZ, seed);

        // It reaches the hollow's edge, and its tip lies over the pool
        int near = pool.nearestTo(SIZE, fromX, fromZ);
        int nearX = near % SIZE, nearZ = near / SIZE;
        var path = TentaclePath.path(heights, SIZE, fromX, fromZ, nearX, nearZ, seed);
        var body = new java.util.LinkedHashSet<BlockPos>();
        var inPool = new LongOpenHashSet();
        for (int i = 0; i < pool.cells().size(); i++)
            inPool.add(pool.cells().getInt(i));
        for (var step : path)
        {
            int cell = step.x() + step.z() * SIZE;
            // Over the pool it rides above the acid's surface
            int y = inPool.contains(cell) ? Math.max(step.y(), pool.level() + 1) : step.y();
            body.add(new BlockPos(originX + step.x(), y, originZ + step.z()));
        }

        var fill = new ArrayList<BlockPos>();
        for (int i = 0; i < pool.cells().size(); i++)
        {
            int cell = pool.cells().getInt(i);
            int x = originX + cell % SIZE, z = originZ + cell / SIZE;
            for (int y = floors[cell] + 1; y <= pool.level(); y++)
                fill.add(new BlockPos(x, y, z));
        }
        // A pool whose acid would stand against water anywhere, as one dug through dry ground over water a block or two down, is no pool
        if (PoolContainment.touchesWater(fill, (x, y, z) -> level.getFluidState(new BlockPos(x, y, z)).is(net.minecraft.tags.FluidTags.WATER)))
            return overWater(rib, heights, wet, allowed, originX, originZ, fromX, fromZ, bearing, dirX, dirZ, seed);
        // From the bottom up, nearest the tip first on each level
        var tip = body.getLast();
        var laid = List.copyOf(body);
        fill.sort(Comparator.<BlockPos>comparingInt(BlockPos::getY).thenComparingDouble(pos -> pos.distSqr(tip)));
        dug.sort(Comparator.<BlockPos>comparingInt(pos -> -pos.getY()).thenComparingDouble(pos -> pos.distSqr(tip)));
        return new Tentacle(rib, Tentacle.Stage.GROWING, 0, laid, dug, fill);
    }

    /**
     * Where no dry pool will do: a cyst raised over open water, or with none, a tentacle that crawls a little way out and stops.
     */
    private static Tentacle overWater(int rib, int[] heights, boolean[] wet, java.util.function.IntPredicate allowed, int originX, int originZ, int fromX,
            int fromZ, double bearing, double dirX, double dirZ, long seed)
    {
        for (int turn : DIG_TURNS)
        {
            double angle = bearing + Math.toRadians(turn);
            int cx = fromX + (int) Math.round(-Math.sin(angle) * InvasionBalance.DIG_DISTANCE);
            int cz = fromZ + (int) Math.round(Math.cos(angle) * InvasionBalance.DIG_DISTANCE);
            var cyst = CystPlan.plan(heights, wet, SIZE, cx, cz, InvasionBalance.CYST_RADIUS, seed, allowed);
            if (cyst != null)
                return cyst(rib, cyst, heights, originX, originZ, fromX, fromZ, seed);
        }
        int toX = fromX + (int) Math.round(dirX * 6), toZ = fromZ + (int) Math.round(dirZ * 6);
        var body = toWorld(TentaclePath.path(heights, SIZE, fromX, fromZ, toX, toZ, seed), originX, originZ);
        return new Tentacle(rib, Tentacle.Stage.GROWING, 0, body, List.of(), List.of());
    }

    /**
     * A tentacle that crawls over the water to a cyst's rim, climbs it and hooks over it, its tip hanging over the acid it fills.
     */
    private static Tentacle cyst(int rib, CystPlan.Cyst cyst, int[] heights, int originX, int originZ, int fromX, int fromZ, long seed)
    {
        int wall = cyst.nearestWall(SIZE, fromX, fromZ);
        // The cell outside the rim it climbs from: the nearest beside that wall cell that isn't the cyst's
        int wallX = wall % SIZE, wallZ = wall / SIZE;
        int foot = wall;
        int footDistance = Integer.MAX_VALUE;
        for (int[] side : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } })
        {
            int cell = (wallX + side[0]) + (wallZ + side[1]) * SIZE;
            if (cyst.holds(cell))
                continue;
            int dx = wallX + side[0] - fromX, dz = wallZ + side[1] - fromZ;
            if (dx * dx + dz * dz < footDistance)
            {
                footDistance = dx * dx + dz * dz;
                foot = cell;
            }
        }
        var body = new java.util.LinkedHashSet<BlockPos>();
        for (var step : TentaclePath.path(heights, SIZE, fromX, fromZ, foot % SIZE, foot / SIZE, seed))
        {
            // It never crawls through the cyst it raises
            if (cyst.holds(step.x() + step.z() * SIZE))
                break;
            body.add(new BlockPos(originX + step.x(), step.y(), originZ + step.z()));
        }
        int top = cyst.level() + CystPlan.HEIGHT + 1;
        var climb = new BlockPos(originX + foot % SIZE, cyst.level(), originZ + foot / SIZE);
        for (int y = cyst.level() + 1; y <= top; y++)
            body.add(climb.atY(y));
        body.add(new BlockPos(originX + wallX, top, originZ + wallZ));
        int over = cyst.nearestInterior(SIZE, wallX, wallZ);
        body.add(new BlockPos(originX + over % SIZE, top, originZ + over / SIZE));

        var build = new ArrayList<BlockPos>();
        for (var block : cyst.build())
            build.add(new BlockPos(originX + block.x(), block.y(), originZ + block.z()));
        var fill = new ArrayList<BlockPos>();
        for (var block : cyst.fill())
            fill.add(new BlockPos(originX + block.x(), block.y(), originZ + block.z()));
        return new Tentacle(rib, Tentacle.Stage.GROWING, 0, List.copyOf(body), List.of(), fill, build);
    }

    /**
     * Whether a column's top lies on water: water or the raft laid on it, or anything resting on water just under it, as a rib's mound or a tentacle
     * laid over the sea.
     */
    static boolean wetTop(ServerLevel level, int x, int top, int z)
    {
        var pos = new BlockPos(x, top, z);
        var state = level.getBlockState(pos);
        if (BreachTethers.isWater(state) || state.is(InvasionContent.BREACH_BLOAT) || state.is(net.minecraft.world.level.block.Blocks.ICE))
            return true;
        return BreachTethers.isWater(level.getBlockState(pos.below()));
    }

    private static List<BlockPos> toWorld(List<TentaclePath.Step> steps, int originX, int originZ)
    {
        var world = new ArrayList<BlockPos>(steps.size());
        for (var step : steps)
            world.add(new BlockPos(originX + step.x(), step.y(), originZ + step.z()));
        return world;
    }

    /**
     * Columns other tentacles already dig, build or fill, so no two pools run together.
     *
     * @param replacing the index of a tentacle whose pool doesn't count, or -1
     */
    private static LongOpenHashSet claimed(Breach breach, int replacing)
    {
        var claimed = new LongOpenHashSet();
        var tentacles = breach.tentacles();
        for (int index = 0; index < tentacles.size(); index++)
        {
            if (index == replacing)
                continue;
            var tentacle = tentacles.get(index);
            for (var pos : tentacle.build())
                for (int dx = -1; dx <= 1; dx++)
                    for (int dz = -1; dz <= 1; dz++)
                        claimed.add(BlockPos.asLong(pos.getX() + dx, 0, pos.getZ() + dz));
            for (var pos : tentacle.fill())
                for (int dx = -1; dx <= 1; dx++)
                    for (int dz = -1; dz <= 1; dz++)
                        claimed.add(BlockPos.asLong(pos.getX() + dx, 0, pos.getZ() + dz));
            for (var pos : tentacle.dig())
                for (int dx = -1; dx <= 1; dx++)
                    for (int dz = -1; dz <= 1; dz++)
                        claimed.add(BlockPos.asLong(pos.getX() + dx, 0, pos.getZ() + dz));
        }
        return claimed;
    }
}
