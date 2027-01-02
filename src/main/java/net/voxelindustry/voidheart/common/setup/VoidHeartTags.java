package net.voxelindustry.voidheart.common.setup;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.Structure;

public class VoidHeartTags
{
    public static TagKey<Block> PORTAL_INTERIOR_TAG = TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(MODID, "portal_interior"));

    public static TagKey<Block> PORTAL_FRAME_TAG = TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(MODID, "portal_frame"));

    public static TagKey<Block> ASPECT_STILLNESS_TAG = TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(MODID, "aspect_stillness"));
    public static TagKey<Block> ASPECT_FIERY_TAG = TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(MODID, "aspect_fiery"));

    /**
     * Flasks and bottles that can be set down on a block by sneaking with one in hand.
     */
    public static final TagKey<Item> PLACEABLE_FLASKS = TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(MODID, "placeable_flasks"));

    /**
     * Weapons a sin metal can be fused into at the altar. Each needs an inlay drawn in {@code SinInlayModels} too.
     */
    public static final TagKey<Item> SIN_INFUSABLE = TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(MODID, "sin_infusable"));

    /**
     * Weapons a slate can be set into at the Graving Table, whose rune answers on Strike or Kill.
     */
    public static final TagKey<Item> RUNE_WEAPONS = TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(MODID, "rune_weapons"));

    /**
     * Armor pieces a slate can be set into at the Graving Table, whose rune answers on Wound, Brink or Fall.
     */
    public static final TagKey<Item> RUNE_ARMOR = TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(MODID, "rune_armor"));

    /**
     * Metal armor a gallery's arc jumps to from beyond its aisle.
     */
    public static final TagKey<Item> CONDUCTS_ARCS = TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(MODID, "conducts_arcs"));
    /** The Underway's iron, which throws a Gunlayer's round on where stone would swallow it. */
    public static final TagKey<Block> RICOCHETS = TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(MODID, "ricochets"));
    /** Food a Ravenous tool that is a picky eater still lets feed its wielder in full. */
    public static final TagKey<Item> GILDED_FOOD = TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(MODID, "gilded_food"));
    /** The void's own stone, which an Earth creature mends on as it does on the overworld's. */
    public static final TagKey<Block> EARTH_GROUND = TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(MODID, "earth_ground"));
    /** The Writhing's living stone, which swallows whatever stays against it in the Daedalus. */
    public static final TagKey<Block> ENGULFING = TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(MODID, "engulfing"));

    /**
     * Tools Ravenous Gold can be fused into at the altar, to bite into the blocks beside the one they break. Only Gluttony goes on tools.
     */
    public static final TagKey<Item> SIN_DIGGABLE = TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(MODID, "sin_diggable"));

    /**
     * Everything salt can cleanse of a sin at the altar: infusable weapons and diggable tools.
     */
    public static final TagKey<Item> SIN_CLEANSABLE = TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(MODID, "sin_cleansable"));

    /**
     * Blocks a Ravenous tool's bite takes as one kind, so a mixed cave wall goes in one bite.
     */
    public static final TagKey<Block> BITE_TOGETHER = TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(MODID, "bite_together"));

    public static final TagKey<Item> PILLAR_PLACE_INSTEAD_OF_STORE = TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(MODID, "pillar_place_instead_of_store"));

    /** What a sanctum's pillar may hold once its guardian is dead. */
    public static final TagKey<Item> BLESSED_CONTRAPTIONS = TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(MODID, "blessed_contraptions"));

    /**
     * Items a player can come across in the world, so the research that also makes them never hides them.
     */
    public static final TagKey<Item> FOUND_IN_WORLD = TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(MODID, "found_in_world"));
    /** Found only below, in the dungeons, the Daedalus and what guards them: research pages show them dark until the player has held one. */
    public static final TagKey<Item> FOUND_BELOW    = TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(MODID, "found_below"));

    public static final TagKey<Item> KNOWLEDGE_FAINT = TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(MODID, "knowledge/faint"));
    public static final TagKey<Item> KNOWLEDGE_LUCID = TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(MODID, "knowledge/lucid"));
    public static final TagKey<Item> KNOWLEDGE_PROFOUND = TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(MODID, "knowledge/profound"));
    public static final TagKey<Item> KNOWLEDGE_TRANSCENDENT = TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(MODID, "knowledge/transcendent"));

    /**
     * Mobs that salt burns as they cross it.
     */
    public static final TagKey<EntityType<?>> SALT_BURNED = TagKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(MODID, "salt_burned"));
    /** What the Writhing's walls never swallow: wraiths pass through them, crawlers live on them, bosses shrug them off. */
    public static final TagKey<EntityType<?>> SLIPS_WRITHING_WALLS = TagKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(MODID, "slips_writhing_walls"));
    public static final TagKey<EntityType<?>> SHRUGS_OFF_CREATURES = TagKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(MODID, "shrugs_off_creatures"));
    /** The pets that fight, which bring a share of a wave into a dungeon or district as a made creature does. */
    public static final TagKey<EntityType<?>> PETS_BRING_WAVES = TagKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(MODID, "pets_bring_waves"));
    public static final TagKey<EntityType<?>> RESISTS_VOID_SICKNESS = TagKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(MODID, "resists_void_sickness"));
    /** What a Ravenous tool's chewing doesn't draw: the bosses and the warden. */
    public static final TagKey<EntityType<?>> DEAF_TO_CHEWING = TagKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(MODID, "deaf_to_chewing"));
    /** What has no blood to lose, so never bleeds: automatons, engines, statues, bones and spirits. */
    public static final TagKey<EntityType<?>> BLOODLESS = TagKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(MODID, "bloodless"));
    /** The mod's bosses, which Instant Health and Instant Damage neither mend nor hurt. */
    public static final TagKey<EntityType<?>> IGNORES_HEALING_AND_HARM = TagKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(MODID, "ignores_healing_and_harm"));
    public static final TagKey<EntityType<?>> TORMENTER_TAKES = TagKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(MODID, "tormenter_takes"));

    /**
     * Every hostile mob of the mod, without projectiles, stains or the shoulder eye.
     */
    public static final TagKey<EntityType<?>> MOBS = mobTag("mobs");

    public static final TagKey<EntityType<?>> MOBS_VOID_DUNGEON = mobTag("mobs/void_dungeon");
    public static final TagKey<EntityType<?>> MOBS_DAEDALUS = mobTag("mobs/daedalus");
    public static final TagKey<EntityType<?>> MOBS_SANCTUM = mobTag("mobs/sanctum");
    /** The palatine halls' keepers, foot soldiers and bosses: sight of one teaches the Wraith frames. */
    public static final TagKey<EntityType<?>> MOBS_PALATINE = mobTag("mobs/palatine");

    public static final TagKey<EntityType<?>> MOBS_FALLEN = mobTag("mobs/fallen");
    public static final TagKey<EntityType<?>> MOBS_WRAITHS = mobTag("mobs/wraiths");
    public static final TagKey<EntityType<?>> MOBS_PESTS = mobTag("mobs/pests");
    public static final TagKey<EntityType<?>> MOBS_CRABS = mobTag("mobs/crabs");
    public static final TagKey<EntityType<?>> MOBS_EYES = mobTag("mobs/eyes");
    public static final TagKey<EntityType<?>> MOBS_CONSTRUCTS = mobTag("mobs/constructs");
    /** The Grand Theatre's puppets: dungeon mobs, but no creatures of the void, so outside {@link #MOBS}. */
    public static final TagKey<EntityType<?>> MOBS_MARIONETTES = mobTag("mobs/marionettes");
    public static final TagKey<EntityType<?>> MOBS_UNDEAD = mobTag("mobs/undead");
    public static final TagKey<EntityType<?>> MOBS_BOSSES = mobTag("mobs/bosses");
    /** Creatures that stand fast against a rune that would pin, still, fold or pull them, and take only a brief slow instead. */
    public static final TagKey<EntityType<?>> RUNE_BOSSES = TagKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(MODID, "rune_bosses"));

    /** Creatures that never go down before The Bearing, beside the mod's own, which never do. */
    public static final TagKey<EntityType<?>> NEVER_KNEELS   = TagKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(MODID, "never_kneels"));
    /** Creatures people deal with, which kneel a few seconds and no longer. */
    public static final TagKey<EntityType<?>> KNEELS_BRIEFLY = TagKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(MODID, "kneels_briefly"));

    public static final TagKey<Structure> LEY_MINOR_ANCHOR = TagKey.create(Registries.STRUCTURE, Identifier.fromNamespaceAndPath(MODID, "ley_minor_anchor"));
    public static final TagKey<Structure> LEY_ANCHOR = TagKey.create(Registries.STRUCTURE, Identifier.fromNamespaceAndPath(MODID, "ley_anchor"));
    public static final TagKey<Structure> LEY_MAJOR_ANCHOR = TagKey.create(Registries.STRUCTURE, Identifier.fromNamespaceAndPath(MODID, "ley_major_anchor"));
    /**
     * VoidHeart's own ruins in the overworld, a visit discovery once stood in.
     */
    public static final TagKey<Structure> OVERWORLD_RUINS = TagKey.create(Registries.STRUCTURE, Identifier.fromNamespaceAndPath(MODID, "overworld_ruins"));

    private static TagKey<EntityType<?>> mobTag(String path)
    {
        return TagKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(MODID, path));
    }
}
