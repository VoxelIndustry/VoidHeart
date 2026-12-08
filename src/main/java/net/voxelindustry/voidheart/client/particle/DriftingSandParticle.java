package net.voxelindustry.voidheart.client.particle;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.Mth;

/**
 * Fine sand blown across a Glassed Wastes dungeon on a hot, slow wind that every grain shares and that turns over minutes. Lit by the world, as sand
 * gives no light of its own, and faint, as background to everything else.
 */
public class DriftingSandParticle extends SingleQuadParticle
{
    private static final float RED = 0.93F;
    private static final float GREEN = 0.78F;
    private static final float BLUE = 0.62F;
    private static final float MAX_ALPHA = 0.5F;
    private static final float MIN_SIZE = 0.015F;
    private static final float SIZE_SPREAD = 0.02F;
    private static final int MIN_LIFETIME = 100;
    private static final int LIFETIME_SPREAD = 100;
    private static final double MIN_DRIFT = 0.02;
    private static final double DRIFT_SPREAD = 0.03;
    private static final double SINK = 0.002;
    private static final double FLUTTER = 0.006;
    private static final float FLUTTER_SPEED = 0.25F;
    /** How fast the wind turns, in radians a tick: once around in about seven minutes. */
    private static final double WIND_TURN = 0.00075;
    private static final float FADE_SHARE = 0.2F;
    private static final double CAMERA_FADE_START = 1;
    private static final double CAMERA_FADE_RANGE = 3;

    private final double windX;
    private final double windZ;
    private final float flutterPhase;

    public DriftingSandParticle(ClientLevel level, double x, double y, double z, TextureAtlasSprite sprite)
    {
        super(level, x, y, z, sprite);
        gravity = 0;
        hasPhysics = false;
        lifetime = MIN_LIFETIME + random.nextInt(LIFETIME_SPREAD);
        double heading = level.getGameTime() * WIND_TURN + random.nextGaussian() * 0.25;
        double speed = MIN_DRIFT + random.nextDouble() * DRIFT_SPREAD;
        windX = Math.cos(heading) * speed;
        windZ = Math.sin(heading) * speed;
        flutterPhase = random.nextFloat() * Mth.TWO_PI;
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

        setPos(x + windX, y - SINK + Mth.sin(flutterPhase + age * FLUTTER_SPEED) * FLUTTER, z + windZ);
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
