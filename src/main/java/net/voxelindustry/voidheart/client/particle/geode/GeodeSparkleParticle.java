package net.voxelindustry.voidheart.client.particle.geode;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.LightCoordsUtil;

/**
 * A sparkle drifting off a geode's facets: a speck of the crystal's colour that rises a little and winks out in a few flat steps.
 */
public class GeodeSparkleParticle extends SingleQuadParticle
{
    private static final float SIZE = 2.5F / 32;
    private static final float[] STEPS = { 0.35F, 0.9F, 0.6F, 0.3F, 0.1F };
    private static final int MIN_LIFETIME = 14;
    private static final int MAX_LIFETIME = 24;

    private static int spawned;

    public GeodeSparkleParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd, int color, TextureAtlasSprite sprite)
    {
        super(level, x, y, z, sprite);
        gravity = 0;
        hasPhysics = false;
        friction = 0.96F;
        this.xd = xd;
        this.yd = yd;
        this.zd = zd;
        lifetime = MIN_LIFETIME + random.nextInt(MAX_LIFETIME - MIN_LIFETIME + 1);
        quadSize = SIZE * (0.8F + random.nextFloat() * 0.5F);
        alpha = STEPS[0];
        // Lighter than the crystal itself, as light caught on a facet is
        setColor(lift((color >> 16) & 0xFF), lift((color >> 8) & 0xFF), lift(color & 0xFF));
        spawned++;
    }

    private static float lift(int channel)
    {
        return 0.45F + 0.55F * channel / 255F;
    }

    /** How many sparkles this client has made, for tests. */
    public static int spawned()
    {
        return spawned;
    }

    @Override
    public void tick()
    {
        super.tick();
        alpha = STEPS[Math.min(STEPS.length - 1, age * STEPS.length / Math.max(1, lifetime))];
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
