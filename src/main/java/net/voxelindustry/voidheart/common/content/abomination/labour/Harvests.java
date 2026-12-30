package net.voxelindustry.voidheart.common.content.abomination.labour;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.AttachedStemBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.voxelindustry.voidheart.common.content.glebe.GlebeCellBlock;
import net.voxelindustry.voidheart.common.content.glebe.GlebeYields;

import java.util.ArrayList;
import java.util.List;

/**
 * What a labourer reaps and how it plants back: a ripe crop, nether wart or cocoa pod is reaped and set again from what it gave; a ripe berry bush is
 * picked; a melon or pumpkin is taken from its stem; sugar cane, cactus and bamboo are cut above their lowest block; a glebe's ripe Fruit cell is picked and
 * ripens again.
 */
public final class Harvests
{
    private static final int TALL_LIMIT = 32;

    private Harvests()
    {
    }

    public static boolean ripe(ServerLevel level, BlockPos pos, BlockState state)
    {
        var block = state.getBlock();
        if (block instanceof GlebeCellBlock)
            return GlebeYields.ripeFruit(level, pos, state);
        if (ripeCrop(state))
            return true;
        if (block instanceof SweetBerryBushBlock)
            return state.getValue(SweetBerryBushBlock.AGE) >= SweetBerryBushBlock.MAX_AGE;
        if (state.is(Blocks.MELON) || state.is(Blocks.PUMPKIN))
            return onStem(level, pos);
        if (tall(state))
            return level.getBlockState(pos.below()).is(block) && !level.getBlockState(pos.below(2)).is(block);
        return false;
    }

    /** Whether it is a ripe crop, nether wart or cocoa pod, which {@link #reap} plants back from what it gave. */
    public static boolean ripeCrop(BlockState state)
    {
        return switch (state.getBlock())
        {
            case CropBlock crop -> crop.isMaxAge(state);
            case NetherWartBlock _ -> state.getValue(NetherWartBlock.AGE) >= NetherWartBlock.MAX_AGE;
            case CocoaBlock _ -> state.getValue(CocoaBlock.AGE) >= CocoaBlock.MAX_AGE;
            default -> false;
        };
    }

    private static boolean tall(BlockState state)
    {
        return state.is(Blocks.SUGAR_CANE) || state.is(Blocks.CACTUS) || state.is(Blocks.BAMBOO);
    }

    private static boolean onStem(ServerLevel level, BlockPos pos)
    {
        for (var side : Direction.Plane.HORIZONTAL)
        {
            var stem = level.getBlockState(pos.relative(side));
            if (stem.getBlock() instanceof AttachedStemBlock && stem.getValue(AttachedStemBlock.FACING) == side.getOpposite())
                return true;
        }
        return false;
    }

    /** Reaps the ripe block, planting it back where it grows again; returns what it gave, less what went back in the ground. */
    public static List<ItemStack> reap(ServerLevel level, BlockPos pos, BlockState state, Entity reaper)
    {
        var block = state.getBlock();
        if (block instanceof GlebeCellBlock)
            return new ArrayList<>(GlebeYields.reapFruit(level, pos));
        if (block instanceof SweetBerryBushBlock)
        {
            var drops = new ArrayList<ItemStack>();
            drops.add(new ItemStack(net.minecraft.world.item.Items.SWEET_BERRIES, 2 + level.getRandom().nextInt(2)));
            level.setBlock(pos, state.setValue(SweetBerryBushBlock.AGE, 1), Block.UPDATE_CLIENTS);
            level.playSound(null, pos, net.minecraft.sounds.SoundEvents.SWEET_BERRY_BUSH_PICK_BERRIES, net.minecraft.sounds.SoundSource.BLOCKS, 1,
                    0.8F + level.getRandom().nextFloat() * 0.4F);
            return drops;
        }
        if (tall(state))
        {
            var drops = new ArrayList<ItemStack>();
            var top = pos;
            while (top.getY() - pos.getY() < TALL_LIMIT && level.getBlockState(top.above()).is(block))
                top = top.above();
            for (var at = top; at.getY() >= pos.getY(); at = at.below())
                drops.addAll(take(level, at, level.getBlockState(at), reaper));
            return drops;
        }

        var drops = new ArrayList<>(take(level, pos, state, reaper));
        BlockState replanted = null;
        if (block instanceof CropBlock crop)
            replanted = crop.getStateForAge(0);
        else if (block instanceof NetherWartBlock)
            replanted = state.setValue(NetherWartBlock.AGE, 0);
        else if (block instanceof CocoaBlock)
            replanted = state.setValue(CocoaBlock.AGE, 0);
        if (replanted != null && spend(drops, block.asItem()))
            level.setBlock(pos, replanted, Block.UPDATE_ALL);
        return drops;
    }

    /** Breaks the block without dropping it, returning what it would drop. */
    private static List<ItemStack> take(ServerLevel level, BlockPos pos, BlockState state, Entity reaper)
    {
        var drops = Block.getDrops(state, level, pos, level.getBlockEntity(pos), reaper, ItemStack.EMPTY);
        level.levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, pos, Block.getId(state));
        level.removeBlock(pos, false);
        return drops;
    }

    /** Takes one of the item from the drops, for planting back; whether there was one. */
    private static boolean spend(List<ItemStack> drops, net.minecraft.world.item.Item seed)
    {
        for (var stack : drops)
            if (stack.is(seed))
            {
                stack.shrink(1);
                drops.removeIf(ItemStack::isEmpty);
                return true;
            }
        return false;
    }
}
