package net.voxelindustry.voidheart.common.invasion;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * What the harvest's front does to a column: everything standing on the land, trees, plants, builds and the flesh grown over it, is eaten away, and the
 * land's top two blocks are left as harvested ground, dry and grey for good. Where water lies, its top turns to bile and what is under it is left. It
 * never takes a block entity, an unbreakable block, or what the breach itself raised, its ribs, spire, core, tentacles, arteries and towers; and a ward
 * keeps a column from it, as it does from the flesh. Doing a column already harvested changes nothing.
 */
public final class HarvestStrip
{
    // How deep the harvested ground goes, and how far down a column it looks for the land under what stands on it
    public static final int DEPTH    = 2;
    private static final int MAX_SCAN = 48;

    private HarvestStrip()
    {
    }

    /**
     * @return how many blocks it changed
     */
    public static int column(ServerLevel level, int x, int z)
    {
        int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
        if (top < level.getMinY() || FleshBlocks.warded(level, x, top, z))
            return 0;
        var chunks = level.getChunkSource();
        // The land as the world made it, so a tall build is eaten down to it rather than taken for the ground
        int land = chunks.getGenerator().getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level, chunks.randomState()) - 1;
        int bottom = Math.max(level.getMinY(), Math.min(land, top) - MAX_SCAN);
        var cursor = new BlockPos.MutableBlockPos(x, top, z);
        int changed = 0;
        int ground = 0;
        for (int y = top; y >= bottom && ground < DEPTH; y--)
        {
            cursor.setY(y);
            var state = level.getBlockState(cursor);
            if (state.isAir())
                continue;
            // Water's top turns to bile, and the harvest goes no deeper there
            if (state.getFluidState().is(FluidTags.WATER))
            {
                if (state.getFluidState().isSource() && state.is(Blocks.WATER))
                {
                    level.setBlock(cursor, InvasionContent.BREACH_ACID.defaultBlockState(), 3);
                    changed++;
                }
                break;
            }
            // Bile is water turned before, at any height: the harvest stops there as it did at the water, so a column done twice changes nothing.
            // The breach's own digestion pools lie inside the ring the front starts from (HarvestRing.START), so no bile it meets is one
            if (state.is(InvasionContent.BREACH_ACID))
                break;
            if (spared(level, cursor, state))
            {
                // Standing on the land, what is spared shelters nothing: the ground under it is still the land's
                continue;
            }
            boolean onLand = y <= land && state.isCollisionShapeFullBlock(level, cursor);
            if (onLand)
            {
                if (!state.is(InvasionContent.HARVESTED_GROUND))
                {
                    level.setBlock(cursor, InvasionContent.HARVESTED_GROUND.defaultBlockState(), 3);
                    changed++;
                }
                ground++;
                continue;
            }
            // Whatever stands over the land, or the land's loose cover, is eaten
            if (!state.is(InvasionContent.HARVESTED_GROUND))
            {
                level.setBlock(cursor, state.getFluidState().isEmpty() ? Blocks.AIR.defaultBlockState() : state.getFluidState().createLegacyBlock(), 3);
                changed++;
            }
        }
        return changed;
    }

    /**
     * What the harvest leaves standing: block entities, the unbreakable, its own bile, and what the breach raised.
     */
    static boolean spared(ServerLevel level, BlockPos pos, BlockState state)
    {
        if (state.hasBlockEntity() || state.getDestroySpeed(level, pos) < 0)
            return true;
        if (state.is(InvasionContent.BREACH_ACID) || state.is(InvasionContent.BREACH_ARTERY) || state.is(InvasionContent.BREACH_CAPILLARY))
            return true;
        return state.is(InvasionContent.RIB_BONE) || state.is(InvasionContent.RIB_SINEW) || state.is(InvasionContent.BREACH_CORE)
               || state.is(InvasionContent.BREACH_TENTACLE) || state.is(InvasionContent.FLESH_NEXUS);
    }
}
