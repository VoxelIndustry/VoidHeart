package net.voxelindustry.voidheart.client.particle.saltpits;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;

/**
 * The Salt Pits' particles, told apart by {@link Kind}: dust drifting in the lamplight, the shimmer over idle firedamp, the burning gas of a lit
 * pocket, and the sparks off a runaway cart's wheels. Shimmer and burning gas are drawn added to what is behind them, so broad faint wisps
 * crowding one another melt into one glowing sheet; most of it burns blue, and only the curl rolling along the top of the front turns orange.
 */
public class SaltPitsParticle extends SingleQuadParticle
{
    public enum Kind
    {
        DUST, SHIMMER, FLAME, SPARK
    }

    private static final float DUST_SIZE = 0.6F / 16;
    private static final float DUST_ALPHA = 0.55F;
    private static final double DUST_DRIFT = 0.004;
    private static final float SHIMMER_SIZE = 7F / 16;
    private static final float SHIMMER_ALPHA = 0.16F;
    private static final float FLAME_SIZE = 6F / 16;
    private static final float FLAME_GROWTH = 0.3F;
    private static final float FLAME_ALPHA = 0.55F;
    /** Ticks a wisp takes to swell in, so none pops into view. */
    private static final float FLAME_SWELL = 3;
    /** How much a wisp's brightness wavers tick to tick. */
    private static final float FLAME_FLICKER = 0.35F;
    /** Rising faster than this marks a wisp of the curl. */
    public static final double CURL_RISE = 0.045;
    private static final float SPARK_SIZE = 0.6F / 16;
    private static final float SPARK_GRAVITY = 0.6F;

    /** Burning gas: a pale flash as it catches, a clear blue as it burns, dying violet; the curl's orange. */
    private static final float[] FLAME_FLASH = { 0.55F, 0.8F, 1F };
    private static final float[] FLAME_BLUE = { 0.2F, 0.45F, 1F };
    private static final float[] FLAME_DYING = { 0.35F, 0.2F, 0.85F };
    private static final float[] FLAME_CURL = { 1F, 0.5F, 0.12F };
    private static final float[] SHIMMER_COLOR = { 0.55F, 0.75F, 0.9F };

    private final Kind kind;
    private final boolean curl;
    private final float baseSize;

    public SaltPitsParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd, TextureAtlasSprite sprite, Kind kind)
    {
        super(level, x, y, z, sprite);
        this.kind = kind;
        this.xd = xd;
        this.yd = yd;
        this.zd = zd;
        hasPhysics = false;
        switch (kind)
        {
            case DUST ->
            {
                lifetime = 80 + random.nextInt(80);
                quadSize = DUST_SIZE * (0.7F + random.nextFloat() * 0.6F);
                gravity = 0;
                friction = 1;
                this.xd = (random.nextDouble() - 0.5) * DUST_DRIFT;
                this.yd = -DUST_DRIFT * 0.3;
                this.zd = (random.nextDouble() - 0.5) * DUST_DRIFT;
                setColor(1, 0.9F, 0.85F);
                alpha = DUST_ALPHA;
            }
            case SHIMMER ->
            {
                lifetime = 40 + random.nextInt(30);
                quadSize = SHIMMER_SIZE;
                gravity = 0;
                friction = 0.98F;
                glow(SHIMMER_COLOR[0], SHIMMER_COLOR[1], SHIMMER_COLOR[2], 0);
            }
            case FLAME ->
            {
                lifetime = 10 + random.nextInt(8);
                quadSize = FLAME_SIZE * (0.8F + random.nextFloat() * 0.5F);
                gravity = -0.01F;
                friction = 0.88F;
                glow(FLAME_FLASH[0], FLAME_FLASH[1], FLAME_FLASH[2], 0);
            }
            case SPARK ->
            {
                lifetime = 6 + random.nextInt(6);
                quadSize = SPARK_SIZE;
                gravity = SPARK_GRAVITY;
                friction = 0.96F;
                hasPhysics = true;
                setColor(1, 0.8F, 0.4F);
            }
        }
        curl = kind == Kind.FLAME && yd > CURL_RISE;
        baseSize = quadSize;
    }

    @Override
    public void tick()
    {
        super.tick();
        float life = age / (float) lifetime;
        switch (kind)
        {
            case SHIMMER -> glow(SHIMMER_COLOR[0], SHIMMER_COLOR[1], SHIMMER_COLOR[2], SHIMMER_ALPHA * Mth.sin(life * Mth.PI));
            case FLAME ->
            {
                // A pale flash as the gas catches, settling to blue; the curl warms to orange as it rolls on
                float settle = Mth.clamp(life * 6, 0, 1);
                float r = Mth.lerp(settle, FLAME_FLASH[0], FLAME_BLUE[0]);
                float g = Mth.lerp(settle, FLAME_FLASH[1], FLAME_BLUE[1]);
                float b = Mth.lerp(settle, FLAME_FLASH[2], FLAME_BLUE[2]);
                float dying = Mth.clamp(life * 2 - 1, 0, 1);
                r = Mth.lerp(dying, r, FLAME_DYING[0]);
                g = Mth.lerp(dying, g, FLAME_DYING[1]);
                b = Mth.lerp(dying, b, FLAME_DYING[2]);
                if (curl)
                {
                    float warm = Mth.clamp(life * 1.6F - 0.2F, 0, 1);
                    r = Mth.lerp(warm, r, FLAME_CURL[0]);
                    g = Mth.lerp(warm, g, FLAME_CURL[1]);
                    b = Mth.lerp(warm, b, FLAME_CURL[2]);
                }
                quadSize = baseSize * (1 + life * FLAME_GROWTH);
                float fade = 1 - life;
                glow(r, g, b, FLAME_ALPHA * Math.min(1, age / FLAME_SWELL) * fade * fade * (1 - FLAME_FLICKER + random.nextFloat() * FLAME_FLICKER));
            }
            case DUST -> alpha = DUST_ALPHA * Math.min(1, Math.min(age, lifetime - age) / 20F);
            default ->
            {
            }
        }
    }

    /**
     * Sets the light an added particle gives. The particle shader throws away any texel fainter than a tenth, which would cut a faint wisp into
     * specks, so the faintness goes into the colour, which adds the same light, and the alpha is left whole.
     */
    private void glow(float r, float g, float b, float strength)
    {
        setColor(r * strength, g * strength, b * strength);
        alpha = 1;
    }

    @Override
    protected Layer getLayer()
    {
        return kind == Kind.FLAME || kind == Kind.SHIMMER ? VoidHeartRenderTypes.GLOW_PARTICLES : Layer.TRANSLUCENT;
    }

    @Override
    protected int getLightCoords(float partialTick)
    {
        // Flame, shimmer and sparks show in the dark; dust only where the lamps reach
        if (kind == Kind.DUST)
            return super.getLightCoords(partialTick);
        return LightCoordsUtil.FULL_BRIGHT;
    }
}
