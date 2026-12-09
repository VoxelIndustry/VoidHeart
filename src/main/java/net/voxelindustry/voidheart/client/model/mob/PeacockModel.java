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
import net.voxelindustry.voidheart.client.render.mob.PeacockRenderState;
import net.voxelindustry.voidheart.common.content.geode.GeodeCrystal;
import net.voxelindustry.voidheart.common.content.geode.PeacockTrain;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The Peacock: an enamel bird the size of a horse on long bronze legs, a slender neck and a crested head, its wings folded at its sides, and a train
 * of six long feathers, each ending in a socket that holds a gem eye of azurium or rubrum once it has grazed one. At rest the train trails to the
 * floor behind it; fanned, it rises and spreads into a half wheel behind its back. It stoops its neck to graze and jabs it to peck.
 */
public class PeacockModel extends EntityModel<PeacockRenderState>
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "peacock"), "main");

    private static final float WALK_RATE = 0.7F;
    private static final float WALK_REACH = 0.7F;
    private static final float RUN_LEAN = 0.35F;
    private static final float BOB = 0.6F;

    /** The train folded: drooping to the floor, its feathers a little apart. */
    private static final float FOLDED_DROOP = -0.62F;
    private static final float FOLDED_SPREAD = 0.07F;
    /** The train fanned: raised near upright, spread across this half angle. */
    private static final float FANNED_RAISE = 1.32F;
    private static final float FANNED_SPREAD = 1.25F;
    private static final float FAN_OPEN_TICKS = 8;
    private static final float FAN_CLOSE_TICKS = 10;
    private static final float FAN_LEAN = 0.12F;
    private static final float FAN_SHIVER = 0.04F;

    private static final float GRAZE_STOOP = 1.25F;
    private static final float GRAZE_HEAD = -0.6F;
    private static final float GRAZE_BOB = 0.15F;
    private static final float PECK_JAB = 0.9F;

    private static final int FEATHERS = PeacockTrain.CAPACITY;
    /** How much higher each feather sits on the one before at its root, so no two lie in one plane. */
    private static final float FEATHER_STACK = 0.3F;

    private final ModelPart body;
    private final ModelPart neck;
    private final ModelPart head;
    private final ModelPart rightWing;
    private final ModelPart leftWing;
    private final ModelPart rightLeg;
    private final ModelPart leftLeg;
    private final ModelPart[] feathers = new ModelPart[FEATHERS];
    private final ModelPart[] azurium = new ModelPart[FEATHERS];
    private final ModelPart[] rubrum = new ModelPart[FEATHERS];

    public PeacockModel(ModelPart root)
    {
        super(root);
        body = root.getChild("body");
        neck = body.getChild("neck");
        head = neck.getChild("head");
        rightWing = body.getChild("right_wing");
        leftWing = body.getChild("left_wing");
        rightLeg = root.getChild("right_leg");
        leftLeg = root.getChild("left_leg");
        var train = body.getChild("train");
        for (int i = 0; i < FEATHERS; i++)
        {
            feathers[i] = train.getChild("feather_" + i);
            azurium[i] = feathers[i].getChild("gem_azurium");
            rubrum[i] = feathers[i].getChild("gem_rubrum");
        }
    }

    public static LayerDefinition createBodyLayer()
    {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();

        // An egg of a body with a breast swelling before it and the rump the train grows from behind
        var body = root.addOrReplaceChild("body", CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-4.5F, -9, -6, 9, 9, 13)
                        .texOffs(44, 0).addBox(-3.5F, -7.5F, -8, 7, 7, 3)
                        .texOffs(44, 10).addBox(-3, -8, 6, 6, 6, 4),
                PartPose.offset(0, 13, 0));

        // A slender neck from the top of the breast, the crested head on it
        var neck = body.addOrReplaceChild("neck", CubeListBuilder.create().texOffs(64, 0).addBox(-1.5F, -10, -1.5F, 3, 11, 3),
                PartPose.offset(0, -7, -5));
        var head = neck.addOrReplaceChild("head", CubeListBuilder.create()
                        .texOffs(76, 0).addBox(-2, -4, -4, 4, 4, 6)
                        .texOffs(96, 0).addBox(-1, -2, -7, 2, 1, 3),
                PartPose.offset(0, -10, 0));
        head.addOrReplaceChild("crest", CubeListBuilder.create()
                        .texOffs(106, 0).addBox(-2, -8, -1, 1, 4, 1)
                        .texOffs(106, 0).addBox(-0.5F, -8.5F, 0, 1, 4, 1)
                        .texOffs(106, 0).addBox(1, -8, -1, 1, 4, 1),
                PartPose.ZERO);

        // Wings folded flat along its sides, sunk a little into the body
        body.addOrReplaceChild("right_wing", CubeListBuilder.create().texOffs(0, 22).addBox(-0.8F, 0, -4, 1, 6, 10), PartPose.offset(-4.5F, -8.5F, 0));
        body.addOrReplaceChild("left_wing", CubeListBuilder.create().texOffs(0, 22).mirror().addBox(-0.2F, 0, -4, 1, 6, 10), PartPose.offset(4.5F, -8.5F, 0));

        // The train: six long feathers from the rump, each with a socket at its tip for a gem eye of either crystal
        var train = body.addOrReplaceChild("train", CubeListBuilder.create(), PartPose.offset(0, -6, 8));
        for (int i = 0; i < FEATHERS; i++)
        {
            float spread = (i - (FEATHERS - 1) / 2F) * FOLDED_SPREAD;
            var feather = train.addOrReplaceChild("feather_" + i, CubeListBuilder.create().texOffs(22, 22).addBox(-1.5F, 0, 0, 3, 1, 18),
                    PartPose.offsetAndRotation(0, -i * FEATHER_STACK, 0, FOLDED_DROOP, spread, 0));
            feather.addOrReplaceChild("gem_azurium", CubeListBuilder.create().texOffs(64, 22).addBox(-1, -0.5F, 14.5F, 2, 2, 2, ModelBoxes.PROUD), PartPose.ZERO);
            feather.addOrReplaceChild("gem_rubrum", CubeListBuilder.create().texOffs(64, 26).addBox(-1, -0.5F, 14.5F, 2, 2, 2, ModelBoxes.SUNK), PartPose.ZERO);
        }

        leg(root, "right_leg", -2.5F);
        leg(root, "left_leg", 2.5F);

        return LayerDefinition.create(mesh, 128, 64);
    }

    // Long bronze legs from under the body, a splayed foot on each
    private static void leg(PartDefinition root, String name, float x)
    {
        root.addOrReplaceChild(name, CubeListBuilder.create()
                        .texOffs(118, 0).addBox(-1, 0, -1, 2, 11, 2)
                        .texOffs(96, 6).addBox(-1.5F, 10.5F, -3.5F, 3, 1, 5),
                PartPose.offset(x, 12.5F, 1));
    }

    @Override
    public void setupAnim(PeacockRenderState state)
    {
        super.setupAnim(state);
        for (int i = 0; i < FEATHERS; i++)
        {
            var gem = i < state.gems.size() ? state.gems.get(i) : null;
            azurium[i].visible = gem == GeodeCrystal.AZURIUM;
            rubrum[i].visible = gem == GeodeCrystal.RUBRUM;
        }

        float walk = state.walkAnimationPos * WALK_RATE;
        float speed = Math.min(1, state.walkAnimationSpeed);
        rightLeg.xRot = Mth.cos(walk) * WALK_REACH * speed;
        leftLeg.xRot = -Mth.cos(walk) * WALK_REACH * speed;
        body.y += Math.abs(Mth.sin(walk)) * BOB * speed;

        head.yRot = state.yRot * Mth.DEG_TO_RAD * 0.5F;
        neck.yRot = state.yRot * Mth.DEG_TO_RAD * 0.5F;
        head.xRot = state.xRot * Mth.DEG_TO_RAD;
        // It runs with its neck stretched forward
        neck.xRot = RUN_LEAN * speed;

        if (state.graze > 0)
        {
            float stoop = Math.min(1, state.graze / 4F);
            neck.xRot = GRAZE_STOOP * stoop + Mth.sin(state.graze * 1.2F) * GRAZE_BOB * stoop;
            head.xRot = GRAZE_HEAD * stoop;
        }
        if (state.peck > 0)
        {
            float jab = Mth.sin(Mth.clamp(state.peck / PeacockTrain.PECK_TICKS, 0, 1) * Mth.PI);
            neck.xRot += PECK_JAB * jab;
        }

        float open = fanOpen(state.fan);
        body.xRot = FAN_LEAN * open;
        neck.xRot -= FAN_LEAN * open * 2;
        rightWing.zRot = 0.25F * open;
        leftWing.zRot = -0.25F * open;
        for (int i = 0; i < FEATHERS; i++)
        {
            float place = (i - (FEATHERS - 1) / 2F) / ((FEATHERS - 1) / 2F);
            var feather = feathers[i];
            feather.xRot = Mth.lerp(open, FOLDED_DROOP, FANNED_RAISE);
            feather.yRot = Mth.lerp(open, place * FOLDED_SPREAD * (FEATHERS - 1) / 2F, 0);
            float shiver = open > 0.99F && state.fan < PeacockTrain.FAN_WINDUP ? Mth.sin(state.ageInTicks * 2.5F + i) * FAN_SHIVER : 0;
            feather.zRot = place * FANNED_SPREAD * open + shiver;
        }
    }

    /** How far its train is raised and spread, from 0 folded to 1 fanned: it opens over the windup and folds once the volley has flown. */
    private static float fanOpen(float fan)
    {
        if (fan <= 0)
            return 0;
        if (fan < FAN_OPEN_TICKS)
            return smooth(fan / FAN_OPEN_TICKS);
        float closing = PeacockTrain.FAN_TICKS - FAN_CLOSE_TICKS;
        if (fan > closing)
            return 1 - smooth(Math.min(1, (fan - closing) / FAN_CLOSE_TICKS));
        return 1;
    }

    private static float smooth(float t)
    {
        return t * t * (3 - 2 * t);
    }
}
