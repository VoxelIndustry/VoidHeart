package net.voxelindustry.voidheart;

import net.voxelindustry.voidheart.common.advancement.BiomeVisitTrigger;
import net.voxelindustry.voidheart.common.advancement.DiscoveryTrigger;
import net.voxelindustry.voidheart.common.advancement.MilestoneCatchUp;
import net.voxelindustry.voidheart.common.advancement.MilestoneTrigger;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.voxelindustry.voidheart.common.content.door.VoidKeyItem;
import net.voxelindustry.voidheart.common.content.flask.PlacedFlasksBlock;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.voxelindustry.voidheart.common.content.underway.UnderwaySecurity;
import net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.voxelindustry.voidheart.common.content.apparatus.ShieldPayloads;
import net.voxelindustry.voidheart.common.content.blight.BlueprintPayloads;
import net.voxelindustry.voidheart.common.content.blight.RapierStrikes;
import net.voxelindustry.voidheart.common.content.blight.ChargedSwings;
import net.voxelindustry.voidheart.common.content.rune.GearRunes;
import net.voxelindustry.voidheart.common.content.rune.PetArmorRunes;
import net.voxelindustry.voidheart.common.content.blight.EclipseLinks;
import net.voxelindustry.voidheart.common.content.rune.complex.ComplexPayloads;
import net.voxelindustry.voidheart.common.content.rune.complex.LaidComplexes;
import net.voxelindustry.voidheart.common.content.rune.face.FaceRunes;
import net.voxelindustry.voidheart.common.content.blight.BlightScytheItem;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.voxelindustry.voidheart.common.content.apparatus.ShieldingApparatus;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.voxelindustry.voidheart.common.content.oil.OilCoating;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.DimensionType;
import net.voxelindustry.voidheart.common.VoidHeartTicker;
import net.voxelindustry.voidheart.common.content.door.RiftKeys;
import net.voxelindustry.voidheart.common.content.door.VoidDoorTeleporter;
import net.voxelindustry.voidheart.common.curse.Corruption;
import net.voxelindustry.voidheart.common.energy.EnergySetup;
import net.voxelindustry.voidheart.common.curse.CursePayloads;
import net.voxelindustry.voidheart.common.content.avengingreach.AvengingReach;
import net.voxelindustry.voidheart.common.content.kleinstar.KleinStarBurstPayload;
import net.voxelindustry.voidheart.common.content.secondheart.SecondHeart;
import net.voxelindustry.voidheart.common.content.crystal.CrystalContent;
import net.voxelindustry.voidheart.common.content.rune.DragoonBeamLitany;
import net.voxelindustry.voidheart.common.content.rune.Litanies;
import net.voxelindustry.voidheart.common.content.rune.RuneContent;
import net.voxelindustry.voidheart.common.content.secondheart.ventricle.TwinVentricleContent;
import net.voxelindustry.voidheart.common.content.armor.VoidArmorContent;
import net.voxelindustry.voidheart.common.content.hoard.HoardContent;
import net.voxelindustry.voidheart.common.content.works.WorksContent;
import net.voxelindustry.voidheart.common.content.sin.SinCombat;
import net.voxelindustry.voidheart.common.content.sin.SinProficiencies;
import net.voxelindustry.voidheart.common.content.kleinstar.KleinStarPathPayload;
import net.voxelindustry.voidheart.common.content.kleinstar.KleinStarLitany;
import net.voxelindustry.voidheart.common.content.kleinstar.KleinStarSettings;
import net.voxelindustry.voidheart.common.content.kleinstar.RadiantCover;
import net.voxelindustry.voidheart.common.content.wraithveil.WallPassagePayloads;
import net.voxelindustry.voidheart.common.content.sanctum.Sanctums;
import net.voxelindustry.voidheart.common.world.atelier.Ateliers;
import net.voxelindustry.voidheart.common.content.atelier.AtelierContent;
import net.voxelindustry.voidheart.common.content.mausoleum.FuneraryFire;
import net.voxelindustry.voidheart.common.content.mausoleum.Mausoleums;
import net.voxelindustry.voidheart.common.content.wraithveil.WallPassages;
import net.voxelindustry.voidheart.common.curse.Curses;
import net.fabricmc.fabric.api.entity.event.v1.EntitySleepEvents;
import net.minecraft.server.level.ServerPlayer;
import net.voxelindustry.voidheart.common.util.VoidVoice;
import net.voxelindustry.voidheart.common.curse.VoidExposure;
import net.voxelindustry.voidheart.common.command.VoidHeartCommands;
import net.voxelindustry.voidheart.common.config.VoidHeartConfig;
import net.voxelindustry.voidheart.common.content.armillary.ArmillaryChunkHold;
import net.voxelindustry.voidheart.common.content.altar.AltarItemParticleEffect;
import net.voxelindustry.voidheart.common.content.repair.OfferingStreamParticleEffect;
import net.voxelindustry.voidheart.common.content.altar.AltarVoidParticleEffect;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.oculus.OculusChunkPayloads;
import net.voxelindustry.voidheart.common.content.oculus.OculusChunkServer;
import net.voxelindustry.voidheart.common.content.oculus.OculusControlPayload;
import net.voxelindustry.voidheart.common.content.oculus.OculusEntityPayloads;
import net.voxelindustry.voidheart.common.content.oculus.OculusLeyPayloads;
import net.voxelindustry.voidheart.common.content.oculus.OculusSightPayloads;
import net.voxelindustry.voidheart.common.content.coalescence.CoalescenceContent;
import net.voxelindustry.voidheart.common.content.recollection.RecollectionContent;
import net.voxelindustry.voidheart.common.content.research.SkinOfTheVoid;
import net.voxelindustry.voidheart.common.content.research.BoundlessContent;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.content.divining.LeySightPayload;
import net.voxelindustry.voidheart.common.ley.LeyDebugPayload;
import net.voxelindustry.voidheart.common.ley.LeyDebugView;
import net.voxelindustry.voidheart.common.ley.LeyLattice;
import net.voxelindustry.voidheart.common.ley.anchor.AnchorGlints;
import net.voxelindustry.voidheart.common.content.armillary.RiftGlints;
import net.voxelindustry.voidheart.common.ley.trace.LeyMenhirs;
import net.voxelindustry.voidheart.common.ley.anchor.AnchorPayloads;
import net.voxelindustry.voidheart.common.ley.anchor.AnchorTravel;
import net.voxelindustry.voidheart.common.ley.anchor.AnchorWaypoints;
import net.voxelindustry.voidheart.common.ley.anchor.OldAnchors;
import net.voxelindustry.voidheart.common.content.portalframe.PortalFrameParticleEffect;
import net.voxelindustry.voidheart.common.content.portalframe.PortalLinkCriterion;
import net.voxelindustry.voidheart.common.content.shatterforge.ShatterForgeItemParticleEffect;
import net.voxelindustry.voidheart.common.content.shatterforge.ShatterForgeRuneParticleEffect;
import net.voxelindustry.voidheart.common.content.tormenter.TormenterSoulHarvest;
import net.voxelindustry.voidheart.common.content.essence.SufferingHarvest;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.content.mob.BarnacleInfection;
import net.voxelindustry.voidheart.common.content.levitation.LevitationBelts;
import net.voxelindustry.voidheart.common.content.shouldereye.ShoulderEyes;
import net.voxelindustry.voidheart.common.setup.VoidHeartEffects;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.setup.VoidHeartMenus;
import net.voxelindustry.voidheart.common.setup.VoidHeartRecipes;
import net.voxelindustry.voidheart.common.setup.VoidHeartTiles;
import net.voxelindustry.voidheart.common.content.armillary.ArmillaryConnections;
import net.voxelindustry.voidheart.common.content.armillary.DaedalusConnections;
import net.voxelindustry.voidheart.common.setup.VoidHeartWorld;
import net.voxelindustry.voidheart.common.world.VoidChunkGenerator;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonTeleportLock;
import net.voxelindustry.voidheart.common.world.dungeon.VoidDungeons;

import java.util.List;
import java.util.logging.Logger;

public class VoidHeart implements ModInitializer
{
    public static final String MODID = "voidheart";

    public static final Logger LOGGER = Logger.getLogger(MODID);

    public static CreativeModeTab ITEMGROUP;

    public static ResourceKey<Level> VOID_WORLD_KEY;
    public static ResourceKey<DimensionType> VOID_DIMENSION_KEY;
    public static ParticleType<AltarVoidParticleEffect> ALTAR_VOID_PARTICLE;
    public static ParticleType<AltarItemParticleEffect> ALTAR_ITEM_PARTICLE;
    public static ParticleType<OfferingStreamParticleEffect> MENDING_OFFERING_PARTICLE;
    public static ParticleType<PortalFrameParticleEffect> PORTAL_FRAME_PARTICLE;
    public static ParticleType<ShatterForgeRuneParticleEffect> SHATTER_FORGE_RUNE_PARTICLE;
    public static ParticleType<ShatterForgeItemParticleEffect> SHATTER_FORGE_ITEM_PARTICLE;
    public static SimpleParticleType EYE_BEAM_PARTICLE;
    public static SimpleParticleType KNOWLEDGE_MOTE_PARTICLE;
    public static SimpleParticleType KNOWLEDGE_GLYPH_PARTICLE;
    public static SimpleParticleType SMOKER_WISP_PARTICLE;
    public static SimpleParticleType SMOKER_PLUME_PARTICLE;
    public static SimpleParticleType SMOKER_CORE_PARTICLE;
    public static SimpleParticleType SMOKER_EMBER_PARTICLE;
    public static SimpleParticleType VOID_FLAME_PARTICLE;
    public static SimpleParticleType VOID_EMBER_PARTICLE;
    public static SimpleParticleType MARINE_SNOW_PARTICLE;
    public static SimpleParticleType SUITOR_DUST_PARTICLE;
    public static SimpleParticleType PALATINE_MOTE_PARTICLE;
    public static SimpleParticleType DRIFTING_SAND_PARTICLE;
    public static SimpleParticleType SHOAL_SPECK_PARTICLE;
    public static SimpleParticleType SMALL_SOUL_FLAME_PARTICLE;
    public static SimpleParticleType SECOND_HEART_MOTE_PARTICLE;
    public static SimpleParticleType SHROUD_SMOKE_PARTICLE;
    public static SimpleParticleType SHROUD_MOTE_PARTICLE;
    public static SimpleParticleType ASPHODEL_MOTE_PARTICLE;
    public static SimpleParticleType FUNERARY_FLAME_PARTICLE;
    public static SimpleParticleType SECOND_HEART_INFALL_PARTICLE;
    public static SimpleParticleType SKIN_GLINT_PARTICLE;
    public static SimpleParticleType SHADOW_SMOKE_PARTICLE;

    public static PortalLinkCriterion PORTAL_LINK_CRITERION;
    public static MilestoneTrigger MILESTONE_TRIGGER;
    public static BiomeVisitTrigger BIOME_VISIT_TRIGGER;
    public static DiscoveryTrigger DISCOVERY_TRIGGER;

    @Override
    public void onInitialize()
    {
        VoidHeartConfig.load();

        VoidHeartDataComponents.registerComponents();
        VoidHeartSounds.register();
        VoidHeartBlocks.registerBlocks();
        VoidHeartItems.registerItems();
        VoidHeartEffects.register();
        VoidHeartEntities.registerEntities();
        VoidHeartItems.registerSpawnEggs();
        BarnacleInfection.register();
        ShoulderEyes.register();
        AvengingReach.register();
        net.voxelindustry.voidheart.common.content.essence.DirectFeed.register();
        ShieldingApparatus.register();
        net.voxelindustry.voidheart.common.content.oil.Clots.register();
        net.voxelindustry.voidheart.common.content.chthonian.Firmament.register();
        net.voxelindustry.voidheart.common.content.backportal.BackPortals.register();
        net.voxelindustry.voidheart.common.content.travelanchor.TravelAnchors.register();
        FuneraryFire.register();
        LevitationBelts.register();
        ShieldPayloads.register();
        net.voxelindustry.voidheart.common.content.research.PinnedPayloads.register();
        net.voxelindustry.voidheart.common.content.research.SharedPages.register();
        BlueprintPayloads.register();
        net.voxelindustry.voidheart.common.content.abomination.bell.BellPayloads.register();
        net.voxelindustry.voidheart.common.content.abomination.organ.KeptPayloads.register();
        net.voxelindustry.voidheart.common.content.atelier.AtelierPayloads.register();
        net.voxelindustry.voidheart.common.content.underway.LineMapPayloads.register();
        net.voxelindustry.voidheart.common.content.atelier.CoreTug.register();
        net.voxelindustry.voidheart.common.content.shroud.InkTug.register();
        RapierStrikes.register();
        net.voxelindustry.voidheart.common.content.blight.Seamstep.register();
        net.voxelindustry.voidheart.common.content.blight.BlightParticles.register();
        net.voxelindustry.voidheart.common.content.blight.FallThrough.register();
        net.voxelindustry.voidheart.common.content.blight.Cinch.register();
        BlightScytheItem.register();
        net.voxelindustry.voidheart.common.content.blight.BlightCrossbowItem.register();
        EclipseLinks.register();
        LaidComplexes.register();
        net.voxelindustry.voidheart.common.world.overworld.ruin.RuneRuins.register();
        ComplexPayloads.register();
        net.voxelindustry.voidheart.common.content.carving.Carvings.register();
        net.voxelindustry.voidheart.common.content.daedalus.SpeakingHorns.register();
        net.voxelindustry.voidheart.common.content.daedalus.WrithingWalls.register();
        net.voxelindustry.voidheart.common.content.daedalus.KnittingWalls.register();
        net.voxelindustry.voidheart.common.content.daedalus.WallBurrowers.register();
        net.voxelindustry.voidheart.common.content.mob.DiverHold.register();
        net.voxelindustry.voidheart.common.content.palatine.keeper.HandmaidenHold.register();
        net.voxelindustry.voidheart.common.content.carving.CarvingPayloads.register();
        net.voxelindustry.voidheart.common.content.rune.face.RuneRehearsals.register();
        FaceRunes.register();
        net.voxelindustry.voidheart.common.content.rune.face.RuneWaits.register();
        SinProficiencies.register();
        SecondHeart.register();

        VoidHeartTiles.registerTiles();
        ArmillaryChunkHold.register();
        VoidHeartMenus.registerMenus();
        EnergySetup.register();
        TwinVentricleContent.register();
        net.voxelindustry.voidheart.common.content.abomination.AbominationContent.register();
        CrystalContent.register();
        net.voxelindustry.voidheart.common.content.allicium.AlliciumContent.register();
        net.voxelindustry.voidheart.common.content.rime.RimeContent.register();
        net.voxelindustry.voidheart.common.content.monastery.MonasteryContent.register();
        net.voxelindustry.voidheart.common.content.saltpits.SaltPitsContent.register();
        net.voxelindustry.voidheart.common.content.shores.ShoresContent.register();
        net.voxelindustry.voidheart.common.content.palatine.PalatineContent.register();
        net.voxelindustry.voidheart.common.content.shores.ShoresEnvironment.register();
        net.voxelindustry.voidheart.common.content.geode.GeodeContent.register();
        net.voxelindustry.voidheart.common.content.theatre.TheatreContent.register();
        net.voxelindustry.voidheart.common.content.foundry.FoundryContent.register();
        net.voxelindustry.voidheart.common.content.palace.PalaceContent.register();
        net.voxelindustry.voidheart.common.content.cathedral.CathedralContent.register();
        net.voxelindustry.voidheart.common.content.stainedglass.StainedGlassContent.register();
        net.voxelindustry.voidheart.common.content.voidtemple.VoidTempleContent.register();
        net.voxelindustry.voidheart.common.content.forest.ForestContent.register();
        net.voxelindustry.voidheart.common.content.mycosis.MycosisContent.register();
        RuneContent.register();
        Litanies.register();
        KleinStarLitany.register();
        net.voxelindustry.voidheart.common.content.star.litany.StellarFangsLitany.register();
        net.voxelindustry.voidheart.common.content.star.litany.FuriousSunMouthLitany.register();
        net.voxelindustry.voidheart.common.content.star.litany.StarDraw.register();
        net.voxelindustry.voidheart.common.content.star.litany.FangStrikePayload.register();
        net.voxelindustry.voidheart.common.content.star.StarGlimmer.register();
        VoidArmorContent.register();
        net.voxelindustry.voidheart.common.content.scorpion.ScorpionContent.register();
        HoardContent.register();
        AtelierContent.register();
        net.voxelindustry.voidheart.common.content.trawler.TrawlerContent.register();
        net.voxelindustry.voidheart.common.content.creation.CreationContent.register();
        net.voxelindustry.voidheart.common.content.abysswell.WellContent.register();
        net.voxelindustry.voidheart.common.content.star.nursery.NurseryContent.register();
        net.voxelindustry.voidheart.common.content.altar.ring.RingContent.register();
        net.voxelindustry.voidheart.common.content.conquest.ConquestContent.register();
        net.voxelindustry.voidheart.common.content.glebe.GlebeContent.register();
        WorksContent.register();
        net.voxelindustry.voidheart.common.invasion.InvasionContent.register();

        ITEMGROUP = Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, Identifier.fromNamespaceAndPath(MODID, "item_group"), FabricCreativeModeTab.builder()
                .icon(() -> new ItemStack(VoidHeartItems.VOID_HEART))
                .title(Component.translatable("itemGroup.voidheart.item_group"))
                .displayItems((parameters, output) ->
                {
                    for (var item : VoidHeartItems.CREATIVE_TAB_ITEMS)
                    {
                        output.accept(item);
                        for (var variant : VoidHeartItems.CREATIVE_TAB_VARIANTS.getOrDefault(item, List.of()))
                            output.accept(variant.get());
                    }
                })
                .build());

        PORTAL_LINK_CRITERION = Registry.register(BuiltInRegistries.TRIGGER_TYPES, PortalLinkCriterion.ID, new PortalLinkCriterion());
        MILESTONE_TRIGGER = Registry.register(BuiltInRegistries.TRIGGER_TYPES, MilestoneTrigger.ID, new MilestoneTrigger());
        BIOME_VISIT_TRIGGER = Registry.register(BuiltInRegistries.TRIGGER_TYPES, BiomeVisitTrigger.ID, new BiomeVisitTrigger());
        DISCOVERY_TRIGGER = Registry.register(BuiltInRegistries.TRIGGER_TYPES, DiscoveryTrigger.ID, new DiscoveryTrigger());
        DiscoveryTrigger.register();
        ServerTickEvents.END_SERVER_TICK.register(BiomeVisitTrigger::tick);
        ServerTickEvents.END_SERVER_TICK.register(MilestoneCatchUp::tick);

        Knowledge.register();
        net.voxelindustry.voidheart.common.content.research.Constellations.register();
        BoundlessContent.register();
        RecollectionContent.register();
        CoalescenceContent.register();
        SkinOfTheVoid.register();
        net.voxelindustry.voidheart.common.content.shadowflesh.ShadowFlesh.register();
        net.voxelindustry.voidheart.common.content.body.Body.register();
        UseBlockCallback.EVENT.register(PlacedFlasksBlock::place);
        UseBlockCallback.EVENT.register(VoidKeyItem::useBeforeDoor);

        VoidHeartRecipes.registerRecipes();
        VoidHeartWorld.registerGeneration();

        VoidHeartTicker.register();
        ServerTickEvents.END_SERVER_TICK.register(VoidDoorTeleporter::tickServer);
        ServerTickEvents.END_SERVER_TICK.register(RiftKeys::tickServer);
        ServerTickEvents.END_SERVER_TICK.register(net.voxelindustry.voidheart.common.content.door.DoorSights::tickServer);
        ServerTickEvents.END_SERVER_TICK.register(net.voxelindustry.voidheart.common.content.door.DoorGuises::tickServer);
        ServerTickEvents.END_SERVER_TICK.register(ShoulderEyes::tickServer);
        ServerTickEvents.END_SERVER_TICK.register(ShieldingApparatus::tickServer);
        ServerTickEvents.END_SERVER_TICK.register(LevitationBelts::tickServer);
        ServerTickEvents.END_SERVER_TICK.register(net.voxelindustry.voidheart.common.content.palatine.keeper.FlightWatch::tickServer);
        ServerTickEvents.END_SERVER_TICK.register(BarnacleInfection::tickServer);
        ServerTickEvents.END_SERVER_TICK.register(Knowledge::tickServer);
        ServerTickEvents.END_SERVER_TICK.register(RapierStrikes::tickServer);
        AttackEntityCallback.EVENT.register(ChargedSwings::beforeAttack);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
        {
            Knowledge.sendSnapshot(handler.getPlayer());
            // Item pages can be read away from any repository, so their recipes come with the player
            Knowledge.sendRecipes(handler.getPlayer());
        });
        ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((server, resources, success) ->
        {
            if (success)
                Knowledge.sendRecipes(server.getPlayerList().getPlayers(), net.voxelindustry.voidheart.common.content.research.RecipeSheet.collect(server));
        });
        ServerLivingEntityEvents.AFTER_DAMAGE.register(ShoulderEyes::onDamage);
        ServerLivingEntityEvents.AFTER_DAMAGE.register(AvengingReach::onDamage);
        ServerTickEvents.END_SERVER_TICK.register(AvengingReach::tickServer);
        ServerLivingEntityEvents.AFTER_DEATH.register(TormenterSoulHarvest::onDeath);
        ServerLivingEntityEvents.AFTER_DEATH.register(SufferingHarvest::onDeath);
        // A killing blow lands too, though the damage event skips it
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamage, damage, blocked) ->
        {
            if (!blocked)
                OilCoating.onHitLanded(entity, source);
        });
        ServerLivingEntityEvents.AFTER_DEATH.register(OilCoating::onHitLanded);
        ServerPlayerEvents.LEAVE.register(ShoulderEyes::onLeave);
        ServerPlayerEvents.LEAVE.register(AvengingReach::onLeave);
        ServerTickEvents.END_SERVER_TICK.register(SinCombat::tickServer);
        ServerPlayerEvents.LEAVE.register(SinCombat::onLeave);
        // Ahead of the gear's, so a creature's armor reads the health a hit left before a striker's Strike answer takes more
        PetArmorRunes.register();
        GearRunes.register();
        net.voxelindustry.voidheart.common.content.rune.mark.PetMarks.register();

        Corruption.register();
        VoidExposure.register();
        VoidVoice.register();
        CursePayloads.register();
        WallPassagePayloads.register();
        KleinStarBurstPayload.register();
        net.voxelindustry.voidheart.common.content.kleinstar.RadiantCoverPayload.register();
        KleinStarPathPayload.register();
        KleinStarSettings.register();
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> KleinStarSettings.onJoin(handler.getPlayer()));
        ServerTickEvents.END_SERVER_TICK.register(KleinStarSettings::tickServer);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> net.voxelindustry.voidheart.common.content.star.StarGlimmer.onJoin(handler.getPlayer()));
        ServerTickEvents.END_SERVER_TICK.register(net.voxelindustry.voidheart.common.content.star.StarGlimmer::tickServer);
        ServerTickEvents.END_SERVER_TICK.register(RadiantCover::tickServer);
        WallPassages.register();
        Sanctums.register();
        Ateliers.register();
        net.voxelindustry.voidheart.common.world.underway.ArmedForts.register();
        net.voxelindustry.voidheart.common.content.underway.security.MachineRefits.register();
        net.voxelindustry.voidheart.common.content.underway.security.WalkersGait.register();
        net.voxelindustry.voidheart.common.content.underway.SteamClouds.register();
        net.voxelindustry.voidheart.common.content.underway.SurgeWaves.register();
        net.voxelindustry.voidheart.common.content.underway.convoy.ConvoyHauntings.register();
        Mausoleums.register();
        net.voxelindustry.voidheart.common.content.fight.FightParties.register();
        ServerTickEvents.END_SERVER_TICK.register(Curses::tickServer);
        ServerTickEvents.END_SERVER_TICK.register(VoidDungeons::tickServer);
        ServerLivingEntityEvents.AFTER_DEATH.register(net.voxelindustry.voidheart.common.world.dungeon.DungeonReinforcements::onDeath);
        net.voxelindustry.voidheart.common.content.mob.EliteMobs.register();
        ServerTickEvents.END_SERVER_TICK.register(VoidDaedalus::tickServer);
        ServerTickEvents.END_SERVER_TICK.register(net.voxelindustry.voidheart.common.world.daedalus.DaedalusReinforcements::tickServer);
        ServerTickEvents.END_SERVER_TICK.register(net.voxelindustry.voidheart.common.world.dungeon.PetArrivals::tickServer);
        ServerTickEvents.END_SERVER_TICK.register(net.voxelindustry.voidheart.common.content.underway.UnderwayReinforcements::tickServer);
        ServerLivingEntityEvents.AFTER_DEATH.register(net.voxelindustry.voidheart.common.world.daedalus.DaedalusReinforcements::onDeath);
        ServerLivingEntityEvents.AFTER_DEATH.register(net.voxelindustry.voidheart.common.world.daedalus.DaedalusGarrisonState::onDeath);
        ServerTickEvents.END_SERVER_TICK.register(ArmillaryConnections::tickServer);
        ServerTickEvents.END_SERVER_TICK.register(net.voxelindustry.voidheart.common.content.trawler.TrawlHauls::tickServer);
        ServerLivingEntityEvents.AFTER_DEATH.register(net.voxelindustry.voidheart.common.content.trawler.TrawlHauls::onDeath);
        ServerTickEvents.END_SERVER_TICK.register(DaedalusConnections::tickServer);
        ServerTickEvents.END_SERVER_TICK.register(net.voxelindustry.voidheart.common.content.armillary.ShoresConnections::tickServer);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> ArmillaryConnections.onJoin(handler.getPlayer()));
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> DaedalusConnections.onJoin(handler.getPlayer()));
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> net.voxelindustry.voidheart.common.content.armillary.ShoresConnections.onJoin(handler.getPlayer()));
        net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register(
                (player, origin, destination) -> net.voxelindustry.voidheart.common.content.armillary.ShoresConnections.onChangeLevel(player, origin));
        net.voxelindustry.voidheart.common.content.abysswell.WellWays.register();
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> net.voxelindustry.voidheart.common.content.covenant.CovenantPayloads.sendMates(handler.getPlayer()));
        UseItemCallback.EVENT.register(DungeonTeleportLock::onUseItem);
        ServerPlayerEvents.LEAVE.register(Curses::onLeave);
        EntityTrackingEvents.START_TRACKING.register(Curses::onStartTracking);
        EntitySleepEvents.START_SLEEPING.register((sleeper, pos) ->
        {
            if (sleeper instanceof ServerPlayer player)
                Curses.onStartSleeping(player);
        });
        ServerPlayNetworking.registerGlobalReceiver(CursePayloads.Settled.TYPE, (payload, context) -> Curses.onSettled(context.player(), payload.seed()));
        ServerPlayerEvents.LEAVE.register(VoidExposure::onLeave);

        CommandRegistrationCallback.EVENT.register(VoidHeartCommands::register);
        PayloadTypeRegistry.clientboundPlay().register(LeyDebugPayload.TYPE, LeyDebugPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(LeySightPayload.TYPE, LeySightPayload.CODEC);
        ServerTickEvents.END_SERVER_TICK.register(LeyDebugView::tickServer);

        PayloadTypeRegistry.serverboundPlay().register(OculusControlPayload.TYPE, OculusControlPayload.STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(OculusControlPayload.TYPE, OculusControlPayload::handle);
        OculusChunkPayloads.register();
        ServerPlayNetworking.registerGlobalReceiver(OculusChunkPayloads.Request.TYPE, OculusChunkServer::handle);
        ServerTickEvents.END_SERVER_TICK.register(OculusChunkServer::tick);
        net.voxelindustry.voidheart.common.content.oculus.OculusMemoryPayloads.register();
        OculusEntityPayloads.register();
        ServerPlayNetworking.registerGlobalReceiver(OculusEntityPayloads.Request.TYPE, OculusEntityPayloads::handle);
        OculusLeyPayloads.register();
        ServerPlayNetworking.registerGlobalReceiver(OculusLeyPayloads.Request.TYPE, OculusLeyPayloads::handle);
        net.voxelindustry.voidheart.common.content.oculus.OculusGridPayloads.register();
        ServerPlayNetworking.registerGlobalReceiver(net.voxelindustry.voidheart.common.content.oculus.OculusGridPayloads.Request.TYPE,
                net.voxelindustry.voidheart.common.content.oculus.OculusGridPayloads::handle);
        OculusSightPayloads.register();
        ServerPlayNetworking.registerGlobalReceiver(OculusSightPayloads.Request.TYPE, OculusSightPayloads::handleSight);
        ServerPlayNetworking.registerGlobalReceiver(OculusSightPayloads.ReliefRequest.TYPE, OculusSightPayloads::handleRelief);

        AnchorPayloads.register();
        ServerPlayNetworking.registerGlobalReceiver(AnchorPayloads.TravelRequest.TYPE, AnchorTravel::handle);
        ServerPlayNetworking.registerGlobalReceiver(AnchorPayloads.RenameRequest.TYPE, AnchorTravel::handleRename);
        net.voxelindustry.voidheart.common.world.dungeon.VaultBounds.register();
        ServerChunkEvents.CHUNK_LOAD.register((level, chunk, generated) -> OldAnchors.get(level).ifPresent(anchors -> anchors.onChunkLoad(chunk)));
        ServerChunkEvents.CHUNK_LOAD.register((level, chunk, generated) ->
        {
            if (generated && VoidHeartConfig.get().leyMenhirsGenerate)
                LeyMenhirs.onChunkGenerated(level, chunk);
        });
        ServerTickEvents.END_SERVER_TICK.register(AnchorWaypoints::tickServer);
        AnchorGlints.register();
        ServerTickEvents.END_SERVER_TICK.register(AnchorGlints::tickServer);
        RiftGlints.register();
        net.voxelindustry.voidheart.common.world.pocket.PocketChunkHold.register();
        ServerTickEvents.END_SERVER_TICK.register(RiftGlints::tickServer);
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
        {
            AnchorGlints.forget(handler.getPlayer().getUUID());
            net.voxelindustry.voidheart.common.content.star.litany.StarDraw.onLeave(handler.getPlayer());
            RiftGlints.forget(handler.getPlayer().getUUID());
            AnchorWaypoints.forget(handler.getPlayer().getUUID());
            Knowledge.forgetReader(handler.getPlayer().getUUID());
            Knowledge.forgetUnlocked(handler.getPlayer().getUUID());
        });
        ServerTickEvents.END_LEVEL_TICK.register(UnderwaySecurity::tickLevel);
        ServerChunkEvents.CHUNK_LOAD.register((level, chunk, generated) -> UnderwaySecurity.chunkLoaded(level, chunk.getPos()));
        ServerTickEvents.END_LEVEL_TICK.register(net.voxelindustry.voidheart.common.content.underway.UnderwayGateOpening::tickLevel);
        ServerChunkEvents.CHUNK_LOAD.register((level, chunk, generated) -> net.voxelindustry.voidheart.common.content.underway.UnderwayGateOpening.chunkLoaded(level, chunk.getPos()));

        ServerLifecycleEvents.SERVER_STOPPED.register(server ->
        {
            LeyLattice.clear();
            Knowledge.clearReaders();
            LeyDebugView.clear();
            OldAnchors.clear();
            AnchorWaypoints.clear();
            AnchorGlints.clear();
            RiftGlints.clear();
            AnchorTravel.clear();
            OculusChunkServer.clear();
            net.voxelindustry.voidheart.common.content.oculus.OculusMemoryPayloads.clear();
            OculusEntityPayloads.clear();
            OculusLeyPayloads.clear();
            net.voxelindustry.voidheart.common.content.oculus.OculusGridPayloads.clear();
            OculusSightPayloads.clear();
            ShoulderEyes.clear();
            AvengingReach.clear();
            SinCombat.clear();
            GearRunes.clear();
            FaceRunes.clear();
            SecondHeart.clear();
            RadiantCover.clear();
            KleinStarSettings.clear();
            Litanies.clear();
            DragoonBeamLitany.clear();
            net.voxelindustry.voidheart.common.content.star.litany.StarDraw.clear();
            net.voxelindustry.voidheart.common.content.star.StarGlimmer.clear();
            Curses.clear();
            DungeonTeleportLock.clear();
            net.voxelindustry.voidheart.common.content.carving.CarvingReading.clear();
            VoidDaedalus.clear();
            net.voxelindustry.voidheart.common.world.daedalus.DaedalusReinforcements.clear();
            net.voxelindustry.voidheart.common.content.underway.UnderwayReinforcements.clear();
        });

        VOID_WORLD_KEY = ResourceKey.create(Registries.DIMENSION, Identifier.fromNamespaceAndPath(MODID, "void"));
        VOID_DIMENSION_KEY = ResourceKey.create(Registries.DIMENSION_TYPE, Identifier.fromNamespaceAndPath(MODID, "void"));

        Registry.register(BuiltInRegistries.LOOT_CONDITION_TYPE, Identifier.fromNamespaceAndPath(MODID, "dungeon_size"),
                net.voxelindustry.voidheart.common.world.dungeon.DungeonSizeCondition.MAP_CODEC);
        Registry.register(BuiltInRegistries.LOOT_CONDITION_TYPE, Identifier.fromNamespaceAndPath(MODID, "dungeon_depth"),
                net.voxelindustry.voidheart.common.world.dungeon.DungeonDepthCondition.MAP_CODEC);
        Registry.register(BuiltInRegistries.LOOT_FUNCTION_TYPE, Identifier.fromNamespaceAndPath(MODID, "carving_fragments"),
                net.voxelindustry.voidheart.common.content.carving.CarvingFragmentsFunction.MAP_CODEC);

        Registry.register(
                BuiltInRegistries.CHUNK_GENERATOR,
                Identifier.fromNamespaceAndPath(MODID, "void_gen"),
                VoidChunkGenerator.CODEC);

        Registry.register(BuiltInRegistries.PARTICLE_TYPE,
                Identifier.fromNamespaceAndPath(MODID, "altar_void"), ALTAR_VOID_PARTICLE = FabricParticleTypes.complex(true, AltarVoidParticleEffect.CODEC, AltarVoidParticleEffect.STREAM_CODEC));
        Registry.register(BuiltInRegistries.PARTICLE_TYPE,
                Identifier.fromNamespaceAndPath(MODID, "altar_item"), ALTAR_ITEM_PARTICLE = FabricParticleTypes.complex(true, AltarItemParticleEffect.CODEC, AltarItemParticleEffect.STREAM_CODEC));
        Registry.register(BuiltInRegistries.PARTICLE_TYPE,
                Identifier.fromNamespaceAndPath(MODID, "mending_offering"), MENDING_OFFERING_PARTICLE = FabricParticleTypes.complex(true, OfferingStreamParticleEffect.CODEC, OfferingStreamParticleEffect.STREAM_CODEC));
        Registry.register(BuiltInRegistries.PARTICLE_TYPE,
                Identifier.fromNamespaceAndPath(MODID, "portal_frame"), PORTAL_FRAME_PARTICLE = FabricParticleTypes.complex(true, PortalFrameParticleEffect.CODEC, PortalFrameParticleEffect.STREAM_CODEC));
        Registry.register(BuiltInRegistries.PARTICLE_TYPE,
                Identifier.fromNamespaceAndPath(MODID, "shatter_forge_rune"), SHATTER_FORGE_RUNE_PARTICLE = FabricParticleTypes.complex(true, ShatterForgeRuneParticleEffect.CODEC, ShatterForgeRuneParticleEffect.STREAM_CODEC));
        Registry.register(BuiltInRegistries.PARTICLE_TYPE,
                Identifier.fromNamespaceAndPath(MODID, "shatter_forge_item"), SHATTER_FORGE_ITEM_PARTICLE = FabricParticleTypes.complex(true, ShatterForgeItemParticleEffect.CODEC, ShatterForgeItemParticleEffect.STREAM_CODEC));
        Registry.register(BuiltInRegistries.PARTICLE_TYPE,
                Identifier.fromNamespaceAndPath(MODID, "eye_beam"), EYE_BEAM_PARTICLE = FabricParticleTypes.simple(true));
        Registry.register(BuiltInRegistries.PARTICLE_TYPE,
                Identifier.fromNamespaceAndPath(MODID, "knowledge_mote"), KNOWLEDGE_MOTE_PARTICLE = FabricParticleTypes.simple(false));
        Registry.register(BuiltInRegistries.PARTICLE_TYPE,
                Identifier.fromNamespaceAndPath(MODID, "knowledge_glyph"), KNOWLEDGE_GLYPH_PARTICLE = FabricParticleTypes.simple(false));
        SMOKER_WISP_PARTICLE = registerSimpleParticle("smoker_wisp", true);
        SMOKER_PLUME_PARTICLE = registerSimpleParticle("smoker_plume", true);
        SMOKER_CORE_PARTICLE = registerSimpleParticle("smoker_core", true);
        SMOKER_EMBER_PARTICLE = registerSimpleParticle("smoker_ember", true);
        VOID_FLAME_PARTICLE = registerSimpleParticle("void_flame", true);
        VOID_EMBER_PARTICLE = registerSimpleParticle("void_ember", true);
        MARINE_SNOW_PARTICLE = registerSimpleParticle("marine_snow", false);
        SUITOR_DUST_PARTICLE = registerSimpleParticle("suitor_dust", false);
        PALATINE_MOTE_PARTICLE = registerSimpleParticle("palatine_mote", false);
        DRIFTING_SAND_PARTICLE = registerSimpleParticle("drifting_sand", false);
        SHOAL_SPECK_PARTICLE = registerSimpleParticle("shoal_speck", true);
        SMALL_SOUL_FLAME_PARTICLE = registerSimpleParticle("small_soul_flame", false);
        SECOND_HEART_MOTE_PARTICLE = registerSimpleParticle("second_heart_mote", true);
        SHROUD_SMOKE_PARTICLE = registerSimpleParticle("shroud_smoke", true);
        SHROUD_MOTE_PARTICLE = registerSimpleParticle("shroud_mote", true);
        ASPHODEL_MOTE_PARTICLE = registerSimpleParticle("asphodel_mote", false);
        FUNERARY_FLAME_PARTICLE = registerSimpleParticle("funerary_flame", true);
        SECOND_HEART_INFALL_PARTICLE = registerSimpleParticle("second_heart_infall", true);
        SKIN_GLINT_PARTICLE = registerSimpleParticle("skin_glint", false);
        SHADOW_SMOKE_PARTICLE = registerSimpleParticle("shadow_smoke", true);

        EssenceRegistry.register();
        net.voxelindustry.voidheart.common.content.rune.Glyphs.register();
        net.voxelindustry.voidheart.common.content.rune.RuneCarriers.register();
        net.voxelindustry.voidheart.common.content.abomination.AbominationParts.register();
        net.voxelindustry.voidheart.common.content.abomination.FrameForms.register();

        // Last, so addons find every built-in registered
        net.voxelindustry.voidheart.common.addon.Addons.register();
    }

    private static SimpleParticleType registerSimpleParticle(String name, boolean alwaysVisible)
    {
        return Registry.register(BuiltInRegistries.PARTICLE_TYPE, Identifier.fromNamespaceAndPath(MODID, name), FabricParticleTypes.simple(alwaysVisible));
    }
}
