package net.voxelindustry.voidheart.common.content.glebe;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import it.unimi.dsi.fastutil.longs.LongSets;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.voxelindustry.voidheart.common.content.covenant.Covenants;
import net.voxelindustry.voidheart.common.content.essence.EssenceReceivers;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/**
 * What a ripe cell gives. A Fruit cell gives a fruit to an empty hand and a Sap cell its sap to a glass bottle, each going back to grown to ripen again. An
 * Essence cell pours a little essence into every receiver beside it each step, the essence its feed draws on, far less than a Distilling Pit makes. A Glow
 * cell's light is its block state's. A labourer with grasping arms reaps Fruit cells as it reaps crops, and a wounded Flesh creature grazes a ripe Nourishing
 * cell of its maker's covenant to mend.
 */
public final class GlebeYields
{
    private GlebeYields()
    {
    }

    /** The essence an Essence strain makes from what feeds it. */
    public static EssenceType essenceOf(Allele feed)
    {
        return switch (feed)
        {
            case LIGHT -> EssenceRegistry.FIERY;
            case WATER, DARK -> EssenceRegistry.STILLNESS;
            case LEY -> EssenceRegistry.OFFERING;
            case VOID -> EssenceRegistry.VOID;
            default -> EssenceRegistry.SUFFERING;
        };
    }

    static boolean pick(ServerLevel level, BlockPos pos, Player player)
    {
        var genome = genomeAt(level, pos);
        if (genome == null || genome.expressed(Locus.YIELD) != Allele.FRUIT || !GlebeState.get(level).harvest(level, pos))
            return false;
        Block.popResource(level, pos, GlebeFruitItem.of(genome));
        level.playSound(null, pos, SoundEvents.SWEET_BERRY_BUSH_PICK_BERRIES, SoundSource.BLOCKS, 1F, 0.8F + level.getRandom().nextFloat() * 0.4F);
        return true;
    }

    static boolean tap(ServerLevel level, BlockPos pos, Player player, InteractionHand hand)
    {
        var genome = genomeAt(level, pos);
        if (genome == null || genome.expressed(Locus.YIELD) != Allele.SAP || !GlebeState.get(level).harvest(level, pos))
            return false;
        var held = player.getItemInHand(hand);
        player.setItemInHand(hand, ItemUtils.createFilledResult(held, player, new ItemStack(GlebeContent.GLEBE_SAP)));
        level.playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 1F, 0.8F);
        return true;
    }

    /** Whether a ripe Fruit cell stands here for a labourer to reap. */
    public static boolean ripeFruit(ServerLevel level, BlockPos pos, BlockState state)
    {
        if (!(state.getBlock() instanceof GlebeCellBlock) || state.getValue(GlebeCellBlock.STAGE) < 2 || !GlebeState.growsIn(level))
            return false;
        var genome = genomeAt(level, pos);
        return genome != null && genome.expressed(Locus.YIELD) == Allele.FRUIT;
    }

    /** Reaps a ripe Fruit cell for a labourer, returning its fruit, or nothing when it was no longer ripe. */
    public static List<ItemStack> reapFruit(ServerLevel level, BlockPos pos)
    {
        var genome = genomeAt(level, pos);
        if (genome == null || !ripeFruit(level, pos, level.getBlockState(pos)) || !GlebeState.get(level).harvest(level, pos))
            return List.of();
        level.playSound(null, pos, SoundEvents.SWEET_BERRY_BUSH_PICK_BERRIES, SoundSource.BLOCKS, 1F, 0.8F + level.getRandom().nextFloat() * 0.4F);
        return List.of(GlebeFruitItem.of(genome));
    }

    /** The nearest ripe Nourishing cell within reach of a point that a creature of this maker may graze, those of the maker's covenant. */
    public static @Nullable BlockPos pasture(ServerLevel level, BlockPos near, int reach, @Nullable UUID maker)
    {
        if (maker == null || !GlebeState.growsIn(level))
            return null;
        var state = GlebeState.get(level);
        var glebe = state.glebe();
        BlockPos best = null;
        double bestDistance = (double) reach * reach;
        for (var planting : glebe.plantings())
        {
            if (planting.genome().expressed(Locus.TEMPER) != Allele.NOURISHING)
                continue;
            var owner = state.ownerOf(planting.lineage());
            if (owner == null || !Covenants.allied(level.getServer(), maker, owner))
                continue;
            for (long position : planting.cells())
            {
                var cell = glebe.cell(position);
                if (cell == null || cell.stage() != Glebe.Stage.RIPE)
                    continue;
                var at = BlockPos.of(position);
                double distance = at.distSqr(near);
                if (distance <= bestDistance)
                {
                    bestDistance = distance;
                    best = at;
                }
            }
        }
        return best;
    }

    /** Grazes a ripe Nourishing cell, setting it back to grown; false when none ripe stands there. */
    public static boolean graze(ServerLevel level, BlockPos pos, @Nullable UUID maker)
    {
        if (!mayGraze(level, pos, maker) || !GlebeState.get(level).harvest(level, pos))
            return false;
        level.playSound(null, pos, SoundEvents.GENERIC_EAT.value(), SoundSource.NEUTRAL, 1F, 0.7F + level.getRandom().nextFloat() * 0.3F);
        return true;
    }

    /** Whether a creature of this maker may still graze the cell here: Nourishing, and planted by its maker or one allied with them. */
    public static boolean mayGraze(ServerLevel level, BlockPos pos, @Nullable UUID maker)
    {
        if (maker == null || !GlebeState.growsIn(level))
            return false;
        var state = GlebeState.get(level);
        var cell = state.glebe().cell(pos.asLong());
        var planting = cell == null ? null : state.glebe().planting(cell.planting());
        if (planting == null || planting.genome().expressed(Locus.TEMPER) != Allele.NOURISHING)
            return false;
        var owner = state.ownerOf(planting.lineage());
        return owner != null && Covenants.allied(level.getServer(), maker, owner);
    }

    /**
     * What a planting's ripe Essence cells did on a step: the cells that poured, and the cells that wanted to, with a receiver or a pit's band beside
     * them that had room, whether or not their feed let them. A starved Void-fed cell still wants to pour, so its draw goes on being asked of it.
     */
    record Poured(LongSet poured, LongSet wanting)
    {
        static final Poured NONE = new Poured(LongSets.EMPTY_SET, LongSets.EMPTY_SET);
    }

    /**
     * Pours each ripe Essence cell of the planting into the receivers beside it. A Void-fed cell only pours while its draw is met, and draws while it wants
     * to pour.
     */
    static Poured pour(ServerLevel level, GlebeState state, Glebe.@Nullable Planting planting, GlebeGround ground)
    {
        if (planting == null || planting.genome().expressed(Locus.YIELD) != Allele.ESSENCE)
            return Poured.NONE;
        var feed = planting.genome().expressed(Locus.FEED);
        var essence = essenceOf(feed);
        var poured = new LongOpenHashSet();
        var wanting = new LongOpenHashSet();
        var glebe = state.glebe();
        var probe = new BlockPos.MutableBlockPos();
        for (long position : planting.cells())
        {
            var cell = glebe.cell(position);
            if (cell == null || cell.stage() != Glebe.Stage.RIPE)
                continue;
            boolean fed = feed != Allele.VOID || ground.fed(position, feed);
            for (var side : Direction.values())
            {
                probe.set(BlockPos.getX(position) + side.getStepX(), BlockPos.getY(position) + side.getStepY(), BlockPos.getZ(position) + side.getStepZ());
                if (!level.isLoaded(probe))
                    continue;
                var receiver = EssenceReceivers.at(level, probe);
                if (receiver != null && receiver.spaceFor(essence) > 0)
                {
                    wanting.add(position);
                    if (!fed)
                        continue;
                    receiver.receive(essence, Math.min(GlebeBalance.ESSENCE_PER_STEP, receiver.spaceFor(essence)));
                    poured.add(position);
                }
            }
            // Lining a Distilling Pit's shaft, it feeds the band that distils from its essence
            var at = BlockPos.of(position);
            if (net.voxelindustry.voidheart.common.energy.distil.PitHeadTile.lineWith(level, at, essence, GlebeBalance.ESSENCE_PER_STEP, true) > 0)
            {
                wanting.add(position);
                if (fed && net.voxelindustry.voidheart.common.energy.distil.PitHeadTile.lineWith(level, at, essence, GlebeBalance.ESSENCE_PER_STEP) > 0)
                    poured.add(position);
            }
        }
        return new Poured(poured, wanting);
    }

    private static @Nullable Genome genomeAt(ServerLevel level, BlockPos pos)
    {
        var glebe = GlebeState.get(level).glebe();
        var cell = glebe.cell(pos.asLong());
        var planting = cell == null ? null : glebe.planting(cell.planting());
        return planting == null ? null : planting.genome();
    }
}
