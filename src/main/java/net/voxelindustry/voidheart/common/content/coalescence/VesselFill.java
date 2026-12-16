package net.voxelindustry.voidheart.common.content.coalescence;

import net.minecraft.resources.Identifier;
import net.minecraft.util.StringRepresentable;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * What a Boundless Vessel holds: nothing yet, or one essence pressed into matter. The colours are the ones the essences show elsewhere, for the vessel's core
 * and the press's lens.
 */
public enum VesselFill implements StringRepresentable
{
    EMPTY("empty", 0xFFE173),
    STILLNESS("stillness", 0x7FB8FF),
    FIERY("fiery", 0xFF8A3D),
    SUFFERING("suffering", 0xC0182F),
    CONTRAVOID("contravoid", 0xE9DDFF),
    VOID("void", 0x7A4FE0),
    OFFERING("offering", 0xE8C46A);

    private final String name;
    private final int    color;

    VesselFill(String name, int color)
    {
        this.name = name;
        this.color = color;
    }

    /** The fill an essence coalesces into, or null for one that has none, or for no essence. */
    public static @Nullable VesselFill of(@Nullable Identifier essence)
    {
        if (essence == null || !essence.getNamespace().equals(MODID))
            return null;
        return Arrays.stream(values()).filter(fill -> fill != EMPTY && fill.name.equals(essence.getPath())).findFirst().orElse(null);
    }

    public int color()
    {
        return color;
    }

    @Override
    public String getSerializedName()
    {
        return name;
    }
}
