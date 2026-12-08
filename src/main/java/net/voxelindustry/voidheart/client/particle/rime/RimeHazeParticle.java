package net.voxelindustry.voidheart.client.particle.rime;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;

/**
 * The fine snow a gust carries, as a large faint puff drifting slower than the streaks. Together they thicken the stream enough to blur what lies beyond it,
 * and they linger a moment after the gust has dropped.
 */
public class RimeHazeParticle extends SingleQuadParticle
{
    private static final float START_SIZE = 0.7F;
    private static final float END_SIZE = 1.9F;
    private static final float SIZE_SPREAD = 0.3F;
    private static final float DRAG = 0.95F;
    private static final double SINK = 0.002;
    private static final int MIN_LIFETIME = 34;
    private static final int LIFETIME_SPREAD = 14;
    private static final float PEAK_ALPHA = 0.26F;
    private static final float FADE_IN = 0.2F;
    private static final float FADE_OUT_FROM = 0.5F;
    private static final float SPIN = 0.02F;

    private final float startSize;
    private final float endSize;
    private final float spin;

    public RimeHazeParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd, TextureAtlasSprite sprite)
    {
        super(level, x, y, z, sprite);
        this.xd = xd;
        this.yd = yd;
        this.zd = zd;
        hasPhysics = false;
        lifetime = MIN_LIFETIME + random.nextInt(LIFETIME_SPREAD);
        startSize = START_SIZE + random.nextFloat() * SIZE_SPREAD;
        endSize = END_SIZE + random.nextFloat() * SIZE_SPREAD;
        quadSize = startSize;
        spin = (random.nextFloat() - 0.5F) * SPIN;
        roll = random.nextFloat() * Mth.TWO_PI;
        oRoll = roll;
        alpha = 0;
    }

    @Override
    public void tick()
    {
        xo = x;
        yo = y;
        zo = z;
        oRoll = roll;
        if (age++ >= lifetime)
        {
            remove();
            return;
        }

        float progress = age / (float) lifetime;
        xd *= DRAG;
        yd = yd * DRAG - SINK;
        zd *= DRAG;
        move(xd, yd, zd);
        roll += spin;
        quadSize = Mth.lerp(1 - (1 - progress) * (1 - progress), startSize, endSize);
        alpha = PEAK_ALPHA * Math.min(1, progress / FADE_IN);
        if (progress > FADE_OUT_FROM)
            alpha *= 1 - (progress - FADE_OUT_FROM) / (1 - FADE_OUT_FROM);
    }

    @Override
    protected Layer getLayer()
    {
        return Layer.TRANSLUCENT;
    }

    @Override
    protected int getLightCoords(float partialTick)
    {
        return LightCoordsUtil.FULL_BRIGHT;
    }
}
