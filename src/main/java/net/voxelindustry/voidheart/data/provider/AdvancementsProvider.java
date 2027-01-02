package net.voxelindustry.voidheart.data.provider;

import net.fabricmc.fabric.api.datagen.v1.FabricPackOutput;
import net.fabricmc.fabric.api.datagen.v1.provider.FabricAdvancementProvider;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementRequirements;
import net.minecraft.advancements.AdvancementType;
import net.minecraft.advancements.DisplayInfo;
import net.minecraft.advancements.triggers.ChangeDimensionTrigger;
import net.minecraft.advancements.triggers.Criterion;
import net.minecraft.advancements.triggers.InventoryChangeTrigger;
import net.minecraft.advancements.triggers.LootTableTrigger;
import net.minecraft.core.ClientAsset;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.HolderOwner;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.item.Items;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.common.advancement.BiomeVisitTrigger;
import net.voxelindustry.voidheart.common.advancement.DiscoveryTrigger;
import net.voxelindustry.voidheart.common.advancement.Milestone;
import net.voxelindustry.voidheart.common.advancement.MilestoneTrigger;
import net.voxelindustry.voidheart.common.content.abomination.AbominationContent;
import net.voxelindustry.voidheart.common.content.abysswell.WellContent;
import net.voxelindustry.voidheart.common.content.altar.ring.RingContent;
import net.voxelindustry.voidheart.common.content.allicium.AlliciumContent;
import net.voxelindustry.voidheart.common.content.armor.VoidArmorContent;
import net.voxelindustry.voidheart.common.content.backportal.BackPortalContent;
import net.voxelindustry.voidheart.common.content.body.BodyContent;
import net.voxelindustry.voidheart.common.content.chthonian.ChthonianContent;
import net.voxelindustry.voidheart.common.content.coalescence.CoalescenceContent;
import net.voxelindustry.voidheart.common.content.conquest.ConquestContent;
import net.voxelindustry.voidheart.common.content.conquest.haul.HaulContent;
import net.voxelindustry.voidheart.common.content.conquest.muster.MusterContent;
import net.voxelindustry.voidheart.common.content.conquest.portal.GateContent;
import net.voxelindustry.voidheart.common.content.conquest.world.Land;
import net.voxelindustry.voidheart.common.content.conquest.world.People;
import net.voxelindustry.voidheart.common.content.creation.CreationContent;
import net.voxelindustry.voidheart.common.content.crystal.CrystalContent;
import net.voxelindustry.voidheart.common.content.glebe.BuiltInAllele;
import net.voxelindustry.voidheart.common.content.glebe.GlebeContent;
import net.voxelindustry.voidheart.common.content.hoard.HoardContent;
import net.voxelindustry.voidheart.common.content.palatine.PalatineContent;
import net.voxelindustry.voidheart.common.content.palatine.mask.KeeperMask;
import net.voxelindustry.voidheart.common.content.palatine.mask.KeeperMasks;
import net.voxelindustry.voidheart.common.content.palatine.wreck.WreckContent;
import net.voxelindustry.voidheart.common.content.portalframe.PortalLinkCriterion;
import net.voxelindustry.voidheart.common.content.research.BoundlessContent;
import net.voxelindustry.voidheart.common.content.rune.RuneContent;
import net.voxelindustry.voidheart.common.content.scorpion.ScorpionContent;
import net.voxelindustry.voidheart.common.content.secondheart.ventricle.TwinVentricleContent;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;
import net.voxelindustry.voidheart.common.content.shores.tomb.PaleSarcophagusTile;
import net.voxelindustry.voidheart.common.content.travelanchor.TravelAnchorContent;
import net.voxelindustry.voidheart.common.content.trawler.TrawlerContent;
import net.voxelindustry.voidheart.common.content.star.nursery.NurseryContent;
import net.voxelindustry.voidheart.common.content.underway.convoy.pylon.PylonContent;
import net.voxelindustry.voidheart.common.content.works.WorksContent;
import net.voxelindustry.voidheart.common.energy.distil.DistilContent;
import net.voxelindustry.voidheart.common.energy.fold.FoldContent;
import net.voxelindustry.voidheart.common.energy.furnace.VoidFurnaceContent;
import net.voxelindustry.voidheart.common.energy.gnawer.GnawerContent;
import net.voxelindustry.voidheart.common.energy.pearl.PearlContent;
import net.voxelindustry.voidheart.common.energy.reactor.ContravoidReactorContent;
import net.voxelindustry.voidheart.common.energy.siphon.DeepSiphonContent;
import net.voxelindustry.voidheart.common.energy.superfluid.SuperfluidContent;
import net.voxelindustry.voidheart.common.invasion.cannon.CannonContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;
import net.voxelindustry.voidheart.common.world.dungeon.VoidDungeons;
import net.voxelindustry.voidheart.common.world.palatine.VoidPalatine;
import net.voxelindustry.voidheart.common.world.shores.ShoresWreckBlocks;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

import static net.minecraft.advancements.AdvancementType.CHALLENGE;
import static net.minecraft.advancements.AdvancementType.GOAL;
import static net.minecraft.advancements.AdvancementType.TASK;
import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Five tabs: VoidHeart follows the altar, the pocket and what is built from them; The Beyond follows the dungeons, the Daedalus and what lies under
 * it; Artifices follows the tools and weapons a player carries; The Trawled Deep follows the World Trawler to the Shores and the halls past them; Made
 * Things follows creatures of the organ and the Glebe. What a player slays is asked for as a discovery, so everyone who fought it is credited. Titles and descriptions are {@code advancements.voidheart.<id>.title|description}.
 */
public class AdvancementsProvider extends FabricAdvancementProvider
{
    private static final List<String> DUNGEON_THEMES  = List.of("between", "cathedral", "depths", "forest", "foundry", "geode", "glassed", "monastery", "mycosis", "palace", "rime", "salt_pits", "temple", "theatre");
    private static final List<String> DAEDALUS_THEMES = List.of("archive", "chasm", "cistern", "gallery", "stairwell", "warren", "writhing");

    /** The head mob of each armillary theme. */
    private static final List<String> DUNGEON_HEADS = List.of("aurochs", "cantor", "cap_mother", "colony_bell", "foreman", "lammergeier", "peacock", "penitent",
            "sandclad", "seneschal", "understudy", "undertow");
    private static final List<String> WARDENS       = List.of("conductor", "crier", "diver", "ingrown", "pendulum", "registrar");
    private static final List<String> HEAD_UNITS    = List.of("gunlayer", "marshal", "stoker");
    private static final List<String> VISITORS      = List.of("glutton", "gyre", "usher", "votary");
    private static final List<String> PILGRIMS      = List.of("almoner", "ferryman", "lamplighter", "precentor", "tallyman", "thurifer", "weeper");
    private static final List<String> KEEPERS       = List.of("gisant", "handmaiden", "nightjar", "pallbearer", "verger");
    private static final List<String> LANDS         = Arrays.stream(Land.values()).map(land -> "taken_land/" + land.name().toLowerCase(Locale.ROOT)).toList();
    private static final List<String> PEOPLES       = Arrays.stream(People.values()).map(people -> "taken_people/" + people.name().toLowerCase(Locale.ROOT)).toList();
    /** Every gene a strain can be bred to show. */
    private static final List<String> GENES         = Arrays.stream(BuiltInAllele.values()).filter(gene -> gene != BuiltInAllele.DEVOURS && gene != BuiltInAllele.TEEMING
                    && gene != BuiltInAllele.BARREN)
            .map(gene -> "gene/" + gene.name().toLowerCase(Locale.ROOT)).toList();

    private Consumer<AdvancementHolder> out;

    public AdvancementsProvider(FabricPackOutput output, CompletableFuture<HolderLookup.Provider> registryLookup)
    {
        super(output, registryLookup);
    }

    @Override
    public void generateAdvancement(HolderLookup.Provider registryLookup, Consumer<AdvancementHolder> consumer)
    {
        out = consumer;
        voidHeartTab();
        beyondTab();
        artificesTab();
        trawledTab();
        madeTab();
    }

    private void voidHeartTab()
    {
        var root = root("root", VoidHeartBlocks.VOIDSTONE, "block/voidstone", "got_voidstone", has(VoidHeartBlocks.VOIDSTONE));

        var tablet = kept(root, "knowledge_tablet", "got_knowledge_tablet", VoidHeartItems.KNOWLEDGE_TABLET, true, has(VoidHeartItems.KNOWLEDGE_TABLET));
        var research = task(tablet, "research", VoidHeartBlocks.KNOWLEDGE_REPOSITORY, TASK, reached(Milestone.RESEARCH));
        task(research, "covenant", VoidHeartItems.PORTOLAN, TASK, reached(Milestone.COVENANT));
        runes(research);
        task(research, "crystal_habit", CrystalContent.CRYSTAL_CRADLE, TASK, reached(Milestone.CRYSTAL_HABIT));
        task(research, "boundless_memoriam", BoundlessContent.BOUNDLESS_MEMORIAM, GOAL, has(BoundlessContent.BOUNDLESS_MEMORIAM));

        var altar = kept(root, "altar", "got_altar", VoidHeartBlocks.VOID_ALTAR, false, has(VoidHeartBlocks.VOID_ALTAR));
        kept(altar, "experience_skull", "got_experience_skull", VoidHeartBlocks.EXPERIENCE_SKULL, false, has(VoidHeartBlocks.EXPERIENCE_SKULL));
        kept(altar, "inventory_inserter", "got_inventory_inserter", VoidHeartBlocks.INVENTORY_INSERTER, false, has(VoidHeartBlocks.INVENTORY_INSERTER));
        task(altar, "sin_infusion", VoidHeartItems.ARROGANT_IRON_INGOT, TASK, reached(Milestone.SIN_INFUSION));
        task(altar, "distilling_pit", DistilContent.PIT_HEAD, TASK, has(DistilContent.PIT_HEAD));
        task(altar, "avenging_reach", VoidHeartItems.AVENGING_REACH[3], GOAL, has(VoidHeartItems.AVENGING_REACH[3]));
        anyOf(altar, "alchemy", VoidHeartBlocks.ATHANOR, TASK, VoidHeartItems.SEARING_OIL, VoidHeartItems.CONCUSSIVE_OIL, VoidHeartItems.ARCANE_OIL, VoidHeartItems.ROOTING_OIL,
                VoidHeartItems.BARBED_OIL, VoidHeartItems.LULLING_OIL,
                VoidHeartItems.KERNACIAN_OIL, VoidHeartItems.EMBER_DRAUGHT, VoidHeartItems.STILLWATER, VoidHeartItems.BULWARK_ELIXIR,
                VoidHeartItems.INSIGHT_ELIXIR, VoidHeartItems.CLARITY_DRAUGHT, VoidHeartItems.CLOTTING_DRAUGHT);

        var amalgam = kept(altar, "amalgam", "got_altar", VoidHeartItems.VOID_AMALGAM, false, has(VoidHeartItems.VOID_AMALGAM));
        kept(amalgam, "eye_bottle", "got_eye_bottle", VoidHeartBlocks.EYE_BOTTLE, false, has(VoidHeartBlocks.EYE_BOTTLE));
        var pocket = node(amalgam, "pocket", VoidHeartItems.VOID_HEART, TASK, true, false,
                Map.of("been_to_pocket", ChangeDimensionTrigger.TriggerInstance.changedDimensionTo(VoidHeart.VOID_WORLD_KEY)));
        var forge = kept(pocket, "shatter_forge", "got_shatter_forge", VoidHeartBlocks.SHATTER_FORGE, false, has(VoidHeartBlocks.SHATTER_FORGE));
        var core = kept(forge, "portal_core", "got_portal_core", VoidHeartItems.PORTAL_CORE, false, has(VoidHeartItems.PORTAL_CORE));
        node(core, "make_portal", VoidHeartBlocks.PORTAL_FRAME_CORE, GOAL, true, false, Map.of("make_portal", PortalLinkCriterion.Conditions.linked()));
        task(forge, "stellar_shatter_forge", VoidHeartBlocks.STELLAR_SHATTER_FORGE, GOAL, has(VoidHeartBlocks.STELLAR_SHATTER_FORGE));
        node(pocket, "second_heart", TwinVentricleContent.HEART_CRADLE, CHALLENGE, true, false, Map.of("rite", reached(Milestone.SECOND_HEART)));

        var coffer = task(pocket, "hoard_coffer", HoardContent.HOARD_COFFER, TASK, has(HoardContent.HOARD_COFFER));
        task(coffer, "hoard_bag", HoardContent.HOARD_BAG, TASK, has(HoardContent.HOARD_BAG));
        var officiant = task(coffer, "officiant", WorksContent.OFFICIANT, TASK, has(WorksContent.OFFICIANT));
        task(officiant, "reckoning", WorksContent.MEMORIAM_LENS, GOAL, reached(Milestone.RECKONING));

        var relay = task(pocket, "ravenous_relay", VoidHeartBlocks.RAVENOUS_RELAY, TASK, has(VoidHeartBlocks.RAVENOUS_RELAY));
        task(relay, "wrought_anchor", VoidHeartBlocks.WROUGHT_ANCHOR, TASK, has(VoidHeartBlocks.WROUGHT_ANCHOR));
        var furnace = task(relay, "void_furnace", VoidFurnaceContent.VOID_FURNACE, TASK, has(VoidFurnaceContent.VOID_FURNACE));
        task(furnace, "accretion_ring", RingContent.ACCRETION_RING, GOAL, has(RingContent.ACCRETION_RING));
        task(relay, "gnawer", GnawerContent.GNAWER, TASK, has(GnawerContent.GNAWER));
        task(relay, "reverse_field_fold", FoldContent.REVERSE_FIELD_FOLD, TASK, has(FoldContent.REVERSE_FIELD_FOLD));
        var infestation = task(relay, "infestation_cleared", VoidHeartBlocks.VILE_FLESH, GOAL, reached(Milestone.INFESTATION_CLEARED));
        invasions(infestation);
        var reactor = task(relay, "contravoid_reactor", ContravoidReactorContent.CONTRAVOID_REACTOR_CORE, GOAL, has(ContravoidReactorContent.CONTRAVOID_REACTOR_CORE));
        var pearl = task(reactor, "collapsing_pearl", PearlContent.COLLAPSING_RUBRUM_PEARL, TASK, has(PearlContent.COLLAPSING_RUBRUM_PEARL));
        task(reactor, "allicium_fusion", AlliciumContent.ALLICIUM_SHARD, GOAL, reached(Milestone.ALLICIUM_FUSION));
        var superfluid = task(pearl, "superfluid", SuperfluidContent.TESSERACT, GOAL, reached(Milestone.SUPERFLUID_DRAWN));
        var coalescence = anyOf(superfluid, "coalescence", CoalescenceContent.BOUNDLESS_VESSEL, TASK, CoalescenceContent.COALESCED.values().toArray(ItemLike[]::new));
        task(coalescence, "ascended_orichalcum", VoidHeartItems.ASCENDED_ORICHALCUM_INGOT, CHALLENGE, has(VoidHeartItems.ASCENDED_ORICHALCUM_INGOT));
    }

    private void runes(AdvancementHolder research)
    {
        var staff = task(research, "rune_staff", RuneContent.RUNE_STAFF, TASK, has(RuneContent.RUNE_STAFF));
        var litany = task(staff, "litany", RuneContent.GREATER_SLATE, TASK, reached(Milestone.LITANY_CAST));
        task(litany, "fought_litanies", RuneContent.SUPREME_SLATE, CHALLENGE, reached(Milestone.FOUGHT_LITANIES));
        var face = task(research, "face_rune", RuneContent.LESSER_SLATE, TASK, reached(Milestone.FACE_RUNE));
        task(face, "rune_complex", RuneContent.GRAVEN_TABLET, GOAL, reached(Milestone.RUNE_COMPLEX));
        task(face, "rune_rubbing", RuneContent.GRAVING_INK, TASK, reached(Milestone.RUIN_RUBBING));
    }

    private void invasions(AdvancementHolder infestation)
    {
        var breach = task(infestation, "breach_closed", item("breach_flesh"), GOAL, reached(Milestone.BREACH_CLOSED));
        task(breach, "sky_tear_closed", CannonContent.CONTRAVOID_CANNON, CHALLENGE, discovered("closed_sky_tear"));
        task(breach, "jormungandr", item("tentacle_tissue"), CHALLENGE, discovered("slain_jormungandr"));
        var chamber = task(infestation, "keep_chamber", item("keep_masonry"), TASK, reached(Milestone.KEEP_CHAMBER));
        task(chamber, "wyvern", item("wyvern_spawn_egg"), TASK, discovered("wyvern"));
        task(chamber, "apostle", item("apostle_spawn_egg"), GOAL, discovered("apostle"));
        task(chamber, "keep_closed", item("keep_paving"), CHALLENGE, reached(Milestone.KEEP_CLOSED));
    }

    private void beyondTab()
    {
        var root = root("beyond", VoidHeartBlocks.ARMILLARY_CORE, "block/voidstone_bricks", "assembled", reached(Milestone.ARMILLARY_ASSEMBLED));

        var dungeons = task(root, "dungeons", item("voidstone_engraved_eye"), TASK,
                ChangeDimensionTrigger.TriggerInstance.changedDimensionTo(VoidDungeons.WORLD_KEY));
        var themes = new LinkedHashMap<String, Criterion<?>>();
        DUNGEON_THEMES.forEach(theme -> themes.put(theme, inBiome("dungeon_" + theme)));
        node(dungeons, "dungeon_themes", item("voidstone_starred"), CHALLENGE, false, false, themes);
        task(dungeons, "treant", VoidHeartBlocks.DORMANT_TREANT, TASK, discovered("treant"));
        task(dungeons, "arcane_eye", item("arcane_eye_spawn_egg"), TASK, discovered("arcane_eye"));
        task(dungeons, "wraith_beast", item("wraith_beast_spawn_egg"), TASK, discovered("wraith_beast"));
        var head = anyDiscovery(dungeons, "dungeon_head", VoidHeartItems.SEETHING_STEEL_INGOT, TASK, DUNGEON_HEADS);
        allDiscoveries(head, "dungeon_heads", VoidHeartItems.COVETOUS_COPPER_INGOT, DUNGEON_HEADS);
        task(dungeons, "daedalus_carving", VoidHeartItems.DAEDALUS_CARVING_FRAGMENT, TASK, reached(Milestone.DAEDALUS_CARVING));

        var daedalus = node(dungeons, "daedalus", item("daedalus_lantern"), GOAL, true, false,
                Map.of("entered", ChangeDimensionTrigger.TriggerInstance.changedDimensionTo(VoidDaedalus.WORLD_KEY)));
        var districts = new LinkedHashMap<String, Criterion<?>>();
        DAEDALUS_THEMES.forEach(theme -> districts.put(theme, inBiome("daedalus_" + theme)));
        node(daedalus, "daedalus_themes", item("daedalus_orrery"), CHALLENGE, false, false, districts);
        task(daedalus, "kernacian_dragoon", VoidHeartItems.KERNACIAN_CORE, CHALLENGE, discovered("kernacian_dragoon"));
        var warden = anyDiscovery(daedalus, "daedalus_warden", item("ingrown_spawn_egg"), TASK, WARDENS);
        allDiscoveries(warden, "daedalus_wardens", item("registrar_spawn_egg"), WARDENS);
        task(daedalus, "deep_siphon", DeepSiphonContent.DEEP_SIPHON, TASK, has(DeepSiphonContent.DEEP_SIPHON));
        task(daedalus, "blessed_contraption", VoidHeartItems.BLESSED_CONTRAPTION, GOAL, has(VoidHeartItems.BLESSED_CONTRAPTION));

        var shroud = task(daedalus, "shroud_passage", VoidHeartBlocks.SHROUD_ALTAR, TASK, reached(Milestone.SHROUD_PASSAGE));
        task(shroud, "dullahan", VoidHeartBlocks.SARCOPHAGUS, GOAL, discovered("dullahan"));

        var hatch = task(daedalus, "hatch_opened", VoidHeartItems.UNDERWAY_KEY, TASK, reached(Milestone.HATCH_OPENED));
        var underway = task(hatch, "underway", VoidHeartBlocks.UNDERWAY_HATCH, TASK, inBiome("underway"));
        task(underway, "section_restored", VoidHeartItems.RUBRUM_SHARD, TASK, reached(Milestone.SECTION_RESTORED));
        var secured = task(underway, "section_secured", item("salvaged_plating"), TASK, discovered("underway_section"));
        task(secured, "blast_gate", item("underway_lever_frame"), TASK, reached(Milestone.BLAST_GATE));
        allDiscoveries(secured, "head_units", item("stoker_whistle"), HEAD_UNITS);
        task(underway, "convoy_banished", PylonContent.CONTRAVOID_PYLON, GOAL, reached(Milestone.CONVOY_BANISHED));

        var temple = hidden(underway, "temple_found", item("underway_teeth_idol"), TASK, reached(Milestone.TEMPLE_FOUND));
        var mosaic = hidden(temple, "mosaic_passage", VoidHeartItems.WRAITH_VEIL, TASK, reached(Milestone.MOSAIC_PASSAGE));
        hidden(mosaic, "vile_flesh_mass", item("vile_flesh_mass_spawn_egg"), GOAL, discovered("vile_flesh_mass"));

        var atelier = task(underway, "atelier", VoidHeartBlocks.ATELIER_ASHLAR, TASK, inBiome("atelier"));
        var door = task(atelier, "atelier_door", VoidHeartItems.KERNACIAN_CORE, TASK, reached(Milestone.ATELIER_DOOR));
        var mess = task(door, "kernacian_mess", VoidHeartItems.PORTOLAN, CHALLENGE, discovered("kernacian_mess"));
        task(mess, "atelier_diary", VoidHeartItems.STUDY_LEAF, TASK, reached(Milestone.ATELIER_DIARY));
        task(mess, "rubicon", item("precentors_baton"), CHALLENGE, reached(Milestone.RUBICON));
    }

    private void artificesTab()
    {
        var root = rootAnyOf("artifices", VoidHeartItems.WRAITH_VEIL, "block/voidstone_tile",
                VoidHeartItems.WRAITH_VEIL, VoidHeartItems.LEY_DIVINING_ROD, VoidHeartItems.RIFT_KEY, VoidHeartItems.LESSER_SHIELDING_APPARATUS,
                VoidHeartItems.LEVITATION_BELT, VoidArmorContent.VOID_ARMOR);

        task(root, "wraith_veil", VoidHeartItems.WRAITH_VEIL, TASK, has(VoidHeartItems.WRAITH_VEIL));
        task(root, "ley_divining_rod", VoidHeartItems.LEY_DIVINING_ROD, TASK, has(VoidHeartItems.LEY_DIVINING_ROD));
        task(root, "rift_key", VoidHeartItems.RIFT_KEY, TASK, has(VoidHeartItems.RIFT_KEY));
        task(root, "levitation_belt", VoidHeartItems.LEVITATION_BELT, TASK, has(VoidHeartItems.LEVITATION_BELT));

        var lesser = task(root, "shielding_apparatus", VoidHeartItems.LESSER_SHIELDING_APPARATUS, TASK, has(VoidHeartItems.LESSER_SHIELDING_APPARATUS));
        task(lesser, "supreme_shielding_apparatus", VoidHeartItems.SUPREME_SHIELDING_APPARATUS, GOAL, has(VoidHeartItems.SUPREME_SHIELDING_APPARATUS));

        var armor = task(root, "void_armor", VoidArmorContent.VOID_ARMOR, GOAL, has(VoidArmorContent.VOID_ARMOR));
        task(armor, "armor_flight", VoidHeartItems.LEVITATION_BELT, CHALLENGE, reached(Milestone.ARMOR_FLIGHT));

        var chthonian = wholeSet(root, "chthonian_armor", ChthonianContent.CHTHONIAN_ARMOR, GOAL);
        wholeSet(chthonian, "firmament_armor", ChthonianContent.FIRMAMENT_ARMOR, CHALLENGE);
        task(root, "travel_anchor", TravelAnchorContent.TRAVEL_ANCHOR, TASK, has(TravelAnchorContent.TRAVEL_ANCHOR));
        task(root, "back_portal", BackPortalContent.EMERGENCY_BACK_PORTAL, TASK, reached(Milestone.BACK_PORTAL));

        // The Klein Star is a litany now, cast from a Rune Staff rather than held
        task(root, "klein_star", RuneContent.RUNE_STAFF, CHALLENGE, reached(Milestone.KLEIN_STAR));
        var voidBlight = anyOf(root, "void_blight", VoidHeartItems.VOID_BLIGHT_RAPIER, GOAL,
                VoidHeartItems.VOID_BLIGHT_RAPIER, VoidHeartItems.VOID_BLIGHT_SCYTHE, VoidHeartItems.VOID_BLIGHT_SPEAR, VoidHeartItems.VOID_BLIGHT_CROSSBOW);
        anyOf(voidBlight, "warp_blight", VoidHeartItems.WARP_BLIGHT_RAPIER, CHALLENGE, VoidHeartItems.WARP_BLIGHT_RAPIER, VoidHeartItems.WARP_BLIGHT_SCYTHE,
                VoidHeartItems.WARP_BLIGHT_SPEAR, VoidHeartItems.WARP_BLIGHT_CROSSBOW);
    }

    private void trawledTab()
    {
        var root = root("trawler", TrawlerContent.TRAWLER_CROWN, "block/shores/pale_ashlar_c0_0", "formed", reached(Milestone.TRAWLER_FORMED));

        var hauled = task(root, "world_hauled", TrawlerContent.TRAWL_ANCHOR, TASK, reached(Milestone.WORLD_HAULED));
        var visitation = anyDiscovery(hauled, "visitation", item("glutton_spawn_egg"), TASK, VISITORS);
        allDiscoveries(visitation, "visitations", item("votary_spawn_egg"), VISITORS);
        var strand = task(hauled, "strand_of_creation", CreationContent.STRAND_OF_CREATION, TASK, has(CreationContent.STRAND_OF_CREATION));
        task(strand, "stasis_field", CreationContent.STASIS_FIELD, TASK, has(CreationContent.STASIS_FIELD));
        task(strand, "creation_thread", CreationContent.CREATION_THREAD, CHALLENGE, has(CreationContent.CREATION_THREAD));

        var mosaic = task(hauled, "shores_mosaic", VoidHeartItems.SHORES_MOSAIC_FRAGMENT, TASK, reached(Milestone.SHORES_MOSAIC));
        var shores = task(mosaic, "shores", item("trodden_ash"), GOAL, discovered("shores"));
        task(shores, "mooring", item("mooring_chain"), TASK, opened(ShoresWreckBlocks.MOORED_LOOT));
        task(shores, "cliff_tomb", ShoresContent.PALE_SARCOPHAGUS, TASK, opened(PaleSarcophagusTile.TABLE));
        task(shores, "shores_folios", item("folio"), CHALLENGE, reached(Milestone.SHORES_FOLIOS));
        hidden(shores, "shores_vault", item("transport_hull"), TASK, reached(Milestone.SHORES_VAULT));

        var pilgrim = anyDiscovery(shores, "pilgrim", VoidHeartItems.WEEPERS_VEIL, GOAL, PILGRIMS);
        task(pilgrim, "pilgrim_relic", VoidHeartItems.LAMPLIGHTERS_SNUFFER, TASK, reached(Milestone.PILGRIM_RELIC));
        allDiscoveries(pilgrim, "pilgrims", VoidHeartItems.THURIFERS_CENSER, PILGRIMS);
        var kindled = hidden(pilgrim, "star_kindled", NurseryContent.STAR_SEED, GOAL, reached(Milestone.STAR_KINDLED));
        hidden(kindled, "star_far", NurseryContent.NURSERY_SLUICE, CHALLENGE, reached(Milestone.STAR_FAR));
        hidden(kindled, "stellar_fangs", RuneContent.RUNE_STAFF, GOAL, reached(Milestone.STELLAR_FANGS));
        hidden(kindled, "furious_sun_mouth", RuneContent.RUNE_STAFF, CHALLENGE, reached(Milestone.FURIOUS_SUN_MOUTH));
        var precentor = task(pilgrim, "precentor", VoidHeartItems.PRECENTORS_BATON, CHALLENGE, discovered("precentor"));

        var well = hidden(precentor, "abyss_well", WellContent.WELL_HEART, GOAL, reached(Milestone.ABYSS_WELL));
        var halls = hidden(well, "palatine", PalatineContent.LIGHT, GOAL, ChangeDimensionTrigger.TriggerInstance.changedDimensionTo(VoidPalatine.WORLD_KEY));
        hidden(halls, "palatine_reliquary", PalatineContent.SOCKET, TASK, reached(Milestone.PALATINE_RELIQUARY));
        hidden(halls, "palatine_scorpion", ScorpionContent.FOLDED_SCORPION, GOAL, reached(Milestone.PALATINE_SCORPION));
        hidden(halls, "palatine_shadow_flesh", VoidHeartItems.SHADOW_FLESH, GOAL, has(VoidHeartItems.SHADOW_FLESH));
        hidden(halls, "palatine_pylon", WreckContent.DISRUPTION_CORE, TASK, reached(Milestone.PALATINE_PYLON));
        var keeper = discoveries(halls, "palatine_keeper", item("pallbearer_spawn_egg"), GOAL, true, AdvancementRequirements.Strategy.OR, KEEPERS);
        var masks = new LinkedHashMap<String, Criterion<?>>();
        for (var mask : KeeperMask.values())
            masks.put(mask.name().toLowerCase(Locale.ROOT), has(KeeperMasks.item(mask)));
        node(keeper, "palatine_masks", KeeperMasks.item(KeeperMask.VERGER), CHALLENGE, true, true, masks);
        hidden(halls, "palatine_seneschal", item("high_seneschal_spawn_egg"), CHALLENGE, reached(Milestone.PALATINE_SENESCHAL));
        hidden(halls, "palatine_forge", item("forge_master_spawn_egg"), CHALLENGE, reached(Milestone.PALATINE_FORGE));
        hidden(halls, "palatine_quickening", VoidHeartItems.WARP_SHARD, CHALLENGE, reached(Milestone.PALATINE_QUICKENING));
    }

    private void madeTab()
    {
        var root = emit(Advancement.Builder.advancement()
                .display(display("made", AbominationContent.GLASS_JAR, Optional.of("block/voidstone_polished"), TASK, true, true, false))
                .addCriterion("creature", reached(Milestone.CREATURE_MADE))
                .addCriterion("strain", reached(Milestone.STRAIN_RIPENED))
                .requirements(AdvancementRequirements.Strategy.OR), "made");

        var creature = task(root, "abomination", AbominationContent.AMALGAMATION_ORGAN, TASK, reached(Milestone.CREATURE_MADE));
        task(creature, "abomination_large", item("large_flesh_frame"), GOAL, reached(Milestone.CREATURE_LARGE));
        task(creature, "abomination_ichor", AbominationContent.ICHOR, GOAL, reached(Milestone.CREATURE_ICHOR));
        var forms = new LinkedHashMap<String, Criterion<?>>();
        forms.put("flesh", reached(Milestone.CREATURE_FLESH));
        forms.put("earth", reached(Milestone.CREATURE_EARTH));
        forms.put("metal", reached(Milestone.CREATURE_METAL));
        forms.put("wraith", reached(Milestone.CREATURE_WRAITH));
        node(creature, "abomination_forms", AbominationContent.ORGAN_PIPE, CHALLENGE, true, false, forms);
        task(creature, "graven_hide", RuneContent.GRAVEN_MARK, TASK, reached(Milestone.GRAVEN_HIDE));
        task(creature, "indwelling", AbominationContent.INDWELLING_GANGLION, TASK, reached(Milestone.INDWELLING));
        hidden(creature, "impure_reincarnation", AbominationContent.KNITTED_FLESH, GOAL, reached(Milestone.IMPURE_REINCARNATION));
        conquest(creature);

        var ripe = task(root, "glebe_ripe", GlebeContent.SICKLE, TASK, reached(Milestone.STRAIN_RIPENED));
        var graft = task(ripe, "glebe_graft", GlebeContent.GRAFTING_BENCH, TASK, reached(Milestone.STRAIN_GRAFTED));
        task(graft, "glebe_harmony", GlebeContent.HERBAL, TASK, reached(Milestone.HARMONY));
        task(graft, "glebe_hedge", GlebeContent.SCION, TASK, reached(Milestone.HEDGE_CROSS));
        overgrowth(task(graft, "glebe_sport", GlebeContent.ROGATION_ASH, TASK, reached(Milestone.SHAPED_SPORT)));
        task(graft, "glebe_great_head", GlebeContent.GLEBE_POT, GOAL, reached(Milestone.GREAT_HEAD));
        task(graft, "glebe_bower", GlebeContent.TRELLIS, GOAL, reached(Milestone.BOWER));
        allDiscoveries(graft, "glebe_genes", GlebeContent.GLEBE_FRUIT, GENES);
    }

    /** Hidden, all of it, as it comes after everything else. */
    private void conquest(AdvancementHolder creature)
    {
        var soldier = hidden(creature, "conquest_soldier", ConquestContent.SOLDIER_SCORE, TASK, reached(Milestone.CONQUEST_SOLDIER));
        var squad = hidden(soldier, "conquest_squad", MusterContent.PERCH, TASK, reached(Milestone.CONQUEST_SQUAD));
        var landing = hidden(squad, "conquest_landing", GateContent.CORE, GOAL, reached(Milestone.CONQUEST_LANDING));
        hidden(landing, "conquest_rite", VoidHeartItems.CONTRAVOID_AMPOULE, TASK, reached(Milestone.CONQUEST_RITE));
        hidden(landing, "conquest_storm", Items.SHIELD, TASK, reached(Milestone.CONQUEST_STORM));
        hidden(landing, "conquest_champion", Items.GOLDEN_HELMET, GOAL, discovered("felled_champion"));
        var taken = discoveries(landing, "conquest_taken", ConquestContent.DOMINION_LENS, GOAL, true, AdvancementRequirements.Strategy.OR, LANDS);
        discoveries(taken, "conquest_lands", Items.FILLED_MAP, CHALLENGE, true, AdvancementRequirements.Strategy.AND, LANDS);
        discoveries(taken, "conquest_peoples", Items.GOAT_HORN, CHALLENGE, true, AdvancementRequirements.Strategy.AND, PEOPLES);
        var hauled = hidden(taken, "conquest_hauled", HaulContent.FIRSTLIGHT, GOAL, discovered("hauled_world"));
        hidden(hauled, "conquest_grand", Items.IRON_CHAIN, CHALLENGE, reached(Milestone.CONQUEST_GRAND));
        hidden(hauled, "conquest_fronts", VoidHeartBlocks.OCULUS_TABLE, CHALLENGE, reached(Milestone.CONQUEST_FRONTS));
        hidden(hauled, "conquest_last", ConquestContent.DOMINION_LENS, CHALLENGE, reached(Milestone.CONQUEST_LAST));
        var body = hidden(hauled, "body_extended", BodyContent.FAR_HAND, GOAL, reached(Milestone.BODY_EXTENDED));
        hidden(body, "body_whole", BodyContent.UNFINISHED_FLESH, CHALLENGE, reached(Milestone.BODY_WHOLE));
    }

    /** Hidden, all of it: nobody is told what may come up in a garden. */
    private void overgrowth(AdvancementHolder sport)
    {
        hidden(sport, "garden_bud", GlebeContent.SCION, TASK, reached(Milestone.GARDEN_BUD_CUT));
        var monstrance = hidden(sport, "monstrance", Items.ALLIUM, TASK, reached(Milestone.MONSTRANCE_SEEN));
        hidden(monstrance, "changeling_freed", GlebeContent.SICKLE, TASK, reached(Milestone.CHANGELING_FREED));
        hidden(monstrance, "espalier", GlebeContent.TRELLIS, TASK, reached(Milestone.ESPALIER_FELLED));
        hidden(monstrance, "daughter_garden", GlebeContent.GLEBE_POT, TASK, reached(Milestone.DAUGHTER_GARDEN_CUT));
        hidden(monstrance, "nuncio", RuneContent.GREATER_SLATE, GOAL, discovered("nuncio"));
        hidden(monstrance, "overgrowth_closed", GlebeContent.FALLOW_SALT, CHALLENGE, discovered("closed_overgrowth"));
    }

    // Builders

    private AdvancementHolder root(String id, ItemLike icon, String background, String criterion, Criterion<?> trigger)
    {
        return emit(Advancement.Builder.advancement()
                .display(display(id, icon, Optional.of(background), TASK, true, true, false))
                .addCriterion(criterion, trigger), id);
    }

    private AdvancementHolder rootAnyOf(String id, ItemLike icon, String background, ItemLike... items)
    {
        var builder = Advancement.Builder.advancement().display(display(id, icon, Optional.of(background), TASK, true, true, false));
        return emit(anyItem(builder, items), id);
    }

    private AdvancementHolder task(AdvancementHolder parent, String id, ItemLike icon, AdvancementType type, Criterion<?> trigger)
    {
        return node(parent, id, icon, type, type != TASK, false, Map.of(id, trigger));
    }

    private AdvancementHolder hidden(AdvancementHolder parent, String id, ItemLike icon, AdvancementType type, Criterion<?> trigger)
    {
        return node(parent, id, icon, type, type != TASK, true, Map.of(id, trigger));
    }

    private AdvancementHolder anyOf(AdvancementHolder parent, String id, ItemLike icon, AdvancementType type, ItemLike... items)
    {
        var builder = Advancement.Builder.advancement().parent(parent).display(display(id, icon, Optional.empty(), type, true, type != TASK, false));
        return emit(anyItem(builder, items), id);
    }

    private AdvancementHolder anyDiscovery(AdvancementHolder parent, String id, ItemLike icon, AdvancementType type, List<String> discoveries)
    {
        return discoveries(parent, id, icon, type, false, AdvancementRequirements.Strategy.OR, discoveries);
    }

    private AdvancementHolder allDiscoveries(AdvancementHolder parent, String id, ItemLike icon, List<String> discoveries)
    {
        return discoveries(parent, id, icon, CHALLENGE, false, AdvancementRequirements.Strategy.AND, discoveries);
    }

    private AdvancementHolder discoveries(AdvancementHolder parent, String id, ItemLike icon, AdvancementType type, boolean hidden,
                                          AdvancementRequirements.Strategy strategy, List<String> discoveries)
    {
        var builder = Advancement.Builder.advancement().parent(parent).display(display(id, icon, Optional.empty(), type, true, type != TASK, hidden));
        for (var discovery : discoveries)
            builder.addCriterion(discovery.substring(discovery.lastIndexOf('/') + 1), discovered(discovery));
        return emit(builder.requirements(strategy), id);
    }

    private AdvancementHolder wholeSet(AdvancementHolder parent, String id, Map<ArmorType, Item> pieces, AdvancementType type)
    {
        var worn = new LinkedHashMap<String, Criterion<?>>();
        for (var piece : ChthonianContent.PIECES)
            worn.put(piece.getName(), has(pieces.get(piece)));
        return node(parent, id, pieces.get(ArmorType.CHESTPLATE), type, true, false, worn);
    }

    /**
     * An advancement from before the tabs grew, under its old criterion name so earned progress stands. The monolith reads knowledge_tablet's by id.
     */
    private AdvancementHolder kept(AdvancementHolder parent, String id, String criterion, ItemLike icon, boolean announce, Criterion<?> trigger)
    {
        return node(parent, id, icon, TASK, announce, false, Map.of(criterion, trigger));
    }

    private AdvancementHolder node(@Nullable AdvancementHolder parent, String id, ItemLike icon, AdvancementType type, boolean announce, boolean hidden,
                                   Map<String, Criterion<?>> criteria)
    {
        var builder = Advancement.Builder.advancement().display(display(id, icon, Optional.empty(), type, true, announce, hidden));
        if (parent != null)
            builder.parent(parent);
        criteria.forEach(builder::addCriterion);
        return emit(builder, id);
    }

    private static Advancement.Builder anyItem(Advancement.Builder builder, ItemLike... items)
    {
        for (var item : items)
            builder.addCriterion(BuiltInRegistries.ITEM.getKey(item.asItem()).getPath(), InventoryChangeTrigger.TriggerInstance.hasItems(item));
        return builder.requirements(AdvancementRequirements.Strategy.OR);
    }

    private AdvancementHolder emit(Advancement.Builder builder, String id)
    {
        var holder = builder.build(Identifier.fromNamespaceAndPath(MODID, id));
        out.accept(holder);
        return holder;
    }

    private static DisplayInfo display(String id, ItemLike icon, Optional<String> background, AdvancementType type, boolean toast, boolean announce,
                                       boolean hidden)
    {
        return new DisplayInfo(
                new ItemStackTemplate(icon.asItem()),
                Component.translatable("advancements." + MODID + "." + id + ".title"),
                Component.translatable("advancements." + MODID + "." + id + ".description"),
                background.map(path -> new ClientAsset.ResourceTexture(Identifier.fromNamespaceAndPath(MODID, path))),
                type,
                toast,
                announce,
                hidden);
    }

    /** An item the content classes keep no field for, such as a prop or a spawn egg. */
    private static ItemLike item(String path)
    {
        var id = Identifier.fromNamespaceAndPath(MODID, path);
        return BuiltInRegistries.ITEM.getOptional(id).orElseThrow(() -> new IllegalStateException("No item " + id + " for an advancement icon"));
    }

    // Criteria

    private static Criterion<?> has(ItemLike item)
    {
        return InventoryChangeTrigger.TriggerInstance.hasItems(item);
    }

    private static Criterion<?> reached(Milestone milestone)
    {
        return MilestoneTrigger.Conditions.reached(milestone);
    }

    /** A discovery made, by its file under {@code voidheart/discovery}: a creature's is made by everyone who hurt it before it fell. */
    private static Criterion<?> discovered(String discovery)
    {
        return DiscoveryTrigger.Conditions.made(discovery);
    }

    /** A container opened that still held one of these tables. */
    private static Criterion<?> opened(ResourceKey<LootTable> table)
    {
        return LootTableTrigger.TriggerInstance.lootTableUsed(new LootTableKey(table));
    }

    private static Criterion<?> inBiome(String name)
    {
        return BiomeVisitTrigger.Conditions.in(name);
    }

    /**
     * A loot table named by its key alone. Tables are written by another provider or by hand, so none is in the registries here, and a reference made
     * for those is refused as it is written out.
     */
    private static final class LootTableKey extends Holder.Reference<LootTable>
    {
        private LootTableKey(ResourceKey<LootTable> key)
        {
            super(Type.STAND_ALONE, new HolderOwner<>() {}, key, null);
        }

        @Override
        public boolean canSerializeIn(HolderOwner<LootTable> registry)
        {
            return true;
        }
    }
}
