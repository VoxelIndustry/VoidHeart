package net.voxelindustry.voidheart.client.particle;

import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;

/** The font's blood shivering under a pedal note: a ring running out to the basin's edge, lying flat and drawn once so nothing shows from below. */
public class FontRippleParticle extends SingleQuadParticle
{
    /** Half the basin's eight pixels. */
    private static final float SIZE     = 0.25F;
    private static final int   LIFETIME = 12;

    private final SpriteSet sprites;

    public FontRippleParticle(ClientLevel level, double x, double y, double z, SpriteSet sprites)
    {
        super(level, x, y, z, sprites.first());
        this.sprites = sprites;
        gravity = 0;
        hasPhysics = false;
        lifetime = LIFETIME;
        quadSize = SIZE;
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
    public void extract(QuadParticleRenderState state, Camera camera, float partialTick)
    {
        extractRotatedQuad(state, camera, new Quaternionf().rotateX(-Mth.HALF_PI), partialTick);
    }

    @Override
    protected Layer getLayer()
    {
        return Layer.TRANSLUCENT;
    }
}
