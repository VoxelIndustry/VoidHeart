package net.voxelindustry.voidheart.common.world.palatine;

import net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes.Volume;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.common.world.palatine.PalatineMaterial.*;

/**
 * A court stood with steles like a forest: slabs of stone from 2 to 40 high, most low and a few towering, each turned along one axis or the other,
 * their broad faces written in columns of lit glyphs that climb them slowly, a dark carved band at their foot and cap, lit on the tallest alone, on which more is written
 * ({@link HighStele}). A stele stands only on whole floor clear of every other space and every cut. Its tiers stay as a bare court's, climbed up its walls.
 */
final class SteleField
{
    /** How far in from the court's walls the steles keep, past the tiers' rims. */
    private static final int INSET = VolumePlan.RIM + 4;
    /** The steles stand on a world grid this wide, each moved a little within its square. */
    static final int GRID = 14;
    private static final int JITTER = 4;
    /** One square in this many is left empty. */
    private static final double EMPTY = 0.2;
    static final int LOWEST = 2;
    static final int TALLEST = 40;
    /** How strongly the heights lean low: a draw raised to this power. */
    private static final double LEAN = 4;
    private static final int THIN = 3;
    /** The least height that has a band at its cap. */
    private static final int CAPPED = 6;
    private static final long SALT = 0x7374656C65666C64L;

    private final HallInterior.Site site;
    private final Volume court;
    private final HallInterior interior;
    /** Every stele stood, and the tallest, the first of them where several are as high. */
    private final List<HighStele> steles = new ArrayList<>();
    private @Nullable HighStele tallest;

    private SteleField(HallInterior.Site site)
    {
        this.site = site;
        this.court = site.hall;
        this.interior = new HallInterior(HallInterior.Kind.STELES, court);
    }

    static @Nullable HallInterior plan(HallInterior.Site site)
    {
        var field = new SteleField(site);
        field.stand();
        return field.tallest == null ? null : field.interior;
    }

    private void stand()
    {
        int x0 = court.x0() + INSET;
        int x1 = court.x1() - INSET;
        int z0 = court.z0() + INSET;
        int z1 = court.z1() - INSET;
        int[] best = null;
        for (int gx = Math.floorDiv(x0, GRID); gx <= Math.floorDiv(x1, GRID); gx++)
        {
            for (int gz = Math.floorDiv(z0, GRID); gz <= Math.floorDiv(z1, GRID); gz++)
            {
                var random = new PalatineRandom(site.seed, SALT, gx, gz);
                if (random.chance(EMPTY))
                    continue;
                int x = gx * GRID + GRID / 2 + random.between(-JITTER, JITTER);
                int z = gz * GRID + GRID / 2 + random.between(-JITTER, JITTER);
                int height = LOWEST + (int) Math.floor((TALLEST - LOWEST + 1) * Math.pow(random.between(0, 999) / 1000.0, LEAN));
                int width = random.between(3, 5);
                boolean alongX = random.chance(0.5);
                int[] box = alongX ? new int[] { x - width / 2, z, x - width / 2 + width - 1, z + THIN - 1 }
                        : new int[] { x, z - width / 2, x + THIN - 1, z - width / 2 + width - 1 };
                if (box[0] < x0 || box[2] > x1 || box[1] < z0 || box[3] > z1 || !stele(box, height, alongX))
                    continue;
                if (best == null || height > best[2])
                    best = new int[] { x, z, height, alongX ? 1 : 0 };
            }
        }
        if (best != null)
        {
            // Before the tallest, or behind it where another stands in the way
            for (int off : new int[] { -4, THIN + 3 })
            {
                int x = best[0] + (best[3] == 0 ? off : 0);
                int z = best[1] + (best[3] == 0 ? 0 : off);
                if (free(x, z))
                {
                    interior.spots.add(new CellPlan.Spot(x, site.floorY, z, "stele"));
                    break;
                }
            }
        }
        for (var stele : steles)
            bands(stele, stele == tallest ? CARVED : CARVED_DARK);
        interior.stele = tallest;
    }

    /** Whether one can stand in a column of the floor clear of every stele. */
    private boolean free(int x, int z)
    {
        int y = site.floorY;
        return site.floorAt(court, x, z) && !site.blocked(x, y, z, x, y + 1, z) && !interior.takes(x, y, z, x, y + 1, z);
    }

    /** A stele over a footprint {x0, z0, x1, z1}, if the floor under it is whole and nothing passes through it or round it. */
    private boolean stele(int[] f, int height, boolean alongX)
    {
        int y = site.floorY;
        if (site.blocked(f[0] - 1, y - 1, f[1] - 1, f[2] + 1, y + height + 2, f[3] + 1) || interior.takes(f[0] - 1, y - 1, f[1] - 1, f[2] + 1, y + height + 2, f[3] + 1))
            return false;
        for (int x = f[0] - 1; x <= f[2] + 1; x++)
        {
            for (int z = f[1] - 1; z <= f[3] + 1; z++)
            {
                if (!site.floorAt(court, x, z))
                    return false;
            }
        }
        var body = PlanBox.of(f[0], y, f[1], f[2], y + height - 1, f[3], STONE);
        interior.solid.add(body);
        interior.room(body);
        // Lit glyphs in every other column of its broad faces, each a column alone with stone behind it, so its script runs unbroken
        int top = height >= CAPPED ? y + height - 2 : y + height - 1;
        if (top > y)
        {
            int a0 = alongX ? f[0] : f[1];
            int a1 = alongX ? f[2] : f[3];
            for (int a = a0 + 1; a < a1; a += 2)
            {
                for (int face : alongX ? new int[] { f[1], f[3] } : new int[] { f[0], f[2] })
                {
                    interior.detail.add(alongX ? PlanBox.of(a, y + 1, face, a, top, face, SCRIPT, PlanBox.DRESS_STONE)
                            : PlanBox.of(face, y + 1, a, face, top, a, SCRIPT, PlanBox.DRESS_STONE));
                }
            }
        }
        var stele = new HighStele(f[0], y, f[1], f[2], y + height - 1, f[3]);
        steles.add(stele);
        if (tallest == null || stele.y1() > tallest.y1())
            tallest = stele;
        return true;
    }

    /** A carved band at a stele's foot and, on one tall enough, at its cap. */
    private void bands(HighStele stele, PalatineMaterial material)
    {
        interior.detail.add(PlanBox.of(stele.x0(), stele.y0(), stele.z0(), stele.x1(), stele.y0(), stele.z1(), material, PlanBox.DRESS_STONE));
        if (stele.y1() - stele.y0() + 1 >= CAPPED)
            interior.detail.add(PlanBox.of(stele.x0(), stele.y1(), stele.z0(), stele.x1(), stele.y1(), stele.z1(), material, PlanBox.DRESS_STONE));
    }
}
