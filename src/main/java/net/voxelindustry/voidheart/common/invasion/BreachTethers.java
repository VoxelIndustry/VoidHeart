package net.voxelindustry.voidheart.common.invasion;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What a breach over water stands on. Its core rests on a raft heart at the water's top, and a tether of sinew runs straight down from under the heart,
 * and from under each rib's mound, to the sea floor, so nothing of it floats. A tether is part of what it holds up: it can't be mined, and a rib's falls
 * with the rib and rises again with it. Over land there is no water under them, so none is laid.
 */
public final class BreachTethers
{
    // A tether's columns round the one under its middle, so it reads as a trunk rather than a thread
    private static final int[][] SPREAD = { { 0, 0 }, { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } };

    private BreachTethers()
    {
    }

    /**
     * Whether a block is water a tether or raft may take the place of: still or flowing water, or the plants and bubbles that stand in it.
     */
    public static boolean isWater(BlockState state)
    {
        return state.getFluidState().is(FluidTags.WATER) && (state.is(Blocks.WATER) || state.canBeReplaced() || state.is(Blocks.BUBBLE_COLUMN)
                || state.is(Blocks.KELP) || state.is(Blocks.KELP_PLANT) || state.is(Blocks.SEAGRASS) || state.is(Blocks.TALL_SEAGRASS));
    }

    /**
     * Whether a raft over this block floats on water, so mining it leaves water behind.
     */
    public static boolean floatsOn(BlockState below)
    {
        return below.getFluidState().is(FluidTags.WATER) || below.is(InvasionContent.BREACH_BLOAT) || below.is(InvasionContent.RIB_SINEW);
    }

    /**
     * The raft heart under the core and the tether under it, wherever water lies there.
     *
     * @return how many blocks were laid
     */
    public static int layCore(ServerLevel level, BlockPos core)
    {
        int laid = 0;
        int reach = Mth.ceil(RaftFront.HEART);
        var cursor = new BlockPos.MutableBlockPos();
        for (int dx = -reach; dx <= reach; dx++)
        {
            for (int dz = -reach; dz <= reach; dz++)
            {
                if (dx * dx + dz * dz > RaftFront.HEART * RaftFront.HEART)
                    continue;
                cursor.set(core.getX() + dx, core.getY() - 1, core.getZ() + dz);
                if (level.isLoaded(cursor) && isWater(level.getBlockState(cursor))
                        && FleshBlocks.replace(level, cursor, BreachFleshBlock.at(InvasionContent.BREACH_BLOAT.defaultBlockState(), cursor)))
                    laid++;
            }
        }
        for (var spread : SPREAD)
            laid += layColumn(level, core.offset(spread[0], -2, spread[1]));
        return laid;
    }

    /**
     * The tether under a rib's mound, wherever water lies under it.
     *
     * @return how many blocks were laid
     */
    public static int layRib(ServerLevel level, Breach breach, int rib)
    {
        var root = RibPlan.root(rib, breach.yaw(), breach.seed());
        int laid = 0;
        for (var spread : SPREAD)
            laid += layColumn(level, breach.core().offset(root[0] + spread[0], -2, root[1] + spread[1]));
        return laid;
    }

    /**
     * A fallen rib's tether gives way to the water again.
     *
     * @return how many blocks went
     */
    public static int dropRib(ServerLevel level, Breach breach, int rib)
    {
        var root = RibPlan.root(rib, breach.yaw(), breach.seed());
        int gone = 0;
        for (var spread : SPREAD)
        {
            var cursor = breach.core().offset(root[0] + spread[0], -2, root[1] + spread[1]).mutable();
            while (cursor.getY() >= level.getMinY() && level.isLoaded(cursor) && level.getBlockState(cursor).is(InvasionContent.RIB_SINEW))
            {
                level.setBlock(cursor, Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
                cursor.move(0, -1, 0);
                gone++;
            }
        }
        return gone;
    }

    /**
     * Every tether its breach should have: under its core, under each rib standing, and under the rib rising or regrowing once any of it is laid.
     *
     * @return how many blocks were laid
     */
    public static int layAll(ServerLevel level, Breach breach)
    {
        int laid = layCore(level, breach.core());
        for (int rib = 0; rib < breach.ribs(); rib++)
            if (!breach.siege().isBroken(rib))
                laid += layRib(level, breach, rib);
        if (breach.ribs() < InvasionBalance.RIBS && breach.ribBlocks() > 0)
            laid += layRib(level, breach, breach.ribs());
        // A broken rib partway regrown, whose tether would only be laid as its first block rose
        int regrowing = BreachClosing.firstBroken(breach.ribs(), breach.siege().brokenMask());
        if (regrowing >= 0 && breach.siege().regrowBlocks() > 0)
            laid += layRib(level, breach, regrowing);
        return laid;
    }

    /**
     * The tether under a buoy nexus, from the water under it down to the sea floor.
     *
     * @return how many blocks were laid
     */
    public static int layUnder(ServerLevel level, BlockPos top)
    {
        return layColumn(level, top.below());
    }

    /**
     * Sinew from a block down through the water under it, stopping at the first thing that isn't water.
     */
    private static int layColumn(ServerLevel level, BlockPos from)
    {
        int laid = 0;
        var cursor = from.mutable();
        while (cursor.getY() >= level.getMinY() && level.isLoaded(cursor) && isWater(level.getBlockState(cursor)))
        {
            level.setBlock(cursor, InvasionContent.RIB_SINEW.defaultBlockState(), Block.UPDATE_ALL);
            cursor.move(0, -1, 0);
            laid++;
        }
        return laid;
    }
}
