package net.voxelindustry.voidheart.common.content.palatine.mask;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class KeeperMaskRulesTest
{
    @Test
    void anUnheardBlowLandsManyTimesOverButNeverPastItsMost()
    {
        assertEquals(24, UnheardBlow.weigh(6), 1e-4);
        assertEquals(40 + UnheardBlow.MOST, UnheardBlow.weigh(40), 1e-4);
    }

    @Test
    void onlyWhatComesAtTheFrontIsTurned()
    {
        // Yaw 0 faces south, 90 west
        assertTrue(WallGuard.fromFront(0, 0, 3));
        assertTrue(WallGuard.fromFront(0, 2, 2));
        assertFalse(WallGuard.fromFront(0, 3, 0));
        assertFalse(WallGuard.fromFront(0, 0, -3));
        assertTrue(WallGuard.fromFront(90, -3, 0));
        assertFalse(WallGuard.fromFront(90, 3, 0));
        assertTrue(WallGuard.fromFront(-270, -3, 0));
        assertFalse(WallGuard.fromFront(0, 0, 0));
    }

    @Test
    void onlyAFastFallOrGlideStoops()
    {
        assertTrue(MaskStoop.stoops(0, -0.8, 0, false, false));
        // A jump lands slower than that, and a sprint is no glide
        assertFalse(MaskStoop.stoops(0.3, -0.5, 0, false, false));
        assertFalse(MaskStoop.stoops(0.9, 0, 0, false, false));
        assertTrue(MaskStoop.stoops(0.9, 0.1, 0, true, false));
        assertFalse(MaskStoop.stoops(0, -0.8, 0, false, true));
        // Carried off by a portal
        assertFalse(MaskStoop.stoops(0, -60, 0, false, false));
        assertEquals(MaskStoop.LEAST, MaskStoop.damage(0.3), 1e-4);
        assertTrue(MaskStoop.damage(1.5) > MaskStoop.damage(1));
        assertEquals(MaskStoop.MOST, MaskStoop.damage(7), 1e-4);
    }

    @Test
    void aStoopStrikesOnlyWhatLiesAlongItsWay()
    {
        var stooping = new AABB(-0.3, 0, -0.3, 0.3, 1.8, 0.3);
        var step = new Vec3(2, 0, 2);
        assertTrue(MaskStoop.passes(stooping, step, standing(1.5, 1.5)));
        assertTrue(MaskStoop.passes(stooping, step, standing(-1.5, -1.5)));
        // In the box round the step, but well off to the side of it
        assertFalse(MaskStoop.passes(stooping, step, standing(0, 4)));
        assertFalse(MaskStoop.passes(stooping, step, standing(-2, 2)));
        assertFalse(MaskStoop.passes(stooping, step, standing(5, 5)));
    }

    private static AABB standing(double x, double z)
    {
        return new AABB(x - 0.3, 0, z - 0.3, x + 0.3, 1.95, z + 0.3);
    }

    @Test
    void theReflectionStandsAcrossAndStrikesEveryThirdBlow()
    {
        assertFalse(MirrorStance.strikes(0));
        assertFalse(MirrorStance.strikes(2));
        assertTrue(MirrorStance.strikes(3));
        assertTrue(MirrorStance.strikes(6));
        // A sweep's blows on others count with the one that swung it
        assertTrue(MirrorStance.passes(false, 0));
        assertFalse(MirrorStance.passes(true, 0));
        assertFalse(MirrorStance.passes(false, 1));
        assertEquals(2, MirrorStance.off(2, 0.3), 1e-9);
        assertEquals(0.3 + MirrorStance.NEAREST, MirrorStance.off(0.2, 0.3), 1e-9);
        // Never within a foe however wide
        assertEquals(6 + MirrorStance.NEAREST, MirrorStance.off(2, 6), 1e-9);
        assertTrue(MirrorStance.before(0, 2, 0.3, 0, 1));
        assertFalse(MirrorStance.before(0, -2, 0.3, 0, 1));
        assertFalse(MirrorStance.before(0, 5, 0.3, 0, 1));
        assertTrue(MirrorStance.before(2, 1.5, 0.3, 0, 1));
    }

    @Test
    void theHandsComeCloseHoldAndDrawBack()
    {
        assertEquals(0, WallHands.out(0, 0), 1e-4);
        assertEquals(0, WallHands.grip(WallHands.COMES, 0), 1e-4);
        int held = WallHands.COMES + WallHands.CLOSES;
        assertEquals(1, WallHands.out(held, 0), 1e-4);
        assertEquals(1, WallHands.grip(held, 0), 1e-4);
        assertFalse(WallHands.done(held));
        assertTrue(WallHands.done(held + WallHands.HOLDS));
        // They open before they draw back
        assertTrue(WallHands.grip(60, 2) < WallHands.out(60, 2));
        assertEquals(0, WallHands.out(60, WallHands.DRAWS), 1e-4);
    }
}
