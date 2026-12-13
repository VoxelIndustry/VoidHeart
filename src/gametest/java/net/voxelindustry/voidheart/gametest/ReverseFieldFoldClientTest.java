package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.crystal.CrystalBundles;
import net.voxelindustry.voidheart.common.content.crystal.CrystalHabit;
import net.voxelindustry.voidheart.common.content.crystal.CrystalKind;
import net.voxelindustry.voidheart.common.content.crystal.CrystalCradleTile;
import net.voxelindustry.voidheart.common.energy.VoidEnergy;
import net.voxelindustry.voidheart.common.energy.fold.FoldContent;
import net.voxelindustry.voidheart.common.energy.fold.ReverseFieldFoldTile;
import net.voxelindustry.voidheart.common.energy.grid.VoidGridBalance;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The Reverse Field Fold in a real world: a fold in the overworld, fed by a source in its pylon's field, holding a plain memoriam grown in a cradle on
 * the Nether's roof, which keeps where it grew. The globe shows that land, looked at while it is loaded.
 * <ul>
 *     <li>Set in by hand, the memoriam has the far pylon, the far lantern and the pylon beyond it feed machines in their fields from the overworld,
 *     each pylon up to its own cap, together more than any one pylon passes. A pylon outside the recorded radius gets nothing.</li>
 *     <li>With the source at home stopped, the far machines go without.</li>
 *     <li>Sneaking with an empty hand takes the memoriam back, and the far machines go without.</li>
 *     <li>Broken, the fold drops itself and the memoriam set in it; after a reload it still feeds.</li>
 * </ul>
 */
public class ReverseFieldFoldClientTest implements FabricClientGameTest
{
    private static final int Y = FLAT_FEET;
    private static final int Z = 90;

    private static final BlockPos SOURCE     = new BlockPos(-2, Y, Z);
    private static final BlockPos HOME_PYLON = new BlockPos(0, Y, Z);
    private static final BlockPos FOLD       = new BlockPos(2, Y, Z);

    // On the Nether's roof, its bedrock topping out under this height
    private static final int      NY        = 128;
    private static final BlockPos CENTER    = new BlockPos(12, NY, 0);
    private static final BlockPos FAR_A     = new BlockPos(0, NY, 0);
    // Beside the middle, where the memoriam's cradle stands
    private static final BlockPos LANTERN   = new BlockPos(12, NY + 1, 2);
    private static final BlockPos FAR_B     = new BlockPos(24, NY, 0);
    private static final BlockPos FAR_OUT   = new BlockPos(70, NY, 0);
    private static final BlockPos MACHINE_A = new BlockPos(2, NY, 1);
    private static final BlockPos MACHINE_B = new BlockPos(26, NY, 1);
    private static final BlockPos MACHINE_O = new BlockPos(72, NY, 1);

    private record Spot(ResourceKey<Level> level, BlockPos pos)
    {
    }

    private static final Map<Spot, Long> ASKS   = new ConcurrentHashMap<>();
    private static final Map<Spot, Long> OFFERS = new ConcurrentHashMap<>();
    private static final Map<Spot, Long> LAST   = new ConcurrentHashMap<>();
    private static boolean hooked;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        hook();

        TestWorldSave save;
        try (var world = context.worldBuilder().create())
        {
            save = world.getWorldSave();
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamerule spawn_mobs false");
            server.runCommand("gamemode creative @a");
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            tp(server, FOLD.getX() + 0.5, Y, FOLD.getZ() - 3.5);
            context.waitTicks(10);

            build(server);
            context.waitTicks(10);
            checkNothingWithoutMemory(context, server);
            setMemory(context, server);
            checkFeeds(context, server);
            screenshots(context, server);
            checkHomeStopped(context, server);
            checkTakeBack(context, server);
            checkDrop(context, server);
            stopAll(server);
        }

        try (var world = save.open())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            context.waitTicks(10);
            server.runOnServer(minecraft ->
            {
                OFFERS.put(new Spot(Level.OVERWORLD, SOURCE), 500L);
                ASKS.put(new Spot(Level.NETHER, MACHINE_A), 40L);
            });
            context.waitTicks(30);
            expectLast(server, MACHINE_A, 40, "After a reload, the fold set down again before it was saved");
            stopAll(server);
        }
    }

    private static void hook()
    {
        if (hooked)
            return;
        hooked = true;
        ServerTickEvents.END_LEVEL_TICK.register(level ->
        {
            OFFERS.forEach((spot, amount) ->
            {
                if (spot.level().equals(level.dimension()))
                    VoidEnergy.offer(level, spot.pos(), amount);
            });
            ASKS.forEach((spot, amount) ->
            {
                if (spot.level().equals(level.dimension()))
                    LAST.put(spot, VoidEnergy.draw(level, spot.pos(), amount));
            });
        });
    }

    private static void stopAll(TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            ASKS.clear();
            OFFERS.clear();
            LAST.clear();
        });
    }

    private static String at(BlockPos pos)
    {
        return pos.getX() + " " + pos.getY() + " " + pos.getZ();
    }

    private static void nether(TestServerContext server, String command)
    {
        server.runCommand("execute in minecraft:the_nether run " + command);
    }

    private static void build(TestServerContext server)
    {
        server.runCommand("setblock " + at(HOME_PYLON) + " voidheart:azurium_pylon");
        // Large, so the home pylon passes more than the two far ones together
        server.runCommand("setblock " + at(HOME_PYLON.above()) + " voidheart:large_azurium_bundle[facing=up]");
        server.runCommand("setblock " + at(SOURCE) + " voidheart:voidstone_chiseled");
        server.runCommand("setblock " + at(FOLD) + " voidheart:reverse_field_fold");

        nether(server, "forceload add -40 -40 100 40");
        // Land over the roof for the globe to hold, across the whole recorded disc: a lawn, a stepped hill, a lake on a beach, woods and a tower
        nether(server, "fill -36 " + NY + " -36 60 " + NY + " 36 minecraft:grass_block");
        nether(server, "fill -36 " + NY + " -48 60 " + NY + " -37 minecraft:grass_block");
        nether(server, "fill -36 " + NY + " 37 60 " + NY + " 48 minecraft:grass_block");
        for (int step = 0; step < 6; step++)
            nether(server, "fill " + (30 + step * 2) + " " + (NY + 1 + step * 2) + " " + (14 + step * 2) + " " + (56 - step * 2) + " " + (NY + 2 + step * 2) + " "
                           + (40 - step * 2) + " minecraft:stone");
        nether(server, "fill -30 " + NY + " -30 -4 " + NY + " -8 minecraft:sand");
        nether(server, "fill -26 " + NY + " -26 -8 " + NY + " -12 minecraft:water");
        for (int tree = 0; tree < 8; tree++)
        {
            int x = -30 + tree * 5, z = 12 + (tree % 3) * 6;
            nether(server, "fill " + x + " " + (NY + 1) + " " + z + " " + (x + 2) + " " + (NY + 4) + " " + (z + 2) + " minecraft:oak_leaves[persistent=true]");
        }
        nether(server, "fill 36 " + (NY + 1) + " -20 38 " + (NY + 12) + " -18 minecraft:red_wool");
        nether(server, "fill -2 " + NY + " -40 26 " + NY + " -38 minecraft:dirt_path");
        for (var pylon : new BlockPos[] { FAR_A, FAR_B, FAR_OUT })
        {
            nether(server, "setblock " + at(pylon) + " voidheart:azurium_pylon");
            nether(server, "setblock " + at(pylon.above()) + " voidheart:small_azurium_bundle[facing=up]");
        }
        nether(server, "setblock " + at(LANTERN.below()) + " voidheart:voidstone_polished");
        nether(server, "setblock " + at(LANTERN) + " voidheart:azurium_lantern[hanging=false]");
        for (var machine : new BlockPos[] { MACHINE_A, MACHINE_B, MACHINE_O })
            nether(server, "setblock " + at(machine) + " voidheart:voidstone_chiseled");
    }

    private static void expectLast(TestServerContext server, BlockPos machine, long perTick, String what)
    {
        server.runOnServer(minecraft ->
        {
            long last = LAST.getOrDefault(new Spot(Level.NETHER, machine), 0L);
            expect(last == perTick, what + ", the machine at " + machine.toShortString() + " should get " + perTick + " a tick, it got " + last);
        });
    }

    private static void ask(TestServerContext server, long perTick)
    {
        server.runOnServer(minecraft ->
        {
            OFFERS.put(new Spot(Level.OVERWORLD, SOURCE), 1000L);
            for (var machine : new BlockPos[] { MACHINE_A, MACHINE_B, MACHINE_O })
                ASKS.put(new Spot(Level.NETHER, machine), perTick);
        });
    }

    private static void checkNothingWithoutMemory(ClientGameTestContext context, TestServerContext server)
    {
        ask(server, 40);
        context.waitTicks(20);
        expectLast(server, MACHINE_A, 0, "With no memoriam set in the fold");
    }

    /**
     * A plain memoriam grown in a cradle on the Nether roof, as a player would grow one there, the cradle then taken away.
     */
    private static ItemStack memoriam(MinecraftServer minecraft)
    {
        var nether = minecraft.getLevel(Level.NETHER);
        var grass = nether.getBlockState(CENTER);
        nether.setBlockAndUpdate(CENTER, net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(
                net.minecraft.resources.Identifier.fromNamespaceAndPath("voidheart", "crystal_cradle")).defaultBlockState());
        if (!(nether.getBlockEntity(CENTER) instanceof CrystalCradleTile cradle))
            throw new AssertionError("Expected a cradle at " + CENTER);
        cradle.claim(player(minecraft).getUUID());
        cradle.seed(CrystalKind.MEMORIAM, 1, CrystalHabit.NONE);
        cradle.finish(CrystalHabit.PLAIN);
        var memory = cradle.harvest().stream().filter(item -> CrystalBundles.bundleOf(item) != null).findFirst()
                .orElseThrow(() -> new AssertionError("The cradle should give a memoriam bundle"));
        nether.setBlockAndUpdate(CENTER, grass);
        var place = memory.get(VoidHeartDataComponents.CRYSTAL_PLACE);
        expect(place != null && place.dimension().equals(Level.NETHER) && place.center().equals(CENTER),
                "A memoriam grown in a Nether cradle should keep where it grew, keeps " + place);
        expect(CrystalBundles.habitOf(memory) != CrystalHabit.DEEP && !memory.has(VoidHeartDataComponents.CRYSTAL_RECORDING),
                "A memoriam grown outside the void should be no Deep recording, got " + memory.getComponents());
        return memory;
    }

    private static void setMemory(ClientGameTestContext context, TestServerContext server)
    {
        // In survival, so the memoriam is used up as a player would see it
        server.runCommand("gamemode survival @a");
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.setItemInHand(InteractionHand.MAIN_HAND, memoriam(minecraft));
            useOn(player, FOLD);
            expect(player.getMainHandItem().isEmpty(), "The memoriam should leave the hand, holding " + player.getMainHandItem());
            var fold = (ReverseFieldFoldTile) minecraft.overworld().getBlockEntity(FOLD);
            expect(!fold.memory().isEmpty(), "The fold should hold the memoriam");
            expect(fold.target().map(target -> target.dimension().equals(Level.NETHER) && target.center().equals(CENTER)).orElse(false),
                    "The fold should reach the recorded place, reaches " + fold.target());
        });
        server.runCommand("gamemode creative @a");
    }

    private static void checkFeeds(ClientGameTestContext context, TestServerContext server)
    {
        ask(server, 40);
        context.waitTicks(20);
        expectLast(server, MACHINE_A, 40, "Fed from the overworld through the far pylon");
        expectLast(server, MACHINE_B, 40, "Fed from the overworld through the far lantern and the pylon beyond it");
        expectLast(server, MACHINE_O, 0, "Past the recorded radius");

        ask(server, 500);
        context.waitTicks(20);
        expectLast(server, MACHINE_A, VoidGridBalance.SMALL_CAP, "Asking more than a small pylon passes");
        expectLast(server, MACHINE_B, VoidGridBalance.SMALL_CAP, "Asking more than a small pylon passes, beside the first");

        ask(server, 40);
        context.waitTicks(3 * VoidGridBalance.DISPLAY_TICKS);
        server.runOnServer(minecraft ->
        {
            var fold = (ReverseFieldFoldTile) minecraft.overworld().getBlockEntity(FOLD);
            expect(fold.reached().size() == 3, "The fold should report the two pylons and the lantern within reach, reports " + fold.reached());
            expect(fold.rate() == 80, "The fold should report what it passed, 80 a tick, reports " + fold.rate());
            expect(fold.homeFed(), "The fold should know a field at home feeds it");
        });
        waitForClient(context, 100, "The client's fold should know what it reaches", minecraft ->
                minecraft.level.getBlockEntity(FOLD) instanceof ReverseFieldFoldTile fold && fold.reached().size() == 3 && fold.rate() > 0);
        server.runOnServer(minecraft ->
        {
            var relief = ((ReverseFieldFoldTile) minecraft.overworld().getBlockEntity(FOLD)).relief();
            expect(relief != null, "The fold should have looked at the far land");
            int filled = 0;
            for (int x = 0; x < net.voxelindustry.voidheart.common.energy.fold.FoldRelief.CELLS; x++)
                for (int z = 0; z < net.voxelindustry.voidheart.common.energy.fold.FoldRelief.CELLS; z++)
                    filled += relief.filled(x, z) ? 1 : 0;
            // The disc covers about pi/4 of the grid's 576 cells
            expect(filled > 400, "The far land should fill the disc, filled " + filled + " cells");
            expect(relief.surface() == NY + 1, "The far land should rest on the lawn's top, rests on " + relief.surface());
        });
        waitForClient(context, 100, "The client's fold should be sent the far land", minecraft ->
                minecraft.level.getBlockEntity(FOLD) instanceof ReverseFieldFoldTile fold && fold.relief() != null);
    }

    private static void screenshots(ClientGameTestContext context, TestServerContext server)
    {
        context.getInput().pressKey(InputConstants.KEY_F1);
        // The recorded land arrives in packets, then the globe cuts it to columns
        aimFrom(context, server, FOLD.getX() + 0.5, Y - 0.6, FOLD.getZ() - 1.3, FOLD.getX() + 0.5, Y + 0.55, FOLD.getZ() + 0.5, 60);
        context.takeScreenshot("reverse-field-fold-close");
        aimFrom(context, server, FOLD.getX() + 1.4, Y + 0.2, FOLD.getZ() + 1.4, FOLD.getX() + 0.5, Y + 0.55, FOLD.getZ() + 0.5, 5);
        context.takeScreenshot("reverse-field-fold-close-back");
        aimFrom(context, server, FOLD.getX() + 0.5, Y + 0.4, FOLD.getZ() - 0.7, FOLD.getX() + 0.5, Y + 0.5, FOLD.getZ() + 0.5, 5);
        context.takeScreenshot("reverse-field-fold-closer");
        aimFrom(context, server, FOLD.getX() + 0.5, Y + 0.15, FOLD.getZ() - 0.55, FOLD.getX() + 0.5, Y + 0.55, FOLD.getZ() + 0.5, 5);
        context.takeScreenshot(net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions.of("reverse-field-fold-macro").withSize(1280, 720));
        aimFrom(context, server, FOLD.getX() - 2.5, Y + 0.6, FOLD.getZ() - 3.5, FOLD.getX() + 0.5, Y + 0.4, FOLD.getZ() + 0.5, 5);
        context.takeScreenshot("reverse-field-fold-scene");

        server.runCommand("tick freeze");
        for (int step = 0; step < 6; step++)
        {
            aimFrom(context, server, FOLD.getX() + 0.2 + step * 0.06, Y - 0.4, FOLD.getZ() - 1.4 + step * 0.04, FOLD.getX() + 0.5, Y + 0.55, FOLD.getZ() + 0.5, 2);
            context.takeScreenshot("reverse-field-fold-sweep-" + step);
        }
        server.runCommand("tick unfreeze");

        // In hand, in the inventory row, then Jade on the fold with the HUD on
        context.getInput().pressKey(InputConstants.KEY_F1);
        server.runCommand("item replace entity @a weapon.mainhand with voidheart:reverse_field_fold");
        aimFrom(context, server, FOLD.getX() + 0.5, Y + 0.4, FOLD.getZ() - 2.2, FOLD.getX() + 0.5, Y + 0.5, FOLD.getZ() + 0.5, 10);
        context.takeScreenshot("reverse-field-fold-jade");
        server.runCommand("item replace entity @a weapon.mainhand with air");
    }

    private static void checkHomeStopped(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft -> OFFERS.clear());
        context.waitTicks(20);
        expectLast(server, MACHINE_A, 0, "With nothing offered at home");
        server.runOnServer(minecraft -> OFFERS.put(new Spot(Level.OVERWORLD, SOURCE), 1000L));
        context.waitTicks(20);
        expectLast(server, MACHINE_A, 40, "With the source at home offering again");
    }

    private static void checkTakeBack(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.getInventory().clearContent();
            player.setShiftKeyDown(true);
            useOn(player, FOLD);
            player.setShiftKeyDown(false);
            var fold = (ReverseFieldFoldTile) minecraft.overworld().getBlockEntity(FOLD);
            expect(fold.memory().isEmpty(), "Sneaking with an empty hand should take the memoriam back");
            boolean returned = false;
            for (var stack : player.getInventory().getNonEquipmentItems())
                returned |= stack.has(VoidHeartDataComponents.CRYSTAL_PLACE);
            expect(returned, "The memoriam should come back to the player still knowing where it grew");
        });
        context.waitTicks(20);
        expectLast(server, MACHINE_A, 0, "With the memoriam taken back");
    }

    private static void checkDrop(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            var stack = player.getInventory().getNonEquipmentItems().stream().filter(item -> item.has(VoidHeartDataComponents.CRYSTAL_PLACE)).findFirst()
                    .orElseThrow();
            player.setItemInHand(InteractionHand.MAIN_HAND, stack.copy());
            stack.setCount(0);
            useOn(player, FOLD);
        });
        context.waitTicks(20);
        expectLast(server, MACHINE_A, 40, "With the memoriam set in again");

        server.runCommand("kill @e[type=item]");
        server.runCommand("setblock " + at(FOLD) + " air destroy");
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            var items = minecraft.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(FOLD).inflate(3));
            expect(items.stream().anyMatch(item -> item.getItem().is(FoldContent.REVERSE_FIELD_FOLD.asItem())),
                    "A broken fold should drop itself, dropped " + items.stream().map(item -> item.getItem().toString()).toList());
            expect(items.stream().anyMatch(item -> item.getItem().has(VoidHeartDataComponents.CRYSTAL_PLACE)),
                    "A broken fold should drop its memoriam, dropped " + items.stream().map(item -> item.getItem().toString()).toList());
            // Set down again with its memoriam, for the reload
            var player = player(minecraft);
            var memory = items.stream().map(ItemEntity::getItem).filter(item -> item.has(VoidHeartDataComponents.CRYSTAL_PLACE)).findFirst().orElseThrow().copy();
            minecraft.overworld().setBlockAndUpdate(FOLD, FoldContent.REVERSE_FIELD_FOLD.defaultBlockState());
            player.setItemInHand(InteractionHand.MAIN_HAND, memory);
            useOn(player, FOLD);
        });
        server.runCommand("kill @e[type=item]");
        context.waitTicks(20);
        expectLast(server, MACHINE_A, 40, "Set down again with its memoriam");
    }
}
