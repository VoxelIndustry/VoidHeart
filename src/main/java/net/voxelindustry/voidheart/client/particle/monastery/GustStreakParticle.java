package net.voxelindustry.voidheart.client.particle.monastery;

import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * A line of moving air across a terrace in a gust: long, faint and clear, turned each frame to lie along the way it moves on screen so it reads as
 * wind and nothing carried by it. It keeps its speed, lifts and dips a little, and stops at the first wall, which is where the lee starts.
 */
public class GustStreakParticle extends SingleQuadParticle
{
    private static final float SIZE = 0.45F;
    private static final float SIZE_SPREAD = 0.3F;
    private static final float DRAG = 0.99F;
    private static final double WAVER = 0.01;
    private static final float WAVER_SPEED = 0.45F;
    private static final int MIN_LIFETIME = 18;
    private static final int LIFETIME_SPREAD = 10;
    private static final float ALPHA = 0.42F;
    private static final float FADE_IN = 0.2F;
    private static final float FADE_OUT_FROM = 0.65F;
    private static final float STILL = 1.0E-4F;

    private final float waverPhase;
    private final Vector3f scratch = new Vector3f();
    private final Quaternionf inverse = new Quaternionf();
    private float angle;

    public GustStreakParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd, TextureAtlasSprite sprite)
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
        float shade = 0.9F + random.nextFloat() * 0.1F;
        setColor(shade, shade, shade * 0.97F);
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
        xd *= DRAG;
        zd *= DRAG;
        yd = Mth.sin(waverPhase + age * WAVER_SPEED) * WAVER;
        double wantedX = xd;
        double wantedZ = zd;
        move(xd, yd, zd);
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
}
