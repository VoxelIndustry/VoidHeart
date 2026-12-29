package net.voxelindustry.voidheart.common.content.glebe.herbal;

import com.mojang.serialization.JsonOps;
import io.netty.buffer.Unpooled;
import net.voxelindustry.voidheart.common.content.glebe.Bower;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.Locus;
import net.voxelindustry.voidheart.common.content.glebe.Pressure;
import net.voxelindustry.voidheart.common.content.glebe.WildStock;
import net.voxelindustry.voidheart.common.content.glebe.herbal.Origin.Where;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;

import static net.voxelindustry.voidheart.common.content.glebe.Allele.*;
import static net.voxelindustry.voidheart.common.content.glebe.herbal.GeneCluesTest.feeding;
import static org.assertj.core.api.Assertions.assertThat;

/** A Herbal saved, sent and read back says what it said. */
class HerbalSaveTest
{
    private static final Genome PARENT = feeding(LIGHT, DARK);

    /** One of every way a strain or a gene comes into a Herbal. */
    private static Herbal written()
    {
        var herbal = new Herbal();
        var random = new SplittableRandom(11);
        for (var source : WildStock.Source.values())
        {
            var strain = WildStock.cut(source, random);
            herbal.cut(strain, Origin.wild(source), false);
            if (source.ordinal() % 2 == 0)
                herbal.grow(strain, false);
        }
        herbal.graft(PARENT, feeding(LIGHT, WATER), feeding(DARK, WATER), null, false);
        herbal.graft(PARENT, PARENT, feeding(DARK, DARK), null, false);
        herbal.graft(PARENT, PARENT, feeding(BLOOD, BLOOD), BLOOD, false);
        herbal.hedge(PARENT, feeding(LEY, LEY), feeding(LIGHT, LEY), false);
        herbal.cut(feeding(LEY, DARK), Origin.sport(PARENT, Pressure.LEY), false);
        herbal.cut(feeding(WATER, WATER), Origin.GLEBE, false);
        herbal.grow(PARENT, false);
        herbal.grow(feeding(DARK, DARK), false);
        herbal.grow(feeding(LEY, DARK), false);
        herbal.ripen(Genome.pure(SESSILE, STALK, ARMED, THORNED));
        herbal.ripen(Genome.pure(CANOPY, SAP));
        herbal.raise(List.of(Bower.LENT, Bower.SHARP_STEEPING));
        var ours = feeding(LEY, LEY).bent(TEEMING);
        herbal.grow(ours, false);
        herbal.grow(feeding(BLOOD, SEEP), false);
        for (int i = 0; i < 2; i++)
            herbal.annotate(List.of(ours, feeding(BLOOD, SEEP)), false, random);
        herbal.name(PARENT, "Pale Runner", 40);
        herbal.name(feeding(DARK, DARK), "", 41);
        return herbal;
    }

    private static Herbal saved(Herbal herbal)
    {
        var json = HerbalCodecs.HERBAL.encodeStart(JsonOps.INSTANCE, herbal).getOrThrow();
        return HerbalCodecs.HERBAL.parse(JsonOps.INSTANCE, json).getOrThrow();
    }

    @Test
    void aSavedHerbalKeepsEverything()
    {
        var herbal = written();
        var back = saved(herbal);
        assertThat(back.save()).isEqualTo(herbal.save());
        assertThat(back.grown().keySet()).as("In the order they were grown").containsExactlyElementsOf(herbal.grown().keySet());
        assertThat(back.hidden(PARENT, Locus.FEED, false).gene()).isEqualTo(DARK);
        assertThat(back.named().get(PARENT).name()).isEqualTo("Pale Runner");
        assertThat(back.named().get(feeding(DARK, DARK)).name()).as("A name taken back stays so").isEmpty();
    }

    @Test
    void aScionCutBeforeASaveIsStillKnownWhenPlantedAfter()
    {
        var herbal = new Herbal();
        herbal.cut(PARENT, Origin.wild(WildStock.Source.STILL_KELP), false);
        var back = saved(herbal);
        back.grow(PARENT, false);
        assertThat(back.grown().get(PARENT).source()).isEqualTo(WildStock.Source.STILL_KELP);
    }

    @Test
    void aGeneTakenOutIsPassedOverAndTheRestStays()
    {
        var json = HerbalCodecs.HERBAL.encodeStart(JsonOps.INSTANCE, written()).getOrThrow().getAsJsonObject();
        int met = json.getAsJsonArray("met").size();
        json.getAsJsonArray("met").get(0).getAsJsonObject().addProperty("gene", "gone_addon:brackish");
        var back = HerbalCodecs.HERBAL.parse(JsonOps.INSTANCE, json).getOrThrow();
        assertThat(back.met()).hasSize(met - 1);
        assertThat(back.grown()).isEqualTo(written().grown());
    }

    @Test
    void whatWasProvenWithAGeneSinceTakenOutProvesNothingAndTheRestStays()
    {
        var herbal = new Herbal();
        var parent = feeding(LIGHT, DARK).with(Locus.YIELD, FRUIT, false);
        var child = feeding(DARK, DARK).with(Locus.YIELD, FRUIT, true).with(Locus.YIELD, FRUIT, false);
        herbal.graft(parent, parent, child, null, false);
        assertThat(saved(herbal).hidden(parent, Locus.YIELD, false).gene()).isEqualTo(FRUIT);
        var json = HerbalCodecs.HERBAL.encodeStart(JsonOps.INSTANCE, herbal).getOrThrow().getAsJsonObject();
        for (var entry : json.getAsJsonArray("proven"))
            entry.getAsJsonObject().getAsJsonObject("may").getAsJsonArray("yield").add("gone_addon:pearl_dew");
        var back = HerbalCodecs.HERBAL.parse(JsonOps.INSTANCE, json).getOrThrow();
        assertThat(back.hidden(parent, Locus.YIELD, false).gene()).isNull();
        assertThat(back.hidden(parent, Locus.FEED, false).gene()).as("nothing was taken out there").isEqualTo(DARK);
    }

    @Test
    void aHarmonyTakenOutIsPassedOverAndTheRestStays()
    {
        var json = HerbalCodecs.HERBAL.encodeStart(JsonOps.INSTANCE, written()).getOrThrow().getAsJsonObject();
        assertThat(json.getAsJsonArray("found")).hasSize(4);
        json.getAsJsonArray("found").set(0, new com.google.gson.JsonPrimitive("gone"));
        assertThat(HerbalCodecs.HERBAL.parse(JsonOps.INSTANCE, json).getOrThrow().found()).hasSize(3);
        json.remove("found");
        assertThat(HerbalCodecs.HERBAL.parse(JsonOps.INSTANCE, json).getOrThrow().found()).isEmpty();
    }

    @Test
    void aBowerTakenOutIsPassedOverAndTheRestStays()
    {
        var json = HerbalCodecs.HERBAL.encodeStart(JsonOps.INSTANCE, written()).getOrThrow().getAsJsonObject();
        json.getAsJsonArray("bowers").set(0, new com.google.gson.JsonPrimitive("gone"));
        assertThat(HerbalCodecs.HERBAL.parse(JsonOps.INSTANCE, json).getOrThrow().bowers()).containsExactly(Bower.SHARP_STEEPING);
        json.remove("bowers");
        assertThat(HerbalCodecs.HERBAL.parse(JsonOps.INSTANCE, json).getOrThrow().bowers()).as("As saved before bowers were kept").isEmpty();
    }

    @Test
    void aNoteWhoseLineOrGeneIsTakenOutIsPassedOverAndTheRestStays()
    {
        var json = HerbalCodecs.HERBAL.encodeStart(JsonOps.INSTANCE, written()).getOrThrow().getAsJsonObject();
        var notes = json.getAsJsonArray("margins");
        assertThat(notes).hasSize(2);
        notes.get(0).getAsJsonObject().getAsJsonObject("note").addProperty("line", "gone");
        assertThat(HerbalCodecs.HERBAL.parse(JsonOps.INSTANCE, json).getOrThrow().margins()).containsOnlyKeys(feeding(BLOOD, SEEP));
        notes.get(1).getAsJsonObject().getAsJsonObject("note").addProperty("gene", "gone_addon:brackish");
        assertThat(HerbalCodecs.HERBAL.parse(JsonOps.INSTANCE, json).getOrThrow().margins()).isEmpty();
        json.remove("margins");
        assertThat(HerbalCodecs.HERBAL.parse(JsonOps.INSTANCE, json).getOrThrow().margins()).as("As saved before notes were kept").isEmpty();
    }

    @Test
    void aPageAndNamesSentAreThePageAndNamesRead()
    {
        var herbal = written();
        var buffer = Unpooled.buffer();
        HerbalCodecs.PAGE.encode(buffer, herbal.whole());
        assertThat(HerbalCodecs.PAGE.decode(buffer)).isEqualTo(herbal.whole());
        assertThat(buffer.readableBytes()).isZero();

        var random = new SplittableRandom(6);
        while (herbal.grown().containsKey(PARENT) || herbal.grown().size() < Herbal.MOST_GROWN)
        {
            herbal.name(PARENT, "", 50);
            herbal.grow(WildStock.cut(WildStock.Source.WRITHING_GROWTH, random), false);
        }
        var news = herbal.news();
        assertThat(news.gone()).contains(PARENT);
        HerbalCodecs.PAGE.encode(buffer, news);
        assertThat(HerbalCodecs.PAGE.decode(buffer)).isEqualTo(news);
        assertThat(buffer.readableBytes()).isZero();

        var names = Map.of(PARENT, "é".repeat(StrainNames.LONGEST), feeding(DARK, DARK), "Dusk");
        HerbalCodecs.NAMES.encode(buffer, names);
        assertThat(HerbalCodecs.NAMES.decode(buffer)).isEqualTo(names);
        assertThat(buffer.readableBytes()).isZero();
    }

    @Test
    void everyWayAStrainComesIsSaved()
    {
        assertThat(saved(written()).save().loose().values().stream().map(Origin::where)).contains(Where.WILD, Where.GRAFT, Where.HEDGE, Where.GLEBE);
        assertThat(saved(written()).grown().get(feeding(LEY, DARK))).isEqualTo(Origin.sport(PARENT, Pressure.LEY));
    }
}
