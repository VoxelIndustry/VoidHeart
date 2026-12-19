package net.voxelindustry.voidheart.client.model.abomination;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.client.render.state.AbominationRenderState;
import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

/**
 * A creature's body, built from the plan its design and seed lay out rather than from a fixed layer, so every making stands differently. Legs swing in
 * the stride their phase gives them, the head follows the gaze, the jaw opens on a bite and the tail sways link after link. Arms reach out on a swing, as
 * a labourer works, and sway a little at rest. Wings fold along the flanks at rest and swing out and beat once it leaves the ground; fins ripple.
 */
public class AbominationModel extends EntityModel<AbominationRenderState>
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

    private AbominationModel(ModelPart root, AbominationBodyPlan.Plan plan)
    {
        super(root);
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
                default ->
                {
                }
            }
        }
    }

    /** Bakes the body a design lays out, in its skin. */
    public static AbominationModel of(AbominationDesign design)
    {
        var plan = AbominationBodyPlan.of(design);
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
            leg.part().xRot = leg.bone().pitch() + Mth.cos(walk * STRIDE + leg.bone().phase()) * LEG_SWING * speed;

        for (var head : heads)
        {
            head.part().yRot = Mth.clamp(state.yRot, -50, 50) * Mth.DEG_TO_RAD;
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
    }
}
