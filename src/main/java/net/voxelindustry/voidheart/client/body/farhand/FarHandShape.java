package net.voxelindustry.voidheart.client.body.farhand;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/** A far hand's body in whole pixels of its bearer's own skin, its fingers along y from the wrist and its palm along z. */
public final class FarHandShape
{
    /** A pixel of it, in blocks: a little over a player's own, so that it is made out from across its reach. */
    public static final float PX = 1.2F / 16;
    public static final int FOREARM = 9;

    private static final int   SKIN = 64, ARM_ROWS = 12, ARM_DEPTH = 4;
    /** How far the wrist is set in from the arm and the hand it joins. */
    private static final float JOINT_IN = 0.15F;
    private static final float FINGER_FAN = 0.09F, THUMB_OUT = 0.75F;
    /** How far fingers bend at the knuckles and at their middles, held out and closed on something. */
    private static final float OPEN = 0.28F, CLOSED = 1.45F;

    private static final Set<Direction> SIDES = EnumSet.of(Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST);
    private static final Set<Direction> ALL   = EnumSet.allOf(Direction.class);

    private static final FarHandShape[] SHAPES = new FarHandShape[4];

    private final List<ModelPart.Cube> forearm = new ArrayList<>();
    private final ModelPart.Cube       palm, thumb, joint;
    private final List<ModelPart.Cube> knuckles = new ArrayList<>(), tips = new ArrayList<>();
    private final int                  width;
    private final boolean              right;

    private FarHandShape(boolean right, boolean slim)
    {
        this.right = right;
        width = slim ? 3 : 4;
        int u = right ? 40 : 32, v = right ? 16 : 48;
        float half = width / 2F;
        for (int slice = 0; slice < FOREARM; slice++)
            // The slice nearest the wrist is the row of the arm just over the hand, and so on up it
            forearm.add(cube(u, v + ARM_ROWS - 4 - slice, -half, -1 - slice, -ARM_DEPTH / 2F, width, 1, ARM_DEPTH, SIDES));
        joint = new ModelPart.Cube(u, v + ARM_ROWS - 2, -half, -1.5F, -1.5F, width, 3, 3, -JOINT_IN, -JOINT_IN, -JOINT_IN, false, SKIN, SKIN, ALL);
        palm = cube(u, v + ARM_ROWS - 2, -half, 0, -1.5F, width, 3, 3, ALL);
        for (int finger = 0; finger < width; finger++)
        {
            knuckles.add(cube(u + ARM_DEPTH + finger, v + ARM_ROWS + 1, -0.5F, 0, -0.5F, 1, 2, 1, ALL));
            tips.add(cube(u + ARM_DEPTH + finger, v + ARM_ROWS + 1, -0.5F, 0, -0.5F, 1, 2, 1, ALL));
        }
        thumb = cube(u + 2, v + ARM_ROWS, -0.5F, 0, -0.5F, 1, 3, 1, ALL);
    }

    private static ModelPart.Cube cube(int u, int v, float x, float y, float z, float width, float height, float depth, Set<Direction> faces)
    {
        return new ModelPart.Cube(u, v, x, y, z, width, height, depth, 0, 0, 0, false, SKIN, SKIN, faces);
    }

    public static FarHandShape of(boolean right, boolean slim)
    {
        int index = (right ? 2 : 0) + (slim ? 1 : 0);
        if (SHAPES[index] == null)
            SHAPES[index] = new FarHandShape(right, slim);
        return SHAPES[index];
    }

    /** Draws it with so many of its pixels still {@code sunk} in the stain, {@code grip} running from fingers held out at 0 to closed at 1. */
    void draw(PoseStack pose, VertexConsumer buffer, int light, float arm, float sunk, float bend, float grip)
    {
        pose.pushPose();
        pose.translate(0, (arm - sunk) / 16, 0);
        float wristAt = arm - sunk;
        for (int slice = 0; slice < FOREARM; slice++)
            if (wristAt - slice - 0.5F > 0)
                put(forearm.get(slice), pose, buffer, light);
        pose.rotate(Axis.XP, bend / 2);
        if (wristAt > -1)
            put(joint, pose, buffer, light);
        pose.rotate(Axis.XP, bend / 2);
        if (wristAt > -1.5F)
            put(palm, pose, buffer, light);
        float closed = OPEN + (CLOSED - OPEN) * grip;
        if (wristAt > -4)
            for (int finger = 0; finger < width; finger++)
            {
                float across = finger + 0.5F - width / 2F;
                pose.pushPose();
                pose.translate(across / 16, 3 / 16F, 0);
                pose.rotate(Axis.ZP, -across * FINGER_FAN * (1 - grip));
                pose.rotate(Axis.XP, closed);
                put(knuckles.get(finger), pose, buffer, light);
                pose.translate(0, 2 / 16F, 0);
                pose.rotate(Axis.XP, closed);
                put(tips.get(finger), pose, buffer, light);
                pose.popPose();
            }
        if (wristAt > -2)
        {
            float side = right ? 1 : -1;
            pose.translate(side * (width / 2F + 0.3F) / 16, 0.8F / 16, 0.5F / 16);
            pose.rotate(Axis.ZP, -side * THUMB_OUT * (1 - grip * 0.6F));
            pose.rotate(Axis.XP, closed * 0.5F);
            put(thumb, pose, buffer, light);
        }
        pose.popPose();
    }

    private static void put(ModelPart.Cube cube, PoseStack pose, VertexConsumer buffer, int light)
    {
        cube.compile(pose.last(), buffer, light, OverlayTexture.NO_OVERLAY, -1);
    }
}
