package net.voxelindustry.voidheart.common.content.abomination.organ;

import net.voxelindustry.voidheart.common.content.abomination.organ.OrganScore.Part;
import net.voxelindustry.voidheart.common.content.abomination.organ.OrganScore.Span;

import java.util.List;

import static net.voxelindustry.voidheart.common.content.abomination.organ.OrganHymn.Voice.BASS;
import static net.voxelindustry.voidheart.common.content.abomination.organ.OrganHymn.Voice.FLUTE;
import static net.voxelindustry.voidheart.common.content.abomination.organ.OrganHymn.Voice.PEDAL;

/**
 * The Metal frames' hymn: Girolamo Frescobaldi's <i>Toccata cromaticha per l'elevatione</i>, from the 1635 <i>Fiori musicali</i>, played while the
 * host is raised, its four voices creeping by semitones over held notes. Its first thirty-two bars are written here, through the cadence on A that
 * closes its busiest stretch, read from the engraving in the DCML's <i>Fiori musicali</i> corpus, which follows the 1955 B&auml;renreiter edition.
 * <p>
 * Played a fifth up, the bass a fourth down so that it sounds an octave under the hands as in {@link AdamsFall}. The soprano's one note below the
 * flute falls to the bass voice. One rank plays the soprano and the bass, a second adds the tenor and a third the alto. A Small frame plays from the
 * twenty-first bar, a Medium from the cadence closing the tenth, and a Large all of it, each holding the closing A chord half a bar, at about 92 half
 * notes a minute.
 */
final class ToccataCromatica
{
    private static final int    BAR             = 2 * OrganScore.WHOLE;
    private static final int    TENTH_CADENCE   = 9 * BAR + BAR / 2;
    private static final int    TWENTY_FIRST    = 20 * BAR;
    private static final int    LENGTH          = 32 * BAR;
    private static final int    CLOSE_HOLD      = BAR / 2;
    private static final double TICKS_A_HALF    = 13;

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
            ~b'2 a'2 r1 |
            r1 r2 d'2 |
            fis'2 f'2 e'2. ees'4 |
            d'1 c'1 |
            r4 c'4 d'4 e'4 f'2. g'8 f'8 |
            e'2 a'1 g'2 |
            a'2 r4 d''2 c''4 c''2 |
            ~c''4 b'4 bes'2 a'1 |
            ~a'1 b'2 c''2 |
            ~c''2 b'2 c''2. b'4 |
            a'4 g'4 a'2 r2 a'2 |
            ~a'4 g'4 g'2. f'4 f'2 |
            e'1 r2 d''2 |
            ~d''4 c''4 c''2 b'1 |
            r2 a'2 cis''2 c''2 |
            b'2 bes'2 a'1 |
            g'1 a'2. b'4 |
            c''2 cis''1 b'4 a'4 |
            b'2 c''2 d''1 |
            ~d''2 c''4 b'4 a'4 g'4 a'2 |
            ~a'4 g'4 g'1 fis'2 |
            gis'4 a'2 gis'4 a'1
            """;

    /** The soprano's one note below the flute. */
    private static final String SOPRANO_LOW = """
            r1*28 |
            bes4 r1 r2. |
            r1*34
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
            ~e'2 e'2. d'4 d'2 |
            ~d'4 c'4 c'2 b2 bes2 |
            a2. b4 g2 a2 |
            fis2 g1 fis2 |
            g1 a1 |
            r1 r2 d'2 |
            fis'2 f'2 e'2 ees'2 |
            d'2. e'4 f'4 d'4 f'4 e'4 |
            d'4 c'4 d'1 c'2 |
            d'2 f'1 e'2 |
            ~e'2 d'2 e'1 |
            d'1 cis'2 d'2 |
            r2 a'2. g'4 g'2 |
            f'2 e'2 d'2 e'2 |
            cis'2 d'2 e'1 |
            r2 g'2. f'4 f'2 |
            ~f'2 e'1 d'2 |
            e'1 fis'1 |
            e'1 a'2 g'4 f'4 |
            e'2 ees'1 d'4 c'4 |
            b2 cis'2 d'1 |
            d'1 ~d'2 cis'2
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
            a2. e4 g2. f8 g8 |
            a4 e4 fis2 g1 |
            d1 r1 |
            r1*2 |
            r1 r2 a2 |
            cis'2 c'2 b2 bes2 |
            a2 d2 r1 |
            r1*2 |
            r2 a2. g4 g2 |
            ~g4 f4 f2 g1 |
            a1 ~a1 |
            r1 r2. a4 |
            cis'2 c'2 b2 bes2 |
            a1 b1 |
            a1 ~a2 g2 |
            ~g2 g2 a1 |
            d'2 c'1 a2 |
            ~a2 g2 a2 b2 |
            g2 a4 g4 fis2 g2 |
            g1 f1 |
            g2. a4 b2 a2 |
            b2 d2 fis2 e2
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
            cis2 c2 b,2 bes,2 |
            a,1 g,1 |
            r2 d2. c4 c2 |
            ~c4 b,4 bes,2 a,1 |
            g,1 d1 |
            r1*2 |
            r1*2 |
            r1 r2 d2 |
            fis2 f2 e2 ees2 |
            d1 c1 |
            f2 fis2 cis2 c2 |
            b,2 bes,2 a,1 |
            ~a,1 r1 |
            r2 a2. g4 g2 |
            ~g4 f4 f2 e1 |
            r2 g2 cis2 d2 |
            b,2 c2 f1 |
            e1 ~e2 d2 |
            ~d2 c1 b,2 |
            c1 f,2 f2 |
            ~f2 e2 d1 |
            b,1 a,1
            """;

    static final OrganScore SCORE = new OrganScore(0, BAR, LENGTH, TICKS_A_HALF / (OrganScore.WHOLE / 2),
            List.of(new Part(FLUTE, 1, 7, SOPRANO), new Part(BASS, 1, 7, SOPRANO_LOW), new Part(BASS, 3, 7, ALTO), new Part(BASS, 2, 7, TENOR),
                    new Part(PEDAL, 1, -5, BASS_LINE)),
            List.of(List.of(new Span(TWENTY_FIRST, LENGTH, CLOSE_HOLD)),
                    List.of(new Span(TENTH_CADENCE, LENGTH, CLOSE_HOLD)),
                    List.of(new Span(0, LENGTH, CLOSE_HOLD))));

    private ToccataCromatica()
    {
    }
}
