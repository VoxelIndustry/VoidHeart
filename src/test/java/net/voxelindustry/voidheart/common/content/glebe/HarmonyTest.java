package net.voxelindustry.voidheart.common.content.glebe;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;

import static net.voxelindustry.voidheart.common.content.glebe.Allele.*;
import static org.assertj.core.api.Assertions.assertThat;

/** Which genes make a harmony between them, and what each pairing is told by. */
class HarmonyTest
{
    @Test
    void everyChordIsMadeByItsOwnGenesAndLostWithoutAnyOne()
    {
        for (var chord : Harmony.chordsOfAll())
        {
            assertThat(chord.genes()).as(chord.id()).hasSizeGreaterThanOrEqualTo(2).doesNotContainNull();
            assertThat(chord.genes().stream().map(gene -> gene.locus).distinct()).as(chord.id()).hasSameSizeAs(chord.genes());
            var strain = Genome.pure(chord.genes().toArray(Allele[]::new));
            assertThat(chord.harmony().in(strain)).as(chord.id()).isEqualTo(chord);
            assertThat(Harmony.of(strain)).contains(chord);
            for (var gene : chord.genes())
            {
                var without = Allele.of(gene.locus).stream().filter(other -> chord.harmony().chords().stream().noneMatch(any -> any.genes().contains(other))).findFirst();
                if (without.isPresent())
                    assertThat(chord.harmony().in(strain.with(gene.locus, without.get(), true).with(gene.locus, without.get(), false))).as(chord.id()).isNull();
            }
        }
    }

    @Test
    void aGeneOnlyCarriedMakesNone()
    {
        var hidden = Genome.carrying(new Allele[] { CARPET, RUNNER, LIGHT, GLOW, INERT, YIELDS, FIXED }, HUNGRY);
        assertThat(hidden.expressed(Locus.TEMPER)).isEqualTo(INERT);
        assertThat(Harmony.FALSE_LANTERN.in(hidden)).isNull();
    }

    @Test
    void aStrainShowsEveryHarmonyItsGenesMake()
    {
        var strain = Genome.pure(SESSILE, STALK, ARMED, THORNED);
        assertThat(Harmony.of(strain)).extracting(Harmony.Chord::id).containsExactly("great_head", "thistle.stalk", "barb.thorned");
        assertThat(Harmony.of(WildStock.PLAIN)).isEmpty();
        assertThat(Harmony.of(Genome.pure(SPORE, SPORES, SNARING))).extracting(Harmony.Chord::id).containsExactly("ill_wind.snaring", "miasma.snaring");
    }

    @Test
    void chordsAreSavedUnderNamesOfTheirOwn()
    {
        var names = new HashSet<String>();
        for (var chord : Harmony.chordsOfAll())
        {
            assertThat(names.add(chord.id())).as(chord.id()).isTrue();
            assertThat(Harmony.Chord.byId(chord.id())).isEqualTo(chord);
        }
        assertThat(Harmony.Chord.byId("gone")).isNull();
        assertThat(Harmony.Chord.byId("thistle")).as("one that goes by a gene is never told without it").isNull();
    }

    /** Every new thing a strain does by two genes is a harmony, so none of those already there is left unnamed. */
    @Test
    void everyPairingAnotherRuleReadsIsNamed()
    {
        for (var temper : Allele.of(Locus.TEMPER))
        {
            var fruit = Genome.pure(FRUIT, temper);
            assertThat(Harmony.WINDFALL.in(fruit) != null || Harmony.PHYSIC.in(fruit) != null).as(temper.name())
                    .isEqualTo(FruitTaste.of(fruit) != FruitTaste.of(Genome.pure(FRUIT, INERT)));
            var sap = Genome.pure(SAP, temper);
            // No oil asks for a hungry or a nourishing sap
            boolean brewed = SapTemper.of(sap) != SapTemper.of(Genome.pure(SAP, INERT)) && temper != HUNGRY && temper != NOURISHING;
            assertThat(Harmony.TINCTURE.in(sap) != null).as(temper.name()).isEqualTo(brewed);
        }
        assertThat(FruitTaste.of(Genome.pure(FRUIT, NOURISHING, SEEP))).isNotEqualTo(FruitTaste.of(Genome.pure(FRUIT, NOURISHING, LIGHT)));
        assertThat(Harmony.BEZOAR.in(Genome.pure(FRUIT, NOURISHING, SEEP))).isNotNull();
    }

    @Test
    void everyHarmonyIsNamedHintedAndTold() throws java.io.IOException
    {
        var texts = com.google.gson.JsonParser.parseString(java.nio.file.Files.readString(java.nio.file.Path.of("src/main/resources/assets/voidheart/lang/en_us.json"))).getAsJsonObject();
        var wanted = new java.util.ArrayList<String>();
        for (var harmony : Harmony.values())
        {
            wanted.addAll(List.of(harmony.nameKey(), harmony.hintKey()));
            harmony.chords().forEach(chord -> wanted.add(chord.lineKey()));
        }
        assertThat(wanted).allMatch(texts::has);
        assertThat(Arrays.stream(Harmony.values()).map(harmony -> texts.get(harmony.nameKey()).getAsString()).distinct()).hasSameSizeAs(Harmony.values());
    }
}
