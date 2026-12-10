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
import net.voxelindustry.voidheart.client.render.state.DiverRenderState;
import net.voxelindustry.voidheart.common.content.mob.Diver;
import net.voxelindustry.voidheart.common.world.daedalus.DiverDraw;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A hulking diving suit: a barrel of a torso belted with lead weights, a brass corselet bolted to a helmet that never turns on it, a porthole before and
 * one to each side and a valve on top, a tank on its back with a hose looping into the helmet, short legs in weighted boots. Its right arm ends in a
 * corrugated hose with a bell mouth, raised before it through the grab; its left in a heavy fist.
 */
public class DiverModel extends EntityModel<DiverRenderState>
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "diver"), "main");

    private static final float WALK_RATE   = 0.45F;
    private static final float LEG_SWING   = 0.5F;
    private static final float ARM_SWING   = 0.25F;
    /** Its pump's slow breath, swelling the torso and bobbing the body. */
    private static final float PUMP_RATE   = 0.08F;
    private static final float PUMP_BOB    = 0.35F;
    /** Its hose arm raised before it, turned a little in toward its middle. */
    private static final float HOSE_RAISED = -Mth.HALF_PI;
    private static final float HOSE_INWARD = 0.18F;
    /** How fast and how far the raised hose shudders while it draws. */
    private static final float DRAW_RATE   = 1.3F;
    private static final float DRAW_SHAKE  = 0.04F;
    private static final float PUNCH_PITCH = -1.5F;

    private final ModelPart body;
    private final ModelPart rightArm;
    private final ModelPart leftArm;
    private final ModelPart rightLeg;
    private final ModelPart leftLeg;

    public DiverModel(ModelPart root)
    {
        super(root);
        body = root.getChild("body");
        rightArm = body.getChild("right_arm");
        leftArm = body.getChild("left_arm");
        rightLeg = root.getChild("right_leg");
        leftLeg = root.getChild("left_leg");
    }

    public static LayerDefinition createBodyLayer()
    {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();

        // From the hip: the torso, its belt and the two lead weights hung on its front, the corselet the helmet is bolted into, the helmet with its
        // portholes and valve, the tank on its back and the hose from the tank's top into the helmet's back
        var body = root.addOrReplaceChild("body", CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-7, -13, -5, 14, 13, 10)
                        .texOffs(0, 23).addBox(-7.5F, -3.5F, -5.5F, 15, 3, 11)
                        .texOffs(110, 0).addBox(-5, -4, -6, 3, 4, 1)
                        .texOffs(110, 0).addBox(2, -4, -6, 3, 4, 1)
                        .texOffs(0, 37).addBox(-7.5F, -14.5F, -5.5F, 15, 3, 11)
                        .texOffs(48, 0).addBox(-5, -24, -5, 10, 10, 10)
                        .texOffs(88, 0).addBox(-3, -22, -6, 6, 6, 1)
                        .texOffs(88, 7).addBox(-6, -21, -2, 1, 4, 4)
                        .texOffs(88, 7).mirror().addBox(5, -21, -2, 1, 4, 4).mirror(false)
                        .texOffs(102, 0).addBox(-1, -26, -1, 2, 2.5F, 2)
                        .texOffs(52, 20).addBox(-4, -12, 4.5F, 8, 10, 4)
                        .texOffs(76, 20).addBox(-1, -17, 6, 2, 5.5F, 2)
                        .texOffs(98, 7).addBox(-0.9F, -16.9F, 4, 1.8F, 1.8F, 2.5F),
                PartPose.offset(0, 13, 0));

        var hose = body.addOrReplaceChild("right_arm", CubeListBuilder.create()
                        .texOffs(76, 34).addBox(-3, -2.5F, -3, 6, 4, 6)
                        .texOffs(52, 34).addBox(-2, 0, -2, 4, 8, 4)
                        .texOffs(100, 34).addBox(-1.5F, 7.5F, -1.5F, 3, 5, 3)
                        .texOffs(100, 20).addBox(-3, 12, -3, 6, 3, 6),
                PartPose.offset(-8.5F, -11, 0));
        body.addOrReplaceChild("left_arm", CubeListBuilder.create().mirror()
                        .texOffs(76, 34).addBox(-3, -2.5F, -3, 6, 4, 6)
                        .texOffs(52, 46).addBox(-2, 0, -2, 4, 9, 4)
                        .texOffs(68, 46).addBox(-2.5F, 8.5F, -2.5F, 5, 5, 5),
                PartPose.offset(8.5F, -11, 0));

        addLeg(root, "right_leg", -3.6F, false);
        addLeg(root, "left_leg", 3.6F, true);
        return LayerDefinition.create(mesh, 128, 64);
    }

    /** A short leg sunk into a weighted boot, a lead ring round its ankle. */
    private static PartDefinition addLeg(PartDefinition root, String name, float x, boolean mirror)
    {
        var builder = CubeListBuilder.create();
        if (mirror)
            builder.mirror();
        builder.texOffs(0, 51).addBox(-2.5F, 0, -2.5F, 5, 8, 5)
                .texOffs(20, 51).addBox(-3.5F, 6, -3, 7, 2, 6)
                .texOffs(88, 44).addBox(-3, 7, -4.5F, 6, 4, 8);
        return root.addOrReplaceChild(name, builder, PartPose.offset(x, 13, 0));
    }

    @Override
    public void setupAnim(DiverRenderState state)
    {
        super.setupAnim(state);

        float speed = state.walkAnimationSpeed;
        float stride = state.walkAnimationPos * WALK_RATE;
        float swing = Mth.sin(stride) * speed;
        rightLeg.xRot = swing * LEG_SWING;
        leftLeg.xRot = -swing * LEG_SWING;

        float pump = Mth.sin(state.ageInTicks * PUMP_RATE);
        body.y = 13 + pump * PUMP_BOB + Math.abs(swing) * 0.6F;

        float raised = raised(state.grab);
        float shake = state.grab > 0 && state.grab <= Diver.HOLDING ? Mth.sin(state.ageInTicks * DRAW_RATE) * DRAW_SHAKE * raised : 0;
        rightArm.xRot = Mth.lerp(raised, -swing * ARM_SWING, HOSE_RAISED) + shake;
        rightArm.yRot = raised * HOSE_INWARD;

        float leftPitch = swing * ARM_SWING;
        if (state.attackTime > 0)
            leftPitch = Mth.lerp(Mth.sin(state.attackTime * Mth.PI), leftPitch, PUNCH_PITCH);
        leftArm.xRot = leftPitch;
    }

    /** How far its hose arm is raised, 0 to 1: up through the tell, held, then down through its recovery. */
    private static float raised(float grab)
    {
        if (grab <= 0)
            return 0;
        float up = Mth.clamp(grab / DiverDraw.TELL_TICKS, 0, 1);
        float down = Mth.clamp(1 - (grab - Diver.HOLDING) / DiverDraw.RECOVER_TICKS, 0, 1);
        float raised = grab <= Diver.HOLDING ? up : down;
        return raised * raised * (3 - 2 * raised);
    }
}
