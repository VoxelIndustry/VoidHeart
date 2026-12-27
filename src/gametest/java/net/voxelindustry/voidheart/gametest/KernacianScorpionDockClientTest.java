package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.palatine.seneschal.Courts;
import net.voxelindustry.voidheart.common.content.scorpion.FoldedScorpionItem;
import net.voxelindustry.voidheart.common.content.scorpion.KernacianScorpion;
import net.voxelindustry.voidheart.common.content.scorpion.ScorpionBook;
import net.voxelindustry.voidheart.common.content.scorpion.ScorpionContent;
import net.voxelindustry.voidheart.common.content.scorpion.ScorpionDockBlock;
import net.voxelindustry.voidheart.common.content.scorpion.ScorpionDockTile;
import net.voxelindustry.voidheart.common.content.scorpion.Scorpions;
import net.voxelindustry.voidheart.common.energy.creative.CreativeEnergyContent;
import net.voxelindustry.voidheart.common.energy.machine.MachinePower;
import net.voxelindustry.voidheart.common.energy.storage.RubrumBalance;
import net.voxelindustry.voidheart.common.energy.storage.RubrumCellItem;
import net.voxelindustry.voidheart.common.energy.storage.RubrumContent;
import net.voxelindustry.voidheart.common.world.palatine.Palatine;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.UUID;
import java.util.function.Function;

import static net.voxelindustry.voidheart.common.content.scorpion.ScorpionBalance.*;
import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * What keeps a Kernacian Scorpion its owner's, worked by hand: folded up and unfolded with its charge, a dock set down that fills it and becomes its home,
 * a cell set in it, called home from where it stands, from a pack and from land nobody has near, lost to the abyss with its dock and without one, refused
 * before the bosses, and all of it kept through a reload.
 */
public class KernacianScorpionDockClientTest implements FabricClientGameTest
{
    private static final int      SHOT_WIDTH = 1280, SHOT_HEIGHT = 720;
    private static final int      LET_OFF = 25;
    private static final BlockPos DOCK = new BlockPos(0, FLAT_FEET, 8), WELL = new BlockPos(6, FLAT_FEET, 12), FAR = new BlockPos(3000, FLAT_FEET, 0);

    @Override
    public void runTest(ClientGameTestContext context)
    {
        TestWorldSave save;
        try (var world = context.worldBuilder().create())
        {
            save = world.getWorldSave();
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamerule spawn_mobs false");
            context.waitTicks(20);
            var saved = saveClient(context);
            try
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                hideGui(context, true);
                folds(context, server);
                strangers(context, server);
                docks(context, server);
                cells(context, server);
                called(context, server);
                left(context, server);
                abyss(context, world, server);
                bosses(context, world, server);
                laidAgain(context, server);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
        try (var world = save.open())
        {
            world.getConnection().waitForChunksRender();
            context.waitTicks(20);
            var server = world.getServer();
            var kept = kept(server);
            expect(kept != null && !kept.lost() && kept.dock().isPresent(), "A reload should keep whose it is and its home, it has " + kept);
            expect(server.computeOnServer(minecraft -> theirs(minecraft).charge()) == 123_456, "A reload should keep its charge");
            expect(server.computeOnServer(minecraft -> theirs(minecraft).answersTo(player(minecraft))), "A reload should keep its owner");
        }
    }

    private static void shoot(ClientGameTestContext context, String name)
    {
        context.takeScreenshot(TestScreenshotOptions.of("scorpion-dock-" + name).withSize(SHOT_WIDTH, SHOT_HEIGHT));
    }

    // What is asked ---------------------------------------------------------------------------------------------------

    private static ScorpionBook.@Nullable Kept kept(TestServerContext server)
    {
        return server.computeOnServer(minecraft -> Scorpions.get(minecraft).book().of(player(minecraft).getUUID()));
    }

    /** The one body that is the player's scorpion, standing somewhere loaded. */
    private static KernacianScorpion theirs(MinecraftServer minecraft)
    {
        var kept = Scorpions.get(minecraft).book().of(player(minecraft).getUUID());
        var body = kept == null ? null : Scorpions.standing(minecraft, kept.body());
        if (body == null)
            throw new AssertionError("The player's scorpion should stand somewhere, the book has " + kept);
        return body;
    }

    private static <T> T ask(TestServerContext server, Function<KernacianScorpion, T> what)
    {
        return server.computeOnServer(minecraft -> what.apply(theirs(minecraft)));
    }

    private static List<KernacianScorpion> all(MinecraftServer minecraft)
    {
        var level = player(minecraft).level();
        return level.getEntitiesOfClass(KernacianScorpion.class, player(minecraft).getBoundingBox().inflate(80), scorpion -> !scorpion.isRemoved());
    }

    private static int count(TestServerContext server)
    {
        return server.computeOnServer(minecraft -> all(minecraft).size());
    }

    private static ItemStack held(MinecraftServer minecraft)
    {
        return player(minecraft).getMainHandItem();
    }

    private static boolean folded(MinecraftServer minecraft)
    {
        return player(minecraft).getInventory().contains(stack -> stack.is(ScorpionContent.FOLDED_SCORPION));
    }

    private static ScorpionDockTile dock(MinecraftServer minecraft)
    {
        if (minecraft.overworld().getBlockEntity(DOCK) instanceof ScorpionDockTile dock)
            return dock;
        throw new AssertionError("The dock should lie there");
    }

    // What is done ----------------------------------------------------------------------------------------------------

    private static void spawn(ClientGameTestContext context, TestServerContext server, double x, double z, int charge)
    {
        server.runCommand("clear @a");
        tp(server, x, FLAT_FEET, z - 5);
        context.waitTicks(3);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            Scorpions.stand(player.level(), new Vec3(x, FLAT_FEET, z), 0, player.getUUID(), charge);
        });
        context.waitTicks(UNFOLD_TICKS + 5);
    }

    private static void sneakUse(ClientGameTestContext context)
    {
        context.getInput().holdKey(options -> options.keyShift);
        context.waitTicks(3);
        rightClick(context);
        context.getInput().releaseKey(options -> options.keyShift);
        context.waitTicks(1);
    }

    private static void aimAt(ClientGameTestContext context, TestServerContext server, Aim aim)
    {
        aimCamera(server, aim.x - 3.6, aim.y, aim.z, aim.x, aim.y + 1, aim.z);
        context.waitTicks(5);
    }

    private record Aim(double x, double y, double z) {}

    private static Aim aim(TestServerContext server)
    {
        return ask(server, scorpion -> new Aim(scorpion.getX(), scorpion.getY(), scorpion.getZ()));
    }

    // The scenes ------------------------------------------------------------------------------------------------------

    private static void folds(ClientGameTestContext context, TestServerContext server)
    {
        clearScene(server);
        clearArea(server, 0);
        server.runCommand("gamemode survival @a");
        spawn(context, server, 0, 0, 400_000);
        var body = kept(server).body();
        aimAt(context, server, aim(server));
        sneakUse(context);
        waitFor(context, server, 5, "Sneaking with an empty hand should fold it", minecraft -> theirs(minecraft).fold(1) > 0);
        aimFrom(context, server, 6, FLAT_FEET + 1.5, 4.5, 0, FLAT_FEET + 1, 0, 1);
        for (float at : new float[] { 0.35F, 0.6F, 0.8F })
        {
            waitFor(context, server, FOLD_TICKS, "It should go on folding", minecraft -> theirs(minecraft).fold(1) >= at);
            shoot(context, "folding-" + Math.round(at * 100));
        }
        waitFor(context, server, FOLD_TICKS, "Folded, it should come to whoever folded it", KernacianScorpionDockClientTest::folded);
        expect(count(server) == 0, "Nothing should be left standing");
        server.runOnServer(minecraft ->
        {
            var stack = held(minecraft);
            expect(stack.is(ScorpionContent.FOLDED_SCORPION), "It should be in the empty hand, there is " + stack);
            expect(FoldedScorpionItem.of(stack).charge() == 400_000, "It should keep its charge, it has " + FoldedScorpionItem.of(stack).charge());
        });
        expect(!kept(server).body().equals(body), "Folded it should have a new body");

        // Under a low roof it has no room
        server.runCommand("fill -5 " + (FLAT_FEET + 2) + " -5 5 " + (FLAT_FEET + 2) + " 5 stone");
        aimCamera(server, 0, FLAT_FEET, -3, 0, FLAT_FEET, 0);
        context.waitTicks(5);
        rightClick(context);
        expect(server.computeOnServer(KernacianScorpionDockClientTest::folded) && count(server) == 0, "It shouldn't unfold under a low roof");
        expect(overlay(context).contains("room"), "It should say it has no room, not: " + overlay(context));
        server.runCommand("fill -5 " + (FLAT_FEET + 2) + " -5 5 " + (FLAT_FEET + 2) + " 5 air");
        context.waitTicks(3);

        hideGui(context, false);
        shoot(context, "in-hand");
        hideGui(context, true);
        rightClick(context);
        waitFor(context, server, 10, "Used on the ground it should unfold", minecraft -> all(minecraft).size() == 1);
        expect(!server.computeOnServer(KernacianScorpionDockClientTest::folded), "It should be out of the hand");
        aimFrom(context, server, 6, FLAT_FEET + 1.5, 4.5, 0, FLAT_FEET + 1, 0, 1);
        waitFor(context, server, UNFOLD_TICKS, "It should unfold", minecraft -> theirs(minecraft).fold(1) < 0.5F);
        shoot(context, "unfolding");
        expect(!server.computeOnServer(minecraft -> player(minecraft).startRiding(theirs(minecraft))), "Half folded it shouldn't be ridden");
        waitFor(context, server, UNFOLD_TICKS, "It should stand up", minecraft -> theirs(minecraft).fold(1) <= 0);
        expect(ask(server, KernacianScorpion::charge) == 400_000, "Unfolded it should have its charge");
        aimAt(context, server, aim(server));
        rightClick(context);
        waitFor(context, server, 20, "Unfolded it should be ridden", minecraft -> player(minecraft).getVehicle() == theirs(minecraft));
        server.runCommand("ride @p dismount");
        context.waitTicks(5);

        // One not yet anyone's stays folded for somebody who has one
        server.runCommand("give @a voidheart:folded_scorpion");
        aimCamera(server, 9, FLAT_FEET, 6, 9, FLAT_FEET, 9);
        context.waitTicks(5);
        rightClick(context);
        expect(count(server) == 1, "Nobody should have two");
        server.runCommand("clear @a");
    }

    private static void strangers(ClientGameTestContext context, TestServerContext server)
    {
        spawn(context, server, 0, 0, CAPACITY);
        server.runOnServer(minecraft ->
        {
            var scorpion = theirs(minecraft);
            var other = new UUID(7, 7);
            scorpion.setOwner(other);
            Scorpions.get(minecraft).write().embody(other, scorpion.getUUID());
        });
        var at = server.computeOnServer(minecraft -> all(minecraft).getFirst().position());
        aimAt(context, server, new Aim(at.x, at.y, at.z));
        rightClick(context);
        expect(server.computeOnServer(minecraft -> player(minecraft).getVehicle() == null), "It shouldn't take a stranger at the front");
        expect(overlay(context).contains("answer"), "It should say it doesn't answer to them, not: " + overlay(context));
        sneakUse(context);
        context.waitTicks(5);
        expect(server.computeOnServer(minecraft -> all(minecraft).getFirst().fold(1) == 0), "A stranger shouldn't fold it");
        server.runOnServer(minecraft -> all(minecraft).forEach(net.minecraft.world.entity.Entity::discard));
    }

    private static void docks(ClientGameTestContext context, TestServerContext server)
    {
        clearArea(server, 0);
        server.runCommand("clear @a");
        server.runCommand("give @a voidheart:scorpion_dock");
        aimCamera(server, 0.5, FLAT_FEET, 5, 0.5, FLAT_FEET, 8.5);
        context.waitTicks(5);
        rightClick(context);
        expect(pieces(server) == 9, "A dock should be nine pieces, there are " + pieces(server));
        aimFrom(context, server, 0.5, FLAT_FEET + 3, 4.5, 0.5, FLAT_FEET, 8.5);
        shoot(context, "plate");

        server.runOnServer(minecraft -> Scorpions.stand(minecraft.overworld(), ScorpionDockBlock.standAt(DOCK), 180, player(minecraft).getUUID(), 0));
        context.waitTicks(UNFOLD_TICKS + 30);
        expect(server.computeOnServer(minecraft -> dock(minecraft).power()) == MachinePower.UNPOWERED, "Away from any field a dock should have nothing to give");
        expect(ask(server, KernacianScorpion::charge) == 0, "Away from any field it should stay empty");
        var home = kept(server).dock();
        expect(home.isPresent() && home.get().pos().equals(DOCK), "The dock it stands on should be its home, it has " + home);

        server.runOnServer(minecraft -> minecraft.overworld().setBlockAndUpdate(WELL, CreativeEnergyContent.CREATIVE_VOID_WELL.defaultBlockState()));
        context.waitTicks(30);
        int before = ask(server, KernacianScorpion::charge);
        context.waitTicks(40);
        int filled = ask(server, KernacianScorpion::charge) - before;
        System.out.println("Scorpion dock put in " + filled + " in 40 ticks");
        expect(Math.abs(filled - 40 * DOCK_INTAKE) <= DOCK_INTAKE, "A dock should fill it at its pace, it put in " + filled);
        expect(server.computeOnServer(minecraft -> minecraft.overworld().getBlockState(DOCK.offset(1, 0, 1)).getValue(ScorpionDockBlock.LIT)), "Filling, its plate should be lit");
        aimFrom(context, server, 5.5, FLAT_FEET + 3.5, 3.5, 0.5, FLAT_FEET + 0.8, 8.5);
        shoot(context, "filling");
        server.runCommand("time set midnight");
        context.waitTicks(3);
        shoot(context, "filling-night");
        server.runCommand("time set noon");
        server.runOnServer(minecraft -> theirs(minecraft).setCharge(CAPACITY - 100));
        context.waitTicks(30);
        expect(ask(server, KernacianScorpion::charge) == CAPACITY, "It should fill to the brim");
        expect(!server.computeOnServer(minecraft -> minecraft.overworld().getBlockState(DOCK).getValue(ScorpionDockBlock.LIT)), "Full, the plate should go dark");
        server.runCommand("setblock " + WELL.getX() + " " + WELL.getY() + " " + WELL.getZ() + " air");
    }

    private static int pieces(TestServerContext server)
    {
        return server.computeOnServer(minecraft ->
        {
            int pieces = 0;
            for (var pos : BlockPos.betweenClosed(DOCK.offset(-2, 0, -2), DOCK.offset(2, 0, 2)))
                if (minecraft.overworld().getBlockState(pos).is(ScorpionContent.DOCK))
                    pieces++;
            return pieces;
        });
    }

    private static int docksDropped(TestServerContext server)
    {
        return server.computeOnServer(minecraft -> minecraft.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(DOCK).inflate(6),
                item -> item.getItem().is(ScorpionContent.DOCK.asItem())).stream().mapToInt(item -> item.getItem().getCount()).sum());
    }

    private static void cells(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("gamemode survival @a");
        spawn(context, server, 0, -6, 0);
        server.runOnServer(minecraft -> player(minecraft).setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, RubrumCellItem.full()));
        aimAt(context, server, aim(server));
        rightClick(context);
        waitFor(context, server, 10, "A cell should go into it", minecraft -> !theirs(minecraft).cell().isEmpty());
        expect(server.computeOnServer(minecraft -> held(minecraft).isEmpty()), "The cell should leave the hand");
        context.waitTicks(60);
        int half = ask(server, KernacianScorpion::charge);
        expect(half > 40 * CELL_INTAKE && half < RubrumBalance.CELL_CAPACITY, "It should drink slowly, it has " + half);
        // Boarded, it waits
        rightClick(context);
        waitFor(context, server, 10, "It should be ridden with a cell in it", minecraft -> player(minecraft).getVehicle() != null);
        context.waitTicks(5);
        int aboard = ask(server, KernacianScorpion::charge);
        context.waitTicks(20);
        expect(ask(server, KernacianScorpion::charge) <= aboard, "It shouldn't fill while it is ridden");
        server.runCommand("ride @p dismount");
        waitFor(context, server, 220, "Drained, the cell should come back empty", minecraft -> theirs(minecraft).cell().isEmpty());
        int full = ask(server, KernacianScorpion::charge);
        expect(Math.abs(full - RubrumBalance.CELL_CAPACITY) < 1_000, "A cell should put in all it holds, it has " + full);
        expect(server.computeOnServer(minecraft -> player(minecraft).getInventory()
                .contains(stack -> stack.is(RubrumContent.RUBRUM_CELL) && RubrumCellItem.charge(stack) == 0)), "The empty cell should come back to the hands");
    }

    /** Uses the dock's edge with an empty hand. */
    private static void use(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("clear @a");
        aimCamera(server, 0.5, FLAT_FEET, 5, 0.5, FLAT_FEET + 0.1, 7.5);
        context.waitTicks(5);
        rightClick(context);
    }

    private static void called(ClientGameTestContext context, TestServerContext server)
    {
        // It stands south of the dock, where the last scene left it
        var body = kept(server).body();
        use(context, server);
        expect(kept(server).body().equals(body), "Asked once a dock should only ask back");
        expect(overlay(context).contains("again"), "It should ask back, not: " + overlay(context));
        rightClick(context);
        waitFor(context, server, 10, "Asked twice it should call it home", minecraft -> theirs(minecraft).position().distanceTo(ScorpionDockBlock.standAt(DOCK)) < 0.1);
        context.waitTicks(3);
        expect(count(server) == 1, "Called home it should be gone from where it was, there are " + count(server));
        expect(ask(server, KernacianScorpion::charge) == 0, "Called home its core should be dark");

        // Out of a pack
        server.runCommand("clear @a");
        spawn(context, server, 0, -6, CAPACITY);
        server.runOnServer(minecraft -> theirs(minecraft).foldNow());
        waitFor(context, server, 5, "It should be folded", minecraft -> all(minecraft).isEmpty());
        server.runCommand("clear @a");
        server.runOnServer(minecraft ->
        {
            var kept = Scorpions.get(minecraft).book().of(player(minecraft).getUUID());
            minecraft.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(DOCK).inflate(40)).forEach(net.minecraft.world.entity.Entity::discard);
            player(minecraft).getInventory().setItem(20, FoldedScorpionItem.holding(kept.owner(), kept.body(), CAPACITY));
        });
        aimCamera(server, 0.5, FLAT_FEET, 5, 0.5, FLAT_FEET + 0.1, 7.5);
        context.waitTicks(25);
        expect(server.computeOnServer(KernacianScorpionDockClientTest::folded), "Until it is called the folded one should stay");
        rightClick(context);
        rightClick(context);
        waitFor(context, server, 10, "It should come home out of a pack", minecraft -> all(minecraft).size() == 1);
        waitFor(context, server, 25, "What was folded should fall to dust", minecraft -> !folded(minecraft));
    }

    /** Left where nobody is near, it comes home all the same, and what stood there is gone once somebody comes back. */
    private static void left(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("gamemode creative @a");
        server.runCommand("tp @a " + FAR.getX() + " " + FAR.getY() + " " + FAR.getZ());
        context.waitTicks(20);
        spawn(context, server, FAR.getX() + 0.5, 0.5, CAPACITY);
        var body = kept(server).body();
        server.runCommand("tp @a 0.5 " + FLAT_FEET + " 0.5");
        waitFor(context, server, 600, "The far land should be let go", minecraft -> Scorpions.standing(minecraft, body) == null);
        expect(!kept(server).lost(), "Let go with its land it isn't lost");
        use(context, server);
        rightClick(context);
        waitFor(context, server, 10, "It should come home from land nobody has near", minecraft -> theirs(minecraft).position().distanceTo(ScorpionDockBlock.standAt(DOCK)) < 0.1);
        server.runCommand("tp @a " + FAR.getX() + " " + FAR.getY() + " " + FAR.getZ());
        context.waitTicks(60);
        expect(count(server) == 0, "Nothing should be left of it where it was");
        server.runCommand("tp @a 0.5 " + FLAT_FEET + " 0.5");
        context.waitTicks(40);
    }

    private static void enter(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server)
    {
        server.runCommand("execute as @a run voidheart palatine enter");
        context.waitTicks(20);
        world.getConnection().waitForChunksRender(false, 2400);
    }

    private static void leave(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server)
    {
        server.runCommand("execute as @a at @s run voidheart palatine leave");
        context.waitTicks(20);
        server.runCommand("execute in minecraft:overworld run tp @a 0.5 " + FLAT_FEET + " 0.5");
        world.getConnection().waitForChunksRender();
        context.waitTicks(10);
    }

    private static void abyss(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server)
    {
        enter(context, world, server);
        server.runCommand("execute as @a at @s run voidheart scorpion spawn");
        context.waitTicks(5);
        server.runCommand("gamemode survival @a");
        expect(server.computeOnServer(minecraft -> player(minecraft).startRiding(theirs(minecraft))), "It should be ridden in the halls");
        server.runOnServer(minecraft ->
        {
            var scorpion = theirs(minecraft);
            scorpion.teleportTo(scorpion.getX(), Palatine.MIN_Y - 3, scorpion.getZ());
        });
        waitFor(context, server, 40, "Past the halls' floor it should be lost", minecraft -> Scorpions.get(minecraft).book().of(player(minecraft).getUUID()).lost());
        waitFor(context, server, 100, "The abyss should have its rider", minecraft -> !player(minecraft).isAlive());
        context.waitTicks(5);
        server.runCommand("gamemode creative @a");
        context.runOnClient(minecraft -> minecraft.player.respawn());
        waitFor(context, server, 100, "Its rider should respawn", minecraft -> player(minecraft).isAlive());
        context.waitTicks(20);
        context.runOnClient(minecraft -> minecraft.gui.setScreen(null));
        server.runCommand("execute in minecraft:overworld run tp @a 0.5 " + FLAT_FEET + " 0.5");
        world.getConnection().waitForChunksRender();
        waitFor(context, server, 60, "It should stand on its dock again", minecraft -> theirs(minecraft).position().distanceTo(ScorpionDockBlock.standAt(DOCK)) < 0.1);
        expect(ask(server, KernacianScorpion::charge) == 0, "Back from the abyss its core should be dark");
    }

    private static void bosses(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server)
    {
        enter(context, world, server);
        server.runCommand("execute as @a run voidheart palatine forge");
        context.waitTicks(20);
        world.getConnection().waitForChunksRender(false, 2400);
        server.runOnServer(minecraft -> expect(Scorpions.barred(player(minecraft).level(), player(minecraft).position()),
                "The forge should be barred to it at " + player(minecraft).position() + " in " + player(minecraft).level().dimension().identifier()));
        server.runCommand("clear @a");
        server.runOnServer(minecraft ->
        {
            Scorpions.get(minecraft).write().embody(player(minecraft).getUUID(), new UUID(3, 3));
            player(minecraft).setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, FoldedScorpionItem.holding(player(minecraft).getUUID(), new UUID(3, 3), CAPACITY));
        });
        context.runOnClient(minecraft -> minecraft.player.setXRot(60));
        context.waitTicks(5);
        rightClick(context);
        expect(server.computeOnServer(KernacianScorpionDockClientTest::folded) && count(server) == 0, "It shouldn't unfold in the forge");
        expect(overlay(context).contains("kneels"), "It should say so, not: " + overlay(context));

        enter(context, world, server);
        server.runCommand("execute as @a at @s run voidheart palatine seneschal");
        context.waitTicks(20);
        world.getConnection().waitForChunksRender(false, 2400);
        server.runCommand("execute as @a at @s run voidheart scorpion spawn");
        context.waitTicks(5);
        server.runCommand("gamemode survival @a");
        expect(server.computeOnServer(minecraft -> player(minecraft).startRiding(theirs(minecraft))), "It should be ridden before a statue at rest");
        server.runCommand("execute as @a at @s run voidheart palatine seneschal call");
        waitFor(context, server, 20, "The statue should wake", minecraft -> Courts.held(player(minecraft).level()) != null);
        waitFor(context, server, LET_OFF, "In its court it should let its riders off", minecraft -> player(minecraft).getVehicle() == null);
        server.runCommand("gamemode creative @a");
        server.runCommand("execute as @a at @s run voidheart palatine seneschal reset");
        leave(context, world, server);
    }

    /** Broken by its edge the dock is taken up whole; with none left what is lost waits, and stands on the next set down. */
    private static void laidAgain(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("gamemode survival @a");
        server.runCommand("clear @a");
        server.runOnServer(minecraft ->
        {
            all(minecraft).forEach(net.minecraft.world.entity.Entity::discard);
            player(minecraft).gameMode.destroyBlock(DOCK.offset(1, 0, -1));
        });
        context.waitTicks(3);
        expect(pieces(server) == 0, "Broken by its edge the whole dock should go, there are " + pieces(server));
        expect(kept(server).dock().isEmpty(), "Its dock gone it should have no home");
        expect(docksDropped(server) == 0, "Broken by its edge without a pickaxe it should drop nothing, as by its middle");
        server.runCommand("give @a voidheart:scorpion_dock");
        aimCamera(server, 0.5, FLAT_FEET, 5, 0.5, FLAT_FEET, 8.5);
        context.waitTicks(5);
        rightClick(context);
        waitFor(context, server, 30, "The dock should be set down again", minecraft -> minecraft.overworld().getBlockState(DOCK).is(ScorpionContent.DOCK));
        server.runOnServer(minecraft -> minecraft.overworld().destroyBlock(DOCK.offset(-1, 0, 1), true));
        context.waitTicks(3);
        expect(pieces(server) == 0, "A piece taken by no player should take the whole dock, there are " + pieces(server));
        expect(docksDropped(server) == 1, "The dock should drop once, there are " + docksDropped(server));
        server.runCommand("kill @e[type=item]");
        spawn(context, server, 0, -6, CAPACITY);
        server.runOnServer(minecraft -> theirs(minecraft).lose());
        context.waitTicks(3);
        expect(kept(server).lost() && count(server) == 0, "It should be lost");
        expect(overlay(context).contains("next dock"), "Its owner should hear it waits for a dock, not: " + overlay(context));
        server.runCommand("clear @a");
        server.runCommand("give @a voidheart:scorpion_dock");
        aimCamera(server, 0.5, FLAT_FEET, 5, 0.5, FLAT_FEET, 8.5);
        context.waitTicks(5);
        rightClick(context);
        waitFor(context, server, 30, "It should stand on the next dock its owner sets down", minecraft -> all(minecraft).size() == 1);
        context.waitTicks(UNFOLD_TICKS + 5);
        server.runOnServer(minecraft -> theirs(minecraft).setCharge(123_456));
        aimFrom(context, server, 5.5, FLAT_FEET + 3.5, 3.5, 0.5, FLAT_FEET + 0.8, 8.5);
        shoot(context, "home-empty");
    }
}
