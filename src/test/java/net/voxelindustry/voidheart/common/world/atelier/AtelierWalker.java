package net.voxelindustry.voidheart.common.world.atelier;

import net.voxelindustry.voidheart.common.world.daedalus.Compass;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

/** Finds everywhere a player on foot gets to in the atelier from a starting point, climbing one block at a time and dropping up to three. */
final class AtelierWalker
{
    private static final int MAX_DROP = 3;

    interface Place
    {
        boolean test(int x, int y, int z);
    }

    private final AtelierPlan plan;
    private final boolean doorOpen;
    private final Place gateOpen;
    /** Whether a rise is only taken up a stair, as a player walks without jumping. */
    private final boolean stairsOnly;
    private final Set<Long> reached = new HashSet<>();

    AtelierWalker(AtelierPlan plan, int startX, int startY, int startZ, boolean doorOpen, boolean gatesOpen)
    {
        this(plan, startX, startY, startZ, doorOpen, gatesOpen, false);
    }

    AtelierWalker(AtelierPlan plan, int startX, int startY, int startZ, boolean doorOpen, boolean gatesOpen, boolean stairsOnly)
    {
        this(plan, startX, startY, startZ, doorOpen, (x, y, z) -> gatesOpen, stairsOnly);
    }

    AtelierWalker(AtelierPlan plan, int startX, int startY, int startZ, boolean doorOpen, Place gateOpen, boolean stairsOnly)
    {
        this.plan = plan;
        this.doorOpen = doorOpen;
        this.gateOpen = gateOpen;
        this.stairsOnly = stairsOnly;
        if (!canStand(startX, startY, startZ))
            throw new IllegalArgumentException("Nowhere to stand at " + startX + " " + startY + " " + startZ);

        var open = new ArrayDeque<int[]>();
        open.add(new int[] { startX, startY, startZ });
        reached.add(key(startX, startY, startZ));
        while (!open.isEmpty())
        {
            int[] at = open.poll();
            for (int direction = 0; direction < Compass.COUNT; direction++)
            {
                int x = at[0] + Compass.dx(direction);
                int z = at[2] + Compass.dz(direction);
                for (int y = at[1] + 1; y >= at[1] - MAX_DROP; y--)
                {
                    // Climbing needs room over the head before the step, and walking rather than jumping needs a stair to climb
                    if (y == at[1] + 1 && (!isOpen(at[0], at[1] + 2, at[2]) || stairsOnly && !plan.material(x, y - 1, z).isStairs()))
                        continue;
                    if (!canStand(x, y, z))
                    {
                        if (y <= at[1] && !isOpen(x, y + 1, z))
                            break;
                        continue;
                    }
                    if (reached.add(key(x, y, z)))
                        open.add(new int[] { x, y, z });
                    break;
                }
            }
        }
    }

    boolean reaches(int x, int y, int z)
    {
        return reached.contains(key(x, y, z));
    }

    boolean reachesAny(Place place)
    {
        for (long key : reached)
        {
            if (place.test((int) (key >> 40), (int) (key & 0xFFFFF), (int) (key >> 20 & 0xFFFFF)))
                return true;
        }
        return false;
    }

    boolean reachesOnly(Place place)
    {
        return !reachesAny((x, y, z) -> !place.test(x, y, z));
    }

    /** Props block the way and give no footing, so a route never leans on climbing the furniture. */
    boolean canStand(int x, int y, int z)
    {
        return isOpen(x, y, z) && isOpen(x, y + 1, z) && !isOpen(x, y - 1, z) && plan.prop(x, y - 1, z) == AtelierPlan.NO_PROP;
    }

    private boolean isOpen(int x, int y, int z)
    {
        var material = plan.material(x, y, z);
        if (material == AtelierMaterial.AIR)
            return plan.prop(x, y, z) == AtelierPlan.NO_PROP;
        return doorOpen && material == AtelierMaterial.DOOR || material == AtelierMaterial.TUBE_GATE && gateOpen.test(x, y, z);
    }

    private static long key(int x, int y, int z)
    {
        return ((long) x << 40) | ((long) z << 20) | y;
    }
}
