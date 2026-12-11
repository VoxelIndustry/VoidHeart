package net.voxelindustry.voidheart.common.content.abomination.organ;

import net.voxelindustry.voidheart.common.content.abomination.organ.OrganScore.Part;
import net.voxelindustry.voidheart.common.content.abomination.organ.OrganScore.Span;

import java.util.List;

import static net.voxelindustry.voidheart.common.content.abomination.organ.OrganHymn.Voice.BASS;
import static net.voxelindustry.voidheart.common.content.abomination.organ.OrganHymn.Voice.FLUTE;
import static net.voxelindustry.voidheart.common.content.abomination.organ.OrganHymn.Voice.PEDAL;

/**
 * The Flesh frames' hymn: J. S. Bach's chorale prelude <i>Durch Adams Fall ist ganz verderbt</i>, "Through Adam's fall all is corrupted", BWV 637, as
 * the 1893 Bach-Gesellschaft edition prints it, read from the Mutopia Project's engraving. The chorale sings over alto and tenor lines that writhe
 * chromatically, and the pedal falls by diminished sevenths, Adam's fall. Written in A minor, it plays in D sharp minor, the only key that fits the
 * pedal's two octaves into its voice, the pedal an octave under the hands as a 16' stop would sound. One rank plays the chorale and the pedal, a second
 * adds the tenor and a third the alto. A Small frame plays it once through without repeating its first part, a Medium with that part repeated and then
 * its Abgesang, the lines after it, again, and a Large with the repeat, once more without, and then the Abgesang a third time, all at about 96
 * quarters a minute.
 */
final class AdamsFall
{
    private static final int PICKUP        = 16;
    private static final int FIRST_PART    = 112;
    private static final int SECOND_ENDING = 144;
    private static final int ABGESANG      = 160;
    private static final int CLOSE_HOLD    = 8;
    private static final int LENGTH        = 424;
    private static final double TICKS_A_QUARTER = 12.5;

    private static final String SOPRANO = """
            r4 a'4 |
            a'4 a'4 g'4 a'4 |
            f'4 e'4 d'4 a'4 |
            c''4 d''4 a'4 b'4 |
            c''2 a'4 a'4 |
            c''2 a'4 c''4 |
            c''4 c''8. bes'16 a'4 f'8 g'8 |
            a'4 g'4 f'4 a'4 |
            a'4 a'4 g'4 a'4 |
            f'4 e'4 d'4 a'4 |
            a'4 g'4 a'4 b'4 |
            c''4 a'4 g'4 d''4 |
            e''4 d''4 a'4 c''4 |
            b'8 a'8 ~a'8 gis'8 a'4
            """;

    /** The soprano staff's second voice in the last bar. */
    private static final String SOPRANO_INNER = """
            r2 |
            r1*12 |
            r4 b'4 ~a'4
            """;

    private static final String ALTO = """
            r8 a'16 g'16 fis'16 e'16 f'8 |
            e'8 dis'16 e'16 fis'8 e'16 fis'16 g'8 cis'16 d'16 e'8 d'16 e'16 |
            f'16 cis'16 d'8 ~d'8 cis'8 d'8 a'16 g'16 fis'16 e'16 f'8 |
            e'8 f'8 ~f'16 d'16 gis'8 a'16 e'16 d'16 cis'16 d'16 b16 e'8 |
            ~e'16 d'16 e'16 f'16 g'8. g'16 ~g'16 bes'16 a'16 g'16 fis'16 e'16 f'16 g'16 |
            ~e'16 d'16 e'16 f'16 g'8. g'16 ~g'16 e'16 f'8 r8 r16 bes'16 |
            a'16 g'16 aes'8 g'4 ~g'16 g'16 f'16 e'16 d'4 |
            e'8 a16 b16 c'16 b16 cis'8 d'16 a16 a'16 g'16 fis'16 e'16 f'8 |
            e'8 dis'16 e'16 fis'8 e'16 fis'16 g'8 cis'16 d'16 e'8 d'16 e'16 |
            f'16 cis'16 d'8 ~d'8 cis'8 d'4 e'8. e'16 |
            f'16 g'16 fis'8 g'8 c'16 d'16 ees'8 d'16 c'16 b16 c'16 b16 a16 |
            g8 fis16 g16 a16 c'16 b16 c'16 b4 r8 r16 f'16 |
            e'16 d'16 e'16 fis'16 g'16 a'16 gis'8 a'16 b'16 a'16 gis'16 fis'16 e'16 d'8 |
            e'8 fis'8 e'4 e'4
            """;

    private static final String TENOR = """
            r4 r8 r16 d'16 |
            cis'16 b16 a16 g16 fis16 b,16 b8 e16 fis16 g8 ~g16 g16 f16 e16 |
            d8. c'16 b16 bes16 a16 g16 f16 g16 f16 e16 d16 a16 d'16 gis16 |
            a16 c'16 b16 a16 gis16 f16 e16 d16 c16 cis16 d16 e16 f8 e16 d16 |
            a8 g16 f16 e16 g16 c'8 ~c'8 cis'8 d'16 a16 d'8 |
            a8 g16 f16 e16 g16 c'8 ~c'8 c'16 d'16 ees'16 f'16 e'8 |
            f'8. f'16 ~f'16 f'16 e'16 d'16 c'16 b16 cis'8 d'16 aes16 g16 f16 |
            c'16 a16 g16 f16 e16 g16 f16 e16 d4 r8 r16 d'16 |
            cis'16 b16 a16 g16 fis16 b,16 b8 e16 fis16 g8 ~g16 g16 f16 e16 |
            d8. c'16 b16 bes16 a16 g16 fis16 gis16 a16 b16 c'16 d'16 cis'8 |
            d'8. ees'16 d'16 bes16 a16 g16 f16 g16 fis8 ~fis16 a16 g16 fis16 |
            e16 d16 c16 d16 ees8 d8 ~d16 fis16 g16 a16 bes16 c'16 b8 |
            c'8 c8 b,16 f16 e16 d16 c16 e16 fis16 gis16 a16 b16 gis16 a16 |
            b16 c'32 d'32 c'16 b16 c'16 b16 cis'16 d'16 cis'4
            """;

    private static final String PEDAL_LINE = """
            r2 |
            r8 c'8 dis4 r8 bes8 cis4 |
            r8 f8 gis,8 a,8 d,4 r4 |
            r8 a8 b,4 r8 f8 gis,4 |
            r8 bes,8 c,8 e,8 f,4 r4 |
            r8 bes,8 c,8 e,8 f,4 r4 |
            r8 b8 c4 r8 a8 b,4 |
            r8 d8 e,8 a,8 d,4 r4 |
            r8 c'8 dis4 r8 bes8 cis4 |
            r8 f8 gis,8 a,8 d,4 r4 |
            r8 a8 bes,4 r8 c8 dis,4 |
            r8 ees8 fis,4 g,4 r4 |
            r2 r8 c'8 dis8 f8 |
            gis,8 dis8 e,4 a,4
            """;

    static final OrganScore SCORE = new OrganScore(PICKUP, OrganScore.WHOLE, LENGTH, TICKS_A_QUARTER / (OrganScore.WHOLE / 4),
            List.of(new Part(FLUTE, 1, 6, SOPRANO), new Part(FLUTE, 1, 6, SOPRANO_INNER), new Part(BASS, 3, 6, ALTO), new Part(BASS, 2, 6, TENOR),
                    new Part(PEDAL, 1, -6, PEDAL_LINE)),
            List.of(List.of(new Span(0, FIRST_PART), new Span(SECOND_ENDING, LENGTH)),
                    List.of(new Span(0, SECOND_ENDING), new Span(PICKUP, FIRST_PART), new Span(SECOND_ENDING, LENGTH, CLOSE_HOLD), new Span(ABGESANG, LENGTH)),
                    List.of(new Span(0, SECOND_ENDING), new Span(PICKUP, FIRST_PART), new Span(SECOND_ENDING, LENGTH, CLOSE_HOLD),
                            new Span(0, FIRST_PART), new Span(SECOND_ENDING, LENGTH, CLOSE_HOLD), new Span(ABGESANG, LENGTH))));

    private AdamsFall()
    {
    }
}
