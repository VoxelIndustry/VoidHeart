package net.voxelindustry.voidheart.client.render.conquest;

import net.voxelindustry.voidheart.client.render.conquest.Voxels.Stuff;
import net.voxelindustry.voidheart.common.content.conquest.world.Land;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldPlan;
import net.voxelindustry.voidheart.common.world.shores.ShoresNoise;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import java.util.stream.IntStream;

import static net.voxelindustry.voidheart.client.render.conquest.WarLand.chance;
import static net.voxelindustry.voidheart.client.render.conquest.WarLand.mix;
import static net.voxelindustry.voidheart.client.render.conquest.WarLand.shade;

/**
 * A world as it hangs in its globe: the land a war over it would show, at half as fine, torn off with the rock under it, and a few clouds over it. All in
 * cells of its own, two of the land's to one.
 */
final class AdriftLand
{
    static final int SHRINK = 2;

    private static final int    ABOVE        = (WarLand.TALL + SHRINK - 1) / SHRINK;
    private static final int    SOIL         = 2;
    private static final int    EARTH        = 0x5B4B45;
    /** How deep the rock hangs under the middle, as a share of the land's reach, how fast it tapers off toward its rim and how thick it still is there. */
    private static final double DEEPEST      = 0.62;
    private static final double TAPER        = 0.75;
    private static final int    RIM          = 2;
    private static final int    SHELF        = 2;
    private static final int    SOLID        = 3;
    private static final int    CLOUDS_OVER  = 13;
    private static final double CLOUDS_OUT   = 0.62;
    private static final double CLOUD_EDGE   = 0.42;
    private static final double CLOUD_HEART  = 0.62;
    /** How far under the globe's middle the land lies, as a share of its reach, to leave it more sky than dark. */
    private static final double SUNK         = 0.06;

    final WorldPlan plan;
    final int   span;
    /** Cells of rock under the lowest land. */
    final int   under;
    final float middleX;
    final float middleY;
    final float middleZ;
    /** From the middle out to the land's farthest cell, level. */
    final float reach;
    /** From the middle out to the farthest corner of anything, clouds included. */
    final float farthest;
    final int[] mesh;

    private final WarLand land;
    private final Voxels  voxels;

    AdriftLand(WarLand land)
    {
        this.land = land;
        this.plan = land.plan;
        this.span = land.span / SHRINK;
        this.middleX = (land.lowX + land.highX) / 2 / SHRINK;
        this.middleZ = (land.lowZ + land.highZ) / 2 / SHRINK;

        double reach = 0;
        double tops = 0;
        int cells = 0;
        for (int z = 0; z < span; z++)
        {
            for (int x = 0; x < span; x++)
            {
                double top = top(x, z);
                if (top < 0)
                    continue;
                reach = Math.max(reach, out(x, z));
                tops += top;
                cells++;
            }
        }
        this.reach = (float) reach;
        this.under = (int) Math.ceil(reach * DEEPEST) + 1;
        this.voxels = new Voxels(span, under + ABOVE);
        this.middleY = (float) (under + tops / cells + SUNK * reach);
        for (int z = 0; z < span; z++)
            for (int x = 0; x < span; x++)
                if (top(x, z) >= 0)
                    column(x, z);
        this.mesh = IntStream.concat(IntStream.of(voxels.mesh()), IntStream.of(clouds().mesh())).toArray();
        this.farthest = farthest();
    }

    private float farthest()
    {
        double most = 0;
        for (int vertex = 0; vertex < mesh.length; vertex += 2)
        {
            int at = mesh[vertex];
            most = Math.max(most, Vector3f.length((at & 0xFF) - middleX, (at >> 8 & 0xFF) - middleY, (at >> 16 & 0xFF) - middleZ));
        }
        return (float) most;
    }

    private double out(int x, int z)
    {
        return Math.hypot(x + 0.5 - middleX, z + 0.5 - middleZ);
    }

    /** The mean height of the land under a cell, or -1 where most of it lies past the edge. */
    private double top(int x, int z)
    {
        int sum = 0;
        int inside = 0;
        for (int fineX = x * SHRINK; fineX < (x + 1) * SHRINK; fineX++)
        {
            for (int fineZ = z * SHRINK; fineZ < (z + 1) * SHRINK; fineZ++)
            {
                int top = land.top(fineX, fineZ);
                sum += Math.max(0, top);
                inside += top >= 0 ? 1 : 0;
            }
        }
        return inside * 2 < SHRINK * SHRINK ? -1 : (double) sum / inside / SHRINK;
    }

    private void column(int x, int z)
    {
        int top = under + Math.max(1, (int) Math.round(top(x, z)));
        double share = Math.min(1, out(x, z) / reach);
        double hangs = (under - RIM) * Math.pow(1 - share, TAPER) * (0.7 + 0.6 * ShoresNoise.smooth(x / 5F, z / 5F, 23));
        int deep = Math.min(under, RIM + (int) (hangs / SHELF) * SHELF);
        int surface = surface(x, z);
        int wet = 0;
        for (int fineX = x * SHRINK; fineX < (x + 1) * SHRINK; fineX++)
            for (int fineZ = z * SHRINK; fineZ < (z + 1) * SHRINK; fineZ++)
                wet += land.wet(fineX, fineZ) ? 1 : 0;
        var kind = land.plan.spec().land();
        var liquid = kind == Land.VOLCANIC ? Stuff.LAVA : Stuff.WATER;
        for (int y = under - deep; y < top; y++)
        {
            int buried = top - 1 - y;
            int rock = mix(WarColours.rock(kind, y, chance(x, y, z)), shade(EARTH, y / SHELF % 2 == 0 ? 0.68 : 1.12), 0.45);
            voxels.set(x, y, z, buried == 0 ? surface : buried <= SOIL ? mix(shade(surface, 0.68), rock, 0.35) : rock,
                    buried == 0 && wet * 2 >= SHRINK * SHRINK ? liquid : Stuff.GROUND);
        }
        for (int y = 0; top + y < voxels.tall; y++)
            standing(x, top + y, z, y);
    }

    private int surface(int x, int z)
    {
        var colours = new Mean();
        for (int fineX = x * SHRINK; fineX < (x + 1) * SHRINK; fineX++)
            for (int fineZ = z * SHRINK; fineZ < (z + 1) * SHRINK; fineZ++)
                if (land.top(fineX, fineZ) > 0)
                    colours.add(land.voxels.rgb(fineX, land.top(fineX, fineZ) - 1, fineZ));
        return shade(colours.rgb(), 0.95 + 0.1 * chance(x, 1, z));
    }

    /** What stands on the land there: anything lit, or whatever fills enough of the cells it is made of. */
    private void standing(int x, int y, int z, int over)
    {
        var colours = new Mean();
        Stuff stands = null;
        int lit = -1;
        for (int fineX = x * SHRINK; fineX < (x + 1) * SHRINK; fineX++)
        {
            for (int fineZ = z * SHRINK; fineZ < (z + 1) * SHRINK; fineZ++)
            {
                for (int fineY = 0; fineY < SHRINK; fineY++)
                {
                    int at = Math.max(0, land.top(fineX, fineZ)) + over * SHRINK + fineY;
                    var stuff = at < land.voxels.tall ? land.voxels.stuff(fineX, at, fineZ) : null;
                    if (stuff == null || stuff == Stuff.STONE || stuff == Stuff.PORTAL)
                        continue;
                    int rgb = land.voxels.rgb(fineX, at, fineZ);
                    if (stuff == Stuff.WINDOW)
                        lit = rgb;
                    else
                        stands = stuff;
                    colours.add(rgb);
                }
            }
        }
        if (lit >= 0)
            voxels.set(x, y, z, lit, Stuff.WINDOW);
        else if (stands != null && colours.count >= (stands == Stuff.LEAF ? SOLID - 1 : SOLID))
            voxels.set(x, y, z, colours.rgb(), stands);
    }

    private Voxels clouds()
    {
        var sky = new Voxels(span, voxels.tall);
        var look = AdriftSky.of(land.plan.spec().land());
        long seed = land.plan.spec().seed();
        for (int cloud = 0; cloud < look.clouds(); cloud++)
        {
            double angle = cloud * 2.4 + chance(cloud, 31, (int) seed) * 1.2;
            double away = reach * CLOUDS_OUT * Math.sqrt((cloud + 0.5) / look.clouds());
            int atX = (int) (middleX + Math.cos(angle) * away);
            int atZ = (int) (middleZ + Math.sin(angle) * away);
            int wide = 4 + (int) (chance(cloud, 32, (int) seed) * 4);
            int deep = 2 + (int) (chance(cloud, 33, (int) seed) * 2);
            int over = under + CLOUDS_OVER + cloud % 3;
            for (int x = -wide; x <= wide; x++)
            {
                for (int z = -deep; z <= deep; z++)
                {
                    double thin = (double) x * x / wide / wide + (double) z * z / deep / deep;
                    if (ShoresNoise.smooth((atX + x) / 2.5F, (atZ + z) / 2.5F, 40) <= CLOUD_EDGE * (0.6 + thin) || out(atX + x, atZ + z) >= reach * 0.85)
                        continue;
                    sky.set(atX + x, over, atZ + z, look.cloud(), Stuff.CLOUD);
                    if (thin < CLOUD_HEART)
                        sky.set(atX + x, over + 1, atZ + z, look.cloud(), Stuff.CLOUD);
                }
            }
        }
        return sky;
    }

    @Nullable Stuff at(int x, int y, int z)
    {
        return voxels.stuff(x, y, z);
    }

    private static final class Mean
    {
        private final int[] sums = new int[3];
        private int         count;

        private void add(int rgb)
        {
            for (int part = 0; part < 3; part++)
                sums[part] += rgb >> part * 8 & 0xFF;
            count++;
        }

        private int rgb()
        {
            int rgb = 0;
            for (int part = 0; part < 3; part++)
                rgb |= sums[part] / Math.max(1, count) << part * 8;
            return rgb;
        }
    }
}
