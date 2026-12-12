package net.voxelindustry.voidheart.common.content.abomination;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/**
 * The life force poured into a frame. The maker's own blood is bled into the font as the hymn plays and only fills a Small frame; richer bloods come bottled
 * from the athanor. A richer blood holds more parts and makes a stronger body.
 */
public enum BloodTier implements StringRepresentable
{
    MAKER,
    QUICKENED,
    ICHOR;

    public static final Codec<BloodTier> CODEC = StringRepresentable.fromEnum(BloodTier::values);

    @Override
    public String getSerializedName()
    {
        return name().toLowerCase(Locale.ROOT);
    }
}
