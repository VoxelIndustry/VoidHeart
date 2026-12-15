package net.voxelindustry.voidheart.common.content.rune;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The handlers of addons' effects, by the id a {@link RuneOutcome.Custom} names.
 */
public final class CustomEffects
{
    /**
     * Does one addon effect to a creature a rune reached, and says what it does on the Graving Table.
     */
    public interface Handler
    {
        /**
         * @param direct  what struck it: a bolt, a ward, or the caster
         * @param heading which way the rune was going
         */
        void apply(RuneAct act, LivingEntity target, Entity direct, Vec3 heading, CompoundTag args);

        /** A short phrase for the Graving Table's foretelling, as "slows it" or "draws it in". */
        Component describe(CompoundTag args);
    }

    private static final Map<Identifier, Handler> HANDLERS = new ConcurrentHashMap<>();

    private CustomEffects()
    {
    }

    public static void register(Identifier id, Handler handler)
    {
        if (HANDLERS.putIfAbsent(id, handler) != null)
            throw new IllegalArgumentException("A rune effect " + id + " is already registered");
    }

    public static @Nullable Handler get(Identifier id)
    {
        return HANDLERS.get(id);
    }

    /** What the effect does, or its id where no handler is registered on this side. */
    public static Component describe(RuneOutcome.Custom effect)
    {
        var handler = get(effect.id());
        return handler == null ? Component.literal(effect.id().toString()) : handler.describe(effect.args());
    }
}
