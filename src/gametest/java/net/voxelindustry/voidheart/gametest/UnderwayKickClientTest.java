package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.underway.security.KickedBlock;
import net.voxelindustry.voidheart.common.content.underway.security.SecurityMob;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;

import java.util.UUID;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Machines of the Underway shut in a concrete room whose one doorway is walled up: a thin wall goes flying at whoever stands behind it, a thick one goes a
 * layer at a time, obsidian takes several kicks, a wall is found on the far side from whoever they hunt, and nothing gives while mobs may not grief or
 * where a way stands open. One in a place too narrow for it to be searched for in kicks its way out all the same.
 */
public class UnderwayKickClientTest implements FabricClientGameTest
{
    private static final int X0    = 700;
    private static final int FLOOR = FLAT_GROUND;
    private static final int FEET  = FLAT_FEET;
    /** The room's south wall, which its doorway is in, and how far its other walls stand from its middle. */
    private static final int WALL  = 4;
    private static UUID stagedId;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            freezeTime(server, "noon");
            server.runCommand("gamerule spawn_mobs false");
            server.runCommand("difficulty normal");
            server.runCommand("gamemode creative @a");
            tp(server, X0 + 0.5, FEET, 12.5);
            world.getConnection().waitForChunksRender();
            context.waitTicks(20);
            clearArea(server, X0);

            thinWallFlies(context, server);
            everyWalkerKicks(context, server);
            thickWallCrumbles(context, server);
            obsidianTakesMore(context, server);
            theFarDoorIsFound(context, server);
            nothingGives(context, server);
            aNarrowPlaceIsLeft(context, server, 0);
            aNarrowPlaceIsLeft(context, server, 1);

            clearScene(server);
            clearArea(server, X0);
            server.runCommand("gamemode creative @a");
        }
    }

    /** A chest's things spill too, and the blocks fly into the player behind them. */
    private static void thinWallFlies(ClientGameTestContext context, TestServerContext server)
    {
        room(server, WALL, "minecraft:cobblestone");
        server.runCommand("setblock " + X0 + " " + FEET + " " + WALL + " minecraft:chest{Items:[{Slot:0b,id:\"minecraft:diamond\",count:3}]}");
        exposed(context, server);
        aimCamera(server, X0 + 0.5, FEET, WALL + 4.5, X0 + 0.5, FEET + 1.2, WALL);
        context.waitTicks(5);
        stage(server, VoidHeartEntities.AUTOMATON);
        server.runCommand("gamemode survival @a");
        waitFor(context, server, 200, "The Automaton never kicked the wall out", minecraft -> !flying(minecraft).isEmpty());
        context.takeScreenshot(TestScreenshotOptions.of("underway-kick-flying").withSize(1280, 720));
        waitFor(context, server, 40, "Blocks kicked at a player did not harm them", minecraft -> player(minecraft).getHealth() < player(minecraft).getMaxHealth());
        waitFor(context, server, 80, "The kicked blocks never came to rest", minecraft -> flying(minecraft).isEmpty());
        server.runOnServer(minecraft ->
        {
            expect(isOpen(minecraft, WALL, 0) && isOpen(minecraft, WALL, 1), "The doorway is still walled up");
            int diamonds = minecraft.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(new BlockPos(X0, FEET, WALL)).inflate(12)).stream()
                    .filter(item -> item.getItem().is(net.minecraft.world.item.Items.DIAMOND)).mapToInt(item -> item.getItem().getCount()).sum()
                    + player(minecraft).getInventory().countItem(net.minecraft.world.item.Items.DIAMOND);
            expect(diamonds == 3, "A kicked chest left " + diamonds + " of its 3 diamonds");
        });
        waitFor(context, server, 200, "The Automaton never came out", minecraft -> staged(minecraft).getZ() > WALL + 0.8);
        done(context, server);
    }

    /** Each comes out through a doorway it fits, and is seen from the side with its foot out. */
    private static void everyWalkerKicks(ClientGameTestContext context, TestServerContext server)
    {
        for (var type : java.util.List.of(VoidHeartEntities.MANTLET, VoidHeartEntities.MARSHAL, VoidHeartEntities.GUNLAYER, VoidHeartEntities.STOKER))
        {
            var name = EntityType.getKey(type).getPath();
            room(server, WALL, "minecraft:oak_planks");
            exposed(context, server);
            aimCamera(server, X0 + 0.5, FEET, WALL + 9.5, X0 + 0.5, FEET + 1.2, WALL);
            context.waitTicks(5);
            stage(server, type);
            server.runCommand("gamemode survival @a");
            waitFor(context, server, 300, name + " never kicked the wall out", minecraft -> !flying(minecraft).isEmpty());
            server.runCommand("tick freeze");
            server.runCommand("gamemode creative @a");
            hideGui(context, true);
            double kicker = server.computeOnServer(minecraft -> staged(minecraft).getZ());
            aimCamera(server, X0 - 2.3, FEET, kicker - 0.9, X0 + 0.5, FEET + 1.1, kicker + 0.6);
            context.waitTicks(3);
            context.takeScreenshot(TestScreenshotOptions.of("underway-kick-" + name).withSize(1280, 720));
            server.runCommand("tick step 4");
            aimCamera(server, X0 + 7.5, FEET + 1, WALL + 5.5, X0 + 0.5, FEET + 1, WALL + 2);
            context.waitTicks(8);
            context.takeScreenshot(TestScreenshotOptions.of("underway-kick-flight-" + name).withSize(1280, 720));
            hideGui(context, false);
            server.runCommand("tick unfreeze");
            // The broad ones need the whole doorway, and kick on until they fit
            if (type == VoidHeartEntities.MANTLET || type == VoidHeartEntities.STOKER)
            {
                aimCamera(server, X0 + 0.5, FEET, WALL + 9.5, X0 + 0.5, FEET + 1.2, WALL);
                server.runCommand("gamemode survival @a");
                waitFor(context, server, 400, name + " never came out", minecraft -> staged(minecraft).getZ() > WALL + 0.8);
            }
            done(context, server);
        }
    }

    /** The near layer drops where it stood, and only the last one, with nothing behind it, flies. */
    private static void thickWallCrumbles(ClientGameTestContext context, TestServerContext server)
    {
        room(server, WALL, "minecraft:cobblestone");
        server.runCommand("fill " + X0 + " " + FEET + " " + (WALL + 1) + " " + X0 + " " + (FEET + 2) + " " + (WALL + 1) + " minecraft:cobblestone");
        server.runCommand("fill " + (X0 - 1) + " " + FEET + " " + (WALL + 1) + " " + (X0 - 1) + " " + (FEET + 2) + " " + (WALL + 1) + " voidheart:underway_concrete");
        server.runCommand("fill " + (X0 + 1) + " " + FEET + " " + (WALL + 1) + " " + (X0 + 1) + " " + (FEET + 2) + " " + (WALL + 1) + " voidheart:underway_concrete");
        exposed(context, server);
        aimCamera(server, X0 + 0.5, FEET, WALL + 7.5, X0 + 0.5, FEET + 1.2, WALL);
        context.waitTicks(5);
        stage(server, VoidHeartEntities.AUTOMATON);
        server.runCommand("gamemode survival @a");
        waitFor(context, server, 200, "The first layer never gave", minecraft -> isOpen(minecraft, WALL, 0));
        server.runOnServer(minecraft ->
        {
            expect(flying(minecraft).isEmpty(), "Blocks flew with a wall behind them");
            expect(!isOpen(minecraft, WALL + 1, 0), "Both layers went at one kick");
        });
        waitFor(context, server, 200, "The second layer never flew", minecraft -> isOpen(minecraft, WALL + 1, 0) && !flying(minecraft).isEmpty());
        done(context, server);
    }

    private static void obsidianTakesMore(ClientGameTestContext context, TestServerContext server)
    {
        room(server, WALL, "minecraft:obsidian");
        exposed(context, server);
        aimCamera(server, X0 + 0.5, FEET, WALL + 7.5, X0 + 0.5, FEET + 1.2, WALL);
        context.waitTicks(5);
        stage(server, VoidHeartEntities.AUTOMATON);
        server.runCommand("gamemode survival @a");
        long from = server.computeOnServer(minecraft -> minecraft.overworld().getGameTime());
        waitFor(context, server, 400, "Obsidian never gave", minecraft -> isOpen(minecraft, WALL, 0));
        long took = server.computeOnServer(minecraft -> minecraft.overworld().getGameTime()) - from;
        expect(took > 100, "Obsidian gave after only " + took + " ticks");
        done(context, server);
    }

    /** With the player behind the room's back wall, it goes round by the doorway, not at the concrete nearest them. */
    private static void theFarDoorIsFound(ClientGameTestContext context, TestServerContext server)
    {
        room(server, WALL, "minecraft:cobblestone");
        exposed(context, server);
        aimCamera(server, X0 + 0.5, FEET, -WALL - 3.5, X0 + 0.5, FEET + 1.2, 0);
        context.waitTicks(5);
        stage(server, VoidHeartEntities.AUTOMATON);
        server.runCommand("gamemode survival @a");
        waitFor(context, server, 300, "The Automaton never found the doorway behind it", minecraft -> isOpen(minecraft, WALL, 0));
        done(context, server);
    }

    /**
     * A Marshal is searched for as two blocks wide, so in a passage of one the place it stands in is blocked as well, which once hung the server.
     *
     * @param reach how far the passage runs either way from where it stands, at 0 leaving it no room to come any nearer the middle of the place it is searched for in
     */
    private static void aNarrowPlaceIsLeft(ClientGameTestContext context, TestServerContext server, int reach)
    {
        room(server, WALL, "minecraft:cobblestone");
        server.runCommand("fill " + (X0 - 3) + " " + FEET + " -3 " + (X0 + 3) + " " + (FEET + 3) + " 3 minecraft:cobblestone");
        server.runCommand("fill " + X0 + " " + FEET + " " + -reach + " " + X0 + " " + (FEET + 2) + " " + reach + " air");
        exposed(context, server);
        aimCamera(server, X0 + 0.5, FEET, WALL + 7.5, X0 + 0.5, FEET + 1.2, WALL);
        context.waitTicks(5);
        stage(server, VoidHeartEntities.MARSHAL);
        server.runCommand("gamemode survival @a");
        waitFor(context, server, 1200, () -> "The Marshal never came out, " + server.computeOnServer(minecraft -> staged(minecraft).position() + " " + staged(minecraft).isUnderPressure()),
                minecraft -> staged(minecraft).getZ() > WALL + 0.8);
        done(context, server);
    }

    private static void nothingGives(ClientGameTestContext context, TestServerContext server)
    {
        // Mobs may not change the world
        room(server, WALL, "minecraft:cobblestone");
        server.runCommand("gamerule mob_griefing false");
        exposed(context, server);
        aimCamera(server, X0 + 0.5, FEET, WALL + 7.5, X0 + 0.5, FEET + 1.2, WALL);
        context.waitTicks(5);
        stage(server, VoidHeartEntities.AUTOMATON);
        server.runCommand("gamemode survival @a");
        context.waitTicks(160);
        server.runOnServer(minecraft -> expect(!isOpen(minecraft, WALL, 0), "A wall gave with mob griefing off"));
        done(context, server);
        server.runCommand("gamerule mob_griefing true");

        // A way stands open: what stands beside it is left alone
        room(server, WALL, "minecraft:air");
        server.runCommand("fill " + (X0 + 2) + " " + FEET + " 2 " + (X0 + 2) + " " + (FEET + 1) + " 2 minecraft:cobblestone");
        exposed(context, server);
        aimCamera(server, X0 + 0.5, FEET, WALL + 7.5, X0 + 0.5, FEET + 1.2, WALL);
        context.waitTicks(5);
        stage(server, VoidHeartEntities.AUTOMATON);
        server.runCommand("gamemode survival @a");
        waitFor(context, server, 300, "The Automaton never walked out of the open doorway", minecraft -> staged(minecraft).getZ() > WALL + 0.8);
        server.runOnServer(minecraft -> expect(!minecraft.overworld().getBlockState(new BlockPos(X0 + 2, FEET, 2)).isAir(), "It kicked a wall beside an open way"));
        done(context, server);
    }

    /** A concrete room, roofed, with a doorway two wide and three tall in its south wall filled with a block. */
    private static void room(TestServerContext server, int half, String block)
    {
        server.runCommand("fill " + (X0 - 14) + " " + FLOOR + " -14 " + (X0 + 14) + " " + FLOOR + " 18 voidheart:underway_concrete");
        server.runCommand("fill " + (X0 - half) + " " + FEET + " " + -half + " " + (X0 + half) + " " + (FEET + 4) + " " + half + " voidheart:underway_concrete hollow");
        server.runCommand("fill " + (X0 - half) + " " + FLOOR + " " + -half + " " + (X0 + half) + " " + FLOOR + " " + half + " voidheart:underway_concrete");
        server.runCommand("fill " + (X0 - half + 1) + " " + FEET + " " + (1 - half) + " " + (X0 + half - 1) + " " + (FEET + 3) + " " + (half - 1) + " air");
        server.runCommand("setblock " + X0 + " " + (FEET + 3) + " 0 minecraft:light[level=15]");
        server.runCommand("fill " + (X0 - 1) + " " + FEET + " " + half + " " + X0 + " " + (FEET + 2) + " " + half + " " + block);
    }

    private static void done(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("gamemode creative @a");
        server.runOnServer(minecraft ->
        {
            staged(minecraft).discard();
            flying(minecraft).forEach(KickedBlock::discard);
            minecraft.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(new BlockPos(X0, FEET, 0)).inflate(30)).forEach(ItemEntity::discard);
            player(minecraft).getInventory().clearContent();
        });
        server.runCommand("fill " + (X0 - 14) + " " + FEET + " -14 " + (X0 + 14) + " " + (FEET + 6) + " 18 air");
        context.waitTicks(5);
    }

    private static boolean isOpen(MinecraftServer minecraft, int z, int up)
    {
        var level = minecraft.overworld();
        return level.getBlockState(new BlockPos(X0, FEET + up, z)).isAir() || level.getBlockState(new BlockPos(X0 - 1, FEET + up, z)).isAir();
    }

    private static java.util.List<KickedBlock> flying(MinecraftServer minecraft)
    {
        return minecraft.overworld().getEntitiesOfClass(KickedBlock.class, new AABB(new BlockPos(X0, FEET, 0)).inflate(40));
    }

    private static void stage(TestServerContext server, EntityType<? extends Mob> type)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var mob = type.create(level, EntitySpawnReason.COMMAND);
            mob.snapTo(X0 + 0.5, FEET, 0.5, 0, 0);
            stagedId = mob.getUUID();
            level.addFreshEntity(mob);
        });
    }

    private static SecurityMob staged(MinecraftServer minecraft)
    {
        if (minecraft.overworld().getEntity(stagedId) instanceof SecurityMob mob)
            return mob;
        throw new AssertionError("The staged machine is gone");
    }

    private static void exposed(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("effect clear @a");
        server.runCommand("effect give @a minecraft:health_boost infinite 100 true");
        context.waitTicks(2);
        server.runOnServer(GameTestKit::heal);
    }
}
