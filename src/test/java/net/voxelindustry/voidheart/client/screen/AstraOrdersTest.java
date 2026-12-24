package net.voxelindustry.voidheart.client.screen;

import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AstraOrdersTest
{
    private static final Identifier FIRST  = Identifier.fromNamespaceAndPath("voidheart", "first");
    private static final Identifier SECOND = Identifier.fromNamespaceAndPath("voidheart", "second");

    @Test
    void feeding_countsEveryAstraUntilEachIsAnswered()
    {
        var orders = new AstraOrders();
        orders.sent(FIRST, 1, false);
        orders.sent(FIRST, 1, false);
        orders.sent(SECOND, 1, false);
        assertThat(orders.feeding()).isEqualTo(3);
        assertThat(orders.feeding(FIRST)).isEqualTo(2);

        orders.answered(FIRST, 1, false);
        assertThat(orders.feeding()).as("one answer settles one press, not every press sent").isEqualTo(2);
        assertThat(orders.feeding(FIRST)).isEqualTo(1);
    }

    @Test
    void withdrawing_isKeptApartFromFeeding()
    {
        var orders = new AstraOrders();
        orders.sent(FIRST, 1, true);
        assertThat(orders.feeding()).isZero();
        assertThat(orders.withdrawing(FIRST)).isEqualTo(1);
        orders.answered(FIRST, 1, false);
        assertThat(orders.withdrawing(FIRST)).isEqualTo(1);
        orders.answered(FIRST, 1, true);
        assertThat(orders.withdrawing(FIRST)).isZero();
    }

    @Test
    void answered_givenNothingSent_thenNothingIsOwed()
    {
        var orders = new AstraOrders();
        orders.answered(FIRST, 1, false);
        assertThat(orders.feeding()).isZero();
        orders.sent(FIRST, 1, false);
        assertThat(orders.feeding()).isEqualTo(1);
    }

    @Test
    void answered_settlesEveryInsightOfItsPress()
    {
        var orders = new AstraOrders();
        orders.sent(FIRST, 60, false);
        orders.sent(FIRST, 10, false);
        orders.answered(FIRST, 60, false);
        assertThat(orders.feeding(FIRST)).isEqualTo(10);
        orders.answered(FIRST, 10, false);
        assertThat(orders.feeding()).isZero();
    }
}
