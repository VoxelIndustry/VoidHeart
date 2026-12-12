package net.voxelindustry.voidheart.common.content.shores.pilgrim;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;

class VeilSpillTest
{
    @Test
    void harderBlowsSpillMorePoolsBetweenTheFewestAndTheMost()
    {
        assertThat(VeilSpill.pools(0)).isEqualTo(VeilSpill.FEWEST);
        assertThat(VeilSpill.pools(1)).isEqualTo(VeilSpill.FEWEST);
        assertThat(VeilSpill.pools(VeilSpill.HARM_PER_POOL)).isEqualTo(VeilSpill.FEWEST + 1);
        assertThat(VeilSpill.pools(1000)).isEqualTo(VeilSpill.MOST);
        int last = 0;
        for (float harm = 0; harm < 40; harm += 0.5F)
        {
            assertThat(VeilSpill.pools(harm)).isGreaterThanOrEqualTo(last);
            last = VeilSpill.pools(harm);
        }
    }

    @Test
    void poolsLieRoundTheWearerOnceEach()
    {
        var random = new Random(3);
        for (int round = 0; round < 500; round++)
        {
            int count = VeilSpill.FEWEST + random.nextInt(VeilSpill.MOST - VeilSpill.FEWEST + 1);
            var cells = VeilSpill.cells(random, count, null);
            assertThat(cells).hasSize(count);
            var seen = new HashSet<Integer>();
            for (var cell : cells)
            {
                assertThat(cell[0] * cell[0] + cell[1] * cell[1]).isLessThanOrEqualTo((int) (VeilSpill.REACH * VeilSpill.REACH));
                assertThat(seen.add(cell[0] * 100 + cell[1])).as("no two pools in one place").isTrue();
            }
        }
    }

    @Test
    void aNearFoeHasBloodSpilledUnderItAndAFarOneDoesNot()
    {
        var random = new Random(5);
        var near = VeilSpill.cells(random, 3, new int[] { 2, -1 });
        assertThat(near.getFirst()).containsExactly(2, -1);
        assertThat(near).hasSize(3);

        for (int round = 0; round < 200; round++)
        {
            var far = VeilSpill.cells(random, 3, new int[] { 6, 0 });
            assertThat(far).noneMatch(cell -> cell[0] == 6 && cell[1] == 0);
        }
    }
}
