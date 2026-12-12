package net.voxelindustry.voidheart.common.content.abomination;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/**
 * How readily a creature fights, rung in turn on a Tending Bell. A guardian starts Aggressive, the others Defensive, which is how each fought before the
 * bell.
 */
public enum CombatStance implements StringRepresentable
{
    /** Goes after monsters unbidden: a guardian or labourer those in its ring, a follower those it sees near whom it keeps by. */
    AGGRESSIVE,
    /** Fights what strikes it, its maker, their mates or their creatures, and what its maker strikes. */
    DEFENSIVE,
    /** Never fights, even struck. */
    PASSIVE;

    public static final Codec<CombatStance> CODEC = StringRepresentable.fromEnum(CombatStance::values);

    /** The stance a newly made creature of this calling starts in. */
    public static CombatStance of(Calling calling)
    {
        return calling == Calling.GUARDIAN ? AGGRESSIVE : DEFENSIVE;
    }

    public CombatStance next()
    {
        return values()[(ordinal() + 1) % values().length];
    }

    @Override
    public String getSerializedName()
    {
        return name().toLowerCase(Locale.ROOT);
    }
}
