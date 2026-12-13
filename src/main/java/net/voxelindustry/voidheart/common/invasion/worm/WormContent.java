package net.voxelindustry.voidheart.common.invasion.worm;

import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A breach's worm, its body, its heart, its belly's lining and the ways through it once it is dead, registered once at startup.
 */
public final class WormContent
{
    public static EntityType<Jormungandr>      JORMUNGANDR;
    public static EntityType<WormSegment>      SEGMENT;
    public static EntityType<JormungandrHeart> HEART;
    public static EntityType<MawGate>          MAW_GATE;

    public static Block BELLY_LINING;

    private WormContent()
    {
    }

    public static void register()
    {
        // The hide behind a belly's flesh, which nothing breaks
        BELLY_LINING = VoidHeartBlocks.registerBlock("belly_lining", Block::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.TERRACOTTA_PINK)
                .sound(SoundType.MUD_BRICKS)
                .strength(-1F, 3600000F)
                .noLootTable()
                .pushReaction(PushReaction.IMMOVEABLE)
                .isValidSpawn((state, level, pos, type) -> false), false);

        var wormKey = key("jormungandr");
        JORMUNGANDR = Registry.register(BuiltInRegistries.ENTITY_TYPE, wormKey, EntityType.Builder.of(Jormungandr::new, MobCategory.MONSTER)
                .sized(JormungandrBalance.HEAD_GIRTH, JormungandrBalance.HEAD_GIRTH)
                .eyeHeight(JormungandrBalance.HEAD_GIRTH * 0.6F)
                .clientTrackingRange(16)
                .updateInterval(1)
                .fireImmune()
                .build(wormKey));
        FabricDefaultAttributeRegistry.register(JORMUNGANDR, Jormungandr.createAttributes());

        var segmentKey = key("jormungandr_segment");
        SEGMENT = Registry.register(BuiltInRegistries.ENTITY_TYPE, segmentKey, EntityType.Builder.<WormSegment>of(WormSegment::new, MobCategory.MISC)
                .sized(JormungandrBalance.BODY_GIRTH, JormungandrBalance.BODY_GIRTH)
                .clientTrackingRange(16)
                .updateInterval(1)
                .fireImmune()
                .noSave()
                .build(segmentKey));

        var heartKey = key("jormungandr_heart");
        HEART = Registry.register(BuiltInRegistries.ENTITY_TYPE, heartKey, EntityType.Builder.of(JormungandrHeart::new, MobCategory.MONSTER)
                .sized(2.6F, 3.2F)
                .eyeHeight(1.6F)
                .clientTrackingRange(10)
                .fireImmune()
                .build(heartKey));
        FabricDefaultAttributeRegistry.register(HEART, JormungandrHeart.createAttributes());

        var gateKey = key("maw_gate");
        MAW_GATE = Registry.register(BuiltInRegistries.ENTITY_TYPE, gateKey, EntityType.Builder.<MawGate>of(MawGate::new, MobCategory.MISC)
                .sized(MawGate.RADIUS * 2, MawGate.RADIUS * 2)
                .clientTrackingRange(10)
                .fireImmune()
                .build(gateKey));

        Bellies.install();
    }

    private static ResourceKey<EntityType<?>> key(String name)
    {
        return ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(MODID, name));
    }
}
