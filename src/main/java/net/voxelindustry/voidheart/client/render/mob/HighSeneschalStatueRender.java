package net.voxelindustry.voidheart.client.render.mob;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.client.render.state.HighSeneschalRenderState;
import net.voxelindustry.voidheart.common.content.palatine.seneschal.ArmRamp;
import net.voxelindustry.voidheart.common.content.palatine.seneschal.CourtRule;
import net.voxelindustry.voidheart.common.content.palatine.seneschal.HighSeneschal;
import net.voxelindustry.voidheart.common.content.palatine.seneschal.HighSeneschal.Phase;
import net.voxelindustry.voidheart.common.content.palatine.seneschal.SeneschalArms;
import net.voxelindustry.voidheart.common.content.palatine.seneschal.SeneschalArms.Act;
import net.voxelindustry.voidheart.common.world.palatine.Statue;
import org.joml.Vector3f;

import static net.voxelindustry.voidheart.VoidHeart.MODID;
import static net.voxelindustry.voidheart.common.content.palatine.seneschal.SeneschalBalance.*;

/**
 * The High Seneschal in a statue: the statue's own stone drawn out into two long arms, pieces of ashlar strung on ink that shows between them, a pale mask on its
 * blank face turned to whoever it goes for, and its chest's socket alight. With them the light it holds everyone to kneel to, a low wall along the floor, and
 * the one that runs down its arm as it lies there.
 * Per frame: two arms of 18 boxes round a core, two hands of 11, and up to about 300 pieces of wall, three quads each, while its light runs.
 */
final class HighSeneschalStatueRender
{
    private static final Identifier STONE  = texture("seneschal_stone");
    private static final Identifier INK    = texture("seneschal_ink");
    private static final Identifier FACE   = texture("seneschal_face");
    private static final Identifier LIGHT  = texture("seneschal_light");
    private static final Identifier SOCKET = texture("seneschal_socket");

    private static final RenderType STONE_TYPE = RenderTypes.entitySolid(STONE), STONE_FADING = RenderTypes.entityCutoutDissolve(STONE, PallbearerRender.KEEPER_FADE);
    private static final RenderType INK_TYPE = RenderTypes.entitySolid(INK), INK_FADING = RenderTypes.entityCutoutDissolve(INK, PallbearerRender.KEEPER_FADE);
    private static final RenderType FACE_TYPE = RenderTypes.entityCutout(FACE), FACE_FADING = RenderTypes.entityCutoutDissolve(FACE, PallbearerRender.KEEPER_FADE);
    private static final RenderType FACE_GLOW = RenderTypes.eyes(texture("seneschal_face_glow"));
    private static final RenderType RADIANT = VoidHeartRenderTypes.radiant(LIGHT), TINT = VoidHeartRenderTypes.tint(LIGHT);
    private static final RenderType VEINS = VoidHeartRenderTypes.radiant(texture("seneschal_veins")), SEAM = VoidHeartRenderTypes.radiant(texture("seneschal_seam"));
    private static final RenderType SOCKET_LIGHT = VoidHeartRenderTypes.radiant(SOCKET), SOCKET_DARK = VoidHeartRenderTypes.tint(SOCKET);

    /** How many pieces each bone is strung of, how long one is at the most and how much of its place it fills. */
    private static final int   PIECES = 9;
    private static final float LONGEST = 3.7F, FILLS = 0.88F;
    /** How thick its arm is at the shoulder, the elbow and the wrist, and the ink it is strung on. */
    private static final float SHOULDER = 5.6F, ELBOW = 4.5F, WRIST = 4.9F, CORE = 2.8F;
    /** How far a piece hangs out of line with the rest, in radians and blocks. */
    private static final float ASKEW = 0.07F, OFF = 0.14F;
    // How far along its sheet a box's other two sides start, so none mirrors its neighbour; how many blocks the stone's sheet spans, and the ink's
    private static final float TURNED = 2.75F;
    private static final float STONE_LONG = 8, STONE_HIGH = 4, INK_SPAN = 4;

    /** The least light its arms are seen by, their stone paler than the dark they move in; how strongly their cracks shine at rest and as they strike. */
    private static final int   ARM_LIGHT = 8;
    private static final float KINDLED_REST = 0.34F, KINDLED_SPENT = 0.2F, SEAM_SHINE = 0.8F, PALM = 2.3F;
    private static final int   VIOLET = 0xFFB48CFF;
    /** How high the light on an edge of its stair is, and how far it stands off the stone. */
    private static final float EDGE = 0.1875F, PROUD = 0.02F;

    /** Its mask: how large, where its middle is, how far off the face, and how its two sides fold back. */
    private static final float FACE_HIGH = 13, FACE_UP = 85.2F, FACE_OUT = 13.9F, FOLD = 0.55F, CHEEK = 2.25F, BROW = 4.5F;
    private static final float THICK = 0.14F;
    private static final int   LAYERS = 4;
    private static final float YAW_MOST = 0.6F, PITCH_MOST = 1;

    private static final int   GREEN = 0xFF9EFFC7, GREEN_DARK = 0xFF0E3A26, PALE = 0xFFE4D6FF;
    /** The wall of light: how high it stands, how wide its band on the floor is, how long its pieces are and over what way it fades. */
    private static final float WALL = 2.6F, BAND = 1.5F, PIECE = 0.9F, OVER = 0.03F, FADES = 5;
    private static final float SHEET = 3, BAND_V = 0.75F;
    private static final double COURT_WIDE = 66;

    private static final int[] FULL = new int[PIECES * 2 + 1];

    static
    {
        java.util.Arrays.fill(FULL, LightCoordsUtil.FULL_BRIGHT);
    }

    private HighSeneschalStatueRender()
    {
    }

    private static Identifier texture(String name)
    {
        return Identifier.fromNamespaceAndPath(MODID, "textures/entity/palatine/" + name + ".png");
    }

    // Read off the entity

    static void extract(HighSeneschal seneschal, HighSeneschalRenderState state, float partialTicks)
    {
        var statue = seneschal.statue();
        var phase = seneschal.phase();
        var at = seneschal.getPosition(partialTicks);
        double[] origin = statue.at(0, 0, 0);
        state.originX = (float) (origin[0] - at.x);
        state.originY = (float) (origin[1] - at.y);
        state.originZ = (float) (origin[2] - at.z);
        state.alongX = statue.along().getStepX();
        state.alongZ = statue.along().getStepZ();
        state.outX = statue.direction().getStepX();
        state.outZ = statue.direction().getStepZ();
        float time = seneschal.phaseTime(partialTicks);
        state.presence = phase == Phase.SPENT ? Mth.clamp((SPENT_TICKS - time) / 20, 0, 1) : 1;

        // Its arms come out of the statue's own as those are taken up
        float drawn = phase == Phase.ARRIVE ? Mth.clamp((time - ARRIVE_TICKS / 2F - 1) / (ARRIVE_TICKS / 2F - 6), 0, 1) : 1;
        boolean out = phase != Phase.PASS && phase != Phase.WAIT && (phase != Phase.ARRIVE || time > ARRIVE_TICKS / 2F + 1);
        state.laid = seneschal.act(HighSeneschal.LEFT) == Act.LAID ? 1 : seneschal.act(HighSeneschal.RIGHT) == Act.LAID ? -1 : 0;
        for (int n = 0; n < 2; n++)
        {
            var arm = state.arms[n];
            arm.side = n == 0 ? 1 : -1;
            arm.pose = out ? unfolding(arm.side, seneschal.arm(n, partialTicks), Mth.smoothstep(drawn)) : null;
            if (arm.pose == null)
                continue;
            var act = seneschal.act(n);
            arm.fore = act != Act.LAID && act != Act.SHELF;
            arm.hand = act != Act.SHELF;
            arm.curl = switch (act)
            {
                case SLAM, SWEEP, LAID, LAY, RAISE -> 0.06F;
                case CLAP -> 0.14F;
                case PLUCK -> seneschal.armTime(n, partialTicks) > SeneschalArms.PLUCK_GO ? 1.1F : 0.3F;
                default -> 0.38F;
            };
            arm.inward = act == Act.CLAP ? Mth.smoothstep(Mth.clamp(seneschal.armTime(n, partialTicks) / 20, 0, 1)) * Mth.clamp((act.ticks - seneschal.armTime(n, partialTicks)) / 16, 0, 1) : 0;
            arm.kindled = kindled(act, seneschal.armTime(n, partialTicks)) * Mth.smoothstep(drawn);
            for (int piece = 0; piece < PIECES * 2 + 1; piece++)
            {
                double[] place = along(arm.pose, piece / (double) PIECES);
                int there = light(seneschal.level(), statue, place[0], place[1], place[2]);
                state.lights[n][piece] = LightCoordsUtil.pack(Math.max(ARM_LIGHT, LightCoordsUtil.block(there)), LightCoordsUtil.sky(there));
            }
        }

        state.face = switch (phase)
        {
            case ARRIVE -> Mth.clamp(time / (ARRIVE_TICKS * 0.5F), 0, 1);
            case SPENT -> state.presence;
            case PASS, WAIT -> 0;
            default -> 1;
        };
        state.faceLight = light(seneschal.level(), statue, 0, FACE_OUT + 1.5, FACE_UP);
        var watched = seneschal.gaze();
        state.faceYaw = 0;
        state.facePitch = 0.45F;
        if (watched != null && phase != Phase.SPENT)
        {
            var eye = watched.getEyePosition(partialTicks);
            double[] local = statue.local(eye.x, eye.y, eye.z);
            state.faceYaw = Mth.clamp((float) Math.atan2(local[0], Math.max(2, local[1] - FACE_OUT)), -YAW_MOST, YAW_MOST);
            state.facePitch = Mth.clamp((float) Math.atan2(FACE_UP - local[2], Math.max(2, Math.hypot(local[0], local[1] - FACE_OUT))), -0.2F, PITCH_MOST);
        }
        // Eased in as its phase starts, so it turns rather than jumps from its rest
        float turned = phase == Phase.ARRIVE ? Mth.smoothstep(Mth.clamp((time - 40) / 30, 0, 1)) : 1;
        state.faceYaw *= turned;

        float shimmer = 0.9F + 0.1F * Mth.sin(state.ageInTicks * 0.11F);
        state.socket = shimmer * switch (phase)
        {
            case ARRIVE -> 0.5F * state.face;
            case CALL -> 0.75F;
            case RULE -> 0.55F + (seneschal.rule() == CourtRule.MEASURE ? 0.9F * drum(time) : 0.2F);
            case OFFER, RECEIVE -> 1;
            case SPENT -> 0.5F * state.presence * (Mth.sin(state.ageInTicks * 1.9F) > 0 ? 1 : 0.3F);
            case PASS, WAIT -> 0;
            default -> 0.4F;
        };
        state.open = phase == Phase.RECEIVE ? Mth.smoothstep(Mth.clamp(time / 14, 0, 1)) * Mth.clamp((RECEIVE_TICKS - time) / 10, 0, 1) : 0;
        double bow = state.laid == 0 ? -1 : seneschal.bow(time);
        state.bow = bow < 0 ? Float.NaN : (float) bow;
        // Its edges flicker before it is taken up again
        state.stair = phase != Phase.RECEIVE || state.laid == 0 ? 0 : Mth.clamp(time / 12, 0, 1) * (time > RECEIVE_TICKS - WARN_TICKS && Mth.sin(state.ageInTicks * 1.1F) > 0.2F ? 0.25F : 0.75F);
        wave(seneschal, state, partialTicks);
    }

    /** How strongly light shows in an arm: it gathers until the arm strikes, and is spent after. */
    private static float kindled(Act act, float tick)
    {
        int strikes = switch (act)
        {
            case SLAM -> SeneschalArms.SLAM_RISE;
            case SWEEP -> SeneschalArms.SWEEP_SET;
            case CLAP -> SeneschalArms.CLAP_SET;
            case PLUCK -> SeneschalArms.PLUCK_GO;
            default -> 0;
        };
        if (act == Act.LIMP)
            return KINDLED_REST * Mth.clamp(1 - tick / SeneschalArms.LIMP_TICKS, 0, 1);
        if (act == Act.RAISE)
            return Mth.lerp(Mth.clamp(tick / SeneschalArms.RAISE_TICKS, 0, 1), KINDLED_REST, 1);
        if (strikes == 0)
            return KINDLED_REST;
        if (tick < strikes)
            return Mth.lerp(Mth.square(tick / strikes), KINDLED_REST, 1);
        float over = act == Act.SWEEP ? SeneschalArms.SWEEP_DRAW : act == Act.CLAP ? SeneschalArms.CLAP_SHUT : SeneschalArms.SLAM_FALL;
        if (tick < strikes + over)
            return 1;
        float left = act.ticks - strikes - over, since = tick - strikes - over;
        return since < 10 ? Mth.lerp(since / 10, 1, KINDLED_SPENT) : Mth.lerp(Mth.clamp((since - 10) / Math.max(1, left - 10), 0, 1), KINDLED_SPENT, KINDLED_REST);
    }

    /** How strongly the last drum under the floor still sounds. */
    private static float drum(float time)
    {
        for (int back = 0; back < 9; back++)
        {
            if (CourtRule.drums((int) time - back))
                return 1 - (back + time % 1) / 9;
        }
        return 0;
    }

    private static int light(Level level, Statue statue, double u, double c, double y)
    {
        double[] at = statue.at(u, c, Math.max(0.5, y));
        return LightCoordsUtil.getLightCoords(level, BlockPos.containing(at[0], at[1], at[2]));
    }

    /** An arm as it comes out of the statue's own, short and folded in its lap at first. */
    private static SeneschalArms.Pose unfolding(int side, SeneschalArms.Pose pose, float drawn)
    {
        if (drawn >= 1)
            return pose;
        return new SeneschalArms.Pose(mix(new double[] { side * 8, 9.5, 64 }, pose.shoulder(), drawn), mix(new double[] { side * 8, 9.5, 47 }, pose.elbow(), drawn),
                mix(new double[] { side * 7, 16, 46.5 }, pose.wrist(), drawn), pose.tip() * drawn);
    }

    private static double[] mix(double[] from, double[] to, double t)
    {
        return new double[] { from[0] + (to[0] - from[0]) * t, from[1] + (to[1] - from[1]) * t, from[2] + (to[2] - from[2]) * t };
    }

    /** A place down an arm, 0 its shoulder, 1 its elbow and 2 its wrist. */
    private static double[] along(SeneschalArms.Pose pose, double way)
    {
        return way < 1 ? mix(pose.shoulder(), pose.elbow(), way) : mix(pose.elbow(), pose.wrist(), way - 1);
    }

    /** Reads the floor the light it holds everyone to runs over, piece by piece of its round. */
    static void wave(HighSeneschal seneschal, HighSeneschalRenderState state, float partialTicks)
    {
        state.wavePieces = 0;
        state.waveFade = 0;
        double time = seneschal.wave(partialTicks);
        if (time < 0)
            return;
        boolean worn = seneschal.phase().worn();
        var wave = worn ? net.voxelindustry.voidheart.common.content.palatine.seneschal.LightWave.COURT : net.voxelindustry.voidheart.common.content.palatine.seneschal.LightWave.STANDING;
        double radius = wave.radius(time);
        if (radius < 0.5)
            return;
        var at = seneschal.getPosition(partialTicks);
        var statue = seneschal.statue();
        double[] foot = worn ? statue.at(0, 18, 0) : new double[] { at.x, at.y, at.z };
        var level = seneschal.level();
        int count = Mth.ceil(Mth.TWO_PI * radius / PIECE);
        if (state.wave.length < count * 6)
            state.wave = new float[count * 6];
        var cursor = new BlockPos.MutableBlockPos();
        int floor = Mth.floor(foot[1] + 0.01);
        for (int n = 0; n < count; n++)
        {
            double from = Mth.TWO_PI * n / count, to = Mth.TWO_PI * (n + 1) / count;
            double x0 = foot[0] + Math.cos(from) * radius, z0 = foot[2] + Math.sin(from) * radius, x1 = foot[0] + Math.cos(to) * radius, z1 = foot[2] + Math.sin(to) * radius;
            double x = (x0 + x1) / 2, z = (z0 + z1) / 2;
            // Standing it may be anywhere on the court's floor, and its light strikes all round it
            double across = worn ? statue.local(x, foot[1], z)[1] : 0;
            if (across < 0 || across > COURT_WIDE)
                continue;
            cursor.set(Mth.floor(x), floor, Mth.floor(z));
            if (!level.getBlockState(cursor).getCollisionShape(level, cursor).isEmpty() || level.getBlockState(cursor.setY(floor - 1)).isAir())
                continue;
            int i = state.wavePieces++ * 6;
            state.wave[i] = (float) (x0 - at.x);
            state.wave[i + 1] = (float) (foot[1] - at.y);
            state.wave[i + 2] = (float) (z0 - at.z);
            state.wave[i + 3] = (float) (x1 - at.x);
            state.wave[i + 4] = (float) (foot[1] - at.y);
            state.wave[i + 5] = (float) (z1 - at.z);
        }
        state.waveX = (float) (foot[0] - at.x);
        state.waveZ = (float) (foot[2] - at.z);
        state.waveRadius = (float) radius;
        state.waveFade = Mth.clamp((float) radius / FADES, 0, 1);
    }

    // Drawn

    static void submit(HighSeneschalRenderState state, PoseStack poseStack, SubmitNodeCollector collector)
    {
        boolean fading = state.presence < 1;
        int tint = ARGB.white(state.presence);
        var draw = new Frame(state);
        for (int n = 0; n < 2; n++)
        {
            var arm = state.arms[n];
            if (arm.pose == null || state.presence <= 0)
                continue;
            var lights = state.lights[n];
            collector.submitCustomGeometry(poseStack, fading ? STONE_FADING : STONE_TYPE, (pose, buffer) -> draw.arm(pose, buffer, arm, lights, tint, false));
            collector.submitCustomGeometry(poseStack, fading ? INK_FADING : INK_TYPE, (pose, buffer) -> draw.arm(pose, buffer, arm, lights, tint, true));
            float shine = arm.kindled * state.presence;
            if (shine <= 0.01F)
                continue;
            collector.order(1).submitCustomGeometry(poseStack, VEINS, (pose, buffer) -> draw.arm(pose, buffer, arm, FULL, ARGB.color(shine, VIOLET), false));
            collector.order(1).submitCustomGeometry(poseStack, SEAM, (pose, buffer) -> draw.arm(pose, buffer, arm, FULL, ARGB.color(shine * SEAM_SHINE, VIOLET), true));
            if (arm.hand)
                collector.order(1).submitCustomGeometry(poseStack, SOCKET_LIGHT, (pose, buffer) -> draw.palm(pose, buffer, arm, ARGB.color(shine, PALE)));
        }
        if (state.face > 0)
        {
            boolean gone = state.face < 1;
            collector.submitCustomGeometry(poseStack, gone ? FACE_FADING : FACE_TYPE, (pose, buffer) -> draw.face(pose, buffer, state.faceLight, state.face, false));
            if (!gone)
                collector.order(1).submitCustomGeometry(poseStack, FACE_GLOW, (pose, buffer) -> draw.face(pose, buffer, LightCoordsUtil.FULL_BRIGHT, 1, true));
        }
        if (state.socket > 0.01F)
        {
            if (state.open > 0)
                collector.submitCustomGeometry(poseStack, SOCKET_DARK, (pose, buffer) -> draw.socket(pose, buffer, 0.02F, 2.4F, ARGB.color(state.open, 0x150A22)));
            collector.order(1).submitCustomGeometry(poseStack, SOCKET_LIGHT, (pose, buffer) ->
            {
                draw.socket(pose, buffer, 0.04F, 1 + state.open * 0.9F, ARGB.color(Math.min(1, state.socket), PALE));
                if (state.open > 0)
                    draw.socket(pose, buffer, 0.06F, 5, ARGB.color(state.open * 0.55F, GREEN));
            });
        }
        if (state.stair > 0)
            collector.order(1).submitCustomGeometry(poseStack, SEAM, (pose, buffer) -> draw.stair(pose, buffer, ARGB.color(state.stair, VIOLET)));
        if (!Float.isNaN(state.bow) && state.laid != 0)
        {
            collector.submitCustomGeometry(poseStack, TINT, (pose, buffer) -> draw.bow(pose, buffer, ARGB.color(0.75F, GREEN_DARK)));
            collector.order(1).submitCustomGeometry(poseStack, RADIANT, (pose, buffer) -> draw.bow(pose, buffer, GREEN));
        }
        submitWave(state, poseStack, collector);
    }

    static void submitWave(HighSeneschalRenderState state, PoseStack poseStack, SubmitNodeCollector collector)
    {
        if (state.wavePieces == 0 || state.waveFade <= 0)
            return;
        collector.submitCustomGeometry(poseStack, TINT, (pose, buffer) -> wave(state, pose, buffer, ARGB.color(state.waveFade * 0.7F, GREEN_DARK)));
        collector.order(1).submitCustomGeometry(poseStack, RADIANT, (pose, buffer) -> wave(state, pose, buffer, ARGB.color(state.waveFade, GREEN)));
    }

    private static void wave(HighSeneschalRenderState state, PoseStack.Pose pose, VertexConsumer buffer, int color)
    {
        float inner = Math.max(0, state.waveRadius - BAND) / state.waveRadius, outer = (state.waveRadius + BAND) / state.waveRadius;
        for (int n = 0; n < state.wavePieces; n++)
        {
            int i = n * 6;
            float xa = state.wave[i], y = state.wave[i + 1], za = state.wave[i + 2], xb = state.wave[i + 3], zb = state.wave[i + 5];
            float u0 = Math.floorMod(Mth.floor(xa * 7 + za * 13), 16) / 16F + state.ageInTicks * 0.01F, u1 = u0 + PIECE / SHEET;
            float nx = (xa + xb) / 2 - state.waveX, nz = (za + zb) / 2 - state.waveZ, far = Mth.sqrt(nx * nx + nz * nz);
            nx /= far;
            nz /= far;
            vertex(pose, buffer, xa, y, za, u0, BAND_V - 0.01F, color, LightCoordsUtil.FULL_BRIGHT, nx, 0, nz);
            vertex(pose, buffer, xb, y, zb, u1, BAND_V - 0.01F, color, LightCoordsUtil.FULL_BRIGHT, nx, 0, nz);
            vertex(pose, buffer, xb, y + WALL, zb, u1, 0, color, LightCoordsUtil.FULL_BRIGHT, nx, 0, nz);
            vertex(pose, buffer, xa, y + WALL, za, u0, 0, color, LightCoordsUtil.FULL_BRIGHT, nx, 0, nz);
            float x0 = state.waveX, z0 = state.waveZ;
            vertex(pose, buffer, x0 + (xa - x0) * inner, y + OVER, z0 + (za - z0) * inner, u0, BAND_V, color, LightCoordsUtil.FULL_BRIGHT, 0, 1, 0);
            vertex(pose, buffer, x0 + (xa - x0) * outer, y + OVER, z0 + (za - z0) * outer, u0, 1, color, LightCoordsUtil.FULL_BRIGHT, 0, 1, 0);
            vertex(pose, buffer, x0 + (xb - x0) * outer, y + OVER, z0 + (zb - z0) * outer, u1, 1, color, LightCoordsUtil.FULL_BRIGHT, 0, 1, 0);
            vertex(pose, buffer, x0 + (xb - x0) * inner, y + OVER, z0 + (zb - z0) * inner, u1, BAND_V, color, LightCoordsUtil.FULL_BRIGHT, 0, 1, 0);
        }
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, float u, float v, int color, int light, float nx, float ny, float nz)
    {
        buffer.addVertex(pose, x, y, z).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
    }

    /** What is drawn in the statue's frame, turned into the world's as it goes. */
    private record Frame(HighSeneschalRenderState state)
    {
        /** A place in the statue's frame, seen from the entity. */
        private Vector3f at(double u, double c, double y)
        {
            return new Vector3f((float) (state.originX + state.alongX * u + state.outX * c), (float) (state.originY + y), (float) (state.originZ + state.alongZ * u + state.outZ * c));
        }

        private Vector3f at(double[] place)
        {
            return at(place[0], place[1], place[2]);
        }

        private Vector3f way(double u, double c, double y)
        {
            return new Vector3f((float) (state.alongX * u + state.outX * c), (float) y, (float) (state.alongZ * u + state.outZ * c));
        }

        private void arm(PoseStack.Pose pose, VertexConsumer buffer, HighSeneschalRenderState.Arm arm, int[] lights, int tint, boolean ink)
        {
            var bones = arm.pose;
            var shoulder = at(bones.shoulder());
            var elbow = at(bones.elbow());
            var wrist = at(bones.wrist());
            bone(pose, buffer, shoulder, elbow, SHOULDER, ELBOW, lights, 0, arm.side * 31, tint, ink);
            if (arm.fore)
                bone(pose, buffer, elbow, wrist, ELBOW, WRIST, lights, PIECES, arm.side * 57, tint, ink);
            if (!ink)
            {
                // Its joints, squared to the statue
                box(pose, buffer, shoulder, way(3.3, 0, 0), way(0, 3.3, 0), way(0, 0, 3.1), 0, STONE_LONG, STONE_HIGH, tint, lights[0]);
                box(pose, buffer, elbow, way(2.6, 0, 0), way(0, 2.6, 0), way(0, 0, 2.6), 3, STONE_LONG, STONE_HIGH, tint, lights[PIECES]);
            }
            if (arm.hand)
                hand(pose, buffer, arm, lights[PIECES * 2], tint, ink);
        }

        private void bone(PoseStack.Pose pose, VertexConsumer buffer, Vector3f from, Vector3f to, float thick, float thin, int[] lights, int first, int salt, int tint, boolean ink)
        {
            var along = new Vector3f(to).sub(from);
            float length = along.length();
            if (length < 0.1F)
                return;
            along.div(length);
            var side = Math.abs(along.y) > 0.98F ? way(1, 0, 0) : new Vector3f(0, 1, 0);
            var across = new Vector3f(side).cross(along).normalize();
            var over = new Vector3f(along).cross(across).normalize();
            float place = length / PIECES;
            for (int n = 0; n < PIECES; n++)
            {
                float t = (n + 0.5F) / PIECES;
                var middle = new Vector3f(from).lerp(to, t);
                if (ink)
                {
                    float half = CORE / 2;
                    box(pose, buffer, middle, new Vector3f(along).mul(place / 2), new Vector3f(across).mul(half), new Vector3f(over).mul(half), n * place, INK_SPAN, INK_SPAN, tint, lights[first + n]);
                    continue;
                }
                float half = Mth.lerp(t, thick, thin) / 2 * (1 + 0.07F * noise(salt, n, 0));
                float turn = ASKEW * noise(salt, n, 1), sway = OFF * Mth.sin(state.ageInTicks * 0.04F + n * 1.9F + salt);
                var a = new Vector3f(across).rotateAxis(turn, along.x, along.y, along.z);
                var o = new Vector3f(over).rotateAxis(turn, along.x, along.y, along.z);
                middle.add(new Vector3f(a).mul(sway)).add(new Vector3f(o).mul(OFF * noise(salt, n, 2)));
                box(pose, buffer, middle, new Vector3f(along).mul(Math.min(LONGEST, place * FILLS) / 2), a.mul(half), o.mul(half), n * place + salt, STONE_LONG, STONE_HIGH, tint, lights[first + n]);
            }
        }

        private static float noise(int salt, int n, int kind)
        {
            return (Mth.murmurHash3Mixer(salt * 7919 + n * 131 + kind * 17) & 0xFFFF) / 32767.5F - 1;
        }

        /** How a hand lies: the way its fingers point, its back and across it, and the middle of its palm. */
        private record Hand(Vector3f points, Vector3f back, Vector3f across, Vector3f palm)
        {
        }

        private Hand hand(HighSeneschalRenderState.Arm arm)
        {
            double[] ahead = arm.pose.way();
            float tip = (float) arm.pose.tip();
            // Fingers along its forearm over the floor, tipped up from it, its back up; turned in, the palm faces the other hand
            var level = way(ahead[0], ahead[1], 0);
            var up = new Vector3f(0, 1, 0);
            if (arm.inward > 0)
            {
                level.lerp(way(0, 1, 0), arm.inward).normalize();
                up.lerp(way(arm.side, 0, 0), arm.inward).normalize();
            }
            var points = new Vector3f(level).mul(Mth.cos(tip)).add(new Vector3f(0, 1, 0).mul(Mth.sin(tip)));
            var back = arm.inward > 0.5F ? up : new Vector3f(up).mul(Mth.cos(tip)).add(new Vector3f(level).mul(-Mth.sin(tip)));
            back.sub(new Vector3f(points).mul(back.dot(points))).normalize();
            return new Hand(points, back, new Vector3f(points).cross(back).normalize(), at(arm.pose.wrist()).add(new Vector3f(points).mul(2.4F)));
        }

        /** The light in its palm. */
        private void palm(PoseStack.Pose pose, VertexConsumer buffer, HighSeneschalRenderState.Arm arm, int color)
        {
            var hand = hand(arm);
            var middle = new Vector3f(hand.palm).sub(new Vector3f(hand.back).mul(1));
            for (int n = 0; n < 4; n++)
            {
                float u = n == 0 || n == 3 ? 0 : 1, v = n < 2 ? 1 : 0;
                var at = new Vector3f(middle).add(new Vector3f(hand.across).mul((u * 2 - 1) * PALM)).add(new Vector3f(hand.points).mul((1 - v * 2) * PALM));
                vertex(pose, buffer, at.x, at.y, at.z, u, v, color, LightCoordsUtil.FULL_BRIGHT, -hand.back.x, -hand.back.y, -hand.back.z);
            }
        }

        private void hand(PoseStack.Pose pose, VertexConsumer buffer, HighSeneschalRenderState.Arm arm, int light, int tint, boolean ink)
        {
            var hand = hand(arm);
            Vector3f points = hand.points, back = hand.back, across = hand.across, palm = hand.palm;
            if (ink)
            {
                box(pose, buffer, palm, new Vector3f(points).mul(3), new Vector3f(across).mul(2.6F), new Vector3f(back).mul(0.6F), 0, INK_SPAN, INK_SPAN, tint, light);
                return;
            }
            box(pose, buffer, palm, new Vector3f(points).mul(2.6F), new Vector3f(across).mul(3), new Vector3f(back).mul(0.95F), 1, STONE_LONG, STONE_HIGH, tint, light);
            for (int n = 0; n < 4; n++)
            {
                float reach = n == 0 || n == 3 ? 0.86F : 1;
                var root = new Vector3f(palm).add(new Vector3f(points).mul(2.85F)).add(new Vector3f(across).mul((n - 1.5F) * 1.52F));
                finger(pose, buffer, root, points, back, across, arm.curl, reach, (n - 1.5F) * 0.05F, tint, light);
            }
            var thumb = new Vector3f(palm).add(new Vector3f(across).mul(3 * arm.side)).add(new Vector3f(points).mul(-0.8F));
            var out = new Vector3f(points).mul(0.75F).add(new Vector3f(across).mul(0.66F * arm.side)).normalize();
            finger(pose, buffer, thumb, out, back, new Vector3f(out).cross(back).normalize(), arm.curl * 0.6F, 0.85F, 0, tint, light);
        }

        private static void finger(PoseStack.Pose pose, VertexConsumer buffer, Vector3f root, Vector3f points, Vector3f back, Vector3f across, float curl, float reach, float splay, int tint, int light)
        {
            var at = new Vector3f(root);
            for (int joint = 0; joint < 3; joint++)
            {
                float bent = curl * (joint + 0.5F), length = (joint == 0 ? 2 : 1.6F) * reach, half = 0.66F - joint * 0.07F;
                var way = new Vector3f(points).mul(Mth.cos(bent)).add(new Vector3f(back).mul(-Mth.sin(bent))).add(new Vector3f(across).mul(splay)).normalize();
                var over = new Vector3f(across).cross(way).normalize();
                box(pose, buffer, new Vector3f(at).add(new Vector3f(way).mul(length / 2)), new Vector3f(way).mul(length / 2 - 0.05F), new Vector3f(across).mul(half), over.mul(half), joint * 2 + 0.5F,
                        STONE_LONG, STONE_HIGH, tint, light);
                at.add(way.mul(length));
            }
        }

        /** Its mask in three leaves, the outer two folded back, its thickness a few dark copies set behind it. */
        private void face(PoseStack.Pose pose, VertexConsumer buffer, int light, float there, boolean glow)
        {
            var out = way(Mth.sin(state.faceYaw) * Mth.cos(state.facePitch), Mth.cos(state.faceYaw) * Mth.cos(state.facePitch), -Mth.sin(state.facePitch));
            var right = way(Mth.cos(state.faceYaw), -Mth.sin(state.faceYaw), 0);
            var up = new Vector3f(way(Mth.sin(state.faceYaw) * Mth.sin(state.facePitch), Mth.cos(state.faceYaw) * Mth.sin(state.facePitch), Mth.cos(state.facePitch)));
            // It turns about the middle of the head, and hangs a little off it
            var middle = at(0, FACE_OUT, FACE_UP).add(new Vector3f(out).mul(1 + 0.12F * Mth.sin(state.ageInTicks * 0.05F)));
            float half = BROW / 2, wide = BROW + 2 * CHEEK;
            // Seen from before it, the statue's along may run either way, so the picture is laid from whichever side is its left
            boolean mirrored = new Vector3f(right).cross(up).dot(out) < 0;
            for (int layer = glow ? 0 : LAYERS - 1; layer >= 0; layer--)
            {
                int color = glow ? -1 : ARGB.color(there, layer == 0 ? 0xFFFFFF : 0x6A6270);
                var at = new Vector3f(middle).sub(new Vector3f(out).mul(layer * THICK - (glow ? 0.02F : 0)));
                float u0 = CHEEK / wide, u1 = 1 - u0;
                leaf(pose, buffer, new Vector3f(at).sub(new Vector3f(right).mul(half)), new Vector3f(at).add(new Vector3f(right).mul(half)), up, out, u0, u1, mirrored, color, light);
                for (int side = -1; side <= 1; side += 2)
                {
                    var inner = new Vector3f(at).add(new Vector3f(right).mul(half * side));
                    var outer = new Vector3f(inner).add(new Vector3f(right).mul(CHEEK * side * Mth.cos(FOLD))).sub(new Vector3f(out).mul(CHEEK * Mth.sin(FOLD)));
                    var normal = new Vector3f(out).mul(Mth.cos(FOLD)).add(new Vector3f(right).mul(side * Mth.sin(FOLD)));
                    if (side < 0)
                        leaf(pose, buffer, outer, inner, up, normal, 0, u0, mirrored, color, light);
                    else
                        leaf(pose, buffer, inner, outer, up, normal, u1, 1, mirrored, color, light);
                }
            }
        }

        private static void leaf(PoseStack.Pose pose, VertexConsumer buffer, Vector3f from, Vector3f to, Vector3f up, Vector3f normal, float u0, float u1, boolean mirrored, int color, int light)
        {
            float h = FACE_HIGH / 2;
            float a = mirrored ? 1 - u0 : u0, b = mirrored ? 1 - u1 : u1;
            var first = mirrored ? to : from;
            var second = mirrored ? from : to;
            float ua = mirrored ? b : a, ub = mirrored ? a : b;
            vertex(pose, buffer, first.x - up.x * h, first.y - up.y * h, first.z - up.z * h, ua, 1, color, light, normal.x, normal.y, normal.z);
            vertex(pose, buffer, second.x - up.x * h, second.y - up.y * h, second.z - up.z * h, ub, 1, color, light, normal.x, normal.y, normal.z);
            vertex(pose, buffer, second.x + up.x * h, second.y + up.y * h, second.z + up.z * h, ub, 0, color, light, normal.x, normal.y, normal.z);
            vertex(pose, buffer, first.x + up.x * h, first.y + up.y * h, first.z + up.z * h, ua, 0, color, light, normal.x, normal.y, normal.z);
        }

        private void socket(PoseStack.Pose pose, VertexConsumer buffer, float off, float half, int color)
        {
            double c = Statue.CHEST_OUT + off, y = Statue.SOCKET_UP;
            var normal = way(0, 1, 0);
            float turn = state.open > 0 ? state.ageInTicks * 0.02F : 0;
            for (int n = 0; n < 4; n++)
            {
                float u = n == 0 || n == 3 ? 0 : 1, v = n < 2 ? 1 : 0;
                float du = (u * 2 - 1) * half, dv = (1 - v * 2) * half;
                float cos = Mth.cos(turn), sin = Mth.sin(turn);
                var at = at(half > 3 ? du * cos - dv * sin : du, c, y + (half > 3 ? du * sin + dv * cos : dv));
                vertex(pose, buffer, at.x, at.y, at.z, u, v, color, LightCoordsUtil.FULL_BRIGHT, normal.x, normal.y, normal.z);
            }
        }

        /** Its edges while it lies there as blocks, so it is seen in the dark: along each tread's nose and down either side, and round the shelf. */
        private void stair(PoseStack.Pose pose, VertexConsumer buffer, int color)
        {
            int side = state.laid;
            double near = ArmRamp.LANE, far = ArmRamp.LANE + ArmRamp.WIDE, half = ArmRamp.SHELF_HALF, top = ArmRamp.SHELF + 1;
            for (int tread = 0; tread <= ArmRamp.SHELF; tread++)
            {
                double from = half + tread, high = top - tread;
                edge(pose, buffer, side * (from + 0.5 + PROUD), near, side * (from + 0.5 + PROUD), far, high, color);
                edge(pose, buffer, side * (from + 1 + PROUD), near, side * (from + 1 + PROUD), far, high - 0.5, color);
                for (double c : new double[] { near - PROUD, far + PROUD })
                {
                    edge(pose, buffer, side * from, c, side * (from + 0.5), c, high, color);
                    edge(pose, buffer, side * (from + 0.5), c, side * (from + 1), c, high - 0.5, color);
                }
            }
            edge(pose, buffer, -half, far + PROUD, half, far + PROUD, top, color);
            edge(pose, buffer, -side * (half + PROUD), ArmRamp.SHELF_FROM, -side * (half + PROUD), far, top, color);
            edge(pose, buffer, side * (half + PROUD), ArmRamp.SHELF_FROM, side * (half + PROUD), near, top, color);
        }

        /** A band of light under an edge, both its sides. */
        private void edge(PoseStack.Pose pose, VertexConsumer buffer, double u0, double c0, double u1, double c1, double high, int color)
        {
            float along = (float) Math.hypot(u1 - u0, c1 - c0) / INK_SPAN, start = (float) (u0 + c0) / INK_SPAN, down = EDGE / INK_SPAN;
            var normal = way(0, 0, 1);
            corner(pose, buffer, at(u0, c0, high - EDGE), start, down, color, normal);
            corner(pose, buffer, at(u1, c1, high - EDGE), start + along, down, color, normal);
            corner(pose, buffer, at(u1, c1, high), start + along, 0, color, normal);
            corner(pose, buffer, at(u0, c0, high), start, 0, color, normal);
        }

        /** The light on the shelf and the treads as it runs down them, a wall across the lane over a band. */
        private void bow(PoseStack.Pose pose, VertexConsumer buffer, int color)
        {
            float along = state.bow;
            int side = state.laid;
            boolean shelf = along < ArmRamp.SHELF_HALF;
            double near = shelf ? ArmRamp.SHELF_FROM : ArmRamp.LANE, far = ArmRamp.LANE + ArmRamp.WIDE;
            double top = ArmRamp.top(side * along, far - 0.5, side);
            if (Double.isNaN(top))
                return;
            float u1 = (float) (far - near) / SHEET;
            var normal = way(side, 0, 0);
            corner(pose, buffer, at(side * along, near, top), 0, BAND_V - 0.01F, color, normal);
            corner(pose, buffer, at(side * along, far, top), u1, BAND_V - 0.01F, color, normal);
            corner(pose, buffer, at(side * along, far, top + WALL * 0.7), u1, 0, color, normal);
            corner(pose, buffer, at(side * along, near, top + WALL * 0.7), 0, 0, color, normal);
            // Its band goes tread by tread
            for (int step = -2; step <= 1; step++)
            {
                double from = Math.floor(along) + step, to = from + 1;
                if (from < 0)
                    continue;
                double lies = ArmRamp.top(side * (from + 0.5), far - 0.5, side);
                if (Double.isNaN(lies))
                    continue;
                float strength = 1 - Math.min(1, Math.abs((float) from + 0.5F - along) / 2.4F);
                int faded = ARGB.multiplyAlpha(color, strength);
                corner(pose, buffer, at(side * from, near, lies + OVER), 0, 0.86F, faded, new Vector3f(0, 1, 0));
                corner(pose, buffer, at(side * to, near, lies + OVER), 0, 0.9F, faded, new Vector3f(0, 1, 0));
                corner(pose, buffer, at(side * to, far, lies + OVER), u1, 0.9F, faded, new Vector3f(0, 1, 0));
                corner(pose, buffer, at(side * from, far, lies + OVER), u1, 0.86F, faded, new Vector3f(0, 1, 0));
            }
        }

        private static void corner(PoseStack.Pose pose, VertexConsumer buffer, Vector3f at, float u, float v, int color, Vector3f normal)
        {
            vertex(pose, buffer, at.x, at.y, at.z, u, v, color, LightCoordsUtil.FULL_BRIGHT, normal.x, normal.y, normal.z);
        }

        /** A box round a place, by half its way along each of its own axes, its texture laid at a pixel to a sixteenth of a block from {@code start} on along the first. */
        private static void box(PoseStack.Pose pose, VertexConsumer buffer, Vector3f middle, Vector3f a, Vector3f b, Vector3f c, float start, float sheetLong, float sheetHigh, int color, int light)
        {
            if (new Vector3f(a).cross(b).dot(c) < 0)
                c = new Vector3f(c).negate();
            quad(pose, buffer, middle, a, b, c, 1, start, sheetLong, sheetHigh, color, light);
            quad(pose, buffer, middle, a, b, c, -1, start, sheetLong, sheetHigh, color, light);
            quad(pose, buffer, middle, a, new Vector3f(c).negate(), b, 1, start + TURNED, sheetLong, sheetHigh, color, light);
            quad(pose, buffer, middle, a, new Vector3f(c).negate(), b, -1, start + TURNED, sheetLong, sheetHigh, color, light);
            quad(pose, buffer, middle, b, c, a, 1, start + 0.5F, sheetLong, sheetHigh, color, light);
            quad(pose, buffer, middle, b, c, a, -1, start + 0.5F, sheetLong, sheetHigh, color, light);
        }

        /** The face a box shows along {@code n}, or against it, wound to be seen from outside; {@code s}, {@code t} and {@code n} are right-handed. */
        private static void quad(PoseStack.Pose pose, VertexConsumer buffer, Vector3f middle, Vector3f s, Vector3f t, Vector3f n, int way, float start, float sheetLong, float sheetHigh, int color, int light)
        {
            float u0 = start / sheetLong, u1 = u0 + 2 * s.length() / sheetLong, v1 = 2 * t.length() / sheetHigh;
            float far = n.length();
            for (int k = 0; k < 4; k++)
            {
                int corner = way > 0 ? k : 3 - k;
                int i = corner == 1 || corner == 2 ? 1 : -1, j = corner >= 2 ? 1 : -1;
                vertex(pose, buffer, middle.x + n.x * way + s.x * i + t.x * j, middle.y + n.y * way + s.y * i + t.y * j, middle.z + n.z * way + s.z * i + t.z * j,
                        i > 0 ? u1 : u0, j > 0 ? 0 : v1, color, light, n.x * way / far, n.y * way / far, n.z * way / far);
            }
        }
    }
}
