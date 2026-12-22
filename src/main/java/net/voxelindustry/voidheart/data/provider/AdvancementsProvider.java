package net.voxelindustry.voidheart.data.provider;

import net.fabricmc.fabric.api.datagen.v1.FabricPackOutput;
import net.fabricmc.fabric.api.datagen.v1.provider.FabricAdvancementProvider;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementRequirements;
import net.minecraft.advancements.AdvancementType;
import net.minecraft.advancements.DisplayInfo;
import net.minecraft.advancements.predicates.entity.EntityPredicate;
import net.minecraft.advancements.triggers.ChangeDimensionTrigger;
import net.minecraft.advancements.triggers.Criterion;
import net.minecraft.advancements.triggers.InventoryChangeTrigger;
import net.minecraft.advancements.triggers.KilledTrigger;
import net.minecraft.core.ClientAsset;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.level.ItemLike;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.common.advancement.BiomeVisitTrigger;
import net.voxelindustry.voidheart.common.advancement.Milestone;
import net.voxelindustry.voidheart.common.advancement.MilestoneTrigger;
import net.voxelindustry.voidheart.common.content.armor.VoidArmorContent;
import net.voxelindustry.voidheart.common.content.crystal.CrystalContent;
import net.voxelindustry.voidheart.common.content.hoard.HoardContent;
import net.voxelindustry.voidheart.common.content.portalframe.PortalLinkCriterion;
import net.voxelindustry.voidheart.common.content.research.BoundlessContent;
import net.voxelindustry.voidheart.common.content.secondheart.ventricle.TwinVentricleContent;
import net.voxelindustry.voidheart.common.content.works.WorksContent;
import net.voxelindustry.voidheart.common.content.rune.RuneContent;
import net.voxelindustry.voidheart.common.energy.furnace.VoidFurnaceContent;
import net.voxelindustry.voidheart.common.energy.gnawer.GnawerContent;
import net.voxelindustry.voidheart.common.energy.pearl.PearlContent;
import net.voxelindustry.voidheart.common.energy.reactor.ContravoidReactorContent;
import net.voxelindustry.voidheart.common.energy.superfluid.SuperfluidContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;
import net.voxelindustry.voidheart.common.world.dungeon.VoidDungeons;
import org.jspecify.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

import static net.minecraft.advancements.AdvancementType.CHALLENGE;
import static net.minecraft.advancements.AdvancementType.GOAL;
import static net.minecraft.advancements.AdvancementType.TASK;
import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Three tabs: VoidHeart follows the altar, the pocket and what is built from them; The Beyond follows the dungeons, the Daedalus and what lies under
 * it; Artifices follows the tools and weapons a player carries. Titles and descriptions are {@code advancements.voidheart.<id>.title|description}.
 */
public class AdvancementsProvider extends FabricAdvancementProvider
{
    private static final List<String> DUNGEON_THEMES  = List.of("between", "cathedral", "depths", "forest", "foundry", "geode", "glassed", "monastery", "mycosis", "palace", "rime", "salt_pits", "temple", "theatre");
    private static final List<String> DAEDALUS_THEMES = List.of("archive", "chasm", "cistern", "gallery", "stairwell", "warren", "writhing");

    private Consumer<AdvancementHolder> out;
    private HolderGetter<EntityType<?>> entityTypes;

    public AdvancementsProvider(FabricPackOutput output, CompletableFuture<HolderLookup.Provider> registryLookup)
    {
        super(output, registryLookup);
    }

    @Override
    public void generateAdvancement(HolderLookup.Provider registryLookup, Consumer<AdvancementHolder> consumer)
    {
        out = consumer;
        entityTypes = registryLookup.lookupOrThrow(Registries.ENTITY_TYPE);
        voidHeartTab();
        beyondTab();
        artificesTab();
    }

    private void voidHeartTab()
    {
        var root = root("root", VoidHeartBlocks.VOIDSTONE, "block/voidstone", "got_voidstone", has(VoidHeartBlocks.VOIDSTONE));

        var tablet = kept(root, "knowledge_tablet", "got_knowledge_tablet", VoidHeartItems.KNOWLEDGE_TABLET, true, has(VoidHeartItems.KNOWLEDGE_TABLET));
        var research = task(tablet, "research", VoidHeartBlocks.KNOWLEDGE_REPOSITORY, TASK, reached(Milestone.RESEARCH));
        task(research, "crystal_habit", CrystalContent.CRYSTAL_CRADLE, TASK, reached(Milestone.CRYSTAL_HABIT));
        task(research, "boundless_memoriam", BoundlessContent.BOUNDLESS_MEMORIAM, GOAL, has(BoundlessContent.BOUNDLESS_MEMORIAM));

        var altar = kept(root, "altar", "got_altar", VoidHeartBlocks.VOID_ALTAR, false, has(VoidHeartBlocks.VOID_ALTAR));
        kept(altar, "experience_skull", "got_experience_skull", VoidHeartBlocks.EXPERIENCE_SKULL, false, has(VoidHeartBlocks.EXPERIENCE_SKULL));
        kept(altar, "inventory_inserter", "got_inventory_inserter", VoidHeartBlocks.INVENTORY_INSERTER, false, has(VoidHeartBlocks.INVENTORY_INSERTER));
        task(altar, "sin_infusion", VoidHeartItems.ARROGANT_IRON_INGOT, TASK, reached(Milestone.SIN_INFUSION));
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
        node(pocket, "second_heart", TwinVentricleContent.HEART_CRADLE, CHALLENGE, true, false, Map.of("rite", reached(Milestone.SECOND_HEART)));

        var coffer = task(pocket, "hoard_coffer", HoardContent.HOARD_COFFER, TASK, has(HoardContent.HOARD_COFFER));
        var officiant = task(coffer, "officiant", WorksContent.OFFICIANT, TASK, has(WorksContent.OFFICIANT));
        task(officiant, "reckoning", WorksContent.MEMORIAM_LENS, GOAL, reached(Milestone.RECKONING));

        var relay = task(pocket, "ravenous_relay", VoidHeartBlocks.RAVENOUS_RELAY, TASK, has(VoidHeartBlocks.RAVENOUS_RELAY));
        task(relay, "wrought_anchor", VoidHeartBlocks.WROUGHT_ANCHOR, TASK, has(VoidHeartBlocks.WROUGHT_ANCHOR));
        task(relay, "void_furnace", VoidFurnaceContent.VOID_FURNACE, TASK, has(VoidFurnaceContent.VOID_FURNACE));
        task(relay, "gnawer", GnawerContent.GNAWER, TASK, has(GnawerContent.GNAWER));
        task(relay, "infestation_cleared", VoidHeartBlocks.VILE_FLESH, GOAL, reached(Milestone.INFESTATION_CLEARED));
        var reactor = task(relay, "contravoid_reactor", ContravoidReactorContent.CONTRAVOID_REACTOR_CORE, GOAL, has(ContravoidReactorContent.CONTRAVOID_REACTOR_CORE));
        var pearl = task(reactor, "collapsing_pearl", PearlContent.COLLAPSING_RUBRUM_PEARL, TASK, has(PearlContent.COLLAPSING_RUBRUM_PEARL));
        task(pearl, "superfluid", SuperfluidContent.TESSERACT, GOAL, reached(Milestone.SUPERFLUID_DRAWN));
    }

    private void beyondTab()
    {
        var root = root("beyond", VoidHeartBlocks.ARMILLARY_CORE, "block/voidstone_bricks", "assembled", reached(Milestone.ARMILLARY_ASSEMBLED));

        var dungeons = task(root, "dungeons", item("voidstone_engraved_eye"), TASK,
                ChangeDimensionTrigger.TriggerInstance.changedDimensionTo(VoidDungeons.WORLD_KEY));
        var themes = new LinkedHashMap<String, Criterion<?>>();
        DUNGEON_THEMES.forEach(theme -> themes.put(theme, inBiome("dungeon_" + theme)));
        node(dungeons, "dungeon_themes", item("voidstone_starred"), CHALLENGE, false, false, themes);
        task(dungeons, "treant", VoidHeartBlocks.DORMANT_TREANT, TASK, killed(VoidHeartEntities.TREANT));
        task(dungeons, "arcane_eye", item("arcane_eye_spawn_egg"), TASK, killed(VoidHeartEntities.ARCANE_EYE));
        task(dungeons, "wraith_beast", item("wraith_beast_spawn_egg"), TASK, killed(VoidHeartEntities.WRAITH_BEAST));

        var daedalus = node(dungeons, "daedalus", item("daedalus_lantern"), GOAL, true, false,
                Map.of("entered", ChangeDimensionTrigger.TriggerInstance.changedDimensionTo(VoidDaedalus.WORLD_KEY)));
        var districts = new LinkedHashMap<String, Criterion<?>>();
        DAEDALUS_THEMES.forEach(theme -> districts.put(theme, inBiome("daedalus_" + theme)));
        node(daedalus, "daedalus_themes", item("daedalus_orrery"), CHALLENGE, false, false, districts);
        task(daedalus, "kernacian_dragoon", VoidHeartItems.KERNACIAN_CORE, CHALLENGE, killed(VoidHeartEntities.KERNACIAN_DRAGOON));
        task(daedalus, "blessed_contraption", VoidHeartItems.BLESSED_CONTRAPTION, GOAL, has(VoidHeartItems.BLESSED_CONTRAPTION));

        var shroud = task(daedalus, "shroud_passage", VoidHeartBlocks.SHROUD_ALTAR, TASK, reached(Milestone.SHROUD_PASSAGE));
        task(shroud, "dullahan", VoidHeartBlocks.SARCOPHAGUS, GOAL, killed(VoidHeartEntities.DULLAHAN));

        var hatch = task(daedalus, "hatch_opened", VoidHeartItems.UNDERWAY_KEY, TASK, reached(Milestone.HATCH_OPENED));
        var underway = task(hatch, "underway", VoidHeartBlocks.UNDERWAY_HATCH, TASK, inBiome("underway"));
        task(underway, "section_restored", VoidHeartItems.RUBRUM_SHARD, TASK, reached(Milestone.SECTION_RESTORED));

        var temple = hidden(underway, "temple_found", item("underway_teeth_idol"), TASK, reached(Milestone.TEMPLE_FOUND));
        var mosaic = hidden(temple, "mosaic_passage", VoidHeartItems.WRAITH_VEIL, TASK, reached(Milestone.MOSAIC_PASSAGE));
        hidden(mosaic, "vile_flesh_mass", item("vile_flesh_mass_spawn_egg"), GOAL, killed(VoidHeartEntities.VILE_FLESH_MASS));

        var atelier = task(underway, "atelier", VoidHeartBlocks.ATELIER_ASHLAR, TASK, inBiome("atelier"));
        var door = task(atelier, "atelier_door", VoidHeartItems.KERNACIAN_CORE, TASK, reached(Milestone.ATELIER_DOOR));
        var mess = task(door, "kernacian_mess", VoidHeartItems.PORTOLAN, CHALLENGE, killed(VoidHeartEntities.KERNACIAN_MESS));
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

        // The Klein Star is a litany now, cast from a Rune Staff rather than held
        task(root, "klein_star", RuneContent.RUNE_STAFF, CHALLENGE, reached(Milestone.KLEIN_STAR));
        var voidBlight = anyOf(root, "void_blight", VoidHeartItems.VOID_BLIGHT_RAPIER, GOAL,
                VoidHeartItems.VOID_BLIGHT_RAPIER, VoidHeartItems.VOID_BLIGHT_SCYTHE, VoidHeartItems.VOID_BLIGHT_SPEAR, VoidHeartItems.VOID_BLIGHT_CROSSBOW);
        anyOf(voidBlight, "warp_blight", VoidHeartItems.WARP_BLIGHT_RAPIER, CHALLENGE, VoidHeartItems.WARP_BLIGHT_RAPIER, VoidHeartItems.WARP_BLIGHT_SCYTHE,
                VoidHeartItems.WARP_BLIGHT_SPEAR, VoidHeartItems.WARP_BLIGHT_CROSSBOW);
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

    private Criterion<?> killed(EntityType<?> type)
    {
        return KilledTrigger.TriggerInstance.playerKilledEntity(EntityPredicate.Builder.entity().of(entityTypes, type));
    }

    private static Criterion<?> inBiome(String name)
    {
        return BiomeVisitTrigger.Conditions.in(name);
    }
}
