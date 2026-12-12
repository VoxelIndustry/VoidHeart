package net.voxelindustry.voidheart.common.content.abomination;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/**
 * What a frame is made of. Flesh regenerates and burns, Earth is slow, mends slowly, hits hard and gives way to magic, and Metal is slow, never mends on its
 * own and shrugs off blows. A making draws the form's own essence through the organ.
 */
public enum FrameForm implements StringRepresentable
{
    FLESH,
    EARTH,
    METAL;

    public static final Codec<FrameForm> CODEC = StringRepresentable.fromEnum(FrameForm::values);

    @Override
    public String getSerializedName()
    {
        return name().toLowerCase(Locale.ROOT);
    }
}
