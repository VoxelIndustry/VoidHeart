package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.screens.inventory.HopperScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;
import net.voxelindustry.voidheart.common.content.shores.army.TakenOrigin;
import net.voxelindustry.voidheart.common.content.shores.flotsam.FlotsamBlock;
import net.voxelindustry.voidheart.common.content.shores.flotsam.FlotsamTides;
import net.voxelindustry.voidheart.common.content.shores.flotsam.FlotsamTile;
import net.voxelindustry.voidheart.common.content.shores.natives.Gleaner;
import net.voxelindustry.voidheart.common.world.shores.ShoresFlotsam;
import net.voxelindustry.voidheart.common.world.shores.ShoresNatives;
import net.voxelindustry.voidheart.common.world.shores.ShoresPlan;
import net.voxelindustry.voidheart.common.world.shores.ShoresTide;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Flotsam on real blocks: as the tide falls it leaves two to five bundles wet along its highest reach near a survival player, once a tide; one opens by a
 * right click on its rolled things; each dries a minute on; and the next rising tide takes them all back. A Gleaner comes down from its wreck to one
 * nobody opened and carries its things home, turns on whoever opens one near it, and gives what it took back when it dies. Takes pictures of the bundles
 * washed up, each shape fresh and dry, and a Gleaner picking one open.
 */
public class ShoresFlotsamClientTest implements FabricClientGameTest
{
    private static final int    DOMINION            = 2;
    private static final int    CHUNK_TIMEOUT_TICKS = 1200;
    private static final int    SETTLE_TICKS        = 20;
    /** How far inland of the tide's reach the player stands while it falls, out of its way. */
    private static final int    STAND_INLAND        = ShoresTide.REACH + 10;
    private static final int    WASH_WAIT_TICKS     = 600;
    private static final int    GLEAN_WAIT_TICKS    = 1200;
    /** How far a Gleaner's home is searched round for open ground to lay a bundle on, and the least distance from it. */
    private static final int    NEAR_REACH          = 8;
    private static final int    NEAR_LEAST          = 4;
    private static final String IN                  = "execute in " + VoidShores.WORLD_KEY.identifier() + " run tp @a ";

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            server.runCommand("voidheart shores weep calm 600");
            server.runCommand("voidheart shores fret stop");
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
                server.runCommand("voidheart curse stop @a");
                var landing = VoidShores.landing(DOMINION);
                int x = landing.getX();

                // A survival player inland of the tide's reach as it falls has two to five bundles left near them along it, wet
                server.runCommand("effect give @a minecraft:resistance 1000 3 true");
                server.runCommand("gamemode survival @a");
                server.runCommand(IN + (x + 0.5) + " " + surface(server, x, -STAND_INLAND) + " " + (-STAND_INLAND + 0.5) + " 0 20");
                context.waitTicks(SETTLE_TICKS);
                server.runCommand("voidheart shores tide falling");
                waitFor(context, server, WASH_WAIT_TICKS, "The falling tide should leave bundles near the player", minecraft ->
                {
                    heal(minecraft);
                    return washed(minecraft, x).size() >= ShoresFlotsam.LEAST;
                });
                context.waitTicks(ShoresFlotsam.SEAWARD_MOST * 40);
                var bundles = server.computeOnServer(minecraft -> washed(minecraft, x));
                server.runOnServer(minecraft ->
                {
                    var level = VoidShores.level(minecraft);
                    expect(bundles.size() <= ShoresFlotsam.MOST, "At most " + ShoresFlotsam.MOST + " bundles should wash up near one player, not " + bundles);
                    for (var pos : bundles)
                    {
                        int inland = -pos.getZ();
                        expect(inland >= ShoresTide.REACH - ShoresFlotsam.SEAWARD_MOST && inland < ShoresTide.REACH,
                                "A bundle should lie just seaward of the tide's highest reach, not at inland " + inland);
                        expect(Math.abs(pos.getX() - x) <= ShoresFlotsam.ALONG + 4, "A bundle should lie near the player along the coast, not at " + pos);
                        expect(level.getBlockState(pos).getValue(FlotsamBlock.FRESH), "A bundle just left should be wet at " + pos);
                        var ground = level.getBlockState(pos.below());
                        expect(ground.is(ShoresContent.BONE_SAND) || ground.is(ShoresContent.BLACK_GLASS) || ground.is(ShoresContent.ASH_SOIL),
                                "A bundle should lie on the bare strand, not on " + ground);
                        expect(level.getBlockEntity(pos) instanceof FlotsamTile tile && tile.sealed() && tile.takenAt() < Long.MAX_VALUE,
                                "A bundle should lie unopened, knowing when the tide takes it, at " + pos);
                    }
                });
                // Once a tide: staying on, the player is left nothing more
                context.waitTicks(ShoresTide.FALL / 2);
                server.runOnServer(minecraft -> expect(washed(minecraft, x).size() == bundles.size(),
                        "The same fall should leave nothing more near the same player, " + bundles.size() + " then " + washed(minecraft, x).size()));

                hideGui(context, true);
                var first = bundles.getFirst();
                server.runCommand("gamemode spectator @a");
                aim(context, server, first.getX() + 0.5, first.getY() + 2.5, first.getZ() - 6.5, first.getX() + 0.5, first.getY() + 0.3, first.getZ() + 4, 10);
                context.takeScreenshot("shores-flotsam-washed");
                server.runCommand("gamemode survival @a");

                // A right click opens one on its rolled things
                aim(context, server, first.getX() + 0.5, surface(server, first.getX(), first.getZ() - 2), first.getZ() - 1.5, first.getX() + 0.5,
                        first.getY() + 0.3, first.getZ() + 0.5, 5);
                rightClick(context);
                waitForClient(context, SETTLE_TICKS, "A right click should open a bundle", minecraft -> minecraft.gui.screen() instanceof HopperScreen);
                server.runOnServer(minecraft ->
                {
                    var tile = (FlotsamTile) VoidShores.level(minecraft).getBlockEntity(first);
                    expect(!tile.sealed(), "An opened bundle should have rolled its things");
                    int stacks = 0;
                    for (int slot = 0; slot < tile.getContainerSize(); slot++)
                        stacks += tile.getItem(slot).isEmpty() ? 0 : 1;
                    expect(stacks >= 1, "An opened bundle should hold something");
                });
                context.waitTicks(5);
                context.takeScreenshot("shores-flotsam-opened");
                context.runOnClient(minecraft -> minecraft.player.closeContainer());
                server.runCommand("gamemode spectator @a");

                // It dries a minute after the tide leaves it
                waitFor(context, server, FlotsamBlock.FRESH_TICKS + SETTLE_TICKS * 10, "A bundle should dry a minute after the tide leaves it",
                        minecraft -> bundles.stream().noneMatch(pos -> VoidShores.level(minecraft).getBlockState(pos).getValue(FlotsamBlock.FRESH)));

                // Each shape, fresh and dry, in a row further along, past where the tide left the others
                int row = x + ShoresFlotsam.ALONG + 6;
                var shapes = List.of(TakenOrigin.OVERWORLD, TakenOrigin.DAEDALUS, TakenOrigin.CATHEDRAL, TakenOrigin.FOREST, TakenOrigin.RIME,
                        TakenOrigin.THEATRE);
                int rowInland = ShoresTide.REACH - 3;
                server.runCommand(IN + (row + 5.5) + " " + (surface(server, row + 5, -rowInland) + 2) + " " + (-rowInland + 0.5));
                context.waitTicks(SETTLE_TICKS);
                var laid = new ArrayList<BlockPos>();
                server.runOnServer(minecraft ->
                {
                    var level = VoidShores.level(minecraft);
                    for (int index = 0; index < shapes.size(); index++)
                    {
                        int bx = row + index * 2;
                        var at = new BlockPos(bx, level.getHeight(Heightmap.Types.WORLD_SURFACE, bx, -rowInland), -rowInland);
                        laid.add(FlotsamTides.layNow(level, at, shapes.get(index)));
                    }
                });
                double rowY = laid.getFirst().getY();
                aim(context, server, row + 5.5, rowY + 1.5, -rowInland - 4.5, row + 5.5, rowY + 0.2, -rowInland + 0.5, 10);
                context.takeScreenshot("shores-flotsam-fresh");
                server.runCommand("execute as @a run voidheart shores flotsam dry");
                context.waitTicks(5);
                server.runOnServer(minecraft ->
                {
                    for (var pos : laid)
                        expect(!VoidShores.level(minecraft).getBlockState(pos).getValue(FlotsamBlock.FRESH), "The bundle at " + pos + " should be dry");
                });
                context.takeScreenshot("shores-flotsam-dry");
                aim(context, server, row + 1.5, rowY + 1.2, -rowInland - 2.2, row + 1.5, rowY + 0.3, -rowInland + 0.5, 5);
                context.takeScreenshot("shores-flotsam-close");

                // The next rising tide takes every one of them back
                var all = new ArrayList<>(bundles);
                all.addAll(laid);
                // Back between them all, so every one is ticking
                server.runCommand(IN + (x + 6.5) + " " + (surface(server, x + 6, -STAND_INLAND) + 2) + " " + (-STAND_INLAND + 0.5));
                server.runCommand("voidheart shores tide rising");
                waitFor(context, server, ShoresTide.RISE + SETTLE_TICKS * 10, () -> "The rising tide should take back every bundle, left " + server.computeOnServer(
                        minecraft -> left(minecraft, all)), minecraft -> left(minecraft, all).isEmpty());
                server.runCommand("voidheart shores tide low");

                // A Gleaner comes down to a bundle nobody opened and carries its things home
                long seed = server.computeOnServer(minecraft -> VoidShores.level(minecraft).getSeed());
                var plan = ShoresPlan.of(seed);
                var wrecks = plan.wrecks(DOMINION).wrecks();
                var stand = plan.natives(DOMINION).stands().stream()
                        .filter(at -> at.kind() == ShoresNatives.Kind.GLEANER && !wrecks.get(at.wreck()).tide())
                        .findFirst().orElseThrow();
                var home = new BlockPos(stand.x(), stand.y(), stand.z());
                // In creative, near enough that the coast's natives don't rest, but never their quarry
                server.runCommand("gamemode creative @a");
                server.runCommand(IN + aimedPose(stand.x() + 6.5, stand.y() + 3, stand.z() + 6.5, stand.x() + 0.5, stand.y(), stand.z() + 0.5));
                fly(server);
                context.waitTicks(SETTLE_TICKS);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                context.waitTicks(SETTLE_TICKS);
                var bundle = server.computeOnServer(minecraft -> openGround(VoidShores.level(minecraft), home, 0));
                expect(bundle != null, "There should be open ground near the Gleaner's wreck at " + home);
                server.runOnServer(minecraft -> FlotsamTides.layNow(VoidShores.level(minecraft), bundle, TakenOrigin.DAEDALUS));
                waitFor(context, server, GLEAN_WAIT_TICKS, "A Gleaner should come down to a bundle near its wreck and pick at it", minecraft ->
                {
                    var gleaner = gleaner(minecraft, home);
                    return gleaner != null && gleaner.isRummaging() && gleaner.position().closerThan(net.minecraft.world.phys.Vec3.atBottomCenterOf(bundle), 2);
                });
                double[] picking = server.computeOnServer(minecraft ->
                {
                    var gleaner = gleaner(minecraft, home);
                    return new double[] { gleaner.getX(), gleaner.getY(), gleaner.getZ() };
                });
                server.runCommand(IN + aimedPose(picking[0] + 2.5, picking[1] + 1, picking[2] - 2.5, bundle.getX() + 0.5, bundle.getY() + 0.4,
                        bundle.getZ() + 0.5));
                fly(server);
                context.waitTicks(3);
                context.takeScreenshot("shores-flotsam-glean");
                waitFor(context, server, GLEAN_WAIT_TICKS, "The Gleaner should take what the bundle held, and the bundle should be gone", minecraft ->
                {
                    var gleaner = gleaner(minecraft, home);
                    return gleaner != null && !gleaner.held().isEmpty() && !VoidShores.level(minecraft).getBlockState(bundle).is(ShoresContent.FLOTSAM);
                });
                var held = server.computeOnServer(minecraft -> gleaner(minecraft, home).held().stream().map(ItemStack::copy).toList());

                // Opening one with it near turns it on the opener
                server.runCommand("gamemode survival @a");
                server.runOnServer(minecraft ->
                {
                    var level = VoidShores.level(minecraft);
                    var gleaner = gleaner(minecraft, home);
                    var other = openGround(level, gleaner.blockPosition(), 1);
                    expect(other != null, "There should be open ground for another bundle near the Gleaner");
                    var player = player(minecraft);
                    player.teleportTo(other.getX() + 0.5, other.getY(), other.getZ() - 1.5);
                    FlotsamTides.layNow(level, other, TakenOrigin.OVERWORLD);
                    useOn(player, other);
                });
                waitFor(context, server, SETTLE_TICKS * 2, "Opening a bundle near a Gleaner should turn it on the opener",
                        minecraft -> gleaner(minecraft, home).getTarget() == player(minecraft));
                server.runOnServer(minecraft -> player(minecraft).closeContainer());
                server.runCommand("gamemode creative @a");

                // Killed, it gives back what it gleaned
                double[] fell = new double[3];
                server.runOnServer(minecraft ->
                {
                    var gleaner = gleaner(minecraft, home);
                    fell[0] = gleaner.getX();
                    fell[1] = gleaner.getY();
                    fell[2] = gleaner.getZ();
                    gleaner.hurtServer(VoidShores.level(minecraft), VoidShores.level(minecraft).damageSources().playerAttack(player(minecraft)), 1000);
                });
                waitFor(context, server, SETTLE_TICKS * 2, "A fallen Gleaner should drop all it gleaned, " + held, minecraft -> dropped(minecraft, fell, held));
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    /** Whether the items lying round a place hold every stack in a list, counted by kind, since dropped stacks of one kind may merge. */
    private static boolean dropped(MinecraftServer minecraft, double[] at, List<ItemStack> held)
    {
        var lying = VoidShores.level(minecraft).getEntitiesOfClass(ItemEntity.class, new AABB(BlockPos.containing(at[0], at[1], at[2])).inflate(4), item -> true);
        for (var stack : held)
        {
            int wanted = held.stream().filter(each -> ItemStack.isSameItemSameComponents(each, stack)).mapToInt(ItemStack::getCount).sum();
            int found = lying.stream().filter(item -> ItemStack.isSameItemSameComponents(item.getItem(), stack)).mapToInt(item -> item.getItem().getCount()).sum();
            if (found < wanted)
                return false;
        }
        return true;
    }

    /** Puts the player's feet at one point in the Shores and their eyes on another, and lets it settle. */
    private static void aim(ClientGameTestContext context, TestServerContext server, double feetX, double feetY, double feetZ, double x, double y, double z,
            int settleTicks)
    {
        server.runCommand(IN + aimedPose(feetX, feetY, feetZ, x, y, z));
        context.waitTicks(settleTicks);
    }

    private static void fly(TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
        });
    }

    /** Which of some bundles still lie, each with the tide time it waits for and the tide time now. */
    private static List<String> left(MinecraftServer minecraft, List<BlockPos> bundles)
    {
        var level = VoidShores.level(minecraft);
        long tide = level.getGameTime() + net.voxelindustry.voidheart.common.content.shores.ShoresClocks.get(minecraft).tideShift();
        return bundles.stream()
                .filter(pos -> level.getBlockEntity(pos) instanceof FlotsamTile)
                .map(pos -> pos.toShortString() + " at " + ((FlotsamTile) level.getBlockEntity(pos)).takenAt() + " now " + tide)
                .toList();
    }

    /** The feet's height on the land at a column. */
    private static int surface(TestServerContext server, int x, int z)
    {
        return server.computeOnServer(minecraft -> VoidShores.level(minecraft).getHeight(Heightmap.Types.WORLD_SURFACE, x, z));
    }

    /** The bundles lying along the tide's highest reach near a place along the coast. */
    private static List<BlockPos> washed(MinecraftServer minecraft, int x)
    {
        return FlotsamTides.lying().stream()
                .filter(pos -> Math.abs(pos.getX() - x) <= ShoresFlotsam.ALONG + 8 && -pos.getZ() < ShoresTide.REACH && -pos.getZ() >= 0)
                .sorted(java.util.Comparator.comparingInt(pos -> Math.abs(pos.getX() - x)))
                .toList();
    }

    /** Open ground near a place, a bundle's room clear over a solid floor at about its height, the nth found. */
    private static @Nullable BlockPos openGround(ServerLevel level, BlockPos near, int skip)
    {
        int found = 0;
        for (int reach = NEAR_LEAST; reach <= NEAR_REACH; reach++)
        {
            for (int dx = -reach; dx <= reach; dx++)
            {
                for (int dz = -reach; dz <= reach; dz++)
                {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != reach)
                        continue;
                    int bx = near.getX() + dx, bz = near.getZ() + dz;
                    var at = new BlockPos(bx, level.getHeight(Heightmap.Types.WORLD_SURFACE, bx, bz), bz);
                    if (Math.abs(at.getY() - near.getY()) > 1 || !level.getBlockState(at.below()).isSolidRender())
                        continue;
                    if (!level.getBlockState(at).isAir() || !level.getBlockState(at.above()).isAir() || !level.getBlockState(at.above(2)).isAir())
                        continue;
                    if (found++ == skip)
                        return at;
                }
            }
        }
        return null;
    }

    /** The Gleaner whose home is a place, wherever it is. */
    private static @Nullable Gleaner gleaner(MinecraftServer minecraft, BlockPos home)
    {
        var found = VoidShores.level(minecraft).getEntitiesOfClass(Gleaner.class, new AABB(home).inflate(FlotsamTides.GLEAN_REACH),
                gleaner -> gleaner.isAlive() && home.equals(gleaner.home()));
        return found.isEmpty() ? null : found.getFirst();
    }
}
