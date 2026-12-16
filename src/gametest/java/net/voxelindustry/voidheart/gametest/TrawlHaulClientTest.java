package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.armillary.ArmillaryConnections;
import net.voxelindustry.voidheart.common.content.armillary.ArmillaryLayout;
import net.voxelindustry.voidheart.common.content.armillary.ArmillaryTile;
import net.voxelindustry.voidheart.common.content.trawler.AnchorSite;
import net.voxelindustry.voidheart.common.content.trawler.HaulTear;
import net.voxelindustry.voidheart.common.content.trawler.TrawlAnchorEntity;
import net.voxelindustry.voidheart.common.content.trawler.TrawlAnchorItem;
import net.voxelindustry.voidheart.common.content.trawler.TrawlBalance;
import net.voxelindustry.voidheart.common.content.trawler.TrawlHauls;
import net.voxelindustry.voidheart.common.content.trawler.TrawlerContent;
import net.voxelindustry.voidheart.common.content.trawler.TrawlerCrownTile;
import net.voxelindustry.voidheart.common.content.trawler.TrawlerLayout;
import net.voxelindustry.voidheart.common.energy.creative.CreativeEnergyContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonAddress;
import net.voxelindustry.voidheart.common.world.dungeon.VoidDungeons;
import org.jspecify.annotations.Nullable;

import java.util.List;
import net.voxelindustry.voidheart.common.content.glebe.GlebeContent;
import net.voxelindustry.voidheart.common.content.glebe.ScionItem;
import net.voxelindustry.voidheart.common.content.glebe.Locus;
import net.voxelindustry.voidheart.common.content.glebe.Allele;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A locked Trawl Anchor hauls its bubble home: the grapple drops through the roof and bites, the bubble tears from the anchor's room outward, seaming
 * and winding away block by block while the entry stands, one left inside at the end is torn away with their things going to the hold, and the
 * bubble comes apart in the trawler's rings as a globe whose harvest fills the hold.
 */
public class TrawlHaulClientTest implements FabricClientGameTest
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
                server.runCommand("gamerule spawn_radius 0");
                server.runCommand("difficulty peaceful");
                server.runCommand("gamemode creative @a");
                context.waitTicks(20);
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));

                server.runOnServer(TrawlHaulClientTest::buildTrawler);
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
                var address = server.computeOnServer(TrawlHaulClientTest::address);
                var entry = server.computeOnServer(minecraft -> player(minecraft).position());

                checkGrapple(context, server, address);
                checkTear(context, server, address);
                checkDeath(context, server, address, entry);
                checkHarvest(context, server);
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

    private static BlockPos site(MinecraftServer minecraft, DungeonAddress address)
    {
        return TrawlAnchorItem.siteOf(VoidDungeons.level(minecraft), address);
    }

    private static @Nullable TrawlAnchorEntity anchor(MinecraftServer minecraft, DungeonAddress address)
    {
        List<TrawlAnchorEntity> anchors = VoidDungeons.level(minecraft).getEntitiesOfClass(TrawlAnchorEntity.class,
                new AABB(site(minecraft, address)).inflate(8));
        return anchors.isEmpty() ? null : anchors.getFirst();
    }

    private static BlockPos rift(MinecraftServer minecraft, DungeonAddress address)
    {
        int[] rift = VoidDungeons.plan(VoidDungeons.level(minecraft).getSeed(), address).returnRift();
        return address.origin().offset(rift[0], rift[1], rift[2]);
    }

    private static TrawlHauls.@Nullable Haul haul(MinecraftServer minecraft, DungeonAddress address)
    {
        return TrawlHauls.get(minecraft).haul(address);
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

    /** Frames the site from a little off it, looking at a point that high over the anchor. */
    private static void aimAtSite(ClientGameTestContext context, TestServerContext server, DungeonAddress address, double dx, double dz, double lookUp)
    {
        var site = server.computeOnServer(minecraft -> site(minecraft, address));
        aimIn(context, server, site.getX() + 0.5 + dx, site.getY() + 0.6, site.getZ() + 0.5 + dz, site.getX() + 0.5, site.getY() + lookUp, site.getZ() + 0.5);
    }

    /**
     * Set and charged, the anchor locks and calls the grapple: it drops through the roof on its braid, closes on the ribs and bites, and the haul
     * begins with the connection held no more.
     */
    private static void checkGrapple(ClientGameTestContext context, TestServerContext server, DungeonAddress address)
    {
        server.runCommand("execute as @p at @p run voidheart trawler set");
        waitFor(context, server, 20, "the command should set an anchor", minecraft -> anchor(minecraft, address) != null);
        server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY));
        hideGui(context, true);
        aimAtSite(context, server, address, 4.5, 4.5, 2.6);
        server.runCommand("execute as @p at @p run voidheart trawler skip 99");
        waitFor(context, server, TrawlBalance.setChargeTicks(1) / 50, "a full charge should lock the anchor", minecraft -> anchor(minecraft, address).isLocked());
        waitFor(context, server, 20, "locking should call the grapple", minecraft -> haul(minecraft, address) != null);

        long lockedAt = server.computeOnServer(minecraft -> haul(minecraft, address).since());
        waitUntil(context, server, lockedAt + TrawlBalance.GRAPPLE_DELAY_TICKS + TrawlBalance.GRAPPLE_DROP_TICKS / 2);
        context.takeScreenshot("trawl-haul-grapple-dropping");
        waitUntil(context, server, lockedAt + TrawlBalance.GRAPPLE_DELAY_TICKS + TrawlBalance.GRAPPLE_DROP_TICKS + 2);
        context.takeScreenshot("trawl-haul-grapple-closing");
        waitFor(context, server, 40, "the grapple should bite and the haul begin", minecraft -> haul(minecraft, address).phase() == TrawlHauls.Phase.HAUL);
        context.waitTicks(5);
        context.takeScreenshot("trawl-haul-grapple-bitten");
        aimAtSite(context, server, address, -4.5, -3.5, 3.5);
        context.takeScreenshot("trawl-haul-grapple-side");
        hideGui(context, false);

        server.runOnServer(minecraft ->
        {
            var site = site(minecraft, address);
            var level = VoidDungeons.level(minecraft);
            var roof = TrawlHauls.shaftTop(address);
            int open = 0;
            for (int y = site.getY() + 3; y <= roof; y++)
                open += level.getBlockState(new BlockPos(site.getX(), y, site.getZ())).isAir() ? 1 : 0;
            expect(open == roof - site.getY() - 2, "the grapple's shaft should be open from the ribs to the roof, " + open + " of " + (roof - site.getY() - 2) + " blocks are");
            expect(!ArmillaryConnections.get(minecraft).isHeld(address), "a hauled bubble's connection should no longer be held");
            expect(ArmillaryConnections.get(minecraft).isHauled(address), "the bubble should be hauled");
        });
    }

    /** The floor under the anchor seams, then winds away in threads, while the entry where the player came in stands. */
    private static void checkTear(ClientGameTestContext context, TestServerContext server, DungeonAddress address)
    {
        var floor = server.computeOnServer(minecraft -> site(minecraft, address).below().east(2));
        var local = floor.subtract(address.origin());
        int removal = server.computeOnServer(minecraft ->
        {
            var plan = VoidDungeons.plan(VoidDungeons.level(minecraft).getSeed(), address);
            return HaulTear.of(plan, AnchorSite.of(plan)).removalAt(local.getX(), local.getY(), local.getZ());
        });
        expect(removal != HaulTear.STANDS, "the floor by the anchor should tear");
        long since = server.computeOnServer(minecraft -> haul(minecraft, address).since());

        hideGui(context, true);
        aimIn(context, server, floor.getX() + 4.5, floor.getY() + 2.6, floor.getZ() + 4.5, floor.getX() + 0.5, floor.getY() + 0.5, floor.getZ() + 0.5);
        waitUntil(context, server, since + removal - TrawlBalance.SEAM_TICKS / 2);
        context.takeScreenshot("trawl-haul-seam");
        waitUntil(context, server, since + removal + 4);
        context.takeScreenshot("trawl-haul-unwinding");
        waitUntil(context, server, since + removal + 18);
        context.takeScreenshot("trawl-haul-threads");
        waitFor(context, server, TrawlBalance.THREAD_TICKS, "the floor by the anchor should be gone",
                minecraft -> VoidDungeons.level(minecraft).getBlockState(floor).isAir());
        context.waitTicks(40);
        context.takeScreenshot("trawl-haul-torn");
        hideGui(context, false);
    }

    /**
     * Still inside as the haul ends, a survival player is torn away; their things go to the trawler's hold with the harvest, and the bubble's
     * connection closes.
     */
    private static void checkDeath(ClientGameTestContext context, TestServerContext server, DungeonAddress address, Vec3 entry)
    {
        // The entry stands to the end, so the player waits there on solid floor
        server.runCommand("execute in " + DUNGEONS + " run tp @a " + entry.x + " " + entry.y + " " + entry.z);
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.getInventory().clearContent();
            player.getInventory().add(new ItemStack(Items.DIAMOND, 7));
        });
        server.runCommand("gamemode survival @a");
        context.waitTicks(5);
        server.runCommand("execute as @p at @p run voidheart trawler haul 99");
        long end = server.computeOnServer(minecraft -> ArmillaryConnections.get(minecraft).get(address).decayAt());
        waitUntil(context, server, end - 1);
        server.runOnServer(minecraft ->
        {
            long now = ArmillaryConnections.now(minecraft);
            expect(now == end - 1 && ArmillaryConnections.get(minecraft).get(address) != null,
                    "the test should stand on the haul's last tick, " + (end - now) + " ticks before its end, with the bubble still open");
            var level = VoidDungeons.level(minecraft);
            expect(!level.getBlockState(BlockPos.containing(entry).below()).isAir(), "the entry's floor should still stand on the haul's last tick");
            expect(level.getBlockState(rift(minecraft, address)).is(VoidHeartBlocks.ARMILLARY_RIFT), "the return rift should still stand on the haul's last tick");
            expect(player(minecraft).isAlive() && address.equals(address(minecraft)), "the player should still be inside, alive, on the haul's last tick");
        });
        waitFor(context, server, 100, "the haul's end should tear the player away", minecraft -> player(minecraft).isDeadOrDying());
        waitFor(context, server, 40, "the harvest should come to the trawler with the player's things", minecraft ->
        {
            var harvest = TrawlHauls.get(minecraft).harvestAt(GlobalPos.of(Level.OVERWORLD, CROWN));
            return harvest != null && harvest.spoils().stream().anyMatch(stack -> stack.is(Items.DIAMOND) && stack.getCount() == 7);
        });
        expect(server.computeOnServer(minecraft -> ArmillaryConnections.get(minecraft).get(address) == null), "the haul's end should close the connection");
        waitForClient(context, 40, "the client should show the death screen", minecraft -> minecraft.gui.screen() instanceof DeathScreen);
        context.waitTicks(5);
        context.takeScreenshot("trawl-haul-death");
        context.runOnClient(minecraft -> minecraft.player.respawn());
        waitFor(context, server, 100, "the player should respawn in the overworld",
                minecraft -> player(minecraft).isAlive() && player(minecraft).level().dimension() == Level.OVERWORLD);
        server.runCommand("gamemode creative @a");
    }

    /** The bubble comes apart in the rings as a globe of its colour, shedding threads, and its harvest lands in the hold. */
    private static void checkHarvest(ClientGameTestContext context, TestServerContext server)
    {
        hideGui(context, true);
        double globeY = CORE.getY() + 2.5;
        // From the south, between two legs
        aimFrom(context, server, CORE.getX() + 0.5, CORE.getY() + 1, CORE.getZ() + 6.5, CORE.getX() + 0.5, globeY, CORE.getZ() + 0.5, 20);
        waitForClient(context, 60, "the crown should show the globe", minecraft ->
                minecraft.level.getBlockEntity(CROWN) instanceof TrawlerCrownTile crown && crown.globeTheme() >= 0);
        context.takeScreenshot("trawl-harvest-globe");
        aimFrom(context, server, CORE.getX() + 4.5, CORE.getY() + 3, CORE.getZ() + 0.5, CORE.getX() + 0.5, globeY + 1, CORE.getZ() + 0.5, 20);
        context.takeScreenshot("trawl-harvest-threads");

        server.runCommand("execute as @p at @p run voidheart trawler harvest finish");
        waitFor(context, server, 60, "the harvest should end", minecraft -> TrawlHauls.get(minecraft).harvestAt(GlobalPos.of(Level.OVERWORLD, CROWN)) == null);
        server.runOnServer(minecraft ->
        {
            var crown = crown(minecraft);
            int threads = 0, diamonds = 0, kernels = 0;
            for (int slot = 0; slot < TrawlerCrownTile.HOLD_SLOTS; slot++)
            {
                var stack = crown.getItem(slot);
                if (stack.is(TrawlerContent.WORLD_THREAD))
                    threads += stack.getCount();
                if (stack.is(TrawlerContent.WORLD_KERNEL))
                    kernels += stack.getCount();
                if (stack.is(Items.DIAMOND))
                    diamonds += stack.getCount();
            }
            expect(threads > 0, "the hold should take the harvest's world threads");
            expect(kernels == 1, "the harvest should give one world kernel, the hold has " + kernels);
            expect(diamonds == 7, "the hold should take the torn player's diamonds, has " + diamonds);
            expect(!crown.isAnchorOut(), "the hauled anchor should be spent, no longer out");
        });
        context.waitTicks(5);
        context.takeScreenshot("trawl-harvest-done");
        hideGui(context, false);

        // A forest bubble's harvest now and then holds a scion of its Snare Roots
        boolean scion = false;
        for (int harvest = 0; harvest < 16 && !scion; harvest++)
        {
            server.runOnServer(minecraft ->
            {
                for (int slot = 0; slot < TrawlerCrownTile.HOLD_SLOTS; slot++)
                    crown(minecraft).setItem(slot, net.minecraft.world.item.ItemStack.EMPTY);
            });
            server.runCommand("execute as @p at @p run voidheart trawler harvest 2 forest");
            server.runCommand("execute as @p at @p run voidheart trawler harvest finish");
            waitFor(context, server, 60, "the forest harvest should end", minecraft -> TrawlHauls.get(minecraft).harvestAt(GlobalPos.of(Level.OVERWORLD, CROWN)) == null);
            scion = server.computeOnServer(minecraft ->
            {
                for (int slot = 0; slot < TrawlerCrownTile.HOLD_SLOTS; slot++)
                {
                    var stack = crown(minecraft).getItem(slot);
                    if (stack.is(GlebeContent.SCION))
                    {
                        var genome = ScionItem.genome(stack);
                        expect(genome.expressed(Locus.HABIT) == Allele.ROOT,
                                "the forest harvest's scion isn't a Snare Root's: " + genome);
                        return true;
                    }
                }
                return false;
            });
        }
        expect(scion, "no forest harvest held a scion in 16");
    }

    private static void waitUntil(ClientGameTestContext context, TestServerContext server, long tick)
    {
        long now = server.computeOnServer(ArmillaryConnections::now);
        if (tick > now)
            context.waitTicks((int) (tick - now));
    }
}
