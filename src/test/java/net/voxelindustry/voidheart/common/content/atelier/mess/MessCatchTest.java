package net.voxelindustry.voidheart.common.content.atelier.mess;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.atelier.KernacianMessModel;
import net.voxelindustry.voidheart.client.render.atelier.KernacianMessRenderState;
import net.voxelindustry.voidheart.common.content.atelier.mess.MessCatch.Arm;
import net.voxelindustry.voidheart.common.content.atelier.mess.MessCatch.Phase;
import net.voxelindustry.voidheart.common.content.atelier.mess.MessTactics.Action;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class MessCatchTest
{
    private static final double FEET = 1.501;
    private static final Vec3 AHEAD = new Vec3(0, 0, 1), UP = new Vec3(0, 1, 0);

    /** What the server has in its hand is where the model holds it, whichever arm it is, wherever that points and whichever way it faces. */
    @Test
    void theHandIsWhereTheModelDrawsIt()
    {
        var model = new KernacianMessModel(KernacianMessModel.createBodyLayer().bakeRoot());
        for (var arm : new Arm[] { Arm.UPPER_LEFT, Arm.LOWER_LEFT, Arm.LOWER_RIGHT })
            for (float yaw : new float[] { 0, 70, -135 })
                for (var way : new Vec3[] { AHEAD, UP, new Vec3(1, 0.4, 0.3), new Vec3(-0.5, -0.3, 1), new Vec3(0.1, 1, -0.6) })
                {
                    var state = new KernacianMessRenderState();
                    state.action = Action.STALKING;
                    state.bodyRot = yaw;
                    state.catching = 1;
                    state.catchArm = arm.ordinal();
                    state.catchWay = way.normalize();
                    var drawn = new Vector3f();
                    model.hand(state, drawn);
                    var at = new Vec3(-drawn.x, FEET - drawn.y, drawn.z).yRot((180 - yaw) * Mth.DEG_TO_RAD);
                    var expected = MessCatch.shoulder(yaw, arm).add(way.normalize().scale(MessCatch.REACH));
                    assertThat(at.distanceTo(expected)).as("%s at yaw %s toward %s: drawn %s, held %s", arm, yaw, way, at, expected).isCloseTo(0, within(0.1));
                }
    }

    /** It points at what comes, ends its swing pointing where it throws, and between the two goes back over its shoulder, never jumping. */
    @Test
    void theArmWindsBackThenSwingsAtItsMark()
    {
        for (var from : new Vec3[] { AHEAD, UP, new Vec3(0, 0, -1), new Vec3(1, 0, 0) })
        {
            assertThat(MessCatch.way(Phase.REACHING, 3, from, AHEAD)).isEqualTo(from);
            assertThat(MessCatch.way(Phase.HOLDING, 0, from, AHEAD).distanceTo(from)).isCloseTo(0, within(1e-6));
            assertThat(MessCatch.way(Phase.HOLDING, MessCatch.HOLD, from, AHEAD).distanceTo(AHEAD)).isCloseTo(0, within(1e-6));
            assertThat(MessCatch.way(Phase.THROWN, 0, from, AHEAD)).isEqualTo(AHEAD);
            var wound = MessCatch.way(Phase.HOLDING, MessCatch.HOLD - MessCatch.SWING, from, AHEAD);
            assertThat(wound.y).isGreaterThan(0.7);
            assertThat(wound.z).isNegative();
            var last = from;
            for (double ticks = 0; ticks <= MessCatch.HOLD; ticks += 0.25)
            {
                var way = MessCatch.way(Phase.HOLDING, ticks, from, AHEAD);
                assertThat(way.length()).isCloseTo(1, within(1e-6));
                assertThat(way.distanceTo(last)).as("%s ticks in from %s", ticks, from).isLessThan(0.45);
                last = way;
            }
        }
    }

    /** Its arm is free for it only while it fights on its feet, and it never takes it from the blow it is in. */
    @Test
    void itCatchesWithAnArmItsBlowsDontNeed()
    {
        assertThat(MessCatch.catches(Action.STALKING, false)).isTrue();
        assertThat(MessCatch.catches(Action.STALKING, true)).isFalse();
        for (var busy : new Action[] { Action.DORMANT, Action.WAKING, Action.CROUCH, Action.LEAP, Action.WEDGED, Action.OPENING, Action.BEAM, Action.SPIN_CUT })
            assertThat(MessCatch.catches(busy, false)).as("%s", busy).isFalse();
        assertThat(MessCatch.arm(Action.STALKING, false)).isEqualTo(Arm.UPPER_LEFT);
        assertThat(MessCatch.arm(Action.HAMMER, true)).isEqualTo(Arm.UPPER_LEFT);
        assertThat(MessCatch.arm(Action.TWIN_CUT, false)).isEqualTo(Arm.LOWER_LEFT);
        assertThat(MessCatch.arm(Action.TWIN_CUT, true)).isEqualTo(Arm.LOWER_RIGHT);
    }

    /** Whoever runs as soon as it settles on where to throw a star is most of its blast away from there when it is thrown. */
    @Test
    void aThrownStarLeavesTimeToRun()
    {
        double sprint = 0.28;
        assertThat((MessCatch.HOLD - MessCatch.STAR_LOCK) * sprint).isGreaterThan(2.5);
        assertThat(MessCatch.STAR_LOCK).isLessThan(MessCatch.ANVIL_LOCK);
        assertThat(MessCatch.ANVIL_LOCK).isLessThanOrEqualTo(MessCatch.HOLD - MessCatch.SWING);
    }
}
