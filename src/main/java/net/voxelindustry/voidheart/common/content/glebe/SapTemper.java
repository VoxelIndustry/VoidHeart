package net.voxelindustry.voidheart.common.content.glebe;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;
import org.jspecify.annotations.Nullable;

import java.util.Locale;

/**
 * What Glebe Sap keeps of the strain it was drawn from, so sap of strains alike stacks: its temper, which some oils are brewed for. An Inert strain's sap
 * keeps nothing, as sap drawn before it kept any. Pure.
 */
public enum SapTemper implements StringRepresentable
{
    SNARING(Allele.SNARING),
    THORNED(Allele.THORNED),
    SOPORIFIC(Allele.SOPORIFIC),
    NOURISHING(Allele.NOURISHING),
    HUNGRY(Allele.HUNGRY);

    public static final Codec<SapTemper> CODEC = StringRepresentable.fromEnum(SapTemper::values);

    private final Allele allele;

    SapTemper(Allele allele)
    {
        this.allele = allele;
    }

    /** What sap drawn from this genome keeps, or null for plain sap. */
    public static @Nullable SapTemper of(Genome genome)
    {
        var expressed = genome.expressed(Locus.TEMPER);
        for (var temper : values())
            if (temper.allele == expressed)
                return temper;
        return null;
    }

    @Override
    public String getSerializedName()
    {
        return name().toLowerCase(Locale.ROOT);
    }
}
