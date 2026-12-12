package net.voxelindustry.voidheart.client.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.util.Mth;

/** Pale breath out of a sounding pipe's mouth: pushed out, slowing, lifting a little and gone within a breath, never a standing column of smoke. */
public class OrganBreathParticle extends SingleQuadParticle
{
    /** Half a half-block quad, so each of the sprite's eight texels is a pixel of the world. */
    private static final float SIZE         = 0.25F;
    private static final int   MIN_LIFETIME = 11;
    private static final int   MAX_LIFETIME = 16;
    private static final float FRICTION     = 0.84F;
    private static final float LIFT         = -0.08F;

    private final SpriteSet sprites;

    public OrganBreathParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd, SpriteSet sprites)
    {
        super(level, x, y, z, sprites.first());
        this.sprites = sprites;
        this.xd = xd;
        this.yd = yd;
        this.zd = zd;
        friction = FRICTION;
        gravity = LIFT;
        hasPhysics = false;
        lifetime = MIN_LIFETIME + random.nextInt(MAX_LIFETIME - MIN_LIFETIME + 1);
        quadSize = SIZE;
        roll = oRoll = random.nextInt(4) * Mth.HALF_PI;
        setSpriteFromAge(sprites);
    }

    @Override
    public void tick()
    {
        super.tick();
        if (!removed)
            setSpriteFromAge(sprites);
    }

    @Override
    protected Layer getLayer()
    {
        return Layer.TRANSLUCENT;
    }
}
