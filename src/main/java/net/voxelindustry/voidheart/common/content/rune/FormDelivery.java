package net.voxelindustry.voidheart.common.content.rune;

import org.jspecify.annotations.Nullable;

/**
 * How a form carries its rune: aimed, let go, foreseen, rehearsed and laid out on a face. Each is one of the mod's own forms, whose machinery it names, and
 * every form has one, an addon's included, so code asks a form's delivery rather than which form it is. Elements tell forms apart by their delivery too.
 */
public enum FormDelivery
{
    /** Laid on what the user reaches by hand. */
    TOUCH,
    /** A bolt flying to what it strikes. */
    BOLT,
    /** A line striking all along it at once. */
    BEAM,
    /** A leap from creature to creature. */
    CHAIN,
    /** A spread over everything round a point. */
    BURST,
    /** A Burst whose throat drags everything it lands on inward. */
    GULLET,
    /** A field lying on the ground, pulsing on what stands inside. */
    WARD;

    /** Its name in translation keys, as its form's. */
    public String key()
    {
        return name().toLowerCase(java.util.Locale.ROOT);
    }

    static @Nullable FormDelivery of(BuiltInGlyph kind)
    {
        return switch (kind)
        {
            case TOUCH -> TOUCH;
            case BOLT -> BOLT;
            case BEAM -> BEAM;
            case CHAIN -> CHAIN;
            case BURST -> BURST;
            case GULLET -> GULLET;
            case WARD -> WARD;
            default -> null;
        };
    }
}
