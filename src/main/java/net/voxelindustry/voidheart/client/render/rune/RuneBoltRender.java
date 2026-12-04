package net.voxelindustry.voidheart.client.render.rune;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.common.content.rune.RuneBolt;
import net.voxelindustry.voidheart.common.content.rune.RuneCasting;

/**
 * A flying rune: its element's character of the Kernacian script facing the camera and turning slowly, lit with a halo behind it like the forge's runes.
 * Two emissive quads that never write depth, so they never fight each other.
 */
public class RuneBoltRender extends EntityRenderer<RuneBolt, RuneBoltRender.State>
{
    private static final RenderType TYPE = RenderTypes.entityTranslucentEmissive(TextureAtlas.LOCATION_PARTICLES);

    private static final Identifier HALO = Identifier.fromNamespaceAndPath(VoidHeart.MODID, "rune_halo");

    private static final float GLYPH_HALF  = 0.2F;
    private static final float HALO_HALF   = GLYPH_HALF * 2.6F;
    private static final int   HALO_ALPHA  = 0x90;
    private static final float GLYPH_WHITE = 0.3F;
    private static final float TURN_SPEED  = 9;

    public RuneBoltRender(EntityRendererProvider.Context context)
    {
        super(context);
    }

    public static class State extends EntityRenderState
    {
        public int character;
        public int rgb;
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(RuneBolt bolt, State state, float partialTicks)
    {
        super.extractRenderState(bolt, state, partialTicks);
        state.character = bolt.character();
        state.rgb = RuneCasting.rgb(bolt.cast().element());
    }

    @Override
    protected int getBlockLightLevel(RuneBolt entity, BlockPos pos)
    {
        return 15;
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        var atlas = Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.PARTICLES);
        var glyph = atlas.getSprite(Identifier.fromNamespaceAndPath(VoidHeart.MODID, "glyph" + (state.character + 1)));
        var halo = atlas.getSprite(HALO);
        int lit = ARGB.srgbLerp(GLYPH_WHITE, 0xFF000000 | state.rgb, 0xFFFFFFFF);

        poseStack.pushPose();
        poseStack.translate(0, state.boundingBoxHeight / 2, 0);
        poseStack.rotate(camera.orientation);
        poseStack.rotate(Axis.ZP.rotationDegrees(state.ageInTicks * TURN_SPEED));
        collector.submitCustomGeometry(poseStack, TYPE, (pose, buffer) ->
        {
            quad(pose, buffer, HALO_HALF, halo, ARGB.color(HALO_ALPHA, state.rgb));
            quad(pose, buffer, GLYPH_HALF, glyph, lit);
        });
        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }

    private static void quad(PoseStack.Pose pose, VertexConsumer buffer, float half, TextureAtlasSprite sprite, int color)
    {
        vertex(pose, buffer, -half, -half, sprite.getU0(), sprite.getV1(), color);
        vertex(pose, buffer, half, -half, sprite.getU1(), sprite.getV1(), color);
        vertex(pose, buffer, half, half, sprite.getU1(), sprite.getV0(), color);
        vertex(pose, buffer, -half, half, sprite.getU0(), sprite.getV0(), color);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float u, float v, int color)
    {
        buffer.addVertex(pose, x, y, 0).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT)
                .setNormal(pose, 0, 1, 0);
    }
}
