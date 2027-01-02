package net.voxelindustry.voidheart.client.render.mob;

import net.fabricmc.fabric.api.client.rendering.v1.FabricRenderState;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.voxelindustry.voidheart.client.render.overgrowth.ChangelingBudModel;
import net.voxelindustry.voidheart.client.render.overgrowth.ChangelingLayer;
import net.voxelindustry.voidheart.client.render.blight.HarvestWraithRender;
import net.voxelindustry.voidheart.client.render.blight.ThrownBlightSpearRender;
import net.voxelindustry.voidheart.client.render.blight.EclipseBoltRender;
import net.voxelindustry.voidheart.client.model.mob.LesserShoggothModel;
import net.voxelindustry.voidheart.client.model.mob.VileFleshMassModel;
import net.voxelindustry.voidheart.client.render.UnderwayKeyRender;
import net.voxelindustry.voidheart.client.InsightMemory;
import net.voxelindustry.voidheart.client.abomination.SensedFoes;
import net.voxelindustry.voidheart.client.armor.SpectralSilhouetteLayer;
import net.voxelindustry.voidheart.client.armor.VoidArmorLayer;
import net.voxelindustry.voidheart.client.model.armor.VoidArmorModel;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.client.curse.StigmaLayer;
import net.voxelindustry.voidheart.client.model.mob.ArcaneEyeModel;
import net.voxelindustry.voidheart.client.model.mob.BarnacleGrowthModel;
import net.voxelindustry.voidheart.client.model.mob.CenturionModel;
import net.voxelindustry.voidheart.client.model.mob.CorruptedBarnacleModel;
import net.voxelindustry.voidheart.client.model.mob.CorruptedCrabModel;
import net.voxelindustry.voidheart.client.model.mob.EyeMawModel;
import net.voxelindustry.voidheart.client.model.mob.FallenBishopModel;
import net.voxelindustry.voidheart.client.model.mob.FallenElderModel;
import net.voxelindustry.voidheart.client.model.mob.ConductorModel;
import net.voxelindustry.voidheart.client.model.mob.CrierModel;
import net.voxelindustry.voidheart.client.model.mob.DiverModel;
import net.voxelindustry.voidheart.client.model.mob.KernacianScorpionModel;
import net.voxelindustry.voidheart.client.model.mob.PallbearerModel;
import net.voxelindustry.voidheart.client.model.mob.StoneHandsModel;
import net.voxelindustry.voidheart.client.render.palatine.SteelReflectionRender;
import net.voxelindustry.voidheart.client.render.palatine.StoneHandsRender;
import net.voxelindustry.voidheart.common.content.scorpion.ScorpionContent;
import net.voxelindustry.voidheart.common.content.scorpion.ScorpionPayloads;
import net.voxelindustry.voidheart.common.content.palatine.mask.MaskEntities;
import net.voxelindustry.voidheart.client.model.mob.GisantModel;
import net.voxelindustry.voidheart.client.model.mob.ForgeMasterModel;
import net.voxelindustry.voidheart.client.model.mob.HighSeneschalModel;
import net.voxelindustry.voidheart.client.model.mob.HandmaidenModel;
import net.voxelindustry.voidheart.client.model.mob.FootmanMaskModel;
import net.voxelindustry.voidheart.client.model.mob.FootmanModel;
import net.voxelindustry.voidheart.client.model.mob.NightjarModel;
import net.voxelindustry.voidheart.client.model.mob.VergerModel;
import net.voxelindustry.voidheart.client.model.mob.PendulumModel;
import net.voxelindustry.voidheart.client.model.mob.RegistrarModel;
import net.voxelindustry.voidheart.client.model.mob.IngrownModel;
import net.voxelindustry.voidheart.client.model.mob.KernacianDragoonModel;
import net.voxelindustry.voidheart.client.model.mob.FallenModel;
import net.voxelindustry.voidheart.client.model.mob.LegionaryModel;
import net.voxelindustry.voidheart.client.model.mob.SentinelStatueModel;
import net.voxelindustry.voidheart.client.model.mob.MarionetteDancerModel;
import net.voxelindustry.voidheart.client.model.mob.MarionetteJesterModel;
import net.voxelindustry.voidheart.client.model.mob.MarionetteSoldierModel;
import net.voxelindustry.voidheart.client.model.mob.MalignantBoulderModel;
import net.voxelindustry.voidheart.client.model.mob.StalkingWraithModel;
import net.voxelindustry.voidheart.client.model.mob.StalkingWraithMouthModel;
import net.voxelindustry.voidheart.client.model.mob.TreantModel;
import net.voxelindustry.voidheart.client.model.mob.VoidGhoulModel;
import net.voxelindustry.voidheart.client.model.mob.VoidSkeletonModel;
import net.voxelindustry.voidheart.client.model.mob.WraithModel;
import net.voxelindustry.voidheart.client.model.mob.WraithScarabModel;
import net.voxelindustry.voidheart.client.model.mob.WraithBeastModel;
import net.voxelindustry.voidheart.client.model.mob.DullahanModel;
import net.voxelindustry.voidheart.client.render.star.StellarFangRender;
import net.voxelindustry.voidheart.common.content.mob.CorruptedCrab;
import net.voxelindustry.voidheart.common.content.palatine.keeper.KeeperContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

public final class VoidMobRenderers
{
    private VoidMobRenderers()
    {
    }

    public static void register()
    {
        ModelLayerRegistry.registerModelLayer(VoidSkeletonModel.LAYER, VoidSkeletonModel::createBodyLayer);
        ModelLayerRegistry.registerModelLayer(VoidArmorModel.LAYER, VoidArmorModel::createLayer);
        ModelLayerRegistry.registerModelLayer(VoidGhoulModel.LAYER, VoidGhoulModel::createBodyLayer);
        ModelLayerRegistry.registerModelLayer(net.voxelindustry.voidheart.client.model.mob.ArmoredConvoyModel.HEAD, net.voxelindustry.voidheart.client.model.mob.ArmoredConvoyModel::createHeadLayer);
        ModelLayerRegistry.registerModelLayer(net.voxelindustry.voidheart.client.model.mob.ArmoredConvoyModel.CAR, net.voxelindustry.voidheart.client.model.mob.ArmoredConvoyModel::createCarLayer);
        ModelLayerRegistry.registerModelLayer(WraithModel.LAYER, WraithModel::createBodyLayer);
        ModelLayerRegistry.registerModelLayer(SentinelStatueModel.LAYER, SentinelStatueModel::createBodyLayer);
        ModelLayerRegistry.registerModelLayer(net.voxelindustry.voidheart.client.model.mob.ForemanModel.LAYER, net.voxelindustry.voidheart.client.model.mob.ForemanModel::createBodyLayer);
        ModelLayerRegistry.registerModelLayer(net.voxelindustry.voidheart.client.model.mob.SeneschalModel.LAYER, net.voxelindustry.voidheart.client.model.mob.SeneschalModel::createBodyLayer);
        ModelLayerRegistry.registerModelLayer(net.voxelindustry.voidheart.client.model.mob.AurochsModel.LAYER, net.voxelindustry.voidheart.client.model.mob.AurochsModel::createBodyLayer);
        ModelLayerRegistry.registerModelLayer(net.voxelindustry.voidheart.client.model.mob.PenitentModel.LAYER, net.voxelindustry.voidheart.client.model.mob.PenitentModel::createBodyLayer);
        ModelLayerRegistry.registerModelLayer(net.voxelindustry.voidheart.client.model.mob.SandcladModel.LAYER, net.voxelindustry.voidheart.client.model.mob.SandcladModel::createBodyLayer);
        ModelLayerRegistry.registerModelLayer(net.voxelindustry.voidheart.client.model.mob.PeacockModel.LAYER, net.voxelindustry.voidheart.client.model.mob.PeacockModel::createBodyLayer);
        ModelLayerRegistry.registerModelLayer(net.voxelindustry.voidheart.client.model.mob.UnderstudyModel.LAYER, net.voxelindustry.voidheart.client.model.mob.UnderstudyModel::createBodyLayer);
        ModelLayerRegistry.registerModelLayer(net.voxelindustry.voidheart.client.model.mob.CantorModel.LAYER, net.voxelindustry.voidheart.client.model.mob.CantorModel::createBodyLayer);
        ModelLayerRegistry.registerModelLayer(net.voxelindustry.voidheart.client.model.mob.UndertowModel.LAYER, net.voxelindustry.voidheart.client.model.mob.UndertowModel::createBodyLayer);
        ModelLayerRegistry.registerModelLayer(net.voxelindustry.voidheart.client.model.mob.CapMotherModel.LAYER, net.voxelindustry.voidheart.client.model.mob.CapMotherModel::createBodyLayer);
        ModelLayerRegistry.registerModelLayer(net.voxelindustry.voidheart.client.model.mob.CapSproutModel.LAYER, net.voxelindustry.voidheart.client.model.mob.CapSproutModel::createBodyLayer);
        ModelLayerRegistry.registerModelLayer(net.voxelindustry.voidheart.client.model.mob.GapingBaitModel.LAYER, net.voxelindustry.voidheart.client.model.mob.GapingBaitModel::createBodyLayer);
        ModelLayerRegistry.registerModelLayer(net.voxelindustry.voidheart.client.model.mob.ColonyBellModel.LAYER, net.voxelindustry.voidheart.client.model.mob.ColonyBellModel::createBodyLayer);
        ModelLayerRegistry.registerModelLayer(net.voxelindustry.voidheart.client.model.mob.ColonyBellSacModel.LAYER, net.voxelindustry.voidheart.client.model.mob.ColonyBellSacModel::createSacLayer);
        ModelLayerRegistry.registerModelLayer(WraithScarabModel.LAYER, WraithScarabModel::createBodyLayer);
        ModelLayerRegistry.registerModelLayer(WraithBeastModel.LAYER, WraithBeastModel::createBodyLayer);
        ModelLayerRegistry.registerModelLayer(KernacianScorpionModel.LAYER, KernacianScorpionModel::createBodyLayer);
        ModelLayerRegistry.registerModelLayer(PallbearerModel.LAYER, PallbearerModel::createBodyLayer);
        ModelLayerRegistry.registerModelLayer(VergerModel.LAYER, VergerModel::createBodyLayer);
        ModelLayerRegistry.registerModelLayer(FootmanModel.LAYER, FootmanModel::createBodyLayer);
        ModelLayerRegistry.registerModelLayer(FootmanMaskModel.LAYER, FootmanMaskModel::createBodyLayer);
        ModelLayerRegistry.registerModelLayer(NightjarModel.LAYER, NightjarModel::createBodyLayer);
        ModelLayerRegistry.registerModelLayer(GisantModel.LAYER, GisantModel::createBodyLayer);
        ModelLayerRegistry.registerModelLayer(ForgeMasterModel.LAYER, ForgeMasterModel::createBodyLayer);
        ModelLayerRegistry.registerModelLayer(ForgeMasterModel.HAMMER, ForgeMasterModel::createHammerLayer);
        ModelLayerRegistry.registerModelLayer(HighSeneschalModel.LAYER, HighSeneschalModel::createBodyLayer);
        ModelLayerRegistry.registerModelLayer(HighSeneschalModel.STAFF, HighSeneschalModel::createStaffLayer);
        ModelLayerRegistry.registerModelLayer(HandmaidenModel.LAYER, HandmaidenModel::createBodyLayer);
        ModelLayerRegistry.registerModelLayer(DullahanModel.LAYER, DullahanModel::createBodyLayer);
        ModelLayerRegistry.registerModelLayer(CorruptedCrabModel.LAYER, CorruptedCrabModel::createBodyLayer);
        ModelLayerRegistry.registerModelLayer(CorruptedBarnacleModel.LAYER, CorruptedBarnacleModel::createBodyLayer);
        ModelLayerRegistry.registerModelLayer(BarnacleGrowthModel.LAYER, BarnacleGrowthModel::createBodyLayer);
        ModelLayerRegistry.registerModelLayer(FallenModel.NOVICE, FallenModel::createNoviceLayer);
        ModelLayerRegistry.registerModelLayer(FallenModel.ADEPT, FallenModel::createAdeptLayer);
        ModelLayerRegistry.registerModelLayer(FallenElderModel.LAYER, FallenElderModel::createBodyLayer);
        for (var rank : net.voxelindustry.voidheart.client.model.mob.FallenSoldierModel.Rank.values())
            ModelLayerRegistry.registerModelLayer(rank.layer, () -> net.voxelindustry.voidheart.client.model.mob.FallenSoldierModel.createLayer(rank));
        ModelLayerRegistry.registerModelLayer(net.voxelindustry.voidheart.client.model.mob.KeepBallistaModel.LAYER,
                net.voxelindustry.voidheart.client.model.mob.KeepBallistaModel::createLayer);
        ModelLayerRegistry.registerModelLayer(net.voxelindustry.voidheart.client.model.mob.KeepTurretModel.LAYER,
                net.voxelindustry.voidheart.client.model.mob.KeepTurretModel::createLayer);
        ModelLayerRegistry.registerModelLayer(BallistaBoltRender.LAYER, BallistaBoltRender::createLayer);
        ModelLayerRegistry.registerModelLayer(net.voxelindustry.voidheart.client.model.mob.SapperChargeModel.LAYER,
                net.voxelindustry.voidheart.client.model.mob.SapperChargeModel::createLayer);
        ModelLayerRegistry.registerModelLayer(net.voxelindustry.voidheart.client.model.mob.KeepSiegeRamModel.LAYER,
                net.voxelindustry.voidheart.client.model.mob.KeepSiegeRamModel::createLayer);
        ModelLayerRegistry.registerModelLayer(EyeMawModel.SMALL, EyeMawModel::createSmallLayer);
        ModelLayerRegistry.registerModelLayer(EyeMawModel.LARGE, EyeMawModel::createLargeLayer);
        ModelLayerRegistry.registerModelLayer(ArcaneEyeModel.LAYER, ArcaneEyeModel::createBodyLayer);
        ModelLayerRegistry.registerModelLayer(StalkingWraithModel.LAYER, StalkingWraithModel::createBodyLayer);
        ModelLayerRegistry.registerModelLayer(StalkingWraithMouthModel.LAYER, StalkingWraithMouthModel::createMouthLayer);
        ModelLayerRegistry.registerModelLayer(FallenBishopModel.LAYER, FallenBishopModel::createBodyLayer);
        ModelLayerRegistry.registerModelLayer(net.voxelindustry.voidheart.client.model.mob.ApostleModel.LAYER, net.voxelindustry.voidheart.client.model.mob.ApostleModel::createBodyLayer);
        ModelLayerRegistry.registerModelLayer(MalignantBoulderModel.LAYER, MalignantBoulderModel::createBodyLayer);
        ModelLayerRegistry.registerModelLayer(LegionaryModel.LAYER, LegionaryModel::createBodyLayer);
        ModelLayerRegistry.registerModelLayer(CenturionModel.LAYER, CenturionModel::createBodyLayer);
        ModelLayerRegistry.registerModelLayer(KernacianDragoonModel.LAYER, KernacianDragoonModel::createBodyLayer);
        ModelLayerRegistry.registerModelLayer(IngrownModel.LAYER, IngrownModel::createBodyLayer);
        ModelLayerRegistry.registerModelLayer(ConductorModel.LAYER, ConductorModel::createBodyLayer);
        ModelLayerRegistry.registerModelLayer(CrierModel.LAYER, CrierModel::createBodyLayer);
        ModelLayerRegistry.registerModelLayer(DiverModel.LAYER, DiverModel::createBodyLayer);
        ModelLayerRegistry.registerModelLayer(RegistrarModel.LAYER, RegistrarModel::createBodyLayer);
        ModelLayerRegistry.registerModelLayer(PendulumModel.LAYER, PendulumModel::createBodyLayer);
        ModelLayerRegistry.registerModelLayer(PendulumModel.WINCH, PendulumModel::createWinchLayer);
        ModelLayerRegistry.registerModelLayer(net.voxelindustry.voidheart.client.render.atelier.KernacianMessModel.LAYER, net.voxelindustry.voidheart.client.render.atelier.KernacianMessModel::createBodyLayer);
        ModelLayerRegistry.registerModelLayer(net.voxelindustry.voidheart.client.render.atelier.AtelierGunModel.LAYER, net.voxelindustry.voidheart.client.render.atelier.AtelierGunModel::createBodyLayer);
        ModelLayerRegistry.registerModelLayer(net.voxelindustry.voidheart.client.render.atelier.MessWreckModel.BULWARK, net.voxelindustry.voidheart.client.render.atelier.MessWreckModel::createBulwark);
        ModelLayerRegistry.registerModelLayer(net.voxelindustry.voidheart.client.render.atelier.MessWreckModel.SAPPER, net.voxelindustry.voidheart.client.render.atelier.MessWreckModel::createSapper);
        ModelLayerRegistry.registerModelLayer(net.voxelindustry.voidheart.client.render.atelier.MessWreckModel.BOMBARD, net.voxelindustry.voidheart.client.render.atelier.MessWreckModel::createBombard);
        ModelLayerRegistry.registerModelLayer(TreantModel.LAYER, TreantModel::createBodyLayer);
        ModelLayerRegistry.registerModelLayer(MarionetteSoldierModel.LAYER, MarionetteSoldierModel::createBodyLayer);
        ModelLayerRegistry.registerModelLayer(MarionetteDancerModel.LAYER, MarionetteDancerModel::createBodyLayer);
        ModelLayerRegistry.registerModelLayer(MarionetteJesterModel.LAYER, MarionetteJesterModel::createBodyLayer);
        ModelLayerRegistry.registerModelLayer(LesserShoggothModel.LAYER, LesserShoggothModel::createBodyLayer);
        ModelLayerRegistry.registerModelLayer(VileFleshMassModel.LAYER, VileFleshMassModel::createBodyLayer);
        ModelLayerRegistry.registerModelLayer(net.voxelindustry.voidheart.client.model.mob.GluttonModel.LAYER, net.voxelindustry.voidheart.client.model.mob.GluttonModel::createBodyLayer);
        ModelLayerRegistry.registerModelLayer(net.voxelindustry.voidheart.client.model.mob.GyreModel.LAYER, net.voxelindustry.voidheart.client.model.mob.GyreModel::createBodyLayer);
        ModelLayerRegistry.registerModelLayer(net.voxelindustry.voidheart.client.model.mob.VotaryModel.LAYER, net.voxelindustry.voidheart.client.model.mob.VotaryModel::createBodyLayer);
        ModelLayerRegistry.registerModelLayer(net.voxelindustry.voidheart.client.model.mob.UsherModel.LAYER, net.voxelindustry.voidheart.client.model.mob.UsherModel::createBodyLayer);
        ModelLayerRegistry.registerModelLayer(net.voxelindustry.voidheart.client.model.mob.UsherModel.RIM_LAYER, net.voxelindustry.voidheart.client.model.mob.UsherModel::createRimLayer);
        ModelLayerRegistry.registerModelLayer(net.voxelindustry.voidheart.client.model.mob.GorgerModel.LAYER, net.voxelindustry.voidheart.client.model.mob.GorgerModel::createBodyLayer);
        ModelLayerRegistry.registerModelLayer(net.voxelindustry.voidheart.client.model.mob.LampreyModel.LAYER, net.voxelindustry.voidheart.client.model.mob.LampreyModel::createBodyLayer);
        ModelLayerRegistry.registerModelLayer(net.voxelindustry.voidheart.client.model.mob.JormungandrModel.LAYER, net.voxelindustry.voidheart.client.model.mob.JormungandrModel::createBodyLayer);
        ModelLayerRegistry.registerModelLayer(net.voxelindustry.voidheart.client.model.mob.WormSegmentModel.LAYER, net.voxelindustry.voidheart.client.model.mob.WormSegmentModel::createBodyLayer);
        ModelLayerRegistry.registerModelLayer(net.voxelindustry.voidheart.client.model.mob.JormungandrHeartModel.LAYER, net.voxelindustry.voidheart.client.model.mob.JormungandrHeartModel::createBodyLayer);
        ModelLayerRegistry.registerModelLayer(net.voxelindustry.voidheart.client.model.mob.MawGateModel.LAYER, net.voxelindustry.voidheart.client.model.mob.MawGateModel::createBodyLayer);
        ModelLayerRegistry.registerModelLayer(net.voxelindustry.voidheart.client.model.mob.RoeModel.LAYER, net.voxelindustry.voidheart.client.model.mob.RoeModel::createBodyLayer);
        ModelLayerRegistry.registerModelLayer(net.voxelindustry.voidheart.client.model.mob.SkateModel.LAYER, net.voxelindustry.voidheart.client.model.mob.SkateModel::createBodyLayer);
        ModelLayerRegistry.registerModelLayer(net.voxelindustry.voidheart.client.model.mob.DevouringMawModel.LAYER, net.voxelindustry.voidheart.client.model.mob.DevouringMawModel::createBodyLayer);
        ModelLayerRegistry.registerModelLayer(net.voxelindustry.voidheart.client.model.mob.CocoonModel.CORE, net.voxelindustry.voidheart.client.model.mob.CocoonModel::createCoreLayer);
        ModelLayerRegistry.registerModelLayer(net.voxelindustry.voidheart.client.model.mob.CocoonSacModel.SAC, net.voxelindustry.voidheart.client.model.mob.CocoonSacModel::createSacLayer);

        EntityRenderers.register(VoidHeartEntities.VOID_SKELETON, VoidSkeletonRender::new);
        EntityRenderers.register(VoidHeartEntities.VOID_GHOUL, VoidGhoulRender::new);
        EntityRenderers.register(VoidHeartEntities.WRAITH, WraithRender::new);
        EntityRenderers.register(VoidHeartEntities.WRAITH_STAIN, WraithStainRender::new);
        EntityRenderers.register(VoidHeartEntities.HARVEST_WRAITH, HarvestWraithRender::new);
        EntityRenderers.register(VoidHeartEntities.THROWN_BLIGHT_SPEAR, ThrownBlightSpearRender::new);
        EntityRenderers.register(VoidHeartEntities.ECLIPSE_BOLT, EclipseBoltRender::new);
        EntityRenderers.register(net.voxelindustry.voidheart.common.content.abomination.AbominationContent.SMALL_ABOMINATION, context -> new AbominationRender(context, net.voxelindustry.voidheart.common.content.abomination.FrameSize.SMALL));
        EntityRenderers.register(net.voxelindustry.voidheart.common.content.abomination.AbominationContent.MEDIUM_ABOMINATION, context -> new AbominationRender(context, net.voxelindustry.voidheart.common.content.abomination.FrameSize.MEDIUM));
        EntityRenderers.register(net.voxelindustry.voidheart.common.content.abomination.AbominationContent.LARGE_ABOMINATION, context -> new AbominationRender(context, net.voxelindustry.voidheart.common.content.abomination.FrameSize.LARGE));
        EntityRenderers.register(net.voxelindustry.voidheart.common.content.abomination.AbominationContent.ACID_GOB, context -> new GlowQuadRender<>(context, texture("acid_gob"), 0.2F));
        AbominationRender.register();
        EntityRenderers.register(VoidHeartEntities.WRAITH_SCARAB, WraithScarabRender::new);
        EntityRenderers.register(VoidHeartEntities.WRAITH_BEAST, WraithBeastRender::new);
        EntityRenderers.register(ScorpionContent.SCORPION, KernacianScorpionRender::new);
        ScorpionPayloads.toServer = net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking::send;
        EntityRenderers.register(KeeperContent.PALLBEARER, PallbearerRender::new);
        EntityRenderers.register(KeeperContent.VERGER, VergerRender::new);
        EntityRenderers.register(net.voxelindustry.voidheart.common.content.palatine.footman.FootmanContent.FOOTMAN, FootmanRender::new);
        EntityRenderers.register(net.voxelindustry.voidheart.common.content.palatine.wreck.WreckContent.SPIKE_ENTITY,
                net.voxelindustry.voidheart.client.render.palatine.wreck.DisruptionSpikeRender::new);
        EntityRenderers.register(KeeperContent.NIGHTJAR, NightjarRender::new);
        EntityRenderers.register(KeeperContent.GISANT, GisantRender::new);
        EntityRenderers.register(net.voxelindustry.voidheart.common.content.palatine.seneschal.SeneschalContent.SENESCHAL, HighSeneschalRender::new);
        EntityRenderers.register(net.voxelindustry.voidheart.common.content.palatine.forge.ForgeContent.MASTER, ForgeMasterRender::new);
        EntityRenderers.register(net.voxelindustry.voidheart.common.content.palatine.quickening.QuickeningContent.QUICKENING, net.voxelindustry.voidheart.client.render.palatine.quickening.QuickeningRender::new);
        EntityRenderers.register(net.voxelindustry.voidheart.common.content.palatine.quickening.QuickeningContent.MARK, net.voxelindustry.voidheart.client.render.palatine.quickening.QuickeningMarkRender::new);
        EntityRenderers.register(net.voxelindustry.voidheart.common.content.palatine.quickening.QuickeningContent.GATE, net.voxelindustry.voidheart.client.render.abysswell.SeatGateRender::new);
        EntityRenderers.register(net.voxelindustry.voidheart.common.content.palatine.forge.ForgeContent.BOLT, ForgeBoltRender::new);
        EntityRenderers.register(net.voxelindustry.voidheart.common.content.palatine.boss.PalatineBosses.REMNANT, BossRemnantRender::new);
        EntityRenderers.register(KeeperContent.HANDMAIDEN, HandmaidenRender::new);
        EntityRenderers.register(MaskEntities.STEEL_REFLECTION, SteelReflectionRender::new);
        ModelLayerRegistry.registerModelLayer(StoneHandsModel.LAYER, StoneHandsModel::createBodyLayer);
        EntityRenderers.register(MaskEntities.STONE_HANDS, StoneHandsRender::new);
        EntityRenderers.register(KeeperContent.PART, NoopRenderer::new);
        EntityRenderers.register(VoidHeartEntities.CORRUPTED_CRAB_SMALL, crab(CorruptedCrab.Size.SMALL));
        EntityRenderers.register(VoidHeartEntities.CORRUPTED_CRAB_MEDIUM, crab(CorruptedCrab.Size.MEDIUM));
        EntityRenderers.register(VoidHeartEntities.CORRUPTED_CRAB_LARGE, crab(CorruptedCrab.Size.LARGE));
        EntityRenderers.register(VoidHeartEntities.CORRUPTED_BARNACLE, CorruptedBarnacleRender::new);
        EntityRenderers.register(VoidHeartEntities.FALLEN_NOVICE,
                context -> new FallenRender<>(context, FallenModel.NOVICE, texture("fallen_novice"), null));
        EntityRenderers.register(VoidHeartEntities.FALLEN_ADEPT,
                context -> new FallenRender<>(context, FallenModel.ADEPT, texture("fallen_adept"), texture("fallen_adept_glow")));
        EntityRenderers.register(VoidHeartEntities.FALLEN_ELDER, FallenElderRender::new);
        EntityRenderers.register(VoidHeartEntities.FALLEN_GUARD,
                context -> new FallenSoldierRender<>(context, net.voxelindustry.voidheart.client.model.mob.FallenSoldierModel.Rank.GUARD));
        EntityRenderers.register(VoidHeartEntities.FALLEN_HALLEBARDIER,
                context -> new FallenSoldierRender<>(context, net.voxelindustry.voidheart.client.model.mob.FallenSoldierModel.Rank.HALLEBARDIER));
        EntityRenderers.register(VoidHeartEntities.FALLEN_KNIGHT,
                context -> new FallenSoldierRender<>(context, net.voxelindustry.voidheart.client.model.mob.FallenSoldierModel.Rank.KNIGHT));
        EntityRenderers.register(VoidHeartEntities.KEEP_BALLISTA, KeepEngineRender.Ballista::new);
        EntityRenderers.register(VoidHeartEntities.KEEP_TURRET, KeepEngineRender.Turret::new);
        EntityRenderers.register(VoidHeartEntities.BALLISTA_BOLT, BallistaBoltRender::new);
        EntityRenderers.register(VoidHeartEntities.KEEP_SAPPER, KeepSapperRender::new);
        EntityRenderers.register(VoidHeartEntities.KEEP_SIEGE_RAM, KeepSiegeRamRender::new);
        EntityRenderers.register(VoidHeartEntities.SAPPER_CHARGE, SapperChargeRender::new);
        // Drawn by KleinStarRender with its arcs and burst, which outlive it
        EntityRenderers.register(VoidHeartEntities.KLEIN_STAR, NoopRenderer::new);
        EntityRenderers.register(VoidHeartEntities.STELLAR_FANG, StellarFangRender::new);
        EntityRenderers.register(VoidHeartEntities.SUN_MOUTH, net.voxelindustry.voidheart.client.render.star.SunMouthRender::new);
        EntityRenderers.register(VoidHeartEntities.VOID_ORB, context -> new GlowQuadRender<>(context, texture("void_orb"), 0.42F));
        EntityRenderers.register(VoidHeartEntities.EYE_MAW,
                context -> new EyeMawRender<>(context, EyeMawModel.SMALL, 1, texture("eye_maw"), texture("eye_maw_glow"), 1, 0.3F));
        EntityRenderers.register(VoidHeartEntities.LARGE_EYE_MAW,
                context -> new EyeMawRender<>(context, EyeMawModel.LARGE, 2, texture("large_eye_maw"), texture("large_eye_maw_glow"), 2.25F, 1.1F));
        EntityRenderers.register(VoidHeartEntities.ARCANE_EYE, ArcaneEyeRender::new);
        EntityRenderers.register(VoidHeartEntities.ARCANE_BOLT, context -> new GlowQuadRender<>(context, texture("arcane_bolt"), 0.24F));
        EntityRenderers.register(VoidHeartEntities.STALKING_WRAITH, StalkingWraithRender::new);
        EntityRenderers.register(VoidHeartEntities.LESSER_SHOGGOTH, LesserShoggothRender::new);
        EntityRenderers.register(VoidHeartEntities.VILE_FLESH_MASS, VileFleshMassRender::new);
        EntityRenderers.register(VoidHeartEntities.GLUTTON, GluttonRender::new);
        EntityRenderers.register(VoidHeartEntities.GYRE, GyreRender::new);
        EntityRenderers.register(VoidHeartEntities.VOTARY, VotaryRender::new);
        EntityRenderers.register(VoidHeartEntities.USHER, UsherRender::new);
        EntityRenderers.register(net.voxelindustry.voidheart.common.invasion.InvasionContent.GORGER, GorgerRender::new);
        EntityRenderers.register(net.voxelindustry.voidheart.common.invasion.InvasionContent.LAMPREY, LampreyRender::new);
        EntityRenderers.register(net.voxelindustry.voidheart.common.invasion.worm.WormContent.JORMUNGANDR, JormungandrRender::new);
        EntityRenderers.register(net.voxelindustry.voidheart.common.invasion.worm.WormContent.SEGMENT, WormSegmentRender::new);
        EntityRenderers.register(net.voxelindustry.voidheart.common.invasion.worm.WormContent.HEART, JormungandrHeartRender::new);
        EntityRenderers.register(net.voxelindustry.voidheart.common.invasion.worm.WormContent.MAW_GATE, MawGateRender::new);
        EntityRenderers.register(net.voxelindustry.voidheart.common.invasion.InvasionContent.ROE, RoeRender::new);
        EntityRenderers.register(net.voxelindustry.voidheart.common.invasion.InvasionContent.SKATE, SkateRender::new);
        EntityRenderers.register(net.voxelindustry.voidheart.common.invasion.InvasionContent.COCOON, CocoonRender::new);
        EntityRenderers.register(net.voxelindustry.voidheart.common.invasion.InvasionContent.TENTACLE_VALVE, ValveRender::new);
        EntityRenderers.register(net.voxelindustry.voidheart.common.invasion.InvasionContent.BILE_TENTACLE, BileTentacleRender::new);
        EntityRenderers.register(net.voxelindustry.voidheart.common.invasion.InvasionContent.GARDEN_BUD, net.voxelindustry.voidheart.client.render.overgrowth.GardenBudRender::new);
        EntityRenderers.register(net.voxelindustry.voidheart.common.invasion.InvasionContent.GARDEN_BUD_HEAD, net.minecraft.client.renderer.entity.NoopRenderer::new);
        EntityRenderers.register(net.voxelindustry.voidheart.common.invasion.InvasionContent.MONSTRANCE, net.voxelindustry.voidheart.client.render.overgrowth.MonstranceRender::new);
        net.voxelindustry.voidheart.client.render.overgrowth.MonstranceRender.register();
        EntityRenderers.register(net.voxelindustry.voidheart.common.invasion.InvasionContent.SUITOR, net.voxelindustry.voidheart.client.render.overgrowth.SuitorRender::new);
        EntityRenderers.register(net.voxelindustry.voidheart.common.invasion.InvasionContent.SLEEPER_POD, net.voxelindustry.voidheart.client.render.overgrowth.SleeperPodRender::new);
        EntityRenderers.register(net.voxelindustry.voidheart.common.invasion.InvasionContent.BARREN_GRAFT, net.voxelindustry.voidheart.client.render.overgrowth.BarrenGraftRender::new);
        EntityRenderers.register(VoidHeartEntities.NUNCIO, net.voxelindustry.voidheart.client.render.overgrowth.NuncioRender::new);
        EntityRenderers.register(net.voxelindustry.voidheart.common.invasion.InvasionContent.NUNCIO_EGG, net.voxelindustry.voidheart.client.render.overgrowth.NuncioEggRender::new);
        EntityRenderers.register(net.voxelindustry.voidheart.common.invasion.InvasionContent.RUNNER, net.voxelindustry.voidheart.client.render.overgrowth.RunnerRender::new);
        EntityRenderers.register(net.voxelindustry.voidheart.common.invasion.InvasionContent.DAUGHTER_FLOWER, net.voxelindustry.voidheart.client.render.overgrowth.DaughterFlowerRender::new);
        EntityRenderers.register(net.voxelindustry.voidheart.common.invasion.InvasionContent.ESPALIER, net.voxelindustry.voidheart.client.render.overgrowth.EspalierRender::new);
        EntityRenderers.register(net.voxelindustry.voidheart.common.invasion.InvasionContent.SPREADER, SpreaderRender::new);
        EntityRenderers.register(VoidHeartEntities.DULLAHAN, DullahanRender::new);
        EntityRenderers.register(VoidHeartEntities.MALEFICENT_WISP, MaleficentWispRender::new);
        EntityRenderers.register(VoidHeartEntities.FLESH_TENTACLE, FleshTentacleRender::new);
        EntityRenderers.register(VoidHeartEntities.BILE_GLOB, context -> new GlowQuadRender<>(context, texture("bile_glob"), 0.3F));
        EntityRenderers.register(VoidHeartEntities.BILE_POOL, BilePoolRender::new);
        EntityRenderers.register(VoidHeartEntities.VEIL_GATE, VeilGateRender::new);
        EntityRenderers.register(net.voxelindustry.voidheart.common.content.abysswell.WellContent.PALATINE_GATE,
                net.voxelindustry.voidheart.client.render.abysswell.PalatineGateRender::new);
        EntityRenderers.register(VoidHeartEntities.FALLEN_BISHOP, FallenBishopRender::new);
        EntityRenderers.register(VoidHeartEntities.APOSTLE, net.voxelindustry.voidheart.client.render.mob.ApostleRender::new);
        EntityRenderers.register(VoidHeartEntities.MALIGNANT_BOULDER, MalignantBoulderRender::new);
        EntityRenderers.register(VoidHeartEntities.LEGIONARY, LegionaryRender::new);
        EntityRenderers.register(VoidHeartEntities.CENTURION, CenturionRender::new);
        EntityRenderers.register(VoidHeartEntities.KERNACIAN_DRAGOON, KernacianDragoonRender::new);
        EntityRenderers.register(VoidHeartEntities.INGROWN, IngrownRender::new);
        EntityRenderers.register(VoidHeartEntities.CONDUCTOR, ConductorRender::new);
        EntityRenderers.register(VoidHeartEntities.CRIER, CrierRender::new);
        EntityRenderers.register(VoidHeartEntities.DIVER, DiverRender::new);
        EntityRenderers.register(VoidHeartEntities.REGISTRAR, RegistrarRender::new);
        EntityRenderers.register(VoidHeartEntities.PENDULUM, PendulumRender::new);
        EntityRenderers.register(VoidHeartEntities.ARMORED_CONVOY, ArmoredConvoyRender::new);
        EntityRenderers.register(net.voxelindustry.voidheart.common.content.underway.UnderwayTools.JAMMING_SPOOL_ENTITY, net.minecraft.client.renderer.entity.ThrownItemRenderer::new);
        EntityRenderers.register(VoidHeartEntities.KERNACIAN_MESS, net.voxelindustry.voidheart.client.render.atelier.KernacianMessRender::new);
        EntityRenderers.register(VoidHeartEntities.HURLED_ANVIL, context -> new net.voxelindustry.voidheart.client.render.TumblingBlockRender<>(context, net.voxelindustry.voidheart.common.content.atelier.mess.HurledAnvil::state));
        EntityRenderers.register(VoidHeartEntities.ATELIER_GUN, net.voxelindustry.voidheart.client.render.atelier.AtelierGunRender::new);
        EntityRenderers.register(VoidHeartEntities.TREANT, TreantRender::new);
        EntityRenderers.register(VoidHeartEntities.MARIONETTE_SOLDIER,
                context -> new MarionetteRender<>(context, MarionetteSoldierModel.LAYER, MarionetteSoldierModel::new, "marionette_soldier", 0.4F));
        EntityRenderers.register(VoidHeartEntities.MARIONETTE_DANCER,
                context -> new MarionetteRender<>(context, MarionetteDancerModel.LAYER, MarionetteDancerModel::new, "marionette_dancer", 0.3F));
        EntityRenderers.register(VoidHeartEntities.MARIONETTE_JESTER,
                context -> new MarionetteRender<>(context, MarionetteJesterModel.LAYER, MarionetteJesterModel::new, "marionette_jester", 0.35F));
        // A string's thread is drawn by its puppet's renderer
        EntityRenderers.register(VoidHeartEntities.MARIONETTE_STRING, NoopRenderer::new);
        EntityRenderers.register(VoidHeartEntities.MARIONETTE_KNIFE, MarionetteKnifeRender::new);
        EntityRenderers.register(VoidHeartEntities.SENTINEL_STATUE, SentinelStatueRender::new);
        EntityRenderers.register(VoidHeartEntities.FOREMAN, ForemanRender::new);
        EntityRenderers.register(VoidHeartEntities.SENESCHAL, SeneschalRender::new);
        EntityRenderers.register(VoidHeartEntities.AUROCHS, AurochsRender::new);
        EntityRenderers.register(VoidHeartEntities.PENITENT, PenitentRender::new);
        EntityRenderers.register(VoidHeartEntities.SANDCLAD, SandcladRender::new);
        EntityRenderers.register(VoidHeartEntities.PEACOCK, PeacockRender::new);
        EntityRenderers.register(VoidHeartEntities.PEACOCK_GEM, PeacockGemRender::new);
        EntityRenderers.register(VoidHeartEntities.UNDERSTUDY, UnderstudyRender::new);
        EntityRenderers.register(VoidHeartEntities.CANTOR, CantorRender::new);
        EntityRenderers.register(VoidHeartEntities.UNDERTOW, UndertowRender::new);
        EntityRenderers.register(VoidHeartEntities.CAP_MOTHER, CapMotherRender::new);
        EntityRenderers.register(VoidHeartEntities.CAP_SPROUT, CapSproutRender::new);
        EntityRenderers.register(VoidHeartEntities.GAPING_BAIT, GapingBaitRender::new);
        EntityRenderers.register(VoidHeartEntities.THROWN_GLEBE_FRUIT, net.minecraft.client.renderer.entity.ThrownItemRenderer::new);
        EntityRenderers.register(VoidHeartEntities.CAP_SPORE, context -> new GlowQuadRender<>(context, texture("cap_spore"), 0.18F));
        EntityRenderers.register(VoidHeartEntities.COLONY_BELL, ColonyBellRender::new);
        EntityRenderers.register(VoidHeartEntities.BUDDED_BELL, ColonyBellRender::new);
        EntityRenderers.register(VoidHeartEntities.DEVOURING_MAW, DevouringMawRender::new);
        EntityRenderers.register(VoidHeartEntities.COURT_DOUBLE, CourtDoubleRender::new);
        EntityRenderers.register(VoidHeartEntities.SHED_SKIN, net.voxelindustry.voidheart.client.body.shedskin.ShedSkinRender::new);
        EntityRenderers.register(VoidHeartEntities.ROOT_SPREAD, RootSpreadRender::new);
        EntityRenderers.register(VoidHeartEntities.RIME_GLAZE, RimeGlazeRender::new);
        EntityRenderers.register(VoidHeartEntities.SWING_CHAIN, SwingChainRender::new);
        ModelLayerRegistry.registerModelLayer(net.voxelindustry.voidheart.client.model.mob.LammergeierModel.LAYER, net.voxelindustry.voidheart.client.model.mob.LammergeierModel::createBodyLayer);
        EntityRenderers.register(VoidHeartEntities.LAMMERGEIER, LammergeierRender::new);
        ModelLayerRegistry.registerModelLayer(net.voxelindustry.voidheart.client.model.mob.WyvernModel.LAYER, net.voxelindustry.voidheart.client.model.mob.WyvernModel::createBodyLayer);
        EntityRenderers.register(VoidHeartEntities.WYVERN, WyvernRender::new);
        EntityRenderers.register(VoidHeartEntities.UNDERWAY_KEY, UnderwayKeyRender::new);
        EntityRenderers.register(net.voxelindustry.voidheart.common.content.trawler.TrawlerContent.SET_ANCHOR, net.voxelindustry.voidheart.client.render.TrawlAnchorRender::new);
        UnderwaySecurityRenderers.register();

        ModelLayerRegistry.registerModelLayer(ChangelingBudModel.LAYER, ChangelingBudModel::createBodyLayer);
        LivingEntityRenderLayerRegistrationCallback.EVENT.register((type, renderer, helper, context) ->
        {
            var changeling = ChangelingLayer.of(type, renderer, context.bakeLayer(ChangelingBudModel.LAYER), context.getModelSet());
            if (changeling != null)
                helper.register(changeling);
            if (renderer instanceof AvatarRenderer<?> avatar)
            {
                helper.register(new BarnacleGrowthLayer(avatar, context.bakeLayer(BarnacleGrowthModel.LAYER)));
                helper.register(new VoidArmorLayer(avatar, context.getModelSet()));
                helper.register(new StigmaLayer(avatar));
                helper.register(new net.voxelindustry.voidheart.client.body.farhand.WristLayer(avatar));
                helper.register(new net.voxelindustry.voidheart.client.body.shedskin.SeamLayer(avatar));
                helper.register(new net.voxelindustry.voidheart.client.body.bearing.SplinterLayer(avatar));
                helper.register(new net.voxelindustry.voidheart.client.body.unfinished.OrganLayer(avatar));
            }
            // Any mob can be remembered under Insight brewed with Memoriam, but wraiths show through walls anyway
            if (!InsightMemory.ignores(type))
                helper.register(memoryLayer(renderer));
            // A Void Armor's spectral lens shows any living thing, wraiths and other players too
            helper.register(spectralLayer(renderer));
            helper.register(sensedLayer(renderer));
            if (!(renderer instanceof AvatarRenderer<?>))
                helper.register(eliteLayer(renderer));
        });
    }

    @SuppressWarnings({ "unchecked", "rawtypes" })
    private static EliteFlameRender<?, ?> eliteLayer(LivingEntityRenderer<?, ?, ?> renderer)
    {
        return new EliteFlameRender(renderer);
    }

    @SuppressWarnings({ "unchecked", "rawtypes" })
    private static InsightSilhouetteLayer<?, ?> memoryLayer(LivingEntityRenderer<?, ?, ?> renderer)
    {
        return new InsightSilhouetteLayer(renderer, state -> ((FabricRenderState) state).getDataOrDefault(InsightMemory.ALPHA, 0F));
    }

    @SuppressWarnings({ "unchecked", "rawtypes" })
    private static InsightSilhouetteLayer<?, ?> sensedLayer(LivingEntityRenderer<?, ?, ?> renderer)
    {
        return new InsightSilhouetteLayer(renderer, state -> ((FabricRenderState) state).getDataOrDefault(SensedFoes.KEY, 0F), SensedFoes.COLOR);
    }

    @SuppressWarnings({ "unchecked", "rawtypes" })
    private static SpectralSilhouetteLayer<?, ?> spectralLayer(LivingEntityRenderer<?, ?, ?> renderer)
    {
        return new SpectralSilhouetteLayer(renderer);
    }

    private static EntityRendererProvider<CorruptedCrab> crab(CorruptedCrab.Size size)
    {
        return context -> new CorruptedCrabRender(context, size);
    }

    private static Identifier texture(String name)
    {
        return Identifier.fromNamespaceAndPath(MODID, "textures/entity/" + name + ".png");
    }
}
