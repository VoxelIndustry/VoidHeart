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
import net.voxelindustry.voidheart.client.render.mob.AurochsRenderState;
import net.voxelindustry.voidheart.common.content.rime.Aurochs;
import net.voxelindustry.voidheart.common.content.rime.AurochsCharge;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A war ox, deep in the chest with a hump over its shoulders and a shag of frosted hair down its front, its horns sheathed in void-ice and curving forward
 * then up. Its legs hang from the root rather than the body, so the body can rock and dip over planted hooves.
 * <p>
 * Its poses are a bull's warning and a bull's run: the head lowers as it paws, one hoof scraping back at a time; it gallops with its head down and its
 * tail out; it braces all four legs to stop; struck against a wall, its head snaps up and then hangs, swaying.
 */
public class AurochsModel extends EntityModel<AurochsRenderState>
{
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(MODID, "aurochs"), "main");

    private static final float HEAD_REST = 0.15F;
    private static final float HEAD_LOWER = 0.75F;
    private static final float HEAD_LOOK = 0.5F;
    private static final float LOWER_TICKS = 6;

    private static final float WALK_RATE = 0.6662F;
    private static final float WALK_REACH = 0.9F;

    private static final float PAW_CYCLE = 10;
    private static final float PAW_LIFT_SHARE = 0.35F;
    private static final float PAW_LIFT = 0.65F;
    private static final float PAW_KNEE = 1.0F;
    private static final float PAW_DRAG = 0.45F;
    private static final float PAW_DIP = 0.06F;
    private static final float TAIL_LASH_RATE = 0.5F;
    private static final float TAIL_LASH = 0.45F;

    private static final float GALLOP_RATE = 0.8F;
    private static final float GALLOP_REACH = 0.85F;
    private static final float GALLOP_KNEE = 0.9F;
    private static final float GALLOP_LEAD = 0.35F;
    private static final float GALLOP_BOB = 1.2F;
    private static final float GALLOP_ROCK = 0.06F;
    private static final float TAIL_OUT = 1.1F;

    private static final float BRACE_TICKS = 3;
    private static final float BRACE_FRONT = -0.55F;
    private static final float BRACE_HIND = -0.35F;
    private static final float BRACE_SIT = -0.1F;
    private static final float BRACE_HEAD = 0.4F;
    private static final float SKID_RATE = 2.5F;
    private static final float SKID = 0.03F;

    private static final float STUN_RECOIL_TICKS = 5;
    private static final float STUN_RECOIL = -0.5F;
    private static final float STUN_HANG = 0.55F;
    private static final float STUN_SWAY_RATE = 0.25F;
    private static final float STUN_SWAY = 0.35F;
    private static final float STUN_TILT = 0.2F;
    private static final float STUN_ROLL = 0.06F;
    private static final float STUN_SPLAY = 0.12F;
    private static final float STUN_PUSH = 1.5F;

    private static final float GORE_LOWER = 0.85F;
    private static final float GORE_TOSS = -0.55F;
    private static final float GORE_TOSS_TICKS = 3;
    private static final float GORE_REAR = -0.08F;

    private static final float BREATH_LOWER = 0.35F;
    private static final float BREATH_EASE = 3;
    private static final float BREATH_SWEEP_RATE = 0.4F;
    private static final float BREATH_SWEEP = 0.15F;

    private static final float IDLE_RATE = 0.06F;
    private static final float IDLE = 0.025F;

    private static final int FRONT_RIGHT = 0;
    private static final int FRONT_LEFT = 1;
    private static final int HIND_RIGHT = 2;
    private static final int HIND_LEFT = 3;

    private final ModelPart body;
    private final ModelPart head;
    private final ModelPart tail;
    private final ModelPart[] legs = new ModelPart[4];
    private final ModelPart[] shins = new ModelPart[4];

    public AurochsModel(ModelPart root)
    {
        super(root);
        body = root.getChild("body");
        head = body.getChild("head");
        tail = body.getChild("tail");
        String[] names = { "right_front_leg", "left_front_leg", "right_hind_leg", "left_hind_leg" };
        for (int i = 0; i < 4; i++)
        {
            legs[i] = root.getChild(names[i]);
            shins[i] = legs[i].getChild("shin");
        }
    }

    public static LayerDefinition createBodyLayer()
    {
        var mesh = new MeshDefinition();
        var root = mesh.getRoot();

        var body = root.addOrReplaceChild("body", CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-7, -6, -12, 14, 12, 24)
                        // The hump over its shoulders, sunk into the back
                        .texOffs(76, 0).addBox(-6, -9, -11, 12, 4, 10)
                        // The shag down its chest, wider than the trunk and short of its top and belly
                        .texOffs(76, 14).addBox(-7.5F, -4.5F, -12.5F, 15, 9, 7),
                PartPose.offset(0, 7, 0));

        // Its skull sinks into the chest so their faces never meet
        var head = body.addOrReplaceChild("head", CubeListBuilder.create()
                        .texOffs(0, 36).addBox(-4, -4, -7, 8, 7, 8)
                        .texOffs(32, 36).addBox(-3, -1, -10, 6, 5, 4),
                PartPose.offsetAndRotation(0, -2, -12, HEAD_REST, 0, 0));
        for (int side = 0; side < 2; side++)
        {
            float sign = side == 0 ? -1 : 1;
            String name = side == 0 ? "right" : "left";
            boolean mirror = side == 1;
            addHorn(head, name + "_horn", sign, mirror);

            var ear = CubeListBuilder.create().texOffs(76, 36);
            if (mirror)
                ear.mirror();
            ear.addBox(side == 0 ? -2 : 0, -0.5F, -0.5F, 2, 1, 1);
            head.addOrReplaceChild(name + "_ear", ear, PartPose.offsetAndRotation(sign * 3.8F, -1.5F, -2, 0, 0, -sign * 0.3F));
        }

        var tail = body.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(82, 36).addBox(-0.5F, 0, -0.5F, 1, 10, 1),
                PartPose.offsetAndRotation(0, -5, 12 + ModelBoxes.GAP, 0.2F, 0, 0));
        tail.addOrReplaceChild("tuft", CubeListBuilder.create().texOffs(86, 36).addBox(-1, 0, -1, 2, 3, 2), PartPose.offset(0, 9, 0));

        addLeg(root, "right_front_leg", -4.5F, -8, false);
        addLeg(root, "left_front_leg", 4.5F, -8, true);
        addLeg(root, "right_hind_leg", -4.5F, 8, false);
        addLeg(root, "left_hind_leg", 4.5F, 8, true);
        return LayerDefinition.create(mesh, 128, 64);
    }

    /** A horn out of the side of its skull, bending forward and up, its point curling back in like a lyre's arm. */
    private static void addHorn(PartDefinition head, String name, float sign, boolean mirror)
    {
        var base = CubeListBuilder.create().texOffs(52, 36);
        if (mirror)
            base.mirror();
        base.addBox(sign < 0 ? -5 : 0, -1, -1, 5, 2, 2);
        var horn = head.addOrReplaceChild(name, base, PartPose.offsetAndRotation(sign * 3.5F, -2.5F, -4, 0, 0, -sign * 0.15F));

        var rise = CubeListBuilder.create().texOffs(66, 36);
        if (mirror)
            rise.mirror();
        rise.addBox(-0.75F, -6, -0.75F, 1.5F, 6, 1.5F);
        var upper = horn.addOrReplaceChild("rise", rise, PartPose.offsetAndRotation(sign * 4.5F, 0.5F, 0, 0.6F, 0, sign * 0.25F));

        var point = CubeListBuilder.create().texOffs(72, 36);
        if (mirror)
            point.mirror();
        point.addBox(-0.4F, -3, -0.4F, 0.8F, 3, 0.8F);
        upper.addOrReplaceChild("point", point, PartPose.offsetAndRotation(0, -5.5F, 0, -0.5F, 0, -sign * 0.4F));
    }

    /** A thick upper leg sunk into the belly, a shin and a broad hoof, each sinking a little into the part above. */
    private static void addLeg(PartDefinition root, String name, float x, float z, boolean mirror)
    {
        var upper = CubeListBuilder.create().texOffs(0, 52);
        if (mirror)
            upper.mirror();
        upper.addBox(-2, -1, -2, 4, 7.5F, 4);
        var leg = root.addOrReplaceChild(name, upper, PartPose.offset(x, 12, z));

        var shin = CubeListBuilder.create().texOffs(16, 52);
        if (mirror)
            shin.mirror();
        shin.addBox(-1.5F, -0.5F, -1.5F, 3, 5.5F, 3)
                .texOffs(28, 52).addBox(-1.75F, 4.5F, -1.75F, 3.5F, 1.5F, 3.5F);
        leg.addOrReplaceChild("shin", shin, PartPose.offset(0, 6, 0));
    }

    @Override
    public void setupAnim(AurochsRenderState state)
    {
        super.setupAnim(state);
        float t = state.phaseTicks;
        float age = state.ageInTicks;
        body.xRot += Mth.sin(age * IDLE_RATE) * IDLE;

        switch (state.phase)
        {
            case ROAM -> roam(state);
            case PAW -> paw(t, age);
            case RUN -> gallop(age, 1);
            case BRAKE -> brace(t, age);
            case STUN -> stun(t);
        }
    }

    private void roam(AurochsRenderState state)
    {
        float pos = state.walkAnimationPos * WALK_RATE;
        float speed = state.walkAnimationSpeed;
        float reach = Mth.cos(pos) * WALK_REACH * speed;
        legs[FRONT_RIGHT].xRot = reach;
        legs[HIND_LEFT].xRot = reach;
        legs[FRONT_LEFT].xRot = -reach;
        legs[HIND_RIGHT].xRot = -reach;

        head.yRot = Mth.clamp(state.yRot, -30, 30) * Mth.DEG_TO_RAD;
        head.xRot += state.xRot * Mth.DEG_TO_RAD * HEAD_LOOK;
        tail.zRot = Mth.sin(state.ageInTicks * IDLE_RATE * 2) * 0.1F;

        if (state.gore > 0)
            gore(state.gore);
        else if (state.breath > 0)
            breathe(state.breath);
    }

    /** Head lowering, one front hoof scraping back at a time, the other in turn, and its tail lashing. */
    private void paw(float t, float age)
    {
        float lower = Math.min(1, t / LOWER_TICKS);
        head.xRot += lower * HEAD_LOWER;
        body.xRot += lower * PAW_DIP;

        int leg = ((int) (t / PAW_CYCLE)) % 2 == 0 ? FRONT_RIGHT : FRONT_LEFT;
        float cycle = (t % PAW_CYCLE) / PAW_CYCLE;
        if (cycle < PAW_LIFT_SHARE)
        {
            float lift = cycle / PAW_LIFT_SHARE;
            legs[leg].xRot = -PAW_LIFT * lift;
            shins[leg].xRot = Mth.sin(lift * Mth.PI) * PAW_KNEE;
        }
        else
        {
            float drag = (cycle - PAW_LIFT_SHARE) / (1 - PAW_LIFT_SHARE);
            legs[leg].xRot = Mth.lerp(drag, -PAW_LIFT, PAW_DRAG);
        }
        tail.zRot = Mth.sin(age * TAIL_LASH_RATE) * TAIL_LASH;
        tail.xRot += 0.2F;
    }

    /** A rotary gallop, the leading legs a little ahead of their partners, head down and tail out. */
    private void gallop(float age, float strength)
    {
        float pos = age * GALLOP_RATE;
        float[] phases = { 0, GALLOP_LEAD, Mth.PI, Mth.PI + GALLOP_LEAD };
        for (int i = 0; i < 4; i++)
        {
            legs[i].xRot = Mth.cos(pos + phases[i]) * GALLOP_REACH * strength;
            shins[i].xRot = Math.max(0, Mth.sin(pos + phases[i])) * GALLOP_KNEE * strength;
        }
        body.y -= Mth.abs(Mth.sin(pos)) * GALLOP_BOB * strength;
        body.xRot += Mth.sin(pos) * GALLOP_ROCK * strength;
        head.xRot += HEAD_LOWER + Mth.sin(pos + 1) * 0.08F;
        tail.xRot += TAIL_OUT;
    }

    /** All four legs thrown forward and locked, its rump sinking, sliding on its hooves. */
    private void brace(float t, float age)
    {
        float brace = Math.min(1, t / BRACE_TICKS);
        legs[FRONT_RIGHT].xRot = BRACE_FRONT * brace;
        legs[FRONT_LEFT].xRot = BRACE_FRONT * brace;
        legs[HIND_RIGHT].xRot = BRACE_HIND * brace;
        legs[HIND_LEFT].xRot = BRACE_HIND * brace;
        body.xRot += BRACE_SIT * brace;
        body.zRot = Mth.sin(age * SKID_RATE) * SKID;
        head.xRot += Mth.lerp(brace, HEAD_LOWER, BRACE_HEAD);
        tail.xRot += TAIL_OUT * (1 - brace) + 0.4F;
    }

    /** Thrown back by the wall, then hanging its head and swaying, legs splayed under it. */
    private void stun(float t)
    {
        float recoil = Math.max(0, 1 - t / STUN_RECOIL_TICKS);
        head.xRot += Mth.lerp(recoil, STUN_HANG, STUN_RECOIL);
        body.z += recoil * STUN_PUSH;
        float sway = 1 - recoil;
        head.yRot = Mth.sin(t * STUN_SWAY_RATE) * STUN_SWAY * sway;
        head.zRot = Mth.sin(t * STUN_SWAY_RATE + 1) * STUN_TILT * sway;
        body.zRot = Mth.sin(t * STUN_SWAY_RATE) * STUN_ROLL * sway;
        legs[FRONT_RIGHT].zRot = STUN_SPLAY;
        legs[HIND_RIGHT].zRot = STUN_SPLAY;
        legs[FRONT_LEFT].zRot = -STUN_SPLAY;
        legs[HIND_LEFT].zRot = -STUN_SPLAY;
        tail.xRot -= 0.1F;
    }

    /** Head down while it gathers, then a toss up through whatever stands before it, then back. */
    private void gore(float g)
    {
        float windup = Aurochs.GORE_WINDUP;
        float lower;
        float rear = 0;
        if (g <= windup)
            lower = GORE_LOWER * (g / windup);
        else if (g <= windup + GORE_TOSS_TICKS)
        {
            float toss = (g - windup) / GORE_TOSS_TICKS;
            lower = Mth.lerp(toss, GORE_LOWER, GORE_TOSS);
            rear = GORE_REAR * toss;
        }
        else
        {
            float back = Math.min(1, (g - windup - GORE_TOSS_TICKS) / (Aurochs.GORE_TICKS - windup - GORE_TOSS_TICKS));
            lower = Mth.lerp(back, GORE_TOSS, 0);
            rear = GORE_REAR * (1 - back);
        }
        head.xRot = HEAD_REST + lower;
        head.yRot = 0;
        body.xRot += rear;
    }

    /** Head lowered and forward, sweeping a little from side to side across the floor it breathes on. */
    private void breathe(float b)
    {
        float ease = Mth.clamp(Math.min(b / BREATH_EASE, (AurochsCharge.BREATH_TICKS - b) / BREATH_EASE), 0, 1);
        head.xRot = HEAD_REST + BREATH_LOWER * ease;
        head.yRot = Mth.sin(b * BREATH_SWEEP_RATE) * BREATH_SWEEP * ease;
    }
}
