package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.mob.StalkingWraith;
import net.voxelindustry.voidheart.common.content.mob.StalkingWraith.Phase;
import net.voxelindustry.voidheart.common.content.mob.WraithStalk;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The Stalking Wraith against a player in plain diamond: its rush hurts without killing, a step aside during its wind-up dodges it, a blow sets off a short
 * stare rather than a rush, a blocked rush leaves time to strike back once the shield is up again, and a faint wraith far off can't be stared into a rush.
 */
public class StalkingWraithClientTest implements FabricClientGameTest
{
    private static final int FEET = FLAT_FEET;
    private static final double X = 0.5;
    private static final double Z = 0.5;
    // Plain diamond: 28 * (1 - (20 - 28 / 4) / 25) on normal difficulty
    private static final float RUSH_ON_DIAMOND = 13.44F;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamerule spawn_mobs false");
            server.runCommand("difficulty normal");
            server.runCommand("gamemode survival @a");
            clearArea(server, X);
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            context.getInput().pressKey(InputConstants.KEY_F1);
            tp(server, X, FEET, Z);
            context.waitTicks(20);
            server.runOnServer(minecraft ->
            {
                diamond(minecraft);
                heal(minecraft);
            });

            checkFaintGaze(context, server);
            checkRushOnDiamond(context, server);
            checkDodge(context, server);
            checkProvoked(context, server);
            checkShieldWindow(context, server);

            clearScene(server);
            context.getInput().pressKey(InputConstants.KEY_F1);
        }
    }

    /**
     * Twelve blocks off it is only a faint shape, and staring at it then must not count. Close in, the same stare does.
     */
    private static void checkFaintGaze(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var wraith = spawn(minecraft, VoidHeartEntities.STALKING_WRAITH, X + 12, FEET, Z);
            // Held in place so it can't come in closer
            wraith.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        });
        waitFor(context, server, 40, "The stalker should find the player", minecraft -> wraith(minecraft).getTarget() != null);
        for (int tick = 0; tick < 60; tick += 5)
        {
            lookAtStalker(server);
            context.waitTicks(5);
            server.runOnServer(minecraft ->
            {
                var wraith = wraith(minecraft);
                expect(wraith.phase() != Phase.STARE && wraith.contact() == 0, "A stare from twelve blocks must not count, " + describe(minecraft));
            });
        }
        tp(server, X + 7, FEET, Z);
        context.waitTicks(3);
        lookAtStalker(server);
        waitFor(context, server, 20, () -> "Close in, the stare should count, " + server.computeOnServer(StalkingWraithClientTest::describe),
                minecraft -> wraith(minecraft).phase() == Phase.STARE);
        clearScene(server);
        tp(server, X, FEET, Z);
        context.waitTicks(5);
    }

    private static void checkRushOnDiamond(ClientGameTestContext context, TestServerContext server)
    {
        spawnBehind(context, server);
        lookAtStalker(server);
        waitFor(context, server, 60, () -> "A full stare should wind the rush up, " + server.computeOnServer(StalkingWraithClientTest::describe),
                minecraft -> wraith(minecraft).phase() == Phase.WINDUP);
        context.waitTicks(WraithStalk.WINDUP_TICKS / 2);
        context.takeScreenshot("stalking-wraith-windup");
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            expect(player.getHealth() == player.getMaxHealth(), "The wind-up must not hurt yet, health " + player.getHealth());
        });
        waitFor(context, server, 60, "The rush should end", minecraft -> wraith(minecraft).phase() == Phase.RECOVER);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            float lost = player.getMaxHealth() - player.getHealth();
            expect(player.isAlive(), "The rush must not kill from full health through diamond");
            expect(Math.abs(lost - RUSH_ON_DIAMOND) < 1, "The rush should take about " + RUSH_ON_DIAMOND + " through diamond, took " + lost);
        });
    }

    /**
     * Strafing away as the wind-up starts carries the player out of the rush's straight line.
     */
    private static void checkDodge(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(GameTestKit::heal);
        waitFor(context, server, WraithStalk.RECOVER_TICKS + 80, "The stalker should go back to stalking", minecraft -> wraith(minecraft).phase() == Phase.STALK);
        server.runOnServer(StalkingWraithClientTest::lookAway);
        waitFor(context, server, 200, () -> "The stalker should settle behind the player, " + server.computeOnServer(StalkingWraithClientTest::describe),
                StalkingWraithClientTest::holding);
        lookAtStalker(server);
        waitFor(context, server, 60, () -> "A full stare should wind the rush up, " + server.computeOnServer(StalkingWraithClientTest::describe),
                minecraft -> wraith(minecraft).phase() == Phase.WINDUP);
        context.getInput().holdKey(options -> options.keyLeft);
        var rushSeen = new boolean[1];
        waitFor(context, server, 60, "The rush should end", minecraft ->
        {
            rushSeen[0] |= wraith(minecraft).phase() == Phase.RUSH;
            return wraith(minecraft).phase() == Phase.RECOVER;
        });
        context.getInput().releaseKey(options -> options.keyLeft);
        context.takeScreenshot("stalking-wraith-dodged");
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            expect(rushSeen[0], "The stalker should have rushed");
            expect(player.getHealth() == player.getMaxHealth(), "A step aside should dodge the rush, health " + player.getHealth() + ", " + describe(minecraft));
        });
        tp(server, X, FEET, Z);
    }

    /**
     * A blow sets off a short stare, not a rush on the spot, and a blow while it recovers sets off nothing.
     */
    private static void checkProvoked(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(GameTestKit::heal);
        waitFor(context, server, WraithStalk.RECOVER_TICKS + 80, "The stalker should go back to stalking", minecraft -> wraith(minecraft).phase() == Phase.STALK);
        server.runOnServer(StalkingWraithClientTest::lookAway);
        context.waitTicks(3);
        server.runOnServer(StalkingWraithClientTest::strikeStalker);
        context.waitTicks(1);
        server.runOnServer(minecraft ->
        {
            var wraith = wraith(minecraft);
            expect(wraith.phase() == Phase.STARE, "A blow should set off a stare first, " + describe(minecraft));
            expect(!WraithStalk.rushes(wraith.contact()), "The provoked stare should not be over at once, contact " + wraith.contact());
        });
        waitFor(context, server, WraithStalk.PROVOKED_STARE_TICKS + 4, () -> "The provoked stare should wind the rush up, " + server.computeOnServer(StalkingWraithClientTest::describe),
                minecraft -> wraith(minecraft).phase() == Phase.WINDUP);
        waitFor(context, server, 60, "The rush should end", minecraft -> wraith(minecraft).phase() == Phase.RECOVER);
        server.runOnServer(minecraft ->
        {
            expect(player(minecraft).isAlive(), "The provoked rush must not kill through diamond");
            strikeStalker(minecraft);
        });
        context.waitTicks(5);
        server.runOnServer(minecraft -> expect(wraith(minecraft).phase() == Phase.RECOVER, "A blow while it recovers should not provoke it, " + describe(minecraft)));
    }

    /**
     * A blocked rush disables the shield, and the wraith is still recovering when the shield comes back.
     */
    private static void checkShieldWindow(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(GameTestKit::heal);
        waitFor(context, server, WraithStalk.RECOVER_TICKS + 80, "The stalker should go back to stalking", minecraft -> wraith(minecraft).phase() == Phase.STALK);
        server.runOnServer(StalkingWraithClientTest::lookAway);
        waitFor(context, server, 200, () -> "The stalker should settle behind the player, " + server.computeOnServer(StalkingWraithClientTest::describe),
                StalkingWraithClientTest::holding);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
            player.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
        });
        lookAtStalker(server);
        context.waitTicks(3);
        context.getInput().holdKey(options -> options.keyUse);
        context.waitTicks(8);
        server.runOnServer(minecraft -> expect(player(minecraft).isBlocking(), "The player should be blocking"));
        lookAtStalker(server);
        waitFor(context, server, 80, () -> "The stalker should rush the shield, " + server.computeOnServer(StalkingWraithClientTest::describe),
                minecraft -> wraith(minecraft).phase() == Phase.RECOVER);
        context.getInput().releaseKey(options -> options.keyUse);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            expect(player.getHealth() == player.getMaxHealth(), "A raised shield should stop the rush, health " + player.getHealth());
            expect(player.getCooldowns().isOnCooldown(player.getOffhandItem()), "The rush should disable the shield");
        });
        waitFor(context, server, (int) (WraithStalk.SHIELD_DISABLE_SECONDS * 20) + 10, "The shield should come back",
                minecraft -> !player(minecraft).getCooldowns().isOnCooldown(player(minecraft).getOffhandItem()));
        server.runOnServer(minecraft -> expect(wraith(minecraft).phase() == Phase.RECOVER, "The stalker should still be recovering once the shield is back, " + describe(minecraft)));
        server.runOnServer(minecraft -> player(minecraft).setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY));
    }

    private static void spawnBehind(ClientGameTestContext context, TestServerContext server)
    {
        tp(server, X, FEET, Z);
        server.runCommand("tp @a " + X + " " + FEET + " " + Z + " 90 0");
        server.runOnServer(minecraft -> spawn(minecraft, VoidHeartEntities.STALKING_WRAITH, X + 5.5, FEET, Z));
        waitFor(context, server, 40, "The stalker should find the player", minecraft -> wraith(minecraft).getTarget() != null);
    }

    private static boolean holding(MinecraftServer minecraft)
    {
        var wraith = wraith(minecraft);
        var player = player(minecraft);
        return WraithStalk.isHolding(wraith.distanceTo(player), WraithStalk.isBehind(player.position(), player.getViewVector(1), wraith.position()));
    }

    private static void strikeStalker(MinecraftServer minecraft)
    {
        var player = player(minecraft);
        wraith(minecraft).hurtServer(minecraft.overworld(), player.damageSources().playerAttack(player), 2);
    }

    private static void diamond(MinecraftServer minecraft)
    {
        var player = player(minecraft);
        player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
        player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
        player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.DIAMOND_LEGGINGS));
        player.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.DIAMOND_BOOTS));
    }

    private static StalkingWraith wraith(MinecraftServer minecraft)
    {
        return first(minecraft, VoidHeartEntities.STALKING_WRAITH);
    }

    private static void lookAtStalker(TestServerContext server)
    {
        server.runOnServer(minecraft -> aimPlayer(player(minecraft), wraith(minecraft).getEyePosition()));
    }

    private static void lookAway(MinecraftServer minecraft)
    {
        var player = player(minecraft);
        aimPlayer(player, player.getEyePosition().add(player.getEyePosition().subtract(wraith(minecraft).getEyePosition()).multiply(1, 0, 1)));
    }

    private static void aimPlayer(ServerPlayer player, Vec3 at)
    {
        var eye = player.getEyePosition();
        double dx = at.x - eye.x;
        double dy = at.y - eye.y;
        double dz = at.z - eye.z;
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)));
        player.connection.teleport(player.getX(), player.getY(), player.getZ(), yaw, pitch);
    }

    private static String describe(MinecraftServer minecraft)
    {
        var wraith = wraith(minecraft);
        var player = player(minecraft);
        return "stalker at " + wraith.position() + " in " + wraith.phase() + " contact " + wraith.contact() + ", " + wraith.distanceTo(player)
               + " from the player at " + player.position() + " looking " + player.getViewVector(1) + ", health " + player.getHealth();
    }
}
