package net.voxelindustry.voidheart.common.content.abomination;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/**
 * What a body is made to do, set by one stop at the making and never changed. Its parts decide how well it does it.
 */
public enum Calling implements StringRepresentable
{
    /** Follows its maker and fights beside them. */
    COMPANION(true),
    /** Keeps to a chime and fights what comes near it. */
    GUARDIAN(true),
    /** Keeps to a chime and works around it. */
    LABOURER(true),
    /** Carries riders, and follows its maker when none sits on it. */
    MOUNT(true),
    /** Fights in its maker's wars and nowhere else. The organ writes its score and never makes one, which a line of stations does. */
    SOLDIER(true);

    public static final Codec<Calling> CODEC = StringRepresentable.fromEnum(Calling::values);

    private final boolean built;

    Calling(boolean built)
    {
        this.built = built;
    }

    /** Whether the organ offers it yet. */
    public boolean built()
    {
        return built;
    }

    @Override
    public String getSerializedName()
    {
        return name().toLowerCase(Locale.ROOT);
    }
}
