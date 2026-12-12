package net.voxelindustry.voidheart.client.render.mob;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.model.mob.ArmoredConvoyModel;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.client.render.state.ArmoredConvoyRenderState;
import net.voxelindustry.voidheart.client.underway.ConvoyClient;
import net.voxelindustry.voidheart.common.content.underway.convoy.ArmoredConvoy;
import net.voxelindustry.voidheart.common.content.underway.convoy.ConvoyAssembly;
import net.voxelindustry.voidheart.common.content.underway.convoy.ConvoyBalance;
import org.joml.Vector3f;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Draws the Armored Convoy: its head and cars, each where the head's trail puts it, their pieces flying in from the walls as it assembles and back out
 * as it comes apart, and its headlamp. The lamp's face glows through an {@code eyes} layer, and its flare and the cone of its beam through
 * {@link VoidHeartRenderTypes#THRONE_LIGHT}, which its darkness's fog barely thins, so the lamp is what is seen of it in the dark. Four segment models
 * of about 60 boxes, and some 40 quads of light, a frame.
 */
public class ArmoredConvoyRender extends EntityRenderer<ArmoredConvoy, ArmoredConvoyRenderState>
{
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/entity/armored_convoy.png");
    private static final RenderType BODY = RenderTypes.entityCutout(TEXTURE);
    private static final RenderType LAMP = RenderTypes.eyes(Identifier.fromNamespaceAndPath(MODID, "textures/entity/armored_convoy_lamp.png"));

    /** Where a piece's middle sits over the feet once home, in blocks, which its start up the wall is measured from. */
    private static final float PIECE_HOME   = 2.3F;
    /** How high a piece arcs as it flies, in blocks. */
    private static final float ARC          = 1.2F;
    /** The headlamp's face, from the head's middle at its feet, in blocks. */
    private static final float LAMP_FORWARD = 17.6F / ArmoredConvoyModel.UNITS;
    private static final float LAMP_UP      = 30.5F / ArmoredConvoyModel.UNITS;
    private static final int   LAMP_COLOR   = 0xFFE6B0;
    private static final float FLARE_SIZE   = 0.45F;
    private static final int   FLARE_ALPHA  = 170;
    private static final float HALO_SIZE    = 1.5F;
    private static final int   HALO_ALPHA   = 36;
    private static final int   DISC_SIDES   = 12;
    /** Its beam, a cone: how far it reaches, how wide it starts and ends, how bright it starts and how far down it dips. */
    private static final float BEAM_LENGTH  = 11;
    private static final float BEAM_START   = 0.25F;
    private static final float BEAM_END     = 2.4F;
    private static final int   BEAM_ALPHA   = 16;
    private static final int   BEAM_SIDES   = 10;
    private static final float BEAM_DIP     = 0.6F;
    private static final float BEAM_AHEAD_FADE = 0.85F;
    /** Its lamp lights in the last of the assembly, guttering on. */
    private static final float LAMP_FROM    = ConvoyBalance.ASSEMBLING - 20;

    private final ArmoredConvoyModel head;
    private final ArmoredConvoyModel car;

    public ArmoredConvoyRender(EntityRendererProvider.Context context)
    {
        super(context);
        shadowRadius = 0;
        head = new ArmoredConvoyModel(context.bakeLayer(ArmoredConvoyModel.HEAD), true);
        car = new ArmoredConvoyModel(context.bakeLayer(ArmoredConvoyModel.CAR), false);
    }

    @Override
    public ArmoredConvoyRenderState createRenderState()
    {
        return new ArmoredConvoyRenderState();
    }

    @Override
    protected AABB getBoundingBoxForCulling(ArmoredConvoy convoy, float partialTicks)
    {
        return super.getBoundingBoxForCulling(convoy, partialTicks).inflate(ConvoyBalance.BODY_LENGTH + BEAM_LENGTH, 4, ConvoyBalance.BODY_LENGTH + BEAM_LENGTH);
    }

    @Override
    public void extractRenderState(ArmoredConvoy convoy, ArmoredConvoyRenderState state, float partialTicks)
    {
        super.extractRenderState(convoy, state, partialTicks);
        var segments = convoy.segments();
        for (int i = 0; i < segments.length; i++)
        {
            state.segmentX[i] = (float) (segments[i][0] - segments[0][0]);
            state.segmentZ[i] = (float) (segments[i][1] - segments[0][1]);
            state.segmentYaw[i] = i == 0 ? Mth.rotLerp(partialTicks, convoy.yRotO, convoy.getYRot()) : (float) segments[i][2];
        }
        state.stage = convoy.stage();
        float age = Math.max(0, convoy.stageAge() + partialTicks);
        float tick = switch (state.stage)
        {
            case ASSEMBLING -> age;
            case HUNTING -> ConvoyBalance.ASSEMBLING;
            case COMING_APART -> ConvoyAssembly.apart(age);
        };
        state.lamp = Math.clamp((tick - LAMP_FROM) / (ConvoyBalance.ASSEMBLING - LAMP_FROM), 0, 1);
        if (state.lamp < 1 && state.lamp > 0 && Mth.sin(age * 2.3F) > 0.2F)
            state.lamp *= 0.3F;
        if (state.stage == ArmoredConvoy.Stage.COMING_APART)
            state.lamp = 0;

        var walls = tick < ConvoyBalance.ASSEMBLING ? ConvoyClient.walls(convoy) : null;
        float walk = convoy.walkAnimation.position(partialTicks);
        float speed = Math.min(1, convoy.walkAnimation.speed(partialTicks) * 4);
        float bite = convoy.bite(partialTicks);
        for (var segment : state.segments)
        {
            segment.ageInTicks = state.ageInTicks;
            segment.walk = walk;
            segment.walkSpeed = speed;
            segment.bite = bite;
            segment.legs = ConvoyAssembly.legs(tick);
            segment.flesh = ConvoyAssembly.flesh(tick);
            for (int piece = 0; piece < ConvoyAssembly.PIECES; piece++)
            {
                float home = walls == null ? 1 : ConvoyAssembly.home(segment.index, piece, tick);
                float rest = 1 - home;
                segment.pieceShown[piece] = tick >= ConvoyAssembly.launch(segment.index, piece) || walls == null;
                if (walls == null)
                {
                    segment.pieceX[piece] = segment.pieceY[piece] = segment.pieceZ[piece] = segment.pieceSpin[piece] = 0;
                    continue;
                }
                var from = walls.from(segment.index, piece);
                segment.pieceX[piece] = rest * from.x() * ArmoredConvoyModel.UNITS;
                segment.pieceY[piece] = -(rest * (from.y() - PIECE_HOME) + Mth.sin(home * Mth.PI) * ARC) * ArmoredConvoyModel.UNITS;
                segment.pieceZ[piece] = rest * from.z() * ArmoredConvoyModel.UNITS;
                segment.pieceSpin[piece] = rest * ConvoyAssembly.spin(segment.index, piece) * Mth.PI;
            }
        }
    }

    @Override
    public void submit(ArmoredConvoyRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        super.submit(state, poseStack, collector, camera);
        for (int i = 0; i < state.segments.length; i++)
        {
            var model = i == 0 ? head : car;
            poseStack.pushPose();
            poseStack.translate(state.segmentX[i], 0, state.segmentZ[i]);
            poseStack.rotate(Axis.YP.rotationDegrees(180 - state.segmentYaw[i]));
            poseStack.scale(-2, -2, 2);
            collector.submitModel(model, state.segments[i], poseStack, BODY, state.lightCoords, OverlayTexture.NO_OVERLAY, -1, null, 0);
            if (i == 0 && state.lamp > 0)
                collector.submitModel(model, state.segments[i], poseStack, LAMP, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                        ARGB.white(state.lamp), null, 0);
            poseStack.popPose();
        }
        if (state.lamp > 0)
            submitLamp(state, poseStack, collector, camera);
    }

    /** The headlamp's flare facing the camera, and its beam ahead as crossed sheets fading out along it. */
    private static void submitLamp(ArmoredConvoyRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        float yaw = state.segmentYaw[0] * Mth.DEG_TO_RAD;
        var forward = new Vector3f(-Mth.sin(yaw), 0, Mth.cos(yaw));
        var lamp = new Vector3f(forward).mul(LAMP_FORWARD).add(0, LAMP_UP, 0);
        var toCamera = new Vector3f((float) (camera.pos.x - state.x), (float) (camera.pos.y - state.y), (float) (camera.pos.z - state.z)).sub(lamp);
        if (toCamera.lengthSquared() < 1e-4F)
            return;
        toCamera.normalize();
        var right = new Vector3f(toCamera).cross(0, 1, 0);
        if (right.lengthSquared() < 1e-4F)
            right.set(1, 0, 0);
        right.normalize();
        var up = new Vector3f(right).cross(toCamera).normalize();
        // Brighter seen from ahead, where the lamp looks straight at the camera
        float facing = Math.max(0, toCamera.dot(forward));
        float lit = state.lamp;
        collector.submitCustomGeometry(poseStack, VoidHeartRenderTypes.THRONE_LIGHT, (pose, buffer) ->
        {
            disc(pose, buffer, lamp, right, up, HALO_SIZE * (0.6F + facing), (int) (HALO_ALPHA * lit * (0.4F + facing)));
            disc(pose, buffer, lamp, right, up, FLARE_SIZE, (int) (FLARE_ALPHA * lit));
            // Seen from ahead its beam would lie over everything; the flare tells it then
            beam(pose, buffer, lamp, forward, (int) (BEAM_ALPHA * lit * (1 - BEAM_AHEAD_FADE * facing)));
        });
    }

    private static void disc(PoseStack.Pose pose, VertexConsumer buffer, Vector3f at, Vector3f right, Vector3f up, float radius, int alpha)
    {
        if (alpha <= 0)
            return;
        int middle = ARGB.color(alpha, LAMP_COLOR);
        int rim = LAMP_COLOR;
        for (int i = 0; i < DISC_SIDES; i++)
        {
            float a = Mth.TWO_PI * i / DISC_SIDES, b = Mth.TWO_PI * (i + 1) / DISC_SIDES;
            buffer.addVertex(pose, at.x, at.y, at.z).setColor(middle);
            buffer.addVertex(pose, at.x + (right.x * Mth.cos(a) + up.x * Mth.sin(a)) * radius, at.y + (right.y * Mth.cos(a) + up.y * Mth.sin(a)) * radius,
                    at.z + (right.z * Mth.cos(a) + up.z * Mth.sin(a)) * radius).setColor(rim);
            buffer.addVertex(pose, at.x + (right.x * Mth.cos(b) + up.x * Mth.sin(b)) * radius, at.y + (right.y * Mth.cos(b) + up.y * Mth.sin(b)) * radius,
                    at.z + (right.z * Mth.cos(b) + up.z * Mth.sin(b)) * radius).setColor(rim);
            buffer.addVertex(pose, at.x, at.y, at.z).setColor(middle);
        }
    }

    private static void beam(PoseStack.Pose pose, VertexConsumer buffer, Vector3f from, Vector3f forward, int alpha)
    {
        if (alpha <= 0)
            return;
        var far = new Vector3f(forward).mul(BEAM_LENGTH).add(from).add(0, -BEAM_DIP, 0);
        var axis = new Vector3f(far).sub(from).normalize();
        var a = new Vector3f(axis.z, 0, -axis.x).normalize();
        var b = new Vector3f(axis).cross(a).normalize();
        int near = ARGB.color(alpha, LAMP_COLOR);
        for (int side = 0; side < BEAM_SIDES; side++)
        {
            float t0 = Mth.TWO_PI * side / BEAM_SIDES, t1 = Mth.TWO_PI * (side + 1) / BEAM_SIDES;
            var r0 = new Vector3f(a).mul(Mth.cos(t0)).add(new Vector3f(b).mul(Mth.sin(t0)));
            var r1 = new Vector3f(a).mul(Mth.cos(t1)).add(new Vector3f(b).mul(Mth.sin(t1)));
            buffer.addVertex(pose, from.x + r0.x * BEAM_START, from.y + r0.y * BEAM_START, from.z + r0.z * BEAM_START).setColor(near);
            buffer.addVertex(pose, from.x + r1.x * BEAM_START, from.y + r1.y * BEAM_START, from.z + r1.z * BEAM_START).setColor(near);
            buffer.addVertex(pose, far.x + r1.x * BEAM_END, far.y + r1.y * BEAM_END, far.z + r1.z * BEAM_END).setColor(LAMP_COLOR);
            buffer.addVertex(pose, far.x + r0.x * BEAM_END, far.y + r0.y * BEAM_END, far.z + r0.z * BEAM_END).setColor(LAMP_COLOR);
        }
    }

    /** @return the vector across a segment that its model's +x runs along, for a yaw in degrees */
    public static Vec3 across(float yaw)
    {
        float radians = yaw * Mth.DEG_TO_RAD;
        return new Vec3(Mth.cos(radians), 0, Mth.sin(radians));
    }
}
