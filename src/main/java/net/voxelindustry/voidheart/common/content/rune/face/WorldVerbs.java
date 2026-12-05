package net.voxelindustry.voidheart.common.content.rune.face;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.IceBlock;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.level.block.BonemealSource;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.RuneBalance;
import net.voxelindustry.voidheart.common.content.rune.RuneEffects;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Set;

/**
 * What a face rune's element does to the blocks and items its form reaches, through the Block and Item target glyphs. Fiery smelts in place and melts ice,
 * Stillness freezes fluids and stops items, Contravoid breaks blocks and destroys items, Offering grows crops and mends items. Suffering moves and Void
 * carries along a complex's edges, so a lone rune has nothing to do with either; {@link Carrying} does that for them.
 */
public final class WorldVerbs
{
    private static final RecipeManager.CachedCheck<SingleRecipeInput, SmeltingRecipe> SMELTING = RecipeManager.createCheck(RecipeType.SMELTING);

    private WorldVerbs()
    {
    }

    /**
     * Whether a lone rune of this element can act on a target at all.
     */
    public static boolean alone(Glyph element)
    {
        return element == Glyph.FIERY || element == Glyph.STILLNESS || element == Glyph.CONTRAVOID || element == Glyph.OFFERING;
    }

    /**
     * Acts on every block the rune's form reaches from the block in front of its face.
     *
     * @return whether anything was done, which is all the rune pays for
     */
    public static List<BlockPos> onBlocks(ServerLevel level, RuneEffects.Cast cast, BlockPos front, Direction out, Set<BlockPos> own)
    {
        var reached = reachedBlocks(level, cast, front, out, own);
        for (var pos : reached)
            onBlock(level, cast.element(), pos);
        return reached;
    }

    /**
     * The blocks a rune's form reaches from the block in front of its face that its element can act on.
     */
    public static List<BlockPos> reachedBlocks(ServerLevel level, RuneEffects.Cast cast, BlockPos front, Direction out, Set<BlockPos> own)
    {
        return TargetReach.blocks(cast.form(), front, out, pos -> level.isLoaded(pos) && acts(level, cast.element(), pos), pos -> wall(level, pos),
                (from, to) -> level.getBlockState(from).getBlock() == level.getBlockState(to).getBlock(), own);
    }

    /**
     * Acts on the blocks a rune upstream touched, those of them its element can act on.
     *
     * @return the blocks it acted on
     */
    public static List<BlockPos> onBlocksAt(ServerLevel level, Glyph element, List<BlockPos> aimed, Set<BlockPos> own)
    {
        var acted = aimed.stream().filter(pos -> !own.contains(pos) && level.isLoaded(pos) && acts(level, element, pos)).toList();
        for (var pos : acted)
            onBlock(level, element, pos);
        return acted;
    }

    private static boolean wall(ServerLevel level, BlockPos pos)
    {
        return !level.isLoaded(pos) || !level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
    }

    static boolean acts(ServerLevel level, Glyph element, BlockPos pos)
    {
        var state = level.getBlockState(pos);
        return switch (element)
        {
            case SUFFERING, VOID -> Carrying.movable(level, pos, state);
            case FIERY -> melts(state) || !state.isAir() && !state.hasBlockEntity() && smelted(level, state) != null;
            case STILLNESS -> freezes(level, pos) != null;
            case CONTRAVOID -> !state.isAir() && state.getFluidState().isEmpty() && state.getDestroySpeed(level, pos) >= 0 && !state.hasBlockEntity();
            case OFFERING -> state.getBlock() instanceof BonemealableBlock grows && grows.isValidBonemealTarget(level, pos, state, BonemealSource.INTERACTION);
            default -> false;
        };
    }

    private static void onBlock(ServerLevel level, Glyph element, BlockPos pos)
    {
        var state = level.getBlockState(pos);
        switch (element)
        {
            case FIERY ->
            {
                if (melts(state))
                {
                    // Ice melts to water as it does in sunlight, frosted ice too, unless the place boils water away
                    boolean water = (state.is(Blocks.ICE) || state.is(Blocks.FROSTED_ICE))
                                    && !level.environmentAttributes().getValue(EnvironmentAttributes.WATER_EVAPORATES, pos);
                    level.setBlockAndUpdate(pos, water ? IceBlock.meltsInto() : Blocks.AIR.defaultBlockState());
                    break;
                }
                var smelted = smelted(level, state);
                if (smelted == null)
                    break;
                if (smelted.getItem() instanceof BlockItem block && smelted.getCount() == 1)
                    level.setBlockAndUpdate(pos, block.getBlock().defaultBlockState());
                else
                {
                    level.removeBlock(pos, false);
                    Block.popResource(level, pos, smelted);
                }
                level.playSound(null, pos, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 0.4F, 1.4F);
            }
            case STILLNESS ->
            {
                var frozen = freezes(level, pos);
                if (frozen != null)
                    level.setBlockAndUpdate(pos, frozen);
            }
            case CONTRAVOID -> level.destroyBlock(pos, true);
            case OFFERING ->
            {
                if (state.getBlock() instanceof BonemealableBlock grows && grows.isBonemealSuccess(level, level.getRandom(), pos, state, BonemealSource.INTERACTION))
                    grows.performBonemeal(level, level.getRandom(), pos, state, BonemealSource.INTERACTION);
                level.levelEvent(LevelEvent.PARTICLES_AND_SOUND_PLANT_GROWTH, pos, 15);
            }
            default ->
            {
            }
        }
    }

    private static boolean melts(BlockState state)
    {
        return state.is(Blocks.ICE) || state.is(Blocks.SNOW) || state.is(Blocks.SNOW_BLOCK) || state.is(Blocks.POWDER_SNOW) || state.is(Blocks.FROSTED_ICE);
    }

    private static @Nullable BlockState freezes(ServerLevel level, BlockPos pos)
    {
        var fluid = level.getFluidState(pos);
        if (fluid.isEmpty() || !level.getBlockState(pos).liquid())
            return null;
        if (fluid.is(FluidTags.WATER))
            return fluid.isSource() ? Blocks.ICE.defaultBlockState() : null;
        if (fluid.is(FluidTags.LAVA))
            return fluid.isSource() ? Blocks.OBSIDIAN.defaultBlockState() : Blocks.COBBLESTONE.defaultBlockState();
        return null;
    }

    private static @Nullable ItemStack smelted(ServerLevel level, BlockState state)
    {
        var item = state.getBlock().asItem();
        if (item == Items.AIR)
            return null;
        return smelt(level, new ItemStack(item));
    }

    private static @Nullable ItemStack smelt(ServerLevel level, ItemStack stack)
    {
        var input = new SingleRecipeInput(stack.copyWithCount(1));
        var recipe = SMELTING.getRecipeFor(input, level).orElse(null);
        if (recipe == null)
            return null;
        var result = recipe.value().assemble(input);
        return result.isEmpty() ? null : result;
    }

    /**
     * Acts on the items lying where the rune's form reaches: just before its face for a Touch, along its line for a Bolt or Beam, around the point in front
     * of it otherwise.
     *
     * @return whether anything was done
     */
    public static List<ItemEntity> onItems(ServerLevel level, RuneEffects.Cast cast, AABB front, Vec3 out, Direction facing)
    {
        var items = reachedItems(level, cast, front, out, facing);
        for (var item : items)
            onItem(level, cast.element(), item);
        return items;
    }

    /**
     * Acts on the items a rune upstream touched, those still lying in the world that its element can act on.
     *
     * @return the items it acted on
     */
    public static List<ItemEntity> onItemsIn(ServerLevel level, Glyph element, List<ItemEntity> aimed)
    {
        var acted = aimed.stream().filter(item -> item.isAlive() && acts(level, element, item.getItem())).toList();
        for (var item : acted)
            onItem(level, element, item);
        return acted;
    }

    /**
     * The items lying where a rune's form reaches that its element can act on.
     */
    public static List<ItemEntity> reachedItems(ServerLevel level, RuneEffects.Cast cast, AABB front, Vec3 out, Direction facing)
    {
        var normal = new Vec3(facing.getStepX(), facing.getStepY(), facing.getStepZ());
        var reach = switch (cast.form())
        {
            case TOUCH -> front;
            case BOLT, BEAM -> front.expandTowards(normal.scale(openAhead(level, BlockPos.containing(front.getCenter()), facing)));
            default -> AABB.ofSize(out, 2 * RuneBalance.TARGET_ITEM_RADIUS, 2 * RuneBalance.TARGET_ITEM_RADIUS, 2 * RuneBalance.TARGET_ITEM_RADIUS);
        };
        List<ItemEntity> items = level.getEntitiesOfClass(ItemEntity.class, reach, item -> item.isAlive() && acts(level, cast.element(), item.getItem()));
        if (cast.form() == Glyph.BOLT && items.size() > 1)
            items = List.of(items.stream().min((a, b) -> Double.compare(a.distanceToSqr(out), b.distanceToSqr(out))).orElseThrow());
        return items;
    }

    /** How many blocks past the first in front a line runs before a wall. */
    private static int openAhead(ServerLevel level, BlockPos front, Direction facing)
    {
        int open = 0;
        while (open < RuneBalance.TARGET_LINE_BLOCKS - 1 && !wall(level, front.relative(facing, open + 1)))
            open++;
        return open;
    }

    private static boolean acts(ServerLevel level, Glyph element, ItemStack stack)
    {
        return switch (element)
        {
            case FIERY -> smelt(level, stack) != null;
            case STILLNESS, CONTRAVOID, SUFFERING, VOID -> true;
            case OFFERING -> stack.isDamaged();
            default -> false;
        };
    }

    private static void onItem(ServerLevel level, Glyph element, ItemEntity item)
    {
        var stack = item.getItem();
        switch (element)
        {
            case FIERY ->
            {
                var result = smelt(level, stack);
                if (result == null)
                    break;
                // What doesn't fit one stack lies beside it rather than being lost
                int left = result.getCount() * stack.getCount();
                int first = Math.min(result.getMaxStackSize(), left);
                item.setItem(result.copyWithCount(first));
                for (left -= first; left > 0; )
                {
                    int count = Math.min(result.getMaxStackSize(), left);
                    level.addFreshEntity(new ItemEntity(level, item.getX(), item.getY(), item.getZ(), result.copyWithCount(count)));
                    left -= count;
                }
            }
            case STILLNESS ->
            {
                item.setDeltaMovement(Vec3.ZERO);
                item.setNoGravity(true);
                item.setUnlimitedLifetime();
            }
            case CONTRAVOID -> item.discard();
            case OFFERING ->
            {
                var mended = stack.copy();
                mended.setDamageValue(Math.max(0, stack.getDamageValue() - RuneBalance.OFFERING_REPAIR));
                item.setItem(mended);
            }
            default ->
            {
            }
        }
    }
}
