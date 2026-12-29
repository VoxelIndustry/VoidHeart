package net.voxelindustry.voidheart.common.invasion.overgrowth;

import java.util.List;

/** What a garden of three lineages says to whoever is near, and which line comes next. Pure, so it is unit tested. */
final class GardenVoice
{
    static final List<String> LINES = List.of("near", "step", "yard", "neighbours", "sleep", "quiet");

    private GardenVoice()
    {
    }

    static String key(int line)
    {
        return "voidheart.overgrowth.voice." + LINES.get(line);
    }

    /**
     * The line said next, never the one said last.
     *
     * @param last   the line said last, or below 0 for none
     * @param rolled any number
     */
    static int next(int last, int rolled)
    {
        if (last < 0)
            return Math.floorMod(rolled, LINES.size());
        return (last + 1 + Math.floorMod(rolled, LINES.size() - 1)) % LINES.size();
    }
}
