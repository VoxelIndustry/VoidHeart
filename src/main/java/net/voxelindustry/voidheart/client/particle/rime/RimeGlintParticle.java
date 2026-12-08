package net.voxelindustry.voidheart.client.particle.rime;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.LightCoordsUtil;

/**
 * A glint on an edge of void-ice: a tiny four-pointed star that flares and goes out in a few flat steps, as {@link
 * net.voxelindustry.voidheart.client.research.SkinGlintParticle} does, but standing still and pale blue.
 */
public class RimeGlintParticle extends SingleQuadParticle
{
    private static final float SIZE = 3F / 32;
    private static final float[] STEPS = { 0.4F, 0.85F, 0.55F, 0.25F };
    private static final int MIN_LIFETIME = 8;
    private static final int MAX_LIFETIME = 12;
    private static final float RED = 0.78F;
    private static final float GREEN = 0.88F;
    private static final float BLUE = 1;

    private static int spawned;

    public RimeGlintParticle(ClientLevel level, double x, double y, double z, TextureAtlasSprite sprite)
    {
        super(level, x, y, z, sprite);
        gravity = 0;
        hasPhysics = false;
        xd = 0;
        yd = 0;
        zd = 0;
        lifetime = MIN_LIFETIME + random.nextInt(MAX_LIFETIME - MIN_LIFETIME + 1);
        quadSize = SIZE;
        alpha = STEPS[0];
        setColor(RED, GREEN, BLUE);
        spawned++;
    }

    /**
     * How many glints this client has made, for tests.
     */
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
