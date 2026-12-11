package net.voxelindustry.voidheart.common.content.abomination.organ;

import net.voxelindustry.voidheart.common.content.abomination.organ.OrganScore.Part;
import net.voxelindustry.voidheart.common.content.abomination.organ.OrganScore.Span;

import java.util.List;

import static net.voxelindustry.voidheart.common.content.abomination.organ.OrganHymn.Voice.BASS;
import static net.voxelindustry.voidheart.common.content.abomination.organ.OrganHymn.Voice.FLUTE;
import static net.voxelindustry.voidheart.common.content.abomination.organ.OrganHymn.Voice.PEDAL;

/**
 * The Earth frames' hymn: the opening of J. S. Bach's Passacaglia in C minor, BWV 582, its theme alone in the pedal and then its first five
 * variations over it, as the C. F. Peters edition prints it, read from the Mutopia Project's public domain engraving. The pedal grinds the same eight
 * bars under every variation.
 * <p>
 * Played in F sharp minor, the pedal a tritone down and the hands a tritone up, as {@link AdamsFall} is. The soprano's two low Bs at the second
 * variation's cadence fall under the flute, so the bass voice takes them, and the flute takes the alto's highest notes in the fourth and fifth. One
 * rank plays the soprano and the pedal, a second adds the tenor and the lower voice, and a third the alto. A Small frame plays the fourth and fifth
 * variations, a Medium the second to the fifth, a Large the theme and all five, each closing on the fifth's cadence chord and holding it a bar, at
 * about 96 quarters a minute.
 */
final class Passacaglia
{
    private static final int    PICKUP          = 8;
    private static final int    BAR             = 24;
    private static final int    STATEMENT       = 8 * BAR;
    private static final int    CADENCE_RING    = 16;
    private static final int    LENGTH          = 6 * STATEMENT;
    private static final int    CLOSE           = LENGTH - CADENCE_RING + 1;
    private static final int    FOURTH_PICKUP   = 4 * STATEMENT - CADENCE_RING + 1;
    private static final int    CLOSE_HOLD      = BAR - 1;
    private static final double TICKS_A_QUARTER = 12.5;

    private static final String SOPRANO = """
            r4 |
            r2.*7 |
            r2 r8 c''8 |
            ~c''8. d''16 b'4 r8 ees''8 |
            ~ees''8. f''16 d''4 r8 d''8 |
            ~d''8. ees''16 c''4 r8 c''8 |
            ~c''8. d''16 b'4 r8 aes''8 |
            ~aes''8. bes''16 g''4 r8 f''8 |
            ~f''8. g''16 ees''4 r8 ees''8 |
            ~ees''8. f''16 d''4 r8 d''8 |
            ~d''8. ees''16 c''4 r8 c''8 |
            ~c''8. d''16 b'4 r8 bes'8 |
            ~bes'8. c''16 aes'4 r8 g'8 |
            ~g'8. aes'16 f'4 r8 aes'8 |
            ~aes'8 g'8 g'4 r8 f'8 |
            ~f'8. g'16 ees'4 r8 d'8 |
            ~d'8. ees'16 c'4 r8 c'8 |
            ~c'8. d'16 r2 |
            c'8 g'8 c''8 d''8 ees''8 f''8 |
            d''2 g''4 |
            ~g''4 f''4 ees''4 |
            ~ees''8 g''8 f''8 ees''8 d''8 c''8 |
            b'4 r4. aes''8 |
            g''8 f''8 ees''4 r8 aes''8 |
            g''8 f''8 ees''4 r8 aes''8 |
            g''8 f''8 ees''8 d''8 c''8 b'8 |
            c''4 r4. g'16 a'16 |
            b'8 b'16 c''16 d''8 c''16 d''16 ees''4 |
            ~ees''4. d''16 c''16 b'4 |
            r8 c''16 d''16 ees''8 f''16 g''16 aes''8 d''16 c''16 |
            b'4 r8 g''16 a''16 b''8 a''16 b''16 |
            c'''8 g''16 f''16 g''8 ees''8 d''8 c''16 d''16 |
            ees''8 c''16 b'16 c''8 g'8 aes'8 aes''8 |
            g''8 c''16 b'16 c''8 ees'16 d'16 d'8. c'16 |
            c'8 g''16 g'16 c''8 d''16 ees''16 ees''4 |
            d''8 r4 d''16 b'16 ees''4 |
            ~ees''8 ees''16 c''16 f''4 ~f''8 ees''16 g''16 |
            c''8 c'''16 c''16 f''8 g''16 aes''16 aes''8. g''32 aes''32 |
            g''8 d''16 d'16 g'8 a'16 b'16 b'4 |
            c''8 g''16 g'16 c''8 d''8 ees''8 d''16 f''16 |
            ees''8 c'''16 c''16 f''8 g''8 aes''8 f''8 |
            ~f''8 g''16 d''16 ees''8. f''16 d''8. ees''16 |
            c''4 r4
            """;

    /** The soprano's two Bs below the flute. */
    private static final String SOPRANO_LOW = """
            r4 |
            r2.*22 |
            r4 b4. b8 |
            r2.*24 |
            r2
            """;

    private static final String ALTO = """
            r4 |
            r2.*7 |
            r2 r8 g'8 |
            ~g'4 g'4 r8 c''8 |
            ~c''4 aes'4 r8 g'8 |
            ~g'8 f'8 ~f'4 r8 aes'8 |
            ~aes'4 g'4 r8 b'8 |
            ~b'4 c''4 r8 aes'8 |
            ~aes'4 g'4 r8 aes'8 |
            ~aes'8 g'8 f'4 r8 f'8 |
            ~f'8. g'16 ees'4 r8 g'8 |
            ~g'4 g'4 r8 g'8 |
            ~g'4 f'4 r8 ees'8 |
            ~ees'4 d'4 r8 ees'8 |
            ~ees'4 d'4 r8 b8 |
            ~b4 c'4 r8 aes8 |
            ~aes8 g8 ~g4 r8 aes8 |
            ~aes4. aes8 g8. f16 |
            ees4 r2 |
            r8 d'8 g'8 aes'8 bes'8 c''8 |
            aes'4. aes'8 g'8 f'8 |
            ees'8 c'8 f'8 g'8 aes'4 |
            ~aes'8 aes'8 g'8 c''8 b'4 |
            c''4. aes'8 g'8 f'8 |
            ees'8 d'8 c'2 |
            ~c'8 b8 c'8 d'8 ees'8 f'8 |
            ees'4 r8 c'16 d'16 ees'8 ees'16 f'16 |
            g'2 ~g'8 f'16 g'16 |
            aes'2 ~aes'8 g'16 f'16 |
            ees'4. d'16 ees'16 f'8 aes'8 |
            g'8 g'16 a'16 b'8 b'16 c''16 r4 |
            c''8 r4 c''8 g'4 |
            ~g'4 r8 ees'16 d'16 ees'8 c'16 b16 |
            c'8 ees'16 d'16 ees'8 c'8 c'8 b8 |
            c'4 r4. g'16 fis'16 |
            g'8 r16 d'16 g'4 r8 g'16 ees'16 |
            aes'4 ~aes'8 f'8 g'4 |
            ees'4 r2 |
            b'4 r4. g'16 f'16 |
            g'4 r4. g'8 |
            g'4 r4. r16 a'16 |
            b'4 r8 c''16 a'16 b'4 |
            c''4 r4
            """;

    /** The alto's notes over the bass voice. */
    private static final String ALTO_HIGH = """
            r4 |
            r2.*35 |
            r2 d''4 |
            r8 ees''16 d''16 ees''8 r4. |
            r2.*3 |
            r8 d''16 r2 r16 |
            r2. |
            r2 r8 d''16 f''16 |
            r2.*2 |
            r2 r8 d''16 r16 |
            r2. |
            r2
            """;

    private static final String TENOR = """
            r4 |
            r2.*7 |
            r2 r8 ees'8 |
            ~ees'8 d'8 ~d'4 r8 g'8 |
            ~g'8 f'8 ~f'4 r8 b8 |
            ~b4 c'4 r8 ees'8 |
            ~ees'8 d'8 ~d'4 r8 f'8 |
            ~f'8 ees'8 ~ees'4 r8 d'8 |
            ~d'8 c'8 ~c'4 r8 c'8 |
            ~c'4 ~c'8. d'16 b4 |
            c'8 g8 ~g4 r8 ees'8 |
            ~ees'8 d'8 ~d'4 r8 des'8 |
            ~des'8 c'8 ~c'4 r8 b8 |
            ~b8 c'8 ~c'4 r8 c'8 |
            ~c'8. d'16 b4 r8 aes8 |
            ~aes8 g8 ~g4 r8 f8 |
            ~f4 ees4 r8 ees8 |
            ~ees8 d8 ~d8 f8 ees8. d16 |
            ees4 r2 |
            r2.*6 |
            r8 aes'8 g'8 f'8 ees'8 d'8 |
            c'4 r2 |
            r2.*15 |
            r2
            """;

    private static final String BASS_LINE = """
            r4 |
            r2.*23 |
            r4. g8 c'8 d'8 |
            b4. c'8 des'8 ees'8 |
            c'8 f'8 d'8 c'8 b4 |
            c'8 bes8 aes8 c'8 f'8 ees'8 |
            d'4. ees'8 f'4 |
            ees'8 f'8 g'4 d'4 |
            r8 aes8 g8 f8 ees8 d8 |
            ees8 f8 g8 aes8 g4 |
            ~g8 c16 d16 ees8 ees16 f16 g8 c'8 |
            d'8 g16 a16 b8 a16 b16 c'4 |
            ~c'8 d'16 ees'16 f'8 f'16 ees'16 d'4 |
            c'4 r4. f'16 ees'16 |
            d'8 b16 c'16 d'8 d'16 ees'16 f'4 |
            g'4 r8 g'16 f'16 g'8 g8 |
            c'8 ees'16 d'16 ees'8 c'16 b16 c'8 ees16 d16 |
            ees4 r8 g16 f16 g8 d8 |
            ees4 r8 g'16 g16 c'4 |
            b4 r8 b16 g16 c'4 |
            ~c'4 r8 d'16 a16 b4 |
            c'4 r8 c''16 c'16 f'4 |
            d'4 r8 d'16 d16 g8 d'8 |
            c'4 r8 g'16 g16 c'8 b16 d'16 |
            c'4 r8 c''16 c'16 f'8. ees'16 |
            d'4 r4. g'16 d'16 |
            ees'16 r4. r16
            """;

    private static final String PEDAL_LINE = """
            c4 |
            g2 ees4 |
            f2 g4 |
            aes2 f4 |
            g2 d4 |
            ees2 b,4 |
            c2 f,4 |
            g,2. |
            c,2 c4 |
            g2 ees4 |
            f2 g4 |
            aes2 f4 |
            g2 d4 |
            ees2 b,4 |
            c2 f,4 |
            g,2. |
            c,2 c4 |
            g2 ees4 |
            f2 g4 |
            aes2 f4 |
            g2 d4 |
            ees2 b,4 |
            c2 f,4 |
            g,2. |
            c,2 c4 |
            g2 ees4 |
            f2 g4 |
            aes2 f4 |
            g2 d4 |
            ees2 b,4 |
            c2 f,4 |
            g,2. |
            c,2 c4 |
            g2 ees4 |
            f2 g4 |
            aes2 f4 |
            g2 d4 |
            ees2 b,4 |
            c2 f,4 |
            g,2. |
            c,2 r8 c'16 c16 |
            g4 r4. ees16 c16 |
            f4 r4. g16 ees16 |
            aes4 r4. f16 d16 |
            g4 r4. g16 d16 |
            ees4 r4. g16 b,16 |
            c4 r4. f16 f,16 |
            g,2. |
            c,2
            """;

    static final OrganScore SCORE = new OrganScore(PICKUP, BAR, LENGTH, TICKS_A_QUARTER / (OrganScore.WHOLE / 4),
            List.of(new Part(FLUTE, 1, 6, SOPRANO), new Part(BASS, 1, 6, SOPRANO_LOW), new Part(BASS, 3, 6, ALTO), new Part(FLUTE, 3, 6, ALTO_HIGH),
                    new Part(BASS, 2, 6, TENOR), new Part(BASS, 2, 6, BASS_LINE), new Part(PEDAL, 1, -6, PEDAL_LINE)),
            List.of(List.of(new Span(FOURTH_PICKUP, CLOSE, CLOSE_HOLD)),
                    List.of(new Span(2 * STATEMENT, CLOSE, CLOSE_HOLD)),
                    List.of(new Span(0, CLOSE, CLOSE_HOLD))));

    private Passacaglia()
    {
    }
}
