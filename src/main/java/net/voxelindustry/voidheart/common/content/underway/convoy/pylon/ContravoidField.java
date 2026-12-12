package net.voxelindustry.voidheart.common.content.underway.convoy.pylon;

import java.util.Collection;

/**
 * A Contravoid Pylon's field as it reaches now: a sphere round the pylon's middle.
 */
public record ContravoidField(double x, double y, double z, double radius)
{
    /** @return whether a point lies within the field, or within margin of its edge */
    public boolean reaches(double px, double py, double pz, double margin)
    {
        double dx = px - x, dy = py - y, dz = pz - z;
        double reach = radius + margin;
        return radius > 0 && dx * dx + dy * dy + dz * dz <= reach * reach;
    }

    /** @return whether any of the fields reaches a point, or within margin of it */
    public static boolean anyReaches(Collection<ContravoidField> fields, double px, double py, double pz, double margin)
    {
        for (var field : fields)
        {
            if (field.reaches(px, py, pz, margin))
                return true;
        }
        return false;
    }

    /** @return how far a point lies outside the nearest of the fields' edges, negative inside one, or infinite with none */
    public static double gap(Collection<ContravoidField> fields, double px, double py, double pz)
    {
        double gap = Double.POSITIVE_INFINITY;
        for (var field : fields)
        {
            if (field.radius > 0)
                gap = Math.min(gap, Math.sqrt((px - field.x) * (px - field.x) + (py - field.y) * (py - field.y) + (pz - field.z) * (pz - field.z)) - field.radius);
        }
        return gap;
    }

    /** @return whether a step from one point to another comes within margin of a field's edge, and nearer it than it was */
    public static boolean walls(Collection<ContravoidField> fields, double fromX, double fromZ, double toX, double toZ, double y, double margin)
    {
        double after = gap(fields, toX, y, toZ);
        return after < margin && after < gap(fields, fromX, y, fromZ);
    }

    /** @return the field as {x, y, z, radius}, as a haunt reads spheres */
    public double[] sphere()
    {
        return new double[]{x, y, z, radius};
    }
}
