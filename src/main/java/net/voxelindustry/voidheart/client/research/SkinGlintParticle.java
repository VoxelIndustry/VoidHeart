package net.voxelindustry.voidheart.client.research;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.LightCoordsUtil;

/**
 * A star glint left behind by a Skin of the Void wearer moving through the void: a small four-pointed star that hangs where it was shed, a little behind
 * them, flares and goes out in a few flat steps rather than fading smoothly.
 */
public class SkinGlintParticle extends SingleQuadParticle
{
    /** Its size in blocks, a little over the sprite's pixels so they meet the world's. */
    private static final float SIZE         = 3F / 32;
    /** Opacity at each step of its short life: flaring, held, dimming, last. */
    private static final float[] STEPS      = {0.55F, 0.8F, 0.45F, 0.2F};
    private static final int   MIN_LIFETIME = 8;
    private static final int   MAX_LIFETIME = 14;
    /** Share of the wearer's motion it keeps, so it trails a little behind rather than standing still in the air. */
    private static final double TRAIL       = 0.25;

    public SkinGlintParticle(ClientLevel level, double x, double y, double z, double xAux, double yAux, double zAux, TextureAtlasSprite sprite)
    {
        super(level, x, y, z, sprite);
        gravity = 0;
        hasPhysics = false;
        friction = 0.7F;
        xd = xAux * TRAIL;
        yd = yAux * TRAIL;
        zd = zAux * TRAIL;
        lifetime = MIN_LIFETIME + random.nextInt(MAX_LIFETIME - MIN_LIFETIME + 1);
        quadSize = SIZE;
        alpha = STEPS[0];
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
