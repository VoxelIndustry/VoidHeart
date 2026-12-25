package net.voxelindustry.voidheart.common.content.rune;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.SharedConstants;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

import static net.voxelindustry.voidheart.common.content.rune.Glyph.*;
import static org.assertj.core.api.Assertions.assertThat;

class RuneForetellingTest
{
    private static final Path    LANG   = Path.of("src/main/resources/assets/voidheart/lang/en_us.json");
    private static final Identifier FUNERARY_FLAME = Identifier.fromNamespaceAndPath("voidheart", "funerary_flame");
    private static final Pattern FORMAT = Pattern.compile("%(?:\\d+\\$)?s");

    private static JsonObject lang;

    @BeforeAll
    static void bootstrap() throws IOException
    {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        lang = JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
    }

    private record Case(RuneCarrier carrier, List<Glyph> glyphs)
    {
    }

    private static List<Case> cases()
    {
        var cases = new ArrayList<Case>();
        for (var element : List.of(FIERY, STILLNESS, SUFFERING, CONTRAVOID, VOID, OFFERING, HUNGER))
            for (var form : Glyph.of(GlyphRole.FORM))
                cases.add(new Case(RuneCarrier.STAFF, List.of(element, form)));
        for (var temper : Glyph.of(GlyphRole.TEMPER))
            cases.add(new Case(RuneCarrier.STAFF, List.of(FIERY, BURST, temper)));
        cases.add(new Case(RuneCarrier.STAFF, List.of(OFFERING, BEAM, CLEAR)));
        for (var trigger : List.of(STRIKE, KILL, GLUT))
            cases.add(new Case(RuneCarrier.WEAPON, List.of(FIERY, BOLT, trigger)));
        for (var trigger : List.of(WOUND, BRINK, FALL))
            cases.add(new Case(RuneCarrier.ARMOR, List.of(STILLNESS, TOUCH, trigger)));
        cases.add(new Case(RuneCarrier.BODY, List.of(OFFERING, TOUCH, HEARTBREAK)));
        cases.add(new Case(RuneCarrier.VOID_ARMOR, List.of(CONTRAVOID, BURST, WOUND)));
        for (var trigger : List.of(TREAD, GAZE, APPROACH, HARM, SIGNAL))
            cases.add(new Case(RuneCarrier.FACE, List.of(SUFFERING, WARD, trigger)));
        for (var element : List.of(FIERY, STILLNESS, SUFFERING, CONTRAVOID, VOID, OFFERING))
            for (var target : List.of(BLOCK, ITEM))
            {
                cases.add(new Case(RuneCarrier.FACE, List.of(element, BEAM, TREAD, target)));
                cases.add(new Case(RuneCarrier.FACE, List.of(element, TOUCH, SIGNAL, target, SCOURED)));
            }
        for (var trigger : List.of(ANSWER, CONCORD, TIDE, REST, CHANGE))
            cases.add(new Case(RuneCarrier.COMPLEX_NODE, List.of(VOID, CHAIN, trigger)));
        return cases;
    }

    @Test
    void everyCarrierForetellsWhatItsRuneDoes()
    {
        for (var test : cases())
        {
            var rune = RunePacking.pack(test.glyphs(), test.carrier(), SlateSize.LESSER, test.carrier().largest());
            assertThat(rune).as("%s on %s packs", test.glyphs(), test.carrier()).isNotNull();
            var lines = RuneForetelling.lines(rune, test.carrier(), ItemStack.EMPTY, false, null, null);
            assertThat(lines).as("%s on %s", test.glyphs(), test.carrier()).hasSizeGreaterThanOrEqualTo(4);
            for (var line : lines)
                checkKeys(line, test.toString());
        }
    }

    @Test
    void aLitanyIsNamedInsteadOfItsParts()
    {
        var rune = RunePacking.pack(List.of(FIERY, BOLT), RuneCarrier.STAFF, SlateSize.LESSER, SlateSize.SUPREME);
        var lines = RuneForetelling.lines(rune, RuneCarrier.STAFF, ItemStack.EMPTY, false, FUNERARY_FLAME, null);
        assertThat(lines).extracting(RuneForetellingTest::flatten).anyMatch(text -> text.contains("litany.voidheart.funerary_flame"));
        assertThat(lines).extracting(RuneForetellingTest::flatten).as("what the litany does, not what its glyphs would")
                .anyMatch(text -> text.contains("foretell.litany.does.funerary_flame")).noneMatch(text -> text.contains("foretell.form."));
        assertThat(lines).hasSize(5);
        for (var line : lines)
            checkKeys(line, "a known litany");
    }

    @Test
    void aLitanyNotKnownAnswersAsItsGlyphsAndSaysSo()
    {
        var rune = RunePacking.pack(List.of(FIERY, BOLT), RuneCarrier.STAFF, SlateSize.LESSER, SlateSize.SUPREME);
        var lines = RuneForetelling.lines(rune, RuneCarrier.STAFF, ItemStack.EMPTY, false, null, FUNERARY_FLAME);
        assertThat(lines).extracting(RuneForetellingTest::flatten).anyMatch(text -> text.contains("foretell.form.bolt"))
                .anyMatch(text -> text.contains("foretell.litany.unknown") && text.contains("litany.voidheart.funerary_flame"));
        for (var line : lines)
            checkKeys(line, "an unknown litany");
    }

    @Test
    void everyTemperIsNamedOnTheCardWithWhatItGivesAndTakes()
    {
        for (var temper : Glyph.of(GlyphRole.TEMPER))
            for (boolean inVoid : new boolean[]{false, true})
                for (var form : List.of(BOLT, BURST))
                {
                    var rune = RunePacking.pack(List.of(FIERY, form, temper), RuneCarrier.STAFF, SlateSize.LESSER, SlateSize.SUPREME);
                    var lines = RuneForetelling.lines(rune, RuneCarrier.STAFF, ItemStack.EMPTY, inVoid, null, null);
                    assertThat(lines).extracting(RuneForetellingTest::flatten).as("%s %s", temper, form)
                            .anyMatch(text -> text.startsWith("voidheart.foretell.temper") && text.contains("voidheart.glyph." + temper.getSerializedName() + " "));
                    for (var line : lines)
                        checkKeys(line, temper + " " + form + (inVoid ? " in the void" : ""));
                }
    }

    @Test
    void everyElementAndTemperSaysWhatItDoesAtTheTable()
    {
        for (var glyph : Glyph.values())
            for (var line : RuneText.glyphTooltip(glyph, known -> true))
                checkKeys(line, glyph.name());
        for (var element : Glyph.of(GlyphRole.ELEMENT))
            assertThat(lang.has("voidheart.glyph." + element.getSerializedName() + ".does")).as("%s", element).isTrue();
        for (var temper : Glyph.of(GlyphRole.TEMPER))
        {
            assertThat(lang.has("voidheart.glyph." + temper.getSerializedName() + ".gives")).as("%s", temper).isTrue();
            assertThat(lang.has("voidheart.glyph." + temper.getSerializedName() + ".costs")).as("%s", temper).isEqualTo(RuneText.hasCost(temper));
        }
        for (var role : List.of(GlyphRole.TRIGGER, GlyphRole.TARGET))
            for (var glyph : Glyph.of(role))
                assertThat(lang.has("voidheart.glyph." + glyph.getSerializedName() + ".does")).as("%s", glyph).isTrue();
    }

    @Test
    void anElementSaysWhatItDoesToTheWorldOnlyOnceItsTargetsAreKnown()
    {
        for (var element : Glyph.of(GlyphRole.ELEMENT))
        {
            var ley = element.ley().getSerializedName();
            assertThat(RuneText.doesToWorld(element, glyph -> false)).as("%s", element).isEmpty();
            assertThat(RuneText.doesToWorld(element, Glyph.ITEM::equals)).extracting(RuneForetellingTest::flatten).singleElement().asString()
                    .contains("foretell.target.item." + ley);
            assertThat(RuneText.doesToWorld(element, glyph -> true)).hasSize(2);
        }
        assertThat(RuneText.doesToWorld(Glyph.BOLT, glyph -> true)).isEmpty();
    }

    @Test
    void everyLitanySaysWhatItDoes() throws Exception
    {
        var lang = Files.readString(LANG);
        for (var litany : List.of("klein_star", "funerary_flame", "bile", "dragoon_beam"))
            assertThat(lang).contains("\"voidheart.foretell.litany.does." + litany + "\"");
    }

    @Test
    void aLaidBurstOpensAroundTheRuneItself()
    {
        var face = RunePacking.pack(List.of(STILLNESS, BURST, TREAD), RuneCarrier.FACE, SlateSize.LESSER, RuneCarrier.FACE.largest());
        var staff = RunePacking.pack(List.of(STILLNESS, BURST), RuneCarrier.STAFF, SlateSize.LESSER, SlateSize.SUPREME);
        assertThat(RuneForetelling.lines(face, RuneCarrier.FACE, ItemStack.EMPTY, false, null, null)).extracting(RuneForetellingTest::flatten)
                .anyMatch(text -> text.contains("foretell.form.burst.laid")).noneMatch(text -> text.contains("foretell.form.burst "));
        assertThat(RuneForetelling.lines(staff, RuneCarrier.STAFF, ItemStack.EMPTY, false, null, null)).extracting(RuneForetellingTest::flatten)
                .noneMatch(text -> text.contains("foretell.form.burst.laid"));
    }

    @Test
    void anOfferingIsPaidInCharge_heldOrLaid()
    {
        var staff = RunePacking.pack(List.of(OFFERING, TOUCH), RuneCarrier.STAFF, SlateSize.LESSER, SlateSize.SUPREME);
        var staffLines = RuneForetelling.lines(staff, RuneCarrier.STAFF, ItemStack.EMPTY, false, null, null);
        assertThat(staffLines).extracting(RuneForetellingTest::flatten)
                .anyMatch(text -> text.contains("foretell.cost.staff " + RuneBalance.castCost(staff) + " "))
                .noneMatch(text -> text.contains("foretell.cost.offering"));
        var face = RunePacking.pack(List.of(OFFERING, TOUCH, TREAD), RuneCarrier.FACE, SlateSize.LESSER, RuneCarrier.FACE.largest());
        assertThat(RuneForetelling.lines(face, RuneCarrier.FACE, ItemStack.EMPTY, false, null, null)).extracting(RuneForetellingTest::flatten)
                .anyMatch(text -> text.contains("foretell.cost.face")).noneMatch(text -> text.contains("foretell.cost.offering"));
        for (var line : staffLines)
            checkKeys(line, "an Offering staff");
    }

    @Test
    void anOfferingBeamPaysForItsTetherWhenCast()
    {
        var offeringBeam = RunePacking.pack(List.of(OFFERING, BEAM), RuneCarrier.STAFF, SlateSize.LESSER, SlateSize.SUPREME);
        var fieryBeam = RunePacking.pack(List.of(FIERY, BEAM), RuneCarrier.STAFF, SlateSize.LESSER, SlateSize.SUPREME);
        assertThat(offeringBeam.weight()).isEqualTo(fieryBeam.weight());
        assertThat(RuneBalance.castCost(offeringBeam)).isEqualTo(RuneBalance.castCost(fieryBeam) + RuneBalance.TETHER_COST);
    }

    @Test
    void aScouredVoidPromisesNoPull()
    {
        var bolt = RunePacking.pack(List.of(VOID, BOLT, SCOURED), RuneCarrier.STAFF, SlateSize.LESSER, SlateSize.SUPREME);
        var burst = RunePacking.pack(List.of(VOID, BURST, SCOURED), RuneCarrier.STAFF, SlateSize.LESSER, SlateSize.SUPREME);
        assertThat(RuneForetelling.lines(bolt, RuneCarrier.STAFF, ItemStack.EMPTY, false, null, null)).extracting(RuneForetellingTest::flatten)
                .anyMatch(text -> text.contains("foretell.form.bolt")).noneMatch(text -> text.contains("foretell.form.void_bolt"));
        var burstLines = RuneForetelling.lines(burst, RuneCarrier.STAFF, ItemStack.EMPTY, false, null, null);
        assertThat(burstLines).extracting(RuneForetellingTest::flatten).anyMatch(text -> text.contains("foretell.form.hole.scoured"));
        for (var line : burstLines)
            checkKeys(line, "a Scoured Void Burst");
    }

    @Test
    void aRuneNamingATargetForetellsTheReachOfItsTarget()
    {
        var beam = RunePacking.pack(List.of(FIERY, BEAM, TREAD, BLOCK), RuneCarrier.FACE, SlateSize.LESSER, RuneCarrier.FACE.largest());
        assertThat(RuneForetelling.lines(beam, RuneCarrier.FACE, ItemStack.EMPTY, false, null, null)).extracting(RuneForetellingTest::flatten)
                .anyMatch(text -> text.contains("foretell.form.target.block.beam " + RuneBalance.TARGET_BEAM_BLOCKS + " " + RuneBalance.TARGET_LINE_BLOCKS))
                .noneMatch(text -> text.contains("foretell.form.beam"));
    }

    @Test
    void aRuneThatDoesNotReadForetellsNothing()
    {
        var rune = new Rune(SlateSize.LESSER, List.of(new Rune.Placement(FIERY, 0, 0, 0)));
        assertThat(RuneForetelling.lines(rune, RuneCarrier.STAFF, ItemStack.EMPTY, false, null, null)).isEmpty();
    }

    @Test
    void numbersAreWholeOrOneDecimal()
    {
        assertThat(RuneForetelling.number(3)).isEqualTo("3");
        assertThat(RuneForetelling.number(3.5)).isEqualTo("3.5");
        assertThat(RuneForetelling.number(5.25F * 1.5F)).isEqualTo("7.9");
        assertThat(RuneForetelling.seconds(30)).isEqualTo("1.5");
    }

    /** The component's text with its translation arguments, since unit tests load no mod language */
    private static String flatten(Component component)
    {
        var text = new StringBuilder(component.getString());
        if (component.getContents() instanceof TranslatableContents translatable)
            for (var arg : translatable.getArgs())
                text.append(' ').append(arg instanceof Component nested ? flatten(nested) : String.valueOf(arg));
        for (var sibling : component.getSiblings())
            text.append(' ').append(flatten(sibling));
        return text.toString();
    }

    private static void checkKeys(Component component, String where)
    {
        if (component.getContents() instanceof TranslatableContents translatable)
        {
            var key = translatable.getKey();
            assertThat(lang.has(key)).as("%s, in %s", key, where).isTrue();
            assertThat(FORMAT.matcher(lang.get(key).getAsString()).results().count()).as("arguments of %s, in %s", key, where)
                    .isEqualTo(translatable.getArgs().length);
            for (var arg : translatable.getArgs())
                if (arg instanceof Component nested)
                    checkKeys(nested, where);
        }
        for (var sibling : component.getSiblings())
            checkKeys(sibling, where);
    }
}
