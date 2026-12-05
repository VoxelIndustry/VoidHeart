package net.voxelindustry.voidheart.common.invasion;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class BreachInstanceTest
{
    @Test
    void aNodeBrokenAgainInTheSameTickIsAnotherBreach()
    {
        var first = Breach.broken(0, 10, 20, 500, 1234);
        var again = Breach.broken(0, 10, 20, 500, 5678);
        assertThat(Breach.holds(first, first.instance())).isTrue();
        assertThat(Breach.holds(again, first.instance())).as("a creature of the first breach after the node broke again in the same tick").isFalse();
        assertThat(Breach.holds(null, first.instance())).isFalse();
    }

    @Test
    void creaturesFromBeforeInstancesKeepAnyBreachOfTheirNode()
    {
        var breach = Breach.broken(0, 10, 20, 500, 1234);
        assertThat(Breach.holds(breach, Breach.ANY_BREAK)).isTrue();
        assertThat(Breach.broken(0, 0, 0, 0, Breach.ANY_BREAK).instance()).as("no breach takes the marker of none").isNotEqualTo(Breach.ANY_BREAK);
    }

    @Test
    void aBreachSavedBeforeInstancesGoesByWhenItBroke()
    {
        var saved = Breach.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE,
                com.google.gson.JsonParser.parseString("{\"node\":7,\"x\":1,\"z\":2,\"broke_at\":900}")).getOrThrow();
        assertThat(saved.instance()).isEqualTo(900);
        assertThat(Breach.holds(saved, 900)).as("a creature saved with when its breach broke").isTrue();
    }
}
