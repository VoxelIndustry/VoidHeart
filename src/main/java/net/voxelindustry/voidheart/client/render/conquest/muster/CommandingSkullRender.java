package net.voxelindustry.voidheart.client.render.conquest.muster;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.client.render.overgrowth.LumpRender;
import net.voxelindustry.voidheart.client.render.overgrowth.Lumps;
import net.voxelindustry.voidheart.client.util.GameClock;
import net.voxelindustry.voidheart.common.content.conquest.muster.CommandingSkull;
import net.voxelindustry.voidheart.common.content.conquest.muster.MusterBalance;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** Draws a commanding skull as far as it is cast, its eyes coming up as it wakes and the sheets of its instructions hanging off it. */
public class CommandingSkullRender extends EntityRenderer<CommandingSkull, CommandingSkullRender.State>
{
    static final         RenderType BODY = RenderTypes.entityCutout(sheet("commanding_skull"));
    private static final RenderType GLOW = RenderTypes.eyes(sheet("commanding_skull_glow"));

    private static final int   SHEET = 128, TILE = 16;
    static final float         PX = 1 / 16F;
    /** How it rides the air, in blocks and in ticks, and how far it nods on a beat and leans into its way, in degrees. */
    private static final float RIDES = 0.05F, NODS = 5, LEANS = 90, SHAKES = 9;
    private static final int   LOOPS = 24000;
    /** What its sparks keep of their light while it sleeps, and how low its eyes gutter while it is stuck. */
    private static final float ASLEEP = 0.55F, GUTTERS = 0.35F;

    /** What each eye throws on the bone round it: where on its face, how wide, and where that lies on the glowing sheet, in pixels. */
    private static final float EYES_APART = 2.5F, EYES_UP = 1.5F, HALO_OUT = 5.06F, HALO = 2.5F, HALO_U = 80, HALO_V = 32;

    private static final Map<Integer, List<Lumps.Face<SkullShape.Kind>>> SKULLS = new HashMap<>();

    public static class State extends EntityRenderState
    {
        int      pieces, seed;
        long     card;
        boolean  lit, hooded;
        float    yaw, time, glow, shaken;
        Vector3f going = new Vector3f();
    }

    public CommandingSkullRender(EntityRendererProvider.Context context)
    {
        super(context);
        shadowRadius = 0.3F;
    }

    private static Identifier sheet(String name)
    {
        return Identifier.fromNamespaceAndPath(MODID, "textures/entity/conquest/" + name + ".png");
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(CommandingSkull skull, State state, float partialTicks)
    {
        super.extractRenderState(skull, state, partialTicks);
        state.pieces = skull.pieces();
        state.seed = skull.squad();
        state.card = skull.card();
        state.lit = skull.lit();
        state.hooded = !state.lit && state.pieces >= MusterBalance.HOODED;
        state.yaw = skull.getYRot(partialTicks);
        state.time = GameClock.looping(skull.level().getGameTime(), partialTicks, LOOPS);
        state.glow = skull.glow(partialTicks) * (skull.troubled() ? gutters(state.time) : 1);
        state.shaken = skull.shaken(partialTicks);
        var going = skull.going(partialTicks);
        state.going.set((float) going.x, (float) going.y, (float) going.z).rotateY(state.yaw * Mth.DEG_TO_RAD);
    }

    /** Uneven, as a flame short of air. */
    static float gutters(float time)
    {
        return Mth.lerp(0.5F + 0.5F * Mth.sin(time * 0.9F) * Mth.sin(time * 0.37F + 1), GUTTERS, 1);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        draw(state, poseStack, collector);
        super.submit(state, poseStack, collector, camera);
    }

    static void draw(State state, PoseStack poseStack, SubmitNodeCollector collector)
    {
        float awake = state.lit ? state.glow : 0, beat = state.time % PunchedSheets.BEAT, phase = state.seed * 2.1F;
        poseStack.pushPose();
        poseStack.translate(0, -SkullShape.REST * PX + awake * RIDES * Mth.sin(state.time * 0.11F + phase), 0);
        poseStack.rotate(Axis.YP.rotationDegrees(-state.yaw + state.shaken * SHAKES * Mth.sin(state.time * 2.7F)));
        poseStack.rotate(Axis.XP.rotationDegrees(Math.min(LEANS / 6, state.going.z * LEANS) + awake * NODS * (float) Math.exp(-beat / 3)));
        poseStack.rotate(Axis.ZP.rotationDegrees(awake * 2 * Mth.sin(state.time * 0.07F + phase) + state.shaken * SHAKES * Mth.cos(state.time * 3.1F)));

        var faces = SKULLS.computeIfAbsent(Math.floorMod(state.seed, SkullShape.LOOKS) * (MusterBalance.PIECES + 1) + state.pieces,
                key -> SkullShape.skull(key % (MusterBalance.PIECES + 1), key / (MusterBalance.PIECES + 1)));
        collector.submitCustomGeometry(poseStack, BODY, (pose, buffer) ->
        {
            for (var face : faces)
                face(pose, buffer, face, -1, state.lightCoords);
            new PunchedSheets(pose, buffer).draw(state, false, state.going);
        });
        collector.submitCustomGeometry(poseStack, GLOW, (pose, buffer) ->
        {
            for (var face : faces)
            {
                float glows = switch (face.kind())
                {
                    case SPARK, SPARK_COOL, SPARK_DIM -> Mth.lerp(awake, ASLEEP, 1);
                    case EYE, EYE_RIM -> awake;
                    default -> 0;
                };
                if (glows > 0)
                    face(pose, buffer, face, ARGB.white(glows), LightCoordsUtil.FULL_BRIGHT);
            }
            if (!state.lit)
                return;
            halo(pose, buffer, -EYES_APART, awake);
            halo(pose, buffer, EYES_APART, awake);
            new PunchedSheets(pose, buffer).draw(state, true, state.going);
        });
        poseStack.popPose();
    }

    private static void halo(PoseStack.Pose pose, VertexConsumer buffer, float x, float awake)
    {
        for (int corner = 0; corner < 4; corner++)
        {
            int right = corner == 1 || corner == 2 ? 1 : 0, up = corner / 2;
            buffer.addVertex(pose, (x + (right * 2 - 1) * HALO) * PX, (EYES_UP + (up * 2 - 1) * HALO) * PX, HALO_OUT * PX).setColor(ARGB.white(awake))
                    .setUv((HALO_U + right * HALO * 2) / SHEET, (HALO_V + (1 - up) * HALO * 2) / SHEET).setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0, 0, 1);
        }
    }

    /** A face of the skull or its hood off the tile of its kind, bone and leather each having one for the front, the sides, the top and the back. */
    static void face(PoseStack.Pose pose, VertexConsumer buffer, Lumps.Face<SkullShape.Kind> face, int color, int light)
    {
        int seen = face.axis() == 0 ? 1 : face.axis() == 1 ? 2 : face.positive() ? 0 : 3;
        int tile = switch (face.kind())
        {
            case BONE -> seen;
            case LEATHER -> 4 + seen;
            case TOOTH -> 8 + seen % 2;
            case LEAD -> 10;
            case SOCKET -> 11;
            case EYE -> 12;
            case EYE_RIM -> 13;
            case SPARK -> 14;
            case SPARK_COOL -> 15;
            case SPARK_DIM -> 16;
            case PANEL -> 17;
            case STRAP -> 18;
            case PLUME -> 19;
        };
        int foot = switch (face.kind())
        {
            case LEATHER, PANEL, STRAP, PLUME -> 0;
            default -> TILE / 2;
        };
        LumpRender.face(pose, buffer, face, tile % 8 * TILE + TILE / 2F, tile / 8 * TILE + foot, TILE / 2F - foot, SHEET, color, light, OverlayTexture.NO_OVERLAY);
    }
}
