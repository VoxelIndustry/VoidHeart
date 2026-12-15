package net.voxelindustry.voidheart.common.invasion.keep;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class KeepBreachCodecTest
{
    private static final String OLD_KEEP = "{\"node\":7,\"x\":10,\"z\":-20,\"broke_at\":100,\"seed\":42}";

    @Test
    void readsManyOlderKeepsWithoutAGarrison()
    {
        for (int i = 0; i < 3; i++)
        {
            var keep = KeepBreach.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(OLD_KEEP)).getOrThrow();
            assertThat(keep.garrison()).isEmpty();
        }
    }

    @Test
    void keepsItsGarrisonThroughASave()
    {
        var keep = KeepBreach.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(OLD_KEEP)).getOrThrow();
        keep.setPost(2, 99);
        var json = KeepBreach.CODEC.encodeStart(JsonOps.INSTANCE, keep).getOrThrow();
        var loaded = KeepBreach.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
        assertThat(loaded.garrison()).hasSize(3);
        assertThat(loaded.garrison()[2]).isEqualTo(99);
    }
}
