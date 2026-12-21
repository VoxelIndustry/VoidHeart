package net.voxelindustry.voidheart.common.world.shores;

import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

/**
 * The Unraised's tombs in one dominion's escarpment: three to five, on both sides of the way and clear of it, of the borders and of each other, one or two of
 * them reached only from the crown. Their rock levels the land after the drove roads. Pure.
 */
public final class ShoresTombs implements ShoresStructure
{
    public static final int LEAST = 3;
    public static final int MOST  = 5;
    /** How far a tomb keeps from its dominion's borders, from the way's axis and from the next tomb. */
    static final int EDGE_CLEAR = 60;
    static final int AXIS_CLEAR = 50;
    static final int GAP        = 52;
    private static final int  ATTEMPTS  = 60;
    private static final long SALT      = 0x70_3B5_E5L;
    private static final long TOMB_SALT = 0x5A2C_0F1L;

    private final List<ShoresTomb> tombs = new ArrayList<>();

    ShoresTombs(ShoresPlan plan, int dominion)
    {
        var random = new SplittableRandom(plan.seed() ^ SALT ^ dominion * 0x9E37_79B9_7F4A_7C15L);
        int count = random.nextInt(LEAST, MOST + 1);
        // Those reached from the crown are sited first, on land nothing has taken yet
        int crowns = 1 + (count >= 4 ? random.nextInt(2) : 0);

        int west = VoidShores.dominionWest(dominion);
        int east = west + VoidShores.DOMINION_WIDTH;
        int axis = plan.citadelX(dominion);
        // Turn about from one side of the way to the other, so both have theirs
        int side = random.nextBoolean() ? 1 : -1;
        for (int index = 0; index < count; index++, side = -side)
        {
            int low = side < 0 ? west + EDGE_CLEAR : axis + AXIS_CLEAR;
            int high = side < 0 ? axis - AXIS_CLEAR : east - EDGE_CLEAR;
            if (high <= low)
                continue;
            for (int attempt = 0; attempt < ATTEMPTS; attempt++)
            {
                int x = random.nextInt(low, high + 1);
                boolean clear = true;
                for (var other : tombs)
                    clear &= Math.abs(other.x() - x) >= GAP;
                if (!clear)
                    continue;
                var approach = index < crowns ? ShoresTomb.Approach.CROWN : ShoresTomb.Approach.FOOT;
                var tomb = ShoresTomb.lay(plan, x, approach, plan.seed() ^ TOMB_SALT ^ x * 0x2545_F491L);
                if (tomb != null)
                {
                    tombs.add(tomb);
                    break;
                }
            }
        }
        tombs.sort((one, other) -> Integer.compare(one.x(), other.x()));
    }

    public List<ShoresTomb> tombs()
    {
        return tombs;
    }

    private @Nullable ShoresTomb near(int x, int z)
    {
        for (var tomb : tombs)
        {
            if (tomb.covers(x, z))
                return tomb;
        }
        return null;
    }

    /** The tomb whose box holds a place, or null. */
    public @Nullable ShoresTomb holding(double x, double y, double z)
    {
        for (var tomb : tombs)
        {
            int[] box = tomb.bounds();
            if (x >= box[0] && x < box[3] + 1 && y >= box[1] && y < box[4] + 1 && z >= box[2] && z < box[5] + 1)
                return tomb;
        }
        return null;
    }

    @Override
    public int groundTop(int x, int z, int top)
    {
        var tomb = near(x, z);
        return tomb == null ? top : tomb.groundTop(x, z, top);
    }

    @Override
    public ShoresBuild at(int x, int y, int z, int land)
    {
        var tomb = near(x, z);
        return tomb == null ? ShoresBuild.EMPTY : tomb.at(x, y, z);
    }

    @Override
    public int @Nullable [] builtSpan(int x, int z)
    {
        var tomb = near(x, z);
        return tomb == null ? null : tomb.builtSpan(x, z);
    }

    @Override
    public boolean sealed(int x, int z)
    {
        return false;
    }
}
