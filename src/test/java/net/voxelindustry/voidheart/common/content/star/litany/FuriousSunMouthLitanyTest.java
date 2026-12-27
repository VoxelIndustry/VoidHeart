package net.voxelindustry.voidheart.common.content.star.litany;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.Litany;
import net.voxelindustry.voidheart.common.content.rune.RuneCarrier;
import net.voxelindustry.voidheart.common.content.rune.RuneEffects;
import net.voxelindustry.voidheart.common.content.rune.RuneGrammar;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class FuriousSunMouthLitanyTest
{
    private static final Path LITANIES = Path.of("src/main/resources/data/voidheart/voidheart/litany");

    @BeforeAll
    static void bootstrap()
    {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static Litany read(Path path) throws IOException
    {
        return Litany.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(Files.readString(path))).getOrThrow();
    }

    @Test
    void itReadsOnAStaffAsContravoid()
    {
        for (var carrier : new RuneCarrier[] { RuneCarrier.STAFF, RuneCarrier.ASSAULT_STAFF })
        {
            assertThat(RuneGrammar.flaws(FuriousSunMouthLitany.ARRANGEMENT, carrier)).isEmpty();
            assertThat(RuneEffects.resolve(FuriousSunMouthLitany.ARRANGEMENT, carrier).element()).isEqualTo(Glyph.CONTRAVOID);
        }
    }

    @Test
    void itsDataIsItsArrangementAndNoOtherLitanys() throws IOException
    {
        assertThat(read(LITANIES.resolve("furious_sun_mouth.json"))).isEqualTo(Litany.of(FuriousSunMouthLitany.ARRANGEMENT));
        try (var files = Files.list(LITANIES))
        {
            for (var path : files.toList())
                assertThat(read(path).matches(FuriousSunMouthLitany.ARRANGEMENT)).as(path.toString()).isEqualTo(path.endsWith("furious_sun_mouth.json"));
        }
    }
}
