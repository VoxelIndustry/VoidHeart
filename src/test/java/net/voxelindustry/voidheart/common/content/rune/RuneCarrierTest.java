package net.voxelindustry.voidheart.common.content.rune;

import com.mojang.serialization.JsonOps;
import com.google.gson.JsonPrimitive;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.common.content.apparatus.ComponentShape;
import net.voxelindustry.voidheart.common.content.rune.behaviour.TriggerBehaviour;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static net.voxelindustry.voidheart.common.content.rune.Glyph.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The carriers stand as the enum had them, and an addon's carrier reads runes on its own triggers. Its glyphs and carrier are never listed, so no other test
 * meets them.
 */
class RuneCarrierTest
{
    private static final Glyph SOUND = Glyph.unlisted(Identifier.fromNamespaceAndPath("addon", "sound"), GlyphRole.TRIGGER, null, ComponentShape.of("#"),
            null, false, 2, null, TriggerBehaviour.NONE, 1001);

    private static final RuneCarrier CONCH = RuneCarrier.unlisted(Identifier.fromNamespaceAndPath("addon", "conch"), SlateSize.LESSER, Set.of(SOUND), null, 60);

    @Test
    void builtInsKeepTheirOrderAndNumbers()
    {
        assertThat(RuneCarrier.all().subList(0, 8)).containsExactly(RuneCarrier.STAFF, RuneCarrier.WEAPON, RuneCarrier.ARMOR, RuneCarrier.VOID_ARMOR,
                RuneCarrier.ASSAULT_STAFF, RuneCarrier.BODY, RuneCarrier.FACE, RuneCarrier.COMPLEX_NODE);
        assertThat(RuneCarrier.STAFF.id()).isEqualTo(Identifier.fromNamespaceAndPath("voidheart", "staff"));
        assertThat(RuneCarrier.byId(Identifier.fromNamespaceAndPath("voidheart", "complex_node"))).isSameAs(RuneCarrier.COMPLEX_NODE);

        assertThat(RuneCarrier.STAFF.largest()).isEqualTo(SlateSize.SUPREME);
        assertThat(RuneCarrier.STAFF.defaultTrigger()).isEqualTo(CAST);
        assertThat(RuneCarrier.WEAPON.triggers()).containsExactly(STRIKE, KILL, GLUT);
        assertThat(RuneCarrier.WEAPON.defaultTrigger()).isNull();
        assertThat(RuneCarrier.ARMOR.largest()).isEqualTo(SlateSize.LESSER);
        assertThat(RuneCarrier.BODY.triggers()).containsExactlyInAnyOrder(WOUND, BRINK, FALL, HEARTBREAK);
        assertThat(RuneCarrier.COMPLEX_NODE.defaultTrigger()).isEqualTo(ANSWER);

        assertThat(RuneHolders.capacity(RuneCarrier.STAFF)).isEqualTo(RuneBalance.STAFF_CHARGE);
        assertThat(RuneHolders.capacity(RuneCarrier.WEAPON)).isEqualTo(RuneBalance.WEAPON_CHARGE);
        assertThat(RuneHolders.capacity(RuneCarrier.ARMOR)).isEqualTo(RuneBalance.ARMOR_CHARGE);
        assertThat(RuneHolders.capacity(RuneCarrier.VOID_ARMOR)).isZero();
        assertThat(RuneHolders.capacity(RuneCarrier.ASSAULT_STAFF)).isZero();

        assertThat(RuneCarrier.all().stream().filter(RuneCarrier::laid)).containsExactly(RuneCarrier.FACE, RuneCarrier.COMPLEX_NODE);
    }

    @Test
    void weaponsAndArmorHoldMoreForHeavierRunes()
    {
        var touch = RunePacking.pack(List.of(FIERY, TOUCH, WOUND), RuneCarrier.ARMOR, SlateSize.LESSER, SlateSize.LESSER);
        var burst = RunePacking.pack(List.of(FIERY, BURST, WOUND), RuneCarrier.ARMOR, SlateSize.LESSER, SlateSize.LESSER);
        assertThat(touch).isNotNull();
        assertThat(burst).isNotNull();

        // Even the lightest rune an element can make holds its count of answers, past the old flat charge
        assertThat(RuneHolders.capacity(RuneCarrier.ARMOR, touch)).isEqualTo(RuneBalance.ARMOR_ANSWERS * RuneBalance.armorCost(touch));
        assertThat(RuneHolders.capacity(RuneCarrier.WEAPON, touch)).isEqualTo(RuneBalance.WEAPON_ANSWERS * RuneBalance.castCost(touch));
        // A heavy one holds its full count of answers
        for (var carrier : List.of(RuneCarrier.ARMOR, RuneCarrier.WEAPON))
        {
            int answers = carrier == RuneCarrier.ARMOR ? RuneBalance.ARMOR_ANSWERS : RuneBalance.WEAPON_ANSWERS;
            int price = carrier == RuneCarrier.ARMOR ? RuneBalance.armorCost(burst) : RuneBalance.castCost(burst);
            assertThat(RuneHolders.capacity(carrier, burst) / price).isEqualTo(answers);
            assertThat(RuneHolders.capacity(carrier, burst)).isGreaterThan(RuneHolders.capacity(carrier));
        }
        assertThat(RuneBalance.armorCapacity(1)).isEqualTo(RuneBalance.ARMOR_CHARGE);
        // Armor pays half a cast for each answer, rounded, and never nothing
        assertThat(RuneBalance.armorCost(burst)).isEqualTo(Math.round(RuneBalance.castCost(burst) / 2F));
        assertThat(RuneBalance.weaponCapacity(1)).isEqualTo(RuneBalance.WEAPON_CHARGE);
    }

    @Test
    void anAddonsCarrierReadsOnlyItsOwnTriggers()
    {
        var sounded = RunePacking.pack(List.of(FIERY, TOUCH, SOUND), CONCH, SlateSize.LESSER, SlateSize.LESSER);
        assertThat(sounded).isNotNull();
        assertThat(RuneGrammar.reads(sounded, CONCH)).isTrue();
        assertThat(RuneGrammar.reads(sounded, RuneCarrier.WEAPON)).isFalse();
        assertThat(RuneTriggers.triggerOf(sounded, CONCH)).isSameAs(SOUND);

        var cast = RunePacking.pack(List.of(FIERY, TOUCH, CAST), RuneCarrier.STAFF, SlateSize.LESSER, SlateSize.LESSER);
        assertThat(RuneGrammar.flaws(cast, CONCH)).contains(RuneGrammar.Flaw.FOREIGN_TRIGGER);
        // No default trigger, so a rune naming none doesn't read
        var bare = RunePacking.pack(List.of(FIERY, TOUCH), RuneCarrier.STAFF, SlateSize.LESSER, SlateSize.LESSER);
        assertThat(RuneGrammar.flaws(bare, CONCH)).contains(RuneGrammar.Flaw.NO_TRIGGER);
    }

    @Test
    void anAddonsCarrierHoldsItsChargeAndAnswersAtTheBase()
    {
        assertThat(CONCH.kind()).isNull();
        assertThat(CONCH.laid()).isFalse();
        assertThat(RuneHolders.capacity(CONCH)).isEqualTo(60);
        var sounded = RunePacking.pack(List.of(FIERY, TOUCH, SOUND), CONCH, SlateSize.LESSER, SlateSize.LESSER);
        assertThat(RuneForetelling.castScale(sounded, CONCH)).isEqualTo(1);
    }

    @Test
    void anAddonsCarrierFindsItsTriggersByIdAndRefusesOthers()
    {
        var unknown = RuneCarrier.unlisted(Identifier.fromNamespaceAndPath("addon", "a"), SlateSize.LESSER,
                List.of(Identifier.fromNamespaceAndPath("addon", "nothing")), null, 10, null);
        assertThatThrownBy(unknown::resolve).isInstanceOf(IllegalStateException.class).hasMessageContaining("no glyph");

        var element = RuneCarrier.unlisted(Identifier.fromNamespaceAndPath("addon", "b"), SlateSize.LESSER, List.of(FIERY.id()), null, 10, null);
        assertThatThrownBy(element::resolve).isInstanceOf(IllegalStateException.class).hasMessageContaining("no trigger");

        var strike = RuneCarrier.unlisted(Identifier.fromNamespaceAndPath("addon", "c"), SlateSize.LESSER, List.of(STRIKE.id()), null, 10, null);
        assertThatThrownBy(strike::resolve).isInstanceOf(IllegalStateException.class).hasMessageContaining("only VoidHeart");

        assertThatThrownBy(() -> RuneCarrier.unlisted(Identifier.fromNamespaceAndPath("addon", "d"), SlateSize.LESSER, List.of(), null, 10, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> RuneCarrier.unlisted(Identifier.fromNamespaceAndPath("addon", "e"), SlateSize.LESSER, List.of(STRIKE.id()), CAST.id(), 10,
                null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void anItemNamesItsCarrierByABareNameForTheModsOwn()
    {
        var codec = RuneHolders.CARRIER_ID_CODEC;
        assertThat(codec.parse(JsonOps.INSTANCE, new JsonPrimitive("weapon")).getOrThrow()).isEqualTo(RuneCarrier.WEAPON.id());
        assertThat(codec.parse(JsonOps.INSTANCE, new JsonPrimitive("addon:conch")).getOrThrow()).isEqualTo(CONCH.id());
        assertThat(codec.encodeStart(JsonOps.INSTANCE, RuneCarrier.WEAPON.id()).getOrThrow().getAsString()).isEqualTo("weapon");
        assertThat(codec.encodeStart(JsonOps.INSTANCE, CONCH.id()).getOrThrow().getAsString()).isEqualTo("addon:conch");

        assertThat(RuneHolders.nameable(RuneCarrier.WEAPON)).isTrue();
        assertThat(RuneHolders.nameable(CONCH)).isTrue();
        assertThat(RuneHolders.nameable(RuneCarrier.VOID_ARMOR)).isFalse();
        assertThat(RuneHolders.nameable(RuneCarrier.FACE)).isFalse();
        assertThat(RuneHolders.nameable(RuneCarrier.BODY)).isFalse();
    }
}
