package net.voxelindustry.voidheart.client.render.conquest.portal;

import net.voxelindustry.voidheart.common.content.conquest.haul.HaulBalance;
import net.voxelindustry.voidheart.common.content.conquest.haul.HaulFold;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * The way each chain runs from a portal's frame out to the land beyond it and up with it as it folds, and how its end hangs there once that land is gone.
 */
final class FarChain
{
    static final int CHAINS = 4;

    private static final int       STEPS = 30;
    /** What each grips, two from the frame's upper corners and two from lower down its sides. */
    private static final float[][] GRIPS = { { -11, -38 }, { 13, -41 }, { -19, -31 }, { 21, -33 } };
    private static final float     IN = 0.32F, PAST = 0.2F, LOWER = 2.6F, OVER_GROUND = 0.5F, FOLDING = 0.02F;
    private static final float     ARCS = 0.2F, HANGS = 0.05F, SAGS = 0.008F;
    private static final float     LEFT = 2.4F, FALLS_IN = 0.8F, SWAYS = 0.16F;

    private FarChain()
    {
    }

    interface Ground
    {
        int height(double x, double z);
    }

    static Vector3f from(int chain, float half, float tall)
    {
        float side = chain % 2 == 0 ? -1 : 1;
        return new Vector3f(side * (half - IN), chain < 2 ? tall - IN : Math.min(LOWER, tall * 0.55F), -PAST);
    }

    /** @return the points it goes by, as far as it has been thrown */
    static List<Vector3f> path(int chain, double seconds, FarFold fold, float half, float tall, Ground ground)
    {
        var from = from(chain, half, tall);
        if (fold.gone())
            return hanging(from, chain, seconds - HaulBalance.SECONDS - HaulFold.GIVES);
        float[] grips = GRIPS[chain];
        var to = fold.at(grips[0], ground.height(grips[0], grips[1]) + OVER_GROUND, grips[1]);
        float thrown = (float) HaulFold.thrown(seconds, chain), length = from.distance(to);
        float sags = length * (SAGS + HANGS * (float) HaulFold.slack(seconds)) * thrown, arcs = length * ARCS * (1 - thrown);
        var path = new ArrayList<Vector3f>();
        for (int step = 0; step <= STEPS; step++)
        {
            float share = step / (float) STEPS, over = (float) Math.sin(Math.PI * share);
            var at = new Vector3f(from).lerp(to, share * thrown).add(0, over * (arcs - sags), 0);
            // While the land lies flat it rests on whatever it is thrown over
            if (fold.bent() < FOLDING)
                at.y = Math.max(at.y, Math.min(from.y, ground.height(at.x, at.z) + OVER_GROUND));
            path.add(at);
        }
        return path;
    }

    private static List<Vector3f> hanging(Vector3f from, int chain, double since)
    {
        float fell = (float) Math.clamp(since / FALLS_IN, 0, 1), dies = (float) Math.exp(-since * 0.35);
        float swings = (float) Math.sin(since * 2.1 + chain * 1.7) * (SWAYS * 0.25F + SWAYS * 3 * dies);
        var path = new ArrayList<Vector3f>();
        for (int step = 0; step <= 6; step++)
        {
            float gone = LEFT * step / 6, bows = gone / LEFT;
            var down = new Vector3f(from).add(swings * bows * bows, -gone, -swings * bows * 0.6F);
            path.add(new Vector3f(from).add(0, 0, -gone).lerp(down, fell * fell));
        }
        return path;
    }
}
