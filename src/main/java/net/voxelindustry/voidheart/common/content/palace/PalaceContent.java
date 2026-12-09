package net.voxelindustry.voidheart.common.content.palace;

import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartTiles;

/**
 * The Palace's traps: seamed floor tiles that drop gilded portcullises across every doorway of their room. Its Sentinel Statues are registered with the
 * other mobs.
 */
public final class PalaceContent
{
    public static Block TRAP_TILE;
    public static Block PORTCULLIS_HOUSING;
    public static Block PORTCULLIS;

    public static BlockEntityType<PalaceTrapTile> TRAP_TILE_TILE;

    private PalaceContent()
    {
    }

    private static boolean no(BlockState state, BlockGetter level, BlockPos pos)
    {
        return false;
    }

    public static void register()
    {
        PalaceSounds.register();

        TRAP_TILE = VoidHeartBlocks.registerBlock("seamed_sandstone", PalaceTrapTileBlock::new, BlockBehaviour.Properties.ofFullCopy(Blocks.CUT_SANDSTONE)
                .isValidSpawn(VoidHeartBlocks::never)
                .pushReaction(PushReaction.IMMOVEABLE), true);
        PORTCULLIS_HOUSING = VoidHeartBlocks.registerBlock("portcullis_housing", PortcullisHousingBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.GOLD)
                .sound(SoundType.METAL)
                .requiresCorrectToolForDrops()
                .strength(3.0F, 6.0F)
                .isValidSpawn(VoidHeartBlocks::never)
                .pushReaction(PushReaction.IMMOVEABLE), true);
        PORTCULLIS = VoidHeartBlocks.registerBlock("portcullis", PortcullisBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.GOLD)
                .sound(SoundType.CHAIN)
                .strength(-1.0F, 3600000.0F)
                .noOcclusion()
                .isValidSpawn(VoidHeartBlocks::never)
                .isRedstoneConductor((state, level, pos) -> false)
                .isSuffocating(PalaceContent::no)
                .pushReaction(PushReaction.IMMOVEABLE), true);

        VoidHeartTiles.registerTile(TRAP_TILE_TILE = FabricBlockEntityTypeBuilder.create(PalaceTrapTile::new, TRAP_TILE).build(), "seamed_sandstone");
    }
}
