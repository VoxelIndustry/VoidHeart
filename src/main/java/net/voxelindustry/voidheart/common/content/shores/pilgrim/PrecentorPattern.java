package net.voxelindustry.voidheart.common.content.shores.pilgrim;

import net.voxelindustry.voidheart.common.world.shores.ShoresPilgrim;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.SplittableRandom;

/**
 * The Precentor's pattern. It takes up the other pilgrims' moves, its echoes, cueing each with its staff and doing it itself: the Weeper's tears and its
 * veil of blood, the Ferryman's oar and its current, the Almoner's coins and the Thurifer's hymn, leaving out what needs their halls' lamps, stones or
 * drifts. Each fight it calls them in an order of its own: two at first, alternating, four from its second step, never the same twice running, and at its
 * last all six, two at once from two pilgrims. Its moves are one echo or two packed into a byte.
 */
public final class PrecentorPattern
{
    /** The other pilgrims' moves it takes up, each with whose it is. */
    public enum Echo
    {
        WEEP(ShoresPilgrim.WEEPER),
        VEIL(ShoresPilgrim.WEEPER),
        OAR(ShoresPilgrim.FERRYMAN),
        CURRENT(ShoresPilgrim.FERRYMAN),
        FLING(ShoresPilgrim.ALMONER),
        HYMN(ShoresPilgrim.THURIFER);

        private static final Echo[] VALUES = values();

        private final ShoresPilgrim whose;

        Echo(ShoresPilgrim whose)
        {
            this.whose = whose;
        }

        public ShoresPilgrim whose()
        {
            return whose;
        }
    }

    /** How many of its echoes are in play at each step of its pattern. */
    private static final int[] IN_PLAY = { 2, 4, Echo.VALUES.length };
    /** The step from which it does two at once. */
    public static final int    MIXED_FROM = PilgrimRunes.STEPS - 1;
    /** The step each of two echoes done at once is done at, so two together are no harder than its second step's one. */
    public static final int    MIXED_STEP = 1;
    /** How many bits of a move each echo takes. */
    private static final int   BITS = 3;
    private static final int   MASK = (1 << BITS) - 1;

    private PrecentorPattern()
    {
    }

    /** The order it calls its echoes in for a fight, the first two always two pilgrims'. */
    public static List<Echo> order(long seed)
    {
        var order = new ArrayList<>(List.of(Echo.VALUES));
        Collections.shuffle(order, new Random(seed));
        if (order.get(0).whose() == order.get(1).whose())
        {
            for (int i = 2; i < order.size(); i++)
            {
                if (order.get(i).whose() != order.get(0).whose())
                {
                    Collections.swap(order, 1, i);
                    break;
                }
            }
        }
        return order;
    }

    /** How many of its order are in play at a step of its pattern. */
    public static int inPlay(int step)
    {
        return IN_PLAY[Math.clamp(step, 0, IN_PLAY.length - 1)];
    }

    /**
     * Its next move at a step of its pattern, after the last: at first the other of its first two, then any of the four in play but the last, then two at
     * once, from two pilgrims and never the same two running.
     */
    public static byte pick(List<Echo> order, int step, byte last, long roll)
    {
        var random = new SplittableRandom(roll);
        var lastFirst = first(last);
        if (step < MIXED_FROM)
        {
            var pool = order.subList(0, inPlay(step));
            if (step == 0)
                return encode(lastFirst == pool.get(0) ? pool.get(1) : pool.get(0), null);
            var choices = new ArrayList<>(pool);
            choices.remove(lastFirst);
            return encode(choices.get(random.nextInt(choices.size())), null);
        }
        var pairs = new ArrayList<Echo[]>();
        for (int a = 0; a < order.size(); a++)
        {
            for (int b = a + 1; b < order.size(); b++)
            {
                var one = order.get(a);
                var other = order.get(b);
                if (one.whose() == other.whose() || one == lastFirst && other == second(last) || other == lastFirst && one == second(last))
                    continue;
                pairs.add(new Echo[] { one, other });
            }
        }
        var pair = pairs.get(random.nextInt(pairs.size()));
        return encode(pair[0], pair[1]);
    }

    /** One echo, or two done at once, packed into a move. */
    public static byte encode(Echo first, @Nullable Echo second)
    {
        return (byte) (first.ordinal() + 1 | (second == null ? 0 : second.ordinal() + 1) << BITS);
    }

    /** The echo a move does, or the first of two, or null for none. */
    public static @Nullable Echo first(byte move)
    {
        return echo(move & MASK);
    }

    /** The second echo a move does at once with the first, or null if it does one. */
    public static @Nullable Echo second(byte move)
    {
        return echo(move >> BITS & MASK);
    }

    /** Whether a move does an echo. */
    public static boolean does(byte move, Echo echo)
    {
        return first(move) == echo || second(move) == echo;
    }

    private static @Nullable Echo echo(int packed)
    {
        return packed >= 1 && packed <= Echo.VALUES.length ? Echo.VALUES[packed - 1] : null;
    }

    /** The step of its pattern the echoes of a move are done at, at its own step. */
    public static int echoStep(byte move, int step)
    {
        return second(move) != null ? MIXED_STEP : step;
    }
}
