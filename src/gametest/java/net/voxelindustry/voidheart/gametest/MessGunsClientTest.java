package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.atelier.AtelierStarFloorBlock;
import net.voxelindustry.voidheart.common.content.atelier.mess.AtelierGun;
import net.voxelindustry.voidheart.common.content.atelier.mess.GunStrafe;
import net.voxelindustry.voidheart.common.content.atelier.mess.KernacianMess;
import net.voxelindustry.voidheart.common.content.atelier.mess.MessFloor;
import net.voxelindustry.voidheart.common.content.atelier.mess.MessTactics.Action;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.world.atelier.AtelierSite;
import net.voxelindustry.voidheart.common.world.atelier.Ateliers;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;
import net.voxelindustry.voidheart.common.world.underway.UnderwayLevels;

import java.util.HashSet;
import java.util.List;

import static net.voxelindustry.voidheart.common.content.atelier.mess.AtelierBalance.*;
import static net.voxelindustry.voidheart.common.world.atelier.AtelierPlan.*;
import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The guns in the walls of the Kernacian Mess's hall: they come out by themselves as it fights, strike whoever stays on their lines and miss whoever
 * steps off, and go back in with the fight. Also that it chains its blows, and that one saved when it was weaker is brought up to what it is now.
 */
public class MessGunsClientTest implements FabricClientGameTest
{
    private static final int CHUNK_TIMEOUT_TICKS = 2400;
    private static final int FLOOR = UnderwayLevels.MIN_Y + FOUNDRY_FLOOR;
    /** A spot of the chart clear of its plinths and the gantry, from its middle. */
    private static final Vec3 OPEN = new Vec3(12, 0, 3);

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var camera = context.computeOnClient(minecraft -> minecraft.options.getCameraType());
        try (var world = context.worldBuilder().create())
        {
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            server.runCommand("difficulty normal");
            server.runCommand("gamerule spawn_mobs false");
            server.runCommand("gamerule keep_inventory true");
            server.runCommand("gamemode creative @a");
            server.runCommand("execute as @a run voidheart atelier enter");
            context.waitTicks(20);
            world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
            var site = server.computeOnServer(minecraft -> Ateliers.at(VoidDaedalus.level(minecraft).getSeed(),
                    DistrictPos.at(player(minecraft).getBlockX(), player(minecraft).getBlockZ())));
            expect(site != null, "Not in an atelier");
            var middle = Vec3.atBottomCenterOf(new BlockPos(site.worldX(CENTRE_X, CENTRE_Z), FLOOR + 1, site.worldZ(CENTRE_X, CENTRE_Z)));
            stand(server, middle.add(0, GALLERY_FLOOR - FOUNDRY_FLOOR, 26), middle);
            world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
            server.runCommand("execute as @a run voidheart atelier lights on");
            server.runCommand("execute as @a run voidheart atelier mess spawn");
            server.runCommand("effect give @a minecraft:night_vision infinite 0 true");
            for (var piece : new String[][] { { "armor.head", "helmet" }, { "armor.chest", "chestplate" }, { "armor.legs", "leggings" }, { "armor.feet", "boots" } })
                server.runCommand("item replace entity @a " + piece[0] + " with minecraft:netherite_" + piece[1] + "[enchantments={\"minecraft:protection\":4}]");
            server.runCommand("execute as @a run voidheart atelier mess wake");
            waitFor(context, server, WAKE_TICKS + 40, "The Mess never woke", minecraft -> mess(minecraft, middle).action() == Action.STALKING);

            server.runCommand("effect give @a minecraft:resistance infinite 4 true");
            chains(context, server, middle);
            comeOutByThemselves(context, server, middle);
            server.runCommand("effect clear @a minecraft:resistance");
            still(server, middle);
            strikeWhoStays(context, server, middle);
            missWhoStepsOff(context, server, middle);
            strikeWhoStandsInAPit(context, server, middle);
            lineLiesOnTheGround(context, server, middle);
            goInWithTheFight(context, server, middle);
            savedWhenWeaker(server);
            server.runCommand("effect clear @a");
        }
        finally
        {
            context.runOnClient(minecraft -> minecraft.options.setCameraType(camera));
        }
    }

    /** With its target kept before it, at least three blows follow one another, the second a backhand. */
    private static void chains(ClientGameTestContext context, TestServerContext server, Vec3 middle)
    {
        until(context, server, middle, CHAIN_MOST - 1);
        until(context, server, middle, 0);
        until(context, server, middle, 1);
        // From in front, as it goes on with the cut it has started
        var from = server.computeOnServer(minecraft ->
        {
            var mess = mess(minecraft, middle);
            double yaw = Math.toRadians(mess.getYRot());
            return new Vec3[] { mess.position().add(-Math.sin(yaw) * 8, 2, Math.cos(yaw) * 8), mess.position().add(0, 3, 0) };
        });
        server.runCommand("gamemode spectator @a");
        stand(server, from[0], from[1]);
        for (int step = 0; step < 6; step++)
        {
            context.waitTicks(2);
            shot(context, "guns-chain-backhand-" + step);
        }
    }

    /** Keeps the player before the Mess until it is at a blow of its chain. */
    private static void until(ClientGameTestContext context, TestServerContext server, Vec3 middle, int wanted)
    {
        var links = new HashSet<Integer>();
        for (int tick = 0; tick < 200; tick++)
        {
            if (tick % 5 == 0)
            {
                var mess = server.computeOnServer(minecraft -> mess(minecraft, middle).position());
                stand(server, mess.add(0, 0, 3), mess.add(0, 3, 0));
                server.runCommand("gamemode survival @a");
            }
            context.waitTick();
            int link = server.computeOnServer(minecraft -> mess(minecraft, middle).action() == Action.TWIN_CUT || mess(minecraft, middle).action() == Action.HAMMER
                    ? mess(minecraft, middle).link() : -1);
            links.add(link);
            if (link == wanted)
                return;
        }
        throw new AssertionError("The Mess never came to link " + wanted + " of its chain, only to " + links);
    }

    private static void comeOutByThemselves(ClientGameTestContext context, TestServerContext server, Vec3 middle)
    {
        server.runCommand("gamemode survival @a");
        stand(server, middle.add(OPEN), middle);
        waitFor(context, server, GUNS_EVERY + GUNS_FIRST, "The guns never came out by themselves", minecraft -> !guns(minecraft, middle).isEmpty());
        context.waitTicks(GunStrafe.FIRES + 6);
        shot(context, "guns-in-the-fight");
        clear(context, server, middle);
    }

    /** Stops the Mess where it is woken, in the middle, so that only the guns fight. */
    private static void still(TestServerContext server, Vec3 middle)
    {
        server.runOnServer(minecraft ->
        {
            var mess = mess(minecraft, middle);
            mess.snapTo(middle);
            mess.setNoAi(true);
        });
    }

    private static void clear(ClientGameTestContext context, TestServerContext server, Vec3 middle)
    {
        server.runCommand("gamemode creative @a");
        server.runOnServer(minecraft -> guns(minecraft, middle).forEach(AtelierGun::discard));
        context.waitTicks(2);
    }

    private static List<AtelierGun> volley(ClientGameTestContext context, TestServerContext server, Vec3 middle, Vec3 at)
    {
        clear(context, server, middle);
        stand(server, at, middle.add(0, 5, 0));
        context.waitTicks(4);
        return server.computeOnServer(minecraft ->
        {
            heal(minecraft);
            player(minecraft).clearFire();
            player(minecraft).setGameMode(GameType.SURVIVAL);
            var mess = mess(minecraft, middle);
            int out = mess.volley(VoidDaedalus.level(minecraft));
            expect(out == GunStrafe.guns(1), "Against one player " + GunStrafe.guns(1) + " guns should come out, " + out + " did");
            return guns(minecraft, middle);
        });
    }

    private static void strikeWhoStays(ClientGameTestContext context, TestServerContext server, Vec3 middle)
    {
        var at = middle.add(OPEN);
        var guns = volley(context, server, middle, at);
        var first = guns.getFirst().position();
        stand(server, at, first);
        context.waitTicks(GUN_DEPLOY / 2);
        shot(context, "guns-opening");
        context.waitTicks(GUN_DEPLOY);
        shot(context, "guns-out");
        stand(server, at, at.add(first.subtract(at).normalize().scale(6)).with(net.minecraft.core.Direction.Axis.Y, FLOOR + 1));
        context.waitTicks(GunStrafe.FIRES - GUN_DEPLOY * 3 / 2 - 2);
        shot(context, "guns-line");
        context.waitTicks(8);
        shot(context, "guns-raking");
        for (int tick = 0; tick < GunStrafe.RAKES + GUN_STAGGER; tick++)
        {
            context.waitTick();
            int grace = server.computeOnServer(minecraft -> player(minecraft).damageCooldownTime);
            expect(grace == 0, "A round should leave no moment of grace, the player has " + grace + " ticks of it");
        }
        float lost = server.computeOnServer(minecraft -> player(minecraft).getMaxHealth() - player(minecraft).getHealth());
        System.out.println("MESS guns took " + lost + " from a player in netherite who stood still");
        expect(lost > 2, "The guns should strike a player standing on their lines, they lost " + lost);

        // From over the chart, where the lines are in sight, then from right before a gun
        var port = volley(context, server, middle, at).getFirst().position();
        context.waitTicks(GunStrafe.LOCKS + GUN_STAGGER + 1);
        server.runCommand("gamemode spectator @a");
        stand(server, middle.add(0, 7, -4), at);
        context.waitTicks(2);
        shot(context, "guns-over-line");
        stand(server, port.add(middle.subtract(port).normalize().scale(5)).add(1, 0, 1), port);
        context.waitTicks(5);
        shot(context, "guns-near");
        stand(server, middle.add(0, 7, -4), at);
        context.waitTicks(8);
        shot(context, "guns-over-raking");
        context.waitTicks(8);
        shot(context, "guns-over-raking-late");
    }

    private static void missWhoStepsOff(ClientGameTestContext context, TestServerContext server, Vec3 middle)
    {
        volley(context, server, middle, middle.add(OPEN));
        context.waitTicks(GunStrafe.LOCKS + GUN_STAGGER + 2);
        var off = server.computeOnServer(minecraft ->
        {
            var lines = guns(minecraft, middle);
            for (double reach = 1.5; reach < 6; reach += 0.25)
                for (int way = 0; way < 16; way++)
                {
                    var spot = middle.add(OPEN).add(Math.cos(way * Math.PI / 8) * reach, 0, Math.sin(way * Math.PI / 8) * reach);
                    if (lines.stream().allMatch(gun -> from(spot, gun.lineFrom(), gun.lineTo()) > GUN_HIT_RADIUS + 0.6))
                        return spot;
                }
            return null;
        });
        expect(off != null, "Nowhere near is clear of the lines");
        stand(server, off, middle);
        context.waitTicks(GunStrafe.GONE);
        float lost = server.computeOnServer(minecraft -> player(minecraft).getMaxHealth() - player(minecraft).getHealth());
        expect(lost <= 0, "The guns should miss a player who stepped off their lines, they lost " + lost);
        expect(server.computeOnServer(minecraft -> guns(minecraft, middle).isEmpty()), "The guns should be back in their walls");
    }

    /** Someone in a broken tile's pit is no safer from the guns: their line lies on the floor round it, and its rounds strike them. */
    private static void strikeWhoStandsInAPit(ClientGameTestContext context, TestServerContext server, Vec3 middle)
    {
        clear(context, server, middle);
        breakTile(server, middle, MessFloor.BROKEN);
        volley(context, server, middle, middle.add(OPEN));
        context.waitTicks(GunStrafe.LOCKS + GUN_STAGGER + 2);
        double height = server.computeOnServer(minecraft -> guns(minecraft, middle).getFirst().lineFrom().y) - middle.y;
        expect(Math.abs(height) < 0.1, "With a player in a pit the line lies " + height + " over the floor");
        context.waitTicks(GunStrafe.GONE - GunStrafe.LOCKS);
        float lost = server.computeOnServer(minecraft -> player(minecraft).getMaxHealth() - player(minecraft).getHealth());
        expect(lost > 2, "The guns should strike a player standing in a pit, they lost " + lost);
        breakTile(server, middle, MessFloor.WHOLE);
    }

    private static void breakTile(TestServerContext server, Vec3 middle, int crack)
    {
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            var tile = BlockPos.containing(middle.add(OPEN)).below();
            level.setBlockAndUpdate(tile, level.getBlockState(tile).setValue(AtelierStarFloorBlock.CRACK, crack));
        });
    }

    /** A line locked on someone in the middle of a jump lies on the floor all the same, while one laid on a flyer is as high as they are. */
    private static void lineLiesOnTheGround(ClientGameTestContext context, TestServerContext server, Vec3 middle)
    {
        for (double up : new double[] { 1.2, 5 })
        {
            volley(context, server, middle, middle.add(OPEN));
            for (int tick = 0; tick < GunStrafe.LOCKS + GUN_STAGGER + 2; tick++)
            {
                stand(server, middle.add(OPEN).add(0, up, 0), middle);
                context.waitTick();
            }
            if (up < 2)
                shot(context, "guns-line-under-a-jump");
            double height = server.computeOnServer(minecraft -> guns(minecraft, middle).getFirst().lineFrom().y) - middle.y;
            expect(up < 2 ? Math.abs(height) < 0.1 : height > 3, "With a player " + up + " over the floor the line lies " + height + " over it");
        }
    }

    private static double from(Vec3 spot, Vec3 start, Vec3 end)
    {
        var way = end.subtract(start);
        double t = Math.clamp(spot.subtract(start).dot(way) / way.lengthSqr(), 0, 1);
        return spot.distanceTo(start.add(way.scale(t)));
    }

    private static void goInWithTheFight(ClientGameTestContext context, TestServerContext server, Vec3 middle)
    {
        volley(context, server, middle, middle.add(OPEN));
        context.waitTicks(GunStrafe.FIRES + 4);
        server.runCommand("gamemode creative @a");
        server.runCommand("execute as @a run voidheart atelier mess reset");
        waitFor(context, server, GUN_FOLD + 6, "The guns should go in as the fight ends", minecraft -> guns(minecraft, middle).isEmpty());
    }

    private static void savedWhenWeaker(TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            var old = VoidHeartEntities.KERNACIAN_MESS.create(level, EntitySpawnReason.COMMAND);
            old.getAttribute(Attributes.MAX_HEALTH).setBaseValue(900);
            old.setHealth(600);
            var output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, minecraft.registryAccess());
            old.saveWithoutId(output);
            var read = VoidHeartEntities.KERNACIAN_MESS.create(level, EntitySpawnReason.COMMAND);
            read.load(TagValueInput.create(ProblemReporter.DISCARDING, minecraft.registryAccess(), output.buildResult()));
            expect(read.getMaxHealth() == HEALTH, "An old Mess should be brought up to " + HEALTH + " health, it has " + read.getMaxHealth());
            expect(Math.abs(read.getHealth() - HEALTH * 2 / 3) < 1, "It should stay as hurt as it was, it is at " + read.getHealth());

            // Never fought, it was saved with its health but not its max health
            var fresh = VoidHeartEntities.KERNACIAN_MESS.create(level, EntitySpawnReason.COMMAND);
            fresh.setHealth(900);
            var freshOutput = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, minecraft.registryAccess());
            fresh.saveWithoutId(freshOutput);
            var saved = freshOutput.buildResult();
            // As it was saved before the guns, and as it was if loaded and saved again since
            for (boolean savedSince : new boolean[] { true, false })
            {
                if (!savedSince)
                    saved.remove("guns_in");
                var woken = VoidHeartEntities.KERNACIAN_MESS.create(level, EntitySpawnReason.COMMAND);
                woken.load(TagValueInput.create(ProblemReporter.DISCARDING, minecraft.registryAccess(), saved));
                expect(woken.getHealth() == HEALTH, "An old Mess nobody had fought should be whole, it is at " + woken.getHealth() + " of " + woken.getMaxHealth());
            }
        });
    }

    private static List<AtelierGun> guns(MinecraftServer minecraft, Vec3 middle)
    {
        return VoidDaedalus.level(minecraft).getEntitiesOfClass(AtelierGun.class, new AABB(middle, middle).inflate(ARENA_RADIUS + 3, 30, ARENA_RADIUS + 3));
    }

    private static KernacianMess mess(MinecraftServer minecraft, Vec3 middle)
    {
        var found = VoidDaedalus.level(minecraft).getEntitiesOfClass(KernacianMess.class, new AABB(middle, middle).inflate(ARENA_RADIUS + 2, 30, ARENA_RADIUS + 2));
        expect(!found.isEmpty(), "No Kernacian Mess on the star chart");
        return found.getFirst();
    }

    private static void stand(TestServerContext server, Vec3 at, Vec3 towards)
    {
        server.runCommand("execute in voidheart:daedalus run tp @a " + aimedPose(at.x, at.y, at.z, towards.x, towards.y, towards.z));
    }

    private static void shot(ClientGameTestContext context, String name)
    {
        context.takeScreenshot(TestScreenshotOptions.of(name).withSize(1280, 720));
    }
}
