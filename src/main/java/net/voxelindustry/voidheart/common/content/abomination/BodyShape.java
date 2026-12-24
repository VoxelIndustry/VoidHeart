package net.voxelindustry.voidheart.common.content.abomination;

import com.mojang.serialization.Codec;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/**
 * How a body stands, set by the organ's shape plate whatever its frame and never changed.
 */
public enum BodyShape implements StringRepresentable
{
    /** Low on its legs, its head before it. */
    BEAST,
    /** Upright on two legs, frailer, with hands to hold a weapon, a shield or a bow, see {@link BipedArms}. */
    BIPED;

    public static final Codec<BodyShape> CODEC = StringRepresentable.fromEnum(BodyShape::values);

    @Override
    public String getSerializedName()
    {
        return name().toLowerCase(Locale.ROOT);
    }

    /** A design's calling as its lines name it, an upright body's said to be one. */
    public static Component roleOf(AbominationDesign design)
    {
        var calling = Component.translatable("voidheart.abomination.calling." + design.calling().getSerializedName());
        return design.biped() ? Component.translatable("voidheart.abomination.upright", calling) : calling;
    }
}
