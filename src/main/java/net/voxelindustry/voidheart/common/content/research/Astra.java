package net.voxelindustry.voidheart.common.content.research;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;

import static net.voxelindustry.voidheart.common.content.research.AstraBalance.*;

/**
 * A constellation's astra on the star's face, which works the insights fed to it into breakthroughs of that constellation alone. Each breakthrough asks
 * more insights than the last, and the more it worked through lately the faster it works: its heat, which fades once it has nothing left to work.
 * Pure, so the server settles it and the client plays it forward between snapshots alike.
 *
 * @param fed    insights fed and not yet worked
 * @param poured insights already worked into the next breakthrough
 * @param made   breakthroughs it has made so far, which set the price of the next
 * @param held   breakthroughs made and not yet spent on a research
 * @param heat   insights worked through lately, fading by half every {@link AstraBalance#HEAT_HALF_LIFE} seconds
 */
public record Astra(double fed, double poured, int made, int held, double heat)
{
    public static final Astra COLD = new Astra(0, 0, 0, 0, 0);

    /** Seconds settled in one piece while it works, short enough that its heat climbing as it works comes out near the same however the time is split. */
    static final double STEP_SECONDS = 0.25;
    private static final double FINISHED = 1E-6;

    public static final Codec<Astra> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.DOUBLE.optionalFieldOf("fed", 0D).forGetter(Astra::fed),
            Codec.DOUBLE.optionalFieldOf("poured", 0D).forGetter(Astra::poured),
            Codec.INT.optionalFieldOf("made", 0).forGetter(Astra::made),
            Codec.INT.optionalFieldOf("held", 0).forGetter(Astra::held),
            Codec.DOUBLE.optionalFieldOf("heat", 0D).forGetter(Astra::heat)
    ).apply(instance, Astra::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, Astra> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.DOUBLE, Astra::fed,
            ByteBufCodecs.DOUBLE, Astra::poured,
            ByteBufCodecs.VAR_INT, Astra::made,
            ByteBufCodecs.VAR_INT, Astra::held,
            ByteBufCodecs.DOUBLE, Astra::heat,
            Astra::new);

    /** How an astra burns, as its look and its tooltip tell, never as a figure. */
    public enum Burn implements StringRepresentable
    {
        COLD,
        KINDLED,
        ABLAZE;

        @Override
        public String getSerializedName()
        {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    /** Insights the breakthrough after this many asks. */
    public static double costOf(int made)
    {
        return FIRST_COST + COST_STEP * made;
    }

    /** Insights an astra this hot works through in a second. */
    public static double rateAt(double heat)
    {
        double warmth = Math.max(0, heat);
        return BASE_RATE * (1 + BURN_MAX * warmth / (warmth + BURN_HALF));
    }

    /** What the next breakthrough asks in all. */
    public double nextCost()
    {
        return costOf(made);
    }

    /** From 0 to 1, how far the next breakthrough is. */
    public double progress()
    {
        return Math.clamp(poured / nextCost(), 0, 1);
    }

    /** Insights it works through in a second now. */
    public double rate()
    {
        return rateAt(heat);
    }

    public Burn burn()
    {
        return heat >= ABLAZE_HEAT ? Burn.ABLAZE : heat >= KINDLED_HEAT ? Burn.KINDLED : Burn.COLD;
    }

    /** Whether it has insights left to work. */
    public boolean working()
    {
        return fed > FINISHED;
    }

    /** Insights fed and not yet worked that the next breakthrough still lacks, so a feed of that many makes it once they are worked. */
    public int lacking()
    {
        return (int) Math.max(0, Math.ceil(nextCost() - poured - fed - FINISHED));
    }

    public Astra fed(int insights)
    {
        return new Astra(fed + Math.max(0, insights), poured, made, held, heat);
    }

    /** Insights waiting whole on its orbit, which can still be taken back: all it was fed but what is left of the one bitten into. */
    public int waiting()
    {
        return (int) Math.floor(fed + FINISHED);
    }

    /** Gives back up to this many insights still waiting whole on its orbit. */
    public Astra withdrawn(int insights)
    {
        return new Astra(fed - Math.min(Math.max(0, insights), waiting()), poured, made, held, heat);
    }

    /** Spends breakthroughs on a research, which the caller has checked it holds. */
    public Astra spend(int breakthroughs)
    {
        return new Astra(fed, poured, made, Math.max(0, held - breakthroughs), heat);
    }

    /** The astra after this many seconds: it works what it was fed, growing hotter as it does, and cools once it has nothing left. */
    public Astra advance(double seconds)
    {
        if (seconds <= 0)
            return this;

        double fed = this.fed;
        double poured = this.poured;
        int made = this.made;
        int held = this.held;
        double heat = this.heat;
        double left = seconds;
        while (left > FINISHED && fed > FINISHED)
        {
            double step = Math.min(STEP_SECONDS, left);
            double worked = Math.min(fed, rateAt(heat) * step);
            heat = cool(heat, step) + worked;
            fed -= worked;
            poured += worked;
            while (poured >= costOf(made) - FINISHED)
            {
                poured = Math.max(0, poured - costOf(made));
                made++;
                held++;
            }
            left -= step;
        }
        if (fed <= FINISHED)
            fed = 0;
        return new Astra(fed, poured, made, held, cool(heat, Math.max(0, left)));
    }

    private static double cool(double heat, double seconds)
    {
        return heat * Math.pow(0.5, seconds / HEAT_HALF_LIFE);
    }
}
