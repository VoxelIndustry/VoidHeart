package net.voxelindustry.voidheart.client.model.mob;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.client.render.palatine.StoneHandsRender;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Two of a Handmaiden's hands, cut from her sheet, side by side out of a wall. The model lies on the wall's face, which its front, -z, looks out of; its
 * forearms run back into the stone, and each hand's palm faces the other, its fingers closing round the front of what stands between them.
 */
public class StoneHandsModel extends EntityModel<StoneHandsRender.State>
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "stone_hands"), "main");

    private static final int   FINGERS = 4;
    private static final float KNUCKLE = 11, FOREARM = 40;
    /** How far back the palms lie unseen, fingers and all, and how far apart the hands gape before they close, in pixels. */
    private static final float HIDDEN = 32, GAPE = 5;
    private static final float PALM = 2.8F;
    private static final float OPEN = -0.15F, CLOSED = 0.85F, TIP_CLOSED = 1.05F;

    private final ModelPart[]   arms = new ModelPart[2];
    private final ModelPart[][] fingers = new ModelPart[2][FINGERS + 1], tips = new ModelPart[2][FINGERS + 1];

    public StoneHandsModel(ModelPart root)
    {
        super(root);
        for (int side = 0; side < 2; side++)
        {
            arms[side] = root.getChild("arm" + side);
            var hand = arms[side].getChild("hand");
            for (int n = 0; n <= FINGERS; n++)
            {
                fingers[side][n] = hand.getChild("finger" + n);
                tips[side][n] = fingers[side][n].getChild("tip");
            }
        }
    }

    public static LayerDefinition createBodyLayer()
    {
        var mesh = new MeshDefinition();
        for (int side = 0; side < 2; side++)
        {
            int way = side == 0 ? -1 : 1;
            var arm = mesh.getRoot().addOrReplaceChild("arm" + side, CubeListBuilder.create(), PartPose.offsetAndRotation(way * 10, 0, 0, -Mth.HALF_PI, 0, 0));
            // Turned about its own length, so its palm faces the other
            var hand = arm.addOrReplaceChild("hand", CubeListBuilder.create()
                    .texOffs(24, 50).addBox(-2.5F, -7 - FOREARM, -2.3F, 5, FOREARM + 0.5F, 5)
                    .texOffs(80, 28).addBox(-6, -7, -2.5F, 12, 13, 5), PartPose.rotation(0, way * Mth.HALF_PI, 0));
            for (int n = 0; n < FINGERS; n++)
                finger(hand, n, PartPose.offsetAndRotation(-4.4F + n * 2.95F, 5, 0, 0, 0, (1.5F - n) * 0.1F));
            finger(hand, FINGERS, PartPose.offsetAndRotation(way * 5, -3, -0.6F, 0, 0, -way * 0.9F));
        }
        return LayerDefinition.create(mesh, 256, 128);
    }

    private static void finger(net.minecraft.client.model.geom.builders.PartDefinition hand, int n, PartPose pose)
    {
        hand.addOrReplaceChild("finger" + n, CubeListBuilder.create()
                .texOffs(114, 28).addBox(-1.5F, 0, -1.5F, 3, 11, 3, new CubeDeformation(-n * 0.03F)), pose)
                .addOrReplaceChild("tip", CubeListBuilder.create()
                        .texOffs(126, 28).addBox(-1, -0.5F, -1, 2, 12, 2, new CubeDeformation(-n * 0.03F)), PartPose.offset(0, KNUCKLE, 0));
    }

    @Override
    public void setupAnim(StoneHandsRender.State state)
    {
        super.setupAnim(state);
        for (int side = 0; side < 2; side++)
        {
            int way = side == 0 ? -1 : 1;
            arms[side].x = way * (state.half + PALM + (1 - state.grip) * GAPE);
            arms[side].z = Mth.lerp(state.out, HIDDEN, -state.reach);
            for (int n = 0; n <= FINGERS; n++)
            {
                // No two close quite together
                float grip = Mth.clamp(state.grip * 1.15F - (n * 7 + side * 3) % 5 * 0.03F, 0, 1);
                fingers[side][n].xRot = -Mth.lerp(grip, OPEN, n == FINGERS ? CLOSED * 0.5F : CLOSED);
                tips[side][n].xRot = -Mth.lerp(grip, OPEN, n == FINGERS ? TIP_CLOSED * 0.5F : TIP_CLOSED);
            }
        }
    }
}
