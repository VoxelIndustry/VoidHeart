package net.voxelindustry.voidheart.client.render.palatine;

import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.palatine.ReliquaryClient;
import net.voxelindustry.voidheart.common.content.palatine.PalatineContent;
import net.voxelindustry.voidheart.common.content.palatine.reliquary.ReliquaryPayloads;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;

/**
 * A reliquary its player has set a shard in: the shard standing out of its socket, and before its case what it still holds out to them, side by side in the air and
 * turning slowly, since the case's glass is too dark to see anything through.
 */
public final class ReliquaryRender
{
    /** Nothing of a reliquary is drawn from further off than this. */
    private static final double REACH = 64;
    /** The shard's size, and how far out of the socket's face its middle stands. */
    private static final float SHARD_SCALE = 1.1F;
    private static final float SHARD_OUT = 0.04F;
    /** What is held out: its size, how high over the case's foot, how far before the case's middle and apart, and how fast it turns, in degrees a tick. */
    private static final float HELD_SCALE = 0.45F;
    private static final float HELD_UP = 0.75F, HELD_OUT = 0.95F, HELD_APART = 0.75F;
    private static final float TURN = 0.8F;
    private static final float BOB = 0.03F;

    private static ItemStack shard;
    private static int drawn;

    private ReliquaryRender()
    {
    }

    public static void register()
    {
        LevelRenderEvents.COLLECT_SUBMITS.register(ReliquaryRender::collectSubmits);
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
        if (level == null || ReliquaryClient.lit().isEmpty())
            return;
        if (shard == null)
            shard = new ItemStack(VoidHeartItems.WARP_SHARD);
        var camera = context.levelState().cameraRenderState.pos;
        float time = level.getGameTime() % 72000 + minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        for (var lit : ReliquaryClient.lit())
        {
            if (camera.distanceToSqr(Vec3.atCenterOf(lit.at())) > REACH * REACH)
                continue;
            if (level.getBlockState(lit.socket()).is(PalatineContent.SOCKET))
                shard(context, lit.at(), lit.socket());
            if (!level.getBlockState(lit.at()).is(PalatineContent.GLASS))
                continue;
            for (int i = 0; i < lit.holds().size(); i++)
                held(context, lit, i, time);
        }
    }

    private static void shard(LevelRenderContext context, BlockPos at, BlockPos socket)
    {
        int dx = Integer.signum(at.getX() - socket.getX());
        int dz = Integer.signum(at.getZ() - socket.getZ());
        FloatingItem.submit(context, shard, socket.getX() + 0.5 + dx * (0.5 + SHARD_OUT), socket.getY() + 0.5, socket.getZ() + 0.5 + dz * (0.5 + SHARD_OUT),
                (float) Math.toDegrees(Mth.atan2(dx, dz)), SHARD_SCALE, 0);
        drawn++;
    }

    private static void held(LevelRenderContext context, ReliquaryPayloads.Lit lit, int place, float time)
    {
        var stack = lit.holds().get(place);
        if (stack.isEmpty())
            return;
        var at = lit.at();
        int dx = Integer.signum(at.getX() - lit.socket().getX());
        int dz = Integer.signum(at.getZ() - lit.socket().getZ());
        // From the left of whoever stands before the case, as the choice lays them out
        float aside = (place - (lit.holds().size() - 1) / 2F) * HELD_APART;
        FloatingItem.submit(context, stack, at.getX() + 0.5 + dx * HELD_OUT + dz * aside, at.getY() + HELD_UP + Mth.sin(time * 0.05F + place * 2) * BOB,
                at.getZ() + 0.5 + dz * HELD_OUT - dx * aside, time * TURN + place * 120, HELD_SCALE, place + 1);
        drawn++;
    }
}
