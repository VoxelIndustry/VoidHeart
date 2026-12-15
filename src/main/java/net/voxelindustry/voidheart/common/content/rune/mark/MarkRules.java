package net.voxelindustry.voidheart.common.content.rune.mark;

import net.voxelindustry.voidheart.common.content.research.Strain;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.RuneBalance;
import net.voxelindustry.voidheart.common.content.rune.RuneCarrier;
import net.voxelindustry.voidheart.common.content.rune.RuneEffects;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Locale;

/**
 * The rules of Graven Marks, apart from the game: one mark for each graft taken, each a Lesser rune that reads on the body, all of them together no heavier
 * than the body bears on its own. A mark is paid in hunger, which the Vein already makes gnaw less in the void.
 */
public final class MarkRules
{
    /** One mark for each graft past the heart: the Vein, the Marrow, the second heart and the Skin. */
    public static final int MOST = Strain.MAX_ATTUNEMENT - 1;

    /** Food exhaustion a mark's answer costs for each point of charge a rune of its weight would draw; 4 exhaustion is one food point. */
    public static final float EXHAUSTION_PER_CHARGE = 0.08F;

    /** Salt it takes to scour a mark away at the altar, and how much the salt burns. */
    public static final int   SCOUR_SALT   = 4;
    public static final float SCOUR_BURN   = 4;

    public enum Refusal
    {
        /** The rune doesn't read on the body: blank, too large, or with no trigger the body offers. */
        UNREAD,
        /** Every graft already carries a mark. */
        NO_ROOM,
        /** With the marks already carried, it is more than the body bears. */
        TOO_HEAVY;

        public String key()
        {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    private MarkRules()
    {
    }

    /**
     * How many marks a body at this attunement carries: none on the heart alone, then one for each graft.
     */
    public static int room(int attunement)
    {
        return Math.clamp(attunement - 1, 0, MOST);
    }

    /**
     * Why this rune can't be taken as a mark by a body carrying these, or null when it can. Only the body's own tolerance counts, never Meat Proxies,
     * since a mark is carried for good.
     */
    public static @Nullable Refusal refusal(Rune rune, List<Rune> carried, int attunement)
    {
        return refusal(rune, carried, 0, attunement);
    }

    /**
     * As {@link #refusal(Rune, List, int)}, with {@code held} more weight already graven into the hides of the body's creatures, which its tolerance bears too.
     */
    public static @Nullable Refusal refusal(Rune rune, List<Rune> carried, int held, int attunement)
    {
        if (!reads(rune))
            return Refusal.UNREAD;
        if (carried.size() >= room(attunement))
            return Refusal.NO_ROOM;
        if (weight(carried) + held + rune.weight() > Strain.tolerance(attunement))
            return Refusal.TOO_HEAVY;
        return null;
    }

    public static boolean reads(Rune rune)
    {
        return RuneEffects.resolve(rune, RuneCarrier.BODY) != null;
    }

    /**
     * What the marks weigh together, held back from the strain every other rune may use.
     */
    public static int weight(List<Rune> marks)
    {
        return marks.stream().mapToInt(Rune::weight).sum();
    }

    /**
     * Whether the body still bears its marks. A mark that fit when it was taken always does, unless attunement was taken back.
     */
    public static boolean borne(List<Rune> marks, int attunement)
    {
        return borne(marks, 0, attunement);
    }

    /**
     * As {@link #borne(List, int)}, with {@code held} more weight graven into the hides of the body's creatures.
     */
    public static boolean borne(List<Rune> marks, int held, int attunement)
    {
        return weight(marks) + held <= Strain.tolerance(attunement);
    }

    /**
     * The food exhaustion an answer of this mark costs, before the Vein's own hunger.
     */
    public static float exhaustion(Rune rune)
    {
        return RuneBalance.castCost(rune) * EXHAUSTION_PER_CHARGE;
    }
}
