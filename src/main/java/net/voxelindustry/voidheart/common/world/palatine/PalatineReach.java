package net.voxelindustry.voidheart.common.world.palatine;

import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.Kind;
import net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.Rect;
import net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.Volume;
import net.voxelindustry.voidheart.common.world.palatine.VolumePlan.Fate;
import net.voxelindustry.voidheart.common.world.palatine.VolumePlan.Stair;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutionException;

/**
 * What the halls decide over a wide reach, worked out once a region of {@link #REGION} blocks a side and kept: which floors no way joins to the rest and
 * are left out, a hall losing only its floor where its tiers stay; which flights join the floors that are left; where the sealed doors stand. A region
 * decides for the volumes whose middle lies in it, the flights whose overlap's middle does and the doors of its galleries, looking {@link #REACH} round
 * it, so every cell asks the same region about the same thing.
 */
final class PalatineReach
{
    static final int REGION = 1024;
    /** How far past its region a region looks. */
    static final int REACH = 1024;
    /** Floors joined to anything this near the edge of what a region looks at are left be, since what joins them may lie past it. */
    static final int EDGE = 400;
    private static final int CACHE_SIZE = 256;

    /** One region's decisions, about the volumes, flights and doors it owns. */
    record Decisions(Set<Volume> leftOut, Set<Volume> opened, List<Stair> stairs, List<SealedDoor> doors)
    {
    }

    private record Key(long key, int rx, int rz)
    {
    }

    private static final Cache<Key, Decisions> DECISIONS = CacheBuilder.newBuilder().maximumSize(CACHE_SIZE).build();

    private PalatineReach()
    {
    }

    static void clear()
    {
        DECISIONS.invalidateAll();
    }

    static int regionOf(int coordinate)
    {
        return Math.floorDiv(coordinate, REGION);
    }

    /** What becomes of a scattered volume, as the region its middle lies in decided. */
    static Fate fate(long key, Volume v)
    {
        var decisions = of(key, regionOf(v.centreX()), regionOf(v.centreZ()));
        if (decisions.leftOut().contains(v))
            return Fate.LEFT_OUT;
        return decisions.opened().contains(v) ? Fate.OPENED : Fate.KEPT;
    }

    static Decisions of(long key, int rx, int rz)
    {
        try
        {
            return DECISIONS.get(new Key(key, rx, rz), () -> decide(key, rx, rz));
        }
        catch (ExecutionException e)
        {
            throw new IllegalStateException("Could not decide the palatine region at " + rx + ", " + rz, e.getCause());
        }
    }

    static Decisions decide(long key, int rx, int rz)
    {
        int ownMinX = rx * REGION;
        int ownMinZ = rz * REGION;
        int ownMaxX = ownMinX + REGION - 1;
        int ownMaxZ = ownMinZ + REGION - 1;
        int minX = ownMinX - REACH;
        int minZ = ownMinZ - REACH;
        int maxX = ownMaxX + REACH;
        int maxZ = ownMaxZ + REACH;
        var field = PalatineVolumes.scatter(key, minX, minZ, maxX, maxZ);
        var whole = new VolumePlan(key, false, minX, minZ, maxX, maxZ, VolumePlan.settle(field, v -> Fate.KEPT), field.lightwells(), field.rifts());
        whole.decide(whole);
        var fates = prune(whole, minX, minZ, maxX, maxZ);
        var settled = VolumePlan.settle(field, v -> fates.getOrDefault(v, Fate.KEPT));
        var plan = new VolumePlan(key, false, minX, minZ, maxX, maxZ, settled, field.lightwells(), field.rifts());
        plan.decide(whole);

        var leftOut = new HashSet<Volume>();
        var opened = new HashSet<Volume>();
        fates.forEach((v, fate) ->
        {
            if (!owns(rx, rz, v.centreX(), v.centreZ()))
                return;
            (fate == Fate.LEFT_OUT ? leftOut : opened).add(v);
        });
        var stairs = new ArrayList<Stair>();
        for (var stair : plan.stairs)
        {
            var overlap = Rect.overlap(stair.low(), stair.high());
            if (overlap != null && owns(rx, rz, Math.floorDiv(overlap.x0() + overlap.x1(), 2), Math.floorDiv(overlap.z0() + overlap.z1(), 2)))
                stairs.add(stair);
        }
        var doors = new ArrayList<SealedDoor>();
        var ornament = new VolumeOrnament(plan);
        for (var v : plan.volumes)
        {
            if (v.kind() != Kind.GALLERY || !owns(rx, rz, v.centreX(), v.centreZ()))
                continue;
            var door = ornament.door(v);
            if (door != null)
                doors.add(door);
        }
        return new Decisions(Set.copyOf(leftOut), Set.copyOf(opened), List.copyOf(stairs), List.copyOf(doors));
    }

    private static boolean owns(int rx, int rz, int x, int z)
    {
        return regionOf(x) == rx && regionOf(z) == rz;
    }

    /**
     * Leaves out the floors the plan can't join to the largest body of them, where all of a body lies well inside what was planned: a gallery, bay or
     * tier goes, and a hall, court or loft whose tiers stay loses its floor and opens down to the abyss as a well does.
     */
    private static Map<Volume, Fate> prune(VolumePlan plan, int minX, int minZ, int maxX, int maxZ)
    {
        var volumes = plan.volumes;
        int[] component = plan.components();
        var sizes = new HashMap<Integer, Integer>();
        var nearEdge = new HashSet<Integer>();
        for (int i = 0; i < volumes.size(); i++)
        {
            var v = volumes.get(i);
            if (!v.floored())
                continue;
            sizes.merge(component[i], 1, Integer::sum);
            if (v.x0() < minX + EDGE || v.z0() < minZ + EDGE || v.x1() > maxX - EDGE || v.z1() > maxZ - EDGE)
                nearEdge.add(component[i]);
        }
        var fates = new HashMap<Volume, Fate>();
        if (sizes.isEmpty())
            return fates;
        int main = -1;
        int largest = -1;
        for (int i = 0; i < volumes.size(); i++)
        {
            // The largest body, the first of its size in order
            int size = sizes.getOrDefault(component[i], 0);
            if (volumes.get(i).floored() && size > largest)
            {
                largest = size;
                main = component[i];
            }
        }
        Set<Volume> gone = Collections.newSetFromMap(new IdentityHashMap<>());
        for (int i = 0; i < volumes.size(); i++)
        {
            var v = volumes.get(i);
            if (v.floored() && component[i] != main && !nearEdge.contains(component[i]))
                gone.add(v);
        }
        var tiersStaying = new HashSet<Long>();
        for (var v : volumes)
        {
            if (v.kind() == Kind.TIER && !gone.contains(v))
                tiersStaying.add(rectKey(v));
        }
        for (var v : gone)
        {
            boolean host = v.kind() == Kind.HALL || v.kind() == Kind.COURT || v.kind() == Kind.LOFT;
            fates.put(v, host && tiersStaying.contains(rectKey(v)) ? Fate.OPENED : Fate.LEFT_OUT);
        }
        return fates;
    }

    private static long rectKey(Volume v)
    {
        return PalatineRandom.hash(v.x0(), v.z0(), v.x1(), v.z1());
    }
}
