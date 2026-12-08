package net.voxelindustry.voidheart.client.particle.rime;

import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * A streak of wind-driven snow. Its sprite is a thin line, and the quad is turned each frame so that line lies along the way the streak moves on screen,
 * which reads as speed. It slows, wavers and drops toward the end of its run, and stops at the first wall.
 */
public class RimeGustParticle extends SingleQuadParticle
{
    private static final float SIZE = 0.32F;
    private static final float SIZE_SPREAD = 0.16F;
    private static final float DRAG = 0.965F;
    private static final float LATE_GRAVITY = 0.012F;
    private static final float LATE_FROM = 0.6F;
    private static final double WAVER = 0.012;
    private static final float WAVER_SPEED = 0.7F;
    private static final int MIN_LIFETIME = 14;
    private static final int LIFETIME_SPREAD = 8;
    private static final float ALPHA = 0.85F;
    private static final float FADE_IN = 0.1F;
    private static final float FADE_OUT_FROM = 0.7F;
    /** Below this speed on screen the streak would spin as it turns to follow, so it keeps its last angle. */
    private static final float STILL = 1.0E-4F;

    private final float waverPhase;
    private final Vector3f scratch = new Vector3f();
    private final Quaternionf inverse = new Quaternionf();
    private float angle;

    public RimeGustParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd, TextureAtlasSprite sprite)
    {
        super(level, x, y, z, sprite);
        this.xd = xd;
        this.yd = yd;
        this.zd = zd;
        hasPhysics = true;
        gravity = 0;
        lifetime = MIN_LIFETIME + random.nextInt(LIFETIME_SPREAD);
        quadSize = SIZE + random.nextFloat() * SIZE_SPREAD;
        waverPhase = random.nextFloat() * Mth.TWO_PI;
        float shade = 0.88F + random.nextFloat() * 0.12F;
        setColor(shade, shade, 1);
        alpha = 0;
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
        double waver = Mth.sin(waverPhase + age * WAVER_SPEED) * WAVER;
        // A wobble across the way it blows, on whichever horizontal axis that is not
        xd = xd * DRAG + (Math.abs(zd) > Math.abs(xd) ? waver : 0);
        zd = zd * DRAG + (Math.abs(xd) >= Math.abs(zd) ? waver : 0);
        yd = yd * DRAG + waver * 0.5 - (progress > LATE_FROM ? LATE_GRAVITY : 0);
        double wantedX = xd;
        double wantedZ = zd;
        move(xd, yd, zd);
        // A wall stops it: what it was meant to travel along the stream was cut short
        if (Math.abs(x - xo) < Math.abs(wantedX) * 0.5 && Math.abs(wantedX) > Math.abs(wantedZ)
                || Math.abs(z - zo) < Math.abs(wantedZ) * 0.5 && Math.abs(wantedZ) >= Math.abs(wantedX))
        {
            remove();
            return;
        }

        alpha = ALPHA * Math.min(1, progress / FADE_IN);
        if (progress > FADE_OUT_FROM)
            alpha *= 1 - (progress - FADE_OUT_FROM) / (1 - FADE_OUT_FROM);
    }

    @Override
    public void extract(QuadParticleRenderState state, Camera camera, float partialTickTime)
    {
        var rotation = new Quaternionf(camera.rotation());
        inverse.set(rotation).conjugate();
        inverse.transform(scratch.set((float) xd, (float) yd, (float) zd));
        if (scratch.x * scratch.x + scratch.y * scratch.y > STILL * STILL)
            angle = (float) Math.atan2(scratch.y, scratch.x);
        rotation.rotateZ(angle);
        extractRotatedQuad(state, camera, rotation, partialTickTime);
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
