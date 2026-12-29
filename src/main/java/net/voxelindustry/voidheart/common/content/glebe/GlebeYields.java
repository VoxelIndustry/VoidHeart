package net.voxelindustry.voidheart.common.content.glebe;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import it.unimi.dsi.fastutil.longs.LongSets;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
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
        return switch (feed.kind())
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
        var state = GlebeState.get(level);
        if (genome == null || genome.expressed(Locus.YIELD) != Allele.SAP || !state.harvest(level, state.tappedAt(pos)))
            return false;
        var held = player.getItemInHand(hand);
        player.setItemInHand(hand, ItemUtils.createFilledResult(held, player, GlebeSapItem.of(genome)));
        level.playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 1F, 0.8F);
        return true;
    }

    /** Takes what a ripe cell of an addon's yield gives for what is held, setting it back to grown; false when it gives nothing for that. */
    static boolean gather(ServerLevel level, BlockPos pos, Player player, InteractionHand hand)
    {
        var state = GlebeState.get(level);
        var cell = state.glebe().cell(pos.asLong());
        var genome = genomeAt(level, pos);
        var brought = genome == null || cell.stage() != Glebe.Stage.RIPE ? null : genome.expressed(Locus.YIELD).brought();
        if (brought == null)
            return false;
        var given = brought.gives().harvest(level, pos, player, player.getItemInHand(hand));
        if (given.isEmpty() || !state.harvest(level, pos))
            return false;
        for (var stack : given)
            Block.popResource(level, pos, stack);
        return true;
    }

    /** Lets each ripe, fed cell of a planting with an addon's yield do what that yield does each step. */
    static void tend(ServerLevel level, GlebeState state, Glebe.@Nullable Planting planting, GlebeGround ground)
    {
        var brought = planting == null ? null : planting.genome().expressed(Locus.YIELD).brought();
        if (brought == null)
            return;
        for (long position : planting.cells())
        {
            var cell = state.glebe().cell(position);
            var pos = BlockPos.of(position);
            if (cell == null || cell.stage() != Glebe.Stage.RIPE || !level.isLoaded(pos) || !state.glebe().fed(position, planting, ground))
                continue;
            for (int turn = state.glebe().turns(planting, ground); turn > 0; turn--)
                brought.gives().ripe(level, pos);
        }
    }

    /** Pours a held bottle of black blood over a Blood-fed cell, leaving the bottle. */
    static boolean pourBlood(ServerLevel level, BlockPos pos, Player player, InteractionHand hand)
    {
        if (!GlebeState.growsIn(level) || !GlebeState.get(level).pour(level, pos))
            return false;
        player.setItemInHand(hand, ItemUtils.createFilledResult(player.getItemInHand(hand), player, new ItemStack(Items.GLASS_BOTTLE)));
        level.playSound(null, pos, SoundEvents.BOTTLE_EMPTY, SoundSource.BLOCKS, 0.8F, 0.7F);
        level.sendParticles(new DustParticleOptions(0x2A0A10, 1.2F), pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 24, 0.8, 0.2, 0.8, 0);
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
     * to pour. A clump that raises one bloom pours through it, whatever stands beside any of its cells.
     */
    static Poured pour(ServerLevel level, GlebeState state, Glebe.@Nullable Planting planting, GlebeGround ground)
    {
        if (planting == null || planting.genome().expressed(Locus.YIELD) != Allele.ESSENCE)
            return Poured.NONE;
        if (Harmony.GREAT_BLOOM.in(planting.genome()) != null)
            return bloom(level, state, planting, ground);
        var feed = planting.genome().expressed(Locus.FEED);
        var essence = essenceOf(feed);
        var poured = new LongOpenHashSet();
        var wanting = new LongOpenHashSet();
        var glebe = state.glebe();
        int share = GlebeBalance.ESSENCE_PER_STEP * glebe.turns(planting, ground);
        var probe = new BlockPos.MutableBlockPos();
        for (long position : planting.cells())
        {
            var cell = glebe.cell(position);
            if (cell == null || cell.stage() != Glebe.Stage.RIPE)
                continue;
            boolean fed = feed != Allele.VOID || glebe.fed(position, planting, ground);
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
                    receiver.receive(essence, Math.min(share, receiver.spaceFor(essence)));
                    poured.add(position);
                }
            }
            // Lining a Distilling Pit's shaft, it feeds the band that distils from its essence
            var at = BlockPos.of(position);
            if (net.voxelindustry.voidheart.common.energy.distil.PitHeadTile.lineWith(level, at, essence, share, true) > 0)
            {
                wanting.add(position);
                if (fed && net.voxelindustry.voidheart.common.energy.distil.PitHeadTile.lineWith(level, at, essence, share) > 0)
                    poured.add(position);
            }
        }
        return new Poured(poured, wanting);
    }

    /** Somewhere a bloom pours: a receiver, or the band of a pit its clump lines. */
    private interface Mouth
    {
        /** Pours one essence into it, or only asks whether it would take it; false when it is full. */
        boolean pour(boolean ask);
    }

    /**
     * Pours a bloom's essence: as much as every cell of its clump past sprouting would pour, whichever of them has a receiver or a pit's band beside it,
     * shared out among those with room.
     */
    private static Poured bloom(ServerLevel level, GlebeState state, Glebe.Planting planting, GlebeGround ground)
    {
        long[] clump = state.glebe().bloomOf(planting.id());
        if (clump.length == 0)
            return Poured.NONE;
        for (long head : state.glebe().heads(planting.id()))
        {
            if (level.isLoaded(BlockPos.of(head)))
                GlebeState.showGreat(level, BlockPos.of(head), state.glebe().great(head));
        }
        var feed = planting.genome().expressed(Locus.FEED);
        var essence = essenceOf(feed);
        var mouths = mouths(level, clump, essence);
        if (mouths.stream().noneMatch(mouth -> mouth.pour(true)))
            return Poured.NONE;
        var wanting = new LongOpenHashSet(clump);
        int left = feed != Allele.VOID ? clump.length
                : (int) java.util.Arrays.stream(clump).filter(position -> state.glebe().fed(position, planting, ground)).count();
        left = Math.min(left, GlebeBalance.SESSILE_CELLS) * GlebeBalance.ESSENCE_PER_STEP * state.glebe().turns(planting, ground);
        boolean poured = false;
        while (left > 0)
        {
            int before = left;
            for (var mouth : mouths)
            {
                if (left > 0 && mouth.pour(false))
                    left--;
            }
            if (left == before)
                break;
            poured = true;
        }
        return new Poured(poured ? wanting : LongSets.EMPTY_SET, wanting);
    }

    private static List<Mouth> mouths(ServerLevel level, long[] clump, EssenceType essence)
    {
        var mouths = new java.util.ArrayList<Mouth>();
        var seen = new LongOpenHashSet(clump);
        for (long position : clump)
        {
            var at = BlockPos.of(position);
            if (!level.isLoaded(at))
                continue;
            for (var side : Direction.values())
            {
                var beside = at.relative(side);
                var receiver = seen.add(beside.asLong()) && level.isLoaded(beside) ? EssenceReceivers.at(level, beside) : null;
                if (receiver != null)
                    mouths.add(ask ->
                    {
                        if (receiver.spaceFor(essence) <= 0)
                            return false;
                        if (!ask)
                            receiver.receive(essence, 1);
                        return true;
                    });
            }
            mouths.add(ask -> net.voxelindustry.voidheart.common.energy.distil.PitHeadTile.lineWith(level, at, essence, 1, ask) > 0);
        }
        return mouths;
    }

    private static @Nullable Genome genomeAt(ServerLevel level, BlockPos pos)
    {
        var glebe = GlebeState.get(level).glebe();
        var cell = glebe.cell(pos.asLong());
        var planting = cell == null ? null : glebe.planting(cell.planting());
        return planting == null ? null : planting.genome();
    }
}
