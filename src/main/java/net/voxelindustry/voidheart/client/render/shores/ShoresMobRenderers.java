package net.voxelindustry.voidheart.client.render.shores;

import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.voxelindustry.voidheart.client.model.mob.BackwashModel;
import net.voxelindustry.voidheart.client.model.mob.CaptiveModel;
import net.voxelindustry.voidheart.client.model.mob.GleanerModel;
import net.voxelindustry.voidheart.client.model.mob.HeraldModel;
import net.voxelindustry.voidheart.client.model.mob.NoviceModel;
import net.voxelindustry.voidheart.client.model.mob.RuneBannerModel;
import net.voxelindustry.voidheart.client.model.mob.StandardModel;
import net.voxelindustry.voidheart.client.model.mob.TakenModel;
import net.voxelindustry.voidheart.client.model.mob.WreckEngineModel;
import net.voxelindustry.voidheart.client.model.mob.WreckboundModel;
import net.voxelindustry.voidheart.common.content.shores.army.TakenOrigin;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;

/** The models and renderers of the Shores' creatures. */
public final class ShoresMobRenderers
{
    private ShoresMobRenderers()
    {
    }

    public static void register()
    {
        ModelLayerRegistry.registerModelLayer(WeepersVeilWornRender.LAYER, WeepersVeilWornRender::createLayer);
        eu.pb4.trinkets.api.client.TrinketRendererRegistry.registerRenderer(net.voxelindustry.voidheart.common.setup.VoidHeartItems.WEEPERS_VEIL,
                WeepersVeilWornRender::new);
        ModelLayerRegistry.registerModelLayer(FerrymansOarWornRender.LAYER, FerrymansOarWornRender::createLayer);
        eu.pb4.trinkets.api.client.TrinketRendererRegistry.registerRenderer(net.voxelindustry.voidheart.common.setup.VoidHeartItems.FERRYMANS_OAR,
                FerrymansOarWornRender::new);
        ModelLayerRegistry.registerModelLayer(LamplightersSnufferWornRender.LAYER, LamplightersSnufferWornRender::createLayer);
        eu.pb4.trinkets.api.client.TrinketRendererRegistry.registerRenderer(net.voxelindustry.voidheart.common.setup.VoidHeartItems.LAMPLIGHTERS_SNUFFER,
                LamplightersSnufferWornRender::new);
        ModelLayerRegistry.registerModelLayer(TallymansLedgerWornRender.LAYER, TallymansLedgerWornRender::createLayer);
        eu.pb4.trinkets.api.client.TrinketRendererRegistry.registerRenderer(net.voxelindustry.voidheart.common.setup.VoidHeartItems.TALLYMANS_LEDGER,
                TallymansLedgerWornRender::new);
        ModelLayerRegistry.registerModelLayer(AlmonersPurseWornRender.LAYER, AlmonersPurseWornRender::createLayer);
        eu.pb4.trinkets.api.client.TrinketRendererRegistry.registerRenderer(net.voxelindustry.voidheart.common.setup.VoidHeartItems.ALMONERS_PURSE,
                AlmonersPurseWornRender::new);
        ModelLayerRegistry.registerModelLayer(ThurifersCenserWornRender.LAYER, ThurifersCenserWornRender::createLayer);
        eu.pb4.trinkets.api.client.TrinketRendererRegistry.registerRenderer(net.voxelindustry.voidheart.common.setup.VoidHeartItems.THURIFERS_CENSER,
                ThurifersCenserWornRender::new);
        ModelLayerRegistry.registerModelLayer(PrecentorsBatonWornRender.LAYER, PrecentorsBatonWornRender::createLayer);
        eu.pb4.trinkets.api.client.TrinketRendererRegistry.registerRenderer(net.voxelindustry.voidheart.common.setup.VoidHeartItems.PRECENTORS_BATON,
                PrecentorsBatonWornRender::new);
        net.voxelindustry.voidheart.client.render.palatine.KeeperMaskWornRender.register();
        ModelLayerRegistry.registerModelLayer(SealedApparatusModel.LAYER, SealedApparatusModel::createLayer);
        net.minecraft.client.renderer.blockentity.BlockEntityRenderers.register(net.voxelindustry.voidheart.common.content.shores.ShoresContent.SEALED_APPARATUS_TILE,
                SealedApparatusRender::new);
        ModelLayerRegistry.registerModelLayer(net.voxelindustry.voidheart.client.render.atelier.FelledMessModel.HULK,
                net.voxelindustry.voidheart.client.render.atelier.FelledMessModel::createHulkLayer);
        net.minecraft.client.renderer.blockentity.BlockEntityRenderers.register(net.voxelindustry.voidheart.common.content.shores.ShoresContent.FELLED_MESS_TILE,
                net.voxelindustry.voidheart.client.render.atelier.FelledMessRender::new);
        net.minecraft.client.renderer.blockentity.BlockEntityRenderers.register(net.voxelindustry.voidheart.common.content.shores.ShoresContent.TIDE_WINDOW_TILE,
                TideWindowRender::new);
        ModelLayerRegistry.registerModelLayer(GreatBellRender.LAYER, GreatBellRender::createLayer);
        net.minecraft.client.renderer.blockentity.BlockEntityRenderers.register(net.voxelindustry.voidheart.common.content.shores.ShoresContent.GREAT_BELL_TILE,
                GreatBellRender::new);
        for (var weapon : TakenOrigin.Weapon.values())
            ModelLayerRegistry.registerModelLayer(TakenModel.LAYERS[weapon.ordinal()], () -> TakenModel.createLayer(weapon));
        EntityRenderers.register(VoidHeartEntities.TAKEN, TakenRender::new);
        ModelLayerRegistry.registerModelLayer(CaptiveModel.LAYER, CaptiveModel::createLayer);
        EntityRenderers.register(VoidHeartEntities.CAPTIVE, CaptiveRender::new);
        ModelLayerRegistry.registerModelLayer(HeraldModel.LAYER, HeraldModel::createLayer);
        EntityRenderers.register(VoidHeartEntities.HERALD, HeraldRender::new);
        ModelLayerRegistry.registerModelLayer(StandardModel.LAYER, StandardModel::createLayer);
        EntityRenderers.register(VoidHeartEntities.STANDARD, StandardRender::new);
        ModelLayerRegistry.registerModelLayer(RuneBannerModel.LAYER, RuneBannerModel::createLayer);
        EntityRenderers.register(VoidHeartEntities.RUNE_BANNER, RuneBannerRender::new);
        EntityRenderers.register(VoidHeartEntities.COVENANT_BANNER, CovenantBannerRender::new);
        EntityRenderers.register(VoidHeartEntities.GRAPNEL, GrapnelRender::new);
        ModelLayerRegistry.registerModelLayer(NoviceModel.LAYER, NoviceModel::createLayer);
        EntityRenderers.register(VoidHeartEntities.NOVICE, NoviceRender::new);
        EntityRenderers.register(VoidHeartEntities.NOVICE_RUNE, NoviceRuneRender::new);
        ModelLayerRegistry.registerModelLayer(WreckEngineModel.LAYER, WreckEngineModel::createLayer);
        EntityRenderers.register(VoidHeartEntities.WRECK_ENGINE, WreckEngineRender::new);
        EntityRenderers.register(VoidHeartEntities.WRECK_DEBRIS, context -> new net.voxelindustry.voidheart.client.render.TumblingBlockRender<>(context, net.voxelindustry.voidheart.common.content.shores.army.WreckDebris::state));
        ModelLayerRegistry.registerModelLayer(GleanerModel.LAYER, GleanerModel::createLayer);
        EntityRenderers.register(VoidHeartEntities.GLEANER, GleanerRender::new);
        ModelLayerRegistry.registerModelLayer(BackwashModel.LAYER, BackwashModel::createLayer);
        EntityRenderers.register(VoidHeartEntities.BACKWASH, BackwashRender::new);
        ModelLayerRegistry.registerModelLayer(WreckboundModel.LAYER, WreckboundModel::createLayer);
        EntityRenderers.register(VoidHeartEntities.WRECKBOUND, WreckboundRender::new);
        ModelLayerRegistry.registerModelLayer(net.voxelindustry.voidheart.client.model.mob.UnraisedHuskModel.LAYER,
                net.voxelindustry.voidheart.client.model.mob.UnraisedHuskModel::createLayer);
        EntityRenderers.register(VoidHeartEntities.UNRAISED_HUSK, UnraisedHuskRender::new);
        EntityRenderers.register(VoidHeartEntities.WEEPER, PilgrimRender::new);
        EntityRenderers.register(VoidHeartEntities.WEEPER_TEAR, WeeperTearRender::new);
        EntityRenderers.register(VoidHeartEntities.WEEPER_SWEEP, WeeperSweepRender::new);
        EntityRenderers.register(VoidHeartEntities.FERRYMAN, PilgrimRender::new);
        EntityRenderers.register(VoidHeartEntities.FERRYMAN_CURRENT, FerrymanCurrentRender::new);
        EntityRenderers.register(VoidHeartEntities.LAMPLIGHTER, PilgrimRender::new);
        EntityRenderers.register(VoidHeartEntities.DARK_HAND, DarkHandRender::new);
        EntityRenderers.register(VoidHeartEntities.TALLYMAN, PilgrimRender::new);
        EntityRenderers.register(VoidHeartEntities.TALLY_MARK, TallyMarkRender::new);
        EntityRenderers.register(VoidHeartEntities.ALMONER, PilgrimRender::new);
        EntityRenderers.register(VoidHeartEntities.THURIFER, PilgrimRender::new);
        EntityRenderers.register(VoidHeartEntities.PRECENTOR, PilgrimRender::new);
        EntityRenderers.register(VoidHeartEntities.HYMN_RING, HymnRingRender::new);
        EntityRenderers.register(VoidHeartEntities.BITING_COIN, BitingCoinRender::new);
        EntityRenderers.register(VoidHeartEntities.PURSE_COIN, BitingCoinRender::new);
        EntityRenderers.register(VoidHeartEntities.CENSER_RING, HymnRingRender::new);
    }
}
