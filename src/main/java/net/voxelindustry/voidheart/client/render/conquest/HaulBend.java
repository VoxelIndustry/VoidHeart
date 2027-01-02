package net.voxelindustry.voidheart.client.render.conquest;

import net.voxelindustry.voidheart.common.content.conquest.world.WorldPlan;
import org.joml.Vector3f;

/**
 * How a land folds up into a ball round its middle as it is hauled, its farthest cells whichever way they lie meeting at the top. {@code war_table.glsl}
 * bends what the graphics card draws by the same rule, so change both together. Pure and unit tested.
 */
final class HaulBend
{
    static final int WAYS = 64;

    private static final int   DEGREES = 360, BLUR = 6, SPREAD = 2;
    private static final float PAST_EDGE = 0.5F, FLAT_TO = 0.25F, SQUASHED = 0.55F, FARTHEST = 1.03F;
    /** How much sooner some sides fold than others while it is half folded. */
    private static final float UNEVEN = 0.16F;

    final float   middleX, middleZ, mean;
    /** How far its edge lies that way, all round. */
    final float[] reach = new float[WAYS];

    HaulBend(WorldPlan plan)
    {
        double sumX = 0;
        double sumZ = 0;
        int cells = 0;
        for (int z = 0; z < plan.span(); z++)
            for (int x = 0; x < plan.span(); x++)
                if (plan.owner(x, z) != WorldPlan.OUTSIDE)
                {
                    sumX += x + 0.5;
                    sumZ += z + 0.5;
                    cells++;
                }
        middleX = (float) (sumX / cells);
        middleZ = (float) (sumZ / cells);
        var far = new double[DEGREES];
        for (int z = 0; z < plan.span(); z++)
            for (int x = 0; x < plan.span(); x++)
                if (plan.owner(x, z) != WorldPlan.OUTSIDE)
                {
                    double away = Math.hypot(x + 0.5 - middleX, z + 0.5 - middleZ);
                    int way = (int) Math.round(Math.toDegrees(Math.atan2(z + 0.5 - middleZ, x + 0.5 - middleX)));
                    for (int beside = -SPREAD; beside <= SPREAD; beside++)
                        far[Math.floorMod(way + beside, DEGREES)] = Math.max(far[Math.floorMod(way + beside, DEGREES)], away);
                }
        double sum = 0;
        for (int way = 0; way < WAYS; way++)
        {
            int degree = way * DEGREES / WAYS;
            double near = 0;
            for (int beside = -BLUR; beside <= BLUR; beside++)
                near += far[Math.floorMod(degree + beside, DEGREES)];
            reach[way] = (float) Math.max(far[degree], near / (2 * BLUR + 1)) + PAST_EDGE;
            sum += reach[way];
        }
        mean = (float) (sum / WAYS);
    }

    float reach(float aside, float along)
    {
        double way = Math.atan2(along, aside) / (2 * Math.PI) * WAYS;
        double from = Math.floor(way);
        float one = reach[Math.floorMod((int) from, WAYS)];
        float other = reach[Math.floorMod((int) from + 1, WAYS)];
        return one + (other - one) * (float) (way - from);
    }

    /** Where a point of the flat land lies once bent so far and lifted so high. */
    Vector3f at(float x, float y, float z, float bent, float lift)
    {
        if (bent <= 0.0005F)
            return new Vector3f(x, y, z);
        float aside = x - middleX;
        float along = z - middleZ;
        float away = (float) Math.sqrt(aside * aside + along * along);
        float outX = away < 0.001F ? 1 : aside / away;
        float outZ = away < 0.001F ? 0 : along / away;
        float way = (float) Math.atan2(along, aside);
        float here = bent * (1 + UNEVEN * 4 * bent * (1 - bent) * (float) Math.sin(3 * way + 1.3));
        float ball = mean / ((float) Math.PI * bent);
        float turned = (float) Math.PI * here * Math.min(FARTHEST, away / reach(aside, along));
        float inward = ball - (y > 0 ? y * (1 - SQUASHED * bent) : y);
        float flat = bent < FLAT_TO ? (1 - bent / FLAT_TO) * (1 - bent / FLAT_TO) : 0;
        float out = (float) Math.sin(turned) * inward * (1 - flat) + away * flat;
        return new Vector3f(middleX + outX * out, lift + ball - (float) Math.cos(turned) * inward, middleZ + outZ * out);
    }

    /** The middle of the ball it makes. */
    Vector3f heart(float bent, float lift)
    {
        return new Vector3f(middleX, lift + mean / ((float) Math.PI * Math.max(0.05F, bent)), middleZ);
    }
}
