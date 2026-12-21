package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.trawler.visitation.Visitation;
import net.voxelindustry.voidheart.common.content.trawler.visitation.VisitationBalance;
import net.voxelindustry.voidheart.common.content.trawler.visitation.Votary;
import net.voxelindustry.voidheart.common.content.trawler.visitation.VotaryUnwinding;
import net.voxelindustry.voidheart.common.invasion.keep.army.KeepTroop;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonAddress;
import net.voxelindustry.voidheart.common.world.dungeon.VoidDungeons;
import org.jspecify.annotations.Nullable;

import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;
import static net.voxelindustry.voidheart.gametest.TrawlVisitKit.*;

/**
 * The veiled visitation at an anchor set in a foundry bubble: it comes with the wave nearest half the charge, its Votary and the keep's troops for one
 * defender, with the power's line; its threads turn the charge back but never past where the visitation came; a blow cuts them a while, and the third
 * veils it round the anchor; its glyphs burst under a player who stays on them; and slain, the player who fought it gets an Epiphany.
 */
public class TrawlVotaryClientTest implements FabricClientGameTest
{
    /** Where the Votary is set for its looks, west of the anchor and facing it, on floor cleared out to the stage. */
    private static final int LOOK_OFF = 9;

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

                bubble = setAnchorIn(context, world, "foundry");
                expect(Visitation.of(bubble.theme()) == Visitation.VEILED, "a foundry bubble should draw the veiled");

                checkTiming(context, server);
                clearWay(context, server);
                checkUnwinding(context, server);
                checkLook(context, server);
                checkCut(context, server);
                checkVeil(context, server);
                checkGlyph(context, server);
                checkSlaying(context, server);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static List<Votary> votaries(MinecraftServer minecraft)
    {
        return VoidDungeons.level(minecraft).getEntitiesOfClass(Votary.class, new AABB(site(minecraft, bubble)).inflate(96), Mob::isAlive);
    }

    private static Votary votary(MinecraftServer minecraft)
    {
        return votaries(minecraft).getFirst();
    }

    private static @Nullable Votary clientVotary(Minecraft minecraft)
    {
        var votaries = minecraft.level.getEntitiesOfClass(Votary.class, minecraft.player.getBoundingBox().inflate(96));
        return votaries.isEmpty() ? null : votaries.getFirst();
    }

    private static int floor()
    {
        return VotaryUnwinding.floor(1);
    }

    /** Before its wave none comes; with it, the line, the Votary and the keep's troops after it, the anchor knowing its head. */
    private static void checkTiming(ClientGameTestContext context, TestServerContext server)
    {
        skipToVisitation(context, server, bubble);
        expect(server.computeOnServer(minecraft -> votaries(minecraft).isEmpty()), "no votary should come before its wave");
        waitForClient(context, 120, "the power's line should show as its visitation comes",
                minecraft -> overlay(minecraft).equals(Component.translatable("voidheart.trawl_anchor.visitation.veiled").getString()));
        waitFor(context, server, 400, "the Votary and its followers should take shape", minecraft -> votaries(minecraft).size() == 1
                && VoidDungeons.level(minecraft).getEntitiesOfClass(KeepTroop.class, new AABB(site(minecraft, bubble)).inflate(96), Mob::isAlive).size()
                   >= Visitation.followerCount(1));
        server.runOnServer(minecraft ->
        {
            var anchor = anchor(minecraft, bubble);
            var votary = votary(minecraft);
            expect(votary.getUUID().equals(anchor.visitHead()), "the anchor should know its visitation's head");
            expect(Math.abs(votary.getMaxHealth() - Votary.HEALTH) < 0.01, "a depth 1 Votary should have its plain health, has " + votary.getMaxHealth());
        });
    }

    /**
     * Sends every other mob away so nothing breaks the anchor while it is unwound, and clears the floor from the stage to the anchor so the Votary's
     * looks are taken with nothing in the way.
     */
    private static void clearWay(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var votary = votary(minecraft);
            for (var mob : waveMobs(minecraft, bubble))
            {
                if (mob != votary)
                    mob.discard();
            }
            var floor = VoidHeartBlocks.VOIDSTONE_POLISHED.defaultBlockState();
            clearStage(minecraft, bubble, floor);
            var level = VoidDungeons.level(minecraft);
            var site = site(minecraft, bubble);
            for (var pos : BlockPos.betweenClosed(site.offset(-9, -1, -7), site.offset(-3, 8, 7)))
                level.setBlock(pos, pos.getY() < site.getY() ? floor : Blocks.AIR.defaultBlockState(), 2);
            votary.snapTo(site.getX() + 0.5 - LOOK_OFF, site.getY(), site.getZ() + 0.5, -90, 0);
        });
        standAtSite(context, server, bubble);
    }

    /** On the ring and in sight, its threads reach the anchor and the charge goes back, though never past where the visitation came. */
    private static void checkUnwinding(ClientGameTestContext context, TestServerContext server)
    {
        waitFor(context, server, 200, "the Votary's threads should reach the anchor", minecraft -> votary(minecraft).unwindingId() == anchor(minecraft, bubble).getId());
        // The visitation came only a little below where the charge stands, so it is first raised to leave something to unwind
        server.runOnServer(minecraft -> anchor(minecraft, bubble).skipTo(floor() + 200));
        int before = server.computeOnServer(minecraft -> anchor(minecraft, bubble).charge());
        waitFor(context, server, 200, () -> "the Votary should turn the anchor's charge back from " + before,
                minecraft -> anchor(minecraft, bubble).charge() < before - 20);

        server.runOnServer(minecraft -> anchor(minecraft, bubble).skipTo(floor() + 10));
        context.waitTicks(40);
        server.runOnServer(minecraft ->
        {
            int charge = anchor(minecraft, bubble).charge();
            expect(charge >= floor(), "the charge should never go back past where the visitation came, " + floor() + ", is " + charge);
            expect(charge < floor() + 10, "the charge should still be held back at the floor, is " + charge);
        });
    }

    /** Held still facing the anchor with its threads out, from the front, the side and back along its threads, then casting and stepping out of its veil. */
    private static void checkLook(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var votary = votary(minecraft);
            var site = site(minecraft, bubble);
            votary.setNoAi(true);
            votary.snapTo(site.getX() + 0.5 - LOOK_OFF, site.getY(), site.getZ() + 0.5, -90, 0);
            votary.setYHeadRot(-90);
            votary.setYBodyRot(-90);
            expect(votary.unwindingId() >= 0, "the Votary should be held with its threads out");
        });
        // A mob held still is only sent where it went now and then
        context.waitTicks(20);
        var site = server.computeOnServer(minecraft -> site(minecraft, bubble));
        double x = site.getX() + 0.5 - LOOK_OFF;
        double y = site.getY();
        double z = site.getZ() + 0.5;
        hideGui(context, true);
        aimIn(context, server, x + 4.5, y + 1.2, z + 1.5, x, y + 1.4, z);
        context.takeScreenshot("trawl-visitation-votary-front");
        aimIn(context, server, x, y + 1, z - 5, x, y + 1.3, z);
        context.takeScreenshot("trawl-visitation-votary-side");
        aimIn(context, server, x + 4, y + 2, z - 7, x + 4, y + 1.2, z);
        context.takeScreenshot("trawl-visitation-votary-threads");
        aimIn(context, server, x - 3.5, y + 1.6, z - 2.5, x + 2, y + 1.3, z);
        context.takeScreenshot("trawl-visitation-votary-back");

        server.runOnServer(minecraft -> VoidDungeons.level(minecraft).broadcastEntityEvent(votary(minecraft), Votary.EVENT_CAST));
        aimIn(context, server, x + 4.5, y + 1.2, z + 1.5, x, y + 1.4, z);
        context.waitTicks(7);
        context.takeScreenshot("trawl-visitation-votary-cast");
        server.runOnServer(minecraft -> VoidDungeons.level(minecraft).broadcastEntityEvent(votary(minecraft), Votary.EVENT_VEIL));
        context.waitTicks(4);
        context.takeScreenshot("trawl-visitation-votary-veil");
        hideGui(context, false);

        server.runOnServer(minecraft -> votary(minecraft).setNoAi(false));
        standAtSite(context, server, bubble);
    }

    /** A blow cuts its threads and the charge climbs again; once the cut has passed they reach the anchor once more. */
    private static void checkCut(ClientGameTestContext context, TestServerContext server)
    {
        waitFor(context, server, 200, "the Votary's threads should be back on the anchor", minecraft -> votary(minecraft).unwindingId() >= 0);
        server.runOnServer(minecraft -> anchor(minecraft, bubble).skipTo(floor()));
        server.runOnServer(minecraft ->
        {
            var votary = votary(minecraft);
            votary.hurtServer(VoidDungeons.level(minecraft), votary.damageSources().playerAttack(player(minecraft)), 1);
            expect(votary.isCut() && votary.unwindingId() < 0, "a blow should cut the Votary's threads");
        });
        waitForClient(context, 20, "the client should see the threads cut", minecraft ->
        {
            var votary = clientVotary(minecraft);
            return votary != null && votary.unwindingId() < 0;
        });
        int cutAt = server.computeOnServer(minecraft -> anchor(minecraft, bubble).charge());
        context.waitTicks(VotaryUnwinding.CUT_TICKS / 2);
        server.runOnServer(minecraft ->
        {
            expect(votary(minecraft).unwindingId() < 0, "the threads should stay cut a while");
            int charge = anchor(minecraft, bubble).charge();
            expect(charge > cutAt, "the charge should climb again while the threads are cut, from " + cutAt + " to " + charge);
        });
        waitFor(context, server, VotaryUnwinding.CUT_TICKS + 100, "the threads should reach the anchor again once the cut has passed",
                minecraft -> votary(minecraft).unwindingId() >= 0);
    }

    /** The third blow veils it: it steps away to another spot on the ring round the anchor. */
    private static void checkVeil(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var votary = votary(minecraft);
            var level = VoidDungeons.level(minecraft);
            var player = player(minecraft);
            votary.damageCooldownTime = 0;
            votary.hurtServer(level, votary.damageSources().playerAttack(player), 1);
            var from = votary.position();
            votary.damageCooldownTime = 0;
            votary.hurtServer(level, votary.damageSources().playerAttack(player), 1);
            var to = votary.position();
            expect(to.distanceTo(from) >= 3, "the third blow should veil the Votary away, moved " + to.distanceTo(from));
            double out = to.subtract(anchor(minecraft, bubble).position()).horizontalDistance();
            expect(out >= VotaryUnwinding.KEEP_MIN - 0.5 && out <= VotaryUnwinding.KEEP_MAX + 0.5, "it should step out of its veil on the ring, " + out + " out");
        });
        waitForClient(context, 20, "the client should see it step out of its veil", minecraft ->
        {
            var votary = clientVotary(minecraft);
            return votary != null && votary.veilAge >= 0;
        });
    }

    /** A survival player in its sight has glyphs laid under them, which burst for the Votary's blow if they stay on them. */
    private static void checkGlyph(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("gamemode survival @a");
        var feet = server.computeOnServer(minecraft ->
        {
            var site = site(minecraft, bubble);
            var votary = votary(minecraft);
            votary.snapTo(site.getX() + 0.5 - LOOK_OFF, site.getY(), site.getZ() + 0.5, -90, 0);
            return site.offset(-4, 0, 1);
        });
        server.runCommand("execute in " + DUNGEONS + " run tp @a " + aimedPose(feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5,
                feet.getX() + 0.5, feet.getY(), feet.getZ() + 2.5));
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.getAbilities().flying = false;
            player.onUpdateAbilities();
            player.setHealth(player.getMaxHealth());
        });
        hideGui(context, true);
        waitForClient(context, 200, "the Votary should cast its glyphs at the player", minecraft ->
        {
            var votary = clientVotary(minecraft);
            return votary != null && votary.castAge >= 0;
        });
        context.waitTicks(VotaryUnwinding.GLYPH_FUSE / 2);
        context.takeScreenshot("trawl-visitation-votary-glyph");
        hideGui(context, false);
        waitFor(context, server, VotaryUnwinding.GLYPH_FUSE + 20, "the glyph should burst under the player who stays on it",
                minecraft -> player(minecraft).getHealth() < player(minecraft).getMaxHealth());
        server.runOnServer(minecraft ->
        {
            var source = player(minecraft).getLastDamageSource();
            expect(source != null && source.getEntity() instanceof Votary, "the burst should be the Votary's, was " + source);
        });
        server.runCommand("gamemode creative @a");
        server.runOnServer(minecraft -> player(minecraft).setHealth(player(minecraft).getMaxHealth()));
    }

    /** Slain by the player, the anchor is visited and the player is given an Epiphany. */
    private static void checkSlaying(ClientGameTestContext context, TestServerContext server)
    {
        int before = server.computeOnServer(minecraft -> player(minecraft).getInventory().countItem(VoidHeartItems.EPIPHANY));
        server.runOnServer(minecraft ->
        {
            var votary = votary(minecraft);
            votary.damageCooldownTime = 0;
            votary.hurtServer(VoidDungeons.level(minecraft), votary.damageSources().playerAttack(player(minecraft)), Float.MAX_VALUE);
        });
        waitFor(context, server, 40, "the Votary should fall", minecraft -> votaries(minecraft).isEmpty());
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
