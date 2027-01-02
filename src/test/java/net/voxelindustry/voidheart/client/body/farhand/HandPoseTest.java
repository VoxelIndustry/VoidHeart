package net.voxelindustry.voidheart.client.body.farhand;

import net.minecraft.core.Direction;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class HandPoseTest
{
    @Test
    void itsSpaceIsSquareAndNeverMirrored()
    {
        for (var out : Direction.values())
            for (var side : Direction.values())
            {
                if (side.getAxis() == out.getAxis())
                    continue;
                var touch = new Vector3f(out.getUnitVec3f()).mul(0.5F).add(new Vector3f(side.getUnitVec3f()).mul(0.5F));
                var pose = HandPose.touching(out, touch);
                assertThat(pose.turn().determinant()).as("%s %s", out, side).isCloseTo(1, within(1.0E-3F));
                var tip = pose.turn().transformPosition(new Vector3f(0, pose.length() + (float) Math.cos(pose.bend()) * HandPose.HAND, (float) Math.sin(pose.bend()) * HandPose.HAND));
                assertThat(tip.distance(pose.tip())).as("%s %s", out, side).isLessThan(1.0E-3F);
                assertThat(new Vector3f(pose.arm()).dot(out.getUnitVec3f())).as("%s %s stands out of its stain", out, side).isGreaterThan(0.5F);
            }
    }

    @Test
    void leansBackFromWhatItWorksWithSomethingInIt()
    {
        for (var out : Direction.values())
        {
            var side = out.getAxis().isVertical() ? Direction.NORTH : Direction.UP;
            var pose = HandPose.holding(out, new Vector3f(out.getUnitVec3f()).mul(0.5F).add(new Vector3f(side.getUnitVec3f()).mul(0.5F)));
            assertThat(new Vector3f(pose.arm()).dot(out.getUnitVec3f())).as("%s", out).isGreaterThan(0.85F);
            assertThat(new Vector3f(pose.arm()).dot(side.getUnitVec3f())).as("%s", out).isNegative();
            assertThat(new Vector3f(pose.forward()).dot(side.getUnitVec3f())).as("%s", out).isGreaterThan(0.85F);
            assertThat(pose.turn().determinant()).as("%s", out).isCloseTo(1, within(1.0E-3F));
        }
    }

    @Test
    void touchesWhatIsStraightAhead()
    {
        var pose = HandPose.touching(Direction.UP, new Vector3f(0, 0.9F, 0));
        assertThat(pose.bend()).isLessThan(0.05F);
        assertThat(pose.tip().distance(0, 0.9F, 0)).isLessThan(0.05F);
    }
}
