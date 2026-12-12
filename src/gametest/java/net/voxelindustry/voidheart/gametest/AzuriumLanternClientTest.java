package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.energy.VoidEnergy;
import net.voxelindustry.voidheart.common.energy.grid.AzuriumLanternTile;
import net.voxelindustry.voidheart.common.energy.grid.VoidGrid;
import net.voxelindustry.voidheart.common.energy.grid.VoidGridBalance;
import net.voxelindustry.voidheart.common.energy.grid.VoidGridContent;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Azurium lanterns in a real world.
 * <ul>
 *     <li>Two lanterns, one standing and one hanging, carry a source's energy 54 blocks between two small pylons, 18 blocks an arc, where two small
 *     pylons only arc 12 apart; the lantern's cap holds it to 80 a tick.</li>
 *     <li>A lantern holds no field: nothing beside it can draw.</li>
 *     <li>One block too far, the arc breaks.</li>
 *     <li>A broken lantern drops itself, and the chain comes back after a reload.</li>
 * </ul>
 */
public class AzuriumLanternClientTest implements FabricClientGameTest
{
    private static final int Y = FLAT_FEET;
    private static final int Z = 60;

    private static final BlockPos SOURCE    = new BlockPos(0, Y, Z);
    private static final BlockPos PYLON_A   = new BlockPos(2, Y, Z);
    // Standing on a block and hanging from one, level with the pylons' bundles
    private static final BlockPos LANTERN_1 = new BlockPos(20, Y + 1, Z);
    private static final BlockPos LANTERN_2 = new BlockPos(38, Y + 1, Z);
    private static final BlockPos PYLON_B   = new BlockPos(56, Y, Z);
    private static final BlockPos MACHINE   = new BlockPos(59, Y, Z);
    // Beside the first lantern, where a pylon's field would reach
    private static final BlockPos NEAR      = new BlockPos(21, Y, Z + 1);

    private static final Map<BlockPos, Long> ASKS   = new ConcurrentHashMap<>();
    private static final Map<BlockPos, Long> OFFERS = new ConcurrentHashMap<>();
    private static final Map<BlockPos, Long> LAST   = new ConcurrentHashMap<>();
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
            context.waitTicks(10);

            build(server);
            checkChain(context, server);
            checkNoField(server);
            screenshots(context, server);
            checkTooFar(context, server);
            checkDrop(context, server);
            checkLore(context);
            stopAll(server);
        }

        try (var world = save.open())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            context.waitTicks(10);
            server.runCommand("setblock " + at(LANTERN_1) + " voidheart:azurium_lantern[hanging=false]");
            context.waitTicks(5);
            server.runOnServer(minecraft ->
            {
                OFFERS.put(SOURCE, 50L);
                ASKS.put(MACHINE, 50L);
            });
            context.waitTicks(20);
            expectLast(server, 50, "After a reload");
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
            if (level.dimension() != Level.OVERWORLD)
                return;
            OFFERS.forEach((pos, amount) -> VoidEnergy.offer(level, pos, amount));
            ASKS.forEach((pos, amount) -> LAST.put(pos, VoidEnergy.draw(level, pos, amount)));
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

    private static void build(TestServerContext server)
    {
        for (var pylon : new BlockPos[] { PYLON_A, PYLON_B })
        {
            server.runCommand("setblock " + at(pylon) + " voidheart:azurium_pylon");
            server.runCommand("setblock " + at(pylon.above()) + " voidheart:small_azurium_bundle[facing=up]");
        }
        server.runCommand("setblock " + at(LANTERN_1.below()) + " voidheart:voidstone_polished");
        server.runCommand("setblock " + at(LANTERN_1) + " voidheart:azurium_lantern[hanging=false]");
        server.runCommand("setblock " + at(LANTERN_2.above()) + " voidheart:voidstone_polished");
        server.runCommand("setblock " + at(LANTERN_2) + " voidheart:azurium_lantern[hanging=true]");
        server.runCommand("setblock " + at(SOURCE) + " voidheart:voidstone_chiseled");
        server.runCommand("setblock " + at(MACHINE) + " voidheart:voidstone_chiseled");
    }

    private static void checkChain(ClientGameTestContext context, TestServerContext server)
    {
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var layout = VoidGrid.get(level).layout();
            expect(level.getBlockState(LANTERN_2).is(VoidGridContent.AZURIUM_LANTERN), "The hanging lantern should stay under its block, found " + level.getBlockState(LANTERN_2));
            expect(layout.pylons().size() == 4, "Two pylons and two lanterns should be in the grid, found " + layout.pylons().size());
            expect(layout.arcs().length == 3, "Pylon, lantern, lantern and pylon should arc in a line 18 blocks apart, found " + layout.arcs().length + " arcs");
            expect(level.getBlockEntity(LANTERN_1) instanceof AzuriumLanternTile, "The lantern should have its block entity");
        });

        server.runOnServer(minecraft ->
        {
            OFFERS.put(SOURCE, 50L);
            ASKS.put(MACHINE, 60L);
        });
        context.waitTicks(20);
        expectLast(server, 50, "A source offering 50 a tick 54 blocks away through two lanterns");

        server.runOnServer(minecraft ->
        {
            OFFERS.put(SOURCE, 500L);
            ASKS.put(MACHINE, 500L);
        });
        context.waitTicks(20);
        expectLast(server, VoidGridBalance.LANTERN_CAP, "At its cap");
    }

    private static void expectLast(TestServerContext server, long perTick, String what)
    {
        server.runOnServer(minecraft ->
        {
            long last = LAST.getOrDefault(MACHINE, 0L);
            expect(last == perTick, what + ", the machine should get " + perTick + " a tick, it got " + last);
        });
    }

    private static void checkNoField(TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            expect(VoidGrid.pylonsCovering(level, NEAR).isEmpty(), "A lantern should hold no field");
            expect(VoidEnergy.available(level, NEAR) == 0, "Nothing beside a lantern should be able to draw, " + VoidEnergy.available(level, NEAR) + " is available");
        });
    }

    private static void screenshots(ClientGameTestContext context, TestServerContext server)
    {
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
        context.waitTicks(2 * VoidGridBalance.DISPLAY_TICKS + 5);
        context.getInput().pressKey(InputConstants.KEY_F1);

        aimFrom(context, server, 29, Y + 6, Z - 22, 29, Y + 1, Z, 5);
        context.takeScreenshot("azurium-lantern-chain");
        aimFrom(context, server, 20.5, Y + 2, Z - 3, 20.5, Y + 1.3, Z + 0.5, 5);
        context.takeScreenshot("azurium-lantern-standing-close");
        aimFrom(context, server, 38.5, Y + 1, Z - 3, 38.5, Y + 1.3, Z + 0.5, 5);
        context.takeScreenshot("azurium-lantern-hanging-close");

        server.runCommand("tick freeze");
        for (int step = 0; step < 6; step++)
        {
            aimFrom(context, server, 26 + step * 0.06, Y + 2.5, Z - 3 + step * 0.09, 29, Y + 1.3, Z + 0.5, 2);
            context.takeScreenshot("azurium-lantern-arc-sweep-" + step);
        }
        server.runCommand("tick unfreeze");

        // In hand, then Jade on the standing lantern with the HUD on
        context.getInput().pressKey(InputConstants.KEY_F1);
        server.runCommand("item replace entity @a weapon.mainhand with voidheart:azurium_lantern");
        aimFrom(context, server, 20.5, Y + 1.6, Z - 2.5, 20.5, Y + 1.2, Z + 0.5, 10);
        context.takeScreenshot("azurium-lantern-jade");
        server.runCommand("item replace entity @a weapon.mainhand with air");
    }

    private static void checkTooFar(ClientGameTestContext context, TestServerContext server)
    {
        var farther = LANTERN_1.east();
        server.runCommand("setblock " + at(LANTERN_1) + " air");
        server.runCommand("setblock " + at(farther.below()) + " voidheart:voidstone_polished");
        server.runCommand("setblock " + at(farther) + " voidheart:azurium_lantern[hanging=false]");
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            var layout = VoidGrid.get(minecraft.overworld()).layout();
            expect(layout.arcs().length == 2, "A lantern 19 blocks from a small pylon's bundle and 17 from the other lantern should keep one arc of its two, found "
                    + layout.arcs().length + " arcs in all");
        });
        context.waitTicks(20);
        expectLast(server, 0, "With the first arc broken");
        server.runCommand("setblock " + at(farther) + " air");
        server.runCommand("setblock " + at(farther.below()) + " air");
        server.runCommand("setblock " + at(LANTERN_1) + " voidheart:azurium_lantern[hanging=false]");
        context.waitTicks(5);
    }

    private static void checkDrop(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("kill @e[type=item]");
        server.runCommand("setblock " + at(LANTERN_1) + " air destroy");
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var items = level.getEntitiesOfClass(ItemEntity.class, new AABB(LANTERN_1).inflate(3));
            expect(items.stream().anyMatch(item -> item.getItem().is(VoidGridContent.AZURIUM_LANTERN.asItem())),
                    "A broken lantern should drop itself, dropped " + items.stream().map(item -> item.getItem().toString()).toList());
            expect(VoidGrid.get(level).layout().arcs().length == 1, "Only the lantern-to-pylon arc on the far side should be left");
        });
        server.runCommand("kill @e[type=item]");
    }

    private static void checkLore(ClientGameTestContext context)
    {
        context.runOnClient(minecraft ->
        {
            var lines = new ItemStack(VoidGridContent.AZURIUM_LANTERN).getTooltipLines(Item.TooltipContext.of(minecraft.level), minecraft.player, TooltipFlag.NORMAL)
                    .stream().map(line -> line.getString()).toList();
            expect(lines.stream().anyMatch(line -> line.contains("Carry void energy farther")), "The lantern should show its lore, shows " + lines);
            expect(lines.getFirst().equals("Azurium Lantern"), "The lantern should be named, shows " + lines.getFirst());
        });
    }
}
