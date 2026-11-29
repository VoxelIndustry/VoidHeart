package net.voxelindustry.voidheart.common.content.armor;

import net.voxelindustry.voidheart.common.content.armor.ArmorGrids.Placement;
import net.voxelindustry.voidheart.common.content.armor.LoadShedding.Stage;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static net.voxelindustry.voidheart.common.content.armor.ArmorGridKind.CORE;
import static net.voxelindustry.voidheart.common.content.armor.ArmorGridKind.LIMBS;
import static net.voxelindustry.voidheart.common.content.armor.ArmorModule.ARC_CONDUCTOR;
import static net.voxelindustry.voidheart.common.content.armor.ArmorModule.EXOSKELETON_POWER;
import static net.voxelindustry.voidheart.common.content.armor.ArmorModule.INERTIAL_ANCHOR;
import static net.voxelindustry.voidheart.common.content.armor.ArmorModule.LEVITATION;
import static net.voxelindustry.voidheart.common.content.armor.ArmorModule.WALKING_PYLON;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The inertial anchor, the arc conductor and the walking pylon: where they fit, how a frame running low cuts them, what they cost while on, and which mobs
 * an arc runs through.
 */
class ArmorLateModulesTest
{
    private static ArmorGrids set(ArmorGrids grids, ArmorGridKind kind, ArmorModule module, int x, int y)
    {
        assertThat(grids.refusal(kind, module, x, y, 0)).as("%s at %d,%d in %s", module, x, y, kind).isNull();
        return grids.with(kind, new Placement(module, x, y, 0));
    }

    @Test
    void theLimbsHoldExoskeletonPowerTheAnchorAndTheArcTogether()
    {
        var grids = ArmorGrids.EMPTY;
        grids = set(grids, LIMBS, EXOSKELETON_POWER, 0, 0);
        grids = set(grids, LIMBS, INERTIAL_ANCHOR, 0, 3);
        grids = set(grids, LIMBS, ARC_CONDUCTOR, 2, 0);
        var stats = grids.stats();
        assertThat(stats.exoskeletons()).isEqualTo(1);
        assertThat(stats.inertialAnchor()).isTrue();
        assertThat(stats.arcConductor()).isTrue();
        assertThat(grids.refusal(CORE, INERTIAL_ANCHOR, 0, 0, 0)).isEqualTo(ArmorGrids.Refusal.WRONG_GRID);
    }

    @Test
    void theWalkingPylonSitsUnderTheSocketWithTheWingsOverIt()
    {
        var grids = ArmorGrids.EMPTY;
        grids = set(grids, CORE, LEVITATION, 1, 0);
        grids = set(grids, CORE, WALKING_PYLON, 1, 3);
        assertThat(grids.stats().walkingPylon()).isTrue();
        assertThat(grids.stats().levitation()).isTrue();
        assertThat(grids.refusal(LIMBS, WALKING_PYLON, 0, 0, 0)).isEqualTo(ArmorGrids.Refusal.WRONG_GRID);
    }

    @Test
    void runningLow_cutsTheWingsThenThePylonThenTheArc_andTheAnchorWithTheLegs()
    {
        assertThat(LoadShedding.stage(100, 1000)).isEqualTo(Stage.NO_SPECTRAL);
        assertThat(LoadShedding.stage(170, 1000)).isEqualTo(Stage.NO_PYLON);
        assertThat(LoadShedding.stage(190, 1000)).isEqualTo(Stage.NO_LEVITATION);

        assertThat(Stage.NO_LEVITATION.keeps(WALKING_PYLON)).isTrue();
        assertThat(Stage.NO_PYLON.keeps(WALKING_PYLON)).isFalse();
        assertThat(Stage.NO_PYLON.keeps(ARC_CONDUCTOR)).isTrue();
        assertThat(Stage.NO_ARC.keeps(ARC_CONDUCTOR)).isFalse();
        assertThat(Stage.NO_NIGHT_VISION.keeps(INERTIAL_ANCHOR)).isTrue();
        assertThat(Stage.NO_EXOSKELETON.keeps(INERTIAL_ANCHOR)).isFalse();
    }

    @Test
    void theWalkingPylonCostsOnlyWhileSwitchedOn()
    {
        var stats = new ArmorStats(0, false, false, 0, false, false, false, true);
        long off = ArmorDrain.perTick(ArmorLoad.of(stats, Set.of(), Stage.FULL));
        long on = ArmorDrain.perTick(ArmorLoad.of(stats, Set.of(WALKING_PYLON), Stage.FULL));
        assertThat(on - off).isEqualTo(ArmorBalance.WALKING_PYLON_DRAIN);
        assertThat(ArmorLoad.of(stats, Set.of(WALKING_PYLON), Stage.NO_PYLON).walkingPylon()).isFalse();
    }

    @Test
    void anArcLeapsToTheNearestWithinReach_neverTwice_andStopsAtItsMost()
    {
        var first = new ArcChain.Point(1, 0, 0, 0);
        var near = new ArcChain.Point(2, 3, 0, 0);
        var farther = new ArcChain.Point(3, 7, 0, 0);
        var outOfReach = new ArcChain.Point(4, 20, 0, 0);
        var aside = new ArcChain.Point(5, 3, 0, 3.5);
        var chain = ArcChain.run(first, List.of(farther, near, outOfReach, aside, first), 5, 6, (a, b) -> true);
        assertThat(chain).extracting(ArcChain.Point::id).containsExactly(1, 2, 5, 3);

        var two = ArcChain.run(first, List.of(near, farther, aside), 2, 6, (a, b) -> true);
        assertThat(two).extracting(ArcChain.Point::id).containsExactly(1, 2);
    }

    @Test
    void anArcNeverLeapsThroughAWall()
    {
        var first = new ArcChain.Point(1, 0, 0, 0);
        var walled = new ArcChain.Point(2, 2, 0, 0);
        var open = new ArcChain.Point(3, 4, 0, 0);
        var chain = ArcChain.run(first, List.of(walled, open), 5, 6, (a, b) -> b.id() != 2);
        assertThat(chain).extracting(ArcChain.Point::id).containsExactly(1, 3);
    }
}
