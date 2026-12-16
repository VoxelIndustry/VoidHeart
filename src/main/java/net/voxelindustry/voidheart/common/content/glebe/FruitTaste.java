package net.voxelindustry.voidheart.common.content.glebe;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;
import org.jspecify.annotations.Nullable;

import java.util.Locale;

/**
 * What a Glebe Fruit keeps of the strain it was picked from, so fruit of strains alike stacks. A Nourishing strain's fruit steadies whoever eats it, so the
 * void takes hold of them more slowly for a while; grown on seep, it also draws a little of the void's hold out of them. Pure.
 */
public enum FruitTaste implements StringRepresentable
{
    /** A Nourishing strain's fruit. */
    STILL,
    /** A Nourishing strain's fruit, grown on seep. */
    DRAWN;

    public static final Codec<FruitTaste> CODEC = StringRepresentable.fromEnum(FruitTaste::values);

    /** The taste of fruit picked from this genome, or null for plain fruit. */
    public static @Nullable FruitTaste of(Genome genome)
    {
        if (genome.expressed(Locus.TEMPER) != Allele.NOURISHING)
            return null;
        return genome.expressed(Locus.FEED) == Allele.SEEP ? DRAWN : STILL;
    }

    /** Points of corruption eating it takes away at once. */
    public int drawsOff()
    {
        return this == DRAWN ? GlebeBalance.FRUIT_DRAWS_OFF : 0;
    }

    @Override
    public String getSerializedName()
    {
        return name().toLowerCase(Locale.ROOT);
    }
}
