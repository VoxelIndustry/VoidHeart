package net.voxelindustry.voidheart.client.render.palatine;

import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.palatine.BalanceClient;
import net.voxelindustry.voidheart.common.content.palatine.PalatineContent;
import net.voxelindustry.voidheart.common.content.palatine.balance.BalancePayloads;

/**
 * A balance its player has laid something in: what they laid turning over the low pan's socket, and what answers it going slowly round over the middle of the high
 * pan, large enough to be made out from the other.
 */
public final class BalanceRender
{
    /** Nothing of a balance is drawn from further off than this, its pans lying as far as 120 apart. */
    private static final double REACH = 192;
    private static final float LAID_SCALE = 0.7F;
    private static final double LAID_UP = 1.6;
    /** What answers: its size, how high over the pan, how far from its middle, and how fast it goes round and turns, in degrees a tick. */
    private static final float OFFER_SCALE = 1.8F;
    private static final double OFFER_UP = 2.3, OFFER_OUT = 2.4;
    private static final float ROUND = 0.35F, TURN = 0.8F;
    private static final float BOB = 0.05F;

    private static int drawn;

    private BalanceRender()
    {
    }

    public static void register()
    {
        LevelRenderEvents.COLLECT_SUBMITS.register(BalanceRender::collectSubmits);
    }

    /** How many items were drawn last frame, for tests. */
    public static int drawn()
    {
        return drawn;
    }

    private static void collectSubmits(LevelRenderContext context)
    {
        drawn = 0;
        var minecraft = Minecraft.getInstance();
        var level = minecraft.level;
        if (level == null || BalanceClient.laid().isEmpty())
            return;
        var camera = context.levelState().cameraRenderState.pos;
        float time = level.getGameTime() % 72000 + minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        for (var laid : BalanceClient.laid())
        {
            var socket = laid.socket();
            if (camera.distanceToSqr(Vec3.atCenterOf(socket)) <= REACH * REACH && level.getBlockState(socket).is(PalatineContent.SOCKET))
            {
                FloatingItem.submit(context, laid.laid(), socket.getX() + 0.5, socket.getY() + LAID_UP + Mth.sin(time * 0.05F) * BOB, socket.getZ() + 0.5, time * TURN, LAID_SCALE, 0);
                drawn++;
            }
            if (camera.distanceToSqr(Vec3.atCenterOf(laid.pan())) <= REACH * REACH)
                offers(context, laid, time);
        }
    }

    private static void offers(LevelRenderContext context, BalancePayloads.Laid laid, float time)
    {
        int count = laid.offers().size();
        for (int i = 0; i < count; i++)
        {
            var stack = laid.offers().get(i);
            if (stack.isEmpty())
                continue;
            float round = time * ROUND + i * 360F / count;
            double angle = Math.toRadians(round);
            FloatingItem.submit(context, stack, laid.pan().getX() + 0.5 + Math.sin(angle) * OFFER_OUT, laid.pan().getY() + OFFER_UP + Mth.sin(time * 0.05F + i * 2) * BOB * 2,
                    laid.pan().getZ() + 0.5 + Math.cos(angle) * OFFER_OUT, round + time * TURN, OFFER_SCALE, i + 1);
            drawn++;
        }
    }
}
