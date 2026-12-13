package net.voxelindustry.voidheart.client.render.oculus;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.util.ARGB;
import net.minecraft.world.level.ChunkPos;
import net.voxelindustry.voidheart.common.content.crystal.CradleBalance;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * A recorded place cut down to a grid of columns for a Reverse Field Fold's globe: per cell, the height and colour of the highest block the Oculus would
 * colour. Asked of the server through {@link OculusMemories} as a table's memory is, and worked out again only as more of its land arrives.
 */
public final class FoldMiniature
{
    /** Cells across the recorded disc. */
    public static final int CELLS = 24;

    /**
     * @param tops   per cell, row by row along z, the y of the top of the highest coloured block, or {@link Integer#MIN_VALUE} where none or outside the disc
     * @param colors per cell, that block's colour, opaque
     */
    public record Relief(BlockPos center, int surface, int[] tops, int[] colors)
    {
        public boolean filled(int x, int z)
        {
            return tops[z * CELLS + x] != Integer.MIN_VALUE;
        }

        public int top(int x, int z)
        {
            return tops[z * CELLS + x];
        }

        public int color(int x, int z)
        {
            return colors[z * CELLS + x];
        }
    }

    private record Cached(int chunks, Relief relief)
    {
    }

    private static final Map<UUID, Cached> CACHE = new HashMap<>();

    private FoldMiniature()
    {
    }

    /**
     * The relief of a recording, asking the server for it the first time on behalf of the fold at that position. Main thread only.
     *
     * @return nothing until the recording's header arrives, or when the server no longer has it
     */
    public static @Nullable Relief get(UUID recording, BlockPos fold)
    {
        // On the Oculus's own clock, which OculusMemories forgets and asks again by, never the level's
        var memory = OculusMemories.get(recording, fold, OculusRenderer.ticks());
        if (memory == null || !memory.found())
        {
            CACHE.remove(recording);
            return null;
        }
        var cached = CACHE.get(recording);
        int chunks = memory.sections().size();
        if (cached != null && cached.chunks() == chunks && cached.relief().center().equals(memory.center()))
            return cached.relief();
        var relief = sample(memory);
        CACHE.put(recording, new Cached(chunks, relief));
        return relief;
    }

    private static Relief sample(OculusMemories.Memory memory)
    {
        int radius = CradleBalance.RECORD_RADIUS;
        double cellSize = (radius * 2 + 1) / (double) CELLS;
        var tops = new int[CELLS * CELLS];
        var colors = new int[CELLS * CELLS];
        java.util.Arrays.fill(tops, Integer.MIN_VALUE);

        var center = memory.center();
        for (int cellZ = 0; cellZ < CELLS; cellZ++)
        {
            for (int cellX = 0; cellX < CELLS; cellX++)
            {
                int x = center.getX() - radius + (int) Math.floor((cellX + 0.5) * cellSize);
                int z = center.getZ() - radius + (int) Math.floor((cellZ + 0.5) * cellSize);
                if (!memory.recordsColumn(x, z))
                    continue;
                var sections = memory.sections().get(ChunkPos.pack(SectionPos.blockToSectionCoord(x), SectionPos.blockToSectionCoord(z)));
                if (sections == null)
                    continue;
                for (int y = memory.top() - 1; y >= memory.bottom(); y--)
                {
                    var section = sections[SectionPos.blockToSectionCoord(y) - memory.minSection()];
                    if (section == null || section.hasOnlyAir())
                    {
                        // Skip the rest of an empty section at once
                        y = SectionPos.sectionToBlockCoord(SectionPos.blockToSectionCoord(y));
                        continue;
                    }
                    var state = section.getBlockState(x & 15, y & 15, z & 15);
                    if (state.isAir())
                        continue;
                    OculusPalette.ensure(section.getStates());
                    var entry = OculusPalette.get(state);
                    if (!entry.filled())
                        continue;
                    int index = cellZ * CELLS + cellX;
                    tops[index] = y + 1;
                    colors[index] = ARGB.opaque(entry.tint() == null ? entry.color() : ARGB.multiply(entry.color(), entry.tint().color(state)));
                    break;
                }
            }
        }
        return new Relief(center, memory.surface(), tops, colors);
    }

    public static void clear()
    {
        CACHE.clear();
    }
}
