package net.voxelindustry.voidheart.common.content.conquest.lens;

import com.mojang.serialization.JsonOps;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.voxelindustry.voidheart.common.content.conquest.war.Account;
import net.voxelindustry.voidheart.common.content.conquest.war.Hint;
import net.voxelindustry.voidheart.common.content.conquest.war.Lesson;
import net.voxelindustry.voidheart.common.content.conquest.war.Past;
import net.voxelindustry.voidheart.common.content.conquest.world.Land;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSize;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSpec;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.stream.LongStream;

import static org.assertj.core.api.Assertions.assertThat;

class AdriftTest
{
    private static final int SEEDS = 200;

    @BeforeAll
    static void bootstrap()
    {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        EssenceRegistry.bootstrap();
    }

    private static List<Adrift> handfuls()
    {
        return LongStream.range(0, SEEDS).mapToObj(AdriftTest::settled).toList();
    }

    private static Adrift settled(long seed)
    {
        var adrift = new Adrift(seed);
        adrift.settle(0);
        return adrift;
    }

    private static List<WorldSpec> worlds(Adrift adrift)
    {
        return adrift.worlds().stream().flatMap(Optional::stream).map(Adrift.Drifting::world).toList();
    }

    private static int numberAt(Adrift adrift, int place)
    {
        return adrift.worlds().get(place).orElseThrow().number();
    }

    @Test
    void fiveUnlikeWorldsHangFromTheStartWeakAndStrongTogether()
    {
        for (var adrift : handfuls())
        {
            var worlds = worlds(adrift);
            assertThat(worlds).hasSize(Adrift.WORLDS);
            assertThat(worlds.stream().map(WorldSpec::land)).doesNotHaveDuplicates();
            assertThat(worlds.stream().map(WorldSpec::size)).contains(WorldSize.SMALL, WorldSize.MIDDLING).doesNotContain(WorldSize.GRAND);
            for (var world : worlds)
                assertThat(worlds.stream().filter(other -> other.people() == world.people()).count()).isLessThanOrEqualTo(2);
        }
    }

    @Test
    void aWorldLetGoLeavesItsPlaceEmptyTenMinutes()
    {
        var adrift = settled(3);
        int gone = numberAt(adrift, 2);
        assertThat(adrift.letGo(gone, 100)).isTrue();
        assertThat(adrift.letGo(gone, 100)).isFalse();
        assertThat(adrift.worlds().get(2)).isEmpty();
        assertThat(adrift.settle(100 + Adrift.ARRIVAL_TICKS - 1)).isFalse();
        assertThat(adrift.settle(100 + Adrift.ARRIVAL_TICKS)).isTrue();
        assertThat(numberAt(adrift, 2)).isGreaterThan(gone);
        assertThat(worlds(adrift)).hasSize(Adrift.WORLDS);
    }

    @Test
    void aWholeCallDrawsItsLandOnceAndHalfOfOneDrawsNothing()
    {
        for (var adrift : handfuls())
        {
            assertThat(adrift.pour(EssenceRegistry.STILLNESS, 2 * Adrift.CALL, 0)).isEqualTo(Adrift.CALL);
            assertThat(adrift.called()).isEqualTo(1);
            adrift.letGo(numberAt(adrift, 0), 0);
            adrift.settle(Adrift.ARRIVAL_TICKS);
            assertThat(adrift.worlds().get(0).orElseThrow().world().land()).isEqualTo(Land.FROZEN);
            assertThat(adrift.called()).isZero();

            adrift.pour(EssenceRegistry.STILLNESS, Adrift.CALL / 2, Adrift.ARRIVAL_TICKS);
            adrift.letGo(numberAt(adrift, 1), Adrift.ARRIVAL_TICKS);
            adrift.settle(2 * Adrift.ARRIVAL_TICKS);
            assertThat(adrift.called()).isEqualTo(0.5F);
        }
    }

    @Test
    void oneEssenceIsPouredAtATimeUntilItIsLeftAlone()
    {
        var adrift = settled(1);
        assertThat(adrift.room(EssenceRegistry.VOID, 0)).isZero();
        adrift.pour(EssenceRegistry.FIERY, 1000, 0);
        assertThat(adrift.room(EssenceRegistry.FIERY, 0)).isEqualTo(Adrift.CALL - 1000);
        assertThat(adrift.pour(EssenceRegistry.STILLNESS, 1000, Adrift.CALL_LAPSES)).isZero();
        assertThat(adrift.pour(EssenceRegistry.STILLNESS, 1000, Adrift.CALL_LAPSES + 1)).isEqualTo(1000);
        assertThat(adrift.calling()).contains(EssenceRegistry.STILLNESS);

        adrift.pour(EssenceRegistry.STILLNESS, Adrift.CALL, Adrift.CALL_LAPSES + 1);
        assertThat(adrift.room(EssenceRegistry.FIERY, 100 * Adrift.CALL_LAPSES)).as("a whole call waits for its world").isZero();
    }

    @Test
    void grandWorldsOnlyComeToWhoeverConquered()
    {
        var sizes = new HashSet<WorldSize>();
        for (var adrift : handfuls())
        {
            adrift.setConquests(Adrift.GRAND_AFTER);
            adrift.letGo(numberAt(adrift, 0), 0);
            adrift.settle(Adrift.ARRIVAL_TICKS);
            sizes.add(adrift.worlds().get(0).orElseThrow().world().size());
        }
        assertThat(sizes).containsExactlyInAnyOrder(WorldSize.values());
    }

    @Test
    void whatIsSavedComesBackAndGoesOnTheSame()
    {
        var adrift = settled(8);
        adrift.setConquests(1);
        adrift.letGo(numberAt(adrift, 3), 50);
        var saved = Adrift.CODEC.encodeStart(JsonOps.INSTANCE, adrift).getOrThrow();
        var loaded = Adrift.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow();
        assertThat(loaded.worlds()).isEqualTo(adrift.worlds());
        assertThat(loaded.conquests()).isEqualTo(1);
        adrift.settle(50 + Adrift.ARRIVAL_TICKS);
        loaded.settle(50 + Adrift.ARRIVAL_TICKS);
        assertThat(loaded.worlds()).isEqualTo(adrift.worlds());
    }

    @Test
    void everyEssenceThatCallsNamesALandAndEveryLandIsCalledByOne()
    {
        var called = new HashSet<Land>();
        for (var essence : List.of(EssenceRegistry.FIERY, EssenceRegistry.STILLNESS, EssenceRegistry.SUFFERING, EssenceRegistry.OFFERING))
            called.addAll(Land.calledBy(essence));
        assertThat(called).containsExactlyInAnyOrder(Land.values());
    }

    @Test
    void aWorldThatThrewAnArmyBackStaysAndRemembers()
    {
        var adrift = settled(4);
        int number = numberAt(adrift, 2);
        var world = adrift.find(number).orElseThrow().world();
        var past = new Past(2, List.of(0.5, 0.0, 1.25)).told(Optional.of(new Account(Optional.empty(), List.of(Lesson.NETS), Optional.empty(), Optional.of(Hint.MIX))));
        adrift.throwBack(number, past);

        var read = Adrift.CODEC.parse(JsonOps.INSTANCE, Adrift.CODEC.encodeStart(JsonOps.INSTANCE, adrift).getOrThrow()).getOrThrow();
        assertThat(read.find(number).orElseThrow()).isEqualTo(new Adrift.Drifting(number, world, past));
        assertThat(read.worlds()).hasSize(Adrift.WORLDS);
    }
}
