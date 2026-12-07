package net.voxelindustry.voidheart.common.content.kleinstar;

import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import net.minecraft.SharedConstants;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import net.voxelindustry.voidheart.common.content.research.PlayerKnowledge;
import net.voxelindustry.voidheart.common.content.research.Research;
import net.voxelindustry.voidheart.common.content.rune.Litany;
import net.voxelindustry.voidheart.common.content.rune.RuneBalance;
import net.voxelindustry.voidheart.common.content.rune.RuneCarrier;
import net.voxelindustry.voidheart.common.content.rune.RuneGrammar;
import net.voxelindustry.voidheart.common.content.rune.SlateSize;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class KleinStarLitanyTest
{
    private static final Path DATA = Path.of("src/main/resources/data/voidheart/voidheart");

    @BeforeAll
    static void bootstrap()
    {
        // PlayerKnowledge reaches the registries, which fail on first touch unless Minecraft is set up
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void theStarIsGravenOnAGreaterSlateAndWeighsThirtyFive()
    {
        assertThat(KleinStarLitany.ARRANGEMENT.slate()).isEqualTo(SlateSize.GREATER);
        assertThat(KleinStarLitany.ARRANGEMENT.weight()).isEqualTo(35);
        assertThat(RuneGrammar.flaws(KleinStarLitany.ARRANGEMENT, RuneCarrier.STAFF)).isEmpty();
    }

    @Test
    void itsDataIsTheArrangementGravenInTheStar() throws IOException
    {
        var litany = read("litany/klein_star.json", Litany.CODEC);
        assertThat(litany).isEqualTo(Litany.of(KleinStarLitany.ARRANGEMENT));
        assertThat(litany.matches(KleinStarLitany.ARRANGEMENT)).isTrue();
    }

    @Test
    void aStaffHoldsEightCastsOnceItsRuneAsksMoreThanTheLeastItHolds()
    {
        assertThat(RuneBalance.staffCapacity(RuneBalance.castCost(KleinStarLitany.ARRANGEMENT))).isEqualTo(RuneBalance.STAFF_CHARGE);
        assertThat(RuneBalance.staffCapacity(500)).isEqualTo(4_000);
    }

    @Test
    void finishingTheKleinStarResearchTeachesTheLitany() throws IOException
    {
        var research = read("research/klein_star.json", Research.CODEC);
        assertThat(research.litanies()).containsExactly(KleinStarLitany.ID);

        var tree = Map.of(Identifier.fromNamespaceAndPath("voidheart", "klein_star"), research);
        var data = new PlayerKnowledge();
        assertThat(data.knowsLitany(KleinStarLitany.ID, tree)).isFalse();
        data.grant(Identifier.fromNamespaceAndPath("voidheart", "klein_star"));
        assertThat(data.knowsLitany(KleinStarLitany.ID, tree)).isTrue();
        // Still only what it was taught, for the command's list
        assertThat(data.knowsLitany(KleinStarLitany.ID)).isFalse();
    }

    @Test
    void aTaughtLitanyIsKnownWithoutTheResearch()
    {
        var data = new PlayerKnowledge();
        data.learnLitany(KleinStarLitany.ID);
        assertThat(data.knowsLitany(KleinStarLitany.ID, Map.of())).isTrue();
    }

    private static <T> T read(String file, Codec<T> codec) throws IOException
    {
        return codec.parse(JsonOps.INSTANCE, JsonParser.parseString(Files.readString(DATA.resolve(file)))).getOrThrow();
    }
}
