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
import net.voxelindustry.voidheart.common.content.star.StarLink;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class StellarFangsLitanyTest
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
    void itReadsOnAStaffAsFiery()
    {
        for (var carrier : new RuneCarrier[] { RuneCarrier.STAFF, RuneCarrier.ASSAULT_STAFF })
        {
            assertThat(RuneGrammar.flaws(StellarFangsLitany.ARRANGEMENT, carrier)).isEmpty();
            assertThat(RuneEffects.resolve(StellarFangsLitany.ARRANGEMENT, carrier).element()).isEqualTo(Glyph.FIERY);
        }
    }

    @Test
    void itsDataIsItsArrangementAndNoOtherLitanys() throws IOException
    {
        assertThat(read(LITANIES.resolve("stellar_fangs.json"))).isEqualTo(Litany.of(StellarFangsLitany.ARRANGEMENT));
        try (var files = Files.list(LITANIES))
        {
            for (var path : files.toList())
                assertThat(read(path).matches(StellarFangsLitany.ARRANGEMENT)).as(path.toString()).isEqualTo(path.endsWith("stellar_fangs.json"));
        }
    }

    @Test
    void aLinkIsKept()
    {
        var link = new StarLink(UUID.randomUUID(), "Somebody");
        var saved = StarLink.CODEC.encodeStart(JsonOps.INSTANCE, link).getOrThrow();
        assertThat(StarLink.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow()).isEqualTo(link);
    }
}
