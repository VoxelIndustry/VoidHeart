package net.voxelindustry.voidheart.common.content.star;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.voxelindustry.voidheart.common.content.sin.Sin;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * One star, hung in a void of its own that nobody enters: a seed kindled by an unbroken beam, then a star that never goes out, bred by the essences and
 * sins it is fed. Pure, told the time by whoever asks, so it is unit tested and goes on by itself while nothing near it is loaded.
 * <p>
 * Each pair of opposed essences pulls one {@link StarTrait}, and pulling one lets the other two slacken, so a star far out in all three is fed on all
 * three together. Fed faster than it swallows it trembles, then flares. What is drawn from it is its brilliance, which comes back by itself.
 */
public final class Star
{
    /** A sin it bears and how much of its metal it was fed. */
    public record Borne(Sin sin, int fed)
    {
        static final Codec<Borne> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Sin.CODEC.fieldOf("sin").forGetter(Borne::sin),
                Codec.INT.fieldOf("fed").forGetter(Borne::fed)
        ).apply(instance, Borne::new));

        /** From 0, only tasted, to {@link StarBalance#SIN_STEPS}' last. */
        public int step()
        {
            int step = 0;
            while (step < StarBalance.SIN_STEPS.length && fed >= StarBalance.SIN_STEPS[step])
                step++;
            return step;
        }
    }

    /**
     * What came of feeding it.
     *
     * @param taken  how much it took
     * @param flared whether that was more than it could hold down
     */
    public record Fed(int taken, boolean flared)
    {
    }

    private record Traits(double heat, double weight, double voice, int sated)
    {
        static final Codec<Traits> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.DOUBLE.fieldOf("heat").forGetter(Traits::heat),
                Codec.DOUBLE.fieldOf("weight").forGetter(Traits::weight),
                Codec.DOUBLE.fieldOf("voice").forGetter(Traits::voice),
                Codec.INT.optionalFieldOf("sated", 0).forGetter(Traits::sated)
        ).apply(instance, Traits::new));
    }

    public static final Codec<Star> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("kindled").forGetter(star -> star.kindled),
            Codec.BOOL.fieldOf("lit").forGetter(star -> star.lit),
            Traits.CODEC.fieldOf("traits").forGetter(star -> new Traits(star.traits[0], star.traits[1], star.traits[2], star.sated)),
            Codec.LONG.fieldOf("fed").forGetter(star -> star.fed),
            Borne.CODEC.listOf().fieldOf("sins").forGetter(star -> List.copyOf(star.sins)),
            Codec.DOUBLE.fieldOf("brilliance").forGetter(star -> star.brilliance),
            Codec.LONG.fieldOf("brilliance_at").forGetter(star -> star.brillianceAt),
            Codec.DOUBLE.fieldOf("gorge").forGetter(star -> star.gorge),
            Codec.LONG.fieldOf("gorge_at").forGetter(star -> star.gorgeAt),
            Codec.LONG.fieldOf("shut_until").forGetter(star -> star.shutUntil)
    ).apply(instance, Star::new));

    private int      kindled;
    private boolean  lit;
    /** Each trait from -1 to 1, by its ordinal. */
    private final double[] traits = new double[StarTrait.values().length];
    /** Traits that reached an end and take no more that way until they have slackened out of it, a bit each. */
    private int      sated;
    private long     fed;
    /** The older first. */
    private final List<Borne> sins = new ArrayList<>();
    private double   brilliance;
    private long     brillianceAt;
    private double   gorge;
    private long     gorgeAt;
    private long     shutUntil;

    /** A cold seed. */
    public Star()
    {
    }

    private Star(int kindled, boolean lit, Traits traits, long fed, List<Borne> sins, double brilliance, long brillianceAt, double gorge, long gorgeAt, long shutUntil)
    {
        this.kindled = Math.clamp(kindled, 0, StarBalance.KINDLING_TICKS);
        this.lit = lit;
        this.traits[0] = Math.clamp(traits.heat(), -1, 1);
        this.traits[1] = Math.clamp(traits.weight(), -1, 1);
        this.traits[2] = Math.clamp(traits.voice(), -1, 1);
        this.sated = traits.sated();
        this.fed = Math.max(0, fed);
        for (var borne : sins)
        {
            if (borne.fed() > 0 && this.sins.size() < StarBalance.SINS_BORNE && indexOf(borne.sin()) < 0)
                this.sins.add(new Borne(borne.sin(), Math.min(borne.fed(), mostOfASin())));
        }
        this.brilliance = Math.min(brilliance, fullBrilliance());
        this.brillianceAt = brillianceAt;
        this.gorge = Math.max(0, gorge);
        this.gorgeAt = gorgeAt;
        this.shutUntil = shutUntil;
    }

    // Kindling

    public boolean lit()
    {
        return lit;
    }

    /** How far the seed is kindled, 0 to 1. A lit star is always whole. */
    public double kindled()
    {
        return lit ? 1 : (double) kindled / StarBalance.KINDLING_TICKS;
    }

    /**
     * A tick under a lance. Short of anything the beam falters at once, and what was kindled goes back faster than it came, down to a cold seed and no
     * further.
     *
     * @return whether it took light
     */
    public boolean kindle(boolean beam, long now)
    {
        if (lit)
            return false;
        if (!beam)
        {
            kindled = Math.max(0, kindled - StarBalance.FALTER_PACE);
            return false;
        }
        if (++kindled < StarBalance.KINDLING_TICKS)
            return false;
        light(now);
        return true;
    }

    private void light(long now)
    {
        lit = true;
        kindled = StarBalance.KINDLING_TICKS;
        brilliance = fullBrilliance();
        brillianceAt = now;
    }

    /** Sets how far it is kindled, for review. */
    public void kindleTo(double share, long now)
    {
        lit = false;
        kindled = (int) Math.round(StarBalance.KINDLING_TICKS * Math.clamp(share, 0, 1));
        if (kindled >= StarBalance.KINDLING_TICKS)
            light(now);
    }

    // Essence

    /** A trait, from -1 to 1. */
    public double trait(StarTrait trait)
    {
        return traits[trait.ordinal()];
    }

    /** Which way a trait is far enough out to count, or 0 while it is even. */
    public int way(StarTrait trait)
    {
        double at = trait(trait);
        return at >= StarBalance.FAR ? 1 : at <= -StarBalance.FAR ? -1 : 0;
    }

    /** Sets a trait, for review. */
    public void setTrait(StarTrait trait, double at)
    {
        traits[trait.ordinal()] = Math.clamp(at, -1, 1);
        sated &= ~(1 << trait.ordinal());
    }

    /**
     * How much of an essence it would take now. None while it is only a seed or shut by a flare, nor toward an end it has reached until it has slackened
     * out of it, so relays left feeding a star stop once it is what they make of it.
     */
    public int spaceFor(StarTrait.Pull pull, long now)
    {
        if (!lit || shut(now) || isSated(pull))
            return 0;
        double left = 1 - trait(pull.trait()) * pull.way();
        return (int) Math.ceil(left * StarBalance.ESSENCE_TO_END / pull.strength() - 1.0E-6);
    }

    private boolean isSated(StarTrait.Pull pull)
    {
        return (sated & 1 << pull.trait().ordinal()) != 0 && way(pull.trait()) == pull.way();
    }

    public Fed feed(StarTrait.Pull pull, int amount, long now)
    {
        int taken = Math.min(amount, spaceFor(pull, now));
        if (taken <= 0)
            return new Fed(0, false);
        int index = pull.trait().ordinal();
        double was = traits[index];
        double moved = (double) taken * pull.strength() / StarBalance.ESSENCE_TO_END;
        traits[index] = Math.clamp(was + pull.way() * moved, -1, 1);
        for (int other = 0; other < traits.length; other++)
        {
            if (other != index)
                traits[other] = toward(traits[other], 0, moved * StarBalance.SLACK);
        }
        for (var trait : StarTrait.values())
        {
            // A hair short of the end, where rounding left it, is the end
            if (Math.abs(trait(trait)) >= 1 - 1.0E-6)
            {
                traits[trait.ordinal()] = Math.signum(trait(trait));
                sated |= 1 << trait.ordinal();
            }
            else if (way(trait) == 0)
                sated &= ~(1 << trait.ordinal());
        }

        // A bigger star holds more, and is no emptier for having grown
        double held = brilliance(now) / fullBrilliance();
        fed += (long) taken * pull.strength();
        brilliance = held * fullBrilliance();
        brillianceAt = now;

        gorge = gorge(now) + taken;
        gorgeAt = now;
        if (gorge <= gorgeHeld())
            return new Fed(taken, false);
        gorge = 0;
        shutUntil = now + StarBalance.FLARE_TICKS;
        traits[index] = Math.clamp(traits[index] - pull.way() * 2 * StarBalance.FLARE_SETBACK, -1, 1);
        sated &= ~(1 << index);
        return new Fed(taken, true);
    }

    private static double toward(double from, double to, double by)
    {
        return from > to ? Math.max(to, from - by) : Math.min(to, from + by);
    }

    /** Whether a flare still has it shut. */
    public boolean shut(long now)
    {
        return now < shutUntil;
    }

    private double gorge(long now)
    {
        return Math.max(0, gorge - (double) Math.max(0, now - gorgeAt) * StarBalance.SWALLOW);
    }

    private double gorgeHeld()
    {
        int wrath = step(Sin.WRATH);
        return StarBalance.GORGE * (wrath == 0 ? 1 : StarBalance.WRATH_GORGE[wrath - 1]);
    }

    /** How near it is to flaring, from 0 while it swallows quietly to 1. */
    public double tremble(long now)
    {
        double share = gorge(now) / gorgeHeld();
        return Math.clamp((share - StarBalance.TREMBLES_FROM) / (1 - StarBalance.TREMBLES_FROM), 0, 1);
    }

    /** From 0. All it is ever fed makes it grow, and nothing makes it shrink. */
    public int size()
    {
        int size = 0;
        while (size + 1 < StarBalance.GROWTH.length && fed >= StarBalance.GROWTH[size + 1])
            size++;
        return size;
    }

    /** Sets its size, for review. */
    public void setSize(int size)
    {
        fed = StarBalance.GROWTH[Math.clamp(size, 0, StarBalance.GROWTH.length - 1)];
        brilliance = Math.min(brilliance, fullBrilliance());
    }

    // Sins

    private static int mostOfASin()
    {
        return StarBalance.SIN_STEPS[StarBalance.SIN_STEPS.length - 1];
    }

    private int indexOf(Sin sin)
    {
        for (int index = 0; index < sins.size(); index++)
        {
            if (sins.get(index).sin() == sin)
                return index;
        }
        return -1;
    }

    /** The sins it bears, the older first. */
    public List<Borne> sins()
    {
        return List.copyOf(sins);
    }

    /** How deep a sin runs in it: 0 for one it doesn't bear or has only tasted. */
    public int step(Sin sin)
    {
        int index = indexOf(sin);
        return index < 0 ? 0 : sins.get(index).step();
    }

    private int weaker()
    {
        int weaker = -1;
        for (int index = 0; index < sins.size(); index++)
        {
            if (weaker < 0 || sins.get(index).fed() < sins.get(weaker).fed())
                weaker = index;
        }
        return weaker;
    }

    private void lessen(int index, int by)
    {
        var borne = sins.get(index);
        if (borne.fed() <= by)
            sins.remove(index);
        else
            sins.set(index, new Borne(borne.sin(), borne.fed() - by));
    }

    /**
     * Feeds it sin metal. One sin past what it bears eats the weaker of them away, metal for metal, before it takes hold, so one stray ingot undoes little.
     *
     * @return how much it took: none of a sin that runs as deep as it can, nor any while it is only a seed
     */
    public int feedSin(Sin sin, int amount)
    {
        if (!lit)
            return 0;
        int taken = 0;
        while (taken < amount)
        {
            int index = indexOf(sin);
            if (index >= 0)
            {
                var borne = sins.get(index);
                int more = Math.min(amount - taken, mostOfASin() - borne.fed());
                sins.set(index, new Borne(sin, borne.fed() + more));
                return taken + more;
            }
            taken++;
            if (sins.size() < StarBalance.SINS_BORNE)
                sins.add(new Borne(sin, 1));
            else
                lessen(weaker(), 1);
        }
        return taken;
    }

    /** Washes its weaker sin with salt, then the other. @return how much salt that took */
    public int wash(int salt)
    {
        int taken = 0;
        while (taken < salt && !sins.isEmpty())
        {
            lessen(weaker(), StarBalance.SALT_WASHES);
            taken++;
        }
        return taken;
    }

    // Brilliance

    /** What it holds when whole. */
    public double fullBrilliance()
    {
        return StarBalance.BRILLIANCE * StarBalance.BRILLIANCE_BY_SIZE[size()];
    }

    /** What can be drawn from it now, below 0 while Greed has it owing. */
    public double brilliance(long now)
    {
        if (!lit)
            return 0;
        double pace = fullBrilliance() / StarBalance.BRILLIANCE_TICKS;
        double left = Math.max(0, now - brillianceAt);
        double held = brilliance;
        if (held < 0)
        {
            double paying = -held / (pace * StarBalance.DEBT_PACE);
            if (left < paying)
                return held + left * pace * StarBalance.DEBT_PACE;
            held = 0;
            left -= paying;
        }
        return Math.min(fullBrilliance(), held + left * pace);
    }

    /** As a share of the whole, for how bright it shows: a star that owes is as dark as an empty one. */
    public double brightness(long now)
    {
        return Math.clamp(brilliance(now) / fullBrilliance(), 0, 1);
    }

    /** Whether it has this much brilliance to give, on credit if it bears Greed. */
    public boolean holds(double amount, long now)
    {
        int greed = step(Sin.GREED);
        double floor = greed == 0 ? 0 : -fullBrilliance() * StarBalance.GREED_DEBT[greed - 1];
        return lit && brilliance(now) - amount >= floor;
    }

    /** Draws on its brilliance. @return whether it had it to give, as {@link #holds} tells */
    public boolean draw(double amount, long now)
    {
        if (!holds(amount, now))
            return false;
        brilliance = brilliance(now) - amount;
        brillianceAt = now;
        return true;
    }

    /** Gives some of its brilliance back. */
    public void restore(double amount, long now)
    {
        brilliance = Math.min(fullBrilliance(), brilliance(now) + amount);
        brillianceAt = now;
    }

    /** The traits it is far out in, each with its way, as it is told in words. */
    public List<String> words()
    {
        var words = new ArrayList<String>();
        for (var trait : StarTrait.values())
        {
            int way = way(trait);
            if (way != 0)
                words.add(trait.word(way));
        }
        return words;
    }

    /** The sin that runs deepest in it, or null while none does more than touch it. */
    public @Nullable Borne rulingSin()
    {
        Borne ruling = null;
        for (var borne : sins)
        {
            if (borne.step() > 0 && (ruling == null || borne.fed() > ruling.fed()))
                ruling = borne;
        }
        return ruling;
    }
}
