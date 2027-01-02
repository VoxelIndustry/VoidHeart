package net.voxelindustry.voidheart.common.content.conquest.muster;

@FunctionalInterface
public interface Ground
{
    double CLIMB = 1.0, DROP = 3.0;

    /** The height somebody coming from another stands at, with their middle here, or NaN where they can't. */
    double stand(double x, double z, double from);

    default boolean stands(double x, double z, double from)
    {
        return !Double.isNaN(stand(x, z, from));
    }
}
