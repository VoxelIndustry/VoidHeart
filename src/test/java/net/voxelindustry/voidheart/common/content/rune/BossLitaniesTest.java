package net.voxelindustry.voidheart.common.content.rune;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Each boss litany's arrangement as written down in its class is a rune a staff reads, matches the litany shipped in data, and matches no other.
 */
class BossLitaniesTest
{
    private static final Path LITANIES = Path.of("src/main/resources/data/voidheart/voidheart/litany");

    private static final Map<String, Rune> ARRANGEMENTS = Map.of(
            "funerary_flame", FuneraryFlameLitany.ARRANGEMENT,
            "bile", BileLitany.ARRANGEMENT,
            "dragoon_beam", DragoonBeamLitany.ARRANGEMENT);

    private static Litany shipped(String name) throws IOException
    {
        var json = JsonParser.parseString(Files.readString(LITANIES.resolve(name + ".json")));
        return Litany.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
    }

    @Test
    void everyArrangementReadsOnAStaff()
    {
        ARRANGEMENTS.forEach((name, rune) -> assertThat(RuneGrammar.flaws(rune, RuneCarrier.STAFF)).as(name).isEmpty());
    }

    @Test
    void everyArrangementMatchesItsShippedLitanyAndNoOther() throws IOException
    {
        for (var litany : ARRANGEMENTS.keySet())
            for (var entry : ARRANGEMENTS.entrySet())
                assertThat(shipped(litany).matches(entry.getValue())).as("%s on %s", litany, entry.getKey()).isEqualTo(litany.equals(entry.getKey()));
    }

    @Test
    void noBossLitanyIsTheKleinStar() throws IOException
    {
        var klein = shipped("klein_star");
        ARRANGEMENTS.forEach((name, rune) -> assertThat(klein.matches(rune)).as(name).isFalse());
    }

    @Test
    void theyWeighWhatTheirGlyphsDo()
    {
        assertThat(FuneraryFlameLitany.ARRANGEMENT.weight()).isEqualTo(20);
        assertThat(BileLitany.ARRANGEMENT.weight()).isEqualTo(30);
        assertThat(DragoonBeamLitany.ARRANGEMENT.weight()).isEqualTo(30);
    }

    @Test
    void theyResolveAsTheirElements()
    {
        assertThat(RuneEffects.resolve(FuneraryFlameLitany.ARRANGEMENT, RuneCarrier.STAFF).element()).isEqualTo(Glyph.FIERY);
        assertThat(RuneEffects.resolve(BileLitany.ARRANGEMENT, RuneCarrier.STAFF).element()).isEqualTo(Glyph.SUFFERING);
        assertThat(RuneEffects.resolve(DragoonBeamLitany.ARRANGEMENT, RuneCarrier.STAFF).element()).isEqualTo(Glyph.FIERY);
    }
}
