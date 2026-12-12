package net.voxelindustry.voidheart.common.content.armor;

import com.mojang.serialization.JavaOps;
import net.voxelindustry.voidheart.common.content.armor.ArmorGrids.Placement;
import net.voxelindustry.voidheart.common.content.armor.ArmorGrids.Refusal;
import net.voxelindustry.voidheart.common.content.armor.LoadShedding.Stage;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.RuneBalance;
import net.voxelindustry.voidheart.common.content.rune.RuneCarrier;
import net.voxelindustry.voidheart.common.content.rune.RuneEffects;
import net.voxelindustry.voidheart.common.content.rune.RuneGrammar;
import net.voxelindustry.voidheart.common.content.rune.SlateSize;
import org.junit.jupiter.api.Test;

import java.util.List;

import static net.voxelindustry.voidheart.common.content.armor.ArmorGridKind.CORE;
import static net.voxelindustry.voidheart.common.content.armor.ArmorGridKind.LIMBS;
import static net.voxelindustry.voidheart.common.content.armor.ArmorModule.ASSAULT_STAFF;
import static net.voxelindustry.voidheart.common.content.armor.ArmorModule.EXOSKELETON_POWER;
import static net.voxelindustry.voidheart.common.content.armor.ArmorModule.RUNE_MOUNT;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The Assault Staff: where it fits, that it reads a staff's slate and keeps it on the frame, that it takes a key, and what its casts cost.
 */
class AssaultStaffTest
{
    // A staff's slate: no trigger, as a staff needs none
    private static final Rune STAFF_BOLT = new Rune(SlateSize.GREATER, List.of(new Rune.Placement(Glyph.FIERY, 0, 0, 0), new Rune.Placement(Glyph.TOUCH, 2, 0, 0)));
    private static final Rune CAST_TOUCH  = new Rune(SlateSize.GREATER, List.of(new Rune.Placement(Glyph.FIERY, 0, 0, 0), new Rune.Placement(Glyph.TOUCH, 2, 0, 0),
            new Rune.Placement(Glyph.CAST, 3, 0, 0)));
    private static final Rune WOUND      = new Rune(SlateSize.GREATER, List.of(new Rune.Placement(Glyph.FIERY, 0, 0, 0), new Rune.Placement(Glyph.TOUCH, 2, 0, 0),
            new Rune.Placement(Glyph.WOUND, 3, 0, 0)));

    private static Placement staff(Rune rune)
    {
        return new Placement(ASSAULT_STAFF, 0, 0, 0, rune);
    }

    @Test
    void itReadsAStaffsSlate_andNoOtherTrigger()
    {
        assertThat(RuneGrammar.flaws(STAFF_BOLT, RuneCarrier.ASSAULT_STAFF)).isEmpty();
        assertThat(RuneGrammar.flaws(CAST_TOUCH, RuneCarrier.ASSAULT_STAFF)).isEmpty();
        assertThat(RuneEffects.resolve(STAFF_BOLT, RuneCarrier.ASSAULT_STAFF)).isEqualTo(RuneEffects.resolve(STAFF_BOLT, RuneCarrier.STAFF));
        assertThat(RuneGrammar.flaws(WOUND, RuneCarrier.ASSAULT_STAFF)).containsExactly(RuneGrammar.Flaw.FOREIGN_TRIGGER);
        assertThat(RuneCarrier.ASSAULT_STAFF.largest()).isEqualTo(RuneCarrier.STAFF.largest());
    }

    @Test
    void oneFitsTheLimbsBesideTheExoskeleton_andNoSecond()
    {
        var turned = new Placement(ASSAULT_STAFF, 2, 0, 1, STAFF_BOLT);
        var grids = ArmorGrids.EMPTY.with(LIMBS, new Placement(EXOSKELETON_POWER, 0, 0, 0)).with(LIMBS, turned);
        assertThat(grids.isValid(LIMBS, turned)).isTrue();
        assertThat(grids.holds(ASSAULT_STAFF)).isTrue();
        assertThat(ArmorGrids.EMPTY.with(LIMBS, staff(STAFF_BOLT)).refusal(LIMBS, new Placement(ASSAULT_STAFF, 0, 2, 0))).isEqualTo(Refusal.SECOND);
        assertThat(ArmorGrids.EMPTY.refusal(CORE, new Placement(ASSAULT_STAFF, 0, 0, 0))).isEqualTo(Refusal.WRONG_GRID);
        assertThat(ASSAULT_STAFF.unique()).isTrue();
    }

    @Test
    void itKeepsItsRuneOnTheFrame()
    {
        var grids = ArmorGrids.EMPTY.with(LIMBS, staff(STAFF_BOLT));
        assertThat(grids.mounts()).containsExactly(staff(STAFF_BOLT));
        var saved = ArmorGrids.CODEC.encodeStart(JavaOps.INSTANCE, grids).getOrThrow();
        assertThat(ArmorGrids.CODEC.parse(JavaOps.INSTANCE, saved).getOrThrow()).isEqualTo(grids);
        assertThat(ASSAULT_STAFF.holdsSlate()).isTrue();
        assertThat(RUNE_MOUNT.holdsSlate()).isTrue();
        assertThat(EXOSKELETON_POWER.holdsSlate()).isFalse();
    }

    @Test
    void itTakesAKeyAfterTheMounts_withOrWithoutTheCastGlyph()
    {
        var stats = new ArmorStats(0, false, false, 0, false, false, false, false);
        var mount = new Placement(RUNE_MOUNT, 0, 0, 0, CAST_TOUCH);
        var keys = ArmorKeys.capabilities(stats, List.of(mount, staff(STAFF_BOLT)));
        assertThat(keys).extracting(ArmorKeys.Capability::module).containsExactly(RUNE_MOUNT, ASSAULT_STAFF);
        assertThat(keys.get(1).mount()).isEqualTo(staff(STAFF_BOLT));
        assertThat(ArmorKeys.capabilities(stats, List.of(staff(CAST_TOUCH)))).hasSize(1);
        // A bare mount slate is no Cast rune, and gets no key
        assertThat(ArmorKeys.capabilities(stats, List.of(new Placement(RUNE_MOUNT, 0, 0, 0, STAFF_BOLT)))).isEmpty();
    }

    @Test
    void aCastCostsAFifthOfAMounts_andIsCutWithTheArc()
    {
        int cost = RuneBalance.castCost(STAFF_BOLT);
        assertThat(ArmorDrain.assaultCost(cost)).isEqualTo(Math.round(ArmorDrain.runeCost(cost) * 0.2));
        assertThat(ArmorDrain.assaultCost(0)).isZero();
        assertThat(ArmorBalance.ASSAULT_WINDUP).isLessThan(RuneBalance.CAST_WINDUP);
        assertThat(Stage.NO_PYLON.keeps(ASSAULT_STAFF)).isTrue();
        assertThat(Stage.NO_ARC.keeps(ASSAULT_STAFF)).isFalse();
    }
}
