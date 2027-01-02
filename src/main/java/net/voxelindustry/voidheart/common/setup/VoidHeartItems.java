package net.voxelindustry.voidheart.common.setup;

import net.voxelindustry.voidheart.common.content.divining.LeyDiviningRodItem;
import net.voxelindustry.voidheart.common.content.apparatus.ApparatusComponent;
import net.voxelindustry.voidheart.common.content.armor.KernacianCoreItem;
import net.voxelindustry.voidheart.common.content.apparatus.ApparatusComponentItem;
import net.voxelindustry.voidheart.common.content.apparatus.ApparatusTier;
import net.voxelindustry.voidheart.common.content.apparatus.ShieldingApparatusItem;
import net.voxelindustry.voidheart.common.content.salt.SaltItem;
import net.voxelindustry.voidheart.common.content.research.InsightItem;
import net.voxelindustry.voidheart.common.content.avengingreach.AvengingReachItem;
import net.voxelindustry.voidheart.common.content.research.VoidGraftItem;
import net.voxelindustry.voidheart.common.content.research.VoidGrafts;
import net.voxelindustry.voidheart.common.content.blight.BlessedContraptionItem;
import net.voxelindustry.voidheart.common.content.blight.BlightRapierItem;
import net.voxelindustry.voidheart.common.content.blight.BlightScytheItem;
import net.voxelindustry.voidheart.common.content.blight.BlightSpearItem;
import net.voxelindustry.voidheart.common.content.blight.BlightCrossbowItem;
import net.voxelindustry.voidheart.common.content.blight.WarpRapierItem;
import net.voxelindustry.voidheart.common.content.blight.WarpScytheItem;
import net.voxelindustry.voidheart.common.content.blight.WarpSpearItem;
import net.voxelindustry.voidheart.common.content.blight.WarpCrossbowItem;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.entity.EntityType;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Item.Properties;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.common.content.door.RiftKeyItem;
import net.voxelindustry.voidheart.common.content.door.VoidKeyItem;
import net.voxelindustry.voidheart.common.content.permeablebarrier.PermeableBarrierItem;
import net.voxelindustry.voidheart.common.content.research.KnowledgeTabletItem;
import net.voxelindustry.voidheart.common.content.levitation.LevitationBeltItem;
import net.voxelindustry.voidheart.common.content.shouldereye.ShoulderEyeItem;
import net.voxelindustry.voidheart.common.content.underway.UnderwayKeyItem;
import net.voxelindustry.voidheart.common.content.wraithveil.WallPassagePlan;
import net.voxelindustry.voidheart.common.content.wraithveil.WraithVeilItem;
import net.voxelindustry.voidheart.common.item.LoreItem;
import net.voxelindustry.voidheart.common.content.oil.Elixirs;
import net.voxelindustry.voidheart.common.content.oil.OilFlaskItem;
import net.voxelindustry.voidheart.common.content.oil.OilType;
import net.voxelindustry.voidheart.common.content.oil.SinVessel;
import net.voxelindustry.voidheart.common.item.VoidAmalgamItem;
import net.voxelindustry.voidheart.common.item.VoidHeartItem;
import net.voxelindustry.voidheart.common.item.PortalCoreItem;
import net.voxelindustry.voidheart.common.item.VoidPearlItem;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;

public class VoidHeartItems
{
    public static final List<Item> SPAWN_EGGS = new ArrayList<>();

    public static VoidHeartItem VOID_HEART;
    public static VoidAmalgamItem VOID_AMALGAM;
    public static VoidPearlItem VOID_PEARL;
    public static PortalCoreItem PORTAL_CORE;

    public static VoidKeyItem VOID_KEY;
    public static RiftKeyItem RIFT_KEY;
    public static PermeableBarrierItem PERMEABLE_BARRIER;
    public static ShoulderEyeItem SHOULDER_EYE;
    public static WraithVeilItem WRAITH_VEIL;
    public static WraithVeilItem WRAITH_PALL;
    public static LevitationBeltItem LEVITATION_BELT;
    public static LeyDiviningRodItem LEY_DIVINING_ROD;
    public static BlessedContraptionItem BLESSED_CONTRAPTION;
    public static BlightRapierItem VOID_BLIGHT_RAPIER;
    public static BlightScytheItem VOID_BLIGHT_SCYTHE;
    public static BlightSpearItem VOID_BLIGHT_SPEAR;
    public static BlightCrossbowItem VOID_BLIGHT_CROSSBOW;
    public static WarpRapierItem     WARP_BLIGHT_RAPIER;
    public static WarpScytheItem     WARP_BLIGHT_SCYTHE;
    public static WarpSpearItem      WARP_BLIGHT_SPEAR;
    public static WarpCrossbowItem   WARP_BLIGHT_CROSSBOW;
    /** A shard of what the void blights were forged for, set in one to make it a warp blight. */
    public static Item               WARP_SHARD;
    public static Item DARK_AMALGAM;
    public static KnowledgeTabletItem KNOWLEDGE_TABLET;

    public static Item WRIGGLING_BRAIN;
    public static Item HEARTWOOD_KNOT;
    public static Item BANKED_EMBER;
    public static Item VOID_VEIN;
    public static Item VOID_MARROW;
    public static Item SKIN_OF_THE_VOID;
    public static Item SHADOW_FLESH;
    public static Item[] AVENGING_REACH = new Item[4];
    public static Item IDEA_ABOUT_THE_VOID;
    public static Item SPARK_OF_UNDERSTANDING;
    public static Item EPIPHANY;
    public static Item TAINTED_BREAKTHROUGH;
    public static Item CONTRAVOID_AMPOULE;

    public static Item OBSIDIAN_SHARD;
    public static Item ENDER_SHARD;
    public static Item WRAITH_INK;
    public static UnderwayKeyItem UNDERWAY_KEY;
    public static Item ARROGANT_IRON_INGOT;
    public static Item RAVENOUS_GOLD_INGOT;
    public static Item RAVENOUS_GOLD_NUGGET;
    public static Item SEETHING_STEEL_INGOT;
    public static Item VOID_HARDENED_PLATE;
    public static Item VICIOUS_ORICHALCUM_INGOT;
    public static Item ASCENDED_ORICHALCUM_INGOT;
    public static Item STELLAR_CORONA;
    public static Item COVETOUS_COPPER_INGOT;
    public static Item LISTLESS_LEAD_INGOT;
    public static Item AZURIUM_SHARD;
    public static Item RUBRUM_SHARD;
    public static Item MEMORIAM_SHARD;
    public static Item KERNACIAN_CORE;
    /** A Kernacian Core made at the altar: it does a Core's work, but remembers nothing to teach. */
    public static Item SYNTHETIC_KERNACIAN_CORE;
    public static Item PORTOLAN;
    public static Item WEEPERS_VEIL;
    public static Item FERRYMANS_OAR;
    public static Item LAMPLIGHTERS_SNUFFER;
    public static Item TALLYMANS_LEDGER;
    public static Item ALMONERS_PURSE;
    public static Item THURIFERS_CENSER;
    public static Item PRECENTORS_BATON;
    public static Item DAEDALUS_CARVING_FRAGMENT;
    public static Item SHORES_MOSAIC_FRAGMENT;
    public static Item STUDY_LEAF;
    public static Item FOLIO;
    public static Item STELE_RUBBING;
    public static Item BLACK_BLOOD;
    public static Item PILGRIM_CLOTH;
    public static Item COVENANT_BANNER;
    public static Item GRAPNEL;
    public static Item TIDE_LENS;
    public static Item SALT;
    public static Item QUICKSILVER;
    public static Item SEARING_OIL;
    public static Item CONCUSSIVE_OIL;
    public static Item ARCANE_OIL;
    public static Item KERNACIAN_OIL;
    public static Item ROOTING_OIL;
    public static Item BARBED_OIL;
    public static Item LULLING_OIL;
    public static Item ARROGANT_IRON_FLASK;
    public static Item RAVENOUS_GOLD_FLASK;
    public static Item SEETHING_STEEL_FLASK;
    public static Item COVETOUS_COPPER_FLASK;
    public static Item LISTLESS_LEAD_FLASK;
    public static Item EMBER_DRAUGHT;
    public static Item STILLWATER;
    public static Item BULWARK_ELIXIR;
    public static Item CLOTTING_DRAUGHT;
    public static Item INSIGHT_ELIXIR;
    public static Item CLARITY_DRAUGHT;

    public static ShieldingApparatusItem LESSER_SHIELDING_APPARATUS;
    public static ShieldingApparatusItem GREATER_SHIELDING_APPARATUS;
    public static ShieldingApparatusItem SUPREME_SHIELDING_APPARATUS;
    public static final Map<ApparatusComponent, ApparatusComponentItem> APPARATUS_COMPONENTS = new EnumMap<>(ApparatusComponent.class);

    public static final List<Item> CREATIVE_TAB_ITEMS = new ArrayList<>();
    /** Stacks shown in the creative tab right after their item, such as a filled cell after the empty one. */
    public static final Map<Item, List<Supplier<ItemStack>>> CREATIVE_TAB_VARIANTS = new HashMap<>();

    public static void addCreativeVariant(Item item, Supplier<ItemStack> stack)
    {
        CREATIVE_TAB_VARIANTS.computeIfAbsent(item, key -> new ArrayList<>()).add(stack);
    }

    public static void registerItems()
    {
        VOID_HEART = registerItem("void_heart", VoidHeartItem::new);
        VOID_AMALGAM = registerItem("void_amalgam", VoidAmalgamItem::new);
        VOID_PEARL = registerItem("void_pearl", VoidPearlItem::new);

        PORTAL_CORE = registerItem("portal_core", PortalCoreItem::new);

        VOID_KEY = registerItem("void_key", VoidKeyItem::new);
        RIFT_KEY = registerItem("rift_key", RiftKeyItem::new);
        PERMEABLE_BARRIER = registerItem("permeable_barrier_item", PermeableBarrierItem::new);
        SHOULDER_EYE = registerItem("shoulder_eye", ShoulderEyeItem::new);
        WRAITH_VEIL = registerItem("wraith_veil", properties -> new WraithVeilItem(properties, WallPassagePlan.Bore.VEIL));
        WRAITH_PALL = registerItem("wraith_pall", properties -> new WraithVeilItem(properties, WallPassagePlan.Bore.PALL));
        LEVITATION_BELT = registerItem("levitation_belt", LevitationBeltItem::new);
        LEY_DIVINING_ROD = registerItem("ley_divining_rod", LeyDiviningRodItem::new);
        KNOWLEDGE_TABLET = registerItem("knowledge_tablet", KnowledgeTabletItem::new);
        BLESSED_CONTRAPTION = registerItem("blessed_contraption", BlessedContraptionItem::new);
        VOID_BLIGHT_RAPIER = registerItem("void_blight_rapier", BlightRapierItem::new);
        VOID_BLIGHT_SCYTHE = registerItem("void_blight_scythe", BlightScytheItem::new);
        VOID_BLIGHT_SPEAR = registerItem("void_blight_spear", BlightSpearItem::new);
        VOID_BLIGHT_CROSSBOW = registerItem("void_blight_crossbow", BlightCrossbowItem::new);
        WARP_BLIGHT_RAPIER = registerItem("warp_blight_rapier", WarpRapierItem::new);
        WARP_BLIGHT_SCYTHE = registerItem("warp_blight_scythe", WarpScytheItem::new);
        WARP_BLIGHT_SPEAR = registerItem("warp_blight_spear", WarpSpearItem::new);
        WARP_BLIGHT_CROSSBOW = registerItem("warp_blight_crossbow", WarpCrossbowItem::new);
        WARP_SHARD = registerItem("warp_shard", properties -> new LoreItem(properties.rarity(net.minecraft.world.item.Rarity.EPIC).fireResistant(),
                "voidheart.warp_shard.lore"));
        DARK_AMALGAM = registerItem("dark_amalgam", Item::new);

        OBSIDIAN_SHARD = registerItem("obsidian_shard", Item::new);
        ENDER_SHARD = registerItem("ender_shard", Item::new);
        WRAITH_INK = registerItem("wraith_ink", Item::new);
        UNDERWAY_KEY = registerItem("underway_key", UnderwayKeyItem::new);
        ARROGANT_IRON_INGOT = registerItem("arrogant_iron_ingot", Item::new);
        RAVENOUS_GOLD_INGOT = registerItem("ravenous_gold_ingot", Item::new);
        RAVENOUS_GOLD_NUGGET = registerItem("ravenous_gold_nugget", Item::new);
        SEETHING_STEEL_INGOT = registerItem("seething_steel_ingot", Item::new);
        VOID_HARDENED_PLATE = registerItem("void_hardened_plate", Item::new);
        STELLAR_CORONA = registerItem("stellar_corona", properties -> new net.voxelindustry.voidheart.common.content.shatterforge.StellarCoronaItem(
                properties.stacksTo(16).rarity(net.minecraft.world.item.Rarity.RARE)));
        COVETOUS_COPPER_INGOT = registerItem("covetous_copper_ingot", Item::new);
        LISTLESS_LEAD_INGOT = registerItem("listless_lead_ingot", Item::new);
        // Every sin fused into one metal at the forge, then raised at the altar through every essence pressed into matter
        VICIOUS_ORICHALCUM_INGOT = registerItem("vicious_orichalcum_ingot", properties -> new LoreItem(properties.rarity(net.minecraft.world.item.Rarity.RARE),
                "voidheart.vicious_orichalcum_ingot.lore"));
        ASCENDED_ORICHALCUM_INGOT = registerItem("ascended_orichalcum_ingot", properties -> new LoreItem(properties.rarity(net.minecraft.world.item.Rarity.EPIC),
                "voidheart.ascended_orichalcum_ingot.lore"));
        net.voxelindustry.voidheart.common.content.chthonian.ChthonianContent.registerItems();
        net.voxelindustry.voidheart.common.content.backportal.BackPortalContent.registerItems();
        net.voxelindustry.voidheart.common.content.travelanchor.TravelAnchorContent.registerItems();
        net.voxelindustry.voidheart.common.content.conquest.ConquestContent.registerItems();
        net.voxelindustry.voidheart.common.content.body.BodyContent.registerItems();
        net.voxelindustry.voidheart.common.content.underway.UnderwayTools.registerItems();
        net.voxelindustry.voidheart.common.content.palatine.wreck.WreckContent.registerItems();
        WRIGGLING_BRAIN = registerItem("wriggling_brain", Item::new);
        HEARTWOOD_KNOT = registerItem("heartwood_knot", Item::new);
        BANKED_EMBER = registerItem("banked_ember", Item::new);
        VOID_VEIN = registerItem("void_vein", properties -> new VoidGraftItem(properties, VoidGrafts.VEIN, "void_vein"));
        VOID_MARROW = registerItem("void_marrow", properties -> new VoidGraftItem(properties, VoidGrafts.MARROW, "void_marrow"));
        SKIN_OF_THE_VOID = registerItem("skin_of_the_void", properties -> new VoidGraftItem(properties, VoidGrafts.SKIN, "skin_of_the_void"));
        SHADOW_FLESH = registerItem("shadow_flesh", net.voxelindustry.voidheart.common.content.shadowflesh.ShadowFleshItem::new);
        for (int arm = 0; arm < AVENGING_REACH.length; arm++)
        {
            int number = arm + 1;
            AVENGING_REACH[arm] = registerItem("avenging_reach_" + number, properties -> new AvengingReachItem(properties, number));
        }
        IDEA_ABOUT_THE_VOID = registerItem("idea_about_the_void", properties -> new InsightItem(properties.rarity(net.minecraft.world.item.Rarity.UNCOMMON), 1, 2));
        SPARK_OF_UNDERSTANDING = registerItem("spark_of_understanding", properties -> new InsightItem(properties.rarity(net.minecraft.world.item.Rarity.RARE), 4, 6));
        EPIPHANY = registerItem("epiphany", properties -> new InsightItem(properties.rarity(net.minecraft.world.item.Rarity.EPIC), 10, 14));
        CONTRAVOID_AMPOULE = registerItem("contravoid_ampoule", properties -> new net.voxelindustry.voidheart.common.content.essence.ContravoidAmpouleItem(properties.stacksTo(16)));
        TAINTED_BREAKTHROUGH = registerItem("tainted_breakthrough", properties -> new InsightItem(properties.rarity(net.minecraft.world.item.Rarity.EPIC), 10, 15));
        AZURIUM_SHARD = registerItem("azurium_shard", properties -> new LoreItem(properties, "voidheart.azurium_shard.lore"));
        RUBRUM_SHARD = registerItem("rubrum_shard", properties -> new LoreItem(properties, "voidheart.rubrum_shard.lore"));
        MEMORIAM_SHARD = registerItem("memoriam_shard", properties -> new LoreItem(properties, "voidheart.memoriam_shard.lore"));
        KERNACIAN_CORE = registerItem("kernacian_core", properties -> new KernacianCoreItem(properties.rarity(net.minecraft.world.item.Rarity.EPIC)));
        SYNTHETIC_KERNACIAN_CORE = registerItem("synthetic_kernacian_core", properties -> new LoreItem(properties.rarity(net.minecraft.world.item.Rarity.EPIC),
                "voidheart.synthetic_kernacian_core.lore"));
        PORTOLAN = registerItem("portolan", properties -> new net.voxelindustry.voidheart.common.content.trawler.PortolanItem(properties.stacksTo(1)
                .rarity(net.minecraft.world.item.Rarity.EPIC)));
        WEEPERS_VEIL = registerItem("weepers_veil", net.voxelindustry.voidheart.common.content.shores.pilgrim.WeepersVeilItem::new);
        FERRYMANS_OAR = registerItem("ferrymans_oar", net.voxelindustry.voidheart.common.content.shores.pilgrim.FerrymansOarItem::new);
        LAMPLIGHTERS_SNUFFER = registerItem("lamplighters_snuffer", net.voxelindustry.voidheart.common.content.shores.pilgrim.LamplightersSnufferItem::new);
        TALLYMANS_LEDGER = registerItem("tallymans_ledger", net.voxelindustry.voidheart.common.content.shores.pilgrim.TallymansLedgerItem::new);
        ALMONERS_PURSE = registerItem("almoners_purse", net.voxelindustry.voidheart.common.content.shores.pilgrim.AlmonersPurseItem::new);
        THURIFERS_CENSER = registerItem("thurifers_censer", net.voxelindustry.voidheart.common.content.shores.pilgrim.ThurifersCenserItem::new);
        PRECENTORS_BATON = registerItem("precentors_baton", net.voxelindustry.voidheart.common.content.shores.pilgrim.PrecentorsBatonItem::new);
        net.voxelindustry.voidheart.common.content.palatine.mask.KeeperMasks.registerItems();
        DAEDALUS_CARVING_FRAGMENT = registerItem("daedalus_carving_fragment", properties -> new net.voxelindustry.voidheart.common.content.carving.CarvingFragmentItem(
                properties.rarity(net.minecraft.world.item.Rarity.RARE), net.voxelindustry.voidheart.common.content.carving.CarvingKind.DAEDALUS));
        SHORES_MOSAIC_FRAGMENT = registerItem("shores_mosaic_fragment", properties -> new net.voxelindustry.voidheart.common.content.carving.CarvingFragmentItem(
                properties.rarity(net.minecraft.world.item.Rarity.RARE), net.voxelindustry.voidheart.common.content.carving.CarvingKind.SHORES));
        STUDY_LEAF = registerItem("study_leaf", net.voxelindustry.voidheart.common.content.atelier.StudyLeafItem::new);
        FOLIO = registerItem("folio", net.voxelindustry.voidheart.common.content.shores.FolioItem::new);
        STELE_RUBBING = registerItem("stele_rubbing", net.voxelindustry.voidheart.common.content.palatine.stele.SteleRubbingItem::new);
        BLACK_BLOOD = registerItem("black_blood", properties -> new Item(properties.stacksTo(16).craftRemainder(Items.GLASS_BOTTLE)));
        PILGRIM_CLOTH = registerItem("pilgrim_cloth", Item::new);
        COVENANT_BANNER = registerItem("covenant_banner", properties -> new net.voxelindustry.voidheart.common.content.shores.banner.CovenantBannerItem(properties.stacksTo(1)
                .rarity(net.minecraft.world.item.Rarity.RARE)));
        GRAPNEL = registerItem("grapnel", properties -> new net.voxelindustry.voidheart.common.content.shores.dredge.GrapnelItem(properties.durability(64)));
        TIDE_LENS = registerItem("tide_lens", properties -> new LoreItem(properties.stacksTo(1).rarity(net.minecraft.world.item.Rarity.RARE),
                "voidheart.tide_lens.lore", "voidheart.tide_lens.use"));

        SALT = registerItem("salt", properties -> new SaltItem(properties, "voidheart.salt.lore", "voidheart.salt.use"));
        QUICKSILVER = registerItem("quicksilver", Item::new);
        SEARING_OIL = registerItem("searing_oil", properties -> new OilFlaskItem(properties.stacksTo(16), OilType.SEARING, "voidheart.searing_oil.lore", "voidheart.oil_flask.lore"));
        CONCUSSIVE_OIL = registerItem("concussive_oil", properties -> new OilFlaskItem(properties.stacksTo(16), OilType.CONCUSSIVE, "voidheart.concussive_oil.lore", "voidheart.oil_flask.lore"));
        ROOTING_OIL = registerItem("rooting_oil", properties -> new OilFlaskItem(properties.stacksTo(16), OilType.ROOTING, "voidheart.rooting_oil.lore", "voidheart.oil_flask.lore"));
        BARBED_OIL = registerItem("barbed_oil", properties -> new OilFlaskItem(properties.stacksTo(16), OilType.BARBED, "voidheart.barbed_oil.lore", "voidheart.oil_flask.lore"));
        LULLING_OIL = registerItem("lulling_oil", properties -> new OilFlaskItem(properties.stacksTo(16), OilType.LULLING, "voidheart.lulling_oil.lore", "voidheart.oil_flask.lore"));
        ARROGANT_IRON_FLASK = registerFlask(SinVessel.ARROGANT_IRON);
        RAVENOUS_GOLD_FLASK = registerFlask(SinVessel.RAVENOUS_GOLD);
        SEETHING_STEEL_FLASK = registerFlask(SinVessel.SEETHING_STEEL);
        COVETOUS_COPPER_FLASK = registerFlask(SinVessel.COVETOUS_COPPER);
        LISTLESS_LEAD_FLASK = registerFlask(SinVessel.LISTLESS_LEAD);
        KERNACIAN_OIL = registerItem("kernacian_oil", properties -> new OilFlaskItem(properties.stacksTo(16).rarity(net.minecraft.world.item.Rarity.EPIC), OilType.KERNACIAN,
                "voidheart.kernacian_oil.lore", "voidheart.oil_flask.lore"));
        ARCANE_OIL = registerItem("arcane_oil", properties -> new OilFlaskItem(properties.stacksTo(16), OilType.ARCANE, "voidheart.arcane_oil.lore", "voidheart.oil_flask.lore"));
        EMBER_DRAUGHT = registerItem("ember_draught", properties -> new LoreItem(Elixirs.emberDraught(properties), "voidheart.ember_draught.lore"));
        STILLWATER = registerItem("stillwater", properties -> new LoreItem(Elixirs.stillwater(properties), "voidheart.stillwater.lore"));
        BULWARK_ELIXIR = registerItem("bulwark_elixir", properties -> new LoreItem(Elixirs.bulwark(properties), "voidheart.bulwark_elixir.lore"));
        CLOTTING_DRAUGHT = registerItem("clotting_draught", properties -> new LoreItem(Elixirs.clotting(properties), "voidheart.clotting_draught.lore"));
        INSIGHT_ELIXIR = registerItem("insight_elixir", properties -> new LoreItem(Elixirs.insight(properties), "voidheart.insight_elixir.lore"));
        CLARITY_DRAUGHT = registerItem("clarity_draught", properties -> new LoreItem(Elixirs.clarity(properties), "voidheart.clarity_draught.lore"));

        LESSER_SHIELDING_APPARATUS = registerItem("lesser_shielding_apparatus", properties -> new ShieldingApparatusItem(properties, ApparatusTier.LESSER));
        GREATER_SHIELDING_APPARATUS = registerItem("greater_shielding_apparatus",
                properties -> new ShieldingApparatusItem(properties.rarity(net.minecraft.world.item.Rarity.UNCOMMON), ApparatusTier.GREATER));
        SUPREME_SHIELDING_APPARATUS = registerItem("supreme_shielding_apparatus",
                properties -> new ShieldingApparatusItem(properties.rarity(net.minecraft.world.item.Rarity.RARE), ApparatusTier.SUPREME));
        for (var component : ApparatusComponent.values())
            APPARATUS_COMPONENTS.put(component, registerItem(component.itemName(), properties -> new ApparatusComponentItem(properties, component)));
    }

    public static void registerSpawnEggs()
    {
        registerSpawnEgg("void_skeleton", VoidHeartEntities.VOID_SKELETON);
        registerSpawnEgg("void_ghoul", VoidHeartEntities.VOID_GHOUL);
        registerSpawnEgg("wraith", VoidHeartEntities.WRAITH);
        registerSpawnEgg("corrupted_crab_small", VoidHeartEntities.CORRUPTED_CRAB_SMALL);
        registerSpawnEgg("corrupted_crab_medium", VoidHeartEntities.CORRUPTED_CRAB_MEDIUM);
        registerSpawnEgg("corrupted_crab_large", VoidHeartEntities.CORRUPTED_CRAB_LARGE);
        registerSpawnEgg("corrupted_barnacle", VoidHeartEntities.CORRUPTED_BARNACLE);
        registerSpawnEgg("fallen_novice", VoidHeartEntities.FALLEN_NOVICE);
        registerSpawnEgg("fallen_adept", VoidHeartEntities.FALLEN_ADEPT);
        registerSpawnEgg("fallen_elder", VoidHeartEntities.FALLEN_ELDER);
        registerSpawnEgg("fallen_guard", VoidHeartEntities.FALLEN_GUARD);
        registerSpawnEgg("fallen_hallebardier", VoidHeartEntities.FALLEN_HALLEBARDIER);
        registerSpawnEgg("fallen_knight", VoidHeartEntities.FALLEN_KNIGHT);
        registerSpawnEgg("apostle", VoidHeartEntities.APOSTLE);
        registerSpawnEgg("wyvern", VoidHeartEntities.WYVERN);
        registerSpawnEgg("keep_sapper", VoidHeartEntities.KEEP_SAPPER);
        registerSpawnEgg("eye_maw", VoidHeartEntities.EYE_MAW);
        registerSpawnEgg("large_eye_maw", VoidHeartEntities.LARGE_EYE_MAW);
        registerSpawnEgg("arcane_eye", VoidHeartEntities.ARCANE_EYE);
        registerSpawnEgg("stalking_wraith", VoidHeartEntities.STALKING_WRAITH);
        registerSpawnEgg("wraith_scarab", VoidHeartEntities.WRAITH_SCARAB);
        registerSpawnEgg("wraith_beast", VoidHeartEntities.WRAITH_BEAST);
        registerSpawnEgg("fallen_bishop", VoidHeartEntities.FALLEN_BISHOP);
        registerSpawnEgg("malignant_boulder", VoidHeartEntities.MALIGNANT_BOULDER);
        registerSpawnEgg("legionary", VoidHeartEntities.LEGIONARY);
        registerSpawnEgg("centurion", VoidHeartEntities.CENTURION);
        registerSpawnEgg("kernacian_dragoon", VoidHeartEntities.KERNACIAN_DRAGOON);
        registerSpawnEgg("ingrown", VoidHeartEntities.INGROWN);
        registerSpawnEgg("conductor", VoidHeartEntities.CONDUCTOR);
        registerSpawnEgg("crier", VoidHeartEntities.CRIER);
        registerSpawnEgg("diver", VoidHeartEntities.DIVER);
        registerSpawnEgg("registrar", VoidHeartEntities.REGISTRAR);
        registerSpawnEgg("pendulum", VoidHeartEntities.PENDULUM);
        registerSpawnEgg("lesser_shoggoth", VoidHeartEntities.LESSER_SHOGGOTH);
        registerSpawnEgg("vile_flesh_mass", VoidHeartEntities.VILE_FLESH_MASS);
        registerSpawnEgg("glutton", VoidHeartEntities.GLUTTON);
        registerSpawnEgg("gyre", VoidHeartEntities.GYRE);
        registerSpawnEgg("votary", VoidHeartEntities.VOTARY);
        registerSpawnEgg("usher", VoidHeartEntities.USHER);
        registerSpawnEgg("pallbearer", net.voxelindustry.voidheart.common.content.palatine.keeper.KeeperContent.PALLBEARER);
        registerSpawnEgg("verger", net.voxelindustry.voidheart.common.content.palatine.keeper.KeeperContent.VERGER);
        registerSpawnEgg("footman", net.voxelindustry.voidheart.common.content.palatine.footman.FootmanContent.FOOTMAN);
        registerSpawnEgg("nightjar", net.voxelindustry.voidheart.common.content.palatine.keeper.KeeperContent.NIGHTJAR);
        registerSpawnEgg("gisant", net.voxelindustry.voidheart.common.content.palatine.keeper.KeeperContent.GISANT);
        registerSpawnEgg("high_seneschal", net.voxelindustry.voidheart.common.content.palatine.seneschal.SeneschalContent.SENESCHAL);
        registerSpawnEgg("forge_master", net.voxelindustry.voidheart.common.content.palatine.forge.ForgeContent.MASTER);
        registerSpawnEgg("quickening", net.voxelindustry.voidheart.common.content.palatine.quickening.QuickeningContent.QUICKENING);
        registerSpawnEgg("handmaiden", net.voxelindustry.voidheart.common.content.palatine.keeper.KeeperContent.HANDMAIDEN);
        registerSpawnEgg("treant", VoidHeartEntities.TREANT);
        registerSpawnEgg("marionette_soldier", VoidHeartEntities.MARIONETTE_SOLDIER);
        registerSpawnEgg("marionette_dancer", VoidHeartEntities.MARIONETTE_DANCER);
        registerSpawnEgg("marionette_jester", VoidHeartEntities.MARIONETTE_JESTER);
        registerSpawnEgg("sentinel_statue", VoidHeartEntities.SENTINEL_STATUE);
        registerSpawnEgg("foreman", VoidHeartEntities.FOREMAN);
        registerSpawnEgg("seneschal", VoidHeartEntities.SENESCHAL);
        registerSpawnEgg("aurochs", VoidHeartEntities.AUROCHS);
        registerSpawnEgg("penitent", VoidHeartEntities.PENITENT);
        registerSpawnEgg("sandclad", VoidHeartEntities.SANDCLAD);
        registerSpawnEgg("peacock", VoidHeartEntities.PEACOCK);
        registerSpawnEgg("understudy", VoidHeartEntities.UNDERSTUDY);
        registerSpawnEgg("cantor", VoidHeartEntities.CANTOR);
        registerSpawnEgg("undertow", VoidHeartEntities.UNDERTOW);
        registerSpawnEgg("cap_mother", VoidHeartEntities.CAP_MOTHER);
        registerSpawnEgg("colony_bell", VoidHeartEntities.COLONY_BELL);
        registerSpawnEgg("lammergeier", VoidHeartEntities.LAMMERGEIER);
        registerSpawnEgg("taken", VoidHeartEntities.TAKEN);
        registerSpawnEgg("captive", VoidHeartEntities.CAPTIVE);
        registerSpawnEgg("herald", VoidHeartEntities.HERALD);
        registerSpawnEgg("standard", VoidHeartEntities.STANDARD);
        registerSpawnEgg("novice", VoidHeartEntities.NOVICE);
        registerSpawnEgg("wreck_engine", VoidHeartEntities.WRECK_ENGINE);
        registerSpawnEgg("gleaner", VoidHeartEntities.GLEANER);
        registerSpawnEgg("backwash", VoidHeartEntities.BACKWASH);
        registerSpawnEgg("wreckbound", VoidHeartEntities.WRECKBOUND);
        registerSpawnEgg("unraised_husk", VoidHeartEntities.UNRAISED_HUSK);
    }

    private static void registerSpawnEgg(String mob, EntityType<?> type)
    {
        SPAWN_EGGS.add(registerItem(mob + "_spawn_egg", properties -> new SpawnEggItem(properties.spawnEgg(type))));
    }

    /**
     * A sin-metal flask, set in the athanor in place of a glass bottle.
     */
    private static Item registerFlask(SinVessel vessel)
    {
        return registerItem(vessel.flaskName(), properties -> new LoreItem(properties.stacksTo(16), vessel.traitKey(), "voidheart.sin_flask.lore"));
    }

    public static <T extends Item> T registerItem(String name, Function<Properties, T> factory)
    {
        return registerItem(Identifier.fromNamespaceAndPath(VoidHeart.MODID, name), factory);
    }

    /** Registers an item the mod makes under another namespace, an addon's frame of its own form. */
    public static <T extends Item> T registerItem(Identifier identifier, Function<Properties, T> factory)
    {
        var item = Registry.register(BuiltInRegistries.ITEM, identifier, factory.apply(new Properties().setId(ResourceKey.create(Registries.ITEM, identifier))));
        CREATIVE_TAB_ITEMS.add(item);
        return item;
    }
}
