package net.voxelindustry.voidheart.common.content.conquest;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.voxelindustry.voidheart.common.content.conquest.factory.FactoryContent;
import net.voxelindustry.voidheart.common.content.conquest.factory.SoldierScoreItem;
import net.voxelindustry.voidheart.common.content.conquest.haul.HaulContent;
import net.voxelindustry.voidheart.common.content.conquest.last.LastCall;
import net.voxelindustry.voidheart.common.content.conquest.lens.AdriftPayloads;
import net.voxelindustry.voidheart.common.content.conquest.lens.FrontPayloads;
import net.voxelindustry.voidheart.common.content.conquest.lens.WarPayloads;
import net.voxelindustry.voidheart.common.content.conquest.lens.Wars;
import net.voxelindustry.voidheart.common.content.conquest.muster.MusterContent;
import net.voxelindustry.voidheart.common.content.conquest.portal.GateContent;
import net.voxelindustry.voidheart.common.item.LoreItem;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;

public final class ConquestContent
{
    public static Item DOMINION_LENS;
    public static Item SOLDIER_SCORE;

    private ConquestContent()
    {
    }

    public static void registerItems()
    {
        DOMINION_LENS = VoidHeartItems.registerItem("dominion_lens", properties -> new LoreItem(properties.stacksTo(1).rarity(Rarity.EPIC),
                "voidheart.dominion_lens.lore", "voidheart.dominion_lens.use"));
        SOLDIER_SCORE = VoidHeartItems.registerItem("soldier_score", SoldierScoreItem::new);
        HaulContent.registerItems();
    }

    public static void register()
    {
        FactoryContent.register();
        MusterContent.register();
        GateContent.register();
        LastCall.register();
        PayloadTypeRegistry.serverboundPlay().register(WarPayloads.Request.TYPE, WarPayloads.Request.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(WarPayloads.Shown.TYPE, WarPayloads.Shown.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(AdriftPayloads.Request.TYPE, AdriftPayloads.Request.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(AdriftPayloads.LetGo.TYPE, AdriftPayloads.LetGo.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(AdriftPayloads.Give.TYPE, AdriftPayloads.Give.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(AdriftPayloads.Shown.TYPE, AdriftPayloads.Shown.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(FrontPayloads.Request.TYPE, FrontPayloads.Request.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(FrontPayloads.Turn.TYPE, FrontPayloads.Turn.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(FrontPayloads.Shown.TYPE, FrontPayloads.Shown.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(WarPayloads.ChronicleRequest.TYPE, WarPayloads.ChronicleRequest.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(WarPayloads.Chronicled.TYPE, WarPayloads.Chronicled.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(WarPayloads.Request.TYPE, WarPayloads::handle);
        ServerPlayNetworking.registerGlobalReceiver(WarPayloads.ChronicleRequest.TYPE, WarPayloads::handle);
        PayloadTypeRegistry.serverboundPlay().register(WarPayloads.Cast.TYPE, WarPayloads.Cast.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(WarPayloads.Cast.TYPE, WarPayloads::handle);
        PayloadTypeRegistry.serverboundPlay().register(WarPayloads.CallHaul.TYPE, WarPayloads.CallHaul.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(WarPayloads.CallHaul.TYPE, WarPayloads::handle);
        ServerPlayNetworking.registerGlobalReceiver(AdriftPayloads.Request.TYPE, AdriftPayloads::handle);
        ServerPlayNetworking.registerGlobalReceiver(AdriftPayloads.LetGo.TYPE, AdriftPayloads::handle);
        ServerPlayNetworking.registerGlobalReceiver(AdriftPayloads.Give.TYPE, AdriftPayloads::handle);
        ServerPlayNetworking.registerGlobalReceiver(FrontPayloads.Request.TYPE, FrontPayloads::handle);
        ServerPlayNetworking.registerGlobalReceiver(FrontPayloads.Turn.TYPE, FrontPayloads::handle);
        ServerTickEvents.END_SERVER_TICK.register(Wars::tick);
        ServerLifecycleEvents.SERVER_STARTED.register(Wars::load);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> Wars.unload());
    }
}
