package net.voxelindustry.voidheart.common.content.armor;

import com.mojang.serialization.JavaOps;
import net.voxelindustry.voidheart.common.content.armor.ArmorGrids.Placement;
import net.voxelindustry.voidheart.common.content.armor.ArmorGrids.Refusal;
import net.voxelindustry.voidheart.common.content.armor.LoadShedding.Stage;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.RuneBalance;
import net.voxelindustry.voidheart.common.content.rune.RuneCarrier;
import net.voxelindustry.voidheart.common.content.rune.RuneGrammar;
import net.voxelindustry.voidheart.common.content.rune.SlateSize;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static net.voxelindustry.voidheart.common.content.armor.ArmorGridKind.CORE;
import static net.voxelindustry.voidheart.common.content.armor.ArmorGridKind.LIMBS;
import static net.voxelindustry.voidheart.common.content.armor.ArmorModule.ARC_CONDUCTOR;
import static net.voxelindustry.voidheart.common.content.armor.ArmorModule.LEVITATION;
import static net.voxelindustry.voidheart.common.content.armor.ArmorModule.NIGHT_VISION;
import static net.voxelindustry.voidheart.common.content.armor.ArmorModule.RUNE_MOUNT;
import static net.voxelindustry.voidheart.common.content.armor.ArmorModule.SPECTRAL_LENS;
import static net.voxelindustry.voidheart.common.content.armor.ArmorModule.WALKING_PYLON;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The Rune Mount: where it fits, how many a frame takes, that it keeps its rune on the frame, which mounts get a key and what their runes cost.
 */
class RuneMountTest
{
    //   F F T C .
    //   . F F . .
    private static Rune rune(Glyph element, Glyph trigger)
    {
        return new Rune(SlateSize.GREATER, List.of(new Rune.Placement(element, 0, 0, 0), new Rune.Placement(Glyph.TOUCH, 2, 0, 0),
                new Rune.Placement(trigger, 3, 0, 0)));
    }

    private static final Rune FIERY_CAST     = rune(Glyph.FIERY, Glyph.CAST);
    private static final Rune STILLNESS_CAST = rune(Glyph.STILLNESS, Glyph.CAST);
    private static final Rune FIERY_WOUND    = rune(Glyph.FIERY, Glyph.WOUND);

    private static Placement mount(int x, int y, Rune rune)
    {
        return new Placement(RUNE_MOUNT, x, y, 0, rune);
    }

    private static ArmorGrids set(ArmorGrids grids, ArmorGridKind kind, Placement placement)
    {
        assertThat(grids.refusal(kind, placement)).as("%s in %s", placement, kind).isNull();
        return grids.with(kind, placement);
    }

    @Test
    void theRunesReadOnTheFrame()
    {
        assertThat(RuneGrammar.flaws(FIERY_CAST, RuneCarrier.VOID_ARMOR)).isEmpty();
        assertThat(RuneGrammar.flaws(FIERY_WOUND, RuneCarrier.VOID_ARMOR)).isEmpty();
        assertThat(RuneGrammar.flaws(rune(Glyph.FIERY, Glyph.STRIKE), RuneCarrier.VOID_ARMOR)).containsExactly(RuneGrammar.Flaw.FOREIGN_TRIGGER);
    }

    @Test
    void twoMountsFitTheCoreBesideTheWings_andAThirdIsRefused()
    {
        var grids = ArmorGrids.EMPTY;
        grids = set(grids, CORE, new Placement(LEVITATION, 1, 0, 0));
        grids = set(grids, CORE, mount(0, 3, FIERY_CAST));
        grids = set(grids, CORE, mount(3, 3, FIERY_WOUND));
        assertThat(grids.mounts()).containsExactly(mount(0, 3, FIERY_CAST), mount(3, 3, FIERY_WOUND));

        var two = set(set(ArmorGrids.EMPTY, CORE, mount(0, 0, FIERY_CAST)), CORE, mount(3, 0, FIERY_WOUND));
        assertThat(two.refusal(CORE, mount(0, 3, STILLNESS_CAST))).isEqualTo(Refusal.LIMIT);
        assertThat(two.refusal(LIMBS, RUNE_MOUNT, 0, 0, 0)).isEqualTo(Refusal.WRONG_GRID);
        assertThat(RUNE_MOUNT.unique()).isFalse();
        assertThat(RUNE_MOUNT.limited()).isTrue();
    }

    @Test
    void aMountGivesOnlyItsRunesReserve_andABlankOneHoldsNoRune()
    {
        var grids = ArmorGrids.EMPTY.with(CORE, new Placement(RUNE_MOUNT, 0, 0, 0)).with(CORE, mount(3, 0, FIERY_CAST));
        assertThat(grids.stats()).isEqualTo(new ArmorStats(0, false, false, 0, false, false, false, false, ArmorDrain.mountReserve(FIERY_CAST)));
        assertThat(grids.stats().sortieMinutes()).isEqualTo(ArmorGrids.EMPTY.stats().sortieMinutes());
        assertThat(grids.mounts()).containsExactly(mount(3, 0, FIERY_CAST));
    }

    @Test
    void aThirdMountInTheSavedDataDoesNotWork()
    {
        var grids = ArmorGrids.EMPTY.with(CORE, mount(0, 0, FIERY_CAST)).with(CORE, mount(3, 0, STILLNESS_CAST)).with(CORE, mount(0, 3, FIERY_WOUND));
        assertThat(grids.mounts()).containsExactly(mount(0, 0, FIERY_CAST), mount(3, 0, STILLNESS_CAST));
    }

    @Test
    void theFrameKeepsAMountsRune_andOlderFramesStillRead()
    {
        var grids = ArmorGrids.EMPTY.with(CORE, mount(0, 0, FIERY_CAST)).with(CORE, new Placement(LEVITATION, 1, 3, 0));
        var saved = ArmorGrids.CODEC.encodeStart(JavaOps.INSTANCE, grids).getOrThrow();
        assertThat(ArmorGrids.CODEC.parse(JavaOps.INSTANCE, saved).getOrThrow()).isEqualTo(grids);

        var older = Map.of("core", List.of(Map.of("module", "levitation", "x", 1, "y", 3)));
        assertThat(ArmorGrids.CODEC.parse(JavaOps.INSTANCE, older).getOrThrow().core()).containsExactly(new Placement(LEVITATION, 1, 3, 0));
    }

    @Test
    void castMountsTakeTheKeysAfterTheFramesOwn_andWoundMountsNone()
    {
        var stats = new ArmorStats(0, true, false, 0, false, false, true, false);
        var keys = ArmorKeys.capabilities(stats, List.of(mount(0, 0, FIERY_CAST), mount(3, 0, FIERY_WOUND)));
        assertThat(keys).extracting(ArmorKeys.Capability::module).containsExactly(NIGHT_VISION, ARC_CONDUCTOR, RUNE_MOUNT);
        assertThat(keys.get(2).mount()).isEqualTo(mount(0, 0, FIERY_CAST));
    }

    @Test
    void aFrameWithMoreThanTheKeysHoldLeavesItsLastRuneWithoutOne()
    {
        var stats = new ArmorStats(0, true, true, 0, false, false, true, true);
        var keys = ArmorKeys.capabilities(stats, List.of(mount(0, 0, FIERY_CAST), mount(3, 0, STILLNESS_CAST)));
        assertThat(keys).hasSize(ArmorKeys.KEYS);
        assertThat(keys).extracting(ArmorKeys.Capability::module).containsExactly(NIGHT_VISION, SPECTRAL_LENS, ARC_CONDUCTOR, WALKING_PYLON, RUNE_MOUNT);
        assertThat(keys.getLast().mount()).isEqualTo(mount(0, 0, FIERY_CAST));
    }

    @Test
    void aRuneIsPaidFromTheBattery_andCutWithTheArc()
    {
        int cost = RuneBalance.castCost(FIERY_CAST);
        assertThat(ArmorDrain.runeCost(cost)).isEqualTo(cost * ArmorBalance.RUNE_DRAIN_PER_CHARGE);
        assertThat(Stage.NO_PYLON.keeps(RUNE_MOUNT)).isTrue();
        assertThat(Stage.NO_ARC.keeps(RUNE_MOUNT)).isFalse();
    }
}
