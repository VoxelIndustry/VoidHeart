package net.voxelindustry.voidheart.common.addon;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.voxelindustry.voidheart.api.rune.LitanyCast;
import net.voxelindustry.voidheart.common.content.rune.Litanies;
import org.jspecify.annotations.Nullable;

/**
 * Turns an addon's litany casts, given in the API's terms, into the mod's own.
 */
public final class AddonLitanies
{
    private AddonLitanies()
    {
    }

    public static void register(Identifier id, LitanyCast cast)
    {
        if (Litanies.castOf(id) != null)
            throw new IllegalArgumentException("A cast is already registered for the litany " + id);
        if (cast.cost() < 0 || cast.cooldown() < 0)
            throw new IllegalArgumentException("Litany " + id + " has a negative cost or cooldown");
        Litanies.cast(id, new net.voxelindustry.voidheart.common.content.rune.LitanyCast()
        {
            @Override
            public int cost(Level level)
            {
                return cast.cost();
            }

            @Override
            public int demand()
            {
                return cast.cost();
            }

            @Override
            public int cooldown()
            {
                return cast.cooldown();
            }

            @Override
            public void cast(ServerLevel level, Player caster, InteractionHand hand)
            {
                cast.cast(level, caster, hand);
            }

            @Override
            public @Nullable Component refusalMessage(ServerLevel level, Player caster)
            {
                return cast.refusal(level, caster);
            }
        });
    }
}
