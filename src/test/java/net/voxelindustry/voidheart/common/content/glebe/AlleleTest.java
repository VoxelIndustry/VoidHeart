package net.voxelindustry.voidheart.common.content.glebe;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.HashSet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** What holds between the mod's own alleles and those an addon brings. */
class AlleleTest
{
    private static final Genome PLAIN = Genome.pure(Allele.CARPET, Allele.RUNNER, Allele.LIGHT, Allele.NOTHING, Allele.INERT, Allele.YIELDS, Allele.FIXED);

    private static Allele brought(String path, Locus locus)
    {
        var id = Identifier.fromNamespaceAndPath("addon", path);
        return Allele.unlisted(id, locus, 2, new AddonGene(id, TagKey.create(Registries.ITEM, id), 0x112233, contact -> {}, null), 500);
    }

    @Test
    void everyBuiltInKind_hasOneAlleleInItsOrder()
    {
        assertThat(Allele.all().stream().map(Allele::kind)).startsWith(BuiltInAllele.values());
        assertThat(new HashSet<>(Allele.all())).hasSameSizeAs(Allele.all());
        for (var kind : BuiltInAllele.values())
            assertThat(Allele.byName(kind.name()).kind()).isEqualTo(kind);
    }

    @Test
    void anAddonsAllele_isRecessiveToTheModsOwnAndHoldsBackVigourOnlyWhenShown()
    {
        var salt = brought("salt", Locus.TEMPER);
        for (var temper : Allele.of(Locus.TEMPER))
            assertThat(temper.dominantOver(salt)).isTrue();
        assertThat(salt.dominantOver(salt)).isTrue();
        assertThatThrownBy(() -> Allele.unlisted(Identifier.fromNamespaceAndPath("voidheart", "salt"), Locus.TEMPER, 1, salt.brought(), 500))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void anAddonsTemper_leavesFruitAndSapPlain()
    {
        var salt = brought("salt", Locus.TEMPER);
        var showing = Genome.pure(Allele.CARPET, Allele.RUNNER, Allele.LIGHT, Allele.FRUIT, salt, Allele.YIELDS, Allele.FIXED);
        assertThat(FruitTaste.of(showing)).isNull();
        assertThat(SapTemper.of(showing)).isNull();
    }

    @Test
    void aStrainWaitsOnTheResearchOfAnAddonsGeneItShows()
    {
        var salt = brought("salt", Locus.TEMPER);
        var showing = Genome.pure(Allele.CARPET, Allele.RUNNER, Allele.LIGHT, Allele.NOTHING, salt, Allele.YIELDS, Allele.FIXED);
        assertThat(GlebeStudies.unstudied(showing, java.util.Set.of())).isEqualTo(salt.brought().research());
        assertThat(GlebeStudies.unstudied(showing, java.util.Set.of(salt.brought().research()))).isNull();
    }

    @Test
    void aGenomeNamingAGoneAddonsGene_readsAsThePlainOneAtItsLocus()
    {
        var saved = GlebeCodecs.GENOME.encodeStart(JsonOps.INSTANCE, PLAIN).getOrThrow().toString();
        assertThat(saved).contains("\"light\"").doesNotContain("LIGHT");
        assertThat(GlebeCodecs.GENOME.parse(JsonOps.INSTANCE, JsonParser.parseString(saved)).getOrThrow()).isEqualTo(PLAIN);

        var gone = JsonParser.parseString(saved.replace("\"inert\"", "\"addon:salt\""));
        assertThat(GlebeCodecs.GENOME.parse(JsonOps.INSTANCE, gone).getOrThrow()).isEqualTo(PLAIN);
        var wrong = JsonParser.parseString(saved.replace("\"inert\"", "\"salt\""));
        assertThat(GlebeCodecs.GENOME.parse(JsonOps.INSTANCE, wrong).isError()).isTrue();
    }

    @Test
    void theCellBlocksYields_coverTheModsOwnThenGreatThenAddons()
    {
        assertThat(GlebeCellBlock.GREAT).isEqualTo((int) Arrays.stream(BuiltInAllele.values()).filter(kind -> kind.locus == Locus.YIELD).count());
        assertThat(GlebeCellBlock.yieldValue(brought("dew", Locus.YIELD))).isEqualTo(GlebeCellBlock.BROUGHT);
        assertThat(GlebeCellBlock.yieldValue(Allele.ARMED)).isLessThan(GlebeCellBlock.GREAT);
        assertThat(GlebeCellBlock.yieldValue(Allele.ARMED, true)).isEqualTo(GlebeCellBlock.GREAT);
        assertThat(GlebeCellBlock.yieldValue(Allele.ESSENCE, true)).isEqualTo(GlebeCellBlock.BLOOM);
        assertThat(GlebeCellBlock.YIELD.getPossibleValues()).last().isEqualTo(GlebeCellBlock.BLOOM);
    }
}
