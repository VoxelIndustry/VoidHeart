package net.voxelindustry.voidheart.client.particle;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.common.content.rune.RuneGlyphParticleOptions;
import org.joml.Vector3f;

/**
 * One character of the Kernacian script, lit in its element's colour with a halo behind it, the way the forge's runes glow. It holds, then burns out: whiter
 * for a moment, then fading. It faces the camera, or lies flat on a block face a hair off it.
 * <p>
 * Two quads, emissive, halo first so the glyph draws over it.
 */
public class RuneGlyphParticle extends GeometryParticle
{
    private static final Identifier HALO_SPRITE = Identifier.fromNamespaceAndPath(VoidHeart.MODID, "rune_halo");

    private static final float HALO_SCALE   = 2.4F;
    private static final float HALO_ALPHA   = 0.5F;
    private static final float HOLD_SHARE   = 0.45F;
    private static final float FLARE_SHARE  = 0.2F;
    private static final float GLYPH_WHITE  = 0.3F;
    private static final float FLARE_WHITE  = 0.75F;
    /** How far behind the glyph its halo sits, so the halo never draws over it: half the glyph's lift off a face, so the halo never meets the face either. */
    private static final float HALO_DEPTH   = 0.005F;

    private final TextureAtlasSprite glyph;
    private final TextureAtlasSprite halo;
    private final float              size;
    private final int                face;

    public RuneGlyphParticle(ClientLevel level, double x, double y, double z, RuneGlyphParticleOptions options)
    {
        super(level, x, y, z);
        var atlas = Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.PARTICLES);
        glyph = atlas.getSprite(Identifier.fromNamespaceAndPath(VoidHeart.MODID, "glyph" + (options.character() + 1)));
        halo = atlas.getSprite(HALO_SPRITE);
        size = options.size();
        face = options.face();
        lifetime = options.lifetime();
        gravity = 0;
        hasPhysics = false;
        rCol = ((options.rgb() >> 16) & 0xFF) / 255F;
        gCol = ((options.rgb() >> 8) & 0xFF) / 255F;
        bCol = (options.rgb() & 0xFF) / 255F;
    }

    @Override
    public void tick()
    {
        xo = x;
        yo = y;
        zo = z;
        if (age++ >= lifetime)
            remove();
    }

    @Override
    protected RenderType renderType()
    {
        return EMISSIVE;
    }

    @Override
    public void render(VertexConsumer buffer, Camera camera, float partialTick)
    {
        float life = Math.min(1, (age + partialTick) / lifetime);
        // Holds, flares toward white as it burns, then fades
        float fade = life < HOLD_SHARE ? 1 : 1 - (life - HOLD_SHARE) / (1 - HOLD_SHARE);
        float flare = life < HOLD_SHARE ? 0 : Math.max(0, 1 - Math.abs(life - HOLD_SHARE - FLARE_SHARE / 2) / (FLARE_SHARE / 2));
        float white = Mth.lerp(flare, GLYPH_WHITE, FLARE_WHITE);

        var cameraPos = camera.position();
        var center = new Vector3f((float) (Mth.lerp(partialTick, xo, x) - cameraPos.x()), (float) (Mth.lerp(partialTick, yo, y) - cameraPos.y()),
                (float) (Mth.lerp(partialTick, zo, z) - cameraPos.z()));
        Vector3f horizontal;
        Vector3f vertical;
        Vector3f behind;
        if (face >= Direction.values().length)
        {
            horizontal = new Vector3f(camera.leftVector()).negate();
            vertical = new Vector3f(camera.upVector());
            behind = new Vector3f(camera.forwardVector()).mul(HALO_DEPTH);
        }
        else
        {
            var normal = Direction.values()[face];
            // Read from outside the face: a wall's right hand is counter-clockwise of its normal
            var across = normal.getAxis() == Direction.Axis.Y ? Direction.EAST : normal.getCounterClockWise();
            horizontal = new Vector3f(across.step());
            vertical = new Vector3f(normal.step()).cross(horizontal);
            if (normal.getAxis() != Direction.Axis.Y)
                vertical = new Vector3f(0, 1, 0);
            behind = new Vector3f(normal.step()).mul(-HALO_DEPTH);
        }

        quad(buffer, new Vector3f(center).add(behind), horizontal, vertical, size * HALO_SCALE, halo, rCol, gCol, bCol, HALO_ALPHA * fade);
        quad(buffer, center, horizontal, vertical, size, glyph, Mth.lerp(white, rCol, 1), Mth.lerp(white, gCol, 1), Mth.lerp(white, bCol, 1), fade);
    }

    private static void quad(VertexConsumer buffer, Vector3f center, Vector3f horizontal, Vector3f vertical, float half, TextureAtlasSprite sprite, float red,
                             float green, float blue, float alpha)
    {
        var h = new Vector3f(horizontal).mul(half);
        var v = new Vector3f(vertical).mul(half);
        vertex(buffer, new Vector3f(center).sub(h).add(v), sprite.getU0(), sprite.getV0(), red, green, blue, alpha);
        vertex(buffer, new Vector3f(center).add(h).add(v), sprite.getU1(), sprite.getV0(), red, green, blue, alpha);
        vertex(buffer, new Vector3f(center).add(h).sub(v), sprite.getU1(), sprite.getV1(), red, green, blue, alpha);
        vertex(buffer, new Vector3f(center).sub(h).sub(v), sprite.getU0(), sprite.getV1(), red, green, blue, alpha);
    }

    private static void vertex(VertexConsumer buffer, Vector3f pos, float u, float v, float red, float green, float blue, float alpha)
    {
        buffer.addVertex(pos.x(), pos.y(), pos.z())
                .setUv(u, v)
                .setColor(red, green, blue, alpha)
                .setLight(LightCoordsUtil.FULL_BRIGHT)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setNormal(0, 1, 0);
    }
}
