package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.sanctum.LesserShoggoth;
import net.voxelindustry.voidheart.common.invasion.BreachCocoon;
import net.voxelindustry.voidheart.common.invasion.BreachState;
import net.voxelindustry.voidheart.common.invasion.InvasionBalance;
import net.voxelindustry.voidheart.common.invasion.InvasionContent;
import net.voxelindustry.voidheart.common.ley.flow.LeyTopology;

import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.FLAT_FEET;
import static net.voxelindustry.voidheart.gametest.GameTestKit.aimFrom;
import static net.voxelindustry.voidheart.gametest.GameTestKit.expect;
import static net.voxelindustry.voidheart.gametest.GameTestKit.freezeTime;
import static net.voxelindustry.voidheart.gametest.GameTestKit.hideGui;
import static net.voxelindustry.voidheart.gametest.GameTestKit.waitFor;

/**
 * Cocoons round a grown breach: a gorger spins one; cocoons swell as they ripen and a ripe one hatches a whole shoggoth; noise from a player wakes one
 * that holds a shoggoth and flings it at them, as weak as the cocoon was young, while a younger one sleeps on; a quiet blow kills one, shoggoth and all,
 * and blows enough wake it. Run it alone with -PgameTest=Cocoon.
 */
public class CocoonClientTest implements FabricClientGameTest
{
    // Spots on the flesh round the tear, far enough apart that noise made at one isn't heard at another
    private static final int SHOW_DX = 22, SHOW_DZ = 18;
    private static final int WAKE_DX = -22, WAKE_DZ = 18;
    private static final int BLOW_DX = 22, BLOW_DZ = -22;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var camera = context.computeOnClient(minecraft -> minecraft.options.getCameraType());
        boolean hidden = context.computeOnClient(minecraft -> minecraft.gui.hud.isHidden());
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamemode creative @a");
            server.runCommand("difficulty normal");
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));

            var node = server.computeOnServer(minecraft -> LeyTopology.get(minecraft.overworld()).flatMap(topology -> topology.lattice().nearestNode(0, 0)).orElse(null));
            expect(node != null, "Expected a ley lattice in the overworld");
            int x = node.x(), z = node.z();
            server.runCommand("forceload add " + (x - 64) + " " + (z - 64) + " " + (x + 64) + " " + (z + 64));
            aimFrom(context, server, x + 14.5, FLAT_FEET + 4, z + 14.5, x + 0.5, FLAT_FEET + 3, z + 0.5, 40);
            world.getConnection().waitForChunksRender();
            server.runCommand("execute as @a run voidheart invasion break");
            server.runCommand("execute as @a run voidheart invasion mass " + InvasionBalance.RIB_MASS[InvasionBalance.RIBS - 1]);
            server.runCommand("execute as @a run voidheart invasion grow");
            waitFor(context, server, 400, "Every rib should stand", minecraft ->
            {
                var breach = BreachState.get(minecraft.overworld()).breach(node.id());
                return breach != null && breach.ribs() == InvasionBalance.RIBS;
            });
            context.waitTicks(40);
            hideGui(context, true);

            checkSpinning(context, server, x, z);
            checkGrowthAndHatching(context, server, x, z);
            checkWaking(context, server, x, z);
            checkBlows(context, server, x, z);
            checkOrphaned(context, server, x, z, node.id());
        }
        finally
        {
            context.runOnClient(minecraft -> minecraft.options.setCameraType(camera));
            hideGui(context, hidden);
        }
    }

    /**
     * A full gorger set to spin stops where it is and wraps itself into a cocoon.
     */
    private static void checkSpinning(ClientGameTestContext context, TestServerContext server, int x, int z)
    {
        clearMobs(server);
        server.runCommand("execute as @a run voidheart invasion gorger spin");
        var gorger = server.computeOnServer(minecraft -> minecraft.overworld().getEntitiesOfClass(net.voxelindustry.voidheart.common.invasion.Gorger.class,
                around(x, z, 12)).stream().findFirst().map(found -> found.position()).orElse(null));
        expect(gorger != null, "A gorger should have come out of the tear");
        waitFor(context, server, 60, () -> "The gorger should start spinning: " + server.computeOnServer(minecraft -> minecraft.overworld()
                        .getEntitiesOfClass(net.voxelindustry.voidheart.common.invasion.Gorger.class, around(x, z, 200)).stream()
                        .map(found -> "spinner " + found.willSpin() + " full " + found.isFull() + " ground " + found.onGround() + " burst " + found.burstAge()
                                + " at " + found.position()).toList()) + " cocoons " + server.computeOnServer(minecraft -> minecraft.overworld()
                        .getEntitiesOfClass(BreachCocoon.class, around(x, z, 200)).stream().map(found -> found.position()).toList()) + " gorger was at " + gorger,
                minecraft -> minecraft.overworld().getEntitiesOfClass(net.voxelindustry.voidheart.common.invasion.Gorger.class, around(x, z, 16)).stream()
                        .anyMatch(found -> found.isSpinning()));
        var at = server.computeOnServer(minecraft -> minecraft.overworld().getEntitiesOfClass(net.voxelindustry.voidheart.common.invasion.Gorger.class,
                around(x, z, 16)).getFirst().position());
        aimFrom(context, server, at.x + 3, at.y + 1.2, at.z + 3, at.x, at.y + 0.4, at.z, 15);
        context.takeScreenshot("cocoon-gorger-spinning");
        waitFor(context, server, InvasionBalance.COCOON_SPIN_TICKS + 40, "The spinning gorger should become a cocoon", minecraft ->
                !minecraft.overworld().getEntitiesOfClass(BreachCocoon.class, around(x, z, 16)).isEmpty()
                        && minecraft.overworld().getEntitiesOfClass(net.voxelindustry.voidheart.common.invasion.Gorger.class, around(x, z, 16)).isEmpty());
        context.waitTicks(10);
        context.takeScreenshot("cocoon-spun");
        server.runCommand("kill @e[type=voidheart:breach_cocoon]");
    }

    /**
     * Cocoons swell as they ripen; a ripe one hatches a whole shoggoth with no one near to wake it.
     */
    private static void checkGrowthAndHatching(ClientGameTestContext context, TestServerContext server, int x, int z)
    {
        clearMobs(server);
        int sx = x + SHOW_DX, sz = z + SHOW_DZ;
        place(server, sx - 3, sz, 10);
        place(server, sx, sz, 50);
        place(server, sx + 3, sz, 98);
        aimFrom(context, server, sx + 0.5, FLAT_FEET + 1.6, sz + 7.5, sx + 0.5, FLAT_FEET + 0.6, sz + 0.5, 20);
        context.takeScreenshot("cocoon-growing");
        waitFor(context, server, 400, "The ripe cocoon should hatch", minecraft ->
                !minecraft.overworld().getEntitiesOfClass(LesserShoggoth.class, around(sx, sz, 8)).isEmpty());
        context.takeScreenshot("cocoon-ripe-hatched");
        server.runOnServer(minecraft ->
        {
            var shoggoth = minecraft.overworld().getEntitiesOfClass(LesserShoggoth.class, around(sx, sz, 8)).getFirst();
            expect(shoggoth.getHealth() >= shoggoth.getMaxHealth() - 0.01F, "A ripe cocoon's shoggoth should come out whole, has " + shoggoth.getHealth());
            expect(minecraft.overworld().getEntitiesOfClass(BreachCocoon.class, around(sx, sz, 8)).size() == 2, "The unripe cocoons should still stand");
        });
        clearMobs(server);
    }

    /**
     * A cocoon already breaking open when its breach goes, as when the invasion is deleted while it lies unloaded, falls apart with nothing inside.
     */
    private static void checkOrphaned(ClientGameTestContext context, TestServerContext server, int x, int z, long node)
    {
        clearMobs(server);
        int sx = x + SHOW_DX, sz = z + SHOW_DZ;
        place(server, sx, sz, 100);
        waitFor(context, server, 40, "The ripe cocoon should start breaking open", minecraft ->
                minecraft.overworld().getEntitiesOfClass(BreachCocoon.class, around(sx, sz, 4)).stream().anyMatch(cocoon -> cocoon.breakAge() >= 0));
        server.runOnServer(minecraft -> BreachState.get(minecraft.overworld()).remove(node));
        context.waitTicks(80);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            expect(level.getEntitiesOfClass(BreachCocoon.class, around(sx, sz, 8)).isEmpty(), "The cocoon of a breach gone should fall apart");
            expect(level.getEntitiesOfClass(LesserShoggoth.class, around(sx, sz, 8)).isEmpty(), "Nothing should hatch from the cocoon of a breach gone");
        });

        // Node 0 is a node like any other: a ripe cocoon spun for it, its breach gone, falls apart before it can burst, on its very first tick
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            BreachState.get(level).remove(0L);
            BreachCocoon.spin(level, new net.minecraft.world.phys.Vec3(sx + 4.5, FLAT_FEET, sz + 0.5), 0, 0L, 1);
        });
        context.waitTicks(3);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            expect(level.getEntitiesOfClass(BreachCocoon.class, around(sx + 4, sz, 4)).isEmpty(), "A cocoon spun for node 0, its breach gone, should fall apart");
            expect(level.getEntitiesOfClass(LesserShoggoth.class, around(sx + 4, sz, 8)).isEmpty(), "Nothing should hatch from a cocoon of node 0 gone");
        });
    }

    /**
     * Noise from a player wakes a cocoon half grown and flings a shoggoth at half its health at them; a cocoon a tenth grown sleeps on.
     */
    private static void checkWaking(ClientGameTestContext context, TestServerContext server, int x, int z)
    {
        int wx = x + WAKE_DX, wz = z + WAKE_DZ;
        place(server, wx, wz, 50);
        place(server, wx + 3, wz, 10);
        var stand = new Vec3(wx + 1.5, FLAT_FEET, wz + 6.5);
        aimFrom(context, server, stand.x, stand.y, stand.z, wx + 1.5, FLAT_FEET + 0.6, wz + 0.5, 20);
        context.takeScreenshot("cocoon-before-noise");

        // Blocks broken under the player's feet, one every so often so each vibration reaches the cocoons before the next
        boolean woken = false;
        for (int noise = 0; noise < 8 && !woken; noise++)
        {
            server.runOnServer(minecraft -> GameTestKit.player(minecraft).level().gameEvent(GameEvent.BLOCK_DESTROY, GameTestKit.player(minecraft).position(),
                    GameEvent.Context.of(GameTestKit.player(minecraft), Blocks.STONE.defaultBlockState())));
            context.waitTicks(14);
            if (noise == 1)
                context.takeScreenshot("cocoon-unrest");
            woken = server.computeOnServer(minecraft -> minecraft.overworld().getEntitiesOfClass(BreachCocoon.class, around(wx, wz, 2))
                    .stream().anyMatch(cocoon -> cocoon.breakAge() >= 0));
        }
        expect(woken, "Noise from the player should have woken the half grown cocoon");
        context.takeScreenshot("cocoon-woken");
        waitFor(context, server, 40, "The woken cocoon should break open", minecraft ->
                !minecraft.overworld().getEntitiesOfClass(LesserShoggoth.class, around(wx, wz, 6)).isEmpty());
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var player = GameTestKit.player(minecraft);
            var shoggoth = level.getEntitiesOfClass(LesserShoggoth.class, around(wx, wz, 6)).getFirst();
            float share = shoggoth.getHealth() / shoggoth.getMaxHealth();
            expect(share > 0.45F && share < 0.6F, "A half grown cocoon's shoggoth should come out at about half health, has " + share);
            var toward = player.position().subtract(shoggoth.position()).multiply(1, 0, 1).normalize();
            var flight = shoggoth.getDeltaMovement().multiply(1, 0, 1);
            expect(flight.length() > 0.3 && flight.normalize().dot(toward) > 0.7, "The shoggoth should be flung at the player, moving " + shoggoth.getDeltaMovement());
            var young = level.getEntitiesOfClass(BreachCocoon.class, around(wx + 3, wz, 2));
            expect(young.size() == 1 && young.getFirst().breakAge() < 0, "The cocoon a tenth grown should sleep on through the noise");
            expect(young.getFirst().noise() > 0, "The young cocoon should still have heard the noise");
        });
        context.waitTicks(3);
        context.takeScreenshot("cocoon-shoggoth-flung");
        clearMobs(server);
    }

    /**
     * A blow from a player that doesn't wake a cocoon lands, so a quiet one can kill it and the shoggoth inside; blows enough wake it instead.
     */
    private static void checkBlows(ClientGameTestContext context, TestServerContext server, int x, int z)
    {
        int bx = x + BLOW_DX, bz = z + BLOW_DZ;
        aimFrom(context, server, bx + 0.5, FLAT_FEET, bz + 5.5, bx + 0.5, FLAT_FEET + 0.6, bz + 0.5, 10);
        place(server, bx, bz, 30);
        context.waitTicks(5);
        server.runOnServer(minecraft -> strike(minecraft, bx, bz, 1000));
        context.waitTicks(20);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            expect(level.getEntitiesOfClass(BreachCocoon.class, around(bx, bz, 3)).isEmpty(), "One heavy blow should kill the cocoon");
            expect(level.getEntitiesOfClass(LesserShoggoth.class, around(bx, bz, 6)).isEmpty(), "A cocoon killed should let nothing out");
        });

        place(server, bx, bz, 40);
        context.waitTicks(5);
        for (int blow = 0; blow < 4; blow++)
        {
            server.runOnServer(minecraft -> strike(minecraft, bx, bz, 0.5F));
            context.waitTicks(2);
        }
        waitFor(context, server, 40, "Blows enough should wake the cocoon and let its shoggoth out", minecraft ->
                !minecraft.overworld().getEntitiesOfClass(LesserShoggoth.class, around(bx, bz, 6)).isEmpty());
        clearMobs(server);
    }

    private static void strike(MinecraftServer minecraft, int x, int z, float damage)
    {
        var level = minecraft.overworld();
        var player = GameTestKit.player(minecraft);
        for (var cocoon : level.getEntitiesOfClass(BreachCocoon.class, around(x, z, 3)))
            cocoon.hurtServer(level, level.damageSources().playerAttack(player), damage);
    }

    private static void place(TestServerContext server, int x, int z, int percent)
    {
        server.runCommand("execute positioned " + (x + 0.5) + " " + FLAT_FEET + " " + (z + 0.5) + " rotated 0 0 run voidheart invasion cocoon " + percent);
    }

    private static void clearMobs(TestServerContext server)
    {
        for (var type : List.of("voidheart:breach_cocoon", "voidheart:lesser_shoggoth", "voidheart:gorger"))
            server.runCommand("kill @e[type=" + type + "]");
    }

    private static AABB around(int x, int z, double reach)
    {
        return new AABB(new BlockPos(x, FLAT_FEET, z)).inflate(reach, 24, reach);
    }
}
