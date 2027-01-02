package net.voxelindustry.voidheart.client.body.bearing;

import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.voxelindustry.voidheart.common.content.body.bearing.Bearing;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Brings any creature to its knees over whatever its own model had it do, by what its parts are called, so that the same rule serves its armour, its clothes and
 * other mods' monsters. Lengths are in pixels down from the model's origin, its ground at {@link #GROUND}, and it faces toward less z.
 */
public final class KneelPose
{
    public static final RenderStateDataKey<Look> KEY = RenderStateDataKey.create(() -> MODID + ":kneel");

    public static final float GROUND = 24;

    private static final float LEANS = 0.21F, BOWS = 0.5F, CLEAR = 0.1F;
    private static final float ARMS_ASIDE = 0.06F;
    /** What hangs further than this past the hips is a robe. */
    private static final float ROBE = 4;

    private static final float SPIDER_SINKS = 1.5F, SPIDER_LEANS = 0.25F, SPIDER_BOWS = 0.05F, SPIDER_LEG = 15, SPIDER_BODY = 15;
    private static final float SHORT_LEG = 8, SHORT_SINKS = 3;
    /** A tall beast's chin is all but on the ground by then, so its head keeps its own slant. */
    private static final float TALL_LEANS = 0.2F;
    private static final float SQUASHED = 0.3F, SPREAD = 0.12F, NOSE_DOWN = 0.3F;
    private static final float HANGS = 0.44F, HANGS_ABOUT = 12, HANGS_BOWS = 0.2F;

    /** What a model's parts may hang from, when they don't from its root. */
    private static final List<String> HOLDERS = List.of("root", "neck", "upper_body", "body");

    private static final Map<ModelPart, Build> BUILDS = new WeakHashMap<>();

    public enum Shape
    {
        UPRIGHT, SPIDER, BEAST, LUMP, CRAWLER, SHELL, FLOATING;

        public static Shape of(ModelPart root)
        {
            if (find(root, "right_leg") != null && find(root, "left_leg") != null)
                return UPRIGHT;
            if (find(root, "right_middle_front_leg") != null)
                return SPIDER;
            if (find(root, "right_front_leg") != null && find(root, "right_hind_leg") != null)
                return BEAST;
            if (root.hasChild("lid"))
                return SHELL;
            if (root.hasChild("cube") || root.hasChild("inside_cube"))
                return LUMP;
            return root.hasChild("segment0") ? CRAWLER : FLOATING;
        }
    }

    /**
     * What a creature's own model says of it, which whatever it wears goes by too, since a helmet's model has legs of no length. Its hips, how far back its legs
     * fold and its arms are of something upright alone.
     */
    public record Build(Shape shape, float hips, float folded, Limb leg, Limb arm)
    {
        static Build of(ModelPart root)
        {
            return BUILDS.computeIfAbsent(root, Build::measure);
        }

        private static Build measure(ModelPart root)
        {
            var shape = Shape.of(root);
            var right = find(root, shape == Shape.BEAST ? "right_front_leg" : "right_leg");
            var left = find(root, "left_leg");
            var leg = right == null ? Limb.NONE : Limb.of(right.part);
            var arm = find(root, "right_arm");
            float hips = right == null || left == null ? 0 : (right.y + left.y) / 2;
            return new Build(shape, hips, shape == Shape.UPRIGHT ? KneelPose.folded(leg, find(root, "body"), hips) : 0, leg, arm == null ? Limb.NONE : Limb.of(arm.part));
        }
    }

    /** How far down a creature is and how low its head, and whether it rides something, when only its head bows. */
    public record Look(float knees, float bows, boolean seated, @Nullable Build build)
    {
    }

    /** How far a part reaches down from its joint, and how thick it is behind that. */
    public record Limb(float length, float half)
    {
        private static final Limb NONE = new Limb(0, 0);

        private static Limb of(ModelPart part)
        {
            var posed = part.storePose();
            part.loadPose(PartPose.ZERO);
            float[] most = {0, 0};
            part.getExtentsForGui(new PoseStack(), corner ->
            {
                most[0] = Math.max(most[0], corner.y() * 16);
                most[1] = Math.max(most[1], corner.z() * 16);
            });
            part.loadPose(posed);
            return new Limb(most[0], most[1]);
        }
    }

    /** A part, and how far down from the model's root it hangs. */
    private record Joint(ModelPart part, float y, float z)
    {
    }

    private KneelPose()
    {
    }

    /** It looks the way it kneels, not where it looked before. */
    public static void extract(LivingEntity entity, LivingEntityRenderState state, float partialTicks)
    {
        var kneel = entity instanceof Mob mob ? mob.getAttached(Bearing.KNEEL) : null;
        if (kneel == null)
        {
            state.setData(KEY, null);
            return;
        }
        double now = entity.level().getGameTime() + (double) partialTicks;
        float knees = kneel.knees(now), bows = kneel.bows(now);
        state.setData(KEY, new Look(knees, bows, entity.isPassenger(), null));
        state.bodyRot = Mth.rotLerp(knees, state.bodyRot, entity.getViewYRot(partialTicks));
        state.yRot *= 1 - knees;
        state.xRot *= 1 - bows;
        state.walkAnimationSpeed *= 1 - knees;
    }

    public static void settle(LivingEntityRenderState state, Model<?> model)
    {
        var look = state.getData(KEY);
        if (look != null && look.build() == null)
            state.setData(KEY, new Look(look.knees(), look.bows(), look.seated(), Build.of(model.root())));
    }

    public static void lay(Model<?> model, Object state)
    {
        if (state instanceof LivingEntityRenderState living && living.getData(KEY) instanceof Look look && look.build() != null)
            lay(model.root(), look);
    }

    static void lay(ModelPart root, Look look)
    {
        if (look.seated())
        {
            bow(root, BOWS * look.bows(), look.bows());
            return;
        }
        switch (look.build().shape())
        {
            case UPRIGHT -> upright(root, look);
            case SPIDER -> spider(root, look);
            case BEAST -> beast(root, look);
            case LUMP ->
            {
                float tall = 1 - SQUASHED * look.knees(), wide = 1 + SPREAD * look.knees();
                root.y += GROUND * root.yScale * (1 - tall);
                root.yScale *= tall;
                root.xScale *= wide;
                root.zScale *= wide;
            }
            case CRAWLER -> root.getChild("segment0").xRot += NOSE_DOWN * look.bows();
            case FLOATING ->
            {
                tip(root, HANGS * look.bows(), HANGS_ABOUT, 0);
                bow(root, HANGS_BOWS * look.bows(), look.bows());
            }
            case SHELL ->
            {
            }
        }
    }

    /** Both knees down and its shins behind it, its arms let hang, or laid out before it when they are too long for that. */
    private static void upright(ModelPart root, Look look)
    {
        var build = look.build();
        float knees = look.knees(), lean = LEANS * knees, folded = build.folded * knees, leg = GROUND - build.hips;
        float height = leg * Mth.cos(folded) + (build.leg.half + CLEAR) * Mth.sin(folded);
        tip(root, lean, build.hips, 0);
        root.y += (leg - height) * root.yScale;
        for (var name : List.of("right_leg", "left_leg"))
        {
            var joint = find(root, name);
            if (joint == null)
                continue;
            joint.part.xRot = joint.part.xRot * (1 - knees) + folded - lean;
            joint.part.yRot *= 1 - knees;
            joint.part.zRot *= 1 - knees;
        }
        arm(find(root, "right_arm"), build.arm, ARMS_ASIDE, build.hips + height, lean, knees);
        arm(find(root, "left_arm"), build.arm, -ARMS_ASIDE, build.hips + height, lean, knees);
        bow(root, BOWS * look.bows(), look.bows());
    }

    /** Flat along the ground, or less where its body hangs lower than its hips and would go under. A robe is left to. */
    private static float folded(Limb leg, @Nullable Joint body, float hip)
    {
        float below = body == null ? 0 : body.y + Limb.of(body.part).length - hip;
        return below > leg.half && below < ROBE ? reaching(leg, below + CLEAR) : Mth.HALF_PI;
    }

    private static void arm(@Nullable Joint arm, Limb limb, float aside, float ground, float lean, float knees)
    {
        if (arm == null)
            return;
        float ahead = reaching(limb, ground - arm.y);
        arm.part.xRot = Mth.lerp(knees, arm.part.xRot, -lean - ahead);
        arm.part.yRot *= 1 - knees;
        arm.part.zRot = Mth.lerp(knees, arm.part.zRot, aside);
    }

    private static void spider(ModelPart root, Look look)
    {
        float knees = look.knees(), lean = SPIDER_LEANS * knees;
        tip(root, lean, SPIDER_BODY, 0);
        root.y += SPIDER_SINKS * knees * root.yScale;
        for (var side : List.of("right", "left"))
            for (var place : List.of("_hind_leg", "_middle_hind_leg", "_middle_front_leg", "_front_leg"))
            {
                var leg = find(root, side + place);
                if (leg == null)
                    continue;
                float behind = SPIDER_LEG * Mth.sin(side.equals("right") ? leg.part.yRot : -leg.part.yRot);
                float over = GROUND - SPIDER_BODY - SPIDER_SINKS + (leg.z + behind) * Mth.sin(lean) - 1;
                float flat = (float) Math.asin(Math.clamp(over / SPIDER_LEG, -1, 1));
                leg.part.zRot = Mth.lerp(knees, leg.part.zRot, side.equals("right") ? -flat : flat);
            }
        bow(root, SPIDER_BOWS * look.bows(), look.bows());
    }

    private static void beast(ModelPart root, Look look)
    {
        var fore = find(root, "right_front_leg");
        var hind = find(root, "right_hind_leg");
        var otherFore = find(root, "left_front_leg");
        var otherHind = find(root, "left_hind_leg");
        if (fore == null || hind == null || otherFore == null || otherHind == null)
            return;
        float knees = look.knees(), leg = GROUND - fore.y;
        var limb = look.build().leg;
        if (leg <= SHORT_LEG)
        {
            float lean = LEANS * knees, sunk = leg - SHORT_SINKS * knees, dips = (hind.z - fore.z) / 2 * Mth.sin(lean);
            tip(root, lean, fore.y, (hind.z + fore.z) / 2);
            root.y += SHORT_SINKS * knees * root.yScale;
            swing(-reaching(limb, sunk - dips) - lean, knees, fore, otherFore);
            swing(reaching(limb, sunk + dips) - lean, knees, hind, otherHind);
            bow(root, BOWS * look.bows(), look.bows());
            return;
        }
        float lean = TALL_LEANS * knees;
        tip(root, lean, hind.y, hind.z);
        swing(reaching(limb, leg - (hind.z - fore.z) * Mth.sin(lean)) - lean, knees, fore, otherFore);
        swing(-lean, knees, hind, otherHind);
        bow(root, -TALL_LEANS * look.bows(), look.bows());
    }

    /** How far a limb must swing from upright for its end, thickness and all, to reach no further down than that. */
    private static float reaching(Limb limb, float down)
    {
        if (down >= limb.length)
            return 0;
        float corner = Mth.sqrt(limb.length * limb.length + limb.half * limb.half);
        return (float) (Math.atan2(limb.half, limb.length) + Math.acos(Math.clamp(down / corner, -1, 1)));
    }

    private static void swing(float to, float knees, Joint... legs)
    {
        for (var joint : legs)
            joint.part.xRot = joint.part.xRot * (1 - knees) + to;
    }

    /** Leans the whole model forward about a point of it, which stays where it is. */
    private static void tip(ModelPart root, float lean, float y, float z)
    {
        float sin = Mth.sin(lean), cos = Mth.cos(lean);
        root.xRot += lean;
        root.y += (y - y * cos + z * sin) * root.yScale;
        root.z += (z - y * sin - z * cos) * root.zScale;
    }

    private static void bow(ModelPart root, float by, float share)
    {
        var head = find(root, "head");
        if (head == null)
            return;
        head.part.xRot = head.part.getInitialPose().xRot() + (head.part.xRot - head.part.getInitialPose().xRot()) * (1 - share) + by;
        head.part.yRot *= 1 - share;
        head.part.zRot *= 1 - share;
    }

    private static @Nullable Joint find(ModelPart holder, String name)
    {
        return find(holder, name, 0, 0);
    }

    private static @Nullable Joint find(ModelPart holder, String name, float y, float z)
    {
        if (holder.hasChild(name))
        {
            var pose = holder.getChild(name).getInitialPose();
            return new Joint(holder.getChild(name), y + pose.y(), z + pose.z());
        }
        for (var between : HOLDERS)
            if (holder.hasChild(between))
            {
                var held = holder.getChild(between);
                var found = find(held, name, y + held.getInitialPose().y(), z + held.getInitialPose().z());
                if (found != null)
                    return found;
            }
        return null;
    }
}
