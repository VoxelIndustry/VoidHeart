package net.voxelindustry.voidheart.common.content.research;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class OfferingTest
{
    private static final Identifier KERNEL = Identifier.fromNamespaceAndPath("voidheart", "kernel");
    private static final Identifier CLOTH  = Identifier.fromNamespaceAndPath("voidheart", "cloth");

    @Test
    void lacking_namesWhatIsStillMissing()
    {
        var offerings = List.of(new Offering(KERNEL, 3), new Offering(CLOTH, 1));
        var held = Map.of(KERNEL, 1);

        assertThat(Offering.lacking(offerings, item -> held.getOrDefault(item, 0))).containsExactly(new Offering(KERNEL, 2), new Offering(CLOTH, 1));
    }

    @Test
    void lacking_isEmptyOnceEverythingIsCarried()
    {
        var offerings = List.of(new Offering(KERNEL, 3));

        assertThat(Offering.lacking(offerings, item -> 5)).isEmpty();
        assertThat(Offering.lacking(List.of(), item -> 0)).isEmpty();
    }

    @Test
    void research_readsItsOfferings()
    {
        var json = JsonParser.parseString("""
                {
                  "tier": 4,
                  "constellation": "travel",
                  "icon": "minecraft:stone",
                  "insight_cost": 80,
                  "knowledge_cost": 40000,
                  "knowledge_per_second": 5,
                  "offerings": [ { "item": "voidheart:kernel", "count": 3 }, { "item": "voidheart:cloth" } ]
                }
                """);

        var research = Research.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();

        assertThat(research.offerings()).containsExactly(new Offering(KERNEL, 3), new Offering(CLOTH, 1));
        // What the codec builds keeps them through every other part it sets
        assertThat(research.teaching(List.of()).offerings()).hasSize(2);
    }

    @Test
    void research_refusesAnItemOfferedTwice()
    {
        var json = JsonParser.parseString("""
                {
                  "tier": 4,
                  "constellation": "travel",
                  "icon": "minecraft:stone",
                  "insight_cost": 80,
                  "knowledge_cost": 40000,
                  "knowledge_per_second": 5,
                  "offerings": [ { "item": "voidheart:kernel", "count": 3 }, { "item": "voidheart:cloth" }, { "item": "voidheart:kernel", "count": 3 } ]
                }
                """);

        assertThat(Research.CODEC.parse(JsonOps.INSTANCE, json).error()).isPresent();
    }

    @Test
    void research_asksNoOfferingByDefault()
    {
        var json = JsonParser.parseString("""
                { "tier": 3, "constellation": "travel", "icon": "minecraft:stone", "insight_cost": 30, "knowledge_cost": 3000, "knowledge_per_second": 2 }
                """);

        assertThat(Research.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow().offerings()).isEmpty();
    }
}
