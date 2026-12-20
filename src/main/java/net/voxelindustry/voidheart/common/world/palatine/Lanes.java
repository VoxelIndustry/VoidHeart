package net.voxelindustry.voidheart.common.world.palatine;

import java.util.ArrayList;
import java.util.List;

/**
 * The galleries of one row or column. Each row and column has at least one, so every well joins its row and its column. Galleries side by side keep a gap of void between their walls; stacked ones share a deck.
 */
public final class Lanes
{
    private static final long SALT = 0x6C616E65734C696EL;
    private static final int[] WIDTHS = { 24, 24, 32, 32, 32, 40, 40 };
    private static final int GAP = 8;
    private static final int ATTEMPTS = 24;
    private static final double STACKED = 0.3;

    private Lanes()
    {
    }

    public static List<Lane> of(long seed, Lane.Axis axis, int line)
    {
        var random = new PalatineRandom(seed, SALT, axis.ordinal(), line);
        int units = random.chance(0.2) ? 1 : random.chance(0.6) ? 2 : 3;
        var lanes = new ArrayList<Lane>();
        for (int unit = 0; unit < units; unit++)
        {
            for (int attempt = 0; attempt < ATTEMPTS; attempt++)
            {
                int width = WIDTHS[random.nextInt(WIDTHS.length)];
                int reach = Palatine.BAND - width / 2 - Palatine.WALL;
                int offset = random.between(-reach / 2, reach / 2) * 2;
                if (!fits(lanes, offset, width))
                    continue;
                if (random.chance(STACKED))
                {
                    int lower = random.between(2, 3);
                    int upper = random.between(2, 3);
                    int base = random.between(Palatine.MIN_STOREY, Palatine.MAX_STOREY - lower - upper);
                    lanes.add(new Lane(axis, line, lanes.size(), offset, width, lower, base, true));
                    lanes.add(new Lane(axis, line, lanes.size(), offset, width, upper, base + lower, true));
                }
                else
                {
                    int storeys = random.between(2, 4);
                    int base = random.between(Palatine.MIN_STOREY + 1, Palatine.MAX_STOREY - storeys - 1);
                    lanes.add(new Lane(axis, line, lanes.size(), offset, width, storeys, base, false));
                }
                break;
            }
        }
        return List.copyOf(lanes);
    }

    private static boolean fits(List<Lane> lanes, int offset, int width)
    {
        int min = offset - width / 2 - Palatine.WALL;
        int max = offset + width / 2 - 1 + Palatine.WALL;
        for (var lane : lanes)
        {
            int otherMin = lane.offset() - lane.width() / 2 - Palatine.WALL;
            int otherMax = lane.offset() + lane.width() / 2 - 1 + Palatine.WALL;
            if (max + GAP >= otherMin && min <= otherMax + GAP)
                return false;
        }
        return true;
    }

    /** The widest any of them reaches from the line, walls included. */
    public static int reach(List<Lane> lanes)
    {
        int reach = 0;
        for (var lane : lanes)
            reach = Math.max(reach, Math.max(Math.abs(lane.offset() - lane.width() / 2 - Palatine.WALL), Math.abs(lane.offset() + lane.width() / 2 - 1 + Palatine.WALL)));
        return reach;
    }
}
