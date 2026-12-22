package net.voxelindustry.voidheart.common.content.glebe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import org.jspecify.annotations.Nullable;

/**
 * An Armed strain growing in a pot: what was cut, how many strikes it has left and whether it was cut from a great plant. It never spreads, and is only
 * filled again from a glebe of its own strain. Pure, and unit tested.
 */
public record PottedCutting(Genome genome, int strikes, boolean great)
{
    public static final Codec<PottedCutting> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            GlebeCodecs.GENOME.fieldOf("genome").forGetter(PottedCutting::genome),
            Codec.INT.fieldOf("strikes").forGetter(PottedCutting::strikes),
            Codec.BOOL.optionalFieldOf("great", false).forGetter(PottedCutting::great)
    ).apply(instance, PottedCutting::new));

    /** Why a pot won't take a cutting from a head. */
    public enum Refusal
    {
        OTHER_STRAIN, FULL, GREATER
    }

    public PottedCutting
    {
        strikes = Math.clamp(strikes, 0, GlebeBalance.POT_STRIKES);
    }

    /** Why a pot holding this, or nothing, refuses a head, or null when it takes it: strikes of one strain never mix with another's, nor great ones with lesser. */
    public static @Nullable Refusal refusal(@Nullable PottedCutting held, Genome head, boolean great)
    {
        if (held == null || held.spent())
            return null;
        if (!held.sameStrain(head))
            return Refusal.OTHER_STRAIN;
        if (held.great != great)
            return great ? null : Refusal.GREATER;
        return held.full() ? Refusal.FULL : null;
    }

    /** What a pot that takes a head then holds: a few more strikes, or from a great plant all it has room for. */
    public static PottedCutting taking(@Nullable PottedCutting held, Genome head, boolean great)
    {
        int had = held == null || held.spent() || great ? 0 : held.strikes;
        return new PottedCutting(head, great ? GlebeBalance.POT_STRIKES : had + GlebeBalance.POT_STRIKES_PER_HEAD, great);
    }

    /** Whether a head is of the strain it holds, by what shows in a strike: habit, temper and feed. */
    public boolean sameStrain(Genome head)
    {
        return head.expressed(Locus.HABIT) == habit() && head.expressed(Locus.TEMPER) == genome.expressed(Locus.TEMPER) && head.expressed(Locus.FEED) == feed();
    }

    public boolean spent()
    {
        return strikes == 0;
    }

    public boolean full()
    {
        return strikes == GlebeBalance.POT_STRIKES;
    }

    public Allele habit()
    {
        return genome.expressed(Locus.HABIT);
    }

    public Allele feed()
    {
        return genome.expressed(Locus.FEED);
    }

    /** Whether it wins strikes back from creatures dying near it, rather than striking faster where it is fed. */
    public boolean feedsOnDeaths()
    {
        return feed() == Allele.CARRION;
    }

    /** What its head does, or null for a strain that isn't Armed, which no pot takes. */
    public @Nullable HeadStrike strike()
    {
        return HeadStrike.of(genome, great);
    }

    /** It with so many strikes more, or fewer. */
    public PottedCutting changed(int by)
    {
        return new PottedCutting(genome, strikes + by, great);
    }

    public PottedCutting emptied()
    {
        return new PottedCutting(genome, 0, great);
    }
}
