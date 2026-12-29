package net.voxelindustry.voidheart.client.model.mob;

import net.voxelindustry.voidheart.client.model.armor.VoidArmorModel;
import net.voxelindustry.voidheart.common.content.shores.army.TakenOrigin;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.voxelindustry.voidheart.client.render.overgrowth.ChangelingBudModel;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.voxelindustry.voidheart.client.model.abomination.AbominationBodyPlan;
import net.voxelindustry.voidheart.client.model.abomination.AbominationModel;
import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;
import net.voxelindustry.voidheart.common.content.abomination.AbominationPart;
import net.voxelindustry.voidheart.common.content.abomination.BloodTier;
import net.voxelindustry.voidheart.common.content.abomination.BodyShape;
import net.voxelindustry.voidheart.common.content.abomination.Calling;
import net.voxelindustry.voidheart.common.content.abomination.FrameForm;
import net.voxelindustry.voidheart.common.content.abomination.FrameSize;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Mob models draw with vanilla's entity cutout, which since 26.3 culls no faces. A flat box then shows both of its faces in one plane, and two boxes showing
 * a face in the same plane both draw there, so either fights for depth. A see-through texel on a closed box shows its far faces from inside, which reads as
 * the box turned inside out.
 * <p>
 * Models are checked in their rest pose, so faces of parts that only meet while still count too: a mob standing idle stays near that pose.
 */
class MobModelGeometryTest
{
    private static final Path TEXTURES = Path.of("src/main/resources/assets/voidheart/textures/entity");
    // The cutout pipeline drops texels below this alpha
    private static final int CUTOUT_ALPHA = 26;
    // In blocks: a face nearer than this to another one fights it
    private static final float COPLANAR = 1e-4F;
    // In blocks: how far out from a face a point is tested for lying inside another box
    private static final float PROBE = 1e-3F;
    private static final int SAMPLES = 8;
    // Off the middle of each cell, so that no sample lands on another box's edge where it can't tell which side it is on
    private static final float CELL_OFFSET = 0.5137F;

    private record Model(String name, Supplier<LayerDefinition> layer, String texture) {}

    private static final List<Model> MODELS = java.util.stream.Stream.concat(java.util.stream.Stream.of(
            new Model("changeling_collar", () -> changelingPieces("cup", "eye", "lid", "petal"), "overgrowth/changeling_bud"),
            new Model("changeling_cup", () -> changelingPieces("collar", "lid", "petal"), "overgrowth/changeling_bud"),
            new Model("changeling_lid", () -> changelingPieces("collar", "cup", "eye", "petal"), "overgrowth/changeling_bud"),
            new Model("changeling_petal", () -> changelingPieces("collar", "cup", "eye", "lid"), "overgrowth/changeling_bud"),
            new Model("arcane_eye", ArcaneEyeModel::createBodyLayer, "arcane_eye"),
            new Model("kernacian_scorpion", KernacianScorpionModel::createBodyLayer, "kernacian_scorpion"),
            new Model("pallbearer", PallbearerModel::createBodyLayer, "palatine/pallbearer"),
            new Model("verger", VergerModel::createBodyLayer, "palatine/verger"),
            new Model("nightjar", NightjarModel::createBodyLayer, "palatine/nightjar"),
            new Model("footman", FootmanModel::createBodyLayer, "palatine/footman"),
            new Model("footman_mask", FootmanMaskModel::createBodyLayer, "palatine/footman_mask"),
            new Model("gisant", GisantModel::createBodyLayer, "palatine/gisant"),
            new Model("forge_master", ForgeMasterModel::createBodyLayer, "palatine/forge_master"),
            new Model("forge_master_hammer", ForgeMasterModel::createHammerLayer, "palatine/forge_master"),
            new Model("high_seneschal", HighSeneschalModel::createBodyLayer, "palatine/high_seneschal"),
            new Model("high_seneschal_staff", HighSeneschalModel::createStaffLayer, "palatine/high_seneschal"),
            new Model("handmaiden", HandmaidenModel::createBodyLayer, "palatine/handmaiden"),
            new Model("stone_hands", StoneHandsModel::createBodyLayer, "palatine/handmaiden"),
            new Model("gorger", GorgerModel::createBodyLayer, "gorger"),
            new Model("jormungandr", JormungandrModel::createBodyLayer, "jormungandr"),
            new Model("jormungandr_segment", WormSegmentModel::createBodyLayer, "jormungandr"),
            new Model("jormungandr_heart", JormungandrHeartModel::createBodyLayer, "jormungandr_heart"),
            new Model("maw_gate", MawGateModel::createBodyLayer, "jormungandr"),
            new Model("devouring_maw", DevouringMawModel::createBodyLayer, "gorger"),
            // Its sac is drawn see-through over this core, so only the core is a cutout
            new Model("breach_cocoon_core", CocoonModel::createCoreLayer, "breach_cocoon_core"),
            new Model("barnacle_growth", BarnacleGrowthModel::createBodyLayer, "barnacle_growth"),
            new Model("centurion", CenturionModel::createBodyLayer, "centurion"),
            new Model("corrupted_barnacle", CorruptedBarnacleModel::createBodyLayer, "corrupted_barnacle"),
            new Model("corrupted_crab", CorruptedCrabModel::createBodyLayer, "corrupted_crab"),
            new Model("eye_maw", EyeMawModel::createSmallLayer, "eye_maw"),
            new Model("large_eye_maw", EyeMawModel::createLargeLayer, "large_eye_maw"),
            new Model("fallen_bishop", FallenBishopModel::createBodyLayer, "fallen_bishop"),
            new Model("fallen_elder", FallenElderModel::createBodyLayer, "fallen_elder"),
            new Model("fallen_novice", FallenModel::createNoviceLayer, "fallen_novice"),
            new Model("fallen_adept", FallenModel::createAdeptLayer, "fallen_adept"),
            new Model("fallen_guard", () -> FallenSoldierModel.createLayer(FallenSoldierModel.Rank.GUARD), "keep/fallen_guard"),
            new Model("fallen_hallebardier", () -> FallenSoldierModel.createLayer(FallenSoldierModel.Rank.HALLEBARDIER), "keep/fallen_hallebardier"),
            new Model("fallen_knight", () -> FallenSoldierModel.createLayer(FallenSoldierModel.Rank.KNIGHT), "keep/fallen_knight"),
            new Model("apostle", ApostleModel::createBodyLayer, "keep/apostle"),
            new Model("keep_ballista", KeepBallistaModel::createLayer, "keep/keep_ballista"),
            new Model("keep_turret", KeepTurretModel::createLayer, "keep/keep_turret"),
            new Model("wyvern", WyvernModel::createBodyLayer, "keep/wyvern"),
            new Model("ballista_bolt", net.voxelindustry.voidheart.client.render.mob.BallistaBoltRender::createLayer, "keep/keep_ballista"),
            new Model("keep_siege_ram", KeepSiegeRamModel::createLayer, "keep/keep_siege_ram"),
            new Model("sapper_charge", SapperChargeModel::createLayer, "keep/sapper_charge"),
            new Model("automaton", AutomatonModel::createBodyLayer, "automaton"),
            new Model("mantlet", MantletModel::createBodyLayer, "mantlet"),
            new Model("ram_cart", RamCartModel::createBodyLayer, "ram_cart"),
            new Model("sapper", SapperModel::createBodyLayer, "sapper"),
            new Model("fitter", FitterModel::createBodyLayer, "fitter"),
            new Model("stoker", StokerModel::createBodyLayer, "stoker"),
            new Model("marshal", MarshalModel::createBodyLayer, "marshal"),
            new Model("gunlayer", GunlayerModel::createBodyLayer, "gunlayer"),
            new Model("armored_convoy_head", ArmoredConvoyModel::createHeadLayer, "armored_convoy"),
            new Model("armored_convoy_car", ArmoredConvoyModel::createCarLayer, "armored_convoy"),
            new Model("kernacian_dragoon", KernacianDragoonModel::createBodyLayer, "kernacian_dragoon"),
            new Model("ingrown", IngrownModel::createBodyLayer, "ingrown"),
            new Model("conductor", ConductorModel::createBodyLayer, "conductor"),
            new Model("crier", CrierModel::createBodyLayer, "crier"),
            new Model("diver", DiverModel::createBodyLayer, "diver"),
            new Model("registrar", RegistrarModel::createBodyLayer, "registrar"),
            new Model("pendulum", PendulumModel::createBodyLayer, "pendulum"),
            new Model("pendulum_winch", PendulumModel::createWinchLayer, "pendulum"),
            new Model("kernacian_mess", net.voxelindustry.voidheart.client.render.atelier.KernacianMessModel::createBodyLayer, "kernacian_mess"),
            new Model("atelier_gun", net.voxelindustry.voidheart.client.render.atelier.AtelierGunModel::createBodyLayer, "kernacian_mess"),
            new Model("legionary", LegionaryModel::createBodyLayer, "legionary"),
            new Model("malignant_boulder", MalignantBoulderModel::createBodyLayer, "malignant_boulder"),
            new Model("marionette_soldier", MarionetteSoldierModel::createBodyLayer, "marionette_soldier"),
            new Model("marionette_dancer", MarionetteDancerModel::createBodyLayer, "marionette_dancer"),
            new Model("marionette_jester", MarionetteJesterModel::createBodyLayer, "marionette_jester"),
            new Model("stalking_wraith", StalkingWraithModel::createBodyLayer, "stalking_wraith"),
            new Model("stalking_wraith_mouth", StalkingWraithMouthModel::createMouthLayer, "stalking_wraith"),
            new Model("treant", TreantModel::createBodyLayer, "treant"),
            new Model("foreman", ForemanModel::createBodyLayer, "foreman"),
            new Model("seneschal", SeneschalModel::createBodyLayer, "seneschal"),
            new Model("aurochs", AurochsModel::createBodyLayer, "aurochs"),
            new Model("penitent", PenitentModel::createBodyLayer, "penitent"),
            new Model("sandclad", SandcladModel::createBodyLayer, "sandclad"),
            new Model("peacock", PeacockModel::createBodyLayer, "peacock"),
            new Model("understudy", UnderstudyModel::createBodyLayer, "understudy"),
            new Model("cantor", CantorModel::createBodyLayer, "cantor"),
            new Model("undertow", UndertowModel::createBodyLayer, "undertow"),
            new Model("cap_mother", CapMotherModel::createBodyLayer, "cap_mother"),
            new Model("cap_sprout", CapSproutModel::createBodyLayer, "cap_sprout"),
            new Model("gaping_bait", GapingBaitModel::createBodyLayer, "gaping_bait"),
            // Its bell is drawn see-through over this heart, so only the heart is a cutout
            new Model("colony_bell", ColonyBellModel::createBodyLayer, "colony_bell"),
            new Model("lammergeier", LammergeierModel::createBodyLayer, "lammergeier"),
            new Model("taken_axe", () -> TakenModel.createLayer(TakenOrigin.Weapon.AXE), "taken/overworld"),
            new Model("taken_pitchfork", () -> TakenModel.createLayer(TakenOrigin.Weapon.PITCHFORK), "taken/overworld"),
            new Model("taken_blade", () -> TakenModel.createLayer(TakenOrigin.Weapon.BLADE), "taken/overworld"),
            new Model("taken_glaive", () -> TakenModel.createLayer(TakenOrigin.Weapon.GLAIVE), "taken/overworld"),
            new Model("captive", CaptiveModel::createLayer, "taken/overworld"),
            new Model("herald", HeraldModel::createLayer, "shores/herald"),
            new Model("standard", StandardModel::createLayer, "shores/standard"),
            new Model("rune_banner", RuneBannerModel::createLayer, "shores/standard"),
            new Model("novice", NoviceModel::createLayer, "shores/novice"),
            new Model("wreck_engine", WreckEngineModel::createLayer, "shores/wreck_engine"),
            new Model("gleaner", GleanerModel::createLayer, "shores/gleaner"),
            new Model("backwash", BackwashModel::createLayer, "shores/backwash"),
            new Model("wreckbound", WreckboundModel::createLayer, "shores/wreckbound/overworld"),
            new Model("unraised_husk", UnraisedHuskModel::createLayer, "shores/unraised_husk"),
            new Model("sealed_apparatus", net.voxelindustry.voidheart.client.render.shores.SealedApparatusModel::createLayer, "shores/sealed_apparatus"),
            new Model("felled_hulk", net.voxelindustry.voidheart.client.render.atelier.FelledMessModel::createHulkLayer, "shores/felled_mess"),
            new Model("void_ghoul", VoidGhoulModel::createBodyLayer, "void_ghoul"),
            new Model("void_skeleton", VoidSkeletonModel::createBodyLayer, "void_skeleton"),
            new Model("wraith", WraithModel::createBodyLayer, "wraith"),
            new Model("wraith_scarab", WraithScarabModel::createBodyLayer, "wraith_scarab"),
            new Model("wraith_beast", WraithBeastModel::createBodyLayer, "wraith_beast"),
            new Model("dullahan", DullahanModel::createBodyLayer, "dullahan"),
            new Model("lesser_shoggoth", LesserShoggothModel::createBodyLayer, "lesser_shoggoth"),
            new Model("vile_flesh_mass", VileFleshMassModel::createBodyLayer, "vile_flesh_mass"),
            new Model("glutton", GluttonModel::createBodyLayer, "glutton"),
            new Model("gyre", GyreModel::createBodyLayer, "gyre"),
            new Model("votary", VotaryModel::createBodyLayer, "votary"),
            new Model("usher", UsherModel::createBodyLayer, "usher"),
            new Model("void_armor", VoidArmorModel::createLayer, "void_armor"),
            new Model("void_armor_open", VoidArmorModel::createOpenLayer, "void_armor")), kits()).toList();

    // Openings drawn on purpose, where seeing the far side through a gap is the look: ragged edges, notched crests, a ribcage, open hoods and hems
    private static final Set<String> OPENINGS = Set.of(
            "centurion /head#5", "legionary /head#5",
            "fallen_novice /torso#2", "fallen_adept /torso#2", "fallen_adept /torso#3",
            "fallen_bishop /head#5", "fallen_elder /head#5", "fallen_bishop /left_arm#0", "fallen_bishop /right_arm#0", "apostle /left_arm#0", "apostle /right_arm#0",
            "void_skeleton /body#0", "void_skeleton /head#0",
            "wraith /head#1", "wraith /head#3", "wraith /skirt#0", "wraith /torso#1",
            "unraised_husk /head/hat#0");

    /**
     * The Abominations' bodies are laid out from a seed, so a spread of sizes, forms, parts and seeds stands for them.
     */
    private static java.util.stream.Stream<Model> kits()
    {
        var kits = new ArrayList<Model>();
        var partSets = List.of(List.<AbominationPart>of(), List.of(AbominationPart.LEGS), List.of(AbominationPart.CLAWS, AbominationPart.MAW),
                List.of(AbominationPart.LEGS, AbominationPart.CLAWS, AbominationPart.MAW), List.of(AbominationPart.POUCH),
                List.of(AbominationPart.ARMS), List.of(AbominationPart.POUCH, AbominationPart.ARMS, AbominationPart.MAW),
                List.of(AbominationPart.LEGS, AbominationPart.CLAWS, AbominationPart.POUCH, AbominationPart.ARMS),
                List.of(AbominationPart.WINGS), List.of(AbominationPart.FINS, AbominationPart.HOOKED_LEGS),
                List.of(AbominationPart.SADDLE_BACK, AbominationPart.WINGS, AbominationPart.POUCH),
                List.of(AbominationPart.SADDLE_BACK, AbominationPart.FINS, AbominationPart.HOOKED_LEGS, AbominationPart.CLAWS),
                List.of(AbominationPart.WINGS, AbominationPart.FINS, AbominationPart.ARMS, AbominationPart.LEGS, AbominationPart.MAW),
                List.of(AbominationPart.HORNS, AbominationPart.EYES, AbominationPart.EARS),
                List.of(AbominationPart.SPINES, AbominationPart.CARAPACE, AbominationPart.SPIT),
                List.of(AbominationPart.HORNS, AbominationPart.SPINES, AbominationPart.SPIT, AbominationPart.EYES, AbominationPart.EARS,
                        AbominationPart.CARAPACE, AbominationPart.MAW),
                List.of(AbominationPart.SADDLE_BACK, AbominationPart.CARAPACE, AbominationPart.SPINES, AbominationPart.WINGS, AbominationPart.POUCH));
        for (var size : FrameSize.values())
            for (var form : FrameForm.values())
                for (int seed = 0; seed < partSets.size() * 3; seed++)
                {
                    var design = new AbominationDesign(size, form, BloodTier.MAKER, partSets.get(seed % partSets.size()), Set.of(), Calling.COMPANION,
                            seed * 7919L + size.ordinal() * 31 + form.index());
                    var plan = AbominationBodyPlan.of(design);
                    kits.add(new Model("abomination_%s_%s_%d".formatted(size.getSerializedName(), form.getSerializedName(), seed),
                            () -> AbominationModel.layer(plan), "abomination/" + form.getSerializedName()));
                }
        // A graft's growth of each habit, checked with the body under it, on every size and many seeds
        var grafts = List.of(net.voxelindustry.voidheart.common.content.glebe.Allele.CARPET, net.voxelindustry.voidheart.common.content.glebe.Allele.CREEPER,
                net.voxelindustry.voidheart.common.content.glebe.Allele.STALK, net.voxelindustry.voidheart.common.content.glebe.Allele.CANOPY);
        var graftSets = List.of(List.of(AbominationPart.GRAFT), List.of(AbominationPart.GRAFT, AbominationPart.SADDLE_BACK, AbominationPart.SPINES),
                List.of(AbominationPart.GRAFT, AbominationPart.CARAPACE, AbominationPart.HORNS, AbominationPart.EARS),
                List.of(AbominationPart.GRAFT, AbominationPart.FINS, AbominationPart.WINGS, AbominationPart.POUCH));
        for (var size : FrameSize.values())
            for (var habit : grafts)
                for (int seed = 0; seed < graftSets.size() * 3; seed++)
                {
                    var strain = net.voxelindustry.voidheart.common.content.glebe.Genome.pure(habit, net.voxelindustry.voidheart.common.content.glebe.Allele.RUNNER,
                            net.voxelindustry.voidheart.common.content.glebe.Allele.LIGHT, net.voxelindustry.voidheart.common.content.glebe.Allele.NOTHING,
                            net.voxelindustry.voidheart.common.content.glebe.Allele.INERT, net.voxelindustry.voidheart.common.content.glebe.Allele.YIELDS,
                            net.voxelindustry.voidheart.common.content.glebe.Allele.FIXED);
                    var design = new AbominationDesign(size, FrameForm.EARTH, BloodTier.MAKER, graftSets.get(seed % graftSets.size()), Set.of(), Calling.COMPANION,
                            seed * 6007L + size.ordinal() * 13 + habit.index(), strain);
                    var plan = AbominationBodyPlan.of(design);
                    kits.add(new Model("abomination_graft_%s_%s_%d".formatted(size.getSerializedName(), habit.name().toLowerCase(), seed),
                            () -> AbominationModel.layer(plan, AbominationModel.Which.ALL), "abomination/earth"));
                }
        // In flesh, a creeper's knotted trails and a root's lumps
        for (var size : FrameSize.values())
            for (var habit : List.of(net.voxelindustry.voidheart.common.content.glebe.Allele.CREEPER, net.voxelindustry.voidheart.common.content.glebe.Allele.ROOT))
                for (int seed = 0; seed < graftSets.size() * 3; seed++)
                {
                    var strain = net.voxelindustry.voidheart.common.content.glebe.Genome.pure(habit, net.voxelindustry.voidheart.common.content.glebe.Allele.RUNNER,
                            net.voxelindustry.voidheart.common.content.glebe.Allele.CARRION, net.voxelindustry.voidheart.common.content.glebe.Allele.NOTHING,
                            net.voxelindustry.voidheart.common.content.glebe.Allele.HUNGRY, net.voxelindustry.voidheart.common.content.glebe.Allele.YIELDS,
                            net.voxelindustry.voidheart.common.content.glebe.Allele.FIXED);
                    var design = new AbominationDesign(size, FrameForm.FLESH, BloodTier.MAKER, graftSets.get(seed % graftSets.size()), Set.of(), Calling.COMPANION,
                            seed * 7027L + size.ordinal() * 17 + habit.index(), strain);
                    var plan = AbominationBodyPlan.of(design);
                    kits.add(new Model("abomination_flesh_graft_%s_%s_%d".formatted(size.getSerializedName(), habit.name().toLowerCase(), seed),
                            () -> AbominationModel.layer(plan, AbominationModel.Which.ALL), "abomination/flesh"));
                }
        // The Feeding Mouth on its own seeds, apart from the sets above so their seeds keep the designs they always checked
        var mouthSets = List.of(List.of(AbominationPart.FEEDING_MOUTH),
                List.of(AbominationPart.FEEDING_MOUTH, AbominationPart.EYES, AbominationPart.CLAWS, AbominationPart.LEGS),
                List.of(AbominationPart.FEEDING_MOUTH, AbominationPart.HORNS, AbominationPart.EARS));
        for (var size : FrameSize.values())
            for (var form : FrameForm.values())
                for (int seed = 0; seed < mouthSets.size() * 6; seed++)
                {
                    var design = new AbominationDesign(size, form, BloodTier.MAKER, mouthSets.get(seed % mouthSets.size()), Set.of(), Calling.COMPANION,
                            seed * 104729L + size.ordinal() * 17 + form.index() + 5);
                    var plan = AbominationBodyPlan.of(design);
                    kits.add(new Model("abomination_mouth_%s_%s_%d".formatted(size.getSerializedName(), form.getSerializedName(), seed),
                            () -> AbominationModel.layer(plan), "abomination/" + form.getSerializedName()));
                }
        // The upright bodies, every part they take alone, then crowded together, over all three builds
        var uprightSets = new ArrayList<List<AbominationPart>>();
        uprightSets.add(List.of());
        for (var part : AbominationPart.values())
            if (part != AbominationPart.SADDLE_BACK && part != AbominationPart.GRAFT)
                uprightSets.add(List.of(part));
        uprightSets.add(List.of(AbominationPart.LEGS, AbominationPart.CLAWS, AbominationPart.MAW, AbominationPart.HORNS));
        uprightSets.add(List.of(AbominationPart.SPINES, AbominationPart.CARAPACE, AbominationPart.SPIT, AbominationPart.EYES, AbominationPart.EARS,
                AbominationPart.FEEDING_MOUTH));
        uprightSets.add(List.of(AbominationPart.WINGS, AbominationPart.FINS, AbominationPart.ARMS, AbominationPart.POUCH, AbominationPart.HOOKED_LEGS));
        uprightSets.add(List.of(AbominationPart.BELLOWS, AbominationPart.MAW, AbominationPart.CARAPACE, AbominationPart.WINGS, AbominationPart.CLAWS));
        for (var size : FrameSize.values())
            for (var form : FrameForm.values())
                for (int seed = 0; seed < uprightSets.size() * 6; seed++)
                {
                    var design = new AbominationDesign(size, form, BloodTier.MAKER, uprightSets.get(seed % uprightSets.size()), Set.of(), Calling.COMPANION,
                            seed * 15485863L + size.ordinal() * 23 + form.index() + 7).withShape(BodyShape.BIPED);
                    var plan = AbominationBodyPlan.of(design);
                    kits.add(new Model("abomination_upright_%s_%s_%d".formatted(size.getSerializedName(), form.getSerializedName(), seed),
                            () -> AbominationModel.layer(plan), "abomination/" + form.getSerializedName()));
                }
        for (var size : FrameSize.values())
            for (var habit : grafts)
                for (int seed = 0; seed < 12; seed++)
                {
                    var strain = net.voxelindustry.voidheart.common.content.glebe.Genome.pure(habit, net.voxelindustry.voidheart.common.content.glebe.Allele.RUNNER,
                            net.voxelindustry.voidheart.common.content.glebe.Allele.LIGHT, net.voxelindustry.voidheart.common.content.glebe.Allele.NOTHING,
                            net.voxelindustry.voidheart.common.content.glebe.Allele.INERT, net.voxelindustry.voidheart.common.content.glebe.Allele.YIELDS,
                            net.voxelindustry.voidheart.common.content.glebe.Allele.FIXED);
                    var parts = seed % 2 == 0 ? List.of(AbominationPart.GRAFT) : List.of(AbominationPart.GRAFT, AbominationPart.CARAPACE, AbominationPart.WINGS);
                    var design = new AbominationDesign(size, FrameForm.EARTH, BloodTier.MAKER, parts, Set.of(), Calling.COMPANION,
                            seed * 32452843L + size.ordinal() * 13 + habit.index(), strain).withShape(BodyShape.BIPED);
                    var plan = AbominationBodyPlan.of(design);
                    kits.add(new Model("abomination_upright_graft_%s_%s_%d".formatted(size.getSerializedName(), habit.name().toLowerCase(), seed),
                            () -> AbominationModel.layer(plan, AbominationModel.Which.ALL), "abomination/earth"));
                }
        // The bellows' sacs on their own seeds, beside everything else on the head and the throat
        var bellowsSets = List.of(List.of(AbominationPart.BELLOWS),
                List.of(AbominationPart.BELLOWS, AbominationPart.SPIT, AbominationPart.EARS, AbominationPart.HORNS, AbominationPart.EYES),
                List.of(AbominationPart.BELLOWS, AbominationPart.MAW, AbominationPart.CARAPACE, AbominationPart.CLAWS),
                List.of(AbominationPart.BELLOWS, AbominationPart.FEEDING_MOUTH, AbominationPart.WINGS, AbominationPart.SADDLE_BACK));
        for (var size : FrameSize.values())
            for (var form : FrameForm.values())
                for (int seed = 0; seed < bellowsSets.size() * 6; seed++)
                {
                    var design = new AbominationDesign(size, form, BloodTier.MAKER, bellowsSets.get(seed % bellowsSets.size()), Set.of(), Calling.COMPANION,
                            seed * 130363L + size.ordinal() * 19 + form.index() + 3);
                    var plan = AbominationBodyPlan.of(design);
                    kits.add(new Model("abomination_bellows_%s_%s_%d".formatted(size.getSerializedName(), form.getSerializedName(), seed),
                            () -> AbominationModel.layer(plan), "abomination/" + form.getSerializedName()));
                }
        // An addon's part, its boxes laid on the grid the body's own keep to and set proud of it, on every size, form and many seeds
        var crest = net.voxelindustry.voidheart.common.content.abomination.FakeParts.CREST;
        net.voxelindustry.voidheart.client.model.abomination.BodyContributors.registerForTests(crest, (frame, random, body) ->
        {
            int plates = Math.max(2, Math.round(frame.length() / 6));
            for (int i = 0; i < plates; i++)
            {
                float z = -frame.length() / 2 + 1 + i * (frame.length() - 2) / plates;
                if (frame.saddled() && z + 2 > frame.seatFront() && z < frame.seatBack())
                    continue;
                body.onTorso("plate_" + i, net.voxelindustry.voidheart.api.abomination.BodyRegion.TRIM, -1, -frame.height() / 2 - 2, z, 2, 2, 2);
            }
            body.onHead("knob", net.voxelindustry.voidheart.api.abomination.BodyRegion.HORN, -1, frame.headTop() - 1, frame.headFront() + 1, 2, 1, 2);
        });
        var crestSets = List.of(List.of(crest), List.of(crest, AbominationPart.HORNS, AbominationPart.SPINES),
                List.of(crest, AbominationPart.SADDLE_BACK, AbominationPart.WINGS));
        for (var size : FrameSize.values())
            for (var form : FrameForm.values())
                for (int seed = 0; seed < crestSets.size() * 3; seed++)
                {
                    var design = new AbominationDesign(size, form, BloodTier.MAKER, crestSets.get(seed % crestSets.size()), Set.of(), Calling.COMPANION,
                            seed * 15485863L + size.ordinal() * 13 + form.index() + 3);
                    var plan = AbominationBodyPlan.of(design);
                    if (plan.bones().stream().noneMatch(bone -> bone.name().startsWith("addon_addon_crest_knob")))
                        throw new AssertionError("The addon's part is missing from " + design);
                    kits.add(new Model("abomination_addon_%s_%s_%d".formatted(size.getSerializedName(), form.getSerializedName(), seed),
                            () -> AbominationModel.layer(plan), "abomination/" + form.getSerializedName()));
                }
        // An addon's form, its trims on the same grid, beside an addon's part whose boxes may land on the same faces
        var coral = net.voxelindustry.voidheart.common.content.abomination.FakeParts.CORAL;
        net.voxelindustry.voidheart.client.model.abomination.BodyContributors.registerForTests(coral, (frame, random, body) ->
        {
            for (int i = 0; i < 3; i++)
            {
                float z = -frame.length() / 2 + 1 + i * (frame.length() - 2) / 3;
                if (frame.saddled() && z + 2 > frame.seatFront() && z < frame.seatBack())
                    continue;
                body.onTorso("branch_" + i, net.voxelindustry.voidheart.api.abomination.BodyRegion.TRIM, -1, -frame.height() / 2 - 2, z, 2, 2, 2);
            }
        });
        for (var size : FrameSize.values())
            for (int seed = 0; seed < crestSets.size() * 2; seed++)
            {
                var design = new AbominationDesign(size, coral, BloodTier.MAKER, crestSets.get(seed % crestSets.size()), Set.of(), Calling.COMPANION,
                        seed * 7907L + size.ordinal() * 11 + 1);
                var plan = AbominationBodyPlan.of(design);
                if (!design.has(AbominationPart.SADDLE_BACK) && plan.bones().stream().noneMatch(bone -> bone.name().startsWith("addon_addon_coral_branch")))
                    throw new AssertionError("The addon's form is missing from " + design);
                kits.add(new Model("abomination_addon_coral_%s_%d".formatted(size.getSerializedName(), seed), () -> AbominationModel.layer(plan),
                        "abomination/flesh"));
            }
        return kits.stream();
    }

    private record Box(String name, Matrix4f toLocal, ModelPart.Cube cube, boolean flat) {}

    private record Face(Box box, Vector3f[] corners, float[][] uv, Vector3f normal)
    {
        Vector3f point(float s, float t)
        {
            var p = new Vector3f(corners[0]);
            p.add(new Vector3f(corners[1]).sub(corners[0]).mul(s));
            return p.add(new Vector3f(corners[3]).sub(corners[0]).mul(t));
        }

        float area()
        {
            return new Vector3f(corners[1]).sub(corners[0]).cross(new Vector3f(corners[3]).sub(corners[0])).length();
        }

        /**
         * Where a point on the face's plane falls along its two edges, from 0 to 1 inside it.
         */
        float[] along(Vector3f point)
        {
            var e1 = new Vector3f(corners[1]).sub(corners[0]);
            var e3 = new Vector3f(corners[3]).sub(corners[0]);
            var d = new Vector3f(point).sub(corners[0]);
            return new float[] { d.dot(e1) / e1.lengthSquared(), d.dot(e3) / e3.lengthSquared() };
        }

        boolean opaqueAt(BufferedImage image, float s, float t)
        {
            float u = uv[0][0] + (uv[1][0] - uv[0][0]) * s + (uv[3][0] - uv[0][0]) * t;
            float v = uv[0][1] + (uv[1][1] - uv[0][1]) * s + (uv[3][1] - uv[0][1]) * t;
            int x = Math.min(image.getWidth() - 1, Math.max(0, (int) Math.floor(u * image.getWidth())));
            int y = Math.min(image.getHeight() - 1, Math.max(0, (int) Math.floor(v * image.getHeight())));
            return (image.getRGB(x, y) >>> 24) >= CUTOUT_ALPHA;
        }
    }

    private record Mesh(List<Box> boxes, List<Face> faces, BufferedImage image)
    {
        boolean covered(Vector3f point, Box... except)
        {
            for (var box : boxes)
            {
                if (box.flat || List.of(except).contains(box))
                    continue;
                var local = box.toLocal.transformPosition(new Vector3f(point)).mul(16);
                var c = box.cube;
                if (local.x > c.minX && local.x < c.maxX && local.y > c.minY && local.y < c.maxY && local.z > c.minZ && local.z < c.maxZ)
                    return true;
            }
            return false;
        }
    }

    @Test
    void noFlatBoxShowsTwoFacesInOnePlane() throws IOException
    {
        var problems = new ArrayList<String>();
        for (var model : MODELS)
        {
            var mesh = mesh(model);
            for (var box : mesh.boxes)
            {
                if (!box.flat)
                    continue;
                var faces = mesh.faces.stream().filter(f -> f.box == box && f.area() > 0).toList();
                if (faces.size() < 2)
                    continue;
                var a = faces.get(0);
                var b = faces.get(1);
                int fights = 0;
                for (int i = 0; i < SAMPLES; i++)
                {
                    for (int j = 0; j < SAMPLES; j++)
                    {
                        var p = a.point((i + CELL_OFFSET) / SAMPLES, (j + CELL_OFFSET) / SAMPLES);
                        var at = b.along(p);
                        boolean open = !mesh.covered(new Vector3f(a.normal).mul(PROBE).add(p)) || !mesh.covered(new Vector3f(a.normal).mul(-PROBE).add(p));
                        if (open && a.opaqueAt(mesh.image, (i + CELL_OFFSET) / SAMPLES, (j + CELL_OFFSET) / SAMPLES) && b.opaqueAt(mesh.image, at[0], at[1]))
                            fights++;
                    }
                }
                if (fights > 0)
                    problems.add("%s %s: both faces of a flat box drawn, %d%% fighting".formatted(model.name, box.name, fights * 100 / (SAMPLES * SAMPLES)));
            }
        }
        problems.forEach(System.out::println);
        assertThat(problems).isEmpty();
    }

    @Test
    void noTwoBoxesShowTheSameFace() throws IOException
    {
        var problems = new ArrayList<String>();
        for (var model : MODELS)
        {
            var mesh = mesh(model);
            var faces = mesh.faces.stream().filter(f -> f.area() > 0).toList();
            for (int i = 0; i < faces.size(); i++)
            {
                for (int j = i + 1; j < faces.size(); j++)
                {
                    var a = faces.get(i);
                    var b = faces.get(j);
                    if (a.box == b.box || Math.abs(a.normal.dot(b.normal)) < 0.999F)
                        continue;
                    if (Math.abs(a.normal.dot(new Vector3f(b.corners[0]).sub(a.corners[0]))) > COPLANAR)
                        continue;
                    int fights = fights(mesh, a, b);
                    if (fights > 0)
                        problems.add("%s %s / %s: %s faces fight at %d of %d points".formatted(model.name, a.box.name, b.box.name,
                                a.normal.dot(b.normal) > 0 ? "same-facing" : "opposite", fights, SAMPLES * SAMPLES));
                }
            }
        }
        problems.forEach(System.out::println);
        assertThat(problems).isEmpty();
    }

    @Test
    void closedBoxesShowNoInsideFaces() throws IOException
    {
        var problems = new ArrayList<String>();
        for (var model : MODELS)
        {
            var mesh = mesh(model);
            for (var face : mesh.faces)
            {
                if (face.box.flat || face.area() == 0 || OPENINGS.contains(model.name + " " + face.box.name))
                    continue;
                int holes = 0;
                for (int i = 0; i < SAMPLES; i++)
                {
                    for (int j = 0; j < SAMPLES; j++)
                    {
                        float s = (i + CELL_OFFSET) / SAMPLES;
                        float t = (j + CELL_OFFSET) / SAMPLES;
                        var p = face.point(s, t);
                        if (!face.opaqueAt(mesh.image, s, t) && !mesh.covered(new Vector3f(face.normal).mul(PROBE).add(p)) && insideShows(mesh, face, p))
                            holes++;
                    }
                }
                if (holes > 0)
                    problems.add("%s %s face %s: inside shows through %d of %d points".formatted(model.name, face.box.name, axis(face.normal), holes, SAMPLES * SAMPLES));
            }
        }
        problems.forEach(System.out::println);
        assertThat(problems).isEmpty();
    }

    /**
     * Whether looking straight in through a point on a face meets an opaque texel of the same box's far side.
     */
    private static boolean insideShows(Mesh mesh, Face face, Vector3f point)
    {
        for (var other : mesh.faces)
        {
            if (other.box != face.box || other == face || other.normal.dot(face.normal) > -0.999F)
                continue;
            float depth = face.normal.dot(new Vector3f(point).sub(other.corners[0]));
            var onOther = new Vector3f(face.normal).mul(-depth).add(point);
            var at = other.along(onOther);
            if (at[0] >= 0 && at[0] <= 1 && at[1] >= 0 && at[1] <= 1)
                return other.opaqueAt(mesh.image, at[0], at[1]);
        }
        return false;
    }

    /**
     * The points where both faces are opaque and some side of their shared plane is left open, so that both draw where the eye can reach.
     */
    private static int fights(Mesh mesh, Face a, Face b)
    {
        int fights = 0;
        for (int i = 0; i < SAMPLES; i++)
        {
            for (int j = 0; j < SAMPLES; j++)
            {
                float s = (i + CELL_OFFSET) / SAMPLES;
                float t = (j + CELL_OFFSET) / SAMPLES;
                var p = a.point(s, t);
                var at = b.along(p);
                if (at[0] < 0 || at[0] > 1 || at[1] < 0 || at[1] > 1)
                    continue;
                boolean front = !mesh.covered(new Vector3f(a.normal).mul(PROBE).add(p));
                boolean back = !mesh.covered(new Vector3f(a.normal).mul(-PROBE).add(p));
                if ((front || back) && a.opaqueAt(mesh.image, s, t) && b.opaqueAt(mesh.image, at[0], at[1]))
                    fights++;
            }
        }
        return fights;
    }

    private static Mesh mesh(Model model) throws IOException
    {
        BufferedImage image;
        try (var in = Files.newInputStream(TEXTURES.resolve(model.texture + ".png")))
        {
            image = ImageIO.read(in);
        }
        ModelPart root = model.layer.get().bakeRoot();
        var boxes = new ArrayList<Box>();
        var faces = new ArrayList<Face>();
        root.visit(new PoseStack(), (pose, path, index, cube) ->
        {
            boolean flat = cube.maxX == cube.minX || cube.maxY == cube.minY || cube.maxZ == cube.minZ;
            var box = new Box(path + "#" + index, new Matrix4f(pose.pose()).invert(), cube, flat);
            boxes.add(box);
            for (var polygon : cube.polygons)
            {
                var corners = new Vector3f[4];
                var uv = new float[4][];
                for (int v = 0; v < 4; v++)
                {
                    var vertex = polygon.vertices()[v];
                    corners[v] = pose.pose().transformPosition(vertex.worldX(), vertex.worldY(), vertex.worldZ(), new Vector3f());
                    uv[v] = new float[] { vertex.u(), vertex.v() };
                }
                faces.add(new Face(box, corners, uv, pose.transformNormal(new Vector3f(polygon.normal()), new Vector3f())));
            }
        });
        return new Mesh(boxes, faces, image);
    }

    private static String axis(Vector3f normal)
    {
        float ax = Math.abs(normal.x), ay = Math.abs(normal.y), az = Math.abs(normal.z);
        if (ax >= ay && ax >= az)
            return normal.x > 0 ? "+x" : "-x";
        if (ay >= az)
            return normal.y > 0 ? "+y" : "-y";
        return normal.z > 0 ? "+z" : "-z";
    }

    /** A Changeling's graft less some of its pieces, which are posed apart as they are drawn. */
    private static LayerDefinition changelingPieces(String... without)
    {
        var mesh = ChangelingBudModel.createMesh();
        for (var piece : without)
            mesh.getRoot().clearChild(piece).clearRecursively();
        return LayerDefinition.create(mesh, 64, 32);
    }
}
