package net.voxelindustry.voidheart.client.render.star;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.voxelindustry.voidheart.common.content.star.litany.SunMouth;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * How a staff is held while a Furious Sun Mouth is open before it: level, in both hands, pointing where the mouth does. Vanilla has no pose that lays an item
 * along the gaze, so the arms are turned onto the shaft after it has posed them, and the staff is laid under them rather than hung from a hand. In first person
 * it is laid along the view the same way.
 */
public final class LevelStaff
{
    /**
     * @param right whether the hand further back on it is the right one
     * @param yaw   how far it points aside of its bearer's body, in radians, to their right
     * @param pitch how far down it points, in radians
     * @param raise how far it is brought level, 0 to 1
     */
    public record Held(boolean right, float yaw, float pitch, float raise)
    {
    }

    public static final RenderStateDataKey<Held> KEY = RenderStateDataKey.create(() -> "voidheart:level_staff");

    /** Ticks it takes to bring it level. */
    private static final float RAISE_TICKS = 6;

    // In the model's pixels from the neck, x to its left, y down and z behind: what the staff turns about, and from there each hand on it and the staff itself
    private static final float   PIVOT_Y     = 6;
    private static final float[] BACK_HAND   = { -1.5F, 1.5F, -4.5F };
    private static final float[] FRONT_HAND  = { -1.5F, 1.5F, -9 };
    private static final float[] STAFF       = { -1.5F, 0.5F, -8 };
    /** How far a held item leans past upright as its own model has it, in degrees. */
    private static final float   LEANS       = 10;
    private static final float   MOST_ASIDE  = 60 * Mth.DEG_TO_RAD;
    private static final float   MOST_PITCH  = 70 * Mth.DEG_TO_RAD;

    // In first person, in blocks from the eye, and how far it is turned in toward the middle of the view, in degrees
    private static final float VIEW_ASIDE  = 0.4F;
    private static final float VIEW_DOWN   = 0.4F;
    private static final float VIEW_AHEAD  = 0.95F;
    private static final float VIEW_TOE    = 5;
    private static final float VIEW_LIFT   = 2;
    private static final float VIEW_LEANS  = 20;

    private LevelStaff()
    {
    }

    /** How this one holds a staff level now, or null while they don't. */
    public static @Nullable Held of(Entity entity, float partialTicks)
    {
        if (!(entity instanceof LivingEntity bearer))
            return null;
        var mouth = SunMouth.heldBy(entity);
        if (mouth == null || mouth.onCannon())
            return null;
        var heading = mouth.heading(partialTicks);
        float yaw = (float) Mth.atan2(-heading.x, heading.z) - bearer.getPreciseBodyRotation(partialTicks) * Mth.DEG_TO_RAD;
        yaw = Mth.clamp(Mth.wrapDegrees(yaw * Mth.RAD_TO_DEG) * Mth.DEG_TO_RAD, -MOST_ASIDE, MOST_ASIDE);
        float pitch = Mth.clamp((float) -Math.asin(Mth.clamp(heading.y, -1, 1)), -MOST_PITCH, MOST_PITCH);
        return new Held(mouth.inRightHand(), yaw, pitch, Math.min(1, mouth.heldFor(partialTicks) / RAISE_TICKS));
    }

    /** Lays both arms along to the staff. */
    public static void pose(Held held, ModelPart rightArm, ModelPart leftArm)
    {
        reach(held, held.right() ? rightArm : leftArm, BACK_HAND);
        reach(held, held.right() ? leftArm : rightArm, FRONT_HAND);
    }

    private static void reach(Held held, ModelPart arm, float[] hand)
    {
        var to = new Vector3f(held.right() ? hand[0] : -hand[0], hand[1], hand[2]).rotateX(held.pitch()).rotateY(held.yaw());
        // The shoulders tell how far a crouch has the body down
        var along = to.add(0, PIVOT_Y + arm.y - 2, 0).sub(arm.x, arm.y, arm.z);
        float down = (float) Math.acos(Mth.clamp(along.y / along.length(), -1, 1));
        arm.xRot = Mth.rotLerpRad(held.raise(), arm.xRot, -down);
        arm.yRot = Mth.rotLerpRad(held.raise(), arm.yRot, (float) Mth.atan2(-along.x, -along.z));
        arm.zRot = Mth.rotLerpRad(held.raise(), arm.zRot, 0);
    }

    /** Turns a pose standing at the model's root to where its staff is drawn. */
    public static void lay(Held held, float crouch, PoseStack pose)
    {
        pose.translate(0, (PIVOT_Y + crouch) / 16, 0);
        pose.rotate(Axis.YP.rotation(held.yaw()));
        pose.rotate(Axis.XP.rotation(held.pitch()));
        pose.translate((held.right() ? STAFF[0] : -STAFF[0]) / 16, STAFF[1] / 16, STAFF[2] / 16);
        pose.rotateDegrees(Axis.XP, -90 + LEANS);
    }

    /** Turns a pose standing at the eye to where the staff is drawn in first person. */
    public static void layInView(Held held, float lowered, PoseStack pose)
    {
        int side = held.right() ? 1 : -1;
        pose.translate(side * VIEW_ASIDE, -VIEW_DOWN - lowered * 0.6F - (1 - held.raise()) * 0.3F, -VIEW_AHEAD);
        pose.rotateDegrees(Axis.YP, side * VIEW_TOE);
        pose.rotateDegrees(Axis.XP, VIEW_LIFT - (90 + VIEW_LEANS) * held.raise());
    }
}
