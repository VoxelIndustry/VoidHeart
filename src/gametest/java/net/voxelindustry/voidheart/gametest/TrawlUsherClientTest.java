package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.mob.Wraith;
import net.voxelindustry.voidheart.common.content.trawler.visitation.Usher;
import net.voxelindustry.voidheart.common.content.trawler.visitation.UsherSeating;
import net.voxelindustry.voidheart.common.content.trawler.visitation.UsherSeats;
import net.voxelindustry.voidheart.common.content.trawler.visitation.Visitation;
import net.voxelindustry.voidheart.common.content.trawler.visitation.VisitationBalance;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonAddress;
import net.voxelindustry.voidheart.common.world.dungeon.VoidDungeons;
import org.jspecify.annotations.Nullable;

import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;
import static net.voxelindustry.voidheart.gametest.TrawlVisitKit.*;

/**
 * The dark's visitation at an anchor set in a rime bubble: it comes with the wave nearest half the charge, its Usher and wraiths for one defender, with
 * the power's line; it offers a survival player a seat, and standing still they are seated, held where they stand, untouchable, the anchor no longer
 * charging for them, until the seat runs out; stepping out of the ring refuses it; a blow on the Usher frees whoever it seated; and slain, the player who
 * fought it gets an Epiphany.
 */
public class TrawlUsherClientTest implements FabricClientGameTest
{
    /** Where the Usher is held for its looks and its offers, east across the stage from where the player stands. */
    private static final int USHER_OFF = 6;

    private static @Nullable DungeonAddress bubble;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var saved = saveClient(context);
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            try
            {
                world.getConnection().waitForChunksRender();
                freezeTime(server, "noon");
                server.runCommand("gamerule show_advancement_messages false");
                server.runCommand("difficulty normal");
                server.runCommand("gamemode creative @a");
                context.waitTicks(20);
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));

                bubble = setAnchorIn(context, world, "rime");
                expect(Visitation.of(bubble.theme()) == Visitation.DARK, "a rime bubble should draw the dark");

                checkTiming(context, server);
                checkLook(context, server);
                checkSeat(context, server);
                checkRefusal(context, server);
                checkFreeing(context, server);
                checkSlaying(context, server);
            }
            finally
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                restoreClient(context, server, saved);
            }
        }
    }

    private static List<Usher> ushers(MinecraftServer minecraft)
    {
        return VoidDungeons.level(minecraft).getEntitiesOfClass(Usher.class, new AABB(site(minecraft, bubble)).inflate(96), Mob::isAlive);
    }

    private static Usher usher(MinecraftServer minecraft)
    {
        return ushers(minecraft).getFirst();
    }

    private static @Nullable Usher clientUsher(Minecraft minecraft)
    {
        var ushers = minecraft.level.getEntitiesOfClass(Usher.class, minecraft.player.getBoundingBox().inflate(96));
        return ushers.isEmpty() ? null : ushers.getFirst();
    }

    /**
     * Keeps the test to the Usher alone: every other mob sent away, and the charge held back short of the next wave, which would bring more.
     */
    private static void quiet(TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var usher = ushers(minecraft).isEmpty() ? null : usher(minecraft);
            for (var mob : waveMobs(minecraft, bubble))
            {
                if (mob != usher)
                    mob.discard();
            }
            anchor(minecraft, bubble).skipTo(Visitation.arrivesAt(Visitation.wave(1)) + 5);
        });
    }

    /** Before its wave none comes; with it, the line, the Usher and its wraiths, the anchor knowing its head. */
    private static void checkTiming(ClientGameTestContext context, TestServerContext server)
    {
        skipToVisitation(context, server, bubble);
        expect(server.computeOnServer(minecraft -> ushers(minecraft).isEmpty()), "no usher should come before its wave");
        waitForClient(context, 120, "the power's line should show as its visitation comes",
                minecraft -> overlay(minecraft).equals(Component.translatable("voidheart.trawl_anchor.visitation.dark").getString()));
        waitFor(context, server, 400, "the Usher and its wraiths should take shape", minecraft -> ushers(minecraft).size() == 1
                && VoidDungeons.level(minecraft).getEntitiesOfClass(Wraith.class, new AABB(site(minecraft, bubble)).inflate(96), Mob::isAlive).size()
                   >= Visitation.followerCount(1));
        server.runOnServer(minecraft ->
        {
            var anchor = anchor(minecraft, bubble);
            var usher = usher(minecraft);
            expect(usher.getUUID().equals(anchor.visitHead()), "the anchor should know its visitation's head");
            expect(Math.abs(usher.getMaxHealth() - Usher.HEALTH) < 0.01, "a depth 1 Usher should have its plain health, has " + usher.getMaxHealth());
        });
    }

    /** Held still on a cleared stage, from the front and the side. */
    private static void checkLook(ClientGameTestContext context, TestServerContext server)
    {
        quiet(server);
        server.runOnServer(minecraft ->
        {
            clearStage(minecraft, bubble, VoidHeartBlocks.VOIDSTONE_POLISHED.defaultBlockState());
            var stage = stage(minecraft, bubble);
            var usher = usher(minecraft);
            usher.setNoAi(true);
            usher.snapTo(stage.getX() + 0.5, stage.getY(), stage.getZ() + 0.5, 180, 0);
            usher.setYHeadRot(180);
            usher.setYBodyRot(180);
        });
        // A mob held still is only sent where it went now and then
        context.waitTicks(20);
        hideGui(context, true);
        aimAtStage(context, server, bubble, 0, 1.2, -5.5, 1.7);
        context.takeScreenshot("trawl-visitation-usher-front");
        aimAtStage(context, server, bubble, 5.5, 1.2, 0, 1.7);
        context.takeScreenshot("trawl-visitation-usher-side");
        hideGui(context, false);
        server.runOnServer(minecraft -> usher(minecraft).setNoAi(false));
    }

    /** The player's feet at a spot on the stage, standing and in survival. */
    private static void standOnStage(ClientGameTestContext context, TestServerContext server, double dx, double lookDx, double lookY)
    {
        var stage = server.computeOnServer(minecraft -> stage(minecraft, bubble));
        double x = stage.getX() + 0.5;
        double y = stage.getY();
        double z = stage.getZ() + 0.5;
        server.runCommand("execute in " + DUNGEONS + " run tp @a " + aimedPose(x + dx, y, z, x + lookDx, y + lookY, z + 0.01));
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.getAbilities().flying = false;
            player.onUpdateAbilities();
            player.setHealth(player.getMaxHealth());
        });
        context.waitTicks(3);
    }

    /** Sets the Usher back across the stage from the player, near enough to offer and far enough not to strike. */
    private static void placeUsher(TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var stage = stage(minecraft, bubble);
            usher(minecraft).snapTo(stage.getX() + 0.5 + USHER_OFF, stage.getY(), stage.getZ() + 0.5, 90, 0);
        });
    }

    private static boolean seated(MinecraftServer minecraft)
    {
        return UsherSeats.isSeated(player(minecraft));
    }

    /**
     * Standing still, the player is offered a seat and seated: held where they stand however they press to walk, nothing hurting them, the anchor no
     * longer charging with nobody else near, until the seat runs out and they walk again.
     */
    private static void checkSeat(ClientGameTestContext context, TestServerContext server)
    {
        quiet(server);
        server.runCommand("gamemode survival @a");
        placeUsher(server);
        standOnStage(context, server, 0, 2.5, 0);
        waitFor(context, server, UsherSeating.INTERVAL + 60, "the Usher should offer the player a seat", minecraft -> usher(minecraft).offeredId() == player(minecraft).getId());
        waitForClient(context, 20, "the client should see the seat offered", minecraft ->
        {
            var usher = clientUsher(minecraft);
            return usher != null && usher.offerAge >= 0;
        });
        hideGui(context, true);
        context.waitTicks(UsherSeating.WINDUP / 2 - 2);
        context.takeScreenshot("trawl-visitation-usher-offer");
        hideGui(context, false);

        waitFor(context, server, UsherSeating.WINDUP + 10, "the player standing in the ring should be seated", TrawlUsherClientTest::seated);
        waitForClient(context, 20, "the player's own client should know they are seated", minecraft -> UsherSeats.isSeated(minecraft.player));

        var before = server.computeOnServer(minecraft -> player(minecraft).position());
        int charge = server.computeOnServer(minecraft -> anchor(minecraft, bubble).charge());
        context.getInput().holdKey(options -> options.keyUp);
        context.waitTicks(15);
        context.getInput().releaseKey(options -> options.keyUp);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            expect(player.position().distanceTo(before) < 0.05, "a seated player should be held where they sat, moved " + player.position().distanceTo(before));
            expect(anchor(minecraft, bubble).charge() == charge, "the anchor should not charge for a seated player alone, from " + charge + " to "
                                                                 + anchor(minecraft, bubble).charge());
            float health = player.getHealth();
            var usher = usher(minecraft);
            player.hurtServer(VoidDungeons.level(minecraft), usher.damageSources().mobAttack(usher), 6);
            expect(player.getHealth() == health, "nothing should hurt a seated player");
            expect(!usher.canAttack(player), "no creature should take a seated player for its prey");
        });

        hideGui(context, true);
        context.takeScreenshot("trawl-visitation-usher-seated-inside");
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        context.waitTicks(2);
        context.takeScreenshot("trawl-visitation-usher-seated-outside");
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
        hideGui(context, false);

        waitFor(context, server, UsherSeating.seatTicks(1) + 20, "the seat should run out", minecraft -> !seated(minecraft));
        context.waitTicks(5);
        var risen = server.computeOnServer(minecraft -> player(minecraft).position());
        context.getInput().holdKey(options -> options.keyUp);
        context.waitTicks(10);
        context.getInput().releaseKey(options -> options.keyUp);
        context.waitTicks(3);
        server.runOnServer(minecraft -> expect(player(minecraft).position().distanceTo(risen) > 0.5, "a player whose seat ran out should walk again"));
    }

    /** Stepping out of the ring as it closes refuses the seat. */
    private static void checkRefusal(ClientGameTestContext context, TestServerContext server)
    {
        quiet(server);
        placeUsher(server);
        standOnStage(context, server, 0, 0, 0);
        waitFor(context, server, UsherSeating.INTERVAL + 60, "the Usher should offer the player another seat", minecraft -> usher(minecraft).offeredId() == player(minecraft).getId());
        standOnStage(context, server, -3, -3, 0);
        waitFor(context, server, 10, "stepping out of the ring should refuse the seat", minecraft -> usher(minecraft).offeredId() < 0);
        context.waitTicks(UsherSeating.WINDUP);
        expect(!server.computeOnServer(TrawlUsherClientTest::seated), "a refused seat should hold nobody");
    }

    /** A blow on the Usher frees whoever it seated. */
    private static void checkFreeing(ClientGameTestContext context, TestServerContext server)
    {
        quiet(server);
        placeUsher(server);
        standOnStage(context, server, 0, 0, 0);
        waitFor(context, server, UsherSeating.RETRY + UsherSeating.WINDUP + 60, "the Usher should seat the player again", TrawlUsherClientTest::seated);
        server.runOnServer(minecraft ->
        {
            var usher = usher(minecraft);
            usher.damageCooldownTime = 0;
            usher.hurtServer(VoidDungeons.level(minecraft), usher.damageSources().playerAttack(player(minecraft)), 1);
            expect(!seated(minecraft), "a blow on the Usher should free whoever it seated");
        });
        waitForClient(context, 20, "the freed player's own client should let them go", minecraft -> !UsherSeats.isSeated(minecraft.player));
        server.runCommand("gamemode creative @a");
        server.runOnServer(minecraft -> player(minecraft).setHealth(player(minecraft).getMaxHealth()));
    }

    /** Slain by the player, the anchor is visited and the player is given an Epiphany. */
    private static void checkSlaying(ClientGameTestContext context, TestServerContext server)
    {
        int before = server.computeOnServer(minecraft -> player(minecraft).getInventory().countItem(VoidHeartItems.EPIPHANY));
        server.runOnServer(minecraft ->
        {
            var usher = usher(minecraft);
            usher.damageCooldownTime = 0;
            usher.hurtServer(VoidDungeons.level(minecraft), usher.damageSources().playerAttack(player(minecraft)), Float.MAX_VALUE);
        });
        waitFor(context, server, 40, "the Usher should fall", minecraft -> ushers(minecraft).isEmpty());
        server.runOnServer(minecraft ->
        {
            var anchor = anchor(minecraft, bubble);
            expect(anchor.visited(), "the anchor should know its visitation's head was slain");
            int now = player(minecraft).getInventory().countItem(VoidHeartItems.EPIPHANY);
            expect(now == before + VisitationBalance.EPIPHANIES, "the player who fought it should get an Epiphany, has " + now + " from " + before);
            waveMobs(minecraft, bubble).forEach(Mob::discard);
        });
    }
}
