package net.voxelindustry.voidheart.common.content.cathedral;

import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartTiles;

/**
 * The Cathedral's hazards: censers swinging from the naves' vaults, lancets broken through to let a shaft of light in on the Fallen, and racks of votive
 * candles an Elder draws on.
 */
public final class CathedralContent
{
    public static Block CENSER;
    public static Block BROKEN_LANCET;
    public static Block VOTIVE_RACK;

    public static BlockEntityType<CenserTile> CENSER_TILE;
    public static BlockEntityType<LightShaftTile> LIGHT_SHAFT_TILE;

    private CathedralContent()
    {
    }

    public static void register()
    {
        CathedralSounds.register();

        CENSER = VoidHeartBlocks.registerBlock("censer", CenserBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.STONE)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops()
                .sound(SoundType.STONE)
                .strength(2.0F, 6.0F)
                .isValidSpawn(VoidHeartBlocks::never)
                .pushReaction(PushReaction.IMMOVEABLE), true);
        BROKEN_LANCET = VoidHeartBlocks.registerBlock("broken_lancet", BrokenLancetBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_PURPLE)
                .sound(SoundType.GLASS)
                .strength(0.3F)
                .noOcclusion()
                .isValidSpawn(VoidHeartBlocks::never)
                .isRedstoneConductor((state, level, pos) -> false)
                .isSuffocating((state, level, pos) -> false), true);
        VOTIVE_RACK = VoidHeartBlocks.registerBlock("votive_rack", VotiveRackBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.METAL)
                .sound(SoundType.CHAIN)
                .strength(1.5F, 3.0F)
                .noOcclusion()
                .lightLevel(state -> state.getValue(VotiveRackBlock.LIT) ? 12 : 0)
                .pushReaction(PushReaction.POPPED), true);

        VoidHeartTiles.registerTile(CENSER_TILE = FabricBlockEntityTypeBuilder.create(CenserTile::new, CENSER).build(), "censer");
        VoidHeartTiles.registerTile(LIGHT_SHAFT_TILE = FabricBlockEntityTypeBuilder.create(LightShaftTile::new, BROKEN_LANCET).build(), "broken_lancet");
    }
}
