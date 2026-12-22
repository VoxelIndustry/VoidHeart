package net.voxelindustry.voidheart.common.content.glebe;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;
import org.jspecify.annotations.Nullable;

import java.util.Locale;

/**
 * What a Glebe Fruit keeps of the strain it was picked from, so fruit of strains alike stacks. A Nourishing strain's fruit steadies whoever eats it, so the
 * void takes hold of them more slowly for a while; grown on seep, it also draws a little of the void's hold out of them. A harsh strain's is never eaten:
 * thrown, it does what its temper does where it lands ({@link FruitBursts}). Pure.
 */
public enum FruitTaste implements StringRepresentable
{
    /** A Nourishing strain's fruit. */
    STILL,
    /** A Nourishing strain's fruit, grown on seep. */
    DRAWN,
    /** A Thorned strain's, bursting into thorns. */
    BARBED,
    /** A Snaring strain's, spreading runners over the ground. */
    CLINGING,
    /** A Soporific strain's, letting out a low cloud of spores. */
    DROWSY,
    /** A Hungry strain's, lying open as bait. */
    GAPING;

    public static final Codec<FruitTaste> CODEC = StringRepresentable.fromEnum(FruitTaste::values);

    /** The taste of fruit picked from this genome, or null for plain fruit. */
    public static @Nullable FruitTaste of(Genome genome)
    {
        return switch (genome.expressed(Locus.TEMPER).kind())
        {
            case NOURISHING -> genome.expressed(Locus.FEED) == Allele.SEEP ? DRAWN : STILL;
            case THORNED -> BARBED;
            case SNARING -> CLINGING;
            case SOPORIFIC -> DROWSY;
            case HUNGRY -> GAPING;
            case null, default -> null;
        };
    }

    /** The temper it was picked from. */
    public Allele temper()
    {
        return switch (this)
        {
            case STILL, DRAWN -> Allele.NOURISHING;
            case BARBED -> Allele.THORNED;
            case CLINGING -> Allele.SNARING;
            case DROWSY -> Allele.SOPORIFIC;
            case GAPING -> Allele.HUNGRY;
        };
    }

    /** Whether it is thrown rather than eaten. */
    public boolean thrown()
    {
        return this != STILL && this != DRAWN;
    }

    /** Ticks before its thrower may throw another that rests with it: any that bursts, or another bait, so that one lies out at a time. */
    public int restTicks()
    {
        return !thrown() ? 0 : this == GAPING ? GlebeBalance.BAIT_REST_TICKS : GlebeBalance.FRUIT_REST_TICKS;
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
