package net.voxelindustry.voidheart.common.content.palatine.seneschal;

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
import net.voxelindustry.voidheart.common.block.CustomStairsBlock;
import net.voxelindustry.voidheart.common.content.palatine.ModuleBlock;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;

import static net.voxelindustry.voidheart.VoidHeart.MODID;
import static net.voxelindustry.voidheart.common.content.palatine.seneschal.SeneschalBalance.CHEST_BOX;

/** The High Seneschal and the blocks its arm lies down as, registered once at startup. */
public final class SeneschalContent
{
    public static EntityType<HighSeneschal> SENESCHAL;
    /** What its arms are while they lie down: the halls' ashlar to look at, but nothing breaks it. */
    public static Block ARM;
    public static Block ARM_STAIRS;

    private SeneschalContent()
    {
    }

    public static void registerBlocks()
    {
        ARM = VoidHeartBlocks.registerBlock("seneschal_arm", ModuleBlock.Ashlar::new, stone(), false);
        ARM_STAIRS = VoidHeartBlocks.registerBlock("seneschal_arm_stairs", properties -> new CustomStairsBlock(ARM.defaultBlockState(), properties), stone(), false);
        Courts.register();
    }

    private static BlockBehaviour.Properties stone()
    {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BLACK)
                .sound(SoundType.POLISHED_DEEPSLATE)
                .strength(-1, 3600000)
                .lightLevel(state -> 5)
                .noLootTable()
                .isValidSpawn(VoidHeartBlocks::never);
    }

    public static void registerEntities()
    {
        var key = ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(MODID, "high_seneschal"));
        SENESCHAL = Registry.register(BuiltInRegistries.ENTITY_TYPE, key, EntityType.Builder.of(HighSeneschal::new, MobCategory.MONSTER)
                .sized(CHEST_BOX, CHEST_BOX)
                .clientTrackingRange(16)
                .updateInterval(1)
                .fireImmune()
                .noSave()
                .build(key));
        FabricDefaultAttributeRegistry.register(SENESCHAL, HighSeneschal.createAttributes());
    }
}
