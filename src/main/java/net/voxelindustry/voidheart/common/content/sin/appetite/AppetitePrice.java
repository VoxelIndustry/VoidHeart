package net.voxelindustry.voidheart.common.content.sin.appetite;

import net.minecraft.util.StringRepresentable;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

/**
 * What a Ravenous tool asks in return on entering each ring of upgrades, for as long as it carries them.
 */
public enum AppetitePrice implements StringRepresentable
{
    CHEWING_CARRIES(1),
    PICKY_EATER(2),
    IT_EATS_YOU(3);

    private final int ring;

    AppetitePrice(int ring)
    {
        this.ring = ring;
    }

    public int ring()
    {
        return ring;
    }

    public static Optional<AppetitePrice> ofRing(int ring)
    {
        return Arrays.stream(values()).filter(price -> price.ring == ring).findFirst();
    }

    public String translationKey()
    {
        return "voidheart.appetite.price." + getSerializedName();
    }

    @Override
    public String getSerializedName()
    {
        return name().toLowerCase(Locale.ROOT);
    }
}
