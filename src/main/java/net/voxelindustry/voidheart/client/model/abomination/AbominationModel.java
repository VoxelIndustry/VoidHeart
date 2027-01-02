package net.voxelindustry.voidheart.client.model.abomination;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.ArmedModel;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.voxelindustry.voidheart.client.render.state.AbominationRenderState;
import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

/**
 * A creature's body, built from the plan its design and seed lay out rather than from a fixed layer, so every making stands differently. Legs swing in
 * the stride their phase gives them, the head follows the gaze, the jaw opens on a bite and the tail sways link after link. Arms reach out on a swing, as
 * a labourer works, and sway a little at rest. Wings fold along the flanks at rest and swing out and beat once it leaves the ground; fins ripple. An
 * upright body strides on jointed legs, swinging its arms against them, strikes and shoots with the arm its weapon is in and raises its shield with the other.
 */
public class AbominationModel extends EntityModel<AbominationRenderState> implements ArmedModel<AbominationRenderState>
{
    private static final float STRIDE     = 0.6662F;
    private static final float LEG_SWING  = 1.3F;
    private static final float JAW_OPEN   = 0.9F;
    private static final float TAIL_SWAY  = 0.18F;
    private static final float ARM_REACH  = 0.9F;
    private static final float ARM_OPEN   = 0.8F;
    private static final float ARM_SWAY   = 0.06F;
    /** How far a spread wing swings out from its flank, how far it beats and how fast. */
    private static final float WING_OPEN  = 1.35F;
    private static final float WING_BEAT  = 0.4F;
    private static final float WING_RATE  = 0.45F;
    private static final float TIP_BEAT   = 0.6F;
    private static final float FIN_RIPPLE = 0.08F;
    /** How far the head drops for a ram, how far struck quills stand up from their lean, how much the gland swells and how far ears flick. */
    private static final float RAM_LOWER    = 0.6F;
    private static final float BRISTLE      = 0.8F;
    private static final float GLAND_SWELL  = 0.08F;
    private static final float EAR_FLICK    = 0.35F;
    /** How far the bellows' sacs breathe at rest, and how far past their size they balloon at the height of a call. */
    private static final float SAC_BREATH   = 0.04F;
    private static final float SAC_SWELL    = 0.9F;

    /** An upright body's stride, knees and arms' swing, how far it lifts a weapon ready, strikes with it and holds a shield before it. */
    private static final float UPRIGHT_SWING = 0.8F;
    private static final float KNEE_BEND     = 0.9F;
    private static final float HAND_SWING    = 0.55F;
    private static final float READY_RAISE   = 0.5F;
    private static final float STRIKE_RAISE  = 1.7F;
    private static final float GUARD_RAISE   = 0.95F;
    private static final float GUARD_TURN    = 0.52F;
    private static final float GUARD_FOLD    = 0.55F;
    private static final float DRAW_TURN     = 0.5F;
    /** Presenting arms: the weapon's arm and forearm, the other's, how far both turn in, how far a beast's head goes up, and how high a stamp's knee. */
    private static final float PRESENT_ARM = -0.75F, PRESENT_FOREARM = -0.75F, PRESENT_ACROSS = -0.6F, PRESENT_FOLD = -1.2F, PRESENT_IN = -0.35F, PRESENT_HEAD = 0.55F, STAMP_LEG = 0.8F;
    /** How far a hung body's legs part, its knees give, its head and jaw drop and each link of its tail falls. */
    private static final float LIMP_SPREAD   = 0.13F;
    private static final float LIMP_KNEE     = 0.2F;
    private static final float LIMP_HEAD     = 0.55F;
    private static final float LIMP_JAW      = 0.35F;
    private static final float LIMP_TAIL     = 0.55F;
    /** How far a face sunk in a chest turns, of what a head on a neck would. */
    private static final float SUNK_TURN     = 0.4F;
    /** How far down an arm vanilla's held items lie, in pixels, which the hand's own place replaces. */
    private static final float VANILLA_HAND  = 10;

    private record Posed(ModelPart part, AbominationBodyPlan.Bone bone)
    {
    }

    private final List<Posed> legs  = new ArrayList<>();
    private final List<Posed> tails = new ArrayList<>();
    private final List<Posed> heads = new ArrayList<>();
    private final List<Posed> jaws  = new ArrayList<>();
    private final List<Posed> arms  = new ArrayList<>();
    private final List<Posed> forearms = new ArrayList<>();
    private final List<Posed> wings = new ArrayList<>();
    private final List<Posed> wingTips = new ArrayList<>();
    private final List<Posed> fins  = new ArrayList<>();
    private final List<Posed> spines = new ArrayList<>();
    private final List<Posed> glands = new ArrayList<>();
    private final List<Posed> ears   = new ArrayList<>();
    private final List<Posed> throatSacs = new ArrayList<>();
    private final List<Posed> shins        = new ArrayList<>();
    private final List<Posed> heldArms     = new ArrayList<>();
    private final List<Posed> heldForearms = new ArrayList<>();
    private final ModelPart   root;
    /** The bones a held item hangs from, from the torso down to the shoulders, empty for a beast. */
    private final List<ModelPart> toShoulders;

    private AbominationModel(ModelPart root, AbominationBodyPlan.Plan plan)
    {
        super(root);
        this.root = root;
        var parts = new HashMap<String, ModelPart>();
        for (var bone : plan.bones())
        {
            var parent = bone.parent() == null ? root : parts.get(bone.parent());
            var part = parent.getChild(bone.name());
            parts.put(bone.name(), part);
            var posed = new Posed(part, bone);
            switch (bone.role())
            {
                case LEG -> legs.add(posed);
                case TAIL -> tails.add(posed);
                case HEAD -> heads.add(posed);
                case JAW -> jaws.add(posed);
                case ARM -> arms.add(posed);
                case FOREARM -> forearms.add(posed);
                case WING -> wings.add(posed);
                case WING_TIP -> wingTips.add(posed);
                case FIN -> fins.add(posed);
                case SPINE -> spines.add(posed);
                case GLAND -> glands.add(posed);
                case EAR -> ears.add(posed);
                case THROAT_SAC -> throatSacs.add(posed);
                case SHIN -> shins.add(posed);
                case HELD_ARM -> heldArms.add(posed);
                case HELD_FOREARM -> heldForearms.add(posed);
                default ->
                {
                }
            }
        }
        toShoulders = parts.containsKey("shoulders") ? List.of(parts.get("torso"), parts.get("shoulders")) : List.of();
    }

    /** Bakes the body a design lays out, in its skin. */
    public static AbominationModel of(AbominationDesign design)
    {
        return of(AbominationBodyPlan.of(design));
    }

    public static AbominationModel of(AbominationBodyPlan.Plan plan)
    {
        return new AbominationModel(layer(plan).bakeRoot(), plan);
    }

    /** Bakes the growth of a design's graft alone, on the same bones so it moves with the body, or null for a body growing none. */
    public static @org.jspecify.annotations.Nullable AbominationModel growthOf(AbominationDesign design)
    {
        var plan = AbominationBodyPlan.of(design);
        if (plan.bones().stream().flatMap(bone -> bone.cubes().stream()).noneMatch(cube -> cube.region() == AbominationBodyPlan.Region.GROWTH))
            return null;
        return new AbominationModel(layer(plan, Which.GROWTH).bakeRoot(), plan);
    }

    /** Which of a plan's boxes a layer holds. */
    public enum Which
    {
        SKIN,
        GROWTH,
        ALL
    }

    /** The body's boxes in its skin, a graft's growth left to its own model. */
    public static LayerDefinition layer(AbominationBodyPlan.Plan plan)
    {
        return layer(plan, Which.SKIN);
    }

    public static LayerDefinition layer(AbominationBodyPlan.Plan plan, Which which)
    {
        var mesh = new MeshDefinition();
        var parts = new HashMap<String, PartDefinition>();
        for (var bone : plan.bones())
        {
            var parent = bone.parent() == null ? mesh.getRoot() : parts.get(bone.parent());
            var cubes = CubeListBuilder.create();
            for (var cube : bone.cubes())
                if (which == Which.ALL || (cube.region() == AbominationBodyPlan.Region.GROWTH) == (which == Which.GROWTH))
                    cubes.texOffs(cube.region().u, cube.region().v).addBox(cube.x(), cube.y(), cube.z(), cube.width(), cube.height(), cube.depth());
            parts.put(bone.name(), parent.addOrReplaceChild(bone.name(), cubes,
                    PartPose.offsetAndRotation(bone.pivotX(), bone.pivotY(), bone.pivotZ(), bone.pitch(), 0, bone.roll())));
        }
        return LayerDefinition.create(mesh, AbominationBodyPlan.SHEET_WIDTH, AbominationBodyPlan.SHEET_HEIGHT);
    }

    @Override
    public void setupAnim(AbominationRenderState state)
    {
        super.setupAnim(state);
        float walk = state.walkAnimationPos;
        float speed = Math.min(1, state.walkAnimationSpeed);

        for (var leg : legs)
            leg.part().xRot = leg.bone().pitch() + Mth.cos(walk * STRIDE + leg.bone().phase()) * (toShoulders.isEmpty() ? LEG_SWING : UPRIGHT_SWING) * speed;
        // A knee bends while its leg comes forward
        for (var shin : shins)
            shin.part().xRot = shin.bone().pitch() + Math.max(0, Mth.sin(walk * STRIDE + shin.bone().phase())) * KNEE_BEND * speed;

        for (var head : heads)
        {
            head.part().yRot = Mth.clamp(state.yRot, -50, 50) * Mth.DEG_TO_RAD * (head.bone().phase() > 0 ? SUNK_TURN : 1);
            head.part().xRot = head.bone().pitch() + Mth.clamp(state.xRot, -30, 30) * Mth.DEG_TO_RAD + (state.ramming ? RAM_LOWER : 0);
        }
        for (var spine : spines)
            spine.part().xRot = spine.bone().pitch() * (1 - state.bristle * BRISTLE);
        float swell = 1 + GLAND_SWELL * (0.5F + 0.5F * Mth.sin(state.ageInTicks * 0.12F));
        for (var gland : glands)
        {
            gland.part().xScale = swell;
            gland.part().yScale = swell;
            gland.part().zScale = swell;
        }
        // The bellows' sacs breathe a little, and balloon out as it calls
        float breathe = SAC_BREATH * Mth.sin(state.ageInTicks * 0.09F);
        for (var sac : throatSacs)
        {
            sac.part().xScale = 1 + breathe + SAC_SWELL * state.bellow;
            sac.part().zScale = 1 + breathe + SAC_SWELL * state.bellow;
            sac.part().yScale = 1 + breathe + SAC_SWELL * 0.5F * state.bellow;
        }
        // Now and then an ear flicks, each on its own beat
        for (var ear : ears)
        {
            float flick = Math.max(0, Mth.sin(state.ageInTicks * 0.05F + ear.bone().side() * 1.7F) - 0.92F) / 0.08F;
            ear.part().zRot = ear.bone().roll() + ear.bone().side() * flick * Mth.sin(state.ageInTicks * 1.3F) * EAR_FLICK;
        }

        float bite = Mth.sin(Mth.sqrt(state.attackTime) * Mth.PI);
        float chew = 0.04F + 0.04F * Mth.sin(state.ageInTicks * 0.15F);
        for (var jaw : jaws)
            jaw.part().xRot = jaw.bone().pitch() + chew + bite * JAW_OPEN;

        holdArms(state, walk, speed, bite);

        // Both arms reach forward together on a swing, the forearms opening out of their fold
        for (var arm : arms)
            arm.part().xRot = arm.bone().pitch() - bite * ARM_REACH + Mth.sin(state.ageInTicks * 0.1F + arm.bone().side()) * ARM_SWAY;
        for (var forearm : forearms)
            forearm.part().xRot = forearm.bone().pitch() + bite * ARM_OPEN;

        // A spread wing swings out about the strut, its membrane reaching sideways, and beats
        float beat = Mth.sin(state.ageInTicks * WING_RATE) * WING_BEAT * state.wingSpread;
        for (var wing : wings)
            wing.part().zRot = wing.bone().roll() - wing.bone().side() * (state.wingSpread * WING_OPEN + beat);
        // A tip unfolds out of its fold until it lies level with the membrane, and lags the beat a little
        for (var tip : wingTips)
            tip.part().zRot = tip.bone().roll() * (1 - state.wingSpread) - tip.bone().side() * beat * TIP_BEAT;
        for (var fin : fins)
            fin.part().zRot = fin.bone().roll() + Mth.sin(state.ageInTicks * 0.2F + fin.bone().side()) * FIN_RIPPLE;

        for (var tail : tails)
            tail.part().yRot = Mth.sin(state.ageInTicks * 0.12F - tail.bone().phase() * 0.9F) * TAIL_SWAY * (1 + tail.bone().phase() * 0.3F)
                    + Mth.sin(walk * STRIDE) * speed * 0.2F;
        if (state.presents > 0 || state.stamps > 0)
            drill(state);
        if (state.hang > 0)
            hang(state);
    }

    /** An upright body presents its weapon before its face, its other arm laid over to it, and a beast throws up its head; either lifts a foot to stamp. */
    private void drill(AbominationRenderState state)
    {
        for (int i = 0; i < heldArms.size(); i++)
        {
            int side = heldArms.get(i).bone().side();
            boolean main = armOf(side) == state.mainArm;
            var arm = heldArms.get(i).part();
            var forearm = heldForearms.get(i).part();
            arm.xRot = Mth.lerp(state.presents, arm.xRot, main ? PRESENT_ARM : PRESENT_ACROSS);
            arm.yRot = Mth.lerp(state.presents, arm.yRot, side * PRESENT_IN);
            forearm.xRot = Mth.lerp(state.presents, forearm.xRot, main ? PRESENT_FOREARM : PRESENT_FOLD);
        }
        if (heldArms.isEmpty())
            for (var head : heads)
                head.part().xRot -= PRESENT_HEAD * state.presents * (head.bone().phase() > 0 ? SUNK_TURN : 1);
        if (!legs.isEmpty())
            legs.getFirst().part().xRot -= STAMP_LEG * state.stamps;
        if (!shins.isEmpty())
            shins.getFirst().part().xRot += STAMP_LEG * state.stamps;
    }

    /** Lets everything that has a joint hang from it, no two legs alike. */
    private void hang(AbominationRenderState state)
    {
        for (int i = 0; i < legs.size(); i++)
            legs.get(i).part().xRot = legs.get(i).bone().pitch() * (1 - state.hang) + Mth.sin(i * 2.3F + 0.6F) * LIMP_SPREAD * state.hang + state.dangle;
        for (var shin : shins)
            shin.part().xRot = shin.bone().pitch() * (1 - state.hang) + LIMP_KNEE * state.hang + state.dangle * 0.5F;
        for (var head : heads)
            head.part().xRot += LIMP_HEAD * state.hang * (head.bone().phase() > 0 ? SUNK_TURN : 1) + state.dangle * 0.4F;
        for (var jaw : jaws)
            jaw.part().xRot += LIMP_JAW * state.hang;
        for (var tail : tails)
            tail.part().xRot = tail.bone().pitch() - LIMP_TAIL * state.hang + state.dangle * 0.5F;
        for (var arm : arms)
            arm.part().xRot += state.dangle;
        for (var arm : heldArms)
            arm.part().xRot += state.dangle * 1.3F;
    }

    /** Poses an upright body's arms by what they hold and what it does with it. */
    private void holdArms(AbominationRenderState state, float walk, float speed, float strike)
    {
        float lookX = Mth.clamp(state.xRot, -60, 60) * Mth.DEG_TO_RAD;
        float lookY = Mth.clamp(state.yRot, -50, 50) * Mth.DEG_TO_RAD;
        for (int i = 0; i < heldArms.size(); i++)
        {
            var arm = heldArms.get(i);
            var forearm = heldForearms.get(i);
            int side = arm.bone().side();
            boolean main = armOf(side) == state.mainArm;
            float hang = arm.bone().pitch() + Mth.cos(walk * STRIDE + (side < 0 ? Mth.PI : 0)) * HAND_SWING * speed;
            float sway = Mth.sin(state.ageInTicks * 0.07F + side) * ARM_SWAY * 0.7F;
            arm.part().xRot = hang + sway;
            arm.part().yRot = 0;
            arm.part().zRot = arm.bone().roll() - side * Math.abs(sway) * 0.5F;
            forearm.part().xRot = forearm.bone().pitch() - speed * 0.2F;
            if (state.aiming)
            {
                // Both arms level along its gaze, the free hand across to the string
                arm.part().xRot = -Mth.HALF_PI + lookX;
                arm.part().yRot = lookY + side * (main ? 0.1F : DRAW_TURN);
                arm.part().zRot = 0;
                forearm.part().xRot = main ? 0 : -0.25F;
            }
            else if (main)
            {
                float ready = state.ready ? READY_RAISE : 0;
                arm.part().xRot -= ready + strike * STRIKE_RAISE;
                arm.part().yRot = -side * strike * 0.3F;
                forearm.part().xRot -= ready * 0.8F - strike * 0.3F;
            }
            else if (state.guarding)
            {
                arm.part().xRot = -GUARD_RAISE;
                arm.part().yRot = side * -GUARD_TURN * 0.4F;
                forearm.part().xRot = -GUARD_FOLD;
            }
        }
    }

    /** The model faces -z, so its right hand lies at -x. */
    private static HumanoidArm armOf(int side)
    {
        return side < 0 ? HumanoidArm.RIGHT : HumanoidArm.LEFT;
    }

    @Override
    public void translateToHand(AbominationRenderState state, HumanoidArm arm, PoseStack poseStack)
    {
        root.translateAndRotate(poseStack);
        for (var part : toShoulders)
            part.translateAndRotate(poseStack);
        for (int i = 0; i < heldArms.size(); i++)
        {
            if (armOf(heldArms.get(i).bone().side()) != arm)
                continue;
            var forearm = heldForearms.get(i);
            heldArms.get(i).part().translateAndRotate(poseStack);
            forearm.part().translateAndRotate(poseStack);
            float size = state.design == null ? 1 : switch (state.design.size())
            {
                case SMALL -> 0.75F;
                case MEDIUM -> 1;
                case LARGE -> 1.35F;
            };
            poseStack.translate(0, (forearm.bone().phase() - VANILLA_HAND * size) / 16, 0);
            poseStack.scale(size, size, size);
        }
    }
}
