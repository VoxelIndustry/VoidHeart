package net.voxelindustry.voidheart.common.content.abomination;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/**
 * Where a companion or mount keeps, rung in turn on a Tending Bell while sneaking. A guardian or labourer keeps to its chime instead.
 */
public enum MovementStance implements StringRepresentable
{
    /** Keeps by its maker, or the mate it is lent to. */
    FOLLOW,
    /** Holds still where it was told, and fights nothing. */
    STAY,
    /** Roams near where it was told, and fights there as its combat stance has it. */
    WANDER;

    public static final Codec<MovementStance> CODEC = StringRepresentable.fromEnum(MovementStance::values);

    public MovementStance next()
    {
        return values()[(ordinal() + 1) % values().length];
    }

    @Override
    public String getSerializedName()
    {
        return name().toLowerCase(Locale.ROOT);
    }
}
