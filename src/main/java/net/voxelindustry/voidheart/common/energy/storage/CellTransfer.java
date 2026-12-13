package net.voxelindustry.voidheart.common.energy.storage;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.crystal.CrystalBundles;
import net.voxelindustry.voidheart.common.content.crystal.CrystalHabit;
import net.voxelindustry.voidheart.common.energy.VoidEnergy;
import net.voxelindustry.voidheart.common.energy.creative.CreativeSources;
import net.voxelindustry.voidheart.common.energy.storage.CellSocketTile.Activity;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * What a rubrum cell held in a socket wall does each tick: it fills from the field while powered and empties into it
 * otherwise, changed by its habit as in a cell socket, and its motes run to the nearest pylon.
 */
public final class CellTransfer
{
    private static final int        TARGET_REACH = 16;
    private static final Identifier PYLON_ID     = Identifier.fromNamespaceAndPath(MODID, "azurium_pylon");
    private static final Identifier WELL_ID      = Identifier.fromNamespaceAndPath(MODID, "creative_void_well");

    private CellTransfer()
    {
    }

    /**
     * Moves up to rate between the cell and the field at pos, changing the cell's charge in place. The cell's habit
     * changes the way, as {@link CellHabits} says: a Still cell only charges, and a Searing one lets go in a burst.
     * Any other discharging cell is left for the grid to draw on as stored energy, behind its sources, and shows as idle
     * here; only a creative well's field, which takes any offer, has it pushed.
     *
     * @return what the cell did this tick
     */
    public static Activity step(ServerLevel level, BlockPos pos, ItemStack cell, boolean powered, long rate)
    {
        if (cell.isEmpty())
            return Activity.IDLE;

        var habit = CrystalBundles.habitOf(cell);
        var charge = RubrumCellItem.charge(cell);
        switch (CellHabits.way(habit, powered, charge))
        {
            case CHARGE ->
            {
                var drawn = VoidEnergy.draw(level, pos, Math.min(rate, RubrumBalance.CELL_CAPACITY - charge));
                if (drawn <= 0)
                    return Activity.IDLE;
                RubrumCellItem.setCharge(cell, charge + drawn);
                return Activity.CHARGING;
            }
            case DISCHARGE ->
            {
                var searing = habit == CrystalHabit.SEARING;
                if (!searing && !CreativeSources.wells(level).covers(pos))
                    return Activity.IDLE;
                var offered = VoidEnergy.offer(level, pos, Math.min(searing ? CellHabits.dischargeRate(habit) : rate, charge));
                if (offered <= 0)
                    return Activity.IDLE;
                RubrumCellItem.setCharge(cell, charge - offered);
                return searing ? Activity.BURSTING : Activity.DISCHARGING;
            }
            default ->
            {
                return Activity.IDLE;
            }
        }
    }

    /**
     * Sends one mote between a cell and its target: out of the cell while it discharges or bursts, into it while it charges.
     *
     * @param target where motes run to, or null to rise straight up
     */
    public static void mote(Level level, Vec3 cell, @Nullable Vec3 target, Activity activity)
    {
        var end = target != null ? target : cell.add(0, 3, 0);
        var out = activity == Activity.DISCHARGING || activity == Activity.BURSTING;
        var from = out ? cell : end;
        var to = out ? end : cell;
        level.addParticle(RubrumContent.RUBRUM_MOTE, from.x, from.y, from.z, to.x, to.y, to.z);
    }

    /**
     * The bundle on the nearest pylon, else the nearest creative well, which the motes run toward.
     */
    public static @Nullable Vec3 moteTarget(Level level, BlockPos origin)
    {
        var pylon = BuiltInRegistries.BLOCK.getOptional(PYLON_ID).orElse(Blocks.AIR);
        var well = BuiltInRegistries.BLOCK.getOptional(WELL_ID).orElse(Blocks.AIR);
        BlockPos bestPylon = null;
        BlockPos bestWell = null;
        double pylonDistance = Double.MAX_VALUE, wellDistance = Double.MAX_VALUE;
        for (var pos : BlockPos.betweenClosed(origin.offset(-TARGET_REACH, -TARGET_REACH / 2, -TARGET_REACH),
                origin.offset(TARGET_REACH, TARGET_REACH / 2, TARGET_REACH)))
        {
            var state = level.getBlockState(pos);
            if (state.isAir())
                continue;
            var distance = pos.distSqr(origin);
            if (pylon != Blocks.AIR && state.is(pylon) && distance < pylonDistance)
            {
                pylonDistance = distance;
                bestPylon = pos.immutable();
            }
            else if (well != Blocks.AIR && state.is(well) && distance < wellDistance)
            {
                wellDistance = distance;
                bestWell = pos.immutable();
            }
        }
        if (bestPylon != null)
            return Vec3.atCenterOf(bestPylon.above());
        return bestWell != null ? Vec3.atCenterOf(bestWell) : null;
    }
}
