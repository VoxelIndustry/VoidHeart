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
        orders.sent(FIRST, false);
        orders.sent(FIRST, false);
        orders.sent(SECOND, false);
        assertThat(orders.feeding()).isEqualTo(3);
        assertThat(orders.feeding(FIRST)).isEqualTo(2);

        orders.answered(FIRST, false);
        assertThat(orders.feeding()).as("one answer settles one of a handful").isEqualTo(2);
        assertThat(orders.feeding(FIRST)).isEqualTo(1);
    }

    @Test
    void withdrawing_isKeptApartFromFeeding()
    {
        var orders = new AstraOrders();
        orders.sent(FIRST, true);
        assertThat(orders.feeding()).isZero();
        assertThat(orders.withdrawing(FIRST)).isEqualTo(1);
        orders.answered(FIRST, false);
        assertThat(orders.withdrawing(FIRST)).isEqualTo(1);
        orders.answered(FIRST, true);
        assertThat(orders.withdrawing(FIRST)).isZero();
    }

    @Test
    void answered_givenNothingSent_thenNothingIsOwed()
    {
        var orders = new AstraOrders();
        orders.answered(FIRST, false);
        assertThat(orders.feeding()).isZero();
        orders.sent(FIRST, false);
        assertThat(orders.feeding()).isEqualTo(1);
    }
}
