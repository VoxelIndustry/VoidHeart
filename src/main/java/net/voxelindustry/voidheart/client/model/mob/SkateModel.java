package net.voxelindustry.voidheart.client.model.mob;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.client.render.state.SkateRenderState;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A broad, flat ray of flesh: a thick middle with a blunt head, two wide wings that ripple as it swims, folded high as it leaps and limp when stranded,
 * and a long thin tail ending in a barb, which lashes when it strikes. Its toothed mouth is drawn on its underside.
 */
public class SkateModel extends EntityModel<SkateRenderState>
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "skate"), "main");

    private final ModelPart body;
    private final ModelPart rightWing;
    private final ModelPart leftWing;
    private final ModelPart rightTip;
    private final ModelPart leftTip;
    private final ModelPart tail;
    private final ModelPart tailTip;

    public SkateModel(ModelPart root)
    {
        super(root);
        body = root.getChild("body");
        rightWing = body.getChild("right_wing");
        leftWing = body.getChild("left_wing");
        rightTip = rightWing.getChild("tip");
        leftTip = leftWing.getChild("tip");
        tail = body.getChild("tail");
        tailTip = tail.getChild("tip");
    }

    public static LayerDefinition createBodyLayer()
    {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        var body = root.addOrReplaceChild("body", CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-4, -1.5F, -6, 8, 3, 11)
                        // The blunt head, a little narrower and lower than the middle
                        .texOffs(0, 14).addBox(-3, -1, -9, 6, 2, 3),
                PartPose.offset(0, 22, 0));
        var right = body.addOrReplaceChild("right_wing", CubeListBuilder.create().texOffs(34, 14).addBox(-6, -0.5F, -4.5F, 6, 1, 9), PartPose.offset(-4, 0, 0));
        right.addOrReplaceChild("tip", CubeListBuilder.create().texOffs(34, 24).addBox(-4, -0.4F, -3, 4, 0.8F, 6), PartPose.offset(-6, 0, 0.5F));
        var left = body.addOrReplaceChild("left_wing", CubeListBuilder.create().texOffs(34, 14).mirror().addBox(0, -0.5F, -4.5F, 6, 1, 9), PartPose.offset(4, 0, 0));
        left.addOrReplaceChild("tip", CubeListBuilder.create().texOffs(34, 24).mirror().addBox(0, -0.4F, -3, 4, 0.8F, 6), PartPose.offset(6, 0, 0.5F));
        var tail = body.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(0, 20).addBox(-0.5F, -0.5F, 0, 1, 1, 9), PartPose.offset(0, 0, 5));
        // The barb, a hair wider than the tail and set over its end so no faces share a plane
        tail.addOrReplaceChild("tip", CubeListBuilder.create().texOffs(20, 20).addBox(-0.7F, -1.2F, 0, 1.4F, 2, 3), PartPose.offset(0, 0, 8.5F));
        return LayerDefinition.create(mesh, 64, 32);
    }

    @Override
    public void setupAnim(SkateRenderState state)
    {
        super.setupAnim(state);
        float age = state.ageInTicks;
        body.xRot = state.xRot * Mth.DEG_TO_RAD;
        float swim = Math.min(1, state.walkAnimationSpeed * 3);
        float flap;
        if (state.leaping)
            flap = -0.6F;
        else if (!state.isInWater)
            flap = 0.15F + Mth.sin(age * 0.8F) * 0.1F;
        else
            flap = Mth.sin(age * (0.18F + swim * 0.22F)) * (0.25F + swim * 0.3F);
        // The wings ripple from the body out, the tips a beat behind
        rightWing.zRot = flap;
        leftWing.zRot = -flap;
        float lag = state.isInWater && !state.leaping ? Mth.sin(age * (0.18F + swim * 0.22F) - 1.1F) * (0.3F + swim * 0.3F) : flap * 0.5F;
        rightTip.zRot = lag;
        leftTip.zRot = -lag;
        float lash = Mth.sin(state.attackTime * Mth.PI);
        tail.yRot = Mth.sin(age * 0.2F) * 0.25F + lash * 0.9F;
        tail.xRot = -0.08F + lash * -0.4F;
        tailTip.yRot = Mth.sin(age * 0.2F - 0.8F) * 0.3F;
    }
}
