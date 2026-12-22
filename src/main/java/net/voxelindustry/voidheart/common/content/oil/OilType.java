package net.voxelindustry.voidheart.common.content.oil;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;
import net.voxelindustry.voidheart.common.content.mob.DragoonAdaptation;

import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/**
 * What a weapon is coated with, and which kind of damage its hits count as for those adapting to them. An oil of no kind leaves its hits counting as the
 * weapon's own.
 */
public enum OilType implements StringRepresentable
{
    // Enough swings for a whole fight with a Dragoon, misses included
    SEARING(DragoonAdaptation.Kind.FIRE, 48, 0xFF8A3D),
    CONCUSSIVE(DragoonAdaptation.Kind.BLUNT, 48, 0xC2A272),
    ARCANE(DragoonAdaptation.Kind.MAGIC, 48, 0x5E8BFF),
    KERNACIAN(DragoonAdaptation.Kind.KERNACIAN, 48, 0x9B5CF6),
    // Brewed from a Snaring glebe's sap: it roots what it strikes, and adds no kind of its own to teach the Dragoon
    ROOTING(null, 48, 0x8FA34A),
    // Of a Thorned strain's sap and a Soporific one's, likewise of no kind
    BARBED(null, 48, 0xC8A98A),
    LULLING(null, 48, 0xA79FDC);

    public static final Codec<OilType> CODEC = StringRepresentable.fromEnum(OilType::values);

    private final @Nullable DragoonAdaptation.Kind kind;
    private final int                    charges;
    private final int                    color;

    OilType(@Nullable DragoonAdaptation.Kind kind, int charges, int color)
    {
        this.kind = kind;
        this.charges = charges;
        this.color = color;
    }

    public @Nullable DragoonAdaptation.Kind kind()
    {
        return kind;
    }

    /**
     * Hits a fresh coating lasts.
     */
    public int charges()
    {
        return charges;
    }

    public int color()
    {
        return color;
    }

    public String nameKey()
    {
        return "voidheart.oil." + getSerializedName();
    }

    @Override
    public String getSerializedName()
    {
        return name().toLowerCase(Locale.ROOT);
    }
}
