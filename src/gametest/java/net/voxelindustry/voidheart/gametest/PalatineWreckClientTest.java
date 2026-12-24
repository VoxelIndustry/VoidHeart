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
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.screen.LeafScreen;
import net.voxelindustry.voidheart.common.content.palatine.footman.Footman;
import net.voxelindustry.voidheart.common.content.palatine.footman.FootmanContent;
import net.voxelindustry.voidheart.common.content.palatine.keeper.KeeperContent;
import net.voxelindustry.voidheart.common.content.palatine.wreck.DisruptionFields;
import net.voxelindustry.voidheart.common.content.palatine.wreck.DisruptionPylonTile;
import net.voxelindustry.voidheart.common.content.palatine.wreck.DisruptionSpike;
import net.voxelindustry.voidheart.common.content.palatine.wreck.WreckBodyBlock;
import net.voxelindustry.voidheart.common.content.palatine.wreck.WreckContent;
import net.voxelindustry.voidheart.common.content.palatine.wreck.WreckState;
import net.voxelindustry.voidheart.common.curse.Corruption;
import net.voxelindustry.voidheart.common.curse.VoidExposure;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.world.daedalus.WallKnit;
import net.voxelindustry.voidheart.common.world.palatine.NodePos;
import net.voxelindustry.voidheart.common.world.palatine.Palatine;
import net.voxelindustry.voidheart.common.world.palatine.PalatineBlocks;
import net.voxelindustry.voidheart.common.world.palatine.PalatinePlans;
import net.voxelindustry.voidheart.common.world.palatine.WreckBlocks;
import net.voxelindustry.voidheart.common.world.palatine.WreckSite;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;
import static net.voxelindustry.voidheart.gametest.PalatineLootClientTest.*;

/**
 * The machines' wrecks in the halls themselves, in a real client. Everything the plan keeps of a site stands in the world; inside its pylons' fields
 * corruption doesn't climb, the walls don't knit and no servant of the halls comes; its pylons wound down it is mended, every block as the halls first had it;
 * and a stand's giant holds its order and what was sent along with it, given once. A thrown spike holds Footmen off.
 */
public class PalatineWreckClientTest implements FabricClientGameTest
{
    private static final int SHOT_WIDTH = 1280, SHOT_HEIGHT = 720;
    private static final int VIEW = 7, WIDE_VIEW = 12;
    private static final int MEND_TICKS = 4000;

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
                hideGui(context, true);
                spike(context, server);
                setView(context, VIEW);
                skirmish(context, world, server);
                stand(context, world, server);
                walker(context, world, server);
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
        context.takeScreenshot(TestScreenshotOptions.of("palatine-wreck-" + name).withSize(SHOT_WIDTH, SHOT_HEIGHT));
    }

    private static void go(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server, String where)
    {
        server.runCommand("gamemode creative @a");
        server.runCommand("execute as @a run voidheart palatine wreck " + where);
        waitForLand(context, world, server);
        shoot(context, where.replace(' ', '-'));
    }

    /** The site whose fields the player stands in. */
    private static WreckSite site(MinecraftServer minecraft)
    {
        var player = player(minecraft);
        var level = halls(minecraft);
        return PalatinePlans.get(Palatine.key(level.getSeed()), NodePos.containing(player.getBlockX(), player.getBlockZ())).sites.stream()
                .filter(site -> site.holds(player.getBlockX(), player.getBlockY(), player.getBlockZ())).findFirst()
                .orElseThrow(() -> new AssertionError("The player should stand in a site's fields, at " + player.blockPosition()));
    }

    private static BlockPos at(WreckSite.Pylon pylon)
    {
        return new BlockPos(pylon.x(), pylon.y(), pylon.z());
    }

    private static List<Footman> footmen(ServerLevel level)
    {
        return level.getEntities(FootmanContent.FOOTMAN, Footman::isAlive).stream().map(footman -> (Footman) footman).toList();
    }

    private static int count(ServerPlayer player, Item item)
    {
        return player.getInventory().countItem(item);
    }

    /** A spike thrown among Footmen holds them off, and strikes from inside don't reach them. */
    private static void spike(ClientGameTestContext context, TestServerContext server)
    {
        clearScene(server);
        tp(server, 0.5, FLAT_FEET, 0.5);
        context.waitTicks(3);
        server.runOnServer(minecraft ->
        {
            for (int n = 0; n < 4; n++)
            {
                double angle = n * Math.PI / 2 + 0.4;
                var footman = GameTestKit.spawn(minecraft, FootmanContent.FOOTMAN, 0.5 + Math.cos(angle) * 5, FLAT_FEET, 0.5 + Math.sin(angle) * 5);
                footman.setPost(footman.blockPosition(), 0);
            }
            player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(WreckContent.DISRUPTION_SPIKE, 2));
        });
        server.runCommand("gamemode survival @a");
        server.runOnServer(GameTestKit::heal);
        server.runCommand("execute as @a at @s run tp @s ~ ~ ~ 0 80");
        context.waitTicks(10);
        hideGui(context, false);
        shoot(context, "spike-in-hand");
        context.getInput().pressKey(options -> options.keyInventory);
        context.waitTicks(5);
        expectClient(context, "The inventory should be open over the spikes", minecraft -> minecraft.gui.screen() != null);
        shoot(context, "spike-in-inventory");
        context.runOnClient(minecraft -> minecraft.player.closeContainer());
        context.waitFor(minecraft -> minecraft.gui.screen() == null);
        hideGui(context, true);
        context.waitTicks(2);
        rightClick(context);
        waitFor(context, server, 60, "The spike should plant itself", minecraft ->
                !minecraft.overworld().getEntities(WreckContent.SPIKE_ENTITY, DisruptionSpike::isPlanted).isEmpty());
        expect(server.computeOnServer(minecraft -> count(player(minecraft), WreckContent.DISRUPTION_SPIKE)) == 1, "A thrown spike should be spent");
        waitFor(context, server, 60, "Every Footman should be put out of the spike's field", minecraft ->
                footmen(minecraft.overworld()).stream().noneMatch(DisruptionFields::shelters));
        server.runOnServer(minecraft ->
        {
            heal(minecraft);
            footmen(minecraft.overworld()).forEach(footman -> footman.rouse(minecraft.overworld(), player(minecraft)));
        });
        for (int n = 0; n < 10; n++)
        {
            context.waitTicks(20);
            server.runOnServer(minecraft -> expect(footmen(minecraft.overworld()).stream().noneMatch(DisruptionFields::shelters), "No Footman should come into the spike's field"));
        }
        server.runCommand("execute as @a at @s run tp @s ~ ~ ~ 20 5");
        context.waitTicks(3);
        shoot(context, "spike-held");
        float health = server.computeOnServer(minecraft -> player(minecraft).getHealth());
        expect(health >= 20, "Nobody should have struck the player behind their spike, left at " + health);
        // One whose post lies across the field goes round it
        server.runOnServer(minecraft ->
        {
            footmen(minecraft.overworld()).forEach(Footman::discard);
            var field = DisruptionFields.in(minecraft.overworld()).getFirst();
            double off = field.radius() + 3;
            var footman = GameTestKit.spawn(minecraft, FootmanContent.FOOTMAN, field.middle().x, FLAT_FEET, field.middle().z - off);
            footman.setPost(BlockPos.containing(field.middle().x, FLAT_FEET, field.middle().z + off), 0);
        });
        server.runCommand("gamemode creative @a");
        waitFor(context, server, 500, "A Footman should find its way round the field to its post", minecraft ->
        {
            var footman = footmen(minecraft.overworld()).getFirst();
            expect(!DisruptionFields.shelters(footman), "It should never step into the field on its way");
            return footman.isAtPost();
        });
        waitFor(context, server, DisruptionSpike.STANDS_TICKS, "The spike should burn out", minecraft ->
                minecraft.overworld().getEntities(WreckContent.SPIKE_ENTITY, DisruptionSpike::isAlive).isEmpty() && DisruptionFields.in(minecraft.overworld()).isEmpty());
        server.runCommand("gamemode creative @a");
        server.runOnServer(minecraft -> footmen(minecraft.overworld()).forEach(Footman::discard));
        server.runCommand("clear @a");
    }

    /** What of a site's things is loaded and not in the world as the plan keeps it. */
    private static List<String> amiss(ServerLevel level, WreckSite site, int[] seen)
    {
        var wrong = new ArrayList<String>();
        // Where two things share a block the later one written stands
        var things = new java.util.LinkedHashMap<BlockPos, net.minecraft.world.level.block.state.BlockState>();
        WreckBlocks.each(site, things::put);
        things.forEach((pos, state) ->
        {
            if (!level.isLoaded(pos))
                return;
            seen[0]++;
            var there = level.getBlockState(pos);
            if (!there.equals(state))
                wrong.add(there + " instead of " + state + " at " + pos.toShortString());
            else if (state.getBlock() instanceof net.minecraft.world.level.block.EntityBlock && level.getBlockEntity(pos) == null)
                wrong.add("no block entity at " + pos.toShortString());
        });
        return wrong;
    }

    private static void stands(TestServerContext server, String what)
    {
        server.runOnServer(minecraft ->
        {
            var site = site(minecraft);
            var seen = new int[1];
            var wrong = amiss(halls(minecraft), site, seen);
            System.out.println("WRECKS " + what + " " + site.id() + ": " + site.pylons().size() + " pylons, " + site.wrecks().stream().map(wreck -> wreck.kind().name()).toList()
                    + ", walker " + site.walker() + ", " + seen[0] + " blocks seen, " + wrong.size() + " amiss");
            expect(wrong.isEmpty(), "Everything of the " + what + " should stand as planned: " + wrong.stream().limit(6).toList());
            for (var pylon : site.pylons())
            {
                if (halls(minecraft).isLoaded(at(pylon)))
                    expect(DisruptionFields.holds(halls(minecraft), Vec3.atCenterOf(at(pylon).above(20))), "A standing pylon should hold its field");
            }
        });
    }

    private static void skirmish(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server)
    {
        go(context, world, server, "skirmish");
        stands(server, "skirmish");
        go(context, world, server, "pylon");
        stands(server, "pylon's site");
        server.runOnServer(minecraft ->
        {
            var level = halls(minecraft);
            var pylon = site(minecraft).pylons().getFirst();
            int[] lit = new int[2];
            WreckBlocks.glow(Palatine.key(level.getSeed()), pylon, (x, z) -> true, (pos, state) ->
            {
                lit[0]++;
                if (level.getBlockState(pos).equals(state) && level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, pos) >= state.getLightEmission())
                    lit[1]++;
            });
            var under = new StringBuilder();
            for (int out = 3; out <= 45; out += 3)
                under.append(level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, at(pylon).east(out))).append(' ');
            System.out.println("WRECKS " + lit[1] + " of " + lit[0] + " lights lit, the floor out from the pylon " + under);
            expect(lit[0] > 12 && lit[1] > lit[0] * 0.8, "The pylon's core should light the hall round it, " + lit[1] + " of " + lit[0] + " are lit");
        });
        var core = server.computeOnServer(minecraft -> Vec3.atCenterOf(at(site(minecraft).pylons().getFirst())));
        server.runCommand("gamemode spectator @a");
        aim(context, server, core.add(24, 14, 24), core.add(0, 3, 0));
        context.waitTicks(20);
        shoot(context, "skirmish-above");
        server.runCommand("gamemode creative @a");
        server.runCommand("execute as @a run voidheart palatine wreck pylon");
        context.waitTicks(20);
        corruption(context, server);
        var hole = unknit(context, server);
        heldOff(context, server);
        mended(context, server, hole);
    }

    private static void corruption(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("effect give @a minecraft:resistance infinite 4 true");
        server.runCommand("gamemode survival @a");
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            Corruption.fade(player, Corruption.MAX);
            VoidExposure.gather(player, 600);
            expect(Corruption.get(player) == 0, "Corruption shouldn't climb in a disruption field, it is at " + Corruption.get(player));
        });
    }

    /** A block of the hall's floor taken inside the field stays gone. */
    private static BlockPos unknit(ClientGameTestContext context, TestServerContext server)
    {
        var hole = server.computeOnServer(minecraft ->
        {
            var level = halls(minecraft);
            var player = player(minecraft);
            long key = Palatine.key(level.getSeed());
            for (var pos : BlockPos.betweenClosed(player.blockPosition().offset(-5, -1, -5), player.blockPosition().offset(5, -1, 5)))
            {
                if (PalatinePlans.materialAt(key, pos.getX(), pos.getY(), pos.getZ()).isAir() || pos.distManhattan(player.blockPosition().below()) < 3
                        || !level.getBlockState(pos).isCollisionShapeFullBlock(level, pos) || !level.getBlockState(pos.above()).isAir())
                    continue;
                var found = pos.immutable();
                level.destroyBlock(found, false, player);
                return found;
            }
            throw new AssertionError("There should be floor to take near the player");
        });
        context.waitTicks(WallKnit.KNIT_TICKS + 60);
        expect(server.computeOnServer(minecraft -> halls(minecraft).getBlockState(hole).isAir()), "What is taken inside the field shouldn't knit back");
        return hole;
    }

    /** The Footmen who watch from its edge, roused, stay there. */
    private static void heldOff(ClientGameTestContext context, TestServerContext server)
    {
        int many = server.computeOnServer(minecraft ->
        {
            var watching = footmen(halls(minecraft));
            var inside = watching.stream().filter(DisruptionFields::shelters).toList();
            System.out.println("WRECKS " + watching.size() + " Footmen loaded, " + inside.size() + " inside");
            expect(inside.isEmpty(), "No Footman should stand inside the field");
            for (var keeper : List.of(KeeperContent.PALLBEARER, KeeperContent.HANDMAIDEN))
                expect(halls(minecraft).getEntities(keeper, DisruptionFields::shelters).isEmpty(), "No keeper should stand inside the field");
            watching.forEach(footman -> footman.rouse(halls(minecraft), player(minecraft)));
            return watching.size();
        });
        if (many == 0)
            return;
        for (int n = 0; n < 10; n++)
        {
            context.waitTicks(20);
            server.runOnServer(minecraft -> expect(footmen(halls(minecraft)).stream().noneMatch(DisruptionFields::shelters), "No roused Footman should come into the field"));
        }
        // One of them, from inside the field
        var watcher = server.computeOnServer(minecraft ->
        {
            var core = site(minecraft).pylons().getFirst();
            return footmen(halls(minecraft)).stream().min(java.util.Comparator.comparingDouble(footman -> footman.distanceToSqr(core.x(), core.y(), core.z())))
                    .map(footman -> List.of(footman.position(), new Vec3(core.x() + 0.5, footman.getY(), core.z() + 0.5))).orElse(null);
        });
        if (watcher == null)
            return;
        server.runCommand("gamemode spectator @a");
        var in = watcher.get(1).subtract(watcher.getFirst()).normalize();
        aim(context, server, watcher.getFirst().add(in.scale(9)).add(in.z * 3, 0.3, -in.x * 3), watcher.getFirst().add(0, 1.4, 0));
        shoot(context, "watchers");
        aim(context, server, watcher.getFirst().subtract(in.scale(5)).add(in.z * 2, 1.2, -in.x * 2), watcher.get(1).add(0, 6, 0));
        shoot(context, "watchers-behind");
    }

    /** Its pylon used, it winds down and gives its core; the halls come, and all of it is as they first had it. */
    private static void mended(ClientGameTestContext context, TestServerContext server, BlockPos hole)
    {
        server.runCommand("gamemode creative @a");
        server.runCommand("execute as @a run voidheart palatine wreck pylon");
        context.waitTicks(20);
        var site = server.computeOnServer(PalatineWreckClientTest::site);
        var pylon = site.pylons().getFirst();
        // By hand, on its foot
        var eyes = server.computeOnServer(minecraft -> player(minecraft).position());
        var foot = Vec3.atCenterOf(at(pylon));
        var off = eyes.subtract(foot).multiply(1, 0, 1).normalize().scale(2.6);
        aim(context, server, new Vec3(foot.x + off.x, pylon.y(), foot.z + off.z), foot);
        rightClick(context);
        context.waitTicks(DisruptionPylonTile.WIND_TICKS / 2);
        server.runOnServer(minecraft ->
        {
            var tile = (DisruptionPylonTile) halls(minecraft).getBlockEntity(at(pylon));
            expect(tile.isRunning() && tile.speed(0) < 1, "Used, the pylon should be winding down, at speed " + tile.speed(0));
        });
        if (site.pylons().size() > 1)
            server.runCommand("execute as @a run voidheart palatine wreck shut");
        context.waitTicks(DisruptionPylonTile.WIND_TICKS + 20);
        shoot(context, "shut");
        server.runOnServer(minecraft ->
        {
            var level = halls(minecraft);
            expect(!DisruptionFields.holds(level, foot), "A pylon that went out should hold nothing");
            var record = WreckState.get(level).of(site.id());
            expect(record != null && record.shutCount() == site.pylons().size() && !record.isMended(), "The site should be kept as shut down and not yet mended");
            boolean dropped = !level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(at(pylon)).inflate(8),
                    item -> item.getItem().is(WreckContent.DISRUPTION_CORE)).isEmpty() || count(player(minecraft), WreckContent.DISRUPTION_CORE) > 0;
            expect(dropped, "Its core should come loose");
            expect(knowledge(minecraft).knowsBlueprint(net.voxelindustry.voidheart.common.content.blight.Blueprints.DISRUPTION_SPIKE), "Whoever put it out should learn what spikes are made of");
        });
        var spectate = server.computeOnServer(minecraft -> player(minecraft).position());
        server.runCommand("gamemode spectator @a");
        server.runCommand("execute as @a run voidheart palatine wreck mend");
        context.waitTicks(700);
        aim(context, server, spectate, foot.add(0, 3, 0));
        shoot(context, "mending");
        waitFor(context, server, MEND_TICKS, () -> "The site should be mended, " + server.computeOnServer(minecraft -> WreckState.get(halls(minecraft)).of(site.id()).chunksLeft()) + " chunks left",
                minecraft ->
                {
                    var level = halls(minecraft);
                    var left = new int[1];
                    WreckBlocks.each(site, (pos, state) ->
                    {
                        var there = level.getBlockState(pos);
                        if (level.isLoaded(pos) && (there.getBlock() instanceof WreckBodyBlock || there.is(state.getBlock())))
                            left[0]++;
                    });
                    return left[0] == 0 && !level.getBlockState(hole).isAir();
                });
        context.waitTicks(300);
        shoot(context, "mended");
        server.runOnServer(minecraft ->
        {
            var level = halls(minecraft);
            long key = Palatine.key(level.getSeed());
            int wrong = 0, seen = 0;
            var first = new ArrayList<String>();
            for (var pos : BlockPos.betweenClosed(at(pylon).offset(-24, -6, -24), at(pylon).offset(24, 30, 24)))
            {
                if (!level.isLoaded(pos) || pos.getY() < Palatine.MIN_Y || pos.getY() > Palatine.MAX_Y)
                    continue;
                seen++;
                // Its own site mended, as the plan now says
                var material = PalatinePlans.materialAt(key, pos.getX(), pos.getY(), pos.getZ(), net.voxelindustry.voidheart.common.world.palatine.MendedSites.MENDED);
                var there = level.getBlockState(pos);
                boolean whole = material.isAir() ? there.isAir() : there.is(PalatineBlocks.state(material, pos.getX(), pos.getY(), pos.getZ()).getBlock());
                if (!whole && wrong++ < 6)
                    first.add(there + " for " + material + " at " + pos.toShortString());
            }
            System.out.println("WRECKS mended, " + wrong + " of " + seen + " amiss");
            expect(wrong == 0, "The halls should be whole again, " + wrong + " blocks aren't: " + first);
        });
        server.runCommand("gamemode creative @a");
    }

    private static void stand(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server)
    {
        setView(context, WIDE_VIEW);
        go(context, world, server, "stand");
        stands(server, "stand");
        // From before it and above, the greatest of them whole
        var titan = server.computeOnServer(minecraft -> site(minecraft).titan());
        server.runCommand("gamemode spectator @a");
        for (int side = -1; side <= 1; side += 2)
        {
            double ahead = titan.out() * 92, aside = side * 34;
            var from = Vec3.atCenterOf(new BlockPos(titan.heart()[0], titan.floor(), titan.heart()[2])).add(titan.axis() == 0 ? ahead : aside, side < 0 ? 4 : 44, titan.axis() == 0 ? aside : ahead);
            aim(context, server, from, new Vec3(titan.heart()[0], titan.floor() + 42, titan.heart()[2]));
            waitForLand(context, world, server);
            shoot(context, side < 0 ? "titan-low" : "titan-high");
        }
        go(context, world, server, "giant foot");
        stands(server, "stand from its foot");
        setView(context, VIEW);
        for (var where : List.of("tank", "mess", "dragoon"))
        {
            go(context, world, server, where);
            stands(server, where + "'s site");
        }
        server.runCommand("clear @a");
        go(context, world, server, "giant");
        chamber(context, server);
    }

    /** The giant's strongbox gives a core and spikes once, and its order each time. */
    private static void chamber(ClientGameTestContext context, TestServerContext server)
    {
        var stash = server.computeOnServer(minecraft ->
        {
            var at = site(minecraft).titan().stash();
            return new BlockPos(at[0], at[1], at[2]);
        });
        expect(server.computeOnServer(minecraft -> DisruptionFields.shelters(player(minecraft))), "The chamber should lie in the fields");
        var stood = server.computeOnServer(minecraft -> player(minecraft).position());
        var feet = Vec3.atBottomCenterOf(stash).add(stood.subtract(Vec3.atBottomCenterOf(stash)).normalize().scale(2.4));
        server.runCommand("gamemode survival @a");
        for (int time = 0; time < 2; time++)
        {
            aim(context, server, feet, Vec3.atCenterOf(stash).add(0, -0.2, 0));
            expect(feet.distanceTo(Vec3.atCenterOf(stash)) < 4.5, "The strongbox should be in reach of where one stands, is " + feet.distanceTo(Vec3.atCenterOf(stash)));
            rightClick(context);
            context.waitFor(minecraft -> minecraft.gui.screen() instanceof LeafScreen, 60);
            if (time == 0)
                context.takeScreenshot("palatine-wreck-order");
            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            context.waitTicks(5);
            server.runOnServer(minecraft ->
            {
                int cores = count(player(minecraft), VoidHeartItems.KERNACIAN_CORE), spikes = count(player(minecraft), WreckContent.DISRUPTION_SPIKE);
                expect(cores == 1 && spikes == 3, "The strongbox should give a core and three spikes, once: " + cores + " cores, " + spikes + " spikes");
            });
        }
    }

    /** Where a machine still stands guard, it is on its feet and goes for whoever comes, in the field as out of it. */
    private static void walker(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server)
    {
        var post = server.computeOnServer(minecraft ->
        {
            var level = halls(minecraft);
            long key = Palatine.key(level.getSeed());
            var middle = NodePos.containing(player(minecraft).getBlockX(), player(minecraft).getBlockZ());
            // Away from every site visited so far
            for (int ring = 2; ring < 7; ring++)
            {
                for (int i = -ring; i <= ring; i++)
                {
                    for (int j = -ring; j <= ring; j += Math.abs(i) == ring ? 1 : 2 * ring)
                    {
                        for (var site : PalatinePlans.get(key, new NodePos(middle.i() + i, middle.j() + j)).sites)
                        {
                            if (site.walker() != null)
                                return new BlockPos(site.walker().x(), site.walker().y(), site.walker().z());
                        }
                    }
                }
            }
            throw new AssertionError("There should be a site with a machine still running within six cells");
        });
        server.runCommand("gamemode spectator @a");
        aim(context, server, Vec3.atBottomCenterOf(post).add(9, 4, 9), Vec3.atCenterOf(post).add(0, 1, 0));
        waitForLand(context, world, server);
        shoot(context, "walker");
        server.runOnServer(minecraft ->
        {
            var dragoon = halls(minecraft).getEntities(net.voxelindustry.voidheart.common.setup.VoidHeartEntities.KERNACIAN_DRAGOON, net.minecraft.world.entity.LivingEntity::isAlive);
            expect(dragoon.size() == 1 && dragoon.getFirst().position().distanceTo(Vec3.atBottomCenterOf(post)) < 6, "One machine should stand guard at " + post + ", there are " + dragoon);
        });
        server.runCommand("effect give @a minecraft:resistance infinite 4 true");
        server.runCommand("gamemode survival @a");
        aim(context, server, Vec3.atBottomCenterOf(post).add(4, 0.2, 0), Vec3.atCenterOf(post).add(0, 1, 0));
        waitFor(context, server, 200, "The machine still running should go for whoever comes", minecraft ->
                halls(minecraft).getEntities(net.voxelindustry.voidheart.common.setup.VoidHeartEntities.KERNACIAN_DRAGOON, dragoon -> dragoon.getTarget() == player(minecraft)).size() == 1);
        shoot(context, "walker-hunts");
    }
}
