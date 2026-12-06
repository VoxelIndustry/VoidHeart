package net.voxelindustry.voidheart.common.ley.anchor;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.voxelindustry.voidheart.common.block.StateProperties;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;

/**
 * Lays an {@link AnchorPlaza} into the ground round a newly built Old Anchor. Only the ground the world made is paved, never what a
 * player or a structure built, and cells more than a block above or below the anchor's foot are left to the slope.
 */
final class AnchorPlazaWriter
{
    private static final int MAX_STEP = 1;
    /** A minute of players nearby, far more than passing through while the plaza's chunks load, far less than building anything. */
    private static final long LIVED_IN_TICKS = 1200;

    private AnchorPlazaWriter()
    {
    }

    /**
     * Whether every chunk the plaza touches is loaded, so it is laid whole.
     */
    static boolean loaded(ServerLevel level, OldAnchor anchor)
    {
        for (int cx = (anchor.x() - AnchorPlaza.RADIUS) >> 4; cx <= (anchor.x() + AnchorPlaza.RADIUS) >> 4; cx++)
        {
            for (int cz = (anchor.z() - AnchorPlaza.RADIUS) >> 4; cz <= (anchor.z() + AnchorPlaza.RADIUS) >> 4; cz++)
            {
                if (!level.hasChunk(cx, cz))
                    return false;
            }
        }
        return true;
    }

    /**
     * Whether players have spent long enough round the plaza to have built there. Ground looks the same whoever laid it, so land that
     * players have lived in keeps whatever is on it and the anchor stands bare.
     */
    static boolean livedIn(ServerLevel level, OldAnchor anchor)
    {
        for (int cx = (anchor.x() - AnchorPlaza.RADIUS) >> 4; cx <= (anchor.x() + AnchorPlaza.RADIUS) >> 4; cx++)
        {
            for (int cz = (anchor.z() - AnchorPlaza.RADIUS) >> 4; cz <= (anchor.z() + AnchorPlaza.RADIUS) >> 4; cz++)
            {
                if (level.getChunk(cx, cz).getInhabitedTime() > LIVED_IN_TICKS)
                    return true;
            }
        }
        return false;
    }

    /**
     * @param foot the ground block the anchor's lower half stands on
     */
    static void lay(ServerLevel level, OldAnchor anchor, BlockPos foot)
    {
        if (livedIn(level, anchor))
            return;
        for (var cell : AnchorPlaza.plan(anchor.nodeId()))
        {
            int x = anchor.x() + cell.dx();
            int z = anchor.z() + cell.dz();
            var ground = cell.dx() == 0 && cell.dz() == 0 ? foot : groundAt(level, x, z);
            if (Math.abs(ground.getY() - foot.getY()) > MAX_STEP || !isNatural(level.getBlockState(ground)))
                continue;

            level.setBlock(ground, paving(cell.paving()), Block.UPDATE_ALL);
            if (cell.dx() != 0 || cell.dz() != 0)
                clearPlant(level, ground.above());
            for (int y = 1; y <= cell.stump(); y++)
            {
                var pos = ground.above(y);
                if (!level.getBlockState(pos).isAir())
                    break;
                level.setBlock(pos, VoidHeartBlocks.VOID_MONOLITH.defaultBlockState()
                        .setValue(StateProperties.BROKEN, true)
                        .setValue(StateProperties.DOWN, y > 1)
                        .setValue(StateProperties.UP, y < cell.stump()), Block.UPDATE_ALL);
            }
        }
    }

    /**
     * The top block of a column's ground, under any snow lying on it.
     */
    static BlockPos groundAt(ServerLevel level, int x, int z)
    {
        var pos = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1, z);
        return level.getBlockState(pos).is(Blocks.SNOW) ? pos.below() : pos;
    }

    private static BlockState paving(AnchorPlaza.Paving paving)
    {
        return switch (paving)
        {
            case POLISHED -> VoidHeartBlocks.VOIDSTONE_POLISHED.defaultBlockState();
            case BRICKS -> VoidHeartBlocks.VOIDSTONE_BRICKS.defaultBlockState();
            case CRACKED -> VoidHeartBlocks.VOIDSTONE_BRICKS_CRACKED.defaultBlockState();
            case PLAIN -> VoidHeartBlocks.VOIDSTONE.defaultBlockState();
        };
    }

    private static void clearPlant(ServerLevel level, BlockPos pos)
    {
        var state = level.getBlockState(pos);
        if (!state.isAir() && state.canBeReplaced() && state.getFluidState().isEmpty())
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
    }

    private static boolean isNatural(BlockState state)
    {
        return state.is(BlockTags.SUBSTRATE_OVERWORLD) || state.is(BlockTags.SAND) || state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(BlockTags.TERRACOTTA)
               || state.is(Blocks.GRAVEL) || state.is(Blocks.SNOW_BLOCK) || state.is(Blocks.CLAY);
    }
}
