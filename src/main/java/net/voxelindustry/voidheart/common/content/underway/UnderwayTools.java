package net.voxelindustry.voidheart.common.content.underway;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.core.Registry;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** What a fort's lockers keep for getting through its security, found only in the Underway. */
public final class UnderwayTools
{
    public static Item BREAKER_FUSE;
    public static Item JAMMING_SPOOL;
    public static EntityType<JammingSpool> JAMMING_SPOOL_ENTITY;

    private UnderwayTools()
    {
    }

    public static void registerItems()
    {
        BREAKER_FUSE = VoidHeartItems.registerItem("breaker_fuse", properties -> new Item(properties.stacksTo(16).rarity(Rarity.UNCOMMON)));
        JAMMING_SPOOL = VoidHeartItems.registerItem("jamming_spool", properties -> new JammingSpoolItem(properties.stacksTo(16).rarity(Rarity.UNCOMMON)));

        var spool = Identifier.fromNamespaceAndPath(MODID, "jamming_spool");
        JAMMING_SPOOL_ENTITY = Registry.register(BuiltInRegistries.ENTITY_TYPE, spool, EntityType.Builder.<JammingSpool>of(JammingSpool::new, MobCategory.MISC)
                .sized(0.25F, 0.25F)
                .clientTrackingRange(4)
                .updateInterval(10)
                .noSave()
                .build(ResourceKey.create(Registries.ENTITY_TYPE, spool)));
        net.minecraft.world.level.block.DispenserBlock.registerProjectileBehavior(JAMMING_SPOOL);
        JamFields.register();
        Registry.register(BuiltInRegistries.LOOT_CONDITION_TYPE, Identifier.fromNamespaceAndPath(MODID, "opener_knows_research"),
                net.voxelindustry.voidheart.common.content.research.OpenerKnowsResearchCondition.MAP_CODEC);
    }
}
