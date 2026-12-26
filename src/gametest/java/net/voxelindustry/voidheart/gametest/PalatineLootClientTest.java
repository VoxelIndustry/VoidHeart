package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.palatine.ReliquaryClient;
import net.voxelindustry.voidheart.client.palatine.SocketWakeClient;
import net.voxelindustry.voidheart.client.render.palatine.ReliquaryRender;
import net.voxelindustry.voidheart.client.screen.ReliquaryScreen;
import net.voxelindustry.voidheart.common.content.palatine.PalatineContent;
import net.voxelindustry.voidheart.common.content.palatine.footman.Footman;
import net.voxelindustry.voidheart.common.content.palatine.footman.FootmanContent;
import net.voxelindustry.voidheart.common.content.palatine.keeper.KeeperContent;
import net.voxelindustry.voidheart.common.content.palatine.keeper.Pallbearer;
import net.voxelindustry.voidheart.common.content.palatine.reliquary.Reliquaries;
import net.voxelindustry.voidheart.common.content.palatine.reliquary.ReliquaryState;
import net.voxelindustry.voidheart.common.content.palatine.shard.Splinters;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.content.research.VoidGrafts;
import net.voxelindustry.voidheart.common.curse.CorruptionBalance;
import net.voxelindustry.voidheart.common.curse.VoidExposure;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.world.palatine.NodePos;
import net.voxelindustry.voidheart.common.world.palatine.Palatine;
import net.voxelindustry.voidheart.common.world.palatine.PalatinePlans;
import net.voxelindustry.voidheart.common.world.palatine.VoidPalatine;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * What the palatine halls give, in a real client. The halls count as the void, corruption climbing in them. A reliquary's case is dark to whoever has no shard;
 * a shard used on it is spent and stays in its socket, its case holding out three things, of which one is given once; a company of Footmen comes to its bay.
 * A fallen shard leaves each player three splinters, a keeper near turning on them for it.
 */
public class PalatineLootClientTest implements FabricClientGameTest
{
    private static final int SHOT_WIDTH = 1280, SHOT_HEIGHT = 720;
    static final int VIEW_CHUNKS = 8;
    private static final int LAND_TIMEOUT_TICKS = 12_000, LAND_CHUNKS = 4;
    private static final int COMPANY = 5;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            server.runCommand("difficulty normal");
            server.runCommand("gamerule keep_inventory true");
            server.runCommand("gamemode creative @a");
            var saved = saveClient(context);
            int view = context.computeOnClient(minecraft -> minecraft.options.renderDistance().get());
            try
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                setView(context, VIEW_CHUNKS);
                hideGui(context, true);
                reliquary(context, world, server);
                splinters(context, world, server);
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
        context.takeScreenshot(TestScreenshotOptions.of("palatine-loot-" + name).withSize(SHOT_WIDTH, SHOT_HEIGHT));
    }

    /** A screen as it lies on the window, whose size the game's interface keeps to. */
    private static void shootScreen(ClientGameTestContext context, String name)
    {
        context.takeScreenshot("palatine-loot-" + name);
    }

    static void setView(ClientGameTestContext context, int chunks)
    {
        context.runOnClient(minecraft ->
        {
            minecraft.options.renderDistance().set(chunks);
            minecraft.options.broadcastOptions();
        });
    }

    static ServerLevel halls(MinecraftServer minecraft)
    {
        return VoidPalatine.level(minecraft);
    }

    static void waitForLand(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server)
    {
        context.waitTicks(20);
        waitFor(context, server, LAND_TIMEOUT_TICKS, "The halls round the player should generate", minecraft ->
        {
            var player = player(minecraft);
            for (int x = -LAND_CHUNKS; x <= LAND_CHUNKS; x++)
                for (int z = -LAND_CHUNKS; z <= LAND_CHUNKS; z++)
                    if (player.level() != halls(minecraft) || !halls(minecraft).hasChunk(player.chunkPosition().x() + x, player.chunkPosition().z() + z))
                        return false;
            return true;
        });
        world.getConnection().waitForChunksRender(false, 2400);
        context.waitTicks(10);
    }

    /** Stands the player with their eyes on a place in the halls, and lets the client catch up. */
    static void aim(ClientGameTestContext context, TestServerContext server, Vec3 feet, Vec3 at)
    {
        server.runCommand("execute in voidheart:palatine run tp @a " + aimedPose(feet.x, feet.y, feet.z, at.x, at.y, at.z));
        context.waitTicks(5);
    }

    private static List<Footman> footmen(MinecraftServer minecraft)
    {
        return halls(minecraft).getEntities(FootmanContent.FOOTMAN, Footman::isAlive).stream().map(footman -> (Footman) footman).toList();
    }

    private static void reliquary(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server)
    {
        server.runCommand("execute as @a run voidheart palatine reliquary");
        waitForLand(context, world, server);
        var site = server.computeOnServer(minecraft ->
        {
            var player = player(minecraft);
            var ahead = player.getDirection();
            var found = Reliquaries.siteAt(halls(minecraft), player.blockPosition().relative(ahead, 3).above());
            expect(found != null, "The case before the player should be a reliquary's");
            expect(VoidGrafts.isVoid(halls(minecraft).dimension()), "The halls should count as the void");
            expect(VoidExposure.depthAt(player) == CorruptionBalance.PALATINE, "Corruption should climb in the halls, the depth is " + VoidExposure.depthAt(player));
            return found;
        });
        var out = new Vec3(site.dx(), 0, site.dz());
        var middle = new Vec3(site.x() + 0.5, site.y() + 1, site.z() + 0.5);
        var stand = new Vec3(site.x() + 0.5, site.y() - 1, site.z() + 0.5).add(out.scale(2.6));

        // A company at some other place of the cells near, away from the bay
        server.runOnServer(minecraft ->
        {
            footmen(minecraft).forEach(Footman::discard);
            var level = halls(minecraft);
            long key = Palatine.key(level.getSeed());
            var places = new ArrayList<Vec3>();
            for (var spot : PalatinePlans.get(key, NodePos.containing(site.x(), site.z())).spots)
            {
                var at = new Vec3(spot.x() + 0.5, spot.y(), spot.z() + 0.5);
                if (at.distanceTo(middle) > 30 && at.distanceTo(middle) < 90 && level.isLoaded(BlockPos.containing(at)))
                    places.add(at);
            }
            expect(!places.isEmpty(), "There should be somewhere for a company to stand");
            var post = places.stream().min(Comparator.comparingDouble(at -> at.distanceTo(middle))).orElseThrow();
            for (int n = 0; n < COMPANY; n++)
            {
                var footman = FootmanContent.FOOTMAN.create(level, EntitySpawnReason.COMMAND);
                footman.snapTo(post.x, post.y, post.z, 0, 0);
                footman.setPost(BlockPos.containing(post), 0);
                level.addFreshEntity(footman);
            }
            System.out.println("A company stands " + post.distanceTo(middle) + " from the case");
        });

        // Without a shard it is dark
        server.runCommand("clear @a");
        aim(context, server, stand, middle);
        rightClick(context);
        expectClient(context, "Without a shard no choice should open", minecraft -> minecraft.gui.screen() == null);
        expect(!overlay(context).isEmpty(), "It should say its socket is empty");
        shoot(context, "reliquary-dark");

        server.runCommand("gamemode survival @a");
        server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(VoidHeartItems.WARP_SHARD, 2)));
        context.waitTicks(5);
        rightClick(context);
        context.waitFor(minecraft -> minecraft.gui.screen() instanceof ReliquaryScreen, 60);
        context.waitTicks(10);
        shootScreen(context, "reliquary-offer");
        int gifts = context.computeOnClient(minecraft -> ((ReliquaryScreen) minecraft.gui.screen()).gifts().size());
        long blueprints = context.computeOnClient(minecraft -> ((ReliquaryScreen) minecraft.gui.screen()).gifts().stream().filter(gift -> gift.design().isPresent()).count());
        expect(gifts == 3 && blueprints == 2, "It should hold out two blueprints and a bundle, holds out " + gifts + ", " + blueprints + " blueprints");
        expect(server.computeOnServer(minecraft -> player(minecraft).getMainHandItem().getCount()) == 1, "One shard should be spent");

        // Left, it waits, its shard set and lit
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(20);
        server.runCommand("clear @a");
        context.waitTicks(20);
        expectClient(context, "Its shard should stay set in its socket", minecraft -> ReliquaryClient.lit().size() == 1 && ReliquaryClient.lit().getFirst().holds().size() == 3);
        expectClient(context, "Its socket should stay lit", minecraft -> SocketWakeClient.brightest() > 0.9);
        expect(context.computeOnClient(minecraft -> ReliquaryRender.drawn()) == 4, "The shard and the three things should be drawn, drew " + context.computeOnClient(minecraft -> ReliquaryRender.drawn()));
        shoot(context, "reliquary-lit");
        aim(context, server, stand.add(out.scale(3.4)).add(site.dz() * 1.6, 0, site.dx() * 1.6), middle.add(0, 0.6, 0));
        shoot(context, "reliquary-lit-far");

        // Whoever watched comes
        var mouth = middle.add(out.scale(13));
        server.runCommand("gamemode creative @a");
        waitFor(context, server, 200, () -> "The company should come to the bay, it is at " + server.computeOnServer(minecraft -> footmen(minecraft).stream().map(Footman::position).toList()),
                minecraft -> footmen(minecraft).stream().filter(footman -> footman.position().distanceTo(mouth) < 12).count() == COMPANY);
        aim(context, server, stand, mouth);
        shoot(context, "reliquary-footmen");
        server.runOnServer(minecraft -> footmen(minecraft).forEach(Footman::discard));
        server.runCommand("gamemode survival @a");

        // The bundle, by the keyboard, taken once
        aim(context, server, stand, middle);
        rightClick(context);
        context.waitFor(minecraft -> minecraft.gui.screen() instanceof ReliquaryScreen, 60);
        var bundle = context.computeOnClient(minecraft -> ((ReliquaryScreen) minecraft.gui.screen()).gifts().get(2).items().stream().map(ItemStack::copy).toList());
        expect(!bundle.isEmpty(), "The bundle should hold something");
        context.getInput().pressKey(InputConstants.KEY_3);
        context.waitTicks(2);
        shootScreen(context, "reliquary-picked");
        context.getInput().pressKey(InputConstants.KEY_RETURN);
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            for (var stack : bundle)
                expect(player(minecraft).getInventory().countItem(stack.getItem()) >= stack.getCount(), "The player should be given what was shown, " + stack);
            expect(ReliquaryState.get(halls(minecraft)).of(player(minecraft).getUUID()).getFirst().taken(), "The reliquary should remember it");
        });
        server.runCommand("clear @a");
        server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(VoidHeartItems.WARP_SHARD)));
        context.waitTicks(5);
        rightClick(context);
        expectClient(context, "It should hold nothing out again", minecraft -> minecraft.gui.screen() == null);
        expect(server.computeOnServer(minecraft -> player(minecraft).getMainHandItem().getCount()) == 1, "Nor should it take another shard");
        shoot(context, "reliquary-taken");

        // Forgotten and opened again, a blueprint this time
        server.runCommand("clear @a");
        server.runCommand("execute as @a at @s run voidheart palatine reliquary forget");
        server.runCommand("execute as @a at @s run voidheart palatine reliquary open");
        context.waitFor(minecraft -> minecraft.gui.screen() instanceof ReliquaryScreen, 60);
        var blueprint = context.computeOnClient(minecraft -> ((ReliquaryScreen) minecraft.gui.screen()).gifts().getFirst().design().orElseThrow().blueprint());
        context.getInput().pressKey(InputConstants.KEY_1);
        context.getInput().pressKey(InputConstants.KEY_RETURN);
        context.waitTicks(5);
        expect(server.computeOnServer(minecraft -> Knowledge.of(minecraft, player(minecraft).getUUID()).knowsBlueprint(blueprint)), "The player should know " + blueprint);
        server.runCommand("gamemode creative @a");
    }

    private static void splinters(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server)
    {
        server.runCommand("execute as @a run voidheart palatine shard");
        waitForLand(context, world, server);
        server.runCommand("clear @a");
        server.runCommand("execute as @a at @s run voidheart palatine keeper pallbearer spawn");
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            var level = halls(minecraft);
            var keepers = level.getEntities(KeeperContent.PALLBEARER, keeper -> keeper.distanceTo(player) < Splinters.FELT);
            expect(!keepers.isEmpty() && keepers.stream().allMatch(keeper -> ((Pallbearer) keeper).isCalm()), "A calm keeper should stand near");
            player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.NETHERITE_PICKAXE));
            var crystal = new ArrayList<BlockPos>();
            for (var pos : BlockPos.betweenClosed(player.blockPosition().offset(-60, -30, -60), player.blockPosition().offset(60, 30, 60)))
            {
                if (crystal.size() < Splinters.EACH + 2 && level.isLoaded(pos) && level.getBlockState(pos).is(PalatineContent.SHARD))
                    crystal.add(pos.immutable());
            }
            expect(crystal.size() == Splinters.EACH + 2, "The fallen shard should be near, found " + crystal.size() + " blocks of it");
            for (var pos : crystal)
                expect(player.gameMode.destroyBlock(pos), "The crystal should break at " + pos);
            var box = new net.minecraft.world.phys.AABB(crystal.getFirst()).inflate(24);
            int left = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, box, item -> item.getItem().is(VoidHeartItems.WARP_SHARD)).stream().mapToInt(item -> item.getItem().getCount()).sum();
            expect(left == Splinters.EACH, "It should leave each player " + Splinters.EACH + " splinters, left " + left);
            expect(keepers.stream().noneMatch(keeper -> ((Pallbearer) keeper).isCalm()), "The keeper should turn on whoever took them");
            keepers.forEach(net.minecraft.world.entity.Entity::discard);
        });
    }
}
