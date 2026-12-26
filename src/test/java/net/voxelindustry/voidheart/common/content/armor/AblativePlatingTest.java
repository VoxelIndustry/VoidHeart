package net.voxelindustry.voidheart.common.content.armor;

import net.voxelindustry.voidheart.common.content.armor.ArmorGrids.Placement;
import net.voxelindustry.voidheart.common.content.armor.LoadShedding.Stage;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static net.voxelindustry.voidheart.common.content.armor.ArmorGridKind.CORE;
import static net.voxelindustry.voidheart.common.content.armor.ArmorGridKind.LIMBS;
import static net.voxelindustry.voidheart.common.content.armor.ArmorModule.ABLATIVE_PLATING;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class AblativePlatingTest
{
    private static final double HEIGHT = ArmorBalance.WEARER_HEIGHT;
    private static final float  ROOM   = ArmorBalance.PLATING_THRESHOLD;

    @Test
    void takesWhatLiesPastTheThreshold()
    {
        assertThat(ArmorDrain.platingTaken(17.3F, ROOM, Long.MAX_VALUE)).isCloseTo(17.3F - ROOM, within(1E-4F));
        assertThat(ArmorDrain.platingTaken(ROOM, ROOM, Long.MAX_VALUE)).isZero();
        assertThat(ArmorDrain.platingTaken(ROOM / 2, ROOM, Long.MAX_VALUE)).isZero();
    }

    @Test
    void holdsManySmallBlowsAsOneHeavyOne()
    {
        var window = new PlatingWindow();
        float lost = 0;
        for (int tick = 0; tick < ArmorBalance.PLATING_WINDOW; tick += 5)
        {
            float let = 2 - ArmorDrain.platingTaken(2, window.room(tick), Long.MAX_VALUE);
            window.lose(tick, let);
            lost += let;
        }
        assertThat(lost).isCloseTo(ROOM, within(1E-4F));
        // The first blow, of 2, is forgotten a window after it landed, and the second, of 1, five ticks later
        assertThat(window.room(ArmorBalance.PLATING_WINDOW - 1)).isZero();
        assertThat(window.room(ArmorBalance.PLATING_WINDOW)).isCloseTo(2, within(1E-4F));
        assertThat(window.room(ArmorBalance.PLATING_WINDOW + 5)).isCloseTo(ROOM, within(1E-4F));
    }

    @Test
    void forgetsBlowsFromBeforeTheClockWasSetBack()
    {
        var window = new PlatingWindow();
        window.lose(1000, ROOM);
        assertThat(window.room(10)).isEqualTo(ROOM);
    }

    @Test
    void takesOnlyAsMuchAsTheChargePays()
    {
        long threePoints = 3 * ArmorBalance.PLATING_DRAIN_PER_POINT;
        assertThat(ArmorDrain.platingTaken(30, ROOM, threePoints)).isCloseTo(3, within(1E-4F));
        assertThat(ArmorDrain.platingTaken(30, ROOM, 0)).isZero();
        assertThat(ArmorDrain.platingCost(ArmorDrain.platingTaken(30, ROOM, threePoints))).isEqualTo(threePoints);
    }

    @Test
    void fitsTheCoreOnceAndBringsItsReserve()
    {
        var grids = ArmorGrids.EMPTY.with(CORE, new Placement(ABLATIVE_PLATING, 3, 0, 0));
        var stats = grids.stats();
        assertThat(stats.ablativePlating()).isTrue();
        assertThat(stats.capacity() - new ArmorStats(0, false, false, 0, false).capacity()).isEqualTo(ArmorBalance.PLATING_RESERVE);
        assertThat(grids.refusal(LIMBS, ABLATIVE_PLATING, 0, 0, 0)).isEqualTo(ArmorGrids.Refusal.WRONG_GRID);
        assertThat(ABLATIVE_PLATING.unique()).isTrue();
    }

    @Test
    void goesWithTheExoskeletonPower()
    {
        var stats = ArmorGrids.EMPTY.with(CORE, new Placement(ABLATIVE_PLATING, 3, 0, 0)).stats();
        assertThat(ArmorLoad.of(stats, Set.of(), Stage.NO_NIGHT_VISION).plating()).isTrue();
        assertThat(ArmorLoad.of(stats, Set.of(), Stage.NO_EXOSKELETON).plating()).isFalse();
        assertThat(ArmorLoad.of(stats, Set.of(), Stage.LIMP).plating()).isFalse();
        assertThat(ArmorLoad.of(new ArmorStats(1, false, false, 0, false), Set.of(), Stage.FULL).plating()).isFalse();
    }

    @Test
    void strikesThePlateOnTheSideTheBlowCameFrom()
    {
        // Facing south, along +z: the wearer's right is west, along -x
        assertThat(PlatingPlate.facing(0, 0, 0, 3, HEIGHT)).isEqualTo(PlatingPlate.CHEST);
        assertThat(PlatingPlate.facing(0, 0.5, 0, 3, HEIGHT)).isEqualTo(PlatingPlate.CHEST);
        assertThat(PlatingPlate.facing(0, -3, 0, 0.5, HEIGHT)).isEqualTo(PlatingPlate.RIGHT_SHOULDER);
        assertThat(PlatingPlate.facing(0, 3, 0, 0.5, HEIGHT)).isEqualTo(PlatingPlate.LEFT_SHOULDER);
        // Facing east, along +x: the wearer's right is south
        assertThat(PlatingPlate.facing(-90, 3, 0, 0, HEIGHT)).isEqualTo(PlatingPlate.CHEST);
        assertThat(PlatingPlate.facing(-90, 0, 0, 3, HEIGHT)).isEqualTo(PlatingPlate.RIGHT_SHOULDER);
        // From high over the frame, a shoulder takes it, and from behind, a little to either side, the chest's plate still does
        assertThat(PlatingPlate.facing(0, -0.3, HEIGHT, 1, HEIGHT)).isEqualTo(PlatingPlate.RIGHT_SHOULDER);
        assertThat(PlatingPlate.facing(0, 0, 0, -3, HEIGHT)).isEqualTo(PlatingPlate.CHEST);
        assertThat(PlatingPlate.facing(0, 0.5, 0, -3, HEIGHT)).isEqualTo(PlatingPlate.CHEST);
        assertThat(PlatingPlate.facing(0, -0.5, 0, -3, HEIGHT)).isEqualTo(PlatingPlate.CHEST);
    }
}
