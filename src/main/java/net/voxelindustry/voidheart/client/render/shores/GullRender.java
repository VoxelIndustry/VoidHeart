package net.voxelindustry.voidheart.client.render.shores;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.client.model.mob.ModelBoxes;
import net.voxelindustry.voidheart.client.shores.ShoreGulls;
import net.voxelindustry.voidheart.client.util.GameClock;
import net.voxelindustry.voidheart.common.world.shores.GullFlight;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;

import java.util.ArrayList;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The coast's gulls, each bird of every flock near the eye drawn where {@link GullFlight} puts it: a small blocky gull, bone-white with soot-black
 * wingtips, its wings folded along its back while it stands and pecks, half spread on a hop and beating or gliding in flight.
 * <p>
 * Entity cutout, opaque and lit by the world's light where each bird is. Each frame draws a handful of boxes a bird, about a hundred birds at most with
 * every flock of a dominion in sight; the model is baked once and posed bird by bird inside one draw, so no pose leaks from one bird to the next.
 */
public final class GullRender
{
    /** How far from the eye a bird is drawn. */
    static final double VIEW = 128;
    /** How far a folded wing lies swept back, and drooped down the bird's side, in degrees. */
    static final float  FOLD_BACK  = 90;
    static final float  FOLD_DROOP = 20;
    /** How far the head dips to peck, in degrees. */
    static final float  PECK_DIP   = 55;
    /** The least block light a bird takes, as the sea-fret's puffs do, so a gull never reads as a black speck against the haze. */
    static final int    LEAST_LIGHT = 8;

    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/entity/shores/gull.png");
    private static final RenderType TYPE    = RenderTypes.entityCutout(TEXTURE);

    private static ModelPart root;
    private static ModelPart head;
    private static ModelPart legs;
    private static ModelPart leftWing;
    private static ModelPart rightWing;

    private GullRender()
    {
    }

    public static void register()
    {
        LevelRenderEvents.COLLECT_SUBMITS.register(GullRender::collectSubmits);
    }

    /** The gull's boxes, in pixels, facing +z with its feet at the origin and y down, as entity models are built. */
    static LayerDefinition layer()
    {
        var mesh = new MeshDefinition();
        var parts = mesh.getRoot();
        parts.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-1, -3, -2, 2, 2, 4), PartPose.ZERO);
        parts.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(0, 6).addBox(-1, -3, -4, 2, 1, 2), PartPose.ZERO);
        parts.addOrReplaceChild("legs", CubeListBuilder.create().texOffs(8, 6).addBox(-0.5F, -1, -0.5F, 1, 1, 1), PartPose.ZERO);
        var neck = parts.addOrReplaceChild("head", CubeListBuilder.create().texOffs(12, 0).addBox(-1, -2, 0, 2, 2, 2), PartPose.offset(0, -2.5F, 1.5F));
        neck.addOrReplaceChild("beak", CubeListBuilder.create().texOffs(20, 0).addBox(-0.5F, -1, 2, 1, 1, 1), PartPose.ZERO);
        parts.addOrReplaceChild("left_wing", CubeListBuilder.create().texOffs(0, 10).addBox(0, 0, -1.5F, 4, 0, 3, ModelBoxes.TOP),
                PartPose.offset(1, -3.05F, 0.5F));
        parts.addOrReplaceChild("right_wing", CubeListBuilder.create().texOffs(0, 10).mirror().addBox(-4, 0, -1.5F, 4, 0, 3, ModelBoxes.TOP),
                PartPose.offset(-1, -3.05F, 0.5F));
        return LayerDefinition.create(mesh, 32, 16);
    }

    private static void bake()
    {
        if (root != null)
            return;
        root = layer().bakeRoot();
        head = root.getChild("head");
        legs = root.getChild("legs");
        leftWing = root.getChild("left_wing");
        rightWing = root.getChild("right_wing");
    }

    private static void collectSubmits(LevelRenderContext context)
    {
        var level = Minecraft.getInstance().level;
        if (level == null || level.dimension() != VoidShores.WORLD_KEY || ShoreGulls.flights().isEmpty())
            return;
        var levelState = context.levelState();
        double now = GameClock.exact(level.getGameTime(), levelState.worldPartialTicks);
        var camera = levelState.cameraRenderState.pos;
        var ground = ShoreGulls.ground(level);
        var poses = new ArrayList<GullFlight.Pose>();
        for (var flight : ShoreGulls.flights())
        {
            // A resting flock far off is skipped whole; the few flying are looked at bird by bird
            if (flight.resting(now) && Math.hypot(flight.toX() + 0.5 - camera.x, flight.toZ() + 0.5 - camera.z) > VIEW + GullFlight.REST)
                continue;
            for (int bird = 0; bird < flight.birds(); bird++)
            {
                var pose = GullFlight.at(flight, bird, now, ground);
                double dx = pose.x() - camera.x, dy = pose.y() - camera.y, dz = pose.z() - camera.z;
                if (dx * dx + dy * dy + dz * dz <= VIEW * VIEW)
                    poses.add(pose);
            }
        }
        if (poses.isEmpty())
            return;
        bake();
        context.submitNodeCollector().submitCustomGeometry(context.poseStack(), TYPE, (pose, buffer) ->
        {
            var stack = new PoseStack();
            stack.mulPose(pose.pose());
            var cursor = new BlockPos.MutableBlockPos();
            for (var bird : poses)
            {
                cursor.set(Mth.floor(bird.x()), Mth.floor(bird.y() + 0.2), Mth.floor(bird.z()));
                int light = LightCoordsUtil.getLightCoords(level, cursor);
                light = LightCoordsUtil.pack(Math.max(LEAST_LIGHT, LightCoordsUtil.block(light)), LightCoordsUtil.sky(light));
                pose(bird);
                stack.pushPose();
                stack.translate(bird.x() - camera.x, bird.y() - camera.y, bird.z() - camera.z);
                stack.rotateDegrees(Axis.YP, -bird.yaw());
                stack.rotateDegrees(Axis.XP, bird.pitch());
                stack.rotateDegrees(Axis.ZP, bird.roll());
                stack.scale(-1, -1, 1);
                root.render(stack, buffer, light, OverlayTexture.NO_OVERLAY);
                stack.popPose();
            }
        });
    }

    /** Sets the model's wings, head and legs for one bird. */
    private static void pose(GullFlight.Pose bird)
    {
        legs.visible = bird.grounded();
        head.xRot = -bird.peck() * PECK_DIP * Mth.DEG_TO_RAD;
        if (bird.folded())
        {
            leftWing.yRot = FOLD_BACK * Mth.DEG_TO_RAD;
            rightWing.yRot = -FOLD_BACK * Mth.DEG_TO_RAD;
            leftWing.zRot = FOLD_DROOP * Mth.DEG_TO_RAD;
            rightWing.zRot = -FOLD_DROOP * Mth.DEG_TO_RAD;
        }
        else
        {
            leftWing.yRot = 0;
            rightWing.yRot = 0;
            leftWing.zRot = -bird.wings() * Mth.DEG_TO_RAD;
            rightWing.zRot = bird.wings() * Mth.DEG_TO_RAD;
        }
    }
}
