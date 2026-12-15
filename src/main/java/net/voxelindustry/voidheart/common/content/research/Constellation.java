package net.voxelindustry.voidheart.common.content.research;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/**
 * What a research is about: making and gathering, useful devices, the repository itself, going elsewhere, what waits in the void, the ley script runes are
 * graved in, the creatures made at the organ, or the strains bred and set on the ground.
 */
public enum Constellation implements StringRepresentable
{
    RITES,
    ARTIFICES,
    ARCHIVE,
    TRAVEL,
    DEITIES,
    RUNES,
    ABOMINATIONS,
    GLEBE;

    public static final Codec<Constellation> CODEC = StringRepresentable.fromEnum(Constellation::values);

    @Override
    public String getSerializedName()
    {
        return name().toLowerCase(Locale.ROOT);
    }

    public String nameKey()
    {
        return "voidheart.research.constellation." + getSerializedName();
    }
}
