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
import net.voxelindustry.voidheart.client.render.mob.KeepSiegeRamRender;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A siege ram: a shed of dark timber on four wheels under a roof of riveted iron plates, and under the roof an iron-headed beam hung from two chains, which
 * swings back and is let go into whatever stands before it.
 */
public class KeepSiegeRamModel extends EntityModel<KeepSiegeRamRender.State>
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "keep_siege_ram"), "main");

    /** How far its beam is drawn back at the top of its swing, and how far it follows through, in radians. */
    private static final float DRAWN   = 0.55F;
    private static final float THROUGH = 0.3F;
    /** The parts of a swing: drawn back by then, struck home by then, the rest settling. */
    private static final float DRAWN_AT  = 0.7F;
    private static final float STRUCK_AT = 0.76F;
    /** How far its beam sways as it rolls. */
    private static final float SWAY    = 0.06F;
    /** How far its wheels turn for each block it rolls, in radians. */
    private static final float WHEEL_TURN = 0.9F;

    private final ModelPart   beam;
    private final ModelPart[] wheels = new ModelPart[4];

    public KeepSiegeRamModel(ModelPart root)
    {
        super(root);
        beam = root.getChild("beam");
        for (int wheel = 0; wheel < wheels.length; wheel++)
            wheels[wheel] = root.getChild("wheel" + wheel);
    }

    public static LayerDefinition createLayer()
    {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();

        for (int side : new int[] { -1, 1 })
        {
            var sill = CubeListBuilder.create().texOffs(0, 0);
            if (side < 0)
                sill.mirror();
            root.addOrReplaceChild(side < 0 ? "sill_left" : "sill_right", sill.addBox(-1, -1, -18, 2, 2, 36), PartPose.offset(side * 12, 21, 0));
            for (int end : new int[] { -1, 1 })
                root.addOrReplaceChild("post_" + (side < 0 ? "left_" : "right_") + (end < 0 ? "front" : "back"),
                        CubeListBuilder.create().texOffs(106, 0).addBox(-1, 0, -1, 2, 16, 2), PartPose.offset(side * 11, 5, end * 16));
        }

        int wheel = 0;
        for (int side : new int[] { -1, 1 })
        {
            for (int end : new int[] { -1, 1 })
            {
                var builder = CubeListBuilder.create().texOffs(80, 0);
                if (side < 0)
                    builder.mirror();
                root.addOrReplaceChild("wheel" + wheel++, builder.addBox(-1, -5, -5, 2, 10, 10), PartPose.offset(side * 14.5F, 19, end * 11));
            }
        }

        // A plate roof pitched from the ridge down onto the posts
        float pitch = (float) Math.atan2(5, 12);
        root.addOrReplaceChild("ridge", CubeListBuilder.create().texOffs(0, 40).addBox(-1, -1, -20, 2, 2, 40), PartPose.ZERO);
        root.addOrReplaceChild("roof_right", CubeListBuilder.create().texOffs(0, 84).addBox(0, 0, -19, 15, 1, 38),
                PartPose.offsetAndRotation(0, 0.5F, 0, 0, 0, pitch));
        root.addOrReplaceChild("roof_left", CubeListBuilder.create().texOffs(0, 84).mirror().addBox(-15, 0, -19, 15, 1, 38),
                PartPose.offsetAndRotation(0, 0.5F, 0, 0, 0, -pitch));

        var beam = root.addOrReplaceChild("beam", CubeListBuilder.create()
                .texOffs(116, 0).addBox(-0.5F, 0, -10.5F, 1, 10, 1)
                .texOffs(116, 0).addBox(-0.5F, 0, 9.5F, 1, 10, 1)
                .texOffs(110, 84).addBox(-2, 9, -22, 4, 4, 40)
                .texOffs(122, 0).addBox(-3, 8, -27, 6, 6, 6)
                .texOffs(146, 0).addBox(-2, 9, -14, 4, 4, 1, ModelBoxes.PROUD)
                .texOffs(146, 0).addBox(-2, 9, 8, 4, 4, 1, ModelBoxes.PROUD), PartPose.offset(0, 5, 0));
        return LayerDefinition.create(mesh, 256, 128);
    }

    @Override
    public void setupAnim(KeepSiegeRamRender.State state)
    {
        super.setupAnim(state);
        float rolled = state.walkAnimationPos;
        for (var wheel : wheels)
            wheel.xRot = rolled * WHEEL_TURN;
        beam.xRot = swingAngle(state.swing) + Mth.sin(rolled * 0.6F) * SWAY * state.walkAnimationSpeed;
    }

    /** Back slowly, home at once, then settling, from 0 to 1 through a swing; 0 while it hangs. */
    static float swingAngle(float swing)
    {
        if (swing < 0)
            return 0;
        if (swing < DRAWN_AT)
            return DRAWN * Mth.sin(swing / DRAWN_AT * Mth.HALF_PI);
        if (swing < STRUCK_AT)
            return Mth.lerp((swing - DRAWN_AT) / (STRUCK_AT - DRAWN_AT), DRAWN, -THROUGH);
        return -THROUGH * (1 - (swing - STRUCK_AT) / (1 - STRUCK_AT));
    }
}
