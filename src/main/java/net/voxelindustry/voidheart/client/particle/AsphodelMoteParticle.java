package net.voxelindustry.voidheart.client.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;

/**
 * A faint mote let go by an asphodel, palest green going to white as it climbs. It rises slowly with a lazy sway, fading in off the flower and
 * out again a block or two above it, never popping.
 */
public class AsphodelMoteParticle extends SingleQuadParticle
{
    private static final float[] FROM = { 0.78F, 0.95F, 0.86F };
    private static final float[] TO   = { 0.95F, 0.97F, 1.0F };
    private static final float MIN_SIZE = 0.03F;
    private static final float SIZE_SPREAD = 0.03F;
    private static final float MAX_ALPHA = 0.55F;
    private static final float FADE = 0.3F;
    private static final int LIFETIME = 80;
    private static final int LIFETIME_SPREAD = 50;
    private static final double DRAG = 0.985;
    private static final double SWAY = 0.0012;
    private static final float SWAY_RATE = 0.06F;

    private final float swayPhase;

    public AsphodelMoteParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd, TextureAtlasSprite sprite)
    {
        super(level, x, y, z, sprite);
        lifetime = LIFETIME + random.nextInt(LIFETIME_SPREAD);
        this.xd = xd;
        this.yd = yd;
        this.zd = zd;
        gravity = 0;
        hasPhysics = false;
        quadSize = MIN_SIZE + random.nextFloat() * SIZE_SPREAD;
        swayPhase = random.nextFloat() * Mth.TWO_PI;
        alpha = 0;
        setColor(FROM[0], FROM[1], FROM[2]);
    }

    @Override
    public void tick()
    {
        xo = x;
        yo = y;
        zo = z;
        if (age++ >= lifetime)
        {
            remove();
            return;
        }

        float progress = age / (float) lifetime;
        xd = xd * DRAG + Mth.cos(swayPhase + age * SWAY_RATE) * SWAY;
        zd = zd * DRAG + Mth.sin(swayPhase + age * SWAY_RATE) * SWAY;
        yd *= DRAG;
        move(xd, yd, zd);
        alpha = MAX_ALPHA * Math.min(1, Math.min(progress, 1 - progress) / FADE);
        setColor(Mth.lerp(progress, FROM[0], TO[0]), Mth.lerp(progress, FROM[1], TO[1]), Mth.lerp(progress, FROM[2], TO[2]));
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
