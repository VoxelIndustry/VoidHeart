package net.voxelindustry.voidheart.common.content.conquest.last;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.voxelindustry.voidheart.common.advancement.Milestone;
import net.voxelindustry.voidheart.common.content.blight.BlessedContraptionItem;
import net.voxelindustry.voidheart.common.content.blight.Blueprints;
import net.voxelindustry.voidheart.common.content.conquest.lens.AdriftWorlds;
import net.voxelindustry.voidheart.common.content.conquest.lens.WarPayloads;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSpec;
import net.voxelindustry.voidheart.common.content.covenant.Covenants;

import java.util.ArrayList;
import java.util.UUID;
import java.util.function.UnaryOperator;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** Counts each world hauled in for a whole covenant, calls them all to the last scene once there are enough, and hears who has seen it through. */
public final class LastCall
{
    private LastCall()
    {
    }

    public static void register()
    {
        PayloadTypeRegistry.clientboundPlay().register(LastPayloads.Standing.TYPE, LastPayloads.Standing.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(LastPayloads.Heard.TYPE, LastPayloads.Heard.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(LastPayloads.Heard.TYPE, LastCall::handle);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> tell(server, handler.getPlayer()));
    }

    public static void hauled(MinecraftServer server, UUID owner, WorldSpec world)
    {
        var covenant = new ArrayList<>(Covenants.matesOf(server, owner));
        covenant.add(owner);
        covenant.forEach(player -> AdriftWorlds.changeHauls(server, player, hauls -> hauls.with(world.land(), world.size())));
        var by = Hauls.call(covenant.stream().map(player -> AdriftWorlds.hauls(server, player)).toList());
        covenant.forEach(player -> change(server, player, hauls -> hauls.called(by)));
    }

    /** Changes what is kept of a player's hauls and tells them, if they are here to be told. */
    public static void change(MinecraftServer server, UUID player, UnaryOperator<Hauls> change)
    {
        AdriftWorlds.changeHauls(server, player, change);
        var here = server.getPlayerList().getPlayer(player);
        if (here != null)
            tell(server, here);
    }

    private static void tell(MinecraftServer server, ServerPlayer player)
    {
        if (ServerPlayNetworking.canSend(player, LastPayloads.Standing.TYPE))
            ServerPlayNetworking.send(player, LastPayloads.Standing.of(AdriftWorlds.hauls(server, player.getUUID())));
    }

    private static void handle(LastPayloads.Heard heard, ServerPlayNetworking.Context context)
    {
        var player = context.player();
        if (!AdriftWorlds.hauls(context.server(), player.getUUID()).waits() || WarPayloads.ownerOf(player, heard.table()) == null)
            return;
        change(context.server(), player.getUUID(), Hauls::heard);
        Milestone.CONQUEST_LAST.reach(player);
        if (BlessedContraptionItem.learn(player, Blueprints.PANTHEON))
            player.sendSystemMessage(Component.translatable(MODID + ".pantheon.called"));
    }
}
