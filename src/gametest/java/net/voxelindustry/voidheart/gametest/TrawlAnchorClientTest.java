package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.armillary.ArmillaryConnections;
import net.voxelindustry.voidheart.common.content.armillary.ArmillaryLayout;
import net.voxelindustry.voidheart.common.content.armillary.ArmillaryTile;
import net.voxelindustry.voidheart.common.content.research.Discoveries;
import net.voxelindustry.voidheart.common.content.research.Discovery;
import net.voxelindustry.voidheart.common.content.research.DiscoveryPlaces;
import net.voxelindustry.voidheart.common.content.trawler.AnchorDefence;
import net.voxelindustry.voidheart.common.content.trawler.TrawlAnchorEntity;
import net.voxelindustry.voidheart.common.content.trawler.TrawlAnchorItem;
import net.voxelindustry.voidheart.common.content.trawler.TrawlBalance;
import net.voxelindustry.voidheart.common.content.trawler.TrawlerContent;
import net.voxelindustry.voidheart.common.content.trawler.TrawlerCrownTile;
import net.voxelindustry.voidheart.common.content.trawler.TrawlerLayout;
import net.voxelindustry.voidheart.common.energy.creative.CreativeEnergyContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonAddress;
import net.voxelindustry.voidheart.common.world.dungeon.VoidDungeons;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Locale;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A Trawl Anchor carried into a bubble its trawler's armillary holds: its needle turns to the site and it refuses to be set elsewhere; set there, it holds
 * the connection still, draws a wave that goes for it, loses ribs to blows and grows them back in a lull, breaks after its ribs and six hits more, and,
 * set again and charged, climbs its filament to the roof and locks.
 */
public class TrawlAnchorClientTest implements FabricClientGameTest
{
    private static final BlockPos CORE  = new BlockPos(0, FLAT_FEET, 0);
    private static final BlockPos CROWN = TrawlerLayout.crownOver(CORE);
    private static final String DUNGEONS = "voidheart:dungeons";

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var saved = context.computeOnClient(minecraft -> new ClientSettings(minecraft.options.getCameraType(), minecraft.gui.hud.isHidden()));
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

                server.runOnServer(TrawlAnchorClientTest::buildTrawler);
                waitFor(context, server, 200, "the trawler should form over its armillary", minecraft -> crown(minecraft).isFormed());
                server.runOnServer(minecraft ->
                {
                    armillary(minecraft).setOwner(player(minecraft).getUUID());
                    crown(minecraft).setItem(TrawlerCrownTile.ANCHOR, crown(minecraft).newAnchor());
                });
                server.runCommand("execute as @p at @p run voidheart trawler charge 5");
                server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, crown(minecraft).removeItemNoUpdate(TrawlerCrownTile.ANCHOR)));

                server.runCommand("execute as @p at @p run voidheart trawler dive 1 cathedral");
                waitFor(context, server, 200, "the dive should take the player into the bubble", minecraft -> address(minecraft) != null);
                world.getConnection().waitForChunksRender();

                checkNeedleAndRefusal(context, server);
                checkSetting(context, server);
                checkLook(context, server);
                checkWave(context, server);
                checkRegrowth(context, server);
                checkBreaking(context, server);
                checkStale(context, server);
                checkCharging(context, server);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static void buildTrawler(MinecraftServer minecraft)
    {
        var level = minecraft.overworld();
        level.setBlockAndUpdate(CORE.below(3), CreativeEnergyContent.CREATIVE_VOID_WELL.defaultBlockState());
        level.setBlockAndUpdate(CORE, VoidHeartBlocks.ARMILLARY_CORE.defaultBlockState());
        for (var part : ArmillaryLayout.base(CORE))
            level.setBlockAndUpdate(part.pos(), part.block().defaultBlockState());
        for (var part : TrawlerLayout.parts())
        {
            var block = part.kind() == TrawlerLayout.Kind.COLLAR ? TrawlerContent.TRAWL_COLLAR : TrawlerContent.TRAWL_RIB;
            level.setBlockAndUpdate(CROWN.offset(part.offset()), block.defaultBlockState());
        }
        level.setBlockAndUpdate(CROWN, TrawlerContent.TRAWLER_CROWN.defaultBlockState());
    }

    private static ArmillaryTile armillary(MinecraftServer minecraft)
    {
        return (ArmillaryTile) minecraft.overworld().getBlockEntity(CORE);
    }

    private static TrawlerCrownTile crown(MinecraftServer minecraft)
    {
        return (TrawlerCrownTile) minecraft.overworld().getBlockEntity(CROWN);
    }

    private static @Nullable DungeonAddress address(MinecraftServer minecraft)
    {
        var player = player(minecraft);
        return player.level().dimension() == VoidDungeons.WORLD_KEY ? DungeonAddress.at(player.getBlockX(), player.getBlockZ()) : null;
    }

    private static BlockPos site(MinecraftServer minecraft)
    {
        return TrawlAnchorItem.siteOf(VoidDungeons.level(minecraft), address(minecraft));
    }

    private static List<TrawlAnchorEntity> anchors(MinecraftServer minecraft)
    {
        return VoidDungeons.level(minecraft).getEntitiesOfClass(TrawlAnchorEntity.class, new AABB(site(minecraft)).inflate(8));
    }

    private static @Nullable TrawlAnchorEntity anchor(MinecraftServer minecraft)
    {
        var anchors = anchors(minecraft);
        return anchors.isEmpty() ? null : anchors.getFirst();
    }

    private static void aimIn(ClientGameTestContext context, TestServerContext server, double feetX, double feetY, double feetZ, double x, double y, double z)
    {
        server.runCommand("execute in " + DUNGEONS + " run tp @a " + aimedPose(feetX, feetY, feetZ, x, y, z));
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
        });
        context.waitTicks(3);
    }

    /** Frames the site from the south and a little above, the ribs and anchor in the middle and the roof in view. */
    private static void aimAtSite(ClientGameTestContext context, TestServerContext server, double dx, double dz)
    {
        var site = server.computeOnServer(TrawlAnchorClientTest::site);
        aimIn(context, server, site.getX() + 0.5 + dx, site.getY() + 0.6, site.getZ() + 0.5 + dz, site.getX() + 0.5, site.getY() + 1.3, site.getZ() + 0.5);
    }

    /** Stands the player there looking at the top of that block, and right clicks it once the crosshair finds it. */
    private static void clickTop(ClientGameTestContext context, TestServerContext server, Vec3 feet, BlockPos block)
    {
        server.runCommand("execute in " + DUNGEONS + " run tp @a " + aimedPose(feet.x, feet.y, feet.z, block.getX() + 0.5, block.getY() + 1, block.getZ() + 0.5));
        waitForClient(context, 20, "the crosshair should find the top of " + block.toShortString(), minecraft ->
                minecraft.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(block)
                && hit.getDirection() == Direction.UP);
        rightClick(context);
    }

    /**
     * Inside the bubble the needle keeps to the site, and set down at the entry, far from it, the anchor refuses with a line.
     */
    private static void checkNeedleAndRefusal(ClientGameTestContext context, TestServerContext server)
    {
        waitFor(context, server, 40, "the anchor's needle should take the site as its target", minecraft ->
        {
            var tracker = player(minecraft).getMainHandItem().get(DataComponents.LODESTONE_TRACKER);
            return tracker != null && tracker.target().isPresent() && tracker.target().get().pos().equals(site(minecraft));
        });
        waitForClient(context, 40, "the client's anchor should carry the needle's target",
                minecraft -> minecraft.player.getMainHandItem().has(DataComponents.LODESTONE_TRACKER));
        context.waitTicks(2);
        context.takeScreenshot("trawl-anchor-needle");

        waitFor(context, server, 40, "the player should stand at the entry", minecraft -> player(minecraft).onGround());
        // The bubble is remembered on a settle tick after entering, and that line would take the overlay from the refusal's
        waitFor(context, server, 40, "the bubble should be remembered before the anchor is set down", minecraft -> DiscoveryPlaces.at(player(minecraft)).stream()
                .allMatch(place -> Discoveries.of(minecraft.registryAccess(), Discovery.Kind.VISIT, place)
                        .map(discovery -> knowledge(minecraft).getDiscovered().contains(discovery.getKey())).orElse(true)));
        var feet = server.computeOnServer(minecraft -> player(minecraft).position());
        clickTop(context, server, feet, BlockPos.containing(feet.x, feet.y - 0.01, feet.z));
        waitForClient(context, 40, "an anchor set far from its site should refuse",
                minecraft -> overlay(minecraft).equals(Component.translatable("voidheart.trawl_anchor.elsewhere").getString()));
        expect(server.computeOnServer(minecraft -> anchors(minecraft).isEmpty()), "a refused anchor should not be set");
    }

    /** At the site it sets, takes the item and holds the connection still. */
    private static void checkSetting(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("execute as @p at @p run voidheart trawler site");
        // In creative a used item stays in hand
        server.runCommand("gamemode survival @a");
        context.waitTicks(10);
        var site = server.computeOnServer(TrawlAnchorClientTest::site);
        clickTop(context, server, Vec3.atBottomCenterOf(site), site.below().east());
        waitFor(context, server, 20, "the anchor should be set at its site", minecraft -> anchor(minecraft) != null);
        server.runCommand("gamemode creative @a");
        server.runOnServer(minecraft ->
        {
            var anchor = anchor(minecraft);
            expect(anchor.blockPosition().equals(site(minecraft)), "the anchor should stand in the site's block, stands at " + anchor.blockPosition().toShortString());
            expect(anchor.rings() == TrawlBalance.MAX_DEPTH, "the set anchor should keep its five rings, has " + anchor.rings());
            expect(player(minecraft).getMainHandItem().isEmpty(), "setting the anchor should take it from the hand");
            expect(ArmillaryConnections.get(minecraft).isHeld(address(minecraft)), "a set anchor should hold its connection");
        });
        long before = server.computeOnServer(minecraft -> ArmillaryConnections.get(minecraft).get(address(minecraft)).decayAt() - ArmillaryConnections.now(minecraft));
        context.waitTicks(40);
        long after = server.computeOnServer(minecraft -> ArmillaryConnections.get(minecraft).get(address(minecraft)).decayAt() - ArmillaryConnections.now(minecraft));
        expect(Math.abs(after - before) <= 1, "a held connection should not decay, it went from " + before + " to " + after + " ticks left");
    }

    /** Whole ribs over the anchor, from two sides. */
    private static void checkLook(ClientGameTestContext context, TestServerContext server)
    {
        hideGui(context, true);
        aimAtSite(context, server, 3.2, 3.2);
        context.takeScreenshot("trawl-anchor-set");
        aimAtSite(context, server, -3.5, -3);
        context.takeScreenshot("trawl-anchor-set-side");
        hideGui(context, false);
    }

    /** A wave takes shape out of the way and goes for the anchor, cracking a rib. */
    private static void checkWave(ClientGameTestContext context, TestServerContext server)
    {
        aimAtSite(context, server, 3.2, 3.2);
        server.runCommand("execute as @p at @p run voidheart trawler wave");
        waitFor(context, server, 200, "the wave should take shape and go for the anchor", minecraft -> waveMobs(minecraft).size() >= TrawlBalance.WAVE_SIZE);
        server.runOnServer(minecraft ->
        {
            var anchor = anchor(minecraft);
            for (var mob : waveMobs(minecraft))
            {
                expect(mob.getTarget() == anchor, mob.getType().toShortString() + " should go for the anchor");
                double distance = Math.sqrt(mob.distanceToSqr(anchor));
                expect(distance >= 3, mob.getType().toShortString() + " took shape " + String.format(Locale.ROOT, "%.1f", distance) + " blocks from the anchor");
            }
        });
        waitFor(context, server, 900, () -> "the wave should reach the anchor and crack a rib", minecraft -> anchor(minecraft).ribs() != AnchorDefence.ALL_RIBS);
        server.runOnServer(minecraft ->
        {
            var anchor = anchor(minecraft);
            for (var mob : waveMobs(minecraft))
            {
                double across = Math.hypot(mob.getX() - anchor.getX(), mob.getZ() - anchor.getZ());
                expect(across >= 1.2, mob.getType().toShortString() + " walked into the cage, " + String.format(Locale.ROOT, "%.2f", across) + " from the anchor");
            }
        });
        hideGui(context, true);
        context.takeScreenshot("trawl-anchor-wave");
        hideGui(context, false);
        server.runOnServer(minecraft -> waveMobs(minecraft).forEach(mob -> mob.discard()));
    }

    private static List<Mob> waveMobs(MinecraftServer minecraft)
    {
        return VoidDungeons.level(minecraft).getEntitiesOfClass(Mob.class, new AABB(site(minecraft)).inflate(64),
                mob -> !(mob instanceof TrawlAnchorEntity) && mob.isAlive() && mob.getTarget() instanceof TrawlAnchorEntity);
    }

    /** Blows crack ribs into flakes; left alone, they grow back from the floor and stand whole. */
    private static void checkRegrowth(ClientGameTestContext context, TestServerContext server)
    {
        aimAtSite(context, server, 3.2, 3.2);
        hideGui(context, true);
        server.runCommand("execute as @p at @p run voidheart trawler strike");
        context.waitTicks(2);
        server.runCommand("execute as @p at @p run voidheart trawler strike");
        context.waitTicks(3);
        context.takeScreenshot("trawl-anchor-cracked");
        expect(server.computeOnServer(minecraft -> Integer.bitCount(anchor(minecraft).ribs())) <= AnchorDefence.RIBS - 2, "two blows should crack two ribs");
        context.waitTicks(TrawlBalance.RIB_LULL_TICKS / 2);
        context.takeScreenshot("trawl-anchor-regrowing");
        waitFor(context, server, TrawlBalance.RIB_LULL_TICKS, "broken ribs should stand whole again after a lull", minecraft -> anchor(minecraft).ribs() == AnchorDefence.ALL_RIBS);
        hideGui(context, false);
    }

    /** Past its six ribs, six more blows break the anchor: it is lost and lets go of the connection. */
    private static void checkBreaking(ClientGameTestContext context, TestServerContext server)
    {
        for (int blow = 0; blow < AnchorDefence.RIBS + TrawlBalance.ANCHOR_HITS - 1; blow++)
            server.runCommand("execute as @p at @p run voidheart trawler strike");
        expect(server.computeOnServer(minecraft -> anchor(minecraft) != null), "the anchor should stand until the last of its ribs and six hits");
        server.runCommand("execute as @p at @p run voidheart trawler strike");
        waitFor(context, server, 20, "the anchor should break after its ribs and six hits", minecraft -> anchor(minecraft) == null);
        waitForClient(context, 40, "the bubble should say the anchor is lost",
                minecraft -> overlay(minecraft).equals(Component.translatable("voidheart.trawl_anchor.lost").getString()));
        expect(server.computeOnServer(minecraft -> !ArmillaryConnections.get(minecraft).isHeld(address(minecraft))), "a lost anchor should let go of the connection");
    }

    /** A set anchor is dead and shatters once its crown, unloaded far away, makes another or is broken. */
    private static void checkStale(ClientGameTestContext context, TestServerContext server)
    {
        holdNewAnchor(server);
        server.runCommand("execute as @p at @p run voidheart trawler set");
        waitFor(context, server, 20, "the command should set the crown's anchor", minecraft -> anchor(minecraft) != null);
        context.waitTicks(5);
        expect(server.computeOnServer(minecraft -> anchor(minecraft) != null), "the crown's last anchor should stay set");
        holdNewAnchor(server);
        waitFor(context, server, 20, "an anchor its crown made another after should shatter", minecraft -> anchor(minecraft) == null);
        waitForClient(context, 40, "the bubble should say the trawler no longer answers to it",
                minecraft -> overlay(minecraft).equals(Component.translatable("voidheart.trawl_anchor.dead").getString()));

        server.runCommand("execute as @p at @p run voidheart trawler set");
        waitFor(context, server, 20, "the command should set the crown's newer anchor", minecraft -> anchor(minecraft) != null);
        server.runOnServer(minecraft -> minecraft.overworld().removeBlock(CROWN, false));
        waitFor(context, server, 20, "an anchor whose crown was broken should shatter", minecraft -> anchor(minecraft) == null);
    }

    private static void holdNewAnchor(TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var made = crown(minecraft).newAnchor();
            made.set(TrawlerContent.ANCHOR_CHARGE, made.get(TrawlerContent.ANCHOR_CHARGE).charged(TrawlBalance.MAX_CONTRAVOID));
            player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, made);
        });
    }

    /** Set again and charged, its filament climbs toward the roof, reaches it full, and the anchor locks. */
    private static void checkCharging(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY));
        server.runCommand("execute as @p at @p run voidheart trawler set");
        waitFor(context, server, 20, "the command should set a new anchor", minecraft -> anchor(minecraft) != null);
        hideGui(context, true);
        aimAtSite(context, server, 3.9, 3.9);
        server.runCommand("execute as @p at @p run voidheart trawler skip 50");
        context.waitTicks(5);
        context.takeScreenshot("trawl-anchor-half");
        server.runCommand("execute as @p at @p run voidheart trawler skip 99");
        waitFor(context, server, TrawlBalance.setChargeTicks(1) / 50, "a full charge should lock the anchor", minecraft -> anchor(minecraft).isLocked());
        context.waitTicks(5);
        context.takeScreenshot("trawl-anchor-locked");
        hideGui(context, false);
        server.runOnServer(minecraft -> waveMobs(minecraft).forEach(mob -> mob.discard()));
    }
}
