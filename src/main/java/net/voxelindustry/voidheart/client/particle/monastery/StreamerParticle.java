package net.voxelindustry.voidheart.client.particle.monastery;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.Mth;

/**
 * A scrap of a prayer streamer's cloth standing out on the wind: a short flutter downwind from the yoke, one of a stream that together read as the
 * streamer itself pulled straight. Its colour is one of the streamers' faded dyes.
 */
public class StreamerParticle extends SingleQuadParticle
{
    private static final float[][] DYES = {
            { 0.72F, 0.22F, 0.18F },
            { 0.83F, 0.62F, 0.25F },
            { 0.88F, 0.85F, 0.76F },
            { 0.30F, 0.42F, 0.62F },
    };
    private static final float SIZE = 0.09F;
    private static final double FLAP = 0.03;
    private static final float FLAP_SPEED = 1.6F;
    private static final int MIN_LIFETIME = 6;
    private static final int LIFETIME_SPREAD = 5;

    private final float flapPhase;

    public StreamerParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd, TextureAtlasSprite sprite)
    {
        super(level, x, y, z, sprite);
        this.xd = xd;
        this.yd = yd;
        this.zd = zd;
        hasPhysics = false;
        gravity = 0;
        lifetime = MIN_LIFETIME + random.nextInt(LIFETIME_SPREAD);
        quadSize = SIZE + random.nextFloat() * SIZE * 0.4F;
        flapPhase = random.nextFloat() * Mth.TWO_PI;
        // The dye follows where along the beam the scrap leaves, so each streamer keeps one colour
        var dye = DYES[Math.floorMod((int) Math.floor((x + z) * 3), DYES.length)];
        setColor(dye[0], dye[1], dye[2]);
    }

    @Override
    public void tick()
    {
        xo = x;
        yo = y;
        zo = z;
        if (age++ >= lifetime)
        {
            remove();
            return;
        }
        x += xd;
        z += zd;
        y += yd + Mth.sin(flapPhase + age * FLAP_SPEED) * FLAP;
    }

    @Override
    protected Layer getLayer()
    {
        return Layer.OPAQUE;
    }
}
