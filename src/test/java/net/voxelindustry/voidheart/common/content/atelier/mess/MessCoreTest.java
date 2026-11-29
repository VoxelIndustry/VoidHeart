package net.voxelindustry.voidheart.common.content.atelier.mess;

import net.voxelindustry.voidheart.client.render.atelier.KernacianMessModel;
import net.voxelindustry.voidheart.client.render.atelier.KernacianMessRenderState;
import net.voxelindustry.voidheart.common.content.atelier.mess.MessTactics.Action;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import static net.voxelindustry.voidheart.common.content.atelier.mess.AtelierBalance.CORE_HALF;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class MessCoreTest
{
    /** How far the model may draw the core from where the server looks for it, in blocks: well inside the core's box. */
    private static final double AGREES_WITHIN = 0.1;
    /** The model's feet stand this far below its own origin, in blocks. */
    private static final double FEET = 1.501;

    /** The core the server finds blows on is where the model draws it, standing, wedged after a leap and firing its beam. */
    @Test
    void theCoreIsWhereTheModelDrawsIt()
    {
        var model = new KernacianMessModel(KernacianMessModel.createBodyLayer().bakeRoot());
        for (var action : new Action[] { Action.STALKING, Action.WEDGED, Action.BEAM })
        {
            var state = new KernacianMessRenderState();
            state.action = action;
            state.coreOpen = true;
            state.actionTicks = 5;
            var drawn = new Vector3f();
            model.core(state, drawn);
            // Facing south the model's front, its -z, is the world's +z
            var expected = MessCore.centre(0, 0, 0, 0, action);
            assertThat(FEET - drawn.y).as("%s height", action).isCloseTo(expected[1], within(AGREES_WITHIN));
            assertThat((double) -drawn.z).as("%s ahead", action).isCloseTo(expected[2], within(AGREES_WITHIN));
            assertThat((double) drawn.x).as("%s across", action).isCloseTo(expected[0], within(AGREES_WITHIN));
        }
    }

    /** Crouching for a leap the model lowers the core, and the server lowers it with it, all the way down. */
    @Test
    void theCoreSinksWithTheCrouch()
    {
        var model = new KernacianMessModel(KernacianMessModel.createBodyLayer().bakeRoot());
        int crouch = MessTactics.windup(Action.CROUCH, true);
        for (int ticks = 0; ticks <= crouch; ticks++)
        {
            var state = new KernacianMessRenderState();
            state.action = Action.CROUCH;
            state.coreOpen = true;
            state.actionTicks = ticks;
            state.crouchTicks = crouch;
            var drawn = new Vector3f();
            model.core(state, drawn);
            var expected = MessCore.centre(0, 0, 0, 0, Action.CROUCH, ticks / (double) crouch);
            assertThat(FEET - drawn.y).as("height %d ticks into the crouch", ticks).isCloseTo(expected[1], within(AGREES_WITHIN));
            assertThat((double) -drawn.z).as("ahead %d ticks into the crouch", ticks).isCloseTo(expected[2], within(AGREES_WITHIN));
        }
    }

    @Test
    void aBlowFindsTheCoreOnlyAlongALineThroughIt()
    {
        double[] centre = { 0, 3, 0 };
        assertThat(MessCore.onLine(new double[] { 0, 1.6, 3 }, normal(0, 1.4, -3), 6, centre)).isTrue();
        assertThat(MessCore.onLine(new double[] { 0, 1.6, 3 }, normal(0, 0, -1), 6, centre)).isFalse();
        assertThat(MessCore.onLine(new double[] { 0, 3, 8 }, normal(0, 0, -1), 6, centre)).isFalse();
        assertThat(MessCore.onLine(new double[] { 0, 3, 5 }, normal(0, 0, 1), 6, centre)).isFalse();
        assertThat(MessCore.contains(new double[] { CORE_HALF + 0.1, 3, 0 }, centre, 0.2)).isTrue();
        assertThat(MessCore.contains(new double[] { 1.5, 3, 0 }, centre, 0.2)).isFalse();
    }

    private static double[] normal(double x, double y, double z)
    {
        double length = Math.sqrt(x * x + y * y + z * z);
        return new double[] { x / length, y / length, z / length };
    }
}
