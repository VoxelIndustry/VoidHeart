package net.voxelindustry.voidheart.common.world.underway;

import net.voxelindustry.voidheart.common.world.atelier.AtelierPlan;
import net.voxelindustry.voidheart.common.world.atelier.AtelierSite;
import net.voxelindustry.voidheart.common.world.daedalus.Compass;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.common.world.underway.UnderwayLevels.PLATFORM_FLOOR;

/**
 * The armoured gallery from a hub's corner platform to its atelier's door, on the rail level: out through the atrium's wall, along the chasm
 * and in to the door. It steps outwards before the hub's edge to miss the service gallery a caved-in trunk sends round the chasm.
 */
public final class AtelierGallery
{
    public static final int WIDTH  = AtelierPlan.MOUTH_X1 - AtelierPlan.MOUTH_X0 + 1;
    public static final int HEIGHT = AtelierPlan.MOUTH_HEIGHT;

    private static final int HALF       = WIDTH / 2;
    private static final int LAST       = DistrictPos.SIZE - 1;
    private static final int EXIT       = 75;
    private static final int LANE       = 79;
    private static final int STEP_OUT   = LAST - 3;
    private static final int CHASM      = DistrictPos.SIZE + DistrictPos.CHASM / 2;
    private static final int LAMP_EVERY = 12;
    private static final int SIGN_GAP = 2;
    private static final int SIGN_HEIGHT = 3;

    public record Leg(int x0, int z0, int x1, int z1)
    {
        public boolean alongX()
        {
            return z0 == z1;
        }
    }

    private AtelierGallery()
    {
    }

    /** @return the gallery's middle line, leg by leg from the hub to the atelier's door */
    public static List<Leg> legs(AtelierSite site)
    {
        var hub = site.hub();
        int stepX = site.district().x() - hub.x();
        int stepZ = site.district().z() - hub.z();
        int exitX = hub.originX() + side(stepX, EXIT);
        int laneX = hub.originX() + side(stepX, LANE);
        int wallZ = hub.originZ() + side(stepZ, HubPlanner.ATRIUM_END + 1);
        int outZ = hub.originZ() + side(stepZ, STEP_OUT);
        int chasmZ = hub.originZ() + side(stepZ, CHASM);
        int middle = (AtelierPlan.MOUTH_X0 + AtelierPlan.MOUTH_X1) / 2;
        int mouthX = site.worldX(middle, AtelierPlan.LENGTH);
        int mouthZ = site.worldZ(middle, AtelierPlan.LENGTH);

        var points = new ArrayList<int[]>();
        points.add(new int[] { exitX, wallZ });
        points.add(new int[] { exitX, outZ });
        points.add(new int[] { laneX, outZ });
        points.add(new int[] { laneX, chasmZ });
        if (site.doorFacing() == Compass.NORTH || site.doorFacing() == Compass.SOUTH)
            points.add(new int[] { mouthX, chasmZ });
        else
        {
            int chasmX = hub.originX() + side(stepX, CHASM);
            points.add(new int[] { chasmX, chasmZ });
            points.add(new int[] { chasmX, mouthZ });
        }
        points.add(new int[] { mouthX, mouthZ });

        var legs = new ArrayList<Leg>();
        for (int i = 1; i < points.size(); i++)
            legs.add(new Leg(points.get(i - 1)[0], points.get(i - 1)[1], points.get(i)[0], points.get(i)[1]));
        return legs;
    }

    /** @return a place counted from the hub's east or south side when the atelier lies that way, else the same place seen from the other side */
    private static int side(int step, int from)
    {
        return step > 0 ? from : LAST - from;
    }

    /** Hangs an astrolabe sign each side of the gallery's mouth, on the atrium's wall facing the platform. */
    private static void signs(AtelierSite site, UnderwayCanvas canvas)
    {
        var mouth = legs(site).getFirst();
        int inward = site.district().z() > site.hub().z() ? -1 : 1;
        int facing = inward < 0 ? Compass.NORTH : Compass.SOUTH;
        for (int side : new int[] { -1, 1 })
            canvas.setProp(mouth.x0() + side * (HALF + SIGN_GAP), PLATFORM_FLOOR + SIGN_HEIGHT, mouth.z0() + inward, UnderwayProp.ATELIER_SIGN, facing);
    }

    /** Draws the part of the gallery the canvas holds: an armoured tube with a concrete floor and lamps down its middle. */
    static void paint(AtelierSite site, UnderwayCanvas canvas)
    {
        int ceiling = PLATFORM_FLOOR + HEIGHT;
        for (var leg : legs(site))
        {
            int x0 = Math.min(leg.x0(), leg.x1()) - HALF, x1 = Math.max(leg.x0(), leg.x1()) + HALF;
            int z0 = Math.min(leg.z0(), leg.z1()) - HALF, z1 = Math.max(leg.z0(), leg.z1()) + HALF;
            canvas.replace(x0 - 1, PLATFORM_FLOOR - 1, z0 - 1, x1 + 1, ceiling + 1, z1 + 1, UnderwayMaterial.ROCK, UnderwayMaterial.STEEL);
            canvas.fill(x0, PLATFORM_FLOOR, z0, x1, PLATFORM_FLOOR, z1, UnderwayMaterial.FLOOR);
            // Filled before it is hollowed, so no sign is left hanging on the wall it opens
            canvas.fill(x0, PLATFORM_FLOOR + 1, z0, x1, ceiling, z1, UnderwayMaterial.STEEL);
            canvas.fill(x0, PLATFORM_FLOOR + 1, z0, x1, ceiling, z1, UnderwayMaterial.AIR);
        }
        signs(site, canvas);
        for (var leg : legs(site))
        {
            int length = Math.abs(leg.x1() - leg.x0()) + Math.abs(leg.z1() - leg.z0());
            for (int at = LAMP_EVERY / 2; at < length; at += LAMP_EVERY)
            {
                int x = leg.x0() + Integer.signum(leg.x1() - leg.x0()) * at;
                int z = leg.z0() + Integer.signum(leg.z1() - leg.z0()) * at;
                if (canvas.get(x, ceiling, z) == UnderwayMaterial.AIR)
                    canvas.set(x, ceiling, z, UnderwayMaterial.LAMP);
            }
        }
    }
}
