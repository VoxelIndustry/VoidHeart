package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.voxelindustry.voidheart.client.screen.LeafScreen;
import net.voxelindustry.voidheart.common.content.atelier.AtelierArena;
import net.voxelindustry.voidheart.common.content.atelier.AtelierLockTile;
import net.voxelindustry.voidheart.common.content.atelier.TubeLatticeTile;
import net.voxelindustry.voidheart.common.content.atelier.AtelierContent;
import net.voxelindustry.voidheart.common.content.atelier.AtelierOrreryTile;
import net.voxelindustry.voidheart.common.content.atelier.AtelierPropBlock;
import net.voxelindustry.voidheart.common.content.atelier.AtelierRecords;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.world.atelier.AtelierPlan;
import net.voxelindustry.voidheart.common.world.atelier.AtelierProp;
import net.voxelindustry.voidheart.common.world.atelier.AtelierWaking;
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
import net.voxelindustry.voidheart.common.world.underway.AtelierGallery;
import net.voxelindustry.voidheart.common.world.underway.UnderwayLevels;

import static net.voxelindustry.voidheart.common.content.atelier.mess.AtelierBalance.*;
import static net.voxelindustry.voidheart.common.world.atelier.AtelierPlan.*;
import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The Kernacian Mess's first phase in its atelier, against a survival player in netherite with Protection IV: dormant and unharmed in the middle
 * of the star chart until someone has trodden it through the hall's alarm, which runs back if they leave, then its blades, its hammer and the ring the hammer sends out, its arbalest against a raised shield,
 * its leap and the tiles it breaks, which vent; and that it never leaves the star chart.
 */
public class KernacianMessClientTest implements FabricClientGameTest
{
    private static final int CHUNK_TIMEOUT_TICKS = 2400;
    private static final int FLOOR = UnderwayLevels.MIN_Y + FOUNDRY_FLOOR;

    private static boolean listening;
    private static volatile boolean sparedTheMess, scalded;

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
            shutToFlyers(context, server, site);
            letBackIn(context, server, site);
            twinCut(context, server, site);
            hammer(context, server, site);
            arbalest(context, server, site);
            walksOutToLeap(context, server, site);
            leapAndVents(context, server, site);
            staysOnTheChart(context, server, site);
            coreBared(context, server, site);
            laidOutAgain(context, server, site);
            oldLockdown(context, server, site);
            fallAndRewards(context, server, site);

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

        // Treading the star chart only sounds the alarm, which runs back once it is left
        server.runCommand("effect give @a minecraft:resistance infinite 4 true");
        treadTheChart(context, server, site);
        context.waitTicks(ALARM_TICKS / 2);
        server.runOnServer(minecraft ->
        {
            var mess = mess(minecraft, site);
            expect(mess.action() == Action.STIRRING, "Half through the alarm the Mess is " + mess.action());
            int down = grilles(minecraft, site);
            expect(down > 0 && down < grillesPlanned(), down + " of " + grillesPlanned() + " grilles are down half through the alarm");
            expect(blockedGates(minecraft, site, true) == 0, "A gate shut before the Mess woke");
            expect(orrery(minecraft, site).isBraked(), "The orrery did not slow with the alarm");
            expect(mess.isBossBarShownTo(player(minecraft)), "The alarm shows no boss bar");
        });
        shot(context, "mess-alarm-chart");
        stand(server, site, CENTRE_X, GALLERY_FLOOR + 1, CENTRE_Z + 24, CENTRE_X, GALLERY_FLOOR + 5, 87);
        context.waitTicks(3);
        shot(context, "mess-alarm-mouth");
        waitFor(context, server, ALARM_TICKS, "The alarm never ran back once the chart was left", minecraft -> mess(minecraft, site).action() == Action.DORMANT);
        waitFor(context, server, 60, "The grilles stayed down after the alarm ran back", minecraft -> grilles(minecraft, site) == 0);
        server.runOnServer(minecraft -> expect(!orrery(minecraft, site).isBraked(), "The orrery stayed braked after the alarm ran back"));

        // Made to strike by command in the middle of it, the Mess leaves no alarm half run
        treadTheChart(context, server, site);
        context.waitTicks(ALARM_TICKS / 2);
        server.runOnServer(minecraft ->
        {
            expect(mess(minecraft, site).perform(Action.TWIN_CUT), "The Mess would not strike during its alarm");
            expect(!orrery(minecraft, site).isBraked(), "The orrery stayed braked as the Mess struck during its alarm");
        });
        waitFor(context, server, 60, "The hall did not shut as the Mess struck during its alarm", minecraft -> grilles(minecraft, site) == grillesPlanned()
                && shutGates(minecraft, site, true) == AtelierPlan.get().gates().stream().filter(AtelierPlan.Gate::lockdown).count());
        server.runCommand("gamemode creative @a");
        server.runCommand("execute as @a run voidheart atelier mess reset");
        waitFor(context, server, 120, "The hall stayed shut after a reset", minecraft -> grilles(minecraft, site) == 0 && blockedGates(minecraft, site, true) == 0);

        // Stayed on, it wakes the Mess, and nothing put in a way out keeps it open: the count of grilles below takes these two in
        server.runOnServer(minecraft ->
        {
            var way = AtelierPlan.get().ways().stream().filter(at -> at.y0() == GALLERY_FLOOR + 1).findFirst().orElseThrow();
            var foot = AtelierArena.world(site, way.x0(), way.y0(), way.z0());
            VoidDaedalus.level(minecraft).setBlockAndUpdate(foot, net.minecraft.world.level.block.Blocks.COBBLESTONE.defaultBlockState());
            VoidDaedalus.level(minecraft).setBlockAndUpdate(foot.above(), net.minecraft.world.level.block.Blocks.WATER.defaultBlockState());
        });
        treadTheChart(context, server, site);
        long trodden = time(server);
        waitFor(context, server, ALARM_TICKS + 20, "Staying on the star chart did not wake the Mess", minecraft -> mess(minecraft, site).action() == Action.WAKING);
        long warned = time(server) - trodden;
        expect(warned >= ALARM_TICKS - 10, "The Mess woke after only " + warned + " ticks of alarm");
        long woke = time(server);
        for (int moment : new int[] { 10, CLAMPS_RELEASE + 3, 35, 60, WAKE_PULSE + 6 })
        {
            context.waitTicks((int) Math.max(0, woke + moment - time(server)));
            shot(context, "mess-waking-" + moment);
        }
        waitFor(context, server, WAKE_TICKS + 20, "The Mess never finished waking", minecraft -> mess(minecraft, site).action() != Action.WAKING);
        server.runOnServer(minecraft -> expect(mess(minecraft, site).isBossBarShownTo(player(minecraft)), "The awake Mess shows no boss bar"));
        server.runOnServer(minecraft ->
        {
            long planned = AtelierPlan.get().gates().stream().filter(AtelierPlan.Gate::lockdown).count();
            expect(shutGates(minecraft, site, true) == planned, "Waking, the Mess shut " + shutGates(minecraft, site, true) + " of the hall's " + planned + " gates");
            expect(grilles(minecraft, site) == grillesPlanned(), "Only " + grilles(minecraft, site) + " of " + grillesPlanned() + " grilles dropped round the hall");
            expect(!orrery(minecraft, site).isBraked(), "The orrery stayed braked as the Mess woke");
        });
        stand(server, site, CENTRE_X - 6, FOUNDRY_FLOOR + 1, CENTRE_Z + 12, CENTRE_X - 14, GALLERY_FLOOR + 3, CENTRE_Z + 20);
        context.waitTicks(4);
        shot(context, "mess-lockdown-grilles");
        stand(server, site, CENTRE_X, GALLERY_FLOOR + 1, CENTRE_Z + 24, CENTRE_X, GALLERY_FLOOR + 5, 87);
        context.waitTicks(4);
        shot(context, "mess-lockdown-mouth");
        stand(server, site, 77, GALLERY_FLOOR + 1, 41, 77, GALLERY_FLOOR + 3, 36);
        context.waitTicks(4);
        shot(context, "mess-lockdown-side-way");
        stand(server, site, 32, GALLERY_FLOOR + 1, CENTRE_Z, 26, GALLERY_FLOOR + 3, CENTRE_Z);
        context.waitTicks(4);
        shot(context, "mess-lockdown-window");
        calm(server);
    }

    /** Steps onto the star chart in survival and waits for the alarm to sound. */
    private static void treadTheChart(ClientGameTestContext context, TestServerContext server, AtelierSite site)
    {
        stand(server, site, CENTRE_X + 2, FOUNDRY_FLOOR + 1, CENTRE_Z + 7, MESS_X, MESS_Y + 3, MESS_Z);
        server.runCommand("gamemode survival @a");
        waitFor(context, server, 20, "Stepping onto the star chart did not sound the alarm", minecraft -> mess(minecraft, site).action() == Action.STIRRING);
    }

    private static final Direction[] FACING = { Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST };

    /** Flies at each of the hall's grilled ways out by the forward key, near its floor and near its top, and is stopped by every one. */
    private static void shutToFlyers(ClientGameTestContext context, TestServerContext server, AtelierSite site)
    {
        calm(server);
        for (var way : AtelierPlan.get().ways())
        {
            var hall = FACING[site.toWorld(way.front())];
            var low = Vec3.atBottomCenterOf(AtelierArena.world(site, way.x0(), way.y0(), way.z0()));
            var high = Vec3.atBottomCenterOf(AtelierArena.world(site, way.x1(), way.y1(), way.z1()));
            for (double y : new double[] { low.y + 0.2, high.y - 1 })
            {
                var centre = new Vec3((low.x + high.x) / 2, y, (low.z + high.z) / 2);
                var from = centre.add(hall.getStepX() * 3, 0, hall.getStepZ() * 3);
                server.runCommand("execute in voidheart:daedalus run tp @a " + aimedPose(from.x, from.y, from.z, centre.x, y + 1.62, centre.z));
                server.runOnServer(minecraft ->
                {
                    var player = player(minecraft);
                    player.getAbilities().flying = true;
                    player.onUpdateAbilities();
                });
                context.waitTicks(3);
                context.getInput().holdKey(options -> options.keyUp);
                context.waitTicks(30);
                context.getInput().releaseKey(options -> options.keyUp);
                server.runOnServer(minecraft ->
                {
                    var at = player(minecraft).position().subtract(centre);
                    double inward = at.x * hall.getStepX() + at.z * hall.getStepZ();
                    expect(inward > 0 && inward < 2, "Flying at the way out at " + centre + " left the player " + inward + " blocks inside it");
                });
            }
        }
    }

    /**
     * Someone fighting the Mess who stands before a shut hall gate or a grilled way from outside, as after falling and coming back, is let through
     * onto the hall's side; someone who never fought it is kept out.
     */
    private static void letBackIn(ClientGameTestContext context, TestServerContext server, AtelierSite site)
    {
        var gate = AtelierPlan.get().gates().stream().filter(AtelierPlan.Gate::lockdown).findFirst().orElseThrow();
        letBackIn(context, server, site, AtelierArena.world(site, gate.x0(), gate.y0(), gate.z0()), AtelierArena.world(site, gate.x1(), gate.y1(), gate.z1()),
                FACING[site.toWorld(gate.front())]);
        shot(context, "mess-let-back-in");
        // Outside the windows is the drop into the factory's halls, so whoever comes back by those is flying
        server.runOnServer(minecraft -> player(minecraft).setNoGravity(true));
        for (var way : AtelierPlan.get().ways())
            letBackIn(context, server, site, AtelierArena.world(site, way.x0(), way.y0(), way.z0()), AtelierArena.world(site, way.x1(), way.y1(), way.z1()),
                    FACING[site.toWorld(way.front())]);
        server.runOnServer(minecraft -> player(minecraft).setNoGravity(false));
    }

    private static void letBackIn(ClientGameTestContext context, TestServerContext server, AtelierSite site, BlockPos low, BlockPos high, Direction hall)
    {
        var centre = new Vec3((low.getX() + high.getX()) / 2.0 + 0.5, Math.min(low.getY(), high.getY()), (low.getZ() + high.getZ()) / 2.0 + 0.5);
        var outside = centre.add(-hall.getStepX() * 1.5, 0, -hall.getStepZ() * 1.5);
        String tp = "execute in voidheart:daedalus run tp @a " + outside.x + " " + outside.y + " " + outside.z;

        server.runCommand("gamemode survival @a");
        server.runOnServer(minecraft -> mess(minecraft, site).fightParty().reset());
        server.runCommand(tp);
        context.waitTicks(25);
        server.runOnServer(minecraft ->
        {
            var at = player(minecraft).position().subtract(centre);
            expect(at.x * hall.getStepX() + at.z * hall.getStepZ() < 0, "Someone who never fought the Mess was let through at " + centre);
        });

        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            mess(minecraft, site).fightParty().engage(player(minecraft).getUUID(), level.getGameTime());
        });
        server.runCommand(tp);
        context.waitTicks(25);
        server.runOnServer(minecraft ->
        {
            var at = player(minecraft).position().subtract(centre);
            expect(at.x * hall.getStepX() + at.z * hall.getStepZ() > 0.5, "A fighter outside " + centre + " was not let back into the hall, stands at " + at);
        });
        server.runOnServer(minecraft -> mess(minecraft, site).fightParty().reset());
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
        calm(server);
        context.waitTicks(ARBALEST_RELOAD + ARBALEST_RECOVER + 2);
        settle(context, server, site);
        centre(server, site);
        float unshielded = strike(context, server, site, 15, Action.ARBALEST);
        context.waitTicks(ARBALEST_AIM + 3);
        server.runOnServer(minecraft -> expect(player(minecraft).getHealth() < unshielded, "The bolt missed a player standing in its line"));
        calm(server);
    }

    /** A leap falling due while it stands under its gantry waits until it has walked out, so it never rises through the beam. */
    private static void walksOutToLeap(ClientGameTestContext context, TestServerContext server, AtelierSite site)
    {
        centre(server, site);
        strike(context, server, site, 10, null);
        server.runCommand("effect give @a minecraft:resistance infinite 4 true");
        server.runOnServer(minecraft ->
        {
            expect(mess(minecraft, site).underGantry(), "The Mess does not know it stands under its gantry where it stood dormant");
            setIntField(mess(minecraft, site), KernacianMess.class, "sinceLeap", 100_000);
        });
        waitFor(context, server, 300, "The Mess never leapt once due", minecraft -> mess(minecraft, site).action() == Action.CROUCH);
        server.runOnServer(minecraft -> expect(!mess(minecraft, site).underGantry(), "The Mess crouched to leap under its gantry's beam"));
        waitFor(context, server, LEAP_CROUCH + LEAP_FLIGHT + WEDGED_TICKS + 40, "The Mess never came out of its leap", minecraft ->
        {
            var action = mess(minecraft, site).action();
            return action != Action.CROUCH && action != Action.LEAP && action != Action.WEDGED;
        });
        calm(server);
    }

    private static void leapAndVents(ClientGameTestContext context, TestServerContext server, AtelierSite site)
    {
        centre(server, site);
        clearOfGantry(server, site);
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
        var landedAt = server.computeOnServer(minecraft ->
        {
            var player = player(minecraft);
            expect(player.getHealth() < before, "The landing did not strike the player standing there");
            expect(player.getRemainingFireTicks() > 0, "The hammer the Mess landed on did not set the player alight");
            player.clearFire();
            // Held up in the air above the chart, to look down on the cracks
            player.setGameMode(GameType.CREATIVE);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
            return mess(minecraft, site).position();
        });
        // From a few blocks back toward the middle of the chart, looking down at the cracks running out
        var middle = new Vec3(site.worldX(CENTRE_X, CENTRE_Z) + 0.5, landedAt.y, site.worldZ(CENTRE_X, CENTRE_Z) + 0.5);
        var back = middle.subtract(landedAt).normalize().scale(7).add(landedAt);
        server.runCommand("execute in voidheart:daedalus run tp @a " + aimedPose(back.x, FLOOR + 2.5, back.z, landedAt.x, FLOOR + 0.5, landedAt.z));
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
        });
        context.waitTicks(2);
        shot(context, "mess-cracks-running");
        // The cracks run out from where it struck over a few ticks
        context.waitTicks(4);
        shot(context, "mess-cracks-spread");
        context.waitTicks((int) Math.ceil(LEAP_CRACK_RADIUS * CRACK_SPREAD) - 4);
        server.runOnServer(minecraft ->
        {
            var mess = mess(minecraft, site);
            var level = VoidDaedalus.level(minecraft);
            expect(Math.hypot(mess.getX() - takeoff.x, mess.getZ() - takeoff.z) < 1.5, "The Mess did not land where its target stood: it is at " + mess.position() + ", the target stood at " + takeoff + ", it is " + mess.action());
            expect(mess.getHealth() >= messBefore, "The Mess was hurt by its own landing");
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
        // The Mess's blows are kept off meanwhile, or their hurt cooldown would swallow the steam
        spareTheMess();
        try
        {
            server.runCommand("effect give @a minecraft:resistance infinite 2 true");
            server.runCommand("gamemode survival @a");
            waitFor(context, server, VENT_PERIOD + 10, "A broken tile never scalded the player standing in it", minecraft -> scalded);
        }
        finally
        {
            sparedTheMess = false;
        }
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
     * At half its health it kneels, can't be harmed while its chest opens, and stands again with its iris shut over the core: blows at it do no
     * more than any other until it is wedged, beams or vents, when they do double. The orrery overhead speeds up.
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
            expect(mess.coreOpen(), "The chest is not counted open as it opens");
        });
        context.waitTicks(CHEST_OPENS_FROM + 6);
        shot(context, "mess-opening-doors");
        context.waitTicks(CHEST_OPEN_TICKS / 2);
        shot(context, "mess-opening-iris");
        waitFor(context, server, OPENING_TICKS, "The Mess never stood again", minecraft -> mess(minecraft, site).action() != Action.OPENING);
        server.runOnServer(minecraft -> mess(minecraft, site).setNoAi(true));
        context.waitTicks(IRIS_TICKS + 4);
        shot(context, "mess-core-shut");
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            var orrery = level.getBlockEntity(BlockPos.containing(messAt.x, UnderwayLevels.MIN_Y + ORRERY_Y, messAt.z));
            expect(orrery instanceof AtelierOrreryTile tile && tile.isHastened(), "The orrery did not speed up as the core was bared");
        });

        // The same swing at its legs and at its core: only on the bare core does it do twice the damage before armour
        server.runCommand("item replace entity @a weapon.mainhand with minecraft:netherite_sword");
        server.runOnServer(minecraft -> expect(!mess(minecraft, site).coreBare(), "The core is bare while the Mess stalks"));
        float onLegs = blowAt(context, server, site, messAt, front, 0.8);
        float onShut = blowAt(context, server, site, messAt, front, MessCore.centre(0, 0, 0, 0, Action.STALKING)[1]);
        expect(onLegs > 0, "A swing at its legs did no harm");
        expect(Math.abs(onShut - onLegs) < onLegs * 0.1F, "A swing at the shut core took " + onShut + ", one at the legs " + onLegs);
        server.runCommand("effect give @a minecraft:resistance infinite 4 true");
        server.runCommand("gamemode survival @a");
        context.waitTicks(2);
        server.runOnServer(minecraft -> expect(mess(minecraft, site).perform(Action.WEDGED), "The Mess would not be wedged"));
        context.waitTicks(IRIS_TICKS + 4);
        shot(context, "mess-core-bare");
        server.runOnServer(minecraft -> expect(mess(minecraft, site).coreBare(), "The core is not bare while the Mess is wedged"));
        float onCore = blowAt(context, server, site, messAt, front, MessCore.centre(0, 0, 0, 0, Action.WEDGED)[1]);
        expect(onCore > onLegs * 1.5F, "A swing at the bare core took " + onCore + ", one at the legs " + onLegs);
        server.runCommand("item replace entity @a weapon.mainhand with minecraft:air");
        server.runOnServer(minecraft -> mess(minecraft, site).setNoAi(false));
        calm(server);
        settle(context, server, site);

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

    /** With no one on the star chart for a minute the fight is laid out again: it heals, shuts its chest, walks back, and the hall opens. */
    private static void laidOutAgain(ClientGameTestContext context, TestServerContext server, AtelierSite site)
    {
        server.runCommand("gamemode creative @a");
        stand(server, site, CENTRE_X, GALLERY_FLOOR + 1, CENTRE_Z + 26, CENTRE_X, FOUNDRY_FLOOR + 2, CENTRE_Z);
        waitFor(context, server, RESET_TICKS + RETURN_TICKS + 40, "The fight was never laid out again", minecraft -> mess(minecraft, site).action() == Action.DORMANT);
        server.runOnServer(minecraft ->
        {
            var mess = mess(minecraft, site);
            expect(mess.getHealth() == mess.getMaxHealth(), "The Mess did not heal: " + mess.getHealth());
            expect(!mess.coreOpen(), "The Mess's chest stayed open");
            var level = VoidDaedalus.level(minecraft);
            expect(mess.brokenTiles().isEmpty(), "The Mess still knows of broken tiles");
            int cracked = 0;
            for (int z = 0; z < LENGTH; z++)
                for (int x = 0; x < WIDTH; x++)
                    if (onStarFloor(x, z) && level.getBlockState(AtelierArena.world(site, x, FOUNDRY_FLOOR, z)).getValue(AtelierStarFloorBlock.CRACK) != MessFloor.WHOLE)
                        cracked++;
            expect(cracked == 0, cracked + " tiles of the star chart stayed cracked after the reset");
        });
        context.waitTicks(60);
        server.runOnServer(minecraft ->
        {
            expect(blockedGates(minecraft, site, true) == 0, "The hall's gates stayed shut after the reset");
            expect(grilles(minecraft, site) == 0, grilles(minecraft, site) + " grilles stayed down after the reset");
        });
    }

    /**
     * A lock saved in a lockdown from when only the railing had grilles shuts every way out once loaded, and lifted before it is done leaves none of
     * the old ones standing.
     */
    private static void oldLockdown(ClientGameTestContext context, TestServerContext server, AtelierSite site)
    {
        loadOldLockdown(server, site);
        waitFor(context, server, 80, "An older save's lockdown never shut every way out", minecraft -> grilles(minecraft, site) == grillesPlanned());
        server.runOnServer(minecraft -> lock(minecraft, site).grilles(0));
        waitFor(context, server, 80, "An older save's lockdown never lifted", minecraft -> grilles(minecraft, site) == 0);

        loadOldLockdown(server, site);
        server.runOnServer(minecraft -> lock(minecraft, site).grilles(0));
        waitFor(context, server, 80, "Lifted at once, an older save's lockdown left grilles standing", minecraft -> grilles(minecraft, site) == 0);
    }

    private static void loadOldLockdown(TestServerContext server, AtelierSite site)
    {
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            for (var at : AtelierPlan.get().grilles())
                if (at.front() == AtelierPlan.ON_RAILING)
                    level.setBlockAndUpdate(AtelierArena.world(site, at.x(), at.y(), at.z()), VoidHeartBlocks.ATELIER_GRILLE.defaultBlockState());
            var lock = lock(minecraft, site);
            var tag = lock.saveWithoutMetadata(level.registryAccess());
            for (var key : new String[] { "grilles_down", "grilles_wanted", "old_grilles" })
                tag.remove(key);
            tag.putBoolean("grilles_shut", true);
            lock.loadWithComponents(net.minecraft.world.level.storage.TagValueInput.create(net.minecraft.util.ProblemReporter.DISCARDING, level.registryAccess(), tag));
        });
    }

    private static AtelierLockTile lock(MinecraftServer minecraft, AtelierSite site)
    {
        return (AtelierLockTile) VoidDaedalus.level(minecraft).getBlockEntity(AtelierArena.world(site, LOCK_X, LOCK_Y, LOCK_Z));
    }

    /**
     * It falls: it drops the Core and ender shards, collapses into a wreck, the lockdown lifts, the vault opens and lights, and the orrery stops.
     * Each who saw it takes one Portolan and one contraption from the vault, once, and the diary in the study gives its leaf once.
     */
    /**
     * A vault gate that stayed shut at the fall, as one in a chunk unloaded then, opens on one of the lock's later sweeps, even with a short
     * simulation distance and the player at the vault, out of the lock's reach: the lock holds its own chunk for it. An operator's force-load
     * there neither stands in for that hold nor is lifted with it.
     */
    private static void vaultOpensLate(ClientGameTestContext context, TestServerContext server, AtelierSite site)
    {
        var gate = AtelierPlan.get().gates().stream().filter(planned -> !planned.lockdown()).findFirst().orElseThrow();
        var master = AtelierArena.world(site, gate.masterX(), gate.y0(), gate.masterZ());
        var lock = AtelierArena.world(site, LOCK_X, LOCK_Y, LOCK_Z);
        long lockChunk = net.minecraft.world.level.ChunkPos.pack(lock);
        String forceload = "execute in voidheart:daedalus run forceload ";
        int simulation = server.computeOnServer(minecraft -> minecraft.getPlayerList().getSimulationDistance());
        try
        {
            // An operator's force-load taken away while the lock still waits leaves the lock's own hold
            shutTheVault(context, server, master);
            server.runCommand(forceload + "add " + lock.getX() + " " + lock.getZ());
            server.runOnServer(minecraft ->
            {
                var level = VoidDaedalus.level(minecraft);
                if (level.getBlockEntity(lock) instanceof AtelierLockTile tile)
                    tile.lightAfterTheFight(level);
                minecraft.getPlayerList().setSimulationDistance(2);
                minecraft.getCommands().performPrefixedCommand(minecraft.createCommandSourceStack(), "execute in voidheart:daedalus run tp @a " + (master.getX() + 0.5) + " "
                        + (master.getY() + 1) + " " + (master.getZ() + 0.5));
                minecraft.getCommands().performPrefixedCommand(minecraft.createCommandSourceStack(), forceload + "remove " + lock.getX() + " " + lock.getZ());
            });
            context.waitTicks(5);
            server.runOnServer(minecraft -> expect(VoidDaedalus.level(minecraft).shouldTickBlocksAt(lock), "The lock stopped ticking when an operator's force-load went"));
            waitFor(context, server, 160, "The vault's gate, shut at the fall, never opened on a later sweep", minecraft -> blockedGates(minecraft, site, false) == 0);
            waitFor(context, server, 80, "The lock kept its chunk held once nothing was left to do", minecraft -> !VoidDaedalus.level(minecraft).shouldTickBlocksAt(lock));

            // An operator's force-load kept through the lock's wait is still there once the lock lets go
            shutTheVault(context, server, master);
            server.runCommand(forceload + "add " + lock.getX() + " " + lock.getZ());
            server.runOnServer(minecraft ->
            {
                var level = VoidDaedalus.level(minecraft);
                if (level.getBlockEntity(lock) instanceof AtelierLockTile tile)
                    tile.lightAfterTheFight(level);
            });
            waitFor(context, server, 160, "The vault's gate never opened the second time", minecraft -> blockedGates(minecraft, site, false) == 0);
            context.waitTicks(80);
            server.runOnServer(minecraft -> expect(VoidDaedalus.level(minecraft).getForceLoadedChunks().contains(lockChunk),
                    "The lock lifted an operator's force-load on its chunk as it let go of its own hold"));

            // A lock taken away while it holds its chunk lets go of it
            server.runCommand(forceload + "remove all");
            shutTheVault(context, server, master);
            var lockState = server.computeOnServer(minecraft -> VoidDaedalus.level(minecraft).getBlockState(lock));
            server.runOnServer(minecraft ->
            {
                var level = VoidDaedalus.level(minecraft);
                if (level.getBlockEntity(lock) instanceof AtelierLockTile tile)
                    tile.lightAfterTheFight(level);
                level.setBlock(lock, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), net.minecraft.world.level.block.Block.UPDATE_ALL);
            });
            context.waitTicks(5);
            server.runOnServer(minecraft -> expect(!VoidDaedalus.level(minecraft).shouldTickBlocksAt(lock), "The lock's hold on its chunk outlived the lock"));
            server.runOnServer(minecraft -> VoidDaedalus.level(minecraft).setBlock(lock, lockState, net.minecraft.world.level.block.Block.UPDATE_ALL));
            server.runCommand("execute as @a run voidheart atelier gate vault open");
            waitFor(context, server, 160, "The vault's gate never opened after the lock came back", minecraft -> blockedGates(minecraft, site, false) == 0);
        }
        finally
        {
            server.runCommand(forceload + "remove all");
            server.runOnServer(minecraft -> minecraft.getPlayerList().setSimulationDistance(simulation));
        }
    }

    private static void shutTheVault(ClientGameTestContext context, TestServerContext server, BlockPos master)
    {
        server.runCommand("execute as @a run voidheart atelier gate vault close");
        waitFor(context, server, 120, "The vault's gate never stood shut again", minecraft ->
                VoidDaedalus.level(minecraft).getBlockEntity(master) instanceof TubeLatticeTile tile && tile.getMotion() == TubeLatticeTile.Motion.STILL);
    }

    private static void fallAndRewards(ClientGameTestContext context, TestServerContext server, AtelierSite site)
    {
        centre(server, site);
        server.runOnServer(minecraft -> mess(minecraft, site).perform(Action.WAKING));
        waitFor(context, server, WAKE_TICKS + 20, "The Mess never woke again", minecraft -> mess(minecraft, site).action() == Action.STALKING);
        var messAt = server.computeOnServer(minecraft -> mess(minecraft, site).position());
        // In front of it and a little to one side, so its weapons are seen falling clear of it
        var watch = server.computeOnServer(minecraft ->
        {
            double yaw = Math.toRadians(mess(minecraft, site).getYRot());
            return messAt.add(-Math.sin(yaw) * 7 + Math.cos(yaw) * 2, 0, Math.cos(yaw) * 7 + Math.sin(yaw) * 2);
        });
        server.runCommand("execute in voidheart:daedalus run tp @a " + aimedPose(watch.x, FLOOR + 1, watch.z, messAt.x, messAt.y + 2, messAt.z));
        context.waitTicks(2);
        // Only those who fought it share in what it guarded, so the player strikes it before it falls
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            mess(minecraft, site).hurtServer(VoidDaedalus.level(minecraft), player.damageSources().playerAttack(player), 1);
            mess(minecraft, site).kill(VoidDaedalus.level(minecraft));
        });
        dyingFor(context, server, site, DEATH_DROPS[1] + 3);
        shot(context, "mess-falling-drops");
        dyingFor(context, server, site, DEATH_KNEELS + 12);
        shot(context, "mess-fallen-kneeling");
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(messAt, messAt).inflate(4));
            expect(drops.stream().anyMatch(drop -> drop.getItem().is(VoidHeartItems.KERNACIAN_CORE)), "The Mess dropped no Kernacian Core: " + drops);
            int shards = drops.stream().filter(drop -> drop.getItem().is(VoidHeartItems.ENDER_SHARD)).mapToInt(drop -> drop.getItem().getCount()).sum();
            expect(shards >= 10 && shards <= 16, "The Mess dropped " + shards + " ender shards");
            expect(level.getBlockEntity(AtelierArena.world(site, CENTRE_X, ORRERY_Y, CENTRE_Z)) instanceof AtelierOrreryTile orrery && orrery.isStopped(),
                    "The orrery did not stop as the Mess fell");
            var records = AtelierRecords.get(level);
            expect(records != null && records.of(site).fallen() && records.of(site).witnessed(player(minecraft).getUUID()), "The atelier does not remember the player saw the Mess fall");
            for (var event : AtelierWaking.get().afterTheFight())
            {
                // The vault's window hangs where some lamps did
                if (event.kind() != AtelierWaking.Kind.LAMP
                    || AtelierPlan.get().prop(event.x(), event.y(), event.z()) == AtelierPlan.NO_PROP)
                    continue;
                var lamp = level.getBlockState(AtelierArena.world(site, event.x(), event.y(), event.z()));
                expect(lamp.hasProperty(AtelierPropBlock.LIT) && lamp.getValue(AtelierPropBlock.LIT), "A lamp of the vault or the study stayed dark at " + event);
            }
        });
        dyingFor(context, server, site, DEATH_COLLAPSE - 5);
        shot(context, "mess-slumping");
        waitFor(context, server, DEATH_COLLAPSE + 20, "The Mess never collapsed", minecraft -> VoidDaedalus.level(minecraft).getEntitiesOfClass(KernacianMess.class,
                new AABB(messAt, messAt).inflate(ARENA_RADIUS)).isEmpty());
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            int wreck = 0;
            for (var pos : BlockPos.betweenClosed(BlockPos.containing(messAt).offset(-2, 0, -2), BlockPos.containing(messAt).offset(2, 0, 2)))
                if (level.getBlockState(pos).getBlock() == AtelierContent.prop(AtelierProp.MESS_WRECK))
                    wreck++;
            expect(wreck >= 6, "Only " + wreck + " blocks of the Mess's wreck lie where it fell");
            expect(blockedGates(minecraft, site, true) == 0 && grilles(minecraft, site) == 0, "The lockdown did not lift as the Mess fell");
        });
        context.waitTicks(4);
        shot(context, "mess-wreck");

        // The vault, opened, gives each witness one share
        context.waitTicks(60);
        server.runOnServer(minecraft -> expect(blockedGates(minecraft, site, false) == 0, "The vault's gate did not open as the Mess fell"));
        vaultOpensLate(context, server, site);
        server.runCommand("gamemode survival @a");
        server.runCommand("clear @a");
        stand(server, site, REWARD_X, REWARD_Y, REWARD_Z + 1, REWARD_X, REWARD_Y, REWARD_Z);
        context.waitTicks(4);
        shot(context, "atelier-vault");
        for (int use = 0; use < 2; use++)
            server.runOnServer(minecraft -> use(minecraft, AtelierArena.world(site, REWARD_X, REWARD_Y, REWARD_Z), Direction.SOUTH));
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            expect(player.getInventory().countItem(VoidHeartItems.PORTOLAN) == 1, "The vault gave " + player.getInventory().countItem(VoidHeartItems.PORTOLAN) + " Portolans");
            expect(player.getInventory().countItem(VoidHeartItems.BLESSED_CONTRAPTION) == 1, "The vault gave " + player.getInventory().countItem(VoidHeartItems.BLESSED_CONTRAPTION)
                    + " contraptions");
        });

        // The diary, read, gives its leaf once and opens it
        stand(server, site, DIARY_X, DIARY_Y, DIARY_Z, DIARY_X, DIARY_Y, DIARY_Z - 1);
        context.waitTicks(4);
        shot(context, "atelier-study-desk");
        for (int read = 0; read < 2; read++)
            server.runOnServer(minecraft -> use(minecraft, AtelierArena.world(site, DIARY_X, DIARY_Y, DIARY_Z - 1), Direction.SOUTH));
        context.waitTicks(10);
        server.runOnServer(minecraft -> expect(player(minecraft).getInventory().countItem(VoidHeartItems.STUDY_LEAF) == 1,
                "The diary gave " + player(minecraft).getInventory().countItem(VoidHeartItems.STUDY_LEAF) + " leaves"));
        expect(context.computeOnClient(minecraft -> minecraft.gui.screen() instanceof LeafScreen leaf && leaf.lineCount() > 10), "Reading the diary did not open its leaf");
        // At the window's own size, which the screen was laid out for
        context.takeScreenshot("atelier-diary-leaf");
        context.runOnClient(minecraft -> minecraft.gui.setScreen(null));
        server.runCommand("gamemode creative @a");
        wreckClearedUnloaded(context, server, site, messAt);
    }

    /** A reset by hand clears the wreck even when its chunk is unloaded: reset from the far end of the gallery, then look. */
    private static void wreckClearedUnloaded(ClientGameTestContext context, TestServerContext server, AtelierSite site, Vec3 messAt)
    {
        var wreck = AtelierContent.prop(AtelierProp.MESS_WRECK);
        var piece = server.computeOnServer(minecraft ->
        {
            for (var pos : BlockPos.betweenClosed(BlockPos.containing(messAt).offset(-2, 0, -2), BlockPos.containing(messAt).offset(2, 2, 2)))
                if (VoidDaedalus.level(minecraft).getBlockState(pos).is(wreck))
                    return pos.immutable();
            return null;
        });
        expect(piece != null, "No wreck lies where the Mess fell");
        var hub = AtelierGallery.legs(site).getFirst();
        server.runCommand("execute in voidheart:daedalus run tp @a " + (hub.x0() + 0.5) + " " + (UnderwayLevels.PLATFORM_FLOOR + 1) + " " + (hub.z0() + 0.5));
        waitFor(context, server, CHUNK_TIMEOUT_TICKS, "The wreck's chunk never unloaded", minecraft -> !VoidDaedalus.level(minecraft).isLoaded(piece));
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            AtelierArena.reset(level, site);
            AtelierArena.clearWreck(level, site);
            int left = 0;
            for (var pos : BlockPos.betweenClosed(BlockPos.containing(messAt).offset(-3, 0, -3), BlockPos.containing(messAt).offset(3, 3, 3)))
                if (level.getBlockState(pos).is(wreck))
                    left++;
            expect(left == 0, left + " blocks of the wreck were left after a reset with its chunk unloaded");
        });
    }

    private static void use(MinecraftServer minecraft, BlockPos pos, Direction face)
    {
        var level = VoidDaedalus.level(minecraft);
        level.getBlockState(pos).useWithoutItem(level, player(minecraft), new BlockHitResult(Vec3.atCenterOf(pos), face, pos, false));
    }

    /** @return how many of the hall's gates, or else the vault's, stand shut */
    /** @return how many gates of the hall, or else of the vault, stand shut across their whole doorway */
    private static int shutGates(MinecraftServer minecraft, AtelierSite site, boolean hall)
    {
        return gatesWith(minecraft, site, hall, true);
    }

    /** @return how many gates of the hall, or else of the vault, still have a tube anywhere in their doorway */
    private static int blockedGates(MinecraftServer minecraft, AtelierSite site, boolean hall)
    {
        return gatesWith(minecraft, site, hall, false);
    }

    private static int gatesWith(MinecraftServer minecraft, AtelierSite site, boolean hall, boolean everyCell)
    {
        var level = VoidDaedalus.level(minecraft);
        int count = 0;
        for (var gate : AtelierPlan.get().gates())
        {
            if (gate.lockdown() != hall)
                continue;
            int tubes = 0, cells = 0;
            for (int y = gate.y0(); y <= gate.y1(); y++)
                for (int z = gate.z0(); z <= gate.z1(); z++)
                    for (int x = gate.x0(); x <= gate.x1(); x++)
                    {
                        cells++;
                        if (level.getBlockState(AtelierArena.world(site, x, y, z)).is(AtelierContent.ATELIER_TUBE_GATE))
                            tubes++;
                    }
            if (everyCell ? tubes == cells : tubes > 0)
                count++;
        }
        return count;
    }

    private static int grilles(MinecraftServer minecraft, AtelierSite site)
    {
        var level = VoidDaedalus.level(minecraft);
        int down = 0;
        for (var at : AtelierPlan.get().grilles())
            if (!inGate(at) && level.getBlockState(AtelierArena.world(site, at.x(), at.y(), at.z())).is(VoidHeartBlocks.ATELIER_GRILLE))
                down++;
        return down;
    }

    /** @return how many grilles stay once the hall is shut, leaving out those its tube gates take the place of */
    private static long grillesPlanned()
    {
        return AtelierPlan.get().grilles().stream().filter(at -> !inGate(at)).count();
    }

    private static boolean inGate(AtelierPlan.Grille at)
    {
        return AtelierPlan.get().gates().stream().anyMatch(gate -> gate.lockdown() && at.x() >= gate.x0() && at.x() <= gate.x1() && at.y() >= gate.y0() && at.y() <= gate.y1()
                && at.z() >= gate.z0() && at.z() <= gate.z1());
    }

    private static AtelierOrreryTile orrery(MinecraftServer minecraft, AtelierSite site)
    {
        return (AtelierOrreryTile) VoidDaedalus.level(minecraft).getBlockEntity(AtelierArena.world(site, CENTRE_X, ORRERY_Y, CENTRE_Z));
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

    /** Waits until the Mess, left with no one to fight, is done with what it was doing and stands idle. */
    private static void settle(ClientGameTestContext context, TestServerContext server, AtelierSite site)
    {
        waitFor(context, server, LEAP_CROUCH + LEAP_FLIGHT + WEDGED_TICKS + 40, "The Mess never settled", minecraft -> mess(minecraft, site).action() == Action.STALKING);
    }

    /** Steps the Mess out ahead of its gantry, so a leap it is made to take doesn't rise through the beam. */
    private static void clearOfGantry(TestServerContext server, AtelierSite site)
    {
        server.runOnServer(minecraft ->
        {
            var mess = mess(minecraft, site);
            double yaw = Math.toRadians(mess.getYRot());
            mess.snapTo(mess.getX() - Math.sin(yaw) * 2, mess.getY(), mess.getZ() + Math.cos(yaw) * 2, mess.getYRot(), 0);
            expect(!mess.underGantry(), "Two blocks ahead the Mess still counts as under its gantry");
        });
    }

    /** Takes the player out of the fight and lets the Mess go back to stalking no one. */
    private static void spareTheMess()
    {
        if (!listening)
        {
            listening = true;
            ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
                    // Its steam, credited to it, still scalds: that is what is checked here
                    !(sparedTheMess && entity instanceof Player && source.getEntity() instanceof KernacianMess && !source.is(KernacianMess.STEAM)));
            ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, damage, blocked) ->
            {
                if (sparedTheMess && entity instanceof Player && source.is(KernacianMess.STEAM))
                    scalded = true;
            });
        }
        scalded = false;
        sparedTheMess = true;
    }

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

    /** Waits until the fallen Mess has been dying for so many ticks, as the server counts them. */
    private static void dyingFor(ClientGameTestContext context, TestServerContext server, AtelierSite site, int ticks)
    {
        waitFor(context, server, ticks + 20, "The Mess was never dying for " + ticks + " ticks", minecraft -> mess(minecraft, site).deathTime >= ticks);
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
