package net.voxelindustry.voidheart.client.render.door;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class DoorGuiseTest
{
    @Test
    void front_runsFromNothing_toPastTheFarEnd_eachWay()
    {
        for (boolean in : new boolean[] { true, false })
        {
            int length = in ? DoorGuise.IN_TICKS : DoorGuise.OUT_TICKS;
            assertThat(DoorGuise.front(in, 0)).isZero();
            assertThat(DoorGuise.front(in, length)).isEqualTo(1);
            assertThat(DoorGuise.front(in, length * 3)).isEqualTo(1);
            float last = 0;
            for (float age = 0; age <= length; age += 0.5F)
            {
                assertThat(DoorGuise.front(in, age)).isGreaterThanOrEqualTo(last);
                last = DoorGuise.front(in, age);
            }
        }
    }

    @Test
    void turningIn_takesAboutASecondAndAHalf_andBackIsQuicker()
    {
        assertThat(DoorGuise.IN_TICKS).isBetween(20, 40);
        assertThat(DoorGuise.OUT_TICKS).isLessThan(DoorGuise.IN_TICKS);
    }
}
