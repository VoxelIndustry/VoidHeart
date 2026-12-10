package net.voxelindustry.voidheart.client.render.daedalus;

/**
 * The shape the Writhing's wall takes around a creature against it, as a height off the wall's face and a drift of its texture at each point of
 * it, measured from the creature's middle across the face and up it.
 * <p>
 * While the contact builds, the face swells behind and around the creature and its texture runs in rings toward it. Once it swallows, the swell
 * becomes a fold: a mouth the creature's size stays flat behind it, and around the mouth the wall stands out a little past the creature's middle,
 * so its back half is inside the fold, before sinking back into the face over a skirt, its texture drawn in toward the mouth. Each blow on the wall
 * slackens the fold a little, and letting go sinks it all back. Pure, so the shape is unit tested.
 */
public final class WrithingFoldShape
{
    /** How much wider and taller than the creature the fold's mouth is. */
    public static final double MARGIN        = 0.03;
    /** How wide the fold's lip stands at full height around the mouth. */
    public static final double LIP           = 0.22;
    /** How far past the lip the fold sinks back into the face. */
    public static final double SKIRT         = 0.6;
    /** How far past the creature's middle the lip stands, as a share of the middle's distance off the face. */
    public static final double OVER          = 1.15;
    public static final double ROUNDING      = 0.18;
    public static final double RIPPLE_HEIGHT = 0.2;
    /** Radians per block across the rings of the ripple, and per tick of their run inward. */
    public static final double RIPPLE_WAVES  = 9;
    public static final double RIPPLE_SPEED  = 0.45;
    public static final double BREATH        = 0.07;
    public static final double BREATH_SPEED  = 0.12;
    /** How much of the fold's height each blow takes away. */
    public static final double LOOSEN        = 0.15;
    /** How many texels the ripple's rings shift the texture at most, and how many the fold draws it in. */
    public static final double FLOW_TEXELS   = 2;
    public static final double PULL_TEXELS   = 2.5;
    /** How far in from the edge of its reach the shape fades into the face it covers. */
    public static final double EDGE          = 0.3;
    /** How much of a rise or a fold the shape needs before it shows at all, so a barely begun ripple leaves the face as it was. */
    public static final double PRESENCE      = 0.25;
    /** How far the mouth's edge rises over, so the fold's inner wall isn't a sheer drop. */
    private static final double MOUTH_RISE   = 0.08;
    private static final double SLOPE_STEP   = 1.0E-3;

    /**
     * What the wall is doing to the creature now.
     *
     * @param halfWide how far the creature reaches across the face from its middle
     * @param halfTall how far up and down it reaches from its middle
     * @param depth    how far its middle stands off the face
     * @param ripple   how far the ripple has risen, from 0 to 1
     * @param fold     how far the fold has closed, from 0 to 1
     * @param settle   how far the whole has sunk back, from 0 to 1
     * @param strikes  blows the wall has taken
     * @param time     ticks, for the rings and the breathing
     */
    public record Params(double halfWide, double halfTall, double depth, double ripple, double fold, double settle, int strikes, double time)
    {
    }

    private WrithingFoldShape()
    {
    }

    /** How far from the creature's middle the shape reaches across the face. */
    public static double reachAcross(double halfWide)
    {
        return halfWide + MARGIN + LIP + SKIRT;
    }

    /** How far from the creature's middle the shape reaches up and down the face. */
    public static double reachUp(double halfTall)
    {
        return halfTall + MARGIN + LIP + SKIRT;
    }

    public static double height(double across, double up, Params params)
    {
        double mouth = mouthOf(across, up, params);
        double outside = Math.max(mouth, 0);

        double rings = 0.7 + 0.3 * Math.sin(RIPPLE_WAVES * outside + RIPPLE_SPEED * params.time());
        double ripple = RIPPLE_HEIGHT * params.ripple() * (1 - smooth(0, LIP + SKIRT, outside)) * rings;

        double reach = params.depth() * OVER * Math.max(0, 1 - LOOSEN * params.strikes()) * (1 + BREATH * Math.sin(BREATH_SPEED * params.time()));
        double fold = reach * lip(mouth);

        double shape = ripple + (fold - ripple) * params.fold();
        return Math.max(0, shape * (1 - smooth(0, 1, params.settle())));
    }

    /**
     * How many texels the face's texture drifts here, outward from the mouth when positive: the ripple's rings run in toward the creature, and the
     * fold draws the face in around its lip.
     */
    public static double flow(double across, double up, Params params)
    {
        double mouth = mouthOf(across, up, params);
        double outside = Math.max(mouth, 0);
        double rings = Math.sin(RIPPLE_WAVES * outside + RIPPLE_SPEED * params.time());
        double ripple = FLOW_TEXELS * params.ripple() * (1 - smooth(0, LIP + SKIRT, outside)) * rings;
        double pull = -PULL_TEXELS * Math.max(0, 1 - LOOSEN * params.strikes()) * lip(mouth);
        double shape = ripple + (pull - ripple) * params.fold();
        return shape * (1 - smooth(0, 1, params.settle()));
    }

    /** The way out of the mouth here, across and up the face, as a unit vector; nothing at its very middle. */
    public static double[] outward(double across, double up, Params params)
    {
        double slopeAcross = mouthOf(across + SLOPE_STEP, up, params) - mouthOf(across - SLOPE_STEP, up, params);
        double slopeUp = mouthOf(across, up + SLOPE_STEP, params) - mouthOf(across, up - SLOPE_STEP, params);
        double length = Math.hypot(slopeAcross, slopeUp);
        return length < 1.0E-9 ? new double[]{0, 0} : new double[]{slopeAcross / length, slopeUp / length};
    }

    /** How opaque the shape is here: whole within its reach, fading over its edge, and only once it has risen or folded enough to show. */
    public static float alpha(double across, double up, Params params)
    {
        double outside = Math.max(mouthOf(across, up, params), 0);
        double edge = smooth(0, EDGE, LIP + SKIRT - outside);
        double presence = smooth(0, PRESENCE, Math.max(params.ripple(), params.fold()) * (1 - params.settle()));
        return (float) (edge * presence);
    }

    /** The fold's profile out from the mouth: rising over its edge, standing across the lip, sinking over the skirt. */
    private static double lip(double mouth)
    {
        return smooth(-MOUTH_RISE / 4, MOUTH_RISE, mouth) * (1 - smooth(LIP, LIP + SKIRT, mouth));
    }

    private static double mouthOf(double across, double up, Params params)
    {
        return mouth(across, up, params.halfWide() + MARGIN, params.halfTall() + MARGIN);
    }

    /** Signed distance to the mouth, a rounded box the creature's size: negative inside it. */
    static double mouth(double across, double up, double halfWide, double halfTall)
    {
        double rounding = Math.min(ROUNDING, Math.min(halfWide, halfTall));
        double qx = Math.abs(across) - (halfWide - rounding);
        double qy = Math.abs(up) - (halfTall - rounding);
        double outside = Math.hypot(Math.max(qx, 0), Math.max(qy, 0));
        double inside = Math.min(Math.max(qx, qy), 0);
        return outside + inside - rounding;
    }

    static double smooth(double from, double to, double value)
    {
        double t = Math.clamp((value - from) / (to - from), 0, 1);
        return t * t * (3 - 2 * t);
    }
}
