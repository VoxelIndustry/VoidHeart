package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.daedalus.KnittingWalls;
import net.voxelindustry.voidheart.common.content.palatine.keeper.Handmaiden;
import net.voxelindustry.voidheart.common.content.palatine.keeper.Handmaiden.Phase;
import net.voxelindustry.voidheart.common.content.palatine.keeper.HandmaidenHold;
import net.voxelindustry.voidheart.common.content.palatine.keeper.HandmaidenSeat;
import net.voxelindustry.voidheart.common.content.palatine.keeper.KeeperContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.world.palatine.VoidPalatine;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;

import static net.voxelindustry.voidheart.common.content.palatine.keeper.HandmaidenBalance.*;
import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A Handmaiden in a real client. In a wall on open ground: its hands going over the stone and paying whoever walks by no mind, held out for a warp shard, coming
 * for whoever it is set on, stepped out from under, closing on them and pressing them until blows on its hands open them, its mask out and to be struck only
 * while it mends, enough of that sending it back and salt keeping it out, slain, out of a floor, saved and read back. In the palatine halls: one in the wall its
 * post says, coming to mend a block taken from it, and set on whoever takes several.
 */
public class HandmaidenClientTest implements FabricClientGameTest
{
    private static final int SHOT_WIDTH = 1280, SHOT_HEIGHT = 720;
    private static final int VIEW_CHUNKS = 8, LAND_CHUNKS = 4, LAND_TIMEOUT_TICKS = 12_000;
    /** The wall's face, looking south. */
    private static final int WALL = -3;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamerule spawn_mobs false");
            server.runCommand("gamerule keep_inventory true");
            server.runCommand("gamemode creative @a");
            server.runCommand("attribute @p minecraft:max_health base set 400");
            tpFlying(server, 0, FLAT_FEET + 6, 40);
            context.waitTicks(20);
            var saved = saveClient(context);
            int view = context.computeOnClient(minecraft -> minecraft.options.renderDistance().get());
            try
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                hideGui(context, true);
                tends(context, server);
                watches(context, server);
                reaches(context, server);
                holds(context, server);
                mends(context, server);
                salt(context, server);
                floor(context, server);
                slain(context, server);
                setView(context, VIEW_CHUNKS);
                server.runCommand("execute as @a run voidheart palatine enter");
                context.waitTicks(20);
                halls(context, world, server);
                server.runCommand("gamemode creative @a");
                server.runCommand("execute as @a run voidheart palatine leave");
                context.waitTicks(20);
            }
            finally
            {
                setView(context, view);
                restoreClient(context, server, saved);
            }
        }
    }

    private static void shoot(ClientGameTestContext context, String name)
    {
        context.takeScreenshot(TestScreenshotOptions.of("handmaiden-" + name).withSize(SHOT_WIDTH, SHOT_HEIGHT));
    }

    private static void setView(ClientGameTestContext context, int chunks)
    {
        context.runOnClient(minecraft ->
        {
            minecraft.options.renderDistance().set(chunks);
            minecraft.options.broadcastOptions();
        });
    }

    /** The one near the player, in whichever level they are. */
    private static Handmaiden one(MinecraftServer minecraft)
    {
        var player = player(minecraft);
        return ((ServerLevel) player.level()).getEntities(KeeperContent.HANDMAIDEN, Handmaiden::isAlive).stream().map(Handmaiden.class::cast)
                .min(Comparator.comparingDouble(handmaiden -> handmaiden.distanceToSqr(player))).orElseThrow(() -> new AssertionError("There is none"));
    }

    private static <T> T ask(TestServerContext server, Function<Handmaiden, T> question)
    {
        return server.computeOnServer(minecraft -> question.apply(one(minecraft)));
    }

    private static Phase phase(TestServerContext server)
    {
        return ask(server, Handmaiden::phase);
    }

    private static void waitForPhase(ClientGameTestContext context, TestServerContext server, int ticks, Phase... wanted)
    {
        waitFor(context, server, ticks, () -> "It should come to " + Arrays.toString(wanted) + ", it is at " + phase(server) + " by " + ask(server, Handmaiden::seat),
                minecraft -> List.of(wanted).contains(one(minecraft).phase()));
    }

    private static Vec3 at(double x, double up, double z)
    {
        return new Vec3(x + 0.5, FLAT_FEET + up, z);
    }

    /** One in a wall of the halls' stone, the player before it in creative. */
    private static void stand(ClientGameTestContext context, TestServerContext server, boolean walled)
    {
        server.runCommand("gamemode creative @a");
        server.runCommand("clear @a");
        server.runOnServer(minecraft -> minecraft.overworld().getEntities(KeeperContent.HANDMAIDEN, handmaiden -> true).forEach(Handmaiden::discard));
        clearScene(server);
        server.runCommand("fill -22 " + FLAT_FEET + " -8 22 " + (FLAT_FEET + 16) + " 14 air");
        if (walled)
            server.runCommand("fill -20 " + FLAT_FEET + " -5 20 " + (FLAT_FEET + 14) + " " + (WALL - 1) + " voidheart:palatine_stone");
        tp(server, 0.5, FLAT_FEET, 9.5);
        context.waitTicks(3);
        server.runOnServer(minecraft ->
        {
            var handmaiden = spawn(minecraft, KeeperContent.HANDMAIDEN, 0.5, FLAT_FEET + 3, 0.5);
            if (walled)
                handmaiden.standIn(HandmaidenSeat.inWall(new BlockPos(0, FLAT_FEET + HandmaidenSeat.HIGH, WALL - 1), Direction.SOUTH));
        });
        context.waitTicks(5);
        expect(phase(server) == Phase.STONE, "It should keep in the stone, it is at " + phase(server));
    }

    private static void survive(ClientGameTestContext context, TestServerContext server, double x, double z)
    {
        server.runCommand("gamemode survival @a");
        tp(server, x, FLAT_FEET, z);
        server.runOnServer(GameTestKit::heal);
        context.waitTicks(3);
    }

    private static float health(TestServerContext server)
    {
        return server.computeOnServer(minecraft -> player(minecraft).getHealth());
    }

    /** A capture with everything held still, the player put back where they were after. */
    private static void shootFrom(ClientGameTestContext context, TestServerContext server, String name, Vec3 from, Vec3 at)
    {
        server.runCommand("tick freeze");
        var stood = server.computeOnServer(minecraft -> player(minecraft).position());
        var mode = server.computeOnServer(minecraft -> player(minecraft).gameMode.getGameModeForPlayer().getName());
        String in = "execute in " + server.computeOnServer(minecraft -> player(minecraft).level().dimension().identifier().toString()) + " run ";
        server.runCommand("gamemode spectator @a");
        server.runCommand(in + "tp @a " + aimedPose(from.x, from.y - 1.6, from.z, at.x, at.y, at.z));
        context.waitTicks(4);
        shoot(context, name);
        server.runCommand("gamemode " + mode + " @a");
        server.runCommand(in + "tp @a " + stood.x + " " + stood.y + " " + stood.z);
        server.runCommand("tick unfreeze");
    }

    private static void tends(ClientGameTestContext context, TestServerContext server)
    {
        stand(context, server, true);
        shootFrom(context, server, "unseen", at(0, 5, 14), at(0, 4, WALL));
        survive(context, server, 0.5, 4.5);
        float before = health(server);
        expect(ask(server, Handmaiden::goTend), "Nothing should keep it from its wall");
        waitForPhase(context, server, 80, Phase.TEND);
        context.waitTicks(40);
        var seat = ask(server, Handmaiden::seat);
        var middle = seat.middle();
        shootFrom(context, server, "tend-front", middle.add(2, 1, 16), middle.add(0, 1, 0));
        shootFrom(context, server, "tend-side", middle.add(11, 1, 6), middle.add(0, 1, 0));
        shootFrom(context, server, "tend-hand", seat.place(8.6, 1, 5), seat.place(7.6, 1, 0));
        // A hand struck in passing tells nothing on it
        float whole = ask(server, Handmaiden::getHealth);
        expect(!ask(server, handmaiden -> handmaiden.hurtServer((ServerLevel) handmaiden.level(), handmaiden.damageSources().generic(), 50)), "In the stone it should take no blow");
        waitForPhase(context, server, TEND_TICKS + 20, Phase.STONE);
        expect(whole == ask(server, Handmaiden::getHealth), "In the stone it should take no harm");
        context.waitTicks(200);
        expect(before == health(server) && ask(server, handmaiden -> handmaiden.getTarget() == null), "Whoever walks by should be let be");
        server.runOnServer(minecraft ->
        {
            var handmaiden = one(minecraft);
            var output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, minecraft.registryAccess());
            handmaiden.saveWithoutId(output);
            var read = KeeperContent.HANDMAIDEN.create(minecraft.overworld(), EntitySpawnReason.LOAD);
            read.load(TagValueInput.create(ProblemReporter.DISCARDING, minecraft.registryAccess(), output.buildResult()));
            expect(handmaiden.home() != null && handmaiden.home().equals(read.home()) && read.seat().equals(read.home()) && read.phase() == Phase.STONE,
                    "It should be read back in its wall, not at " + read.seat());
        });
    }

    private static void watches(ClientGameTestContext context, TestServerContext server)
    {
        stand(context, server, true);
        survive(context, server, 4.5, 7.5);
        server.runCommand("give @a voidheart:warp_shard 1");
        waitForPhase(context, server, 160, Phase.WATCH);
        context.waitTicks(45);
        var middle = ask(server, Handmaiden::seat).middle();
        shootFrom(context, server, "watch-front", middle.add(-3, 2, 17), middle.add(0, 0, 3));
        shootFrom(context, server, "watch-side", middle.add(13, 2, 7), middle.add(0, 0, 3));
        float before = health(server);
        context.waitTicks(40);
        expect(before == health(server) && phase(server) == Phase.WATCH, "It should only hold its hands out for a shard");
        server.runCommand("clear @a");
        waitForPhase(context, server, 80, Phase.SINK, Phase.STONE);
    }

    private static void provoke(TestServerContext server)
    {
        server.runOnServer(minecraft -> one(minecraft).provoke(player(minecraft)));
    }

    private static void reaches(ClientGameTestContext context, TestServerContext server)
    {
        stand(context, server, true);
        survive(context, server, 0.5, 4.5);
        provoke(server);
        waitForPhase(context, server, 120, Phase.REACH);
        float before = health(server);
        context.waitTicks(DRAW_TICKS + 7);
        shootFrom(context, server, "reach-drawn", at(9, 5, 12), at(0, 3, 1));
        context.waitTicks(SET_TICKS - DRAW_TICKS - 4);
        tp(server, 5.5, FLAT_FEET, 6.5);
        context.waitTicks(5);
        shootFrom(context, server, "reach-out", at(11, 5, 12), at(1, 2, 1));
        context.waitTicks(4);
        shootFrom(context, server, "reach-missed", at(11, 5, 12), at(1, 2, 1));
        waitForPhase(context, server, 40, Phase.SINK);
        expect(before == health(server), "A step aside should take them clear of its hands, it cost " + (before - health(server)));

        // Failing, it mends before it tries again
        waitForPhase(context, server, 200, Phase.REACH);
        context.waitTicks(DRAW_TICKS);
        strikeHand(server, FLINCH);
        expect(phase(server) == Phase.SINK, "A hard blow on a hand should have it draw back, it is at " + phase(server));
    }

    private static void strikeHand(TestServerContext server, float damage)
    {
        server.runOnServer(minecraft ->
        {
            var part = one(minecraft).part(2);
            expect(part != null, "Its hands should be there to strike");
            part.hurtServer(minecraft.overworld(), minecraft.overworld().damageSources().playerAttack(player(minecraft)), damage);
        });
    }

    private static void seize(ClientGameTestContext context, TestServerContext server)
    {
        stand(context, server, true);
        survive(context, server, 0.5, 4.5);
        provoke(server);
        waitForPhase(context, server, 200, Phase.HOLD);
        expect(server.computeOnServer(minecraft -> HandmaidenHold.isHeld(player(minecraft))), "Whoever stands still should be taken hold of");
    }

    private static void holds(ClientGameTestContext context, TestServerContext server)
    {
        seize(context, server);
        float before = health(server);
        context.waitFor(minecraft -> HandmaidenHold.isHeld(minecraft.player), 20);
        context.waitTicks(PRESS_TICKS - 4);
        var grip = ask(server, Handmaiden::grip);
        double off = context.computeOnClient(minecraft -> minecraft.player.position().distanceTo(grip));
        expect(off < 1, "They should be pressed to the stone, they are " + off + " from it");
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        context.waitTicks(3);
        shoot(context, "hold-third");
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        context.waitTicks(3);
        shoot(context, "hold-back");
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
        context.waitTicks(3);
        shoot(context, "hold-first");
        waitForPhase(context, server, HOLD_TICKS + 20, Phase.SINK);
        context.waitTicks(5);
        float cost = before - health(server);
        expect(cost > PRESS_DAMAGE * 3, "Its hold should hurt, it cost " + cost);
        System.out.println("Handmaiden's hold cost " + cost + " to its end");
        expect(!server.computeOnServer(minecraft -> HandmaidenHold.isHeld(player(minecraft))), "Done, it should let go");
        double thrown = server.computeOnServer(minecraft -> player(minecraft).getZ()) - WALL;
        expect(thrown > 1, "It should fling them from the wall, they are " + thrown + " before it");

        seize(context, server);
        context.waitTicks(6);
        strikeHand(server, GRIP / 2);
        expect(phase(server) == Phase.HOLD, "Half its grip should not open its hands");
        context.waitTicks(4);
        strikeHand(server, GRIP / 2);
        expect(phase(server) == Phase.SINK && !server.computeOnServer(minecraft -> HandmaidenHold.isHeld(player(minecraft))), "Blows enough on its hands should open them, it is at " + phase(server));
        waitForClient(context, 20, "The client should be let go of too", minecraft -> !HandmaidenHold.isHeld(minecraft.player));

        // By their own hand, whichever way they look
        server.runCommand("attribute @p minecraft:attack_damage base set " + GRIP * 2);
        seize(context, server);
        // Its hands take a moment to close as they are drawn in
        context.waitTicks(20);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(3);
        expect(phase(server) == Phase.SINK, "A swing while held should land on a hand, it is at " + phase(server));
        server.runCommand("attribute @p minecraft:attack_damage base reset");
    }

    private static void mendBy(ClientGameTestContext context, TestServerContext server)
    {
        expect(ask(server, handmaiden -> handmaiden.mendBy(at(0, 0, 4.5))), "There is stone to come out of");
        waitForPhase(context, server, 120, Phase.MEND);
    }

    private static float strike(TestServerContext server, float damage)
    {
        return ask(server, handmaiden ->
        {
            float whole = handmaiden.getHealth();
            handmaiden.hurtServer((ServerLevel) handmaiden.level(), handmaiden.damageSources().generic(), damage);
            return whole - handmaiden.getHealth();
        });
    }

    private static void mends(ClientGameTestContext context, TestServerContext server)
    {
        stand(context, server, true);
        mendBy(context, server);
        expect(strike(server, 20) == 0, "Not yet out, it should take no blow");
        context.waitTicks(BARE_FROM + 4);
        var seat = ask(server, Handmaiden::seat);
        shootFrom(context, server, "mend-coming", seat.place(6, 2, 13), seat.place(0, 0, 2));
        context.waitTicks(BARE_TICKS + 8);
        shootFrom(context, server, "mend-front", seat.place(2, 1, 17), seat.place(0, 0.5, 2));
        shootFrom(context, server, "mend-side", seat.place(14, 2, 6), seat.place(0, 0, 2));
        shootFrom(context, server, "mend-below", seat.place(3, -1.6, 9), seat.place(0, 0.5, 3));
        shootFrom(context, server, "mend-face", seat.place(1.5, -1, 8.4), seat.place(0, -0.3, 4.2));
        shootFrom(context, server, "mend-hands", seat.place(-1, 0.6, 7), seat.place(0, -1, 0.4));
        float told = strike(server, 20);
        expect(told > 0, "Out of the stone it should be to be struck");
        float whole = ask(server, Handmaiden::getHealth);
        context.waitTicks(11);
        strikeHand(server, 20);
        float hand = whole - ask(server, Handmaiden::getHealth);
        expect(hand > 0 && hand <= told * HAND_SHARE + 0.01, "A blow on a hand should tell less than one on its mask, " + hand + " against " + told);
        for (int blow = 0; blow < 10 && phase(server) == Phase.MEND; blow++)
        {
            context.waitTick();
            strike(server, 20);
            context.waitTicks(11);
        }
        expect(phase(server) == Phase.SINK, "Struck enough it should go back into the stone, it is at " + phase(server));
        context.waitTicks(3);
        shootFrom(context, server, "sinking", seat.place(6, 2, 13), seat.place(0, 0, 2));
        expect(ask(server, Handmaiden::getHealth) > HEALTH - RECOIL - 30, "It should go before much more is told on it");

        // A hand raised on whoever stands by its work
        stand(context, server, true);
        survive(context, server, 3.5, 2.5);
        provoke(server);
        mendBy(context, server);
        float before = health(server);
        context.waitTicks(KNIT_FROM + SLAP_EVERY / 2 + SLAP_RAISE - 5);
        shootFrom(context, server, "slap-raised", at(12, 5, 11), at(1, 3, 0));
        context.waitTicks(10);
        expect(health(server) < before, "Its raised hand should come down on whoever stays under it");
        System.out.println("Handmaiden's hand cost " + (before - health(server)));
    }

    private static void salt(ClientGameTestContext context, TestServerContext server)
    {
        stand(context, server, true);
        mendBy(context, server);
        context.waitTicks(BARE_FROM + BARE_TICKS + 4);
        server.runCommand("fill -2 " + FLAT_FEET + " " + WALL + " 2 " + FLAT_FEET + " " + WALL + " voidheart:salt_ward");
        context.waitTicks(2);
        float told = 0;
        for (int blow = 0; blow < 7; blow++)
        {
            told += strike(server, 20);
            context.waitTicks(11);
        }
        expect(told > RECOIL && phase(server) == Phase.MEND, "Salt under its stain should hold it out, it is at " + phase(server) + " after " + told);
        waitForPhase(context, server, MEND_MOST + PINNED_TICKS, Phase.SINK);
        waitForPhase(context, server, 60, Phase.STONE);
        expect(!ask(server, handmaiden -> handmaiden.mendBy(at(0, 0, 4.5))) || !ask(server, Handmaiden::seat).equals(HandmaidenSeat.inWall(new BlockPos(0, FLAT_FEET + HandmaidenSeat.HIGH, WALL - 1), Direction.SOUTH)),
                "It should not come out over salt");
    }

    private static void floor(ClientGameTestContext context, TestServerContext server)
    {
        stand(context, server, false);
        survive(context, server, 0.5, 4.5);
        provoke(server);
        waitForPhase(context, server, 200, Phase.HOLD);
        var seat = ask(server, Handmaiden::seat);
        expect(seat.face() == Direction.UP, "With no wall near it should come out of the floor, not " + seat);
        context.waitTicks(24);
        shootFrom(context, server, "floor-hold", seat.place(11, -4, 6), seat.place(0, 0, 1));
        server.runCommand("gamemode creative @a");
        waitForPhase(context, server, 60, Phase.STONE);
        expect(ask(server, handmaiden -> handmaiden.mendBy(at(0, 0, 4.5))), "There is a floor to come out of");
        waitForPhase(context, server, 120, Phase.MEND);
        context.waitTicks(BARE_FROM + BARE_TICKS + 10);
        var by = ask(server, Handmaiden::seat);
        shootFrom(context, server, "floor-mend", by.place(9, -10, 6), by.place(0, 0, 1));
    }

    private static void slain(ClientGameTestContext context, TestServerContext server)
    {
        stand(context, server, true);
        survive(context, server, 0.5, 4.5);
        server.runCommand("give @a voidheart:warp_shard 1");
        provoke(server);
        waitFor(context, server, 600, "Its hands should take the shard", minecraft -> player(minecraft).getInventory().countItem(VoidHeartItems.WARP_SHARD) == 0);
        waitForPhase(context, server, 200, Phase.STONE);
        server.runCommand("gamemode creative @a");
        mendBy(context, server);
        context.waitTicks(BARE_FROM + BARE_TICKS + 8);
        var seat = ask(server, Handmaiden::seat);
        server.runOnServer(minecraft -> one(minecraft).hurtServer(minecraft.overworld(), minecraft.overworld().damageSources().genericKill(), Float.MAX_VALUE));
        context.waitTicks(16);
        shootFrom(context, server, "slain-early", seat.place(5, 2, 14), seat.place(0, 0, 2));
        context.waitTicks(20);
        shootFrom(context, server, "slain-late", seat.place(5, 2, 14), seat.place(0, 0, 2));
        context.waitTicks(Handmaiden.DEATH_TICKS);
        boolean dropped = server.computeOnServer(minecraft -> minecraft.overworld().getEntitiesOfClass(ItemEntity.class, player(minecraft).getBoundingBox().inflate(60)).stream()
                .anyMatch(item -> item.getItem().is(VoidHeartItems.WARP_SHARD)) || player(minecraft).getInventory().countItem(VoidHeartItems.WARP_SHARD) > 0);
        expect(dropped, "It should give back the shard it took as it falls");
        waitFor(context, server, 80, "Its hands should go with it", minecraft -> minecraft.overworld().getEntities(KeeperContent.PART, part -> true).isEmpty());
        server.runCommand("clear @a");
    }

    // In the halls

    private static void land(ClientGameTestContext context, TestSingleplayerContext world)
    {
        context.waitTicks(5);
        context.waitFor(minecraft ->
        {
            int cx = minecraft.player.getBlockX() >> 4, cz = minecraft.player.getBlockZ() >> 4;
            for (int dz = -LAND_CHUNKS; dz <= LAND_CHUNKS; dz++)
                for (int dx = -LAND_CHUNKS; dx <= LAND_CHUNKS; dx++)
                    if (!minecraft.level.getChunkSource().hasChunk(cx + dx, cz + dz))
                        return false;
            return true;
        }, LAND_TIMEOUT_TICKS);
        world.getConnection().waitForChunksRender(false, 2400);
        context.waitTicks(10);
    }

    private static int open(MinecraftServer minecraft, Vec3 round)
    {
        return KnittingWalls.openNear(VoidPalatine.level(minecraft), round, 20).size();
    }

    /** Takes a block as a pick does. */
    private static void dig(TestServerContext server, BlockPos pos)
    {
        server.runOnServer(minecraft -> expect(player(minecraft).gameMode.destroyBlock(pos), "The wall should give at " + pos));
    }

    private static void halls(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server)
    {
        server.runCommand("execute as @a run voidheart palatine keeper handmaiden");
        land(context, world);
        var home = ask(server, Handmaiden::home);
        double off = server.computeOnServer(minecraft -> player(minecraft).position().distanceTo(home.middle()));
        expect(home.isWall() && off < 16, "One should be in the wall its post says, it is in " + home + " " + off + " off");
        System.out.println("Handmaiden posted in " + home);
        // It may have gone to its wall by itself on the way here, and is sent only from its stone
        waitFor(context, server, TEND_TICKS + 120, "Nothing should keep it from its wall", minecraft -> one(minecraft).phase() == Phase.TEND || one(minecraft).goTend());
        waitForPhase(context, server, 80, Phase.TEND);
        context.waitTicks(40);
        var tended = ask(server, Handmaiden::seat);
        shootFrom(context, server, "halls-tend", tended.place(3, 0, 15), tended.place(0, 1, 0));

        // One block taken, and mended once they have left off
        server.runCommand("gamemode survival @a");
        server.runCommand("effect give @a minecraft:resistance 600 3 true");
        var feet = home.place(0, -HandmaidenSeat.HIGH - 0.5, 4);
        server.runCommand("execute in " + VoidPalatine.WORLD_KEY.identifier() + " run tp @a " + aimedPose(feet.x, feet.y, feet.z, home.middle().x, feet.y + 1.5, home.middle().z));
        waitForPhase(context, server, TEND_TICKS + 40, Phase.STONE);
        var low = home.block().below(2);
        dig(server, low);
        context.waitTicks(5);
        expect(ask(server, handmaiden -> handmaiden.getTarget() == null), "One block taken should not rouse it");
        waitForPhase(context, server, LEFT_TICKS + 120, Phase.MEND);
        context.waitTicks(KNIT_FROM - 4);
        var seat = ask(server, Handmaiden::seat);
        System.out.println("Handmaiden mends " + low + " from " + seat);
        shootFrom(context, server, "halls-mend", seat.place(-3, 0, 14), seat.place(0, 0, 2));
        waitFor(context, server, KNIT_EVERY * 2 + 4, "It should shut the hole", minecraft -> open(minecraft, home.middle()) == 0);
        waitForPhase(context, server, MEND_MOST + 60, Phase.STONE);

        // Several, and it comes for them
        server.runOnServer(GameTestKit::heal);
        for (int n = 0; n < ROUSED_AT; n++)
        {
            dig(server, low.relative(home.face().getClockWise(), n - 1));
            context.waitTicks(8);
        }
        expect(ask(server, handmaiden -> handmaiden.getTarget() != null), "Blocks enough taken should rouse it");
        waitForPhase(context, server, 200, Phase.HOLD);
        int left = server.computeOnServer(minecraft -> open(minecraft, home.middle()));
        context.waitTicks(PRESS_TICKS * 2 + 5);
        var held = ask(server, Handmaiden::seat);
        shootFrom(context, server, "halls-hold", held.place(8, 1, 11), held.place(0, -0.5, 1));
        int since = server.computeOnServer(minecraft -> open(minecraft, home.middle()));
        expect(since < left, "The wall should shut as they are pressed to it, " + since + " open of " + left);
        waitForPhase(context, server, HOLD_TICKS + 20, Phase.SINK);
        waitForPhase(context, server, 200, Phase.MEND, Phase.REACH);
        System.out.println("Handmaiden follows its hold with " + phase(server));
        server.runCommand("gamemode creative @a");
        server.runCommand("effect clear @a");
    }
}
