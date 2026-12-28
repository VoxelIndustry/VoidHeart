package net.voxelindustry.voidheart.common.content.abomination.graven;

import net.voxelindustry.voidheart.common.content.abomination.FrameSize;
import net.voxelindustry.voidheart.common.content.research.Strain;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.GlyphRole;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.RuneBalance;
import net.voxelindustry.voidheart.common.content.rune.mark.MarkRules;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Locale;

/**
 * The rules of a Graven Hide, apart from the game: a creature eats Graven Marks as its maker does, one for a Small body, two for a Medium and three for a
 * Large, and pays each answer in its own flesh, never below a floor. What its marks weigh is held back from its maker's tolerance beside their own marks, so
 * a mark in a hide is a mark the maker's body can't carry.
 */
public final class HideRules
{
    /** Health an answer costs for each point of charge a rune of its weight would draw. */
    public static final float HEALTH_PER_CHARGE = 0.08F;

    /** A hide never pays an answer that would leave its creature below this share of its most health. */
    public static final float FLOOR_SHARE = 0.15F;

    /** Salt it takes to scour the newest mark from a hide, and how much the salt burns the creature. */
    public static final int   SCOUR_SALT = MarkRules.SCOUR_SALT;
    public static final float SCOUR_BURN = 6;

    public enum Refusal
    {
        /** The rune doesn't read on a body: blank, too large, or with no trigger the body offers. */
        UNREAD,
        /** A Heartbreak mark, which a creature with no second heart never sets off. */
        HEARTLESS,
        /** The hide already carries as many marks as its size allows. */
        NO_ROOM,
        /** With everything its maker already carries in their body and their creatures' hides, it is more than the maker bears. */
        TOO_HEAVY;

        public String key()
        {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    private HideRules()
    {
    }

    /** How many marks a hide of this size carries. */
    public static int room(FrameSize size)
    {
        return switch (size)
        {
            case SMALL -> 1;
            case MEDIUM -> 2;
            case LARGE -> 3;
        };
    }

    /**
     * Why this rune can't be graven into a hide of this size already carrying these, or null when it can.
     *
     * @param makerHeld       what the maker's own marks and every hide of their creatures weigh together now
     * @param makerAttunement the maker's attunement, whose tolerance bears all of it
     */
    public static @Nullable Refusal refusal(Rune rune, List<Rune> carried, FrameSize size, int makerHeld, int makerAttunement)
    {
        return refusal(rune, carried, room(size), makerHeld, makerAttunement);
    }

    /**
     * As {@link #refusal(Rune, List, FrameSize, int, int)}, for any creature that carries at most {@code room} marks, such as a tamed pet, whose owner
     * bears them as a maker does.
     */
    public static @Nullable Refusal refusal(Rune rune, List<Rune> carried, int room, int makerHeld, int makerAttunement)
    {
        if (!MarkRules.reads(rune))
            return Refusal.UNREAD;
        if (rune.single(GlyphRole.TRIGGER).orElse(null) == Glyph.HEARTBREAK)
            return Refusal.HEARTLESS;
        if (carried.size() >= room)
            return Refusal.NO_ROOM;
        if (makerHeld + rune.weight() > Strain.tolerance(makerAttunement))
            return Refusal.TOO_HEAVY;
        return null;
    }

    /** The health an answer of this mark costs its creature. */
    public static float price(Rune rune)
    {
        return RuneBalance.castCost(rune) * HEALTH_PER_CHARGE;
    }

    /** Whether a creature with this much health pays an answer of this mark without falling below the floor. */
    public static boolean affords(Rune rune, float health, float maxHealth)
    {
        return health - price(rune) >= maxHealth * FLOOR_SHARE;
    }
}
