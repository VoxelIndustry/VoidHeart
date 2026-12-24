package net.voxelindustry.voidheart.common.content.glebe;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.voxelindustry.voidheart.common.content.covenant.Covenants;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * What an Officiant standing under a Trellis gathers for the works: fruit of every taste and sap of every temper, from the ripe cells within the Trellis's reach that
 * someone allied with its setter planted. A gathering is a recipe as the planner sees it, fruit from nothing and sap from a glass bottle; it waits while no
 * cell it wants stands ripe. Scions are never gathered, since cutting one is its planter's own choice.
 */
public final class GlebeGathering
{
    /** What a gathering makes, kept as the recipe's source. */
    public record Gathered(String id, ItemStack result, boolean bottled)
    {
    }

    private GlebeGathering()
    {
    }

    /** The gatherings an owner's Officiants may run: fruit once they have studied First Furrow, sap once they have studied Lammas. All with no owner. */
    public static List<Gathered> gatherings(MinecraftServer server, @Nullable UUID owner)
    {
        var gatherings = new ArrayList<Gathered>();
        if (owner == null || Knowledge.hasCompleted(server, owner, GlebeContent.FIRST_FURROW))
        {
            gatherings.add(new Gathered("voidheart:glebe/fruit", new ItemStack(GlebeContent.GLEBE_FRUIT), false));
            for (var taste : FruitTaste.values())
                gatherings.add(new Gathered("voidheart:glebe/fruit_" + taste.getSerializedName(), GlebeFruitItem.tasting(taste), false));
        }
        if (owner == null || Knowledge.hasCompleted(server, owner, GlebeStudies.LAMMAS))
        {
            gatherings.add(new Gathered("voidheart:glebe/sap", GlebeSapItem.keeping(null), true));
            for (var temper : SapTemper.values())
                gatherings.add(new Gathered("voidheart:glebe/sap_" + temper.getSerializedName(), GlebeSapItem.keeping(temper), true));
        }
        return gatherings;
    }

    /** The kinds of sap the strains planted by an owner's side weep, wherever they grow, so the works look to those before any nobody grows. */
    public static List<ItemStack> sapsGrown(MinecraftServer server, @Nullable UUID owner)
    {
        var saps = new ArrayList<ItemStack>();
        if (owner == null)
            return saps;
        for (var level : server.getAllLevels())
        {
            if (!GlebeState.growsIn(level))
                continue;
            var state = GlebeState.get(level);
            for (var planting : state.glebe().plantings())
            {
                if (planting.genome().expressed(Locus.YIELD) != Allele.SAP)
                    continue;
                var planter = state.ownerOf(planting.lineage());
                if (planter != null && Covenants.allied(server, owner, planter))
                    saps.add(GlebeSapItem.of(planting.genome()));
            }
        }
        return saps;
    }

    /** What a gathering takes from the hoard: a glass bottle for sap, nothing for fruit. */
    public static List<ItemStack> takes(Gathered gathered)
    {
        return gathered.bottled() ? List.of(new ItemStack(Items.GLASS_BOTTLE)) : List.of();
    }

    /**
     * The ripe cell nearest the Officiant within the Trellis's reach whose yield the gathering wants, planted by someone allied with the Trellis's setter, or
     * null while there is none, or the Trellis has no setter or none allied with the Officiant's owner.
     */
    public static @Nullable BlockPos ripeFor(ServerLevel level, BlockPos trellis, BlockPos officiant, @Nullable UUID officiantOwner, Gathered gathered)
    {
        if (!GlebeState.growsIn(level))
            return null;
        var state = GlebeState.get(level);
        var setter = state.trellisOwner(trellis);
        if (setter == null || officiantOwner == null || !Covenants.allied(level.getServer(), officiantOwner, setter))
            return null;
        var glebe = state.glebe();
        int reach = GlebeBalance.TRELLIS_REACH;
        BlockPos nearest = null;
        double best = Double.MAX_VALUE;
        for (var planting : glebe.plantings())
        {
            var planter = state.ownerOf(planting.lineage());
            if (planter == null || !Covenants.allied(level.getServer(), setter, planter) || !gives(planting.genome(), gathered))
                continue;
            for (long position : planting.cells())
            {
                var cell = glebe.cell(position);
                if (cell == null || cell.stage() != Glebe.Stage.RIPE)
                    continue;
                var pos = BlockPos.of(position);
                if (!within(pos, trellis, reach) || !level.isLoaded(pos))
                    continue;
                double distance = pos.distSqr(officiant);
                if (distance < best)
                {
                    best = distance;
                    nearest = pos;
                }
            }
            // Where the sap of the whole planting comes up, it is tapped however far off it is ripe
            long tap = gathered.bottled() ? glebe.tapOf(planting.id()) : Glebe.NOWHERE;
            var up = tap == Glebe.NOWHERE ? null : BlockPos.of(tap);
            if (up != null && within(up, trellis, reach) && level.isLoaded(up) && up.distSqr(officiant) < best && glebe.tapped(planting.id()) != Glebe.NOWHERE)
            {
                best = up.distSqr(officiant);
                nearest = up;
            }
        }
        return nearest;
    }

    private static boolean within(BlockPos pos, BlockPos trellis, int reach)
    {
        return Math.abs(pos.getX() - trellis.getX()) <= reach && Math.abs(pos.getY() - trellis.getY()) <= reach && Math.abs(pos.getZ() - trellis.getZ()) <= reach;
    }

    /** Whether ripe cells of this genome give what the gathering wants. */
    static boolean gives(Genome genome, Gathered gathered)
    {
        var yield = genome.expressed(Locus.YIELD);
        if (gathered.bottled())
            return yield == Allele.SAP && ItemStack.isSameItemSameComponents(GlebeSapItem.of(genome), gathered.result());
        return yield == Allele.FRUIT && ItemStack.isSameItemSameComponents(GlebeFruitItem.of(genome), gathered.result());
    }

    /**
     * Gathers from the ripe cell, or from the nearest whose sap comes up at this one, setting it back to grown as picking by hand does, and returns what it
     * gave, or nothing when the cell no longer gives it.
     */
    public static ItemStack take(ServerLevel level, BlockPos pos, Gathered gathered)
    {
        var state = GlebeState.get(level);
        var cell = state.glebe().cell(pos.asLong());
        var planting = cell == null ? null : state.glebe().planting(cell.planting());
        if (planting == null || !gives(planting.genome(), gathered) || !state.harvest(level, gathered.bottled() ? state.tappedAt(pos) : pos))
            return ItemStack.EMPTY;
        level.playSound(null, pos, gathered.bottled() ? SoundEvents.BOTTLE_FILL : SoundEvents.SWEET_BERRY_BUSH_PICK_BERRIES, SoundSource.BLOCKS, 0.8F, 0.9F);
        return gathered.result().copy();
    }
}
