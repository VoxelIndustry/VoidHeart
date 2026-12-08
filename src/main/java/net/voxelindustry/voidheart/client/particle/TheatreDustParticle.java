package net.voxelindustry.voidheart.client.particle;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.Mth;

/**
 * Dust hanging in the Grand Theatre's still air, settling so slowly it seems to stand, turning as it sinks. Warm and faint, lit by the house, so it shows
 * most where a lamp or a limelight's beam falls.
 */
public class TheatreDustParticle extends SingleQuadParticle
{
    private static final float RED = 0.95F;
    private static final float GREEN = 0.84F;
    private static final float BLUE = 0.66F;
    private static final float MAX_ALPHA = 0.45F;
    private static final float MIN_SIZE = 0.012F;
    private static final float SIZE_SPREAD = 0.015F;
    private static final int MIN_LIFETIME = 160;
    private static final int LIFETIME_SPREAD = 120;
    private static final double SINK = 0.0025;
    private static final double SWIRL = 0.004;
    private static final float SWIRL_SPEED = 0.05F;
    private static final float FADE_SHARE = 0.25F;
    private static final double CAMERA_FADE_START = 0.8;
    private static final double CAMERA_FADE_RANGE = 2;

    private final float phase;

    public TheatreDustParticle(ClientLevel level, double x, double y, double z, TextureAtlasSprite sprite)
    {
        super(level, x, y, z, sprite);
        gravity = 0;
        hasPhysics = false;
        lifetime = MIN_LIFETIME + random.nextInt(LIFETIME_SPREAD);
        phase = random.nextFloat() * Mth.TWO_PI;
        quadSize = MIN_SIZE + random.nextFloat() * SIZE_SPREAD;
        alpha = 0;
        setColor(RED, GREEN, BLUE);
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

        float turn = phase + age * SWIRL_SPEED;
        setPos(x + Mth.cos(turn) * SWIRL, y - SINK, z + Mth.sin(turn) * SWIRL);
        float progress = age / (float) lifetime;
        alpha = MAX_ALPHA * Math.min(1, Math.min(progress, 1 - progress) / FADE_SHARE) * cameraFade();
    }

    private float cameraFade()
    {
        var player = Minecraft.getInstance().player;
        if (player == null)
            return 1;
        double distance = Math.sqrt(player.distanceToSqr(x, y - player.getEyeHeight(), z));
        return (float) Mth.clamp((distance - CAMERA_FADE_START) / CAMERA_FADE_RANGE, 0, 1);
    }

    @Override
    protected Layer getLayer()
    {
        return Layer.TRANSLUCENT;
    }
}
