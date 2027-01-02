package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.sounds.SoundEventListener;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.common.content.abomination.AbominationContent;
import net.voxelindustry.voidheart.common.content.conquest.factory.FactoryContent;
import net.voxelindustry.voidheart.common.content.conquest.factory.HookRailBlock;
import net.voxelindustry.voidheart.common.content.conquest.factory.HungBody;
import net.voxelindustry.voidheart.common.content.conquest.factory.KilnTile;
import net.voxelindustry.voidheart.common.content.conquest.factory.Ranks;
import net.voxelindustry.voidheart.common.content.conquest.factory.ScoreDrumTile;
import net.voxelindustry.voidheart.common.content.conquest.factory.Soldier;
import net.voxelindustry.voidheart.common.content.conquest.factory.Station;
import net.voxelindustry.voidheart.common.content.conquest.factory.StationGeometry;
import net.voxelindustry.voidheart.common.content.conquest.factory.StationTile;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A line of stations: set down by hand and broken whole, its rail joining up as it is laid, then at work, its bodies going from the drum along the rail to be
 * pressed, bled, sewn together a part at a time and fired, and walking out into the ranks, which stop the line once they are full. Takes pictures of each
 * station's work, of each stage a body hangs in, and of upright and large ones.
 */
public class ConquestLineClientTest implements FabricClientGameTest
{
    private static final int      Y      = FLAT_FEET;
    private static final BlockPos DRUM   = new BlockPos(-5, Y, -5);
    private static final BlockPos ARMS   = DRUM.east(5);
    private static final BlockPos SECOND = DRUM.east(10);
    private static final BlockPos ALONE  = new BlockPos(20, Y, 20);
    /** The other stations of a whole line, which starts from the same drum. */
    private static final BlockPos PRESS  = DRUM.east(5), VAT = DRUM.east(10), KILN = DRUM.east(25);
    private static final int      WIDE   = 1280, HIGH = 720;
    private static final int      WORK_WAIT = 1200;
    private static final int      FRAMES    = 300;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        TestWorldSave save;
        List<HungBody> left;
        var saved = saveClient(context);
        try (var world = context.worldBuilder().create())
        {
            save = world.getWorldSave();
            var server = world.getServer();
            try
            {
                world.getConnection().waitForChunksRender();
                freezeTime(server, "noon");
                server.runCommand("gamerule spawn_mobs false");
                server.runCommand("fill -16 " + FLAT_GROUND + " -16 38 " + FLAT_GROUND + " 12 minecraft:polished_deepslate");
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                hideGui(context, true);

                byHand(context, server);
                wholeOnes(context, server);
                context.runOnClient(minecraft -> minecraft.getSoundManager().addListener(EAR));
                pressed(context, server);
                bled(context, server);
                fired(context, server);
                context.runOnClient(minecraft -> minecraft.getSoundManager().removeListener(EAR));
                heardAll();
                ranked(context, server);
                atWork(context, server);
                others(context, server);
                inHand(context, server);
                cost(context, server);
                left = leftWorking(context, server);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
        try (var world = save.open())
        {
            foundWorking(context, world.getServer(), left);
        }
    }

    /** Leaves a line with a body half pressed, one half bled, one half sewn and a soldier in the ranks. */
    private static List<HungBody> leftWorking(ClientGameTestContext context, TestServerContext server)
    {
        layWhole(context, server, "medium flesh claws+horns+spines+legs beast");
        hurry(server, 260);
        waitFor(context, server, WORK_WAIT * 2, "A soldier should be in its place", minecraft -> ranked(minecraft).stream()
                .anyMatch(soldier -> soldier.phase() == Soldier.Phase.RANKED && soldier.position().distanceTo(soldier.post()) < 0.5));
        server.runCommand("tick freeze");
        context.waitTicks(5);
        return server.computeOnServer(minecraft ->
        {
            var bodies = serverDrum(minecraft).run().bodies();
            expect(bodies.stream().anyMatch(body -> body.worked() > 0), "Something should be at work as the world is left");
            return bodies;
        });
    }

    private static void foundWorking(ClientGameTestContext context, TestServerContext server, List<HungBody> left)
    {
        server.runOnServer(minecraft ->
        {
            var bodies = serverDrum(minecraft).run().bodies();
            expect(bodies.stream().map(HungBody::number).toList().equals(left.stream().map(HungBody::number).toList()), "The same bodies should hang on it: " + bodies);
            expect(bodies.stream().map(HungBody::design).toList().equals(left.stream().map(HungBody::design).toList()), "Of the same designs");
        });
        long beats = server.computeOnServer(minecraft -> serverDrum(minecraft).run().beats());
        server.runCommand("tick unfreeze");
        waitFor(context, server, 200, "The line should go on where it was left", minecraft -> serverDrum(minecraft).run().beats() > beats + 2);
        waitFor(context, server, 200, "Its soldiers should still stand in their places", minecraft -> !ranked(minecraft).isEmpty()
                && ranked(minecraft).stream().allMatch(soldier -> kiln(minecraft).ranks().containsValue(soldier.getUUID())));
        waitForClient(context, 200, "The client should see it hung again", minecraft -> drum(minecraft) != null && drum(minecraft).run().bodies().size() >= left.size() - 1);
    }

    private static final Set<Identifier> HEARD = ConcurrentHashMap.newKeySet();
    private static final SoundEventListener EAR = (sound, events, range) -> HEARD.add(sound.getIdentifier());

    private static void heardAll()
    {
        for (var sound : List.of(VoidHeartSounds.FRAME_PRESS_HEAVE, VoidHeartSounds.FRAME_PRESS_SHUT, VoidHeartSounds.FRAME_PRESS_RAM, VoidHeartSounds.FRAME_PRESS_PART,
                VoidHeartSounds.FRAME_PRESS_FALL, VoidHeartSounds.BLOOD_VAT_DIP, VoidHeartSounds.BLOOD_VAT_GURGLE, VoidHeartSounds.BLOOD_VAT_LIFT,
                VoidHeartSounds.QUICKENING_KILN_SHUT, VoidHeartSounds.QUICKENING_KILN_LIFT, VoidHeartSounds.KILN_ROAR, VoidHeartSounds.MUSTER_DRUM,
                VoidHeartSounds.SOLDIER_LAND))
            expect(HEARD.contains(sound.location()), sound.location() + " should have been heard, not only " + HEARD);
    }

    private static void byHand(ClientGameTestContext context, TestServerContext server)
    {
        tp(server, ALONE.getX() + 0.5, Y, ALONE.getZ() + 4.5);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var player = player(minecraft);
            player.setGameMode(GameType.SURVIVAL);
            player.setYRot(180);
            player.getInventory().setSelectedSlot(0);
            player.getInventory().setItem(0, new ItemStack(FactoryContent.GRAFTING_ARMS));
            useOn(player, ALONE.below());
            for (int part = 0; part < StationGeometry.parts(Station.ARMS); part++)
                expect(level.getBlockState(ALONE.offset(StationGeometry.offset(part, Direction.SOUTH))).is(FactoryContent.GRAFTING_ARMS), "Part " + part + " should stand");
            expect(player.getMainHandItem().isEmpty(), "Setting it down should spend it");

            // Rail out of its east end, then on toward the player, turns by itself
            var end = ALONE.offset(2, StationGeometry.RAIL_ROW, 0);
            level.setBlockAndUpdate(end.below(), Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(end.south().below(), Blocks.STONE.defaultBlockState());
            player.getInventory().setItem(0, new ItemStack(FactoryContent.HOOK_RAIL, 2));
            useOn(player, end.below());
            expect(level.getBlockState(end).getValue(HookRailBlock.RUN) == HookRailBlock.Run.EAST_WEST, "Rail should go on out of the station");
            useOn(player, end.south().below());
            expect(level.getBlockState(end).getValue(HookRailBlock.RUN) == HookRailBlock.Run.SOUTH_WEST, "The next length should turn it");
            expect(level.getBlockState(end.south()).getValue(HookRailBlock.RUN) == HookRailBlock.Run.NORTH_SOUTH, "And go on the way it was laid");

            player.getInventory().setItem(0, new ItemStack(AbominationContent.KNURLED_HORN, 2));
            useOn(player, ALONE.above(2).north());
            useOn(player, ALONE.above(2).north());
            expect(player.getMainHandItem().getCount() == 1, "One horn should hang for a mould, and no second");
            expect(level.getBlockEntity(ALONE) instanceof StationTile station && station.moulds().stream().filter(stack -> !stack.isEmpty()).count() == 1, "The rack should hold the horn");

            level.destroyBlock(ALONE.offset(1, 0, 1), true);
            for (int part = 0; part < StationGeometry.parts(Station.ARMS); part++)
                expect(level.getBlockState(ALONE.offset(StationGeometry.offset(part, Direction.SOUTH))).isAir(), "Part " + part + " should go with the rest");
        });
        context.waitTicks(2);
        server.runOnServer(minecraft ->
        {
            var dropped = minecraft.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(ALONE).inflate(4)).stream().map(ItemEntity::getItem).toList();
            expect(dropped.stream().filter(stack -> stack.is(FactoryContent.GRAFTING_ARMS.asItem())).mapToInt(ItemStack::getCount).sum() == 1, "It should drop once, not " + dropped);
            expect(dropped.stream().anyMatch(stack -> stack.is(AbominationContent.KNURLED_HORN)), "It should give its mould back");
            player(minecraft).getInventory().clearContent();
        });
        server.runCommand("gamemode creative @a");
    }

    /** Each of the other stations stands as many blocks as it is high, and goes and drops as one. */
    private static void wholeOnes(ClientGameTestContext context, TestServerContext server)
    {
        for (var station : new Station[] { Station.DRUM, Station.PRESS, Station.VAT, Station.ARMOURY, Station.KILN })
        {
            var block = FactoryContent.block(station);
            tp(server, ALONE.getX() + 0.5, Y, ALONE.getZ() + 4.5);
            server.runOnServer(minecraft ->
            {
                var level = minecraft.overworld();
                var player = player(minecraft);
                player.setGameMode(GameType.SURVIVAL);
                player.setYRot(180);
                player.getInventory().setSelectedSlot(0);
                player.getInventory().setItem(0, new ItemStack(block));
                useOn(player, ALONE.below());
                for (int part = 0; part < StationGeometry.parts(station); part++)
                    expect(level.getBlockState(ALONE.offset(StationGeometry.offset(part, Direction.SOUTH))).is(block), "Part " + part + " of " + station + " should stand");
                level.destroyBlock(ALONE.offset(-1, 2, 1), true);
                for (int part = 0; part < StationGeometry.parts(station); part++)
                    expect(level.getBlockState(ALONE.offset(StationGeometry.offset(part, Direction.SOUTH))).isAir(), "Part " + part + " of " + station + " should go with the rest");
            });
            context.waitTicks(2);
            server.runOnServer(minecraft ->
            {
                var dropped = minecraft.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(ALONE).inflate(5));
                int count = dropped.stream().map(ItemEntity::getItem).filter(stack -> stack.is(block.asItem())).mapToInt(ItemStack::getCount).sum()
                        + player(minecraft).getInventory().countItem(block.asItem());
                expect(count == 1, station + " should drop once, not " + count);
                dropped.forEach(ItemEntity::discard);
                player(minecraft).getInventory().clearContent();
            });
        }
        server.runCommand("gamemode creative @a");
    }

    private static void layWhole(ClientGameTestContext context, TestServerContext server, String line)
    {
        server.runCommand("kill @e[type=voidheart:conquest_soldier]");
        server.runCommand("fill -12 " + Y + " -12 34 " + (Y + 8) + " -1 air");
        server.runCommand("tp @a 7.5 " + Y + " 0.5 180 0");
        context.waitTicks(2);
        server.runCommand("execute as @a at @s run voidheart conquest line lay " + line);
        waitForClient(context, 200, "The client should walk the rail to the kiln", minecraft -> drum(minecraft) != null
                && drum(minecraft).path().stops().size() == 5 && drum(minecraft).path().cells().getLast().equals(KILN.above(StationGeometry.RAIL_ROW)));
    }

    private static void hurry(TestServerContext server, int beats)
    {
        server.runCommand("execute positioned " + DRUM.getX() + " " + Y + " " + DRUM.getZ() + " run voidheart conquest line beats " + beats);
    }

    /** Hurries the line until a body is about to be worked on at a station. */
    private static void bringTo(ClientGameTestContext context, TestServerContext server, BlockPos foot)
    {
        for (int beat = 0; beat < 400; beat++)
        {
            if (server.computeOnServer(minecraft -> serverDrum(minecraft).run().at(foot.above(StationGeometry.RAIL_ROW)) != null))
                return;
            hurry(server, 1);
        }
        throw new AssertionError("Nothing came to " + foot);
    }

    private static ScoreDrumTile serverDrum(MinecraftServer minecraft)
    {
        return (ScoreDrumTile) minecraft.overworld().getBlockEntity(DRUM);
    }

    private static void work(ClientGameTestContext context, TestServerContext server, BlockPos foot, String name, View view, int beat, int tick)
    {
        aimFrom(context, server, foot.getX() + 0.5 + view.x, Y + view.up, foot.getZ() + 0.5 + view.z, foot.getX() + 0.5 + view.atX, Y + view.atUp, foot.getZ() + 0.5 + view.atZ);
        waitForClient(context, WORK_WAIT, foot + " should come to beat " + beat, minecraft -> working(minecraft, foot, beat, tick) && since(minecraft, drum(minecraft)) <= tick + 1);
        context.takeScreenshot(TestScreenshotOptions.of("line-" + name).withSize(WIDE, HIGH));
    }

    /** From where a station is looked at, and what of it, from the middle of its floor. */
    private record View(double x, double up, double z, double atX, double atUp, double atZ)
    {
    }

    private static final View FRONT = new View(1.9, 1.5, 4.6, 0, 1.75, 0), OVER = new View(0.5, 2.75, 4.2, 0, 1.4, 0),
            HIGH_UP = new View(-2.4, 3.2, 3.6, 0, 1.3, 0);

    private static void pressed(ClientGameTestContext context, TestServerContext server)
    {
        layWhole(context, server, "medium flesh claws+horns+spines+legs beast");
        bringTo(context, server, PRESS);
        int[][] moments = { { 1, 10 }, { 2, 2 }, { 2, 6 }, { 6, 2 }, { 28, 4 }, { 28, 12 }, { 29, 4 }, { 29, 8 }, { 29, 15 } };
        for (var moment : moments)
            work(context, server, PRESS, "press-" + moment[0] + "-" + moment[1], FRONT, moment[0], moment[1]);
        layWhole(context, server, "medium flesh claws biped");
        bringTo(context, server, PRESS);
        work(context, server, PRESS, "press-open", HIGH_UP, 1, 0);
        hurry(server, 27);
        work(context, server, PRESS, "press-biped", FRONT, 29, 15);
        layWhole(context, server, "large metal horns beast");
        bringTo(context, server, PRESS);
        hurry(server, 28);
        work(context, server, PRESS, "press-large", FRONT, 29, 15);
    }

    private static void bled(ClientGameTestContext context, TestServerContext server)
    {
        layWhole(context, server, "medium flesh claws+horns+spines+legs beast");
        bringTo(context, server, VAT);
        int[][] moments = { { 1, 3 }, { 1, 9 }, { 2, 9 }, { 8, 5 }, { 14, 10 }, { 20, 10 }, { 25, 8 }, { 26, 8 }, { 27, 9 }, { 29, 10 } };
        for (var moment : moments)
            work(context, server, VAT, "vat-" + moment[0] + "-" + moment[1], OVER, moment[0], moment[1]);
        layWhole(context, server, "large metal horns biped");
        bringTo(context, server, VAT.west(2));
        aimFrom(context, server, VAT.getX() - 1.5, Y + 2.4, VAT.getZ() + 5.4, VAT.getX() - 0.2, Y + 1.4, VAT.getZ() + 0.5);
        waitForClient(context, WORK_WAIT, "A large body should go in by the notch", minecraft -> at(drum(minecraft), VAT) != null && since(minecraft, drum(minecraft)) == 4);
        context.takeScreenshot(TestScreenshotOptions.of("line-vat-notch").withSize(WIDE, HIGH));
        work(context, server, VAT, "vat-large", OVER, 14, 10);
        hurry(server, 10);
        work(context, server, VAT, "vat-large-out", OVER, 27, 12);
    }

    private static final View INTO = new View(5.2, 1.7, 2.6, 0, 1.8, 0);

    private static void soldier(ClientGameTestContext context, TestServerContext server, String name, Soldier.Phase phase, int ticks)
    {
        aimFrom(context, server, KILN.getX() + 0.5 + INTO.x, Y + INTO.up, KILN.getZ() + 0.5 + INTO.z, KILN.getX() + 0.5, Y + INTO.atUp, KILN.getZ() + 0.5);
        waitForClient(context, WORK_WAIT, "A soldier should be " + phase, minecraft -> soldiers(minecraft).stream().anyMatch(soldier -> soldier.phase() == phase));
        context.waitTicks(ticks);
        context.takeScreenshot(TestScreenshotOptions.of("line-" + name).withSize(WIDE, HIGH));
    }

    private static List<Soldier> soldiers(Minecraft minecraft)
    {
        return minecraft.level.getEntitiesOfClass(Soldier.class, new AABB(KILN).inflate(24));
    }

    private static void fired(ClientGameTestContext context, TestServerContext server)
    {
        layWhole(context, server, "medium flesh claws+horns+spines+legs beast");
        bringTo(context, server, KILN);
        var side = new View(-4.4, 1.9, 2.2, 0, 1.9, 0);
        work(context, server, KILN, "kiln-in", side, 1, 0);
        work(context, server, KILN, "kiln-drops", side, 1, 3);
        work(context, server, KILN, "kiln-fires", side, 4, 10);
        work(context, server, KILN, "kiln-chimney", new View(-7, 2.5, 8, 0, 4, 0), 6, 10);
        hurry(server, 32);
        for (int[] at : new int[][] { { 2 }, { 7 } })
            soldier(context, server, "out-hung-" + at[0], Soldier.Phase.HUNG, at[0]);
        soldier(context, server, "out-landed", Soldier.Phase.LANDED, 1);
        context.waitTicks(10);
        context.takeScreenshot(TestScreenshotOptions.of("line-out-wakes").withSize(WIDE, HIGH));
        soldier(context, server, "out-leaving", Soldier.Phase.LEAVING, 12);
        soldier(context, server, "out-ranked", Soldier.Phase.RANKED, 30);
        waitFor(context, server, 400, "It should come to its place and shut the door behind it", minecraft -> ranked(minecraft).stream()
                .allMatch(soldier -> soldier.position().distanceTo(soldier.post()) < 0.5) && !kiln(minecraft).open());

        freezeTime(server, "midnight");
        layWhole(context, server, "large metal carapace+horns+legs beast");
        bringTo(context, server, KILN);
        work(context, server, KILN, "kiln-night", side, 3, 10);
        hurry(server, 36);
        soldier(context, server, "out-large", Soldier.Phase.LANDED, 4);
        soldier(context, server, "out-large-leaving", Soldier.Phase.LEAVING, 14);
        freezeTime(server, "noon");
        layWhole(context, server, "medium flesh claws biped");
        bringTo(context, server, KILN);
        work(context, server, KILN, "kiln-biped", side, 1, 0);
        hurry(server, 37);
        soldier(context, server, "out-biped", Soldier.Phase.HUNG, 5);
        soldier(context, server, "out-biped-landed", Soldier.Phase.LANDED, 3);
        soldier(context, server, "out-biped-leaving", Soldier.Phase.LEAVING, 14);
    }

    private static List<? extends Soldier> ranked(MinecraftServer minecraft)
    {
        return minecraft.overworld().getEntities(FactoryContent.SOLDIER, soldier -> true);
    }

    private static KilnTile kiln(MinecraftServer minecraft)
    {
        return (KilnTile) minecraft.overworld().getBlockEntity(KILN);
    }

    private static void ranked(ClientGameTestContext context, TestServerContext server)
    {
        layWhole(context, server, "medium flesh claws+horns+spines+legs beast");
        for (int body = 0; body < 40 && server.computeOnServer(minecraft -> ranked(minecraft).size()) < Ranks.PLACES; body++)
        {
            hurry(server, 20);
            context.waitTicks(100);
        }
        waitFor(context, server, 600, "Twelve should stand in the ranks", minecraft -> ranked(minecraft).size() == Ranks.PLACES
                && ranked(minecraft).stream().allMatch(soldier -> soldier.phase() == Soldier.Phase.RANKED && soldier.position().distanceTo(soldier.post()) < 0.5));
        hurry(server, 400);
        context.waitTicks(40);
        server.runOnServer(minecraft ->
        {
            expect(ranked(minecraft).size() == Ranks.PLACES, "The kiln should wait once the ranks are full, not hold " + ranked(minecraft).size());
            expect(!serverDrum(minecraft).run().running(), "And the line stand still");
        });
        aimFrom(context, server, KILN.getX() + 13.5, Y + 3.4, KILN.getZ() + 6.5, KILN.getX() + 5, Y + 1, KILN.getZ() + 0.5);
        context.waitTicks(10);
        context.takeScreenshot(TestScreenshotOptions.of("line-ranks").withSize(WIDE, HIGH));
        aimFrom(context, server, 7.5, Y + 2.2, 9.5, 7.5, Y + 2.1, -5);
        context.waitTicks(10);
        context.takeScreenshot(TestScreenshotOptions.of("line-whole").withSize(WIDE, HIGH));
        double full = frame(context);
        server.runOnServer(minecraft -> kiln(minecraft).ranks().values().forEach(soldier -> minecraft.overworld().getEntity(soldier).discard()));
        context.waitTicks(1);
        VoidHeart.LOGGER.info(String.format(Locale.ROOT, "COST a whole line at a stand, twelve in its ranks: %.2f ms a frame", full));

        leftAlone(context, server);
        waitFor(context, server, WORK_WAIT * 2, "With its ranks empty the line should go on", minecraft -> kiln(minecraft).firing());
        aimFrom(context, server, 7.5, Y + 2.2, 9.5, 7.5, Y + 2.1, -5);
        context.waitTicks(50);
        context.takeScreenshot(TestScreenshotOptions.of("line-whole-working").withSize(WIDE, HIGH));
        VoidHeart.LOGGER.info(String.format(Locale.ROOT, "COST a whole line at work: %.2f ms a frame", frame(context)));
        freezeTime(server, "midnight");
        context.waitTicks(10);
        context.takeScreenshot(TestScreenshotOptions.of("line-whole-night").withSize(WIDE, HIGH));
        freezeTime(server, "noon");
        server.runCommand("fill -12 " + Y + " -12 34 " + (Y + 8) + " -1 air");
        context.waitTicks(5);
    }

    /** Only a player's blows and leaving its place are the end of a soldier. */
    private static void leftAlone(ClientGameTestContext context, TestServerContext server)
    {
        waitFor(context, server, WORK_WAIT * 2, "Another should come out", minecraft -> ranked(minecraft).stream().anyMatch(soldier -> soldier.phase() == Soldier.Phase.RANKED));
        var id = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var soldier = ranked(minecraft).getFirst();
            var zombie = EntityTypes.ZOMBIE.spawn(level, soldier.blockPosition().east(2), EntitySpawnReason.COMMAND);
            expect(!soldier.hurtServer(level, level.damageSources().mobAttack(zombie), 5), "A mob's blow shouldn't harm it");
            expect(!soldier.hurtServer(level, level.damageSources().inFire(), 5), "Nor fire");
            expect(!zombie.canAttack(soldier), "Nothing should hunt it");
            zombie.discard();
            expect(soldier.hurtServer(level, level.damageSources().playerAttack(player(minecraft)), 5), "A player's should");
            soldier.setPos(soldier.position().add(0, 0, 60));
            return soldier.getUUID();
        });
        context.waitTicks(3);
        expect(server.computeOnServer(minecraft -> minecraft.overworld().getEntity(id) == null), "Carried off it should fall to ash");
    }

    private static void lay(ClientGameTestContext context, TestServerContext server, String line)
    {
        server.runCommand("kill @e[type=voidheart:conquest_soldier]");
        server.runCommand("fill -12 " + Y + " -12 12 " + (Y + 6) + " -2 air");
        server.runCommand("tp @a 0.5 " + Y + " 0.5 180 0");
        context.waitTicks(2);
        server.runCommand("execute as @a at @s run voidheart conquest line lay " + line);
        waitForClient(context, 200, "The client should walk the rail through both stations", minecraft -> drum(minecraft) != null
                && drum(minecraft).path().stops().size() == 2 && drum(minecraft).path().cells().size() == 19);
    }

    private static void atWork(ClientGameTestContext context, TestServerContext server)
    {
        lay(context, server, "medium flesh claws+horns+spines+legs beast bled");
        waitForClient(context, WORK_WAIT, "A body should come to the arms", minecraft -> working(minecraft, ARMS, 1, 4));
        shot(context, server, "fetch", 1.9, 1.2, -1.6, 0.4, 2.2, -4.9, () -> waitWork(context, 1, 9));
        for (int beat : new int[] { 2, 3 })
            for (int tick : new int[] { 3, 9 })
                shot(context, server, "beat-" + beat + "-" + tick, 1.9, 1.2, -1.6, 0.4, 2.2, -4.9, () -> waitWork(context, beat, tick));
        shot(context, server, "sew-6", 1.9, 1.2, -1.6, 0.4, 2.2, -4.9, () -> waitWork(context, 6, 9));
        shot(context, server, "sew-7", -1.2, 1.3, -2.1, 0.4, 2.2, -4.9, () -> waitWork(context, 7, 9));
        shot(context, server, "behind", 0.2, 2.4, -8.6, 0.4, 2.2, -4.9, () -> waitWork(context, 12, 9));
        waitForClient(context, WORK_WAIT, "The second arms should take a share of the work", minecraft -> working(minecraft, SECOND, 1, 0));
        waitFor(context, server, WORK_WAIT * 4, "A body should have all its parts and go on to the end of the rail", minecraft ->
                minecraft.overworld().getBlockEntity(DRUM) instanceof ScoreDrumTile drum && drum.run().bodies().stream()
                        .anyMatch(body -> body.parts() == 4 && drum.path().place(body.at()) == drum.path().cells().size() - 1));
        shot(context, server, "finished", 6.9, 1.3, -10.2, 9.3, 2.3, -8.2, () -> waitWork(context, 10, 4));
        shot(context, server, "shown", -0.9, 1.1, -1.4, 0.2, 2.2, -5, () -> waitWork(context, 2, 9));
        shot(context, server, "wide", 2.5, 1.4, 1.5, 2.2, 1.9, -5, () -> waitWork(context, 8, 4));
        freezeTime(server, "midnight");
        shot(context, server, "night", 2.5, 1.4, 1.5, 2.2, 1.9, -5, () -> waitWork(context, 8, 4));
        freezeTime(server, "noon");
        var hung = server.computeOnServer(minecraft -> minecraft.overworld().getBlockEntity(DRUM) instanceof ScoreDrumTile drum ? drum.run().bodies().size() : 0);
        expect(hung >= 4, "Bodies should hang behind one another, not " + hung);
    }

    private static void others(ClientGameTestContext context, TestServerContext server)
    {
        lay(context, server, "medium flesh horns beast hooks");
        shot(context, server, "hooks", 1.5, 2.0, 0.5, 1.6, 2.2, -5, () -> settled(context));
        lay(context, server, "medium flesh horns beast pressed");
        for (int tick : new int[] { 0, 2, 4, 6, 8, 11, 14, 18 })
            shot(context, server, "pull-" + tick, -1.6, 1.0, -1.4, -2.2, 2.3, -5, () -> moved(context, tick));
        shot(context, server, "drum", -2.6, 1.2, -1.2, -4.6, 1.9, -5, () -> moved(context, 5));
        for (int tick : new int[] { 2, 5 })
            shot(context, server, "corner-" + tick, 6.6, 1.4, -8.0, 9.5, 2.4, -5.2, () -> movedTo(context, DRUM.east(14).above(StationGeometry.RAIL_ROW), tick));
        for (var form : new String[] { "flesh", "earth", "metal", "wraith" })
        {
            lay(context, server, "medium " + form + " horns beast pressed");
            shot(context, server, "blank-" + form, 1.5, 1.6, 0.2, 1.6, 2.2, -5, () -> settled(context));
        }
        for (var line : new String[] { "medium earth claws+horns+arms beast", "large metal carapace+horns+legs beast", "small earth claws+spines beast",
                "medium flesh claws+horns biped", "large metal claws+eyes biped" })
        {
            lay(context, server, line + " bled");
            waitForClient(context, WORK_WAIT, "A body should be sewn on", minecraft -> working(minecraft, ARMS, 6, 9));
            shot(context, server, line.replace(' ', '-').replace('+', '-'), 1.4, 1.2, -0.8, 0.4, 2.1, -4.9, () -> waitWork(context, 8, 9));
        }
    }

    private static void inHand(ClientGameTestContext context, TestServerContext server)
    {
        hideGui(context, false);
        server.runCommand("item replace entity @a hotbar.0 with voidheart:score_drum");
        server.runCommand("item replace entity @a hotbar.1 with voidheart:hook_rail 16");
        server.runCommand("item replace entity @a hotbar.2 with voidheart:grafting_arms");
        server.runCommand("item replace entity @a hotbar.3 with voidheart:frame_press");
        server.runCommand("item replace entity @a hotbar.4 with voidheart:blood_vat");
        server.runCommand("item replace entity @a hotbar.5 with voidheart:quickening_kiln");
        server.runCommand("item replace entity @a hotbar.6 with voidheart:armoury");
        aimFrom(context, server, 0.5, Y, 8.5, 0.5, Y + 1.5, 20);
        for (int slot = 0; slot < 7; slot++)
        {
            int held = slot;
            server.runOnServer(minecraft -> player(minecraft).getInventory().setSelectedSlot(held));
            context.runOnClient(minecraft -> minecraft.player.getInventory().setSelectedSlot(held));
            context.waitTicks(15);
            context.takeScreenshot(TestScreenshotOptions.of("line-held-" + slot).withSize(WIDE, HIGH));
        }
        hideGui(context, true);
    }

    /** What a line hung with as many bodies as it takes costs to draw, against the same stations with their drum gone, in real time. */
    private static void cost(ClientGameTestContext context, TestServerContext server)
    {
        lay(context, server, "medium flesh claws+horns+spines+legs beast bled");
        server.runCommand("execute as @a at @s run voidheart conquest line beats 600");
        waitFor(context, server, WORK_WAIT, "The line should fill up and stop", minecraft ->
                minecraft.overworld().getBlockEntity(DRUM) instanceof ScoreDrumTile drum && drum.run().beats() > 0 && !drum.run().running());
        aimFrom(context, server, 2.5, Y + 1.4, 1.5, 2.2, Y + 1.9, -5);
        context.waitTicks(20);
        int hung = context.computeOnClient(minecraft -> drum(minecraft).run().bodies().size());
        context.takeScreenshot(TestScreenshotOptions.of("line-full").withSize(WIDE, HIGH));
        double full = frame(context);
        server.runCommand("setblock " + DRUM.getX() + " " + DRUM.getY() + " " + DRUM.getZ() + " air");
        context.waitTicks(20);
        double bare = frame(context);
        VoidHeart.LOGGER.info(String.format(Locale.ROOT, "COST a line of %d bodies: %.2f ms a frame, %.2f without its drum", hung, full, bare));
    }

    private static double frame(ClientGameTestContext context)
    {
        context.waitTicks(20);
        long start = System.nanoTime();
        context.waitTicks(FRAMES);
        return (System.nanoTime() - start) / 1e6 / FRAMES;
    }

    private static @Nullable ScoreDrumTile drum(Minecraft minecraft)
    {
        return minecraft.level != null && minecraft.level.getBlockEntity(DRUM) instanceof ScoreDrumTile drum ? drum : null;
    }

    private static @Nullable HungBody at(ScoreDrumTile drum, BlockPos foot)
    {
        return drum.run().bodies().stream().filter(body -> body.at().equals(foot.above(StationGeometry.RAIL_ROW))).findFirst().orElse(null);
    }

    private static long since(Minecraft minecraft, ScoreDrumTile drum)
    {
        return minecraft.level.getGameTime() - drum.heardAt();
    }

    private static boolean working(Minecraft minecraft, BlockPos foot, int beat, int tick)
    {
        var drum = drum(minecraft);
        var body = drum == null ? null : at(drum, foot);
        return body != null && body.worked() == beat && since(minecraft, drum) >= tick;
    }

    private static void waitWork(ClientGameTestContext context, int beat, int tick)
    {
        waitForClient(context, WORK_WAIT, "The arms should come to beat " + beat, minecraft -> working(minecraft, ARMS, beat, tick) && since(minecraft, drum(minecraft)) <= tick + 1);
    }

    /** Waits until a beat has just moved something along. */
    private static void moved(ClientGameTestContext context, int tick)
    {
        waitForClient(context, WORK_WAIT, "Something should go on along the rail", minecraft -> drum(minecraft) != null && since(minecraft, drum(minecraft)) == tick
                && drum(minecraft).run().bodies().stream().anyMatch(HungBody::moved));
    }

    private static void movedTo(ClientGameTestContext context, BlockPos cell, int tick)
    {
        waitForClient(context, WORK_WAIT, "A body should come to " + cell, minecraft -> drum(minecraft) != null && since(minecraft, drum(minecraft)) == tick
                && drum(minecraft).run().bodies().stream().anyMatch(body -> body.moved() && body.at().equals(cell)));
    }

    private static void settled(ClientGameTestContext context)
    {
        waitForClient(context, WORK_WAIT, "Several should hang on it", minecraft -> drum(minecraft) != null && drum(minecraft).run().bodies().size() >= 5
                && since(minecraft, drum(minecraft)) > 4);
    }

    private static void shot(ClientGameTestContext context, TestServerContext server, String name, double x, double up, double z, double atX, double atUp, double atZ, Runnable until)
    {
        aimFrom(context, server, x, Y + up, z, atX, Y + atUp, atZ);
        until.run();
        context.takeScreenshot(TestScreenshotOptions.of("line-" + name).withSize(WIDE, HIGH));
    }
}
