package net.voxelindustry.voidheart.common.content.abomination;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/**
 * A tuning stop pulled at the organ, reshaping the whole body rather than adding to it.
 */
public enum OrganStop implements StringRepresentable
{
    /** Larger and tougher, slower, and costlier in blood. */
    BULK,
    /** Quicker and frailer. */
    HASTE,
    /** Hits harder, and strays from its maker to chase foes. */
    FEROCITY,
    /** Sees and hears farther, and wakes sooner to a threat. */
    VIGIL;

    public static final Codec<OrganStop> CODEC = StringRepresentable.fromEnum(OrganStop::values);

    @Override
    public String getSerializedName()
    {
        return name().toLowerCase(Locale.ROOT);
    }
}
