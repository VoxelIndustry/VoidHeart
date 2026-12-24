package net.voxelindustry.voidheart.common.content.glebe;

import net.minecraft.util.StringRepresentable;
import org.jspecify.annotations.Nullable;

import java.util.Locale;

/** What a Trellis blooms with while a bower stands round it: its canopy's temper, whose colour the flowers take. */
public enum BowerBloom implements StringRepresentable
{
    NONE(null),
    HUNGRY(Allele.HUNGRY),
    SOPORIFIC(Allele.SOPORIFIC),
    NOURISHING(Allele.NOURISHING),
    THORNED(Allele.THORNED);

    public final @Nullable Allele temper;

    BowerBloom(@Nullable Allele temper)
    {
        this.temper = temper;
    }

    public static BowerBloom of(@Nullable Bower bower)
    {
        if (bower != null)
            for (var bloom : values())
                if (bloom.temper == bower.temper)
                    return bloom;
        return NONE;
    }

    @Override
    public String getSerializedName()
    {
        return name().toLowerCase(Locale.ROOT);
    }
}
