package net.voxelindustry.voidheart.common.content.abomination.organ;

import net.voxelindustry.voidheart.common.content.abomination.organ.OrganScore.Part;
import net.voxelindustry.voidheart.common.content.abomination.organ.OrganScore.Span;

import java.util.List;

import static net.voxelindustry.voidheart.common.content.abomination.organ.OrganHymn.Voice.BASS;
import static net.voxelindustry.voidheart.common.content.abomination.organ.OrganHymn.Voice.FLUTE;
import static net.voxelindustry.voidheart.common.content.abomination.organ.OrganHymn.Voice.PEDAL;

/**
 * The Metal frames' hymn: Girolamo Frescobaldi's <i>Toccata cromaticha per l'elevatione</i>, from the 1635 <i>Fiori musicali</i>, played while the
 * host is raised, its four voices creeping by semitones over held notes. Its first ten bars and its last sixteen are written here back to back, read
 * from the engraving in the DCML's <i>Fiori musicali</i> corpus, which follows the 1955 B&auml;renreiter edition.
 * <p>
 * Played a fifth up, the bass a fourth down so that it sounds an octave under the hands as in {@link AdamsFall}. One rank plays the soprano and the
 * bass, a second adds the tenor and a third the alto. A Small frame plays the first six bars, which close on an E chord, and the last two, a Medium
 * the first ten and the last six, and a Large the first ten and the last sixteen, each cut leading from an E chord as the toccata's own E chords
 * lead on, and its last chord held half a bar past its length for the fermata, at about 67 half notes a minute.
 */
final class ToccataCromatica
{
    private static final int    BAR          = 2 * OrganScore.WHOLE;
    private static final int    OPENING      = 6 * BAR;
    private static final int    FIRST_TEN    = 10 * BAR;
    private static final int    LENGTH       = FIRST_TEN + 16 * BAR;
    private static final int    LAST_SIX     = LENGTH - 6 * BAR;
    private static final int    LAST_TWO     = LENGTH - 2 * BAR;
    private static final int    FERMATA      = BAR / 2;
    private static final double TICKS_A_HALF = 18;

    private static final String SOPRANO = """
            b'1 ~b'1 |
            cis''1 d''1 |
            e''2 a'2 bes'2 a'4 g'4 |
            fis'2 g'1 fis'2 |
            f'2 e'1 d'2 |
            e'1 ~e'1 |
            e'2 a'2 cis''2 c''2 |
            b'2 bes'2 a'1 |
            r2 e''2. d''4 d''2 |
            ~d''4 c''4 c''2 b'1 |
            r1*2 |
            r1*2 |
            r1 b'1 |
            cis''2 c''2 gis'2 b'2 |
            ~b'4 a'8 g'8 a'1 gis'2 |
            ~gis'2 a'2 b'4 e''2 d''4 |
            cis''2 c''2 b'1 |
            r2 a'1 g'2 |
            fis'2 f'2 e'1 |
            ~e'1 r1 |
            r1 b'1 |
            cis''2 c''2 fis'2 b'2 |
            ~b'4 a'8 g'8 a'1 gis'2 |
            ~gis'2 a'2 b'1 |
            cis''2 c''2 b'1 |
            ~b'1 ~b'1
            """;

    private static final String ALTO = """
            g'1 ~g'2 fis'2 |
            gis'2 a'1 g'2 |
            ~g'2 f'2 e'1 |
            d'1 cis'4 e'2 d'4 |
            ~d'4 c'2 b4 c'2 b4 a4 |
            g2 c'2 b1 |
            cis'1 r2 a'2 |
            ~a'4 g'4 g'2. f'4 f'2 |
            e'1 g'2. d'4 |
            e'2. f'4 d'2 e'2 |
            a'2 e'2. f'4 g'2 |
            e'1 d'2 b2 |
            d'2 cis'2 d'2 e'2 |
            r2 e'2. d'8 c'8 d'2 |
            ~d'2 c'2 b1 |
            e'1 ~e'2 r2 |
            r1 e'1 |
            fis'2 f'2 cis'2 r4 e'4 |
            ~e'4 d'8 c'8 d'1 cis'2 |
            c'2 b4 a4 b4 c'4 d'2 |
            e'1 ~e'2 d'2 |
            e'2 e'1 d'2 |
            cis'2 c'2 b1 |
            e'1 ~e'1 |
            e'1 ~e'1 |
            ~e'1 ~e'1
            """;

    private static final String TENOR = """
            e'1 ~e'2 d'2 |
            e'2 fis'1 e'4 d'4 |
            cis'2 d'1 c'2 |
            ~c'2 b2 a1 |
            ~a2 g2 f1 |
            e2 a1 gis2 |
            a1 ~a1 |
            r1 r2 a2 |
            cis'2 c'2 b2 bes2 |
            ~bes2 a1 gis2 |
            cis'2 c'2 gis2 b2 |
            ~b4 a8 g8 a2. gis4 g2 |
            a1 b1 |
            a1 b1 |
            e'1 r2 b2 |
            cis'2 c'2 gis2 b2 |
            ~b4 a8 g8 a1 gis2 |
            a1 ~a1 |
            ~a1 ~a1 |
            a2 g2. a4 b2 |
            ~b2 a2 b1 |
            r1*2 |
            r1 r2 b2 |
            cis'2 c'2 gis2 b2 |
            ~b2 a1 gis4 fis4 |
            gis1 ~gis1
            """;

    private static final String BASS_LINE = """
            e1 b1 |
            ~b2 a2 b1 |
            a1 g2 a2 |
            d2 g,2 a,1 |
            a,1 ~a,2 b,2 |
            c2. d4 e1 |
            a,1 r1 |
            r1*2 |
            r1*2 |
            r1 r2 e2 |
            r1 e1 |
            cis2 c2 b,1 |
            fis2 a,4 a2 g8 fis8 gis2 |
            r2 a,2 e1 |
            e1 ~e1 |
            e1 ~e1 |
            ~e1 ~e1 |
            r1*2 |
            r1*2 |
            r2 e1 d2 |
            cis2 c2 gis2 b,2 |
            ~b,4 a,8 g,8 a,2 d1 |
            e1 ~e1 |
            e1 ~e1 |
            e1 ~e1 |
            ~e1 ~e1
            """;

    static final OrganScore SCORE = new OrganScore(0, BAR, LENGTH, TICKS_A_HALF / (OrganScore.WHOLE / 2),
            List.of(new Part(FLUTE, 1, 7, SOPRANO), new Part(BASS, 3, 7, ALTO), new Part(BASS, 2, 7, TENOR), new Part(PEDAL, 1, -5, BASS_LINE)),
            List.of(List.of(new Span(0, OPENING), new Span(LAST_TWO, LENGTH, FERMATA)),
                    List.of(new Span(0, FIRST_TEN), new Span(LAST_SIX, LENGTH, FERMATA)),
                    List.of(new Span(0, LENGTH, FERMATA))));

    private ToccataCromatica()
    {
    }
}
