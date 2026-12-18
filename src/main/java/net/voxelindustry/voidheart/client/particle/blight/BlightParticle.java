package net.voxelindustry.voidheart.client.particle.blight;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.util.LightCoordsUtil;

/**
 * The warp blights' particles, told apart by {@link Kind}: a drop of black ink thrown out, arcing down and lying where it lands, taking the world's
 * light and shrinking through smaller drops until it is gone; and a pale glint drifting a little and flaring out in a few flat steps, lit of itself.
 * Both are a texel to a block's pixel.
 */
public class BlightParticle extends SingleQuadParticle
{
    public enum Kind
    {
        INK, GLINT
    }

    /** Half the drop's sprite across, so each of its four texels is a block's pixel; how it falls and slows, and how long it lasts. */
    private static final float   INK_SIZE         = 2F / 16;
    private static final float   INK_GRAVITY      = 0.9F;
    private static final float   INK_FRICTION     = 0.92F;
    private static final int     INK_LIFETIME_MIN = 14;
    private static final int     INK_LIFETIME_MAX = 22;
    /** Its sprites, largest first: it starts at one of the largest this many and shrinks a sprite at a time through the rest. */
    private static final int     INK_SIZES        = 3;
    private static final int     INK_STARTS       = 2;
    /** Share of its life it keeps its size before it starts to shrink. */
    private static final float   INK_SHRINK_FROM  = 0.5F;

    /** Half the glint's five texels across, how it slows, how long it lasts, and how it flares and goes out. */
    private static final float   GLINT_SIZE         = 5F / 32;
    private static final float   GLINT_FRICTION     = 0.85F;
    private static final int     GLINT_LIFETIME_MIN = 8;
    private static final int     GLINT_LIFETIME_MAX = 12;
    private static final float[] GLINT_STEPS        = { 0.45F, 1, 0.7F, 0.35F };

    private static final int[] spawned = new int[Kind.values().length];

    private final Kind      kind;
    private final SpriteSet sprites;
    private final int       start;

    public BlightParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd, SpriteSet sprites, Kind kind)
    {
        super(level, x, y, z, sprites.first());
        this.kind = kind;
        this.sprites = sprites;
        this.xd = xd;
        this.yd = yd;
        this.zd = zd;
        start = kind == Kind.INK ? random.nextInt(INK_STARTS) : 0;
        switch (kind)
        {
            case INK ->
            {
                quadSize = INK_SIZE;
                gravity = INK_GRAVITY;
                friction = INK_FRICTION;
                hasPhysics = true;
                lifetime = INK_LIFETIME_MIN + random.nextInt(INK_LIFETIME_MAX - INK_LIFETIME_MIN + 1);
                setSprite(sprites.get(start, INK_SIZES - 1));
            }
            case GLINT ->
            {
                quadSize = GLINT_SIZE;
                gravity = 0;
                friction = GLINT_FRICTION;
                hasPhysics = false;
                lifetime = GLINT_LIFETIME_MIN + random.nextInt(GLINT_LIFETIME_MAX - GLINT_LIFETIME_MIN + 1);
                setSprite(sprites.get(random));
                alpha = GLINT_STEPS[0];
            }
        }
        spawned[kind.ordinal()]++;
    }

    /** How many of this kind this client has made, for tests. */
    public static int spawned(Kind kind)
    {
        return spawned[kind.ordinal()];
    }

    @Override
    public void tick()
    {
        super.tick();
        if (kind == Kind.GLINT)
        {
            alpha = GLINT_STEPS[Math.min(GLINT_STEPS.length - 1, age * GLINT_STEPS.length / Math.max(1, lifetime))];
            return;
        }
        // Kept whole, then a sprite smaller at a time over the rest of its life, each smaller sprite as long as the last, gone at its end
        float shrinking = (age / (float) lifetime - INK_SHRINK_FROM) / (1 - INK_SHRINK_FROM);
        if (shrinking <= 0)
            return;
        int smaller = INK_SIZES - 1 - start;
        int size = Math.min(INK_SIZES - 1, start + 1 + (int) (shrinking * smaller));
        setSprite(sprites.get(size, INK_SIZES - 1));
    }

    @Override
    protected Layer getLayer()
    {
        return Layer.TRANSLUCENT;
    }

    @Override
    protected int getLightCoords(float partialTick)
    {
        return kind == Kind.GLINT ? LightCoordsUtil.FULL_BRIGHT : super.getLightCoords(partialTick);
    }
}
