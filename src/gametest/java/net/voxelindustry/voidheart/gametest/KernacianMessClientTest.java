package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.atelier.AtelierOrreryTile;
import net.voxelindustry.voidheart.common.content.atelier.AtelierStarFloorBlock;
import net.voxelindustry.voidheart.common.content.atelier.mess.MessCore;
import net.voxelindustry.voidheart.common.content.mob.VoidFireBeam;
import net.voxelindustry.voidheart.common.content.atelier.mess.KernacianMess;
import net.voxelindustry.voidheart.common.content.atelier.mess.MessFloor;
import net.voxelindustry.voidheart.common.content.atelier.mess.MessTactics.Action;
import net.voxelindustry.voidheart.common.world.atelier.AtelierSite;
import net.voxelindustry.voidheart.common.world.atelier.Ateliers;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;
import net.voxelindustry.voidheart.common.world.underway.UnderwayLevels;

import static net.voxelindustry.voidheart.common.content.atelier.mess.AtelierBalance.*;
import static net.voxelindustry.voidheart.common.world.atelier.AtelierPlan.*;
import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The Kernacian Mess's first phase in its atelier, against a survival player in netherite with Protection IV: dormant and unharmed in the middle
 * of the star chart until someone treads it, then its blades, its hammer and the ring the hammer sends out, its arbalest against a raised shield,
 * its leap and the tiles it breaks, which vent; and that it never leaves the star chart.
 */
public class KernacianMessClientTest implements FabricClientGameTest
{
    private static final int CHUNK_TIMEOUT_TICKS = 2400;
    private static final int FLOOR = UnderwayLevels.MIN_Y + FOUNDRY_FLOOR;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var camera = context.computeOnClient(minecraft -> minecraft.options.getCameraType());
        boolean hudWasHidden = context.computeOnClient(minecraft -> minecraft.gui.hud.isHidden());
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            server.runCommand("difficulty normal");
            server.runCommand("gamerule spawn_mobs false");
            server.runCommand("gamerule keep_inventory true");
            server.runCommand("gamerule immediate_respawn true");
            server.runCommand("gamemode creative @a");
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            if (!hudWasHidden)
                context.getInput().pressKey(InputConstants.KEY_F1);

            server.runCommand("execute as @a run voidheart atelier enter");
            context.waitTicks(20);
            world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
            var site = server.computeOnServer(minecraft -> Ateliers.at(VoidDaedalus.level(minecraft).getSeed(), DistrictPos.at(player(minecraft).getBlockX(),
                    player(minecraft).getBlockZ())));
            expect(site != null, "Not in an atelier");
            // Stand on the balcony to load the hall, then light it and stand its Mess
            stand(server, site, CENTRE_X, GALLERY_FLOOR + 1, CENTRE_Z + 26, CENTRE_X, FOUNDRY_FLOOR + 2, CENTRE_Z);
            world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
            server.runCommand("execute as @a run voidheart atelier lights on");
            server.runCommand("execute as @a run voidheart atelier mess spawn");
            server.runCommand("effect give @a minecraft:night_vision infinite 0 true");
            armour(server);

            dormantAndWaking(context, server, site);
            twinCut(context, server, site);
            hammer(context, server, site);
            arbalest(context, server, site);
            leapAndVents(context, server, site);
            staysOnTheChart(context, server, site);
            coreBared(context, server, site);

            server.runCommand("effect clear @a");
            server.runCommand("gamemode creative @a");
        }
        finally
        {
            context.runOnClient(minecraft -> minecraft.options.setCameraType(camera));
            if (context.computeOnClient(minecraft -> minecraft.gui.hud.isHidden()) != hudWasHidden)
                context.getInput().pressKey(InputConstants.KEY_F1);
        }
    }

    /** Which way it faced standing dormant, along which the chart is clear of the pedestals round it. */
    private static float standingYaw;

    private static void dormantAndWaking(ClientGameTestContext context, TestServerContext server, AtelierSite site)
    {
        server.runOnServer(minecraft ->
        {
            var mess = mess(minecraft, site);
            expect(mess.action() == Action.DORMANT, "The Mess does not stand dormant");
            expect(mess.getMaxHealth() == HEALTH, "The Mess has " + mess.getMaxHealth() + " health");
            mess.hurtServer(VoidDaedalus.level(minecraft), player(minecraft).damageSources().playerAttack(player(minecraft)), 20);
            expect(mess.getHealth() == HEALTH, "The dormant Mess was harmed");
            standingYaw = mess.getYRot();
        });
        stand(server, site, CENTRE_X + 2, FOUNDRY_FLOOR + 2, CENTRE_Z + 7, MESS_X, MESS_Y + 3, MESS_Z);
        context.waitTicks(10);
        shot(context, "mess-dormant");

        // Treading the star chart wakes it
        server.runCommand("effect give @a minecraft:resistance infinite 4 true");
        stand(server, site, CENTRE_X + 2, FOUNDRY_FLOOR + 1, CENTRE_Z + 7, MESS_X, MESS_Y + 3, MESS_Z);
        server.runCommand("gamemode survival @a");
        waitFor(context, server, 20, "Stepping onto the star chart did not wake the Mess", minecraft -> mess(minecraft, site).action() == Action.WAKING);
        long woke = time(server);
        for (int moment : new int[] { 10, 35, 60 })
        {
            context.waitTicks((int) Math.max(0, woke + moment - time(server)));
            shot(context, "mess-waking-" + moment);
        }
        waitFor(context, server, WAKE_TICKS + 20, "The Mess never finished waking", minecraft -> mess(minecraft, site).action() != Action.WAKING);
        server.runOnServer(minecraft -> expect(mess(minecraft, site).isBossBarShownTo(player(minecraft)), "The awake Mess shows no boss bar"));
        calm(server);
    }

    /** With the game frozen mid-swish, steps the camera across the blades' trails from close by, so flicker shows between frames. */
    private static void sweepTheSwish(ClientGameTestContext context, TestServerContext server, AtelierSite site)
    {
        server.runCommand("tick freeze");
        var at = server.computeOnServer(minecraft -> mess(minecraft, site).position().add(0, 3, 0));
        var away = server.computeOnServer(minecraft -> player(minecraft).position()).subtract(at).multiply(1, 0, 1).normalize();
        for (int step = 0; step < 6; step++)
        {
            var from = at.add(away.scale(5)).add(-away.z * step * 0.08, -3, away.x * step * 0.08);
            server.runCommand("execute in voidheart:daedalus run tp @a " + aimedPose(from.x, from.y, from.z, at.x, at.y, at.z));
            context.waitTicks(2);
            shot(context, "mess-twin-cut-swish-sweep-" + step);
        }
        server.runCommand("tick unfreeze");
    }

    private static void twinCut(ClientGameTestContext context, TestServerContext server, AtelierSite site)
    {
        float before = strike(context, server, site, 3, Action.TWIN_CUT);
        context.waitTicks(TWIN_CUT_WINDUP - 4);
        shot(context, "mess-twin-cut-raised");
        context.waitTicks(5);
        shot(context, "mess-twin-cut-strike");
        context.waitTicks(1);
        shot(context, "mess-twin-cut-swish");
        context.waitTicks(5);
        // One blade takes about 4.3 health through netherite and Protection IV, both about 8.5
        server.runOnServer(minecraft -> expect(player(minecraft).getHealth() <= before - 7, "Both blades of the Twin Cut should land, the player lost only "
                + (before - player(minecraft).getHealth())));
        calm(server);

        // From farther off, where the whole of each blade's arc is in sight
        context.waitTicks(TWIN_CUT_RECOVER);
        strike(context, server, site, 8, Action.TWIN_CUT);
        context.waitTicks(TWIN_CUT_WINDUP + 1);
        shot(context, "mess-twin-cut-swish-far");
        sweepTheSwish(context, server, site);
        context.waitTicks(1);
        shot(context, "mess-twin-cut-swish-far-late");
        context.waitTicks(TWIN_CUT_RECOVER);
        calm(server);
    }

    private static void hammer(ClientGameTestContext context, TestServerContext server, AtelierSite site)
    {
        centre(server, site);
        float before = strike(context, server, site, 3, Action.HAMMER);
        var spot = server.computeOnServer(minecraft -> mess(minecraft, site).spot());
        context.waitTicks(HAMMER_WINDUP - 6);
        shot(context, "mess-hammer-raised");
        context.waitTicks(8);
        shot(context, "mess-hammer-slam");
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            expect(player.getHealth() <= before - 6, "The Hammer Fall should strike hard, the player lost only " + (before - player.getHealth()));
            expect(player.getRemainingFireTicks() > 0, "The red-hot hammer did not set the player it struck alight");
            var tile = VoidDaedalus.level(minecraft).getBlockState(BlockPos.containing(spot.x, FLOOR, spot.z));
            expect(tile.getBlock() instanceof AtelierStarFloorBlock && tile.getValue(AtelierStarFloorBlock.CRACK) >= MessFloor.CRACKED, "The hammer did not crack the tile it struck");
        });
        context.waitTicks(HAMMER_RECOVER);
        calm(server);

        // A body four blocks past where the hammer falls is caught by the ring as it rolls out
        float ringBefore = strike(context, server, site, 7, Action.HAMMER);
        context.waitTicks(HAMMER_WINDUP + 4);
        shot(context, "mess-hammer-ring");
        context.waitTicks(10);
        server.runOnServer(minecraft -> expect(player(minecraft).getHealth() < ringBefore, "The hammer's ring did not catch a player on the ground"));
        calm(server);
    }

    private static void arbalest(ClientGameTestContext context, TestServerContext server, AtelierSite site)
    {
        centre(server, site);
        server.runCommand("item replace entity @a weapon.offhand with minecraft:shield");
        float before = strike(context, server, site, 15, null);
        // Raised as a player raises it, by holding use with the shield in the off hand
        context.getInput().holdKey(options -> options.keyUse);
        context.waitTicks(8);
        server.runOnServer(minecraft -> mess(minecraft, site).perform(Action.ARBALEST));
        context.waitTicks(ARBALEST_AIM - 6);
        shot(context, "mess-arbalest-aim");
        context.waitTicks(7);
        shot(context, "mess-arbalest-loosed");
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            var mess = mess(minecraft, site);
            expect(player.getCooldowns().isOnCooldown(new ItemStack(Items.SHIELD)), "The bolt did not knock the shield out of use: blocking " + player.isBlocking()
                    + ", using " + player.isUsingItem() + " " + player.getUseItem() + ", health " + player.getHealth() + " of " + before + ", at " + player.position()
                    + ", the Mess at " + mess.position() + " " + mess.action() + " spot " + mess.spot() + " reload " + mess.reloadTicks());
            expect(player.getHealth() >= before - 0.01F, "The bolt went through a raised shield");
        });
        context.getInput().releaseKey(options -> options.keyUse);
        server.runCommand("item replace entity @a weapon.offhand with minecraft:air");
        context.waitTicks(ARBALEST_RELOAD + ARBALEST_RECOVER + 2);
        centre(server, site);
        float unshielded = strike(context, server, site, 15, Action.ARBALEST);
        context.waitTicks(ARBALEST_AIM + 3);
        server.runOnServer(minecraft -> expect(player(minecraft).getHealth() < unshielded, "The bolt missed a player standing in its line"));
        calm(server);
    }

    private static void leapAndVents(ClientGameTestContext context, TestServerContext server, AtelierSite site)
    {
        centre(server, site);
        float before = strike(context, server, site, 10, Action.CROUCH);
        float messBefore = server.computeOnServer(minecraft -> mess(minecraft, site).getHealth());
        context.waitTicks(10);
        shot(context, "mess-leap-crouch");
        // It keeps its eye on its target through the crouch, and leaps for where the target stands as it leaves the floor
        waitFor(context, server, LEAP_CROUCH, "The Mess never leapt", minecraft -> mess(minecraft, site).action() == Action.LEAP);
        var takeoff = server.computeOnServer(minecraft -> player(minecraft).position());
        context.waitTicks(LEAP_FLIGHT / 2);
        shot(context, "mess-leap-air");
        context.waitTicks(LEAP_FLIGHT * 3 / 10 - 1);
        // Looking up at it as it comes down, from where it will land
        server.runOnServer(minecraft ->
        {
            var mess = mess(minecraft, site);
            var player = player(minecraft);
            player.connection.teleport(player.getX(), player.getY(), player.getZ(), player.getYRot(), -45);
            player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, mess.position().add(0, 1, 0));
        });
        context.waitTicks(1);
        shot(context, "mess-leap-hammer-first");
        waitFor(context, server, LEAP_FLIGHT + 10, "The Mess never landed", minecraft -> mess(minecraft, site).action() == Action.WEDGED);
        shot(context, "mess-leap-landed");
        server.runOnServer(minecraft ->
        {
            var mess = mess(minecraft, site);
            var level = VoidDaedalus.level(minecraft);
            expect(Math.hypot(mess.getX() - takeoff.x, mess.getZ() - takeoff.z) < 1.5, "The Mess did not land where its target stood: it is at " + mess.position() + ", the target stood at " + takeoff + ", it is " + mess.action());
            expect(mess.getHealth() >= messBefore, "The Mess was hurt by its own landing");
            expect(player(minecraft).getHealth() < before, "The landing did not strike the player standing there");
            expect(player(minecraft).getRemainingFireTicks() > 0, "The hammer the Mess landed on did not set the player alight");
            var under = level.getBlockState(BlockPos.containing(mess.getX(), FLOOR, mess.getZ()));
            expect(under.getBlock() instanceof AtelierStarFloorBlock && under.getValue(AtelierStarFloorBlock.CRACK) == MessFloor.BROKEN, "The tile under the landing did not break");
            expect(!mess.brokenTiles().isEmpty(), "The Mess does not know of the tiles it broke");
            int cracked = 0;
            for (int dz = -3; dz <= 3; dz++)
                for (int dx = -3; dx <= 3; dx++)
                {
                    var tile = level.getBlockState(BlockPos.containing(mess.getX() + dx, FLOOR, mess.getZ() + dz));
                    if (tile.getBlock() instanceof AtelierStarFloorBlock && tile.getValue(AtelierStarFloorBlock.CRACK) > MessFloor.WHOLE)
                        cracked++;
                }
            expect(cracked >= 20, "Only " + cracked + " tiles cracked round the landing");
        });
        context.waitTicks(WEDGED_TICKS);
        calm(server);

        // Broken tiles vent: stand in one and wait for its jet
        long tile = server.computeOnServer(minecraft -> mess(minecraft, site).brokenTiles().iterator().nextLong());
        int x = MessFloor.unpackX(tile), z = MessFloor.unpackZ(tile);
        server.runCommand("execute in voidheart:daedalus run tp @a " + (x + 0.5) + " " + FLOOR + " " + (z + 0.5));
        stand(context, server, site, x, z);
        // Spared most of what the Mess deals meanwhile, but not all, so the steam still lands
        server.runCommand("effect give @a minecraft:resistance infinite 2 true");
        server.runCommand("gamemode survival @a");
        waitFor(context, server, VENT_PERIOD + 10, "A broken tile never scalded the player standing in it", minecraft ->
        {
            var last = player(minecraft).getLastDamageSource();
            return last != null && last.is(KernacianMess.STEAM);
        });
        calm(server);

        // From a few blocks off, the broken tiles, and one of them jetting
        server.runCommand("execute in voidheart:daedalus run tp @a " + aimedPose(x + 4.5, FLOOR + 1.6, z + 4.5, x + 0.5, FLOOR + 0.5, z + 0.5));
        context.waitTicks(10);
        shot(context, "mess-cracked-tiles");
        waitFor(context, server, VENT_PERIOD, "The broken tile never jetted", minecraft ->
                MessFloor.vent(x, z, VoidDaedalus.level(minecraft).getGameTime()) == MessFloor.Vent.JET);
        context.waitTicks(6);
        shot(context, "mess-vent-jet");
    }

    private static void staysOnTheChart(ClientGameTestContext context, TestServerContext server, AtelierSite site)
    {
        stand(server, site, CENTRE_X, GALLERY_FLOOR + 1, CENTRE_Z + 26, MESS_X, MESS_Y + 2, MESS_Z);
        server.runCommand("gamemode survival @a");
        var centre = new Vec3(site.worldX(CENTRE_X, CENTRE_Z) + 0.5, 0, site.worldZ(CENTRE_X, CENTRE_Z) + 0.5);
        for (int tick = 0; tick < 120; tick++)
        {
            context.waitTick();
            int at = tick;
            server.runOnServer(minecraft ->
            {
                var mess = mess(minecraft, site);
                expect(Math.hypot(mess.getX() - centre.x, mess.getZ() - centre.z) <= ARENA_RADIUS, "The Mess left the star chart " + at + " ticks in");
            });
        }
        calm(server);
    }

    /**
     * Stands the player in creative at a distance in front of the Mess, heals them, then in the same tick makes them a target and has the Mess
     * strike, so it can't choose something else first.
     *
     * @param action what the Mess does, or null to only stand the player there
     * @return the player's health before the strike
     */
    private static float strike(ClientGameTestContext context, TestServerContext server, AtelierSite site, double distance, Action action)
    {
        server.runCommand("gamemode creative @a");
        server.runCommand("effect clear @a minecraft:resistance");
        var at = server.computeOnServer(minecraft ->
        {
            var mess = mess(minecraft, site);
            double yaw = Math.toRadians(mess.getYRot());
            return new Vec3(mess.getX() - Math.sin(yaw) * distance, FLOOR + 1, mess.getZ() + Math.cos(yaw) * distance);
        });
        var messAt = server.computeOnServer(minecraft -> mess(minecraft, site).position());
        server.runCommand("execute in voidheart:daedalus run tp @a " + aimedPose(at.x, at.y, at.z, messAt.x, messAt.y + 3, messAt.z));
        context.waitTicks(4);
        return server.computeOnServer(minecraft ->
        {
            var player = player(minecraft);
            heal(minecraft);
            player.setGameMode(GameType.SURVIVAL);
            if (action != null)
                mess(minecraft, site).perform(action);
            return player.getHealth();
        });
    }

    /**
     * At half its health it kneels, can't be harmed while its chest opens, and stands again with its core bare: blows that find the core do
     * double damage, the core fires the Dragoon's beam, and after it the core vents. The orrery overhead speeds up.
     */
    private static void coreBared(ClientGameTestContext context, TestServerContext server, AtelierSite site)
    {
        centre(server, site);
        calm(server);
        var messAt = server.computeOnServer(minecraft -> mess(minecraft, site).position());
        var front = server.computeOnServer(minecraft ->
        {
            double yaw = Math.toRadians(mess(minecraft, site).getYRot());
            return new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
        });
        var watch = messAt.add(front.scale(6)).add(0, 0, 0);
        server.runCommand("execute in voidheart:daedalus run tp @a " + aimedPose(watch.x, FLOOR + 1, watch.z, messAt.x, messAt.y + 3, messAt.z));
        context.waitTicks(4);
        server.runOnServer(minecraft ->
        {
            var mess = mess(minecraft, site);
            expect(!mess.coreOpen(), "The core was bare before half health");
            mess.setHealth(mess.getMaxHealth() * CORE_OPENS_AT);
        });
        waitFor(context, server, 10, "The Mess never began to open its chest", minecraft -> mess(minecraft, site).action() == Action.OPENING);
        server.runOnServer(minecraft ->
        {
            var mess = mess(minecraft, site);
            float before = mess.getHealth();
            mess.damageCooldownTime = 0;
            mess.hurtServer(VoidDaedalus.level(minecraft), player(minecraft).damageSources().playerAttack(player(minecraft)), 20);
            expect(mess.getHealth() == before, "The Mess was harmed while its chest opened");
            expect(mess.coreOpen(), "The core is not counted bare as the chest opens");
        });
        context.waitTicks(CHEST_OPENS_FROM + 6);
        shot(context, "mess-opening-doors");
        context.waitTicks(CHEST_OPEN_TICKS / 2);
        shot(context, "mess-opening-iris");
        waitFor(context, server, OPENING_TICKS, "The Mess never stood again", minecraft -> mess(minecraft, site).action() != Action.OPENING);
        server.runOnServer(minecraft -> mess(minecraft, site).setNoAi(true));
        context.waitTicks(4);
        shot(context, "mess-core-bare");
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            var orrery = level.getBlockEntity(BlockPos.containing(messAt.x, UnderwayLevels.MIN_Y + ORRERY_Y, messAt.z));
            expect(orrery instanceof AtelierOrreryTile tile && tile.isHastened(), "The orrery did not speed up as the core was bared");
        });

        // The same swing at its legs and at its core: on the core it does twice the damage before armour
        server.runCommand("item replace entity @a weapon.mainhand with minecraft:netherite_sword");
        float onLegs = blowAt(context, server, site, messAt, front, 0.8);
        float onCore = blowAt(context, server, site, messAt, front, MessCore.centre(0, 0, 0, 0, Action.STALKING)[1]);
        expect(onLegs > 0, "A swing at its legs did no harm");
        expect(onCore > onLegs * 1.5F, "A swing at the core took " + onCore + ", one at the legs " + onLegs);
        server.runCommand("item replace entity @a weapon.mainhand with minecraft:air");
        server.runOnServer(minecraft -> mess(minecraft, site).setNoAi(false));

        // Its beam from the core, then the core vents
        float before = strike(context, server, site, 12, Action.BEAM);
        context.waitTicks(VoidFireBeam.CHARGE_TICKS - 6);
        shot(context, "mess-beam-charging");
        context.waitTicks(16);
        shot(context, "mess-beam");
        context.waitTicks(VoidFireBeam.FIRE_TICKS - 10);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            expect(player.getHealth() < before, "The beam did not burn the player standing in its line");
            expect(player.getRemainingFireTicks() > 0, "The beam did not set the player alight");
        });
        waitFor(context, server, 20, "The core never vented after the beam", minecraft -> mess(minecraft, site).venting() > 0);
        context.waitTicks(2);
        shot(context, "mess-venting");
        calm(server);
    }

    /**
     * Swings at the Mess with the attack key, standing before it and looking at a height on it, once the swing has recharged.
     *
     * @return the health the blow took
     */
    private static float blowAt(ClientGameTestContext context, TestServerContext server, AtelierSite site, Vec3 messAt, Vec3 front, double height)
    {
        var stand = messAt.add(front.scale(2.5));
        var aim = messAt.add(0, height, 0);
        server.runCommand("execute in voidheart:daedalus run tp @a " + aimedPose(stand.x, FLOOR + 1, stand.z, aim.x, aim.y, aim.z));
        context.waitTicks(2);
        context.runOnClient(minecraft ->
        {
            var eyes = minecraft.player.getEyePosition();
            double dx = aim.x - eyes.x, dy = aim.y - eyes.y, dz = aim.z - eyes.z;
            minecraft.player.setYRot((float) Math.toDegrees(Math.atan2(-dx, dz)));
            minecraft.player.setXRot((float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz))));
        });
        context.waitTicks(25);
        expectClient(context, "The crosshair is not on the Mess", minecraft -> minecraft.hitResult instanceof EntityHitResult hit && hit.getEntity() instanceof KernacianMess);
        float before = server.computeOnServer(minecraft ->
        {
            var mess = mess(minecraft, site);
            mess.damageCooldownTime = 0;
            return mess.getHealth();
        });
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(2);
        return before - server.computeOnServer(minecraft -> mess(minecraft, site).getHealth());
    }

    /**
     * Brings the Mess back to the middle of the chart facing as it stood dormant, so a target placed some way before it stands inside the rim
     * it keeps to, with nothing between them.
     */
    private static void centre(TestServerContext server, AtelierSite site)
    {
        server.runOnServer(minecraft ->
        {
            var mess = mess(minecraft, site);
            mess.snapTo(site.worldX(CENTRE_X, CENTRE_Z) + 0.5, FLOOR + 1, site.worldZ(CENTRE_X, CENTRE_Z) + 0.5, standingYaw, 0);
            mess.setYBodyRot(standingYaw);
            mess.setYHeadRot(standingYaw);
        });
    }

    /** Takes the player out of the fight and lets the Mess go back to stalking no one. */
    private static void calm(TestServerContext server)
    {
        server.runCommand("gamemode creative @a");
        server.runOnServer(GameTestKit::heal);
        server.runOnServer(minecraft -> player(minecraft).setRemainingFireTicks(0));
    }

    private static void armour(TestServerContext server)
    {
        for (var piece : new String[][] { { "armor.head", "netherite_helmet" }, { "armor.chest", "netherite_chestplate" }, { "armor.legs", "netherite_leggings" },
                { "armor.feet", "netherite_boots" } })
            server.runCommand("item replace entity @a " + piece[0] + " with minecraft:" + piece[1] + "[enchantments={\"minecraft:protection\":4}]");
    }

    private static KernacianMess mess(MinecraftServer minecraft, AtelierSite site)
    {
        var level = VoidDaedalus.level(minecraft);
        var centre = new Vec3(site.worldX(CENTRE_X, CENTRE_Z) + 0.5, FLOOR + 1, site.worldZ(CENTRE_X, CENTRE_Z) + 0.5);
        var found = level.getEntitiesOfClass(KernacianMess.class, new net.minecraft.world.phys.AABB(centre, centre).inflate(ARENA_RADIUS + 2, 30, ARENA_RADIUS + 2));
        if (found.isEmpty())
        {
            var all = new StringBuilder();
            for (var entity : level.getAllEntities())
                if (entity instanceof KernacianMess other)
                    all.append(other.position()).append(" health ").append(other.getHealth()).append(" ").append(other.action()).append("; ");
            expect(false, "No Kernacian Mess on the star chart round " + centre + ", only " + all + " player at " + player(minecraft).position());
        }
        return found.getFirst();
    }

    private static long time(TestServerContext server)
    {
        return server.computeOnServer(minecraft -> VoidDaedalus.level(minecraft).getGameTime());
    }

    private static void stand(TestServerContext server, AtelierSite site, int x, int y, int z, int toX, int toY, int toZ)
    {
        server.runCommand("execute in voidheart:daedalus run tp @a " + aimedPose(site.worldX(x, z) + 0.5, UnderwayLevels.MIN_Y + y, site.worldZ(x, z) + 0.5,
                site.worldX(toX, toZ) + 0.5, UnderwayLevels.MIN_Y + toY + 0.5, site.worldZ(toX, toZ) + 0.5));
    }

    /** Stands the player in a world place, looking at the Mess. */
    private static void stand(ClientGameTestContext context, TestServerContext server, AtelierSite site, int x, int z)
    {
        var messAt = server.computeOnServer(minecraft -> mess(minecraft, site).position());
        server.runCommand("execute in voidheart:daedalus run tp @a " + aimedPose(x + 0.5, FLOOR, z + 0.5, messAt.x, messAt.y + 3, messAt.z));
        context.waitTicks(4);
    }

    private static void shot(ClientGameTestContext context, String name)
    {
        context.takeScreenshot(TestScreenshotOptions.of(name).withSize(1280, 720));
    }
}
