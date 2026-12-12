package net.voxelindustry.voidheart.common.content.underway.convoy.pylon;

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
 * Startup registrar for the Contravoid Pylon, called once by EnergySetup since it runs on void energy.
 */
public final class PylonContent
{
    public static Block                                CONTRAVOID_PYLON;
    public static BlockEntityType<ContravoidPylonTile> CONTRAVOID_PYLON_TILE;

    private PylonContent()
    {
    }

    public static void register()
    {
        // Only folding takes it back up, so nothing breaks it
        CONTRAVOID_PYLON = VoidHeartBlocks.registerBlock("contravoid_pylon", ContravoidPylonBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_PURPLE)
                .strength(-1, 3_600_000)
                .noOcclusion()
                .lightLevel(state -> 4)
                .pushReaction(PushReaction.IMMOVEABLE)
                .sound(SoundType.AMETHYST), true);

        VoidHeartTiles.registerTile(CONTRAVOID_PYLON_TILE = FabricBlockEntityTypeBuilder.create(ContravoidPylonTile::new, CONTRAVOID_PYLON).build(),
                "contravoid_pylon");
        ContravoidFields.register();
    }
}
