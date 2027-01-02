package net.voxelindustry.voidheart.client.render.conquest;

import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSize;
import net.voxelindustry.voidheart.common.content.oculus.OculusFootprint;

/** Where each world adrift hangs over a table, measured from what its hologram stands on, how large and how it moves. */
final class AdriftPlaces
{
    /** Blocks along the table the places below were laid for. */
    private static final float    LAID_FOR = 3;
    private static final float    LEAST    = 0.4F;
    private static final float    MOST     = 1.8F;
    /** Across, up from the table's top and along, out from its middle. */
    private static final double[][] PLACES = {
            { -1.00, 0.60, 0.25 },
            { -0.42, 0.90, -0.75 },
            { 0.55, 0.70, -0.45 },
            { 0.95, 0.48, 0.55 },
            { 0.00, 0.47, 0.62 } };

    static final double BOB  = 0.022;
    static final double SWAY = 0.028;
    private static final double[] BOB_SECONDS  = { 11, 9, 13, 10, 12 };
    private static final double[] SWAY_SECONDS = { 23, 29, 19, 26, 31 };
    /** Seconds each takes to turn once, the other way round where negative. */
    private static final double[] TURN_SECONDS = { 170, -130, 210, 140, -190 };

    private AdriftPlaces()
    {
    }

    static float scale(OculusFootprint footprint)
    {
        return Math.clamp(Math.min(footprint.width(), footprint.depth()) / LAID_FOR, LEAST, MOST);
    }

    static float radius(WorldSize size)
    {
        return switch (size)
        {
            case SMALL -> 0.22F;
            case MIDDLING -> 0.30F;
            case GRAND -> 0.40F;
        };
    }

    /** How brightly a world's day shines, by which the strong are told from the weak beside their size. */
    static float brightness(WorldSize size)
    {
        return switch (size)
        {
            case SMALL -> 0.45F;
            case MIDDLING -> 0.75F;
            case GRAND -> 1;
        };
    }

    static Vec3 at(OculusFootprint footprint, int place, double seconds)
    {
        var laid = PLACES[place];
        float scale = scale(footprint);
        double bob = Math.sin(seconds / BOB_SECONDS[place] * 2 * Math.PI + place);
        double sway = seconds / SWAY_SECONDS[place] * 2 * Math.PI + place * 2;
        return new Vec3(footprint.width() / 2.0 + laid[0] * Math.max(footprint.width() / LAID_FOR, scale) + Math.cos(sway) * SWAY * scale,
                (laid[1] + bob * BOB) * scale,
                footprint.depth() / 2.0 + laid[2] * Math.max(footprint.depth() / LAID_FOR, scale) + Math.sin(sway) * SWAY * scale);
    }

    static double turn(int place, double seconds)
    {
        return 0.5 + place * 1.3 + seconds / TURN_SECONDS[place] * 2 * Math.PI;
    }
}
