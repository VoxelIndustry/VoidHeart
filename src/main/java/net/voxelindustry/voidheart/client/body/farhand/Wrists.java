package net.voxelindustry.voidheart.client.body.farhand;

import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDefinition;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.voxelindustry.voidheart.client.armor.VoidArmorLook;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.common.content.body.Body;
import net.voxelindustry.voidheart.common.content.body.BodyExtension;
import net.voxelindustry.voidheart.mixin.client.CubeListBuilderAccessor;

import java.util.EnumSet;
import java.util.Set;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The wrists of whoever has a Far Hand. At rest each hand sits a hair off its arm with a band of dark between the two; with the hand away, the arm is held
 * out to it and ends in that dark. The arms are cut in the player model itself, each given a second, severed copy shown in place of the whole one, so that
 * whatever draws a player again, such as an outline, draws them severed; only the dark is laid over it.
 */
public final class Wrists
{
    public static final RenderStateDataKey<Look> KEY = RenderStateDataKey.create(() -> MODID + ":wrists");

    private static final String SEVERED = MODID + "_severed", HAND = "hand", SLEEVE = "sleeve";

    /** The rows of an arm its upper part ends at and its hand starts at, in pixels from the shoulder's joint. */
    private static final int   TOP = -2, CUT = 6, HAND_TOP = 7, BOTTOM = 10;
    private static final float SLEEVE_GROW = 0.25F;
    private static final float DRIFT = 0.2F, DRIFT_SPEED = 0.07F;
    /** How much of a swing shows in an arm held out to a hand that is away. */
    private static final float SWING = 0.5F;

    private static final RenderType DARK = VoidHeartRenderTypes.wraithHusk(Identifier.fromNamespaceAndPath(MODID, "textures/entity/blight/gathering_hand.png"));
    /** Little of the ink's own light, so that it reads as a hole rather than a glow. */
    private static final int        DARK_COLOR = ARGB.color(110, 0, 0, 255);
    /** No height to fray over, as the ink's shader reads the overlay. */
    private static final int        NO_FRAY = 0;
    private static final int        DARK_SIZE = 16;
    /** How far past the cut each pixel of an arm's end runs out with the hand away, across it and then from its front to its back. */
    private static final float[]    SHREDS = {1.5F, 2.5F, 1, 2, 3, 2, 3.5F, 1.5F, 2, 3.5F, 2.5F, 1, 1, 2, 1.5F, 3};

    private static final Set<Direction> SIDES = EnumSet.of(Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST);

    /** One arm: how much of its hand is out elsewhere, and which way it is held to it, in radians from the body's front. */
    public record Arm(float away, float yaw, float pitch)
    {
        private static final Arm WHOLE = new Arm(0, 0, 0);

        public boolean gone()
        {
            return away > 0;
        }
    }

    public record Look(boolean severed, Arm right, Arm left)
    {
        public static final Look WHOLE = new Look(false, Arm.WHOLE, Arm.WHOLE);

        public Arm arm(boolean rightArm)
        {
            return rightArm ? right : left;
        }
    }

    private Wrists()
    {
    }

    public static Look of(Player player, float bodyRot, float partialTicks)
    {
        if (!Body.bears(player, BodyExtension.FAR_HAND))
            return Look.WHOLE;
        // A closed Void Armor's gauntlets cover the wrists, but the hands still slip out of them
        return new Look(!VoidArmorLook.of(player, partialTicks).shown(), arm(player, true, bodyRot, partialTicks), arm(player, false, bodyRot, partialTicks));
    }

    private static Arm arm(Player player, boolean right, float bodyRot, float partialTicks)
    {
        var away = FarHands.away(player, right, partialTicks);
        if (away == null)
            return Arm.WHOLE;
        var to = away.to().subtract(player.getEyePosition(partialTicks).subtract(0, 0.3, 0));
        float yaw = (float) Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG - 90;
        return new Arm(away.out(), Mth.wrapDegrees(yaw - bodyRot) * Mth.DEG_TO_RAD, (float) -Mth.atan2(to.y, to.horizontalDistance()));
    }

    /** Gives a player's mesh the severed copies of its arms. */
    public static void cut(MeshDefinition mesh, boolean slim)
    {
        cut(mesh.getRoot().getChild("right_arm"), 40, 16, 40, 32, slim ? -2 : -3, slim ? 3 : 4);
        cut(mesh.getRoot().getChild("left_arm"), 32, 48, 48, 48, -1, slim ? 3 : 4);
    }

    private static void cut(PartDefinition arm, int u, int v, int sleeveU, int sleeveV, float x, int width)
    {
        var severed = arm.addOrReplaceChild(SEVERED, upper(u, v, x, width, 0), PartPose.ZERO);
        severed.addOrReplaceChild(SLEEVE, upper(sleeveU, sleeveV, x, width, SLEEVE_GROW), PartPose.ZERO);
        var hand = severed.addOrReplaceChild(HAND, lower(u, v, x, width, 0), PartPose.ZERO);
        hand.addOrReplaceChild(SLEEVE, lower(sleeveU, sleeveV, x, width, SLEEVE_GROW), PartPose.ZERO);
    }

    private static CubeListBuilder upper(int u, int v, float x, int width, float grow)
    {
        var cubes = CubeListBuilder.create();
        add(cubes, u, v, x, TOP, width, CUT - TOP, grow, EnumSet.of(Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST, Direction.DOWN));
        return cubes;
    }

    private static CubeListBuilder lower(int u, int v, float x, int width, float grow)
    {
        var cubes = CubeListBuilder.create();
        add(cubes, u, v + HAND_TOP - TOP, x, HAND_TOP, width, BOTTOM - HAND_TOP, grow, SIDES);
        // Its underside keeps its place on the skin, which only a box as long as the arm gives it
        add(cubes, u, v, x, TOP, width, BOTTOM - TOP, grow, EnumSet.of(Direction.UP));
        return cubes;
    }

    private static void add(CubeListBuilder cubes, int u, int v, float x, float y, int width, int height, float grow, Set<Direction> faces)
    {
        ((CubeListBuilderAccessor) cubes).voidheart$cubes()
                .add(new CubeDefinition(null, u, v, x, y, -2, width, height, 4, new CubeDeformation(grow), false, 1, 1, faces));
    }

    /** Shows a model's arms severed or whole, held out to what their hands are away at. */
    public static void pose(PlayerModel model, AvatarRenderState state, Look look)
    {
        for (boolean right : new boolean[]{true, false})
        {
            var arm = right ? model.rightArm : model.leftArm;
            var at = look.arm(right);
            show(model, right, look.severed(), at.gone(), right ? state.showRightSleeve : state.showLeftSleeve, state.ageInTicks);
            if (!at.gone())
                continue;
            boolean swings = state.currentSwing != null && state.currentSwing.hand().asArm(state.mainArm) == (right ? net.minecraft.world.entity.HumanoidArm.RIGHT
                                                                                                                     : net.minecraft.world.entity.HumanoidArm.LEFT);
            float knock = swings ? HandMotion.knock(state.swingAnimation) * SWING : 0;
            arm.xRot = Mth.lerp(at.away(), arm.xRot, -Mth.HALF_PI + at.pitch() + knock);
            arm.yRot = Mth.lerp(at.away(), arm.yRot, at.yaw());
            arm.zRot = Mth.lerp(at.away(), arm.zRot, 0);
        }
    }

    /** Shows one arm severed or whole. What has no severed copy, such as an armour's sleeves, is left as it is. */
    public static void show(PlayerModel model, boolean right, boolean severed, boolean handGone, boolean sleeved, float age)
    {
        var arm = right ? model.rightArm : model.leftArm;
        if (!arm.hasChild(SEVERED))
            return;
        var sleeve = right ? model.rightSleeve : model.leftSleeve;
        arm.skipDraw = severed;
        sleeve.visible = sleeved && !severed;
        var cut = arm.getChild(SEVERED);
        cut.visible = severed;
        cut.getChild(SLEEVE).visible = sleeved;
        var hand = cut.getChild(HAND);
        hand.visible = !handGone;
        hand.getChild(SLEEVE).visible = sleeved;
        hand.y = drift(right, age);
    }

    private static float drift(boolean right, float age)
    {
        return DRIFT * (0.5F + 0.5F * Mth.sin(age * DRIFT_SPEED + (right ? 0 : 2.1F)));
    }

    /** Lays the dark an arm ends in, or that parts it from its hand, from a pose at the arm's joint. */
    public static void dark(PoseStack pose, SubmitNodeCollector collector, boolean right, boolean slim, boolean handGone, float age)
    {
        float width = slim ? 3 : 4, x = right ? slim ? -2 : -3 : -1;
        float handAt = HAND_TOP + drift(right, age);
        collector.submitCustomGeometry(pose, DARK, (last, buffer) ->
        {
            if (handGone)
            {
                for (int shred = 0; shred < SHREDS.length; shred++)
                    if (shred % 4 < width)
                        new ModelPart.Cube(shred * 3 % DARK_SIZE, 0, x + shred % 4, CUT - 0.4F, shred / 4 - 2, 1, 0.4F + SHREDS[shred], 1, 0, 0, 0, false, DARK_SIZE, DARK_SIZE,
                                EnumSet.allOf(Direction.class)).compile(last, buffer, 0, NO_FRAY, DARK_COLOR);
                return;
            }
            box(x, CUT, width, handAt - CUT, -0.5F, SIDES, 0.5F).compile(last, buffer, 0, NO_FRAY, DARK_COLOR);
            box(x, CUT, width, 0, 0, EnumSet.of(Direction.UP)).compile(last, buffer, 0, NO_FRAY, DARK_COLOR);
            box(x, handAt, width, 0, 0, EnumSet.of(Direction.DOWN)).compile(last, buffer, 0, NO_FRAY, DARK_COLOR);
        });
    }

    private static ModelPart.Cube box(float x, float y, float width, float height, float grow, Set<Direction> faces)
    {
        return box(x, y, width, height, grow, faces, 0);
    }

    private static ModelPart.Cube box(float x, float y, float width, float height, float grow, Set<Direction> faces, float longer)
    {
        return new ModelPart.Cube(0, 0, x, y, -2, width, height, 4, grow, longer, grow, false, DARK_SIZE, DARK_SIZE, faces);
    }
}
