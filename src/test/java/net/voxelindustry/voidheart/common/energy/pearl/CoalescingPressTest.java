package net.voxelindustry.voidheart.common.energy.pearl;

import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class CoalescingPressTest
{
    private static final Identifier FIERY     = Identifier.fromNamespaceAndPath("voidheart", "fiery");
    private static final Identifier STILLNESS = Identifier.fromNamespaceAndPath("voidheart", "stillness");

    @Test
    void press_takesOneEssenceAtATime()
    {
        var press = new CoalescingPress();
        assertThat(press.room(FIERY)).isEqualTo(CoalescingPress.AMOUNT);

        assertThat(press.press(FIERY, 300)).isEqualTo(300);
        assertThat(press.room(FIERY)).isEqualTo(CoalescingPress.AMOUNT - 300);
        assertThat(press.room(STILLNESS)).isZero();
        assertThat(press.press(STILLNESS, 300)).isZero();
    }

    @Test
    void press_stopsAtTheCoalescenceAndFinishesIt()
    {
        var press = new CoalescingPress();
        assertThat(press.press(FIERY, CoalescingPress.AMOUNT + 50)).isEqualTo(CoalescingPress.AMOUNT);
        assertThat(press.isFull()).isTrue();
        assertThat(press.room(FIERY)).isZero();

        assertThat(press.finish()).isEqualTo(FIERY);
        assertThat(press.pressed()).isZero();
        assertThat(press.room(STILLNESS)).isEqualTo(CoalescingPress.AMOUNT);
    }

    @Test
    void finish_beforeFull_thenKeepsWhatWasPressed()
    {
        var press = new CoalescingPress();
        press.press(FIERY, 500);

        assertThat(press.finish()).isNull();
        assertThat(press.pressed()).isEqualTo(500);
        assertThat(press.essence()).isEqualTo(FIERY);
    }

    @Test
    void save_thenLoadKeepsTheEssenceAndWhatWasPressed()
    {
        var press = new CoalescingPress();
        press.press(STILLNESS, 4200);

        var loaded = new CoalescingPress();
        loaded.load(press.save());

        assertThat(loaded.essence()).isEqualTo(STILLNESS);
        assertThat(loaded.pressed()).isEqualTo(4200);
        assertThat(loaded.share()).isEqualTo(4200 / (float) CoalescingPress.AMOUNT);
    }
}
