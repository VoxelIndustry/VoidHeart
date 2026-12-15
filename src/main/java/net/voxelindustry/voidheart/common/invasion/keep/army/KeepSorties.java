package net.voxelindustry.voidheart.common.invasion.keep.army;

import net.voxelindustry.voidheart.common.invasion.keep.KeepBalance;
import net.voxelindustry.voidheart.common.invasion.keep.KeepPlan;
import net.voxelindustry.voidheart.common.invasion.keep.KeepStage;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * A keep's sorties: from its armaments on, now and then a muster forms inside its gate and marches on whoever stays within its stage's reach outside its
 * walls, fights round them a while and walks home. Which stage sends what, when one is due, whom it goes for and the way there, round the fortress outside
 * its pits and never through it, and back. Places are horizontal, {x, z}, in the world. Pure.
 */
public final class KeepSorties
{
    /** What marches out: its troops, how many sappers go with them, and whether a siege ram rolls out too. */
    public record Muster(List<KeepGarrison.Troop> troops, int sappers, boolean ram)
    {
    }

    /** A sortie planned: whom it goes for, where it forms, its way there, ending at them, and its way home, ending where it formed. */
    public record Plan(int[] target, int[] muster, List<int[]> out, List<int[]> home)
    {
    }

    private KeepSorties()
    {
    }

    /** How far from its tear a keep's sorties go at a stage. */
    public static int reach(KeepStage stage)
    {
        return KeepBalance.REACH_BY_STAGE[stage.ordinal()];
    }

    /** Whether a keep at a stage sends sorties at all. */
    public static boolean sallies(KeepStage stage)
    {
        return stage.compareTo(KeepStage.ARMAMENT) >= 0;
    }

    /** What a keep at a stage sends out. */
    public static Muster muster(KeepStage stage)
    {
        var G = KeepGarrison.Troop.GUARD;
        var H = KeepGarrison.Troop.HALLEBARDIER;
        var K = KeepGarrison.Troop.KNIGHT;
        return switch (stage)
        {
            case KEEP, CURTAIN -> new Muster(List.of(), 0, false);
            case ARMAMENT -> new Muster(List.of(G, G, H, H), 1, true);
            case CITY -> new Muster(List.of(G, G, H, H, K), 2, true);
            case HANGAR -> new Muster(List.of(G, G, G, H, H, H, K, K), 3, true);
        };
    }

    /**
     * Whether a sortie sets out now.
     *
     * @param lastSortie  when the last set out, or a long time ago
     * @param noticedFrom since when someone has stood in reach without a break, or -1 if nobody does
     */
    public static boolean due(long now, long lastSortie, long noticedFrom)
    {
        return noticedFrom >= 0 && now - noticedFrom >= KeepBalance.SORTIE_NOTICE && now - lastSortie >= KeepBalance.SORTIE_EVERY;
    }

    /** Whether a keep's last sortie is over: none of it is still out, loaded or not, or it has been out so long that its troops are taken back. */
    public static boolean lastIsOver(long now, long lastSortie, int out)
    {
        return out <= 0 || overdue(now, lastSortie);
    }

    /** Whether troops of a sortie that set out then have been out so long they are taken back. */
    public static boolean overdue(long now, long setOut)
    {
        return now - setOut >= KeepBalance.SORTIE_LASTS;
    }

    /** Whether a place is one a sortie goes for: within the stage's reach of the tear, and outside the fortress, which its garrison holds. */
    public static boolean inReach(int keepX, int keepZ, KeepStage stage, int x, int z)
    {
        int du = x - keepX;
        int dz = z - keepZ;
        long reach = reach(stage);
        return Math.max(Math.abs(du), Math.abs(dz)) > KeepPlan.CURTAIN + 4 && (long) du * du + (long) dz * dz <= reach * reach;
    }

    /** Of the places of everyone about, the nearest to the tear a sortie goes for, or null. */
    public static int @Nullable [] choose(int keepX, int keepZ, KeepStage stage, List<int[]> places)
    {
        int[] best = null;
        long nearest = Long.MAX_VALUE;
        for (var place : places)
        {
            if (!inReach(keepX, keepZ, stage, place[0], place[1]))
                continue;
            long du = place[0] - keepX;
            long dz = place[1] - keepZ;
            long distance = du * du + dz * dz;
            if (distance < nearest)
            {
                nearest = distance;
                best = place;
            }
        }
        return best;
    }

    /** A sortie against a place, from a keep whose tear stands at a place. */
    public static Plan plan(KeepPlan keep, int keepX, int keepZ, int[] target)
    {
        var muster = keep.muster();
        var start = new int[] { keepX + muster[0], keepZ + muster[2] };
        var stops = new ArrayList<int[]>();
        stops.add(start);
        for (var corner : corners(keep.turns(), target[0] - keepX, target[1] - keepZ))
            stops.add(new int[] { keepX + corner[0], keepZ + corner[1] });
        stops.add(target);
        var out = walk(stops);
        var back = new ArrayList<int[]>();
        for (int i = stops.size() - 2; i >= 0; i--)
            back.add(stops.get(i));
        back.addFirst(target);
        return new Plan(target, start, out, walk(back));
    }

    /**
     * The corners of the way round the fortress, relative to the tear: out along the causeway to the ring past the pits, then round the ring the short way to
     * the side the target stands on, so that the last leg never crosses the fortress.
     */
    static List<int[]> corners(int turns, int dx, int dz)
    {
        // Into the frame of the gate facing south, +v
        int[] local = KeepPlan.turned(dx, dz, -turns & 3);
        int u = local[0];
        int v = local[1];
        int ring = KeepPlan.OUTSIDE;
        var corners = new ArrayList<int[]>();
        corners.add(new int[] { 0, ring });
        if (v < ring && v >= KeepPlan.CURTAIN + 4)
            // Among the pits before the gate: along the ring until over them, then straight in
            corners.add(new int[] { u, ring });
        else if (v < ring)
        {
            int side = u >= 0 ? 1 : -1;
            corners.add(new int[] { side * ring, ring });
            if (Math.abs(u) < ring)
                corners.add(new int[] { side * ring, v >= -ring ? v : -ring });
        }
        var turned = new ArrayList<int[]>();
        for (var corner : corners)
            turned.add(KeepPlan.turned(corner[0], corner[1], turns));
        return turned;
    }

    /** Points along a way through stops, no further apart than a sortie's step, ending on the last stop and leaving out the first. */
    static List<int[]> walk(List<int[]> stops)
    {
        var points = new ArrayList<int[]>();
        for (int i = 1; i < stops.size(); i++)
        {
            var from = stops.get(i - 1);
            var to = stops.get(i);
            double length = Math.hypot(to[0] - from[0], to[1] - from[1]);
            int steps = Math.max(1, (int) Math.ceil(length / KeepBalance.SORTIE_STEP));
            for (int step = 1; step <= steps; step++)
            {
                double t = step / (double) steps;
                points.add(new int[] { (int) Math.round(from[0] + (to[0] - from[0]) * t), (int) Math.round(from[1] + (to[1] - from[1]) * t) });
            }
        }
        return points;
    }
}
