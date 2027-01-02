package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.conquest.WarLean;
import net.voxelindustry.voidheart.client.render.conquest.WarTables;
import net.voxelindustry.voidheart.client.screen.PerchScreen;
import net.voxelindustry.voidheart.client.screen.WarLeanScreen;
import net.voxelindustry.voidheart.common.content.conquest.ConquestContent;
import net.voxelindustry.voidheart.common.content.conquest.daylight.Betterment;
import net.voxelindustry.voidheart.common.content.conquest.daylight.Daylight;
import net.voxelindustry.voidheart.common.content.conquest.daylight.Daylit;
import net.voxelindustry.voidheart.common.content.conquest.factory.ScoreDrumTile;
import net.voxelindustry.voidheart.common.content.conquest.haul.HaulContent;
import net.voxelindustry.voidheart.common.content.conquest.lens.AdriftWorlds;
import net.voxelindustry.voidheart.common.content.conquest.lens.DominionTable;
import net.voxelindustry.voidheart.common.content.conquest.lens.Fronts;
import net.voxelindustry.voidheart.common.content.conquest.lens.Waged;
import net.voxelindustry.voidheart.common.content.conquest.lens.Wars;
import net.voxelindustry.voidheart.common.content.conquest.muster.MusterBalance;
import net.voxelindustry.voidheart.common.content.conquest.muster.MusterContent;
import net.voxelindustry.voidheart.common.content.conquest.muster.PerchMenu;
import net.voxelindustry.voidheart.common.content.conquest.muster.PerchTile;
import net.voxelindustry.voidheart.common.content.conquest.portal.ConquestCoreTile;
import net.voxelindustry.voidheart.common.content.oculus.OculusTableStructure;
import net.voxelindustry.voidheart.common.content.oculus.OculusTableTile;

import java.util.List;
import java.util.Optional;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * What Firstlight buys for a war, each set by hand: a drum's stations quicker, a perch's squads greater, land beyond a core drinking faster for the same
 * essence, and a table fighting a second war and then a third, turned from one to the other by their globes, the plate for the worlds adrift and a blow on
 * a world at war. All of it is left and come back to, then taken up and given back.
 */
public class ConquestDaylightClientTest implements FabricClientGameTest
{
    private static final int      Y      = FLAT_FEET;
    private static final BlockPos TABLE  = new BlockPos(0, Y, 0), ANCHOR = TABLE.offset(-1, 0, -1), PERCH = new BlockPos(9, Y, 0);
    private static final double   MIDDLE = 0.5;
    private static final int      WIDE   = 1280, HIGH = 720, PERCH_W = 248, PERCH_H = 236;
    private static final int      SENT   = 60, WAIT = 1200, TIMED = 400;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        TestWorldSave save;
        var saved = saveClient(context);
        try (var world = context.worldBuilder().create())
        {
            save = world.getWorldSave();
            var server = world.getServer();
            try
            {
                world.getConnection().waitForChunksRender();
                freezeTime(server, "midnight");
                server.runCommand("gamerule spawn_mobs false");
                server.runCommand("gamemode creative @a");
                server.runCommand("fill -26 " + FLAT_GROUND + " -26 26 " + FLAT_GROUND + " 20 minecraft:polished_deepslate");
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                resize(context, WIDE, HIGH, 2);
                hideGui(context, false);
                quicker(context, server);
                greater(context, server);
                oneWar(context, server);
                deeper(context, server);
                twoWars(context, server);
                threeWars(context, server);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
        try (var world = save.open())
        {
            var server = world.getServer();
            try
            {
                world.getConnection().waitForChunksRender();
                resize(context, WIDE, HIGH, 2);
                kept(context, server);
                givenBack(context, server);
            }
            finally
            {
                server.runOnServer(minecraft -> Wars.clear());
                restoreClient(context, server, saved);
            }
        }
    }

    // A line and a perch ----------------------------------------------------------------------------------------------

    private static void quicker(ClientGameTestContext context, TestServerContext server)
    {
        stand(context, server, 7.5, -12.5, 180);
        run(server, "line lay medium flesh claws+horns biped");
        context.waitTicks(4);
        int plain = beats(context, server);
        var drum = drum(server);
        var near = new Vec3(drum.getX() + 1.2, Y, drum.getZ() + 3.4);
        var at = new Vec3(drum.getX() + 0.5, Y + 0.6, drum.getZ() + 1.6);
        set(context, server, near, at, 3, "It brightens, and nothing comes of it. You haven't studied what daylight could do here", 3);
        server.runCommand("execute as @a run voidheart research grant voidheart:borrowed_daylight");
        set(context, server, near, at, 3, "3 of 4 Firstlight: its stations will work half as fast again", 0);
        set(context, server, near, at, 5, "Its stations work half as fast again", 4);
        set(context, server, near, at, 4, "Its stations work half as fast again", 4);
        hold(server, ItemStack.EMPTY);
        context.waitTicks(30);
        shot(context, "jade-drum");
        int quick = beats(context, server);
        expect(Math.abs(plain - TIMED / 20) <= 1 && Math.abs(quick - TIMED * 3 / 40) <= 1, "A line should go from a beat a second to three in two, not from " + plain + " to " + quick + " in "
                + TIMED + " ticks");
    }

    private static int beats(ClientGameTestContext context, TestServerContext server)
    {
        var drum = drum(server);
        long from = server.computeOnServer(minecraft -> tile(minecraft, drum, ScoreDrumTile.class).run().beats());
        context.waitTicks(TIMED);
        return (int) (server.computeOnServer(minecraft -> tile(minecraft, drum, ScoreDrumTile.class).run().beats()) - from);
    }

    private static void greater(ClientGameTestContext context, TestServerContext server)
    {
        stand(context, server, PERCH.getX() + 0.5, 3.5, 180);
        server.runOnServer(minecraft ->
        {
            useOn(holding(minecraft, new ItemStack(MusterContent.PERCH)), PERCH.below());
        });
        context.waitTicks(30);
        expect(asked(context, server) == MusterBalance.MOST, "A plain perch should stop at " + MusterBalance.MOST);
        set(context, server, new Vec3(PERCH.getX() + 0.5, Y, PERCH.getZ() + 3.5), Vec3.atLowerCornerWithOffset(PERCH, 0.5, 0.15, 0.95), 6, "Its squads grow up to 16 soldiers, who fight a rank deeper", 4);
        expect(asked(context, server) == MusterBalance.GREATER, "With two Firstlight it should ask for " + MusterBalance.GREATER);
    }

    /** Asks for as many of its line's only score as it can. */
    private static int asked(ClientGameTestContext context, TestServerContext server)
    {
        hold(server, ItemStack.EMPTY);
        aimFrom(context, server, PERCH.getX() + 0.5, Y, PERCH.getZ() + 3.5, PERCH.getX() + 0.5, Y + 0.3, PERCH.getZ() + 0.6, 4);
        rightClick(context);
        waitForClient(context, SENT, "The perch's screen should open", minecraft -> minecraft.gui.screen() instanceof PerchScreen);
        waitForClient(context, WAIT, "And know of its line's score", minecraft -> minecraft.player.containerMenu instanceof PerchMenu menu && !menu.sight().rows().isEmpty());
        context.waitTicks(4);
        var more = context.computeOnClient(minecraft -> new int[] { (minecraft.getWindow().getGuiScaledWidth() - PERCH_W) / 2 + 116, (minecraft.getWindow().getGuiScaledHeight() - PERCH_H) / 2 + 29 });
        for (int press = 0; press < MusterBalance.GREATER + 2; press++)
            click(context, more);
        context.waitTicks(4);
        int asked = server.computeOnServer(minecraft -> tile(minecraft, PERCH, PerchTile.class).roll().total());
        shot(context, "perch-" + asked);
        context.runOnClient(minecraft -> minecraft.player.closeContainer());
        context.waitTicks(4);
        return asked;
    }

    // Wars ------------------------------------------------------------------------------------------------------------

    private static void oneWar(ClientGameTestContext context, TestServerContext server)
    {
        for (double x : new double[] { MIDDLE, MIDDLE + 13 })
        {
            stand(context, server, x, 8.5, 0);
            run(server, "portal build");
            context.waitTicks(4);
        }
        server.runCommand("fill -1 " + Y + " -1 1 " + Y + " 1 voidheart:oculus_table");
        server.runOnServer(minecraft ->
        {
            for (int x = -1; x <= 1; x++)
                for (int z = -1; z <= 1; z++)
                    OculusTableStructure.getTile(minecraft.overworld(), TABLE.offset(x, 0, z)).setOwner(Optional.of(player(minecraft).getUUID()));
        });
        // Past the plates a table with no lens lays on its near side
        aimFrom(context, server, MIDDLE, Y, 3.1, MIDDLE, Y + 0.5, -0.2, 6);
        use(context, server, new ItemStack(HaulContent.FIRSTLIGHT, 5));
        expect(server.computeOnServer(minecraft -> player(minecraft).getMainHandItem().getCount()) == 5, "A table with no Dominion Lens takes no Firstlight");
        use(context, server, new ItemStack(ConquestContent.DOMINION_LENS));
        expect(server.computeOnServer(minecraft -> tile(minecraft, TABLE, OculusTableTile.class).getView().dominion()), "The lens should be set in it");
        strikes(context, server, 0);
        waitFor(context, server, WAIT, "A first war should begin from the plain table", minecraft -> wars(minecraft).size() == 1 && seen(minecraft).shown() != null);
        waitForClient(context, WAIT, "And be shown", minecraft -> WarTables.describe(ANCHOR).contains("land shown"));
        lean(context, server);
        expectClient(context, "With no daylight in it, it can't be turned to the worlds adrift", minecraft -> screen(minecraft).driftPlate() == null);
        up(context);
    }

    /** The land drinks as much a second for a while, then again with daylight in its portal's core. */
    private static void deeper(ClientGameTestContext context, TestServerContext server)
    {
        var core = core(server, 0);
        var plain = drunk(server, core);
        expect(plain[0] > 0, "The landing should be drinking");
        var inward = server.computeOnServer(minecraft -> tile(minecraft, core, ConquestCoreTile.class).shape().inward(core));
        var at = Vec3.atCenterOf(core).add(inward.getStepX() * 0.3, 0, -0.5);
        set(context, server, new Vec3(core.getX() + 0.5 + inward.getStepX() * 0.6, Y, core.getZ() - 2.5), at, 64, "Land drinks twice as fast beyond it, for the same essence", 60);
        context.waitTicks(4);
        var deep = drunk(server, core);
        expect(Math.abs(deep[0] / plain[0] - 2) < 0.15, "The land should drink twice as fast, not " + deep[0] / plain[0] + " times");
        expect(Math.abs(deep[1] / deep[0] - plain[1] / plain[0]) < plain[1] / plain[0] * 0.15, "For the same essence, not " + deep[1] / deep[0] + " where it took " + plain[1] / plain[0]);
        hold(server, ItemStack.EMPTY);
        context.waitTicks(30);
        shot(context, "jade-core");
    }

    /** How much of its landing was steeped in ten seconds, and for how much Void. */
    private static double[] drunk(TestServerContext server, BlockPos core)
    {
        return server.computeOnServer(minecraft ->
        {
            var waged = tile(minecraft, core, ConquestCoreTile.class).waged();
            var war = waged.war();
            int landing = war.plan().landing();
            war.steepLanding(0.1);
            waged.store().take(true, Integer.MAX_VALUE);
            waged.store().take(false, Integer.MAX_VALUE);
            double before = war.steeped(landing);
            int held = waged.store().held(true);
            Wars.run(minecraft, waged, 10);
            return new double[] { war.steeped(landing) - before, held - waged.store().held(true) };
        });
    }

    private static void twoWars(ClientGameTestContext context, TestServerContext server)
    {
        front(context, server);
        setAgain(context, server, 7, "7 of 8 Firstlight: two wars will be fought from this table at once", 0);
        setAgain(context, server, 20, "Two wars can be fought from this table at once", 19);
        expect(server.computeOnServer(minecraft -> tile(minecraft, TABLE, OculusTableTile.class).daylight()) == 8, "It should take what its next step lacks and no more");
        adrift(context, server);
        shot(context, "drift-beside");
        strikes(context, server, 1);
        waitFor(context, server, WAIT, "A second war should begin beside the first", minecraft -> wars(minecraft).size() == 2 && seen(minecraft).shown() == wars(minecraft).getLast());
        server.runOnServer(minecraft -> expect(wars(minecraft).stream().map(waged -> waged.gates().getFirst().core()).distinct().count() == 2, "Each through a portal of its own"));
        turned(context, server, 1);

        lean(context, server);
        expectClient(context, "Both wars fought, there is no room to look for a third", minecraft -> screen(minecraft).driftPlate() == null && screen(minecraft).lean().fronts().size() == 2);
        long first = id(server, 0);
        click(context, context.computeOnClient(minecraft -> screen(minecraft).globe(first)));
        waitFor(context, server, SENT, "A click on the first war's globe should turn the table to it", minecraft -> seen(minecraft).shown() == wars(minecraft).getFirst());
        waitForClient(context, WAIT, "Under whoever leans over it", minecraft -> screen(minecraft).lean().shown() == first && screen(minecraft).lean().sight() != null);
        context.waitTicks(40);
        shot(context, "turned-back");
        up(context);
        for (int war = 0; war < 2; war++)
        {
            int second = server.computeOnServer(minecraft -> wars(minecraft).getLast().war().second()), which = war;
            waitFor(context, server, WAIT, "War " + which + " should go on, shown or not", minecraft -> wars(minecraft).get(which).war().second() > second + 2);
        }
    }

    private static void threeWars(ClientGameTestContext context, TestServerContext server)
    {
        front(context, server);
        setAgain(context, server, 20, "Three wars can be fought from this table at once", 4);
        setAgain(context, server, 4, "Three wars can be fought from this table at once", 4);
        adrift(context, server);
        // Two portals stand and both are taken
        strikes(context, server, 2);
        waitForClient(context, SENT, "With no portal left waiting it should say so", minecraft -> overlay(minecraft).equals("No portal of yours near here waits for a world"));
        int fought = server.computeOnServer(minecraft -> place(minecraft, wars(minecraft).getLast()));
        strikes(context, server, fought);
        waitFor(context, server, SENT, "A blow on a world at war should turn the table to it", minecraft -> seen(minecraft).shown() == wars(minecraft).getLast() && wars(minecraft).size() == 2);
        turned(context, server, 1);
    }

    private static void kept(ClientGameTestContext context, TestServerContext server)
    {
        waitFor(context, server, WAIT, "Both wars should come back", minecraft -> wars(minecraft).size() == 2 && wars(minecraft).getFirst().deep() && !wars(minecraft).getLast().deep());
        var drum = drum(server);
        server.runOnServer(minecraft ->
        {
            for (var lit : List.<Daylit>of(tile(minecraft, drum, ScoreDrumTile.class), tile(minecraft, PERCH, PerchTile.class), tile(minecraft, TABLE, OculusTableTile.class),
                    tile(minecraft, wars(minecraft).getFirst().gates().getFirst().core().pos(), ConquestCoreTile.class)))
                expect(lit.daylight() == lit.betterment().whole(), lit.betterment() + " should keep its Firstlight, not hold " + lit.daylight());
            expect(seen(minecraft).shown() == wars(minecraft).getLast(), "The table should stay turned to the second war");
            expect(tile(minecraft, PERCH, PerchTile.class).roll().total() == MusterBalance.GREATER, "The perch should still ask for " + MusterBalance.GREATER);
        });
        front(context, server);
        waitForClient(context, WAIT, "And show it", minecraft -> WarTables.describe(ANCHOR).contains("land shown"));
        hold(server, ItemStack.EMPTY);
        context.waitTicks(40);
        shot(context, "kept");
        int quick = beats(context, server);
        expect(Math.abs(quick - TIMED * 3 / 40) <= 1, "The line should still go at three beats in two seconds, not " + quick + " in " + TIMED + " ticks");
    }

    private static void givenBack(ClientGameTestContext context, TestServerContext server)
    {
        front(context, server);
        server.runOnServer(minecraft -> player(minecraft).getInventory().clearContent());
        context.getInput().holdKey(options -> options.keyShift);
        context.waitTicks(4);
        rightClick(context);
        context.getInput().releaseKey(options -> options.keyShift);
        context.waitTicks(4);
        server.runOnServer(minecraft ->
        {
            var inventory = player(minecraft).getInventory();
            expect(inventory.countItem(ConquestContent.DOMINION_LENS) == 1 && inventory.countItem(HaulContent.FIRSTLIGHT) == Betterment.LENS.whole(),
                    "Taking the lens should give all its Firstlight back, not " + inventory.countItem(HaulContent.FIRSTLIGHT));
            expect(wars(minecraft).size() == 2, "And end no war");
            useOn(holding(minecraft, new ItemStack(ConquestContent.DOMINION_LENS)), TABLE);
            expect(tile(minecraft, TABLE, OculusTableTile.class).daylight() == 0, "Set again, the lens should start dark");
            useOn(holding(minecraft, new ItemStack(HaulContent.FIRSTLIGHT, 8)), TABLE);
            expect(tile(minecraft, TABLE, OculusTableTile.class).daylight() == 8 && seen(minecraft).wars().size() == 2, "And take Firstlight, both wars still there to turn to");
            player(minecraft).setGameMode(GameType.SURVIVAL);
        });
        broken(server, TABLE, 1, 8);
        broken(server, drum(server), 1, Betterment.DRUM.whole());
        broken(server, PERCH, 1, Betterment.PERCH.whole());
        broken(server, core(server, 0), 2, Betterment.CORE.whole());
        server.runOnServer(minecraft -> expect(wars(minecraft).stream().filter(Waged::fought).count() == 1, "The war through the core broken should be lost, and the other go on"));
    }

    /** Breaks what Firstlight is set in by hand, which takes a second blow where a war is fought through it. */
    private static void broken(TestServerContext server, BlockPos pos, int blows, int firstlight)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            holding(minecraft, new ItemStack(Items.NETHERITE_PICKAXE)).teleportTo(pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 2.5);
            for (int blow = 1; blow <= blows; blow++)
                expect(player(minecraft).gameMode.destroyBlock(pos) == (blow == blows), "Blow " + blow + " of " + blows + " at " + level.getBlockState(pos));
            var dropped = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(5), item -> Daylight.is(item.getItem()));
            int given = dropped.stream().mapToInt(item -> item.getItem().getCount()).sum();
            expect(given == firstlight, "Broken, it should give " + firstlight + " Firstlight back, not " + given);
            dropped.forEach(ItemEntity::discard);
        });
    }

    // Working them ----------------------------------------------------------------------------------------------------

    private static void run(TestServerContext server, String what)
    {
        server.runCommand("execute as @a at @s run voidheart conquest " + what);
    }

    private static void stand(ClientGameTestContext context, TestServerContext server, double x, double z, int yaw)
    {
        server.runCommand("tp @a " + x + " " + Y + " " + z + " " + yaw + " 0");
        context.waitTicks(3);
    }

    private static void front(ClientGameTestContext context, TestServerContext server)
    {
        aimFrom(context, server, MIDDLE, Y, 3.1, MIDDLE, Y + 0.5, 1.2, 6);
    }

    private static void hold(TestServerContext server, ItemStack stack)
    {
        server.runOnServer(minecraft -> holding(minecraft, stack));
    }

    private static void use(ClientGameTestContext context, TestServerContext server, ItemStack stack)
    {
        hold(server, stack);
        context.waitTicks(4);
        rightClick(context);
    }

    private static ServerPlayer holding(MinecraftServer minecraft, ItemStack held)
    {
        var player = player(minecraft);
        player.getInventory().setSelectedSlot(0);
        player.getInventory().setItem(0, held);
        return player;
    }

    private static void set(ClientGameTestContext context, TestServerContext server, Vec3 from, Vec3 at, int held, String said, int left)
    {
        aimFrom(context, server, from.x, from.y, from.z, at.x, at.y, at.z, 4);
        setAgain(context, server, held, said, left);
    }

    /** Uses Firstlight on what is aimed at, in survival so that it is spent. */
    private static void setAgain(ClientGameTestContext context, TestServerContext server, int held, String said, int left)
    {
        server.runCommand("gamemode survival @a");
        use(context, server, new ItemStack(HaulContent.FIRSTLIGHT, held));
        int kept = server.computeOnServer(minecraft -> player(minecraft).getMainHandItem().getCount());
        expect(kept == left && overlay(context).equals(said), "Of " + held + " Firstlight " + left + " should be left and it say '" + said + "', not " + kept + " and '" + overlay(context) + "'");
        server.runCommand("gamemode creative @a");
        context.waitTicks(2);
    }

    private static void lean(ClientGameTestContext context, TestServerContext server)
    {
        front(context, server);
        hold(server, ItemStack.EMPTY);
        context.waitTicks(24);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        waitForClient(context, WAIT, "The view should come to rest over the table", minecraft -> minecraft.gui.screen() instanceof WarLeanScreen screen && screen.lean().over()
                && screen.lean().sight() != null);
        context.waitTicks(4);
    }

    private static void up(ClientGameTestContext context)
    {
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        waitForClient(context, SENT, "The view should go back to the player", minecraft -> !WarLean.leaning());
    }

    private static WarLeanScreen screen(Minecraft minecraft)
    {
        if (minecraft.gui.screen() instanceof WarLeanScreen screen)
            return screen;
        throw new AssertionError("The player should still be leaning over the table, found " + minecraft.gui.screen());
    }

    /** Turns the table to the worlds adrift by its plate. */
    private static void adrift(ClientGameTestContext context, TestServerContext server)
    {
        lean(context, server);
        waitForClient(context, SENT, "With room for another war there should be a way to the worlds adrift", minecraft -> screen(minecraft).driftPlate() != null);
        click(context, context.computeOnClient(minecraft -> screen(minecraft).driftPlate()));
        waitFor(context, server, SENT, "Its plate should turn the table to them", minecraft -> seen(minecraft).shown() == null && seen(minecraft).table().turned() == DominionTable.DRIFT);
        waitForClient(context, SENT, "And the view go back to the player", minecraft -> !WarLean.leaning());
    }

    /** Strikes one of the worlds adrift over the table. */
    private static void strikes(ClientGameTestContext context, TestServerContext server, int place)
    {
        hold(server, ItemStack.EMPTY);
        aimFrom(context, server, MIDDLE, Y, 2.85, MIDDLE, Y + 2, MIDDLE, 6);
        waitForClient(context, WAIT, "World " + place + " should hang over the table", minecraft -> hanging(minecraft, place) != null);
        for (int settles = 0; settles < 2; settles++)
        {
            var at = context.computeOnClient(minecraft -> hanging(minecraft, place));
            aimFrom(context, server, MIDDLE, Y, 2.85, at.x, at.y, at.z, 30);
        }
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(4);
    }

    private static Vec3 hanging(Minecraft minecraft, int place)
    {
        return WarTables.hanging(ANCHOR, place, minecraft.player.getEyePosition());
    }

    private static void turned(ClientGameTestContext context, TestServerContext server, int war)
    {
        long id = id(server, war);
        lean(context, server);
        waitForClient(context, WAIT, "The table should show war " + id, minecraft -> screen(minecraft).lean().shown() == id);
        context.waitTicks(40);
        shot(context, "turned-" + id);
        up(context);
    }

    private static void shot(ClientGameTestContext context, String name)
    {
        context.runOnClient(minecraft -> minecraft.gui.toastManager().clear());
        context.takeScreenshot(TestScreenshotOptions.of("firstlight-set-" + name).withSize(WIDE, HIGH));
    }

    private static <T> T tile(MinecraftServer minecraft, BlockPos pos, Class<T> kind)
    {
        return kind.cast(minecraft.overworld().getBlockEntity(pos));
    }

    private static BlockPos drum(TestServerContext server)
    {
        return server.computeOnServer(minecraft -> BlockPos.betweenClosedStream(-26, Y, -26, 26, Y, -6).filter(pos -> minecraft.overworld().getBlockEntity(pos) instanceof ScoreDrumTile)
                .map(BlockPos::immutable).findFirst().orElseThrow());
    }

    private static BlockPos core(TestServerContext server, int war)
    {
        return server.computeOnServer(minecraft -> wars(minecraft).get(war).gates().getFirst().core().pos());
    }

    private static List<Waged> wars(MinecraftServer minecraft)
    {
        return Wars.allOf(player(minecraft).getUUID());
    }

    private static long id(TestServerContext server, int war)
    {
        return server.computeOnServer(minecraft -> wars(minecraft).get(war).id());
    }

    private static int place(MinecraftServer minecraft, Waged waged)
    {
        var worlds = AdriftWorlds.of(minecraft, player(minecraft).getUUID()).worlds();
        int number = waged.number();
        for (int place = 0; place < worlds.size(); place++)
            if (worlds.get(place).filter(world -> world.number() == number).isPresent())
                return place;
        throw new AssertionError("A world at war should still hang over the table");
    }

    private static Fronts.Seen seen(MinecraftServer minecraft)
    {
        return Fronts.of(player(minecraft).getUUID(), OculusTableStructure.getTile(minecraft.overworld(), TABLE).getView().fronts());
    }
}
