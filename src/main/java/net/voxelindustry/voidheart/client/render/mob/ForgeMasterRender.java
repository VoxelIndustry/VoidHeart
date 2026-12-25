package net.voxelindustry.voidheart.client.render.mob;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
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
import net.voxelindustry.voidheart.client.model.mob.ForgeMasterModel;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.client.render.blight.EclipseThreadRender;
import net.voxelindustry.voidheart.client.render.state.ForgeMasterRenderState;
import net.voxelindustry.voidheart.common.content.palatine.forge.Arsenal.Weapon;
import net.voxelindustry.voidheart.common.content.palatine.forge.ForgeForms;
import net.voxelindustry.voidheart.common.content.palatine.forge.ForgeMaster;
import net.voxelindustry.voidheart.common.content.palatine.forge.ForgePhase;
import net.voxelindustry.voidheart.common.content.palatine.forge.StrokeRings;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;
import static net.voxelindustry.voidheart.common.content.palatine.forge.ForgeBalance.*;

/** The master of the forge, with the threads he draws and the rings his blows send out over the floor. */
public class ForgeMasterRender extends MobRenderer<ForgeMaster, ForgeMasterRenderState, ForgeMasterModel>
{
    static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/entity/palatine/forge_master.png");
    static final Identifier GLOW    = Identifier.fromNamespaceAndPath(MODID, "textures/entity/palatine/forge_master_glow.png");
    private static final Identifier RING = Identifier.fromNamespaceAndPath(MODID, "textures/entity/palatine/forge_ring.png");

    private static final RenderType FADING  = RenderTypes.entityCutoutDissolve(TEXTURE, PallbearerRender.KEEPER_FADE);
    private static final RenderType TINT    = VoidHeartRenderTypes.tint(RING);
    private static final RenderType RADIANT = VoidHeartRenderTypes.radiant(RING);
    /** The least light he is seen by. */
    private static final int   LIT = 11;
    private static final float YAW_MOST = 1.2F, PITCH_MOST = 0.7F;
    private static final double REACH = 26;
    // A ring: how wide its band is, how far over the floor, how long a stretch of its sheet is, and its colours
    private static final float BAND = 0.8F, OVER = 0.06F, SHEET = 3, WALL = 0.9F, WALL_V = 0.6F;
    private static final int   PALE = 0xD9D4E6, DARK = 0x0C0910;
    private static final float THREAD = 0.05F;

    public ForgeMasterRender(EntityRendererProvider.Context context)
    {
        super(context, new ForgeMasterModel(context.bakeLayer(ForgeMasterModel.LAYER)), 1.4F);
        addLayer(new VoidGlowLayer<>(this, GLOW, state -> state.presence > 0.5F));
    }

    @Override
    public ForgeMasterRenderState createRenderState()
    {
        return new ForgeMasterRenderState();
    }

    @Override
    public void extractRenderState(ForgeMaster master, ForgeMasterRenderState state, float partialTicks)
    {
        super.extractRenderState(master, state, partialTicks);
        state.presence = master.presence(partialTicks);
        state.lightCoords = LightCoordsUtil.pack(Math.max(LIT, LightCoordsUtil.block(state.lightCoords)), LightCoordsUtil.sky(state.lightCoords));
        if (state.deathTime > 0)
            state.hasRedOverlay = false;
        float time = master.phaseTime(partialTicks);
        var phase = master.phase();
        var weapon = master.weapon();
        boolean anvil = phase == ForgePhase.TEMPER;
        state.lain = anvil ? weapon : null;
        state.held = anvil || phase == ForgePhase.WORK || master.isOut() ? null : weapon;
        state.warp = master.isWarp();
        state.working = phase == ForgePhase.WORK;
        state.worn = master.isLast();
        state.grasp = phase == ForgePhase.GRASP ? (float) ForgeForms.grasp(time) : 0;
        // His hands are empty with the pike out, so he holds his hammer meanwhile
        var hold = ForgeForms.hold(phase, weapon, time);
        if (master.isOut() && phase != ForgePhase.THROW)
            hold = ForgeForms.carried(null);
        double round = hold.round(), side = hold.side();
        if (phase == ForgePhase.GATHER && time > GATHER_WINDUP)
        {
            // He goes round with it
            double spun = Math.max(-360, Math.min(0, side - 75));
            state.bodyRot += (float) spun;
            round -= spun;
            side -= spun;
        }
        state.round = (float) Math.toRadians(round);
        state.up = (float) Math.toRadians(hold.up());
        state.side = (float) Math.toRadians(side);
        state.reach = (float) hold.reach();
        state.height = (float) hold.height();
        state.steadies = anvil || phase == ForgePhase.WORK;
        state.both = !state.steadies && state.held != Weapon.NEEDLE && phase != ForgePhase.THROW && (state.held != null || phase == ForgePhase.SMITE || phase == ForgePhase.FLURRY);
        state.stride = master.stride(partialTicks);
        state.pace = master.pace(partialTicks);
        state.kneel = kneel(phase, time, state.deathTime);
        state.tuck = phase == ForgePhase.RETURN || phase == ForgePhase.SMITE ? Mth.sin(Mth.clamp((time - LEAP_WINDUP) / LEAP_TICKS, 0, 1) * Mth.PI) : 0;
        state.lean = phase == ForgePhase.LUNGE ? lunge(time % LUNGE_EACH) : phase == ForgePhase.GRASP ? 0.25F * state.grasp : state.steadies ? 0.08F : 0;
        look(master, state, partialTicks);

        var at = master.getPosition(partialTicks);
        state.rings.clear();
        var rings = StrokeRings.of(phase);
        for (int n = 0; n < rings.count(); n++)
        {
            double front = rings.front(n, time);
            if (front > 0.4)
                state.rings.add((float) front);
        }
        var from = master.ringsFrom(partialTicks).subtract(at);
        state.ringX = (float) from.x;
        state.ringY = (float) from.y;
        state.ringZ = (float) from.z;
        threads(master, state, at, phase, time, partialTicks);
    }

    private static float kneel(ForgePhase phase, float time, float deathTime)
    {
        if (deathTime > 0)
            return Mth.clamp(deathTime / 20, 0, 1);
        return switch (phase)
        {
            case FALTER -> Mth.clamp(time / 8, 0, 1) * Mth.clamp((FALTER_TICKS - time) / 12, 0, 1);
            case SHATTER -> Mth.clamp(time / 6, 0, 1) * Mth.clamp((SHATTER_TICKS - time) / 12, 0, 1);
            case RETURN, SMITE -> 0.5F * Mth.clamp(time / 6, 0, 1) * Mth.clamp((LEAP_WINDUP + 1 - time) / 2, 0, 1);
            default -> 0;
        };
    }

    private static float lunge(float into)
    {
        return 0.45F * Mth.clamp((into - LUNGE_WINDUP) / 3, 0, 1) * Mth.clamp((LUNGE_EACH - into) / 5, 0, 1) - 0.15F * Mth.clamp(into / 8, 0, 1) * Mth.clamp((LUNGE_WINDUP + 1 - into) / 2, 0, 1);
    }

    private static void look(ForgeMaster master, ForgeMasterRenderState state, float partialTicks)
    {
        state.headYaw = 0;
        // Down at his work, with nobody to look at
        state.headPitch = state.steadies ? 0.5F : 0.1F;
        var watched = master.phase() == ForgePhase.WORK ? null : master.gaze();
        if (watched == null || state.deathTime > 0 || state.kneel > 0.5F)
            return;
        var way = watched.getEyePosition(partialTicks).subtract(master.getPosition(partialTicks).add(0, TALL * 0.9, 0));
        state.headYaw = Mth.clamp(Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(-way.x, way.z)) - state.bodyRot) * Mth.DEG_TO_RAD, -YAW_MOST, YAW_MOST);
        state.headPitch = Mth.clamp((float) -Math.atan2(way.y, way.horizontalDistance()), -PITCH_MOST, PITCH_MOST);
    }

    private static void threads(ForgeMaster master, ForgeMasterRenderState state, Vec3 at, ForgePhase phase, float time, float partialTicks)
    {
        state.threads.clear();
        if (state.held != Weapon.NEEDLE)
            return;
        double bearing = Math.toRadians(state.bodyRot) + state.side;
        state.hand = new Vec3(-Math.sin(bearing) * state.reach, state.height, Math.cos(bearing) * state.reach);
        float taut = phase == ForgePhase.UNSEAM ? Mth.clamp(time / UNSEAM_TICKS, 0, 1) : 0;
        for (var player : master.level().players())
        {
            int open = master.threads(player);
            for (int n = 0; n < open; n++)
            {
                var to = player.getPosition(partialTicks).subtract(at).add(Math.sin(n * 2.4) * 0.22, 0.7 + n * 0.23 % 0.8, Math.cos(n * 2.4) * 0.22);
                state.threads.add(new ForgeMasterRenderState.Thread(to, taut));
            }
        }
    }

    @Override
    public void submit(ForgeMasterRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        if (state.presence > 0)
            super.submit(state, poseStack, collector, camera);
        if (!state.rings.isEmpty())
        {
            var rings = state.rings.toArray(Float[]::new);
            collector.submitCustomGeometry(poseStack, TINT, (pose, buffer) -> rings(state, rings, pose, buffer, DARK, 0.75F));
            collector.order(1).submitCustomGeometry(poseStack, RADIANT, (pose, buffer) -> rings(state, rings, pose, buffer, PALE, 1));
        }
        if (!state.threads.isEmpty())
        {
            var eye = camera.pos.subtract(state.x, state.y, state.z);
            for (var thread : state.threads)
                EclipseThreadRender.submitThread(poseStack, collector, state.hand, thread.to(), eye, THREAD * (1 + thread.taut()), 0.35F + 0.65F * thread.taut(), (1 - thread.taut()) * 0.9F, state.ageInTicks);
        }
    }

    private static void rings(ForgeMasterRenderState state, Float[] rings, PoseStack.Pose pose, VertexConsumer buffer, int color, float strength)
    {
        for (float radius : rings)
        {
            int tint = ARGB.color(strength * Mth.clamp((float) (RING_REACH - radius) / 4, 0, 1), color);
            int count = Math.max(12, Mth.ceil(Mth.TWO_PI * radius / 1.5F));
            float around = Math.max(1, Math.round(Mth.TWO_PI * radius / SHEET)), inner = Math.max(0, radius - BAND), outer = radius + BAND * 0.35F;
            for (int n = 0; n < count; n++)
            {
                float a = Mth.TWO_PI * n / count, b = Mth.TWO_PI * (n + 1) / count, u0 = around * n / count, u1 = around * (n + 1) / count;
                float ax = Mth.cos(a), az = Mth.sin(a), bx = Mth.cos(b), bz = Mth.sin(b), y = state.ringY + OVER;
                vertex(pose, buffer, state.ringX + ax * inner, y, state.ringZ + az * inner, u0, WALL_V, tint, 0, 1, 0);
                vertex(pose, buffer, state.ringX + ax * outer, y, state.ringZ + az * outer, u0, 1, tint, 0, 1, 0);
                vertex(pose, buffer, state.ringX + bx * outer, y, state.ringZ + bz * outer, u1, 1, tint, 0, 1, 0);
                vertex(pose, buffer, state.ringX + bx * inner, y, state.ringZ + bz * inner, u1, WALL_V, tint, 0, 1, 0);
                vertex(pose, buffer, state.ringX + ax * radius, y, state.ringZ + az * radius, u0, WALL_V - 0.01F, tint, ax, 0, az);
                vertex(pose, buffer, state.ringX + bx * radius, y, state.ringZ + bz * radius, u1, WALL_V - 0.01F, tint, bx, 0, bz);
                vertex(pose, buffer, state.ringX + bx * radius, y + WALL, state.ringZ + bz * radius, u1, 0, tint, bx, 0, bz);
                vertex(pose, buffer, state.ringX + ax * radius, y + WALL, state.ringZ + az * radius, u0, 0, tint, ax, 0, az);
            }
        }
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, float x, float y, float z, float u, float v, int color, float nx, float ny, float nz)
    {
        buffer.addVertex(pose, x, y, z).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, nx, ny, nz);
    }

    @Override
    protected @Nullable RenderType getRenderType(ForgeMasterRenderState state, boolean visible, boolean translucent, boolean glowing)
    {
        return visible && state.presence < 1 ? FADING : super.getRenderType(state, visible, translucent, glowing);
    }

    @Override
    protected int getModelTint(ForgeMasterRenderState state)
    {
        return ARGB.white(state.presence);
    }

    @Override
    protected float getFlipDegrees()
    {
        return 0;
    }

    @Override
    protected AABB getBoundingBoxForCulling(ForgeMaster master, float partialTicks)
    {
        return super.getBoundingBoxForCulling(master, partialTicks).inflate(REACH, 5, REACH);
    }

    @Override
    protected float getShadowRadius(ForgeMasterRenderState state)
    {
        return super.getShadowRadius(state) * state.presence;
    }

    @Override
    public Identifier getTextureLocation(ForgeMasterRenderState state)
    {
        return TEXTURE;
    }
}
