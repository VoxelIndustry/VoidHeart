package net.voxelindustry.voidheart.client.body.shedskin;

import org.assertj.core.data.Offset;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class HuskSlumpTest
{
    private static final Offset<Float> NEAR = Offset.offset(0.01F);

    @Test
    void startsAsItsOwnerStands()
    {
        var slump = HuskSlump.of(0, 0, 0, 0);
        at(slump.body(), 0, 0, 0);
        at(slump.head(), 0, 0, 0);
        at(slump.rightArm(), -5, 2, 0);
        at(slump.leftArm(), 5, 2, 0);
        at(slump.rightLeg(), -1.9F, 12, 0);
        at(slump.leftLeg(), 1.9F, 12, 0);
    }

    private static void at(HuskSlump.Joint joint, float x, float y, float z)
    {
        assertThat(joint.x()).isCloseTo(x, NEAR);
        assertThat(joint.y()).isCloseTo(y, NEAR);
        assertThat(joint.z()).isCloseTo(z, NEAR);
        assertThat(joint.xRot()).isCloseTo(0, NEAR);
    }

    @Test
    void keepsItsSolesOnTheGround()
    {
        for (float torn = 0; torn <= 1; torn += 0.25F)
            for (float fallen = 0; fallen <= 1; fallen += 0.25F)
                for (var leg : new HuskSlump.Joint[]{HuskSlump.of(1, torn, 0, fallen).rightLeg(), HuskSlump.of(1, torn, 0, fallen).leftLeg()})
                    assertThat(leg.y() + HuskSlump.LEG * (float) Math.cos(leg.xRot())).isCloseTo(HuskSlump.GROUND, NEAR);
    }

    @Test
    void hangsLowerTheMoreOfItIsGone()
    {
        HuskSlump before = null;
        for (float torn = 0; torn <= 1; torn += 0.2F)
        {
            var slump = HuskSlump.of(1, torn, 0, 0);
            if (before != null)
            {
                assertThat(slump.head().y()).isGreaterThan(before.head().y());
                assertThat(slump.head().xRot()).isGreaterThan(before.head().xRot());
            }
            assertThat(slump.head().y()).as("still on its feet").isLessThan(6);
            before = slump;
        }
    }

    @Test
    void foldsOverItsLegsAndNotIntoTheGround()
    {
        var heap = HuskSlump.of(1, 1, 0, 1);
        assertThat(heap.head().y()).isBetween(16F, HuskSlump.GROUND);
        assertThat(heap.body().xRot()).isGreaterThan(1.3F);
    }
}
