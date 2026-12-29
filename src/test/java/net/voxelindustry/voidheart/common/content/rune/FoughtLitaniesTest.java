package net.voxelindustry.voidheart.common.content.rune;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Each litany taught by a fight has its arrangement written down in its class: a rune a staff reads, that matches its own shipped litany and no other
 * litany shipped, and casts as its element.
 */
class FoughtLitaniesTest
{
    private static final Path LITANIES = Path.of("src/main/resources/data/voidheart/voidheart/litany");

    private record Arranged(Rune rune, Glyph element)
    {
    }

    private static final Map<Identifier, Arranged> ARRANGEMENTS = Map.ofEntries(
            Map.entry(FoughtLitanies.RIME_GLAZE, new Arranged(RimeGlazeLitany.ARRANGEMENT, Glyph.STILLNESS)),
            Map.entry(FoughtLitanies.INGROWN_RIDGE, new Arranged(IngrownRidgeLitany.ARRANGEMENT, Glyph.SUFFERING)),
            Map.entry(FoughtLitanies.PEACOCK_FAN, new Arranged(PeacockFanLitany.ARRANGEMENT, Glyph.CONTRAVOID)),
            Map.entry(FoughtLitanies.PENDULUM_SWING, new Arranged(PendulumSwingLitany.ARRANGEMENT, Glyph.VOID)),
            Map.entry(FoughtLitanies.LAMMERGEIER_LIFT, new Arranged(LammergeierLiftLitany.ARRANGEMENT, Glyph.VOID)),
            Map.entry(FoughtLitanies.CAP_SPROUTS, new Arranged(CapSproutsLitany.ARRANGEMENT, Glyph.FIERY)),
            Map.entry(FoughtLitanies.STOKER_RAM, new Arranged(StokerRamLitany.ARRANGEMENT, Glyph.FIERY)),
            Map.entry(FoughtLitanies.TREANT_ROOTING, new Arranged(TreantRootingLitany.ARRANGEMENT, Glyph.OFFERING)),
            Map.entry(FoughtLitanies.COLONY_BELL, new Arranged(ColonyBellLitany.ARRANGEMENT, Glyph.SUFFERING)),
            Map.entry(FoughtLitanies.DEVOURING_BITE, new Arranged(DevouringBiteLitany.ARRANGEMENT, Glyph.HUNGER)),
            Map.entry(FoughtLitanies.TALLYMANS_COUNT, new Arranged(TallymansCountLitany.ARRANGEMENT, Glyph.STILLNESS)),
            Map.entry(FoughtLitanies.WORMS_GULP, new Arranged(WormsGulpLitany.ARRANGEMENT, Glyph.HUNGER)),
            Map.entry(FoughtLitanies.APOSTLES_COURT, new Arranged(ApostlesCourtLitany.ARRANGEMENT, Glyph.OFFERING)),
            Map.entry(FoughtLitanies.NUNCIOS_BLESSING, new Arranged(NuncioBlessingLitany.ARRANGEMENT, Glyph.OFFERING)));

    private static Map<String, Litany> shipped() throws IOException
    {
        try (var files = Files.list(LITANIES))
        {
            return files.filter(path -> path.toString().endsWith(".json")).collect(Collectors.toMap(
                    path -> path.getFileName().toString().replace(".json", ""),
                    path ->
                    {
                        try
                        {
                            return Litany.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(Files.readString(path))).getOrThrow();
                        }
                        catch (IOException e)
                        {
                            throw new RuntimeException(e);
                        }
                    }));
        }
    }

    @Test
    void everyFoughtLitanyHasAnArrangement()
    {
        assertThat(ARRANGEMENTS.keySet()).containsExactlyInAnyOrderElementsOf(FoughtLitanies.ALL);
    }

    @Test
    void everyArrangementReadsOnAStaff()
    {
        ARRANGEMENTS.forEach((name, arranged) -> assertThat(RuneGrammar.flaws(arranged.rune(), RuneCarrier.STAFF)).as(name.toString()).isEmpty());
    }

    @Test
    void everyArrangementMatchesItsShippedLitanyAndNoOther() throws IOException
    {
        var shipped = shipped();
        for (var arranged : ARRANGEMENTS.entrySet())
            for (var litany : shipped.entrySet())
                assertThat(litany.getValue().matches(arranged.getValue().rune()))
                        .as("%s on %s", litany.getKey(), arranged.getKey())
                        .isEqualTo(litany.getKey().equals(arranged.getKey().getPath()));
    }

    @Test
    void theyResolveAsTheirElements()
    {
        ARRANGEMENTS.forEach((name, arranged) ->
                assertThat(RuneEffects.resolve(arranged.rune(), RuneCarrier.STAFF).element()).as(name.toString()).isEqualTo(arranged.element()));
    }
}
