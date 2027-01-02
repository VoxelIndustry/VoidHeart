package net.voxelindustry.voidheart.client.render.conquest.factory;

import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.client.render.conquest.factory.Limb.Reach;
import org.jspecify.annotations.Nullable;
import org.joml.Vector3f;

/**
 * What a station's three arms do over the beats a part takes: the back one fetches it from its mould and holds it on the body, where one of the front ones sews it
 * on while the other holds the body still. In blocks from the middle of the station's floor, its front to the south.
 */
final class ArmWork
{
    enum Arm
    {
        BACK(-0.906F, -0.844F, 1.35F, 1.25F, new Vector3f(-0.8F, 1, -0.5F), new Reach(new Vector3f(-0.35F, 1.75F, -0.95F), new Vector3f(0.35F, -0.9F, 0.1F), 0.2F)),
        WEST(-1.156F, 1.156F, 1.15F, 1, new Vector3f(-0.8F, 1, 0.5F), new Reach(new Vector3f(-0.72F, 1.45F, 0.98F), new Vector3f(0.3F, -0.9F, -0.2F), 0.2F)),
        EAST(1.156F, 1.156F, 1.15F, 1, new Vector3f(0.8F, 1, 0.5F), new Reach(new Vector3f(0.78F, 1.55F, 0.94F), new Vector3f(-0.3F, -0.9F, -0.2F), 0.2F));

        final Limb  limb;
        final Reach rest;

        Arm(float x, float z, float upper, float lower, Vector3f elbowOut, Reach rest)
        {
            limb = new Limb(new Vector3f(x, SHOULDER, z), upper, lower, elbowOut);
            this.rest = rest;
        }
    }

    /** What there is to reach for: the part is shown beside the body before it goes on at the seam, and the skin is how far toward the front the hide lies. */
    record Work(int number, Vector3f mould, Vector3f shown, Vector3f seamBehind, Vector3f seam, Vector3f westHold, Vector3f eastHold, float skin)
    {
    }

    private static final float SHOULDER = 1.125F;

    static final int FETCH = 1, PULL = 2, SET = 3, SEW = 4, BACK_RESTS = 17, FRONT_RESTS = 18;
    private static final float DRAWN = 0.34F, STRAY = 0.13F;
    private static final int   SHIFT_EVERY = 5;
    private static final float ARC = 0.18F, OVER = 0.3F, BEHIND = -0.12F;

    private ArmWork()
    {
    }

    static Reach at(Arm arm, @Nullable Work work, int beat)
    {
        if (work == null || beat < FETCH || beat >= (arm == Arm.BACK ? BACK_RESTS : FRONT_RESTS))
            return arm.rest;
        if (arm == Arm.BACK)
            return switch (beat)
            {
                case FETCH -> new Reach(work.mould, new Vector3f(0.15F, 0.1F, -1).normalize(), 0.1F);
                case PULL -> new Reach(work.shown, new Vector3f(0.25F, 0.35F, 0.9F).normalize(), 0.85F);
                default -> new Reach(work.seamBehind, toward(arm, work.seamBehind), 0.7F);
            };
        boolean west = arm == Arm.WEST;
        if (beat < SEW || sews(work) != arm)
        {
            int shift = Math.max(0, beat - SEW) / SHIFT_EVERY + (west ? 0 : 40);
            var hold = stray(west ? work.westHold : work.eastHold, work.number, shift, STRAY * 0.6F);
            return new Reach(hold, toward(arm, hold), 0.8F);
        }
        var stitch = stray(work.seam, work.number, 80 + beat / 2, STRAY);
        stitch.z = Math.max(stitch.z, work.skin);
        var way = toward(arm, stitch);
        return new Reach(beat % 2 == 0 ? stitch : stitch.sub(way.x * DRAWN, way.y * DRAWN - 0.08F, way.z * DRAWN), way, 1);
    }

    /** The front arm nearer the seam, which sews while the other holds. */
    static Arm sews(Work work)
    {
        return work.seam.x < 0 ? Arm.WEST : Arm.EAST;
    }

    /** An arm on its way from what it did last beat to what it does now, a tick or two after the drum. */
    static Reach moving(Arm arm, Reach from, Reach to, float since)
    {
        return Limb.moving(from, to, since - late(arm), ARC, arm == Arm.BACK ? BEHIND : OVER);
    }

    static float late(Arm arm)
    {
        return switch (arm)
        {
            case BACK -> 0.5F;
            case WEST -> 1.6F;
            case EAST -> 2.4F;
        };
    }

    /** Whether the part of a beat's work is on the body yet, for whoever draws it there or in the fingers. */
    static boolean set(int beat, float since)
    {
        return beat > SET || beat == SET && since >= late(Arm.BACK) + Beat.STRIKE * 0.8F;
    }

    static boolean carried(int beat, float since)
    {
        return beat == PULL && since > late(Arm.BACK) || beat == SET && !set(beat, since);
    }

    private static Vector3f toward(Arm arm, Vector3f at)
    {
        var way = new Vector3f(at).sub(arm.limb.shoulder()).normalize();
        return way.mul(0.6F).add(0, 0, arm == Arm.BACK ? 0.7F : -0.7F).normalize();
    }

    private static Vector3f stray(Vector3f at, int number, int of, float far)
    {
        return new Vector3f(at).add((Beat.noise(number, of) * 2 - 1) * far, (Beat.noise(number, of + 200) * 2 - 1) * far, 0);
    }
}
