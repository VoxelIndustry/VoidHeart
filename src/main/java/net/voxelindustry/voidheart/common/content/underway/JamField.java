package net.voxelindustry.voidheart.common.content.underway;

/**
 * The chaff a Jamming Spool lets out where it lands: a ball of drifting foil round that place, until the game time it settles.
 */
public record JamField(double x, double y, double z, double radius, long until)
{
    /** @return whether it still hangs in the air at that game time */
    public boolean hangs(long time)
    {
        return time < until;
    }

    /** @return whether that place lies in it at that game time */
    public boolean covers(double px, double py, double pz, long time)
    {
        if (!hangs(time))
            return false;
        double dx = px - x, dy = py - y, dz = pz - z;
        return dx * dx + dy * dy + dz * dz <= radius * radius;
    }

    /** @return whether a line of sight between two places runs through it at that game time, either end inside */
    public boolean blinds(double ax, double ay, double az, double bx, double by, double bz, long time)
    {
        if (!hangs(time))
            return false;
        double dx = bx - ax, dy = by - ay, dz = bz - az;
        double length = dx * dx + dy * dy + dz * dz;
        double along = length == 0 ? 0 : Math.clamp(((x - ax) * dx + (y - ay) * dy + (z - az) * dz) / length, 0, 1);
        return covers(ax + dx * along, ay + dy * along, az + dz * along, time);
    }
}
