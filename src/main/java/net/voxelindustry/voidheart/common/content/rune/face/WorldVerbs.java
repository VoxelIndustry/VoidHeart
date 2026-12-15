package net.voxelindustry.voidheart.common.content.rune.face;

import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.CandleCakeBlock;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.AbstractCandleBlock;
import net.minecraft.tags.BlockTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.resources.Identifier;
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
import net.voxelindustry.voidheart.common.content.rune.FormDelivery;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.RuneBalance;
import net.voxelindustry.voidheart.common.content.rune.RuneEffects;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/**
 * What a face rune's element does to the blocks and items its form reaches, through the Block and Item target glyphs. Fiery smelts in place, melts ice
 * and lights what will burn, Stillness freezes fluids, holds falling blocks and stops items, Contravoid breaks blocks and destroys items, Offering grows
 * crops and mends items. Suffering moves and Void carries along a complex's edges, so a lone rune has nothing to do with either; {@link Carrying} does that
 * for them. A Scoured rune does no harm to what it reaches: Fiery puts fire out instead, and Contravoid leaves blocks and items whole.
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
        return onBlocks(level, cast, List.of(front), out, own, null);
    }

    /**
     * Acts on every block the rune's form reaches from the blocks in front of its faces, of the kind it is keyed to.
     */
    public static List<BlockPos> onBlocks(ServerLevel level, RuneEffects.Cast cast, List<BlockPos> fronts, Direction out, Set<BlockPos> own,
                                          @Nullable Identifier key)
    {
        var reached = reachedBlocks(level, cast, fronts, out, own, key);
        for (var pos : reached)
            onBlock(level, cast, pos);
        return reached;
    }

    /**
     * The blocks a rune's form reaches from the block in front of its face that its element can act on.
     */
    public static List<BlockPos> reachedBlocks(ServerLevel level, RuneEffects.Cast cast, BlockPos front, Direction out, Set<BlockPos> own)
    {
        return reachedBlocks(level, cast, List.of(front), out, own, null);
    }

    /**
     * The blocks a rune's form reaches from the blocks in front of its faces that its element can act on, of the kind it is keyed to.
     */
    public static List<BlockPos> reachedBlocks(ServerLevel level, RuneEffects.Cast cast, List<BlockPos> fronts, Direction out, Set<BlockPos> own,
                                               @Nullable Identifier key)
    {
        return TargetReach.blocks(cast.form(), fronts, out, pos -> level.isLoaded(pos) && keyed(level, key, pos) && acts(level, cast, pos),
                pos -> wall(level, pos), (from, to) -> level.getBlockState(from).getBlock() == level.getBlockState(to).getBlock(), own, reach(cast));
    }

    /** How far a rune's lanes run out from its faces, and how many layers deep a Burst works: further for a Deep rune. */
    public static int reach(RuneEffects.Cast cast)
    {
        return cast.tempers().contains(Glyph.DEEP) ? Math.round(RuneBalance.TARGET_LINE_BLOCKS * RuneBalance.DEEP_RANGE) : RuneBalance.TARGET_LINE_BLOCKS;
    }

    static boolean keyed(ServerLevel level, @Nullable Identifier key, BlockPos pos)
    {
        return RuneKeys.admits(key, level.getBlockState(pos));
    }

    /**
     * Acts on the blocks a rune upstream touched, those of them its element can act on.
     *
     * @return the blocks it acted on
     */
    public static List<BlockPos> onBlocksAt(ServerLevel level, RuneEffects.Cast cast, List<BlockPos> aimed, Set<BlockPos> own)
    {
        return onBlocksAt(level, cast, aimed, own, null);
    }

    public static List<BlockPos> onBlocksAt(ServerLevel level, RuneEffects.Cast cast, List<BlockPos> aimed, Set<BlockPos> own, @Nullable Identifier key)
    {
        var acted = aimed.stream().filter(pos -> !own.contains(pos) && level.isLoaded(pos) && keyed(level, key, pos) && acts(level, cast, pos)).toList();
        for (var pos : acted)
            onBlock(level, cast, pos);
        return acted;
    }

    /**
     * Acts on what a rune answering one upstream reaches from the blocks that one touched, its own form spreading from them, of the kind it is keyed to.
     *
     * @return the blocks it acted on
     */
    public static List<BlockPos> onBlocksFrom(ServerLevel level, RuneEffects.Cast cast, List<BlockPos> touched, Direction out, Set<BlockPos> own,
                                              @Nullable Identifier key)
    {
        var reached = reachedFrom(level, cast, touched, out, own, key);
        for (var pos : reached)
            onBlock(level, cast, pos);
        return reached;
    }

    /** The blocks a rune answering one upstream reaches from the blocks that one touched, as {@link TargetReach#from} spreads its form. */
    public static List<BlockPos> reachedFrom(ServerLevel level, RuneEffects.Cast cast, List<BlockPos> touched, Direction out, Set<BlockPos> own,
                                             @Nullable Identifier key)
    {
        return TargetReach.from(cast.form(), touched, out, pos -> level.isLoaded(pos) && keyed(level, key, pos) && acts(level, cast, pos),
                pos -> wall(level, pos), (from, to) -> level.getBlockState(from).getBlock() == level.getBlockState(to).getBlock(), own, reach(cast));
    }

    static boolean wall(ServerLevel level, BlockPos pos)
    {
        return !level.isLoaded(pos) || !level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
    }

    private static boolean scoured(RuneEffects.Cast cast)
    {
        return cast.tempers().contains(Glyph.SCOURED);
    }

    static boolean acts(ServerLevel level, RuneEffects.Cast cast, BlockPos pos)
    {
        var state = level.getBlockState(pos);
        if (scoured(cast))
            return switch (cast.element().kind())
            {
                case FIERY -> quenches(state);
                case CONTRAVOID -> false;
                case null, default -> acts(level, cast.element(), pos, state);
            };
        return acts(level, cast.element(), pos, state);
    }

    private static boolean acts(ServerLevel level, Glyph element, BlockPos pos, BlockState state)
    {
        return switch (element.kind())
        {
            case SUFFERING, VOID -> Carrying.movable(level, pos, state) && !holdsBack(level, pos) && !unripe(level, pos, state);
            case FIERY -> melts(state) || !state.isAir() && !state.hasBlockEntity() && smelted(level, state) != null || lights(level, pos, state);
            case STILLNESS -> freezes(level, pos) != null || state.getBlock() instanceof FallingBlock && !HeldFalls.held(level, pos);
            case CONTRAVOID -> !state.isAir() && state.getFluidState().isEmpty() && state.getDestroySpeed(level, pos) >= 0 && !state.hasBlockEntity()
                               && !holdsBack(level, pos) && !unripe(level, pos, state);
            case OFFERING -> state.getBlock() instanceof BonemealableBlock grows && grows.isValidBonemealTarget(level, pos, state, BonemealSource.INTERACTION);
            case null -> element.element().actsOn(level, pos, state);
            default -> false;
        };
    }

    /**
     * Whether a crop, cocoa or nether wart is still growing. Runes taking blocks away leave it standing, so a farm harvests only what is ripe.
     */
    static boolean unripe(BlockState state)
    {
        var block = state.getBlock();
        if (block instanceof CropBlock crop)
            return !crop.isMaxAge(state);
        if (block instanceof CocoaBlock)
            return state.getValue(CocoaBlock.AGE) < CocoaBlock.MAX_AGE;
        if (block instanceof NetherWartBlock)
            return state.getValue(NetherWartBlock.AGE) < NetherWartBlock.MAX_AGE;
        return false;
    }

    /**
     * Whether a block is an unripe crop, or the ground one stands on, which runes taking blocks away leave alone: taking the farmland would pop the crop.
     */
    static boolean unripe(ServerLevel level, BlockPos pos, BlockState state)
    {
        return unripe(state) || level.isLoaded(pos.above()) && unripe(level.getBlockState(pos.above()));
    }

    /**
     * Whether a block holds back water or lava beside it, which a rune taking blocks away leaves standing rather than let the fluid in, so a quarry stops
     * short of it.
     */
    static boolean holdsBack(ServerLevel level, BlockPos pos)
    {
        for (var side : Direction.values())
        {
            var beside = pos.relative(side);
            if (level.isLoaded(beside) && !level.getFluidState(beside).isEmpty())
                return true;
        }
        return false;
    }

    private static void onBlock(ServerLevel level, RuneEffects.Cast cast, BlockPos pos)
    {
        var state = level.getBlockState(pos);
        if (scoured(cast) && cast.element() == Glyph.FIERY)
        {
            quench(level, pos, state);
            return;
        }
        switch (cast.element().kind())
        {
            case FIERY ->
            {
                if (lights(level, pos, state))
                {
                    light(level, pos, state);
                    break;
                }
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
                else if (state.getBlock() instanceof FallingBlock)
                {
                    HeldFalls.hold(level, pos, RuneBalance.HOLD_FALLING_TICKS);
                    level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.5F, 0.6F);
                }
            }
            case CONTRAVOID -> level.destroyBlock(pos, true);
            case OFFERING ->
            {
                if (state.getBlock() instanceof BonemealableBlock grows && grows.isBonemealSuccess(level, level.getRandom(), pos, state, BonemealSource.INTERACTION))
                    grows.performBonemeal(level, level.getRandom(), pos, state, BonemealSource.INTERACTION);
                level.levelEvent(LevelEvent.PARTICLES_AND_SOUND_PLANT_GROWTH, pos, 15);
            }
            case null -> cast.element().element().onBlock(level, pos, state);
            default ->
            {
            }
        }
    }

    /**
     * Whether Fiery lights this: an unlit campfire or candle, or the air over a block that burns, as flint and steel would.
     */
    private static boolean lights(ServerLevel level, BlockPos pos, BlockState state)
    {
        if (CampfireBlock.canLight(state) || CandleBlock.canLight(state) || CandleCakeBlock.canLight(state))
            return true;
        return state.isAir() && level.getBlockState(pos.below()).ignitedByLava() && BaseFireBlock.canBePlacedAt(level, pos, Direction.UP);
    }

    private static void light(ServerLevel level, BlockPos pos, BlockState state)
    {
        if (state.hasProperty(BlockStateProperties.LIT))
            level.setBlockAndUpdate(pos, state.setValue(BlockStateProperties.LIT, true));
        else
            level.setBlockAndUpdate(pos, BaseFireBlock.getState(level, pos));
        level.playSound(null, pos, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 0.6F, 1.2F);
    }

    /** Whether a Scoured Fiery rune has a flame here to put out. */
    private static boolean quenches(BlockState state)
    {
        return state.is(BlockTags.FIRE) || state.hasProperty(BlockStateProperties.LIT) && state.getValue(BlockStateProperties.LIT)
                                           && (state.getBlock() instanceof CampfireBlock || state.getBlock() instanceof AbstractCandleBlock);
    }

    private static void quench(ServerLevel level, BlockPos pos, BlockState state)
    {
        if (!quenches(state))
            return;
        if (state.is(BlockTags.FIRE))
            level.removeBlock(pos, false);
        else
            level.setBlockAndUpdate(pos, state.setValue(BlockStateProperties.LIT, false));
        level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.5F, 1.4F);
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
     * @return the items it acted on, and any it laid beside them
     */
    public static List<ItemEntity> onItems(ServerLevel level, RuneEffects.Cast cast, AABB front, Vec3 out, Direction facing)
    {
        return onItems(level, cast, front, out, facing, null);
    }

    public static List<ItemEntity> onItems(ServerLevel level, RuneEffects.Cast cast, AABB front, Vec3 out, Direction facing, @Nullable Identifier key)
    {
        var items = reachedItems(level, cast, front, out, facing, key);
        var touched = new ArrayList<>(items);
        for (var item : items)
            touched.addAll(onItem(level, cast.element(), item));
        return touched;
    }

    /**
     * Acts on the items a rune upstream touched, those still lying in the world that its element can act on.
     *
     * @return the items it acted on, and any it laid beside them
     */
    public static List<ItemEntity> onItemsIn(ServerLevel level, RuneEffects.Cast cast, List<ItemEntity> aimed)
    {
        return onItemsIn(level, cast, aimed, null);
    }

    public static List<ItemEntity> onItemsIn(ServerLevel level, RuneEffects.Cast cast, List<ItemEntity> aimed, @Nullable Identifier key)
    {
        var acted = aimed.stream().filter(item -> item.isAlive() && RuneKeys.admits(key, item.getItem()) && acts(level, cast, item.getItem())).toList();
        var touched = new ArrayList<>(acted);
        for (var item : acted)
            touched.addAll(onItem(level, cast.element(), item));
        return touched;
    }

    /**
     * The items lying where a rune's form reaches that its element can act on.
     */
    public static List<ItemEntity> reachedItems(ServerLevel level, RuneEffects.Cast cast, AABB front, Vec3 out, Direction facing)
    {
        return reachedItems(level, cast, front, out, facing, null);
    }

    /**
     * The items of the kind a rune is keyed to lying where its form reaches that its element can act on.
     */
    public static List<ItemEntity> reachedItems(ServerLevel level, RuneEffects.Cast cast, AABB front, Vec3 out, Direction facing, @Nullable Identifier key)
    {
        var normal = new Vec3(facing.getStepX(), facing.getStepY(), facing.getStepZ());
        Predicate<ItemEntity> takes = item -> item.isAlive() && RuneKeys.admits(key, item.getItem()) && acts(level, cast, item.getItem());
        List<ItemEntity> items;
        if (cast.form().delivery() == FormDelivery.BOLT || cast.form().delivery() == FormDelivery.BEAM)
        {
            // A wide rune's line runs in a lane before each block of its front, and each lane stops at its own first wall
            var found = new LinkedHashSet<ItemEntity>();
            for (var lane : BlockPos.betweenClosed(BlockPos.containing(front.minX + 0.5, front.minY + 0.5, front.minZ + 0.5),
                    BlockPos.containing(front.maxX - 0.5, front.maxY - 0.5, front.maxZ - 0.5)))
                found.addAll(level.getEntitiesOfClass(ItemEntity.class, new AABB(lane).expandTowards(normal.scale(openAhead(level, lane, facing))), takes));
            items = new ArrayList<>(found);
        }
        else
        {
            var reach = cast.form().delivery() == FormDelivery.TOUCH ? front : burstItemReach(front, facing);
            items = level.getEntitiesOfClass(ItemEntity.class, reach, takes);
        }
        if (cast.form().delivery() == FormDelivery.BOLT && items.size() > 1)
            items = List.of(items.stream().min((a, b) -> Double.compare(a.distanceToSqr(out), b.distanceToSqr(out))).orElseThrow());
        return items;
    }

    /**
     * Where a rune that is neither a line nor a Touch gathers items: its front widened on every side across the face and outward along it, never back behind
     * the face into the rune's own block.
     */
    public static AABB burstItemReach(AABB front, Direction facing)
    {
        var box = front.inflate(RuneBalance.TARGET_ITEM_BURST_BLOCKS);
        return switch (facing)
        {
            case UP -> box.setMinY(front.minY);
            case DOWN -> box.setMaxY(front.maxY);
            case EAST -> box.setMinX(front.minX);
            case WEST -> box.setMaxX(front.maxX);
            case SOUTH -> box.setMinZ(front.minZ);
            case NORTH -> box.setMaxZ(front.maxZ);
        };
    }

    /** How many blocks past the first in front a line runs before a wall, none when the first is one. */
    static int openAhead(ServerLevel level, BlockPos front, Direction facing)
    {
        if (wall(level, front))
            return 0;
        int open = 0;
        while (open < RuneBalance.TARGET_LINE_BLOCKS - 1 && !wall(level, front.relative(facing, open + 1)))
            open++;
        return open;
    }

    private static boolean acts(ServerLevel level, RuneEffects.Cast cast, ItemStack stack)
    {
        // A Scoured rune burns and destroys nothing
        if (scoured(cast) && (cast.element() == Glyph.FIERY || cast.element() == Glyph.CONTRAVOID))
            return false;
        return switch (cast.element().kind())
        {
            case FIERY -> smelt(level, stack) != null;
            case STILLNESS, CONTRAVOID, SUFFERING, VOID -> true;
            case OFFERING -> stack.isDamaged();
            case null -> cast.element().element().actsOn(level, stack);
            default -> false;
        };
    }

    /**
     * @return the items it laid beside this one, so a rune downstream reaches them too
     */
    private static List<ItemEntity> onItem(ServerLevel level, Glyph element, ItemEntity item)
    {
        var stack = item.getItem();
        var laid = new ArrayList<ItemEntity>();
        switch (element.kind())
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
                    var beside = new ItemEntity(level, item.getX(), item.getY(), item.getZ(), result.copyWithCount(count));
                    level.addFreshEntity(beside);
                    laid.add(beside);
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
            case null -> laid.addAll(element.element().onItem(level, item));
            default ->
            {
            }
        }
        return laid;
    }
}
