package net.voxelindustry.voidheart.common.content.armor;

import net.voxelindustry.voidheart.common.content.armor.LoadShedding.Stage;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.RuneBalance;
import net.voxelindustry.voidheart.common.content.rune.RuneCarrier;
import net.voxelindustry.voidheart.common.content.rune.RunePacking;
import net.voxelindustry.voidheart.common.content.rune.SlateSize;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static net.voxelindustry.voidheart.common.content.armor.ArmorModule.*;
import static org.assertj.core.api.Assertions.assertThat;

class ArmorDrainTest
{
    private static final ArmorStats EVERYTHING = new ArmorStats(1, true, true, 1, true);
    private static final long       CAPACITY   = EVERYTHING.capacity();

    private static long at(double fill)
    {
        return Math.round(CAPACITY * fill);
    }

    @Test
    void shedsInOrderThenGoesLimp()
    {
        assertThat(LoadShedding.stage(CAPACITY, CAPACITY)).isEqualTo(Stage.FULL);
        assertThat(LoadShedding.stage(at(0.24), CAPACITY)).isEqualTo(Stage.LOW);
        assertThat(LoadShedding.stage(at(0.19), CAPACITY)).isEqualTo(Stage.NO_LEVITATION);
        assertThat(LoadShedding.stage(at(0.14), CAPACITY)).isEqualTo(Stage.NO_SPECTRAL);
        assertThat(LoadShedding.stage(at(0.09), CAPACITY)).isEqualTo(Stage.NO_NIGHT_VISION);
        assertThat(LoadShedding.stage(at(0.04), CAPACITY)).isEqualTo(Stage.NO_EXOSKELETON);
        assertThat(LoadShedding.stage(at(0.01), CAPACITY)).isEqualTo(Stage.NO_REGEN);
        assertThat(LoadShedding.stage(1, CAPACITY)).isEqualTo(Stage.NO_REGEN);
        assertThat(LoadShedding.stage(0, CAPACITY)).isEqualTo(Stage.LIMP);
    }

    @Test
    void eachStageKeepsWhatComesAfterItInTheOrder()
    {
        var stages = Stage.values();
        for (int i = 1; i < stages.length; i++)
            for (var module : ArmorModule.values())
                if (!stages[i - 1].keeps(module))
                    assertThat(stages[i].keeps(module)).as("%s once cut stays cut at %s", module, stages[i]).isFalse();

        assertThat(Stage.LOW.keeps(LEVITATION)).isTrue();
        assertThat(Stage.NO_LEVITATION.keeps(LEVITATION)).isFalse();
        assertThat(Stage.NO_LEVITATION.keeps(SPECTRAL_LENS)).isTrue();
        assertThat(Stage.NO_SPECTRAL.keeps(NIGHT_VISION)).isTrue();
        assertThat(Stage.NO_NIGHT_VISION.keeps(EXOSKELETON_POWER)).isTrue();
        assertThat(Stage.NO_EXOSKELETON.regen()).isTrue();
        assertThat(Stage.NO_REGEN.regen()).isFalse();
        assertThat(Stage.LIMP.limp()).isTrue();
        assertThat(Stage.NO_REGEN.limp()).isFalse();
    }

    @Test
    void sightsRunOnlyWhenSwitchedOnFittedAndKept()
    {
        var off = ArmorLoad.of(EVERYTHING, Set.of(), Stage.FULL);
        assertThat(off.nightVision()).isFalse();
        assertThat(off.spectral()).isFalse();
        assertThat(off.exoskeleton()).as("exoskeleton power is passive").isTrue();

        var on = ArmorLoad.of(EVERYTHING, Set.of(NIGHT_VISION, SPECTRAL_LENS), Stage.LOW);
        assertThat(on.nightVision()).isTrue();
        assertThat(on.spectral()).isTrue();

        var shed = ArmorLoad.of(EVERYTHING, Set.of(NIGHT_VISION, SPECTRAL_LENS), Stage.NO_SPECTRAL);
        assertThat(shed.nightVision()).isTrue();
        assertThat(shed.spectral()).isFalse();

        var unfitted = ArmorLoad.of(new ArmorStats(0, false, false, 0, false), Set.of(NIGHT_VISION), Stage.FULL);
        assertThat(unfitted).isEqualTo(ArmorLoad.NONE);
    }

    @Test
    void steadyDrainAddsWhatRuns()
    {
        assertThat(ArmorDrain.perTick(ArmorLoad.NONE)).isEqualTo(ArmorBalance.STANDING_DRAIN);
        var everything = ArmorLoad.of(EVERYTHING, Set.of(NIGHT_VISION, SPECTRAL_LENS), Stage.FULL);
        assertThat(ArmorDrain.perTick(everything)).isEqualTo(ArmorBalance.STANDING_DRAIN + ArmorBalance.EXOSKELETON_DRAIN
                + ArmorBalance.NIGHT_VISION_DRAIN + ArmorBalance.SPECTRAL_DRAIN);
        assertThat(ArmorDrain.perTick(ArmorLoad.of(EVERYTHING, Set.of(), Stage.LIMP))).isZero();
    }

    @Test
    void wingsLiftUntilTheFrameCutsThem()
    {
        assertThat(ArmorLoad.of(EVERYTHING, Set.of(), Stage.LOW).levitation()).as("the wings need no switch").isTrue();
        assertThat(ArmorLoad.of(EVERYTHING, Set.of(), Stage.NO_LEVITATION).levitation()).isFalse();
        assertThat(ArmorLoad.of(new ArmorStats(1, true, true, 1, false), Set.of(), Stage.FULL).levitation()).isFalse();
    }

    @Test
    void flightLastsWhatTheChargeAboveTheCutPaysFor()
    {
        var bare = new ArmorStats(0, false, false, 0, true);
        long drain = ArmorBalance.STANDING_DRAIN + ArmorBalance.LEVITATION_DRAIN;
        float minutes = (ArmorBalance.FRAME_CAPACITY + ArmorBalance.LEVITATION_RESERVE) * (1 - (float) ArmorBalance.SHED_LEVITATION) / drain / 1200F;
        assertThat(bare.flightMinutes()).isEqualTo((float) Math.floor(minutes * 2) / 2);
        assertThat(new ArmorStats(1, false, false, 0, true).flightMinutes()).isGreaterThan(bare.flightMinutes());
        assertThat(new ArmorStats(1, false, false, 0, false).flightMinutes()).isZero();

        // Counted with the fitted sights on, so a frame with both shows no more than it flies with them
        var sighted = new ArmorStats(0, true, true, 0, true);
        long withSights = drain + ArmorBalance.NIGHT_VISION_DRAIN + ArmorBalance.SPECTRAL_DRAIN;
        float sightedMinutes = (ArmorBalance.FRAME_CAPACITY + ArmorBalance.LEVITATION_RESERVE) * (1 - (float) ArmorBalance.SHED_LEVITATION) / withSights / 1200F;
        assertThat(sighted.flightMinutes()).isEqualTo((float) Math.floor(sightedMinutes * 2) / 2).isLessThan(bare.flightMinutes());
    }

    @Test
    void sprintingCostsMoreByTheBlockAndStandingCostsNothing()
    {
        assertThat(ArmorDrain.walking(0, true)).isZero();
        assertThat(ArmorDrain.walking(-1, false)).isZero();
        assertThat(ArmorDrain.walking(1, true)).isGreaterThan(ArmorDrain.walking(1, false));
        assertThat(ArmorDrain.walking(2, false)).isEqualTo(2 * ArmorDrain.walking(1, false));
    }

    @Test
    void legsTakeWhatTheChargePaysForInWholePoints()
    {
        long point = ArmorBalance.FALL_DRAIN_PER_POINT;
        assertThat(ArmorDrain.fallTaken(6, 100 * point)).isEqualTo(6);
        assertThat(ArmorDrain.fallTaken(6, 4 * point + point / 2)).isEqualTo(4);
        assertThat(ArmorDrain.fallTaken(6, point - 1)).isZero();
        assertThat(ArmorDrain.fallTaken(0, 100 * point)).isZero();
        assertThat(ArmorDrain.fallCost(4)).isEqualTo(4 * point);
    }

    @Test
    void frameTakesItsShareOfABlowAsFarAsTheChargePays()
    {
        assertThat(ArmorDrain.guardTaken(10, CAPACITY)).isEqualTo(10 * ArmorBalance.GUARD_SHARE);
        assertThat(ArmorDrain.guardCost(5)).isEqualTo(5 * ArmorBalance.GUARD_DRAIN_PER_POINT);
        assertThat(ArmorDrain.guardTaken(10, 2 * ArmorBalance.GUARD_DRAIN_PER_POINT)).isEqualTo(2);
        assertThat(ArmorDrain.guardTaken(10, 0)).isZero();
        assertThat(ArmorDrain.guardTaken(0, CAPACITY)).isZero();
    }

    @Test
    void framePowersTheSocketedShieldUntilItCutsRegen()
    {
        assertThat(ArmorDrain.shieldRegen(0.2F, Stage.FULL)).isEqualTo(0.2F * ArmorBalance.REGEN_BOOST);
        assertThat(ArmorDrain.shieldRegen(0.2F, Stage.NO_EXOSKELETON)).isEqualTo(0.2F * ArmorBalance.REGEN_BOOST);
        assertThat(ArmorDrain.shieldRegen(0.2F, Stage.NO_REGEN)).isZero();
        assertThat(ArmorDrain.shieldRegen(0.2F, Stage.LIMP)).isZero();
        assertThat(LoadShedding.stage(at(0.019), CAPACITY)).isEqualTo(Stage.NO_REGEN);
    }

    @Test
    void shieldCostsByThePointRefilled()
    {
        assertThat(ArmorDrain.shieldCost(2.5F)).isEqualTo(2.5 * ArmorBalance.REGEN_DRAIN_PER_POINT);
        assertThat(ArmorDrain.shieldCost(0)).isZero();
        assertThat(ArmorDrain.shieldCost(-1)).isZero();
    }

    @Test
    void activeModulesBringTheirOwnReserveAndLeaveTheSortieAlone()
    {
        var bare = new ArmorStats(0, false, false, 0, false);
        var active = new ArmorStats(0, false, false, 0, true, true, true, true, 0);
        assertThat(active.capacity() - bare.capacity()).isEqualTo(ArmorBalance.LEVITATION_RESERVE + ArmorBalance.WALKING_PYLON_RESERVE
                + ArmorBalance.ARC_RESERVE + ArmorBalance.ANCHOR_RESERVE);
        assertThat(active.sortieMinutes()).isEqualTo(bare.sortieMinutes());
        // The sights and exoskeletons bring none: their cost is the sortie itself
        assertThat(new ArmorStats(0, true, true, 2, false).capacity()).isEqualTo(bare.capacity());

        assertThat(ArmorBalance.ARC_RESERVE / ArmorBalance.ARC_DRAIN).isEqualTo(30);
        assertThat(ArmorBalance.ANCHOR_RESERVE / ArmorBalance.ANCHOR_HOLD_DRAIN).isEqualTo(30);
    }

    @Test
    void aMountBringsAnswersOfItsOwnRune()
    {
        var light = RunePacking.pack(List.of(
                        Glyph.FIERY, Glyph.TOUCH,
                        Glyph.CAST),
                RuneCarrier.VOID_ARMOR, SlateSize.GREATER,
                SlateSize.GREATER);
        var heavy = RunePacking.pack(List.of(
                        Glyph.FIERY, Glyph.BURST,
                        Glyph.CAST),
                RuneCarrier.VOID_ARMOR, SlateSize.GREATER,
                SlateSize.GREATER);
        assertThat(light).isNotNull();
        assertThat(heavy).isNotNull();
        assertThat(ArmorDrain.mountReserve(null)).isZero();
        assertThat(ArmorDrain.mountReserve(heavy)).isGreaterThan(ArmorDrain.mountReserve(light));
        assertThat(ArmorDrain.mountReserve(heavy) / ArmorDrain.mountPrice(heavy)).isEqualTo(ArmorBalance.MOUNT_RESERVE_ANSWERS);
        assertThat(ArmorDrain.mountPrice(heavy)).isEqualTo(ArmorDrain.runeCost(RuneBalance.castCost(heavy)));
        // A Wound mount pays half, as an armor piece does
        var wound = RunePacking.pack(List.of(Glyph.FIERY, Glyph.BURST, Glyph.WOUND), RuneCarrier.VOID_ARMOR, SlateSize.GREATER, SlateSize.GREATER);
        assertThat(wound).isNotNull();
        assertThat(ArmorDrain.mountPrice(wound)).isEqualTo(ArmorDrain.runeCost(RuneBalance.armorCost(wound)))
                .isLessThan(ArmorDrain.runeCost(RuneBalance.castCost(wound)));
        assertThat(ArmorDrain.assaultReserve(heavy)).isEqualTo(ArmorBalance.ASSAULT_RESERVE_CASTS
                * ArmorDrain.assaultCost(RuneBalance.castCost(heavy)));
    }

    /** A blow that rends frames gets through one that would hold any other, charged as it may be, but neither ever takes more than there is. */
    @Test
    void aRendingBlowGoesThroughTheFrame()
    {
        float blow = 10;
        assertThat(ArmorDrain.guardTaken(blow, CAPACITY, true)).isEqualTo(blow * ArmorBalance.RENT_GUARD_SHARE).isLessThan(ArmorDrain.guardTaken(blow, CAPACITY));
        assertThat(ArmorDrain.guardTaken(blow, 0, true)).isZero();
        assertThat(ArmorDrain.guardTaken(blow, 150, true)).as("half a point's charge").isEqualTo(0.5F);
        float held = ArmorDrain.platingTaken(blow, 0, CAPACITY, UnderFrame.NONE, true);
        assertThat(held).isEqualTo(blow * ArmorBalance.RENT_PLATING_SHARE).isLessThan(ArmorDrain.platingTaken(blow, 0, CAPACITY));
        assertThat(ArmorDrain.platingTaken(2, 3, CAPACITY, UnderFrame.NONE, true)).isZero();
        assertThat(ArmorDrain.platingTaken(blow, 3, CAPACITY, UnderFrame.NONE, true)).as("a share of what lies past the room").isEqualTo(1.4F);
        assertThat(ArmorDrain.platingTaken(blow, 0, 1_500, UnderFrame.NONE, true)).as("one point's charge").isEqualTo(1);
        assertThat(ArmorDrain.platingTaken(blow, -5, CAPACITY, UnderFrame.NONE, true)).as("a window already past its room").isLessThanOrEqualTo(blow);
    }
}
