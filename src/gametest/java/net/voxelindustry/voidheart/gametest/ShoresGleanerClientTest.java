package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.shores.natives.Gleaner;
import net.voxelindustry.voidheart.common.world.shores.ShoresNatives;
import net.voxelindustry.voidheart.common.world.shores.ShoresPlan;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A Gleaner on real blocks: it stands by its wreck and leaves a survival player beside it be, rummages, turns on them once they open the wreck's chest,
 * snatches a stack from their pack, and gives it back when it dies. Takes pictures of the Gleaner by its wreck, rummaging and snatching.
 */
public class ShoresGleanerClientTest implements FabricClientGameTest
{
    private static final int    DOMINION            = 2;
    private static final int    CHUNK_TIMEOUT_TICKS = 1200;
    private static final int    SETTLE_TICKS        = 20;
    private static final int    CALM_TICKS          = 60;
    private static final int    RUMMAGE_WAIT_TICKS  = 2400;
    private static final int    SNATCH_WAIT_TICKS   = 1200;
    private static final double SEARCH              = 3;
    private static final double NEAR                = 24;
    private static final int    PACK_SLOT           = 20;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            server.runCommand("voidheart shores weep calm 600");
            server.runCommand("voidheart shores tide low");
            world.getConnection().waitForChunksRender();
            server.runCommand("gamemode spectator @a");
            var saved = context.computeOnClient(minecraft -> new ClientSettings(minecraft.options.getCameraType(), minecraft.gui.hud.isHidden()));
            try
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                hideGui(context, true);

                long seed = server.computeOnServer(minecraft -> VoidShores.level(minecraft).getSeed());
                var plan = ShoresPlan.of(seed);
                // An inland wreck's Gleaner, so the tide keeps out of it
                var wrecks = plan.wrecks(DOMINION).wrecks();
                var stand = plan.natives(DOMINION).stands().stream()
                        .filter(at -> at.kind() == ShoresNatives.Kind.GLEANER && !wrecks.get(at.wreck()).tide())
                        .findFirst().orElseThrow();
                var wreck = wrecks.get(stand.wreck());
                int[] chest = wreck.chests().getFirst();
                double gx = stand.x() + 0.5, gz = stand.z() + 0.5;
                String in = "execute in " + VoidShores.WORLD_KEY.identifier() + " run tp @a ";

                server.runCommand(in + aimedPose(gx + 3, stand.y() + 1, gz + 3, gx, stand.y() + 0.8, gz));
                context.waitTicks(SETTLE_TICKS);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                context.waitTicks(SETTLE_TICKS);
                context.takeScreenshot("shores-gleaner-wreck");
                server.runOnServer(minecraft -> expect(gleanerAt(minecraft, stand, SEARCH) != null, "A Gleaner should stand by its wreck at " + stand));

                // A survival player beside it is left be, and it rummages
                server.runCommand("effect give @a minecraft:resistance 1000 3 true");
                server.runCommand("gamemode survival @a");
                context.waitTicks(CALM_TICKS);
                server.runOnServer(minecraft -> expect(gleanerAt(minecraft, stand, NEAR).getTarget() == null, "A Gleaner should leave a player who loots nothing be"));
                waitFor(context, server, RUMMAGE_WAIT_TICKS, "The Gleaner should stop to rummage", minecraft -> gleanerAt(minecraft, stand, NEAR).isRummaging());
                server.runOnServer(minecraft ->
                {
                    var gleaner = gleanerAt(minecraft, stand, NEAR);
                    expect(gleaner.home() != null && gleaner.home().equals(new BlockPos(stand.x(), stand.y(), stand.z())), "The Gleaner should keep its wreck as home");
                });
                double[] at = gleanerPos(server, stand);
                server.runCommand(in + aimedPose(at[0] + 2.5, at[1] + 0.5, at[2] + 2.5, at[0], at[1] + 0.6, at[2]));
                context.waitTicks(5);
                context.takeScreenshot("shores-gleaner-rummage");

                // Opening the wreck's chest turns it on the looter, and a hook snatches a stack from their pack
                server.runOnServer(minecraft ->
                {
                    var player = player(minecraft);
                    player.getInventory().clearContent();
                    player.getInventory().setItem(PACK_SLOT, new ItemStack(Items.DIAMOND, 5));
                });
                server.runCommand(in + (chest[0] + 0.5) + " " + (chest[1] + 1) + " " + (chest[2] + 0.5));
                context.waitTicks(2);
                server.runOnServer(minecraft -> useOn(player(minecraft), new BlockPos(chest[0], chest[1], chest[2])));
                server.runOnServer(minecraft -> player(minecraft).closeContainer());
                waitFor(context, server, SETTLE_TICKS * 2, "Opening the wreck's chest should turn the Gleaner on the looter",
                        minecraft -> gleanerAt(minecraft, stand, NEAR).getTarget() == player(minecraft));
                // Out on the open ring by its wreck, where it can reach them
                server.runCommand(in + aimedPose(gx + 2, stand.y(), gz + 2, gx, stand.y() + 0.8, gz));
                waitFor(context, server, SNATCH_WAIT_TICKS, "The Gleaner should snatch a stack from the looter's pack", minecraft ->
                {
                    heal(minecraft);
                    return !gleanerAt(minecraft, stand, NEAR * 2).held().isEmpty();
                });
                // Looking after it as it makes off with them
                double[] fleeing = new double[6];
                server.runOnServer(minecraft ->
                {
                    var gleaner = gleanerAt(minecraft, stand, NEAR * 2);
                    var player = player(minecraft);
                    fleeing[0] = player.getX();
                    fleeing[1] = player.getY();
                    fleeing[2] = player.getZ();
                    fleeing[3] = gleaner.getX();
                    fleeing[4] = gleaner.getY();
                    fleeing[5] = gleaner.getZ();
                });
                server.runCommand(in + aimedPose(fleeing[0], fleeing[1], fleeing[2], fleeing[3], fleeing[4] + 0.6, fleeing[5]));
                context.waitTicks(3);
                context.takeScreenshot("shores-gleaner-snatch");
                server.runOnServer(minecraft ->
                {
                    var gleaner = gleanerAt(minecraft, stand, NEAR * 2);
                    expect(player(minecraft).getInventory().getItem(PACK_SLOT).isEmpty(), "The snatched stack should be gone from the pack");
                    expect(gleaner.held().getFirst().is(Items.DIAMOND), "The Gleaner should hold the snatched diamonds, not " + gleaner.held());
                });

                // Killed, it gives back what it took
                double[] fell = new double[3];
                server.runOnServer(minecraft ->
                {
                    var gleaner = gleanerAt(minecraft, stand, NEAR * 2);
                    fell[0] = gleaner.getX();
                    fell[1] = gleaner.getY();
                    fell[2] = gleaner.getZ();
                    gleaner.hurtServer(VoidShores.level(minecraft), VoidShores.level(minecraft).damageSources().playerAttack(player(minecraft)), 1000);
                });
                waitFor(context, server, SETTLE_TICKS * 2, "A fallen Gleaner should drop the diamonds it snatched", minecraft ->
                        VoidShores.level(minecraft).getEntitiesOfClass(ItemEntity.class, new AABB(BlockPos.containing(fell[0], fell[1], fell[2])).inflate(4),
                                item -> item.getItem().is(Items.DIAMOND) && item.getItem().getCount() == 5).size() == 1);
                server.runCommand("gamemode spectator @a");
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static double[] gleanerPos(net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext server, ShoresNatives.Stand stand)
    {
        double[] at = new double[3];
        server.runOnServer(minecraft ->
        {
            var gleaner = gleanerAt(minecraft, stand, NEAR);
            at[0] = gleaner.getX();
            at[1] = gleaner.getY();
            at[2] = gleaner.getZ();
        });
        return at;
    }

    /** The Gleaner placed at a stand, within some distance of it. */
    private static @Nullable Gleaner gleanerAt(MinecraftServer minecraft, ShoresNatives.Stand stand, double search)
    {
        var at = new BlockPos(stand.x(), stand.y(), stand.z());
        var found = VoidShores.level(minecraft).getEntitiesOfClass(Gleaner.class, new AABB(at).inflate(search),
                gleaner -> gleaner.isAlive() && at.equals(gleaner.home()));
        return found.isEmpty() ? null : found.getFirst();
    }
}
