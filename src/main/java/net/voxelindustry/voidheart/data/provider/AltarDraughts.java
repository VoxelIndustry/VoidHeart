package net.voxelindustry.voidheart.data.provider;

import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import net.voxelindustry.voidheart.common.content.essence.OfferingHarvest;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * The essence each late altar rite drinks, by recipe name. Every rite a tier-3 research unlocks drinks one aspect by its family: Fiery for war and
 * furnaces, Stillness for wards and sight, Suffering for flesh, Contravoid for what the reactor's research brings. The early rites making ender
 * pearls and blaze rods drink too, so they wait for the relays. Rites that once drained experience skulls drink Offering beside their aspect.
 */
final class AltarDraughts
{
    private final Map<String, Map<EssenceType, Integer>> draughts = new HashMap<>();
    private final Set<String> used = new HashSet<>();

    AltarDraughts()
    {
        fiery(2_000, "athanor", "void_armor_base", "ravenous_digging",
                "sin_infusion_pride", "sin_infusion_wrath", "sin_infusion_gluttony", "sin_infusion_sloth", "sin_infusion_greed");
        fiery(6_000, "void_armor", "void_armor_from_synthetic_core");
        // A Core is lit to move a body as the frame built round it is
        fiery(4_000, "synthetic_kernacian_core");
        // Twice the body, eight legs of it
        fiery(8_000, "folded_scorpion");
        fiery(2_000, "scorpion_dock");
        fiery(1_500, "armor_battery_cell");
        fiery(3_000, "armor_exoskeleton_power", "armor_arc_conductor");
        // A blaze's fire has to come from somewhere when no blaze gives it
        fiery(1_000, "blaze_rod");
        // A star bound to burn in a forge is lit with what it will burn
        fiery(5_000, "stellar_corona");
        // What hurries every later rite is hurried into being, half a ring at a time
        fiery(3_000, "accretion_ring");

        stillness(2_000, "sin_cleansing", "greater_shielding_apparatus", "armor_spectral_lens", "officiant", "memoriam_lens", "underway_key", "tide_lens");
        stillness(6_000, "supreme_shielding_apparatus");
        stillness(500, "hoard_shelf");
        stillness(1_000, "apparatus_ember_ward", "apparatus_arrow_ward", "apparatus_blast_ward", "apparatus_arcane_ward", "apparatus_grudge_ward",
                "armor_night_vision", "void_key");
        stillness(1_500, "apparatus_pulse_core", "apparatus_blink_core", "apparatus_stasis_core", "apparatus_mending_core", "hoard_coffer", "fold", "aspect_fold", "hoard_bag", "reckoning_bag", "void_door",
                "coalescing_plinth");
        stillness(3_000, "azurium_spike", "fouled_azurium_spike", "armor_levitation",
                "wrought_anchor", "armor_rune_mount", "armor_assault_staff");
        stillness(4_000, "deep_siphon", "rift_key", "boundless_vessel", "armor_inertial_anchor", "armor_walking_pylon", "reverse_field_fold",
                "armor_void_intake", "armor_ablative_plating");
        // A veil woven wide enough to part the stone round a frame
        stillness(3_000, "wraith_pall");
        // A tear folded small enough to carry, kept still until a death opens it
        stillness(1_500, "emergency_back_portal");
        // A way home held still against the depths' pull
        stillness(2_500, "travel_anchor");
        // A strain held to one pot, never to spread
        stillness(3_000, "glebe_pot");
        // What settles void energy into essence is primed with the first thing it settles into
        stillness(4_000, "pit_head");
        // A Greater slate remembers a heavier rune; a Supreme one is cut for what the reactor's research teaches
        stillness(2_000, "greater_slate", "graven_tablet");

        suffering(4_000, "void_marrow", "heart_cradle");
        // A rune made ready for the flesh drinks what flesh is paid in
        suffering(2_000, "graven_mark");
        suffering(8_000, "skin_of_the_void");
        // Flesh steeped in the void until it forgets it was ever solid
        put(EssenceRegistry.VOID, 7_000, "shadow_flesh");
        put(EssenceRegistry.VOID, 10_000, "far_hand");
        suffering(10_000, "shed_skin");
        stillness(12_000, "bearing");
        suffering(15_000, "unfinished_flesh");
        suffering(3_000, "meat_proxy", "fissure_seed");
        // Shards wrung back into a whole pearl, the way an Enderman's death once gave it
        suffering(1_000, "ender_pearl");

        // A frame drinks its form's essence: flesh Suffering, earth Stillness, metal Fiery
        suffering(2_000, "small_flesh_frame");
        stillness(2_000, "small_earth_frame");
        fiery(2_000, "small_metal_frame");
        suffering(4_000, "medium_flesh_frame");
        stillness(4_000, "medium_earth_frame");
        fiery(4_000, "medium_metal_frame");
        suffering(7_000, "large_flesh_frame");
        stillness(7_000, "large_earth_frame");
        fiery(7_000, "large_metal_frame");
        // A Wraith's is steeped in what it walks through
        put(EssenceRegistry.VOID, 2_000, "small_wraith_frame");
        put(EssenceRegistry.VOID, 4_000, "medium_wraith_frame");
        put(EssenceRegistry.VOID, 7_000, "large_wraith_frame");

        contravoid(3_000, "void_blight_crossbow", "void_blight_rapier", "void_blight_scythe", "void_blight_spear");
        contravoid(6_000, "warp_blight_rapier", "warp_blight_scythe", "warp_blight_spear", "warp_blight_crossbow");
        offering(4_000, "warp_blight_rapier", "warp_blight_scythe", "warp_blight_spear", "warp_blight_crossbow");
        contravoid(2_000, "contravoid_reactor_core", "tesseract");
        contravoid(3_000, "large_rubrum_cell");
        contravoid(3_000, "supreme_slate");
        // The fused sins are raised as an offering is made: what they took is given up
        offering(8_000, "ascended_orichalcum_ingot");
        // Raised past netherite: the template on the walkers' own stillness, each Firmament piece on what the Shores were offered
        stillness(3_000, "chthonian_upgrade_smithing_template");
        offering(6_000, "firmament_helmet", "firmament_chestplate", "firmament_leggings", "firmament_boots");

        // Fifteen levels of experience, 315 points, priced as Offering
        offering((int) OfferingHarvest.priceOf(315), "ravenous_digging", "sin_infusion_pride", "sin_infusion_wrath", "sin_infusion_gluttony", "sin_infusion_sloth", "sin_infusion_greed");
        // What hauls worlds home drinks what unmakes them
        contravoid(4_000, "trawler_crown");
        // What looks into the abyss is steeped in what it is made of
        contravoid(8_000, "well_heart");
        // A line that makes bodies without end is steeped in what each station works with
        offering(6_000, "score_drum", "skull_perch");
        fiery(6_000, "frame_press", "armoury");
        suffering(6_000, "blood_vat", "grafting_arms");
        fiery(10_000, "quickening_kiln");
        // What opens onto whole worlds is steeped in what unmakes them
        contravoid(12_000, "conquest_core");
        stillness(8_000, "dominion_lens");
        // What lights a star, and what is to be lit, are steeped in fire first
        fiery(8_000, "kindling_lance");
        fiery(12_000, "star_seed");
        // What holds the void off in the tunnels is steeped in what unmakes it
        contravoid(1_500, "contravoid_pylon");
        // What holds the void off for a minute, on less of the same
        contravoid(1_000, "disruption_spike");
        // What closes a breach's sky tear from afar is steeped in what unmakes it
        contravoid(5_000, "contravoid_cannon");
        // A world is made of every essence there is, and so is the thread spun from what was left of one
        fiery(1_500, "creation_thread");
        stillness(1_500, "creation_thread");
        suffering(1_500, "creation_thread");
        contravoid(1_500, "creation_thread");
        put(EssenceRegistry.VOID, 1_500, "creation_thread");
        offering(1_500, "creation_thread");
        // What holds time still drinks stillness
        stillness(5_000, "stasis_field");
    }

    private void fiery(int amount, String... recipes)
    {
        put(EssenceRegistry.FIERY, amount, recipes);
    }

    private void stillness(int amount, String... recipes)
    {
        put(EssenceRegistry.STILLNESS, amount, recipes);
    }

    private void suffering(int amount, String... recipes)
    {
        put(EssenceRegistry.SUFFERING, amount, recipes);
    }

    private void contravoid(int amount, String... recipes)
    {
        put(EssenceRegistry.CONTRAVOID, amount, recipes);
    }

    private void offering(int amount, String... recipes)
    {
        put(EssenceRegistry.OFFERING, amount, recipes);
    }

    private void put(EssenceType aspect, int amount, String... recipes)
    {
        for (var recipe : recipes)
        {
            if (draughts.computeIfAbsent(recipe, name -> new HashMap<>()).put(aspect, amount) != null)
                throw new IllegalStateException("Altar recipe " + recipe + " is given two draughts of " + aspect.identifier());
        }
    }

    /**
     * @return what the named altar recipe drinks, empty for an earlier rite
     */
    Map<EssenceType, Integer> of(String recipe)
    {
        var draught = draughts.get(recipe);
        if (draught == null)
            return Map.of();
        used.add(recipe);
        return draught;
    }

    /**
     * Fails datagen when a draught names a recipe that was never made, such as one renamed since.
     */
    void checkAllUsed()
    {
        var unused = new HashSet<>(draughts.keySet());
        unused.removeAll(used);
        if (!unused.isEmpty())
            throw new IllegalStateException("Altar draughts name recipes that do not exist: " + unused);
    }
}
