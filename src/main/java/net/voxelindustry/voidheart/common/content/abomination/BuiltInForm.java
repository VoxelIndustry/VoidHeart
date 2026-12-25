package net.voxelindustry.voidheart.common.content.abomination;

import java.util.Locale;

/**
 * The mod's own forms, which {@link FrameForm} stands in front of. Flesh regenerates and burns, Earth is slow, mends slowly, hits hard and gives way to
 * magic, Metal is slow, never mends on its own and shrugs off blows, and Wraith mends and strikes slowly but slips out of the way of a blow now and then
 * and goes through walls, see {@link net.voxelindustry.voidheart.common.content.abomination.wraith.WraithBody}. Code tells them apart through
 * {@link FrameForm#kind()}.
 */
public enum BuiltInForm
{
    FLESH,
    EARTH,
    METAL,
    WRAITH;

    public String getSerializedName()
    {
        return name().toLowerCase(Locale.ROOT);
    }
}
