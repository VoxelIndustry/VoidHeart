package net.voxelindustry.voidheart.client.render.conquest.factory;

import net.voxelindustry.voidheart.client.render.conquest.factory.ArmWork.Arm;
import net.voxelindustry.voidheart.common.content.conquest.factory.Station;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ArmWorkTest
{
    private static ArmWork.Work work(int number)
    {
        return new ArmWork.Work(number, GraftingArmsRender.mould(number % 10), new Vector3f(-1, 2.5F, -0.3F), new Vector3f(0.4F, 2.5F, -0.2F), new Vector3f(number % 2 == 0 ? 0.5F : -0.5F, 2.4F, 0.2F),
                new Vector3f(-0.35F, 2.2F, 0.3F), new Vector3f(0.35F, 2.3F, 0.3F), 0.25F);
    }

    @Test
    void anArmsBonesKeepTheirLength()
    {
        for (var arm : Arm.values())
            for (int number = 0; number < 20; number++)
                for (int beat = 0; beat < Station.ARMS.beats(); beat++)
                {
                    var bent = arm.limb.elbowAndWrist(ArmWork.at(arm, work(number), beat));
                    assertThat(bent[0].distance(arm.limb.shoulder())).isCloseTo(arm.limb.upper(), org.assertj.core.data.Offset.offset(1e-3F));
                    assertThat(bent[1].distance(bent[0])).isCloseTo(arm.limb.lower(), org.assertj.core.data.Offset.offset(1e-3F));
                }
    }

    @Test
    void everyHandGetsWhereItReaches()
    {
        for (var arm : Arm.values())
            for (int number = 0; number < 20; number++)
                for (int beat = 0; beat < Station.ARMS.beats(); beat++)
                {
                    var reach = ArmWork.at(arm, work(number), beat);
                    var wrist = arm.limb.elbowAndWrist(reach)[1];
                    var tips = new Vector3f(reach.way()).mul(Limb.HAND).add(wrist);
                    assertThat(tips.distance(reach.at())).as("%s, beat %d, body %d", arm, beat, number).isLessThan(0.08F);
                }
    }

    @Test
    void theArmsStartAndEndAPartAtRestAndOneOfTheFrontOnesSews()
    {
        for (var arm : Arm.values())
        {
            assertThat(ArmWork.at(arm, work(3), 0)).isSameAs(arm.rest);
            assertThat(ArmWork.at(arm, work(3), Station.ARMS.beats() - 1)).isSameAs(arm.rest);
        }
        assertThat(ArmWork.sews(work(2))).isEqualTo(Arm.EAST);
        assertThat(ArmWork.sews(work(3))).isEqualTo(Arm.WEST);
    }

    @Test
    void thePartIsInTheFingersUntilItIsOnTheBody()
    {
        for (int beat = 0; beat < Station.ARMS.beats(); beat++)
            for (float since = 0; since < 20; since += 0.5F)
                assertThat(ArmWork.carried(beat, since) && ArmWork.set(beat, since)).isFalse();
        assertThat(ArmWork.set(ArmWork.SET, 19)).isTrue();
        assertThat(ArmWork.carried(ArmWork.PULL, 19)).isTrue();
        assertThat(ArmWork.carried(ArmWork.SET, 0)).isTrue();
    }
}
