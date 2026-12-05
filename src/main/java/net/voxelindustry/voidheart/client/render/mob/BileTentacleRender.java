package net.voxelindustry.voidheart.client.render.mob;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.invasion.BileTentacle;
import net.voxelindustry.voidheart.common.invasion.InvasionBalance;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A tentacle standing out of the bile: swaying with its tip hooked, rearing back from what it saw, lashing across to it, and holding it, its length
 * drawn from the pool to its victim's middle with two coils round them. Cut down, it sinks back into the pool.
 */
public class BileTentacleRender extends EntityRenderer<BileTentacle, BileTentacleRender.State>
{
    private static final Identifier TEXTURE  = Identifier.fromNamespaceAndPath(MODID, "textures/entity/flesh_tentacle.png");
    private static final RenderType TYPE     = RenderTypes.entityCutout(TEXTURE);
    private static final int        SEGMENTS = 12;
    private static final int        COILS    = 10;
    // How tall it stands swaying, how far it sways and rears, and how far under the surface it roots
    private static final float      HEIGHT   = 2.4F;
    private static final float      SWAY     = 0.35F;
    private static final float      REAR     = 1.1F;
    private static final float      ROOT     = -0.7F;
    private static final float      WIDTH    = 0.26F;
    private static final float      TIP      = 0.07F;

    public static class State extends EntityRenderState
    {
        BileTentacle.Mood mood = BileTentacle.Mood.SWAYING;
        float             age;
        float             moodAge;
        int               seed;
        boolean           hasVictim;
        /** Its victim's middle, from the root */
        Vec3              victim = Vec3.ZERO;
        float             victimWidth;
    }

    public BileTentacleRender(EntityRendererProvider.Context context)
    {
        super(context);
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public void extractRenderState(BileTentacle tentacle, State state, float partialTicks)
    {
        super.extractRenderState(tentacle, state, partialTicks);
        state.mood = tentacle.mood();
        state.age = tentacle.tickCount + partialTicks;
        state.moodAge = tentacle.tickCount - tentacle.moodSeenAt + partialTicks;
        state.seed = tentacle.getId();
        var victim = tentacle.victim();
        state.hasVictim = victim != null;
        if (victim != null)
        {
            state.victim = victim.getPosition(partialTicks).add(0, victim.getBbHeight() * 0.45, 0).subtract(tentacle.getPosition(partialTicks));
            state.victimWidth = victim.getBbWidth();
        }
    }

    @Override
    protected AABB getBoundingBoxForCulling(BileTentacle tentacle, float partialTicks)
    {
        double reach = InvasionBalance.BILE_TENTACLE_REACH + 1;
        return super.getBoundingBoxForCulling(tentacle, partialTicks).inflate(reach, 1, reach);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        super.submit(state, poseStack, collector, camera);
        collector.submitCustomGeometry(poseStack, TYPE, (pose, buffer) -> draw(pose, buffer, state));
    }

    private static void draw(PoseStack.Pose pose, VertexConsumer buffer, State state)
    {
        var mood = state.mood;
        if ((mood == BileTentacle.Mood.LASHING || mood == BileTentacle.Mood.HOLDING) && state.hasVictim)
        {
            reach(pose, buffer, state);
            return;
        }
        float rise = mood == BileTentacle.Mood.SINKING ? Math.max(0, 1 - state.moodAge / BileTentacle.SINK_TICKS) : Math.min(1, state.age / 10);
        float rear = mood == BileTentacle.Mood.REARING ? Math.min(1, state.moodAge / InvasionBalance.BILE_TENTACLE_REAR) : 0;
        // It leans back away from what it is about to strike
        var away = state.hasVictim ? new Vec3(-state.victim.x, 0, -state.victim.z).normalize() : Vec3.ZERO;
        var points = new ArrayList<Vec3>();
        for (int i = 0; i <= SEGMENTS; i++)
        {
            float t = (float) i / SEGMENTS;
            double x = Math.sin(state.age * 0.06F + t * 2.2F + state.seed) * SWAY * t;
            double z = Math.cos(state.age * 0.05F + t * 1.7F + state.seed) * SWAY * t;
            // Its tip hooks over
            double hook = t * t * 0.6;
            x += Math.sin(state.seed) * hook;
            z += Math.cos(state.seed) * hook;
            double lean = Math.sin(t * Math.PI / 2) * REAR * rear;
            points.add(new Vec3(x + away.x * lean, ROOT + t * HEIGHT * rise * (1 - 0.25 * rear), z + away.z * lean));
        }
        FleshTubes.tube(pose, buffer, points, WIDTH, TIP, 0.3F, state.lightCoords);
    }

    /**
     * Lashing out across to its victim, then holding it, sagging and writhing along its length, coiled twice round its victim's middle.
     */
    private static void reach(PoseStack.Pose pose, VertexConsumer buffer, State state)
    {
        float reached = state.mood == BileTentacle.Mood.LASHING ? Math.min(1, state.moodAge / InvasionBalance.BILE_TENTACLE_LASH) : 1;
        var root = new Vec3(0, ROOT, 0);
        var tip = root.add(state.victim.subtract(root).scale(reached));
        var span = tip.subtract(root);
        var points = new ArrayList<Vec3>();
        for (int i = 0; i <= SEGMENTS; i++)
        {
            float t = (float) i / SEGMENTS;
            // Rising out of the bile before it arcs across, writhing as it pulls
            double arch = Math.sin(t * Math.PI) * (0.5 + 0.1 * Mth.sin(state.age * 0.5F));
            double wave = Math.sin(t * Math.PI * 3 + state.age * 0.7F) * 0.1 * Math.sin(t * Math.PI);
            var side = span.lengthSqr() < 1.0E-4 ? Vec3.ZERO : span.cross(new Vec3(0, 1, 0)).normalize().scale(wave);
            points.add(root.add(span.scale(t)).add(0, arch, 0).add(side));
        }
        FleshTubes.tube(pose, buffer, points, WIDTH, 0.13F, 0.25F, state.lightCoords);
        if (reached < 1)
            return;
        List<Vec3> coil = new ArrayList<>();
        double radius = state.victimWidth * 0.62 + 0.08;
        double start = Math.atan2(-span.z, -span.x);
        for (int i = 0; i <= COILS * 2; i++)
        {
            double angle = start + i * Math.PI / COILS;
            coil.add(state.victim.add(Math.cos(angle) * radius, -0.3 + i * 0.03, Math.sin(angle) * radius));
        }
        FleshTubes.tube(pose, buffer, coil, 0.13F, 0.07F, 0.2F, state.lightCoords);
    }
}
