package net.voxelindustry.voidheart.common.addon;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.api.rune.FormDelivery;
import net.voxelindustry.voidheart.api.rune.GlyphRole;
import net.voxelindustry.voidheart.api.rune.RuneEffect;
import net.voxelindustry.voidheart.api.rune.TemperHabit;
import net.voxelindustry.voidheart.common.content.crystal.CrystalHabit;
import net.voxelindustry.voidheart.common.content.rune.RuneOutcome;
import net.voxelindustry.voidheart.common.content.rune.RuneTempering;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The API's rune terms are the mod's own under other names: every effect, tempering and enum crosses over and back unchanged.
 */
class AddonGlyphsTest
{
    @Test
    void theApisEnumsNameTheModsOwn()
    {
        for (var role : GlyphRole.values())
            assertThat(net.voxelindustry.voidheart.common.content.rune.GlyphRole.valueOf(role.name())).isNotNull();
        assertThat(Arrays.stream(FormDelivery.values()).map(Enum::name))
                .containsExactlyElementsOf(Arrays.stream(net.voxelindustry.voidheart.common.content.rune.FormDelivery.values()).map(Enum::name).toList());
        for (var habit : TemperHabit.values())
            assertThat(CrystalHabit.valueOf(habit.name())).isNotNull();
        assertThat(Arrays.stream(RuneEffect.Status.values()).map(Enum::name))
                .containsExactlyElementsOf(Arrays.stream(RuneOutcome.Status.values()).map(Enum::name).toList());
    }

    @Test
    void everyEffectCrossesBack()
    {
        var args = new CompoundTag();
        args.putInt("depth", 3);
        List<RuneOutcome.Effect> effects = List.of(new RuneOutcome.Hurt(4, RuneOutcome.Then.DRAIN, 0.5F, true), new RuneOutcome.Ignite(3),
                new RuneOutcome.Afflict(RuneOutcome.Status.BLEEDING, 40, 1, RuneOutcome.Who.PLAYER), new RuneOutcome.Hold(RuneOutcome.Status.PINNED, 20),
                new RuneOutcome.Fold(30), new RuneOutcome.Strip(), new RuneOutcome.Cleanse(), new RuneOutcome.Heal(2),
                new RuneOutcome.Bless(RuneOutcome.Status.SPEED, 60, 0), new RuneOutcome.Push(1.5), new RuneOutcome.PourBack(7), new RuneOutcome.FoldAround(),
                new RuneOutcome.Gather(), new RuneOutcome.Custom(Identifier.fromNamespaceAndPath("addon", "soak"), args));
        for (var effect : effects)
            assertThat(AddonGlyphs.effect(AddonGlyphs.effect(effect))).as("%s", effect).isEqualTo(effect);
    }

    @Test
    void aTemperingCrossesBack()
    {
        var tempering = RuneTempering.of(Set.of(net.voxelindustry.voidheart.common.content.rune.Glyph.DEEP,
                net.voxelindustry.voidheart.common.content.rune.Glyph.TEETH), true);
        assertThat(AddonGlyphs.tempering(AddonGlyphs.tempering(tempering))).isEqualTo(tempering);
    }
}
