package net.voxelindustry.voidheart.client.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;

/** A grain of a Suitor's gold dust, drifting down as slowly as pollen. It catches the light a little more than what it falls past, and shrinks away. */
public class SuitorDustParticle extends SingleQuadParticle
{
    private static final float  SMALLEST = 0.022F, LARGER = 0.026F;
    private static final int    LASTS = 34, LASTS_MORE = 26, SHRINKS = 10;
    private static final double SINKS = 0.011, SINKS_MORE = 0.009, SWAYS = 0.006, SLOWS = 0.9;
    private static final float  SWAYS_BY = 0.16F;
    private static final int    GLOWS = 5;

    private final double sinks;
    private final float  sways, size;

    public SuitorDustParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd, TextureAtlasSprite sprite)
    {
        super(level, x, y, z, sprite);
        hasPhysics = false;
        gravity = 0;
        this.xd = xd;
        this.yd = yd;
        this.zd = zd;
        lifetime = LASTS + random.nextInt(LASTS_MORE);
        sinks = SINKS + random.nextDouble() * SINKS_MORE;
        sways = random.nextFloat() * Mth.TWO_PI;
        size = quadSize = SMALLEST + random.nextFloat() * LARGER;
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
        xd *= SLOWS;
        yd *= SLOWS;
        zd *= SLOWS;
        setPos(x + xd + Mth.sin(sways + age * SWAYS_BY) * SWAYS, y + yd - sinks, z + zd + Mth.cos(sways + age * SWAYS_BY) * SWAYS);
        quadSize = size * Math.min(1, (lifetime - age) / (float) SHRINKS);
    }

    @Override
    protected Layer getLayer()
    {
        return Layer.OPAQUE;
    }

    @Override
    protected int getLightCoords(float partialTick)
    {
        return LightCoordsUtil.lightCoordsWithEmission(super.getLightCoords(partialTick), GLOWS);
    }
}
