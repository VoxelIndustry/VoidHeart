package net.voxelindustry.voidheart.client.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.joml.Vector3fc;

/**
 * A mote of Offering a Mending Altar spends, curling up out of the altar into the tool on it, shimmering in Offering's gold.
 */
public class OfferingStreamParticle extends AltarStreamParticle
{
    private static final int DIM    = 0xC9A440;
    private static final int BRIGHT = 0xFFF2B0;
    // Only the small orbs of the sheet, so a stream of them reads as motes rather than coins
    private static final int LARGEST_ORB = 3;

    private final ExperienceOrbLook look;

    public OfferingStreamParticle(ClientLevel world, double x, double y, double z, double destinationX, double destinationY, double destinationZ,
                                  Vector3fc firstPointBezier, Vector3fc secondPointBezier, TextureAtlasSprite sprite)
    {
        super(world, x, y, z, destinationX, destinationY, destinationZ, firstPointBezier, secondPointBezier, sprite);

        look = new ExperienceOrbLook(random, LARGEST_ORB);
        quadSize = look.quadSize();
        look.applyColor(this, age, DIM, BRIGHT);
    }

    @Override
    public void tick()
    {
        super.tick();
        if (isAlive())
            look.applyColor(this, age, DIM, BRIGHT);
    }

    @Override
    protected float getU0()
    {
        return look.u0(sprite);
    }

    @Override
    protected float getU1()
    {
        return look.u1(sprite);
    }

    @Override
    protected float getV0()
    {
        return look.v0(sprite);
    }

    @Override
    protected float getV1()
    {
        return look.v1(sprite);
    }

    @Override
    protected int getLightCoords(float partialTicks)
    {
        return ExperienceOrbLook.FULL_BRIGHT;
    }

    @Override
    protected Layer getLayer()
    {
        return Layer.TRANSLUCENT;
    }
}
