package net.voxelindustry.voidheart.common.content.palatine.forge;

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
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;

import static net.voxelindustry.voidheart.VoidHeart.MODID;
import static net.voxelindustry.voidheart.common.content.palatine.forge.ForgeBalance.*;

/** The palatine halls' forge: the doors to it, its fire, and who works there, registered once at startup. */
public final class ForgeContent
{
    private static final int FIRE_LIGHT = 15, COALS_LIGHT = 9;

    public static Block PASSAGE;
    public static Block FIRE;
    public static Block COALS;
    public static EntityType<ForgeMaster> MASTER;
    public static EntityType<ForgeBolt>   BOLT;

    private ForgeContent()
    {
    }

    public static void registerBlocks()
    {
        PASSAGE = VoidHeartBlocks.registerBlock("palatine_passage", PassageBlock::new, bound().noCollision().sound(SoundType.EMPTY), false);
        FIRE = VoidHeartBlocks.registerBlock("palatine_fire", ForgeFireBlock::new, bound().noCollision().noOcclusion().sound(SoundType.EMPTY)
                .lightLevel(state -> state.getValue(ForgeFireBlock.LIT) ? FIRE_LIGHT : 0), false);
        COALS = VoidHeartBlocks.registerBlock("palatine_coals", CoalsBlock::new, bound().sound(SoundType.NETHERRACK)
                .lightLevel(state -> state.getValue(CoalsBlock.LIT) ? COALS_LIGHT : 0), false);
        Forges.register();
    }

    public static void registerEntities()
    {
        var key = ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(MODID, "forge_master"));
        MASTER = Registry.register(BuiltInRegistries.ENTITY_TYPE, key, EntityType.Builder.of(ForgeMaster::new, MobCategory.MONSTER)
                .sized(WIDE, TALL)
                .eyeHeight(TALL * 0.85F)
                .clientTrackingRange(10)
                .updateInterval(1)
                .fireImmune()
                .noSave()
                .build(key));
        FabricDefaultAttributeRegistry.register(MASTER, ForgeMaster.createAttributes());
        var bolt = ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(MODID, "forge_bolt"));
        BOLT = Registry.register(BuiltInRegistries.ENTITY_TYPE, bolt, EntityType.Builder.<ForgeBolt>of(ForgeBolt::new, MobCategory.MISC)
                .sized(0.6F, 1.1F)
                .clientTrackingRange(8)
                .updateInterval(1)
                .fireImmune()
                .noSave()
                .build(bolt));
    }

    /** What nothing takes. */
    private static BlockBehaviour.Properties bound()
    {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BLACK)
                .strength(-1, 3600000)
                .noLootTable()
                .isValidSpawn(VoidHeartBlocks::never);
    }
}
