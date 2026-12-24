package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.voxelindustry.voidheart.common.content.abomination.Abomination;
import net.voxelindustry.voidheart.common.content.abomination.FrameSize;
import net.voxelindustry.voidheart.common.content.abomination.jar.GlassJarItem;
import net.voxelindustry.voidheart.common.content.glebe.GlebeBalance;
import net.voxelindustry.voidheart.common.content.glebe.GlebeContent;
import net.voxelindustry.voidheart.common.content.glebe.GlebeSapItem;
import net.voxelindustry.voidheart.common.content.glebe.SapTemper;
import net.voxelindustry.voidheart.common.content.sin.DiggingProficiency;
import net.voxelindustry.voidheart.common.content.sin.Sin;
import net.voxelindustry.voidheart.common.content.sin.SinBalance;
import net.voxelindustry.voidheart.common.content.sin.appetite.AppetiteBalance;
import net.voxelindustry.voidheart.common.content.sin.appetite.Appetites;
import net.voxelindustry.voidheart.common.content.sin.appetite.RubbedSap;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * What sap does used as it is, by a player's own clicks. Hungry sap laid on a Ravenous pickaxe in the inventory pays for its bites before its wielder's
 * hunger, and lets one who is starved bite until it is gone, which is told. Nourishing sap mends a creature of flesh by a use on it and by a click on its
 * jar, giving the bottle back, and is kept where it would do nothing: on a whole body, and on one of metal.
 */
public class GlebeSapUsesClientTest implements FabricClientGameTest
{
    private static final int      X        = 20;
    private static final int      WALL_Z   = 3;
    private static final BlockPos WALL_MIN = new BlockPos(X, FLAT_FEET, WALL_Z);
    private static final BlockPos WALL_MAX = new BlockPos(X + 6, FLAT_FEET + 4, WALL_Z + 6);
    private static final BlockPos BITTEN   = new BlockPos(X + 3, FLAT_FEET + 2, WALL_Z);

    /** The inventory menu's first two hotbar slots, and where the first is on a 1280 by 720 window at scale 2. */
    private static final int   FIRST = 36, SECOND = 37;
    private static final int[] FIRST_AT = { 320 - 88 + 16, 180 - 83 + 150 };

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
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                resize(context, 1280, 720, 2);
                freezeTime(server, "noon");
                // Peaceful never spends exhaustion, so the bite's hunger wouldn't show
                server.runCommand("difficulty easy");
                server.runCommand("gamerule spawn_mobs false");
                server.runCommand("gamemode survival @a");
                server.runCommand("execute as @a run voidheart research grant all");
                context.waitTicks(20);
                context.runOnClient(minecraft -> minecraft.gui.toastManager().clear());
                rubbed(context, server);
                poured(context, server);
                jarred(context, server);
            }
            finally
            {
                context.runOnClient(minecraft -> minecraft.gui.setScreen(null));
                server.runCommand("gamemode creative @a");
                restoreClient(context, server, saved);
            }
        }
    }

    // Hungry sap

    private static ItemStack tool()
    {
        var stack = new ItemStack(Items.IRON_PICKAXE);
        stack.set(VoidHeartDataComponents.SIN, Sin.GLUTTONY);
        return stack;
    }

    /** Picks up what lies in the second hotbar slot and uses it on what lies in the first, as a player would with the inventory open. */
    private static void useSecondOnFirst(ClientGameTestContext context, String screenshot)
    {
        context.getInput().pressKey(options -> options.keyInventory);
        context.waitTicks(5);
        context.runOnClient(minecraft ->
        {
            int menu = minecraft.player.inventoryMenu.containerId;
            minecraft.gameMode.handleContainerInput(menu, SECOND, 0, ContainerInput.PICKUP, minecraft.player);
            minecraft.gameMode.handleContainerInput(menu, FIRST, 1, ContainerInput.PICKUP, minecraft.player);
        });
        context.waitTicks(5);
        hover(context, FIRST_AT);
        context.waitTicks(3);
        context.takeScreenshot(screenshot);
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(3);
    }

    private static void hand(MinecraftServer minecraft, ItemStack first, ItemStack second, int food)
    {
        var player = player(minecraft);
        player.getInventory().clearContent();
        player.getInventory().setItem(0, first);
        player.getInventory().setItem(1, second);
        player.getInventory().setSelectedSlot(0);
        player.getFoodData().setFoodLevel(food);
        player.getFoodData().setSaturation(food > 0 ? 5 : 0);
        player.setHealth(player.getMaxHealth());
    }

    private static boolean hasBottle(MinecraftServer minecraft)
    {
        return player(minecraft).getInventory().countItem(Items.GLASS_BOTTLE) == 1;
    }

    /** Breaks the middle of a fresh wall, and tells how many blocks went with it. */
    private static int bite(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("kill @e[type=item]");
        server.runCommand("fill " + WALL_MIN.getX() + " " + WALL_MIN.getY() + " " + WALL_MIN.getZ() + " " + WALL_MAX.getX() + " " + WALL_MAX.getY() + " " + WALL_MAX.getZ() + " stone");
        aimFrom(context, server, X + 3.5, FLAT_FEET, 0.5, BITTEN.getX() + 0.5, BITTEN.getY() + 0.5, BITTEN.getZ(), 5);
        server.runOnServer(minecraft -> player(minecraft).gameMode.destroyBlock(BITTEN));
        context.waitTicks(15);
        return server.computeOnServer(minecraft ->
        {
            int eaten = 0;
            for (var pos : BlockPos.betweenClosed(WALL_MIN, WALL_MAX))
                if (minecraft.overworld().getBlockState(pos).isAir())
                    eaten++;
            return eaten;
        });
    }

    private static float sapLeft(TestServerContext server)
    {
        return server.computeOnServer(minecraft -> Appetites.sapOn(player(minecraft).getMainHandItem()).left());
    }

    private static void rubbed(ClientGameTestContext context, TestServerContext server)
    {
        clearArea(server, X);
        tp(server, X + 3.5, FLAT_FEET, 0.5);
        context.waitTicks(10);
        int stage = 3;
        int side = 2 * DiggingProficiency.squareRadius(stage) + 1;
        int whole = side * side * DiggingProficiency.squareDepth(stage);
        server.runOnServer(minecraft ->
        {
            DiggingProficiency.set(player(minecraft), SinBalance.STAGE_STARTS[stage - 1] * SinBalance.DIGGING_DEVOTED_POINTS);
            hand(minecraft, tool(), ItemStack.EMPTY, 20);
        });
        expect(bite(context, server) == whole, "a fed bite without sap didn't eat " + whole);
        expect(server.computeOnServer(minecraft -> player(minecraft).getFoodData().getSaturationLevel()) < 5, "a bite without sap cost no hunger, so this shows nothing");

        // Plain sap isn't used on it, and Hungry sap isn't on a pickaxe that bites nothing
        server.runOnServer(minecraft -> hand(minecraft, tool(), GlebeSapItem.keeping(null), 20));
        useSecondOnFirst(context, "sap-uses-plain-on-tool");
        expect(server.computeOnServer(minecraft -> !hasBottle(minecraft) && player(minecraft).getInventory().contains(stack -> stack.is(GlebeContent.GLEBE_SAP))), "plain sap was used up on a tool");
        server.runOnServer(minecraft -> hand(minecraft, new ItemStack(Items.IRON_PICKAXE), GlebeSapItem.keeping(SapTemper.HUNGRY), 20));
        useSecondOnFirst(context, "sap-uses-hungry-on-plain-pickaxe");
        expect(server.computeOnServer(minecraft -> !hasBottle(minecraft) && player(minecraft).getInventory().contains(stack -> stack.is(GlebeContent.GLEBE_SAP))), "Hungry sap was used up on a plain pickaxe");

        server.runOnServer(minecraft -> hand(minecraft, tool(), GlebeSapItem.keeping(SapTemper.HUNGRY), 20));
        useSecondOnFirst(context, "sap-uses-tool-tooltip");
        expect(sapLeft(server) == AppetiteBalance.SAP_EXHAUSTION, "the pickaxe holds " + sapLeft(server) + " of sap");
        expect(server.computeOnServer(minecraft -> hasBottle(minecraft) && !player(minecraft).getInventory().contains(stack -> stack.is(GlebeContent.GLEBE_SAP))),
                "the bottle wasn't given back empty: " + server.computeOnServer(minecraft -> player(minecraft).getInventory().getNonEquipmentItems().toString()));
        expectClient(context, "the client doesn't see the sap on the pickaxe", minecraft -> Appetites.sapOn(minecraft.player.getMainHandItem()).left() == AppetiteBalance.SAP_EXHAUSTION);

        expect(bite(context, server) == whole, "a bite on sap didn't eat " + whole);
        float left = sapLeft(server);
        float saturation = server.computeOnServer(minecraft -> player(minecraft).getFoodData().getSaturationLevel());
        expect(left < AppetiteBalance.SAP_EXHAUSTION && left > 0, "a bite left " + left + " of the sap");
        expect(saturation == 5, "a bite on sap ate into its wielder's hunger, down to " + saturation);

        // Starved, the sap alone bites, until the last of it goes
        server.runOnServer(minecraft -> hand(minecraft, player(minecraft).getMainHandItem().copy(), ItemStack.EMPTY, 0));
        expect(bite(context, server) == whole, "a starved wielder's sap didn't bite");
        expect(sapLeft(server) < left, "a starved wielder's bite took no sap");
        server.runOnServer(minecraft -> player(minecraft).getMainHandItem().set(VoidHeartDataComponents.RUBBED_SAP, new RubbedSap(AppetiteBalance.SAP_EXHAUSTION * 0.1F)));
        context.waitTicks(2);
        context.getInput().pressKey(options -> options.keyInventory);
        context.waitTicks(5);
        hover(context, FIRST_AT);
        context.waitTicks(3);
        context.takeScreenshot("sap-uses-tool-thin");
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        server.runOnServer(minecraft -> player(minecraft).getMainHandItem().set(VoidHeartDataComponents.RUBBED_SAP, new RubbedSap(0.5F)));
        bite(context, server);
        expect(server.computeOnServer(minecraft -> !player(minecraft).getMainHandItem().has(VoidHeartDataComponents.RUBBED_SAP)), "spent sap stayed on the pickaxe");
        waitForClient(context, 20, "nothing told that the sap was gone", minecraft -> overlay(minecraft).contains("last of the sap"));
        context.takeScreenshot("sap-uses-tool-gone");
        expect(bite(context, server) == 1, "a starved wielder with no sap left still bit");
        server.runOnServer(minecraft -> hand(minecraft, ItemStack.EMPTY, ItemStack.EMPTY, 20));
        clearScene(server);
    }

    // Nourishing sap

    private static Abomination body(MinecraftServer minecraft)
    {
        return first(minecraft, Abomination.typeOf(FrameSize.MEDIUM));
    }

    /** A creature of this form standing still before the player, who holds two bottles of Nourishing sap. */
    private static void stand(ClientGameTestContext context, TestServerContext server, String form, float share)
    {
        clearScene(server);
        tp(server, 60.5, FLAT_FEET, 0.5);
        context.waitTicks(10);
        server.runCommand("execute as @a at @a run voidheart abomination spawn medium " + form + " claws");
        context.waitTicks(2);
        var nourishing = GlebeSapItem.keeping(SapTemper.NOURISHING).copyWithCount(2);
        server.runOnServer(minecraft ->
        {
            hand(minecraft, nourishing, ItemStack.EMPTY, 20);
            var body = body(minecraft);
            body.setStaying(true);
            body.setNoAi(true);
            body.snapTo(60.5, FLAT_FEET, 3, 180, 0);
            body.setHealth(body.getMaxHealth() * share);
        });
        aimFrom(context, server, 60.5, FLAT_FEET, 0.5, 60.5, FLAT_FEET + 0.7, 3, 10);
    }

    private static int sapHeld(MinecraftServer minecraft)
    {
        return player(minecraft).getInventory().countItem(GlebeContent.GLEBE_SAP);
    }

    private static void poured(ClientGameTestContext context, TestServerContext server)
    {
        stand(context, server, "flesh", 0.2F);
        float before = server.computeOnServer(minecraft -> body(minecraft).getHealth());
        rightClick(context);
        waitFor(context, server, 10, "a use of the sap on a wounded creature took none", minecraft -> sapHeld(minecraft) == 1);
        context.takeScreenshot("sap-uses-poured");
        server.runOnServer(minecraft ->
        {
            var body = body(minecraft);
            float mended = (body.getHealth() - before) / body.getMaxHealth();
            // What it mends of itself in those few ticks aside
            expect(mended >= GlebeBalance.SAP_MEND - 0.001F && mended < GlebeBalance.SAP_MEND + 0.05F, "a bottle mended " + mended + " of it");
            expect(hasBottle(minecraft), "the bottle wasn't given back");
            body.setHealth(body.getMaxHealth());
        });
        context.waitTicks(5);
        rightClick(context);
        waitForClient(context, 20, "a whole body's sap wasn't refused in words", minecraft -> overlay(minecraft).contains("nothing to mend"));
        expect(server.computeOnServer(GlebeSapUsesClientTest::sapHeld) == 1, "sap was poured on a whole body");

        stand(context, server, "metal", 0.2F);
        rightClick(context);
        waitForClient(context, 20, "metal's sap wasn't refused in words", minecraft -> overlay(minecraft).contains("Nothing in it drinks"));
        server.runOnServer(minecraft ->
        {
            expect(sapHeld(minecraft) == 2, "sap was poured on metal");
            var body = body(minecraft);
            expect(body.getHealth() <= body.getMaxHealth() * 0.21F, "sap mended metal to " + body.getHealth());
        });
    }

    /** A wounded creature taken into its jar by a use of it, mended there by a click, and let out as well as it went in and a bottle better. */
    private static void jarred(ClientGameTestContext context, TestServerContext server)
    {
        clearScene(server);
        context.waitTicks(5);
        server.runCommand("execute as @a at @a run voidheart abomination spawn medium flesh claws jar");
        context.waitTicks(2);
        float most = server.computeOnServer(minecraft ->
        {
            var player = player(minecraft);
            var jar = player.getInventory().getNonEquipmentItems().stream().filter(stack -> GlassJarItem.jarred(stack) != null).findFirst().orElseThrow().copy();
            var body = GlassJarItem.jarred(jar);
            jar.set(VoidHeartDataComponents.JARRED, body.atHealth(body.mostHealth() * 0.2F));
            hand(minecraft, jar, GlebeSapItem.keeping(SapTemper.NOURISHING), 20);
            return body.mostHealth();
        });
        context.waitTicks(2);
        context.getInput().pressKey(options -> options.keyInventory);
        context.waitTicks(5);
        hover(context, FIRST_AT);
        context.waitTicks(3);
        context.takeScreenshot("sap-uses-jar-wounded");
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(3);
        useSecondOnFirst(context, "sap-uses-jar-mended");
        server.runOnServer(minecraft ->
        {
            var jar = GlassJarItem.jarred(player(minecraft).getInventory().getItem(0));
            expect(jar != null && Math.abs(jar.health() / most - 0.2F - GlebeBalance.SAP_MEND) < 0.001F, "a bottle left the body in the jar at " + (jar == null ? "none" : jar.health()) + " of " + most);
            expect(hasBottle(minecraft) && sapHeld(minecraft) == 0, "the jar's bottle wasn't given back");
            useOn(player(minecraft), new BlockPos(60, FLAT_GROUND, 3));
        });
        waitFor(context, server, 20, "the jar let nothing out", minecraft -> !minecraft.overworld().getEntities(Abomination.typeOf(FrameSize.MEDIUM), Abomination::isAlive).isEmpty());
        server.runOnServer(minecraft ->
        {
            var body = body(minecraft);
            expect(Math.abs(body.getHealth() / body.getMaxHealth() - 0.2F - GlebeBalance.SAP_MEND) < 0.03F, "it came out at " + body.getHealth() + " of " + body.getMaxHealth());
            expect(Math.abs(body.getMaxHealth() - most) < 0.01F, "its jar told " + most + " as its most health, and it has " + body.getMaxHealth());
        });
    }
}
