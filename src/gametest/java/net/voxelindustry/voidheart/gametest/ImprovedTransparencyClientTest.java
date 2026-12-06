package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.CameraType;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.client.render.energy.ley_taint.LeyTaintRenderTypes;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * With Improved Transparency on, every blended render type is drawn in the order independent pass, which crashes on one without OIT pipelines. Draws a
 * panel of each of the mod's blended types, off and on, the ones seen through terrain or only where something covers them behind a stone wall.
 */
public class ImprovedTransparencyClientTest implements FabricClientGameTest
{
    private static final int    PANEL_Z = 0;
    private static final double VIEW_Z  = 8.5;
    private static final double SPACING = 1.25;
    private static final int    SWEEP_FRAMES = 6;
    /** Each panel is drawn twice, the copy behind and to the side so the two overlap. */
    private static final float  OVERLAP_SHIFT = 0.4F;
    private static final float  OVERLAP_DEPTH = 0.3F;

    private enum Format
    {
        POSITION_COLOR, ENTITY, BLOCK
    }

    private record Panel(String name, RenderType type, Format format, int color, AtomicInteger drawn)
    {
    }

    private static volatile List<Panel> panels = List.of();
    private static boolean registered;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var texture = id("textures/misc/ley_taint.png");
        var scene = new ArrayList<Panel>();
        scene.add(panel("glow", VoidHeartRenderTypes.GLOW, Format.POSITION_COLOR, 0xC0FF40C0));
        scene.add(panel("marker", VoidHeartRenderTypes.MARKER, Format.POSITION_COLOR, 0xA04080FF));
        scene.add(panel("fissure_dark", fissure("DARK"), Format.POSITION_COLOR, 0xC0200830));
        scene.add(panel("fissure_light", fissure("LIGHT"), Format.POSITION_COLOR, 0xC0FF8020));
        // The three drawn past terrain stand in the middle, behind one wall
        scene.add(panel("glow_through", VoidHeartRenderTypes.GLOW_THROUGH, Format.POSITION_COLOR, 0xC040FFC0));
        scene.add(panel("silhouette", VoidHeartRenderTypes.SILHOUETTE, Format.ENTITY, 0x598A3DF0));
        scene.add(panel("radiant_through", VoidHeartRenderTypes.radiantThrough(texture), Format.ENTITY, 0xFFFFFFFF));
        scene.add(panel("shadow_realm", VoidHeartRenderTypes.shadowRealm(texture), Format.ENTITY, 0xF0FFFFFF));
        scene.add(panel("radiant", VoidHeartRenderTypes.radiant(texture), Format.ENTITY, 0xFFFFFFFF));
        scene.add(panel("tint", VoidHeartRenderTypes.tint(texture), Format.ENTITY, 0xC0FFFFFF));
        scene.add(panel("shield_runes", VoidHeartRenderTypes.SHIELD_RUNES, Format.ENTITY, 0xFFFFFFFF));
        scene.add(panel("ley_taint_ground", LeyTaintRenderTypes.GROUND, Format.ENTITY, 0xC0FFFFFF));
        scene.add(panel("ley_taint_overlay_block", LeyTaintRenderTypes.OVERLAY_BLOCK, Format.BLOCK, 0xC0FFFFFF));

        context.runOnClient(minecraft ->
        {
            if (!registered)
            {
                LevelRenderEvents.COLLECT_SUBMITS.register(ImprovedTransparencyClientTest::submit);
                registered = true;
            }
        });

        boolean wasImproved = context.computeOnClient(minecraft -> minecraft.options.improvedTransparency().get());
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamemode creative @a");
            var saved = context.computeOnClient(minecraft -> new ClientSettings(minecraft.options.getCameraType(), minecraft.gui.hud.isHidden()));
            try
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                hideGui(context, true);
                clearArea(server, 0);

                double width = (scene.size() - 1) * SPACING;
                // A wall in front of the three middle panels, which draw through terrain or only behind cover
                int wallFrom = (int) Math.floor(x(scene, "glow_through") - 0.5);
                int wallTo = (int) Math.ceil(x(scene, "radiant_through") + 0.5) - 1;
                server.runCommand("fill " + wallFrom + " " + FLAT_FEET + " " + (PANEL_Z + 1) + " " + wallTo + " " + (FLAT_FEET + 2) + " " + (PANEL_Z + 1) + " stone");
                context.waitTicks(5);

                panels = scene;
                for (boolean improved : new boolean[]{false, true})
                {
                    String mode = improved ? "on" : "off";
                    context.runOnClient(minecraft -> minecraft.options.improvedTransparency().set(improved));
                    scene.forEach(panel -> panel.drawn().set(0));
                    aimFrom(context, server, width / 2, FLAT_FEET + 0.5, VIEW_Z, width / 2, FLAT_FEET + 1.5, PANEL_Z, 10);
                    expectClient(context, "Improved Transparency should be " + improved,
                            minecraft -> minecraft.gameRenderer.useImprovedTransparency() == improved);
                    for (var panel : scene)
                        expect(panel.drawn().get() > 0, panel.name() + " was never submitted with Improved Transparency " + improved);
                    context.takeScreenshot("improved-transparency-" + mode);

                    // Close, frozen and in small steps, so overlapping layers that re-sort as the camera moves would show as flicker between frames
                    server.runCommand("tick freeze");
                    for (int step = 0; step < SWEEP_FRAMES; step++)
                    {
                        double feetX = width / 2 - 1.5 + step * 0.12;
                        aimFrom(context, server, feetX, FLAT_FEET + 0.3, PANEL_Z + 4.5 - step * 0.05, width / 2, FLAT_FEET + 1, PANEL_Z, 2);
                        context.takeScreenshot("improved-transparency-" + mode + "-sweep-" + step);
                    }
                    server.runCommand("tick unfreeze");
                }
            }
            finally
            {
                panels = List.of();
                context.runOnClient(minecraft -> minecraft.options.improvedTransparency().set(wasImproved));
                restoreClient(context, server, saved);
            }
        }
    }

    private static Panel panel(String name, RenderType type, Format format, int color)
    {
        return new Panel(name, type, format, color, new AtomicInteger());
    }

    private static double x(List<Panel> scene, String name)
    {
        for (int i = 0; i < scene.size(); i++)
            if (scene.get(i).name().equals(name))
                return i * SPACING;
        throw new IllegalArgumentException(name);
    }

    private static RenderType fissure(String field)
    {
        try
        {
            var holder = Class.forName("net.voxelindustry.voidheart.client.render.energy.fissure.FissureRenderTypes");
            var found = holder.getDeclaredField(field);
            found.setAccessible(true);
            return (RenderType) found.get(null);
        }
        catch (ReflectiveOperationException e)
        {
            throw new AssertionError("FissureRenderTypes." + field + " is gone", e);
        }
    }

    private static void submit(LevelRenderContext context)
    {
        var current = panels;
        if (current.isEmpty())
            return;
        var camera = context.levelState().cameraRenderState.pos;
        var poseStack = context.poseStack();
        for (int i = 0; i < current.size(); i++)
        {
            var panel = current.get(i);
            var corner = new Vec3(i * SPACING - 0.5, FLAT_FEET + 0.5, PANEL_Z + 0.5).subtract(camera);
            poseStack.pushPose();
            poseStack.translate(corner.x, corner.y, corner.z);
            context.submitNodeCollector().submitCustomGeometry(poseStack, panel.type(), (pose, buffer) ->
            {
                panel.drawn().incrementAndGet();
                quad(pose, buffer, panel, OVERLAP_SHIFT, -OVERLAP_DEPTH);
                quad(pose, buffer, panel, 0, 0);
            });
            poseStack.popPose();
        }
    }

    /**
     * A one block square facing south, toward the camera, moved sideways by shift and away from the camera by depth.
     */
    private static void quad(PoseStack.Pose pose, VertexConsumer buffer, Panel panel, float shift, float depth)
    {
        vertex(pose, buffer, panel, shift, 0, depth, 0, 1);
        vertex(pose, buffer, panel, shift + 1, 0, depth, 1, 1);
        vertex(pose, buffer, panel, shift + 1, 1, depth, 1, 0);
        vertex(pose, buffer, panel, shift, 1, depth, 0, 0);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, Panel panel, float x, float y, float z, float u, float v)
    {
        var vertex = buffer.addVertex(pose, x, y, z).setColor(panel.color());
        switch (panel.format())
        {
            case POSITION_COLOR ->
            {
            }
            case ENTITY -> vertex.setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 0, 1);
            case BLOCK -> vertex.setUv(u, v).setLight(LightCoordsUtil.FULL_BRIGHT);
        }
    }
}
