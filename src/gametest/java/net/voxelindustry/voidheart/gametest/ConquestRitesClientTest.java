package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.client.render.conquest.WarLean;
import net.voxelindustry.voidheart.client.render.conquest.WarTables;
import net.voxelindustry.voidheart.client.screen.WarLeanScreen;
import net.voxelindustry.voidheart.common.content.conquest.ConquestContent;
import net.voxelindustry.voidheart.common.content.conquest.lens.AdriftWorlds;
import net.voxelindustry.voidheart.common.content.conquest.lens.AidStore;
import net.voxelindustry.voidheart.common.content.conquest.lens.ReviewArmy;
import net.voxelindustry.voidheart.common.content.conquest.lens.WarPayloads;
import net.voxelindustry.voidheart.common.content.conquest.lens.Wars;
import net.voxelindustry.voidheart.common.content.conquest.war.Aid;
import net.voxelindustry.voidheart.common.content.conquest.war.WarSight;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldPlan;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSpec;
import net.voxelindustry.voidheart.common.content.essence.ContravoidAmpouleItem;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.EssenceStorage;
import net.voxelindustry.voidheart.common.content.oculus.OculusTableStructure;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import org.jspecify.annotations.Nullable;

import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.IntStream;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A table is filled for the rites by an ampoule, a storage and what a relay would hand it, and a player leaning over it picks one up and pours it on a land
 * by hand. What isn't kept, isn't known or rests is refused, dragging the land never pours, and a rite goes on where it was once the world is come back to.
 */
public class ConquestRitesClientTest implements FabricClientGameTest
{
    private static final int      Y          = FLAT_FEET;
    private static final BlockPos TABLE      = new BlockPos(0, Y, 0);
    private static final BlockPos ANCHOR     = TABLE.offset(-1, 0, -1);
    private static final int      SHOWN_WAIT = 1200;
    private static final int      GLIDE      = 20;
    private static final int      WIDE       = 1280;
    private static final int      HIGH       = 720;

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
                server.runCommand("gamemode survival @a");
                server.runCommand("fill -9 " + FLAT_GROUND + " -9 9 " + FLAT_GROUND + " 9 voidheart:voidstone_bricks");
                server.runCommand("fill -1 " + Y + " -1 1 " + Y + " 1 voidheart:oculus_table");
                resize(context, WIDE, HIGH, 2);
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                hideGui(context, false);
                war(context, server);
                filledByHand(context, server);
                lacking(context, server);
                poured(context, server);
                refused(context, server);
                onlyForMates(context, server);
                leftBurning(context, server);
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
                comesBack(context, server);
            }
            finally
            {
                server.runOnServer(minecraft -> Wars.clear());
                restoreClient(context, server, saved);
            }
        }
    }

    private static void war(ClientGameTestContext context, TestServerContext server)
    {
        aimFrom(context, server, 0.5, Y, 3.1, 0.5, Y + 0.7, 0.8, 6);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            for (int x = -1; x <= 1; x++)
                for (int z = -1; z <= 1; z++)
                    OculusTableStructure.getTile(minecraft.overworld(), TABLE.offset(x, 0, z)).setOwner(Optional.of(player.getUUID()));
            hold(player, new ItemStack(ConquestContent.DOMINION_LENS));
            useOn(player, TABLE);
        });
        server.runCommand("execute as @a run voidheart conquest war start middling 1 verdant feudal strong");
        server.runCommand("execute as @a run voidheart conquest war skip 25");
        server.runCommand("execute as @a run voidheart conquest war pace 0");
        waitForClient(context, SHOWN_WAIT, "The war should be shown", minecraft -> WarTables.describe(ANCHOR).contains("land shown"));
        context.waitTicks(60);
    }

    private static void hold(ServerPlayer player, ItemStack stack)
    {
        player.getInventory().setItem(0, stack);
        player.getInventory().setSelectedSlot(0);
    }

    private static int kept(MinecraftServer minecraft, Aid aid)
    {
        return AdriftWorlds.of(minecraft, player(minecraft).getUUID()).aid().amount(aid);
    }

    private static int kept(TestServerContext server, Aid aid)
    {
        return server.computeOnServer(minecraft -> kept(minecraft, aid));
    }

    /** An ampoule goes in whole and is spent, a storage leaves what there is no room for, and an essence no rite asks for stays out. */
    private static void filledByHand(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            hold(player(minecraft), new ItemStack(VoidHeartItems.CONTRAVOID_AMPOULE, 2));
            useOn(player(minecraft), TABLE);
            expect(kept(minecraft, Aid.CONTRAVOID) == 0 && player(minecraft).getMainHandItem().getCount() == 2, "A table should keep nothing for rites nobody of its owner's has studied");
            hold(player(minecraft), ItemStack.EMPTY);
        });
        context.waitTicks(4);
        lean(context);
        expectClient(context, "Nor should whoever leans over it be shown any", minecraft -> screen(minecraft).lean().kept().isEmpty());
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        waitForClient(context, GLIDE * 2, "The view should go back", minecraft -> !WarLean.leaning());
        server.runCommand("execute as @a run voidheart research grant voidheart:poured_rites");
        server.runOnServer(minecraft -> hold(player(minecraft), new ItemStack(VoidHeartItems.CONTRAVOID_AMPOULE, 2)));
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(6);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            expect(kept(minecraft, Aid.CONTRAVOID) == ContravoidAmpouleItem.AMOUNT, "The ampoule should pour in, found " + kept(minecraft, Aid.CONTRAVOID));
            expect(player.getMainHandItem().getCount() == 1, "And be spent, found " + player.getMainHandItem());
            var storage = new EssenceStorage(EssenceRegistry.FIERY, 1_000_000);
            storage.fill(EssenceRegistry.FIERY, 250_000);
            var carried = new ItemStack(VoidHeartBlocks.RAVENOUS_STORAGE);
            carried.set(VoidHeartDataComponents.ESSENCE_STORAGE, storage);
            hold(player, carried);
        });
        context.waitTicks(4);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(6);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            expect(kept(minecraft, Aid.FIERY) == Aid.FIERY.price * AidStore.CASTS, "The storage should pour in two casts, found " + kept(minecraft, Aid.FIERY));
            var left = player.getMainHandItem().get(VoidHeartDataComponents.ESSENCE_STORAGE);
            expect(left != null && left.amount() == 50_000, "And keep the rest, found " + left);
            useOn(player, TABLE);
            expect(minecraft.overworld().getBlockState(TABLE.above()).isAir() && left.equals(player.getMainHandItem().get(VoidHeartDataComponents.ESSENCE_STORAGE)),
                    "With no room left it should neither pour nor be set down");
            var tile = OculusTableStructure.getTile(minecraft.overworld(), TABLE);
            expect(tile.receive(EssenceRegistry.STILLNESS, 60_000) == 60_000, "Whatever a relay brings should be kept");
            hold(player, ItemStack.EMPTY);
        });
        context.waitTicks(6);
    }

    private static WarLeanScreen screen(Minecraft minecraft)
    {
        if (minecraft.gui.screen() instanceof WarLeanScreen screen)
            return screen;
        throw new AssertionError("The player should still be leaning over the table, found " + minecraft.gui.screen());
    }

    private static void lean(ClientGameTestContext context)
    {
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(1);
        context.getInput().setCursorPos(4, 4);
        waitForClient(context, GLIDE, "The view should come to rest over the table", minecraft -> screen(minecraft).lean().over());
        context.waitTicks(14);
    }

    private static int[] plate(ClientGameTestContext context, Aid aid)
    {
        return context.computeOnClient(minecraft -> screen(minecraft).plate(aid));
    }

    private static @Nullable Aid hand(ClientGameTestContext context)
    {
        return context.computeOnClient(minecraft -> screen(minecraft).lean().hand());
    }

    private static int[] at(ClientGameTestContext context, int territory)
    {
        return context.computeOnClient(minecraft ->
        {
            var seen = screen(minecraft).lean().seen(territory);
            var window = minecraft.getWindow();
            return new int[] { (int) ((seen.x + 1) / 2 * window.getGuiScaledWidth()), (int) ((1 - seen.y) / 2 * window.getGuiScaledHeight()) };
        });
    }

    private static WarSight sight(TestServerContext server)
    {
        return server.computeOnServer(minecraft -> WarSight.of(Wars.of(player(minecraft).getUUID()).war()));
    }

    /** The first territory that answers so to a rite and whose middle can be pointed at. */
    private static int territory(ClientGameTestContext context, TestServerContext server, Aid.Taking taking)
    {
        var sight = sight(server);
        var plan = WorldPlan.of(sight.spec());
        for (int territory = 0; territory < plan.size(); territory++)
        {
            if (sight.taking(plan, territory) != taking || territory == plan.landing())
                continue;
            hover(context, at(context, territory));
            int found = territory;
            if (context.computeOnClient(minecraft -> screen(minecraft).pointed()) == found)
                return found;
        }
        throw new AssertionError("No territory is " + taking);
    }

    private static void lacking(ClientGameTestContext context, TestServerContext server)
    {
        lean(context);
        shot(context, "plates");
        click(context, plate(context, Aid.STILLNESS));
        expect(hand(context) == null, "A rite the table lacks essence for can't be picked up");
        context.waitTicks(4);
        shot(context, "lacking");
        hover(context, plate(context, Aid.FIERY));
        context.waitTicks(4);
        shot(context, "ready");
        click(context, plate(context, Aid.FIERY));
        expect(hand(context) == Aid.FIERY, "One it has enough for should be");
        click(context, plate(context, Aid.FIERY));
        expect(hand(context) == null, "A second click should put it down");
        context.getInput().pressKey(InputConstants.KEY_1);
        context.waitTicks(2);
        expect(hand(context) == Aid.FIERY, "Its key should pick it up too");
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(2);
        expect(hand(context) == null, "A right click should put it down");
        expectClient(context, "And not leave the table yet", minecraft -> screen(minecraft).lean().over());
        click(context, plate(context, Aid.FIERY));
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(2);
        expect(hand(context) == null, "Nor should Escape");
        expectClient(context, "Escape should only put the rite down", minecraft -> screen(minecraft).lean().over());
    }

    private static Optional<WarSight.Rite> rite(TestServerContext server, int territory)
    {
        return sight(server).fields().get(territory).rite();
    }

    private static void poured(ClientGameTestContext context, TestServerContext server)
    {
        int on = territory(context, server, Aid.Taking.TAKES);
        click(context, plate(context, Aid.FIERY));
        var from = at(context, on);
        double scale = context.computeOnClient(minecraft -> minecraft.getWindow().getGuiScale());
        hover(context, from);
        context.waitTicks(6);
        shot(context, "in-hand");
        context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
        for (int step = 1; step <= 4; step++)
        {
            context.getInput().setCursorPos((from[0] + step * 6) * scale, from[1] * scale);
            context.waitTicks(1);
        }
        context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(6);
        expect(rite(server, on).isEmpty() && hand(context) == Aid.FIERY, "Dragging the land should pour nothing and keep the rite in hand");

        click(context, at(context, on));
        waitForClient(context, SHOWN_WAIT, "The table should show the rite where it was poured", minecraft -> WarTables.poured(ANCHOR, on) == Aid.FIERY);
        expect(rite(server, on).filter(rite -> rite.aid() == Aid.FIERY).isPresent(), "The war should have it, found " + rite(server, on));
        expect(kept(server, Aid.FIERY) == Aid.FIERY.price, "One cast should be spent, found " + kept(server, Aid.FIERY));
        expect(hand(context) == null, "Poured, it should leave the hand");
        context.waitTicks(50);
        hover(context, at(context, on));
        context.waitTicks(6);
        shot(context, "poured");
    }

    private static void refused(ClientGameTestContext context, TestServerContext server)
    {
        for (var why : new Aid.Taking[] { Aid.Taking.RESTS, Aid.Taking.UNKNOWN })
        {
            int on = territory(context, server, why);
            var had = rite(server, on);
            click(context, plate(context, Aid.FIERY));
            hover(context, at(context, on));
            context.waitTicks(6);
            shot(context, "refused-" + why.name().toLowerCase(Locale.ROOT));
            click(context, at(context, on));
            context.waitTicks(20);
            expect(rite(server, on).equals(had) && kept(server, Aid.FIERY) == Aid.FIERY.price, "Land that " + why + " should take nothing");
            expect(hand(context) == Aid.FIERY, "And the rite should stay in hand");
            click(context, plate(context, Aid.FIERY));
        }
    }

    /** Somebody who isn't the owner's mate sees the war, but no plates, and what they send is ignored. */
    private static void onlyForMates(ClientGameTestContext context, TestServerContext server)
    {
        int on = territory(context, server, Aid.Taking.TAKES);
        var stranger = UUID.fromString("00000000-0000-0000-0000-0000000000aa");
        long war = server.computeOnServer(minecraft ->
        {
            for (int x = -1; x <= 1; x++)
                for (int z = -1; z <= 1; z++)
                    OculusTableStructure.getTile(minecraft.overworld(), TABLE.offset(x, 0, z)).setOwner(Optional.of(stranger));
            var waged = Wars.start(stranger, sightSpec(minecraft), ReviewArmy.strong());
            AdriftWorlds.change(minecraft, stranger, (adrift, now) ->
            {
                adrift.aid().fill();
                return true;
            });
            return waged.id();
        });
        waitForClient(context, SHOWN_WAIT, "Whoever only watches should see no plates", minecraft -> screen(minecraft).lean().kept().isEmpty()
                && WarTables.describe(ANCHOR).contains("land shown"));
        context.waitTicks(10);
        shot(context, "watching");
        int landing = server.computeOnServer(minecraft -> Wars.of(stranger).war().plan().landing());
        context.runOnClient(minecraft -> ClientPlayNetworking.send(new WarPayloads.Cast(ANCHOR, war, Aid.FIERY, landing)));
        context.waitTicks(20);
        expect(server.computeOnServer(minecraft -> WarSight.of(Wars.of(stranger).war()).fields().get(landing).rite().isEmpty()),
                "Nobody but the owner and their mates should pour on it");
        server.runOnServer(minecraft ->
        {
            Wars.stop(stranger);
            for (int x = -1; x <= 1; x++)
                for (int z = -1; z <= 1; z++)
                    OculusTableStructure.getTile(minecraft.overworld(), TABLE.offset(x, 0, z)).setOwner(Optional.of(player(minecraft).getUUID()));
        });
        waitForClient(context, SHOWN_WAIT, "The owner should have their plates back", minecraft -> !(minecraft.gui.screen() instanceof WarLeanScreen screen)
                || !screen.lean().kept().isEmpty());
        expect(rite(server, on).isEmpty(), "Their own war should be as it was");
    }

    private static WorldSpec sightSpec(MinecraftServer minecraft)
    {
        return Wars.of(player(minecraft).getUUID()).war().plan().spec();
    }

    /** Only a war through a portal is kept, so one is opened and its landing set alight before the world is left. */
    private static void leftBurning(ClientGameTestContext context, TestServerContext server)
    {
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        waitForClient(context, GLIDE * 2, "The view should go back", minecraft -> !WarLean.leaning());
        server.runCommand("execute as @a run voidheart conquest war stop");
        server.runCommand("tp @a 0.5 " + Y + " 6.5 0 0");
        context.waitTicks(3);
        server.runCommand("execute as @a at @s run voidheart conquest portal build");
        context.waitTicks(10);
        server.runCommand("execute as @a at @s run voidheart conquest portal give verdant feudal");
        waitFor(context, server, SHOWN_WAIT, "The portal should open", minecraft -> Wars.of(player(minecraft).getUUID()) != null);
        int landing = server.computeOnServer(minecraft -> Wars.of(player(minecraft).getUUID()).war().plan().landing());
        server.runCommand("execute as @a run voidheart conquest rite cast fiery " + landing);
        waitFor(context, server, SHOWN_WAIT, "The landing should burn", minecraft -> WarSight.of(Wars.of(player(minecraft).getUUID()).war()).fields().get(landing).rite()
                .isPresent());
    }

    private static void comesBack(ClientGameTestContext context, TestServerContext server)
    {
        aimFrom(context, server, 0.5, Y, 3.1, 0.5, Y + 0.7, 0.8, 6);
        expect(kept(server, Aid.FIERY) == Aid.FIERY.price && kept(server, Aid.STILLNESS) == 60_000 && kept(server, Aid.CONTRAVOID) == ContravoidAmpouleItem.AMOUNT,
                "What the table keeps should come back with the world");
        var sight = sight(server);
        int on = IntStream.range(0, sight.fields().size()).filter(territory -> sight.fields().get(territory).rite().isPresent()).findFirst().orElse(-1);
        expect(on >= 0 && sight.fields().get(on).rite().orElseThrow().aid() == Aid.FIERY, "So should the rite poured");
        waitForClient(context, SHOWN_WAIT, "And the table should show it", minecraft -> WarTables.poured(ANCHOR, on) == Aid.FIERY);
        context.waitTicks(60);
        shot(context, "come-back");
    }

    private static void shot(ClientGameTestContext context, String name)
    {
        context.takeScreenshot(TestScreenshotOptions.of("conquest-rites-hand-" + name).withSize(WIDE, HIGH));
    }
}
