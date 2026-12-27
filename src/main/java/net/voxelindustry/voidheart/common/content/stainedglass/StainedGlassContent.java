package net.voxelindustry.voidheart.common.content.stainedglass;

import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartTiles;

import java.util.EnumMap;
import java.util.Map;

/** The stained glass windows, and the plain leaded glass they are cut from and set beside. */
public final class StainedGlassContent
{
    /** The world's directions by {@link net.voxelindustry.voidheart.common.world.daedalus.Compass}. */
    private static final Direction[] COMPASS = { Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST };

    public static Block LEADED_GLASS;
    public static Block LEADED_GLASS_PANE;

    public static BlockEntityType<StainedGlassTile> TILE;

    private static final Map<StainedGlass, StainedGlassBlock> WINDOWS = new EnumMap<>(StainedGlass.class);

    private StainedGlassContent()
    {
    }

    public static void register()
    {
        LEADED_GLASS = VoidHeartBlocks.registerBlock("leaded_glass", TransparentBlock::new, glass(), true);
        LEADED_GLASS_PANE = VoidHeartBlocks.registerBlock("leaded_glass_pane", IronBarsBlock::new, glass(), true);
        for (var glass : StainedGlass.ALL)
            WINDOWS.put(glass, (StainedGlassBlock) VoidHeartBlocks.registerBlock(glass.blockId(), properties -> new StainedGlassBlock(glass, properties),
                    glass().pushReaction(PushReaction.IMMOVEABLE), (block, properties) -> new StainedGlassItem(glass, block, properties)));
        VoidHeartTiles.registerTile(TILE = FabricBlockEntityTypeBuilder.create(StainedGlassTile::new, WINDOWS.values().toArray(Block[]::new)).build(), "stained_glass");
    }

    public static StainedGlassBlock window(StainedGlass glass)
    {
        return WINDOWS.get(glass);
    }

    /** The block of a window standing in a plan, its front turned to a way of the world. */
    public static BlockState state(HungGlass hung, int facing, int tile)
    {
        return window(hung.glass()).state(COMPASS[facing], tile);
    }

    /** The unseen light in the hollow behind a window set deep in a place no sun reaches, bright enough to show its colours. */
    public static BlockState glow(int light)
    {
        return Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, light);
    }

    /** Sets one block of a window into a chunk as it generates. */
    public static void hang(ChunkAccess chunk, BlockPos pos, BlockState state)
    {
        chunk.setBlockState(pos, state, 0);
        var entity = ((StainedGlassBlock) state.getBlock()).newBlockEntity(pos, state);
        if (entity != null)
            chunk.setBlockEntity(entity);
    }

    private static BlockBehaviour.Properties glass()
    {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_PURPLE)
                .instrument(NoteBlockInstrument.HAT)
                .sound(SoundType.GLASS)
                .strength(0.3F)
                .noOcclusion()
                .isValidSpawn(VoidHeartBlocks::never)
                .isRedstoneConductor((state, level, pos) -> false)
                .isSuffocating((state, level, pos) -> false)
                .isViewBlocking((state, level, pos, box) -> false);
    }
}
