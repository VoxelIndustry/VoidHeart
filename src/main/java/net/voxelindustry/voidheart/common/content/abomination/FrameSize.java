package net.voxelindustry.voidheart.common.content.abomination;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/**
 * How large a frame is. It sets how many parts the body holds, how many ranks of pipes the organ needs to make it, how long its hymn plays and how much it
 * takes to fill.
 */
public enum FrameSize implements StringRepresentable
{
    SMALL(3, 1),
    MEDIUM(5, 2),
    LARGE(7, 3);

    public static final Codec<FrameSize> CODEC = StringRepresentable.fromEnum(FrameSize::values);

    private final int slots;
    private final int ranks;

    FrameSize(int slots, int ranks)
    {
        this.slots = slots;
        this.ranks = ranks;
    }

    /** How many parts a body of this size holds. */
    public int slots()
    {
        return slots;
    }

    /** How many ranks of pipes the organ needs to make a body of this size. */
    public int ranks()
    {
        return ranks;
    }

    @Override
    public String getSerializedName()
    {
        return name().toLowerCase(Locale.ROOT);
    }
}
