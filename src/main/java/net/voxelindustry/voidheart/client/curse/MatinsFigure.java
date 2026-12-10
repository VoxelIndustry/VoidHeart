package net.voxelindustry.voidheart.client.curse;

/**
 * How the figure at the foot of the bed holds itself, in its own side view: z runs from its feet toward the sleeper, y up from its feet. It stands too
 * tall for the room, stooping and bowing its head under the ceiling, then bends over the bed until its face hangs just before the sleeper's.
 * Angles are in degrees, each tilting from straight up toward the sleeper.
 */
public final class MatinsFigure
{
    public static final float LEG    = 1.45F;
    public static final float TORSO  = 1.05F;
    public static final float NECK   = 0.2F;
    public static final float HEAD_H = 0.46F;
    public static final float HEAD_D = 0.32F;
    public static final float ARM    = 1.75F;

    /** The least it stoops, even under an open sky. */
    public static final float STOOP          = 8;
    /** The most it stoops to keep its shoulders under the ceiling. */
    public static final float STOOP_MAX      = 75;
    /** The least its head hangs, from straight up, standing: it looks down at the sleeper. */
    public static final float HEAD_BOW       = 55;
    public static final float HEAD_BOW_MAX   = 160;
    /** How far under the ceiling it keeps its head and shoulders. */
    public static final float CEILING_CLEAR  = 0.06F;
    public static final float SHOULDER_CLEAR = 0.3F;
    /** The most it bends at the hips leaning in. */
    public static final float LEAN_TILT_MAX  = 115;
    /** How far its feet slide toward the bed as it leans. */
    public static final float GLIDE          = 0.35F;
    /** How far at most its feet slide back instead, when it stands too near the sleeper to fold over them. */
    public static final float GLIDE_BACK     = -0.5F;
    private static final float GLIDE_STEP    = 0.05F;
    /** How far its head may come past the sleeper's eyes, and how far over them it stays. */
    private static final float PAST_EYES     = 0.05F;
    private static final float OVER_EYES     = 0.1F;
    /** How close its face comes before the sleeper's eyes, from the middle of its head. */
    public static final float FACE_GAP       = 0.5F;
    /** How far its arms reach forward from hanging straight down, standing and leaning over. */
    public static final float ARM_HANG       = 6;
    public static final float ARM_REACH      = 62;

    private MatinsFigure()
    {
    }

    /**
     * @param hipTilt   the torso's tilt at the hips
     * @param headPitch the head's tilt, from straight up, so 90 hangs it level with its face down
     * @param glide     how far its feet have slid toward the sleeper
     * @param armReach  how far its arms reach forward from straight down
     */
    public record Pose(float hipTilt, float headPitch, float glide, float armReach)
    {
        /** The top of the neck, where the head turns: {z, y}. */
        public float[] neck()
        {
            float reach = TORSO + NECK;
            double tilt = Math.toRadians(hipTilt);
            return new float[]{glide + reach * (float) Math.sin(tilt), LEG + reach * (float) Math.cos(tilt)};
        }

        /** The middle of the head: {z, y}. */
        public float[] head()
        {
            var neck = neck();
            double pitch = Math.toRadians(headPitch);
            return new float[]{neck[0] + HEAD_H / 2 * (float) Math.sin(pitch), neck[1] + HEAD_H / 2 * (float) Math.cos(pitch)};
        }

        /** The highest point of the head. */
        public float headTop()
        {
            var neck = neck();
            double pitch = Math.toRadians(headPitch);
            float upY = (float) Math.cos(pitch);
            float forwardY = -(float) Math.sin(pitch);
            float top = Float.NEGATIVE_INFINITY;
            for (float along : new float[]{0, HEAD_H})
                for (float across : new float[]{-HEAD_D / 2, HEAD_D / 2})
                    top = Math.max(top, neck[1] + along * upY + across * forwardY);
            return top;
        }

        public float shoulderY()
        {
            return LEG + TORSO * (float) Math.cos(Math.toRadians(hipTilt));
        }
    }

    /**
     * How it stands and how far it will lean, worked out once for a bed: its pose then only depends on how far it has leant.
     *
     * @param endTilt  its tilt at the hips once leant all the way
     * @param endGlide how far its feet have slid toward the sleeper by then, back when it stands too near to fold over without
     */
    public record Plan(float standTilt, float standHead, float endTilt, float endGlide, float eyesForward, float eyesUp)
    {
        /**
         * @param lean from 0 standing to 1 face to face
         */
        public Pose pose(float lean)
        {
            if (lean <= 0)
                return new Pose(standTilt, standHead, 0, ARM_HANG);
            float ease = Math.min(lean, 1);
            ease = ease * ease * (3 - 2 * ease);
            float tilt = standTilt + (endTilt - standTilt) * ease;
            float glide = endGlide * ease;
            float face = facing(new Pose(tilt, 0, glide, 0), eyesForward, eyesUp);
            return new Pose(tilt, standHead + (face - standHead) * ease, glide, ARM_HANG + (ARM_REACH - ARM_HANG) * ease);
        }
    }

    /**
     * @param ceiling     the height of the ceiling over its feet
     * @param eyesForward how far before its feet the sleeper's eyes are
     * @param eyesUp      how high over its feet the sleeper's eyes are
     */
    public static Plan plan(float ceiling, float eyesForward, float eyesUp)
    {
        float standTilt = standTilt(ceiling);
        float bestTilt = LEAN_TILT_MAX;
        float bestGlide = GLIDE;
        float bestCost = Float.MAX_VALUE;
        for (float tilt = standTilt; tilt <= LEAN_TILT_MAX; tilt++)
        {
            // Counted in whole steps, so the last one is GLIDE_BACK exactly
            int glideSteps = Math.round((GLIDE - GLIDE_BACK) / GLIDE_STEP);
            for (int step = 0; step <= glideSteps; step++)
            {
                float glide = GLIDE - step * GLIDE_STEP;
                var body = new Pose(tilt, 0, glide, 0);
                var head = new Pose(tilt, facing(body, eyesForward, eyesUp), glide, 0).head();
                // Never past the sleeper's eyes, nor down into the bed
                if (head[0] > eyesForward + PAST_EYES || head[1] < eyesUp + OVER_EYES)
                    continue;
                float gap = (float) Math.hypot(eyesForward - head[0], eyesUp - head[1]);
                float cost = Math.abs(gap - FACE_GAP) * 4 + (GLIDE - glide) + (tilt - standTilt) * 0.002F;
                if (cost < bestCost)
                {
                    bestCost = cost;
                    bestTilt = tilt;
                    bestGlide = glide;
                }
            }
        }
        return new Plan(standTilt, standHead(standTilt, ceiling), bestTilt, bestGlide, eyesForward, eyesUp);
    }

    /**
     * Its pose a part of the way through leaning in.
     */
    public static Pose pose(float ceiling, float eyesForward, float eyesUp, float lean)
    {
        return plan(ceiling, eyesForward, eyesUp).pose(lean);
    }

    /**
     * Whether it can stand under this ceiling at all, bent as far as it goes, with its shoulders and the top of its head beneath it.
     */
    public static boolean fits(float ceiling)
    {
        float tilt = standTilt(ceiling);
        var standing = new Pose(tilt, standHead(tilt, ceiling), 0, 0);
        return standing.shoulderY() <= ceiling && standing.neck()[1] <= ceiling && standing.headTop() <= ceiling - CEILING_CLEAR;
    }

    /**
     * How far it stoops at the hips so its shoulders stay under the ceiling.
     */
    static float standTilt(float ceiling)
    {
        float shoulders = ceiling - SHOULDER_CLEAR - NECK;
        if (LEG + TORSO <= shoulders)
            return STOOP;
        float cos = Math.clamp((shoulders - LEG) / TORSO, -1F, 1F);
        return Math.clamp((float) Math.toDegrees(Math.acos(cos)), STOOP, STOOP_MAX);
    }

    /**
     * How far its head hangs, at least bowed toward the sleeper, and further until it fits under the ceiling.
     */
    static float standHead(float tilt, float ceiling)
    {
        float pitch = Math.max(HEAD_BOW, tilt + 20);
        while (pitch < HEAD_BOW_MAX && new Pose(tilt, pitch, 0, 0).headTop() > ceiling - CEILING_CLEAR)
            pitch++;
        return pitch;
    }

    /**
     * The head's tilt that turns its face straight at the sleeper's eyes from where its neck is.
     */
    static float facing(Pose body, float cameraForward, float cameraUp)
    {
        var neck = body.neck();
        return (float) Math.toDegrees(Math.atan2(neck[1] - cameraUp, cameraForward - neck[0]));
    }
}
