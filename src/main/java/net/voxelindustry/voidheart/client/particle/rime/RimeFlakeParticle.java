package net.voxelindustry.voidheart.client.particle.rime;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.LightCoordsUtil;

/**
 * A fleck of ice: the trickle an icicle sheds down to where it will strike, the puff where that trickle lands, and the chips of anything shattering.
 * It keeps the speed it was given, falls, and is gone soon after it lands. Lit the same everywhere, so the trickle reads in a dark hall.
 */
public class RimeFlakeParticle extends SingleQuadParticle
{
    private static final float SIZE = 1.5F / 32;
    private static final float SIZE_SPREAD = 1F / 32;
    private static final float GRAVITY = 0.04F;
    private static final float FRICTION = 0.96F;
    private static final int MIN_LIFETIME = 30;
    private static final int LIFETIME_SPREAD = 20;
    private static final int LINGER_TICKS = 4;
    private static final float ALPHA = 0.95F;

    private int landedAt = -1;

    public RimeFlakeParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd, TextureAtlasSprite sprite)
    {
        super(level, x, y, z, sprite);
        this.xd = xd;
        this.yd = yd;
        this.zd = zd;
        gravity = GRAVITY;
        friction = FRICTION;
        hasPhysics = true;
        lifetime = MIN_LIFETIME + random.nextInt(LIFETIME_SPREAD);
        quadSize = SIZE + random.nextFloat() * SIZE_SPREAD;
        alpha = ALPHA;
        float shade = 0.85F + random.nextFloat() * 0.15F;
        setColor(shade, shade, 1);
    }

    @Override
    public void tick()
    {
        super.tick();
        if (onGround && landedAt < 0)
            landedAt = age;
        if (landedAt >= 0 && age - landedAt > LINGER_TICKS)
            remove();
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
