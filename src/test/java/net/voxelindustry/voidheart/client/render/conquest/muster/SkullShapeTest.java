package net.voxelindustry.voidheart.client.render.conquest.muster;

import net.voxelindustry.voidheart.client.render.conquest.muster.SkullShape.Kind;
import net.voxelindustry.voidheart.common.content.conquest.muster.MusterBalance;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

class SkullShapeTest
{
    private static final int FAR = 16;

    private interface Seen
    {
        void at(float x, float y, float z);
    }

    private static void everywhere(Seen seen)
    {
        for (int x = -FAR; x < FAR; x++)
            for (int y = -FAR; y < FAR; y++)
                for (int z = -FAR; z < FAR; z++)
                    seen.at(x + 0.5F, y + 0.5F, z + 0.5F);
    }

    private static int filled(int pieces)
    {
        var count = new int[1];
        everywhere((x, y, z) -> count[0] += SkullShape.at(x, y, z, pieces) == null ? 0 : 1);
        return count[0];
    }

    @Test
    void everyPieceAddsToIt()
    {
        assertThat(SkullShape.skull(0, 0)).isEmpty();
        for (int pieces = 1; pieces < SkullShape.BAND + 1; pieces++)
            assertThat(filled(pieces)).as("with %s pieces", pieces).isGreaterThan(filled(pieces - 1));
        // Its band takes the place of bone that was there before
        everywhere((x, y, z) -> assertThat(SkullShape.at(x, y, z, SkullShape.BAND) == null).isEqualTo(SkullShape.at(x, y, z, MusterBalance.PIECES) == null));
        assertThat(SkullShape.skull(SkullShape.BAND, 0)).isNotEqualTo(SkullShape.skull(MusterBalance.PIECES, 0));
    }

    @Test
    void nothingHangsUnderItsTeeth()
    {
        everywhere((x, y, z) ->
        {
            var kind = SkullShape.at(x, y, z, MusterBalance.PIECES);
            if (kind != null && y < -4)
                assertThat(kind).as("at %s %s %s", x, y, z).isEqualTo(Kind.TOOTH);
        });
    }

    @Test
    void itsHoodGoesOverIt()
    {
        for (int look = 0; look < SkullShape.LOOKS; look++)
        {
            var skull = SkullShape.skull(MusterBalance.PIECES, look);
            for (var face : SkullShape.hood())
                assertThat(skull).noneMatch(under -> under.axis() == face.axis() && under.plane() == face.plane() && under.positive() == face.positive()
                        && under.a0() < face.a1() && face.a0() < under.a1() && under.b0() < face.b1() && face.b0() < under.b1());
        }
    }

    @Test
    void noTwoLooksAreAlike()
    {
        var looks = new HashSet<List<?>>();
        IntStream.range(0, SkullShape.LOOKS).forEach(look -> looks.add(SkullShape.skull(MusterBalance.PIECES, look)));
        assertThat(looks).hasSize(SkullShape.LOOKS);
        for (int look = 0; look < SkullShape.LOOKS; look++)
            assertThat(SkullShape.skull(MusterBalance.PIECES, look)).extracting(face -> face.kind()).contains(Kind.SPARK, Kind.EYE, Kind.TOOTH, Kind.LEAD);
    }
}
