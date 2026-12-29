package net.voxelindustry.voidheart.client.render.atelier;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.common.content.atelier.mess.AtelierGun;

import static net.voxelindustry.voidheart.VoidHeart.MODID;
import static net.voxelindustry.voidheart.client.render.atelier.KernacianMessModel.*;

/**
 * One of the hall's rotary guns, in the Mess's own materials: an iron port pushed out of the wall, its two leaves swinging aside, a slide run out of it
 * with the gun on a fork at its end, six barrels turning in a brass collar. Built looking along -z from the wall's face, up being -y.
 */
public class AtelierGunModel extends EntityModel<AtelierGunRender.State>
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "atelier_gun"), "main");

    private static final int BARRELS = 6;
    private static final float BARREL_RING = 3.4F, LEAF_OPEN = 1.9F, PORT_PROUD = 3;
    /** Where the shares of its coming out go: the port out of the wall, then its leaves, then the slide, overlapping a little. */
    private static final float PORT_BY = 0.25F, LEAVES_FROM = 0.2F, LEAVES_BY = 0.55F, SLIDE_FROM = 0.4F;

    private final ModelPart port, leftLeaf, rightLeaf, slide, gun, barrels;

    public AtelierGunModel(ModelPart root)
    {
        super(root);
        port = root.getChild("port");
        leftLeaf = port.getChild("left_leaf");
        rightLeaf = port.getChild("right_leaf");
        slide = root.getChild("slide");
        gun = slide.getChild("gun");
        barrels = gun.getChild("barrels");
    }

    public static LayerDefinition createBodyLayer()
    {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();
        // Stood 3 out of the wall once pushed out, all of it hidden in the wall before
        var port = root.addOrReplaceChild("port", cube(VOID).addBox(-10, -10, 1.5F, 20, 20, 0.8F), PartPose.ZERO);
        port.addOrReplaceChild("frame", cube(IRON).addBox(-12, -12, 0, 24, 2, 5).addBox(-12, 10, 0, 24, 2, 5)
                .addBox(-12, -10, 0, 2, 20, 5).addBox(10, -10, 0, 2, 20, 5), PartPose.ZERO);
        port.addOrReplaceChild("rivets", cube(BRASS).addBox(-11.5F, -11.5F, -0.5F, 1, 1, 1).addBox(10.5F, -11.5F, -0.5F, 1, 1, 1)
                .addBox(-11.5F, 10.5F, -0.5F, 1, 1, 1).addBox(10.5F, 10.5F, -0.5F, 1, 1, 1), PartPose.ZERO);
        for (int side = -1; side <= 1; side += 2)
        {
            var leaf = port.addOrReplaceChild(side < 0 ? "left_leaf" : "right_leaf", cube(PEWTER).addBox(side < 0 ? 0 : -9.9F, -9.9F, 0, 9.9F, 19.8F, 1),
                    PartPose.offset(side * 9.95F, 0, 0.25F));
            leaf.addOrReplaceChild("band", cube(BRASS).addBox(side < 0 ? 1 : -9, -1, -0.5F, 8, 2, 0.5F), PartPose.ZERO);
        }

        // Its middle is what the gun turns about
        var slide = root.addOrReplaceChild("slide", cube(IRON).addBox(-4, 6.5F, -3, 8, 2, 22), PartPose.ZERO);
        slide.addOrReplaceChild("rack", cube(BRASS).addBox(-1, 8.5F, -2, 2, 1, 20), PartPose.ZERO);
        slide.addOrReplaceChild("fork", cube(IRON).addBox(-7.5F, -2, -2, 2, 11, 4).addBox(5.5F, -2, -2, 2, 11, 4).addBox(-5.5F, 8.5F, -2.5F, 4, 1.5F, 5)
                .addBox(1.5F, 8.5F, -2.5F, 4, 1.5F, 5), PartPose.ZERO);
        slide.addOrReplaceChild("pins", cube(BRASS).addBox(-8, -1, -1, 0.5F, 2, 2).addBox(7.5F, -1, -1, 0.5F, 2, 2), PartPose.ZERO);

        var gun = slide.addOrReplaceChild("gun", cube(PEWTER).addBox(-5, -5, -6, 10, 10, 13), PartPose.ZERO);
        gun.addOrReplaceChild("collar", cube(BRASS).addBox(-5.5F, -5.5F, -8, 11, 11, 2), PartPose.ZERO);
        gun.addOrReplaceChild("canister", cube(VERDIGRIS).addBox(-3, -9, -3.5F, 6, 4, 9), PartPose.ZERO);
        gun.addOrReplaceChild("straps", cube(BRASS).addBox(-3.5F, -9.5F, -2, 7, 4.5F, 1).addBox(-3.5F, -9.5F, 3, 7, 4.5F, 1), PartPose.ZERO);
        gun.addOrReplaceChild("hose", cube(CABLE).addBox(-1, -8, 5.5F, 2, 2, 3).addBox(-1, -6, 7, 2, 5, 1.5F), PartPose.ZERO);
        var barrels = gun.addOrReplaceChild("barrels", cube(VOID).addBox(-1.25F, -1.25F, -22, 2.5F, 2.5F, 14), PartPose.ZERO);
        for (int barrel = 0; barrel < BARRELS; barrel++)
        {
            float angle = Mth.TWO_PI * barrel / BARRELS;
            barrels.addOrReplaceChild("barrel_" + barrel, cube(STEEL).addBox(-1, -1, -24, 2, 2, 16),
                    PartPose.offsetAndRotation(Mth.cos(angle) * BARREL_RING, Mth.sin(angle) * BARREL_RING, 0, 0, 0, angle));
        }
        barrels.addOrReplaceChild("plate", cube(BRASS).addBox(-3.9F, -3.9F, -19, 7.8F, 7.8F, 1.5F), PartPose.ZERO);
        return LayerDefinition.create(mesh, 256, 256);
    }

    @Override
    public void setupAnim(AtelierGunRender.State state)
    {
        super.setupAnim(state);
        port.z = Mth.lerp(eased(state.out / PORT_BY), 1, -PORT_PROUD);
        float open = LEAF_OPEN * eased((state.out - LEAVES_FROM) / (LEAVES_BY - LEAVES_FROM));
        leftLeaf.yRot = open;
        rightLeaf.yRot = -open;
        slide.z = (float) (Mth.lerp(eased((state.out - SLIDE_FROM) / (1 - SLIDE_FROM)), AtelierGun.BARREL + 0.2, -AtelierGun.PIVOT) * 16 / AtelierGun.SCALE);
        gun.yRot = state.yaw;
        gun.xRot = state.pitch;
        // The kick of its rounds
        gun.z = state.kick;
        barrels.zRot = state.spin;
    }

    private static float eased(float f)
    {
        f = Mth.clamp(f, 0, 1);
        return f * f * (3 - 2 * f);
    }
}
