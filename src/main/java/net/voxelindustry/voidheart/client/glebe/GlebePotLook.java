package net.voxelindustry.voidheart.client.glebe;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.GlebeCanopyBlock;
import net.voxelindustry.voidheart.common.content.glebe.GlebeCellBlock;
import net.voxelindustry.voidheart.common.content.glebe.GlebeContent;
import net.voxelindustry.voidheart.common.content.glebe.GlebeCreeperBlock;
import net.voxelindustry.voidheart.common.content.glebe.GlebeRootBlock;
import net.voxelindustry.voidheart.common.content.glebe.GlebeStalkBlock;
import net.voxelindustry.voidheart.common.content.glebe.GlebeTrunkBlock;

/**
 * How a potted cutting is laid: its pot and, a size smaller than in the ground, the block of its habit growing out of it, away from whatever it stands
 * against. Shared by its entity's renderer, a research scene's stage and the strikes that leave it.
 */
public final class GlebePotLook
{
    /** How high over its foot a pot's soil lies. */
    private static final double SOIL = 0.5;
    /** How low a wilted plant sags against its height, and how far over it leans, in degrees. */
    private static final float  SAG  = 0.72F;
    private static final float  LEAN = 9;

    /** What a pot is drawn of, a trunk only under a canopy. */
    public enum Part
    {
        POT, TRUNK, PLANT
    }

    @FunctionalInterface
    public interface Placer
    {
        /** @param poseStack at the corner of the part's block */
        void put(PoseStack poseStack, Part part);
    }

    private GlebePotLook()
    {
    }

    private static Allele habitOf(BlockState plant)
    {
        return switch (plant.getBlock())
        {
            case GlebeStalkBlock ignored -> Allele.STALK;
            case GlebeCreeperBlock ignored -> Allele.CREEPER;
            case GlebeCanopyBlock ignored -> Allele.CANOPY;
            case GlebeRootBlock ignored -> Allele.ROOT;
            default -> Allele.CARPET;
        };
    }

    /** How large a habit's plant stands in a pot against one in the ground. */
    private static float scale(Allele habit)
    {
        return switch (habit.kind())
        {
            case CARPET -> 0.75F;
            case STALK -> 0.8F;
            case CREEPER -> 0.7F;
            case CANOPY -> 0.5F;
            // Its block fills the pot to its rim
            default -> 9 / 16F;
        };
    }

    /** The middle of a pot's foot, for the block it stands in and the side of it it stands against. */
    public static Vec3 foot(BlockPos pos, Direction against)
    {
        return Vec3.atCenterOf(pos).add(against.getUnitVec3().scale(0.5));
    }

    /** A point over a pot's soil, as high as it would be in its habit's own block. */
    static Vec3 over(BlockPos pos, Direction against, Allele habit, double height)
    {
        return foot(pos, against).add(against.getOpposite().getUnitVec3().scale(SOIL + scale(habit) * height));
    }

    /** Each stands turned its own way, by quarters so its pot keeps to the blocks round it. */
    public static float turn(BlockPos pos)
    {
        return Math.floorMod(pos.getX() * 7 + pos.getY() * 5 + pos.getZ() * 3, 4) * 90;
    }

    /** The block a part is drawn as. */
    public static BlockState block(Part part, BlockState plant)
    {
        return switch (part)
        {
            case POT -> GlebeContent.GLEBE_POT_BLOCK.defaultBlockState();
            case TRUNK -> GlebeContent.GLEBE_TRUNK.defaultBlockState().setValue(GlebeTrunkBlock.TOP, true)
                    .setValue(GlebeCellBlock.FEED, plant.getValue(GlebeCellBlock.FEED));
            case PLANT -> plant;
        };
    }

    /**
     * Lays a pot's parts from the middle of its foot.
     *
     * @param rock degrees a blow has it leaning just now
     */
    public static void lay(PoseStack poseStack, Direction against, BlockState plant, boolean wilted, float turn, float rock, Placer placer)
    {
        poseStack.pushPose();
        // Its own up away from what it stands against
        if (against != Direction.DOWN)
            poseStack.rotate(against.getOpposite().getRotation());
        if (rock != 0)
            poseStack.rotate(Axis.ZP.rotationDegrees(rock));
        poseStack.rotate(Axis.YP.rotationDegrees(turn));

        poseStack.pushPose();
        poseStack.translate(-0.5, 0, -0.5);
        placer.put(poseStack, Part.POT);
        poseStack.popPose();

        var habit = habitOf(plant);
        boolean root = habit == Allele.ROOT;
        float scale = scale(habit);
        poseStack.translate(0, root ? 0 : SOIL, 0);
        if (wilted && !root)
        {
            poseStack.rotate(Axis.XP.rotationDegrees(LEAN));
            poseStack.scale(1, SAG, 1);
        }
        poseStack.scale(scale, scale, scale);
        if (habit == Allele.CREEPER)
        {
            // Drawn growing off a wall to its north, laid so that the wall is the soil
            poseStack.rotate(Axis.XP.rotationDegrees(-90));
            poseStack.translate(-0.5, -0.5, 0);
        }
        else
            poseStack.translate(-0.5, 0, -0.5);
        if (habit == Allele.CANOPY)
        {
            placer.put(poseStack, Part.TRUNK);
            poseStack.translate(0, 1, 0);
        }
        placer.put(poseStack, Part.PLANT);
        poseStack.popPose();
    }
}
