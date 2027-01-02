package net.voxelindustry.voidheart.client.render.conquest.factory;

import net.voxelindustry.voidheart.client.render.conquest.factory.ArmouryWork.Arm;
import net.voxelindustry.voidheart.client.render.conquest.factory.ArmouryWork.Work;
import net.voxelindustry.voidheart.common.content.conquest.factory.Station;
import net.voxelindustry.voidheart.common.content.conquest.factory.StationStock;
import org.assertj.core.data.Offset;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ArmouryWorkTest
{
    private static final int BEATS = Station.ARMOURY.beats();

    /** Every weapon with every shield or none, on a line going either way. */
    private static List<Work> works()
    {
        var works = new ArrayList<Work>();
        for (int weapon = 0; weapon < StationStock.WEAPONS; weapon++)
            for (int shield = -1; shield < StationStock.SHIELDS; shield++)
                for (int way : new int[] { -1, 1 })
                    works.add(work(weapon, shield < 0 ? null : ArmouryRender.place(StationStock.WEAPONS + shield), way));
        return works;
    }

    private static Work work(int weapon, @Nullable Vector3f shield, int way)
    {
        return new Work(ArmouryRender.place(weapon), shield, new Vector3f(way * 0.5F, 1.75F, 0.1F), new Vector3f(way * -0.5F, 1.75F, 0.1F),
                new Vector3f(way * 0.3F, 2.2F, 0), new Vector3f(way * -0.3F, 2.2F, 0));
    }

    @Test
    void everyHandGetsWhereItReachesOnBonesThatKeepTheirLength()
    {
        for (var work : works())
            for (var arm : Arm.values())
                for (int beat = 0; beat < BEATS; beat++)
                {
                    var reach = ArmouryWork.at(arm, work, beat);
                    var bent = arm.limb.elbowAndWrist(reach);
                    assertThat(bent[0].distance(arm.limb.shoulder())).isCloseTo(arm.limb.upper(), Offset.offset(1e-3F));
                    assertThat(bent[1].distance(bent[0])).isCloseTo(arm.limb.lower(), Offset.offset(1e-3F));
                    assertThat(new Vector3f(reach.way()).mul(Limb.HAND).add(bent[1]).distance(reach.at())).as("%s, beat %d, %s", arm, beat, work).isLessThan(0.08F);
                    // Three blocks wide, with another station perhaps right beside it
                    assertThat(Math.abs(bent[0].x)).as("%s's elbow, beat %d", arm, beat).isLessThan(1.8F);
                }
    }

    @Test
    void bothArmsStartAndEndAtRest()
    {
        for (var work : works())
            for (var arm : Arm.values())
            {
                assertThat(ArmouryWork.at(arm, work, 0)).isSameAs(arm.rest);
                assertThat(ArmouryWork.at(arm, work, BEATS - 1)).isSameAs(arm.rest);
            }
    }

    @Test
    void theArmAtItsRightHandGivesTheWeaponAndTheOtherTheShield()
    {
        var work = work(2, ArmouryRender.place(StationStock.WEAPONS), 1);
        assertThat(work.right()).isEqualTo(Arm.EAST);
        assertThat(ArmouryWork.at(Arm.EAST, work, ArmouryWork.SET).at()).isEqualTo(work.rightHand());
        assertThat(ArmouryWork.at(Arm.WEST, work, ArmouryWork.SHIELD_AFTER + ArmouryWork.SET).at()).isEqualTo(work.leftHand());
        assertThat(work(2, null, -1).right()).isEqualTo(Arm.WEST);
    }

    @Test
    void aThingIsOnTheRackInTheFingersThenInTheHand()
    {
        for (boolean weapon : new boolean[] { true, false })
        {
            int gone = 0;
            for (int beat = 0; beat < BEATS; beat++)
                for (float since = 0; since < Beat.LENGTH; since += 0.5F)
                {
                    boolean carried = ArmouryWork.carried(weapon, beat, since), set = ArmouryWork.set(weapon, beat, since);
                    assertThat(carried && set).isFalse();
                    int now = set ? 2 : carried ? 1 : 0;
                    assertThat(now).as("beat %d, %s ticks in", beat, since).isBetween(gone, gone + 1);
                    gone = now;
                    if (set)
                        assertThat(ArmouryWork.turned(weapon, beat, since)).isEqualTo(1);
                }
            assertThat(gone).isEqualTo(2);
        }
    }
}
