package net.voxelindustry.voidheart.common.content.star;

import net.minecraft.util.StringRepresentable;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import org.jspecify.annotations.Nullable;

import java.util.Locale;

/**
 * What a star is read by, each pulled one way and the other by a pair of opposed essences: its heat shows as its colour, its weight as its size and its
 * voice as its surface.
 */
public enum StarTrait implements StringRepresentable
{
    HEAT("hot", "cold"),
    WEIGHT("dense", "swollen"),
    VOICE("raging", "serene");

    /** A pull an essence has on a star: on which trait, which way, and how many times as hard as the plain essences. */
    public record Pull(StarTrait trait, int way, int strength)
    {
    }

    private final String high;
    private final String low;

    StarTrait(String high, String low)
    {
        this.high = high;
        this.low = low;
    }

    /** The pull of an essence, or null for one no star takes, an addon's included. */
    public static @Nullable Pull of(EssenceType type)
    {
        if (type == EssenceRegistry.FIERY)
            return new Pull(HEAT, 1, 1);
        if (type == EssenceRegistry.STILLNESS)
            return new Pull(HEAT, -1, 1);
        if (type == EssenceRegistry.CONTRAVOID)
            return new Pull(WEIGHT, 1, StarBalance.CONTRAVOID_STRENGTH);
        if (type == EssenceRegistry.VOID)
            return new Pull(WEIGHT, -1, 1);
        if (type == EssenceRegistry.SUFFERING)
            return new Pull(VOICE, 1, 1);
        if (type == EssenceRegistry.OFFERING)
            return new Pull(VOICE, -1, 1);
        return null;
    }

    /** What a star far out this way is called. */
    public String word(int way)
    {
        return way > 0 ? high : low;
    }

    @Override
    public String getSerializedName()
    {
        return name().toLowerCase(Locale.ROOT);
    }
}
