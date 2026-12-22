package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.travelanchor.TravelAnchorContent;
import net.voxelindustry.voidheart.common.content.travelanchor.TravelAnchorHold;
import net.voxelindustry.voidheart.common.content.travelanchor.TravelAnchorRules;
import net.voxelindustry.voidheart.common.content.travelanchor.TravelAnchors;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The Travel Anchor: it does nothing outside the depths; walking up to the way down and taking it holds the place a step back from where they left from,
 * which a move from one depth to another keeps; used down there it draws its holder back over three seconds, a blow or a second use letting go, lands
 * them beside that place in the overworld and rests a minute.
 */
public class TravelAnchorClientTest implements FabricClientGameTest
{
    private static final double Z = 0.5;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var camera = context.computeOnClient(minecraft -> minecraft.options.getCameraType());
        try
        {
            run(context);
        }
        finally
        {
            context.runOnClient(minecraft -> minecraft.options.setCameraType(camera));
        }
    }

    private static void run(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamerule spawn_mobs false");
            server.runCommand("gamemode survival @a");
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            server.runOnServer(minecraft ->
            {
                var player = player(minecraft);
                player.getInventory().clearContent();
                player.getInventory().setItem(player.getInventory().getSelectedSlot(), new ItemStack(TravelAnchorContent.TRAVEL_ANCHOR));
            });
            server.runCommand("tp @a 0.5 " + FLAT_FEET + " " + Z + " -90 10");
            context.waitTicks(10);

            itemLooks(context);

            rightClick(context);
            waitForClient(context, 20, "Used outside the depths the anchor should say so", minecraft -> overlay(minecraft).contains("only pulls in the depths"));
            expect(!server.computeOnServer(minecraft -> TravelAnchors.drawing(player(minecraft))), "Outside the depths the anchor should not draw");

            // Walk up to the spot the way down is taken from, then take it
            for (int step = 0; step <= 12; step++)
            {
                server.runCommand("tp @a " + (-6 + step * 0.5) + " " + FLAT_FEET + " " + Z + " -90 10");
                context.waitTicks(1);
            }
            server.runCommand("execute as @a run voidheart daedalus enter");
            waitFor(context, server, 400, "The player should reach the Daedalus", minecraft -> player(minecraft).level().dimension() == VoidDaedalus.WORLD_KEY);
            TravelAnchorHold hold = server.computeOnServer(minecraft -> TravelAnchors.hold(player(minecraft)));
            expect(hold != null && hold.dimension() == Level.OVERWORLD, "Entering the depths should hold the overworld, got " + hold);
            expect(hold.at().x() <= -0.5 - 0.0001 && Math.abs(hold.at().x()) < 3, "The held place should be a step back from where they left, at " + hold.at());
            expect(Math.abs(hold.at().y() - FLAT_FEET) < 0.01, "The held place should be on the ground they walked, at " + hold.at());

            // Between depths the way in from outside is kept
            server.runCommand("execute as @a run voidheart shores enter");
            waitFor(context, server, 600, "The player should reach the Shores", minecraft -> player(minecraft).level().dimension() == VoidShores.WORLD_KEY);
            var kept = server.computeOnServer(minecraft -> TravelAnchors.hold(player(minecraft)));
            expect(hold.equals(kept), "Going from the Daedalus to the Shores should keep the held place, got " + kept);
            world.getConnection().waitForChunksRender();
            // The landing's invulnerability would swallow the test blow
            context.waitTicks(80);
            server.runCommand("effect give @a resistance 600 3 true");

            // A second use lets go
            rightClick(context);
            expect(server.computeOnServer(minecraft -> TravelAnchors.drawing(player(minecraft))), "Used in the depths the anchor should start drawing");
            rightClick(context);
            expect(!server.computeOnServer(minecraft -> TravelAnchors.drawing(player(minecraft))), "A second use should let go");

            // A blow breaks it off
            rightClick(context);
            expect(server.computeOnServer(minecraft -> TravelAnchors.drawing(player(minecraft))), "The anchor should draw again");
            server.runOnServer(minecraft -> player(minecraft).hurtServer(player(minecraft).level(), player(minecraft).damageSources().generic(), 2));
            context.waitTicks(2);
            expect(!server.computeOnServer(minecraft -> TravelAnchors.drawing(player(minecraft))), "A blow should break the anchor off");
            expect(server.computeOnServer(minecraft -> player(minecraft).level().dimension()) == VoidShores.WORLD_KEY, "A broken draw should leave the player where they were");

            // Left alone, it draws them home beside the way they took
            Vec3 start = server.computeOnServer(minecraft -> player(minecraft).position());
            rightClick(context);
            context.waitTicks(TravelAnchorRules.OPENING_TICKS / 2);
            context.takeScreenshot("travel-anchor-drawing");
            server.runOnServer(minecraft ->
            {
                expect(TravelAnchors.drawing(player(minecraft)), "The anchor should still be drawing halfway");
                expect(player(minecraft).position().distanceTo(start) < 1, "The player should stay put while it draws");
            });
            var at = hold.at();
            waitFor(context, server, TravelAnchorRules.OPENING_TICKS + 40, "The anchor should draw the player home beside the way down",
                    minecraft -> player(minecraft).level().dimension() == Level.OVERWORLD && player(minecraft).position().distanceTo(at) < 2);
            world.getConnection().waitForChunksRender();
            context.waitTicks(10);
            context.takeScreenshot("travel-anchor-home");
            expect(server.computeOnServer(minecraft -> player(minecraft).getCooldowns().isOnCooldown(player(minecraft).getMainHandItem())),
                    "Having drawn someone home the anchor should rest");
            expect(server.computeOnServer(minecraft -> player(minecraft).getMainHandItem().is(TravelAnchorContent.TRAVEL_ANCHOR)), "The anchor should never be spent");
            server.runCommand("effect clear @a");

            wayTakenInOneTick(context, server);
            holdInTheAir(context, server);
            deathForgetsTheWay(context, server);
        }
    }

    /** Out of the depths and back down before a tick has passed, the way taken is held rather than one from before. */
    private static void wayTakenInOneTick(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            var overworld = minecraft.getLevel(Level.OVERWORLD);
            var shores = minecraft.getLevel(VoidShores.WORLD_KEY);
            go(player, shores, new Vec3(0.5, 200, 0.5));
            player.setAttached(TravelAnchors.HOLD, new TravelAnchorHold(Level.OVERWORLD, new Vec3(500, FLAT_FEET, 500)));
            go(player, overworld, new Vec3(40.5, FLAT_FEET, Z));
            go(player, shores, new Vec3(0.5, 200, 0.5));
            var hold = TravelAnchors.hold(player);
            expect(hold != null && hold.at().distanceTo(new Vec3(40.5, FLAT_FEET, Z)) < 0.01, "Going out and back in a tick should hold the way just taken, got " + hold);
            go(player, overworld, new Vec3(0.5, FLAT_FEET, Z));
        });
        context.waitTicks(10);
    }

    /** A place held in mid-air, as on a jump into a portal, lands its holder on the ground unhurt. */
    private static void holdInTheAir(ClientGameTestContext context, TestServerContext server)
    {
        for (int height : new int[] { 5, 20 })
        {
            server.runCommand("execute as @a run voidheart shores enter");
            waitFor(context, server, 600, "The player should reach the Shores again", minecraft -> player(minecraft).level().dimension() == VoidShores.WORLD_KEY);
            context.waitTicks(20);
            float health = server.computeOnServer(minecraft ->
            {
                var player = player(minecraft);
                player.setHealth(player.getMaxHealth());
                player.getCooldowns().removeCooldown(player.getCooldowns().getCooldownGroup(player.getMainHandItem()));
                player.setAttached(TravelAnchors.HOLD, new TravelAnchorHold(Level.OVERWORLD, new Vec3(0.5, FLAT_FEET + height, Z)));
                return player.getHealth();
            });
            rightClick(context);
            waitFor(context, server, TravelAnchorRules.OPENING_TICKS + 40, "The anchor should draw the player home from a place held in the air",
                    minecraft -> player(minecraft).level().dimension() == Level.OVERWORLD);
            double y = server.computeOnServer(minecraft -> player(minecraft).getY());
            expect(Math.abs(y - FLAT_FEET) < 0.01, "A place held " + height + " blocks up should land on the ground, at " + y);
            context.waitTicks(40);
            expect(server.computeOnServer(minecraft -> player(minecraft).getHealth()) >= health, "Coming home from a place held in the air should not hurt");
        }
    }

    /** Where a player died is no step beside the portal they take after respawning. */
    private static void deathForgetsTheWay(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("gamerule immediate_respawn true");
        server.runCommand("gamerule keep_inventory true");
        server.runCommand("spawnpoint @a 6 " + FLAT_FEET + " 0");
        server.runCommand("tp @a 0.5 " + FLAT_FEET + " " + Z);
        context.waitTicks(5);
        server.runCommand("kill @a");
        waitFor(context, server, 100, "The player should respawn", minecraft -> player(minecraft).isAlive() && player(minecraft).getX() > 4);
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            var spawned = player.position();
            go(player, minecraft.getLevel(VoidShores.WORLD_KEY), new Vec3(0.5, 200, 0.5));
            var hold = TravelAnchors.hold(player);
            expect(hold != null && hold.at().distanceTo(spawned) < 1, "After respawning at " + spawned + " the place held should be from this life, got " + hold);
            go(player, minecraft.getLevel(Level.OVERWORLD), new Vec3(0.5, FLAT_FEET, Z));
        });
        context.waitTicks(5);
    }

    private static void go(ServerPlayer player, ServerLevel level, Vec3 to)
    {
        player.teleport(new TeleportTransition(level, to, Vec3.ZERO, 0, 0, TeleportTransition.DO_NOTHING));
    }

    /** The anchor in hand and in the inventory, with its tooltip. */
    private static void itemLooks(ClientGameTestContext context)
    {
        context.takeScreenshot("travel-anchor-in-hand");
        context.setScreen(() -> new InventoryScreen(net.minecraft.client.Minecraft.getInstance().player));
        context.waitTicks(10);
        double[] cursor = context.computeOnClient(minecraft ->
        {
            var screen = (InventoryScreen) minecraft.gui.screen();
            var slot = screen.getMenu().slots.stream().filter(candidate -> candidate.getItem().is(TravelAnchorContent.TRAVEL_ANCHOR)).findFirst().orElseThrow();
            double scale = minecraft.getWindow().getGuiScale();
            int left = (screen.width - 176) / 2;
            int top = (screen.height - 166) / 2;
            return new double[] { (left + slot.x + 8) * scale, (top + slot.y + 8) * scale };
        });
        context.getInput().setCursorPos(cursor[0], cursor[1]);
        context.waitTicks(5);
        context.takeScreenshot("travel-anchor-inventory");
        context.setScreen(() -> null);
        context.waitTicks(2);
    }
}
