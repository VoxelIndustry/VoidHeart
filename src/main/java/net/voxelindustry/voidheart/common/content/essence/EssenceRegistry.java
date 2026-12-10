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

import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.setup.VoidHeartTags;

import java.util.Arrays;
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

    public static void bootstrap()
    {
        ESSENCE_REGISTRY = new DefaultedMappedRegistry<>(MODID + ":empty", ESSENCE_REGISTRY_TYPE, Lifecycle.stable(), false);

        KEY_EMPTY = ESSENCE_REGISTRY.getResourceKey(EMPTY = createEssenceType("empty",
                MODID + ".aspect.unattuned",
                null)
        ).get();
        KEY_STILLNESS = ESSENCE_REGISTRY.getResourceKey(STILLNESS = createEssenceType("stillness",
                MODID + ".aspect.stillness",
                VoidHeartTags.ASPECT_STILLNESS_TAG,
                Items.WATER_BUCKET)
        ).get();
        KEY_FIERY = ESSENCE_REGISTRY.getResourceKey(FIERY = createEssenceType("fiery",
                MODID + ".aspect.fiery",
                VoidHeartTags.ASPECT_FIERY_TAG,
                Items.LAVA_BUCKET)
        ).get();
        KEY_SUFFERING = ESSENCE_REGISTRY.getResourceKey(SUFFERING = createEssenceType("suffering",
                MODID + ".aspect.suffering",
                null,
                Items.ROTTEN_FLESH)
        ).get();
        KEY_CONTRAVOID = ESSENCE_REGISTRY.getResourceKey(CONTRAVOID = createEssenceType("contravoid",
                MODID + ".aspect.contravoid",
                null,
                VoidHeartItems.AZURIUM_SHARD)
        ).get();
        KEY_VOID = ESSENCE_REGISTRY.getResourceKey(VOID = createEssenceType("void",
                MODID + ".aspect.void",
                null,
                VoidHeartBlocks.VOIDSTONE)
        ).get();
        KEY_OFFERING = ESSENCE_REGISTRY.getResourceKey(OFFERING = createEssenceType("offering",
                MODID + ".aspect.offering",
                null,
                Items.EXPERIENCE_BOTTLE,
                VoidHeartBlocks.EXPERIENCE_SKULL)
        ).get();
    }

    /**
     * Catalysts left null, as mod items are in unit tests that bootstrap the essences without the mod's registries, are skipped.
     */
    private static EssenceType createEssenceType(String identifierPath, String translatableName, TagKey<Block> consumables, ItemLike... catalysts)
    {
        var key = ResourceKey.create(ESSENCE_REGISTRY_TYPE, Identifier.fromNamespaceAndPath(MODID, identifierPath));
        var items = Arrays.stream(catalysts).filter(Objects::nonNull).map(ItemLike::asItem).filter(item -> item != Items.AIR).toList();
        var essenceType = new EssenceType(key.identifier(), translatableName, consumables, items);
        ESSENCE_REGISTRY.register(key, essenceType, RegistrationInfo.BUILT_IN);
        return essenceType;
    }

    public static EssenceType getTypeFromCatalyst(ItemStack stack)
    {
        return ESSENCE_REGISTRY.stream().filter(type -> type != EMPTY && type.catalysts().stream().anyMatch(stack::is)).findFirst().orElse(null);
    }
}
