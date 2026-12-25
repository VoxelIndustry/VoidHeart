package net.voxelindustry.voidheart.common.content.abomination.organ;

import net.voxelindustry.voidheart.common.content.abomination.FrameForm;
import net.voxelindustry.voidheart.common.content.abomination.organ.OrganHymn.Note;
import net.voxelindustry.voidheart.common.content.abomination.organ.OrganHymn.Voice;
import net.voxelindustry.voidheart.common.content.abomination.organ.OrganScore.Part;
import net.voxelindustry.voidheart.common.content.abomination.organ.OrganScore.Span;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OrganScoreTest
{
    private static final int TOTAL = 1200;

    @Test
    void hymn_givenEachFormOrNone_thenItsPieceOrTheSeededHymn()
    {
        for (int tick = 0; tick < TOTAL; tick++)
        {
            assertThat(OrganHymn.at(tick, TOTAL, 7, 3, FrameForm.FLESH)).isEqualTo(OrganScores.get(net.minecraft.resources.Identifier.fromNamespaceAndPath("voidheart", "flesh")).at(tick, TOTAL, 3));
            assertThat(OrganHymn.at(tick, TOTAL, 7, 3, FrameForm.EARTH)).isEqualTo(OrganScores.get(net.minecraft.resources.Identifier.fromNamespaceAndPath("voidheart", "earth")).at(tick, TOTAL, 3));
            assertThat(OrganHymn.at(tick, TOTAL, 7, 3, FrameForm.METAL)).isEqualTo(OrganScores.get(net.minecraft.resources.Identifier.fromNamespaceAndPath("voidheart", "metal")).at(tick, TOTAL, 3));
            assertThat(OrganHymn.at(tick, TOTAL, 7, 3, FrameForm.WRAITH)).isEqualTo(OrganScores.get(net.minecraft.resources.Identifier.fromNamespaceAndPath("voidheart", "wraith")).at(tick, TOTAL, 3));
            assertThat(OrganHymn.at(tick, TOTAL, 7, 3, null)).isEqualTo(OrganHymn.at(tick, TOTAL, 7, 3));
        }
    }

    @Test
    void midi_givenLilyPondPitches_thenMidiNotes()
    {
        assertThat(OrganScore.midi("c", "'")).isEqualTo(60);
        assertThat(OrganScore.midi("fis", "")).isEqualTo(54);
        assertThat(OrganScore.midi("bes", ",")).isEqualTo(46);
        assertThat(OrganScore.midi("ees", "''")).isEqualTo(75);
        assertThat(OrganScore.midi("aes", "")).isEqualTo(56);
    }

    @Test
    void score_givenAMisplacedBarLineOrShortLine_thenRefused()
    {
        var way = List.of(List.of(new Span(0, 32)));
        assertThatThrownBy(() -> new OrganScore(0, 32, 32, 1, List.of(new Part(Voice.FLUTE, 1, 0, "c'4 | c'2.")), way))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new OrganScore(0, 32, 32, 1, List.of(new Part(Voice.FLUTE, 1, 0, "c'2")), way))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new OrganScore(0, 32, 32, 1, List.of(new Part(Voice.FLUTE, 1, 0, "c'2 x2")), way))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new OrganScore(0, 24, 48, 1, List.of(new Part(Voice.FLUTE, 1, 0, "c'1 | c'2")), way))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void at_givenThreeFourBarsAndAHeldSpan_thenTheHoldStretchesTheLastNoteToTheEnd()
    {
        var score = new OrganScore(8, 24, 56, 1, List.of(new Part(Voice.FLUTE, 1, 0, "fis'4 | g'2. | a'2 b'4")),
                List.of(List.of(new Span(0, 33, 7))));
        var struck = new ArrayList<Integer>();
        for (int tick = 0; tick < 40; tick++)
            if (!score.at(tick, 40, 1).isEmpty())
                struck.add(tick);
        assertThat(struck).containsExactly(0, 8, 32);
        assertThat(score.at(32, 40, 1)).as("cut at the span's end, then held through its hold").containsExactly(new Note(Voice.FLUTE, 3, 8));
    }

    @Test
    void at_givenTiedNotes_thenTheKeyIsHeldThroughThemWithoutStrikingAgain()
    {
        var score = new OrganScore(0, 32, 64, 1, List.of(new Part(Voice.FLUTE, 1, 0, "fis'4 ~fis'8 ~fis'8 g'2 | r4 ~g'4 a'2")),
                List.of(List.of(new Span(0, 64))));
        assertThat(score.at(0, 64, 1)).containsExactly(new Note(Voice.FLUTE, 0, 16));
        assertThat(score.at(16, 64, 1)).containsExactly(new Note(Voice.FLUTE, 1, 16));
        assertThat(score.at(40, 64, 1)).as("a tie after a rest strikes nothing").isEmpty();
        assertThat(score.at(48, 64, 1)).containsExactly(new Note(Voice.FLUTE, 3, 16));
    }
}
