package net.voxelindustry.voidheart.client.render.invasion;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;

/**
 * A clump of spores falling to sow a nexus, shown where the server says it is each tick: a dark red ball, two block pixels a texel, glowing faintly,
 * drawn larger with distance so it shows from far under the overcast. It lives only until the next tick's clump replaces it.
 */
public class SporeClumpParticle extends SingleQuadParticle
{
    private static final float  SIZE      = 0.45F;
    private static final int    LIFE      = 2;
    // Past this far it draws larger, up to so many times its size
    private static final double FAR_GROW  = 12;
    private static final float  FARTHEST  = 4;
    // The least light it is drawn in, a faint glow of its own
    private static final int    GLOW      = 9;

    public SporeClumpParticle(ClientLevel level, double x, double y, double z, SpriteSet sprites)
    {
        super(level, x, y, z, sprites.get(level.getRandom()));
        hasPhysics = false;
        gravity = 0;
        lifetime = LIFE;
        quadSize = SIZE;
        xd = yd = zd = 0;
        roll = oRoll = random.nextFloat() * Mth.TWO_PI;
    }

    @Override
    public float getQuadSize(float partial)
    {
        var eye = net.minecraft.client.Minecraft.getInstance().gameRenderer.mainCamera().position();
        double dx = x - eye.x, dy = y - eye.y, dz = z - eye.z;
        double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
        return quadSize * (float) Math.min(FARTHEST, Math.max(1, distance / FAR_GROW));
    }

    @Override
    protected int getLightCoords(float partial)
    {
        int light = super.getLightCoords(partial);
        return LightCoordsUtil.pack(Math.max(GLOW, LightCoordsUtil.block(light)), LightCoordsUtil.sky(light));
    }

    @Override
    protected Layer getLayer()
    {
        return Layer.TRANSLUCENT;
    }
}
