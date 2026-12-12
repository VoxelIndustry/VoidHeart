package net.voxelindustry.voidheart.common.content.abomination.organ;

import net.minecraft.util.StringRepresentable;
import net.voxelindustry.voidheart.common.content.abomination.AbominationBalance;
import net.voxelindustry.voidheart.common.content.abomination.BloodTier;

import java.util.Locale;

/**
 * The bottled blood standing in an organ's font. A font holds one blood at a time, a bottle's draughts at once, and gives it up a draught at a time
 * to the making the hymn plays, or a bottle at a time to an empty bottle.
 */
public enum FontBlood implements StringRepresentable
{
    EMPTY,
    QUICKENED,
    ICHOR;

    @Override
    public String getSerializedName()
    {
        return name().toLowerCase(Locale.ROOT);
    }

    /** The blood a making drawing on this font is made with: the maker's own when it stands empty. */
    public BloodTier tier()
    {
        return switch (this)
        {
            case EMPTY -> BloodTier.MAKER;
            case QUICKENED -> BloodTier.QUICKENED;
            case ICHOR -> BloodTier.ICHOR;
        };
    }

    /** The font blood a bottle of this tier pours, or null for the maker's own, which is never bottled. */
    public static FontBlood of(BloodTier tier)
    {
        return switch (tier)
        {
            case MAKER -> EMPTY;
            case QUICKENED -> QUICKENED;
            case ICHOR -> ICHOR;
        };
    }

    /** Whether a bottle of this blood can be poured into a font holding {@code held} draughts of {@code standing}. */
    public static boolean canPour(FontBlood standing, int held, BloodTier bottle)
    {
        if (bottle == BloodTier.MAKER)
            return false;
        boolean same = standing == EMPTY || held <= 0 || standing == of(bottle);
        return same && held + AbominationBalance.BOTTLE_DRAUGHTS <= AbominationBalance.FONT_DRAUGHTS;
    }

    /** Whether only dregs stand in the font, too few to fill a bottle; a bottle then pours them away. */
    public static boolean dregs(FontBlood standing, int held)
    {
        return standing != EMPTY && held > 0 && held < AbominationBalance.BOTTLE_DRAUGHTS;
    }

    /** Whether an empty bottle can be filled from a font holding {@code held} draughts of {@code standing}. */
    public static boolean canFill(FontBlood standing, int held)
    {
        return standing != EMPTY && held >= AbominationBalance.BOTTLE_DRAUGHTS;
    }

    /**
     * The draughts of a making's blood the font holds for it: whatever stands in it when that is the making's blood, none of any other, and no limit on
     * the maker's own, which is bled rather than poured.
     */
    public static int heldFor(BloodTier making, FontBlood standing, int held)
    {
        if (making == BloodTier.MAKER)
            return Integer.MAX_VALUE;
        return standing == of(making) ? held : 0;
    }
}
