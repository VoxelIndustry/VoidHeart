package net.voxelindustry.voidheart.common.content.palatine.mask;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** What the keepers' masks stand in the world for a while, registered once at startup. */
public final class MaskEntities
{
    public static EntityType<SteelReflection> STEEL_REFLECTION;
    public static EntityType<StoneHands>      STONE_HANDS;

    private MaskEntities()
    {
    }

    public static void register()
    {
        var reflection = key("steel_reflection");
        STEEL_REFLECTION = Registry.register(BuiltInRegistries.ENTITY_TYPE, reflection, EntityType.Builder.<SteelReflection>of(SteelReflection::new, MobCategory.MISC)
                .sized(0.6F, 1.8F)
                .clientTrackingRange(8)
                .updateInterval(1)
                .noSave()
                .noSummon()
                .build(reflection));
        var hands = key("stone_hands");
        STONE_HANDS = Registry.register(BuiltInRegistries.ENTITY_TYPE, hands, EntityType.Builder.<StoneHands>of(StoneHands::new, MobCategory.MISC)
                .sized(0.5F, 0.5F)
                .clientTrackingRange(8)
                .updateInterval(20)
                .noSave()
                .noSummon()
                .build(hands));
    }

    private static ResourceKey<EntityType<?>> key(String name)
    {
        return ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(MODID, name));
    }
}
