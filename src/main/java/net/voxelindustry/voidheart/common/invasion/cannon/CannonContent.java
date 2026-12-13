package net.voxelindustry.voidheart.common.invasion.cannon;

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
 * Startup registrar for the Contravoid Cannon, called once by InvasionContent.
 */
public final class CannonContent
{
    public static Block                                 CONTRAVOID_CANNON;
    public static Block                                 CANNON_FRAME;
    public static BlockEntityType<ContravoidCannonTile> CONTRAVOID_CANNON_TILE;

    private CannonContent()
    {
    }

    public static void register()
    {
        // Only folding takes it back up, so nothing breaks it
        CONTRAVOID_CANNON = VoidHeartBlocks.registerBlock("contravoid_cannon", ContravoidCannonBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BLACK)
                .strength(-1, 3_600_000)
                .noOcclusion()
                .pushReaction(PushReaction.IMMOVEABLE)
                .sound(SoundType.NETHERITE_BLOCK), true);
        CANNON_FRAME = VoidHeartBlocks.registerBlock("contravoid_cannon_frame", CannonFrameBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BLACK)
                .strength(-1, 3_600_000)
                .noOcclusion()
                .pushReaction(PushReaction.IMMOVEABLE)
                .sound(SoundType.NETHERITE_BLOCK), false);
        VoidHeartTiles.registerTile(CONTRAVOID_CANNON_TILE = FabricBlockEntityTypeBuilder.create(ContravoidCannonTile::new, CONTRAVOID_CANNON).build(),
                "contravoid_cannon");
        CannonBlueprint.install();
    }
}
