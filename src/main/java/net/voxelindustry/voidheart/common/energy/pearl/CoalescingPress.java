package net.voxelindustry.voidheart.common.energy.pearl;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

import java.util.Optional;

/**
 * What a ringed pearl has pressed toward its next coalescence: one essence at a time, until enough has gathered to bind onto a vessel. It keeps what it pressed
 * when the vessel is taken away, so nothing is lost by changing vessels midway.
 */
public final class CoalescingPress
{
    /** Essence pressed into one coalescence. */
    public static final int AMOUNT = 100_000;

    public record Saved(Optional<Identifier> essence, int pressed)
    {
        public static final Saved EMPTY = new Saved(Optional.empty(), 0);

        public static final Codec<Saved> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Identifier.CODEC.optionalFieldOf("essence").forGetter(Saved::essence),
                Codec.intRange(0, AMOUNT).optionalFieldOf("pressed", 0).forGetter(Saved::pressed)
        ).apply(instance, Saved::new));
    }

    private @Nullable Identifier essence;
    private           int        pressed;

    /** Room for this essence: the rest of the coalescence when it is the one being pressed, or when nothing is yet, and none for any other. */
    public int room(Identifier type)
    {
        return essence == null || essence.equals(type) ? AMOUNT - pressed : 0;
    }

    /** @return how much of it was pressed */
    public int press(Identifier type, int amount)
    {
        int taken = Math.clamp(amount, 0, room(type));
        if (taken > 0)
        {
            essence = type;
            pressed += taken;
        }
        return taken;
    }

    public boolean isFull()
    {
        return essence != null && pressed >= AMOUNT;
    }

    /**
     * Hands over the essence a full press bound, and starts the next one empty.
     *
     * @return the essence coalesced, or null when it was not full
     */
    public @Nullable Identifier finish()
    {
        if (!isFull())
            return null;
        var done = essence;
        essence = null;
        pressed = 0;
        return done;
    }

    public @Nullable Identifier essence()
    {
        return essence;
    }

    public int pressed()
    {
        return pressed;
    }

    /** How far the coalescence has come, from 0 to 1. */
    public float share()
    {
        return pressed / (float) AMOUNT;
    }

    public Saved save()
    {
        return new Saved(Optional.ofNullable(essence), pressed);
    }

    public void load(Saved saved)
    {
        essence = saved.essence().orElse(null);
        pressed = essence == null ? 0 : Math.clamp(saved.pressed(), 0, AMOUNT);
    }
}
