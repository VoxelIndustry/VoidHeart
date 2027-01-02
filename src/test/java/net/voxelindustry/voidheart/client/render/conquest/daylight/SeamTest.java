package net.voxelindustry.voidheart.client.render.conquest.daylight;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.voxelindustry.voidheart.common.content.conquest.daylight.Betterment;
import net.voxelindustry.voidheart.common.content.oculus.OculusFootprint;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class SeamTest
{
    private static OculusFootprint table(String... rows)
    {
        var blocks = new ArrayList<BlockPos>();
        for (int z = 0; z < rows.length; z++)
            for (int x = 0; x < rows[z].length(); x++)
                if (rows[z].charAt(x) == '#')
                    blocks.add(new BlockPos(x - 40, 64, z + 7));
        return OculusFootprint.of(blocks);
    }

    private static void runsOn(List<Seam.Edge> edges, int loops)
    {
        int broken = 0;
        for (int i = 0; i < edges.size(); i++)
        {
            var at = edges.get(i);
            var next = edges.get((i + 1) % edges.size());
            if (at.x() + at.way().getStepX() != next.x() || at.z() + at.way().getStepZ() != next.z())
                broken++;
        }
        assertThat(broken).as("places where one loop ends and another begins").isEqualTo(loops == 1 ? 0 : loops);
    }

    @Test
    void anOutlineGoesOnceRoundATable()
    {
        runsOn(Seam.outline(table("###", "###", "###")), 1);
        assertThat(Seam.outline(table("###", "###", "###"))).hasSize(12).doesNotHaveDuplicates();
        assertThat(Seam.outline(table("##", "#."))).hasSize(8);
        runsOn(Seam.outline(table("##", "#.")), 1);
        assertThat(Seam.outline(table("###", "#.#", "###"))).as("its hole too").hasSize(16);
        runsOn(Seam.outline(table("###", "#.#", "###")), 2);
    }

    @Test
    void oneGrooveOfATableIsLitAfterTheOther()
    {
        var seam = Seam.table(table("###", "###", "###"));
        assertThat(seam.runs()).as("on its sides alone, clear of the land over it").allMatch(run -> run.across().y == 1 && run.from().y < 5);
        int round = 12 * 16;
        assertThat(seam.length()).isEqualTo(2 * round);
        assertThat(seam.lit(Betterment.LENS, 0)).isZero();
        assertThat(seam.lit(Betterment.LENS, 4)).isCloseTo(round / 2F, within(0.01F));
        assertThat(seam.lit(Betterment.LENS, 8)).isCloseTo(round, within(0.01F));
        assertThat(seam.lit(Betterment.LENS, 16)).isCloseTo(round * 1.5F, within(0.01F));
        assertThat(seam.lit(Betterment.LENS, 24)).isCloseTo(round * 2, within(0.01F));
    }

    @Test
    void aWholeSeamIsLitWholeAndEachFirstlightLightsAsMuch()
    {
        for (var betterment : new Betterment[] { Betterment.DRUM, Betterment.PERCH })
        {
            var seam = betterment == Betterment.DRUM ? Seam.DRUM : Seam.PERCH;
            assertThat(seam.lit(betterment, betterment.whole())).isCloseTo(seam.length(), within(0.01F));
            assertThat(seam.lit(betterment, 1)).isCloseTo((float) seam.length() / betterment.whole(), within(0.01F));
        }
    }

    @Test
    void aCoresSocketsAreRungedOnEverySideItShows()
    {
        for (var inward : Direction.values())
        {
            var seam = Seam.core(inward);
            assertThat(seam.runs()).hasSize(16);
            assertThat(seam.length()).isEqualTo(44);
            for (var run : seam.runs())
            {
                var along = new Vector3f(run.along());
                assertThat(along.dot(run.across())).isZero();
                var middle = new Vector3f(run.from()).fma(run.pixels() / 2F, run.along()).fma(0.5F, run.across());
                assertThat(Math.max(Math.abs(middle.x), Math.max(Math.abs(middle.y), Math.abs(middle.z)))).as("on a face").isCloseTo(8.12F, within(0.01F));
                assertThat(Math.abs(middle.dot(inward.step()))).as("not on the way in").isLessThan(6.1F);
            }
        }
    }
}
