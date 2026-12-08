package net.voxelindustry.voidheart.common.content.forest;

import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartTiles;

/**
 * The Corrupted Forest's hazards: springs under its toxic pools that flood them out over the ground now and then, and snare roots hanging from its
 * inverted trees that tangle whatever walks under them.
 */
public final class ForestContent
{
    public static Block TIDE_SPRING;
    public static Block TOXIC_FLOOD;
    public static Block SNARE_ROOT;
    public static Block SNARE_TANGLE;

    public static BlockEntityType<TideSpringTile> TIDE_SPRING_TILE;
    public static BlockEntityType<SnareRootTile> SNARE_ROOT_TILE;

    private ForestContent()
    {
    }

    public static void register()
    {
        ForestSounds.register();

        TIDE_SPRING = VoidHeartBlocks.registerBlock("tide_spring", TideSpringBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.TERRACOTTA_CYAN)
                .sound(SoundType.MUD)
                .strength(0.5F)
                .isValidSpawn(VoidHeartBlocks::never)
                .pushReaction(PushReaction.IMMOVEABLE), true);
        TOXIC_FLOOD = VoidHeartBlocks.registerBlock("toxic_flood", ToxicFloodBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_LIGHT_GREEN)
                .replaceable()
                .noCollision()
                .noOcclusion()
                .randomTicks()
                .strength(100.0F)
                .noLootTable()
                .isValidSpawn(VoidHeartBlocks::never)
                .isSuffocating((state, level, pos) -> false)
                .pushReaction(PushReaction.POPPED), false);
        SNARE_ROOT = VoidHeartBlocks.registerBlock("snare_root", SnareRootBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.DIRT)
                .sound(SoundType.HANGING_ROOTS)
                .strength(0.8F)
                .noCollision()
                .noOcclusion()
                .isValidSpawn(VoidHeartBlocks::never)
                .pushReaction(PushReaction.POPPED), true);
        SNARE_TANGLE = VoidHeartBlocks.registerBlock("snare_tangle", SnareTangleBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.DIRT)
                .sound(SoundType.HANGING_ROOTS)
                .strength(1.0F)
                .noCollision()
                .noOcclusion()
                .noLootTable()
                .isValidSpawn(VoidHeartBlocks::never)
                .isSuffocating((state, level, pos) -> false)
                .pushReaction(PushReaction.POPPED), false);

        VoidHeartTiles.registerTile(TIDE_SPRING_TILE = FabricBlockEntityTypeBuilder.create(TideSpringTile::new, TIDE_SPRING).build(), "tide_spring");
        VoidHeartTiles.registerTile(SNARE_ROOT_TILE = FabricBlockEntityTypeBuilder.create(SnareRootTile::new, SNARE_ROOT).build(), "snare_root");
    }
}
