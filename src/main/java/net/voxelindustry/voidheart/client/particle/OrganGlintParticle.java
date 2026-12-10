package net.voxelindustry.voidheart.client.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.LightCoordsUtil;

/** A dim red glint in an organ pipe's mouth while its note sounds, lit in the dark, then half gone, then out. */
public class OrganGlintParticle extends SingleQuadParticle
{
    private static final float SIZE      = 2 / 16F;
    private static final int   LIFETIME  = 7;
    private static final int   DIM_AFTER = 4;
    private static final float DIM_ALPHA = 0.5F;

    public OrganGlintParticle(ClientLevel level, double x, double y, double z, TextureAtlasSprite sprite)
    {
        super(level, x, y, z, sprite);
        gravity = 0;
        hasPhysics = false;
        lifetime = LIFETIME;
        quadSize = SIZE;
    }

    @Override
    public void tick()
    {
        super.tick();
        alpha = age < DIM_AFTER ? 1 : DIM_ALPHA;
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
