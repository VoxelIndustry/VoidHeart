package net.voxelindustry.voidheart.common.invasion.overgrowth;

import com.mojang.serialization.JsonOps;
import net.minecraft.core.BlockPos;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.HeadSeed;
import net.voxelindustry.voidheart.common.content.glebe.WildStock;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.SplittableRandom;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/** When a garden buds, what its bud leaves by when it is cut, and that one is saved whole. */
class BudSeedTest
{
    private static final List<Genome> GARDEN = List.of(WildStock.PLAIN.bent(Allele.TEEMING), WildStock.PLAIN.bent(Allele.SAP).bent(Allele.TEEMING));

    private static List<Allele> rare(Genome seed)
    {
        return Arrays.stream(HeadSeed.values()).map(head -> head.gene)
                .filter(gene -> seed.first()[gene.locus.ordinal()] == gene && seed.second()[gene.locus.ordinal()] == gene).toList();
    }

    @Test
    void theLongerItWasLeftTheRarerItsSeed()
    {
        var random = new SplittableRandom(5);
        int[][] left = { { 0, 1 }, { 11999, 1 }, { 12000, 2 }, { 22799, 2 }, { 22800, 3 }, { 24000, 3 } };
        for (var when : left)
            for (int i = 0; i < 200; i++)
                assertThat(rare(BudSeed.of(when[0], GARDEN, random)).size()).as("cut at " + when[0]).isGreaterThanOrEqualTo(when[1]);
        assertThat(BudSeed.genes(0)).isEqualTo(1);
        assertThat(BudSeed.genes(24000)).isEqualTo(3);
    }

    @Test
    void itGivesWhatTheGardenLacksAndNeverTeeming()
    {
        var random = new SplittableRandom(9);
        var met = new HashSet<Allele>();
        for (int i = 0; i < 2000; i++)
        {
            var seed = BudSeed.of(0, GARDEN, random);
            assertThat(seed.first()).doesNotContain(Allele.TEEMING);
            assertThat(seed.second()).doesNotContain(Allele.TEEMING);
            met.addAll(rare(seed).stream().filter(gene -> seed.expressed(gene.locus) == gene).toList());
        }
        assertThat(met).as("every other rare gene comes of it").containsAll(Arrays.stream(HeadSeed.values()).map(head -> head.gene).filter(gene -> gene != Allele.SAP).toList());
        // A garden with every rare gene still gets a seed
        var all = Arrays.stream(HeadSeed.values()).map(head -> WildStock.PLAIN.bent(head.gene)).toList();
        assertThat(rare(BudSeed.of(24000, all, random))).hasSizeGreaterThanOrEqualTo(3);
    }

    @Test
    void theOddsRiseWithTheSquareOfWhatIsRipe()
    {
        assertThat(TeemingRoll.chance(0)).isZero();
        assertThat(TeemingRoll.chance(60)).isZero();
        assertThat(TeemingRoll.chance(180)).isCloseTo(1 / 120D, within(1.0E-9));
        assertThat(TeemingRoll.chance(300)).isCloseTo(1 / 30D, within(1.0E-9));
        assertThat(TeemingRoll.chance(5000)).isEqualTo(TeemingRoll.chance(300));
    }

    @Test
    void aBudIsSavedWholeAndKeepsOthersOff()
    {
        var state = new OvergrowthState();
        var spot = new BlockPos(10, 64, -20);
        state.buds.add(new OvergrowthState.Bud(spot, 77, GARDEN, 15000, 12, false, 34.5F));
        var saved = OvergrowthState.CODEC.encodeStart(JsonOps.INSTANCE, state).getOrThrow();
        var again = OvergrowthState.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow();
        assertThat(again.buds).hasSize(1).first().satisfies(bud ->
        {
            assertThat(bud.spot).isEqualTo(spot);
            assertThat(bud.seed).isEqualTo(77);
            assertThat(bud.strains).isEqualTo(GARDEN);
            assertThat(bud.grown).isEqualTo(15000);
            assertThat(bud.fallen).isEqualTo(12);
            assertThat(bud.whole).isFalse();
            assertThat(bud.harm).isEqualTo(34.5F);
        });
        assertThat(again.roomAt(spot.east(255))).isFalse();
        assertThat(again.roomAt(spot.east(256))).isTrue();
    }
}
