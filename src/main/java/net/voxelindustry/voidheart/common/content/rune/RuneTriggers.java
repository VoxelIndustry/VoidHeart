package net.voxelindustry.voidheart.common.content.rune;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * Sets off the rune in an item of an addon's carrier on an addon's trigger, through the path a worn armor piece's rune takes when it answers a foe.
 * VoidHeart's own hooks keep their own ways, a weapon's arrows, sweeps and sins among them, so only addons come through here.
 */
public final class RuneTriggers
{
    private RuneTriggers()
    {
    }

    public enum Refusal
    {
        /** It answered. */
        NONE,
        NOT_A_CARRIER,
        NOT_OFFERED,
        NO_RUNE,
        OTHER_TRIGGER,
        DID_NOT_ANSWER
    }

    /**
     * @param trigger an addon's trigger, never one of the mod's own
     * @return why it didn't answer, or {@link Refusal#NONE} when it did
     * @throws IllegalArgumentException when the trigger is the mod's own
     */
    public static Refusal fire(ServerPlayer holder, ItemStack stack, Glyph trigger, @Nullable LivingEntity foe)
    {
        if (trigger.kind() != null || trigger.role() != GlyphRole.TRIGGER)
            throw new IllegalArgumentException(trigger + " isn't an addon's trigger");
        if (!(holder.level() instanceof ServerLevel level) || holder.isSpectator())
            return Refusal.DID_NOT_ANSWER;
        var carrier = RuneHolders.carrierOf(stack);
        if (carrier == null)
            return Refusal.NOT_A_CARRIER;
        if (!carrier.triggers().contains(trigger))
            return Refusal.NOT_OFFERED;
        var rune = RuneHolders.rune(stack);
        var cast = rune == null ? null : RuneEffects.resolve(rune, carrier);
        if (cast == null)
            return Refusal.NO_RUNE;
        if (triggerOf(rune, carrier) != trigger)
            return Refusal.OTHER_TRIGGER;
        boolean answered = GearRunes.answerFoe(level, holder, stack, cast, foe, () -> pay(holder, stack, rune, carrier));
        return answered ? Refusal.NONE : Refusal.DID_NOT_ANSWER;
    }

    /** The trigger a rune answers on from a carrier: its own, or the carrier's default. */
    public static @Nullable Glyph triggerOf(Rune rune, RuneCarrier carrier)
    {
        return rune.single(GlyphRole.TRIGGER).orElse(carrier.defaultTrigger());
    }

    private static boolean pay(ServerPlayer holder, ItemStack stack, Rune rune, RuneCarrier carrier)
    {
        if (!GearRunes.bears(holder, rune))
            return false;
        return carrier.charge() == 0 || RunePayment.pay(holder, stack, rune, RuneHolders.element(stack), RuneBalance.castCost(rune));
    }
}
