package net.voxelindustry.voidheart.common.content.marionette;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class MarionetteRigTest
{
    private static final Vec3 FEET = new Vec3(10.5, 64, -3.5);
    private static final double OPEN = Double.POSITIVE_INFINITY;

    @Test
    void kinds_carryTwoToFourStrings()
    {
        assertThat(MarionetteRig.Kind.DANCER.strings()).isEqualTo(2);
        assertThat(MarionetteRig.Kind.SOLDIER.strings()).isEqualTo(3);
        assertThat(MarionetteRig.Kind.JESTER.strings()).isEqualTo(4);
        assertThat(MarionetteRig.Kind.JESTER.allCut()).isEqualTo(0b1111);
    }

    @Test
    void toWorld_turnsRightAndForwardWithTheBody()
    {
        // Facing +z at yaw 0, its right lies toward -x
        var right = MarionetteRig.toWorld(1, 0, 0, 0, MarionetteRig.Sag.NONE);
        assertThat(right.x).isCloseTo(-1, within(1e-6));
        assertThat(right.z).isCloseTo(0, within(1e-6));
        var forward = MarionetteRig.toWorld(0, 0, 1, 0, MarionetteRig.Sag.NONE);
        assertThat(forward.z).isCloseTo(1, within(1e-6));

        // Facing -x at yaw 90
        var turned = MarionetteRig.toWorld(0, 0, 1, 90, MarionetteRig.Sag.NONE);
        assertThat(turned.x).isCloseTo(-1, within(1e-6));
        assertThat(turned.z).isCloseTo(0, within(1e-6));
    }

    @Test
    void sag_rollsTowardTheCutSideAndPitchesForAHead()
    {
        var kind = MarionetteRig.Kind.SOLDIER;
        assertThat(MarionetteRig.sag(kind, 0)).isEqualTo(MarionetteRig.Sag.NONE);
        assertThat(MarionetteRig.sag(kind, 0b010).roll()).isPositive();
        assertThat(MarionetteRig.sag(kind, 0b100).roll()).isNegative();
        assertThat(MarionetteRig.sag(kind, 0b001).pitch()).isPositive();
        // Both hands gone: level, but slumped
        var both = MarionetteRig.sag(kind, 0b110);
        assertThat(both.roll()).isZero();
        assertThat(both.pitch()).isPositive();

        // A sag to its right lowers its right hand's anchor
        var anchor = kind.anchors().get(1);
        var level = MarionetteRig.toWorld(anchor.right(), anchor.up(), anchor.forward(), 0, MarionetteRig.Sag.NONE);
        var sagged = MarionetteRig.toWorld(anchor.right(), anchor.up(), anchor.forward(), 0, MarionetteRig.sag(kind, 0b010));
        assertThat(sagged.x).isLessThan(level.x);
    }

    @Test
    void line_risesItsFullLengthUnderAnOpenSky()
    {
        var line = MarionetteRig.line(MarionetteRig.Kind.DANCER, 0, FEET, 0, MarionetteRig.Sag.NONE, Vec3.ZERO, OPEN);
        assertThat(line.top()).isEqualTo(line.fullTop());
        assertThat(line.top().y - line.bottom().y).isCloseTo(MarionetteBalance.STRING_LENGTH, within(1e-9));
        // It leans in toward the bar over the middle of the body
        assertThat(Math.abs(line.top().x - FEET.x)).isLessThan(Math.abs(line.bottom().x - FEET.x));
    }

    @Test
    void line_endsAtACeilingAndFadesFromOpaqueToNothing()
    {
        var open = MarionetteRig.line(MarionetteRig.Kind.SOLDIER, 1, FEET, 30, MarionetteRig.Sag.NONE, Vec3.ZERO, OPEN);
        double ceiling = open.bottom().y + 1.5;
        var line = MarionetteRig.line(MarionetteRig.Kind.SOLDIER, 1, FEET, 30, MarionetteRig.Sag.NONE, Vec3.ZERO, ceiling);

        assertThat(line.top().y).isCloseTo(ceiling, within(1e-9));
        assertThat(line.alphaAt(0)).isEqualTo(1);
        // Cut off by the ceiling partway up its fade, it still shows faintly where it vanishes
        assertThat(line.alphaAt(1)).isCloseTo((float) (1 - 1.5 / MarionetteBalance.STRING_LENGTH), within(1e-5F));
        assertThat(open.alphaAt(1)).isZero();
    }

    @Test
    void line_underALowCeilingHasNoLength()
    {
        var line = MarionetteRig.line(MarionetteRig.Kind.SOLDIER, 0, FEET, 0, MarionetteRig.Sag.NONE, Vec3.ZERO, FEET.y + 1);
        assertThat(line.length()).isZero();
    }

    @Test
    void sway_leadsTheBodyButNeverLaysTheStringsDown()
    {
        var slow = MarionetteRig.sway(new Vec3(0.05, 0, 0));
        assertThat(slow.x).isCloseTo(0.05 * MarionetteBalance.SWAY_LEAD, within(1e-9));
        var fast = MarionetteRig.sway(new Vec3(3, 0.5, 4));
        assertThat(fast.length()).isCloseTo(MarionetteBalance.MAX_SWAY, within(1e-9));
        assertThat(fast.y).isZero();

        // The bar follows where it is drawn: the string's top leans the way it moves
        var line = MarionetteRig.line(MarionetteRig.Kind.DANCER, 0, FEET, 0, MarionetteRig.Sag.NONE, slow, OPEN);
        var still = MarionetteRig.line(MarionetteRig.Kind.DANCER, 0, FEET, 0, MarionetteRig.Sag.NONE, Vec3.ZERO, OPEN);
        assertThat(line.top().x).isGreaterThan(still.top().x);
    }

    @Test
    void crosses_findsABoxTheStringPassesThroughOnly()
    {
        var line = MarionetteRig.line(MarionetteRig.Kind.SOLDIER, 0, FEET, 0, MarionetteRig.Sag.NONE, Vec3.ZERO, OPEN);
        var middle = line.bottom().lerp(line.top(), 0.5);
        assertThat(MarionetteRig.crosses(line, new AABB(middle, middle).inflate(0.2))).isTrue();
        assertThat(MarionetteRig.crosses(line, new AABB(middle, middle).inflate(0.2).move(1, 0, 0))).isFalse();
        // Above where it fades out there is no string to cut
        assertThat(MarionetteRig.crosses(line, new AABB(line.top(), line.top()).inflate(0.2).move(0, 1, 0))).isFalse();
    }

    @Test
    void hitBox_coversTheThreadWithRoomToAim()
    {
        var line = MarionetteRig.line(MarionetteRig.Kind.JESTER, 2, FEET, 45, MarionetteRig.Sag.NONE, Vec3.ZERO, OPEN);
        var box = MarionetteRig.hitBox(line);
        for (int step = 0; step < 10; step++)
            assertThat(box.contains(line.bottom().lerp(line.top(), step / 10.0))).isTrue();
        assertThat(box.getYsize()).isCloseTo(MarionetteBalance.STRING_LENGTH, within(1e-9));
        assertThat(box.getXsize()).isGreaterThanOrEqualTo(MarionetteBalance.STRING_HIT_WIDTH);
    }

    @Test
    void speedShare_dropsWithEachCutString()
    {
        var kind = MarionetteRig.Kind.JESTER;
        assertThat(MarionetteRig.speedShare(kind, 0)).isEqualTo(1);
        assertThat(MarionetteRig.speedShare(kind, 0b0001)).isLessThan(1);
        assertThat(MarionetteRig.speedShare(kind, 0b0111)).isLessThan(MarionetteRig.speedShare(kind, 0b0001));
        assertThat(MarionetteRig.speedShare(kind, 0b0111)).isGreaterThan(0);
    }

    @Test
    void stepPulse_lurchesThenRestsAndAveragesNearFullSpeed()
    {
        assertThat(MarionetteRig.stepPulse(0)).isEqualTo(MarionetteBalance.LURCH_SPEED);
        assertThat(MarionetteRig.stepPulse(MarionetteBalance.STEP_TICKS - 1)).isEqualTo(MarionetteBalance.REST_SPEED);
        assertThat(MarionetteRig.stepPulse(-1)).isEqualTo(MarionetteBalance.REST_SPEED);

        double sum = 0;
        for (int tick = 0; tick < MarionetteBalance.STEP_TICKS; tick++)
            sum += MarionetteRig.stepPulse(tick);
        assertThat(sum / MarionetteBalance.STEP_TICKS).isBetween(0.9, 1.1);
    }

    @Test
    void cutCount_countsEachCutStringOnce()
    {
        assertThat(MarionetteRig.cutCount(0)).isZero();
        assertThat(MarionetteRig.cutCount(0b101)).isEqualTo(2);
        assertThat(MarionetteRig.isCut(0b101, 2)).isTrue();
        assertThat(MarionetteRig.isCut(0b101, 1)).isFalse();
    }

    @Test
    void sweep_cutsTheNearestStringAlone_withoutSweepingEdge()
    {
        var crossed = java.util.List.of("near", "middle", "far");
        assertThat(MarionetteRig.sweepCuts(crossed, false, 0, () -> 0.0)).containsExactly("near");
        assertThat(MarionetteRig.sweepCuts(crossed, true, 0, () -> 0.0)).as("the blow already cut one").isEmpty();
        assertThat(MarionetteRig.sweepCuts(java.util.List.of(), false, 3, () -> 0.0)).isEmpty();
    }

    @Test
    void sweepingEdge_givesEachOtherStringItsChance()
    {
        var crossed = java.util.List.of("near", "middle", "far");
        // A roll under each level's chance cuts, one at or over it spares
        double chance = MarionetteBalance.SWEEP_EXTRA_CHANCE_PER_LEVEL * 2;
        assertThat(MarionetteRig.sweepCuts(crossed, false, 2, () -> chance - 0.01)).containsExactly("near", "middle", "far");
        assertThat(MarionetteRig.sweepCuts(crossed, false, 2, () -> chance)).containsExactly("near");
        assertThat(MarionetteRig.sweepCuts(crossed, true, 2, () -> chance - 0.01)).as("every string by chance alone after a blow on one").containsExactly("near", "middle", "far");

        var random = new java.util.Random(5);
        int extra = 0;
        int sweeps = 4000;
        for (int sweep = 0; sweep < sweeps; sweep++)
            extra += MarionetteRig.sweepCuts(crossed, false, 3, random::nextDouble).size() - 1;
        assertThat(extra / (double) (sweeps * 2)).isCloseTo(Math.min(1, 3 * MarionetteBalance.SWEEP_EXTRA_CHANCE_PER_LEVEL), within(0.03));
    }
}
