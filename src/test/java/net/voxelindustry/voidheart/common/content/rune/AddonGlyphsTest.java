package net.voxelindustry.voidheart.common.content.rune;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.common.content.apparatus.ComponentShape;
import net.voxelindustry.voidheart.common.content.crystal.CrystalHabit;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import net.voxelindustry.voidheart.common.content.rune.RuneOutcome.Cleanse;
import net.voxelindustry.voidheart.common.content.rune.RuneOutcome.Custom;
import net.voxelindustry.voidheart.common.content.rune.RuneOutcome.Effect;
import net.voxelindustry.voidheart.common.content.rune.RuneOutcome.Heal;
import net.voxelindustry.voidheart.common.content.rune.RuneOutcome.Push;
import net.voxelindustry.voidheart.common.content.rune.behaviour.ElementBehaviour;
import net.voxelindustry.voidheart.common.content.rune.behaviour.FormBehaviour;
import net.voxelindustry.voidheart.common.content.rune.behaviour.TemperBehaviour;
import net.voxelindustry.voidheart.common.content.rune.behaviour.TriggerBehaviour;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Addons' glyphs answer through their behaviours wherever the mod's own are switched over, and forms are told apart by their delivery. The glyphs here are
 * never listed, so no other test meets them.
 */
class AddonGlyphsTest
{
    private static final EssenceType BRINE_ESSENCE = new EssenceType(Identifier.fromNamespaceAndPath("addon", "brine"), "addon.essence.brine", null,
            List.of());

    private static final Custom SOAK = new Custom(Identifier.fromNamespaceAndPath("addon", "soak"), soakTag(3));

    /** Soaks what a rune reaches, more along a line, and quenches with Fiery. */
    private static final Glyph BRINE = Glyph.unlisted(Identifier.fromNamespaceAndPath("addon", "brine"), GlyphRole.ELEMENT, null, ComponentShape.of("##"),
            null, false, RuneBalance.ELEMENT_WEIGHT, null, new ElementBehaviour()
            {
                @Override
                public EssenceType essence()
                {
                    return BRINE_ESSENCE;
                }

                @Override
                public List<Effect> landing(FormDelivery delivery, RuneTempering tempering, RuneColour colour, int link)
                {
                    return List.of(delivery == FormDelivery.BEAM ? new Custom(SOAK.id(), soakTag(5)) : SOAK);
                }

                @Override
                public List<Effect> pulse(RuneTempering tempering)
                {
                    return List.of(new Heal(1));
                }

                @Override
                public Identifier opposed()
                {
                    return Glyph.FIERY.id();
                }
            }, 1000);

    /** Carried as a Bolt, reaching twice as far, and throws back what it strikes. */
    private static final Glyph HARPOON = Glyph.unlisted(Identifier.fromNamespaceAndPath("addon", "harpoon"), GlyphRole.FORM, null, ComponentShape.of("###"),
            null, false, 5, FormDelivery.BOLT, new FormBehaviour()
            {
                @Override
                public RuneTempering temper(RuneTempering tempering)
                {
                    return new RuneTempering(tempering.strength(), tempering.duration(), tempering.range() * 2, tempering.rest(), tempering.speed(),
                            tempering.harms(), tempering.spares(), tempering.wrung(), tempering.bites(), tempering.corruption());
                }

                @Override
                public List<Effect> amend(List<Effect> effects)
                {
                    var amended = new ArrayList<>(effects);
                    amended.add(new Push(1));
                    return amended;
                }
            }, 1001);

    /** Makes a rune half again as strong. */
    private static final Glyph SALTED = Glyph.unlisted(Identifier.fromNamespaceAndPath("addon", "salted"), GlyphRole.TEMPER, CrystalHabit.CLEAR,
            ComponentShape.of("#"), null, false, 2, null, (TemperBehaviour) (tempering, inVoid) -> new RuneTempering(tempering.strength() * 1.5F,
                    tempering.duration(), tempering.range(), tempering.rest(), tempering.speed(), tempering.harms(), tempering.spares(), tempering.wrung(),
                    tempering.bites(), tempering.corruption()), 1002);

    @Test
    void anAddonElementLandsAsItsBehaviourSays()
    {
        assertThat(RuneOutcome.landing(BRINE, Glyph.TOUCH, RuneTempering.PLAIN, RuneColour.PLAIN, 0)).containsExactly(SOAK);
        assertThat(RuneOutcome.landing(BRINE, Glyph.BEAM, RuneTempering.PLAIN, RuneColour.PLAIN, 0)).containsExactly(new Custom(SOAK.id(), soakTag(5)));
        // By default it spreads as it lands, by the Burst's delivery
        assertThat(RuneOutcome.spread(BRINE, RuneTempering.PLAIN)).containsExactly(SOAK);
        assertThat(RuneOutcome.pulse(BRINE, RuneTempering.PLAIN)).containsExactly(new Heal(1));
    }

    @Test
    void scouredItOnlyCleansesAsTheModsOwnDo()
    {
        var scoured = RuneTempering.of(Set.of(Glyph.SCOURED), false);
        assertThat(RuneOutcome.landing(BRINE, Glyph.BOLT, scoured, RuneColour.PLAIN, 0)).containsExactly(new Cleanse());
    }

    @Test
    void anAddonFormIsCarriedByItsDelivery()
    {
        var cast = new RuneEffects.Cast(Glyph.FIERY, HARPOON, Set.of());
        assertThat(cast.flies()).isTrue();
        assertThat(cast.spreads()).isFalse();
        // The mod's own elements tell it apart by its delivery, and the form amends what they do
        var bolt = RuneOutcome.landing(Glyph.STILLNESS, Glyph.BOLT, RuneTempering.PLAIN, RuneColour.PLAIN, 0);
        var harpoon = RuneOutcome.landing(Glyph.STILLNESS, HARPOON, RuneTempering.PLAIN, RuneColour.PLAIN, 0);
        assertThat(harpoon).startsWith(bolt.toArray(Effect[]::new)).endsWith(new Push(1)).hasSize(bolt.size() + 1);
    }

    @Test
    void anAddonFormStretchesTheRuneAsATemperDoes()
    {
        var harpoon = RuneTempering.of(new RuneEffects.Cast(Glyph.FIERY, HARPOON, Set.of()), false);
        assertThat(harpoon.range()).isEqualTo(2);
        var bolt = RuneOutcome.reach(new RuneEffects.Cast(Glyph.FIERY, Glyph.BOLT, Set.of()), RuneTempering.PLAIN);
        assertThat(RuneOutcome.reach(new RuneEffects.Cast(Glyph.FIERY, HARPOON, Set.of()), harpoon).reach()).isEqualTo(bolt.reach() * 2);
    }

    @Test
    void anAddonTemperStretchesAfterTheModsOwn()
    {
        var searing = RuneTempering.of(Set.of(Glyph.SEARING), false);
        var both = RuneTempering.of(Set.of(Glyph.SEARING, SALTED), false);
        assertThat(both.strength()).isEqualTo(searing.strength() * 1.5F);
        assertThat(both.duration()).isEqualTo(searing.duration());
    }

    @Test
    void anAddonTemperSharingAHabitIsPricedWithTheModsOwn()
    {
        var own = Glyph.of(GlyphRole.TEMPER).stream().filter(temper -> temper.habit() == SALTED.habit()).findFirst().orElseThrow();
        var price = GravingPrice.of(List.of(new Rune.Placement(own, 0, 0, 0), new Rune.Placement(SALTED, 1, 0, 0)));

        assertThat(price.shards()).isEqualTo(Map.of(own, RuneBalance.cost(own).amount() + RuneBalance.cost(SALTED).amount()));
    }

    @Test
    void anAddonElementIsQuenchedByWhatItNames()
    {
        assertThat(RuneEffects.opposed(BRINE)).isSameAs(Glyph.FIERY);
        assertThat(RuneEffects.quenches(BRINE, Glyph.FIERY)).isTrue();
    }

    @Test
    void theModsOwnFormsHaveTheirOwnDelivery()
    {
        for (var form : Glyph.of(GlyphRole.FORM))
            assertThat(form.delivery()).as("%s", form).isNotNull().extracting(Enum::name).isEqualTo(form.name());
        for (var glyph : Glyph.values())
            if (glyph.role() != GlyphRole.FORM)
                assertThat(glyph.delivery()).as("%s", glyph).isNull();
    }

    @Test
    void aBehaviourMustFitItsRole()
    {
        var id = Identifier.fromNamespaceAndPath("addon", "misfit");
        var shape = ComponentShape.of("#");
        assertThatThrownBy(() -> Glyph.unlisted(id, GlyphRole.ELEMENT, null, shape, null, false, 0, null, TriggerBehaviour.NONE, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Glyph.unlisted(id, GlyphRole.FORM, null, shape, null, false, 0, null, FormBehaviour.NONE, 0))
                .as("a form needs a delivery").isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Glyph.unlisted(id, GlyphRole.TRIGGER, null, shape, null, false, 0, FormDelivery.BOLT, TriggerBehaviour.NONE, 0))
                .as("only a form has a delivery").isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Glyph.unlisted(id, GlyphRole.TEMPER, null, shape, null, false, 0, null, (TemperBehaviour) (t, v) -> t, 0))
                .as("a temper is paid in a habit").isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Glyph.unlisted(id, GlyphRole.TARGET, null, shape, null, false, 0, null, TriggerBehaviour.NONE, 0))
                .as("targets are the mod's own").isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void aCustomEffectIsAValue()
    {
        assertThat(new Custom(SOAK.id(), soakTag(3))).isEqualTo(SOAK);
        var args = SOAK.args();
        args.putInt("depth", 9);
        assertThat(SOAK.args().getIntOr("depth", 0)).as("its arguments can't be changed from outside").isEqualTo(3);
    }

    private static CompoundTag soakTag(int depth)
    {
        var tag = new CompoundTag();
        tag.putInt("depth", depth);
        return tag;
    }
}
