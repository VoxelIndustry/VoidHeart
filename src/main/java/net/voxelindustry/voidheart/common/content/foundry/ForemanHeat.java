package net.voxelindustry.voidheart.common.content.foundry;

/**
 * The Foreman's rules, apart from the entity so they can be worked out without a game: the heat it gathers by fighting and the blows it lands, the stage
 * that heat shows as, the vent it is forced into at the top of it, and where around it the vent's steam and an opened front lie.
 * <p>
 * Heat runs from 0 to {@link #MAX}. Cold swings are slow; hot ones come faster and set what they hit alight; white ones are faster still, and at
 * {@link #MAX} it must vent: it stands still for {@link #VENT_TICKS} with its chest plates open, steam jetting from its flanks and its firebox bare to
 * whoever stands before it, then shuts them, cold again. A drop press striking it forces a vent at any heat.
 */
public final class ForemanHeat
{
    public enum Stage
    {
        COLD,
        HOT,
        WHITE
    }

    public static final float MAX = 100;
    public static final float HOT_FROM = 40;
    public static final float WHITE_FROM = 80;
    /** What a blow that lands adds, so five landed blows take it from cold to a vent. */
    public static final float PER_BLOW = 20;
    /** What each tick of fighting adds: a fight it lands nothing in still brings it to a vent in under a minute. */
    public static final float PER_FIGHTING_TICK = 0.1F;
    /** What each tick out of a fight takes away. */
    public static final float COOLING_PER_TICK = 0.05F;

    public static final int VENT_OPEN_TICKS = 4;
    public static final int VENT_HOLD_TICKS = 52;
    public static final int VENT_CLOSE_TICKS = 4;
    public static final int VENT_TICKS = VENT_OPEN_TICKS + VENT_HOLD_TICKS + VENT_CLOSE_TICKS;
    /** Its plates must be at least this far open for a blow from the front to find the firebox. */
    public static final float OPEN_ENOUGH = 0.5F;
    public static final float FRONT_DAMAGE_FACTOR = 2;
    /** Half the angle in front of it, in degrees, from which a blow finds its open firebox. */
    public static final float FRONT_HALF_ANGLE = 60;

    /** The steam jets from its flanks: how far out to each side it reaches past its body, and how far ahead and behind it spreads. */
    public static final double STEAM_FROM = 0.5;
    public static final double STEAM_REACH = 3.0;
    public static final double STEAM_SPREAD = 1.0;
    public static final float STEAM_DAMAGE = 2;
    public static final int STEAM_EVERY_TICKS = 10;
    public static final double STEAM_PUSH = 0.35;

    public static final int PLATES = 3;
    public static final double ARMOR_BARE = 3;
    public static final double ARMOR_PER_PLATE = 3;

    /** By stage: the ticks a hammer blow is wound up for before it falls, the ticks it rests after one, and the seconds a hit burns for. */
    private static final int[] WINDUP_TICKS = { 14, 10, 8 };
    private static final int[] REST_TICKS = { 30, 20, 12 };
    private static final int[] BURN_SECONDS = { 0, 3, 5 };

    /** The colour its seams glow at each stage's start, and at the top: deep red, the Foundry's orange, yellow-white. */
    public static final int COLD_GLOW = 0x8A2A12;
    public static final int HOT_GLOW = 0xF08A3C;
    public static final int WHITE_GLOW = 0xFFF2C0;
    /** How bright its seams are cold, as a share of full, so a cold Foreman still shows dim red slits. */
    public static final float COLD_BRIGHTNESS = 0.45F;

    private ForemanHeat()
    {
    }

    public static Stage stage(float heat)
    {
        if (heat >= WHITE_FROM)
            return Stage.WHITE;
        return heat >= HOT_FROM ? Stage.HOT : Stage.COLD;
    }

    /**
     * The heat after a tick: rising while it fights, falling while it doesn't, held while it vents.
     */
    public static float afterTick(float heat, boolean fighting, boolean venting)
    {
        if (venting)
            return heat;
        return fighting ? Math.min(MAX, heat + PER_FIGHTING_TICK) : Math.max(0, heat - COOLING_PER_TICK);
    }

    public static float afterBlow(float heat)
    {
        return Math.min(MAX, heat + PER_BLOW);
    }

    public static boolean mustVent(float heat)
    {
        return heat >= MAX;
    }

    public static int windupTicks(Stage stage)
    {
        return WINDUP_TICKS[stage.ordinal()];
    }

    public static int restTicks(Stage stage)
    {
        return REST_TICKS[stage.ordinal()];
    }

    public static int burnSeconds(Stage stage)
    {
        return BURN_SECONDS[stage.ordinal()];
    }

    public static double armor(int plates)
    {
        return ARMOR_BARE + ARMOR_PER_PLATE * Math.clamp(plates, 0, PLATES);
    }

    /**
     * How far open its chest plates stand, from 0 shut to 1 wide.
     *
     * @param ventTicks ticks into the vent, with the partial tick for drawing; 0 or less when it isn't venting
     */
    public static float plateOpening(float ventTicks)
    {
        if (ventTicks <= 0 || ventTicks >= VENT_TICKS)
            return 0;
        if (ventTicks < VENT_OPEN_TICKS)
            return ventTicks / VENT_OPEN_TICKS;
        float closing = ventTicks - VENT_OPEN_TICKS - VENT_HOLD_TICKS;
        return closing <= 0 ? 1 : 1 - closing / VENT_CLOSE_TICKS;
    }

    /**
     * Whether a point lies before it, within {@link #FRONT_HALF_ANGLE} of the way it faces.
     *
     * @param yaw the way it faces, in Minecraft's degrees
     * @param dx  from it to the point along x
     * @param dz  from it to the point along z
     */
    public static boolean isFront(float yaw, double dx, double dz)
    {
        double length = Math.sqrt(dx * dx + dz * dz);
        if (length < 1.0E-6)
            return true;
        double ahead = forward(yaw, dx, dz) / length;
        return ahead >= Math.cos(Math.toRadians(FRONT_HALF_ANGLE));
    }

    /**
     * Whether a point lies in the steam jetting from its flanks while it vents: out to either side, but neither far ahead nor behind.
     */
    public static boolean inSteam(float yaw, double dx, double dz)
    {
        double side = Math.abs(sideways(yaw, dx, dz));
        return side >= STEAM_FROM && side <= STEAM_FROM + STEAM_REACH && Math.abs(forward(yaw, dx, dz)) <= STEAM_SPREAD;
    }

    /**
     * Which flank a point lies off, +1 along {@code (cos yaw, sin yaw)} and -1 the other way, so steam pushes it further out along {@link #flank}.
     */
    public static int side(float yaw, double dx, double dz)
    {
        return sideways(yaw, dx, dz) >= 0 ? 1 : -1;
    }

    /**
     * The way out of its flank on the given side, as x and z.
     */
    public static double[] flank(float yaw, int side)
    {
        double radians = Math.toRadians(yaw);
        return new double[] { Math.cos(radians) * side, Math.sin(radians) * side };
    }

    private static double forward(float yaw, double dx, double dz)
    {
        double radians = Math.toRadians(yaw);
        return -Math.sin(radians) * dx + Math.cos(radians) * dz;
    }

    private static double sideways(float yaw, double dx, double dz)
    {
        double radians = Math.toRadians(yaw);
        return Math.cos(radians) * dx + Math.sin(radians) * dz;
    }

    /**
     * The colour its seams glow at this heat, already scaled by how bright they burn: dim red cold, through the Foundry's orange, to yellow-white at the top.
     */
    public static int glow(float heat)
    {
        float t = Math.clamp(heat / MAX, 0, 1);
        int color;
        if (heat < HOT_FROM)
            color = lerp(COLD_GLOW, HOT_GLOW, heat / HOT_FROM * 0.35F);
        else if (heat < WHITE_FROM)
            color = lerp(COLD_GLOW, HOT_GLOW, 0.35F + 0.65F * (heat - HOT_FROM) / (WHITE_FROM - HOT_FROM));
        else
            color = lerp(HOT_GLOW, WHITE_GLOW, (heat - WHITE_FROM) / (MAX - WHITE_FROM));
        return scale(color, COLD_BRIGHTNESS + (1 - COLD_BRIGHTNESS) * Math.min(1, t * 1.25F));
    }

    static int lerp(int from, int to, float t)
    {
        t = Math.clamp(t, 0, 1);
        int r = Math.round(((from >> 16) & 0xFF) + (((to >> 16) & 0xFF) - ((from >> 16) & 0xFF)) * t);
        int g = Math.round(((from >> 8) & 0xFF) + (((to >> 8) & 0xFF) - ((from >> 8) & 0xFF)) * t);
        int b = Math.round((from & 0xFF) + ((to & 0xFF) - (from & 0xFF)) * t);
        return r << 16 | g << 8 | b;
    }

    static int scale(int color, float brightness)
    {
        int r = Math.round(((color >> 16) & 0xFF) * brightness);
        int g = Math.round(((color >> 8) & 0xFF) * brightness);
        int b = Math.round((color & 0xFF) * brightness);
        return Math.min(255, r) << 16 | Math.min(255, g) << 8 | Math.min(255, b);
    }
}
