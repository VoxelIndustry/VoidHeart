package net.voxelindustry.voidheart.common.content.glebe;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.voxelindustry.voidheart.common.content.allicium.AlliciumBundleTile;
import net.voxelindustry.voidheart.common.content.allicium.AlliciumShade;
import net.voxelindustry.voidheart.common.content.crystal.BundleSize;

/**
 * Files a ripe Shade cell's dark in its level's {@link AlliciumShade.Sources} on both sides, as a small allicium bundle's, and takes it out once the cell
 * is picked, unripe or gone. It goes by the block alone, heard as it changes ({@code MixinLevelChunkGlebeShade}) and read as chunks load and unload, so
 * cells carry no block entity, which machines, labourers and the breach would take for a chest. Only one Shade cell in about four casts it, on a fixed
 * scatter, since every source is read for each lit vertex near it and a glebe holds hundreds of cells; their dark overlaps to cover the rest.
 */
public final class GlebeShade
{
    private GlebeShade()
    {
    }

    /** Whether a cell at that block is a Shade strain's on the scatter, which casts its dark once ripe. */
    public static boolean carries(BlockPos pos, BlockState state)
    {
        return shadeCell(state) && onScatter(pos.getX(), pos.getY(), pos.getZ());
    }

    private static boolean shadeCell(BlockState state)
    {
        return state.getBlock() instanceof GlebeCellBlock && state.getValue(GlebeCellBlock.YIELD) == Allele.of(Locus.YIELD).indexOf(Allele.SHADE);
    }

    private static boolean ripeShade(BlockState state)
    {
        return shadeCell(state) && state.getValue(GlebeCellBlock.STAGE) == 2;
    }

    private static boolean onScatter(int x, int y, int z)
    {
        return Mth.positiveModulo(x * 3 + y * 5 + z * 7, 4) == 0;
    }

    /** A block changed in a loaded chunk, on either side. */
    public static void changed(Level level, BlockPos pos, BlockState old, BlockState now)
    {
        boolean was = ripeShade(old);
        boolean is = ripeShade(now);
        if (was == is || !onScatter(pos.getX(), pos.getY(), pos.getZ()))
            return;
        if (is)
            file(level, pos.getX(), pos.getY(), pos.getZ());
        else
            unfile(level, pos.getX(), pos.getY(), pos.getZ());
    }

    public static void chunkLoaded(Level level, LevelChunk chunk)
    {
        scan(level, chunk, true);
    }

    public static void chunkUnloaded(Level level, LevelChunk chunk)
    {
        scan(level, chunk, false);
    }

    private static void scan(Level level, LevelChunk chunk, boolean load)
    {
        if (!(level instanceof AlliciumShade.Holder))
            return;
        var sections = chunk.getSections();
        int baseX = chunk.getPos().getMinBlockX();
        int baseZ = chunk.getPos().getMinBlockZ();
        for (int index = 0; index < sections.length; index++)
        {
            var section = sections[index];
            if (section.hasOnlyAir() || !section.getStates().maybeHas(GlebeShade::ripeShade))
                continue;
            int baseY = SectionPos.sectionToBlockCoord(chunk.getSectionYFromSectionIndex(index));
            for (int y = 0; y < 16; y++)
                for (int z = 0; z < 16; z++)
                    for (int x = 0; x < 16; x++)
                    {
                        if (!onScatter(baseX + x, baseY + y, baseZ + z) || !ripeShade(section.getBlockState(x, y, z)))
                            continue;
                        if (load)
                            file(level, baseX + x, baseY + y, baseZ + z);
                        else
                            unfile(level, baseX + x, baseY + y, baseZ + z);
                    }
        }
    }

    private static void file(Level level, int x, int y, int z)
    {
        if (!(level instanceof AlliciumShade.Holder holder))
            return;
        var sections = holder.voidheart$alliciumSources().add(new AlliciumShade.Source(x, y, z, BundleSize.SMALL));
        if (level.isClientSide())
            AlliciumBundleTile.clientRedraw.accept(level, sections);
    }

    private static void unfile(Level level, int x, int y, int z)
    {
        if (!(level instanceof AlliciumShade.Holder holder))
            return;
        var sections = holder.voidheart$alliciumSources().remove(x, y, z);
        if (sections != null && level.isClientSide())
            AlliciumBundleTile.clientRedraw.accept(level, sections);
    }
}
