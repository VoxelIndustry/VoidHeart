package net.voxelindustry.voidheart.client.body;

import net.voxelindustry.voidheart.client.body.KeyHold.Press;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class KeyHoldTest
{
    private final KeyHold hold = new KeyHold();

    @Test
    void aShortPressIsATapOnceLetGo()
    {
        assertThat(hold.tick(true, true)).isEqualTo(Press.NONE);
        assertThat(hold.tick(false, true)).isEqualTo(Press.NONE);
        assertThat(hold.tick(false, false)).isEqualTo(Press.TAPPED);
        assertThat(hold.tick(false, false)).isEqualTo(Press.NONE);
    }

    @Test
    void aPressShorterThanATickIsStillATap()
    {
        assertThat(hold.tick(true, false)).isEqualTo(Press.TAPPED);
    }

    @Test
    void aLongPressIsHeldOnceAndNeverATap()
    {
        int held = 0;
        for (int tick = 0; tick < KeyHold.HELD_AFTER * 4; tick++)
            if (hold.tick(tick == 0, true) == Press.HELD)
                held++;
        assertThat(held).isEqualTo(1);
        assertThat(hold.tick(false, false)).isEqualTo(Press.NONE);
        hold.tick(true, true);
        assertThat(hold.tick(false, false)).isEqualTo(Press.TAPPED);
    }

    @Test
    void aForgottenPressDoesNothing()
    {
        hold.tick(true, true);
        hold.forget();
        assertThat(hold.tick(false, false)).isEqualTo(Press.NONE);
    }

    @Test
    void aKeyStillDownAfterBeingForgottenWaitsToBeLetGo()
    {
        hold.forget();
        for (int tick = 0; tick < KeyHold.HELD_AFTER * 2; tick++)
            assertThat(hold.tick(false, true)).isEqualTo(Press.NONE);
        assertThat(hold.tick(false, false)).isEqualTo(Press.NONE);
        assertThat(hold.tick(true, false)).isEqualTo(Press.TAPPED);
    }
}
