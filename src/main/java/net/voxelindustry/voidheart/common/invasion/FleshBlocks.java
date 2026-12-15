package net.voxelindustry.voidheart.common.invasion;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.energy.ley.LeyWards;
import org.jspecify.annotations.Nullable;

import java.util.Set;

/**
 * Turns the world to flesh by {@link FleshPalette}, a column at a time, from its top down through whatever stands there and {@link #DEPTH} blocks into the
 * ground. Whatever holds a block entity is never broken or replaced, by the front or anything else of the breach, only grown over with veins.
 */
public final class FleshBlocks
{
    public static final int DEPTH = 4;
    // However tall what stands on a column, the flesh takes no more than this much of it under its top
    private static final int MAX_SCAN = 64;

    private static final Set<SoundType> STONE = Set.of(SoundType.STONE, SoundType.DEEPSLATE, SoundType.DEEPSLATE_BRICKS, SoundType.DEEPSLATE_TILES,
            SoundType.POLISHED_DEEPSLATE, SoundType.TUFF, SoundType.TUFF_BRICKS, SoundType.POLISHED_TUFF, SoundType.CALCITE, SoundType.DRIPSTONE_BLOCK,
            SoundType.BASALT, SoundType.NETHERRACK, SoundType.NETHER_BRICKS, SoundType.MUD_BRICKS, SoundType.BONE_BLOCK, SoundType.AMETHYST,
            SoundType.NETHER_GOLD_ORE, SoundType.NETHER_ORE, SoundType.ANCIENT_DEBRIS, SoundType.LODESTONE, SoundType.GILDED_BLACKSTONE,
            SoundType.PACKED_MUD, SoundType.DECORATED_POT, SoundType.DECORATED_POT_CRACKED, SoundType.RESIN_BRICKS, SoundType.CINNABAR, SoundType.SPAWNER);
    private static final Set<SoundType> METAL = Set.of(SoundType.METAL, SoundType.COPPER, SoundType.COPPER_BULB, SoundType.COPPER_GRATE, SoundType.ANVIL,
            SoundType.NETHERITE_BLOCK, SoundType.LANTERN, SoundType.CHAIN, SoundType.HEAVY_CORE, SoundType.VAULT, SoundType.TRIAL_SPAWNER, SoundType.IRON);
    private static final Set<SoundType> WOOD = Set.of(SoundType.WOOD, SoundType.NETHER_WOOD, SoundType.BAMBOO_WOOD, SoundType.CHERRY_WOOD,
            SoundType.BAMBOO, SoundType.STEM, SoundType.SCAFFOLDING, SoundType.LADDER, SoundType.HANGING_SIGN, SoundType.NETHER_WOOD_HANGING_SIGN,
            SoundType.BAMBOO_WOOD_HANGING_SIGN, SoundType.CHERRY_WOOD_HANGING_SIGN, SoundType.CHISELED_BOOKSHELF, SoundType.SHELF);
    private static final Set<SoundType> GLASS = Set.of(SoundType.GLASS);
    private static final Set<SoundType> CLOTH = Set.of(SoundType.WOOL);

    private FleshBlocks()
    {
    }

    public static boolean isFlesh(BlockState state)
    {
        return InvasionContent.isFlesh(state.getBlock());
    }

    /**
     * Whether a block holds a block entity of its own, a chest, a furnace or a machine, which the breach must leave whole.
     */
    public static boolean holdsEntity(BlockState state)
    {
        return state.hasBlockEntity() && !state.is(InvasionContent.BREACH_CORE);
    }

    public static FleshPalette.Traits traits(ServerLevel level, BlockPos pos, BlockState state)
    {
        boolean air = state.isAir();
        boolean liquid = state.getBlock() instanceof LiquidBlock;
        boolean unbreakable = !air && state.getDestroySpeed(level, pos) < 0;
        boolean foliage = state.is(BlockTags.LEAVES) || state.is(BlockTags.FLOWERS) || state.is(BlockTags.CROPS) || state.is(BlockTags.SAPLINGS)
                || state.is(BlockTags.REPLACEABLE_BY_TREES) || state.is(Blocks.CACTUS) || state.is(Blocks.SUGAR_CANE) || state.is(Blocks.PUMPKIN)
                || state.is(Blocks.MELON) || state.is(BlockTags.CAVE_VINES);
        boolean bodiless = !air && state.getCollisionShape(level, pos).isEmpty();
        return new FleshPalette.Traits(air, liquid, unbreakable, holdsEntity(state), isFlesh(state), foliage, bodiless, matter(state));
    }

    private static FleshPalette.Matter matter(BlockState state)
    {
        var sound = state.getSoundType();
        if (state.is(BlockTags.LOGS) || state.is(BlockTags.PLANKS) || WOOD.contains(sound))
            return FleshPalette.Matter.WOOD;
        if (STONE.contains(sound) || state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(BlockTags.STONE_BRICKS))
            return FleshPalette.Matter.STONE;
        if (METAL.contains(sound))
            return FleshPalette.Matter.METAL;
        if (GLASS.contains(sound))
            return FleshPalette.Matter.GLASS;
        if (CLOTH.contains(sound))
            return FleshPalette.Matter.CLOTH;
        return FleshPalette.Matter.SOIL;
    }

    /**
     * Which wet columns get a raft over their water, by where they lie from their breach.
     */
    @FunctionalInterface
    public interface RaftRule
    {
        boolean rafts(int x, int z);
    }

    /**
     * What a block of the world becomes: what it was eaten away to leaves water behind where it stood in water, so nothing eaten under the sea opens a
     * pocket of air.
     */
    public static BlockState stateFor(FleshPalette.Result result, BlockState was)
    {
        if (result == FleshPalette.Result.EATEN && was.getFluidState().is(FluidTags.WATER))
            return Blocks.WATER.defaultBlockState();
        return stateFor(result);
    }

    public static BlockState stateFor(FleshPalette.Result result)
    {
        return switch (result)
        {
            case FLESH -> InvasionContent.BREACH_FLESH.defaultBlockState();
            case GRISTLE -> InvasionContent.BREACH_GRISTLE.defaultBlockState();
            case BONE -> InvasionContent.BREACH_BONE.defaultBlockState();
            case MEMBRANE -> InvasionContent.BREACH_MEMBRANE.defaultBlockState();
            case EATEN -> Blocks.AIR.defaultBlockState();
            case KEEP, COVER -> throw new IllegalArgumentException("Nothing to place for a kept block");
        };
    }

    /**
     * Puts something of the breach in place of whatever stands there, unless that holds a block entity, which is left be.
     *
     * @return whether it was put there
     */
    public static boolean replace(ServerLevel level, BlockPos pos, BlockState with)
    {
        if (holdsEntity(level.getBlockState(pos)))
            return false;
        return level.setBlock(pos, BreachFleshBlock.at(with, pos), Block.UPDATE_ALL);
    }

    /**
     * Whether a block is the water's top a raft may lie on: water, or the ice over it.
     */
    private static boolean isOpenWater(BlockState state)
    {
        return BreachTethers.isWater(state) || state.is(Blocks.ICE);
    }

    /**
     * Whether a ward holds this column out of the flesh's reach.
     */
    public static boolean warded(ServerLevel level, int x, int y, int z)
    {
        return LeyWards.strongest(level, new Vec3(x + 0.5, y + 0.5, z + 0.5)) != null;
    }

    /**
     * Takes one column: everything standing on it from its top down, then the ground under it {@link #DEPTH} blocks deep. The ground is where the land lay
     * when the world was made, or lower where it has been dug out, so a tower is taken whole and a pit no deeper than its floor. What it can't turn is
     * grown over with veins, and by a chance a vein sprouts on the flesh it leaves on top. Water stays, but where the rule says so the top water block
     * open to the sky becomes raft, and the sea floor under it turns as land does. The chunk must be loaded.
     *
     * @param raft which wet columns are rafted, or null to leave water open
     * @return how many blocks it changed
     */
    public static int takeColumn(ServerLevel level, int x, int z, float sproutChance, @Nullable RaftRule raft)
    {
        int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
        if (top < level.getMinY() || warded(level, x, top, z))
            return 0;
        var chunks = level.getChunkSource();
        int ground = chunks.getGenerator().getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level, chunks.randomState()) - 1;
        int bottom = Math.max(level.getMinY(), Math.max(Math.min(ground, top) - DEPTH + 1, top - MAX_SCAN));
        // A glebe bred to hold may keep its column from the flesh, for now
        if (net.voxelindustry.voidheart.common.content.glebe.GlebeState.growsIn(level)
                && net.voxelindustry.voidheart.common.content.glebe.GlebeState.get(level).holdsAgainstFlesh(level, x, bottom, top, z))
            return 0;

        int changed = 0;
        // The first block left standing from the top, where a vein may sprout if it is flesh
        BlockPos surface = null;
        boolean waterSeen = false;
        var cursor = new BlockPos.MutableBlockPos(x, top, z);
        for (int y = top; y >= bottom; y--)
        {
            cursor.setY(y);
            var state = level.getBlockState(cursor);
            // Raft already laid is the water's top, so a column taken again doesn't raft the water under it too
            if (!waterSeen && state.is(InvasionContent.BREACH_BLOAT))
            {
                waterSeen = true;
                if (surface == null)
                    surface = cursor.immutable();
                continue;
            }
            // The water's top, the first water down the column whatever arches over it, as a rib: raft, where its breach lays one
            if (!waterSeen && isOpenWater(state))
            {
                waterSeen = true;
                if (raft != null && raft.rafts(x, z))
                {
                    if (replace(level, cursor, BreachFleshBlock.at(InvasionContent.BREACH_BLOAT.defaultBlockState(), cursor)))
                        changed++;
                    if (surface == null)
                        surface = cursor.immutable();
                    continue;
                }
                // Ice the raft passes over stays as the water's top
                if (state.is(Blocks.ICE))
                {
                    if (surface == null)
                        surface = cursor.immutable();
                    continue;
                }
            }
            // An artery lying over the column is the breach's own, and the flesh turns the ground under it
            if (state.is(InvasionContent.BREACH_ARTERY) || state.is(InvasionContent.BREACH_ARTERY_DRAPE))
                continue;
            var result = FleshPalette.of(traits(level, cursor, state));
            if (result == FleshPalette.Result.COVER)
                BreachVeinBlock.cover(level, cursor);
            else if (result.changes() && replace(level, cursor, stateFor(result, state)))
                changed++;
            if (surface == null)
            {
                var left = level.getBlockState(cursor);
                if (!left.isAir() && !left.is(InvasionContent.BREACH_VEIN) && !left.is(InvasionContent.BREACH_PUSTULE))
                    surface = cursor.immutable();
            }
        }
        if (surface != null && level.getRandom().nextFloat() < sproutChance)
            BreachVeinBlock.sprout(level, surface);
        return changed;
    }
}
