package net.voxelindustry.voidheart.client.model.mob;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.client.render.state.IngrownRenderState;
import net.voxelindustry.voidheart.common.content.mob.Ingrown;
import net.voxelindustry.voidheart.common.world.daedalus.IngrownRidge;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A citizen fused at the waist into a slab of living stone that it drags behind it, a crag on the slab's back. It leans forward over the slab, and its
 * arms are long enough to hang to the floor, which it pulls itself along with. Its slam raises both arms high and brings them down on the floor before it.
 */
public class IngrownModel extends EntityModel<IngrownRenderState>
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "ingrown"), "main");

    private static final float REST_LEAN     = 0.3F;
    /** How far ahead of straight down its arms hang, so its hands rest on the floor before the slab rather than in it. */
    private static final float REST_REACH    = 0.2F;
    private static final float WALK_RATE     = 0.45F;
    private static final float PULL_REACH    = 0.9F;
    private static final float TORSO_SWAY    = 0.08F;
    private static final float BREATH_RATE   = 0.06F;
    private static final float BREATH        = 0.03F;
    private static final float RAISED_PITCH  = -2.9F;
    private static final float RAISE_TICKS   = 14;
    private static final float DROP_TICKS    = 3;
    private static final float SLAMMED_PITCH = -1.1F;
    private static final float LEAN_BACK     = -0.15F;
    private static final float LEAN_SLAM     = 0.75F;
    private static final float LASH_PITCH    = -2.2F;
    private static final float LASH_SWEEP    = 0.6F;

    private final ModelPart torso;
    private final ModelPart head;
    private final ModelPart rightArm;
    private final ModelPart leftArm;

    public IngrownModel(ModelPart root)
    {
        super(root);
        torso = root.getChild("torso");
        head = torso.getChild("head");
        rightArm = torso.getChild("right_arm");
        leftArm = torso.getChild("left_arm");
    }

    public static LayerDefinition createBodyLayer()
    {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();

        // The slab, its front under the waist and its crag sunk a little into its back so that no faces meet
        root.addOrReplaceChild("slab", CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-10, -11, -12, 20, 11, 24)
                        .texOffs(0, 35).addBox(-7, -15, -6, 14, 5, 12),
                PartPose.offset(0, 24, 4));

        // The waist sinks into the slab, its front a block's sixteenth behind the slab's
        var torso = root.addOrReplaceChild("torso", CubeListBuilder.create().texOffs(88, 0).addBox(-5, -18, -3, 10, 19, 6), PartPose.offset(0, 14, -4));
        torso.addOrReplaceChild("head", CubeListBuilder.create().texOffs(88, 25).addBox(-4, -8, -5, 8, 8, 8), PartPose.offset(0, -17.5F, -1));
        addArm(torso, "right_arm", -6.5F, false);
        addArm(torso, "left_arm", 6.5F, true);
        return LayerDefinition.create(mesh, 128, 128);
    }

    private static void addArm(PartDefinition torso, String name, float x, boolean mirror)
    {
        var builder = CubeListBuilder.create();
        if (mirror)
            builder.mirror();
        // The hand starts inside the arm's end, so the two don't share a face
        builder.texOffs(0, 52).addBox(-2, -2, -2, 4, 22, 4)
                .texOffs(16, 52).addBox(-2.5F, 19.5F, -2.5F, 5, 5, 5);
        torso.addOrReplaceChild(name, builder, PartPose.offset(x, -15, 0));
    }

    @Override
    public void setupAnim(IngrownRenderState state)
    {
        super.setupAnim(state);

        float speed = state.walkAnimationSpeed;
        float stride = state.walkAnimationPos * WALK_RATE;
        float breath = Mth.sin(state.ageInTicks * BREATH_RATE) * BREATH;
        float lean = REST_LEAN + breath;

        // The arms hang to the floor before the slab whatever the lean, and reach ahead in turn to pull it along
        float rightPitch = -lean - REST_REACH - Math.max(0, Mth.sin(stride)) * PULL_REACH * speed;
        float leftPitch = -lean - REST_REACH - Math.max(0, -Mth.sin(stride)) * PULL_REACH * speed;
        float rightRoll = 0;
        torso.zRot = Mth.cos(stride) * TORSO_SWAY * speed;

        if (state.attackTime > 0)
        {
            float swing = Mth.sin(state.attackTime * Mth.PI);
            rightPitch = -lean + LASH_PITCH * swing;
            rightRoll = LASH_SWEEP * swing;
        }

        if (state.slam > 0)
        {
            float raise = slamPitch(state.slam);
            rightPitch = leftPitch = -lean + raise;
            rightRoll = 0;
            lean += slamLean(state.slam);
            rightPitch -= slamLean(state.slam);
            leftPitch -= slamLean(state.slam);
            torso.zRot = 0;
        }

        torso.xRot = lean;
        head.xRot = state.xRot * Mth.DEG_TO_RAD * 0.5F - lean;
        head.yRot = state.yRot * Mth.DEG_TO_RAD * 0.6F;
        rightArm.xRot = rightPitch;
        leftArm.xRot = leftPitch;
        rightArm.zRot = rightRoll;
        leftArm.zRot = 0;
    }

    /**
     * Both arms rise slowly overhead through the tell, come down all at once in its last ticks and stay on the floor while the ridge rises.
     */
    private static float slamPitch(float ticks)
    {
        int windup = IngrownRidge.WINDUP;
        if (ticks < windup - DROP_TICKS)
            return RAISED_PITCH * Mth.clamp(ticks / RAISE_TICKS, 0, 1);
        if (ticks < windup)
            return Mth.lerp((ticks - (windup - DROP_TICKS)) / DROP_TICKS, RAISED_PITCH, SLAMMED_PITCH);
        return SLAMMED_PITCH * recovery(ticks);
    }

    /** How far forward over the slab it bends, beyond its rest: back while it gathers, far over the floor once it lands. */
    private static float slamLean(float ticks)
    {
        int windup = IngrownRidge.WINDUP;
        if (ticks < windup - DROP_TICKS)
            return LEAN_BACK * Mth.clamp(ticks / RAISE_TICKS, 0, 1);
        if (ticks < windup)
            return Mth.lerp((ticks - (windup - DROP_TICKS)) / DROP_TICKS, LEAN_BACK, LEAN_SLAM);
        return LEAN_SLAM * recovery(ticks);
    }

    /** 1 while the ridge rises, easing to 0 over the last of the recovery. */
    private static float recovery(float ticks)
    {
        float end = IngrownRidge.WINDUP + IngrownRidge.REACH * IngrownRidge.TICKS_PER_CELL + IngrownRidge.THROW_LEAD + Ingrown.RECOVER_TICKS;
        return Mth.clamp((end - ticks) / Ingrown.RECOVER_TICKS, 0, 1);
    }
}
