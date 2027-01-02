package net.voxelindustry.voidheart.client.sound.last;

import net.voxelindustry.voidheart.client.render.conquest.last.LastWay;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class HallTonesTest
{
    private static final int ROOT = 5, MIDDLE = 2;

    /** How loud each tick of it is, by its loudest sample. */
    private static List<Float> peaks(Tone tone, int hushAt)
    {
        var peaks = new ArrayList<Float>();
        var samples = new float[Tone.A_TICK];
        while (tone.renderTick(samples))
        {
            float peak = 0;
            for (float sample : samples)
                peak = Math.max(peak, Math.abs(sample));
            peaks.add(peak);
            if (peaks.size() == hushAt)
                tone.hush();
        }
        return peaks;
    }

    @Test
    void theChordComesOutOfNothingHoldsAndGoesWithTheLight()
    {
        var peaks = peaks(new HallChord(-LastWay.FALLS), -1);
        int shift = LastWay.FALLS;
        assertThat(peaks.getFirst()).isLessThan(0.02F);
        assertThat(peaks.stream().max(Float::compare).orElseThrow()).isBetween(0.25F, 0.95F);
        assertThat(peaks.get(shift + LastWay.SAYS)).isGreaterThan(0.2F);
        assertThat(peaks.getLast()).isLessThan(0.03F);
        assertThat(peaks.size()).isLessThan(shift + LastWay.ENDS + 120);
    }

    @Test
    void eachVoiceFallsSilentAsItsWindowGoesOutAndTheSeatsLast()
    {
        for (int voice = 0; voice < ROOT; voice++)
        {
            assertThat(HallChord.loud(voice, LastWay.SAID, 0)).isPositive();
            assertThat(HallChord.loud(voice, LastWay.DARKENS + 45, 0)).isZero();
        }
        assertThat(HallChord.loud(0, LastWay.DARKENS + 20, 0)).isZero();
        assertThat(HallChord.loud(MIDDLE, LastWay.DARKENS + 20, 0)).isPositive();
        assertThat(HallChord.loud(ROOT, LastWay.DARKENS + 45, 0)).isPositive();
        assertThat(HallChord.loud(ROOT, LastWay.ENDS, 0)).isZero();
    }

    @Test
    void theBellStrikesAtOnceAndRingsOutWithoutBreaking()
    {
        var peaks = peaks(new HallBell(), -1);
        assertThat(peaks.getFirst()).isBetween(0.1F, 0.97F);
        assertThat(peaks.stream().max(Float::compare).orElseThrow()).isLessThan(0.97F);
        assertThat(peaks.get(100)).isLessThan(peaks.getFirst() * 0.6F);
        assertThat(peaks.getLast()).isLessThan(0.01F);
    }

    @Test
    void hushedTheyAreGoneInNoTime()
    {
        for (var tone : List.of(new HallChord(0), new HallBell()))
            assertThat(peaks(tone, 30).size()).isLessThan(42);
    }
}
