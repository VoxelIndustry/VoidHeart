package net.voxelindustry.voidheart.client.particle;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.client.palatine.PalatineBreathClient;
import net.voxelindustry.voidheart.common.world.palatine.AbyssMotes;
import net.voxelindustry.voidheart.common.world.palatine.PalatineBreath;

/**
 * A mote of dust lifting out of the abyss through the palatine halls, lit faintly green from below. It rises so slowly it seems to hang, swaying a
 * little, fades in and out over its long life, and brightens as the breath passes it. Faint on purpose: it gives the void depth, nothing more.
 */
public class PalatineMoteParticle extends SingleQuadParticle
{
    private static final float RED = 0.30F;
    private static final float GREEN = 0.60F;
    private static final float BLUE = 0.46F;
    private static final float MAX_ALPHA = 0.5F;
    private static final float MIN_SIZE = 0.04F;
    private static final float SIZE_SPREAD = 0.04F;
    private static final int MIN_LIFETIME = 240;
    private static final int LIFETIME_SPREAD = 200;
    private static final double MIN_RISE = 0.006;
    private static final double RISE_SPREAD = 0.012;
    private static final double SWAY = 0.004;
    private static final float SWAY_SPEED = 0.025F;
    private static final float FADE_SHARE = 0.2F;
    private static final double CAMERA_FADE_START = 1;
    private static final double CAMERA_FADE_RANGE = 3;

    private static long countedTick = Long.MIN_VALUE;
    private static int counting;
    private static int alive;

    private final double rise;
    private final float swayPhase;

    public PalatineMoteParticle(ClientLevel level, double x, double y, double z, TextureAtlasSprite sprite)
    {
        super(level, x, y, z, sprite);
        gravity = 0;
        hasPhysics = false;
        xd = 0;
        yd = 0;
        zd = 0;
        lifetime = MIN_LIFETIME + random.nextInt(LIFETIME_SPREAD);
        rise = MIN_RISE + random.nextDouble() * RISE_SPREAD;
        swayPhase = random.nextFloat() * Mth.TWO_PI;
        quadSize = MIN_SIZE + random.nextFloat() * SIZE_SPREAD;
        alpha = 0;
        setColor(RED, GREEN, BLUE);
    }

    /** How many motes were ticked in the last whole game tick. */
    public static int alive()
    {
        return alive;
    }

    @Override
    public void tick()
    {
        xo = x;
        yo = y;
        zo = z;
        long tick = level.getGameTime();
        if (tick != countedTick)
        {
            alive = counting;
            counting = 0;
            countedTick = tick;
        }
        counting++;
        if (age++ >= lifetime)
        {
            remove();
            return;
        }
        setPos(x + Mth.sin(swayPhase + age * SWAY_SPEED) * SWAY, y + rise, z + Mth.cos(swayPhase + age * SWAY_SPEED) * SWAY);
        float progress = age / (float) lifetime;
        float bright = (float) AbyssMotes.brightness(glow());
        setColor(Math.min(1, RED * bright), Math.min(1, GREEN * bright), Math.min(1, BLUE * bright));
        alpha = Math.min(1, MAX_ALPHA * bright) * Math.min(1, Math.min(progress, 1 - progress) / FADE_SHARE) * cameraFade();
    }

    /** The breath's glow where the mote hangs, or none outside the halls. */
    private double glow()
    {
        double phase = PalatineBreathClient.cameraPhase(x, z, 0);
        return Double.isNaN(phase) ? 0 : PalatineBreath.glow(phase);
    }

    /** Right against the eye a mote would swell into a blob. */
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

    @Override
    protected int getLightCoords(float partialTick)
    {
        return LightCoordsUtil.FULL_BRIGHT;
    }
}
