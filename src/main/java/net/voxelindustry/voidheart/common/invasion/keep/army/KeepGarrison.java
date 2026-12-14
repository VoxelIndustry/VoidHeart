package net.voxelindustry.voidheart.common.invasion.keep.army;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import net.voxelindustry.voidheart.common.invasion.keep.KeepBalance;
import net.voxelindustry.voidheart.common.invasion.keep.KeepPlan;
import net.voxelindustry.voidheart.common.invasion.keep.KeepPost;
import net.voxelindustry.voidheart.common.invasion.keep.KeepStage;
import org.jspecify.annotations.Nullable;

/**
 * Who stands at each of a keep's posts and when: the troops of its army and the clergy of its halls, each manned as soon as the piece holding its post has
 * risen and its stage stands, and a post whose troop fell manned again a while later, one at a time. Pure, so it is unit tested; {@link KeepGarrisons} runs it.
 * <p>
 * A keep remembers each post as one number: {@link #NEVER} until first manned, {@link #MANNED} while its troop stands, or the game time it fell plus
 * {@link #FELL}.
 */
public final class KeepGarrison
{
    public static final long NEVER  = 0;
    public static final long MANNED = 1;
    public static final long FELL   = 2;

    /** Who may stand at a post. The clergy are the Fallen who already serve the void elsewhere. */
    public enum Troop
    {
        GUARD,
        HALLEBARDIER,
        KNIGHT,
        NOVICE,
        ADEPT,
        ELDER,
        BALLISTA,
        TURRET
    }

    /** Which of the clergy holds each of the keep's halls, from its ground floor up; the guards hold the rest. */
    private static final Troop[] KEEP_HALLS = { Troop.GUARD, Troop.NOVICE, Troop.GUARD, Troop.ADEPT, Troop.ELDER };

    private KeepGarrison()
    {
    }

    /** Who stands at a post of the plan, or null for one an engine stands at rather than a troop. */
    public static @Nullable Troop troop(KeepPlan plan, int index)
    {
        var post = plan.posts().get(index);
        return switch (post.kind())
        {
            case HALL -> post.piece() == 0 && !plan.isOutpost() ? KEEP_HALLS[Math.floorMod(post.y() / KeepPlan.LEVEL_PITCH, KEEP_HALLS.length)] : Troop.HALLEBARDIER;
            case SENTRY -> Troop.HALLEBARDIER;
            // The gatehouse's posts come in pairs, the one facing out a halberd and the one inside a shield; the inner wall's gate is all shields
            case GATE_GUARD -> post.stage() == KeepStage.CURTAIN && gatePair(plan, index) == 0 ? Troop.HALLEBARDIER : Troop.GUARD;
            case KNIGHT -> Troop.KNIGHT;
            case BALLISTA -> Troop.BALLISTA;
            case TURRET -> Troop.TURRET;
            case RAM, WYVERN_BAY -> null;
        };
    }

    /** Which of its pair a gatehouse post is, counted among the curtain's gate posts in the plan's order. */
    private static int gatePair(KeepPlan plan, int index)
    {
        int count = 0;
        for (int i = 0; i < index; i++)
        {
            var post = plan.posts().get(i);
            if (post.kind() == KeepPost.Kind.GATE_GUARD && post.stage() == KeepStage.CURTAIN)
                count++;
        }
        return count & 1;
    }

    /** The stage from which a post is manned: its own, and for a knight no earlier than the armaments. */
    public static KeepStage from(KeepPost post, Troop troop)
    {
        if (troop == Troop.KNIGHT && post.stage().compareTo(KeepStage.ARMAMENT) < 0)
            return KeepStage.ARMAMENT;
        return post.stage();
    }

    /** Whether a post may be manned at all: it holds a troop, its piece has risen and its stage stands. */
    public static boolean ready(KeepPlan plan, int index, int raised, KeepStage stage)
    {
        var troop = troop(plan, index);
        if (troop == null)
            return false;
        var post = plan.posts().get(index);
        return post.piece() < raised && stage.compareTo(from(post, troop)) >= 0;
    }

    /** What the keep remembers of a post, any it has no number for never manned. */
    public static long state(long[] garrison, int index)
    {
        return index < garrison.length ? garrison[index] : NEVER;
    }

    /**
     * The posts to man now: every ready post never manned, and of those whose troop fell long enough ago, the one that fell first, if the keep last manned
     * one again long enough ago.
     *
     * @param lastReman the game time a fallen post was last manned again
     */
    public static IntList toMan(KeepPlan plan, long[] garrison, int raised, KeepStage stage, long now, long lastReman)
    {
        var out = new IntArrayList();
        int oldest = -1;
        long oldestFell = Long.MAX_VALUE;
        for (int index = 0; index < plan.posts().size(); index++)
        {
            if (!ready(plan, index, raised, stage))
                continue;
            long state = state(garrison, index);
            if (state == NEVER)
                out.add(index);
            else if (state >= FELL)
            {
                long fell = state - FELL;
                if (now - fell >= KeepBalance.REMAN_TICKS && fell < oldestFell)
                {
                    oldest = index;
                    oldestFell = fell;
                }
            }
        }
        if (oldest >= 0 && now - lastReman >= KeepBalance.REMAN_GAP_TICKS)
            out.add(oldest);
        return out;
    }

    /** The number to remember for a post whose troop fell at a time. */
    public static long fell(long now)
    {
        return Math.max(0, now) + FELL;
    }
}
