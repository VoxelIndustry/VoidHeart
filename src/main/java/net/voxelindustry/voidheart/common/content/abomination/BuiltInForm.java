package net.voxelindustry.voidheart.common.content.abomination;

import java.util.Locale;

/**
 * The mod's own forms, which {@link FrameForm} stands in front of. Flesh regenerates and burns, Earth is slow, mends slowly, hits hard and gives way to
 * magic, and Metal is slow, never mends on its own and shrugs off blows. Code tells them apart through {@link FrameForm#kind()}.
 */
public enum BuiltInForm
{
    FLESH,
    EARTH,
    METAL;

    public String getSerializedName()
    {
        return name().toLowerCase(Locale.ROOT);
    }
}
