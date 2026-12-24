package net.voxelindustry.voidheart.common.world.palatine;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Whoever sinks to the halls' floor is swallowed by the abyss, before the void under the world would take them, with a death of its own. It passes
 * through every ward, as the void does.
 */
public final class AbyssFall
{
    public static final ResourceKey<DamageType> SWALLOWED = ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath(MODID, "palatine_abyss"));

    private AbyssFall()
    {
    }

    public static void register()
    {
        ServerTickEvents.END_LEVEL_TICK.register(AbyssFall::tick);
    }

    private static void tick(ServerLevel level)
    {
        if (level.dimension() != VoidPalatine.WORLD_KEY)
            return;
        for (var player : level.players())
        {
            if (player.isSpectator() || !player.isAlive() || !PalatineAbyss.swallows(player.getY()))
                continue;
            player.hurtServer(level, new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(SWALLOWED)), Float.MAX_VALUE);
        }
    }
}
