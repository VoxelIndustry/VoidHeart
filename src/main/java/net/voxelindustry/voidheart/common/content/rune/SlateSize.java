package net.voxelindustry.voidheart.common.content.rune;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/**
 * How large a rune can be. Each size is a square grid, unlocked by its own research.
 */
public enum SlateSize implements StringRepresentable
{
    LESSER(3),
    GREATER(4),
    SUPREME(5);

    public static final Codec<SlateSize> CODEC = StringRepresentable.fromEnum(SlateSize::values);

    private final int grid;

    SlateSize(int grid)
    {
        this.grid = grid;
    }

    public int grid()
    {
        return grid;
    }

    public boolean fitsWithin(SlateSize largest)
    {
        return ordinal() <= largest.ordinal();
    }

    @Override
    public String getSerializedName()
    {
        return name().toLowerCase(Locale.ROOT);
    }
}
