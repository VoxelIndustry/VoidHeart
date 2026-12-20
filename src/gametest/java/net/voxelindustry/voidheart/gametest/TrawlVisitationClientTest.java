package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.sanctum.LesserShoggoth;
import net.voxelindustry.voidheart.common.content.trawler.AnchorDefence;
import net.voxelindustry.voidheart.common.content.trawler.TrawlBalance;
import net.voxelindustry.voidheart.common.content.trawler.TrawlHauls;
import net.voxelindustry.voidheart.common.content.trawler.visitation.Glutton;
import net.voxelindustry.voidheart.common.content.trawler.visitation.Visitation;
import net.voxelindustry.voidheart.common.content.trawler.visitation.VisitationBalance;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonAddress;
import net.voxelindustry.voidheart.common.world.dungeon.VoidDungeons;
import org.jspecify.annotations.Nullable;

import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;
import static net.voxelindustry.voidheart.gametest.TrawlVisitKit.*;

/**
 * The flesh's visitation at an anchor set in a forest bubble: it comes with the wave nearest half the charge and no sooner, its Glutton and three
 * shoggoths for one defender, all going for the anchor, with the power's line; the Glutton tears a rib off and swallows it, swelling, and the rib stays
 * down through a lull; slain by a player, it gives them an Epiphany, the ribs stand again, and the haul the anchor calls carries the richer harvest.
 */
public class TrawlVisitationClientTest implements FabricClientGameTest
{
    // The bubble dived into, kept once the player is in it, since the player's own place moves with the camera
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

                bubble = setAnchorIn(context, world, "forest");
                expect(Visitation.of(bubble.theme()) == Visitation.FLESH, "a forest bubble should draw the flesh");

                checkTiming(context, server);
                checkLook(context, server);
                checkGorging(context, server);
                checkSlaying(context, server);
                checkHarvest(context, server);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static List<Glutton> gluttons(MinecraftServer minecraft)
    {
        return VoidDungeons.level(minecraft).getEntitiesOfClass(Glutton.class, new AABB(site(minecraft, bubble)).inflate(96), Mob::isAlive);
    }

    private static List<LesserShoggoth> shoggoths(MinecraftServer minecraft)
    {
        return VoidDungeons.level(minecraft).getEntitiesOfClass(LesserShoggoth.class, new AABB(site(minecraft, bubble)).inflate(96), Mob::isAlive);
    }

    /**
     * The waves before the one nearest half the charge bring only the bubble's own; that one brings the Glutton and its shoggoths too, all going for
     * the anchor, with the power's line over the hotbar.
     */
    private static void checkTiming(ClientGameTestContext context, TestServerContext server)
    {
        skipToVisitation(context, server, bubble);
        expect(server.computeOnServer(minecraft -> gluttons(minecraft).isEmpty()), "no glutton should come before its wave");

        waitForClient(context, 120, "the power's line should show as its visitation comes",
                minecraft -> overlay(minecraft).equals(Component.translatable("voidheart.trawl_anchor.visitation.flesh").getString()));
        waitFor(context, server, 400, "the Glutton and its followers should take shape",
                minecraft -> gluttons(minecraft).size() == 1 && shoggoths(minecraft).size() >= Visitation.followerCount(1));
        server.runOnServer(minecraft ->
        {
            var anchor = anchor(minecraft, bubble);
            var glutton = gluttons(minecraft).getFirst();
            expect(glutton.getTarget() == anchor, "the Glutton should go for the anchor");
            expect(glutton.getUUID().equals(anchor.visitHead()), "the anchor should know its visitation's head");
            expect(Math.abs(glutton.getMaxHealth() - Glutton.HEALTH) < 0.01, "a depth 1 Glutton should have its plain health, has " + glutton.getMaxHealth());
            expect(shoggoths(minecraft).size() == Visitation.followerCount(1), "one defender should bring " + Visitation.followerCount(1)
                    + " shoggoths, came " + shoggoths(minecraft).size());
            for (var shoggoth : shoggoths(minecraft))
                expect(shoggoth.getTarget() == anchor, "a shoggoth should go for the anchor");
        });
    }

    /** Holds the Glutton still in the middle of the stage, facing north toward where the camera stands. */
    private static void showOnStage(MinecraftServer minecraft)
    {
        var glutton = gluttons(minecraft).getFirst();
        var stage = stage(minecraft, bubble);
        glutton.setNoAi(true);
        glutton.snapTo(stage.getX() + 0.5, stage.getY(), stage.getZ() + 0.5, 180, 0);
        glutton.setYBodyRot(180);
        glutton.setYHeadRot(180);
    }

    /** The Glutton, gullet shut and gaping, from the front and side. */
    private static void checkLook(ClientGameTestContext context, TestServerContext server)
    {
        // Everything else out of the way, and the Glutton held still where the camera can see it
        server.runOnServer(minecraft ->
        {
            for (var mob : waveMobs(minecraft, bubble))
            {
                if (!(mob instanceof Glutton))
                    mob.discard();
            }
            clearStage(minecraft, bubble, Blocks.MOSS_BLOCK.defaultBlockState());
            showOnStage(minecraft);
        });
        // A mob held still is only sent where it went now and then
        context.waitTicks(20);
        hideGui(context, true);
        aimAtStage(context, server, bubble, 0, 1.6, -5, 1.3);
        context.takeScreenshot("trawl-visitation-glutton-front");
        aimAtStage(context, server, bubble, 5, 1.6, 0, 1.3);
        context.takeScreenshot("trawl-visitation-glutton-side");
        aimAtStage(context, server, bubble, 3, 2, -3.5, 1.3);
        server.runOnServer(minecraft -> VoidDungeons.level(minecraft).broadcastEntityEvent(gluttons(minecraft).getFirst(), Glutton.EVENT_BITE));
        context.waitTicks(Glutton.BITE_WINDUP - 2);
        context.takeScreenshot("trawl-visitation-glutton-bite");
        hideGui(context, false);
        // Back by the anchor and let go, the rest of the waves out of its way, so it reaches the ribs before they bring the anchor down
        server.runOnServer(minecraft ->
        {
            waveMobs(minecraft, bubble).stream().filter(mob -> !(mob instanceof Glutton)).forEach(Mob::discard);
            var glutton = gluttons(minecraft).getFirst();
            var site = site(minecraft, bubble);
            glutton.snapTo(site.getX() + 0.5, site.getY(), site.getZ() + 5.5, 180, 0);
            glutton.setNoAi(false);
        });
        standAtSite(context, server, bubble);
    }

    /** It tears a rib off and swallows it: it swells, and the rib stays down through a lull that grows any other back. */
    private static void checkGorging(ClientGameTestContext context, TestServerContext server)
    {
        waitFor(context, server, 1200, "the Glutton should reach the anchor and swallow a rib",
                minecraft -> anchor(minecraft, bubble).eatenRibs() != 0 && gluttons(minecraft).getFirst().gorged() > 0);
        server.runOnServer(minecraft ->
        {
            var glutton = gluttons(minecraft).getFirst();
            expect(glutton.getScale() > 1.01F, "a gorged Glutton should swell, scale " + glutton.getScale());
            expect(glutton.isChewing(), "it should stand chewing the rib down");
            // Held still on the stage so the lull runs out and nothing else is eaten meanwhile
            showOnStage(minecraft);
        });
        context.waitTicks(20);
        hideGui(context, true);
        aimAtStage(context, server, bubble, 3, 2, -3.5, 1.3);
        context.takeScreenshot("trawl-visitation-gorged");
        hideGui(context, false);
        // Off the anchor's range, so it neither charges nor calls another wave through the lull, the rest of this one gone
        server.runOnServer(minecraft -> waveMobs(minecraft, bubble).stream().filter(mob -> !(mob instanceof Glutton)).forEach(Mob::discard));
        var site = server.computeOnServer(minecraft -> site(minecraft, bubble));
        aimIn(context, server, site.getX() + 0.5, site.getY() + 3, site.getZ() + TrawlBalance.SET_PLAYER_RANGE + 6, site.getX() + 0.5, site.getY(), site.getZ() + 0.5);
        int eaten = server.computeOnServer(minecraft -> anchor(minecraft, bubble).eatenRibs());
        context.waitTicks(TrawlBalance.RIB_LULL_TICKS + 20);
        server.runOnServer(minecraft ->
        {
            var anchor = anchor(minecraft, bubble);
            expect(anchor.eatenRibs() == eaten, "the swallowed ribs should stay swallowed");
            expect((anchor.ribs() & eaten) == 0, "a swallowed rib should stay down through a lull");
            expect((anchor.ribs() | eaten) == AnchorDefence.ALL_RIBS, "the other ribs should grow back in the lull");
        });
    }

    /** Slain by the player, it gives them an Epiphany and retches its ribs up whole. */
    private static void checkSlaying(ClientGameTestContext context, TestServerContext server)
    {
        int before = server.computeOnServer(minecraft -> player(minecraft).getInventory().countItem(VoidHeartItems.EPIPHANY));
        server.runOnServer(minecraft ->
        {
            var glutton = gluttons(minecraft).getFirst();
            var player = player(minecraft);
            glutton.hurtServer(VoidDungeons.level(minecraft), glutton.damageSources().playerAttack(player), Float.MAX_VALUE);
        });
        waitFor(context, server, 40, "the Glutton should fall", minecraft -> gluttons(minecraft).isEmpty());
        server.runOnServer(minecraft ->
        {
            var anchor = anchor(minecraft, bubble);
            expect(anchor.visited(), "the anchor should know its visitation's head was slain");
            expect(anchor.visitHead() == null, "the anchor should let go of a fallen head");
            expect(anchor.eatenRibs() == 0 && anchor.ribs() == AnchorDefence.ALL_RIBS, "the swallowed ribs should stand again at once");
            int now = player(minecraft).getInventory().countItem(VoidHeartItems.EPIPHANY);
            expect(now == before + VisitationBalance.EPIPHANIES, "the player who fought it should get an Epiphany, has " + now + " from " + before);
        });
    }

    /** Charged full, the anchor calls a haul that keeps the visitation's fall for its harvest. */
    private static void checkHarvest(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft -> waveMobs(minecraft, bubble).forEach(Mob::discard));
        standAtSite(context, server, bubble);
        server.runCommand("execute as @p at @p run voidheart trawler skip 99");
        waitFor(context, server, TrawlBalance.setChargeTicks(1) / 50, "a full charge should lock the anchor", minecraft -> anchor(minecraft, bubble).isLocked());
        server.runOnServer(minecraft ->
        {
            var haul = TrawlHauls.get(minecraft).haul(bubble);
            expect(haul != null, "the locked anchor should call a haul");
            expect(haul.visited(), "the haul should carry the slain head for its harvest");
            var plain = TrawlHauls.yieldOf(bubble, false).stream().mapToInt(stack -> stack.getCount()).sum();
            var richer = TrawlHauls.yieldOf(bubble, true).stream().mapToInt(stack -> stack.getCount()).sum();
            expect(richer > plain, "a visited harvest should give more, " + richer + " against " + plain);
        });
        server.runOnServer(minecraft -> waveMobs(minecraft, bubble).forEach(Mob::discard));
    }
}
