package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.daedalus.IngrownKnotBlock;
import net.voxelindustry.voidheart.common.content.mob.EliteMobs;
import net.voxelindustry.voidheart.common.content.mob.Ingrown;
import net.voxelindustry.voidheart.common.content.research.Discoveries;
import net.voxelindustry.voidheart.common.content.research.Discovery;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.setup.VoidHeartTags;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusMobSpawner;
import net.voxelindustry.voidheart.common.world.daedalus.IngrownRidge;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The Daedalus's wardens. A writhing district's Ingrown stands at its post among a garrison. On open ground it gathers a slam toward a player, raising its
 * arms, then a ridge of living stone rises along the floor toward them: the player is hurt and thrown up and aside, and the ridge stands two blocks high
 * until it crumbles about ten seconds later, leaving nothing behind, as a ridge block broken by hand does. Slain by the player, it drops ravenous gold
 * and the knot of its stone, and is remembered; the knot set down stirs while someone stands near it and stills once they leave.
 */
public class DaedalusWardensClientTest implements FabricClientGameTest
{
    private static final int CHUNK_TIMEOUT_TICKS = 1200;
    private static final int ARRIVAL_TICKS       = 40;
    private static final int WARDEN_RANGE        = 48;
    private static final String GARRISON_TAG     = "voidheart_garrison/";

    /** Where the Ingrown stands on the flat arena, and the player it slams toward, on one row so the ridge runs along x. */
    private static final double INGROWN_X = 0.5;
    private static final double PLAYER_X  = 8.5;
    private static final double ROW_Z     = 0.5;
    private static final AABB   RIDGE_BOX = new AABB(1, FLAT_FEET, -2, 13, FLAT_FEET + 2, 3);

    private static final BlockPos BROKEN_RIDGE = new BlockPos(3, FLAT_FEET, 10);
    private static final BlockPos KNOT         = new BlockPos(-8, FLAT_FEET, 0);

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamerule spawn_mobs false");
            server.runCommand("difficulty normal");
            server.runCommand("gamemode creative @a");
            context.waitTicks(20);
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            context.getInput().pressKey(InputConstants.KEY_F1);

            server.runOnServer(minecraft ->
            {
                expect(VoidHeartEntities.INGROWN.builtInRegistryHolder().is(VoidHeartTags.SLIPS_WRITHING_WALLS), "The living walls should never swallow the Ingrown");
                expect(VoidHeartBlocks.INGROWN_RIDGE.defaultBlockState().is(VoidHeartTags.ENGULFING), "A ridge should be living stone that swallows");
            });

            checkPost(context, world, server);
            server.runCommand("execute as @a run voidheart daedalus leave");
            context.waitTicks(10);
            server.runCommand("effect clear @a");

            clearArea(server, 0);
            clearScene(server);
            checkSlam(context, server);
            checkBrokenRidge(context, server);
            checkSlain(context, server);
            checkKnot(context, server);

            context.getInput().pressKey(InputConstants.KEY_F1);
            server.runCommand("gamemode creative @a");
            server.runCommand("effect clear @a");
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Its post in a writhing district
    // ---------------------------------------------------------------------------------------------

    private static void checkPost(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server)
    {
        server.runCommand("effect give @a minecraft:night_vision infinite 0 true");
        server.runCommand("execute as @a run voidheart daedalus warden");
        context.waitTicks(ARRIVAL_TICKS);
        world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
        waitFor(context, server, CHUNK_TIMEOUT_TICKS, "The warden's post should have its Ingrown", minecraft -> !ingrownsNear(minecraft).isEmpty());
        server.runOnServer(minecraft ->
        {
            var found = ingrownsNear(minecraft);
            expect(found.size() == 1, "A writhing district should have one Ingrown near its post, found " + found.size());
            var ingrown = found.getFirst();
            expect(ingrown.entityTags().contains(DaedalusMobSpawner.TRACKED_TAG), "The Ingrown should be counted with the district's mobs");
            var garrison = ingrown.entityTags().stream().filter(tag -> tag.startsWith(GARRISON_TAG)).findFirst().orElse(null);
            expect(garrison != null, "The Ingrown should belong to a garrison, its tags are " + ingrown.entityTags());
            long mates = VoidDaedalus.level(minecraft).getEntities((Entity) null, ingrown.getBoundingBox().inflate(WARDEN_RANGE),
                    entity -> entity != ingrown && entity.entityTags().contains(garrison)).size();
            expect(mates >= 1, "The Ingrown's garrison should gather round it, found " + mates + " others");
            expect(!EliteMobs.isElite(ingrown), "The Ingrown should never be an elite");
        });
        context.waitTicks(10);
        context.takeScreenshot("daedalus-warden-ingrown-post");
    }

    private static List<Ingrown> ingrownsNear(MinecraftServer minecraft)
    {
        var player = player(minecraft);
        List<Ingrown> found = new ArrayList<>();
        VoidDaedalus.level(minecraft).getEntities(VoidHeartEntities.INGROWN, ingrown -> ingrown.isAlive() && ingrown.distanceTo(player) < WARDEN_RANGE).forEach(found::add);
        return found;
    }

    // ---------------------------------------------------------------------------------------------
    // The slam and its ridge
    // ---------------------------------------------------------------------------------------------

    private static void checkSlam(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft -> spawn(minecraft, VoidHeartEntities.INGROWN, INGROWN_X, FLAT_FEET, ROW_Z));
        server.runCommand("gamemode survival @a");
        server.runCommand("effect give @a minecraft:resistance infinite 0 true");
        aimCamera(server, PLAYER_X, FLAT_FEET, ROW_Z, INGROWN_X, FLAT_FEET + 1.6, ROW_Z);
        server.runOnServer(GameTestKit::heal);
        context.waitTicks(5);
        float before = server.computeOnServer(minecraft -> player(minecraft).getHealth());

        server.runCommand("execute as @a run voidheart daedalus warden slam");
        waitFor(context, server, 40, "The Ingrown should gather a slam toward the player", minecraft -> first(minecraft, VoidHeartEntities.INGROWN).slamTicks() > 0);
        server.runOnServer(minecraft -> expect(countRidge(minecraft) == 0, "No ridge should rise while the slam gathers"));
        waitFor(context, server, IngrownRidge.WINDUP, "The slam should gather", minecraft -> first(minecraft, VoidHeartEntities.INGROWN).slamTicks() >= IngrownRidge.WINDUP - 5);
        server.runOnServer(minecraft ->
        {
            // Spawned facing away, it has hauled its slab round to face along the line
            float body = first(minecraft, VoidHeartEntities.INGROWN).yBodyRot;
            expect(Math.abs(Mth.wrapDegrees(body + 90)) < 5, "The Ingrown should face the player as its slam gathers, faces " + body);
        });
        int ingrownId = server.computeOnServer(minecraft -> first(minecraft, VoidHeartEntities.INGROWN).getId());
        waitForClient(context, 10, "The client should draw the Ingrown facing the player as its slam gathers",
                minecraft -> Math.abs(Mth.wrapDegrees(((Ingrown) minecraft.level.getEntity(ingrownId)).yBodyRot + 90)) < 10);
        context.takeScreenshot("ingrown-slam-windup");

        waitFor(context, server, IngrownRidge.WINDUP + IngrownRidge.REACH + 10, "The ridge should hurt the player it rises under",
                minecraft -> player(minecraft).getHealth() < before);
        float hurt = before - server.computeOnServer(minecraft -> player(minecraft).getHealth());
        // Eight, less the fifth that Resistance takes
        expect(hurt > 5 && hurt < 8, "The ridge should hurt the player about 6.4 through Resistance, took " + hurt);
        waitForClient(context, 10, "The player should be thrown up", minecraft -> minecraft.player.getY() > FLAT_FEET + 0.5);

        waitFor(context, server, IngrownRidge.REACH + 10, "A ridge should rise toward the player", minecraft -> countRidge(minecraft) >= 5);
        long risen = server.computeOnServer(minecraft -> minecraft.overworld().getGameTime());
        context.takeScreenshot("ingrown-ridge-rising");
        waitForClient(context, 60, "The player should land", minecraft -> minecraft.player.onGround());
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            expect(Math.abs(player.getZ() - ROW_Z) > 1, "The player should be thrown aside off the ridge's line, landed at z " + player.getZ());
            var level = minecraft.overworld();
            for (int x = 1; x < 13; x++)
            {
                var low = level.getBlockState(new BlockPos(x, FLAT_FEET, 0));
                var high = level.getBlockState(new BlockPos(x, FLAT_FEET + 1, 0));
                expect(low.is(VoidHeartBlocks.INGROWN_RIDGE) == high.is(VoidHeartBlocks.INGROWN_RIDGE), "The ridge should stand two blocks high at x " + x);
                expect(!level.getBlockState(new BlockPos(x, FLAT_FEET + 2, 0)).is(VoidHeartBlocks.INGROWN_RIDGE), "The ridge should stand no higher than two blocks");
            }
        });

        // Looked at from beside the row, with the Ingrown at its foot
        server.runCommand("gamemode creative @a");
        server.runOnServer(minecraft -> first(minecraft, VoidHeartEntities.INGROWN).setNoAi(true));
        aimFrom(context, server, 6.5, FLAT_FEET + 3.5, -6.5, 6, FLAT_FEET + 1, ROW_Z, 5);
        context.takeScreenshot("ingrown-ridge");
        aimFrom(context, server, INGROWN_X + 3, FLAT_FEET + 1.2, ROW_Z - 3.5, INGROWN_X, FLAT_FEET + 1, ROW_Z, 3);
        context.takeScreenshot("ingrown-rest-three-quarter");
        server.runOnServer(minecraft -> first(minecraft, VoidHeartEntities.INGROWN).discard());

        server.runOnServer(minecraft -> expect(countRidge(minecraft) >= 5, "The ridge should still stand half way through its life"));
        waitFor(context, server, IngrownRidge.CRUMBLE_AFTER + 40, "The ridge should crumble", minecraft -> countRidge(minecraft) == 0);
        server.runOnServer(minecraft ->
        {
            long lasted = minecraft.overworld().getGameTime() - risen;
            expect(lasted >= IngrownRidge.CRUMBLE_AFTER - IngrownRidge.REACH, "The ridge should stand about ten seconds, it crumbled after " + lasted + " ticks");
            expect(items(minecraft, RIDGE_BOX.inflate(2)).isEmpty(), "A crumbled ridge should leave nothing behind, found " + items(minecraft, RIDGE_BOX.inflate(2)));
        });
    }

    private static int countRidge(MinecraftServer minecraft)
    {
        var level = minecraft.overworld();
        int count = 0;
        for (var pos : BlockPos.betweenClosed((int) RIDGE_BOX.minX, (int) RIDGE_BOX.minY, (int) RIDGE_BOX.minZ, (int) RIDGE_BOX.maxX, (int) RIDGE_BOX.maxY, (int) RIDGE_BOX.maxZ))
        {
            if (level.getBlockState(pos).is(VoidHeartBlocks.INGROWN_RIDGE))
                count++;
        }
        return count;
    }

    // ---------------------------------------------------------------------------------------------
    // A ridge broken by hand
    // ---------------------------------------------------------------------------------------------

    private static void checkBrokenRidge(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("setblock " + BROKEN_RIDGE.getX() + " " + BROKEN_RIDGE.getY() + " " + BROKEN_RIDGE.getZ() + " voidheart:ingrown_ridge");
        server.runCommand("gamemode survival @a");
        tp(server, BROKEN_RIDGE.getX() + 2.5, FLAT_FEET, BROKEN_RIDGE.getZ() + 0.5);
        context.waitTicks(3);
        server.runOnServer(minecraft ->
        {
            expect(player(minecraft).gameMode.destroyBlock(BROKEN_RIDGE), "The player should break the ridge by hand");
            expect(minecraft.overworld().getBlockState(BROKEN_RIDGE).isAir(), "The broken ridge should be gone");
        });
        context.waitTicks(5);
        server.runOnServer(minecraft -> expect(items(minecraft, new AABB(BROKEN_RIDGE).inflate(3)).isEmpty(), "A ridge broken by hand should drop nothing"));
        server.runCommand("gamemode creative @a");
    }

    // ---------------------------------------------------------------------------------------------
    // Slain by the player
    // ---------------------------------------------------------------------------------------------

    private static void checkSlain(ClientGameTestContext context, TestServerContext server)
    {
        var discovery = server.computeOnServer(minecraft -> Discoveries.all(minecraft.registryAccess()).get(id("ingrown")));
        expect(discovery != null && discovery.kind() == Discovery.Kind.SLAY, "Slaying the Ingrown should be a discovery, got " + discovery);
        expect(!server.computeOnServer(minecraft -> knowledge(minecraft).getDiscovered().contains(id("ingrown"))), "The Ingrown should not be remembered before it falls");

        tp(server, 0.5, FLAT_FEET, -4.5);
        var at = new AABB(-4, FLAT_FEET - 1, -12, 5, FLAT_FEET + 4, -5);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            var ingrown = spawn(minecraft, VoidHeartEntities.INGROWN, 0.5, FLAT_FEET, -8.5);
            ingrown.setNoAi(true);
            expect(ingrown.getMaxHealth() == 230, "The Ingrown should have 230 health, has " + ingrown.getMaxHealth());
            expect(ingrown.getAttributeValue(Attributes.ARMOR) == 8, "The Ingrown should have 8 armour, has " + ingrown.getAttributeValue(Attributes.ARMOR));
            ingrown.hurtServer(minecraft.overworld(), player.damageSources().playerAttack(player), 10000);
            expect(!ingrown.isAlive(), "The Ingrown should be dead");
        });
        waitFor(context, server, 40, "The Ingrown should drop its loot", minecraft -> !items(minecraft, at).isEmpty());
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            var dropped = items(minecraft, at);
            int gold = dropped.getOrDefault("voidheart:ravenous_gold_ingot", 0);
            int knots = dropped.getOrDefault("voidheart:ingrown_knot", 0);
            expect(gold >= 1 && gold <= 2, "The Ingrown should drop one or two ravenous gold ingots, dropped " + dropped);
            expect(knots == 1, "The Ingrown should drop one knot of its stone, dropped " + dropped);
            expect(knowledge(minecraft).getDiscovered().contains(id("ingrown")), "Slaying the Ingrown should be remembered");
        });
        server.runCommand("kill @e[type=minecraft:item]");
        server.runCommand("kill @e[type=minecraft:experience_orb]");
    }

    private static Map<String, Integer> items(MinecraftServer minecraft, AABB box)
    {
        var counts = new TreeMap<String, Integer>();
        for (var item : minecraft.overworld().getEntities(EntityTypes.ITEM, box, ItemEntity::isAlive))
            counts.merge(BuiltInRegistries.ITEM.getKey(item.getItem().getItem()).toString(), item.getItem().getCount(), Integer::sum);
        return counts;
    }

    // ---------------------------------------------------------------------------------------------
    // The knot
    // ---------------------------------------------------------------------------------------------

    private static void checkKnot(ClientGameTestContext context, TestServerContext server)
    {
        tp(server, KNOT.getX() + 12.5, FLAT_FEET, KNOT.getZ() + 0.5);
        server.runCommand("setblock " + KNOT.getX() + " " + KNOT.getY() + " " + KNOT.getZ() + " voidheart:ingrown_knot[facing=east]");
        context.waitTicks(15);
        server.runOnServer(minecraft -> expect(!rippling(minecraft), "The knot should lie still with no one near"));
        context.takeScreenshot("ingrown-knot-still");

        aimFrom(context, server, KNOT.getX() + 2.2, FLAT_FEET + 0.4, KNOT.getZ() + 1.6, KNOT.getX() + 0.5, FLAT_FEET + 0.35, KNOT.getZ() + 0.5, 3);
        waitFor(context, server, 30, "The knot should stir with someone near", DaedalusWardensClientTest::rippling);
        context.waitTicks(4);
        context.takeScreenshot("ingrown-knot-rippling");

        tp(server, KNOT.getX() + 12.5, FLAT_FEET, KNOT.getZ() + 0.5);
        waitFor(context, server, 30, "The knot should still once they leave", minecraft -> !rippling(minecraft));

        // In the hand and the inventory
        server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(VoidHeartBlocks.INGROWN_KNOT)));
        context.waitFor(minecraft -> minecraft.player.getMainHandItem().is(VoidHeartBlocks.INGROWN_KNOT.asItem()), 40);
        context.getInput().pressKey(InputConstants.KEY_F1);
        aimFrom(context, server, 0.5, FLAT_FEET + 2, 14.5, 0.5, FLAT_FEET + 4, 30, 6);
        context.takeScreenshot("ingrown-knot-in-hand");
        context.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
        context.waitTicks(5);
        context.takeScreenshot("ingrown-knot-inventory");
        context.setScreen(() -> null);
        context.getInput().pressKey(InputConstants.KEY_F1);
        server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY));
    }

    private static boolean rippling(MinecraftServer minecraft)
    {
        var state = minecraft.overworld().getBlockState(KNOT);
        return state.is(VoidHeartBlocks.INGROWN_KNOT) && state.getValue(IngrownKnotBlock.RIPPLING);
    }
}
