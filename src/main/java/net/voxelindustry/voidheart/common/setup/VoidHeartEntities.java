package net.voxelindustry.voidheart.common.setup;

import net.voxelindustry.voidheart.common.content.marionette.MarionetteDancer;
import net.voxelindustry.voidheart.common.content.marionette.MarionetteJester;
import net.voxelindustry.voidheart.common.content.marionette.MarionetteKnife;
import net.voxelindustry.voidheart.common.content.marionette.MarionetteSoldier;
import net.voxelindustry.voidheart.common.content.marionette.MarionetteString;
import net.voxelindustry.voidheart.common.content.sanctum.VeilGate;
import net.voxelindustry.voidheart.common.content.sanctum.BilePool;
import net.voxelindustry.voidheart.common.content.sanctum.BileGlob;
import net.voxelindustry.voidheart.common.content.sanctum.FleshTentacle;
import net.voxelindustry.voidheart.common.content.sanctum.VileFleshMass;
import net.voxelindustry.voidheart.common.content.mausoleum.Dullahan;
import net.voxelindustry.voidheart.common.content.mausoleum.MaleficentWisp;
import net.voxelindustry.voidheart.common.content.sanctum.LesserShoggoth;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.voxelindustry.voidheart.common.content.blight.HarvestWraith;
import net.voxelindustry.voidheart.common.content.blight.ThrownBlightSpear;
import net.voxelindustry.voidheart.common.content.blight.EclipseBolt;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.voxelindustry.voidheart.common.content.mob.ArcaneBolt;
import net.voxelindustry.voidheart.common.content.mob.ArcaneEye;
import net.voxelindustry.voidheart.common.content.mob.Centurion;
import net.voxelindustry.voidheart.common.content.mob.CorruptedBarnacle;
import net.voxelindustry.voidheart.common.content.mob.CorruptedCrab;
import net.voxelindustry.voidheart.common.content.mob.EyeMaw;
import net.voxelindustry.voidheart.common.content.mob.FallenAdept;
import net.voxelindustry.voidheart.common.content.mob.FallenBishop;
import net.voxelindustry.voidheart.common.content.mob.FallenElder;
import net.voxelindustry.voidheart.common.content.mob.FallenNovice;
import net.voxelindustry.voidheart.common.content.mob.Conductor;
import net.voxelindustry.voidheart.common.content.mob.Crier;
import net.voxelindustry.voidheart.common.content.mob.Diver;
import net.voxelindustry.voidheart.common.content.mob.Ingrown;
import net.voxelindustry.voidheart.common.content.mob.KernacianDragoon;
import net.voxelindustry.voidheart.common.content.mob.LargeEyeMaw;
import net.voxelindustry.voidheart.common.content.mob.Legionary;
import net.voxelindustry.voidheart.common.content.mob.MalignantBoulder;
import net.voxelindustry.voidheart.common.content.mob.StalkingWraith;
import net.voxelindustry.voidheart.common.content.mob.ScarabHops;
import net.voxelindustry.voidheart.common.content.mob.WraithScarab;
import net.voxelindustry.voidheart.common.content.mob.WraithBeast;
import net.voxelindustry.voidheart.common.content.mob.VoidGhoul;
import net.voxelindustry.voidheart.common.content.underway.UnderwayKeyEntity;
import net.voxelindustry.voidheart.common.content.underway.security.EmbrasureGun;
import net.voxelindustry.voidheart.common.content.underway.security.Automaton;
import net.voxelindustry.voidheart.common.content.underway.security.Fitter;
import net.voxelindustry.voidheart.common.content.underway.security.Mantlet;
import net.voxelindustry.voidheart.common.content.underway.security.Gunlayer;
import net.voxelindustry.voidheart.common.content.underway.security.Marshal;
import net.voxelindustry.voidheart.common.content.underway.security.Stoker;
import net.voxelindustry.voidheart.common.content.underway.security.RamCart;
import net.voxelindustry.voidheart.common.content.underway.security.Sapper;
import net.voxelindustry.voidheart.common.content.underway.security.Searchlight;
import net.voxelindustry.voidheart.common.content.underway.security.Tripwire;
import net.voxelindustry.voidheart.common.content.underway.security.TurretWell;
import net.voxelindustry.voidheart.common.content.underway.security.SentinelEye;
import net.voxelindustry.voidheart.common.content.foundry.Foreman;
import net.voxelindustry.voidheart.common.content.underway.security.TurretCupola;
import net.voxelindustry.voidheart.common.content.kleinstar.KleinStar;
import net.voxelindustry.voidheart.common.content.mob.VoidOrb;
import net.voxelindustry.voidheart.common.content.mob.Treant;
import net.voxelindustry.voidheart.common.content.mob.VoidSkeleton;
import net.voxelindustry.voidheart.common.content.mob.Wraith;
import net.voxelindustry.voidheart.common.content.mob.WraithStain;
import net.voxelindustry.voidheart.common.content.shouldereye.ShoulderEyeEntity;
import net.voxelindustry.voidheart.common.content.star.litany.StellarFang;
import net.voxelindustry.voidheart.common.content.star.litany.SunMouth;
import net.voxelindustry.voidheart.common.content.trawler.visitation.Glutton;
import net.voxelindustry.voidheart.common.content.trawler.visitation.Gyre;
import net.voxelindustry.voidheart.common.content.trawler.visitation.Usher;
import net.voxelindustry.voidheart.common.content.trawler.visitation.Votary;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

public class VoidHeartEntities
{
    public static EntityType<ShoulderEyeEntity> SHOULDER_EYE;

    public static EntityType<VoidSkeleton> VOID_SKELETON;
    public static EntityType<VoidGhoul> VOID_GHOUL;
    public static EntityType<Wraith> WRAITH;
    public static EntityType<WraithStain> WRAITH_STAIN;
    public static EntityType<HarvestWraith> HARVEST_WRAITH;
    public static EntityType<ThrownBlightSpear> THROWN_BLIGHT_SPEAR;
    public static EntityType<EclipseBolt> ECLIPSE_BOLT;
    public static EntityType<CorruptedCrab> CORRUPTED_CRAB_SMALL;
    public static EntityType<CorruptedCrab> CORRUPTED_CRAB_MEDIUM;
    public static EntityType<CorruptedCrab> CORRUPTED_CRAB_LARGE;
    public static EntityType<CorruptedBarnacle> CORRUPTED_BARNACLE;
    public static EntityType<FallenNovice> FALLEN_NOVICE;
    public static EntityType<FallenAdept> FALLEN_ADEPT;
    public static EntityType<FallenElder> FALLEN_ELDER;
    public static EntityType<net.voxelindustry.voidheart.common.invasion.keep.army.FallenGuard>        FALLEN_GUARD;
    public static EntityType<net.voxelindustry.voidheart.common.invasion.keep.army.FallenHallebardier> FALLEN_HALLEBARDIER;
    public static EntityType<net.voxelindustry.voidheart.common.invasion.keep.army.FallenKnight>       FALLEN_KNIGHT;
    public static EntityType<net.voxelindustry.voidheart.common.invasion.keep.apostle.Apostle>          APOSTLE;
    public static EntityType<net.voxelindustry.voidheart.common.invasion.keep.wyvern.Wyvern>            WYVERN;
    public static EntityType<net.voxelindustry.voidheart.common.invasion.overgrowth.Nuncio>             NUNCIO;
    public static EntityType<net.voxelindustry.voidheart.common.invasion.keep.army.KeepBallista>       KEEP_BALLISTA;
    public static EntityType<net.voxelindustry.voidheart.common.invasion.keep.army.KeepTurret>         KEEP_TURRET;
    public static EntityType<net.voxelindustry.voidheart.common.invasion.keep.army.BallistaBolt>       BALLISTA_BOLT;
    public static EntityType<net.voxelindustry.voidheart.common.invasion.keep.army.KeepSapper>         KEEP_SAPPER;
    public static EntityType<net.voxelindustry.voidheart.common.invasion.keep.army.KeepSiegeRam>       KEEP_SIEGE_RAM;
    public static EntityType<net.voxelindustry.voidheart.common.invasion.keep.army.SapperCharge>       SAPPER_CHARGE;
    public static EntityType<VoidOrb> VOID_ORB;
    public static EntityType<KleinStar> KLEIN_STAR;
    public static EntityType<StellarFang> STELLAR_FANG;
    public static EntityType<SunMouth> SUN_MOUTH;
    public static EntityType<EyeMaw> EYE_MAW;
    public static EntityType<LargeEyeMaw> LARGE_EYE_MAW;
    public static EntityType<ArcaneEye> ARCANE_EYE;
    public static EntityType<ArcaneBolt> ARCANE_BOLT;
    public static EntityType<LesserShoggoth> LESSER_SHOGGOTH;
    public static EntityType<Glutton> GLUTTON;
    public static EntityType<Gyre> GYRE;
    public static EntityType<Votary> VOTARY;
    public static EntityType<Usher> USHER;
    public static EntityType<VileFleshMass> VILE_FLESH_MASS;
    public static EntityType<Dullahan> DULLAHAN;
    public static EntityType<MaleficentWisp> MALEFICENT_WISP;
    public static EntityType<FleshTentacle> FLESH_TENTACLE;
    public static EntityType<BileGlob> BILE_GLOB;
    public static EntityType<BilePool> BILE_POOL;
    public static EntityType<VeilGate> VEIL_GATE;
    public static EntityType<StalkingWraith> STALKING_WRAITH;
    public static EntityType<WraithScarab> WRAITH_SCARAB;
    public static EntityType<WraithBeast> WRAITH_BEAST;
    public static EntityType<FallenBishop> FALLEN_BISHOP;
    public static EntityType<MalignantBoulder> MALIGNANT_BOULDER;
    public static EntityType<Legionary> LEGIONARY;
    public static EntityType<Centurion> CENTURION;
    public static EntityType<KernacianDragoon> KERNACIAN_DRAGOON;
    public static EntityType<Ingrown> INGROWN;
    public static EntityType<Conductor> CONDUCTOR;
    public static EntityType<Crier> CRIER;
    public static EntityType<Diver> DIVER;
    public static EntityType<net.voxelindustry.voidheart.common.content.mob.Registrar> REGISTRAR;
    public static EntityType<net.voxelindustry.voidheart.common.content.mob.Pendulum> PENDULUM;
    public static EntityType<net.voxelindustry.voidheart.common.content.underway.convoy.ArmoredConvoy> ARMORED_CONVOY;
    public static EntityType<net.voxelindustry.voidheart.common.content.atelier.mess.KernacianMess> KERNACIAN_MESS;
    public static EntityType<net.voxelindustry.voidheart.common.content.atelier.mess.AtelierGun> ATELIER_GUN;
    public static EntityType<net.voxelindustry.voidheart.common.content.atelier.mess.HurledAnvil> HURLED_ANVIL;
    public static EntityType<Treant> TREANT;
    public static EntityType<UnderwayKeyEntity> UNDERWAY_KEY;
    public static EntityType<SentinelEye> SENTINEL_EYE;
    public static EntityType<TurretCupola> TURRET_CUPOLA;
    public static EntityType<EmbrasureGun> EMBRASURE_GUN;
    public static EntityType<Automaton> AUTOMATON;
    public static EntityType<Tripwire> TRIPWIRE;
    public static EntityType<TurretWell> TURRET_WELL;
    public static EntityType<Searchlight> SEARCHLIGHT;
    public static EntityType<Mantlet> MANTLET;
    public static EntityType<RamCart> RAM_CART;
    public static EntityType<Sapper> SAPPER;
    public static EntityType<Fitter> FITTER;
    public static EntityType<Stoker> STOKER;
    public static EntityType<Marshal> MARSHAL;
    public static EntityType<Gunlayer> GUNLAYER;
    public static EntityType<MarionetteSoldier> MARIONETTE_SOLDIER;
    public static EntityType<MarionetteDancer> MARIONETTE_DANCER;
    public static EntityType<MarionetteJester> MARIONETTE_JESTER;
    public static EntityType<MarionetteString> MARIONETTE_STRING;
    public static EntityType<MarionetteKnife> MARIONETTE_KNIFE;
    public static EntityType<net.voxelindustry.voidheart.common.content.palace.SentinelStatue> SENTINEL_STATUE;
    public static EntityType<Foreman> FOREMAN;
    public static EntityType<net.voxelindustry.voidheart.common.content.palace.Seneschal> SENESCHAL;
    public static EntityType<net.voxelindustry.voidheart.common.content.rime.Aurochs> AUROCHS;
    public static EntityType<net.voxelindustry.voidheart.common.content.saltpits.Penitent> PENITENT;
    public static EntityType<net.voxelindustry.voidheart.common.content.glassed.Sandclad> SANDCLAD;
    public static EntityType<net.voxelindustry.voidheart.common.content.geode.Peacock> PEACOCK;
    public static EntityType<net.voxelindustry.voidheart.common.content.geode.PeacockGem> PEACOCK_GEM;
    public static EntityType<net.voxelindustry.voidheart.common.content.theatre.Understudy> UNDERSTUDY;
    public static EntityType<net.voxelindustry.voidheart.common.content.cathedral.Cantor> CANTOR;
    public static EntityType<net.voxelindustry.voidheart.common.content.voidtemple.Undertow> UNDERTOW;
    public static EntityType<net.voxelindustry.voidheart.common.content.mycosis.CapMother> CAP_MOTHER;
    public static EntityType<net.voxelindustry.voidheart.common.content.mycosis.CapSprout> CAP_SPROUT;
    public static EntityType<net.voxelindustry.voidheart.common.content.mycosis.CapSpore> CAP_SPORE;
    public static EntityType<net.voxelindustry.voidheart.common.content.depths.ColonyBell> COLONY_BELL;
    public static EntityType<net.voxelindustry.voidheart.common.content.depths.BuddedBell> BUDDED_BELL;
    public static EntityType<net.voxelindustry.voidheart.common.content.rune.DevouringMaw> DEVOURING_MAW;
    public static EntityType<net.voxelindustry.voidheart.common.content.rune.CourtDouble> COURT_DOUBLE;
    public static EntityType<net.voxelindustry.voidheart.common.content.body.shedskin.ShedSkin> SHED_SKIN;
    public static EntityType<net.voxelindustry.voidheart.common.content.rune.RootSpread> ROOT_SPREAD;
    public static EntityType<net.voxelindustry.voidheart.common.content.rune.RimeGlaze> RIME_GLAZE;
    public static EntityType<net.voxelindustry.voidheart.common.content.rune.SwingChain> SWING_CHAIN;
    public static EntityType<net.voxelindustry.voidheart.common.content.monastery.Lammergeier> LAMMERGEIER;
    public static EntityType<net.voxelindustry.voidheart.common.content.shores.army.Taken> TAKEN;
    public static EntityType<net.voxelindustry.voidheart.common.content.shores.army.Captive> CAPTIVE;
    public static EntityType<net.voxelindustry.voidheart.common.content.shores.army.Herald> HERALD;
    public static EntityType<net.voxelindustry.voidheart.common.content.shores.army.Standard> STANDARD;
    public static EntityType<net.voxelindustry.voidheart.common.content.shores.army.RuneBanner> RUNE_BANNER;
    public static EntityType<net.voxelindustry.voidheart.common.content.shores.banner.CovenantBanner> COVENANT_BANNER;
    public static EntityType<net.voxelindustry.voidheart.common.content.glebe.GlebePot> GLEBE_POT;
    public static EntityType<net.voxelindustry.voidheart.common.content.glebe.ThrownGlebeFruit> THROWN_GLEBE_FRUIT;
    public static EntityType<net.voxelindustry.voidheart.common.content.glebe.GapingBait> GAPING_BAIT;
    public static EntityType<net.voxelindustry.voidheart.common.content.shores.dredge.Grapnel> GRAPNEL;
    public static EntityType<net.voxelindustry.voidheart.common.content.shores.army.Novice> NOVICE;
    public static EntityType<net.voxelindustry.voidheart.common.content.shores.army.NoviceRune> NOVICE_RUNE;
    public static EntityType<net.voxelindustry.voidheart.common.content.shores.army.WreckEngine> WRECK_ENGINE;
    public static EntityType<net.voxelindustry.voidheart.common.content.shores.army.WreckDebris> WRECK_DEBRIS;
    public static EntityType<net.voxelindustry.voidheart.common.content.underway.security.KickedBlock> KICKED_BLOCK;
    public static EntityType<net.voxelindustry.voidheart.common.content.shores.natives.Gleaner> GLEANER;
    public static EntityType<net.voxelindustry.voidheart.common.content.shores.natives.Backwash> BACKWASH;
    public static EntityType<net.voxelindustry.voidheart.common.content.shores.natives.Wreckbound> WRECKBOUND;
    public static EntityType<net.voxelindustry.voidheart.common.content.shores.tomb.UnraisedHusk> UNRAISED_HUSK;
    public static EntityType<net.voxelindustry.voidheart.common.content.shores.pilgrim.Weeper> WEEPER;
    public static EntityType<net.voxelindustry.voidheart.common.content.shores.pilgrim.WeeperTear> WEEPER_TEAR;
    public static EntityType<net.voxelindustry.voidheart.common.content.shores.pilgrim.WeeperSweep> WEEPER_SWEEP;
    public static EntityType<net.voxelindustry.voidheart.common.content.shores.pilgrim.Ferryman> FERRYMAN;
    public static EntityType<net.voxelindustry.voidheart.common.content.shores.pilgrim.FerrymanCurrent> FERRYMAN_CURRENT;
    public static EntityType<net.voxelindustry.voidheart.common.content.shores.pilgrim.Lamplighter> LAMPLIGHTER;
    public static EntityType<net.voxelindustry.voidheart.common.content.shores.pilgrim.DarkHand> DARK_HAND;
    public static EntityType<net.voxelindustry.voidheart.common.content.shores.pilgrim.Tallyman> TALLYMAN;
    public static EntityType<net.voxelindustry.voidheart.common.content.shores.pilgrim.TallyMark> TALLY_MARK;
    public static EntityType<net.voxelindustry.voidheart.common.content.shores.pilgrim.Almoner> ALMONER;
    public static EntityType<net.voxelindustry.voidheart.common.content.shores.pilgrim.Thurifer> THURIFER;
    public static EntityType<net.voxelindustry.voidheart.common.content.shores.pilgrim.Precentor> PRECENTOR;
    public static EntityType<net.voxelindustry.voidheart.common.content.shores.pilgrim.HymnRing> HYMN_RING;
    public static EntityType<net.voxelindustry.voidheart.common.content.shores.pilgrim.CenserRing> CENSER_RING;
    public static EntityType<net.voxelindustry.voidheart.common.content.shores.pilgrim.BitingCoin> BITING_COIN;
    public static EntityType<net.voxelindustry.voidheart.common.content.shores.pilgrim.PurseCoin>  PURSE_COIN;

    public static void registerEntities()
    {
        SHOULDER_EYE = register("shoulder_eye", EntityType.Builder.of(ShoulderEyeEntity::new, MobCategory.MISC)
                .sized(ShoulderEyeEntity.SIZE, ShoulderEyeEntity.SIZE)
                .eyeHeight(ShoulderEyeEntity.SIZE / 2)
                .clientTrackingRange(8)
                .updateInterval(1)
                .fireImmune()
                .noSave()
                .noSummon()
                .noLootTable());
        FabricDefaultAttributeRegistry.register(SHOULDER_EYE, ShoulderEyeEntity.createAttributes());

        VOID_SKELETON = register("void_skeleton", EntityType.Builder.of(VoidSkeleton::new, MobCategory.MONSTER)
                .sized(0.6F, 1.99F)
                .eyeHeight(1.74F)
                .clientTrackingRange(8));
        FabricDefaultAttributeRegistry.register(VOID_SKELETON, VoidSkeleton.createAttributes());

        VOID_GHOUL = register("void_ghoul", EntityType.Builder.of(VoidGhoul::new, MobCategory.MONSTER)
                .sized(0.6F, 1.75F)
                .eyeHeight(1.45F)
                .clientTrackingRange(8));
        FabricDefaultAttributeRegistry.register(VOID_GHOUL, VoidGhoul.createAttributes());

        WRAITH = register("wraith", EntityType.Builder.of(Wraith::new, MobCategory.MONSTER)
                .sized(0.6F, 2)
                .eyeHeight(1.75F)
                .clientTrackingRange(10)
                .updateInterval(2)
                .fireImmune());
        FabricDefaultAttributeRegistry.register(WRAITH, Wraith.createAttributes());

        WRAITH_STAIN = register("wraith_stain", EntityType.Builder.<WraithStain>of(WraithStain::new, MobCategory.MISC)
                .sized(0.1F, 0.1F)
                .clientTrackingRange(10)
                .updateInterval(20)
                .fireImmune()
                .noSave()
                .noSummon()
                .noLootTable());
        UNDERSTUDY = register("understudy", EntityType.Builder.of(net.voxelindustry.voidheart.common.content.theatre.Understudy::new, MobCategory.MONSTER)
                .sized(net.voxelindustry.voidheart.common.content.theatre.Understudy.WIDTH, net.voxelindustry.voidheart.common.content.theatre.Understudy.HEIGHT)
                .eyeHeight(1.9F)
                .clientTrackingRange(10));
        FabricDefaultAttributeRegistry.register(UNDERSTUDY, net.voxelindustry.voidheart.common.content.theatre.Understudy.createAttributes());
        CANTOR = register("cantor", EntityType.Builder.of(net.voxelindustry.voidheart.common.content.cathedral.Cantor::new, MobCategory.MONSTER)
                .sized(net.voxelindustry.voidheart.common.content.cathedral.Cantor.WIDTH, net.voxelindustry.voidheart.common.content.cathedral.Cantor.HEIGHT)
                .eyeHeight(2.35F)
                .clientTrackingRange(10));
        FabricDefaultAttributeRegistry.register(CANTOR, net.voxelindustry.voidheart.common.content.cathedral.Cantor.createAttributes());
        UNDERTOW = register("undertow", EntityType.Builder.of(net.voxelindustry.voidheart.common.content.voidtemple.Undertow::new, MobCategory.MONSTER)
                .sized(net.voxelindustry.voidheart.common.content.voidtemple.Undertow.WIDTH, net.voxelindustry.voidheart.common.content.voidtemple.Undertow.HEIGHT)
                .eyeHeight(0.65F)
                .clientTrackingRange(10));
        FabricDefaultAttributeRegistry.register(UNDERTOW, net.voxelindustry.voidheart.common.content.voidtemple.Undertow.createAttributes());
        CAP_MOTHER = register("cap_mother", EntityType.Builder.of(net.voxelindustry.voidheart.common.content.mycosis.CapMother::new, MobCategory.MONSTER)
                .sized(net.voxelindustry.voidheart.common.content.mycosis.CapMother.WIDTH, net.voxelindustry.voidheart.common.content.mycosis.CapMother.HEIGHT)
                .eyeHeight(1.75F)
                .fireImmune()
                .clientTrackingRange(10));
        FabricDefaultAttributeRegistry.register(CAP_MOTHER, net.voxelindustry.voidheart.common.content.mycosis.CapMother.createAttributes());
        CAP_SPROUT = register("cap_sprout", EntityType.Builder.of(net.voxelindustry.voidheart.common.content.mycosis.CapSprout::new, MobCategory.MISC)
                .sized(net.voxelindustry.voidheart.common.content.mycosis.CapSprout.WIDTH, net.voxelindustry.voidheart.common.content.mycosis.CapSprout.HEIGHT)
                .eyeHeight(0.3F)
                .fireImmune()
                .clientTrackingRange(8)
                .noSave()
                .noLootTable());
        FabricDefaultAttributeRegistry.register(CAP_SPROUT, net.voxelindustry.voidheart.common.content.mycosis.CapSprout.createAttributes());
        CAP_SPORE = register("cap_spore", EntityType.Builder.<net.voxelindustry.voidheart.common.content.mycosis.CapSpore>of(net.voxelindustry.voidheart.common.content.mycosis.CapSpore::new, MobCategory.MISC)
                .sized(0.3F, 0.3F)
                .clientTrackingRange(8)
                .updateInterval(1)
                .fireImmune()
                .noSave()
                .noSummon()
                .noLootTable());
        // Its glow carries far through the trench's fog, so it is followed from further off than most
        COLONY_BELL = register("colony_bell", EntityType.Builder.of(net.voxelindustry.voidheart.common.content.depths.ColonyBell::new, MobCategory.MONSTER)
                .sized(net.voxelindustry.voidheart.common.content.depths.ColonyBell.WIDTH, net.voxelindustry.voidheart.common.content.depths.ColonyBell.HEIGHT)
                .eyeHeight(0.45F)
                .clientTrackingRange(10));
        FabricDefaultAttributeRegistry.register(COLONY_BELL, net.voxelindustry.voidheart.common.content.depths.ColonyBell.createAttributes());
        // A bell budded by a litany for its caster, two thirds the size of a wild one
        BUDDED_BELL = register("budded_bell", EntityType.Builder.of(net.voxelindustry.voidheart.common.content.depths.BuddedBell::new, MobCategory.MISC)
                .sized(net.voxelindustry.voidheart.common.content.depths.ColonyBell.WIDTH * 0.67F, net.voxelindustry.voidheart.common.content.depths.ColonyBell.HEIGHT * 0.67F)
                .eyeHeight(0.3F)
                .clientTrackingRange(10)
                .noSummon()
                .noLootTable());
        FabricDefaultAttributeRegistry.register(BUDDED_BELL, net.voxelindustry.voidheart.common.content.depths.ColonyBell.createAttributes());
        // Follows its creature every tick until it shuts
        DEVOURING_MAW = register("devouring_maw", EntityType.Builder.<net.voxelindustry.voidheart.common.content.rune.DevouringMaw>of(
                        net.voxelindustry.voidheart.common.content.rune.DevouringMaw::new, MobCategory.MISC)
                .sized(0.5F, 0.5F)
                .clientTrackingRange(8)
                .updateInterval(1)
                .noSave()
                .noSummon());
        // The Apostle's Court's doubles: a player's size, never saved
        COURT_DOUBLE = register("court_double", EntityType.Builder.<net.voxelindustry.voidheart.common.content.rune.CourtDouble>of(
                        net.voxelindustry.voidheart.common.content.rune.CourtDouble::new, MobCategory.MISC)
                .sized(0.6F, 1.8F)
                .eyeHeight(1.62F)
                .clientTrackingRange(10)
                .noSave()
                .noSummon());
        FabricDefaultAttributeRegistry.register(COURT_DOUBLE, net.voxelindustry.voidheart.common.content.rune.CourtDouble.createAttributes());
        SHED_SKIN = register("shed_skin", EntityType.Builder.<net.voxelindustry.voidheart.common.content.body.shedskin.ShedSkin>of(
                        net.voxelindustry.voidheart.common.content.body.shedskin.ShedSkin::new, MobCategory.MISC)
                .sized(0.6F, 1.8F)
                .eyeHeight(1.62F)
                .clientTrackingRange(10)
                .noSave()
                .noSummon()
                .noLootTable());
        FabricDefaultAttributeRegistry.register(SHED_SKIN, net.voxelindustry.voidheart.common.content.body.shedskin.ShedSkin.createAttributes());
        // Lies still under whoever took root
        ROOT_SPREAD = register("root_spread", EntityType.Builder.<net.voxelindustry.voidheart.common.content.rune.RootSpread>of(
                        net.voxelindustry.voidheart.common.content.rune.RootSpread::new, MobCategory.MISC)
                .sized(0.5F, 0.1F)
                .clientTrackingRange(8)
                .noSave()
                .noSummon());
        // Lies still over the floor it glazes, which reaches well past it
        RIME_GLAZE = register("rime_glaze", EntityType.Builder.<net.voxelindustry.voidheart.common.content.rune.RimeGlaze>of(
                        net.voxelindustry.voidheart.common.content.rune.RimeGlaze::new, MobCategory.MISC)
                .sized(0.5F, 0.1F)
                .clientTrackingRange(10)
                .noSave()
                .noSummon());
        // Hangs still where it binds, drawn down to its holder
        SWING_CHAIN = register("swing_chain", EntityType.Builder.<net.voxelindustry.voidheart.common.content.rune.SwingChain>of(
                        net.voxelindustry.voidheart.common.content.rune.SwingChain::new, MobCategory.MISC)
                .sized(0.25F, 0.25F)
                .clientTrackingRange(10)
                .noSave()
                .noSummon());
        // It circles high over the terraces and is watched from far across the cube
        LAMMERGEIER = register("lammergeier", EntityType.Builder.of(net.voxelindustry.voidheart.common.content.monastery.Lammergeier::new, MobCategory.MONSTER)
                .sized(net.voxelindustry.voidheart.common.content.monastery.Lammergeier.WIDTH, net.voxelindustry.voidheart.common.content.monastery.Lammergeier.HEIGHT)
                .eyeHeight(0.7F)
                .clientTrackingRange(10));
        FabricDefaultAttributeRegistry.register(LAMMERGEIER, net.voxelindustry.voidheart.common.content.monastery.Lammergeier.createAttributes());
        // Seen across a muster's drill yard, where it stands in ranks
        TAKEN = register("taken", EntityType.Builder.of(net.voxelindustry.voidheart.common.content.shores.army.Taken::new, MobCategory.MONSTER)
                .sized(0.6F, 2.1F)
                .eyeHeight(1.8F)
                .clientTrackingRange(10));
        FabricDefaultAttributeRegistry.register(TAKEN, net.voxelindustry.voidheart.common.content.shores.army.Taken.createAttributes());
        // Held in a muster's pens, never counted toward any spawning
        CAPTIVE = register("captive", EntityType.Builder.of(net.voxelindustry.voidheart.common.content.shores.army.Captive::new, MobCategory.MISC)
                .sized(0.6F, 1.8F)
                .eyeHeight(1.55F)
                .clientTrackingRange(8));
        FabricDefaultAttributeRegistry.register(CAPTIVE, net.voxelindustry.voidheart.common.content.shores.army.Captive.createAttributes());
        HERALD = register("herald", EntityType.Builder.of(net.voxelindustry.voidheart.common.content.shores.army.Herald::new, MobCategory.MONSTER)
                .sized(0.6F, 2.1F)
                .eyeHeight(1.8F)
                .clientTrackingRange(10));
        FabricDefaultAttributeRegistry.register(HERALD, net.voxelindustry.voidheart.common.content.shores.army.Herald.createAttributes());
        STANDARD = register("standard", EntityType.Builder.of(net.voxelindustry.voidheart.common.content.shores.army.Standard::new, MobCategory.MONSTER)
                .sized(0.6F, 2.1F)
                .eyeHeight(1.8F)
                .clientTrackingRange(10));
        FabricDefaultAttributeRegistry.register(STANDARD, net.voxelindustry.voidheart.common.content.shores.army.Standard.createAttributes());
        // Planted by a Standard in a fight, never counted toward any spawning
        RUNE_BANNER = register("rune_banner", EntityType.Builder.of(net.voxelindustry.voidheart.common.content.shores.army.RuneBanner::new, MobCategory.MISC)
                .sized(0.5F, 2.6F)
                .eyeHeight(2.2F)
                .clientTrackingRange(10)
                .noLootTable());
        FabricDefaultAttributeRegistry.register(RUNE_BANNER, net.voxelindustry.voidheart.common.content.shores.army.RuneBanner.createAttributes());
        COVENANT_BANNER = register("covenant_banner", EntityType.Builder.of(net.voxelindustry.voidheart.common.content.shores.banner.CovenantBanner::new, MobCategory.MISC)
                .sized(0.5F, 2.6F)
                .eyeHeight(2.2F)
                .clientTrackingRange(10)
                .noLootTable());
        FabricDefaultAttributeRegistry.register(COVENANT_BANNER, net.voxelindustry.voidheart.common.content.shores.banner.CovenantBanner.createAttributes());
        GLEBE_POT = register("glebe_pot", EntityType.Builder.of(net.voxelindustry.voidheart.common.content.glebe.GlebePot::new, MobCategory.MISC)
                .sized(0.75F, 1.25F)
                .clientTrackingRange(8)
                .noLootTable());
        FabricDefaultAttributeRegistry.register(GLEBE_POT, net.voxelindustry.voidheart.common.content.glebe.GlebePot.createAttributes());
        THROWN_GLEBE_FRUIT = register("thrown_glebe_fruit", EntityType.Builder.<net.voxelindustry.voidheart.common.content.glebe.ThrownGlebeFruit>of(
                        net.voxelindustry.voidheart.common.content.glebe.ThrownGlebeFruit::new, MobCategory.MISC)
                .sized(0.25F, 0.25F)
                .clientTrackingRange(4)
                .updateInterval(10)
                .noSave()
                .noLootTable());
        GAPING_BAIT = register("gaping_bait", EntityType.Builder.of(net.voxelindustry.voidheart.common.content.glebe.GapingBait::new, MobCategory.MISC)
                .sized(0.6F, 0.5F)
                .eyeHeight(0.3F)
                .clientTrackingRange(8)
                .noSave()
                .noLootTable());
        FabricDefaultAttributeRegistry.register(GAPING_BAIT, net.voxelindustry.voidheart.common.content.glebe.GapingBait.createAttributes());
        GRAPNEL = register("grapnel", EntityType.Builder.<net.voxelindustry.voidheart.common.content.shores.dredge.Grapnel>of(
                        net.voxelindustry.voidheart.common.content.shores.dredge.Grapnel::new, MobCategory.MISC)
                .sized(0.25F, 0.25F)
                .clientTrackingRange(4)
                .updateInterval(5)
                .noSave()
                .noSummon());
        NOVICE = register("novice", EntityType.Builder.of(net.voxelindustry.voidheart.common.content.shores.army.Novice::new, MobCategory.MONSTER)
                .sized(0.5F, 1.6F)
                .eyeHeight(1.3F)
                .clientTrackingRange(10));
        FabricDefaultAttributeRegistry.register(NOVICE, net.voxelindustry.voidheart.common.content.shores.army.Novice.createAttributes());
        NOVICE_RUNE = register("novice_rune", EntityType.Builder.<net.voxelindustry.voidheart.common.content.shores.army.NoviceRune>of(
                        net.voxelindustry.voidheart.common.content.shores.army.NoviceRune::new, MobCategory.MISC)
                .sized(0.5F, 0.1F)
                .clientTrackingRange(8)
                .updateInterval(20)
                .fireImmune()
                .noSave()
                .noSummon()
                .noLootTable());
        WRECK_ENGINE = register("wreck_engine", EntityType.Builder.of(net.voxelindustry.voidheart.common.content.shores.army.WreckEngine::new, MobCategory.MONSTER)
                .sized(2.4F, 2.9F)
                .eyeHeight(2.3F)
                .clientTrackingRange(12));
        FabricDefaultAttributeRegistry.register(WRECK_ENGINE, net.voxelindustry.voidheart.common.content.shores.army.WreckEngine.createAttributes());
        GLEANER = register("gleaner", EntityType.Builder.of(net.voxelindustry.voidheart.common.content.shores.natives.Gleaner::new, MobCategory.MONSTER)
                .sized(0.7F, 1.5F)
                .eyeHeight(1.15F)
                .clientTrackingRange(10));
        FabricDefaultAttributeRegistry.register(GLEANER, net.voxelindustry.voidheart.common.content.shores.natives.Gleaner.createAttributes());
        // Raised out of the tide near a player and gone when it sinks, never kept with the world
        BACKWASH = register("backwash", EntityType.Builder.of(net.voxelindustry.voidheart.common.content.shores.natives.Backwash::new, MobCategory.MONSTER)
                .sized(0.8F, 3.4F)
                .eyeHeight(3.0F)
                .clientTrackingRange(10)
                .noSave());
        FabricDefaultAttributeRegistry.register(BACKWASH, net.voxelindustry.voidheart.common.content.shores.natives.Backwash.createAttributes());
        WRECKBOUND = register("wreckbound", EntityType.Builder.of(net.voxelindustry.voidheart.common.content.shores.natives.Wreckbound::new, MobCategory.MONSTER)
                .sized(1.2F, 2.4F)
                .eyeHeight(1.9F)
                .clientTrackingRange(10));
        FabricDefaultAttributeRegistry.register(WRECKBOUND, net.voxelindustry.voidheart.common.content.shores.natives.Wreckbound.createAttributes());
        UNRAISED_HUSK = register("unraised_husk", EntityType.Builder.of(net.voxelindustry.voidheart.common.content.shores.tomb.UnraisedHusk::new, MobCategory.MONSTER)
                .sized(0.6F, 1.95F)
                .eyeHeight(1.62F)
                .clientTrackingRange(10));
        FabricDefaultAttributeRegistry.register(UNRAISED_HUSK, net.voxelindustry.voidheart.common.content.shores.tomb.UnraisedHusk.createAttributes());
        WEEPER = register("weeper", EntityType.Builder.of(net.voxelindustry.voidheart.common.content.shores.pilgrim.Weeper::new, MobCategory.MONSTER)
                .sized(1.2F, 3.5F)
                .eyeHeight(3.0F)
                .fireImmune()
                .clientTrackingRange(12));
        FabricDefaultAttributeRegistry.register(WEEPER, net.voxelindustry.voidheart.common.content.shores.pilgrim.Pilgrim.createAttributes(net.voxelindustry.voidheart.common.content.shores.pilgrim.Pilgrim.HEALTH));
        WEEPER_TEAR = register("weeper_tear", EntityType.Builder.<net.voxelindustry.voidheart.common.content.shores.pilgrim.WeeperTear>of(
                        net.voxelindustry.voidheart.common.content.shores.pilgrim.WeeperTear::new, MobCategory.MISC)
                .sized(0.5F, 0.1F)
                .clientTrackingRange(8)
                .updateInterval(20));
        WEEPER_SWEEP = register("weeper_sweep", EntityType.Builder.<net.voxelindustry.voidheart.common.content.shores.pilgrim.WeeperSweep>of(
                        net.voxelindustry.voidheart.common.content.shores.pilgrim.WeeperSweep::new, MobCategory.MISC)
                .sized(0.5F, 0.5F)
                .clientTrackingRange(12)
                .updateInterval(2));
        FERRYMAN = register("ferryman", EntityType.Builder.of(net.voxelindustry.voidheart.common.content.shores.pilgrim.Ferryman::new, MobCategory.MONSTER)
                .sized(1.2F, 3.5F)
                .eyeHeight(3.0F)
                .fireImmune()
                .clientTrackingRange(12));
        FabricDefaultAttributeRegistry.register(FERRYMAN, net.voxelindustry.voidheart.common.content.shores.pilgrim.Pilgrim.createAttributes(net.voxelindustry.voidheart.common.content.shores.pilgrim.Pilgrim.HEALTH));
        // Never moves once sent: its lane is synced in its data
        LAMPLIGHTER = register("lamplighter", EntityType.Builder.of(net.voxelindustry.voidheart.common.content.shores.pilgrim.Lamplighter::new,
                        MobCategory.MONSTER)
                .sized(1.2F, 3.5F)
                .eyeHeight(3.0F)
                .fireImmune()
                .clientTrackingRange(12));
        FabricDefaultAttributeRegistry.register(LAMPLIGHTER, net.voxelindustry.voidheart.common.content.shores.pilgrim.Pilgrim.createAttributes(net.voxelindustry.voidheart.common.content.shores.pilgrim.Pilgrim.HEALTH));
        DARK_HAND = register("dark_hand", EntityType.Builder.<net.voxelindustry.voidheart.common.content.shores.pilgrim.DarkHand>of(
                        net.voxelindustry.voidheart.common.content.shores.pilgrim.DarkHand::new, MobCategory.MISC)
                .sized(0.8F, 1.2F)
                .clientTrackingRange(8)
                .updateInterval(20)
                .noSave()
                .noSummon());
        TALLYMAN = register("tallyman", EntityType.Builder.of(net.voxelindustry.voidheart.common.content.shores.pilgrim.Tallyman::new,
                        MobCategory.MONSTER)
                .sized(1.2F, 3.5F)
                .eyeHeight(3.0F)
                .fireImmune()
                .clientTrackingRange(12));
        FabricDefaultAttributeRegistry.register(TALLYMAN, net.voxelindustry.voidheart.common.content.shores.pilgrim.Pilgrim.createAttributes(net.voxelindustry.voidheart.common.content.shores.pilgrim.Pilgrim.HEALTH));
        // Follows its player every tick while it counts
        TALLY_MARK = register("tally_mark", EntityType.Builder.<net.voxelindustry.voidheart.common.content.shores.pilgrim.TallyMark>of(
                        net.voxelindustry.voidheart.common.content.shores.pilgrim.TallyMark::new, MobCategory.MISC)
                .sized(0.5F, 0.5F)
                .clientTrackingRange(8)
                .updateInterval(1)
                .noSave()
                .noSummon());
        ALMONER = register("almoner", EntityType.Builder.of(net.voxelindustry.voidheart.common.content.shores.pilgrim.Almoner::new,
                        MobCategory.MONSTER)
                .sized(1.2F, 3.5F)
                .eyeHeight(3.0F)
                .fireImmune()
                .clientTrackingRange(12));
        FabricDefaultAttributeRegistry.register(ALMONER, net.voxelindustry.voidheart.common.content.shores.pilgrim.Pilgrim.createAttributes(net.voxelindustry.voidheart.common.content.shores.pilgrim.Pilgrim.HEALTH));
        THURIFER = register("thurifer", EntityType.Builder.of(net.voxelindustry.voidheart.common.content.shores.pilgrim.Thurifer::new,
                        MobCategory.MONSTER)
                .sized(1.2F, 3.5F)
                .eyeHeight(3.0F)
                .fireImmune()
                .clientTrackingRange(12));
        FabricDefaultAttributeRegistry.register(THURIFER, net.voxelindustry.voidheart.common.content.shores.pilgrim.Pilgrim.createAttributes(net.voxelindustry.voidheart.common.content.shores.pilgrim.Pilgrim.HEALTH));
        PRECENTOR = register("precentor", EntityType.Builder.of(net.voxelindustry.voidheart.common.content.shores.pilgrim.Precentor::new,
                        MobCategory.MONSTER)
                .sized(1.2F, 3.5F)
                .eyeHeight(3.0F)
                .fireImmune()
                .clientTrackingRange(12));
        FabricDefaultAttributeRegistry.register(PRECENTOR, net.voxelindustry.voidheart.common.content.shores.pilgrim.Pilgrim.createAttributes(net.voxelindustry.voidheart.common.content.shores.pilgrim.Precentor.HEALTH));
        HYMN_RING = register("hymn_ring", EntityType.Builder.<net.voxelindustry.voidheart.common.content.shores.pilgrim.HymnRing>of(
                        net.voxelindustry.voidheart.common.content.shores.pilgrim.HymnRing::new, MobCategory.MISC)
                .sized(0.5F, 0.5F)
                .clientTrackingRange(12)
                .updateInterval(20)
                .noSave()
                .noSummon());
        CENSER_RING = register("censer_ring", EntityType.Builder.<net.voxelindustry.voidheart.common.content.shores.pilgrim.CenserRing>of(
                        net.voxelindustry.voidheart.common.content.shores.pilgrim.CenserRing::new, MobCategory.MISC)
                .sized(0.5F, 0.5F)
                .clientTrackingRange(12)
                .updateInterval(20)
                .noSave()
                .noSummon());
        BITING_COIN = register("biting_coin", EntityType.Builder.<net.voxelindustry.voidheart.common.content.shores.pilgrim.BitingCoin>of(
                        net.voxelindustry.voidheart.common.content.shores.pilgrim.BitingCoin::new, MobCategory.MISC)
                .sized(0.75F, 0.15F)
                .clientTrackingRange(8)
                .updateInterval(20)
                .noSave()
                .noSummon());
        PURSE_COIN = register("purse_coin", EntityType.Builder.<net.voxelindustry.voidheart.common.content.shores.pilgrim.PurseCoin>of(
                        net.voxelindustry.voidheart.common.content.shores.pilgrim.PurseCoin::new, MobCategory.MISC)
                .sized(0.75F, 0.15F)
                .clientTrackingRange(8)
                .updateInterval(20)
                .noSave()
                .noSummon());
        FERRYMAN_CURRENT = register("ferryman_current", EntityType.Builder.<net.voxelindustry.voidheart.common.content.shores.pilgrim.FerrymanCurrent>of(
                        net.voxelindustry.voidheart.common.content.shores.pilgrim.FerrymanCurrent::new, MobCategory.MISC)
                .sized(0.5F, 0.5F)
                .clientTrackingRange(12)
                .updateInterval(20));
        WRECK_DEBRIS = register("wreck_debris", EntityType.Builder.<net.voxelindustry.voidheart.common.content.shores.army.WreckDebris>of(
                        net.voxelindustry.voidheart.common.content.shores.army.WreckDebris::new, MobCategory.MISC)
                .sized(0.9F, 0.9F)
                .clientTrackingRange(10)
                .updateInterval(2)
                .noSave()
                .noSummon()
                .noLootTable());

        // Sized as the mob it was raised from, once it knows which
        HARVEST_WRAITH = register("harvest_wraith", EntityType.Builder.of(HarvestWraith::new, MobCategory.MISC)
                .sized(0.6F, 1.8F)
                .clientTrackingRange(10)
                .updateInterval(1)
                .fireImmune()
                .noSave()
                .noSummon()
                .noLootTable());
        FabricDefaultAttributeRegistry.register(HARVEST_WRAITH, HarvestWraith.createAttributes());

        // As a thrown trident, but tracked from further and kept in step every tick, since the hole it opens is seen from afar and moves what is near
        THROWN_BLIGHT_SPEAR = register("thrown_blight_spear", EntityType.Builder.<ThrownBlightSpear>of(ThrownBlightSpear::new, MobCategory.MISC)
                .sized(0.5F, 0.5F)
                .eyeHeight(0.13F)
                .clientTrackingRange(8)
                .updateInterval(1)
                .fireImmune()
                .noLootTable());

        // As an arrow
        ECLIPSE_BOLT = register("eclipse_bolt", EntityType.Builder.<EclipseBolt>of(EclipseBolt::new, MobCategory.MISC)
                .noLootTable()
                .sized(0.5F, 0.5F)
                .eyeHeight(0.13F)
                .clientTrackingRange(4)
                .updateInterval(20));

        WRAITH_SCARAB = register("wraith_scarab", EntityType.Builder.of(WraithScarab::new, MobCategory.MONSTER)
                .sized(ScarabHops.WIDTH, ScarabHops.HEIGHT)
                .eyeHeight(0.3F)
                .clientTrackingRange(8)
                .updateInterval(2)
                .fireImmune());
        FabricDefaultAttributeRegistry.register(WRAITH_SCARAB, WraithScarab.createAttributes());

        WRAITH_BEAST = register("wraith_beast", EntityType.Builder.of(WraithBeast::new, MobCategory.MONSTER)
                .sized(WraithBeast.WIDTH, WraithBeast.HEIGHT)
                .eyeHeight(WraithBeast.EYE_HEIGHT)
                .clientTrackingRange(10)
                .updateInterval(2)
                .fireImmune());
        FabricDefaultAttributeRegistry.register(WRAITH_BEAST, WraithBeast.createAttributes());

        CORRUPTED_CRAB_SMALL = registerCrab("corrupted_crab_small", CorruptedCrab.Size.SMALL);
        CORRUPTED_CRAB_MEDIUM = registerCrab("corrupted_crab_medium", CorruptedCrab.Size.MEDIUM);
        CORRUPTED_CRAB_LARGE = registerCrab("corrupted_crab_large", CorruptedCrab.Size.LARGE);

        CORRUPTED_BARNACLE = register("corrupted_barnacle", EntityType.Builder.of(CorruptedBarnacle::new, MobCategory.MONSTER)
                .sized(0.5F, 0.35F)
                .eyeHeight(0.25F)
                .clientTrackingRange(8)
                .updateInterval(2));
        FabricDefaultAttributeRegistry.register(CORRUPTED_BARNACLE, CorruptedBarnacle.createAttributes());

        FALLEN_NOVICE = register("fallen_novice", EntityType.Builder.of(FallenNovice::new, MobCategory.MONSTER)
                .sized(0.5F, 1.4F)
                .eyeHeight(1.22F)
                .clientTrackingRange(8));
        FabricDefaultAttributeRegistry.register(FALLEN_NOVICE, FallenNovice.createAttributes());

        FALLEN_ADEPT = register("fallen_adept", EntityType.Builder.of(FallenAdept::new, MobCategory.MONSTER)
                .sized(0.6F, 1.45F)
                .eyeHeight(1.26F)
                .clientTrackingRange(8));
        FabricDefaultAttributeRegistry.register(FALLEN_ADEPT, FallenAdept.createAttributes());

        FALLEN_ELDER = register("fallen_elder", EntityType.Builder.of(FallenElder::new, MobCategory.MONSTER)
                .sized(0.9F, 2.6F)
                .eyeHeight(2.25F)
                .clientTrackingRange(10));
        FabricDefaultAttributeRegistry.register(FALLEN_ELDER, FallenElder.createAttributes());

        // A keep's army: man-height in plate, the knight a head taller than a door
        FALLEN_GUARD = register("fallen_guard", EntityType.Builder.of(net.voxelindustry.voidheart.common.invasion.keep.army.FallenGuard::new, MobCategory.MONSTER)
                .sized(0.7F, 1.95F)
                .eyeHeight(1.7F)
                .clientTrackingRange(10));
        FabricDefaultAttributeRegistry.register(FALLEN_GUARD, net.voxelindustry.voidheart.common.invasion.keep.army.FallenGuard.createAttributes());
        FALLEN_HALLEBARDIER = register("fallen_hallebardier", EntityType.Builder.of(net.voxelindustry.voidheart.common.invasion.keep.army.FallenHallebardier::new, MobCategory.MONSTER)
                .sized(0.6F, 1.95F)
                .eyeHeight(1.7F)
                .clientTrackingRange(10));
        FabricDefaultAttributeRegistry.register(FALLEN_HALLEBARDIER, net.voxelindustry.voidheart.common.invasion.keep.army.FallenHallebardier.createAttributes());
        FALLEN_KNIGHT = register("fallen_knight", EntityType.Builder.of(net.voxelindustry.voidheart.common.invasion.keep.army.FallenKnight::new, MobCategory.MONSTER)
                .sized(0.85F, 2.4F)
                .eyeHeight(2.1F)
                .clientTrackingRange(10));
        FabricDefaultAttributeRegistry.register(FALLEN_KNIGHT, net.voxelindustry.voidheart.common.invasion.keep.army.FallenKnight.createAttributes());
        // The keep's preacher, its hood high over a knight's helm, under the halls' four
        APOSTLE = register("apostle", EntityType.Builder.of(net.voxelindustry.voidheart.common.invasion.keep.apostle.Apostle::new, MobCategory.MONSTER)
                .sized(0.9F, 2.8F)
                .eyeHeight(2.45F)
                .clientTrackingRange(10));
        FabricDefaultAttributeRegistry.register(APOSTLE, net.voxelindustry.voidheart.common.invasion.keep.apostle.Apostle.createAttributes());
        // The keep's built beast: its body a horse's length, its wings, drawn only, spanning seven blocks. Never saved, by its own shouldBeSaved: a type
        // marked noSave can't be ridden, which its Knight and its catch both must
        WYVERN = register("wyvern", EntityType.Builder.of(net.voxelindustry.voidheart.common.invasion.keep.wyvern.Wyvern::new, MobCategory.MONSTER)
                .sized(net.voxelindustry.voidheart.common.invasion.keep.wyvern.Wyvern.WIDTH, net.voxelindustry.voidheart.common.invasion.keep.wyvern.Wyvern.HEIGHT)
                .eyeHeight(1.1F)
                .fireImmune()
                .clientTrackingRange(16));
        FabricDefaultAttributeRegistry.register(WYVERN, net.voxelindustry.voidheart.common.invasion.keep.wyvern.Wyvern.createAttributes());

        // The overgrowth's headless saint, its body to the cut end of its neck: its halo over that is struck apart
        NUNCIO = register("nuncio", EntityType.Builder.of(net.voxelindustry.voidheart.common.invasion.overgrowth.Nuncio::new, MobCategory.MONSTER)
                .sized(1.3F, 2.95F)
                .eyeHeight(2.2F)
                .fireImmune()
                .updateInterval(2)
                .noSave()
                .clientTrackingRange(10));
        FabricDefaultAttributeRegistry.register(NUNCIO, net.voxelindustry.voidheart.common.invasion.overgrowth.Nuncio.createAttributes());

        KEEP_BALLISTA = register("keep_ballista", EntityType.Builder.of(net.voxelindustry.voidheart.common.invasion.keep.army.KeepBallista::new, MobCategory.MONSTER)
                .sized(1.3F, 1.4F)
                .eyeHeight(1.3F)
                .fireImmune()
                .clientTrackingRange(10));
        FabricDefaultAttributeRegistry.register(KEEP_BALLISTA, net.voxelindustry.voidheart.common.invasion.keep.army.KeepBallista.createAttributes());
        KEEP_TURRET = register("keep_turret", EntityType.Builder.of(net.voxelindustry.voidheart.common.invasion.keep.army.KeepTurret::new, MobCategory.MONSTER)
                .sized(1.2F, 1.7F)
                .eyeHeight(1.2F)
                .fireImmune()
                .clientTrackingRange(10));
        FabricDefaultAttributeRegistry.register(KEEP_TURRET, net.voxelindustry.voidheart.common.invasion.keep.army.KeepTurret.createAttributes());
        BALLISTA_BOLT = register("ballista_bolt", EntityType.Builder.<net.voxelindustry.voidheart.common.invasion.keep.army.BallistaBolt>of(
                        net.voxelindustry.voidheart.common.invasion.keep.army.BallistaBolt::new, MobCategory.MISC)
                .sized(0.3F, 0.3F)
                .clientTrackingRange(8)
                .updateInterval(1));

        KEEP_SAPPER = register("keep_sapper", EntityType.Builder.of(net.voxelindustry.voidheart.common.invasion.keep.army.KeepSapper::new, MobCategory.MONSTER)
                .sized(0.5F, 1.4F)
                .eyeHeight(1.22F)
                .clientTrackingRange(10));
        FabricDefaultAttributeRegistry.register(KEEP_SAPPER, net.voxelindustry.voidheart.common.invasion.keep.army.KeepSapper.createAttributes());
        KEEP_SIEGE_RAM = register("keep_siege_ram", EntityType.Builder.of(net.voxelindustry.voidheart.common.invasion.keep.army.KeepSiegeRam::new, MobCategory.MONSTER)
                .sized(1.8F, 1.7F)
                .eyeHeight(1.2F)
                .clientTrackingRange(10));
        FabricDefaultAttributeRegistry.register(KEEP_SIEGE_RAM, net.voxelindustry.voidheart.common.invasion.keep.army.KeepSiegeRam.createAttributes());
        SAPPER_CHARGE = register("sapper_charge", EntityType.Builder.<net.voxelindustry.voidheart.common.invasion.keep.army.SapperCharge>of(net.voxelindustry.voidheart.common.invasion.keep.army.SapperCharge::new, MobCategory.MISC)
                .sized(0.5F, 0.5F)
                .clientTrackingRange(8)
                .noSave()
                .noLootTable());

        KLEIN_STAR = register("klein_star", EntityType.Builder.<KleinStar>of(KleinStar::new, MobCategory.MISC)
                .sized(0.5F, 0.5F)
                .clientTrackingRange(8)
                .updateInterval(1)
                .fireImmune()
                .noSave()
                .noSummon()
                .noLootTable());

        STELLAR_FANG = register("stellar_fang", EntityType.Builder.<StellarFang>of(StellarFang::new, MobCategory.MISC)
                .sized(StellarFang.SIZE, StellarFang.SIZE)
                .clientTrackingRange(8)
                .updateInterval(1)
                .fireImmune()
                .noSave()
                .noSummon()
                .noLootTable());

        SUN_MOUTH = register("sun_mouth", EntityType.Builder.<SunMouth>of(SunMouth::new, MobCategory.MISC)
                .sized(SunMouth.SIZE, SunMouth.SIZE)
                .clientTrackingRange(8)
                .updateInterval(1)
                .fireImmune()
                .noSave()
                .noSummon()
                .noLootTable());

        VOID_ORB = register("void_orb", EntityType.Builder.<VoidOrb>of(VoidOrb::new, MobCategory.MISC)
                .sized(0.5F, 0.5F)
                .clientTrackingRange(8)
                .updateInterval(1)
                .fireImmune()
                .noSave()
                .noSummon()
                .noLootTable());

        TREANT = register("treant", EntityType.Builder.of(Treant::new, MobCategory.MONSTER)
                .sized(1.2F, 3)
                .eyeHeight(2.6F)
                .clientTrackingRange(10));
        FabricDefaultAttributeRegistry.register(TREANT, Treant.createAttributes());

        UNDERWAY_KEY = register("underway_key", EntityType.Builder.of(UnderwayKeyEntity::new, MobCategory.MISC)
                .sized(UnderwayKeyEntity.WIDTH, UnderwayKeyEntity.HEIGHT)
                .clientTrackingRange(10)
                .updateInterval(2)
                .fireImmune()
                .noLootTable());
        FabricDefaultAttributeRegistry.register(UNDERWAY_KEY, UnderwayKeyEntity.createAttributes());
        registerUnderwaySecurity();

        registerEyes();
        registerDaedalusMobs();
        registerSanctum();
        registerVisitations();
        registerMarionettes();
    }

    private static void registerVisitations()
    {
        GLUTTON = register("glutton", EntityType.Builder.of(Glutton::new, MobCategory.MONSTER)
                .sized(Glutton.WIDTH, Glutton.HEIGHT)
                .eyeHeight(1.9F)
                .clientTrackingRange(10));
        FabricDefaultAttributeRegistry.register(GLUTTON, Glutton.createAttributes());
        GYRE = register("gyre", EntityType.Builder.of(Gyre::new, MobCategory.MONSTER)
                .sized(Gyre.WIDTH, Gyre.HEIGHT)
                .eyeHeight(Gyre.HEIGHT / 2)
                .clientTrackingRange(10));
        FabricDefaultAttributeRegistry.register(GYRE, Gyre.createAttributes());
        VOTARY = register("votary", EntityType.Builder.of(Votary::new, MobCategory.MONSTER)
                .sized(Votary.WIDTH, Votary.HEIGHT)
                .eyeHeight(2.0F)
                .clientTrackingRange(10));
        FabricDefaultAttributeRegistry.register(VOTARY, Votary.createAttributes());
        USHER = register("usher", EntityType.Builder.of(Usher::new, MobCategory.MONSTER)
                .sized(Usher.WIDTH, Usher.HEIGHT)
                .eyeHeight(2.55F)
                .clientTrackingRange(10));
        FabricDefaultAttributeRegistry.register(USHER, Usher.createAttributes());
    }

    private static void registerSanctum()
    {
        LESSER_SHOGGOTH = register("lesser_shoggoth", EntityType.Builder.of(LesserShoggoth::new, MobCategory.MONSTER)
                .sized(1.4F, 1.2F)
                .eyeHeight(0.9F)
                .clientTrackingRange(10));
        FabricDefaultAttributeRegistry.register(LESSER_SHOGGOTH, LesserShoggoth.createAttributes());

        VILE_FLESH_MASS = register("vile_flesh_mass", EntityType.Builder.of(VileFleshMass::new, MobCategory.MONSTER)
                .sized(4.6F, 3.4F)
                .eyeHeight(2.6F)
                .clientTrackingRange(10)
                .updateInterval(1)
                .fireImmune());
        FabricDefaultAttributeRegistry.register(VILE_FLESH_MASS, VileFleshMass.createAttributes());

        DULLAHAN = register("dullahan", EntityType.Builder.of(Dullahan::new, MobCategory.MONSTER)
                .sized(Dullahan.WIDTH, Dullahan.HEIGHT)
                .eyeHeight(Dullahan.EYE_HEIGHT)
                .clientTrackingRange(10)
                .updateInterval(1)
                .fireImmune());
        FabricDefaultAttributeRegistry.register(DULLAHAN, Dullahan.createAttributes());

        MALEFICENT_WISP = register("maleficent_wisp", EntityType.Builder.of(MaleficentWisp::new, MobCategory.MONSTER)
                .sized(MaleficentWisp.SIZE, MaleficentWisp.SIZE)
                .eyeHeight(MaleficentWisp.SIZE / 2)
                .clientTrackingRange(10)
                .updateInterval(1)
                .fireImmune());
        FabricDefaultAttributeRegistry.register(MALEFICENT_WISP, MaleficentWisp.createAttributes());

        FLESH_TENTACLE = register("flesh_tentacle", EntityType.Builder.<FleshTentacle>of(FleshTentacle::new, MobCategory.MISC)
                .sized(0.9F, 0.9F)
                .clientTrackingRange(10)
                .updateInterval(1)
                .fireImmune()
                .noSave()
                .noSummon()
                .noLootTable());

        BILE_GLOB = register("bile_glob", EntityType.Builder.<BileGlob>of(BileGlob::new, MobCategory.MISC)
                .sized(0.4F, 0.4F)
                .clientTrackingRange(8)
                .updateInterval(1)
                .fireImmune()
                .noSave()
                .noSummon()
                .noLootTable());

        BILE_POOL = register("bile_pool", EntityType.Builder.<BilePool>of(BilePool::new, MobCategory.MISC)
                .sized(0.5F, 0.1F)
                .clientTrackingRange(8)
                .updateInterval(20)
                .fireImmune()
                .noSave()
                .noSummon()
                .noLootTable());

        VEIL_GATE = register("veil_gate", EntityType.Builder.<VeilGate>of(VeilGate::new, MobCategory.MISC)
                .sized(0.1F, 0.1F)
                .clientTrackingRange(8)
                .updateInterval(20)
                .fireImmune()
                .noSummon()
                .noLootTable());
    }

    private static void registerUnderwaySecurity()
    {
        SENTINEL_EYE = register("sentinel_eye", EntityType.Builder.of(SentinelEye::new, MobCategory.MISC)
                .sized(SentinelEye.WIDTH, SentinelEye.HEIGHT)
                .eyeHeight(SentinelEye.HEIGHT / 2)
                .clientTrackingRange(8)
                .fireImmune()
                .noLootTable());
        FabricDefaultAttributeRegistry.register(SENTINEL_EYE, SentinelEye.createAttributes());

        TURRET_CUPOLA = register("turret_cupola", EntityType.Builder.of(TurretCupola::new, MobCategory.MISC)
                .sized(TurretCupola.WIDTH, TurretCupola.HEIGHT)
                .eyeHeight(TurretCupola.HEIGHT / 2)
                .clientTrackingRange(8)
                .fireImmune()
                .noLootTable());
        FabricDefaultAttributeRegistry.register(TURRET_CUPOLA, TurretCupola.createAttributes());

        EMBRASURE_GUN = register("embrasure_gun", EntityType.Builder.of(EmbrasureGun::new, MobCategory.MISC)
                .sized(EmbrasureGun.WIDTH, EmbrasureGun.HEIGHT)
                .eyeHeight(EmbrasureGun.HEIGHT / 2)
                .clientTrackingRange(8)
                .fireImmune()
                .noLootTable());
        FabricDefaultAttributeRegistry.register(EMBRASURE_GUN, EmbrasureGun.createAttributes());

        AUTOMATON = register("automaton", EntityType.Builder.of(Automaton::new, MobCategory.MONSTER)
                .sized(Automaton.WIDTH, Automaton.HEIGHT)
                .eyeHeight(1.7F)
                .clientTrackingRange(10)
                .fireImmune()
                .noLootTable());
        FabricDefaultAttributeRegistry.register(AUTOMATON, Automaton.createAttributes());

        TRIPWIRE = register("tripwire", EntityType.Builder.of(Tripwire::new, MobCategory.MISC)
                .sized(Tripwire.SIZE, Tripwire.SIZE)
                .eyeHeight(Tripwire.SIZE / 2)
                .clientTrackingRange(6)
                .fireImmune()
                .noLootTable());
        FabricDefaultAttributeRegistry.register(TRIPWIRE, Tripwire.createAttributes());

        TURRET_WELL = register("turret_well", EntityType.Builder.of(TurretWell::new, MobCategory.MISC)
                .sized(TurretWell.WIDTH, TurretWell.HEIGHT)
                .eyeHeight(TurretWell.HEIGHT * 0.8F)
                .clientTrackingRange(8)
                .fireImmune()
                .noLootTable());
        FabricDefaultAttributeRegistry.register(TURRET_WELL, TurretWell.createAttributes());

        SEARCHLIGHT = register("searchlight", EntityType.Builder.of(Searchlight::new, MobCategory.MISC)
                .sized(Searchlight.WIDTH, Searchlight.HEIGHT)
                .eyeHeight(0.625F)
                .clientTrackingRange(8)
                .fireImmune()
                .noLootTable());
        FabricDefaultAttributeRegistry.register(SEARCHLIGHT, Searchlight.createAttributes());

        MANTLET = register("mantlet", EntityType.Builder.of(Mantlet::new, MobCategory.MONSTER)
                .sized(Mantlet.WIDTH, Mantlet.HEIGHT)
                .eyeHeight(1.75F)
                .clientTrackingRange(10)
                .fireImmune()
                .noLootTable());
        FabricDefaultAttributeRegistry.register(MANTLET, Mantlet.createAttributes());

        RAM_CART = register("ram_cart", EntityType.Builder.of(RamCart::new, MobCategory.MONSTER)
                .sized(RamCart.WIDTH, RamCart.HEIGHT)
                .eyeHeight(0.9F)
                .clientTrackingRange(10)
                .fireImmune()
                .noLootTable());
        FabricDefaultAttributeRegistry.register(RAM_CART, RamCart.createAttributes());

        SAPPER = register("sapper", EntityType.Builder.of(Sapper::new, MobCategory.MONSTER)
                .sized(Sapper.WIDTH, Sapper.HEIGHT)
                .eyeHeight(0.3F)
                .clientTrackingRange(8)
                .fireImmune()
                .noLootTable());
        FabricDefaultAttributeRegistry.register(SAPPER, Sapper.createAttributes());

        KICKED_BLOCK = register("kicked_block", EntityType.Builder.<net.voxelindustry.voidheart.common.content.underway.security.KickedBlock>of(
                        net.voxelindustry.voidheart.common.content.underway.security.KickedBlock::new, MobCategory.MISC)
                .sized(0.9F, 0.9F)
                .clientTrackingRange(8)
                .updateInterval(2)
                .noSummon()
                .noLootTable());

        FITTER = register("fitter", EntityType.Builder.of(Fitter::new, MobCategory.MONSTER)
                .sized(Fitter.WIDTH, Fitter.HEIGHT)
                .eyeHeight(0.5F)
                .clientTrackingRange(8)
                .fireImmune()
                .noLootTable());
        FabricDefaultAttributeRegistry.register(FITTER, Fitter.createAttributes());

        // A head unit drops its trophy, so it keeps a loot table
        STOKER = register("stoker", EntityType.Builder.of(Stoker::new, MobCategory.MONSTER)
                .sized(Stoker.WIDTH, Stoker.HEIGHT)
                .eyeHeight(Stoker.EYE_HEIGHT)
                .clientTrackingRange(10)
                .fireImmune());
        FabricDefaultAttributeRegistry.register(STOKER, Stoker.createAttributes());
        MARSHAL = register("marshal", EntityType.Builder.of(Marshal::new, MobCategory.MONSTER)
                .sized(Marshal.WIDTH, Marshal.HEIGHT)
                .eyeHeight(Marshal.EYE_HEIGHT)
                .clientTrackingRange(10)
                .fireImmune());
        FabricDefaultAttributeRegistry.register(MARSHAL, Marshal.createAttributes());
        GUNLAYER = register("gunlayer", EntityType.Builder.of(Gunlayer::new, MobCategory.MONSTER)
                .sized(Gunlayer.WIDTH, Gunlayer.HEIGHT)
                .eyeHeight(Gunlayer.EYE_HEIGHT)
                .clientTrackingRange(10)
                .fireImmune());
        FabricDefaultAttributeRegistry.register(GUNLAYER, Gunlayer.createAttributes());
    }

    private static void registerDaedalusMobs()
    {
        STALKING_WRAITH = register("stalking_wraith", EntityType.Builder.of(StalkingWraith::new, MobCategory.MONSTER)
                .sized(0.9F, 2.5F)
                .eyeHeight(2.2F)
                .clientTrackingRange(10)
                .updateInterval(1)
                .fireImmune());
        FabricDefaultAttributeRegistry.register(STALKING_WRAITH, StalkingWraith.createAttributes());

        FALLEN_BISHOP = register("fallen_bishop", EntityType.Builder.of(FallenBishop::new, MobCategory.MONSTER)
                .sized(0.8F, 2.6F)
                .eyeHeight(2.05F)
                .clientTrackingRange(10));
        FabricDefaultAttributeRegistry.register(FALLEN_BISHOP, FallenBishop.createAttributes());

        MALIGNANT_BOULDER = register("malignant_boulder", EntityType.Builder.of(MalignantBoulder::new, MobCategory.MONSTER)
                .sized(1.9F, 2.9F)
                .eyeHeight(2.5F)
                .clientTrackingRange(10)
                .fireImmune());
        FabricDefaultAttributeRegistry.register(MALIGNANT_BOULDER, MalignantBoulder.createAttributes());

        LEGIONARY = register("legionary", EntityType.Builder.of(Legionary::new, MobCategory.MONSTER)
                .sized(0.7F, 2.2F)
                .eyeHeight(1.95F)
                .clientTrackingRange(10));
        FabricDefaultAttributeRegistry.register(LEGIONARY, Legionary.createAttributes());

        CENTURION = register("centurion", EntityType.Builder.of(Centurion::new, MobCategory.MONSTER)
                .sized(0.9F, 2.7F)
                .eyeHeight(2.4F)
                .clientTrackingRange(10));
        FabricDefaultAttributeRegistry.register(CENTURION, Centurion.createAttributes());

        KERNACIAN_DRAGOON = register("kernacian_dragoon", EntityType.Builder.of(KernacianDragoon::new, MobCategory.MONSTER)
                .sized(1, 2.6F)
                .eyeHeight(2.2F)
                .clientTrackingRange(10)
                .updateInterval(1));
        FabricDefaultAttributeRegistry.register(KERNACIAN_DRAGOON, KernacianDragoon.createAttributes());

        INGROWN = register("ingrown", EntityType.Builder.of(Ingrown::new, MobCategory.MONSTER)
                .sized(1.6F, 2.4F)
                .eyeHeight(2.05F)
                .clientTrackingRange(10));
        FabricDefaultAttributeRegistry.register(INGROWN, Ingrown.createAttributes());
        CONDUCTOR = register("conductor", EntityType.Builder.of(Conductor::new, MobCategory.MONSTER)
                .sized(0.8F, 2.7F)
                .eyeHeight(2.35F)
                .clientTrackingRange(10));
        FabricDefaultAttributeRegistry.register(CONDUCTOR, Conductor.createAttributes());
        CRIER = register("crier", EntityType.Builder.of(Crier::new, MobCategory.MONSTER)
                .sized(1.0F, 2.1F)
                .eyeHeight(1.6F)
                .clientTrackingRange(10));
        FabricDefaultAttributeRegistry.register(CRIER, Crier.createAttributes());
        DIVER = register("diver", EntityType.Builder.of(Diver::new, MobCategory.MONSTER)
                .sized(1.1F, 2.2F)
                .eyeHeight(1.75F)
                .clientTrackingRange(10));
        FabricDefaultAttributeRegistry.register(DIVER, Diver.createAttributes());
        REGISTRAR = register("registrar", EntityType.Builder.of(net.voxelindustry.voidheart.common.content.mob.Registrar::new, MobCategory.MONSTER)
                .sized(1.0F, 2.6F)
                .eyeHeight(2.1F)
                .clientTrackingRange(10));
        FabricDefaultAttributeRegistry.register(REGISTRAR, net.voxelindustry.voidheart.common.content.mob.Registrar.createAttributes());
        // Its chain runs far up its atrium's well, so the client hears of it from farther, and its swing is sent every tick
        PENDULUM = register("pendulum", EntityType.Builder.of(net.voxelindustry.voidheart.common.content.mob.Pendulum::new, MobCategory.MONSTER)
                .sized((float) net.voxelindustry.voidheart.common.world.daedalus.PendulumSwing.WIDTH, (float) net.voxelindustry.voidheart.common.world.daedalus.PendulumSwing.HEIGHT)
                .eyeHeight(1.4F)
                .clientTrackingRange(16)
                .updateInterval(1));
        FabricDefaultAttributeRegistry.register(PENDULUM, net.voxelindustry.voidheart.common.content.mob.Pendulum.createAttributes());
        // It runs the length of a tunnel and is moved by hand each tick, so the client hears of it from far and every tick
        ARMORED_CONVOY = register("armored_convoy", EntityType.Builder.of(net.voxelindustry.voidheart.common.content.underway.convoy.ArmoredConvoy::new, MobCategory.MONSTER)
                .sized(net.voxelindustry.voidheart.common.content.underway.convoy.ConvoyBalance.WIDTH, net.voxelindustry.voidheart.common.content.underway.convoy.ConvoyBalance.HEIGHT)
                .eyeHeight(2.5F)
                .clientTrackingRange(16)
                .updateInterval(1)
                .fireImmune()
                .noSummon());
        FabricDefaultAttributeRegistry.register(ARMORED_CONVOY, net.voxelindustry.voidheart.common.content.underway.convoy.ArmoredConvoy.createAttributes());
        KERNACIAN_MESS = register("kernacian_mess", EntityType.Builder.of(net.voxelindustry.voidheart.common.content.atelier.mess.KernacianMess::new, MobCategory.MONSTER)
                .sized(1.4F, 4.5F)
                .eyeHeight(4F)
                .clientTrackingRange(10)
                .updateInterval(1));
        FabricDefaultAttributeRegistry.register(KERNACIAN_MESS, net.voxelindustry.voidheart.common.content.atelier.mess.KernacianMess.createAttributes());
        // Never moves once it is out: its line and its age are synced in its data
        HURLED_ANVIL = register("hurled_anvil", EntityType.Builder.<net.voxelindustry.voidheart.common.content.atelier.mess.HurledAnvil>of(
                        net.voxelindustry.voidheart.common.content.atelier.mess.HurledAnvil::new, MobCategory.MISC)
                .sized(0.9F, 0.9F)
                .clientTrackingRange(10)
                .updateInterval(2)
                .noSummon()
                .noLootTable());
        ATELIER_GUN = register("atelier_gun", EntityType.Builder.<net.voxelindustry.voidheart.common.content.atelier.mess.AtelierGun>of(
                        net.voxelindustry.voidheart.common.content.atelier.mess.AtelierGun::new, MobCategory.MISC)
                .sized(0.5F, 0.5F)
                .clientTrackingRange(10)
                .updateInterval(20)
                .noSave()
                .noSummon());
    }

    private static void registerMarionettes()
    {
        MARIONETTE_SOLDIER = register("marionette_soldier", EntityType.Builder.of(MarionetteSoldier::new, MobCategory.MONSTER)
                .sized(0.7F, 2.3F)
                .eyeHeight(1.85F)
                .clientTrackingRange(8)
                .updateInterval(2));
        FabricDefaultAttributeRegistry.register(MARIONETTE_SOLDIER, MarionetteSoldier.createAttributes());

        MARIONETTE_DANCER = register("marionette_dancer", EntityType.Builder.of(MarionetteDancer::new, MobCategory.MONSTER)
                .sized(0.6F, 1.8F)
                .eyeHeight(1.55F)
                .clientTrackingRange(8)
                .updateInterval(2));
        FabricDefaultAttributeRegistry.register(MARIONETTE_DANCER, MarionetteDancer.createAttributes());

        MARIONETTE_JESTER = register("marionette_jester", EntityType.Builder.of(MarionetteJester::new, MobCategory.MONSTER)
                .sized(0.7F, 2.0F)
                .eyeHeight(1.65F)
                .clientTrackingRange(8)
                .updateInterval(2));
        FabricDefaultAttributeRegistry.register(MARIONETTE_JESTER, MarionetteJester.createAttributes());

        SENTINEL_STATUE = register("sentinel_statue", EntityType.Builder.of(net.voxelindustry.voidheart.common.content.palace.SentinelStatue::new, MobCategory.MONSTER)
                .sized(0.7F, 2.1F)
                .eyeHeight(1.85F)
                .clientTrackingRange(10));
        FabricDefaultAttributeRegistry.register(SENTINEL_STATUE, net.voxelindustry.voidheart.common.content.palace.SentinelStatue.createAttributes());

        FOREMAN = register("foreman", EntityType.Builder.of(Foreman::new, MobCategory.MONSTER)
                .sized(Foreman.WIDTH, Foreman.HEIGHT)
                .eyeHeight(2.3F)
                .fireImmune()
                .clientTrackingRange(10));
        FabricDefaultAttributeRegistry.register(FOREMAN, Foreman.createAttributes());

        SENESCHAL = register("seneschal", EntityType.Builder.of(net.voxelindustry.voidheart.common.content.palace.Seneschal::new, MobCategory.MONSTER)
                .sized(net.voxelindustry.voidheart.common.content.palace.Seneschal.WIDTH, net.voxelindustry.voidheart.common.content.palace.Seneschal.HEIGHT)
                .eyeHeight(2.15F)
                .clientTrackingRange(10));
        FabricDefaultAttributeRegistry.register(SENESCHAL, net.voxelindustry.voidheart.common.content.palace.Seneschal.createAttributes());

        AUROCHS = register("aurochs", EntityType.Builder.of(net.voxelindustry.voidheart.common.content.rime.Aurochs::new, MobCategory.MONSTER)
                .sized(net.voxelindustry.voidheart.common.content.rime.Aurochs.WIDTH, net.voxelindustry.voidheart.common.content.rime.Aurochs.HEIGHT)
                .eyeHeight(1.3F)
                .clientTrackingRange(10));
        FabricDefaultAttributeRegistry.register(AUROCHS, net.voxelindustry.voidheart.common.content.rime.Aurochs.createAttributes());

        PENITENT = register("penitent", EntityType.Builder.of(net.voxelindustry.voidheart.common.content.saltpits.Penitent::new, MobCategory.MONSTER)
                .sized(net.voxelindustry.voidheart.common.content.saltpits.Penitent.WIDTH, net.voxelindustry.voidheart.common.content.saltpits.Penitent.HEIGHT)
                .eyeHeight(1.65F)
                .clientTrackingRange(10));
        FabricDefaultAttributeRegistry.register(PENITENT, net.voxelindustry.voidheart.common.content.saltpits.Penitent.createAttributes());

        SANDCLAD = register("sandclad", EntityType.Builder.of(net.voxelindustry.voidheart.common.content.glassed.Sandclad::new, MobCategory.MONSTER)
                .sized(net.voxelindustry.voidheart.common.content.glassed.Sandclad.WIDTH, net.voxelindustry.voidheart.common.content.glassed.Sandclad.HEIGHT)
                .eyeHeight(2.0F)
                .clientTrackingRange(10));
        FabricDefaultAttributeRegistry.register(SANDCLAD, net.voxelindustry.voidheart.common.content.glassed.Sandclad.createAttributes());

        PEACOCK = register("peacock", EntityType.Builder.of(net.voxelindustry.voidheart.common.content.geode.Peacock::new, MobCategory.MONSTER)
                .sized(net.voxelindustry.voidheart.common.content.geode.Peacock.WIDTH, net.voxelindustry.voidheart.common.content.geode.Peacock.HEIGHT)
                .eyeHeight(1.85F)
                .clientTrackingRange(10));
        FabricDefaultAttributeRegistry.register(PEACOCK, net.voxelindustry.voidheart.common.content.geode.Peacock.createAttributes());
        PEACOCK_GEM = register("peacock_gem", EntityType.Builder.<net.voxelindustry.voidheart.common.content.geode.PeacockGem>of(net.voxelindustry.voidheart.common.content.geode.PeacockGem::new, MobCategory.MISC)
                .sized(0.3F, 0.3F)
                .clientTrackingRange(8)
                .updateInterval(1)
                .fireImmune()
                .noSave()
                .noSummon()
                .noLootTable());

        MARIONETTE_STRING = register("marionette_string", EntityType.Builder.<MarionetteString>of(MarionetteString::new, MobCategory.MISC)
                .sized(0.3F, 0.3F)
                .clientTrackingRange(8)
                .updateInterval(20)
                .fireImmune()
                .noSave()
                .noSummon()
                .noLootTable());

        MARIONETTE_KNIFE = register("marionette_knife", EntityType.Builder.<MarionetteKnife>of(MarionetteKnife::new, MobCategory.MISC)
                .sized(0.25F, 0.25F)
                .clientTrackingRange(8)
                .updateInterval(1)
                .noSave()
                .noSummon()
                .noLootTable());
    }

    private static void registerEyes()
    {
        EYE_MAW = register("eye_maw", EntityType.Builder.of(EyeMaw::new, MobCategory.MONSTER)
                .sized(0.6F, 0.6F)
                .eyeHeight(0.3F)
                .clientTrackingRange(8)
                .updateInterval(2));
        FabricDefaultAttributeRegistry.register(EYE_MAW, EyeMaw.createAttributes());

        LARGE_EYE_MAW = register("large_eye_maw", EntityType.Builder.of(LargeEyeMaw::new, MobCategory.MONSTER)
                .sized(2.25F, 2.25F)
                .eyeHeight(1.125F)
                .clientTrackingRange(10)
                .updateInterval(2));
        FabricDefaultAttributeRegistry.register(LARGE_EYE_MAW, LargeEyeMaw.createAttributes());

        ARCANE_EYE = register("arcane_eye", EntityType.Builder.of(ArcaneEye::new, MobCategory.MONSTER)
                .sized(0.75F, 0.75F)
                .eyeHeight(0.375F)
                .clientTrackingRange(8)
                .updateInterval(2));
        FabricDefaultAttributeRegistry.register(ARCANE_EYE, ArcaneEye.createAttributes());

        ARCANE_BOLT = register("arcane_bolt", EntityType.Builder.<ArcaneBolt>of(ArcaneBolt::new, MobCategory.MISC)
                .sized(0.3F, 0.3F)
                .clientTrackingRange(8)
                .updateInterval(1)
                .fireImmune()
                .noSave()
                .noSummon()
                .noLootTable());

        net.voxelindustry.voidheart.common.content.palatine.footman.FootmanContent.register();
        net.voxelindustry.voidheart.common.content.palatine.keeper.KeeperContent.register();
        net.voxelindustry.voidheart.common.content.scorpion.ScorpionContent.registerEntities();
        net.voxelindustry.voidheart.common.content.palatine.seneschal.SeneschalContent.registerEntities();
        net.voxelindustry.voidheart.common.content.palatine.forge.ForgeContent.registerEntities();
        net.voxelindustry.voidheart.common.content.palatine.quickening.QuickeningContent.registerEntities();
        net.voxelindustry.voidheart.common.content.palatine.boss.PalatineBosses.registerEntities();
    }

    private static EntityType<CorruptedCrab> registerCrab(String name, CorruptedCrab.Size size)
    {
        var type = register(name, EntityType.Builder.<CorruptedCrab>of((entityType, level) -> new CorruptedCrab(entityType, level, size), MobCategory.MONSTER)
                .sized(size.width, size.height)
                .eyeHeight(size.height * 0.8F)
                .clientTrackingRange(8)
                .updateInterval(2));
        FabricDefaultAttributeRegistry.register(type, CorruptedCrab.createAttributes(size));
        return type;
    }

    private static <T extends Entity> EntityType<T> register(String name, EntityType.Builder<T> builder)
    {
        var key = ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(MODID, name));
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
    }
}
