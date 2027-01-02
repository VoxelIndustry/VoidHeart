package net.voxelindustry.voidheart.client.body.bearing;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.voxelindustry.voidheart.client.armor.VoidArmorLook;
import net.voxelindustry.voidheart.common.content.body.Body;
import net.voxelindustry.voidheart.common.content.body.BodyExtension;
import net.voxelindustry.voidheart.common.content.body.bearing.Bearing;
import net.voxelindustry.voidheart.common.content.body.bearing.Splinters;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The black splinters that hang in a broken ring behind the head of whoever has The Bearing, each with a vein of gold in it while somebody kneels to them. They
 * trail the head as it turns, and only lean a little as it looks up or down.
 */
public class SplinterLayer extends RenderLayer<AvatarRenderState, PlayerModel>
{
    public static final RenderStateDataKey<Look> KEY = RenderStateDataKey.create(() -> MODID + ":splinters");

    private static final RenderType BODY = RenderTypes.entityCutout(texture("splinters"));
    private static final RenderType VEIN = RenderTypes.eyes(texture("splinters_lit"));
    /** Blended rather than added, or it washes out white against the day. */
    private static final RenderType HALO = RenderTypes.eyes(texture("splinters_halo"));

    private static final int   SHEET = 32;
    private static final float PIXEL = 1 / 16F;
    private static final float HEAD_MIDDLE = 4, BEHIND = 6.5F, LOOKS_DOWN = 0.35F, LOOKS_UP = 0.65F, CROOKED = 7;
    private static final float BOBS = 0.45F, BOB_PACE = 0.045F, SWAYS = 1.6F, SWAY_PACE = 0.03F;
    /** How far a lit one rises out of the ring, in pixels. */
    private static final float RISES = 0.8F;
    private static final float HALO_WIDE = 11, HALO_OVER = 5, HALO_BACK = 0.9F;
    private static final int   HALO_TINT = 0xFFA43C;
    private static final float HALO_STRENGTH = 0.55F;
    /** Before the splinters themselves, whichever side it is seen from. */
    private static final int   HALO_ORDER = -1;

    private static final List<List<ModelPart.Cube>> CUBES = SplinterRing.SPLINTERS.stream().map(SplinterLayer::cubes).toList();

    private static final Map<UUID, SplinterDrift> DRIFTS = new HashMap<>();

    public record Look(float[] trails, float[] lights, float age)
    {
    }

    public SplinterLayer(RenderLayerParent<AvatarRenderState, PlayerModel> renderer)
    {
        super(renderer);
    }

    private static Identifier texture(String name)
    {
        return Identifier.fromNamespaceAndPath(MODID, "textures/entity/body/" + name + ".png");
    }

    public static void register()
    {
        ClientTickEvents.END_CLIENT_TICK.register(SplinterLayer::tick);
    }

    private static void tick(Minecraft minecraft)
    {
        if (minecraft.level == null)
        {
            DRIFTS.clear();
            return;
        }
        if (minecraft.isPaused())
            return;
        DRIFTS.keySet().removeIf(id -> minecraft.level.getPlayerByUUID(id) == null);
        for (var player : minecraft.level.players())
            if (Body.bears(player, BodyExtension.BEARING))
                DRIFTS.computeIfAbsent(player.getUUID(), id -> new SplinterDrift()).tick(player.getYHeadRot(), player.getAttachedOrElse(Bearing.LIT, 0));
    }

    public static @Nullable Look of(Player player, float partialTicks)
    {
        var drift = DRIFTS.get(player.getUUID());
        if (drift == null || !Body.bears(player, BodyExtension.BEARING) || VoidArmorLook.of(player, partialTicks).shown())
            return null;
        var trails = new float[Splinters.COUNT];
        var lights = new float[Splinters.COUNT];
        for (int splinter = 0; splinter < Splinters.COUNT; splinter++)
        {
            trails[splinter] = drift.trail(splinter, partialTicks);
            lights[splinter] = drift.light(splinter, partialTicks);
        }
        return new Look(trails, lights, player.tickCount + partialTicks);
    }

    private static List<ModelPart.Cube> cubes(SplinterRing.Splinter splinter)
    {
        var cubes = new ArrayList<ModelPart.Cube>();
        for (var piece : splinter.pieces())
        {
            int u = (piece.from() * 5 + splinter.length() * 3) % 20, v = (piece.from() * 3 + (int) Math.abs(splinter.degrees())) % 24;
            cubes.add(new ModelPart.Cube(u, v, piece.aside() - piece.wide() / 2F, -piece.to(), piece.ahead() - piece.deep() / 2F,
                    piece.wide(), piece.to() - piece.from(), piece.deep(), 0, 0, 0, false, SHEET, SHEET, EnumSet.allOf(Direction.class)));
        }
        return List.copyOf(cubes);
    }

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot)
    {
        var look = state.getData(KEY);
        if (look == null || state.isInvisible || state.hasPose(Pose.SLEEPING))
            return;
        var poses = new PoseStack.Pose[Splinters.COUNT];
        boolean glows = false;
        for (int splinter = 0; splinter < poses.length; splinter++)
        {
            pose.pushPose();
            hang(pose, look, splinter);
            poses[splinter] = pose.last().copy();
            pose.popPose();
            glows |= look.lights()[splinter] > 0;
        }
        collector.submitCustomGeometry(pose, BODY, (last, buffer) ->
        {
            for (int splinter = 0; splinter < poses.length; splinter++)
                compile(poses[splinter], buffer, splinter, light, -1);
        });
        if (!glows)
            return;
        collector.submitCustomGeometry(pose, VEIN, (last, buffer) ->
        {
            for (int splinter = 0; splinter < poses.length; splinter++)
                if (look.lights()[splinter] > 0)
                    compile(poses[splinter], buffer, splinter, LightCoordsUtil.FULL_BRIGHT, ARGB.white(look.lights()[splinter]));
        });
        collector.order(HALO_ORDER).submitCustomGeometry(pose, HALO, (last, buffer) ->
        {
            for (int splinter = 0; splinter < poses.length; splinter++)
                if (look.lights()[splinter] > 0)
                    halo(poses[splinter], buffer, SplinterRing.SPLINTERS.get(splinter).length(), look.lights()[splinter]);
        });
    }

    private void hang(PoseStack pose, Look look, int number)
    {
        var splinter = SplinterRing.SPLINTERS.get(number);
        var head = getParentModel().head;
        float phase = number * 2.4F;
        float bob = Mth.sin(look.age() * BOB_PACE + phase) * BOBS, sway = Mth.sin(look.age() * SWAY_PACE + phase * 1.7F) * SWAYS;
        getParentModel().root().translateAndRotate(pose);
        pose.translate(head.x * PIXEL, head.y * PIXEL, head.z * PIXEL);
        pose.rotate(Axis.YP.rotation(head.yRot + look.trails()[number] * Mth.DEG_TO_RAD));
        pose.rotate(Axis.XP.rotation(head.xRot * (head.xRot < 0 ? LOOKS_UP : LOOKS_DOWN)));
        pose.translate(0, -HEAD_MIDDLE * PIXEL, BEHIND * PIXEL);
        pose.rotate(Axis.ZP.rotationDegrees(CROOKED + splinter.degrees() + sway));
        pose.translate(0, -(splinter.inner() + bob + RISES * look.lights()[number]) * PIXEL, 0);
    }

    private static void compile(PoseStack.Pose pose, VertexConsumer buffer, int splinter, int light, int color)
    {
        for (var cube : CUBES.get(splinter))
            cube.compile(pose, buffer, light, OverlayTexture.NO_OVERLAY, color);
    }

    private static void halo(PoseStack.Pose pose, VertexConsumer buffer, int length, float strength)
    {
        float wide = HALO_WIDE / 2 * PIXEL, low = HALO_OVER * PIXEL, high = -(length + HALO_OVER) * PIXEL, back = HALO_BACK * PIXEL;
        int color = ARGB.color(strength * HALO_STRENGTH, HALO_TINT);
        corner(pose, buffer, -wide, low, back, 0, 1, color);
        corner(pose, buffer, wide, low, back, 1, 1, color);
        corner(pose, buffer, wide, high, back, 1, 0, color);
        corner(pose, buffer, -wide, high, back, 0, 0, color);
    }

    private static void corner(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, float u, float v, int color)
    {
        buffer.addVertex(pose, x, y, z).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT)
                .setNormal(pose, 0, 0, -1);
    }
}
