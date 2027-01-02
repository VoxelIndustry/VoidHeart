package net.voxelindustry.voidheart;

import net.voxelindustry.voidheart.client.render.RavenousBitePreview;
import net.voxelindustry.voidheart.client.render.sin.SinClientModels;
import net.voxelindustry.voidheart.client.render.sin.SinFlare;
import net.voxelindustry.voidheart.client.render.sin.SinTooltip;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientBlockEntityEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.client.particle.v1.ParticleGroupRegistry;
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.minecraft.client.particle.FlameParticle;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.voxelindustry.voidheart.client.render.BarrierWaveTracker;
import net.voxelindustry.voidheart.client.ClarityFog;
import net.voxelindustry.voidheart.client.OilEmbers;
import net.voxelindustry.voidheart.client.levitation.LevitationClient;
import net.voxelindustry.voidheart.client.research.SkinGlints;
import net.voxelindustry.voidheart.client.BrewTooltip;
import net.voxelindustry.voidheart.client.InsightMemory;
import net.voxelindustry.voidheart.client.apparatus.ShieldHits;
import eu.pb4.trinkets.api.client.TrinketRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ClientTooltipComponentCallback;
import net.voxelindustry.voidheart.client.apparatus.ApparatusWornRender;
import net.voxelindustry.voidheart.client.apparatus.ClientApparatusTooltip;
import net.voxelindustry.voidheart.client.armor.ArmorHud;
import net.voxelindustry.voidheart.client.armor.ArmorSight;
import net.voxelindustry.voidheart.client.armor.ArmorWings;
import net.voxelindustry.voidheart.client.render.mob.DormantTreantRender;
import net.voxelindustry.voidheart.client.apparatus.ShieldHud;
import net.voxelindustry.voidheart.client.screen.LineScreen;
import net.voxelindustry.voidheart.client.secondheart.HeartBurstRender;
import net.voxelindustry.voidheart.client.render.crystal.CrystalCradleRender;
import net.voxelindustry.voidheart.client.render.crystal.CrystalHabitTooltip;
import net.voxelindustry.voidheart.client.secondheart.HeartCradleRender;
import net.voxelindustry.voidheart.common.content.conquest.factory.FactoryContent;
import net.voxelindustry.voidheart.common.content.crystal.CrystalContent;
import net.voxelindustry.voidheart.client.secondheart.VentricleTearRender;
import net.voxelindustry.voidheart.common.content.secondheart.ventricle.TwinVentricleContent;
import net.voxelindustry.voidheart.client.secondheart.HeartDissolve;
import net.voxelindustry.voidheart.client.secondheart.HeartMoteParticle;
import net.voxelindustry.voidheart.client.secondheart.SecondHeartHud;
import net.voxelindustry.voidheart.client.render.temple.MosaicDoorHint;
import net.voxelindustry.voidheart.common.content.apparatus.ApparatusTooltip;
import net.voxelindustry.voidheart.client.apparatus.ShieldRuneRender;
import net.voxelindustry.voidheart.client.screen.ApparatusScreen;
import net.voxelindustry.voidheart.client.screen.ArmorKeyArranging;
import net.voxelindustry.voidheart.client.screen.GravingScreen;
import net.voxelindustry.voidheart.client.render.GravingTableRender;
import net.voxelindustry.voidheart.client.render.rune.ComplexRender;
import net.voxelindustry.voidheart.common.content.rune.complex.ComplexPayloads;
import net.voxelindustry.voidheart.client.render.rune.RuneBoltRender;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.voxelindustry.voidheart.client.particle.RuneGlyphParticle;
import net.voxelindustry.voidheart.common.content.rune.Litanies;
import net.voxelindustry.voidheart.common.content.rune.RuneContent;
import net.voxelindustry.voidheart.client.screen.VoidArmorScreen;
import net.voxelindustry.voidheart.client.screen.HoardScreen;
import net.voxelindustry.voidheart.common.content.hoard.HoardContent;
import net.voxelindustry.voidheart.common.content.hoard.HoardMenu;
import net.voxelindustry.voidheart.common.content.hoard.HoardPayloads;
import net.voxelindustry.voidheart.common.content.works.WorksPayloads;
import net.voxelindustry.voidheart.client.render.armor.ParkedArmorRender;
import net.voxelindustry.voidheart.client.render.armor.VoidArmorBaseRender;
import net.voxelindustry.voidheart.common.content.armor.VoidArmorContent;
import net.voxelindustry.voidheart.client.screen.BlueprintScreen;
import net.voxelindustry.voidheart.client.render.blight.BlessedCradleRender;
import net.voxelindustry.voidheart.client.render.blight.BlightEdgeRender;
import net.voxelindustry.voidheart.client.render.blight.HarvestWraithRender;
import net.voxelindustry.voidheart.client.render.blight.EclipseThreadRender;
import net.voxelindustry.voidheart.client.armor.ArmorModulesRender;
import net.voxelindustry.voidheart.client.render.BuildProjectorRender;
import net.voxelindustry.voidheart.client.render.RecordCornersRender;
import net.voxelindustry.voidheart.client.render.blight.FallThroughLook;
import net.voxelindustry.voidheart.client.render.blight.HoleLook;
import net.voxelindustry.voidheart.client.render.blight.PunctureRender;
import net.voxelindustry.voidheart.common.content.blight.BlueprintPayloads;
import net.voxelindustry.voidheart.common.content.apparatus.ShieldPayloads;
import net.voxelindustry.voidheart.common.content.apparatus.ShieldingApparatusItem;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.voxelindustry.voidheart.client.OilTooltip;
import net.voxelindustry.voidheart.client.GearRuneTooltip;
import net.voxelindustry.voidheart.client.render.PermeableBarrierRender;
import net.voxelindustry.voidheart.client.render.WeaverPreviewRender;
import net.voxelindustry.voidheart.client.render.mob.VoidMobRenderers;
import net.voxelindustry.voidheart.client.ArmillaryTremor;
import net.voxelindustry.voidheart.client.render.ArmillaryRender;
import net.voxelindustry.voidheart.client.render.ArmillaryRiftRender;
import net.voxelindustry.voidheart.client.screen.ArmillaryScreen;
import net.voxelindustry.voidheart.common.content.armillary.ArmillaryPayloads;
import net.voxelindustry.voidheart.common.content.repair.MendingAltarTile;
import net.voxelindustry.voidheart.common.content.wraithveil.WallPassages;
import net.voxelindustry.voidheart.client.screen.PermeableBarrierScreen;
import net.voxelindustry.voidheart.client.screen.ResearchScreen;
import net.voxelindustry.voidheart.client.screen.GlyphToast;
import net.voxelindustry.voidheart.client.screen.ResearchToast;
import net.voxelindustry.voidheart.common.content.research.KnowledgePayloads;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.voxelindustry.voidheart.common.content.permeablebarrier.BarrierWavePayload;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.setup.VoidHeartMenus;

import java.util.List;
import java.util.Set;
import net.voxelindustry.voidheart.client.curse.CurseDirector;
import net.voxelindustry.voidheart.client.curse.CurseBearers;
import net.voxelindustry.voidheart.client.curse.StigmaPresences;
import net.voxelindustry.voidheart.client.curse.TitheBearers;
import net.voxelindustry.voidheart.client.render.AvengingReachRender;
import net.voxelindustry.voidheart.client.render.KleinStarRender;
import net.voxelindustry.voidheart.client.render.WallPassageRender;
import net.voxelindustry.voidheart.client.model.VoidHeartModelLoadingPlugin;
import net.voxelindustry.voidheart.client.particle.ShroudMoteParticle;
import net.voxelindustry.voidheart.client.particle.AsphodelMoteParticle;
import net.voxelindustry.voidheart.client.particle.ShroudSmokeParticle;
import net.voxelindustry.voidheart.client.render.shroud.ShroudAltarRender;
import net.voxelindustry.voidheart.client.particle.DepthsShoals;
import net.voxelindustry.voidheart.client.particle.MarineSnowParticle;
import net.voxelindustry.voidheart.client.particle.ShoalSpeckParticle;
import net.voxelindustry.voidheart.client.particle.SmokerGlowParticle;
import net.voxelindustry.voidheart.client.particle.rime.RimeFlakeParticle;
import net.voxelindustry.voidheart.client.particle.rime.RimeGlintParticle;
import net.voxelindustry.voidheart.client.particle.geode.CrystalShardParticle;
import net.voxelindustry.voidheart.client.particle.geode.GeodeSparkleParticle;
import net.voxelindustry.voidheart.common.content.geode.GeodeContent;
import net.voxelindustry.voidheart.common.content.geode.GeodeCrystal;
import net.voxelindustry.voidheart.client.particle.rime.RimeGustParticle;
import net.voxelindustry.voidheart.client.particle.rime.RimeHazeParticle;
import net.voxelindustry.voidheart.client.render.rime.FrozenEffigyRender;
import net.voxelindustry.voidheart.client.render.rime.LooseIcicleRender;
import net.voxelindustry.voidheart.client.particle.saltpits.SaltPitsParticle;
import net.voxelindustry.voidheart.common.content.saltpits.RunawayCart;
import net.voxelindustry.voidheart.common.content.saltpits.SaltPitsContent;
import net.voxelindustry.voidheart.common.content.rime.RimeContent;
import net.voxelindustry.voidheart.common.content.theatre.TheatreContent;
import net.voxelindustry.voidheart.client.particle.SmokerPlumeParticle;
import net.voxelindustry.voidheart.client.particle.VoidFireParticle;
import net.voxelindustry.voidheart.client.particle.FuneraryFlameParticle;
import net.voxelindustry.voidheart.client.render.mausoleum.FuneraryOrbRender;
import net.voxelindustry.voidheart.client.render.mausoleum.SarcophagusRender;
import net.voxelindustry.voidheart.client.particle.AltarItemParticle;
import net.voxelindustry.voidheart.client.particle.OfferingStreamParticle;
import net.voxelindustry.voidheart.client.particle.AltarVoidFillingParticle;
import net.voxelindustry.voidheart.client.particle.EyeBeamParticle;
import net.voxelindustry.voidheart.client.model.ShoulderEyeModel;
import net.voxelindustry.voidheart.client.model.VigilFigureModel;
import net.voxelindustry.voidheart.client.render.ShoulderEyeRender;
import net.voxelindustry.voidheart.common.content.shouldereye.ShoulderEyeEntity;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.client.particle.GeometryParticle;
import net.voxelindustry.voidheart.client.particle.PortalFrameParticle;
import net.voxelindustry.voidheart.client.particle.KnowledgeGlyphParticle;
import net.voxelindustry.voidheart.client.particle.KnowledgeMoteParticle;
import net.voxelindustry.voidheart.client.particle.ShatterForgeItemParticle;
import net.voxelindustry.voidheart.client.particle.ShatterForgeRuneParticle;
import net.voxelindustry.voidheart.client.render.ExperienceSkullRender;
import net.voxelindustry.voidheart.client.render.EyeBottleRender;
import net.voxelindustry.voidheart.client.render.FloatingItemRender;
import net.voxelindustry.voidheart.client.render.RunePedestalRender;
import net.voxelindustry.voidheart.client.render.AnchorGlintRender;
import net.voxelindustry.voidheart.client.render.RiftGlintRender;
import net.voxelindustry.voidheart.common.content.armillary.RiftGlints;
import net.voxelindustry.voidheart.client.render.AnchorWaypointRender;
import net.voxelindustry.voidheart.client.render.abomination.ChimeLinkRender;
import net.voxelindustry.voidheart.common.ley.anchor.AnchorGlints;
import net.voxelindustry.voidheart.client.render.LeyDebugRender;
import net.voxelindustry.voidheart.client.render.divining.LeyDiviningRender;
import net.voxelindustry.voidheart.client.render.energy.EnergyClientSetup;
import net.voxelindustry.voidheart.client.render.conquest.LastDescent;
import net.voxelindustry.voidheart.client.render.conquest.WarLean;
import net.voxelindustry.voidheart.client.render.conquest.WarTables;
import net.voxelindustry.voidheart.client.render.conquest.last.LastStanding;
import net.voxelindustry.voidheart.client.sound.last.LastSounds;
import net.voxelindustry.voidheart.client.render.oculus.OculusControls;
import net.voxelindustry.voidheart.client.render.oculus.OculusFigurine;
import net.voxelindustry.voidheart.client.render.oculus.OculusLeyLayer;
import net.voxelindustry.voidheart.client.render.oculus.OculusMarkers;
import net.voxelindustry.voidheart.common.content.conquest.last.LastPayloads;
import net.voxelindustry.voidheart.common.content.conquest.lens.AdriftPayloads;
import net.voxelindustry.voidheart.common.content.conquest.lens.FrontPayloads;
import net.voxelindustry.voidheart.common.content.conquest.lens.WarPayloads;
import net.voxelindustry.voidheart.common.content.oculus.OculusLeyPayloads;
import net.voxelindustry.voidheart.common.content.oculus.OculusEntityPayloads;
import net.voxelindustry.voidheart.client.render.oculus.OculusRenderer;
import net.voxelindustry.voidheart.client.render.oculus.OculusSky;
import net.voxelindustry.voidheart.common.content.oculus.OculusChunkPayloads;
import net.voxelindustry.voidheart.common.content.oculus.OculusSightPayloads;
import net.voxelindustry.voidheart.client.render.oculus.OculusBeholderLayer;
import net.fabricmc.fabric.api.client.rendering.v1.PictureInPictureRendererRegistry;
import net.voxelindustry.voidheart.client.render.ScenePictureRender;
import net.voxelindustry.voidheart.client.render.BeholderRender;
import net.voxelindustry.voidheart.client.screen.TravelMapScreen;
import net.voxelindustry.voidheart.common.ley.anchor.AnchorPayloads;
import net.voxelindustry.voidheart.client.render.ShatterForgeRender;
import net.voxelindustry.voidheart.client.render.RavenousCollectorRender;
import net.voxelindustry.voidheart.client.render.CogitantRender;
import net.voxelindustry.voidheart.client.render.KnowledgeColumnRender;
import net.voxelindustry.voidheart.client.render.MeatProxyRender;
import net.voxelindustry.voidheart.client.render.VoidLoomRender;
import net.voxelindustry.voidheart.client.render.KnowledgeRepositoryRender;
import net.voxelindustry.voidheart.client.render.RavenousRelayRender;
import net.voxelindustry.voidheart.client.render.RavenousStorageRender;
import net.voxelindustry.voidheart.client.render.RavenousStorageMatrixRender;
import net.voxelindustry.voidheart.client.render.GreatRavenousStorageRender;
import net.voxelindustry.voidheart.client.render.RelayLinkPreviewRender;
import net.voxelindustry.voidheart.client.render.RiftKeyPreviewRender;
import net.voxelindustry.voidheart.client.render.CabinetHighlightRender;
import net.voxelindustry.voidheart.client.render.ForgeSlotHintRender;
import net.voxelindustry.voidheart.client.render.temple.MosaicStare;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.voxelindustry.voidheart.client.render.temple.MosaicWakeRender;
import net.voxelindustry.voidheart.client.render.KnowledgeColumnOutline;
import net.voxelindustry.voidheart.client.render.tormenter.MalignantTormenterRender;
import net.minecraft.client.renderer.special.SpecialModelRenderers;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.client.render.tormenter.MalignantTormenterItemRender;
import net.voxelindustry.voidheart.client.render.tormenter.TormenterHeads;
import net.voxelindustry.voidheart.client.render.VoidAltarRender;
import net.voxelindustry.voidheart.client.render.VoidHeartRender;
import net.voxelindustry.voidheart.common.content.pillar.VoidPillarTile;
import net.voxelindustry.voidheart.common.content.athanor.CrucibleTile;
import net.voxelindustry.voidheart.client.render.AthanorRender;
import net.voxelindustry.voidheart.client.render.PlacedFlasksRender;
import net.voxelindustry.voidheart.common.content.divining.LeySightPayload;
import net.voxelindustry.voidheart.common.ley.LeyDebugPayload;
import net.voxelindustry.voidheart.common.content.shatterforge.ShatterForgeTile;
import net.voxelindustry.voidheart.common.setup.VoidHeartTiles;

import static net.voxelindustry.voidheart.VoidHeart.*;

public class VoidHeartClient implements ClientModInitializer
{
    @Override
    public void onInitializeClient()
    {
        net.voxelindustry.voidheart.client.render.VoidHeartPipelines.init();
        ModelLoadingPlugin.register(new VoidHeartModelLoadingPlugin());
        PictureInPictureRendererRegistry.register(context -> new ScenePictureRender());
        PictureInPictureRendererRegistry.register(context -> new net.voxelindustry.voidheart.client.render.star.StarWindowRender());
        PictureInPictureRendererRegistry.register(context -> new net.voxelindustry.voidheart.client.render.conquest.last.HallRender());

        // A forge source pillar raises its item to the forge item height so the beam runs level
        BlockEntityRenderers.register(VoidHeartTiles.VOID_PILLAR, ctx -> new FloatingItemRender<VoidPillarTile>(ctx, VoidPillarTile::getStack,
                pillar -> pillar.isForgeSource() ? 1.2 : 1.1));
        BlockEntityRenderers.register(VoidHeartTiles.BLESSED_CRADLE, BlessedCradleRender::new);
        BlockEntityRenderers.register(RuneContent.RUNE_PEDESTAL_TILE, RunePedestalRender::new);
        BlockEntityRenderers.register(net.voxelindustry.voidheart.common.content.underway.convoy.pylon.PylonContent.CONTRAVOID_PYLON_TILE, net.voxelindustry.voidheart.client.render.underway.ContravoidPylonRender::new);
        BlockEntityRenderers.register(net.voxelindustry.voidheart.common.content.palatine.wreck.WreckContent.WRECK_TILE, net.voxelindustry.voidheart.client.render.palatine.wreck.WreckRender::new);
        BlockEntityRenderers.register(net.voxelindustry.voidheart.common.content.palatine.wreck.WreckContent.PYLON_TILE, net.voxelindustry.voidheart.client.render.palatine.wreck.DisruptionPylonRender::new);
        BlockEntityRenderers.register(net.voxelindustry.voidheart.common.energy.fold.FoldContent.REVERSE_FIELD_FOLD_TILE, net.voxelindustry.voidheart.client.render.fold.ReverseFieldFoldRender::new);
        BlockEntityRenderers.register(net.voxelindustry.voidheart.common.invasion.cannon.CannonContent.CONTRAVOID_CANNON_TILE, net.voxelindustry.voidheart.client.render.invasion.ContravoidCannonRender::new);
        BlockEntityRenderers.register(VoidHeartTiles.SHROUD_ALTAR, ShroudAltarRender::new);
        BlockEntityRenderers.register(net.voxelindustry.voidheart.common.content.glebe.GlebeContent.GLEBE_THICKET_TILE, net.voxelindustry.voidheart.client.glebe.GlebeThicketRender::new);
        BlockEntityRenderers.register(net.voxelindustry.voidheart.common.content.recollection.RecollectionContent.BUILD_PROJECTOR_TILE, BuildProjectorRender::new);
        BlockEntityRenderers.register(VoidHeartTiles.FUNERARY_ORB, FuneraryOrbRender::new);
        BlockEntityRenderers.register(VoidHeartTiles.SARCOPHAGUS, SarcophagusRender::new);
        BlockEntityRenderers.register(VoidHeartTiles.VOID_ALTAR, VoidAltarRender::new);
        // A bundle's dark changes no light the engine holds, so the meshes it reaches are redrawn by hand
        net.voxelindustry.voidheart.common.content.allicium.AlliciumBundleTile.clientRedraw = (level, sections) ->
        {
            if (level instanceof net.minecraft.client.multiplayer.ClientLevel clientLevel)
                clientLevel.setSectionRangeDirty(sections[0], sections[1], sections[2], sections[3], sections[4], sections[5]);
        };
        // Both machines hum while they work, swelling as the altar warms and as the forge's beam forms
        // Lit lamps near either stay violet until its rift has closed or its beam has gone
        net.voxelindustry.voidheart.common.content.altar.VoidAltarTile.clientWork = altar ->
        {
            net.voxelindustry.voidheart.client.sound.MachineHum.follow(altar, net.voxelindustry.voidheart.common.setup.VoidHeartSounds.ALTAR_HUM,
                    () -> altar.isCrafting() ? Math.min(1F, altar.getWarmProgress() / (float) net.voxelindustry.voidheart.common.content.altar.VoidAltarTile.WARMING_TIME) : 0);
            net.voxelindustry.voidheart.client.lamp.LampGlow.follow(altar, altar.isCrafting() || altar.getCoolProgress() > 0);
        };
        net.voxelindustry.voidheart.common.content.shatterforge.ShatterForgeTile.clientWork = forge ->
        {
            net.voxelindustry.voidheart.client.sound.MachineHum.follow(forge, net.voxelindustry.voidheart.common.setup.VoidHeartSounds.FORGE_HUM,
                    () -> forge.isCrafting() ? forge.getBeamFormation(0) : 0);
            net.voxelindustry.voidheart.client.lamp.LampGlow.follow(forge, forge.isCrafting() || forge.getBeamFormation(1) > 0);
        };
        net.voxelindustry.voidheart.client.lamp.LampGlow.register();
        // The athanor simmers while it brews, lower on a weak supply; the armillary's rings hum as they scan and search
        net.voxelindustry.voidheart.common.content.athanor.AthanorTile.clientSounds = athanor -> net.voxelindustry.voidheart.client.sound.MachineHum.follow(athanor,
                net.voxelindustry.voidheart.common.setup.VoidHeartSounds.ATHANOR_SIMMER,
                () -> !athanor.isBrewing() ? 0 : switch (athanor.getPower())
                {
                    case UNPOWERED -> 0;
                    case WEAK -> 0.5;
                    default -> 1;
                });
        net.voxelindustry.voidheart.common.content.armillary.ArmillaryTile.clientSounds = armillary -> net.voxelindustry.voidheart.client.sound.MachineHum.follow(
                armillary, net.voxelindustry.voidheart.common.setup.VoidHeartSounds.ARMILLARY_HUM, armillary::humStrength, armillary::humPitch);
        // Leaving a world stops its sounds without a last tick, so the hums it played are forgotten with it
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> net.voxelindustry.voidheart.client.sound.MachineHum.clear());
        BlockEntityRenderers.register(net.voxelindustry.voidheart.common.invasion.InvasionContent.BREACH_CORE_TILE, net.voxelindustry.voidheart.client.render.invasion.BreachTearRender::new);
        BlockEntityRenderers.register(net.voxelindustry.voidheart.common.invasion.InvasionContent.KEEP_TEAR_TILE, net.voxelindustry.voidheart.client.render.invasion.KeepTearRender::new);
        BlockEntityRenderers.register(net.voxelindustry.voidheart.common.invasion.InvasionContent.OUTPOST_BEACON_TILE, net.voxelindustry.voidheart.client.render.invasion.OutpostBeamRender::new);
        net.voxelindustry.voidheart.client.render.invasion.InvasionClient.register();
        net.voxelindustry.voidheart.client.render.keep.RisingPieceRender.register();
        net.voxelindustry.voidheart.client.render.keep.HallFoldRender.register();
        BlockEntityRenderers.register(net.voxelindustry.voidheart.common.content.atelier.AtelierContent.TUBE_LATTICE_TILE,
                net.voxelindustry.voidheart.client.render.atelier.TubeLatticeRender::new);
        BlockEntityRenderers.register(net.voxelindustry.voidheart.common.content.atelier.AtelierContent.ATELIER_LOCK_TILE,
                net.voxelindustry.voidheart.client.render.atelier.AtelierLockRender::new);
        BlockEntityRenderers.register(net.voxelindustry.voidheart.common.content.atelier.AtelierContent.ATELIER_DRAWN_PROP_TILE,
                net.voxelindustry.voidheart.client.render.atelier.AtelierDrawnPropRender::new);
        BlockEntityRenderers.register(net.voxelindustry.voidheart.common.content.atelier.AtelierContent.ATELIER_ORRERY_TILE,
                net.voxelindustry.voidheart.client.render.atelier.AtelierOrreryRender::new);
        BlockEntityRenderers.register(net.voxelindustry.voidheart.common.content.hoard.HoardContent.HOARD_COFFER_TILE,
                net.voxelindustry.voidheart.client.render.HoardCofferRender::new);
        BlockEntityRenderers.register(net.voxelindustry.voidheart.common.content.trawler.TrawlerContent.TRAWLER_CROWN_TILE,
                net.voxelindustry.voidheart.client.render.TrawlerCrownRender::new);
        BlockEntityRenderers.register(net.voxelindustry.voidheart.common.content.abysswell.WellContent.WELL_HEART_TILE,
                net.voxelindustry.voidheart.client.render.abysswell.WellHeartRender::new);
        BlockEntityRenderers.register(net.voxelindustry.voidheart.common.content.star.nursery.NurseryContent.KINDLING_LANCE_TILE,
                net.voxelindustry.voidheart.client.render.star.KindlingLanceRender::new);
        net.voxelindustry.voidheart.client.render.abysswell.WellMirrors.register();
        // The tool floats where the void altar's item does, the mending altar being its shape in amber
        BlockEntityRenderers.register(VoidHeartTiles.MENDING_ALTAR, ctx -> new FloatingItemRender<MendingAltarTile>(ctx, MendingAltarTile::getTool, 1 + 2 / 16D,
                tile -> tile.getTool().isDamageableItem() ? 1D - (double) tile.getTool().getDamageValue() / tile.getTool().getMaxDamage() : -1));
        BlockEntityRenderers.register(VoidHeartTiles.DORMANT_TREANT, DormantTreantRender::new);
        BlockEntityRenderers.register(net.voxelindustry.voidheart.common.content.abomination.AbominationContent.WIND_CHIME_TILE,
                net.voxelindustry.voidheart.client.render.abomination.WindChimeRender::new);
        BlockEntityRenderers.register(net.voxelindustry.voidheart.common.content.abomination.AbominationContent.PERENNIAL_CABBAGE_TILE,
                net.voxelindustry.voidheart.client.render.abomination.PerennialCabbageRender::new);
        BlockEntityRenderers.register(net.voxelindustry.voidheart.common.content.abomination.AbominationContent.AMALGAMATION_ORGAN_TILE,
                net.voxelindustry.voidheart.client.render.abomination.KnittingRender::new);
        net.voxelindustry.voidheart.client.abomination.SensedFoes.register();
        net.voxelindustry.voidheart.client.abomination.IndwellingClient.register();
        net.voxelindustry.voidheart.client.abomination.CreatureHealthHud.register();
        net.voxelindustry.voidheart.client.abomination.WraithVeilClient.register();
        net.voxelindustry.voidheart.client.abomination.organ.OrganVoices.register();
        BlockEntityRenderers.register(VoidHeartTiles.SANDFALL_SOURCE, net.voxelindustry.voidheart.client.render.glassed.SandfallRender::new);
        BlockEntityRenderers.register(VoidHeartTiles.CRAB_MOUND, net.voxelindustry.voidheart.client.render.glassed.CrabMoundRender::new);
        HudElementRegistry.attachElementAfter(VanillaHudElements.MISC_OVERLAYS, Identifier.fromNamespaceAndPath(VoidHeart.MODID, "sandfall"),
                net.voxelindustry.voidheart.client.render.glassed.SandfallOverlay::extract);
        BlockEntityRenderers.register(VoidHeartTiles.ATHANOR, AthanorRender::new);
        BlockEntityRenderers.register(VoidHeartTiles.PLACED_FLASKS, PlacedFlasksRender::new);
        BlockEntityRenderers.register(HoardContent.HOARD_SHELF_TILE, net.voxelindustry.voidheart.client.render.HoardShelfRender::new);
        BlockEntityRenderers.register(VoidHeartTiles.CRUCIBLE, ctx -> new FloatingItemRender<CrucibleTile>(ctx, CrucibleTile::getStack, 0.8));
        BlockEntityRenderers.register(VoidHeartTiles.VOID_HEART, VoidHeartRender::new);
        BlockEntityRenderers.register(VoidHeartTiles.EXPERIENCE_SKULL, ExperienceSkullRender::new);
        BlockEntityRenderers.register(VoidHeartTiles.EYE_BOTTLE, EyeBottleRender::new);
        BlockEntityRenderers.register(VoidHeartTiles.SHATTER_FORGE, ctx -> new ShatterForgeRender(ctx));
        BlockEntityRenderers.register(VoidHeartTiles.RAVENOUS_COLLECTOR, RavenousCollectorRender::new);
        BlockEntityRenderers.register(VoidHeartTiles.PERMEABLE_BARRIER, PermeableBarrierRender::new);
        BlockEntityRenderers.register(VoidHeartTiles.BEHOLDER, BeholderRender::new);
        EnergyClientSetup.register();

        ModelLayerRegistry.registerModelLayer(ShoulderEyeModel.LAYER, ShoulderEyeModel::createBodyLayer);
        ModelLayerRegistry.registerModelLayer(VigilFigureModel.LAYER, VigilFigureModel::createBodyLayer);
        EntityRendererRegistry.register(VoidHeartEntities.SHOULDER_EYE, ShoulderEyeRender::new);
        net.voxelindustry.voidheart.client.render.mob.VoidMobRenderers.register();
        ShoulderEyeEntity.hiddenFromLocalPick = eye ->
        {
            var player = Minecraft.getInstance().player;
            return player != null && player.getId() == eye.getOwnerId();
        };

        MenuScreens.register(VoidHeartMenus.PERMEABLE_BARRIER, PermeableBarrierScreen::new);
        MenuScreens.register(VoidHeartMenus.KNOWLEDGE_REPOSITORY, ResearchScreen::new);
        MenuScreens.register(VoidHeartMenus.ARMILLARY, ArmillaryScreen::new);
        MenuScreens.register(net.voxelindustry.voidheart.common.content.abomination.AbominationContent.AMALGAMATION_ORGAN_MENU, net.voxelindustry.voidheart.client.screen.AmalgamationOrganScreen::new);
        ClientPlayNetworking.registerGlobalReceiver(net.voxelindustry.voidheart.common.content.abomination.organ.KeptPayloads.Legacy.TYPE, (payload, context) ->
        {
            if (context.player().containerMenu instanceof net.voxelindustry.voidheart.common.content.abomination.organ.AmalgamationOrganMenu menu)
                menu.setLegacy(payload.entries());
        });
        ClientPlayNetworking.registerGlobalReceiver(net.voxelindustry.voidheart.common.content.star.nursery.StarPayloads.Told.TYPE,
                (payload, context) -> net.voxelindustry.voidheart.client.screen.StarScreen.receive(payload));
        ClientPlayNetworking.registerGlobalReceiver(net.voxelindustry.voidheart.common.content.hoard.shelf.ShelfPayloads.Told.TYPE,
                (payload, context) -> net.voxelindustry.voidheart.client.screen.ShelfScreen.receive(payload));
        ClientPlayNetworking.registerGlobalReceiver(ArmillaryPayloads.View.TYPE, (payload, context) -> ArmillaryScreen.receive(payload));
        ClientPlayNetworking.registerGlobalReceiver(ArmillaryPayloads.Opened.TYPE, (payload, context) -> net.voxelindustry.voidheart.client.screen.ArmillaryToast.show(payload));
        ClientPlayNetworking.registerGlobalReceiver(ArmillaryPayloads.Tremor.TYPE, (payload, context) -> ArmillaryTremor.receive(payload));
        ClientPlayNetworking.registerGlobalReceiver(net.voxelindustry.voidheart.common.content.trawler.TrawlPayloads.Loosen.TYPE,
                (payload, context) -> net.voxelindustry.voidheart.client.render.HaulTearRender.receive(payload));
        LevelRenderEvents.COLLECT_SUBMITS.register(net.voxelindustry.voidheart.client.render.HaulTearRender::collectSubmits);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> net.voxelindustry.voidheart.client.render.HaulTearRender.clear());
        ClientPlayNetworking.registerGlobalReceiver(ComplexPayloads.Laid.TYPE, (payload, context) -> ComplexRender.receive(payload));
        ClientPlayNetworking.registerGlobalReceiver(net.voxelindustry.voidheart.common.content.rune.RuneStrainSync.Strain.TYPE,
                (payload, context) -> net.voxelindustry.voidheart.common.content.rune.RuneText.bearable = payload::bearable);
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents.CHUNK_UNLOAD.register((level, chunk) -> ComplexRender.chunkUnloaded(level, chunk.getPos().pack()));
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents.CHUNK_LOAD.register((level, chunk) -> ComplexRender.chunkLoaded(level, chunk.getPos().pack()));
        ClientPlayNetworking.registerGlobalReceiver(ComplexPayloads.Ghost.TYPE, (payload, context) -> ComplexRender.receive(payload));
        ClientPlayNetworking.registerGlobalReceiver(ComplexPayloads.Fire.TYPE, (payload, context) -> ComplexRender.receive(payload));
        ClientPlayNetworking.registerGlobalReceiver(ComplexPayloads.Look.TYPE, (payload, context) -> ComplexRender.receive(payload));
        LevelRenderEvents.COLLECT_SUBMITS.register(ComplexRender::collectSubmits);
        ClientPlayNetworking.registerGlobalReceiver(net.voxelindustry.voidheart.common.content.carving.CarvingPayloads.Laid.TYPE,
                (payload, context) -> net.voxelindustry.voidheart.client.render.carving.CarvingRender.receive(payload));
        LevelRenderEvents.COLLECT_SUBMITS.register(net.voxelindustry.voidheart.client.render.carving.CarvingRender::collectSubmits);
        net.voxelindustry.voidheart.client.render.carving.CarvingRender.register();
        ComplexRender.register();
        net.voxelindustry.voidheart.client.render.rune.RuneWaitReading.register();
        net.voxelindustry.voidheart.common.content.rune.face.RuneKeying.gravedOnClient = face -> ComplexRender.shown().stream()
                .anyMatch(complex -> complex.nodes().stream().anyMatch(node -> node.faces().contains(face)));
        ClientPlayNetworking.registerGlobalReceiver(net.voxelindustry.voidheart.common.content.rune.face.RuneRehearsals.Shown.TYPE,
                (payload, context) -> net.voxelindustry.voidheart.client.render.RehearsalRender.receive(payload));
        ClientPlayNetworking.registerGlobalReceiver(net.voxelindustry.voidheart.common.content.rune.face.RuneRehearsals.End.TYPE,
                (payload, context) -> net.voxelindustry.voidheart.client.render.RehearsalRender.receive(payload));
        LevelRenderEvents.COLLECT_SUBMITS.register(net.voxelindustry.voidheart.client.render.RehearsalRender::collectSubmits);
        ClientTickEvents.END_CLIENT_TICK.register(net.voxelindustry.voidheart.client.render.RehearsalRender::tick);
        net.voxelindustry.voidheart.common.content.creation.CreationStrandItem.clientTime = () ->
        {
            var level = Minecraft.getInstance().level;
            return level == null ? -1 : level.getGameTime();
        };
        HudElementRegistry.attachElementAfter(VanillaHudElements.MISC_OVERLAYS, Identifier.fromNamespaceAndPath(VoidHeart.MODID, "rune_rehearsal"),
                net.voxelindustry.voidheart.client.render.RehearsalRender::extractHud);
        ClientTickEvents.END_CLIENT_TICK.register(ArmillaryTremor::tickClient);
        BlockEntityRenderers.register(VoidHeartTiles.ARMILLARY, ArmillaryRender::new);
        BlockEntityRenderers.register(VoidHeartTiles.ARMILLARY_RIFT, ArmillaryRiftRender::new);
        ClientPlayNetworking.registerGlobalReceiver(KnowledgePayloads.Snapshot.TYPE, (payload, context) -> ResearchScreen.snapshot = payload);
        ClientPlayNetworking.registerGlobalReceiver(KnowledgePayloads.AstraAnswered.TYPE, (payload, context) ->
        {
            if (context.client().gui.screen() instanceof ResearchScreen screen)
                screen.astraAnswered(payload);
        });
        ClientPlayNetworking.registerGlobalReceiver(KnowledgePayloads.Unlocked.TYPE, (payload, context) -> net.voxelindustry.voidheart.client.ResearchUnlocks.accept(payload));
        ClientPlayNetworking.registerGlobalReceiver(KnowledgePayloads.LearnedGlyphs.TYPE, (payload, context) -> ResearchScreen.learnedGlyphs = Set.copyOf(payload.glyphs()));
        ClientPlayNetworking.registerGlobalReceiver(KnowledgePayloads.Visit.TYPE, (payload, context) -> ResearchScreen.visit = payload);
        ClientPlayNetworking.registerGlobalReceiver(KnowledgePayloads.Finished.TYPE, (payload, context) -> ResearchToast.show(payload));
        ClientPlayNetworking.registerGlobalReceiver(KnowledgePayloads.GlyphsGained.TYPE, (payload, context) -> GlyphToast.show(payload));
        ClientPlayNetworking.registerGlobalReceiver(net.voxelindustry.voidheart.common.content.covenant.CovenantPayloads.View.TYPE,
                (payload, context) -> ResearchScreen.covenant = payload);
        ClientPlayNetworking.registerGlobalReceiver(net.voxelindustry.voidheart.common.content.covenant.CovenantPayloads.Mates.TYPE,
                (payload, context) -> net.voxelindustry.voidheart.common.content.covenant.Allies.setClientMates(payload.mates()));
        ClientPlayNetworking.registerGlobalReceiver(net.voxelindustry.voidheart.common.content.covenant.CovenantPayloads.Result.TYPE, (payload, context) ->
        {
            ResearchScreen.covenantResult = payload;
            ResearchScreen.covenantResultAt = net.minecraft.util.Util.getMillis();
        });
        ClientPlayNetworking.registerGlobalReceiver(KnowledgePayloads.Recipes.TYPE, (payload, context) -> ResearchScreen.recipeSheets = payload.sheets());
        ItemTooltipCallback.EVENT.register(ResearchScreen::appendKnowledgeTooltip);
        ItemTooltipCallback.EVENT.register(OilTooltip::append);
        ItemTooltipCallback.EVENT.register(GearRuneTooltip::append);
        ItemTooltipCallback.EVENT.register(BrewTooltip::append);
        net.voxelindustry.voidheart.client.AvengingReachTooltip.register();
        ClientTickEvents.END_CLIENT_TICK.register(OilEmbers::tick);
        ClientTickEvents.END_CLIENT_TICK.register(net.voxelindustry.voidheart.client.render.sin.AppetiteSparks::tick);
        ClientTickEvents.END_CLIENT_TICK.register(net.voxelindustry.voidheart.client.render.sin.SecondMouthClient::tick);
        net.voxelindustry.voidheart.common.content.sin.appetite.Appetites.openFromSlot = slot -> ClientPlayNetworking.send(
                new net.voxelindustry.voidheart.common.content.sin.appetite.AppetitePayloads.Open(slot));
        LevitationClient.register();
        net.voxelindustry.voidheart.client.render.altar.AltarChoiceHint.register();
        net.voxelindustry.voidheart.client.screen.ReadKey.register();
        net.voxelindustry.voidheart.client.screen.HoardBagKey.register();
        net.voxelindustry.voidheart.client.body.BodyKey.register();
        net.voxelindustry.voidheart.client.body.farhand.FarHands.register();
        net.voxelindustry.voidheart.client.body.shedskin.ShedSkinRender.register();
        net.voxelindustry.voidheart.client.body.bearing.SplinterLayer.register();
        net.voxelindustry.voidheart.client.body.unfinished.OrganLook.register();
        LevelRenderEvents.COLLECT_SUBMITS.register(net.voxelindustry.voidheart.client.body.farhand.FarHandRender::collectSubmits);
        net.voxelindustry.voidheart.client.scorpion.ScorpionHands.register();
        SkinGlints.register();
        net.voxelindustry.voidheart.client.shadowflesh.ShadowCloud.register();
        ClientTickEvents.END_CLIENT_TICK.register(ClarityFog::tick);
        net.voxelindustry.voidheart.client.shores.ShoresClient.register();
        net.voxelindustry.voidheart.client.render.palatine.PalatineHorizon.register();
        net.voxelindustry.voidheart.client.palatine.PalatineBreathClient.register();
        net.voxelindustry.voidheart.client.palatine.QuickeningDarkClient.register();
        net.voxelindustry.voidheart.client.render.palatine.ConduitLightRender.register();
        net.voxelindustry.voidheart.client.palatine.SocketWakeClient.register();
        net.voxelindustry.voidheart.client.render.palatine.SocketWakeRender.register();
        net.voxelindustry.voidheart.client.palatine.ReliquaryClient.register();
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.registerGlobalReceiver(net.voxelindustry.voidheart.common.content.palatine.boss.BossPayloads.Offer.TYPE,
                (offer, context) -> net.voxelindustry.voidheart.client.screen.WarpBlightScreen.receive(offer));
        net.voxelindustry.voidheart.client.render.palatine.ReliquaryRender.register();
        net.voxelindustry.voidheart.client.palatine.SteleReading.register();
        net.voxelindustry.voidheart.client.palatine.BalanceClient.register();
        net.voxelindustry.voidheart.client.render.palatine.BalanceRender.register();
        net.voxelindustry.voidheart.client.palatine.LampWakeClient.register();
        net.voxelindustry.voidheart.client.render.palatine.LampWakeRender.register();
        net.voxelindustry.voidheart.client.palatine.ConfluenceBeatClient.register();
        net.voxelindustry.voidheart.client.render.palatine.ConfluenceBeatRender.register();
        net.voxelindustry.voidheart.client.palatine.PalatineFlaresClient.register();
        net.voxelindustry.voidheart.client.render.palatine.ShardDriftRender.register();
        net.voxelindustry.voidheart.client.rune.SwingChainClient.register();
        net.voxelindustry.voidheart.client.underway.ConvoyClient.register();
        net.voxelindustry.voidheart.client.underway.UnderwaySignReading.register();
        net.voxelindustry.voidheart.client.underway.CoreTugClient.register();
        net.voxelindustry.voidheart.client.shroud.InkTugClient.register();
        ClientTickEvents.END_CLIENT_TICK.register(net.voxelindustry.voidheart.client.MonasteryFog::tick);
        net.voxelindustry.voidheart.client.SingingSway.register();
        ClientTickEvents.END_CLIENT_TICK.register(net.voxelindustry.voidheart.client.SingingSway::tick);
        ClientTickEvents.END_CLIENT_TICK.register(net.voxelindustry.voidheart.client.DeafHearing::tick);
        ClientTickEvents.END_CLIENT_TICK.register(InsightMemory::tick);
        ClientTickEvents.END_CLIENT_TICK.register(ArmorSight::tick);
        ArmorWings.register();
        net.voxelindustry.voidheart.client.armor.AssaultTrigger.register();

        ClientPlayNetworking.registerGlobalReceiver(ShieldPayloads.Hit.TYPE, (payload, context) -> ShieldHits.receive(payload));
        ClientPlayNetworking.registerGlobalReceiver(BlueprintPayloads.Offer.TYPE, (payload, context) -> BlueprintScreen.receive(payload));
        ClientPlayNetworking.registerGlobalReceiver(net.voxelindustry.voidheart.common.content.abomination.bell.BellPayloads.Open.TYPE,
                (payload, context) -> net.voxelindustry.voidheart.client.screen.TendingBellScreen.receive(payload));
        ClientPlayNetworking.registerGlobalReceiver(net.voxelindustry.voidheart.common.content.atelier.AtelierPayloads.Read.TYPE,
                (payload, context) -> net.voxelindustry.voidheart.client.screen.LeafScreen.open(payload.leaf()));
        ClientPlayNetworking.registerGlobalReceiver(net.voxelindustry.voidheart.common.content.underway.LineMapPayloads.Show.TYPE,
                (payload, context) -> net.voxelindustry.voidheart.client.screen.LineMapScreen.open(payload.chart()));
        ClientTickEvents.END_CLIENT_TICK.register(ShieldHits::tick);
        LevelRenderEvents.COLLECT_SUBMITS.register(ShieldRuneRender::collectSubmits);
        HudElementRegistry.attachElementAfter(VanillaHudElements.ARMOR_BAR, Identifier.fromNamespaceAndPath(VoidHeart.MODID, "shield"), ShieldHud::extract);
        HudElementRegistry.replaceElement(VanillaHudElements.HOTBAR, ArmorHud::replacing);
        ArmorKeyArranging.register();
        HudElementRegistry.attachElementAfter(VanillaHudElements.FOOD_BAR, Identifier.fromNamespaceAndPath(VoidHeart.MODID, "void_armor_charge"), ArmorHud::charge);
        HudElementRegistry.attachElementAfter(VanillaHudElements.MISC_OVERLAYS, Identifier.fromNamespaceAndPath(VoidHeart.MODID, "void_armor_mask"), ArmorHud::maskEdge);
        HudElementRegistry.attachElementAfter(VanillaHudElements.HEALTH_BAR, Identifier.fromNamespaceAndPath(VoidHeart.MODID, "second_heart"), SecondHeartHud::extractIcon);
        HudElementRegistry.attachElementAfter(VanillaHudElements.MISC_OVERLAYS, Identifier.fromNamespaceAndPath(VoidHeart.MODID, "second_heart_view"), SecondHeartHud::extractView);
        ClientTickEvents.END_CLIENT_TICK.register(SecondHeartHud::tick);
        ClientTickEvents.END_CLIENT_TICK.register(HeartDissolve::tickMotes);
        ClientTickEvents.END_CLIENT_TICK.register(HeartBurstRender::tick);
        LevelRenderEvents.COLLECT_SUBMITS.register(HeartBurstRender::collectSubmits);
        BlockEntityRenderers.register(TwinVentricleContent.HEART_CRADLE_TILE, HeartCradleRender::new);
        EntityRendererRegistry.register(TwinVentricleContent.VENTRICLE_TEAR, VentricleTearRender::new);
        EntityRendererRegistry.register(VoidArmorContent.PARKED_ARMOR, ParkedArmorRender::new);
        EntityRendererRegistry.register(net.voxelindustry.voidheart.common.setup.VoidHeartEntities.GLEBE_POT, net.voxelindustry.voidheart.client.glebe.GlebePotRender::new);
        BlockEntityRenderers.register(VoidArmorContent.VOID_ARMOR_BASE_TILE, VoidArmorBaseRender::new);
        MenuScreens.register(VoidHeartMenus.APPARATUS, ApparatusScreen::new);
        MenuScreens.register(net.voxelindustry.voidheart.common.energy.reactor.ContravoidReactorContent.REACTOR_INTAKE_MENU,
                net.voxelindustry.voidheart.client.screen.ReactorIntakeScreen::new);
        MenuScreens.register(VoidHeartMenus.APPETITE, net.voxelindustry.voidheart.client.screen.AppetiteScreen::new);
        MenuScreens.register(RuneContent.GRAVING_MENU, GravingScreen::new);
        MenuScreens.register(VoidArmorContent.VOID_ARMOR_MENU, VoidArmorScreen::new);
        MenuScreens.register(HoardContent.HOARD_MENU, HoardScreen::new);
        MenuScreens.register(FactoryContent.LINE_MENU, LineScreen::new);
        LineScreen.register();
        MenuScreens.register(net.voxelindustry.voidheart.common.content.conquest.muster.MusterContent.PERCH_MENU,
                net.voxelindustry.voidheart.client.screen.PerchScreen::new);
        MenuScreens.register(net.voxelindustry.voidheart.common.content.conquest.portal.GateContent.GATE_MENU,
                net.voxelindustry.voidheart.client.screen.GateScreen::new);
        net.voxelindustry.voidheart.client.screen.GateScreen.register();
        net.voxelindustry.voidheart.client.screen.PerchScreen.register();
        MenuScreens.register(net.voxelindustry.voidheart.common.energy.furnace.VoidFurnaceContent.VOID_FURNACE_MENU,
                net.voxelindustry.voidheart.client.screen.VoidFurnaceScreen::new);
        MenuScreens.register(net.voxelindustry.voidheart.common.content.glebe.GlebeContent.GRAFTING_BENCH_MENU,
                net.voxelindustry.voidheart.client.screen.GraftingBenchScreen::new);
        net.voxelindustry.voidheart.common.content.glebe.GraftingBenchMenu.clientKnows = net.voxelindustry.voidheart.client.ResearchUnlocks::knows;
        net.voxelindustry.voidheart.client.glebe.GlebeTints.register();
        net.voxelindustry.voidheart.client.glebe.ShownTempers.register();
        net.voxelindustry.voidheart.client.glebe.ShownLeaning.register();
        net.voxelindustry.voidheart.client.render.overgrowth.ShownVerdure.register();
        net.voxelindustry.voidheart.client.glebe.GlebeStrikeRender.register();
        net.voxelindustry.voidheart.client.glebe.ClientHerbal.register();
        net.voxelindustry.voidheart.client.glebe.GlebeOutlineRender.register();
        net.voxelindustry.voidheart.client.glebe.FruitBurstRender.register();
        net.voxelindustry.voidheart.client.glebe.LidRender.register();
        net.voxelindustry.voidheart.client.render.star.FangStrikeRender.register();
        net.voxelindustry.voidheart.client.render.star.StaffGlintRender.register();
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents.CHUNK_LOAD.register(net.voxelindustry.voidheart.common.content.glebe.GlebeShade::chunkLoaded);
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents.CHUNK_UNLOAD.register(net.voxelindustry.voidheart.common.content.glebe.GlebeShade::chunkUnloaded);
        net.voxelindustry.voidheart.client.render.AnchorDepthProperty.register();
        MenuScreens.register(net.voxelindustry.voidheart.common.content.trawler.TrawlerContent.TRAWLER_MENU,
                net.voxelindustry.voidheart.client.screen.TrawlerScreen::new);
        ClientPlayNetworking.registerGlobalReceiver(HoardPayloads.Page.TYPE, (payload, context) ->
        {
            if (context.player().containerMenu instanceof HoardMenu menu && menu.containerId == payload.containerId())
                menu.receive(payload);
        });
        ClientPlayNetworking.registerGlobalReceiver(net.voxelindustry.voidheart.common.content.hoard.HoardLogPayloads.Entries.TYPE, (payload, context) ->
        {
            if (context.player().containerMenu instanceof HoardMenu menu && menu.containerId == payload.containerId())
                menu.receive(payload);
        });
        ClientPlayNetworking.registerGlobalReceiver(WorksPayloads.Makeable.TYPE, (payload, context) ->
        {
            if (context.player().containerMenu instanceof HoardMenu menu && menu.containerId == payload.containerId())
                menu.receive(payload);
        });
        ClientPlayNetworking.registerGlobalReceiver(WorksPayloads.Plan.TYPE, (payload, context) ->
        {
            if (context.player().containerMenu instanceof HoardMenu menu && menu.containerId == payload.containerId())
                menu.receive(payload);
        });
        ClientPlayNetworking.registerGlobalReceiver(WorksPayloads.Jobs.TYPE, (payload, context) ->
        {
            if (context.player().containerMenu instanceof HoardMenu menu && menu.containerId == payload.containerId())
                menu.receive(payload);
        });
        ClientPlayNetworking.registerGlobalReceiver(WorksPayloads.Roster.TYPE, (payload, context) ->
        {
            if (context.player().containerMenu instanceof HoardMenu menu && menu.containerId == payload.containerId())
                menu.receive(payload);
        });
        ClientPlayNetworking.registerGlobalReceiver(WorksPayloads.Scope.TYPE, (payload, context) ->
        {
            if (context.player().containerMenu instanceof HoardMenu menu && menu.containerId == payload.containerId())
                menu.receive(payload);
        });
        ShieldingApparatusItem.openFromSlot = holder -> ClientPlayNetworking.send(new ShieldPayloads.Open(holder));
        ClientTooltipComponentCallback.EVENT.register(data -> data instanceof ApparatusTooltip tooltip ? new ClientApparatusTooltip(tooltip) : null);
        ClientTooltipComponentCallback.EVENT.register(data -> data instanceof net.voxelindustry.voidheart.client.screen.ItemRowsTooltip rows
                ? new net.voxelindustry.voidheart.client.screen.ItemRowsTooltip.Client(rows) : null);
        ClientTooltipComponentCallback.EVENT.register(data -> data instanceof net.voxelindustry.voidheart.client.screen.KeptCreatureTooltip creature
                ? new net.voxelindustry.voidheart.client.screen.KeptCreatureTooltip.Client(creature) : null);
        ModelLayerRegistry.registerModelLayer(ApparatusWornRender.LAYER, ApparatusWornRender::createLayer);
        for (var apparatus : List.of(VoidHeartItems.LESSER_SHIELDING_APPARATUS, VoidHeartItems.GREATER_SHIELDING_APPARATUS, VoidHeartItems.SUPREME_SHIELDING_APPARATUS))
            TrinketRendererRegistry.registerRenderer(apparatus, ApparatusWornRender::new);
        ClientPlayNetworking.registerGlobalReceiver(BarrierWavePayload.TYPE, BarrierWaveTracker::handle);
        LevelRenderEvents.COLLECT_SUBMITS.register(WeaverPreviewRender::collectSubmits);
        LevelRenderEvents.COLLECT_SUBMITS.register(RelayLinkPreviewRender::collectSubmits);
        LevelRenderEvents.COLLECT_SUBMITS.register(RiftKeyPreviewRender::collectSubmits);
        LevelRenderEvents.COLLECT_SUBMITS.register(CabinetHighlightRender::collectSubmits);
        LevelRenderEvents.COLLECT_SUBMITS.register(ForgeSlotHintRender::collectSubmits);
        LevelRenderEvents.COLLECT_SUBMITS.register(RavenousBitePreview::collectSubmits);
        ClientTickEvents.END_CLIENT_TICK.register(MosaicStare::tick);
        LevelRenderEvents.COLLECT_SUBMITS.register(MosaicWakeRender::collectSubmits);
        LevelRenderEvents.COLLECT_SUBMITS.register(PunctureRender::collectSubmits);
        HarvestWraithRender.register();
        HoleLook.register();
        FallThroughLook.register();
        LevelRenderEvents.COLLECT_SUBMITS.register(EclipseThreadRender::collectSubmits);
        net.voxelindustry.voidheart.client.render.blight.CinchLook.register();
        LevelRenderEvents.COLLECT_SUBMITS.register(net.voxelindustry.voidheart.client.render.blight.CinchLook::collectSubmits);
        LevelRenderEvents.COLLECT_SUBMITS.register(ArmorModulesRender::collectSubmits);
        LevelRenderEvents.COLLECT_SUBMITS.register(RecordCornersRender::collectSubmits);
        ResourceLoader.get(PackType.CLIENT_RESOURCES).registerReloadListener(Identifier.fromNamespaceAndPath(VoidHeart.MODID, "temple_mosaic"),
                (ResourceManagerReloadListener) resources -> MosaicStare.reloaded());
        LevelRenderEvents.AFTER_BLOCK_OUTLINE_EXTRACTION.register(KnowledgeColumnOutline::afterExtraction);
        LevelRenderEvents.COLLECT_SUBMITS.register(net.voxelindustry.voidheart.client.render.KnowledgeColumnGhost::collectSubmits);
        LevelRenderEvents.COLLECT_SUBMITS.register(net.voxelindustry.voidheart.client.render.stainedglass.StainedGlassGhost::collectSubmits);
        BlockEntityRenderers.register(VoidHeartTiles.RAVENOUS_RELAY, RavenousRelayRender::new);
        net.voxelindustry.voidheart.client.render.DirectFeedRender.register();
        BlockEntityRenderers.register(VoidHeartTiles.RAVENOUS_STORAGE, RavenousStorageRender::new);
        BlockEntityRenderers.register(VoidHeartTiles.RAVENOUS_STORAGE_MATRIX, RavenousStorageMatrixRender::new);
        BlockEntityRenderers.register(VoidHeartTiles.GREAT_RAVENOUS_STORAGE, GreatRavenousStorageRender::new);
        BlockEntityRenderers.register(VoidHeartTiles.MALIGNANT_TORMENTER, MalignantTormenterRender::new);
        SpecialModelRenderers.ID_MAPPER.put(Identifier.fromNamespaceAndPath(VoidHeart.MODID, "malignant_tormenter"), MalignantTormenterItemRender.Unbaked.MAP_CODEC);
        SpecialModelRenderers.ID_MAPPER.put(Identifier.fromNamespaceAndPath(VoidHeart.MODID, "reverse_field_fold"), net.voxelindustry.voidheart.client.render.fold.ReverseFieldFoldItemRender.Unbaked.MAP_CODEC);
        SpecialModelRenderers.ID_MAPPER.put(Identifier.fromNamespaceAndPath(VoidHeart.MODID, "jarred_abomination"),
                net.voxelindustry.voidheart.client.render.abomination.JarredAbominationItemRender.Unbaked.MAP_CODEC);
        SpecialModelRenderers.ID_MAPPER.put(Identifier.fromNamespaceAndPath(VoidHeart.MODID, "scion"), net.voxelindustry.voidheart.client.glebe.ScionItemRender.Unbaked.MAP_CODEC);
        SpecialModelRenderers.ID_MAPPER.put(Identifier.fromNamespaceAndPath(VoidHeart.MODID, "staff_glint"), net.voxelindustry.voidheart.client.render.star.StaffGlintRender.Unbaked.MAP_CODEC);
        SpecialModelRenderers.ID_MAPPER.put(Identifier.fromNamespaceAndPath(VoidHeart.MODID, "blight_edge"), BlightEdgeRender.Unbaked.MAP_CODEC);
        net.minecraft.client.renderer.item.ItemModels.ID_MAPPER.put(Identifier.fromNamespaceAndPath(VoidHeart.MODID, "blight_seep"),
                net.voxelindustry.voidheart.client.render.blight.BlightSeepRender.Unbaked.MAP_CODEC);
        net.voxelindustry.voidheart.client.render.blight.BlightSeepRender.register();
        net.voxelindustry.voidheart.client.render.blight.GatheringHands.register();
        LevelRenderEvents.COLLECT_SUBMITS.register(net.voxelindustry.voidheart.client.render.blight.GatheringHands::collectSubmits);
        SinClientModels.register();
        SinFlare.register();
        SinTooltip.register();
        CrystalHabitTooltip.register();
        BlockEntityRenderers.register(CrystalContent.CRYSTAL_CRADLE_TILE, CrystalCradleRender::new);
        BlockEntityRenderers.register(RuneContent.GRAVING_TABLE_TILE, GravingTableRender::new);
        EntityRenderers.register(RuneContent.RUNE_BOLT, RuneBoltRender::new);
        EntityRenderers.register(RuneContent.RUNE_WARD, NoopRenderer::new);
        BlockEntityRenderers.register(VoidHeartTiles.KNOWLEDGE_COLUMN, KnowledgeColumnRender::new);
        BlockEntityRenderers.register(VoidHeartTiles.COGITANT, CogitantRender::new);
        BlockEntityRenderers.register(VoidHeartTiles.MEAT_PROXY, MeatProxyRender::new);
        BlockEntityRenderers.register(VoidHeartTiles.VOID_LOOM, VoidLoomRender::new);
        BlockEntityRenderers.register(VoidHeartTiles.KNOWLEDGE_REPOSITORY, KnowledgeRepositoryRender::new);
        BlockEntityRenderers.register(RimeContent.EFFIGY_TILE, FrozenEffigyRender::new);
        FrozenEffigyRender.register();
        EntityRenderers.register(RimeContent.LOOSE_ICICLE, LooseIcicleRender::new);
        EntityRenderers.register(SaltPitsContent.FALLING_TIMBER, net.voxelindustry.voidheart.client.render.saltpits.FallingTimberRender::new);
        EntityRenderers.register(SaltPitsContent.RUNAWAY_CART, net.voxelindustry.voidheart.client.render.saltpits.RunawayCartRender::new);
        RunawayCart.clientStart = net.voxelindustry.voidheart.client.render.saltpits.RunawayCartSound::start;
        BlockEntityRenderers.register(TheatreContent.LIMELIGHT_TILE, net.voxelindustry.voidheart.client.render.theatre.LimelightRender::new);
        BlockEntityRenderers.register(net.voxelindustry.voidheart.common.content.foundry.FoundryContent.DROP_PRESS_TILE, net.voxelindustry.voidheart.client.render.foundry.DropPressRender::new);
        BlockEntityRenderers.register(net.voxelindustry.voidheart.common.content.coalescence.CoalescenceContent.COALESCING_PLINTH_TILE, net.voxelindustry.voidheart.client.render.coalescence.CoalescingPlinthRender::new);
        BlockEntityRenderers.register(net.voxelindustry.voidheart.common.content.cathedral.CathedralContent.CENSER_TILE, net.voxelindustry.voidheart.client.render.cathedral.CenserRender::new);
        BlockEntityRenderers.register(net.voxelindustry.voidheart.common.content.cathedral.CathedralContent.LIGHT_SHAFT_TILE, net.voxelindustry.voidheart.client.render.cathedral.LightShaftRender::new);
        BlockEntityRenderers.register(net.voxelindustry.voidheart.common.content.stainedglass.StainedGlassContent.TILE, net.voxelindustry.voidheart.client.render.stainedglass.StainedGlassLightRender::new);
        BlockEntityRenderers.register(VoidHeartTiles.ARC_COLLAR, net.voxelindustry.voidheart.client.render.daedalus.ArcCollarRender::new);
        BlockEntityRenderers.register(VoidHeartTiles.SWINGING_FLIGHT, net.voxelindustry.voidheart.client.render.daedalus.SwingingFlightRender::new);
        net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry.registerModelLayer(net.voxelindustry.voidheart.client.render.GunlayerRangefinderRender.LAYER,
                net.voxelindustry.voidheart.client.render.GunlayerRangefinderRender::createLayer);
        BlockEntityRenderers.register(VoidHeartTiles.GUNLAYER_RANGEFINDER, net.voxelindustry.voidheart.client.render.GunlayerRangefinderRender::new);
        net.voxelindustry.voidheart.client.render.daedalus.WrithingFoldRender.register();
        BlockEntityRenderers.register(net.voxelindustry.voidheart.common.content.voidtemple.VoidTempleContent.WATCHING_MONOLITH_TILE, net.voxelindustry.voidheart.client.render.voidtemple.WatchingMonolithRender::new);
        BlockEntityRenderers.register(net.voxelindustry.voidheart.common.content.conquest.factory.FactoryContent.DRUM_TILE, net.voxelindustry.voidheart.client.render.conquest.factory.ScoreDrumRender::new);
        BlockEntityRenderers.register(net.voxelindustry.voidheart.common.content.conquest.factory.FactoryContent.ARMOURY_TILE, net.voxelindustry.voidheart.client.render.conquest.factory.ArmouryRender::new);
        BlockEntityRenderers.register(net.voxelindustry.voidheart.common.content.conquest.factory.FactoryContent.ARMS_TILE, net.voxelindustry.voidheart.client.render.conquest.factory.GraftingArmsRender::new);
        BlockEntityRenderers.register(net.voxelindustry.voidheart.common.content.conquest.factory.FactoryContent.PRESS_TILE, net.voxelindustry.voidheart.client.render.conquest.factory.FramePressRender::new);
        BlockEntityRenderers.register(net.voxelindustry.voidheart.common.content.conquest.factory.FactoryContent.VAT_TILE, net.voxelindustry.voidheart.client.render.conquest.factory.BloodVatRender::new);
        BlockEntityRenderers.register(net.voxelindustry.voidheart.common.content.conquest.factory.FactoryContent.KILN_TILE, net.voxelindustry.voidheart.client.render.conquest.factory.QuickeningKilnRender::new);
        EntityRenderers.register(net.voxelindustry.voidheart.common.content.conquest.factory.FactoryContent.SOLDIER, net.voxelindustry.voidheart.client.render.conquest.factory.SoldierRender::new);
        net.voxelindustry.voidheart.common.content.conquest.factory.ScoreDrumTile.atWork = net.voxelindustry.voidheart.client.render.conquest.factory.LineVoices::tick;
        net.voxelindustry.voidheart.client.render.conquest.factory.LineBodies.register();
        net.voxelindustry.voidheart.client.render.conquest.muster.MusterLooks.register();
        net.voxelindustry.voidheart.client.render.conquest.portal.GateDoors.register();
        BlockEntityRenderers.register(net.voxelindustry.voidheart.common.content.conquest.portal.GateContent.CORE_TILE, net.voxelindustry.voidheart.client.render.conquest.daylight.CoreLightRender::new);
        BlockEntityRenderers.register(net.voxelindustry.voidheart.common.energy.distil.DistilContent.PIT_HEAD_TILE, net.voxelindustry.voidheart.client.render.energy.PitHazeRender::new);
        EntityRenderers.register(TheatreContent.FALLING_CHANDELIER, net.voxelindustry.voidheart.client.render.theatre.FallingChandelierRender::new);
        HudElementRegistry.attachElementAfter(VanillaHudElements.MISC_OVERLAYS, Identifier.fromNamespaceAndPath(VoidHeart.MODID, "limelight_glare"),
                net.voxelindustry.voidheart.client.render.theatre.LimelightGlare::extract);

        ParticleGroupRegistry.register(GeometryParticle.GEOMETRY, GeometryParticle.Group::new);

        ClientPlayNetworking.registerGlobalReceiver(LeyDebugPayload.TYPE, LeyDebugRender::receive);
        ClientPlayNetworking.registerGlobalReceiver(LeySightPayload.TYPE, LeyDiviningRender::receive);
        ClientPlayNetworking.registerGlobalReceiver(AnchorPayloads.Waypoints.TYPE, AnchorWaypointRender::receive);
        ClientPlayNetworking.registerGlobalReceiver(AnchorGlints.Payload.TYPE, AnchorGlintRender::receive);
        ClientPlayNetworking.registerGlobalReceiver(RiftGlints.Payload.TYPE, RiftGlintRender::receive);
        ClientPlayNetworking.registerGlobalReceiver(AnchorPayloads.TravelMap.TYPE,
                (payload, context) -> context.client().setScreenAndShow(new TravelMapScreen(payload)));
        ClientPlayNetworking.registerGlobalReceiver(AnchorPayloads.Terrain.TYPE, (payload, context) ->
        {
            if (context.client().gui.screen() instanceof TravelMapScreen screen && screen.sourceId() == payload.source())
                screen.setTerrain(payload);
        });
        ClientPlayNetworking.registerGlobalReceiver(Litanies.Known.TYPE, (payload, context) -> Litanies.accept(payload));
        Litanies.namesItems = () ->
        {
            var server = Minecraft.getInstance().getSingleplayerServer();
            return server == null || !server.isSameThread();
        };
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) ->
        {
            Litanies.remember(handler.registryAccess());
            net.voxelindustry.voidheart.common.content.research.Constellations.remember(handler.registryAccess(), null);
        });
        // Told from the network's thread, which may not close what the screen draws from
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(() ->
        {
            net.voxelindustry.voidheart.client.ResearchUnlocks.clear();
            net.voxelindustry.voidheart.client.render.carving.CarvingRender.clear();
            LeyDebugRender.clear();
            LeyDiviningRender.clear();
            net.voxelindustry.voidheart.client.render.sin.OreScentRender.clear();
            net.voxelindustry.voidheart.client.render.sin.SecondMouthClient.clear();
            AnchorWaypointRender.clear();
            AnchorGlintRender.clear();
            RiftGlintRender.clear();
            ArmillaryTremor.clear();
            OculusRenderer.clear();
            OculusControls.clear();
            OculusMarkers.clear();
            OculusLeyLayer.clear();
            net.voxelindustry.voidheart.client.render.oculus.OculusGridLayer.clear();
            WarTables.clear();
            LastStanding.clear();
            LastDescent.clear();
            LastSounds.clear();
            CabinetHighlightRender.clear();
            ForgeSlotHintRender.clear();
            MosaicStare.clear();
            TormenterHeads.clear();
            WallPassages.clearClient();
            AvengingReachRender.clear();
            net.voxelindustry.voidheart.client.glebe.GlebeStrikeRender.clear();
            net.voxelindustry.voidheart.client.glebe.ClientHerbal.clear();
            net.voxelindustry.voidheart.client.glebe.GlebeOutlineRender.clear();
            net.voxelindustry.voidheart.client.glebe.FruitBurstRender.clear();
            net.voxelindustry.voidheart.client.render.star.FangStrikeRender.clear();
            net.voxelindustry.voidheart.common.content.star.litany.SunMouth.forget();
            net.voxelindustry.voidheart.client.render.star.StaffGlintRender.clear();
            net.voxelindustry.voidheart.client.render.mob.WardGlanceRender.clear();
            KleinStarRender.leave();
            Litanies.forget();
            ArmorModulesRender.clear();
            // Unknown until the next server says what this player bears, so tooltips read by weight alone meanwhile
            net.voxelindustry.voidheart.common.content.rune.RuneText.bearable = () -> 0;
        }));
        LevelRenderEvents.COLLECT_SUBMITS.register(OculusLeyLayer::collectSubmits);
        LevelRenderEvents.COLLECT_SUBMITS.register(net.voxelindustry.voidheart.client.render.oculus.OculusGridLayer::collectSubmits);
        ClientTickEvents.END_CLIENT_TICK.register(net.voxelindustry.voidheart.client.render.portal.PortalSurfaces::tick);
        LevelRenderEvents.COLLECT_SUBMITS.register(net.voxelindustry.voidheart.client.render.portal.PortalSurfaceRender::collectSubmits);
        ClientTickEvents.END_CLIENT_TICK.register(net.voxelindustry.voidheart.client.render.portal.DoorSurfaces::tick);
        ClientTickEvents.END_CLIENT_TICK.register(net.voxelindustry.voidheart.client.render.door.DoorGuise::tick);
        LevelRenderEvents.COLLECT_SUBMITS.register(net.voxelindustry.voidheart.client.render.door.DoorGuiseRender::collectSubmits);
        ClientPlayNetworking.registerGlobalReceiver(net.voxelindustry.voidheart.common.content.door.DoorGuises.Guises.TYPE,
                (payload, context) -> net.voxelindustry.voidheart.client.render.door.DoorGuise.receive(payload));
        LevelRenderEvents.COLLECT_SUBMITS.register(net.voxelindustry.voidheart.client.render.portal.DoorSurfaceRender::collectSubmits);
        ClientPlayNetworking.registerGlobalReceiver(net.voxelindustry.voidheart.common.content.door.DoorSights.Sight.TYPE,
                (payload, context) -> net.voxelindustry.voidheart.client.render.portal.DoorSurfaces.receive(payload));
        ClientPlayNetworking.registerGlobalReceiver(net.voxelindustry.voidheart.common.content.door.DoorSights.Forget.TYPE,
                (payload, context) -> net.voxelindustry.voidheart.client.render.portal.DoorSurfaces.forget(payload));
        ClientPlayNetworking.registerGlobalReceiver(net.voxelindustry.voidheart.common.content.portalframe.PortalPayloads.Sight.TYPE,
                (payload, context) -> net.voxelindustry.voidheart.client.render.portal.PortalSurfaces.receive(payload));
        ClientPlayNetworking.registerGlobalReceiver(net.voxelindustry.voidheart.common.content.portalframe.PortalPayloads.Crossed.TYPE,
                (payload, context) -> net.voxelindustry.voidheart.client.render.portal.PortalCrossingHud.crossed());
        HudElementRegistry.attachElementAfter(VanillaHudElements.MISC_OVERLAYS, Identifier.fromNamespaceAndPath(VoidHeart.MODID, "portal_crossing"),
                net.voxelindustry.voidheart.client.render.portal.PortalCrossingHud::extract);
        ClientPlayNetworking.registerGlobalReceiver(OculusLeyPayloads.Layer.TYPE, OculusLeyLayer::receive);
        ClientPlayNetworking.registerGlobalReceiver(net.voxelindustry.voidheart.common.content.oculus.OculusGridPayloads.Layer.TYPE,
                net.voxelindustry.voidheart.client.render.oculus.OculusGridLayer::receive);
        LevelRenderEvents.COLLECT_SUBMITS.register(OculusControls::collectSubmits);
        LevelRenderEvents.COLLECT_SUBMITS.register(OculusMarkers::collectSubmits);
        LevelRenderEvents.COLLECT_SUBMITS.register(OculusFigurine::collectSubmits);
        LevelRenderEvents.COLLECT_SUBMITS.register(OculusSky::collectSubmits);
        LevelRenderEvents.COLLECT_SUBMITS.register(net.voxelindustry.voidheart.client.render.oculus.ReckoningHologram::collectSubmits);
        ClientPlayNetworking.registerGlobalReceiver(WorksPayloads.Shown.TYPE, net.voxelindustry.voidheart.client.render.oculus.ReckoningHologram::receive);
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register(
                (handler, client) -> net.voxelindustry.voidheart.client.render.oculus.ReckoningHologram.clear());
        LevelRenderEvents.COLLECT_SUBMITS.register(net.voxelindustry.voidheart.client.render.OfficiantFoldRender::collectSubmits);
        ClientPlayNetworking.registerGlobalReceiver(net.voxelindustry.voidheart.common.content.works.OfficiantFolds.Payload.TYPE,
                net.voxelindustry.voidheart.client.render.OfficiantFoldRender::receive);
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register(
                (handler, client) -> net.voxelindustry.voidheart.client.render.OfficiantFoldRender.clear());
        ClientPlayNetworking.registerGlobalReceiver(OculusEntityPayloads.Markers.TYPE, OculusMarkers::receive);

        ClientPlayNetworking.registerGlobalReceiver(OculusChunkPayloads.Sections.TYPE, OculusRenderer::receiveSections);
        ClientPlayNetworking.registerGlobalReceiver(net.voxelindustry.voidheart.common.content.oculus.OculusMemoryPayloads.Header.TYPE, OculusRenderer::receiveMemoryHeader);
        ClientPlayNetworking.registerGlobalReceiver(net.voxelindustry.voidheart.common.content.oculus.OculusMemoryPayloads.Land.TYPE, OculusRenderer::receiveMemoryLand);
        ClientPlayNetworking.registerGlobalReceiver(OculusSightPayloads.Relief.TYPE, OculusRenderer::receiveRelief);
        ClientPlayNetworking.registerGlobalReceiver(OculusSightPayloads.Sight.TYPE, OculusBeholderLayer::receive);
        LevelRenderEvents.COLLECT_SUBMITS.register(OculusBeholderLayer::collectSubmits);
        ClientBlockEntityEvents.BLOCK_ENTITY_LOAD.register(OculusRenderer::onLoad);
        ClientBlockEntityEvents.BLOCK_ENTITY_UNLOAD.register(OculusRenderer::onUnload);
        ClientTickEvents.END_CLIENT_TICK.register(OculusRenderer::tick);
        ClientTickEvents.END_CLIENT_TICK.register(WarTables::tick);
        ClientTickEvents.END_CLIENT_TICK.register(WarLean::tick);
        ClientTickEvents.END_CLIENT_TICK.register(LastDescent::tick);
        ClientTickEvents.END_CLIENT_TICK.register(LastSounds::tick);
        ClientPlayNetworking.registerGlobalReceiver(LastPayloads.Standing.TYPE, LastStanding::receive);
        ClientPlayNetworking.registerGlobalReceiver(WarPayloads.Shown.TYPE, WarTables::receive);
        ClientPlayNetworking.registerGlobalReceiver(WarPayloads.Chronicled.TYPE, WarTables::receive);
        ClientPlayNetworking.registerGlobalReceiver(AdriftPayloads.Shown.TYPE, WarTables::receive);
        ClientPlayNetworking.registerGlobalReceiver(FrontPayloads.Shown.TYPE, WarTables::receive);
        LevelRenderEvents.COLLECT_SUBMITS.register(WarTables::collectSubmits);
        ClientTickEvents.END_CLIENT_TICK.register(DepthsShoals::tick);
        ClientTickEvents.END_CLIENT_TICK.register(net.voxelindustry.voidheart.client.render.theatre.TheatreMusic::tick);
        LevelRenderEvents.COLLECT_SUBMITS.register(LeyDebugRender::collectSubmits);
        LevelRenderEvents.COLLECT_SUBMITS.register(LeyDiviningRender::collectSubmits);
        LevelRenderEvents.COLLECT_SUBMITS.register(net.voxelindustry.voidheart.client.render.sin.OreScentRender::collectSubmits);
        net.voxelindustry.voidheart.client.render.sin.OreScentRender.register();
        LevelRenderEvents.COLLECT_SUBMITS.register(AnchorWaypointRender::collectSubmits);
        LevelRenderEvents.COLLECT_SUBMITS.register(ChimeLinkRender::collectSubmits);
        LevelRenderEvents.COLLECT_SUBMITS.register(AnchorGlintRender::collectSubmits);
        LevelRenderEvents.COLLECT_SUBMITS.register(RiftGlintRender::collectSubmits);

        CurseDirector.register();
        TitheBearers.register();
        StigmaPresences.register();
        CurseBearers.register();
        WallPassageRender.register();
        MosaicDoorHint.register();
        AvengingReachRender.register();
        net.voxelindustry.voidheart.client.render.mob.WardGlanceRender.register();
        KleinStarRender.register();
        net.voxelindustry.voidheart.client.render.overgrowth.BlessingRender.register();

        var particles = ParticleProviderRegistry.getInstance();
        particles.register(net.voxelindustry.voidheart.common.content.abomination.AbominationContent.ORGAN_BREATH,
                spriteSet -> (options, level, x, y, z, xAux, yAux, zAux, random) -> new net.voxelindustry.voidheart.client.particle.OrganBreathParticle(level, x, y, z, xAux, yAux, zAux, spriteSet));
        particles.register(net.voxelindustry.voidheart.common.content.abomination.AbominationContent.ORGAN_GLINT,
                spriteSet -> (options, level, x, y, z, xAux, yAux, zAux, random) -> new net.voxelindustry.voidheart.client.particle.OrganGlintParticle(level, x, y, z, spriteSet.get(random)));
        particles.register(net.voxelindustry.voidheart.common.content.abomination.AbominationContent.FONT_RIPPLE,
                spriteSet -> (options, level, x, y, z, xAux, yAux, zAux, random) -> new net.voxelindustry.voidheart.client.particle.FontRippleParticle(level, x, y, z, spriteSet));

        particles.register(
                ALTAR_VOID_PARTICLE,
                spriteSet ->
                        (options, level, x, y, z, xAux, yAux, zAux, random) ->
                                new AltarVoidFillingParticle(level, x, y, z, xAux, yAux, zAux, options.getSpeed(), spriteSet));

        particles.register(
                ALTAR_ITEM_PARTICLE,
                (options, level, x, y, z, xAux, yAux, zAux, random) ->
                        new AltarItemParticle(level, x, y, z, xAux, yAux, zAux, options.getStack(), options.getFirstPointBezier(), options.getSecondPointBezier()));

        particles.register(
                MENDING_OFFERING_PARTICLE,
                spriteSet ->
                        (options, level, x, y, z, xAux, yAux, zAux, random) ->
                                new OfferingStreamParticle(level, x, y, z, xAux, yAux, zAux, options.firstPointBezier(), options.secondPointBezier(), spriteSet.get(random)));

        particles.register(
                PORTAL_FRAME_PARTICLE,
                spriteSet ->
                        (options, level, x, y, z, xAux, yAux, zAux, random) ->
                                new PortalFrameParticle(level, x, y, z, spriteSet, options.direction(), options.width(), options.height()));

        particles.register(
                RuneContent.GLYPH_PARTICLE,
                spriteSet -> (options, level, x, y, z, xAux, yAux, zAux, random) -> new RuneGlyphParticle(level, x, y, z, options));

        particles.register(
                SHATTER_FORGE_RUNE_PARTICLE,
                spriteSet ->
                        (options, level, x, y, z, xAux, yAux, zAux, random) ->
                                new ShatterForgeRuneParticle(level, x, y, z, spriteSet, options.axis(), options.forge(), options.index()));

        particles.register(
                KNOWLEDGE_MOTE_PARTICLE,
                spriteSet ->
                        (options, level, x, y, z, xAux, yAux, zAux, random) ->
                                new KnowledgeMoteParticle(level, x, y, z, xAux, yAux, zAux, spriteSet.get(random)));

        particles.register(
                KNOWLEDGE_GLYPH_PARTICLE,
                spriteSet ->
                        (options, level, x, y, z, xAux, yAux, zAux, random) ->
                                new KnowledgeGlyphParticle(level, x, y, z, xAux, yAux, zAux, spriteSet.get(random)));

        particles.register(
                EYE_BEAM_PARTICLE,
                spriteSet ->
                        (options, level, x, y, z, xAux, yAux, zAux, random) ->
                                new EyeBeamParticle(level, x, y, z, xAux, yAux, zAux, spriteSet.get(random)));

        particles.register(
                SHATTER_FORGE_ITEM_PARTICLE,
                (options, level, x, y, z, xAux, yAux, zAux, random) ->
                        new ShatterForgeItemParticle(level, x, y, z, xAux, yAux, zAux, options.input(), options.output()));

        particles.register(SMOKER_WISP_PARTICLE, spriteSet -> (options, level, x, y, z, xAux, yAux, zAux, random) ->
                SmokerPlumeParticle.wisp(level, x, y, z, yAux, spriteSet.get(random)));
        particles.register(SMOKER_PLUME_PARTICLE, spriteSet -> (options, level, x, y, z, xAux, yAux, zAux, random) ->
                SmokerPlumeParticle.plume(level, x, y, z, yAux, spriteSet.get(random)));
        particles.register(SMOKER_CORE_PARTICLE, spriteSet -> (options, level, x, y, z, xAux, yAux, zAux, random) ->
                SmokerGlowParticle.core(level, x, y, z, yAux, spriteSet.get(random)));
        particles.register(VOID_FLAME_PARTICLE, spriteSet -> (options, level, x, y, z, xAux, yAux, zAux, random) ->
                VoidFireParticle.flame(level, x, y, z, xAux, yAux, zAux, spriteSet.get(random)));
        particles.register(VOID_EMBER_PARTICLE, spriteSet -> (options, level, x, y, z, xAux, yAux, zAux, random) ->
                VoidFireParticle.ember(level, x, y, z, xAux, yAux, zAux, spriteSet.get(random)));
        particles.register(SMOKER_EMBER_PARTICLE, spriteSet -> (options, level, x, y, z, xAux, yAux, zAux, random) ->
                SmokerGlowParticle.ember(level, x, y, z, yAux, spriteSet.get(random)));
        particles.register(MARINE_SNOW_PARTICLE, spriteSet -> (options, level, x, y, z, xAux, yAux, zAux, random) ->
                new MarineSnowParticle(level, x, y, z, spriteSet.get(random)));
        particles.register(VoidHeart.SUITOR_DUST_PARTICLE, spriteSet -> (options, level, x, y, z, xAux, yAux, zAux, random) ->
                new net.voxelindustry.voidheart.client.particle.SuitorDustParticle(level, x, y, z, xAux, yAux, zAux, spriteSet.get(random)));
        // Thinned with height, so the dust gathers over the abyss whose light it catches
        particles.register(VoidHeart.PALATINE_MOTE_PARTICLE, spriteSet -> (options, level, x, y, z, xAux, yAux, zAux, random) ->
                random.nextDouble() < net.voxelindustry.voidheart.common.world.palatine.AbyssMotes.share(y)
                        ? new net.voxelindustry.voidheart.client.particle.PalatineMoteParticle(level, x, y, z, spriteSet.get(random)) : null);
        particles.register(VoidHeart.DRIFTING_SAND_PARTICLE, spriteSet -> (options, level, x, y, z, xAux, yAux, zAux, random) ->
                new net.voxelindustry.voidheart.client.particle.DriftingSandParticle(level, x, y, z, spriteSet.get(random)));
        particles.register(SHOAL_SPECK_PARTICLE, spriteSet -> (options, level, x, y, z, xAux, yAux, zAux, random) ->
                new ShoalSpeckParticle(level, x, y, z, xAux, yAux, zAux, spriteSet.get(random)));
        particles.register(RimeContent.FLAKE_PARTICLE, spriteSet -> (options, level, x, y, z, xAux, yAux, zAux, random) ->
                new RimeFlakeParticle(level, x, y, z, xAux, yAux, zAux, spriteSet.get(random)));
        particles.register(RimeContent.GUST_PARTICLE, spriteSet -> (options, level, x, y, z, xAux, yAux, zAux, random) ->
                new RimeGustParticle(level, x, y, z, xAux, yAux, zAux, spriteSet.get(random)));
        particles.register(RimeContent.HAZE_PARTICLE, spriteSet -> (options, level, x, y, z, xAux, yAux, zAux, random) ->
                new RimeHazeParticle(level, x, y, z, xAux, yAux, zAux, spriteSet.get(random)));
        particles.register(RimeContent.GLINT_PARTICLE, spriteSet -> (options, level, x, y, z, xAux, yAux, zAux, random) ->
                new RimeGlintParticle(level, x, y, z, spriteSet.get(random)));
        particles.register(net.voxelindustry.voidheart.common.content.monastery.MonasteryContent.GUST_STREAK_PARTICLE, spriteSet -> (options, level, x, y, z, xAux, yAux, zAux, random) ->
                new net.voxelindustry.voidheart.client.particle.monastery.GustStreakParticle(level, x, y, z, xAux, yAux, zAux, spriteSet.get(random)));
        particles.register(net.voxelindustry.voidheart.common.content.monastery.MonasteryContent.STREAMER_PARTICLE, spriteSet -> (options, level, x, y, z, xAux, yAux, zAux, random) ->
                new net.voxelindustry.voidheart.client.particle.monastery.StreamerParticle(level, x, y, z, xAux, yAux, zAux, spriteSet.get(random)));
        particles.register(net.voxelindustry.voidheart.common.content.blight.BlightParticles.INK, spriteSet -> (options, level, x, y, z, xAux, yAux, zAux, random) ->
                new net.voxelindustry.voidheart.client.particle.blight.BlightParticle(level, x, y, z, xAux, yAux, zAux, spriteSet,
                        net.voxelindustry.voidheart.client.particle.blight.BlightParticle.Kind.INK));
        particles.register(net.voxelindustry.voidheart.common.content.blight.BlightParticles.GLINT, spriteSet -> (options, level, x, y, z, xAux, yAux, zAux, random) ->
                new net.voxelindustry.voidheart.client.particle.blight.BlightParticle(level, x, y, z, xAux, yAux, zAux, spriteSet,
                        net.voxelindustry.voidheart.client.particle.blight.BlightParticle.Kind.GLINT));
        particles.register(SaltPitsContent.DUST_PARTICLE, spriteSet -> (options, level, x, y, z, xAux, yAux, zAux, random) ->
                new SaltPitsParticle(level, x, y, z, xAux, yAux, zAux, spriteSet.get(random), SaltPitsParticle.Kind.DUST));
        particles.register(SaltPitsContent.SHIMMER_PARTICLE, spriteSet -> (options, level, x, y, z, xAux, yAux, zAux, random) ->
                new SaltPitsParticle(level, x, y, z, xAux, yAux, zAux, spriteSet.get(random), SaltPitsParticle.Kind.SHIMMER));
        particles.register(SaltPitsContent.FLAME_PARTICLE, spriteSet -> (options, level, x, y, z, xAux, yAux, zAux, random) ->
                new SaltPitsParticle(level, x, y, z, xAux, yAux, zAux, spriteSet.get(random), SaltPitsParticle.Kind.FLAME));
        particles.register(SaltPitsContent.SPARK_PARTICLE, spriteSet -> (options, level, x, y, z, xAux, yAux, zAux, random) ->
                new SaltPitsParticle(level, x, y, z, xAux, yAux, zAux, spriteSet.get(random), SaltPitsParticle.Kind.SPARK));
        for (var crystal : GeodeCrystal.values())
        {
            particles.register(GeodeContent.sparkleParticle(crystal), spriteSet -> (options, level, x, y, z, xAux, yAux, zAux, random) ->
                    new GeodeSparkleParticle(level, x, y, z, xAux, yAux, zAux, crystal.color(), spriteSet.get(random)));
            particles.register(GeodeContent.shardParticle(crystal), spriteSet -> (options, level, x, y, z, xAux, yAux, zAux, random) ->
                    new CrystalShardParticle(level, x, y, z, xAux, yAux, zAux, crystal.color(), spriteSet.get(random)));
        }
        particles.register(SMALL_SOUL_FLAME_PARTICLE, FlameParticle.SmallFlameProvider::new);
        particles.register(TheatreContent.DUST_PARTICLE, spriteSet -> (options, level, x, y, z, xAux, yAux, zAux, random) ->
                new net.voxelindustry.voidheart.client.particle.TheatreDustParticle(level, x, y, z, spriteSet.get(random)));
        particles.register(VoidHeart.SECOND_HEART_MOTE_PARTICLE, spriteSet -> (options, level, x, y, z, xAux, yAux, zAux, random) ->
                HeartMoteParticle.lifting(level, x, y, z, xAux, yAux, zAux, spriteSet.get(random)));
        particles.register(VoidHeart.SECOND_HEART_INFALL_PARTICLE, spriteSet -> (options, level, x, y, z, xAux, yAux, zAux, random) ->
                HeartMoteParticle.infalling(level, x, y, z, xAux, yAux, zAux, spriteSet.get(random)));
        particles.register(SHROUD_SMOKE_PARTICLE, spriteSet -> (options, level, x, y, z, xAux, yAux, zAux, random) ->
                new ShroudSmokeParticle(level, x, y, z, xAux, yAux, zAux, spriteSet.get(random)));
        particles.register(SHROUD_MOTE_PARTICLE, spriteSet -> (options, level, x, y, z, xAux, yAux, zAux, random) ->
                new ShroudMoteParticle(level, x, y, z, xAux, yAux, zAux, spriteSet.get(random)));
        particles.register(ASPHODEL_MOTE_PARTICLE, spriteSet -> (options, level, x, y, z, xAux, yAux, zAux, random) ->
                new AsphodelMoteParticle(level, x, y, z, xAux, yAux, zAux, spriteSet.get(random)));
        particles.register(VoidHeart.FUNERARY_FLAME_PARTICLE, spriteSet -> (options, level, x, y, z, xAux, yAux, zAux, random) ->
                new FuneraryFlameParticle(level, x, y, z, xAux, yAux, zAux, spriteSet.get(random)));

        // Last, so addons find every look of the mod set up
        net.voxelindustry.voidheart.client.ClientAddons.register();
    }
}
