package net.voxelindustry.voidheart.common.world.overworld.ruin;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;

import java.util.Locale;
import java.util.function.Predicate;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** Turns a rune ruin's plan into blocks, over whatever land it stands on. */
final class RuneRuinBlocks
{
    /** How far down its paving is footed where the land falls away under it. */
    private static final int FOOTING = 5;

    private RuneRuinBlocks()
    {
    }

    static void write(ServerLevelAccessor level, RuneRuinPlan plan, BlockPos corner, RandomSource random, Predicate<BlockPos> within)
    {
        for (int x = 0; x < plan.width(); x++)
            for (int z = 0; z < plan.depth(); z++)
            {
                for (int y = 1; y <= RuneRuinPlan.HEIGHT; y++)
                    if (!plan.parts().containsKey(new BlockPos(x, y, z)))
                        set(level, corner.offset(x, y, z), Blocks.AIR.defaultBlockState(), within);
                if (plan.parts().containsKey(new BlockPos(x, 0, z)))
                    foot(level, corner.offset(x, -1, z), within);
            }
        // From the floor up, so a crop finds its soil and nothing is placed over a block not there yet
        plan.parts().entrySet().stream().sorted(java.util.Map.Entry.comparingByKey()).forEach(entry ->
        {
            var pos = corner.offset(entry.getKey());
            if (!within.test(pos))
                return;
            var part = entry.getValue();
            level.setBlock(pos, state(part, random), Block.UPDATE_CLIENTS);
            if (part.barrel())
                RandomizableContainer.setBlockEntityLootTable(level, random, pos, loot(part));
        });
    }

    private static void foot(ServerLevelAccessor level, BlockPos top, Predicate<BlockPos> within)
    {
        for (int down = 0; down < FOOTING; down++)
        {
            var pos = top.below(down);
            if (!within.test(pos) || level.getBlockState(pos).isSolidRender() && down > 0)
                return;
            set(level, pos, VoidHeartBlocks.VOIDSTONE_BRICKS.defaultBlockState(), within);
        }
    }

    private static void set(ServerLevelAccessor level, BlockPos pos, BlockState state, Predicate<BlockPos> within)
    {
        if (within.test(pos))
            level.setBlock(pos, state, Block.UPDATE_CLIENTS);
    }

    static ResourceKey<net.minecraft.world.level.storage.loot.LootTable> loot(RuneRuinPlan.Part part)
    {
        return ResourceKey.create(Registries.LOOT_TABLE, Identifier.fromNamespaceAndPath(MODID, "chests/rune_ruin/" + part.name().toLowerCase(Locale.ROOT)));
    }

    private static BlockState state(RuneRuinPlan.Part part, RandomSource random)
    {
        return switch (part)
        {
            case BRICK -> VoidHeartBlocks.VOIDSTONE_BRICKS.defaultBlockState();
            case CRACKED -> VoidHeartBlocks.VOIDSTONE_BRICKS_CRACKED.defaultBlockState();
            case POLISHED -> VoidHeartBlocks.VOIDSTONE_POLISHED.defaultBlockState();
            case PILLAR -> VoidHeartBlocks.VOIDSTONE_PILLAR.defaultBlockState();
            case SLAB -> VoidHeartBlocks.VOIDSTONE_BRICKS_SLAB.defaultBlockState();
            case SOIL -> Blocks.FARMLAND.defaultBlockState().setValue(FarmlandBlock.MOISTURE, FarmlandBlock.MAX_MOISTURE);
            case WATER -> Blocks.WATER.defaultBlockState();
            case CROP -> Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, random.nextInt(CropBlock.MAX_AGE));
            // Lids up, so its sides are all alike under a rune
            case SEEDS, HARVEST, ORE, SMELTED -> Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, net.minecraft.core.Direction.UP);
        };
    }
}
