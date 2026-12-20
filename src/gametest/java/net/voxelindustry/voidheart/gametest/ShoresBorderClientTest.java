package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;
import net.voxelindustry.voidheart.common.content.shores.army.Herald;
import net.voxelindustry.voidheart.common.content.shores.army.Taken;
import net.voxelindustry.voidheart.common.content.shores.hold.BorderHolds;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.world.shores.ShoresBridge;
import net.voxelindustry.voidheart.common.world.shores.ShoresHold;
import net.voxelindustry.voidheart.common.world.shores.ShoresPlan;
import net.voxelindustry.voidheart.common.world.shores.ShoresTerrain;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;

import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The border crossings on real blocks. A ridge's hold stands its herald on its tower's top and four Taken at its gate, its toll box in the gate's post;
 * its herald raises its horn at a survival player it sees and holds it up, a toll paid at the box by a right click stays it and lets its payer through
 * the gate unharmed, walking through unpaid turns its Taken on them, and a horn held up to the end refuses them too. A ravine's span carries a level deck
 * over it on its piers. Takes pictures of the hold from its track, its gate's toll box, its Taken turning, and the span along its deck and from under it.
 */
public class ShoresBorderClientTest implements FabricClientGameTest
{
    private static final int    DOMINION            = 2;
    private static final int    CHUNK_TIMEOUT_TICKS = 1200;
    private static final int    SETTLE_TICKS        = 20;
    private static final int    GUARD_WAIT_TICKS    = 400;
    private static final int    TURN_WAIT_TICKS     = 100;
    /** How far out along the track the player is looked for a spot the herald sees from, nearest first. */
    private static final int    SEEN_FROM_LEAST     = 18;
    private static final int    SEEN_FROM_MOST      = 38;
    private static final String IN                  = "execute in " + VoidShores.WORLD_KEY.identifier() + " run tp @a ";

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            server.runCommand("voidheart shores weep calm 600");
            server.runCommand("voidheart shores muster drill calm 600");
            server.runCommand("voidheart shores tide low");
            world.getConnection().waitForChunksRender();
            var saved = context.computeOnClient(minecraft -> new ClientSettings(minecraft.options.getCameraType(), minecraft.gui.hud.isHidden()));
            try
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                server.runCommand("execute as @a run voidheart shores enter " + DOMINION);
                context.waitTicks(SETTLE_TICKS);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                server.runCommand("execute as @a run voidheart shores fret stop");
                server.runCommand("voidheart curse stop @a");
                long seed = server.computeOnServer(minecraft -> VoidShores.level(minecraft).getSeed());
                var plan = ShoresPlan.of(seed);
                ShoresHold hold = null;
                ShoresBridge bridge = null;
                for (int border = 1; border < VoidShores.DOMINIONS; border++)
                {
                    if (hold == null)
                        hold = plan.hold(border);
                    if (bridge == null)
                        bridge = plan.bridge(border);
                }
                expect(hold != null && bridge != null, "The coast should have both a hold and a span");
                hideGui(context, true);
                checkHold(context, world, server, hold);
                checkBridge(context, world, server, bridge);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static void checkHold(ClientGameTestContext context, net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext world,
            TestServerContext server, ShoresHold hold)
    {
        int wall = hold.wall();
        int pass = hold.pass();
        int floor = hold.floor();
        int border = hold.border();
        server.runCommand("gamemode creative @a");
        aim(context, server, wall - 24.5, floor + 6, -pass + 0.5, wall + 0.5, floor + 4, -pass + 0.5, 5);
        world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);

        // Its herald on its tower's top and four Taken at its gate, at their posts
        waitFor(context, server, GUARD_WAIT_TICKS, "The hold's herald and four Taken should stand at their posts", minecraft ->
                heralds(minecraft, hold).size() == 1 && taken(minecraft, hold).size() == 4);
        server.runOnServer(minecraft ->
        {
            var level = VoidShores.level(minecraft);
            int[] at = hold.tollBox();
            var box = level.getBlockState(new BlockPos(at[0], at[1], at[2]));
            expect(box.is(ShoresContent.TOLL_BOX) && box.getValue(HorizontalDirectionalBlock.FACING) == Direction.NORTH,
                    "The toll box should face into the passage, not " + box);
            var shoulder = level.getBlockState(new BlockPos(wall, floor + ShoresHold.ARCH, -(pass - ShoresHold.GATE_HALF)));
            expect(shoulder.is(ShoresContent.PALE_ASHLAR_STAIRS) && shoulder.getValue(StairBlock.HALF) == Half.TOP
                   && shoulder.getValue(StairBlock.FACING) == Direction.SOUTH, "The arch's seaward shoulder should be an upturned stair, not " + shoulder);
            var herald = heralds(minecraft, hold).getFirst();
            expect(herald.hold() == border, "The herald should keep the hold on border " + border + ", not " + herald.hold());
            expect(level.getBlockState(herald.blockPosition().below()).is(ShoresContent.PALE_FLAGSTONE), "The herald should stand on the tower's roof");
            for (var taken : taken(minecraft, hold))
                expect(taken.hold() == border && taken.getTarget() == null, "A gate's Taken should keep the hold and fight nobody yet");
        });
        context.takeScreenshot("shores-hold-track");
        int[] tower = hold.tower();
        double towerZ = -(tower[1] + tower[3]) / 2.0 + 0.5;
        double side = hold.towerInland() ? 1 : -1;
        aim(context, server, wall - 30.5, floor + 12, -pass - side * 26 + 0.5, wall + 0.5, hold.base() + 6, towerZ, 5);
        context.takeScreenshot("shores-hold-tower");
        int[] box = hold.tollBox();
        aim(context, server, wall - 2.5, floor + 1, box[2] - 2.5, box[0] + 0.5, box[1] + 0.4, box[2] + 0.2, 5);
        context.takeScreenshot("shores-hold-toll-box");

        // A survival player the herald sees from out along the track has it raise its horn and hold it up
        server.runCommand("effect give @a minecraft:resistance 1000 4 true");
        server.runCommand("gamemode survival @a");
        double[] seenFrom = null;
        for (int out = SEEN_FROM_LEAST; out <= SEEN_FROM_MOST && seenFrom == null; out += 2)
        {
            for (int sign : new int[] { -1, 1 })
            {
                int x = wall + sign * out;
                if (x < hold.west() || x > hold.east())
                    continue;
                double[] spot = { x + 0.5, hold.trackAt(x) + 1, -pass + 0.5 };
                server.runCommand(IN + spot[0] + " " + spot[1] + " " + spot[2]);
                context.waitTicks(2);
                if (server.computeOnServer(minecraft -> heralds(minecraft, hold).getFirst().hasLineOfSight(player(minecraft))))
                {
                    seenFrom = spot;
                    break;
                }
            }
        }
        expect(seenFrom != null, "The herald should see somewhere out along the track");
        waitFor(context, server, TURN_WAIT_TICKS, "The herald should raise its horn at a survival player it sees",
                minecraft -> heralds(minecraft, hold).getFirst().isCalling());
        context.waitTicks(Herald.WIND + SETTLE_TICKS);
        server.runOnServer(minecraft -> expect(heralds(minecraft, hold).getFirst().winding() > 0,
                "A hold's herald should hold its horn up longer than a muster's, for the toll"));

        // A toll paid at the box by a right click stays it, and lets its payer through the gate unharmed
        server.runCommand("clear @a");
        server.runCommand("give @a " + net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(VoidHeartItems.PILGRIM_CLOTH) + " 3");
        context.runOnClient(minecraft -> minecraft.player.getInventory().setSelectedSlot(0));
        double mouthX = hold.wall() - ShoresHold.POST_HALF - 0.5;
        double mouthZ = -(pass - ShoresHold.GATE_HALF) + 0.5;
        aim(context, server, mouthX, floor + 1, mouthZ, box[0] + 0.5, box[1] + 0.5, box[2] - 0.05, 5);
        rightClick(context);
        waitFor(context, server, SETTLE_TICKS, "Paying at the toll box should take a cloth and let its payer pass", minecraft ->
                BorderHolds.passes(VoidShores.level(minecraft), player(minecraft), border) && player(minecraft).getInventory().countItem(VoidHeartItems.PILGRIM_CLOTH) == 2);
        waitFor(context, server, SETTLE_TICKS, "A toll paid should stay the herald's horn", minecraft -> !heralds(minecraft, hold).getFirst().isCalling());
        server.runCommand(IN + (wall + ShoresHold.POST_HALF + 1.5) + " " + (floor + 1) + " " + (-pass + 0.5));
        context.waitTicks(SETTLE_TICKS);
        server.runOnServer(minecraft ->
        {
            var level = VoidShores.level(minecraft);
            expect(!BorderHolds.refused(level, player(minecraft), border), "One who paid should walk through the gate unrefused");
            for (var taken : taken(minecraft, hold))
                expect(taken.getTarget() == null, "The gate's Taken should leave one who paid be");
        });

        // Walking through it unpaid turns its Taken on them
        server.runCommand("execute as @a run voidheart shores border forget");
        server.runCommand(IN + (wall - ShoresHold.POST_HALF - 1.5) + " " + (floor + 1) + " " + (-pass + 0.5) + " -90 0");
        context.waitTicks(SETTLE_TICKS / 2);
        server.runCommand(IN + (wall + ShoresHold.POST_HALF + 1.5) + " " + (floor + 1) + " " + (-pass + 0.5) + " 90 0");
        waitFor(context, server, SETTLE_TICKS, "Walking through the gate unpaid should refuse the toll", minecraft ->
                BorderHolds.refused(VoidShores.level(minecraft), player(minecraft), border));
        waitFor(context, server, TURN_WAIT_TICKS, "A gate's Taken should turn on one who refused its toll", minecraft ->
                taken(minecraft, hold).stream().anyMatch(taken -> taken.getTarget() == player(minecraft)));
        context.takeScreenshot("shores-hold-refused");

        // A horn held up to its end refuses whoever it was raised at too
        server.runCommand("execute as @a run voidheart shores border forget");
        server.runCommand("kill @e[type=voidheart:taken,distance=..16]");
        var spot = seenFrom;
        server.runCommand(IN + spot[0] + " " + spot[1] + " " + spot[2]);
        server.runOnServer(minecraft -> heralds(minecraft, hold).getFirst().raise(VoidShores.level(minecraft), player(minecraft)));
        context.waitTicks(Herald.TOLL_WIND + SETTLE_TICKS);
        server.runOnServer(minecraft -> expect(BorderHolds.refused(VoidShores.level(minecraft), player(minecraft), border),
                "A hold's horn sounded at someone should refuse them"));
        server.runCommand("execute as @a run voidheart shores border forget");
        server.runCommand("gamemode creative @a");
    }

    private static void checkBridge(ClientGameTestContext context, net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext world,
            TestServerContext server, ShoresBridge bridge)
    {
        int pass = bridge.pass();
        int deck = bridge.deck();
        server.runCommand("gamemode creative @a");
        aim(context, server, bridge.west() - ShoresBridge.APPROACH + 0.5, deck + 3, -pass + 0.5, bridge.east() + 0.5, deck + 1, -pass + 0.5, 5);
        world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
        context.waitTicks(SETTLE_TICKS);
        server.runOnServer(minecraft ->
        {
            var level = VoidShores.level(minecraft);
            for (int x = bridge.west(); x <= bridge.east(); x++)
            {
                expect(level.getBlockState(new BlockPos(x, deck, -pass)).is(ShoresContent.PALE_FLAGSTONE), "The deck should be flagged at x " + x);
                expect(level.getHeight(Heightmap.Types.WORLD_SURFACE, x, -pass) == deck + 1, "Nothing should stand over the deck at x " + x);
            }
            for (int pier : bridge.piers())
            {
                int land = level.getHeight(Heightmap.Types.OCEAN_FLOOR, pier + 1, -pass - ShoresBridge.WIDE_HALF - 6);
                expect(level.getBlockState(new BlockPos(pier + 1, deck - 6, -pass)).isSolid(), "A pier should stand under the deck at x " + pier + " over " + land);
            }
        });
        context.takeScreenshot("shores-bridge-deck");
        int middle = (bridge.west() + bridge.east()) / 2;
        int under = ShoresTerrain.surface(ShoresPlan.of(server.computeOnServer(minecraft -> VoidShores.level(minecraft).getSeed())), middle, -pass - 20);
        aim(context, server, middle + 0.5, Math.max(under + 3, deck - 8), -pass - 24.5, middle + 0.5, deck - 6, -pass + 0.5, 5);
        context.takeScreenshot("shores-bridge-arches");
    }

    private static List<Herald> heralds(MinecraftServer minecraft, ShoresHold hold)
    {
        int[] tower = hold.tower();
        var box = new AABB(tower[0] - 2, hold.base(), -tower[3] - 2, tower[2] + 3, hold.base() + ShoresHold.TALL + 6, -tower[1] + 3);
        return VoidShores.level(minecraft).getEntitiesOfClass(Herald.class, box, herald -> herald.hold() >= 0);
    }

    private static List<Taken> taken(MinecraftServer minecraft, ShoresHold hold)
    {
        var box = new AABB(hold.wall() - 24, hold.floor() - 10, -hold.pass() - 24, hold.wall() + 24, hold.floor() + 10, -hold.pass() + 24);
        return VoidShores.level(minecraft).getEntitiesOfClass(Taken.class, box, taken -> taken.hold() >= 0);
    }

    /** Puts the player's feet at one point in the Shores and their eyes on another, and lets it settle. */
    private static void aim(ClientGameTestContext context, TestServerContext server, double feetX, double feetY, double feetZ, double x, double y, double z,
            int settleTicks)
    {
        server.runCommand(IN + aimedPose(feetX, feetY, feetZ, x, y, z));
        // Landing ends creative flight, so it is set again before the wait, or the player falls out of the pose
        fly(server);
        context.waitTicks(settleTicks);
    }

    /** Keeps a creative player flying; one in survival walks as they stand. */
    private static void fly(TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            if (!player.getAbilities().mayfly)
                return;
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
        });
    }
}
