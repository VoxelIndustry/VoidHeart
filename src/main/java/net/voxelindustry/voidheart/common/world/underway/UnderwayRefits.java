package net.voxelindustry.voidheart.common.world.underway;

import net.voxelindustry.voidheart.common.world.dungeon.EliteAffix;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

/**
 * Picks which of a fort's machines were refitted, the Underway's elites. Only the machines that fight are: eyes, tripwires and searchlights only
 * watch, a sapper's whole worth is one burst and a fitter fights nobody.
 */
public final class UnderwayRefits
{
    private UnderwayRefits()
    {
    }

    public static boolean canBeRefitted(UnderwayUnitKind kind)
    {
        return switch (kind)
        {
            case AUTOMATON, MANTLET, RAM_CART, TURRET_CUPOLA, EMBRASURE_GUN, TURRET_WELL -> true;
            default -> false;
        };
    }

    /** A mortar lays its salvo on its own clock, which no governor hurries. */
    public static List<EliteAffix> refits(UnderwayUnitKind kind)
    {
        return EliteAffix.REFITS.stream().filter(refit -> kind != UnderwayUnitKind.TURRET_WELL || refit != EliteAffix.OVERDRIVEN).toList();
    }

    /**
     * Refits the share of the machines that may be, in place, the fraction left over rounding up by chance.
     */
    static void assign(List<UnderwayUnit> units, double share, SplittableRandom random)
    {
        var candidates = new ArrayList<Integer>();
        for (int index = 0; index < units.size(); index++)
        {
            if (canBeRefitted(units.get(index).kind()))
                candidates.add(index);
        }
        double wanted = share * candidates.size();
        int count = Math.min(candidates.size(), (int) wanted + (random.nextDouble() < wanted - (int) wanted ? 1 : 0));
        for (int picked = 0; picked < count; picked++)
        {
            int index = candidates.remove(random.nextInt(candidates.size()));
            var unit = units.get(index);
            var refits = refits(unit.kind());
            units.set(index, unit.refitted(refits.get(random.nextInt(refits.size()))));
        }
    }
}
