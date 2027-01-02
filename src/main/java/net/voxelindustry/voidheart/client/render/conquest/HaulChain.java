package net.voxelindustry.voidheart.client.render.conquest;

import net.voxelindustry.voidheart.common.content.conquest.haul.HaulBalance;
import net.voxelindustry.voidheart.common.content.conquest.haul.HaulFold;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/** The way each chain runs from its ring at a table's border to the land and on under it, in the land's cells. Pure and unit tested. */
final class HaulChain
{
    static final int CHAINS = 8;

    private static final int   STEPS = 40, FREE = 14;
    private static final float GRIPS_FROM = 0.35F, UNDER = 3.5F, UNDER_MORE = 5;
    private static final float SAGS = 0.05F, HANGS = 0.16F, ARCS = 0.45F;
    /** How long what is left of one is once its land is gone, how it lies, and how soon it has fallen. */
    private static final float LEFT = 26, LIES = 1.2F, SNAKES = 3, FALLS_IN = 0.7F;

    private HaulChain()
    {
    }

    static double way(int chain)
    {
        return Math.toRadians(20 + 45 * chain);
    }

    /** Where a chain's ring stands on the edge of a rectangle round a middle, half so wide and deep. */
    static Vector3f ring(int chain, float middleX, float middleZ, float halfWide, float halfDeep)
    {
        double cos = Math.cos(way(chain));
        double sin = Math.sin(way(chain));
        double out = Math.min(halfWide / Math.max(1E-6, Math.abs(cos)), halfDeep / Math.max(1E-6, Math.abs(sin)));
        return new Vector3f(middleX + (float) (cos * out), 2, middleZ + (float) (sin * out));
    }

    /** @return the points it goes by, as far along as it has been thrown */
    static List<Vector3f> path(HaulPose pose, int chain, Vector3f ring)
    {
        if (pose.given() > 0)
            return fallen(pose, chain, ring);
        return upTo(whole(pose, ring), (float) HaulFold.thrown(pose.seconds(), chain));
    }

    private static List<Vector3f> whole(HaulPose pose, Vector3f ring)
    {
        var bend = pose.bend();
        float aside = ring.x - bend.middleX;
        float along = ring.z - bend.middleZ;
        float away = (float) Math.hypot(aside, along);
        float outX = aside / away;
        float outZ = along / away;
        float reach = bend.reach(aside, along);
        var under = new Vector3f[STEPS + 1];
        for (int step = 0; step <= STEPS; step++)
        {
            float share = step / (float) STEPS;
            float out = reach * (GRIPS_FROM + (1 - GRIPS_FROM) * share);
            under[step] = pose.at(bend.middleX + outX * out, -UNDER - UNDER_MORE * (1 - share), bend.middleZ + outZ * out);
        }
        // It leaves the ball where the line to its ring only brushes it
        int leaves = STEPS;
        for (; leaves > 1; leaves--)
        {
            var step = new Vector3f(under[leaves]).sub(under[leaves - 1]);
            float ahead = step.x * outX + step.z * outZ;
            float toRing = (ring.x - under[leaves].x) * outX + (ring.z - under[leaves].z) * outZ;
            if (step.y * toRing - ahead * (ring.y - under[leaves].y) >= 0)
                break;
        }
        var path = new ArrayList<Vector3f>();
        float slack = (float) HaulFold.slack(pose.seconds());
        float length = ring.distance(under[leaves]);
        float sags = length * (SAGS * (1 - pose.bent()) + HANGS * slack);
        for (int step = 0; step <= FREE; step++)
        {
            float share = step / (float) FREE;
            var at = new Vector3f(ring).lerp(under[leaves], share);
            at.y = Math.max(Math.min(at.y, ring.y), at.y - (float) Math.sin(Math.PI * share) * sags);
            path.add(at);
        }
        for (int step = leaves - 1; step >= 0; step--)
            path.add(under[step]);
        return path;
    }

    /** While it still flies it is flung up in an arc. */
    private static List<Vector3f> upTo(List<Vector3f> path, float thrown)
    {
        if (thrown >= 1)
            return path;
        float length = length(path) * thrown;
        var flung = new ArrayList<Vector3f>();
        float gone = 0;
        for (int index = 0; index < path.size() && gone <= length; index++)
        {
            var at = new Vector3f(path.get(index));
            at.y += (float) Math.sin(Math.PI * Math.min(1, gone / Math.max(1, length))) * length * ARCS * (1 - thrown);
            flung.add(at);
            if (index + 1 < path.size())
                gone += path.get(index).distance(path.get(index + 1));
        }
        return flung;
    }

    private static List<Vector3f> fallen(HaulPose pose, int chain, Vector3f ring)
    {
        var held = new HaulPose(pose.bend(), pose.seconds(), pose.bent(), pose.lift(), pose.cracked(), 0);
        var taut = whole(held, ring);
        float fell = Math.clamp((pose.seconds() - HaulBalance.SECONDS) / FALLS_IN, 0, 1);
        float inX = -(float) Math.cos(way(chain));
        float inZ = -(float) Math.sin(way(chain));
        var path = new ArrayList<Vector3f>();
        for (int step = 0; step <= FREE; step++)
        {
            float gone = LEFT * step / FREE;
            float snakes = (float) Math.sin(gone * 0.38F + chain) * SNAKES * Math.min(1, gone / 5);
            var lies = new Vector3f(ring.x + inX * gone - inZ * snakes, Math.max(LIES, ring.y - gone), ring.z + inZ * gone + inX * snakes);
            path.add(along(taut, gone).lerp(lies, fell * fell));
        }
        return path;
    }

    static float length(List<Vector3f> path)
    {
        float length = 0;
        for (int index = 1; index < path.size(); index++)
            length += path.get(index - 1).distance(path.get(index));
        return length;
    }

    private static Vector3f along(List<Vector3f> path, float gone)
    {
        for (int index = 1; index < path.size(); index++)
        {
            float step = path.get(index - 1).distance(path.get(index));
            if (gone <= step)
                return new Vector3f(path.get(index - 1)).lerp(path.get(index), step <= 0 ? 0 : gone / step);
            gone -= step;
        }
        return new Vector3f(path.getLast());
    }
}
