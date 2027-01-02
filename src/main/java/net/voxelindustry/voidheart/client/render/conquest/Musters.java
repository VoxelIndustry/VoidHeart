package net.voxelindustry.voidheart.client.render.conquest;

import net.voxelindustry.voidheart.common.content.conquest.war.Aid;
import net.voxelindustry.voidheart.common.content.conquest.war.WarSight;
import net.voxelindustry.voidheart.common.content.conquest.world.Territory;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Where everybody in a war stands: those who hold a place in ranks round its middle, and two sides that meet in one in two lines face to face across the
 * way the army came by. No two ever stand on one cell, nor anybody on a house.
 */
final class Musters
{
    private static final int   MOST_RANKS   = 22;
    private static final int   HALF_WIDE    = 6;
    private static final int   LAST_RESORT  = 15;
    private static final int   STEEPEST     = 3;
    private static final float GAP          = 1.5F;
    /** What whoever defends a land under a rite of Suffering keeps to. */
    private static final float SHRINKS_BACK = 5.5F;
    private static final float APPROACH     = 7;

    /** The middle of the room somebody has, in cells, and the way they face. */
    record Spot(float x, float z, float facingX, float facingZ, boolean fighting)
    {
    }

    private final WarLand                       land;
    private final WarSight                      sight;
    private final boolean[]                     used;
    private final Map<Integer, List<@Nullable Spot>> spots = new HashMap<>();

    private Musters(WarLand land, WarSight sight)
    {
        this.land = land;
        this.sight = sight;
        this.used = new boolean[land.span * land.span];
    }

    /** By host, a spot for each of its bodies in the order its ranks list them, or null for whoever there is no room to show. */
    static Map<Integer, List<@Nullable Spot>> of(WarLand land, WarSight sight)
    {
        var musters = new Musters(land, sight);
        var standing = new HashMap<Integer, List<WarSight.Host>>();
        for (var host : sight.hosts())
            if (!host.marching())
                standing.computeIfAbsent(host.at(), at -> new ArrayList<>()).add(host);
        standing.keySet().stream().sorted(Comparator.<Integer, Boolean>comparing(at -> !fought(standing.get(at))).thenComparing(at -> at))
                .forEach(at -> musters.stand(land.plan.territory(at), standing.get(at)));
        return musters.spots;
    }

    /** Cells on each side a body of that width takes, whichever side it is on. */
    static int size(int width)
    {
        return width <= 1 ? 1 : width == 2 ? 2 : width <= 4 ? 3 : 4;
    }

    private static boolean fought(List<WarSight.Host> hosts)
    {
        return hosts.stream().anyMatch(WarSight.Host::army) && hosts.stream().anyMatch(host -> !host.army());
    }

    private void stand(Territory territory, List<WarSight.Host> hosts)
    {
        var ours = hosts.stream().filter(WarSight.Host::army).toList();
        var theirs = hosts.stream().filter(host -> !host.army()).toList();
        float x = territory.x() + 0.5F;
        float z = territory.z() + 0.5F;
        int room = WarLand.roomOf(territory.site());
        if (fought(hosts))
        {
            var toArmy = approach(ours.getFirst(), territory);
            float line = Math.max(0, room - 1);
            rank(ours, x + toArmy[0] * line, z + toArmy[1] * line, toArmy, GAP, true);
            rank(theirs, x + toArmy[0] * line, z + toArmy[1] * line, new float[] { -toArmy[0], -toArmy[1] }, cowed(territory) ? SHRINKS_BACK : GAP, true);
            return;
        }
        var toFoe = toFoe(territory, !ours.isEmpty());
        float out = ours.isEmpty() ? room : 1;
        rank(ours.isEmpty() ? theirs : ours, x + toFoe[0] * out, z + toFoe[1] * out, new float[] { -toFoe[0], -toFoe[1] }, 0, false);
    }

    private boolean cowed(Territory territory)
    {
        return sight.fields().get(territory.index()).rite().filter(rite -> rite.aid() == Aid.SUFFERING && rite.left() > 0).isPresent();
    }

    /** From the middle of a territory, the way its road from where a host came leaves it. */
    private float[] approach(WarSight.Host host, Territory territory)
    {
        int from = host.from();
        var road = from < 0 || from == territory.index() ? null : land.roads.between(territory.index(), from);
        if (road == null)
            return toFoe(territory, false);
        var near = road.at(Math.min(APPROACH, road.length()));
        return away(territory, near[0], near[1]);
    }

    /** Toward the nearest territory of the other side, or toward the landing where none is beside it. */
    private float[] toFoe(Territory territory, boolean army)
    {
        for (int near : territory.neighbours())
            if (sight.fields().get(near).held() != army)
                return away(territory, land.plan.territory(near).x(), land.plan.territory(near).z());
        var landing = land.plan.territory(land.plan.landing());
        return army ? away(territory, 2 * territory.x() - landing.x(), 2 * territory.z() - landing.z()) : away(territory, landing.x(), landing.z());
    }

    private static float[] away(Territory from, float x, float z)
    {
        float aside = x - from.x();
        float along = z - from.z();
        float length = (float) Math.hypot(aside, along);
        return length < 0.5F ? new float[] { 0, 1 } : new float[] { aside / length, along / length };
    }

    /** Ranks back from a line, each filled from its middle outward. */
    private void rank(List<WarSight.Host> hosts, float lineX, float lineZ, float[] back, float gap, boolean fighting)
    {
        float depth = gap;
        for (var host : hosts)
        {
            var placed = new ArrayList<@Nullable Spot>();
            for (var kind : host.bodies())
            {
                int size = size(kind.width());
                int left = kind.count();
                for (int rank = 0; rank < MOST_RANKS && left > 0; rank++)
                {
                    int before = left;
                    int abreast = Math.max(1, 2 * HALF_WIDE / (size + 1));
                    for (int turn = 0; turn < abreast && left > 0; turn++)
                    {
                        float aside = (turn + 1) / 2 * (turn % 2 == 0 ? 1 : -1) * (size + 1);
                        float in = depth + size / 2F;
                        var spot = take(lineX + back[0] * in - back[1] * aside, lineZ + back[1] * in + back[0] * aside, size, back, fighting && rank == 0);
                        if (spot == null)
                            continue;
                        placed.add(spot);
                        left--;
                    }
                    depth += left < before ? size + 1 : 1;
                }
                for (; left > 0; left--)
                    placed.add(anywhere(lineX, lineZ, size, back));
            }
            spots.put(host.id(), placed);
        }
    }

    private @Nullable Spot anywhere(float nearX, float nearZ, int size, float[] back)
    {
        for (int ring = 1; ring <= LAST_RESORT; ring++)
        {
            for (int turn = 0; turn < ring * 6; turn++)
            {
                double angle = turn * Math.PI / (ring * 3);
                var spot = take(nearX + (float) Math.cos(angle) * ring, nearZ + (float) Math.sin(angle) * ring, size, back, false);
                if (spot != null)
                    return spot;
            }
        }
        return null;
    }

    private @Nullable Spot take(float x, float z, int size, float[] back, boolean fighting)
    {
        int lowX = Math.round(x - size / 2F);
        int lowZ = Math.round(z - size / 2F);
        int foot = land.top(lowX, lowZ);
        for (int atX = lowX; atX < lowX + size; atX++)
            for (int atZ = lowZ; atZ < lowZ + size; atZ++)
                if (!land.open(atX, atZ) || used[land.cell(atX, atZ)] || Math.abs(land.top(atX, atZ) - foot) > STEEPEST)
                    return null;
        for (int atX = lowX; atX < lowX + size; atX++)
            for (int atZ = lowZ; atZ < lowZ + size; atZ++)
                used[land.cell(atX, atZ)] = true;
        return new Spot(lowX + size / 2F, lowZ + size / 2F, -back[0], -back[1], fighting);
    }
}
