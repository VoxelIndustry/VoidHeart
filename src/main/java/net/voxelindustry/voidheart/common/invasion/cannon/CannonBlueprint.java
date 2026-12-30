package net.voxelindustry.voidheart.common.invasion.cannon;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.voxelindustry.voidheart.common.content.blight.BlessedContraptionItem;
import net.voxelindustry.voidheart.common.content.blight.Blueprints;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.invasion.BreachState;
import net.voxelindustry.voidheart.common.invasion.InvasionBalance;
import net.voxelindustry.voidheart.common.util.VoidVoice;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Standing near an opened breach, a player grasps how a tear like it could be closed from afar: they learn the Contravoid Cannon's blueprint, each on
 * their own visit.
 */
public final class CannonBlueprint
{
    private static final int CHECK_TICKS = 40;

    private CannonBlueprint()
    {
    }

    static void install()
    {
        ServerTickEvents.END_LEVEL_TICK.register(level ->
        {
            if (level.dimension() == Level.OVERWORLD && level.getGameTime() % CHECK_TICKS == 0)
                tick(level);
        });
    }

    private static void tick(ServerLevel level)
    {
        var state = BreachState.get(level);
        if (state.isEmpty())
            return;
        double reach = InvasionBalance.OPENED_WARN_RADIUS;
        for (var player : level.players())
        {
            if (player.isSpectator() || Knowledge.of(level.getServer(), player.getUUID()).knowsBlueprint(Blueprints.CONTRAVOID_CANNON))
                continue;
            for (var breach : state.all())
            {
                if (!breach.isFormed())
                    continue;
                double dx = player.getX() - breach.x() - 0.5, dz = player.getZ() - breach.z() - 0.5;
                if (dx * dx + dz * dz > reach * reach)
                    continue;
                if (BlessedContraptionItem.learn(player, Blueprints.CONTRAVOID_CANNON))
                    VoidVoice.sendUrgent(player, Component.translatable(MODID + ".contravoid_cannon.learned"));
                break;
            }
        }
    }
}
