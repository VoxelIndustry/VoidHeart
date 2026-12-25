package net.voxelindustry.voidheart.common.world.palatine;

import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.Volume;
import net.voxelindustry.voidheart.common.world.palatine.VolumePlan.Fate;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;

import static net.voxelindustry.voidheart.common.world.palatine.PalatineMaterial.*;

/**
 * A confluence, in about one wide well in fourteen, one in eight drawn to it and about half of those with room: a bulb of conduit glass threaded with
 * light round a lit core, held in three rings of living metal, sockets set round its waist, conduits pouring into its crown and running on out of its
 * foot. Spaces cut through the wells, so it hangs in the stretch of its well over the abyss that no other space crosses, its feeders hanging from that
 * stretch's top, the floor of a space over it or the well's roof, and its outflows running down into the abyss or onto the roof of a space under it.
 * Where they hang from the roof and nothing stands over it, an oculus opens the roof over the bulb, so its light shows from above and far off.
 * <p>
 * It is drawn from the key, its well and the spaces round its column as their regions settle them, and laid with the well's own carving, so every
 * bridge, tier, loft and flight laid after cuts through it, as the armillary and a fallen shard are. A well holding a fallen shard holds none, and one
 * holding a confluence holds no armillary.
 */
public record Confluence(Volume well, int cx, int cy, int cz, int radius, int top, int foot, boolean oculus)
{
    static final double ODDS = 0.125;
    /** The least half width of a well that can hold one. */
    static final int LEAST_HALF = 44;
    /** How far in from the well's walls it keeps, past the tiers' rims. */
    static final int CLEAR = VolumePlan.RIM + 2;
    /** The bulb's glass shell, how far in its core keeps, and how far out its rings stand. */
    static final int SHELL = 2;
    static final int RING_GAP = 1;
    static final int RING_WIDTH = 3;
    /** Sockets round its waist, on its level ring. */
    static final int SOCKETS = 12;
    /** The conduits pouring in from above and running on below, each a tube of the lattice's bundles. */
    /** The least bulb, how far its rings stand out past its glass, and how much of its conduits shows over and under it at the least. */
    static final int LEAST_RADIUS = 10;
    private static final int HOLD = RING_GAP + RING_WIDTH + 1;
    private static final int MARGIN = 8;
    static final int FEEDERS = 6;
    static final int OUTFLOWS = 3;
    /** The oculus's radius in the roof. */
    static final int OCULUS = 9;
    private static final long SALT = 0x636F6E666C75656EL;
    private static final Cache<Long, Boolean> CLEAR_OVER = CacheBuilder.newBuilder().maximumSize(256).build();
    private static final Cache<Long, int[]> COLUMNS = CacheBuilder.newBuilder().maximumSize(256).build();

    /** Whether a well holds one, from the key and the well alone. */
    static boolean drawn(long key, Volume well)
    {
        if (well.kind() != PalatineVolumes.Kind.WELL || Math.min(well.x1() - well.x0() + 1, well.z1() - well.z0() + 1) / 2 < LEAST_HALF)
            return false;
        if (PalatineRandom.unit(PalatineRandom.hash(key, SALT, well.hash())) >= ODDS)
            return false;
        return FallenShard.in(key, well) == null && column(key, well) != null;
    }

    private static int radiusIn(Volume well)
    {
        int half = Math.min(well.x1() - well.x0() + 1, well.z1() - well.z0() + 1) / 2;
        return Math.min(20, half - CLEAR - RING_GAP - RING_WIDTH - 1);
    }

    /**
     * Where the bulb hangs and how far its conduits run, {cy, radius, top, foot}, from every space as scattered round its column as their regions settle them: in the stretch of the
     * well over the abyss that no other space crosses and that gives it the widest bulb, its feeders running up to that stretch's top, the floor of
     * a space crossing over it or the well's roof, its outflows down to its foot, the roof of one crossing under it or the world's floor; null if no
     * stretch has room for the least bulb.
     */
    private static int @Nullable [] column(long key, Volume well)
    {
        try
        {
            int[] found = COLUMNS.get(key * 31 + well.hash(), () ->
            {
                int x = (well.x0() + well.x1() + 1) / 2;
                int z = (well.z0() + well.z1() + 1) / 2;
                int span = radiusIn(well) + HOLD;
                var taken = new ArrayList<int[]>();
                for (var v : PalatineVolumes.scatter(key, x - span, z - span, x + span, z + span).volumes())
                {
                    // Tiers keep to their spaces' walls, clear of the bulb
                    if (v.equals(well) || v.kind() == PalatineVolumes.Kind.TIER || !v.meets(x - span, z - span, x + span, z + span, 0))
                        continue;
                    // As its region settled it: a space left out stands no more, one opened to the abyss runs down into it
                    var fate = PalatineReach.fate(key, v);
                    if (fate == Fate.LEFT_OUT)
                        continue;
                    var settled = fate == Fate.OPENED ? v.opened() : v;
                    if (settled.shellBottom() <= well.y1() && settled.roof() >= Palatine.MIN_Y)
                        taken.add(new int[] { settled.shellBottom(), settled.roof() });
                }
                taken.sort((a, b) -> Integer.compare(a[0], b[0]));
                int[] best = new int[0];
                int lo = Palatine.MIN_Y;
                for (int n = 0; n <= taken.size(); n++)
                {
                    int hi = n < taken.size() ? Math.min(well.y1(), taken.get(n)[0] - 1) : well.y1();
                    int low = Math.max(lo, Palatine.ABYSS_TOP);
                    int radius = Math.min(radiusIn(well), (hi - low + 1 - 2 * MARGIN) / 2 - HOLD);
                    if (radius >= LEAST_RADIUS && (best.length == 0 || radius >= best[1]))
                        best = new int[] { (low + hi + 1) / 2, radius, hi, lo };
                    if (n < taken.size())
                        lo = Math.max(lo, taken.get(n)[1] + 1);
                }
                return best;
            });
            return found.length == 0 ? null : found;
        }
        catch (ExecutionException e)
        {
            throw new IllegalStateException(e);
        }
    }

    /** The confluence a well holds, or null. */
    static @Nullable Confluence in(long key, Volume well)
    {
        if (!drawn(key, well))
            return null;
        int[] column = column(key, well);
        int cx = (well.x0() + well.x1() + 1) / 2;
        int cz = (well.z0() + well.z1() + 1) / 2;
        return new Confluence(well, cx, column[0], cz, column[1], column[2], column[3], column[2] == well.y1() && clearOver(key, well));
    }

    /** The confluences whose wells meet the columns given. */
    static List<Confluence> near(long key, int minX, int minZ, int maxX, int maxZ)
    {
        var found = new ArrayList<Confluence>();
        int reach = 8 * 16;
        for (var well : PalatineVolumes.wells(key, minX - reach, minZ - reach, maxX + reach, maxZ + reach))
        {
            if (!well.meets(minX, minZ, maxX, maxZ, 0))
                continue;
            var confluence = in(key, well);
            if (confluence != null)
                found.add(confluence);
        }
        return found;
    }

    /** Whether nothing stands over the well's roof round its middle, from every space as scattered, so an oculus may open there. */
    private static boolean clearOver(long key, Volume well)
    {
        try
        {
            return CLEAR_OVER.get(key * 31 + well.hash(), () ->
            {
                int x = (well.x0() + well.x1() + 1) / 2;
                int z = (well.z0() + well.z1() + 1) / 2;
                int reach = OCULUS + PalatineVolumes.WALL + 1;
                for (var v : PalatineVolumes.scatter(key, x - reach, z - reach, x + reach, z + reach).volumes())
                {
                    if (!v.equals(well) && v.x0() - PalatineVolumes.WALL <= x + reach && v.x1() + PalatineVolumes.WALL >= x - reach
                            && v.z0() - PalatineVolumes.WALL <= z + reach && v.z1() + PalatineVolumes.WALL >= z - reach && v.roof() > well.roof())
                        return false;
                }
                return true;
            });
        }
        catch (ExecutionException e)
        {
            throw new IllegalStateException(e);
        }
    }

    /** The core's radius, lit, inside the glass with air between. */
    int core()
    {
        return Math.max(4, radius / 2 - 1);
    }

    /** Whether a box would stand in its bulb, its rings or among its conduits, from the foot of its outflows to the top of its feeders. */
    boolean meets(int x0, int y0, int z0, int x1, int y1, int z1)
    {
        int reach = radius + HOLD;
        return x0 <= cx + reach && x1 >= cx - reach && z0 <= cz + reach && z1 >= cz - reach && y0 <= top && y1 >= foot;
    }

    /** Where the conduits stand round the bulb's axis, {x, z} of each tube's least corner, the feeders then the outflows. */
    int[][] tubes()
    {
        var tubes = new int[FEEDERS + OUTFLOWS][];
        for (int n = 0; n < FEEDERS + OUTFLOWS; n++)
        {
            boolean feeder = n < FEEDERS;
            double angle = feeder ? n * Math.PI * 2 / FEEDERS : (n - FEEDERS + 0.5) * Math.PI * 2 / OUTFLOWS;
            // The feeders stand clear of the oculus, so they hang from the roof round it
            double reach = feeder ? Math.max(radius * 0.55, OCULUS + 4) : radius * 0.35;
            int x = (int) Math.round(cx + Math.cos(angle) * reach) - VolumeOrnament.CONDUIT_TUBE / 2;
            int z = (int) Math.round(cz + Math.sin(angle) * reach) - VolumeOrnament.CONDUIT_TUBE / 2;
            tubes[n] = new int[] { x, z };
        }
        return tubes;
    }

    /** The lowest and the highest block of one of its {@link #tubes}: a feeder's from the bulb's crown up, an outflow's from its foot down. */
    int[] span(int tube)
    {
        int[] at = tubes()[tube];
        double half = VolumeOrnament.CONDUIT_TUBE / 2.0;
        int enters = surface(Math.hypot(at[0] + half - cx, at[1] + half - cz) + half) - SHELL;
        return tube < FEEDERS ? new int[] { cy + enters, top } : new int[] { foot, cy - enters - 1 };
    }

    /** How high the bulb's glass reaches over its middle at a distance out from its axis. */
    private int surface(double out)
    {
        double r = radius - 0.5;
        return out >= r ? 0 : (int) Math.floor(Math.sqrt(r * r - out * out));
    }

    /**
     * Lays the bulb, its core, its rings and sockets, its conduits and the oculus, the bulb and core block by block within the cell given, the rest as
     * forms and columns.
     */
    void lay(List<PlanBox> carving, List<PlanBox> detail, int minX, int minZ, int maxX, int maxZ)
    {
        // The bulb, a shell of conduit glass round a lit core, a column at a time
        int core = core();
        for (int x = Math.max(cx - radius, minX); x <= Math.min(cx + radius, maxX); x++)
        {
            for (int z = Math.max(cz - radius, minZ); z <= Math.min(cz + radius, maxZ); z++)
            {
                double dx = x + 0.5 - cx;
                double dz = z + 0.5 - cz;
                double out = Math.sqrt(dx * dx + dz * dz);
                if (out >= radius - 0.5)
                    continue;
                int outer = surface(out);
                double innerR = radius - 0.5 - SHELL;
                int inner = out >= innerR ? -1 : (int) Math.floor(Math.sqrt(innerR * innerR - out * out));
                if (inner < 0)
                    carving.add(PlanBox.of(x, cy - outer, z, x, cy + outer - 1, z, CONDUIT));
                else
                {
                    carving.add(PlanBox.of(x, cy - outer, z, x, cy - inner - 1, z, CONDUIT));
                    carving.add(PlanBox.of(x, cy + inner, z, x, cy + outer - 1, z, CONDUIT));
                    carving.add(PlanBox.of(x, cy - inner, z, x, cy + inner - 1, z, AIR));
                    double coreR = core - 0.5;
                    if (out < coreR)
                    {
                        int c = (int) Math.floor(Math.sqrt(coreR * coreR - out * out));
                        carving.add(PlanBox.of(x, cy - c, z, x, cy + c - 1, z, LIGHT));
                    }
                }
            }
        }
        // Its glass threaded with light, two great circles over its crown and parallels a third and two thirds of the way to its poles
        double r = radius - 0.5;
        PalatineForms.ring(detail, PalatineForms.Normal.X, cx, cy, cz, r - 2, r + 1, 1, LIGHT, PlanBox.INLAY);
        PalatineForms.ring(detail, PalatineForms.Normal.Z, cx, cy, cz, r - 2, r + 1, 1, LIGHT, PlanBox.INLAY);
        for (int sign : new int[] { -1, 1 })
        {
            for (int third = 1; third <= 2; third++)
            {
                int y = cy + sign * (int) Math.round(r * third / 3.0) - (sign < 0 ? 1 : 0);
                double dy = y + 0.5 - cy;
                double inner = Math.sqrt(Math.max(0, (r - 2) * (r - 2) - dy * dy));
                double outer = Math.sqrt(Math.max(0, (r + 1) * (r + 1) - dy * dy));
                PalatineForms.ring(detail, PalatineForms.Normal.Y, cx, y, cz, inner, outer, 1, LIGHT, PlanBox.INLAY);
            }
        }
        // Three rings of living metal hold it, two standing across each other and one round its waist set with sockets
        double inner = radius + RING_GAP;
        double outer = inner + RING_WIDTH;
        for (var normal : PalatineForms.Normal.values())
        {
            PalatineForms.ring(carving, normal, cx, cy, cz, inner, outer, normal == PalatineForms.Normal.Y ? 2 : RING_WIDTH, METAL, PlanBox.SET);
            PalatineForms.ring(detail, normal, cx, cy, cz, inner, inner + 1, 1, LIGHT, PlanBox.INLAY);
        }
        for (int n = 0; n < SOCKETS; n++)
        {
            double angle = (n + 0.5) * Math.PI * 2 / SOCKETS;
            int x = (int) Math.floor(cx + Math.cos(angle) * (outer - 0.5));
            int z = (int) Math.floor(cz + Math.sin(angle) * (outer - 0.5));
            carving.add(PlanBox.of(x, cy, z, x, cy, z, SOCKET));
        }
        // The conduits: the feeders from under the roof down into the bulb's crown, the outflows from its foot into the abyss
        int[][] tubes = tubes();
        int tube = VolumeOrnament.CONDUIT_TUBE;
        for (int n = 0; n < tubes.length; n++)
        {
            int tx = tubes[n][0];
            int tz = tubes[n][1];
            int[] span = span(n);
            int y0 = span[0];
            int y1 = span[1];
            carving.add(PlanBox.of(tx, y0, tz, tx + tube - 1, y1, tz + tube - 1, CONDUIT));
            carving.add(PlanBox.of(tx + 1, y0, tz + 1, tx + 2, y1, tz + 2, LIGHT));
        }
        // The oculus over it, a round hole through the roof framed in light
        if (oculus)
        {
            PalatineForms.ring(carving, PalatineForms.Normal.Y, cx, well.y1() + 1 + PalatineVolumes.ROOF / 2, cz, 0, OCULUS, PalatineVolumes.ROOF + 2, AIR,
                    PlanBox.SET);
            PalatineForms.ring(detail, PalatineForms.Normal.Y, cx, well.roof(), cz, OCULUS, OCULUS + 1, 1, LIGHT, PlanBox.INLAY);
        }
    }
}
