package net.voxelindustry.voidheart.api.rune;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.ApiStatus;

/**
 * One thing a rune does to a creature it reaches. Amounts are before the rune's sin and tempers stretch them, which VoidHeart does as it lands them; a
 * duration in ticks already stretched by {@link Tempering#ticks} is kept as it is.
 */
@ApiStatus.Experimental
public sealed interface RuneEffect
{
    /** The lasting effects a rune leaves. */
    enum Status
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

    /** Who of those it reaches an effect falls on. */
    enum Who
    {
        ANY,
        /** Only a creature of the void. */
        VOID_CREATURE,
        PLAYER
    }

    /** What becomes of the harm a {@link Hurt} did. */
    enum Then
    {
        NOTHING,
        /** Feeds the user: food for each point of harm, times the share. */
        FEED,
        /** Pours charge back into the carrier for each point of harm, times the share. */
        DRAIN,
        /** The user's flesh knits by what it took. */
        DEVOUR
    }

    /**
     * @param bound whether what comes after it rides on it landing: when it is refused, nothing after it is done
     */
    record Hurt(float base, Then then, float share, boolean bound) implements RuneEffect
    {
        public Hurt(float base)
        {
            this(base, Then.NOTHING, 0, false);
        }
    }

    /** Fire for seconds. */
    record Ignite(float seconds) implements RuneEffect
    {
    }

    /** A harmful effect for exactly these ticks, unless the rune is Scoured. */
    record Afflict(Status status, int ticks, int amplifier, Who who) implements RuneEffect
    {
    }

    /** A Stillness hold. A boss is only slowed. */
    record Hold(Status status, int ticks) implements RuneEffect
    {
    }

    /** Folded out of step. A boss is only slowed. */
    record Fold(int ticks) implements RuneEffect
    {
    }

    /** Every effect taken away. */
    record Strip() implements RuneEffect
    {
    }

    /** Fire out and harmful effects gone. */
    record Cleanse() implements RuneEffect
    {
    }

    record Heal(float base) implements RuneEffect
    {
    }

    /** A helpful effect for exactly these ticks. */
    record Bless(Status status, int ticks, int amplifier) implements RuneEffect
    {
    }

    /** Pushed along the way the rune was going, or away from where it spread. */
    record Push(double strength) implements RuneEffect
    {
    }

    /**
     * An addon's own effect, done by the {@link RuneEffectHandler} registered under its id with these arguments.
     */
    record Custom(Identifier id, CompoundTag args) implements RuneEffect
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
}
