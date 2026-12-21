package net.voxelindustry.voidheart.common.world.palatine;

import net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.Volume;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.common.world.palatine.PalatineMaterial.*;
import static net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.STOREY;
import static net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.X;
import static net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.Z;

/**
 * A hall hung with lamps: hundreds of them on chains of every length from its vault, or from the underside of a space crossing over them, through its
 * whole height, nearly all dark, one in thirty lit, so from its tiers it reads as a field of stars. Bridges cross it from tier to tier at up to three
 * heights, and no chain passes through one. Its tiers stay as a bare hall's, climbed up its walls.
 */
final class Lampadarium
{
    /** How far in from the hall's walls the lamps keep, past the tiers' rims. */
    private static final int INSET = VolumePlan.RIM + 3;
    /** The lamps stand on a world grid this wide, each moved a little within its square. */
    static final int GRID = 10;
    private static final int JITTER = 3;
    /** How high over the floor the lowest lamp hangs, and how short the shortest chain is. */
    private static final int LOWEST = 6;
    private static final int LEAST_CHAIN = 4;
    /** One lamp in this many is lit. */
    static final int LIT = 30;
    /** The most bridges across it, and where along the hall each is first tried, as a share of its length. */
    private static final double[] BRIDGE_AT = { 0.5, 0.25, 0.75 };
    private static final int BRIDGE_SLIDE = 6;
    private static final int MOST_SLIDES = 6;
    private static final long SALT = 0x6C616D7061646172L;

    private final HallInterior.Site site;
    private final Volume hall;
    private final HallInterior interior;
    /** The hall's long axis, which the bridges cross. */
    private final int axis;

    private Lampadarium(HallInterior.Site site)
    {
        this.site = site;
        this.hall = site.hall;
        this.interior = new HallInterior(HallInterior.Kind.LAMPADARIUM, hall);
        this.axis = hall.x1() - hall.x0() >= hall.z1() - hall.z0() ? X : Z;
    }

    static @Nullable HallInterior plan(HallInterior.Site site)
    {
        var lampadarium = new Lampadarium(site);
        lampadarium.bridges();
        return lampadarium.lamps() > 0 ? lampadarium.interior : null;
    }

    /** Bridges across the hall's width from tier to tier, at its lowest, middle and highest tier, each at its own place along the hall. */
    private void bridges()
    {
        var storeys = site.standing.subList(1, site.standing.size());
        if (storeys.isEmpty())
            return;
        var chosen = new ArrayList<Integer>();
        for (int index : new int[] { storeys.size() / 2, 0, storeys.size() - 1 })
        {
            if (!chosen.contains(storeys.get(index)))
                chosen.add(storeys.get(index));
        }
        int length = hall.along1(axis) - hall.along0(axis) + 1;
        for (int i = 0; i < chosen.size(); i++)
        {
            var tier = site.tiers.get(chosen.get(i));
            if (tier == null)
                continue;
            int first = hall.along0(axis) + (int) Math.round(length * BRIDGE_AT[i]) - HallWays.WIDTH / 2;
            for (int slide = 0; slide <= MOST_SLIDES; slide++)
            {
                var walk = bridge(tier, chosen.get(i) * STOREY, first + (slide % 2 == 0 ? 1 : -1) * (slide + 1) / 2 * BRIDGE_SLIDE);
                if (walk != null)
                {
                    interior.lay(walk, "bridge");
                    break;
                }
            }
        }
    }

    /** A bridge across the hall at a place along it, from the edge of the tier on one side to the edge of the tier on the other, or null. */
    private HallWays.@Nullable Walk bridge(Volume tier, int y, int strip)
    {
        int across = axis == X ? Z : X;
        int c0 = hall.across0(axis);
        int c1 = hall.across1(axis);
        int edge0 = Integer.MIN_VALUE;
        int edge1 = Integer.MIN_VALUE;
        for (int c = c0; c <= c1 && edge0 == Integer.MIN_VALUE; c++)
        {
            if (!whole(tier, strip, c))
                edge0 = c;
        }
        for (int c = c1; c >= c0 && edge1 == Integer.MIN_VALUE; c--)
        {
            if (!whole(tier, strip, c))
                edge1 = c;
        }
        if (edge0 <= c0 || edge1 >= c1 || edge1 < edge0)
            return null;
        var walk = new HallWays.Walk(across, strip, edge0, 1, y, 0, edge1 - edge0 + 1, -1, -1, 0);
        for (int[] step : walk.room())
        {
            if (site.blocked(step[0], step[1], step[2], step[3], step[4], step[5]) || interior.takes(step[0], step[1], step[2], step[3], step[4], step[5]))
                return null;
        }
        return walk;
    }

    /** Whether the tier's deck lies across the whole width of a bridge's strip at a place across the hall. */
    private boolean whole(Volume tier, int strip, int c)
    {
        for (int u = strip; u < strip + HallWays.WIDTH; u++)
        {
            if (!site.floorAt(tier, axis == X ? u : c, axis == X ? c : u))
                return false;
        }
        return true;
    }

    /** Hangs a lamp in each square of the grid within the hall that has room, and says how many. */
    private int lamps()
    {
        int count = 0;
        int x0 = hall.x0() + INSET;
        int x1 = hall.x1() - INSET;
        int z0 = hall.z0() + INSET;
        int z1 = hall.z1() - INSET;
        for (int gx = Math.floorDiv(x0, GRID); gx <= Math.floorDiv(x1, GRID); gx++)
        {
            for (int gz = Math.floorDiv(z0, GRID); gz <= Math.floorDiv(z1, GRID); gz++)
            {
                var random = new PalatineRandom(site.seed, SALT, gx, gz);
                int x = gx * GRID + GRID / 2 + random.between(-JITTER, JITTER);
                int z = gz * GRID + GRID / 2 + random.between(-JITTER, JITTER);
                if (x - 1 < x0 || x + 1 > x1 || z - 1 < z0 || z + 1 > z1)
                    continue;
                int low = site.floorY + LOWEST;
                int high = hall.y1() - LEAST_CHAIN - 4;
                if (high <= low)
                    continue;
                // Chains of every length: the lamp's height drawn evenly through the hall
                int y = random.between(low, high);
                if (lamp(x, y, z, random.between(0, LIT - 1) == 0))
                    count++;
            }
        }
        return count;
    }

    /**
     * A lamp whose body's foot lies at a height: a cube of black glass, or of light if lit, under a cap of living metal, a finial under it, hung on a
     * chain from the vault or from the underside of the lowest space over it; none where its chain or body would meet another space, a cut or a
     * bridge.
     */
    private boolean lamp(int x, int y, int z, boolean lit)
    {
        int ceiling = site.ceilingOver(x - 1, z - 1, x + 1, z + 1, y - 2);
        int top = ceiling == Integer.MAX_VALUE ? hall.y1() : Math.min(hall.y1(), ceiling - 1);
        if (top < y + 3 + LEAST_CHAIN)
            return false;
        if (site.blocked(x - 1, y - 2, z - 1, x + 1, top, z + 1) || interior.takes(x - 1, y - 2, z - 1, x + 1, top, z + 1))
            return false;
        var boxes = List.of(PlanBox.of(x, y + 4, z, x, top, z, METAL), PlanBox.of(x - 1, y + 3, z - 1, x + 1, y + 3, z + 1, METAL),
                PlanBox.of(x - 1, y, z - 1, x + 1, y + 2, z + 1, lit ? LIGHT : GLASS), PlanBox.of(x, y - 1, z, x, y - 1, z, METAL));
        for (var box : boxes)
        {
            interior.solid.add(box);
            interior.room(box);
        }
        return true;
    }
}
