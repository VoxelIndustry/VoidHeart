package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.shores.army.ArmyMob;
import net.voxelindustry.voidheart.common.content.shores.army.MusterWaves;
import net.voxelindustry.voidheart.common.content.shores.army.Novice;
import net.voxelindustry.voidheart.common.content.shores.army.NoviceRune;
import net.voxelindustry.voidheart.common.content.shores.army.Taken;
import net.voxelindustry.voidheart.common.world.shores.ShoresArmy;
import net.voxelindustry.voidheart.common.world.shores.ShoresPlan;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A company's novice on real blocks: it stands at its post behind the company's rear rank, bleeds into a hurt Taken near it until it mends, lays a rune
 * under a survival player in its reach which erupts and slows them, and backs away from one who comes close. Takes pictures of the novice at its post,
 * mending, and its rune under the player.
 */
public class ShoresNoviceClientTest implements FabricClientGameTest
{
    private static final int    DOMINION            = 2;
    private static final int    CHUNK_TIMEOUT_TICKS = 1200;
    private static final int    SETTLE_TICKS        = 20;
    private static final int    MEND_WAIT_TICKS     = 200;
    private static final int    RUNE_WAIT_TICKS     = 200;
    private static final int    BACK_WAIT_TICKS     = 200;
    private static final double POST_SEARCH         = 2;
    private static final double NEAR                = 24;
    private static final float  HURT_TO             = 0.4F;
    /** Where the player stands to be runed: this far before the novice, across the company's side. */
    private static final int    RUNE_FROM           = 10;
    private static final int    CLOSE               = 3;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            server.runCommand("voidheart shores weep calm 600");
            server.runCommand("voidheart shores muster drill calm 60");
            server.runCommand("voidheart shores tide low");
            world.getConnection().waitForChunksRender();
            server.runCommand("gamemode spectator @a");
            var saved = context.computeOnClient(minecraft -> new ClientSettings(minecraft.options.getCameraType(), minecraft.gui.hud.isHidden()));
            try
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                hideGui(context, true);

                server.runCommand("execute as @a run voidheart shores army " + DOMINION);
                context.waitTicks(SETTLE_TICKS);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);

                long seed = server.computeOnServer(minecraft -> VoidShores.level(minecraft).getSeed());
                var plan = ShoresPlan.of(seed);
                var muster = plan.muster(DOMINION);
                var post = plan.army(DOMINION).posts().stream()
                        .filter(at -> at.kind() == ShoresArmy.Kind.NOVICE && at.x() > muster.axis())
                        .findFirst().orElseThrow();
                double nx = post.x() + 0.5, nz = post.z() + 0.5;
                String in = "execute in " + VoidShores.WORLD_KEY.identifier() + " run tp @a ";

                // From beside it, the company's backs before it
                server.runCommand(in + aimedPose(nx + 4, post.y() + 1, nz + 1.5, nx, post.y() + 1.1, nz));
                context.waitTicks(SETTLE_TICKS);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                context.takeScreenshot("shores-novice-post");
                server.runOnServer(minecraft -> expect(noviceAt(minecraft, post, POST_SEARCH) != null, "A novice should stand at its post at " + post));

                // Unseen but near, so the camp doesn't rest: a hurt Taken near it is bled into until it mends
                server.runCommand("effect give @a minecraft:invisibility 1000 0 true");
                server.runCommand("effect give @a minecraft:resistance 1000 4 true");
                server.runCommand("gamemode survival @a");
                float[] hurt = new float[1];
                int[] mended = new int[1];
                server.runOnServer(minecraft ->
                {
                    var level = VoidShores.level(minecraft);
                    var novice = noviceAt(minecraft, post, POST_SEARCH);
                    var taken = level.getEntitiesOfClass(Taken.class, novice.getBoundingBox().inflate(Novice.MEND_REACH - 4), Taken::isAlive).stream()
                            .min(Comparator.comparingDouble(novice::distanceToSqr)).orElse(null);
                    expect(taken != null, "A Taken should stand near the novice");
                    taken.setHealth(taken.getMaxHealth() * HURT_TO);
                    hurt[0] = taken.getHealth();
                    mended[0] = taken.getId();
                });
                waitFor(context, server, MEND_WAIT_TICKS, "The novice should bleed into the hurt Taken near it",
                        minecraft -> noviceAt(minecraft, post, NEAR).act() == Novice.MENDING);
                context.waitTicks(Novice.MEND_TICKS / 2);
                context.takeScreenshot("shores-novice-mend");
                waitFor(context, server, MEND_WAIT_TICKS, "The hurt Taken should be mended", minecraft ->
                {
                    var taken = VoidShores.level(minecraft).getEntity(mended[0]);
                    return taken instanceof Taken one && one.getHealth() >= hurt[0] + Novice.MEND_DRAUGHT;
                });

                // Seen, with the rest of the army held still: a rune is laid under the player, erupts, and slows them
                server.runOnServer(minecraft ->
                {
                    var level = VoidShores.level(minecraft);
                    MusterWaves.recall(level, DOMINION);
                    var novice = noviceAt(minecraft, post, NEAR);
                    for (var mob : level.getEntitiesOfClass(ArmyMob.class, novice.getBoundingBox().inflate(NEAR * 2)))
                        mob.setNoAi(mob != novice);
                });
                server.runCommand("effect clear @a minecraft:invisibility");
                int runeInland = -post.z() - 2;
                double px = nx + RUNE_FROM, pz = -runeInland + 0.5;
                server.runCommand(in + aimedPose(px, muster.floorAt(runeInland), pz, nx, post.y() + 0.6, nz));
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK));
                waitFor(context, server, RUNE_WAIT_TICKS, "The novice should lay a rune under the player", minecraft ->
                        !VoidShores.level(minecraft).getEntitiesOfClass(NoviceRune.class, new AABB(BlockPos.containing(px, muster.floorAt(runeInland), pz)).inflate(2))
                                .isEmpty());
                context.waitTicks(NoviceRune.FUSE / 2);
                context.takeScreenshot("shores-novice-rune");
                waitFor(context, server, NoviceRune.FUSE + SETTLE_TICKS, "The rune should erupt and slow the player standing in it",
                        minecraft -> VoidShores.level(minecraft).players().getFirst().hasEffect(MobEffects.SLOWNESS));
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));

                // Come close, it backs away
                double[] from = new double[3];
                server.runOnServer(minecraft ->
                {
                    var novice = noviceAt(minecraft, post, NEAR);
                    from[0] = novice.getX();
                    from[1] = novice.getY();
                    from[2] = novice.getZ();
                });
                server.runCommand(in + aimedPose(from[0] + CLOSE, from[1], from[2], from[0], from[1] + 1, from[2]));
                waitFor(context, server, BACK_WAIT_TICKS, "The novice should back away from a player come close", minecraft ->
                {
                    var novice = noviceAt(minecraft, post, NEAR);
                    return novice != null && novice.distanceToSqr(VoidShores.level(minecraft).players().getFirst()) > CLOSE * CLOSE * 2.5;
                });
                server.runCommand("gamemode spectator @a");
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    /** The novice posted at a post, within some distance of it. */
    private static @Nullable Novice noviceAt(MinecraftServer minecraft, ShoresArmy.Post post, double search)
    {
        var at = new BlockPos(post.x(), post.y(), post.z());
        var found = VoidShores.level(minecraft).getEntitiesOfClass(Novice.class, new AABB(at).inflate(search),
                novice -> novice.isAlive() && at.equals(novice.post()));
        return found.isEmpty() ? null : found.getFirst();
    }
}
