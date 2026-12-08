package net.voxelindustry.voidheart.client.particle.geode;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.LightCoordsUtil;

/**
 * A splinter of shattered crystal flung out of the burst, tumbling down and bouncing once off the floor before it fades. It glows faintly, so a
 * chain of shatters reads in the dark.
 */
public class CrystalShardParticle extends SingleQuadParticle
{
    private static final float SIZE = 3F / 32;
    private static final int MIN_LIFETIME = 16;
    private static final int MAX_LIFETIME = 28;
    private static final int FADE_TICKS = 6;
    private static final float SPIN = 0.5F;

    public CrystalShardParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd, int color, TextureAtlasSprite sprite)
    {
        super(level, x, y, z, sprite);
        gravity = 1.1F;
        hasPhysics = true;
        friction = 0.94F;
        this.xd = xd;
        this.yd = yd;
        this.zd = zd;
        lifetime = MIN_LIFETIME + random.nextInt(MAX_LIFETIME - MIN_LIFETIME + 1);
        quadSize = SIZE * (0.7F + random.nextFloat() * 0.6F);
        roll = random.nextFloat() * (float) Math.PI * 2;
        oRoll = roll;
        setColor(((color >> 16) & 0xFF) / 255F, ((color >> 8) & 0xFF) / 255F, (color & 0xFF) / 255F);
    }

    @Override
    public void tick()
    {
        super.tick();
        oRoll = roll;
        if (!onGround)
            roll += SPIN * (float) Math.signum(xd + zd + 0.01);
        alpha = Math.min(1, (lifetime - age) / (float) FADE_TICKS);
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
