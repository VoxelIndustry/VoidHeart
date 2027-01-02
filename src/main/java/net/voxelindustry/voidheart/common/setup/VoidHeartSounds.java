package net.voxelindustry.voidheart.common.setup;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.voxelindustry.voidheart.common.content.conquest.haul.HaulFold;
import net.voxelindustry.voidheart.common.content.conquest.war.Aid;
import net.voxelindustry.voidheart.common.content.trawler.visitation.Visitation;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The mod's own sound ids. sounds.json points them at pitched vanilla audio for now, so real recordings can replace them without touching code.
 */
public final class VoidHeartSounds
{
    public record MobSounds(SoundEvent ambient, SoundEvent hurt, SoundEvent death, SoundEvent step)
    {
    }

    /** A place's air, as a biome's ambient sounds play it: the loop under everything, the mood out of the dark and the additions now and then. */
    public record Ambience(SoundEvent loop, SoundEvent mood, SoundEvent additions)
    {
    }

    public static final MobSounds VOID_SKELETON = mob("void_skeleton");
    public static final MobSounds VOID_GHOUL    = mob("void_ghoul");
    public static final MobSounds WRAITH        = mob("wraith");
    public static final MobSounds CRAB          = mob("corrupted_crab");
    public static final MobSounds BARNACLE      = mob("corrupted_barnacle");
    public static final MobSounds FALLEN_NOVICE = mob("fallen_novice");
    public static final MobSounds FALLEN_ADEPT  = mob("fallen_adept");
    public static final MobSounds FALLEN_ELDER  = mob("fallen_elder");
    public static final MobSounds FALLEN_GUARD        = mob("fallen_guard");
    public static final MobSounds FALLEN_HALLEBARDIER = mob("fallen_hallebardier");
    public static final MobSounds FALLEN_KNIGHT       = mob("fallen_knight");
    public static final MobSounds APOSTLE             = mob("apostle");
    public static final MobSounds WYVERN              = mob("wyvern");
    public static final MobSounds KEEP_BALLISTA       = mob("keep_ballista");
    public static final MobSounds KEEP_TURRET         = mob("keep_turret");
    public static final SoundEvent BALLISTA_LAY         = register("entity.keep_ballista.lay");
    public static final SoundEvent BALLISTA_LOOSE       = register("entity.keep_ballista.loose");
    public static final SoundEvent BALLISTA_BOLT_STRIKE = register("entity.ballista_bolt.strike");
    public static final SoundEvent BALLISTA_BOLT_THUD   = register("entity.ballista_bolt.thud");
    public static final MobSounds  KEEP_SIEGE_RAM       = mob("keep_siege_ram");
    public static final SoundEvent KEEP_RAM_SWING       = register("entity.keep_siege_ram.swing");
    public static final SoundEvent KEEP_RAM_STRIKE      = register("entity.keep_siege_ram.strike");
    public static final SoundEvent KEEP_SORTIE_HORN     = register("entity.keep_sortie.horn");
    public static final SoundEvent SAPPER_CHARGE_PLANT  = register("entity.sapper_charge.plant");
    public static final SoundEvent SAPPER_CHARGE_FUSE   = register("entity.sapper_charge.fuse");
    public static final SoundEvent SAPPER_CHARGE_BLAST  = register("entity.sapper_charge.blast");
    public static final SoundEvent SAPPER_CHARGE_DEFUSE = register("entity.sapper_charge.defuse");
    public static final MobSounds EYE_MAW       = mob("eye_maw");
    public static final MobSounds LARGE_EYE_MAW = mob("large_eye_maw");
    public static final MobSounds ARCANE_EYE    = mob("arcane_eye");
    public static final MobSounds STALKING_WRAITH   = mob("stalking_wraith");
    public static final MobSounds FALLEN_BISHOP     = mob("fallen_bishop");
    public static final MobSounds MALIGNANT_BOULDER = mob("malignant_boulder");
    public static final MobSounds INGROWN = mob("ingrown");
    public static final MobSounds CONDUCTOR = mob("conductor");
    public static final MobSounds CRIER = mob("crier");
    public static final MobSounds DIVER = mob("diver");
    public static final MobSounds REGISTRAR = mob("registrar");
    public static final MobSounds PENDULUM = mob("pendulum");
    public static final MobSounds ARMORED_CONVOY = mob("armored_convoy");
    public static final MobSounds LEGIONARY         = mob("legionary");
    public static final MobSounds CENTURION         = mob("centurion");
    public static final MobSounds LESSER_SHOGGOTH   = mob("lesser_shoggoth");
    public static final MobSounds GLUTTON           = mob("glutton");
    public static final MobSounds GYRE              = mob("gyre");
    public static final MobSounds VOTARY            = mob("votary");
    public static final MobSounds USHER             = mob("usher");
    public static final MobSounds VILE_FLESH_MASS   = mob("vile_flesh_mass");
    public static final MobSounds MARIONETTE        = mob("marionette");
    public static final MobSounds DULLAHAN          = mob("dullahan");
    public static final MobSounds MALEFICENT_WISP   = mob("maleficent_wisp");
    public static final SoundEvent DULLAHAN_WINDUP  = register("entity.dullahan.windup");
    public static final SoundEvent DULLAHAN_SWEEP   = register("entity.dullahan.sweep");
    public static final SoundEvent DULLAHAN_CHARGE  = register("entity.dullahan.charge");
    public static final SoundEvent DULLAHAN_RELEASE = register("entity.dullahan.release");
    public static final SoundEvent DULLAHAN_GLANCE  = register("entity.dullahan.glance");
    public static final SoundEvent WISP_WINDUP      = register("entity.maleficent_wisp.windup");
    public static final SoundEvent WISP_CHARGE      = register("entity.maleficent_wisp.charge");
    public static final SoundEvent SARCOPHAGUS_CRACK = register("block.sarcophagus.crack");
    public static final SoundEvent WIND_CHIME_TUBE  = register("block.wind_chime.tube");
    public static final SoundEvent DISTILLING_PIT_SIMMER = register("block.distilling_pit.simmer");
    public static final SoundEvent WIND_CHIME_TOLL  = register("block.wind_chime.toll");
    public static final SoundEvent ORGAN_PIPES      = register("block.amalgamation_organ.pipes");
    public static final SoundEvent ORGAN_BREATH     = register("block.amalgamation_organ.breath");
    public static final SoundEvent ORGAN_WET        = register("block.amalgamation_organ.wet");
    public static final MobSounds ABOMINATION_FLESH = mob("abomination.flesh");
    public static final MobSounds ABOMINATION_EARTH = mob("abomination.earth");
    public static final MobSounds ABOMINATION_METAL = mob("abomination.metal");
    public static final MobSounds ABOMINATION_WRAITH = mob("abomination.wraith");
    /** A blow passing through a Wraith body, and a rider's mount that finds no way through a wall. */
    public static final SoundEvent ABOMINATION_WRAITH_SLIP    = register("entity.abomination.wraith.slip");
    public static final SoundEvent ABOMINATION_WRAITH_REFUSED = register("entity.abomination.wraith.refused");
    public static final SoundEvent ABOMINATION_BITE = register("entity.abomination.bite");
    public static final SoundEvent ABOMINATION_RAM  = register("entity.abomination.ram");
    public static final SoundEvent ABOMINATION_SPIT = register("entity.abomination.spit");
    public static final SoundEvent ABOMINATION_BELLOW = register("entity.abomination.bellow");
    public static final MobSounds KERNACIAN_DRAGOON = mob("kernacian_dragoon");
    public static final MobSounds TREANT            = mob("treant");
    public static final MobSounds WRAITH_SCARAB     = mob("wraith_scarab");
    public static final MobSounds WRAITH_BEAST      = mob("wraith_beast");

    public static final MobSounds  PALLBEARER        = mob("pallbearer");
    public static final SoundEvent PALLBEARER_LISTEN = register("entity.pallbearer.listen");
    public static final SoundEvent PALLBEARER_REAR   = register("entity.pallbearer.rear");
    public static final SoundEvent PALLBEARER_SLAM   = register("entity.pallbearer.slam");
    public static final SoundEvent PALLBEARER_RAKE   = register("entity.pallbearer.rake");
    public static final SoundEvent PALLBEARER_KNEEL  = register("entity.pallbearer.kneel");
    public static final SoundEvent PALLBEARER_SINK   = register("entity.pallbearer.sink");
    public static final MobSounds  VERGER            = mob("verger");
    public static final SoundEvent VERGER_ROUSE      = register("entity.verger.rouse");
    public static final SoundEvent VERGER_REAR       = register("entity.verger.rear");
    public static final SoundEvent VERGER_STRIKE     = register("entity.verger.strike");
    public static final SoundEvent VERGER_CROSS      = register("entity.verger.cross");
    public static final SoundEvent VERGER_TURNED     = register("entity.verger.turned");
    public static final SoundEvent VERGER_SINK       = register("entity.verger.sink");
    public static final MobSounds  NIGHTJAR          = mob("nightjar");
    public static final SoundEvent NIGHTJAR_STIR     = register("entity.nightjar.stir");
    public static final SoundEvent NIGHTJAR_CRY      = register("entity.nightjar.cry");
    public static final SoundEvent NIGHTJAR_PASS     = register("entity.nightjar.pass");
    public static final SoundEvent NIGHTJAR_THROUGH  = register("entity.nightjar.through");
    public static final SoundEvent NIGHTJAR_DROP     = register("entity.nightjar.drop");
    public static final SoundEvent NIGHTJAR_FLINCH   = register("entity.nightjar.flinch");
    public static final SoundEvent NIGHTJAR_SINK     = register("entity.nightjar.sink");
    public static final MobSounds  GISANT            = mob("gisant");
    public static final SoundEvent GISANT_WAKE       = register("entity.gisant.wake");
    public static final SoundEvent GISANT_DRAW       = register("entity.gisant.draw");
    public static final SoundEvent GISANT_RAISE      = register("entity.gisant.raise");
    public static final SoundEvent GISANT_SWEEP      = register("entity.gisant.sweep");
    public static final SoundEvent GISANT_CLEAVE     = register("entity.gisant.cleave");
    public static final SoundEvent GISANT_STRIKE     = register("entity.gisant.strike");
    public static final SoundEvent GISANT_KNEEL      = register("entity.gisant.kneel");
    public static final SoundEvent GISANT_SINK       = register("entity.gisant.sink");
    public static final SoundEvent GISANT_CLOSE      = register("entity.gisant.close");
    public static final MobSounds  QUICKENING = mob("quickening");
    public static final SoundEvent QUICKENING_WAKE = register("entity.quickening.wake");
    public static final SoundEvent QUICKENING_SPROUT = register("entity.quickening.sprout");
    public static final SoundEvent QUICKENING_SET = register("entity.quickening.set");
    public static final SoundEvent QUICKENING_CUT = register("entity.quickening.cut");
    public static final SoundEvent QUICKENING_OPEN = register("entity.quickening.open");
    public static final SoundEvent QUICKENING_SHUT = register("entity.quickening.shut");
    public static final SoundEvent QUICKENING_RING = register("entity.quickening.ring");
    public static final SoundEvent QUICKENING_WHOLE = register("entity.quickening.whole");
    public static final SoundEvent QUICKENING_SHAKE = register("entity.quickening.shake");
    public static final SoundEvent QUICKENING_SPLINTER = register("entity.quickening.splinter");
    public static final SoundEvent QUICKENING_RAISE = register("entity.quickening.raise");
    public static final SoundEvent QUICKENING_SLAM = register("entity.quickening.slam");
    public static final SoundEvent QUICKENING_DRAW = register("entity.quickening.draw");
    public static final SoundEvent QUICKENING_GALE = register("entity.quickening.gale");
    public static final SoundEvent QUICKENING_REACH = register("entity.quickening.reach");
    public static final SoundEvent QUICKENING_HAND = register("entity.quickening.hand");
    public static final SoundEvent QUICKENING_COIL = register("entity.quickening.coil");
    public static final SoundEvent QUICKENING_SWEEP = register("entity.quickening.sweep");
    public static final MobSounds  FORGE_MASTER = mob("forge_master");
    public static final SoundEvent FORGE_MASTER_WAKE = register("entity.forge_master.wake");
    public static final SoundEvent FORGE_MASTER_DRAW = register("entity.forge_master.draw");
    public static final SoundEvent FORGE_MASTER_STROKE = register("entity.forge_master.stroke");
    public static final SoundEvent FORGE_MASTER_QUENCH = register("entity.forge_master.quench");
    public static final SoundEvent FORGE_MASTER_BREAK = register("entity.forge_master.break");
    public static final SoundEvent FORGE_MASTER_RAISE = register("entity.forge_master.raise");
    public static final SoundEvent FORGE_MASTER_THRUST = register("entity.forge_master.thrust");
    public static final SoundEvent FORGE_MASTER_SEAM = register("entity.forge_master.seam");
    public static final SoundEvent FORGE_MASTER_THREAD = register("entity.forge_master.thread");
    public static final SoundEvent FORGE_MASTER_SNAP = register("entity.forge_master.snap");
    public static final SoundEvent FORGE_MASTER_TIE = register("entity.forge_master.tie");
    public static final SoundEvent FORGE_MASTER_SWEEP = register("entity.forge_master.sweep");
    public static final SoundEvent FORGE_MASTER_STOMP = register("entity.forge_master.stomp");
    public static final SoundEvent FORGE_MASTER_LOOSE = register("entity.forge_master.loose");
    public static final MobSounds  HIGH_SENESCHAL = mob("high_seneschal");
    public static final SoundEvent HIGH_SENESCHAL_WAKE = register("entity.high_seneschal.wake");
    public static final SoundEvent HIGH_SENESCHAL_RAISE = register("entity.high_seneschal.raise");
    public static final SoundEvent HIGH_SENESCHAL_FALL = register("entity.high_seneschal.fall");
    public static final SoundEvent HIGH_SENESCHAL_STRIKE = register("entity.high_seneschal.strike");
    public static final SoundEvent HIGH_SENESCHAL_SWEEP = register("entity.high_seneschal.sweep");
    public static final SoundEvent HIGH_SENESCHAL_CALL = register("entity.high_seneschal.call");
    public static final SoundEvent HIGH_SENESCHAL_DRUM = register("entity.high_seneschal.drum");
    public static final SoundEvent HIGH_SENESCHAL_LIGHT = register("entity.high_seneschal.light");
    public static final SoundEvent HIGH_SENESCHAL_REFUSE = register("entity.high_seneschal.refuse");
    public static final SoundEvent HIGH_SENESCHAL_LAY = register("entity.high_seneschal.lay");
    public static final SoundEvent HIGH_SENESCHAL_BREAK = register("entity.high_seneschal.break");
    public static final SoundEvent HIGH_SENESCHAL_PASS = register("entity.high_seneschal.pass");
    public static final MobSounds  FOOTMAN           = mob("footman");
    public static final SoundEvent FOOTMAN_COCK      = register("entity.footman.cock");
    public static final SoundEvent FOOTMAN_CLICK     = register("entity.footman.click");
    public static final SoundEvent FOOTMAN_RAISE     = register("entity.footman.raise");
    public static final SoundEvent FOOTMAN_STRIKE    = register("entity.footman.strike");
    public static final SoundEvent FOOTMAN_MASK      = register("entity.footman.mask");
    public static final MobSounds  HANDMAIDEN         = mob("handmaiden");
    public static final SoundEvent HANDMAIDEN_FEEL    = register("entity.handmaiden.feel");
    public static final SoundEvent HANDMAIDEN_ROUSE   = register("entity.handmaiden.rouse");
    public static final SoundEvent HANDMAIDEN_STAIN   = register("entity.handmaiden.stain");
    public static final SoundEvent HANDMAIDEN_COME    = register("entity.handmaiden.come");
    public static final SoundEvent HANDMAIDEN_REACH   = register("entity.handmaiden.reach");
    public static final SoundEvent HANDMAIDEN_MISS    = register("entity.handmaiden.miss");
    public static final SoundEvent HANDMAIDEN_SEIZE   = register("entity.handmaiden.seize");
    public static final SoundEvent HANDMAIDEN_PRESS   = register("entity.handmaiden.press");
    public static final SoundEvent HANDMAIDEN_CRUSH   = register("entity.handmaiden.crush");
    public static final SoundEvent HANDMAIDEN_RELEASE = register("entity.handmaiden.release");
    public static final SoundEvent HANDMAIDEN_HAND    = register("entity.handmaiden.hand");
    public static final SoundEvent HANDMAIDEN_RAISE   = register("entity.handmaiden.raise");
    public static final SoundEvent HANDMAIDEN_SLAP    = register("entity.handmaiden.slap");
    public static final SoundEvent HANDMAIDEN_KNIT    = register("entity.handmaiden.knit");
    public static final SoundEvent HANDMAIDEN_RECOIL  = register("entity.handmaiden.recoil");
    public static final SoundEvent HANDMAIDEN_SINK    = register("entity.handmaiden.sink");

    public static final SoundEvent GHOUL_LUNGE      = register("entity.void_ghoul.lunge");
    public static final SoundEvent WRAITH_WHISPER   = register("entity.wraith.whisper");
    public static final SoundEvent WRAITH_EMERGE    = register("entity.wraith.emerge");
    public static final SoundEvent WRAITH_SCARAB_HOP  = register("entity.wraith_scarab.hop");
    public static final SoundEvent WRAITH_SCARAB_BITE = register("entity.wraith_scarab.bite");
    public static final SoundEvent WRAITH_BEAST_MANIFEST = register("entity.wraith_beast.manifest");
    public static final SoundEvent WRAITH_BEAST_REAR     = register("entity.wraith_beast.rear");
    public static final SoundEvent WRAITH_BEAST_STRIKE   = register("entity.wraith_beast.strike");
    public static final SoundEvent WRAITH_BEAST_FADE     = register("entity.wraith_beast.fade");
    public static final SoundEvent WRAITH_BEAST_DODGE    = register("entity.wraith_beast.dodge");
    public static final SoundEvent BARNACLE_INFECT  = register("entity.corrupted_barnacle.infect");
    public static final SoundEvent BARNACLE_STIR    = register("entity.corrupted_barnacle.stir");
    public static final SoundEvent BARNACLE_BURST   = register("entity.corrupted_barnacle.burst");
    public static final SoundEvent NEST_RELEASE     = register("block.barnacle_nest.release");
    public static final SoundEvent ELDER_CAST       = register("entity.fallen_elder.cast");
    public static final SoundEvent ELDER_RAISE      = register("entity.fallen_elder.raise");
    public static final SoundEvent ORB_HIT          = register("entity.void_orb.hit");
    public static final SoundEvent ORB_DEFLECT      = register("entity.void_orb.deflect");
    public static final SoundEvent EYE_MAW_OPEN     = register("entity.eye_maw.open");
    public static final SoundEvent EYE_MAW_LUNGE    = register("entity.eye_maw.lunge");
    public static final SoundEvent EYE_MAW_BITE     = register("entity.eye_maw.bite");
    public static final SoundEvent LARGE_EYE_MAW_OPEN = register("entity.large_eye_maw.open");
    public static final SoundEvent LARGE_EYE_MAW_SPIT = register("entity.large_eye_maw.spit");
    public static final SoundEvent ARCANE_EYE_CHARGE = register("entity.arcane_eye.charge");
    public static final SoundEvent ARCANE_EYE_FIRE  = register("entity.arcane_eye.fire");
    public static final SoundEvent ARCANE_BOLT_HIT  = register("entity.arcane_bolt.hit");
    public static final SoundEvent STALKER_SMILE    = register("entity.stalking_wraith.smile");
    public static final SoundEvent STALKER_RUSH     = register("entity.stalking_wraith.rush");
    public static final SoundEvent STALKER_STRIKE   = register("entity.stalking_wraith.strike");
    public static final SoundEvent STALKER_SLURP    = register("entity.stalking_wraith.slurp");
    public static final SoundEvent BISHOP_CHARGE    = register("entity.fallen_bishop.charge");
    public static final SoundEvent BISHOP_LANCE     = register("entity.fallen_bishop.lance");
    public static final SoundEvent BISHOP_CHANT     = register("entity.fallen_bishop.chant");
    public static final SoundEvent BOULDER_RAISE    = register("entity.malignant_boulder.raise");
    public static final SoundEvent BOULDER_SLAM     = register("entity.malignant_boulder.slam");
    public static final SoundEvent BOULDER_WARD     = register("entity.malignant_boulder.ward");
    public static final SoundEvent BOULDER_BREAK    = register("entity.malignant_boulder.break");
    public static final SoundEvent INGROWN_GATHER   = register("entity.ingrown.gather");
    public static final SoundEvent INGROWN_SLAM     = register("entity.ingrown.slam");
    public static final SoundEvent INGROWN_RIDGE_RISE = register("block.ingrown_ridge.rise");
    public static final SoundEvent INGROWN_KNOT_STIR  = register("block.ingrown_knot.stir");
    public static final SoundEvent CONDUCTOR_DRINK    = register("entity.conductor.drink");
    public static final SoundEvent CONDUCTOR_GATHER   = register("entity.conductor.gather");
    public static final SoundEvent CONDUCTOR_RING     = register("entity.conductor.ring");
    public static final SoundEvent CONDUCTOR_COIL_CRACKLE = register("block.conductor_coil.crackle");
    public static final SoundEvent CRIER_DRAW         = register("entity.crier.draw");
    public static final SoundEvent CRIER_CRY          = register("entity.crier.cry");
    public static final SoundEvent CRIER_BELL_MOAN    = register("block.crier_bell.moan");
    public static final SoundEvent DEAFENED_RINGING   = register("effect.deafened.ringing");
    public static final SoundEvent DIVER_HISS         = register("entity.diver.hiss");
    public static final SoundEvent DIVER_GRAB         = register("entity.diver.grab");
    public static final SoundEvent DIVER_DRAW         = register("entity.diver.draw");
    public static final SoundEvent DIVER_SPUTTER      = register("entity.diver.sputter");
    public static final SoundEvent DIVER_RELEASE      = register("entity.diver.release");
    public static final SoundEvent DIVER_HELMET_WHEEZE = register("block.diver_helmet.wheeze");
    public static final SoundEvent REGISTRAR_STAMP    = register("entity.registrar.stamp");
    public static final SoundEvent REGISTRAR_RIFFLE   = register("entity.registrar.riffle");
    public static final SoundEvent REGISTRAR_FILE     = register("entity.registrar.file");
    public static final SoundEvent PENDULUM_SWING     = register("entity.pendulum.swing");
    public static final SoundEvent PENDULUM_LASH      = register("entity.pendulum.lash");
    public static final SoundEvent PENDULUM_WINCH     = register("entity.pendulum.winch");
    public static final SoundEvent PENDULUM_TURN      = register("entity.pendulum.turn");
    public static final SoundEvent CATALOGUE_DRAWER_SPRING = register("block.catalogue_drawer.spring");
    public static final SoundEvent LEGIONARY_FRENZY = register("entity.legionary.frenzy");
    public static final SoundEvent LEGIONARY_CHOP   = register("entity.legionary.chop");
    public static final SoundEvent MARIONETTE_SNAP        = register("entity.marionette.snap");
    public static final SoundEvent MARIONETTE_COLLAPSE    = register("entity.marionette.collapse");
    public static final SoundEvent MARIONETTE_APPLAUSE    = register("entity.marionette.applause");
    public static final SoundEvent MARIONETTE_SABRE       = register("entity.marionette.sabre");
    public static final SoundEvent MARIONETTE_PIROUETTE   = register("entity.marionette.pirouette");
    public static final SoundEvent MARIONETTE_DROP        = register("entity.marionette.drop");
    public static final SoundEvent MARIONETTE_KNIFE_THROW = register("entity.marionette.knife_throw");
    public static final SoundEvent MARIONETTE_KNIFE_HIT   = register("entity.marionette.knife_hit");
    public static final SoundEvent CENTURION_BASH   = register("entity.centurion.bash");
    public static final SoundEvent CENTURION_SWEEP  = register("entity.centurion.sweep");
    public static final SoundEvent DRAGOON_OPEN     = register("entity.kernacian_dragoon.open");
    public static final SoundEvent DRAGOON_CHARGE   = register("entity.kernacian_dragoon.charge");
    public static final SoundEvent DRAGOON_BEAM     = register("entity.kernacian_dragoon.beam");
    public static final SoundEvent SHOGGOTH_LASH    = register("entity.lesser_shoggoth.lash");
    public static final SoundEvent SHOGGOTH_SPLIT   = register("entity.lesser_shoggoth.split");
    public static final SoundEvent GLUTTON_BITE     = register("entity.glutton.bite");
    public static final SoundEvent GLUTTON_GORGE    = register("entity.glutton.gorge");
    public static final SoundEvent GLUTTON_RETCH    = register("entity.glutton.retch");
    public static final SoundEvent GYRE_BLESS       = register("entity.gyre.bless");
    public static final SoundEvent GYRE_SNAP        = register("entity.gyre.snap");
    public static final SoundEvent GYRE_BUD         = register("entity.gyre.bud");
    public static final SoundEvent GYRE_GATHER      = register("entity.gyre.gather");
    public static final SoundEvent GYRE_FLARE       = register("entity.gyre.flare");
    public static final SoundEvent VOTARY_UNWIND    = register("entity.votary.unwind");
    public static final SoundEvent VOTARY_CUT       = register("entity.votary.cut");
    public static final SoundEvent VOTARY_VEIL      = register("entity.votary.veil");
    public static final SoundEvent VOTARY_CAST      = register("entity.votary.cast");
    public static final SoundEvent VOTARY_BURST     = register("entity.votary.burst");
    public static final SoundEvent USHER_OFFER      = register("entity.usher.offer");
    public static final SoundEvent USHER_SEAT       = register("entity.usher.seat");
    public static final SoundEvent USHER_REFUSED    = register("entity.usher.refused");
    public static final SoundEvent USHER_FREE       = register("entity.usher.free");
    public static final SoundEvent USHER_STRIKE     = register("entity.usher.strike");
    /** Each power's horn, sounded through a bubble as its visitation comes to an anchor. */
    private static final Map<Visitation, SoundEvent> VISITATION_HORNS = visitationHorns();
    public static final SoundEvent MASS_SWEEP       = register("entity.vile_flesh_mass.sweep");
    public static final SoundEvent MASS_GRAB        = register("entity.vile_flesh_mass.grab");
    public static final SoundEvent MASS_SPIT        = register("entity.vile_flesh_mass.spit");
    public static final SoundEvent MASS_BITE        = register("entity.vile_flesh_mass.bite");
    public static final SoundEvent MASS_FEED        = register("entity.vile_flesh_mass.feed");
    public static final SoundEvent TENTACLE_WARN    = register("entity.flesh_tentacle.warn");
    public static final SoundEvent TENTACLE_ERUPT   = register("entity.flesh_tentacle.erupt");
    public static final SoundEvent TENTACLE_WRAP    = register("entity.flesh_tentacle.wrap");
    public static final SoundEvent TENTACLE_HURT    = register("entity.flesh_tentacle.hurt");
    public static final SoundEvent TENTACLE_SEVER   = register("entity.flesh_tentacle.sever");
    public static final SoundEvent BILE_SPLASH      = register("entity.bile_glob.splash");
    public static final SoundEvent DRAGOON_KICK     = register("entity.kernacian_dragoon.kick");
    public static final SoundEvent DRAGOON_ADAPT    = register("entity.kernacian_dragoon.adapt");
    public static final SoundEvent TREANT_EMERGE    = register("entity.treant.emerge");
    public static final SoundEvent TREANT_TEAR      = register("entity.treant.tear");
    public static final SoundEvent TREANT_WINDUP    = register("entity.treant.windup");
    public static final SoundEvent TREANT_SWEEP     = register("entity.treant.sweep");

    public static final SoundEvent ARMILLARY_FORM         = register("block.armillary.form");
    public static final SoundEvent ARMILLARY_BREAK        = register("block.armillary.break");
    public static final SoundEvent ARMILLARY_FOUND        = register("block.armillary.found");
    public static final SoundEvent ARMILLARY_REACHED      = register("block.armillary.reached");
    public static final SoundEvent ARMILLARY_OPEN         = register("block.armillary.open");
    public static final SoundEvent ARMILLARY_CLOSE        = register("block.armillary.close");
    public static final SoundEvent CONNECTION_TRAVEL      = register("connection.travel");
    public static final SoundEvent CONNECTION_RUMBLE_FAR  = register("connection.rumble_far");
    public static final SoundEvent CONNECTION_RUMBLE_NEAR = register("connection.rumble_near");

    public static final SoundEvent SECOND_HEART_DISSOLVE = register("player.second_heart.dissolve");
    public static final SoundEvent SECOND_HEART_REFORM   = register("player.second_heart.reform");
    public static final SoundEvent SECOND_HEART_BURST    = register("player.second_heart.burst");
    public static final SoundEvent SECOND_HEART_READY    = register("player.second_heart.ready");
    public static final SoundEvent SECOND_HEART_PULSE    = register("player.second_heart.pulse");
    public static final SoundEvent VENTRICLE_OFFER       = register("block.heart_cradle.offer");
    public static final SoundEvent VENTRICLE_KINDLE      = register("block.heart_cradle.kindle");
    public static final SoundEvent VENTRICLE_BEAT        = register("block.heart_cradle.beat");
    public static final SoundEvent VENTRICLE_STOP        = register("block.heart_cradle.stop");
    public static final SoundEvent VENTRICLE_TEAR        = register("entity.ventricle_tear.open");

    // The Rime Bastion: its air, and its hazards
    public static final SoundEvent RIME_LOOP             = register("ambient.rime.loop");
    public static final SoundEvent RIME_MOOD             = register("ambient.rime.mood");
    public static final SoundEvent RIME_ADDITIONS        = register("ambient.rime.additions");
    public static final SoundEvent ICICLE_CRACKLE        = register("block.rime_icicle.crackle");
    public static final SoundEvent ICICLE_LOOSEN         = register("block.rime_icicle.loosen");
    public static final SoundEvent ICICLE_FALL           = register("block.rime_icicle.fall");
    public static final SoundEvent ICICLE_SHATTER        = register("block.rime_icicle.shatter");
    public static final SoundEvent BREACH_WHISTLE        = register("block.rime_breach.whistle");
    public static final SoundEvent BREACH_HOWL           = register("block.rime_breach.howl");
    public static final SoundEvent EFFIGY_CRACK          = register("block.frozen_effigy.crack");
    public static final SoundEvent EFFIGY_SHATTER        = register("block.frozen_effigy.shatter");
    public static final MobSounds  AUROCHS               = mob("aurochs");
    public static final SoundEvent AUROCHS_SNORT         = register("entity.aurochs.snort");
    public static final SoundEvent AUROCHS_PAW           = register("entity.aurochs.paw");
    public static final SoundEvent AUROCHS_CHARGE        = register("entity.aurochs.charge");
    public static final SoundEvent AUROCHS_IMPACT        = register("entity.aurochs.impact");
    public static final SoundEvent AUROCHS_BREATH        = register("entity.aurochs.breath");
    public static final SoundEvent AUROCHS_GORE          = register("entity.aurochs.gore");
    public static final MobSounds  PENITENT              = mob("penitent");
    public static final SoundEvent PENITENT_HOOK         = register("entity.penitent.hook");
    public static final SoundEvent PENITENT_CATCH        = register("entity.penitent.catch");
    public static final SoundEvent PENITENT_JAB          = register("entity.penitent.jab");
    public static final SoundEvent PENITENT_DRY          = register("entity.penitent.dry");
    public static final SoundEvent PENITENT_CATCH_FIRE   = register("entity.penitent.catch_fire");
    public static final MobSounds  SANDCLAD              = mob("sandclad");
    public static final SoundEvent SANDCLAD_SWEEP        = register("entity.sandclad.sweep");
    public static final SoundEvent SANDCLAD_SHED         = register("entity.sandclad.shed");
    public static final SoundEvent SANDCLAD_BARE         = register("entity.sandclad.bare");
    public static final SoundEvent SANDCLAD_CLAD         = register("entity.sandclad.clad");
    public static final SoundEvent SANDCLAD_LUNGE        = register("entity.sandclad.lunge");
    public static final SoundEvent SANDCLAD_LAND         = register("entity.sandclad.land");
    public static final MobSounds  PEACOCK               = mob("peacock");
    public static final SoundEvent PEACOCK_GRAZE         = register("entity.peacock.graze");
    public static final SoundEvent PEACOCK_FAN           = register("entity.peacock.fan");
    public static final SoundEvent PEACOCK_VOLLEY        = register("entity.peacock.volley");
    public static final SoundEvent PEACOCK_GEM_LOOSE     = register("entity.peacock.gem_loose");
    public static final SoundEvent PEACOCK_PECK          = register("entity.peacock.peck");
    public static final SoundEvent PEACOCK_GEM_HIT       = register("entity.peacock_gem.hit");
    public static final MobSounds  UNDERSTUDY            = mob("understudy");
    public static final SoundEvent UNDERSTUDY_LEARN      = register("entity.understudy.learn");
    public static final SoundEvent UNDERSTUDY_DRESS      = register("entity.understudy.dress");
    public static final SoundEvent UNDERSTUDY_FLOURISH   = register("entity.understudy.flourish");
    public static final SoundEvent UNDERSTUDY_SWING      = register("entity.understudy.swing");
    public static final SoundEvent UNDERSTUDY_CHOP       = register("entity.understudy.chop");
    public static final SoundEvent UNDERSTUDY_THRUST     = register("entity.understudy.thrust");
    public static final SoundEvent UNDERSTUDY_SLAM       = register("entity.understudy.slam");
    public static final SoundEvent UNDERSTUDY_LOOSE      = register("entity.understudy.loose");
    public static final MobSounds  CANTOR                = mob("cantor");
    public static final SoundEvent CANTOR_CALL           = register("entity.cantor.call");
    public static final SoundEvent CANTOR_HOLD           = register("entity.cantor.hold");
    public static final SoundEvent CANTOR_ANSWER         = register("entity.cantor.answer");
    public static final SoundEvent CANTOR_BREAK          = register("entity.cantor.break");
    public static final MobSounds  UNDERTOW              = mob("undertow");
    public static final SoundEvent UNDERTOW_INHALE       = register("entity.undertow.inhale");
    public static final SoundEvent UNDERTOW_EXHALE       = register("entity.undertow.exhale");
    public static final SoundEvent UNDERTOW_DEFLECT      = register("entity.undertow.deflect");
    public static final MobSounds  CAP_MOTHER            = mob("cap_mother");
    public static final SoundEvent CAP_MOTHER_SOW        = register("entity.cap_mother.sow");
    public static final SoundEvent CAP_MOTHER_RAISE      = register("entity.cap_mother.raise");
    public static final SoundEvent CAP_MOTHER_SLAM       = register("entity.cap_mother.slam");
    public static final SoundEvent CAP_MOTHER_EAT        = register("entity.cap_mother.eat");
    public static final SoundEvent CAP_SPORE_ROOT        = register("entity.cap_spore.root");
    public static final SoundEvent CAP_SPROUT_BURST      = register("entity.cap_sprout.burst");
    public static final SoundEvent CAP_SPROUT_CRUSH      = register("entity.cap_sprout.crush");
    public static final MobSounds  COLONY                = mob("colony_bell");
    public static final SoundEvent COLONY_STING          = register("entity.colony_bell.sting");
    public static final SoundEvent COLONY_SEVER          = register("entity.colony_bell.sever");
    public static final SoundEvent COLONY_LONE           = register("entity.colony_bell.lone");
    public static final MobSounds  LAMMERGEIER           = mob("lammergeier");
    public static final SoundEvent LAMMERGEIER_CRY       = register("entity.lammergeier.cry");
    public static final SoundEvent WYVERN_FLAP           = register("entity.wyvern.flap");
    public static final SoundEvent WYVERN_SCREECH        = register("entity.wyvern.screech");
    public static final SoundEvent WYVERN_CRASH          = register("entity.wyvern.crash");
    public static final SoundEvent LAMMERGEIER_DIVE      = register("entity.lammergeier.dive");
    public static final SoundEvent LAMMERGEIER_SEIZE     = register("entity.lammergeier.seize");
    public static final SoundEvent LAMMERGEIER_PECK      = register("entity.lammergeier.peck");
    public static final MobSounds  TAKEN                 = mob("taken");
    public static final MobSounds  CAPTIVE               = mob("captive");
    public static final MobSounds  HERALD                = mob("herald");
    public static final SoundEvent HERALD_WIND           = register("entity.herald.wind");
    public static final SoundEvent HERALD_CALL           = register("entity.herald.call");
    public static final MobSounds  STANDARD              = mob("standard");
    public static final SoundEvent STANDARD_PLANT        = register("entity.standard.plant");
    public static final SoundEvent STANDARD_TAKE_UP      = register("entity.standard.take_up");
    public static final SoundEvent RUNE_BANNER_HURT      = register("entity.rune_banner.hurt");
    public static final SoundEvent RUNE_BANNER_BREAK     = register("entity.rune_banner.break");
    public static final SoundEvent RUNE_BANNER_WARD      = register("entity.rune_banner.ward");
    public static final SoundEvent RUNE_BANNER_SNUFF     = register("entity.rune_banner.snuff");
    public static final SoundEvent ABLATIVE_PLATING      = register("armor.ablative_plating");
    public static final SoundEvent FRAME_CRUNCH          = register("armor.frame_crunch");
    public static final MobSounds  NOVICE                = mob("novice");
    public static final SoundEvent NOVICE_MEND           = register("entity.novice.mend");
    public static final SoundEvent NOVICE_RUNE           = register("entity.novice.rune");
    public static final SoundEvent NOVICE_RUNE_ERUPT     = register("entity.novice.rune_erupt");
    public static final MobSounds  WRECK_ENGINE          = mob("wreck_engine");
    public static final SoundEvent WRECK_ENGINE_HEAVE    = register("entity.wreck_engine.heave");
    public static final SoundEvent WRECK_ENGINE_SLAM     = register("entity.wreck_engine.slam");
    public static final SoundEvent WRECK_ENGINE_HURL     = register("entity.wreck_engine.hurl");
    public static final SoundEvent WRECK_ENGINE_RUNE     = register("entity.wreck_engine.rune");
    public static final SoundEvent WRECK_DEBRIS_BURST    = register("entity.wreck_debris.burst");
    public static final MobSounds  GLEANER               = mob("gleaner");
    public static final SoundEvent GLEANER_SNATCH        = register("entity.gleaner.snatch");
    public static final SoundEvent GLEANER_RUMMAGE       = register("entity.gleaner.rummage");
    public static final MobSounds  BACKWASH              = mob("backwash");
    public static final SoundEvent BACKWASH_RISE         = register("entity.backwash.rise");
    public static final SoundEvent BACKWASH_REAR         = register("entity.backwash.rear");
    public static final SoundEvent BACKWASH_SEIZE        = register("entity.backwash.seize");
    public static final SoundEvent BACKWASH_SINK         = register("entity.backwash.sink");
    public static final MobSounds  WRECKBOUND            = mob("wreckbound");
    public static final SoundEvent WRECKBOUND_BIND       = register("entity.wreckbound.bind");
    public static final SoundEvent WRECKBOUND_LOOSE      = register("entity.wreckbound.loose");
    public static final MobSounds  UNRAISED_HUSK         = mob("unraised_husk");
    public static final SoundEvent UNRAISED_HUSK_RISE    = register("entity.unraised_husk.rise");
    public static final SoundEvent UNRAISED_HUSK_TELL    = register("entity.unraised_husk.tell");
    public static final SoundEvent UNRAISED_HUSK_VEIL    = register("entity.unraised_husk.veil");
    public static final SoundEvent UNRAISED_HUSK_EMERGE  = register("entity.unraised_husk.emerge");
    public static final SoundEvent UNRAISED_HUSK_SHIELD  = register("entity.unraised_husk.shield");
    public static final MobSounds  PILGRIM               = mob("pilgrim");
    public static final SoundEvent PILGRIM_WAKE          = register("entity.pilgrim.wake");
    public static final SoundEvent PILGRIM_RUNE_BREAK    = register("entity.pilgrim.rune_break");
    public static final SoundEvent PILGRIM_MUSTER        = register("entity.pilgrim.muster");
    public static final SoundEvent PILGRIM_RELIC         = register("entity.pilgrim.relic");
    public static final SoundEvent BLOOD_VEIL_FALL       = register("block.blood_veil.fall");
    public static final SoundEvent BLOOD_VEIL_LIFT       = register("block.blood_veil.lift");
    public static final SoundEvent PRECENTOR_GRILLE_MOVE = register("block.precentor_grille.move");
    public static final SoundEvent PRECENTOR_GRILLE_SHUT = register("block.precentor_grille.shut");
    public static final SoundEvent GREAT_BELL_TOLL       = register("block.great_bell.toll");
    public static final SoundEvent GREAT_BELL_HUM        = register("block.great_bell.hum");
    public static final SoundEvent GULLS_SCATTER         = register("ambient.shores.gulls.scatter");
    public static final SoundEvent GULLS_CRY             = register("ambient.shores.gulls.cry");
    public static final SoundEvent GULLS_CHATTER         = register("ambient.shores.gulls.chatter");
    public static final SoundEvent MUSTER_DRUM           = register("ambient.shores.muster.drum");
    public static final SoundEvent MUSTER_STAMP          = register("ambient.shores.muster.stamp");
    public static final SoundEvent MUSTER_PRESENT        = register("ambient.shores.muster.present");
    public static final SoundEvent MUSTER_PEN            = register("ambient.shores.muster.pen");
    public static final SoundEvent KILN_ROAR             = register("block.kiln_crucible.roar");

    public static final SoundEvent FRAME_PRESS_HEAVE     = register("block.frame_press.heave");
    public static final SoundEvent FRAME_PRESS_SHUT      = register("block.frame_press.shut");
    public static final SoundEvent FRAME_PRESS_RAM       = register("block.frame_press.ram");
    public static final SoundEvent FRAME_PRESS_PART      = register("block.frame_press.part");
    public static final SoundEvent FRAME_PRESS_FALL      = register("block.frame_press.fall");
    public static final SoundEvent BLOOD_VAT_DIP         = register("block.blood_vat.dip");
    public static final SoundEvent BLOOD_VAT_GURGLE      = register("block.blood_vat.gurgle");
    public static final SoundEvent BLOOD_VAT_LIFT        = register("block.blood_vat.lift");
    public static final SoundEvent GRAFTING_ARMS_STITCH  = register("block.grafting_arms.stitch");
    public static final SoundEvent ARMOURY_TAKE          = register("block.armoury.take");
    public static final SoundEvent ARMOURY_CLASP         = register("block.armoury.clasp");
    public static final SoundEvent QUICKENING_KILN_SHUT  = register("block.quickening_kiln.shut");
    public static final SoundEvent QUICKENING_KILN_LIFT  = register("block.quickening_kiln.lift");
    public static final SoundEvent SOLDIER_LAND          = register("entity.conquest_soldier.land");
    public static final SoundEvent SOLDIER_CRUMBLE       = register("entity.conquest_soldier.crumble");
    public static final SoundEvent PERCH_BONE            = register("block.skull_perch.bone");
    public static final SoundEvent PERCH_LEAD            = register("block.skull_perch.lead");
    public static final SoundEvent PERCH_HOOD            = register("block.skull_perch.hood");
    public static final SoundEvent COMMANDING_SKULL_WAKE = register("entity.commanding_skull.wake");
    public static final SoundEvent COMMANDING_SKULL_CRACK = register("entity.commanding_skull.crack");
    public static final SoundEvent COMMANDING_SKULL_FALL = register("entity.commanding_skull.fall");
    public static final SoundEvent GATE_SET              = register("block.conquest_core.set");
    public static final SoundEvent GATE_OPEN             = register("block.conquest_core.open");
    public static final SoundEvent GATE_SHUT             = register("block.conquest_core.shut");
    public static final SoundEvent GATE_SHATTER          = register("block.conquest_core.shatter");
    public static final SoundEvent GATE_REFUSE           = register("block.conquest_core.refuse");
    public static final SoundEvent GATE_CROSS            = register("block.conquest_core.cross");
    private static final Map<Aid, SoundEvent> RITES      = rites();
    public static final SoundEvent BELL_ROPE_TAUT        = register("block.bell_rope.taut");
    public static final SoundEvent WEEPER_WEEP           = register("entity.weeper.weep");
    public static final SoundEvent WEEPER_TEAR           = register("entity.weeper.tear");
    public static final SoundEvent PALLBEARERS_MASK_FELL = register("item.pallbearers_mask.fell");
    public static final SoundEvent VERGERS_MASK_TURN     = register("item.vergers_mask.turn");
    public static final SoundEvent NIGHTJARS_MASK_STOOP   = register("item.nightjars_mask.stoop");
    public static final SoundEvent NIGHTJARS_MASK_THROUGH = register("item.nightjars_mask.through");
    public static final SoundEvent GISANTS_MASK_RISE      = register("item.gisants_mask.rise");
    public static final SoundEvent GISANTS_MASK_STRIKE    = register("item.gisants_mask.strike");
    public static final SoundEvent HANDMAIDENS_MASK_GRASP = register("item.handmaidens_mask.grasp");
    public static final SoundEvent WEEPERS_VEIL_SPILL    = register("item.weepers_veil.spill");
    public static final SoundEvent WEEPER_SWEEP          = register("entity.weeper.sweep");
    public static final SoundEvent WEEPER_FLOOD          = register("entity.weeper.flood");
    public static final SoundEvent FERRYMAN_SWEEP        = register("entity.ferryman.sweep");
    public static final SoundEvent FERRYMAN_CALL         = register("entity.ferryman.call");
    public static final SoundEvent FERRYMAN_CURRENT      = register("entity.ferryman.current");
    public static final SoundEvent FERRYMAN_FLOOD        = register("entity.ferryman.flood");
    public static final SoundEvent LAMPLIGHTER_GUTTER    = register("entity.lamplighter.gutter");
    public static final SoundEvent LAMPLIGHTER_SNUFF     = register("entity.lamplighter.snuff");
    public static final SoundEvent LAMPLIGHTER_KINDLE    = register("entity.lamplighter.kindle");
    public static final SoundEvent DARK_HAND_RISE        = register("entity.dark_hand.rise");
    public static final SoundEvent DARK_HAND_GRASP       = register("entity.dark_hand.grasp");
    public static final SoundEvent LAMPLIGHTERS_SNUFFER_SHADE = register("item.lamplighters_snuffer.shade");
    public static final SoundEvent TALLYMAN_MARK         = register("entity.tallyman.mark");
    public static final SoundEvent TALLY_STROKE          = register("entity.tally_mark.stroke");
    public static final SoundEvent TALLY_STRUCK          = register("entity.tally_mark.struck");
    public static final SoundEvent TALLY_FALL            = register("entity.tally_mark.fall");
    public static final SoundEvent TALLY_SLAM            = register("entity.tally_mark.slam");
    public static final SoundEvent TALLYMANS_LEDGER_AGAIN = register("item.tallymans_ledger.again");
    public static final SoundEvent ALMONER_FLING         = register("entity.almoner.fling");
    public static final SoundEvent ALMONER_DRIFT         = register("entity.almoner.drift");
    public static final SoundEvent BITING_COIN_LAND      = register("entity.biting_coin.land");
    public static final SoundEvent BITING_COIN_OPEN      = register("entity.biting_coin.open");
    public static final SoundEvent BITING_COIN_SNAP      = register("entity.biting_coin.snap");
    public static final SoundEvent THURIFER_HYMN         = register("entity.thurifer.hymn");
    public static final SoundEvent PRECENTOR_CUE         = register("entity.precentor.cue");
    public static final SoundEvent PRECENTORS_BATON_BEAT  = register("item.precentors_baton.beat");
    public static final SoundEvent PRECENTORS_BATON_CHIME = register("item.precentors_baton.chime");
    public static final SoundEvent HYMN_RING_BURN        = register("entity.hymn_ring.burn");
    public static final SoundEvent SALT_PITS_LOOP        = register("ambient.salt_pits.loop");
    public static final SoundEvent SALT_PITS_MOOD        = register("ambient.salt_pits.mood");
    public static final SoundEvent SALT_PITS_ADDITIONS   = register("ambient.salt_pits.additions");
    public static final SoundEvent ROTTEN_TIMBER_CREAK   = register("block.rotten_timber.creak");
    public static final SoundEvent ROTTEN_TIMBER_GIVE    = register("block.rotten_timber.give");
    public static final SoundEvent ROTTEN_TIMBER_SPLINTER= register("block.rotten_timber.splinter");
    public static final SoundEvent FIREDAMP_HISS         = register("block.firedamp_seep.hiss");
    public static final SoundEvent FIREDAMP_IGNITE       = register("block.firedamp_seep.ignite");
    public static final SoundEvent FIREDAMP_ROAR         = register("block.firedamp_seep.roar");
    public static final SoundEvent CART_RELEASE          = register("entity.runaway_cart.release");
    public static final SoundEvent CART_RUMBLE           = register("entity.runaway_cart.rumble");
    public static final SoundEvent CART_HIT              = register("entity.runaway_cart.hit");
    public static final SoundEvent CART_CRASH            = register("entity.runaway_cart.crash");

    // The Windward Monastery: its air, and its hazards
    public static final SoundEvent MONASTERY_LOOP        = register("ambient.monastery.loop");
    public static final SoundEvent MONASTERY_MOOD        = register("ambient.monastery.mood");
    public static final SoundEvent MONASTERY_ADDITIONS   = register("ambient.monastery.additions");
    public static final SoundEvent YOKE_STREAMERS        = register("block.bell_yoke.streamers");
    public static final SoundEvent YOKE_GUST             = register("block.bell_yoke.gust");
    public static final SoundEvent CRUMBLE_TRICKLE       = register("block.crumbling_rock.trickle");
    public static final SoundEvent CRUMBLE_FALL          = register("block.crumbling_rock.fall");

    // The Daedalus's bulkheads
    public static final SoundEvent BULKHEAD_GRIND        = register("block.bulkhead.grind");
    public static final SoundEvent BULKHEAD_CLANK        = register("block.bulkhead.clank");
    public static final SoundEvent BULKHEAD_SLAM         = register("block.bulkhead.slam");
    public static final SoundEvent BULKHEAD_RAISE        = register("block.bulkhead.raise");
    public static final SoundEvent CISTERN_INTAKE_STIR   = register("block.cistern_intake.stir");
    public static final SoundEvent CISTERN_INTAKE_DRAW   = register("block.cistern_intake.draw");
    public static final SoundEvent CISTERN_INTAKE_THROB  = register("block.cistern_intake.throb");
    public static final SoundEvent SPEAKING_HORN_SOUND   = register("block.speaking_horn.sound");
    public static final SoundEvent ARC_COLLAR_CRACKLE    = register("block.arc_collar.crackle");
    public static final SoundEvent ARC_COLLAR_ARC        = register("block.arc_collar.arc");
    public static final SoundEvent ARC_COLLAR_STRIKE     = register("block.arc_collar.strike");
    public static final SoundEvent ROLLING_STACKS_RATCHET = register("block.rolling_stacks.ratchet");
    public static final SoundEvent ROLLING_STACKS_ROLL    = register("block.rolling_stacks.roll");
    public static final SoundEvent ROLLING_STACKS_CRUSH   = register("block.rolling_stacks.crush");
    public static final SoundEvent ROLLING_STACKS_JAM     = register("block.rolling_stacks.jam");
    public static final SoundEvent SWINGING_FLIGHT_RATTLE = register("block.swinging_flight.rattle");
    public static final SoundEvent SWINGING_FLIGHT_GRIND  = register("block.swinging_flight.grind");
    public static final SoundEvent SWINGING_FLIGHT_SWING  = register("block.swinging_flight.swing");
    public static final SoundEvent SWINGING_FLIGHT_LOCK   = register("block.swinging_flight.lock");
    public static final SoundEvent WRITHING_WALL_RIPPLE  = register("block.writhing_wall.ripple");
    public static final SoundEvent WRITHING_WALL_SWALLOW = register("block.writhing_wall.swallow");
    public static final SoundEvent WRITHING_WALL_SQUEEZE = register("block.writhing_wall.squeeze");
    public static final SoundEvent WRITHING_WALL_STRIKE  = register("block.writhing_wall.strike");
    public static final SoundEvent WRITHING_WALL_SPIT    = register("block.writhing_wall.spit");
    // The maze's stone answering whoever tunnels through it
    public static final SoundEvent DAEDALUS_WALL_GROAN = register("block.daedalus_wall.groan");
    public static final SoundEvent DAEDALUS_WALL_ROUSE = register("block.daedalus_wall.rouse");
    public static final SoundEvent DAEDALUS_WALL_KNIT  = register("block.daedalus_wall.knit");
    public static final SoundEvent DAEDALUS_WALL_PART  = register("block.daedalus_wall.part");

    // The Daedalus's air, theme by theme, and the chasms between its districts. None borrows a hazard's or a warden's sound, so a warning stays a warning
    public static final Ambience DAEDALUS_ARCHIVE        = ambience("daedalus.archive");
    public static final Ambience DAEDALUS_WARREN         = ambience("daedalus.warren");
    public static final Ambience DAEDALUS_GALLERY        = ambience("daedalus.gallery");
    public static final Ambience DAEDALUS_CISTERN        = ambience("daedalus.cistern");
    public static final Ambience DAEDALUS_STAIRWELL      = ambience("daedalus.stairwell");
    public static final Ambience DAEDALUS_WRITHING       = ambience("daedalus.writhing");
    public static final Ambience DAEDALUS_CHASM          = ambience("daedalus.chasm");
    // The Underway's air, and the hum of a section with power. None borrows a hazard's or a head unit's sound
    public static final Ambience UNDERWAY                = ambience("underway");
    public static final SoundEvent UNDERWAY_CABINET_HUM  = register("block.underway_cabinet.hum");
    public static final SoundEvent UNDERWAY_MACHINE_THROB = register("block.underway_machine.throb");
    // The palatine halls' air, and the swell as a wave of their breath reaches the listener
    public static final Ambience PALATINE                = ambience("palatine");
    public static final SoundEvent PALATINE_BREATH       = register("ambient.palatine.breath");
    public static final SoundEvent PALATINE_SOCKET_KINDLE = register("palatine.socket_kindle");
    /** A lampadarium's dark lamp kindling round a warp shard's bearer, higher and thinner than a socket. */
    public static final SoundEvent PALATINE_LAMP_KINDLE = register("palatine.lamp_kindle");
    /** A confluence's core beating as the drops gather in it. */
    public static final SoundEvent PALATINE_CONFLUENCE_BEAT = register("palatine.confluence_beat");
    /** A disruption pylon the machines left turning, winding down and going out, and a spike driven in. */
    public static final SoundEvent DISRUPTION_PYLON_HUM  = register("block.disruption_pylon.hum");
    public static final SoundEvent DISRUPTION_PYLON_WIND = register("block.disruption_pylon.wind");
    public static final SoundEvent DISRUPTION_PYLON_OUT  = register("block.disruption_pylon.out");
    public static final SoundEvent DISRUPTION_SPIKE_PLANT = register("entity.disruption_spike.plant");

    // An Abyss Well: its mirror waking, an astra lit, the constellation held, the mirror breaking, its portal; and the halls' gate parting for whoever came by one
    public static final SoundEvent ABYSS_WELL_FORM  = register("block.abyss_well.form");
    public static final SoundEvent ABYSS_WELL_STIR  = register("block.abyss_well.stir");
    public static final SoundEvent ABYSS_WELL_HUM   = register("block.abyss_well.hum");
    public static final SoundEvent ABYSS_WELL_ASTRA = register("block.abyss_well.astra");
    public static final SoundEvent ABYSS_WELL_FOUND = register("block.abyss_well.found");
    public static final SoundEvent ABYSS_WELL_CRACK = register("block.abyss_well.crack");
    public static final SoundEvent ABYSS_WELL_OPEN  = register("block.abyss_well.open");
    public static final SoundEvent ABYSS_WELL_PASS  = register("block.abyss_well.pass");
    public static final SoundEvent ABYSS_WELL_SHUT  = register("block.abyss_well.shut");
    public static final SoundEvent ABYSS_WELL_FAIL  = register("block.abyss_well.fail");

    // A nursery: its ring closing and coming apart, its lance's beam, and the star under it hung, lit, fed and choked
    public static final SoundEvent NURSERY_FORMS          = register("block.nursery.form");
    public static final SoundEvent NURSERY_FAILS          = register("block.nursery.fail");
    public static final SoundEvent KINDLING_LANCE_HUM     = register("block.kindling_lance.hum");
    public static final SoundEvent KINDLING_LANCE_FIRES   = register("block.kindling_lance.fire");
    public static final SoundEvent KINDLING_LANCE_FALTERS = register("block.kindling_lance.falter");
    public static final SoundEvent STAR_SEEDED            = register("block.nursery.seed");
    public static final SoundEvent STAR_KINDLED           = register("block.nursery.kindle");
    public static final SoundEvent STAR_SWALLOWS          = register("block.nursery.swallow");
    public static final SoundEvent STAR_FLARES            = register("block.nursery.flare");
    public static final SoundEvent STAR_LINKED            = register("block.nursery.link");
    // A lit star heard now and then, by its voice: even, raging or serene; then as it is fed, as it is about to flare, and as it takes to being fed again
    public static final SoundEvent STAR_BURNS             = register("block.nursery.burn");
    public static final SoundEvent STAR_SEETHES           = register("block.nursery.seethe");
    public static final SoundEvent STAR_SINGS             = register("block.nursery.sing");
    public static final SoundEvent STAR_FED               = register("block.nursery.feed");
    public static final SoundEvent STAR_TREMBLES          = register("block.nursery.tremble");
    public static final SoundEvent STAR_SETTLES           = register("block.nursery.settle");
    // Stellar Fangs: one rising by the staff, leaving it, striking, and going out before it left
    public static final SoundEvent STELLAR_FANG_RISES     = register("entity.stellar_fang.rise");
    public static final SoundEvent STELLAR_FANG_LEAVES    = register("entity.stellar_fang.leave");
    public static final SoundEvent STELLAR_FANG_STRIKES   = register("entity.stellar_fang.strike");
    public static final SoundEvent STELLAR_FANG_GUTTERS   = register("entity.stellar_fang.gutter");
    // Furious Sun Mouth: opening, each jerk it tears by, bursting out, pouring and searing what it lands on, over and over, shutting, and shut early
    public static final SoundEvent SUN_MOUTH_OPENS        = register("entity.sun_mouth.open");
    public static final SoundEvent SUN_MOUTH_TEARS        = register("entity.sun_mouth.tear");
    public static final SoundEvent SUN_MOUTH_BURSTS       = register("entity.sun_mouth.burst");
    public static final SoundEvent SUN_MOUTH_SEARS        = register("entity.sun_mouth.sear");
    public static final SoundEvent SUN_MOUTH_POURS        = register("entity.sun_mouth.pour");
    public static final SoundEvent SUN_MOUTH_SHUTS        = register("entity.sun_mouth.shut");
    public static final SoundEvent SUN_MOUTH_BREAKS       = register("entity.sun_mouth.break");
    /** An Accretion Ring closing over a Void Altar, and coming apart. */
    public static final SoundEvent ACCRETION_RING_FORM = register("block.accretion_ring.form");
    public static final SoundEvent ACCRETION_RING_PART = register("block.accretion_ring.part");
    /** A sealed door parting for a warp shard, and shutting. */
    public static final SoundEvent SEAT_GATE_PART = register("palatine.seat_gate_part");
    public static final SoundEvent SEAT_GATE_SHUT = register("palatine.seat_gate_shut");
    public static final SoundEvent PALATINE_GATE_PART = register("palatine.gate_part");
    public static final SoundEvent PALATINE_GATE_SHUT = register("palatine.gate_shut");
    /** Going through the dark in a door between a descent and the forge. */
    public static final SoundEvent PALATINE_PASSAGE = register("palatine.passage");

    // A rite at the Void Altar, low and breathing; the second of a pair is layered under the first and has no subtitle of its own
    public static final SoundEvent ALTAR_IGNITE          = register("block.void_altar.ignite");
    public static final SoundEvent ALTAR_HUM             = register("block.void_altar.hum");
    public static final SoundEvent ALTAR_DRAW            = register("block.void_altar.draw");
    public static final SoundEvent ALTAR_SWALLOW         = register("block.void_altar.swallow");
    public static final SoundEvent ALTAR_SWALLOW_GLINT   = register("block.void_altar.swallow_glint");
    public static final SoundEvent ALTAR_DRINK           = register("block.void_altar.drink");
    public static final SoundEvent ALTAR_DRAIN           = register("block.void_altar.drain");
    public static final SoundEvent ALTAR_DRAIN_SOUL      = register("block.void_altar.drain_soul");
    public static final SoundEvent ALTAR_COMPLETE        = register("block.void_altar.complete");
    public static final SoundEvent ALTAR_COMPLETE_RING   = register("block.void_altar.complete_ring");
    public static final SoundEvent ALTAR_INFUSE          = register("block.void_altar.infuse");
    public static final SoundEvent ALTAR_CLOSE           = register("block.void_altar.close");
    public static final SoundEvent ALTAR_FAIL            = register("block.void_altar.fail");

    // The Shatter Forge, of beams, crystal and metal
    public static final SoundEvent FORGE_CHARGE          = register("block.shatter_forge.charge");
    public static final SoundEvent FORGE_RUNE            = register("block.shatter_forge.rune");
    public static final SoundEvent FORGE_HEARTBEAT       = register("block.shatter_forge.heartbeat");
    public static final SoundEvent FORGE_HUM             = register("block.shatter_forge.hum");
    public static final SoundEvent FORGE_CRACKLE         = register("block.shatter_forge.crackle");
    // Gear a failed reactor's pulse stalled, shorting out on its wearer
    public static final SoundEvent VOID_STALL_CRACKLE    = register("entity.player.void_stall.crackle");
    public static final SoundEvent FORGE_SHATTER         = register("block.shatter_forge.shatter");
    public static final SoundEvent FORGE_SHATTER_SHARDS  = register("block.shatter_forge.shatter_shards");
    public static final SoundEvent FORGE_FORGED          = register("block.shatter_forge.forged");
    public static final SoundEvent FORGE_FORGED_RING     = register("block.shatter_forge.forged_ring");
    public static final SoundEvent FORGE_FAIL            = register("block.shatter_forge.fail");

    // The athanor's brew, bubbling and dripping
    public static final SoundEvent ATHANOR_IGNITE        = register("block.athanor.ignite");
    public static final SoundEvent ATHANOR_SIMMER        = register("block.athanor.simmer");
    public static final SoundEvent ATHANOR_BUBBLE        = register("block.athanor.bubble");
    public static final SoundEvent ATHANOR_GATHER        = register("block.athanor.gather");
    public static final SoundEvent ATHANOR_FINISH        = register("block.athanor.finish");
    public static final SoundEvent ATHANOR_FINISH_HISS   = register("block.athanor.finish_hiss");
    public static final SoundEvent ATHANOR_FAIL          = register("block.athanor.fail");

    // The armillary's rings turning while it scans
    public static final SoundEvent ARMILLARY_HUM         = register("block.armillary.hum");

    // A cell case of the Underway cooking off: the rising whine of its tell, then its burst
    public static final SoundEvent UNDERWAY_CELL_WHINE   = register("block.underway_cell.whine");
    public static final SoundEvent UNDERWAY_CELL_BURST   = register("block.underway_cell.burst");
    public static final SoundEvent UNDERWAY_MAIN_HISS    = register("block.underway_main.hiss");
    public static final SoundEvent UNDERWAY_MAIN_TICK    = register("block.underway_main.tick");
    public static final SoundEvent UNDERWAY_MAIN_STRAIN  = register("block.underway_main.strain");
    public static final SoundEvent UNDERWAY_MAIN_SHUDDER = register("block.underway_main.shudder");
    public static final SoundEvent UNDERWAY_MAIN_BURST   = register("block.underway_main.burst");
    public static final SoundEvent UNDERWAY_MAIN_VALVE   = register("block.underway_main.valve");
    public static final SoundEvent UNDERWAY_STEAM        = register("block.underway_main.steam");
    public static final SoundEvent UNDERWAY_SURGE_DOOR_WEEP  = register("block.underway_surge_door.weep");
    public static final SoundEvent UNDERWAY_SURGE_DOOR_GROAN = register("block.underway_surge_door.groan");
    public static final SoundEvent UNDERWAY_SURGE_DOOR_ROAR  = register("block.underway_surge_door.roar");
    public static final SoundEvent UNDERWAY_SURGE            = register("block.underway_surge_door.surge");
    public static final SoundEvent UNDERWAY_SURGE_CRASH      = register("block.underway_surge_door.crash");
    public static final SoundEvent UNDERWAY_SURGE_DRAIN      = register("block.underway_surge_door.drain");
    public static final SoundEvent UNDERWAY_BLAST_GATE_GRIND  = register("block.underway_blast_gate.grind");
    public static final SoundEvent UNDERWAY_BLAST_GATE_STOP   = register("block.underway_blast_gate.stop");
    public static final SoundEvent UNDERWAY_LEVER_FRAME_THROW = register("block.underway_lever_frame.throw");
    public static final SoundEvent UNDERWAY_LEVER_FRAME_JAM   = register("block.underway_lever_frame.jam");
    public static final SoundEvent STOKER_WHISTLE = register("entity.stoker.whistle");
    public static final SoundEvent ARMORED_CONVOY_WHISTLE     = register("entity.armored_convoy.whistle");
    public static final SoundEvent ARMORED_CONVOY_GRIND       = register("entity.armored_convoy.grind");
    public static final SoundEvent ARMORED_CONVOY_BITE        = register("entity.armored_convoy.bite");
    public static final SoundEvent ARMORED_CONVOY_CLANG       = register("entity.armored_convoy.clang");
    public static final SoundEvent ARMORED_CONVOY_ASSEMBLE    = register("entity.armored_convoy.assemble");
    public static final SoundEvent ARMORED_CONVOY_COME_APART  = register("entity.armored_convoy.come_apart");
    public static final SoundEvent STOKER_ROAR    = register("entity.stoker.roar");
    public static final SoundEvent STOKER_EMBERS  = register("entity.stoker.embers");
    public static final SoundEvent STOKER_TROPHY_WHISTLE = register("block.stoker_whistle.shrill");
    public static final SoundEvent MARSHAL_SHUTTER = register("entity.marshal.shutter");
    public static final SoundEvent MARSHAL_ANSWER  = register("entity.marshal.answer");
    public static final SoundEvent MARSHAL_MARK    = register("entity.marshal.mark");
    public static final SoundEvent MARSHAL_CALL    = register("entity.marshal.call");
    public static final SoundEvent MARSHAL_TROPHY_FLASH = register("block.marshal_lamp.flash");
    public static final SoundEvent GUNLAYER_PING   = register("entity.gunlayer.ping");
    public static final SoundEvent GUNLAYER_ECHO   = register("entity.gunlayer.echo");
    public static final SoundEvent GUNLAYER_LAY    = register("entity.gunlayer.lay");
    public static final SoundEvent GUNLAYER_SHOT   = register("entity.gunlayer.shot");
    public static final SoundEvent GUNLAYER_GLANCE = register("entity.gunlayer.glance");
    public static final SoundEvent GUNLAYER_CLUB   = register("entity.gunlayer.club");
    public static final SoundEvent GUNLAYER_TROPHY_TURN = register("block.gunlayer_rangefinder.turn");
    // The Shores' tide of nothing: the swell heard before it rises, and its surf breaking along its front
    public static final SoundEvent SHORES_SWELL          = register("ambient.shores.swell");
    public static final SoundEvent SHORES_SURF           = register("ambient.shores.surf");
    // The Shores' air: wind always, gusts, and the musters' far bells and drums now and then
    public static final SoundEvent SHORES_WIND           = register("ambient.shores.wind");
    public static final SoundEvent SHORES_GUST           = register("ambient.shores.gust");
    public static final SoundEvent SHORES_BELLS          = register("ambient.shores.bells");
    public static final SoundEvent SHORES_DRUMS          = register("ambient.shores.drums");
    // Each dominion's own air over the coast's, from its pilgrim's work, borrowing no hazard's or pilgrim's warning; the sealed dominion has none
    public static final SoundEvent SHORES_WEEPER         = register("ambient.shores.weeper");
    public static final SoundEvent SHORES_FERRYMAN       = register("ambient.shores.ferryman");
    public static final SoundEvent SHORES_LAMPLIGHTER    = register("ambient.shores.lamplighter");
    public static final SoundEvent SHORES_TALLYMAN       = register("ambient.shores.tallyman");
    public static final SoundEvent SHORES_ALMONER        = register("ambient.shores.almoner");
    public static final SoundEvent SHORES_THURIFER       = register("ambient.shores.thurifer");
    public static final SoundEvent SHORES_PRECENTOR      = register("ambient.shores.precentor");
    // The haze over the sea parting on the vision at the Precentor's fall, and closing again
    public static final SoundEvent SHORES_VISION         = register("ambient.shores.vision");
    public static final SoundEvent SHORES_VISION_CLOSE   = register("ambient.shores.vision_close");
    /** Over its table, as a world comes, as it is sent off and as it is given to a portal. */
    public static final SoundEvent ADRIFT_COMES          = register("event.conquest_adrift.comes");
    public static final SoundEvent ADRIFT_LEAVES         = register("event.conquest_adrift.leaves");
    public static final SoundEvent ADRIFT_GIVEN          = register("event.conquest_adrift.given");
    /** Over a war's table, on the land it happens to. */
    public static final SoundEvent CONQUEST_TAKEN        = register("event.conquest_war.taken");
    public static final SoundEvent CONQUEST_LOST         = register("event.conquest_war.lost");
    public static final SoundEvent CONQUEST_FALLEN       = register("event.conquest_war.fallen");
    public static final SoundEvent DOMINION_LENS_LEAN    = register("item.dominion_lens.lean");
    public static final SoundEvent DOMINION_LENS_RISE    = register("item.dominion_lens.rise");
    /** Over a war's table, as its world's champion brings the daylight back and as it goes out with them. */
    public static final SoundEvent CONQUEST_MORNING      = register("event.conquest_morning.breaks");
    public static final SoundEvent CONQUEST_MORNING_OUT  = register("event.conquest_morning.goes_out");
    /** Over its war's table and through its portal, as a world is hauled in. */
    public static final SoundEvent HAUL_THROWN          = register("event.conquest_haul.thrown");
    public static final SoundEvent HAUL_PULL            = register("event.conquest_haul.pull");
    /** The land under a pull, heard with it. */
    public static final SoundEvent HAUL_GROAN           = register("event.conquest_haul.groan");
    public static final SoundEvent HAUL_SLIP            = register("event.conquest_haul.slip");
    public static final SoundEvent HAUL_TIGHTEN         = register("event.conquest_haul.tighten");
    public static final SoundEvent HAUL_GIVE            = register("event.conquest_haul.give");
    public static final SoundEvent HAUL_SHARD           = register("event.conquest_haul.shard");
    public static final SoundEvent CONQUEST_LAST_DIMS   = register("event.conquest_last.dims");
    public static final SoundEvent CONQUEST_LAST_SINKS  = register("event.conquest_last.sinks");
    public static final SoundEvent CONQUEST_LAST_CHORD  = register("event.conquest_last.chord");
    public static final SoundEvent CONQUEST_LAST_BELL   = register("event.conquest_last.bell");
    public static final SoundEvent DAYLIGHT_SET         = register("block.conquest_daylight.set");
    public static final SoundEvent DAYLIGHT_WHOLE       = register("block.conquest_daylight.whole");
    /** Those a landing may fall to are on their way, heard wherever whoever holds it is. */
    public static final SoundEvent CONQUEST_HORN         = register("event.conquest_storm.horn");
    /** Blows struck beyond a conquest portal, and on it once nobody is left there. */
    public static final SoundEvent GATE_FRAY             = register("block.conquest_core.fray");
    public static final SoundEvent GATE_BEATEN           = register("block.conquest_core.beaten");
    /** A Kernacian Core held near the locks of those who made it, louder the nearer. */
    public static final SoundEvent KERNACIAN_CORE_TUG    = register("item.kernacian_core.tug");

    private VoidHeartSounds()
    {
    }

    private static Map<Visitation, SoundEvent> visitationHorns()
    {
        var horns = new EnumMap<Visitation, SoundEvent>(Visitation.class);
        for (var power : Visitation.values())
            horns.put(power, register("event.visitation." + power.getSerializedName()));
        return horns;
    }

    private static Map<Aid, SoundEvent> rites()
    {
        var rites = new EnumMap<Aid, SoundEvent>(Aid.class);
        for (var aid : Aid.values())
            rites.put(aid, register("event.conquest_rite." + aid.name().toLowerCase(Locale.ROOT)));
        return rites;
    }

    /** What is heard over the table as a rite is poured on a land. */
    public static SoundEvent rite(Aid aid)
    {
        return RITES.get(aid);
    }

    public static SoundEvent haul(HaulFold.Cue cue)
    {
        return switch (cue)
        {
            case THROWN -> HAUL_THROWN;
            case PULL -> HAUL_PULL;
            case SLIP -> HAUL_SLIP;
            case TIGHTEN -> HAUL_TIGHTEN;
            case GIVE -> HAUL_GIVE;
        };
    }

    public static SoundEvent visitationHorn(Visitation power)
    {
        return VISITATION_HORNS.get(power);
    }

    public static void register()
    {
        // Touching the class is enough to register the sounds
    }

    private static Ambience ambience(String name)
    {
        var prefix = "ambient." + name + ".";
        return new Ambience(register(prefix + "loop"), register(prefix + "mood"), register(prefix + "additions"));
    }

    /** A patch of a garden bowing behind somebody's back. */
    public static final SoundEvent GLEBE_LEANS = register("block.glebe.leans");

    /** A garden's bud breaking the ground, swelling, and falling as its stem is cut. */
    public static final SoundEvent GARDEN_BUD_BREAKS = register("entity.garden_bud.breaks");
    public static final SoundEvent GARDEN_BUD_SWELLS = register("entity.garden_bud.swells");
    public static final SoundEvent GARDEN_BUD_CUT    = register("entity.garden_bud.cut");
    public static final SoundEvent MONSTRANCE_TEARS    = register("entity.monstrance.tears");
    public static final SoundEvent MONSTRANCE_UNFURLS  = register("entity.monstrance.unfurls");
    public static final SoundEvent MONSTRANCE_LOOKS    = register("entity.monstrance.looks");
    public static final SoundEvent MONSTRANCE_FLINCHES = register("entity.monstrance.flinches");
    /** A Suitor on the wing, shedding its dust, struck and coming apart, and the pod it leads to. */
    public static final SoundEvent SUITOR_FLUTTERS = register("entity.suitor.flutters");
    public static final SoundEvent SUITOR_DUSTS    = register("entity.suitor.dusts");
    public static final SoundEvent SUITOR_STRUCK   = register("entity.suitor.struck");
    public static final SoundEvent SUITOR_FALLS    = register("entity.suitor.falls");
    public static final SoundEvent POD_UNFOLDS     = register("entity.sleeper_pod.unfolds");
    public static final SoundEvent POD_SHUTS       = register("entity.sleeper_pod.shuts");
    public static final SoundEvent POD_STRUCK      = register("entity.sleeper_pod.struck");
    public static final SoundEvent POD_PARTS       = register("entity.sleeper_pod.parts");

    /** What a strain walking a creature in its sleep sounds like: wood and leaf, never its host's voice. */
    public static final SoundEvent CHANGELING_AMBIENT = register("entity.changeling.ambient");
    public static final SoundEvent CHANGELING_ROUSE   = register("entity.changeling.rouse");
    public static final SoundEvent CHANGELING_STRIKE  = register("entity.changeling.strike");
    public static final SoundEvent CHANGELING_KNEEL   = register("entity.changeling.kneel");
    public static final SoundEvent CHANGELING_CUT     = register("entity.changeling.cut");

    /** An Espalier: old wood bent and let go, its root feet set down, and its fall. */
    public static final SoundEvent ESPALIER_RISES   = register("entity.espalier.rises");
    public static final SoundEvent ESPALIER_STEPS   = register("entity.espalier.steps");
    public static final SoundEvent ESPALIER_DRAWS   = register("entity.espalier.draws");
    public static final SoundEvent ESPALIER_STRIKES = register("entity.espalier.strikes");
    public static final SoundEvent ESPALIER_STRUCK  = register("entity.espalier.struck");
    public static final SoundEvent ESPALIER_FALLS   = register("entity.espalier.falls");

    /** A Nuncio: how it goes about, its eggs and what gets up out of them, its hands, and its fall. */
    public static final SoundEvent NUNCIO_COMES      = register("entity.nuncio.comes");
    public static final SoundEvent NUNCIO_AMBIENT    = register("entity.nuncio.ambient");
    public static final SoundEvent NUNCIO_DRAGS      = register("entity.nuncio.drags");
    public static final SoundEvent NUNCIO_STRUCK     = register("entity.nuncio.struck");
    public static final SoundEvent NUNCIO_LAYS       = register("entity.nuncio.lays");
    public static final SoundEvent NUNCIO_RAISES     = register("entity.nuncio.raises");
    public static final SoundEvent NUNCIO_GIVES      = register("entity.nuncio.gives");
    public static final SoundEvent NUNCIO_BOWS       = register("entity.nuncio.bows");
    public static final SoundEvent NUNCIO_PARTS      = register("entity.nuncio.parts");
    public static final SoundEvent NUNCIO_HATCHES    = register("entity.nuncio.hatches");
    public static final SoundEvent NUNCIO_EGG_BREAKS = register("entity.nuncio.egg_breaks");
    public static final SoundEvent NUNCIO_CRUMBLES   = register("entity.nuncio.crumbles");
    public static final SoundEvent NUNCIO_BLESSES    = register("entity.nuncio.blesses");
    public static final SoundEvent NUNCIO_BLESSED    = register("entity.nuncio.blessed");
    public static final SoundEvent NUNCIO_SPREADS    = register("entity.nuncio.spreads");
    public static final SoundEvent NUNCIO_CLAPS      = register("entity.nuncio.claps");
    public static final SoundEvent NUNCIO_LOBS       = register("entity.nuncio.lobs");
    public static final SoundEvent NUNCIO_FALLS      = register("entity.nuncio.falls");

    /** A runner setting out, creeping on, struck and cut through, and the flower of the daughter garden it ends in rooting, struck, peeled, going flat, snapping shut and drying. */
    public static final SoundEvent RUNNER_THROWS      = register("entity.runner.throws");
    public static final SoundEvent RUNNER_CREEPS      = register("entity.runner.creeps");
    public static final SoundEvent RUNNER_STRUCK      = register("entity.runner.struck");
    public static final SoundEvent RUNNER_CUT         = register("entity.runner.cut");
    public static final SoundEvent DAUGHTER_ROOTS     = register("entity.daughter_flower.roots");
    public static final SoundEvent DAUGHTER_STRUCK    = register("entity.daughter_flower.struck");
    public static final SoundEvent DAUGHTER_PEELS     = register("entity.daughter_flower.peels");
    public static final SoundEvent DAUGHTER_FLATTENS  = register("entity.daughter_flower.flattens");
    public static final SoundEvent DAUGHTER_SNAPS     = register("entity.daughter_flower.snaps");
    public static final SoundEvent DAUGHTER_FALLS     = register("entity.daughter_flower.falls");

    /** A Barren graft: bound into a stem, beaten at, taken for good and coming off. */
    public static final SoundEvent BARREN_GRAFT_SET    = register("entity.barren_graft.set");
    public static final SoundEvent BARREN_GRAFT_STRUCK = register("entity.barren_graft.struck");
    public static final SoundEvent BARREN_GRAFT_TAKES  = register("entity.barren_graft.takes");
    public static final SoundEvent BARREN_GRAFT_LOST   = register("entity.barren_graft.lost");

    /** A Monstrance as it is closed: its wound knitting a stretch at a time and shut, its petals letting go, its stem drying and falling apart, and its Verdure turning. */
    public static final SoundEvent MONSTRANCE_KNITS    = register("entity.monstrance.knits");
    public static final SoundEvent MONSTRANCE_SHUTS    = register("entity.monstrance.shuts");
    public static final SoundEvent MONSTRANCE_SHEDS    = register("entity.monstrance.sheds");
    public static final SoundEvent MONSTRANCE_DRIES    = register("entity.monstrance.dries");
    public static final SoundEvent MONSTRANCE_CRUMBLES = register("entity.monstrance.crumbles");
    public static final SoundEvent VERDURE_TURNS       = register("block.verdure.turns");

    /** A body coming apart into smoke, the smoke rushing by, and the body gathering out of it. */
    public static final SoundEvent SHADOW_FLESH_DISSOLVE = register("entity.shadow_flesh.dissolve");
    public static final SoundEvent SHADOW_FLESH_RUSH     = register("entity.shadow_flesh.rush");
    public static final SoundEvent SHADOW_FLESH_GATHER   = register("entity.shadow_flesh.gather");

    /** A hand coming off its wrist for good, one coming out of its stain or sent off, and one going back. */
    public static final SoundEvent FAR_HAND_TAKEN = register("entity.far_hand.taken");
    public static final SoundEvent FAR_HAND_OUT   = register("entity.far_hand.out");
    public static final SoundEvent FAR_HAND_BACK  = register("entity.far_hand.back");

    public static final SoundEvent SHED_SKIN_TAKEN  = register("entity.shed_skin.taken");
    public static final SoundEvent SHED_SKIN_OUT    = register("entity.shed_skin.out");
    public static final SoundEvent SHED_SKIN_BACK   = register("entity.shed_skin.back");
    public static final SoundEvent SHED_SKIN_COLD   = register("entity.shed_skin.cold");
    public static final SoundEvent SHED_SKIN_GROWN  = register("entity.shed_skin.grown");
    public static final SoundEvent SHED_SKIN_STRUCK = register("entity.shed_skin.struck");
    public static final SoundEvent SHED_SKIN_TORN   = register("entity.shed_skin.torn");

    /** Splinters taking their place behind a head, a creature going down on its knees, and a crowd of them getting up. */
    public static final SoundEvent BEARING_TAKEN  = register("entity.bearing.taken");
    public static final SoundEvent BEARING_KNEELS = register("entity.bearing.kneels");
    public static final SoundEvent BEARING_ROUSED = register("entity.bearing.roused");

    public static final SoundEvent UNFINISHED_FLESH_TAKEN   = register("entity.unfinished_flesh.taken");
    public static final SoundEvent UNFINISHED_FLESH_WITHERS = register("entity.unfinished_flesh.withers");
    public static final SoundEvent UNFINISHED_FLESH_GROWS   = register("entity.unfinished_flesh.grows");
    public static final SoundEvent UNFINISHED_FLESH_CLIMBS  = register("entity.unfinished_flesh.climbs");
    public static final SoundEvent UNFINISHED_FLESH_CHARGES = register("entity.unfinished_flesh.charges");
    public static final SoundEvent UNFINISHED_FLESH_GORES   = register("entity.unfinished_flesh.gores");
    public static final SoundEvent UNFINISHED_FLESH_SPITS   = register("entity.unfinished_flesh.spits");
    public static final SoundEvent UNFINISHED_FLESH_PRICKS  = register("entity.unfinished_flesh.pricks");

    /** What a Kernacian Scorpion sounds like, all of it machinery. */
    public static final SoundEvent SCORPION_STEP           = register("entity.kernacian_scorpion.step");
    public static final SoundEvent SCORPION_HURT           = register("entity.kernacian_scorpion.hurt");
    public static final SoundEvent SCORPION_POUNCE         = register("entity.kernacian_scorpion.pounce");
    public static final SoundEvent SCORPION_DARK           = register("entity.kernacian_scorpion.dark");
    public static final SoundEvent SCORPION_VANISH         = register("entity.kernacian_scorpion.vanish");
    public static final SoundEvent SCORPION_FOLD           = register("entity.kernacian_scorpion.fold");
    public static final SoundEvent SCORPION_UNFOLD         = register("entity.kernacian_scorpion.unfold");
    public static final SoundEvent SCORPION_FOLDED         = register("entity.kernacian_scorpion.folded");
    public static final SoundEvent SCORPION_CELL           = register("entity.kernacian_scorpion.cell");
    public static final SoundEvent SCORPION_FED            = register("entity.kernacian_scorpion.fed");
    public static final SoundEvent SCORPION_GUARD          = register("entity.kernacian_scorpion.guard");
    public static final SoundEvent SCORPION_PARRY          = register("entity.kernacian_scorpion.parry");
    public static final SoundEvent SCORPION_SNAP           = register("entity.kernacian_scorpion.snap");
    public static final SoundEvent SCORPION_PINCH          = register("entity.kernacian_scorpion.pinch");
    public static final SoundEvent SCORPION_GRIP           = register("entity.kernacian_scorpion.grip");
    public static final SoundEvent SCORPION_RELEASE        = register("entity.kernacian_scorpion.release");
    public static final SoundEvent SCORPION_COCK           = register("entity.kernacian_scorpion.cock");
    public static final SoundEvent SCORPION_STING          = register("entity.kernacian_scorpion.sting");
    public static final SoundEvent SCORPION_PIERCE         = register("entity.kernacian_scorpion.pierce");
    public static final SoundEvent SCORPION_GLANCE         = register("entity.kernacian_scorpion.glance");
    public static final SoundEvent SCORPION_CHARGE         = register("entity.kernacian_scorpion.charge");
    public static final SoundEvent SCORPION_LANCE          = register("entity.kernacian_scorpion.lance");
    public static final SoundEvent SCORPION_DOCK_CALL      = register("block.scorpion_dock.call");
    public static final SoundEvent FOLDED_SCORPION_CRUMBLE = register("item.folded_scorpion.crumble");

    private static MobSounds mob(String name)
    {
        var prefix = "entity." + name + ".";
        return new MobSounds(register(prefix + "ambient"), register(prefix + "hurt"), register(prefix + "death"), register(prefix + "step"));
    }

    private static SoundEvent register(String name)
    {
        var id = Identifier.fromNamespaceAndPath(MODID, name);
        return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
    }
}
