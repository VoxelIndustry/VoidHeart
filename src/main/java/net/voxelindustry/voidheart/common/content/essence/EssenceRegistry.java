package net.voxelindustry.voidheart.common.content.essence;

import net.minecraft.core.RegistrationInfo;
import com.mojang.serialization.Codec;
import com.mojang.serialization.Lifecycle;
import net.minecraft.core.DefaultedMappedRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.WritableRegistry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.fabricmc.fabric.api.event.registry.FabricRegistryBuilder;
import net.fabricmc.fabric.api.event.registry.RegistryAttribute;
import net.voxelindustry.voidheart.api.essence.EssenceDefinition;
import net.voxelindustry.voidheart.api.essence.EssenceIcon;

import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.setup.VoidHeartTags;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

public class EssenceRegistry
{
    public static final ResourceKey<Registry<EssenceType>> ESSENCE_REGISTRY_TYPE = ResourceKey.createRegistryKey(Identifier.fromNamespaceAndPath(MODID, "registry/essence"));
    public static WritableRegistry<EssenceType> ESSENCE_REGISTRY;

    private static final Map<Identifier, Identifier> LEGACY_IDS = Map.of(
            Identifier.fromNamespaceAndPath(MODID, "water"), Identifier.fromNamespaceAndPath(MODID, "stillness"),
            Identifier.fromNamespaceAndPath(MODID, "lava"), Identifier.fromNamespaceAndPath(MODID, "fiery"));

    /**
     * Codec for essence type keys, remapping ids used before the aspect rename.
     */
    public static final Codec<ResourceKey<EssenceType>> TYPE_CODEC = Identifier.CODEC.xmap(
            id -> ResourceKey.create(ESSENCE_REGISTRY_TYPE, LEGACY_IDS.getOrDefault(id, id)),
            ResourceKey::identifier);

    /**
     * Codec for essence types themselves, read once the registry is filled.
     */
    public static final Codec<EssenceType> ASPECT_CODEC = Identifier.CODEC.xmap(
            id -> ESSENCE_REGISTRY.getValue(LEGACY_IDS.getOrDefault(id, id)),
            EssenceType::identifier);

    private static final int FIRST_GLYPH = 0xE10B;

    public static ResourceKey<EssenceType> KEY_EMPTY;
    public static ResourceKey<EssenceType> KEY_STILLNESS;
    public static ResourceKey<EssenceType> KEY_FIERY;
    public static ResourceKey<EssenceType> KEY_SUFFERING;
    public static ResourceKey<EssenceType> KEY_CONTRAVOID;
    public static ResourceKey<EssenceType> KEY_VOID;
    public static ResourceKey<EssenceType> KEY_OFFERING;

    public static EssenceType EMPTY;
    public static EssenceType STILLNESS;
    public static EssenceType FIERY;
    /**
     * Drawn from mobs dying near a collector, rather than from blocks.
     */
    public static EssenceType SUFFERING;
    /**
     * Born where the void reacts with the world, such as a spike bleeding a tainted ley node. Collectors attune to it with an azurium shard.
     */
    public static EssenceType CONTRAVOID;
    /**
     * Drawn from where the void stands open in the world: a fissure, in a trickle, and an armillary holding a way open, more the deeper the way goes.
     * Collectors attune to it with voidstone.
     */
    public static EssenceType VOID;
    /**
     * Experience given up: orbs that come to rest near a collector and Experience Skulls in its reach. Collectors attune to it with a bottle o' enchanting
     * or an Experience Skull.
     */
    public static EssenceType OFFERING;

    /**
     * Makes the registry as a synced registry of the game, and fills it with the mod's own essences. Called once from the mod's initializer, before the
     * game's registries freeze, so that addons may add theirs after.
     */
    public static void register()
    {
        ESSENCE_REGISTRY = FabricRegistryBuilder.createDefaulted(ESSENCE_REGISTRY_TYPE, Identifier.fromNamespaceAndPath(MODID, "empty"))
                .attribute(RegistryAttribute.SYNCED).buildAndRegister();
        fill();
    }

    /**
     * Makes the registry on its own, outside the game's, and fills it with the mod's own essences: for unit tests, which bootstrap the game and so find its
     * registries already frozen.
     */
    public static void bootstrap()
    {
        ESSENCE_REGISTRY = new DefaultedMappedRegistry<>(MODID + ":empty", ESSENCE_REGISTRY_TYPE, Lifecycle.stable(), false);
        fill();
    }

    private static void fill()
    {
        KEY_EMPTY = ESSENCE_REGISTRY.getResourceKey(EMPTY = createEssenceType("empty",
                MODID + ".aspect.unattuned", null, EssenceType.PLAIN_COLOUR, EssenceType.PLAIN_TEXT, null)
        ).get();
        KEY_STILLNESS = ESSENCE_REGISTRY.getResourceKey(STILLNESS = createEssenceType("stillness",
                MODID + ".aspect.stillness", VoidHeartTags.ASPECT_STILLNESS_TAG, 0x7FB8FF, 0x7FB8FF, glyph(1),
                Items.WATER_BUCKET)
        ).get();
        KEY_FIERY = ESSENCE_REGISTRY.getResourceKey(FIERY = createEssenceType("fiery",
                MODID + ".aspect.fiery", VoidHeartTags.ASPECT_FIERY_TAG, 0xFF8A3D, 0xFF8A3D, glyph(0),
                Items.LAVA_BUCKET)
        ).get();
        KEY_SUFFERING = ESSENCE_REGISTRY.getResourceKey(SUFFERING = createEssenceType("suffering",
                MODID + ".aspect.suffering", null, 0xC0182F, 0xD8606A, glyph(2),
                Items.ROTTEN_FLESH)
        ).get();
        KEY_CONTRAVOID = ESSENCE_REGISTRY.getResourceKey(CONTRAVOID = createEssenceType("contravoid",
                MODID + ".aspect.contravoid", null, 0xE9DDFF, 0xB48CE6, glyph(3),
                VoidHeartItems.AZURIUM_SHARD)
        ).get();
        KEY_VOID = ESSENCE_REGISTRY.getResourceKey(VOID = createEssenceType("void",
                MODID + ".aspect.void", null, 0x7A4FE0, 0x9A7AE8, glyph(4),
                VoidHeartBlocks.VOIDSTONE)
        ).get();
        KEY_OFFERING = ESSENCE_REGISTRY.getResourceKey(OFFERING = createEssenceType("offering",
                MODID + ".aspect.offering", null, 0xE8C46A, 0xC9A440, glyph(5),
                Items.EXPERIENCE_BOTTLE,
                VoidHeartBlocks.EXPERIENCE_SKULL)
        ).get();
    }

    /**
     * The mod's own essences' icons, glyphs of the default font from {@link #FIRST_GLYPH} in the order Fiery, Stillness, Suffering, Contravoid, Void,
     * Offering (assets/minecraft/font/default.json, drawn by .claude/tools/essence_icons.lua).
     */
    private static EssenceIcon glyph(int index)
    {
        return new EssenceIcon(Character.toString(FIRST_GLYPH + index), EssenceIcon.DEFAULT_FONT);
    }

    /**
     * Registers an addon's essence. Its catalysts are a tag, since its items may not be registered yet when it is.
     */
    public static EssenceType registerAddon(Identifier id, EssenceDefinition definition)
    {
        if (ESSENCE_REGISTRY.containsKey(id))
            throw new IllegalArgumentException("An essence " + id + " is already registered");
        var key = ResourceKey.create(ESSENCE_REGISTRY_TYPE, id);
        var type = new EssenceType(id, definition.translationKey(), definition.consumables(), List.of(), definition.catalysts(), definition.colour() & 0xFFFFFF,
                definition.textColour() & 0xFFFFFF, definition.icon());
        ESSENCE_REGISTRY.register(key, type, RegistrationInfo.BUILT_IN);
        return type;
    }

    /**
     * Catalysts left null, as mod items are in unit tests that bootstrap the essences without the mod's registries, are skipped.
     */
    private static EssenceType createEssenceType(String identifierPath, String translatableName, TagKey<Block> consumables, int colour, int textColour,
                                                 EssenceIcon icon, ItemLike... catalysts)
    {
        var key = ResourceKey.create(ESSENCE_REGISTRY_TYPE, Identifier.fromNamespaceAndPath(MODID, identifierPath));
        var items = Arrays.stream(catalysts).filter(Objects::nonNull).map(ItemLike::asItem).filter(item -> item != Items.AIR).toList();
        var essenceType = new EssenceType(key.identifier(), translatableName, consumables, items, null, colour, textColour, icon);
        ESSENCE_REGISTRY.register(key, essenceType, RegistrationInfo.BUILT_IN);
        return essenceType;
    }

    public static EssenceType getTypeFromCatalyst(ItemStack stack)
    {
        return ESSENCE_REGISTRY.stream().filter(type -> type != EMPTY && type.attunedBy(stack)).findFirst().orElse(null);
    }
}
