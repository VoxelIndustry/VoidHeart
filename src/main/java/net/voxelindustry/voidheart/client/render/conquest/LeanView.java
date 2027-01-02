package net.voxelindustry.voidheart.client.render.conquest;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.function.Predicate;

/**
 * The view from over a table, square to the side its player stands at. It never turns, so moving and coming closer keep whatever is under the pointer
 * there. Places on the screen are from -1 to 1, right and up.
 */
final class LeanView
{
    static final float          PITCH      = 62;
    private static final double MARGIN     = 0.06;
    private static final double NEAREST    = 0.5;
    private static final double A_NOTCH    = 0.82;
    private static final double EASE       = 0.45;
    private static final int    FITTINGS   = 24;
    private static final double GIVES_WAY  = 0.9;

    final float          yaw;
    private final Vec3   forward;
    private final Vec3   right;
    private final Vec3   up;
    private final AABB   land;
    private final double halfWide;
    private final double halfHigh;
    /** Where on the screen what it looks at is drawn, left of the middle by half of what the chronicle covers. */
    private final double aside;
    private final Vec3   home;
    private final double furthest;

    private Vec3   focus;
    private Vec3   wasFocus;
    private Vec3   toFocus;
    private double away;
    private double wasAway;
    private double toAway;

    /**
     * @param yaw     toward the land from its player, taken to the nearest side
     * @param fov     from the bottom of the screen to its top, in degrees
     * @param aspect  how many times wider than high the screen is
     * @param covered the share of its width taken on the right
     * @param clear   whether the view could be taken from there
     */
    LeanView(AABB land, float yaw, double fov, double aspect, double covered, Predicate<Vec3> clear)
    {
        this.land = land;
        this.yaw = Math.round(yaw / 90) * 90F;
        this.forward = Vec3.directionFromRotation(PITCH, this.yaw);
        this.right = forward.cross(new Vec3(0, 1, 0)).normalize();
        this.up = right.cross(forward);
        this.halfHigh = Math.tan(Math.toRadians(fov) / 2);
        this.halfWide = halfHigh * aspect;
        this.aside = -covered;

        focus = new Vec3((land.minX + land.maxX) / 2, land.minY, (land.minZ + land.maxZ) / 2);
        away = land.getXsize() + land.getZsize();
        for (int fitting = 0; fitting < FITTINGS; fitting++)
            fit(1 - MARGIN - covered, 1 - MARGIN);
        while (away > NEAREST && !clear.test(from(focus, away)))
            away *= GIVES_WAY;
        home = focus;
        furthest = away;
        wasFocus = toFocus = focus;
        wasAway = toAway = away;
    }

    private void fit(double wide, double high)
    {
        double lowX = 1;
        double highX = -1;
        double lowY = 1;
        double highY = -1;
        for (int corner = 0; corner < 8; corner++)
        {
            var seen = seen(new Vec3((corner & 1) == 0 ? land.minX : land.maxX, (corner & 2) == 0 ? land.minY : land.maxY,
                    (corner & 4) == 0 ? land.minZ : land.maxZ), from(focus, away));
            lowX = Math.min(lowX, seen.x);
            highX = Math.max(highX, seen.x);
            lowY = Math.min(lowY, seen.y);
            highY = Math.max(highY, seen.y);
        }
        var ahead = new Vec3(forward.x, 0, forward.z).normalize();
        focus = focus.add(ahead.scale((lowY + highY) / 2 * halfHigh * away)).add(right.scale(((lowX + highX) / 2 - aside) * halfWide * away));
        away *= Math.max((highX - lowX) / 2 / wide, (highY - lowY) / 2 / high);
    }

    private Vec3 from(Vec3 focus, double away)
    {
        return focus.subtract(forward.scale(away)).subtract(right.scale(aside * away * halfWide));
    }

    void tick()
    {
        wasFocus = focus;
        wasAway = away;
        focus = focus.lerp(toFocus, EASE);
        away += (toAway - away) * EASE;
    }

    Vec3 from(float partial)
    {
        return from(wasFocus.lerp(focus, partial), wasAway + (away - wasAway) * partial);
    }

    Vec3 way(double x, double y)
    {
        return forward.add(right.scale(x * halfWide)).add(up.scale(y * halfHigh));
    }

    /** How many blocks a share of half the screen's height is, so far before the eye. */
    double high(double share, double away)
    {
        return share * halfHigh * away;
    }

    Vec3 seen(Vec3 place, Vec3 from)
    {
        var to = place.subtract(from);
        double deep = to.dot(forward);
        return new Vec3(to.dot(right) / (deep * halfWide), to.dot(up) / (deep * halfHigh), deep);
    }

    /** What lies as high as that under a place on the screen, once the view has come to rest. */
    Vec3 ground(double x, double y, double height)
    {
        var from = from(toFocus, toAway);
        var way = way(x, y);
        return from.add(way.scale((height - from.y) / way.y));
    }

    void drag(Vec3 ground, double x, double y)
    {
        move(toFocus.add(ground.subtract(ground(x, y, ground.y))));
    }

    void lookAt(Vec3 ground)
    {
        move(new Vec3(ground.x, land.minY, ground.z));
    }

    void closer(double notches, double x, double y, double height)
    {
        var held = ground(x, y, height);
        toAway = Math.clamp(toAway * Math.pow(A_NOTCH, notches), Math.min(NEAREST, furthest), furthest);
        drag(held, x, y);
    }

    private void move(Vec3 to)
    {
        double room = 1 - toAway / furthest;
        toFocus = new Vec3(Math.clamp(to.x, home.x + (land.minX - home.x) * room, home.x + (land.maxX - home.x) * room), land.minY,
                Math.clamp(to.z, home.z + (land.minZ - home.z) * room, home.z + (land.maxZ - home.z) * room));
    }

    boolean whole()
    {
        return toAway >= furthest;
    }
}
