package net.voxelindustry.voidheart.common.world.shores;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.lighting.LightEngine;
import net.minecraft.world.level.storage.loot.LootTable;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusMaterial;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusPalette;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusTheme;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonCell;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonPalette;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonTheme;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Turns a wreck's codes into blocks as the chunk writer lays them: a hall in its theme's palette, a Daedalus corner in its district's, overworld land in
 * vanilla blocks of its wood. A dead world's lights are out, so nothing a wreck holds gives light, but a world moored offshore is still lit. Its chests take
 * the strand's loot, richer in the tide and richest in a moored world.
 */
public final class ShoresWreckBlocks
{
    public static final ResourceKey<LootTable> LOOT      = ResourceKey.create(Registries.LOOT_TABLE, Identifier.fromNamespaceAndPath(MODID, "chests/shores_wreck"));
    public static final ResourceKey<LootTable> TIDE_LOOT = ResourceKey.create(Registries.LOOT_TABLE, Identifier.fromNamespaceAndPath(MODID, "chests/shores_wreck_tide"));
    public static final ResourceKey<LootTable> MOORED_LOOT = ResourceKey.create(Registries.LOOT_TABLE, Identifier.fromNamespaceAndPath(MODID, "chests/shores_moored"));

    private static final DungeonTheme[]  DUNGEON_THEMES  = DungeonTheme.values();
    private static final DaedalusTheme[] DAEDALUS_THEMES = DaedalusTheme.values();

    /** Log, planks, stairs, slab, fence and leaves of oak, spruce and birch. */
    private static final Block[][] WOODS = {
            { Blocks.OAK_LOG, Blocks.OAK_PLANKS, Blocks.OAK_STAIRS, Blocks.OAK_SLAB, Blocks.OAK_FENCE, Blocks.OAK_LEAVES },
            { Blocks.SPRUCE_LOG, Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_STAIRS, Blocks.SPRUCE_SLAB, Blocks.SPRUCE_FENCE, Blocks.SPRUCE_LEAVES },
            { Blocks.BIRCH_LOG, Blocks.BIRCH_PLANKS, Blocks.BIRCH_STAIRS, Blocks.BIRCH_SLAB, Blocks.BIRCH_FENCE, Blocks.BIRCH_LEAVES } };

    private ShoresWreckBlocks()
    {
    }

    /** Lays one block of a wreck into its chunk, with its block entity, its chest's loot and its joins to settle once the chunk is done. */
    static void write(ChunkAccess chunk, ShoresWreck wreck, int x, int y, int z, long seed)
    {
        int code = wreck.code(x, y, z);
        var state = stateAt(wreck, x, y, z);
        chunk.getSections()[chunk.getSectionIndex(y)].setBlockState(x & 15, y & 15, z & 15, state, false);
        if (state.isAir())
            return;
        var pos = new BlockPos(x, y, z);
        if (state.getBlock() instanceof EntityBlock block)
        {
            var entity = block.newBlockEntity(pos, state);
            if (entity != null)
            {
                chunk.setBlockEntity(entity);
                if ((code & ShoresWreck.CHEST) != 0 && entity instanceof RandomizableContainerBlockEntity container)
                    container.setLootTable(wreck.moored() ? MOORED_LOOT : wreck.tide() ? TIDE_LOOT : LOOT, seed ^ pos.asLong());
            }
        }
        if (joins(wreck, code, state))
            chunk.markPosForPostProcessing(pos);
    }

    /** The block a wreck lays at a place before its joins settle, or air where it leaves the land as it is. */
    public static BlockState stateAt(ShoresWreck wreck, int x, int y, int z)
    {
        int code = wreck.code(x, y, z);
        return code == 0 ? Blocks.AIR.defaultBlockState() : state(wreck, code, wreck.code(x, y - 1, z), x, y, z);
    }

    /**
     * @param below the wreck's code under it, which a Daedalus panel over air reads
     */
    static BlockState state(ShoresWreck wreck, int code, int below, int x, int y, int z)
    {
        if ((code & ShoresWreck.DRIFT) != 0)
            return ShoresContent.BONE_SAND.defaultBlockState();
        int raw = code & ShoresWreck.CODE;
        var state = switch (wreck.kind())
        {
            case DUNGEON -> DungeonPalette.of(DUNGEON_THEMES[wreck.theme()]).state((short) raw, x, y, z);
            case DAEDALUS -> DaedalusPalette.of(DAEDALUS_THEMES[wreck.theme()])
                    .state(raw, (below & ShoresWreck.DRIFT) != 0 ? DaedalusMaterial.FILL.ordinal() : below & ShoresWreck.CODE, x, y, z);
            case OVERWORLD -> overworld(raw, wreck.theme());
        };
        // Grass under anything that shuts out the light, drift above all, is dirt, as vanilla would soon make it
        if (state.is(Blocks.GRASS_BLOCK))
        {
            int above = wreck.code(x, y + 1, z);
            if (above != 0)
            {
                var over = state(wreck, above, code, x, y + 1, z);
                if (LightEngine.getLightDampeningInto(state, over, Direction.UP, over.getLightDampening()) >= 15)
                    state = Blocks.DIRT.defaultBlockState();
            }
        }
        if (state.hasProperty(BlockStateProperties.WATERLOGGED))
            state = state.setValue(BlockStateProperties.WATERLOGGED, false);
        if (wreck.moored())
            return state.hasProperty(BlockStateProperties.LIT) ? state.setValue(BlockStateProperties.LIT, true) : state;
        if (state.hasProperty(BlockStateProperties.LIT))
            state = state.setValue(BlockStateProperties.LIT, false);
        return state.getLightEmission() > 0 ? Blocks.AIR.defaultBlockState() : state;
    }

    /** Whether its shape hangs on its neighbours, so the chunk settles it once its neighbours are there. */
    private static boolean joins(ShoresWreck wreck, int code, BlockState state)
    {
        var block = state.getBlock();
        if (block instanceof CrossCollisionBlock || block instanceof WallBlock || block instanceof StairBlock)
            return true;
        return wreck.kind() == ShoresWreck.Kind.DUNGEON && DungeonCell.material((short) (code & ShoresWreck.CODE)).connects();
    }

    private static BlockState overworld(int raw, int wood)
    {
        var facing = WreckBlock.facing(raw);
        var flat = facing.getAxis().isHorizontal() ? facing : Direction.NORTH;
        boolean flipped = WreckBlock.flipped(raw);
        var woods = WOODS[wood];
        return switch (WreckBlock.of(raw))
        {
            case NONE -> Blocks.AIR.defaultBlockState();
            case GRASS -> Blocks.GRASS_BLOCK.defaultBlockState();
            case DIRT -> Blocks.DIRT.defaultBlockState();
            case COARSE_DIRT -> Blocks.COARSE_DIRT.defaultBlockState();
            case STONE -> Blocks.STONE.defaultBlockState();
            case GRAVEL -> Blocks.GRAVEL.defaultBlockState();
            case COBBLE -> Blocks.COBBLESTONE.defaultBlockState();
            case MOSSY_COBBLE -> Blocks.MOSSY_COBBLESTONE.defaultBlockState();
            case PATH -> Blocks.DIRT_PATH.defaultBlockState();
            case FARMLAND -> Blocks.FARMLAND.defaultBlockState();
            case WHEAT -> Blocks.WHEAT.defaultBlockState().setValue(BlockStateProperties.AGE_7, 7);
            case SHORT_GRASS -> Blocks.SHORT_GRASS.defaultBlockState();
            case POPPY -> Blocks.POPPY.defaultBlockState();
            case DANDELION -> Blocks.DANDELION.defaultBlockState();
            case LOG -> woods[0].defaultBlockState().setValue(BlockStateProperties.AXIS, facing.getAxis());
            case PLANKS -> woods[1].defaultBlockState();
            case STAIRS -> woods[2].defaultBlockState().setValue(StairBlock.FACING, flat).setValue(StairBlock.HALF, flipped ? Half.TOP : Half.BOTTOM);
            case SLAB -> woods[3].defaultBlockState().setValue(BlockStateProperties.SLAB_TYPE, flipped ? SlabType.TOP : SlabType.BOTTOM);
            case FENCE -> woods[4].defaultBlockState();
            case PANE -> Blocks.GLASS_PANE.defaultBlockState();
            case LEAVES -> woods[5].defaultBlockState().setValue(BlockStateProperties.PERSISTENT, true);
            case CRAFTING_TABLE -> Blocks.CRAFTING_TABLE.defaultBlockState();
            case FURNACE -> Blocks.FURNACE.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, flat);
            case BARREL -> Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP);
            case BOOKSHELF -> Blocks.BOOKSHELF.defaultBlockState();
            case HAY -> Blocks.HAY_BLOCK.defaultBlockState().setValue(BlockStateProperties.AXIS, facing.getAxis());
            case CHEST -> Blocks.CHEST.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, flat);
            case LANTERN -> Blocks.LANTERN.defaultBlockState();
            case DEEPSLATE -> Blocks.DEEPSLATE.defaultBlockState();
            case TUFF -> Blocks.TUFF.defaultBlockState();
        };
    }
}
