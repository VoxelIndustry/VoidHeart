package net.voxelindustry.voidheart.common.content.rune;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.common.content.blight.BlightBalance;

import java.util.ArrayList;
import java.util.List;

/**
 * What a rune does to a creature it lands on, apart from the game: the same list the server applies and the Graving Table foretells, so the two can't tell
 * different stories. Amounts are those the server hands to {@link RuneAct}, before a sin or a temper stretches them; {@link #shown} gives them as they land.
 */
public final class RuneOutcome
{
    private RuneOutcome()
    {
    }

    /**
     * The lasting effects a rune leaves, named apart from the game's registries.
     */
    public enum Status
    {
        BLEEDING,
        STILLED,
        PINNED,
        RADIANT,
        SLOWNESS,
        HUNGER,
        ABSORPTION,
        REGENERATION,
        SPEED,
        HASTE
    }

    /**
     * Who an effect falls on, of those the rune lands on.
     */
    public enum Who
    {
        ANY,
        /** Only a creature of the void. */
        VOID_CREATURE,
        /** Only a player. */
        PLAYER
    }

    /**
     * What becomes of the harm a {@link Hurt} did.
     */
    public enum Then
    {
        NOTHING,
        /** Feeds the user: food for each point of harm. */
        FEED,
        /** Pours charge back into the carrier: charge for each point of harm. */
        DRAIN,
        /** Hunger keeps it: the user's flesh knits, or a laid rune drinks it back. */
        DEVOUR
    }

    public sealed interface Effect permits Hurt, Ignite, Afflict, Hold, Fold, Strip, Cleanse, Heal, Bless, Push, PourBack, FoldAround, Gather, Custom
    {
    }

    /**
     * Harm, stretched by the sin and the tempers.
     *
     * @param bound whether what comes with it rides on it landing: when it is refused, by a creative player, a fresh hurt's grace, a shield or a rule against
     *              hurting players, a push before it is undone and nothing after it is done
     */
    public record Hurt(float base, Then then, float share, boolean bound) implements Effect
    {
        public Hurt(float base, Then then, float share)
        {
            this(base, then, share, false);
        }
    }

    /** Fire, for seconds stretched by the sin and the tempers. */
    public record Ignite(float seconds) implements Effect
    {
    }

    /** A harmful effect for exactly these ticks, unless the rune is Scoured. */
    public record Afflict(Status status, int ticks, int amplifier, Who who) implements Effect
    {
    }

    /** A Stillness hold, stretched by the sin and the tempers. A boss is only slowed. */
    public record Hold(Status status, int ticks) implements Effect
    {
    }

    /** Folded out of step, stretched by the sin and the tempers. A boss is only slowed. */
    public record Fold(int ticks) implements Effect
    {
    }

    /** Every effect taken away. */
    public record Strip() implements Effect
    {
    }

    /** What a Scoured rune does instead of harm: fire out and harmful effects gone. */
    public record Cleanse() implements Effect
    {
    }

    public record Heal(float base) implements Effect
    {
    }

    /** A helpful effect for exactly these ticks. */
    public record Bless(Status status, int ticks, int amplifier) implements Effect
    {
    }

    /** Pushed along the way the rune was going, or away from where it spread. */
    public record Push(double strength) implements Effect
    {
    }

    public record PourBack(int amount) implements Effect
    {
    }

    /** A Void Bolt's landing: all around the struck is pulled toward it. */
    public record FoldAround() implements Effect
    {
    }

    /** A Void Chain's link: drawn with the others toward where they stood in the middle, which the chain does once all are struck. */
    public record Gather() implements Effect
    {
    }

    /**
     * An addon's effect, done by the {@link CustomEffects handler} registered under its id with what it was given, so it is still a value the pure tests
     * can compare.
     */
    public record Custom(Identifier id, CompoundTag args) implements Effect
    {
        public Custom
        {
            args = args.copy();
        }

        @Override
        public CompoundTag args()
        {
            return args.copy();
        }
    }

    /**
     * What a rune reaching one creature does to it: a Touch, a Bolt, a link of a Chain or a creature on a Beam's line.
     *
     * @param link how many links of a Chain came before it
     */
    public static List<Effect> landing(Glyph element, Glyph form, RuneTempering tempering, RuneColour colour, int link)
    {
        return form.form().amend(landingOf(element, form, tempering, colour, link));
    }

    private static List<Effect> landingOf(Glyph element, Glyph form, RuneTempering tempering, RuneColour colour, int link)
    {
        var effects = new ArrayList<Effect>();
        if (!tempering.harms())
        {
            effects.add(new Cleanse());
            if (element == Glyph.OFFERING)
                give(form, tempering, effects);
            return effects;
        }
        switch (element.kind())
        {
            case FIERY ->
            {
                if (form.delivery() == FormDelivery.BOLT)
                {
                    // Pushed before the hurt, which sends the new motion to a player struck; what the bolt fails to hurt, it neither throws back nor sets
                    // alight
                    effects.add(new Push(RuneBalance.FIERY_BOLT_KNOCKBACK));
                    effects.add(new Hurt(RuneBalance.FIERY_BOLT_DAMAGE, Then.NOTHING, 0, true));
                }
                else if (form.delivery() != FormDelivery.TOUCH)
                    effects.add(new Hurt(RuneBalance.FIERY_LINE_DAMAGE, Then.NOTHING, 0));
                effects.add(new Ignite(RuneBalance.FIERY_BURN_SECONDS));
            }
            case STILLNESS -> effects.add(switch (form.delivery())
            {
                case BOLT -> new Hold(Status.PINNED, RuneBalance.PINNED_TICKS);
                case BEAM -> new Afflict(Status.SLOWNESS, colour.holdTicks(tempering.ticks(RuneBalance.STILLNESS_SLOW_TICKS)), 2, Who.ANY);
                case CHAIN -> new Hold(Status.STILLED, Math.round(RuneBalance.STILLED_TICKS * (float) Math.pow(RuneBalance.STILLNESS_CHAIN_FADE, link)));
                default -> new Hold(Status.STILLED, RuneBalance.STILLED_TICKS);
            });
            case SUFFERING -> effects.add(switch (form.delivery())
            {
                case TOUCH -> new Afflict(Status.BLEEDING, tempering.ticks(RuneBalance.BLEED_TICKS), 0, Who.ANY);
                case BOLT -> new Hurt(RuneBalance.SUFFERING_DAMAGE, Then.FEED, RuneBalance.SUFFERING_FEED);
                case BEAM -> new Hurt(RuneBalance.SUFFERING_LINE_DAMAGE, Then.DRAIN, RuneBalance.SUFFERING_DRAIN);
                default -> new Hurt(RuneBalance.SUFFERING_LINE_DAMAGE, Then.NOTHING, 0);
            });
            case CONTRAVOID -> effects.add(form.delivery() == FormDelivery.TOUCH ? new Strip()
                    : new Afflict(Status.RADIANT, tempering.ticks(RuneBalance.RADIANT_TICKS), 0, Who.ANY));
            case VOID -> effects.add(switch (form.delivery())
            {
                case BOLT -> new FoldAround();
                case CHAIN -> new Gather();
                case BEAM -> new Fold(RuneBalance.FOLD_LINE_TICKS);
                default -> new Fold(RuneBalance.FOLD_TICKS);
            });
            case OFFERING -> give(form, tempering, effects);
            case HUNGER -> devour(switch (form.delivery())
            {
                case TOUCH -> RuneBalance.HUNGER_DAMAGE;
                case BOLT -> RuneBalance.HUNGER_BOLT_DAMAGE;
                default -> RuneBalance.HUNGER_LINE_DAMAGE;
            }, tempering, effects);
            case null -> effects.addAll(element.element().landing(form.delivery(), tempering, colour, link));
            default ->
            {
            }
        }
        return effects;
    }

    /**
     * What a Burst or a Gullet does to a creature around its point. A Void one opens a hole instead, and lands on no one.
     */
    public static List<Effect> spread(Glyph element, RuneTempering tempering)
    {
        return spread(element, Glyph.BURST, tempering, false);
    }

    /**
     * @param throat whether a Gullet drew it in, which its fire doesn't then blow back out
     */
    public static List<Effect> spread(Glyph element, RuneTempering tempering, boolean throat)
    {
        return spread(element, throat ? Glyph.GULLET : Glyph.BURST, tempering, throat);
    }

    /**
     * @param form   the form that spread it, which may amend it
     * @param throat whether a Gullet drew it in, which its fire doesn't then blow back out
     */
    public static List<Effect> spread(Glyph element, Glyph form, RuneTempering tempering, boolean throat)
    {
        return form.form().amend(spreadOf(element, tempering, throat));
    }

    private static List<Effect> spreadOf(Glyph element, RuneTempering tempering, boolean throat)
    {
        var effects = new ArrayList<Effect>();
        if (!tempering.harms())
        {
            effects.add(new Cleanse());
            if (element == Glyph.OFFERING)
                give(Glyph.BURST, tempering, effects);
            return effects;
        }
        switch (element.kind())
        {
            case FIERY ->
            {
                if (!throat)
                    effects.add(new Push(RuneBalance.FIERY_BURST_PUSH));
                effects.add(new Hurt(RuneBalance.FIERY_BURST_DAMAGE, Then.NOTHING, 0));
                effects.add(new Ignite(RuneBalance.FIERY_BURN_SECONDS));
            }
            // Stasis on all around, as the apparatus's core holds
            case STILLNESS -> effects.add(new Hold(Status.PINNED, RuneBalance.PINNED_TICKS));
            case SUFFERING ->
            {
                effects.add(new Afflict(Status.BLEEDING, tempering.ticks(RuneBalance.BLEED_TICKS), 0, Who.ANY));
                effects.add(new PourBack(RuneBalance.SUFFERING_BURST_FEED));
            }
            case CONTRAVOID ->
            {
                effects.add(new Strip());
                effects.add(new Afflict(Status.RADIANT, tempering.ticks(RuneBalance.RADIANT_TICKS), 0, Who.ANY));
            }
            case OFFERING -> give(Glyph.BURST, tempering, effects);
            case HUNGER -> devour(RuneBalance.HUNGER_SPREAD_DAMAGE, tempering, effects);
            case null -> effects.addAll(element.element().spread(tempering, throat));
            default ->
            {
            }
        }
        return effects;
    }

    /**
     * What a Ward does each pulse to a creature inside it.
     */
    public static List<Effect> pulse(Glyph element, RuneTempering tempering)
    {
        return pulse(element, Glyph.WARD, tempering);
    }

    /**
     * @param form the form that laid the ward, which may amend it
     */
    public static List<Effect> pulse(Glyph element, Glyph form, RuneTempering tempering)
    {
        return form.form().amend(pulseOf(element, tempering));
    }

    private static List<Effect> pulseOf(Glyph element, RuneTempering tempering)
    {
        var effects = new ArrayList<Effect>();
        if (!tempering.harms())
        {
            effects.add(new Cleanse());
            if (element == Glyph.OFFERING)
                give(Glyph.WARD, tempering, effects);
            return effects;
        }
        switch (element.kind())
        {
            // Ground of embers
            case FIERY -> effects.add(new Ignite(RuneBalance.EMBER_SECONDS));
            // Still air
            case STILLNESS -> effects.add(new Afflict(Status.SLOWNESS, tempering.ticks(RuneBalance.STILL_AIR_TICKS), 1, Who.ANY));
            // No effect holds inside, and void creatures burn
            case CONTRAVOID ->
            {
                effects.add(new Strip());
                effects.add(new Afflict(Status.RADIANT, RuneBalance.WARD_PULSE + 10, 0, Who.VOID_CREATURE));
            }
            // A shrine: those inside slowly mend
            case OFFERING -> give(Glyph.WARD, tempering, effects);
            // A pit of teeth
            case HUNGER -> devour(RuneBalance.HUNGER_PIT_DAMAGE, tempering, effects);
            case null -> effects.addAll(element.element().pulse(tempering));
            default ->
            {
            }
        }
        return effects;
    }

    private static void give(Glyph form, RuneTempering tempering, List<Effect> effects)
    {
        switch (form.delivery())
        {
            case TOUCH -> effects.add(new Heal(RuneBalance.OFFERING_HEAL));
            case BOLT ->
            {
                effects.add(new Heal(RuneBalance.OFFERING_HEAL));
                effects.add(new Bless(Status.ABSORPTION, tempering.ticks(RuneBalance.OFFERING_SHIELD_TICKS), 0));
            }
            case BURST ->
            {
                effects.add(new Bless(Status.SPEED, tempering.ticks(RuneBalance.QUICKEN_TICKS), 0));
                effects.add(new Bless(Status.HASTE, tempering.ticks(RuneBalance.QUICKEN_TICKS), 0));
            }
            case WARD -> effects.add(new Bless(Status.REGENERATION, tempering.ticks(RuneBalance.SHRINE_TICKS), 0));
            // A Beam binds a tether instead, fed pulse by pulse
            case BEAM ->
            {
            }
            default -> effects.add(new Heal(RuneBalance.OFFERING_LINE_HEAL));
        }
    }

    /**
     * Hunger eats at the creature and keeps what it takes, and a player it reaches is left starving.
     */
    private static void devour(float base, RuneTempering tempering, List<Effect> effects)
    {
        effects.add(new Hurt(base, Then.DEVOUR, 0));
        effects.add(new Afflict(Status.HUNGER, tempering.ticks(RuneBalance.HUNGER_STARVE_TICKS), 1, Who.PLAYER));
    }

    // How strongly each lands, shared by RuneAct and the Graving Table

    public static float damage(RuneColour colour, RuneTempering tempering, float base)
    {
        return colour.damage(base) * tempering.strength();
    }

    public static float burnSeconds(RuneColour colour, RuneTempering tempering, float seconds)
    {
        return colour.burnSeconds(tempering.seconds(seconds)) * tempering.strength();
    }

    public static int holdTicks(RuneColour colour, RuneTempering tempering, int ticks)
    {
        return colour.holdTicks(tempering.ticks(ticks));
    }

    public static int foldTicks(RuneColour colour, RuneTempering tempering, int ticks)
    {
        return colour.foldTicks(tempering.ticks(ticks));
    }

    public static float heal(RuneColour colour, RuneTempering tempering, float base)
    {
        return colour.heal(base) * tempering.strength();
    }

    public static double push(RuneColour colour, RuneTempering tempering, double strength)
    {
        return strength * colour.strength() * tempering.strength();
    }

    public static double pull(RuneColour colour, RuneTempering tempering, double strength)
    {
        return strength * colour.fold() * tempering.strength();
    }

    /**
     * An effect with the sin and the tempers already applied, as it lands on a creature that is not a boss.
     */
    public static Effect shown(Effect effect, RuneColour colour, RuneTempering tempering)
    {
        return switch (effect)
        {
            case Hurt hurt -> new Hurt(damage(colour, tempering, hurt.base()), hurt.then(), hurt.share());
            case Ignite ignite -> new Ignite(burnSeconds(colour, tempering, ignite.seconds()));
            case Hold hold -> new Hold(hold.status(), holdTicks(colour, tempering, hold.ticks()));
            case Fold fold -> new Fold(foldTicks(colour, tempering, fold.ticks()));
            case Heal heal -> new Heal(heal(colour, tempering, heal.base()));
            case Push push -> new Push(push(colour, tempering, push.strength()));
            default -> effect;
        };
    }

    /**
     * How far a rune's form carries and how wide it spreads, in blocks and ticks, its tempers counted.
     *
     * @param reach  how far it reaches from where it leaves: a Touch's arm, a Bolt's flight, a Beam's line, how far a Chain starts or a Burst, Gullet or Ward lands
     * @param radius how wide it spreads around its point, or a Chain's leap; 0 when it doesn't
     * @param links  how many creatures a Chain runs through, 1 for the rest
     * @param lasts  how many ticks a Ward or a Void hole lasts, 0 for the rest
     * @param waits  how many ticks a Still rune gathers before it lets go
     */
    public record Reach(double reach, double radius, int links, int lasts, int waits)
    {
    }

    public static Reach reach(RuneEffects.Cast cast, RuneTempering tempering)
    {
        boolean hole = cast.element() == Glyph.VOID && (cast.form().delivery() == FormDelivery.BURST || cast.form().delivery() == FormDelivery.GULLET);
        int waits = RuneWaits.waits(cast) ? RuneBalance.STILL_WAIT_TICKS : 0;
        return switch (cast.form().delivery())
        {
            case TOUCH -> new Reach(tempering.reach(RuneBalance.TOUCH_REACH), 0, 1, 0, waits);
            // A Scoured Void Bolt only cleanses what it strikes, pulling nothing around it
            case BOLT -> new Reach(tempering.reach(RuneBalance.BOLT_RANGE),
                    cast.element() == Glyph.VOID && tempering.harms() ? tempering.reach(RuneBalance.VOID_PULL_RADIUS) : 0, 1, 0, waits);
            case BEAM -> new Reach(tempering.reach(RuneBalance.BEAM_RANGE), 0, 1, 0, waits);
            case CHAIN -> new Reach(tempering.reach(RuneBalance.CHAIN_REACH), tempering.reach(RuneBalance.CHAIN_LEAP),
                    Math.max(1, Math.round(RuneBalance.CHAIN_LINKS * tempering.range())), 0, waits);
            case BURST -> hole ? hole(tempering, RuneBalance.BURST_REACH, waits)
                    : new Reach(tempering.reach(RuneBalance.BURST_REACH), tempering.reach(RuneBalance.BURST_RADIUS), 1, 0, waits);
            case GULLET -> hole ? hole(tempering, RuneBalance.BURST_REACH, waits)
                    : new Reach(tempering.reach(RuneBalance.BURST_REACH), tempering.reach(RuneBalance.GULLET_RADIUS), 1, 0, waits);
            case WARD -> new Reach(tempering.reach(RuneBalance.WARD_REACH), Math.min(RuneBalance.WARD_WIDEST, tempering.reach(RuneBalance.WARD_RADIUS)), 1,
                    tempering.ticks(RuneBalance.WARD_TICKS), waits);
            default -> new Reach(0, 0, 1, 0, waits);
        };
    }

    private static Reach hole(RuneTempering tempering, double reach, int waits)
    {
        return new Reach(tempering.reach(reach), Math.min(RuneBalance.WARD_WIDEST, tempering.reach(BlightBalance.HOLE_PULL_RANGE)), 1,
                tempering.ticks(RuneBalance.HOLE_TICKS), waits);
    }
}
