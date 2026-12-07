package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.voxelindustry.voidheart.common.VoidHeartTicker;

import java.util.concurrent.atomic.AtomicBoolean;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A delayed task left pending when its world closes never runs in the next one, which starts its tick count over. Ley menhirs left this way
 * loaded chunks of the closed level and froze the game for good.
 */
public class DelayedTaskClientTest implements FabricClientGameTest
{
    private static final int DELAY = 40;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var stale = new AtomicBoolean();
        int due;
        try (var world = context.worldBuilder().create())
        {
            due = world.getServer().computeOnServer(minecraft ->
            {
                VoidHeartTicker.addDelayedTask(minecraft, DELAY, () -> stale.set(true));
                return minecraft.getTickCount() + DELAY;
            });
        }

        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            var fresh = new AtomicBoolean();
            server.runOnServer(minecraft -> VoidHeartTicker.addDelayedTask(minecraft, 1, () -> fresh.set(true)));
            // Past the stale task's tick, and the fresh one's too, which may come later when the new world started past it
            for (int waited = 0; waited < 400 && (!fresh.get() || server.computeOnServer(minecraft -> minecraft.getTickCount()) <= due + 1); waited += 10)
                context.waitTicks(10);

            expect(server.computeOnServer(minecraft -> minecraft.getTickCount()) > due + 1, "The open world should pass the tick the stale task was due at");
            expect(!stale.get(), "A task left by the closed world should never run in the next one");
            expect(fresh.get(), "A task scheduled in the open world should still run");
        }
    }
}
