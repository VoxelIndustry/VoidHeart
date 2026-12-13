package net.voxelindustry.voidheart.common.invasion;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Where a harvesting breach raises its capillary towers: a few scattered over each infestation it planted, never on its nexus, and one every so many
 * columns along each of its arteries, each tower its own height. Seeded from the nexus, so the same every time. Pure, so it is unit tested.
 */
public final class CapillarySites
{
    public static final int TOWERS_MIN   = 3;
    public static final int TOWERS_MAX   = 5;
    public static final int ARTERY_EVERY = 24;
    public static final int HEIGHT_MIN   = 12;
    public static final int HEIGHT_MAX   = 20;
    // How far from its nexus a tower stands, at least and at most, as a share of the infestation's radius
    private static final float NEAREST   = 0.25F;
    private static final float FARTHEST  = 0.8F;

    /**
     * A tower's column and height.
     */
    public record Site(int x, int z, int height)
    {
    }

    private CapillarySites()
    {
    }

    /**
     * The towers over one infestation and along its artery.
     */
    public static List<Site> of(int nexusX, int nexusZ, List<ArteryPath.Column> artery)
    {
        var random = new Random(((long) nexusX * 0x9E3779B97F4A7C15L) ^ ((long) nexusZ * 0xC2B2AE3D27D4EB4FL) ^ 0x51CAFE);
        var sites = new ArrayList<Site>();
        int towers = TOWERS_MIN + random.nextInt(TOWERS_MAX - TOWERS_MIN + 1);
        for (int i = 0; i < towers; i++)
        {
            double angle = (i + random.nextDouble() * 0.6) / towers * Math.PI * 2;
            double distance = InvasionBalance.NEXUS_RADIUS * (NEAREST + random.nextDouble() * (FARTHEST - NEAREST));
            sites.add(new Site(nexusX + (int) Math.round(Math.cos(angle) * distance), nexusZ + (int) Math.round(Math.sin(angle) * distance), height(random)));
        }
        for (int index = ARTERY_EVERY / 2; index < artery.size(); index += ARTERY_EVERY)
        {
            var column = artery.get(index);
            // Beside the cord, not on it
            sites.add(new Site(column.x() + (random.nextBoolean() ? 2 : -2), column.z() + (random.nextBoolean() ? 1 : -1), height(random)));
        }
        return sites;
    }

    private static int height(Random random)
    {
        return HEIGHT_MIN + random.nextInt(HEIGHT_MAX - HEIGHT_MIN + 1);
    }
}
