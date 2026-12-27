package net.voxelindustry.voidheart.gametest;

import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.palatine.keeper.KeeperContent;
import net.voxelindustry.voidheart.common.content.palatine.keeper.KeeperPart;
import net.voxelindustry.voidheart.common.content.palatine.keeper.Pallbearer;
import net.voxelindustry.voidheart.common.content.scorpion.KernacianScorpion;
import net.voxelindustry.voidheart.common.content.scorpion.KernacianScorpion.Tail;
import net.voxelindustry.voidheart.common.content.scorpion.ScorpionContent;
import net.voxelindustry.voidheart.common.content.scorpion.ScorpionPayloads;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import static net.voxelindustry.voidheart.common.content.scorpion.ScorpionBalance.*;
import static net.voxelindustry.voidheart.gametest.GameTestKit.*;
import static net.voxelindustry.voidheart.gametest.KernacianScorpionClientTest.*;

/**
 * A Kernacian Scorpion's weapons worked with the keys in a real client: its pincers by turns and raised to parry, its rider's own weapon with their hands
 * off the controls, its sting and lance from a lone driver's seat once planted, out of reach, on a keeper, and from the gunner's behind another driver.
 */
public class KernacianScorpionWeaponsClientTest implements FabricClientGameTest
{
    private static final int   SHOT_WIDTH = 1280, SHOT_HEIGHT = 720;
    private static final float TOUGH = 1000;
    private static final int   SWEEP_STEPS = 6;
    private static final double SWEEP_ASIDE = 4, SWEEP_FROM = 3, SWEEP_STEP = 0.4;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamerule spawn_mobs false");
            server.runCommand("gamemode creative @a");
            context.waitTicks(20);
            var saved = saveClient(context);
            try
            {
                camera(context, CameraType.FIRST_PERSON);
                hideGui(context, true);
                pincers(context, server);
                parry(context, server);
                ownHands(context, server);
                alone(context, server);
                lanceSweep(context, server);
                keeper(context, server);
                gunner(context, server);
            }
            finally
            {
                context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
                context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_RIGHT);
                context.getInput().releaseKey(options -> options.keyUp);
                restoreClient(context, server, saved);
            }
        }
    }

    private static void shoot(ClientGameTestContext context, String name)
    {
        context.takeScreenshot(TestScreenshotOptions.of("scorpion-" + name).withSize(SHOT_WIDTH, SHOT_HEIGHT));
    }

    /** Taken from beside it rather than from its seat, through the eyes of a stand put there. */
    private static void shootFrom(ClientGameTestContext context, TestServerContext server, String name, double x, double y, double z, double toX, double toY, double toZ)
    {
        shootWhen(context, server, name, x, y, z, toX, toY, toZ, () ->
        {
        });
    }

    private static void shootWhen(ClientGameTestContext context, TestServerContext server, String name, double x, double y, double z, double toX, double toY, double toZ,
            Runnable ready)
    {
        int stand = server.computeOnServer(minecraft ->
        {
            var made = eyes(minecraft, x, FLAT_FEET + y - 1.777, z);
            made.setInvisible(true);
            made.setNoGravity(true);
            return made.getId();
        });
        context.waitTicks(3);
        ready.run();
        var way = new Vec3(toX - x, toY - y, toZ - z);
        context.runOnClient(minecraft ->
        {
            var eyes = minecraft.level.getEntity(stand);
            eyes.setYRot((float) Math.toDegrees(Math.atan2(-way.x, way.z)));
            eyes.setXRot((float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance())));
            eyes.setOldPosAndRot();
            ((LivingEntity) eyes).yHeadRot = ((LivingEntity) eyes).yHeadRotO = eyes.getYRot();
            minecraft.setCameraEntity(eyes);
        });
        shoot(context, name);
        context.runOnClient(minecraft -> minecraft.setCameraEntity(minecraft.player));
        server.runOnServer(minecraft -> minecraft.overworld().getEntity(stand).discard());
        context.waitTicks(1);
    }

    private static ArmorStand eyes(MinecraftServer minecraft, double x, double y, double z)
    {
        var made = EntityTypes.ARMOR_STAND.create(minecraft.overworld(), EntitySpawnReason.COMMAND);
        made.snapTo(x, y, z, 0, 0);
        minecraft.overworld().addFreshEntity(made);
        return made;
    }

    /** One ridden, looking south at a golem that stands still ahead of it. */
    private static void facing(ClientGameTestContext context, TestServerContext server, double far)
    {
        stand(context, server, 0, 0);
        board(context, server, 0, 0);
        golem(server, far);
        context.waitTicks(5);
        face(context, server);
    }

    private static void golem(TestServerContext server, double far)
    {
        server.runOnServer(minecraft ->
        {
            minecraft.overworld().getEntities(EntityTypes.IRON_GOLEM, golem -> true).forEach(Entity::discard);
            var golem = spawn(minecraft, EntityTypes.IRON_GOLEM, 0, FLAT_FEET, far);
            golem.setNoAi(true);
            golem.getAttribute(Attributes.MAX_HEALTH).setBaseValue(TOUGH);
            golem.setHealth(TOUGH);
        });
    }

    private static IronGolem golem(MinecraftServer minecraft)
    {
        return first(minecraft, EntityTypes.IRON_GOLEM);
    }

    private static float lost(TestServerContext server)
    {
        return TOUGH - server.computeOnServer(minecraft -> golem(minecraft).getHealth());
    }

    private static void face(ClientGameTestContext context, TestServerContext server)
    {
        Vec3 middle = server.computeOnServer(minecraft -> golem(minecraft).getBoundingBox().getCenter());
        lookAt(context, middle);
    }

    private static void lookAt(ClientGameTestContext context, Vec3 place)
    {
        var way = place.subtract(context.computeOnClient(minecraft -> minecraft.player.getEyePosition()));
        look(context, (float) Math.toDegrees(Math.atan2(-way.x, way.z)), (float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance())));
        context.waitTicks(2);
    }

    private static int charge(TestServerContext server)
    {
        return ask(server, KernacianScorpion::charge);
    }

    private static void waitForTail(ClientGameTestContext context, TestServerContext server, int ticks, Tail tail)
    {
        waitFor(context, server, ticks, () -> "Its tail should come to " + tail + ", it is at " + ask(server, KernacianScorpion::tail),
                minecraft -> first(minecraft, ScorpionContent.SCORPION).tail() == tail);
    }

    private static void pincers(ClientGameTestContext context, TestServerContext server)
    {
        facing(context, server, 5);
        waitForClient(context, 100, "A new driver should be told the keys", minecraft -> overlay(minecraft).contains("parry"));
        hideGui(context, false);
        shoot(context, "driver-told");
        waitForClient(context, 100, "Then how to seize and take the tail", minecraft -> overlay(minecraft).contains("take the tail"));
        shoot(context, "driver-told-more");
        hideGui(context, true);
        int before = charge(server);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        waitFor(context, server, 10, "A click should strike with a pincer", minecraft -> golem(minecraft).getHealth() < TOUGH);
        shoot(context, "pincer-seat");
        expect(Math.abs(lost(server) - PINCER_DAMAGE) < 0.01, "A pincer should strike for " + PINCER_DAMAGE + ", it took " + lost(server));
        expect(before - charge(server) == PINCER_COST, "It should cost " + PINCER_COST + ", it took " + (before - charge(server)));
        expect(server.computeOnServer(minecraft -> golem(minecraft).getLastDamageSource().getEntity() == player(minecraft)), "It should count as its rider's");
        context.waitTicks(15);

        shootWhen(context, server, "pincer-side", 6, 4.5, 7, 0, 1.5, 3, () ->
        {
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTicks(3);
        });
        context.waitTicks(15);
        // A press and its release that reach the server together, as a lagging connection brings them
        float untapped = lost(server);
        context.runOnClient(minecraft ->
        {
            ScorpionPayloads.toServer.accept(new ScorpionPayloads.Keys(true, false));
            ScorpionPayloads.toServer.accept(new ScorpionPayloads.Keys(false, false));
        });
        context.waitTicks(15);
        expect(Math.abs(lost(server) - untapped - PINCER_DAMAGE) < 0.01, "A click over within a tick should strike once, it took " + (lost(server) - untapped));
        float once = lost(server);
        context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(4 + PINCER_EVERY * 4);
        context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(15);
        float held = (lost(server) - once) / PINCER_DAMAGE;
        System.out.println("Scorpion held its attack for " + (4 + PINCER_EVERY * 4) + " ticks and struck " + held + " times");
        expect(held >= 4 && held <= 5, "Held, it should strike about every " + PINCER_EVERY + " ticks, not " + held + " times");
        // One off to its side and one behind it are out of their reach
        float before2 = lost(server);
        server.runOnServer(minecraft -> golem(minecraft).snapTo(0, FLAT_FEET, 9.5));
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(10);
        expect(lost(server) == before2, "Too far for its pincers it should be missed");
        camera(context, CameraType.FIRST_PERSON);
    }

    private static int blow(TestServerContext server, float damage)
    {
        int before = charge(server);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var source = level.damageSources().mobAttack(golem(minecraft));
            player(minecraft).hurtServer(level, source, damage);
            first(minecraft, ScorpionContent.SCORPION).hurtServer(level, source, damage);
        });
        return before - charge(server);
    }

    private static void parry(ClientGameTestContext context, TestServerContext server)
    {
        facing(context, server, 5);
        int plain = blow(server, 24);
        expect(plain == 24 * BLOW_COST, "Unparried, a blow should cost it whole, it took " + plain);
        context.waitTicks(BLOW_GRACE + 5);
        context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(4);
        int turned = blow(server, 24);
        shoot(context, "parry-seat");
        expect(turned == PARRY_COST, "Just raised, the pincers should turn a blow for " + PARRY_COST + ", it took " + turned);
        context.waitTicks(BLOW_GRACE);
        shootFrom(context, server, "parry-side", 7, 3, 9, 0, 2, 1);
        int late = blow(server, 24);
        expect(late == 24 * BLOW_COST, "Held up, they should turn nothing, it took " + late);
        camera(context, CameraType.FIRST_PERSON);
        context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(PARRY_REST + BLOW_GRACE);
        server.runOnServer(minecraft -> golem(minecraft).snapTo(0, FLAT_FEET, -6));
        context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(4);
        int behind = blow(server, 24);
        context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        expect(behind == 24 * BLOW_COST, "From behind nothing should be turned, it took " + behind);
        context.waitTicks(PARRY_REST + 5);
    }

    private static void ownHands(ClientGameTestContext context, TestServerContext server)
    {
        facing(context, server, 3.4);
        server.runCommand("item replace entity @p weapon.mainhand with netherite_sword");
        hideGui(context, false);
        context.waitTicks(10);
        shoot(context, "hands-on");
        context.getInput().pressKey(InputConstants.KEY_V);
        context.waitTicks(15);
        shoot(context, "hands-off");
        hideGui(context, true);
        expect("Your hands are free".equals(overlay(context)), "Taking the hands off should be told, it says " + overlay(context));
        int before = charge(server);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        waitFor(context, server, 10, "Hands off, the rider should strike with their own weapon", minecraft -> golem(minecraft).getHealth() < TOUGH);
        expect(server.computeOnServer(minecraft -> golem(minecraft).getLastDamageSource().getDirectEntity() == player(minecraft)), "It should be the rider's own blow");
        expect(charge(server) == before, "It should cost the scorpion nothing");
        context.getInput().pressKey(InputConstants.KEY_V);
        context.waitTicks(12);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        waitFor(context, server, 10, "Back on the controls it should strike with its pincers", minecraft -> golem(minecraft).getLastDamageSource() != null
                && golem(minecraft).getLastDamageSource().getDirectEntity() instanceof KernacianScorpion);
        server.runCommand("clear @a");
    }

    private static void alone(ClientGameTestContext context, TestServerContext server)
    {
        facing(context, server, 6.5);
        context.getInput().pressKey(InputConstants.KEY_R);
        waitFor(context, server, PLANT_TICKS + 10, "Planted, its tail should be its lone driver's", minecraft ->
                first(minecraft, ScorpionContent.SCORPION).tailHolder() == player(minecraft));
        var from = ask(server, KernacianScorpion::position);
        context.getInput().holdKey(options -> options.keyUp);
        context.waitTicks(10);
        context.getInput().releaseKey(options -> options.keyUp);
        expect(ask(server, KernacianScorpion::position).distanceTo(from) < 0.05, "Planted, it should stand where it is");

        face(context, server);
        int before = charge(server);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        waitForTail(context, server, 5, Tail.COCK);
        camera(context, CameraType.THIRD_PERSON_FRONT);
        context.waitTicks(4);
        shoot(context, "sting-cocked");
        waitForTail(context, server, 10, Tail.STRIKE);
        waitFor(context, server, STING_LANDS + 2, "It should sting what its rider looks at", minecraft -> golem(minecraft).getHealth() < TOUGH);
        shoot(context, "sting-front");
        expect(Math.abs(lost(server) - STING_DAMAGE) < 0.01, "It should sting for " + STING_DAMAGE + ", it took " + lost(server));
        expect(before - charge(server) == STING_COST, "It should cost " + STING_COST + ", it took " + (before - charge(server)));
        camera(context, CameraType.FIRST_PERSON);
        context.waitTicks(4);
        hideGui(context, false);
        shoot(context, "sting-rests");
        hideGui(context, true);
        context.waitTicks(STING_EVERY);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        waitForTail(context, server, 20, Tail.STRIKE);
        context.waitTicks(STING_LANDS + 1);
        shoot(context, "sting-seat");
        context.waitTicks(STING_EVERY);
        shootWhen(context, server, "sting-side", 11, 3.5, 2, 0, 3, 1.5, () ->
        {
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            waitForTail(context, server, 20, Tail.STRIKE);
            context.waitTicks(STING_LANDS + 1);
        });

        // Out of its reach
        context.waitTicks(STING_EVERY);
        golem(server, 14);
        context.waitTicks(3);
        face(context, server);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        waitForTail(context, server, 20, Tail.STRIKE);
        context.waitTicks(STING_LANDS + 3);
        expect(lost(server) == 0, "Past " + STING_REACH + " blocks from its tail's root the sting should fall short, it took " + lost(server));
        waitForTail(context, server, 30, Tail.REST);

        before = charge(server);
        face(context, server);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        waitForTail(context, server, 5, Tail.CHARGE);
        context.waitTicks(15);
        shoot(context, "lance-charging");
        waitForTail(context, server, 25, Tail.POUR);
        context.waitTicks(12);
        shoot(context, "lance-seat");
        shootFrom(context, server, "lance-side", 11, 4, 4, 0, 3, 5);
        waitForTail(context, server, 40, Tail.REST);
        float burnt = lost(server);
        System.out.println("Scorpion's lance took " + burnt + " health, " + (before - charge(server)) + " charge");
        expect(burnt >= LANCE_DAMAGE * 2 && burnt <= LANCE_DAMAGE * 4 + 6, "Its lance should burn up to four times for " + LANCE_DAMAGE + ", it took " + burnt);
        expect(before - charge(server) == LANCE_COST, "It should cost " + LANCE_COST + ", it took " + (before - charge(server)));
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(5);
        expect(ask(server, KernacianScorpion::tail) == Tail.REST, "It should have to cool first");

        context.getInput().pressKey(InputConstants.KEY_R);
        waitFor(context, server, PLANT_TICKS + 10, "It should stand up again", minecraft -> !first(minecraft, ScorpionContent.SCORPION).planting());
    }

    /** Small steps close past the lance as it pours, all of it held still so that only the eye moves between them. */
    private static void lanceSweep(ClientGameTestContext context, TestServerContext server)
    {
        facing(context, server, 9);
        context.getInput().pressKey(InputConstants.KEY_R);
        context.waitTicks(PLANT_TICKS + 5);
        int stand = server.computeOnServer(minecraft ->
        {
            var made = eyes(minecraft, SWEEP_ASIDE, FLAT_FEET + 1, SWEEP_FROM);
            made.setInvisible(true);
            made.setNoGravity(true);
            return made.getId();
        });
        face(context, server);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        waitForTail(context, server, 40, Tail.POUR);
        context.waitTicks(10);
        server.runCommand("tick freeze");
        try
        {
            // What a player rides ticks on in a frozen game
            server.runOnServer(minecraft -> player(minecraft).stopRiding());
            context.waitTicks(5);
            for (int step = 0; step < SWEEP_STEPS; step++)
            {
                double along = SWEEP_FROM + step * SWEEP_STEP;
                context.runOnClient(minecraft ->
                {
                    var eyes = (LivingEntity) minecraft.level.getEntity(stand);
                    eyes.setPos(SWEEP_ASIDE, FLAT_FEET + 1, along);
                    eyes.setYRot(70);
                    eyes.setXRot(5);
                    eyes.setOldPosAndRot();
                    eyes.yHeadRot = eyes.yHeadRotO = eyes.getYRot();
                    minecraft.setCameraEntity(eyes);
                });
                shoot(context, "lance-sweep-" + step);
            }
            expect(ask(server, KernacianScorpion::tail) == Tail.POUR, "It should pour all through the sweep");
        }
        finally
        {
            context.runOnClient(minecraft -> minecraft.setCameraEntity(minecraft.player));
            server.runCommand("tick unfreeze");
        }
        server.runOnServer(minecraft -> minecraft.overworld().getEntity(stand).discard());
        waitForTail(context, server, 20, Tail.REST);
    }

    /** What a sting and the lance take from a Pallbearer, through its leg and then its mask on its knees. */
    private static void keeper(ClientGameTestContext context, TestServerContext server)
    {
        stand(context, server, 0, 0);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var bearer = KeeperContent.PALLBEARER.create(level, EntitySpawnReason.COMMAND);
            bearer.snapTo(0, FLAT_FEET, 13, 0, 0);
            bearer.setHome(BlockPos.containing(0, FLAT_FEET, 13));
            level.addFreshEntity(bearer);
        });
        // Its limbs are made as it first acts, then it is held still
        context.waitTicks(10);
        server.runOnServer(minecraft -> first(minecraft, KeeperContent.PALLBEARER).setNoAi(true));
        board(context, server, 0, 0);
        context.getInput().pressKey(InputConstants.KEY_R);
        context.waitTicks(PLANT_TICKS + 5);
        var limb = server.computeOnServer(minecraft -> minecraft.overworld().getEntitiesOfClass(KeeperPart.class,
                        first(minecraft, ScorpionContent.SCORPION).getBoundingBox().inflate(40)).stream().map(part -> part.getBoundingBox().getCenter())
                .min(Comparator.comparingDouble(at -> at.distanceToSqr(0, FLAT_FEET + 2, 0))).orElseThrow());
        lookAt(context, limb);
        float before = health(server);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        waitForTail(context, server, 20, Tail.STRIKE);
        context.waitTicks(STING_LANDS + 1);
        shoot(context, "sting-keeper");
        float stung = before - health(server);
        waitForTail(context, server, 30, Tail.REST);
        before = health(server);
        lookAt(context, limb);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        waitForTail(context, server, 45, Tail.POUR);
        context.waitTicks(10);
        shoot(context, "lance-keeper");
        waitForTail(context, server, 45, Tail.REST);
        float burnt = before - health(server);
        System.out.println("Scorpion stung a Pallbearer's limb at " + limb + " for " + stung + " and burnt it for " + burnt);
        expect(stung > 0, "Its sting should reach a keeper's limb at " + limb);
        expect(burnt > 0, "Its lance should burn a keeper through its limb");
        server.runOnServer(minecraft -> minecraft.overworld().getEntities(KeeperContent.PALLBEARER, bearer -> true).forEach(Pallbearer::discard));
    }

    private static float health(TestServerContext server)
    {
        return server.computeOnServer(minecraft -> first(minecraft, KeeperContent.PALLBEARER).getHealth());
    }

    /** Behind somebody else at the levers, the tail is the player's with nothing planted. */
    private static void gunner(ClientGameTestContext context, TestServerContext server)
    {
        stand(context, server, 0, 0);
        var profile = new GameProfile(UUID.nameUUIDFromBytes("scorpion-driver".getBytes()), "driver");
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            // Fabric's fake player won't ride anything, so this is a plain one that only talks as deafly
            var driver = new ServerPlayer(minecraft, level, profile, ClientInformation.createDefault());
            driver.connection = FakePlayer.get(level, profile).connection;
            driver.snapTo(0, FLAT_FEET, 0, 0, 0);
            player(minecraft).connection.send(ClientboundPlayerInfoUpdatePacket.createPlayerInitializing(List.of(driver)));
            level.addNewPlayer(driver);
            expect(driver.startRiding(first(minecraft, ScorpionContent.SCORPION), true, true), "The first should have the levers");
        });
        try
        {
            context.waitTicks(5);
            board(context, server, 0, 0);
            golem(server, 6.5);
            context.waitTicks(10);
            expect(server.computeOnServer(minecraft -> first(minecraft, ScorpionContent.SCORPION).getPassengers().indexOf(player(minecraft)) == 1),
                    "The second aboard should have the gunner's seat");
            expect(server.computeOnServer(minecraft -> first(minecraft, ScorpionContent.SCORPION).tailHolder() == player(minecraft)), "The tail should be the gunner's");
            face(context, server);
            shoot(context, "gunner-seat");
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            waitForTail(context, server, 20, Tail.STRIKE);
            context.waitTicks(STING_LANDS + 1);
            shoot(context, "gunner-sting");
            expect(Math.abs(lost(server) - STING_DAMAGE) < 0.01, "The gunner's sting should land, it took " + lost(server));
            waitForTail(context, server, 30, Tail.REST);
            shootFrom(context, server, "two-aboard", 7, 4, 4, 0, 2.5, -0.5);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
            waitForTail(context, server, 45, Tail.POUR);
            context.waitTicks(10);
            shoot(context, "gunner-lance");
            waitForTail(context, server, 45, Tail.REST);
            server.runCommand("ride @p dismount");
        }
        finally
        {
            server.runOnServer(minecraft ->
            {
                var driver = (ServerPlayer) minecraft.overworld().getPlayerByUUID(profile.id());
                driver.stopRiding();
                minecraft.overworld().removePlayerImmediately(driver, Entity.RemovalReason.DISCARDED);
            });
        }
    }
}
