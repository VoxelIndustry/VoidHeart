package net.voxelindustry.voidheart.common.content.shores.transport;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.voxelindustry.voidheart.common.advancement.Milestone;
import net.voxelindustry.voidheart.common.energy.fissure.VoidFissureBalance;
import net.voxelindustry.voidheart.common.setup.VoidHeartEffects;
import net.voxelindustry.voidheart.common.world.shores.ShoresLanding;
import net.voxelindustry.voidheart.common.world.shores.ShoresPlan;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * What the wrecked transport's empty vault still does to whoever comes near it: they sicken of the void while they stay, and are told once each time they
 * come up to it what it held. Unsaved.
 */
public final class VaultDread
{
    /** How near the empty cradle it is felt, and how far off it is forgotten, in blocks. */
    public static final double REACH  = 12;
    public static final double FORGET = 20;

    private static final int CHECK_TICKS       = 10;
    private static final int SICKNESS_DURATION = 100;
    /** The sickness only hurts as what is left of it passes a multiple of its interval, so it is let run down that far before being renewed. */
    private static final int SICKNESS_RENEWED  = SICKNESS_DURATION - VoidFissureBalance.SICKNESS_INTERVAL;

    /** Who has been told since they came up to it. */
    private static final Set<UUID> TOLD = new HashSet<>();

    private VaultDread()
    {
    }

    public static void register()
    {
        ServerTickEvents.END_SERVER_TICK.register(VaultDread::tickServer);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> TOLD.clear());
    }

    private static void tickServer(MinecraftServer server)
    {
        if (server.getTickCount() % CHECK_TICKS != 0)
            return;
        var level = VoidShores.level(server);
        if (level == null || level.players().isEmpty())
        {
            TOLD.clear();
            return;
        }
        TOLD.removeIf(id -> !(level.getPlayerByUUID(id) instanceof ServerPlayer));
        for (var player : level.players())
        {
            if (player.isSpectator() || !player.isAlive() || player.getX() < VoidShores.dominionWest(ShoresLanding.SEALED))
            {
                TOLD.remove(player.getUUID());
                continue;
            }
            var transport = ShoresPlan.of(level.getSeed()).transport(ShoresLanding.SEALED);
            int[] cradle = transport.cradle();
            double far = Math.sqrt(player.distanceToSqr(cradle[0] + 0.5, cradle[1] + 1, cradle[2] + 0.5));
            if (far > FORGET)
                TOLD.remove(player.getUUID());
            if (far > REACH || !TransportWard.stands(level, transport))
                continue;
            // In the chat, which wraps it: over the hotbar it runs off both sides of a small window
            if (TOLD.add(player.getUUID()))
            {
                player.sendSystemMessage(Component.translatable("voidheart.shores.transport.vault").withStyle(ChatFormatting.ITALIC));
                Milestone.SHORES_VAULT.reach(player);
            }
            if (player.isCreative())
                continue;
            var sickness = player.getEffect(VoidHeartEffects.VOID_SICKNESS);
            if (sickness == null || sickness.endsWithin(SICKNESS_RENEWED))
                player.addEffect(new MobEffectInstance(VoidHeartEffects.VOID_SICKNESS, SICKNESS_DURATION, 0, true, true));
        }
    }
}
