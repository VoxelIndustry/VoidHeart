package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import net.minecraft.client.CameraType;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.invasion.keep.KeepBreach;
import net.voxelindustry.voidheart.common.invasion.keep.KeepState;
import net.voxelindustry.voidheart.common.invasion.keep.Keeps;
import net.voxelindustry.voidheart.common.invasion.keep.army.FallenKnight;
import net.voxelindustry.voidheart.common.invasion.keep.wyvern.KeepWyverns;
import net.voxelindustry.voidheart.common.invasion.keep.wyvern.Wyvern;
import net.voxelindustry.voidheart.common.invasion.keep.wyvern.WyvernBalance;
import net.voxelindustry.voidheart.common.invasion.keep.wyvern.WyvernBays;
import net.voxelindustry.voidheart.common.ley.LeyNode;
import net.voxelindustry.voidheart.common.ley.flow.LeyTopology;
import net.voxelindustry.voidheart.common.ley.taint.LeyTaint;
import net.voxelindustry.voidheart.common.ley.taint.LeyTaintState;
import org.jspecify.annotations.Nullable;

import java.util.Locale;

import static net.voxelindustry.voidheart.gametest.GameTestKit.ClientSettings;
import static net.voxelindustry.voidheart.gametest.GameTestKit.FLAT_FEET;
import static net.voxelindustry.voidheart.gametest.GameTestKit.aimFrom;
import static net.voxelindustry.voidheart.gametest.GameTestKit.expect;
import static net.voxelindustry.voidheart.gametest.GameTestKit.freezeTime;
import static net.voxelindustry.voidheart.gametest.GameTestKit.heal;
import static net.voxelindustry.voidheart.gametest.GameTestKit.hideGui;
import static net.voxelindustry.voidheart.gametest.GameTestKit.player;
import static net.voxelindustry.voidheart.gametest.GameTestKit.restoreClient;
import static net.voxelindustry.voidheart.gametest.GameTestKit.waitFor;

/**
 * A keep's Wyverns on a flat world. Its hangar risen, two of its four bays build a Wyvern a part at a time, frame, plates, then canvas, and send it out
 * with a Knight on its back. Sent on its passes at a survival player standing well out past the keep's sorties, one pours its breath along the ground
 * through them, snatches them up and lets go when struck, and runs its Knight's lance through them on a low pass. Downed, it spirals down, breaks apart
 * on the ground, scrap falling from the wreck, its Knight jumping clear and fighting on, and its bay begins building it again; the wreck crumbles in time.
 * Two standing outposts make a third bay due. Captures the bays mid-build, a Wyvern in flight, its breath, a snatch, the lance, the crash and the wreck.
 * Run it alone with -PgameTest=Wyvern; the captures are wyvern-*.png.
 */
public class WyvernClientTest implements FabricClientGameTest
{
    private static final int KEEP_REACH  = 48;
    /** How far out from the keep the player stands, past its sorties' reach at the hangar and well inside its Wyverns'. */
    private static final int STAND_OUT   = 150;
    private static final int STAND_REACH = 24;
    /** The player's health, so the passes can be felt and none of them kills. */
    private static final int HEALTH      = 400;
    private static final int PASS_TICKS  = 20 * 60;
    /** How many swings a carried player takes at most to make it let go, and how far apart. */
    private static final int ESCAPE_SWINGS = 5;
    private static final int SWING_TICKS   = 12;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            var saved = context.computeOnClient(minecraft -> new ClientSettings(minecraft.options.getCameraType(), minecraft.gui.hud.isHidden()));
            try
            {
                world.getConnection().waitForChunksRender();
                freezeTime(server, "noon");
                server.runCommand("difficulty normal");
                server.runCommand("gamerule spawn_mobs false");
                server.runCommand("voidheart invasion breaking off");
                server.runOnServer(WyvernClientTest::clearTaint);
                server.runCommand("effect give @a minecraft:saturation 100000 0 true");
                server.runCommand("attribute @p minecraft:max_health base set " + HEALTH);
                hideGui(context, true);
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));

                var node = nearestNode(server);
                server.runCommand("forceload add " + (node.x() - KEEP_REACH) + " " + (node.z() - KEEP_REACH) + " " + (node.x() + STAND_OUT + STAND_REACH) + " "
                        + (node.z() + KEEP_REACH));
                server.runCommand(at(node));
                server.runCommand(at(node) + " stage hangar");
                server.runCommand(at(node) + " rise all");
                server.runCommand("gamemode creative @a");
                waitFor(context, server, 20 * 120, "The keep should rise whole", minecraft -> live(minecraft, node).raised() >= live(minecraft, node).plan().pieces().size());
                server.runCommand(at(node) + " sortie recall");

                assemble(context, server, world, node);
                launch(context, server, node);
                var standing = standOut(context, server, node);
                breath(context, server, node, standing);
                snatch(context, server, node, standing);
                lance(context, server, node, standing);
                downed(context, server, world, node);
                outpostsMakeMoreDue(context, server, node);

                server.runCommand("gamemode creative @a");
                server.runCommand("attribute @p minecraft:max_health base set 20");
                server.runCommand(at(node) + " clear");
                server.runCommand("forceload remove all");
                server.runOnServer(WyvernClientTest::clearTaint);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    /** At the hangar two bays are due: each stands a Wyvern growing from its frame, the other two stay empty. */
    private static void assemble(ClientGameTestContext context, TestServerContext server, TestSingleplayerContext world, LeyNode node)
    {
        waitFor(context, server, 100, "Two bays should stand a growing Wyvern", minecraft ->
        {
            var keep = live(minecraft, node);
            return WyvernBays.isBuilding(keep.wyvern(0)) && WyvernBays.isBuilding(keep.wyvern(1)) && KeepWyverns.all(minecraft.overworld(), keep).size() == 2;
        });
        server.runOnServer(minecraft ->
        {
            var keep = live(minecraft, node);
            expect(keep.wyvern(2) == WyvernBays.NEVER && keep.wyvern(3) == WyvernBays.NEVER, "The last two bays should stay empty at the hangar with no outposts");
            for (var wyvern : KeepWyverns.all(minecraft.overworld(), keep))
            {
                expect(wyvern.phase() == Wyvern.Phase.ASSEMBLING, "A growing Wyvern should stand in its bay, not " + wyvern.phase());
                expect(wyvern.isInvulnerable() || !wyvern.hurtServer(minecraft.overworld(), minecraft.overworld().damageSources().generic(), 5),
                        "A Wyvern still growing should take no harm");
            }
        });

        server.runCommand(at(node) + " wyvern hangar");
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
        });
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            var keep = live(minecraft, node);
            var player = player(minecraft);
            var bay = KeepWyverns.find(minecraft.overworld(), keep, 0);
            System.out.println("[Wyvern] Keep at " + keep.x() + ", " + keep.base() + ", " + keep.z() + " turned " + keep.plan().turns() + "; viewer at "
                    + player.blockPosition().toShortString() + " yaw " + player.getYRot() + "; bay 0 at " + (bay == null ? "none" : bay.blockPosition().toShortString()
                    + " yaw " + bay.getYRot()));
        });
        world.getConnection().waitForChunksRender();
        for (int[] build : new int[][] { { 20, 45 }, { 55, 80 }, { 95, 100 } })
        {
            server.runCommand(at(node) + " wyvern build 0 " + build[0]);
            server.runCommand(at(node) + " wyvern build 1 " + build[1]);
            float wanted = build[0] / 100F;
            waitFor(context, server, 60, "The first bay's Wyvern should grow to " + build[0] + "%", minecraft ->
            {
                var wyvern = KeepWyverns.find(minecraft.overworld(), live(minecraft, node), 0);
                return wyvern != null && (Math.abs(wyvern.built() - wanted) < 0.03F || wyvern.phase() != Wyvern.Phase.ASSEMBLING);
            });
            context.waitTicks(5);
            context.takeScreenshot("wyvern-building-" + build[0]);
        }
    }

    /** Sent out, each flies from its bay with a Knight on its back. */
    private static void launch(ClientGameTestContext context, TestServerContext server, LeyNode node)
    {
        server.runCommand(at(node) + " wyvern launch");
        waitFor(context, server, 100, "Both Wyverns should fly out ridden", minecraft ->
        {
            var keep = live(minecraft, node);
            var flying = KeepWyverns.all(minecraft.overworld(), keep);
            return flying.size() == 2 && flying.stream().allMatch(wyvern -> wyvern.phase() != Wyvern.Phase.ASSEMBLING && wyvern.rider() instanceof FallenKnight);
        });
        server.runOnServer(minecraft ->
        {
            var keep = live(minecraft, node);
            expect(keep.wyvern(0) == WyvernBays.FLYING && keep.wyvern(1) == WyvernBays.FLYING, "Both bays should count their Wyverns flying");
        });
        context.waitTicks(20);
        var wyvern = server.computeOnServer(minecraft -> KeepWyverns.find(minecraft.overworld(), live(minecraft, node), 0).position());
        face(server);
        context.waitTicks(2);
        context.takeScreenshot("wyvern-launch");
        waitFor(context, server, 20 * 30, () -> "The Wyvern should climb to its patrol, " + server.computeOnServer(minecraft ->
        {
            var keep = live(minecraft, node);
            var flying = KeepWyverns.find(minecraft.overworld(), keep, 0);
            return flying == null ? "it is gone" : "it is " + flying.phase() + " at " + flying.position().subtract(keep.x(), keep.base(), keep.z());
        }), minecraft ->
        {
            var flying = KeepWyverns.find(minecraft.overworld(), live(minecraft, node), 0);
            return flying != null && flying.getY() > live(minecraft, node).base() + 20;
        });
        System.out.println("[Wyvern] Launched from " + wyvern);
    }

    /** Stands the player in survival well out from the keep, past its sorties, on open ground. */
    private static double[] standOut(ClientGameTestContext context, TestServerContext server, LeyNode node)
    {
        double[] standing = { node.x() + STAND_OUT + 0.5, FLAT_FEET, node.z() + 0.5 };
        server.runCommand("tp @a " + standing[0] + " " + standing[1] + " " + standing[2] + " -90 -20");
        server.runCommand("gamemode survival @a");
        server.runOnServer(GameTestKit::heal);
        context.waitTicks(10);
        return standing;
    }

    /** It pours its breath along the ground through the player on a strafing run. */
    private static void breath(ClientGameTestContext context, TestServerContext server, LeyNode node, double[] standing)
    {
        pass(server, node, "breath");
        waitFor(context, server, PASS_TICKS, "The Wyvern should pour its breath", minecraft ->
        {
            var wyvern = nearest(minecraft, node);
            return wyvern != null && wyvern.isBreathing();
        });
        server.runOnServer(minecraft ->
        {
            var wyvern = nearest(minecraft, node);
            var player = player(minecraft);
            System.out.println("[Wyvern] Breath from " + Math.round(wyvern.getY() - player.getY()) + " up and "
                    + Math.round(wyvern.position().subtract(player.position()).horizontalDistance()) + " out, to " + wyvern.breathEnd().subtract(player.position()));
        });
        faceBeside(server, node);
        context.waitTicks(4);
        thirdPerson(context, true);
        context.takeScreenshot("wyvern-breath");
        thirdPerson(context, false);
        waitFor(context, server, PASS_TICKS, "Its breath should burn the player", minecraft -> player(minecraft).getHealth() < HEALTH);
        System.out.println("[Wyvern] Breath left the player at " + server.computeOnServer(minecraft -> player(minecraft).getHealth()));
        settle(context, server, node, standing);
    }

    /** It dives on the player, carries them up, and lets go when they strike it. */
    private static void snatch(ClientGameTestContext context, TestServerContext server, LeyNode node, double[] standing)
    {
        pass(server, node, "snatch");
        waitFor(context, server, PASS_TICKS, "The Wyvern should seize the player", minecraft ->
        {
            var wyvern = nearest(minecraft, node);
            return wyvern != null && wyvern.carried() == player(minecraft);
        });
        waitFor(context, server, 20 * 20, "The Wyvern should carry the player up", minecraft -> player(minecraft).getY() > FLAT_FEET + 8);
        server.runOnServer(minecraft -> player(minecraft).clearFire());
        context.waitTicks(3);
        thirdPerson(context, true);
        context.takeScreenshot("wyvern-snatch");
        thirdPerson(context, false);
        // Struck as a player strikes, looking up at it and swinging, so a carried player's own attack is what frees them
        for (int swing = 0; swing < ESCAPE_SWINGS && !released(server, node); swing++)
        {
            context.runOnClient(minecraft ->
            {
                var carrier = minecraft.player.getVehicle();
                if (carrier != null)
                    minecraft.player.lookAt(EntityAnchorArgument.Anchor.EYES, carrier.getBoundingBox().getCenter());
            });
            context.waitTicks(1);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTicks(SWING_TICKS);
        }
        waitFor(context, server, 40, "Struck, the Wyvern should let the player go", minecraft -> released(minecraft, node));
        waitFor(context, server, 20 * 20, "The player should fall back to the ground", minecraft -> player(minecraft).onGround());
        settle(context, server, node, standing);
    }

    private static boolean released(TestServerContext server, LeyNode node)
    {
        return server.computeOnServer(minecraft -> released(minecraft, node));
    }

    private static boolean released(MinecraftServer minecraft, LeyNode node)
    {
        var wyvern = nearest(minecraft, node);
        return !player(minecraft).isPassenger() && (wyvern == null || wyvern.carried() == null);
    }

    /** Its Knight's lance runs through the player on a low pass. */
    private static void lance(ClientGameTestContext context, TestServerContext server, LeyNode node, double[] standing)
    {
        pass(server, node, "lance");
        waitFor(context, server, PASS_TICKS, "The Wyvern should come in low for its lance", minecraft ->
        {
            var wyvern = nearest(minecraft, node);
            return wyvern != null && wyvern.phase() == Wyvern.Phase.LANCE && wyvern.distanceTo(player(minecraft)) < 14;
        });
        faceBeside(server, node);
        context.waitTicks(2);
        thirdPerson(context, true);
        context.takeScreenshot("wyvern-lance");
        thirdPerson(context, false);
        waitFor(context, server, PASS_TICKS, "The lance should strike the player", minecraft -> player(minecraft).getHealth() <= HEALTH - WyvernBalance.LANCE_DAMAGE + 4);
        settle(context, server, node, standing);
    }

    /**
     * Downed, it spirals down smoking, its Knight jumping clear, breaks apart on the ground and lets fall its scrap; its bay begins building it again, and the
     * wreck crumbles in time. Its Knight keeps fighting afoot.
     */
    private static void downed(ClientGameTestContext context, TestServerContext server, TestSingleplayerContext world, LeyNode node)
    {
        var bay = server.computeOnServer(minecraft -> nearest(minecraft, node).bay());
        var knightId = server.computeOnServer(minecraft -> nearest(minecraft, node).rider().getUUID());
        server.runCommand(at(node) + " wyvern down");
        server.runOnServer(minecraft ->
        {
            var keep = live(minecraft, node);
            expect(WyvernBays.isBuilding(keep.wyvern(bay)), "Its bay should begin building the downed Wyvern again");
        });
        waitFor(context, server, 20, "The downed Wyvern should fall", minecraft -> downedOf(minecraft, node) != null);
        face(server, downedOf(server, node));
        context.waitTicks(6);
        context.takeScreenshot("wyvern-crash");
        waitFor(context, server, WyvernBalance.CRASH_MOST + 40, "The Wyvern should break apart on the ground", minecraft ->
        {
            var wyvern = downedOf(minecraft, node);
            return wyvern != null && wyvern.phase() == Wyvern.Phase.WRECK;
        });
        server.runOnServer(minecraft ->
        {
            var knight = minecraft.overworld().getEntity(knightId);
            expect(knight instanceof FallenKnight fallen && fallen.isFightingOn() && fallen.getTarget() == player(minecraft),
                    "Its Knight should fight on afoot against whoever downed its Wyvern");
        });
        context.waitTicks(10);
        var wreck = server.computeOnServer(minecraft -> downedOf(minecraft, node).position());
        server.runCommand("gamemode creative @a");
        aimFrom(context, server, wreck.x + 7, wreck.y + 4, wreck.z + 7, wreck.x, wreck.y + 0.5, wreck.z);
        world.getConnection().waitForChunksRender();
        context.waitTicks(5);
        context.takeScreenshot("wyvern-wreck");
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var scrap = level.getEntitiesOfClass(ItemEntity.class, new AABB(wreck, wreck).inflate(6),
                    item -> item.getItem().is(Items.IRON_INGOT) || item.getItem().is(Items.IRON_NUGGET));
            expect(!scrap.isEmpty(), "The wreck should let fall its scrap");
            var knight = level.getEntity(knightId);
            expect(knight instanceof FallenKnight fallen && fallen.isAlive() && !fallen.isPassenger(), "Its Knight should have jumped clear and live on");
            System.out.println("[Wyvern] Knight afoot at " + knight.blockPosition().toShortString() + ", its post waiting " + ((FallenKnight) knight).isFightingOn());
        });
        server.runCommand("gamemode survival @a");
        server.runOnServer(GameTestKit::heal);
        waitFor(context, server, 20 * 20, "Its Knight should strike the player afoot", minecraft -> player(minecraft).getHealth() < HEALTH);
        server.runCommand("gamemode creative @a");
        waitFor(context, server, KNIGHT_CALM, "With nobody left to fight, its Knight should take up its bay as its post", minecraft ->
        {
            var knight = minecraft.overworld().getEntity(knightId);
            return knight instanceof FallenKnight fallen && !fallen.isFightingOn() && fallen.post() != null;
        });
        waitFor(context, server, WyvernBalance.WRECK_TICKS + 100, "The wreck should crumble in time", minecraft -> downedOf(minecraft, node) == null);
    }

    /** Two standing outposts, or three, make a third bay due, and it begins building. */
    private static void outpostsMakeMoreDue(ClientGameTestContext context, TestServerContext server, LeyNode node)
    {
        server.runCommand(at(node) + " outpost plant risen");
        server.runCommand(at(node) + " outpost plant risen");
        server.runOnServer(minecraft ->
        {
            var keep = live(minecraft, node);
            keep.setProgress(keep.progress());
            Keeps.tick(minecraft.overworld(), 0.001);
            // Its own clock may have planted one more at the hangar
            expect(keep.outposts() >= 2 && keep.outposts() <= 3, "The keep should count two or three outposts, it counts " + keep.outposts());
            expect(WyvernBays.due(keep.stage(), keep.outposts()) == 3, "Two or three outposts should make a third bay due");
        });
        waitFor(context, server, 60, "The third bay should begin building", minecraft -> WyvernBays.isBuilding(live(minecraft, node).wyvern(2)));
        expect(server.computeOnServer(minecraft -> live(minecraft, node).wyvern(3)) == WyvernBays.NEVER, "The fourth bay should still wait");
    }

    /** Looks over the player's shoulder, so a pass shows the Wyvern and whom it passes at, not the fire on the screen. */
    /** The Knight's few seconds of calm before it takes up its post, and the while its foe takes to drop it. */
    private static final int   KNIGHT_CALM   = 20 * 20;
    private static final float ASIDE_DEGREES = 28;
    private static final float ASIDE_PITCH = 12;

    private static void thirdPerson(ClientGameTestContext context, boolean on)
    {
        context.runOnClient(minecraft -> minecraft.options.setCameraType(on ? CameraType.THIRD_PERSON_BACK : CameraType.FIRST_PERSON));
        context.waitTicks(1);
    }

    /** Sends the nearest Wyvern on a pass at the player, as the player. */
    private static void pass(TestServerContext server, LeyNode node, String move)
    {
        server.runOnServer(GameTestKit::heal);
        server.runCommand(at(node) + " wyvern " + move);
    }

    /** Waits for the pass to end, the player back on their feet where they stood. */
    private static void settle(ClientGameTestContext context, TestServerContext server, LeyNode node, double[] standing)
    {
        waitFor(context, server, PASS_TICKS, "The Wyvern should pull out of its pass", minecraft ->
        {
            var wyvern = nearest(minecraft, node);
            return wyvern == null || wyvern.phase() == Wyvern.Phase.PATROL || wyvern.phase() == Wyvern.Phase.LINE_UP;
        });
        server.runCommand("tp @a " + standing[0] + " " + standing[1] + " " + standing[2]);
        server.runOnServer(minecraft ->
        {
            heal(minecraft);
            player(minecraft).clearFire();
        });
        context.waitTicks(10);
    }

    private static void face(TestServerContext server)
    {
        server.runCommand("execute as @a at @s run tp @s ~ ~ ~ facing entity @e[type=voidheart:wyvern,sort=nearest,limit=1] eyes");
    }

    /** Looks a little aside of the Wyvern on its pass, so the camera over the player's shoulder sees it beside them rather than behind them. */
    private static void faceBeside(TestServerContext server, LeyNode node)
    {
        server.runOnServer(minecraft ->
        {
            var wyvern = nearest(minecraft, node);
            if (wyvern == null)
                return;
            var player = player(minecraft);
            var to = wyvern.position().add(0, wyvern.getBbHeight() / 2, 0).subtract(player.getEyePosition());
            float yaw = (float) Math.toDegrees(Math.atan2(-to.x, to.z)) + ASIDE_DEGREES;
            float pitch = (float) -Math.toDegrees(Math.atan2(to.y, to.horizontalDistance())) + ASIDE_PITCH;
            player.connection.teleport(player.getX(), player.getY(), player.getZ(), yaw, pitch);
        });
    }

    private static void face(TestServerContext server, @Nullable Wyvern wyvern)
    {
        if (wyvern != null)
            server.runCommand("execute as @a at @s run tp @s ~ ~ ~ facing entity " + wyvern.getStringUUID() + " eyes");
    }

    private static @Nullable Wyvern nearest(MinecraftServer minecraft, LeyNode node)
    {
        var player = player(minecraft);
        Wyvern best = null;
        for (var wyvern : KeepWyverns.all(minecraft.overworld(), live(minecraft, node)))
        {
            if (wyvern.isDowned() || wyvern.phase() == Wyvern.Phase.ASSEMBLING)
                continue;
            if (best == null || wyvern.distanceToSqr(player) < best.distanceToSqr(player))
                best = wyvern;
        }
        return best;
    }

    private static @Nullable Wyvern downedOf(TestServerContext server, LeyNode node)
    {
        return server.computeOnServer(minecraft -> downedOf(minecraft, node));
    }

    private static @Nullable Wyvern downedOf(MinecraftServer minecraft, LeyNode node)
    {
        for (var wyvern : KeepWyverns.all(minecraft.overworld(), live(minecraft, node)))
        {
            if (wyvern.isDowned())
                return wyvern;
        }
        return null;
    }

    private static String at(LeyNode node)
    {
        return String.format(Locale.ROOT, "execute as @p positioned %d %d %d run voidheart invasion keep", node.x(), FLAT_FEET, node.z());
    }

    private static KeepBreach live(MinecraftServer minecraft, LeyNode node)
    {
        return KeepState.get(minecraft.overworld()).get(node.id());
    }

    private static LeyNode nearestNode(TestServerContext server)
    {
        var found = server.computeOnServer(minecraft ->
        {
            var topology = LeyTopology.get(minecraft.overworld()).orElseThrow();
            LeyNode best = null;
            for (var region : topology.lattice().regionsAround(0, 0, 1024, true))
            {
                for (var candidate : region.nodes())
                {
                    if (best == null || (long) candidate.x() * candidate.x() + (long) candidate.z() * candidate.z() < (long) best.x() * best.x() + (long) best.z() * best.z())
                        best = candidate;
                }
            }
            return best;
        });
        expect(found != null, "Expected a ley node near the spawn");
        return found;
    }

    private static void clearTaint(MinecraftServer minecraft)
    {
        var state = LeyTaintState.get(minecraft.overworld());
        for (long tainted : new LongArrayList(state.tainted()))
            state.set(tainted, 0);
        LeyTaint.clear();
    }
}
