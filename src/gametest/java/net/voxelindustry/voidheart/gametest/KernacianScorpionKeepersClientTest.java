package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.palatine.keeper.FlightWatch;
import net.voxelindustry.voidheart.common.content.palatine.keeper.Gisant;
import net.voxelindustry.voidheart.common.content.palatine.keeper.Handmaiden;
import net.voxelindustry.voidheart.common.content.palatine.keeper.HandmaidenBalance;
import net.voxelindustry.voidheart.common.content.palatine.keeper.HandmaidenSeat;
import net.voxelindustry.voidheart.common.content.palatine.keeper.KeeperContent;
import net.voxelindustry.voidheart.common.content.palatine.keeper.KeeperPart;
import net.voxelindustry.voidheart.common.content.palatine.keeper.PalatineKeeper;
import net.voxelindustry.voidheart.common.content.palatine.keeper.Pallbearer;
import net.voxelindustry.voidheart.common.content.palatine.keeper.StolenLift;
import net.voxelindustry.voidheart.common.content.palatine.keeper.Verger;
import net.voxelindustry.voidheart.common.content.scorpion.KernacianScorpion;
import net.voxelindustry.voidheart.common.content.scorpion.ScorpionContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartEffects;

import static net.voxelindustry.voidheart.common.content.scorpion.ScorpionBalance.*;
import static net.voxelindustry.voidheart.gametest.GameTestKit.*;
import static net.voxelindustry.voidheart.gametest.KernacianScorpionClientTest.*;

/**
 * Each keeper's own answer to a Kernacian Scorpion, against the keepers themselves: a Pallbearer's leg held and stung so that it kneels, and it kept out of
 * the stone, hearing it run but not walk; a Verger's body held where it lies stretched; both Gisants brought down by two blows turned; a Handmaiden closing
 * on the machine and not its rider, and made to open; and a long leap that counts as flight, weakened by stolen lift.
 */
public class KernacianScorpionKeepersClientTest implements FabricClientGameTest
{
    private static final int SHOT_WIDTH = 1280, SHOT_HEIGHT = 720;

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
                leg(context, server);
                heard(context, server);
                gisants(context, server);
                hands(context, server);
                leaps(context, server);
                verger(context, server);
            }
            finally
            {
                context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
                context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_RIGHT);
                context.getInput().releaseKey(options -> options.keyUp);
                context.getInput().releaseKey(options -> options.keySprint);
                restoreClient(context, server, saved);
            }
        }
    }

    private static void shoot(ClientGameTestContext context, String name)
    {
        context.takeScreenshot(TestScreenshotOptions.of("scorpion-" + name).withSize(SHOT_WIDTH, SHOT_HEIGHT));
    }

    private static void rid(TestServerContext server)
    {
        server.runOnServer(minecraft -> minecraft.overworld().getEntitiesOfClass(PalatineKeeper.class, new AABB(-200, -100, -200, 200, 200, 200)).forEach(Entity::discard));
    }

    private static void lookAt(ClientGameTestContext context, Vec3 place)
    {
        var way = place.subtract(context.computeOnClient(minecraft -> minecraft.player.getEyePosition()));
        look(context, (float) Math.toDegrees(Math.atan2(-way.x, way.z)), (float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance())));
        context.waitTicks(2);
    }

    /** Raises the pincers, then strikes with them raised. */
    private static void seize(ClientGameTestContext context)
    {
        context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(3);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(PINCER_LANDS + 2);
        context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_RIGHT);
    }

    private static Pallbearer bearer(MinecraftServer minecraft)
    {
        return first(minecraft, KeeperContent.PALLBEARER);
    }

    private static void bearer(TestServerContext server, double x, double z)
    {
        server.runOnServer(minecraft ->
        {
            var bearer = spawn(minecraft, KeeperContent.PALLBEARER, x, FLAT_FEET, z);
            bearer.snapTo(x, FLAT_FEET, z, 0, 0);
            bearer.setHome(BlockPos.containing(x, FLAT_FEET, z));
        });
    }

    private static void leg(ClientGameTestContext context, TestServerContext server)
    {
        stand(context, server, 0, 0);
        board(context, server, 0, 0);
        // One of its legs rests right ahead
        bearer(server, 6.5, 13.5);
        context.waitTicks(8);
        int before = ask(server, KernacianScorpion::charge);
        seize(context);
        waitFor(context, server, 5, "Raised and struck with, the pincers should take hold of its leg", minecraft -> first(minecraft, ScorpionContent.SCORPION).grip() != null);
        int slot = server.computeOnServer(minecraft -> ((KeeperPart) first(minecraft, ScorpionContent.SCORPION).grip()).slot());
        expect(slot != Pallbearer.MASK && server.computeOnServer(minecraft -> bearer(minecraft).isSeized(slot)), "It should be held by that leg");
        expect(before - ask(server, KernacianScorpion::charge) >= GRIP_COST, "It should cost " + GRIP_COST);
        Vec3 stood = server.computeOnServer(minecraft -> bearer(minecraft).position());
        context.getInput().pressKey(InputConstants.KEY_R);
        context.waitTicks(PLANT_TICKS + 1);
        shoot(context, "grip-seat");
        Vec3 limb = server.computeOnServer(minecraft -> first(minecraft, ScorpionContent.SCORPION).grip().getBoundingBox().getCenter());
        lookAt(context, limb);
        float whole = server.computeOnServer(minecraft -> bearer(minecraft).getHealth());
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        for (int tick = 0; tick < 20 && server.computeOnServer(minecraft -> bearer(minecraft).getHealth()) == whole; tick++)
        {
            context.waitTick();
            if (tick == 4)
                camera(context, CameraType.THIRD_PERSON_BACK);
            if (tick == 5)
                shoot(context, "grip-back");
        }
        camera(context, CameraType.FIRST_PERSON);
        float took = whole - server.computeOnServer(minecraft -> bearer(minecraft).getHealth());
        var phase = server.computeOnServer(minecraft -> bearer(minecraft).phase());
        System.out.println("Scorpion stung a held leg for " + took + ", the Pallbearer then at " + phase);
        expect(Math.abs(took - STING_DAMAGE) < 0.01, "A held leg should take the sting whole, it took " + took);
        expect(phase == Pallbearer.Phase.KNEEL, "It should kneel at once, it is at " + phase);
        expect(server.computeOnServer(minecraft -> bearer(minecraft).position()).distanceTo(stood) < 0.05, "Held, it should have stood where it was");
        waitFor(context, server, 5, "Its leg given way, the pincers should let go", minecraft -> first(minecraft, ScorpionContent.SCORPION).grip() == null);
        expect(server.computeOnServer(minecraft -> bearer(minecraft).isPinned() && !bearer(minecraft).sinkToward(new Vec3(30, FLAT_FEET, 30))), "Stung, it shouldn't sink into the stone");
        context.waitTicks(PINNED_TICKS);
        expect(server.computeOnServer(minecraft -> !bearer(minecraft).isPinned() && bearer(minecraft).sinkToward(new Vec3(30, FLAT_FEET, 30))), "The sting's pin should wear off");
        rid(server);
        context.getInput().pressKey(InputConstants.KEY_R);
        context.waitTicks(PLANT_TICKS + 2);
    }

    private static void heard(ClientGameTestContext context, TestServerContext server)
    {
        stand(context, server, 0, 0);
        board(context, server, 90, 0);
        bearer(server, 0, 28);
        context.waitTicks(20);
        context.getInput().holdKey(options -> options.keyUp);
        context.waitTicks(40);
        var phase = server.computeOnServer(minecraft -> bearer(minecraft).phase());
        double went = -ask(server, KernacianScorpion::getX);
        expect(went > 4, "It should have walked, it went " + went);
        expect(phase == Pallbearer.Phase.PROCESSION, "Walking, it should not be heard, the Pallbearer is at " + phase);
        look(context, -90, 0);
        context.getInput().holdKey(options -> options.keySprint);
        waitFor(context, server, 60, "Running, it should be heard", minecraft -> bearer(minecraft).phase() == Pallbearer.Phase.LISTEN || bearer(minecraft).phase() == Pallbearer.Phase.HUNT);
        context.getInput().releaseKey(options -> options.keySprint);
        context.getInput().releaseKey(options -> options.keyUp);
        rid(server);
    }

    private static void gisants(ClientGameTestContext context, TestServerContext server)
    {
        stand(context, server, 0, 0);
        board(context, server, 0, 0);
        server.runOnServer(minecraft ->
        {
            for (int side = -1; side <= 1; side += 2)
            {
                var gisant = spawn(minecraft, KeeperContent.GISANT, 0, FLAT_FEET, side * 7);
                gisant.snapTo(0, FLAT_FEET, side * 7, side < 0 ? 0 : 180, 0);
                gisant.pairWith(78);
            }
        });
        context.waitTicks(5);
        server.runOnServer(minecraft -> first(minecraft, KeeperContent.GISANT).provoke(player(minecraft)));
        int turned = 0, before = ask(server, KernacianScorpion::charge);
        boolean down = false;
        for (int tick = 0; tick < 700 && !down; tick++)
        {
            context.waitTick();
            // The one ahead of the pincers, as it is about to land
            boolean lands = server.computeOnServer(minecraft ->
            {
                var scorpion = first(minecraft, ScorpionContent.SCORPION);
                var ahead = Vec3.directionFromRotation(0, scorpion.getYRot());
                return minecraft.overworld().getEntities(KeeperContent.GISANT, Gisant::isAlive).stream().map(Gisant.class::cast).anyMatch(gisant -> gisant.phase() == Gisant.Phase.FORM
                        && gisant.position().subtract(scorpion.position()).normalize().dot(ahead) > 0.5 && gisant.phaseTime(0) == gisant.form().windup - 3);
            });
            if (lands)
            {
                context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_RIGHT);
                context.waitTicks(5);
                if (turned++ == 0)
                    shoot(context, "gisant-parry");
                context.waitTicks(5);
                context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_RIGHT);
            }
            down = server.computeOnServer(minecraft -> minecraft.overworld().getEntities(KeeperContent.GISANT, Gisant::isAlive).stream().map(Gisant.class::cast)
                    .allMatch(gisant -> gisant.phase() == Gisant.Phase.KNEEL));
        }
        System.out.println("Scorpion parried " + turned + " times, spent " + (before - ask(server, KernacianScorpion::charge)) + ", both down: " + down);
        expect(down, "Two blows turned should bring both to their knees, " + turned + " were met");
        expect(turned == 2, "It should take two, not " + turned);
        shoot(context, "gisant-kneel");
        rid(server);
    }

    private static Handmaiden maiden(MinecraftServer minecraft)
    {
        return first(minecraft, KeeperContent.HANDMAIDEN);
    }

    private static void hands(ClientGameTestContext context, TestServerContext server)
    {
        stand(context, server, 0, 0);
        server.runCommand("fill -20 " + FLAT_FEET + " -11 20 " + (FLAT_FEET + 14) + " -9 voidheart:palatine_stone");
        board(context, server, 180, 0);
        server.runOnServer(minecraft ->
        {
            var maiden = spawn(minecraft, KeeperContent.HANDMAIDEN, 0.5, FLAT_FEET + 3, -5);
            maiden.standIn(HandmaidenSeat.inWall(new BlockPos(0, FLAT_FEET + HandmaidenSeat.HIGH, -9), Direction.SOUTH));
        });
        context.waitTicks(5);
        server.runOnServer(minecraft -> maiden(minecraft).provoke(player(minecraft)));
        int before = ask(server, KernacianScorpion::charge);
        waitFor(context, server, 300, () -> "Its hands should close on it, it is at " + server.computeOnServer(minecraft -> maiden(minecraft).phase()),
                minecraft -> maiden(minecraft).phase() == Handmaiden.Phase.HOLD);
        expect(server.computeOnServer(minecraft -> maiden(minecraft).held() instanceof KernacianScorpion), "They should close on the scorpion");
        var from = ask(server, KernacianScorpion::position);
        context.waitTicks(25);
        shoot(context, "hands-hold-seat");
        camera(context, CameraType.THIRD_PERSON_BACK);
        context.waitTicks(2);
        shoot(context, "hands-hold-back");
        camera(context, CameraType.FIRST_PERSON);
        var to = ask(server, KernacianScorpion::position);
        int pressed = before - ask(server, KernacianScorpion::charge);
        System.out.println("Scorpion was drawn from " + from + " to " + to + " and pressed for " + pressed);
        expect(server.computeOnServer(minecraft -> player(minecraft).getVehicle() instanceof KernacianScorpion), "Its rider should keep their seat");
        expect(to.z < from.z - 1, "It should be drawn to the wall");
        expect(pressed >= 14_000, "Its charge should be pressed out of it, it lost " + pressed);
        context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
        waitFor(context, server, 40, "Blows on her hands should open them", minecraft -> maiden(minecraft).phase() != Handmaiden.Phase.HOLD);
        context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.getInput().holdKey(options -> options.keyDown);
        context.waitTicks(20);
        context.getInput().releaseKey(options -> options.keyDown);
        var free = ask(server, KernacianScorpion::position);
        expect(free.z > to.z + 1, "Let go, it should be its driver's again, it went from " + to + " to " + free);

        // At the end of the longest salt keeps her out, a sting still holds her for all of its own time
        waitFor(context, server, 400, "Let be, she should come out to mend", minecraft -> maiden(minecraft).phase() == Handmaiden.Phase.STONE
                && maiden(minecraft).mendBy(player(minecraft).position()));
        waitFor(context, server, 200, "She should mend", minecraft -> maiden(minecraft).phase() == Handmaiden.Phase.MEND);
        server.runOnServer(minecraft ->
        {
            setIntField(maiden(minecraft), Handmaiden.class, "phaseTicks", HandmaidenBalance.MEND_MOST + HandmaidenBalance.PINNED_TICKS - 1);
            maiden(minecraft).pin(PINNED_TICKS);
        });
        context.waitTicks(PINNED_TICKS - 10);
        expect(server.computeOnServer(minecraft -> maiden(minecraft).phase()) == Handmaiden.Phase.MEND, "Stung she should stay out of the stone");
        waitFor(context, server, 30, "The pin worn off she should sink", minecraft -> maiden(minecraft) == null || maiden(minecraft).phase() != Handmaiden.Phase.MEND);
        rid(server);
        server.runCommand("fill -20 " + FLAT_FEET + " -11 20 " + (FLAT_FEET + 14) + " -9 air");
    }

    private static double leapt(ClientGameTestContext context, TestServerContext server)
    {
        context.waitTicks(POUNCE_REST);
        var from = ask(server, KernacianScorpion::position);
        context.getInput().holdKeyFor(options -> options.keyJump, 2);
        context.waitTicks(30);
        return ask(server, KernacianScorpion::position).subtract(from).horizontalDistance();
    }

    private static void leaps(ClientGameTestContext context, TestServerContext server)
    {
        stand(context, server, 0, 0);
        board(context, server, 0, 0);
        double whole = leapt(context, server);
        expect(server.computeOnServer(minecraft -> FlightWatch.aloft(player(minecraft))) == 0, "A hop shouldn't count as flight");
        look(context, 180, 0);
        context.waitTicks(20);
        tell(server, scorpion -> scorpion.addEffect(new MobEffectInstance(VoidHeartEffects.STOLEN_LIFT, 100, 0)));
        double less = leapt(context, server);
        look(context, 0, 0);
        context.waitTicks(20);
        tell(server, scorpion -> scorpion.addEffect(new MobEffectInstance(VoidHeartEffects.STOLEN_LIFT, 100, StolenLift.THIRDS - 1)));
        double none = leapt(context, server);
        System.out.printf("Scorpion leapt %.1f whole, %.1f with a third of its lift gone, %.1f with none%n", whole, less, none);
        expect(less < whole * 0.75 && less > 1, "A third of its lift gone should shorten its leap, from " + whole + " to " + less);
        expect(none < 0.5, "With none left it shouldn't leap, it went " + none);

        tell(server, scorpion -> scorpion.removeEffect(VoidHeartEffects.STOLEN_LIFT));
        server.runCommand("fill -4 " + (FLAT_FEET + 60) + " -4 4 " + (FLAT_FEET + 60) + " 4 stone");
        stand(context, server, 60, 60);
        tell(server, scorpion -> scorpion.snapTo(0.5, FLAT_FEET + 61, 0.5, 0, 0));
        context.waitTicks(5);
        board(context, server, 0, 0);
        context.getInput().holdKeyFor(options -> options.keyJump, 2);
        context.waitTicks(12);
        expect(!ask(server, KernacianScorpion::isFlyingVehicle), "It shouldn't fly yet");
        context.waitTicks(16);
        expect(ask(server, KernacianScorpion::isFlyingVehicle), "A long leap should count as flight");
        expect(server.computeOnServer(minecraft -> FlightWatch.flies(player(minecraft))), "And its rider as flying");
        waitFor(context, server, 100, "It should come down", minecraft -> first(minecraft, ScorpionContent.SCORPION).onGround());
        context.waitTicks(3);
        expect(!ask(server, KernacianScorpion::isFlyingVehicle), "Down, it should no longer fly");
        server.runCommand("ride @p dismount");
        server.runCommand("fill -4 " + (FLAT_FEET + 60) + " -4 4 " + (FLAT_FEET + 60) + " 4 air");
    }

    private static Verger verger(MinecraftServer minecraft)
    {
        return first(minecraft, KeeperContent.VERGER);
    }

    private static void verger(ClientGameTestContext context, TestServerContext server)
    {
        // Its way over bows out to the north of the piers' middles, so the machine waits north of it
        stand(context, server, 24, -13);
        // Two of the halls' piers with the machine between them
        for (int x = 0; x <= 48; x += 48)
            server.runCommand("fill " + (x - 3) + " " + FLAT_FEET + " -3 " + (x + 2) + " " + (FLAT_FEET + 28) + " 2 deepslate_tiles");
        server.runCommand("fill -14 " + (FLAT_FEET + 29) + " -14 62 " + (FLAT_FEET + 29) + " 14 polished_deepslate");
        board(context, server, 0, -10);
        server.runOnServer(minecraft -> spawn(minecraft, KeeperContent.VERGER, 0, FLAT_FEET, 0));
        context.waitTicks(10);
        expect(server.computeOnServer(minecraft -> verger(minecraft).crossToward(new Vec3(48, FLAT_FEET, 0), true)), "It should find its way over");
        waitFor(context, server, 600, () -> "Its body should come before the machine, it is at " + server.computeOnServer(minecraft -> verger(minecraft).phase()), minecraft ->
        {
            var at = first(minecraft, ScorpionContent.SCORPION).position();
            var verger = verger(minecraft);
            for (int slot = 4; slot < 12; slot++)
                if (verger.part(slot) != null && Math.hypot(verger.part(slot).getX() - at.x, verger.part(slot).getZ() - at.z - 5) < 2.5)
                    return verger.phase() == Verger.Phase.CROSS || verger.phase() == Verger.Phase.BAR;
            return false;
        });
        seize(context);
        waitFor(context, server, 5, "The pincers should take hold of its body", minecraft -> first(minecraft, ScorpionContent.SCORPION).grip() != null);
        List<Vec3> lay = lies(server);
        camera(context, CameraType.THIRD_PERSON_BACK);
        context.waitTicks(12);
        shoot(context, "verger-back");
        camera(context, CameraType.FIRST_PERSON);
        context.waitTicks(3);
        shoot(context, "verger-seat");
        context.waitTicks(10);
        double moved = moved(lay, lies(server));
        expect(moved < 0.05, "Held, its body should lie still, it moved " + moved);
        waitFor(context, server, 60, "The pincers should lose it in the end", minecraft -> first(minecraft, ScorpionContent.SCORPION).grip() == null);
        waitFor(context, server, 200, "Let go, it should go on", minecraft -> moved(lay, lies(minecraft)) > 3);
        rid(server);
        server.runCommand("ride @p dismount");
    }

    private static List<Vec3> lies(TestServerContext server)
    {
        return server.computeOnServer(KernacianScorpionKeepersClientTest::lies);
    }

    private static List<Vec3> lies(MinecraftServer minecraft)
    {
        return java.util.stream.IntStream.range(8, 20).mapToObj(slot -> verger(minecraft).part(slot).position()).toList();
    }

    private static double moved(List<Vec3> from, List<Vec3> to)
    {
        double most = 0;
        for (int i = 0; i < from.size(); i++)
            most = Math.max(most, from.get(i).distanceTo(to.get(i)));
        return most;
    }
}
