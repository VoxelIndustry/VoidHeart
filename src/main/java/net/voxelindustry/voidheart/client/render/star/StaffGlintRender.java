package net.voxelindustry.voidheart.client.render.star;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.common.content.star.StarGlimmer;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * The star a Rune Staff is linked to, glinting in its head: the crystal there takes the star's colour, bright while it holds its brilliance and an ember once
 * it is spent, with a small cross of light over it that now and then flashes longer. Drawn over the staff's flat model on both faces, the crystal solid and
 * the cross only added to what is behind it. A staff whose star is gone shows its own crystal.
 */
public final class StaffGlintRender implements SpecialModelRenderer<StarGlimmer>
{
    private static final RenderType CRYSTAL = RenderTypes.entityCutout(StarBrush.texture("fang_strike"));
    private static final RenderType CROSS   = VoidHeartRenderTypes.radiant(StarBrush.texture("star_light"));

    /** The crystal's pixels on the staff's sprite, from its top left, and how much darker than its brightest each is, in hundredths. */
    private static final int[][] PIXELS = { { 12, 4, 0 }, { 11, 4, 18 }, { 12, 5, 34 } };
    /** A white texel inside the first strike's cross, for the crystal's own colour. */
    private static final float   WHITE_U  = 7.5F / 80;
    private static final float   WHITE_V  = 23.5F / 32;
    private static final int     MIDDLE_X = 12;
    private static final int     MIDDLE_Y = 4;
    private static final float   SPENT    = 0.3F;
    private static final float   FULL     = 0.86F;
    /** How far a spent star's ember sinks and wells up, and how long that takes. */
    private static final float   BREATH         = 0.1F;
    private static final float   BREATH_SECONDS = 3;

    // The cross: how bright a star must be for its first and second pixels out, how lit each is, and its flash
    private static final int     FIRST_ARM     = 2;
    private static final int     SECOND_ARM    = 6;
    private static final int     MIDDLE_ALPHA  = 140;
    private static final int[]   ARM_ALPHA     = { 235, 130, 70 };
    /** A whole texel of the speckled light. */
    private static final float   LIGHT_AT      = 0.5F / 16;
    private static final float   ARM_SHADE     = 0.72F;
    private static final float   FLASH_EVERY   = 3.4F;
    private static final float   FLASH_SECONDS = 0.22F;

    /** The faces of a sprite's extruded model, and how far off them the crystal and the light over it sit. */
    private static final float   FRONT = 8.5F / 16;
    private static final float   BACK  = 7.5F / 16;
    private static final float   LIFT  = 0.002F;

    private static final Map<UUID, StarGlimmer> GLIMMERS = new HashMap<>();

    /** Whether it never moves, as in screens, whose slots keep what they first drew. */
    private final boolean still;

    private StaffGlintRender(boolean still)
    {
        this.still = still;
    }

    public static void register()
    {
        ClientPlayNetworking.registerGlobalReceiver(StarGlimmer.Told.TYPE, (payload, context) -> payload.changes().forEach(change ->
                change.glimmer().ifPresentOrElse(glimmer -> GLIMMERS.put(change.owner(), glimmer), () -> GLIMMERS.remove(change.owner()))));
    }

    public static void clear()
    {
        GLIMMERS.clear();
    }

    @Override
    public @Nullable StarGlimmer extractArgument(ItemStack stack)
    {
        return shownBy(stack);
    }

    /** What of its star a staff shows, or null for one with none. */
    public static @Nullable StarGlimmer shownBy(ItemStack stack)
    {
        var link = stack.get(VoidHeartDataComponents.STAR_LINK);
        return link == null ? null : GLIMMERS.get(link.owner());
    }

    @Override
    public void submit(@Nullable StarGlimmer glimmer, PoseStack poseStack, SubmitNodeCollector collector, int lightCoords, int overlayCoords, boolean hasFoil, int outlineColor)
    {
        if (glimmer == null)
            return;
        double seconds = still ? 0 : Util.getMillis() / 1000.0;
        float heat = glimmer.heat() / (float) StarGlimmer.HEAT_STEPS;
        float bright = glimmer.brightness() / (float) StarGlimmer.STEPS;
        float ember = glimmer.brightness() > 1 || still ? 0 : BREATH * Math.round(Mth.sin((float) (seconds % BREATH_SECONDS / BREATH_SECONDS) * Mth.TWO_PI) * 2) / 2F;
        float shade = Mth.lerp(bright, SPENT, FULL) + ember;
        collector.submitCustomGeometry(poseStack, CRYSTAL, (pose, buffer) ->
        {
            for (var pixel : PIXELS)
                both(buffer, pose, pixel[0], pixel[1], LIFT, WHITE_U, WHITE_V, StarColors.shade(shade - pixel[2] / 100F, heat));
        });
        boolean flashes = !still && glimmer.brightness() >= SECOND_ARM && seconds % FLASH_EVERY < FLASH_SECONDS;
        int arms = (glimmer.brightness() >= FIRST_ARM ? 1 : 0) + (glimmer.brightness() >= SECOND_ARM ? 1 : 0) + (flashes ? 1 : 0);
        if (arms == 0)
            return;
        int color = StarColors.shade(ARM_SHADE, heat);
        collector.submitCustomGeometry(poseStack, CROSS, (pose, buffer) ->
        {
            both(buffer, pose, MIDDLE_X, MIDDLE_Y, LIFT * 2, LIGHT_AT, LIGHT_AT, ARGB.color(MIDDLE_ALPHA, color));
            for (int out = 1; out <= arms; out++)
            {
                int lit = ARGB.color(ARM_ALPHA[out - 1], color);
                both(buffer, pose, MIDDLE_X + out, MIDDLE_Y, LIFT * 2, LIGHT_AT, LIGHT_AT, lit);
                both(buffer, pose, MIDDLE_X - out, MIDDLE_Y, LIFT * 2, LIGHT_AT, LIGHT_AT, lit);
                both(buffer, pose, MIDDLE_X, MIDDLE_Y + out, LIFT * 2, LIGHT_AT, LIGHT_AT, lit);
                both(buffer, pose, MIDDLE_X, MIDDLE_Y - out, LIFT * 2, LIGHT_AT, LIGHT_AT, lit);
            }
        });
    }

    private static void both(VertexConsumer buffer, PoseStack.Pose pose, int x, int y, float lift, float u, float v, int color)
    {
        float x0 = x / 16F, x1 = (x + 1) / 16F, y0 = 1 - (y + 1) / 16F, y1 = 1 - y / 16F;
        square(buffer, pose, x0, x1, y0, y1, FRONT + lift, u, v, color);
        square(buffer, pose, x1, x0, y0, y1, BACK - lift, u, v, color);
    }

    private static void square(VertexConsumer buffer, PoseStack.Pose pose, float x0, float x1, float y0, float y1, float z, float u, float v, int color)
    {
        vertex(buffer, pose, x0, y0, z, u, v, color);
        vertex(buffer, pose, x1, y0, z, u, v, color);
        vertex(buffer, pose, x1, y1, z, u, v, color);
        vertex(buffer, pose, x0, y1, z, u, v, color);
    }

    private static void vertex(VertexConsumer buffer, PoseStack.Pose pose, float x, float y, float z, float u, float v, int color)
    {
        buffer.addVertex(pose, x, y, z).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(0, 1, 0);
    }

    @Override
    public void getExtents(Consumer<Vector3fc> output)
    {
        for (var x = 0; x < 2; x++)
            for (var y = 0; y < 2; y++)
                for (var z = 0; z < 2; z++)
                    output.accept(new Vector3f(x, y, z == 0 ? BACK : FRONT));
    }

    /** @param still whether it never moves, for screens */
    public record Unbaked(boolean still) implements SpecialModelRenderer.Unbaked<StarGlimmer>
    {
        public static final MapCodec<Unbaked> MAP_CODEC = Codec.BOOL.optionalFieldOf("still", false).xmap(Unbaked::new, Unbaked::still);

        @Override
        public SpecialModelRenderer<StarGlimmer> bake(SpecialModelRenderer.BakingContext context)
        {
            return new StaffGlintRender(still);
        }

        @Override
        public MapCodec<Unbaked> type()
        {
            return MAP_CODEC;
        }
    }
}
