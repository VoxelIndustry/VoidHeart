package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.energy.VoidEnergy;
import net.voxelindustry.voidheart.common.energy.grid.AzuriumPylonTile;
import net.voxelindustry.voidheart.common.energy.grid.VoidGridBalance;
import net.voxelindustry.voidheart.common.energy.grid.VoidGridContent;
import net.voxelindustry.voidheart.common.energy.superfluid.SuperfluidBalance;
import net.voxelindustry.voidheart.common.energy.superfluid.TesseractItem;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static net.voxelindustry.voidheart.gametest.GameTestKit.FLAT_FEET;
import static net.voxelindustry.voidheart.gametest.GameTestKit.aimFrom;
import static net.voxelindustry.voidheart.gametest.GameTestKit.clearArea;
import static net.voxelindustry.voidheart.gametest.GameTestKit.clearScene;
import static net.voxelindustry.voidheart.gametest.GameTestKit.expect;
import static net.voxelindustry.voidheart.gametest.GameTestKit.freezeTime;
import static net.voxelindustry.voidheart.gametest.GameTestKit.player;
import static net.voxelindustry.voidheart.gametest.GameTestKit.useOn;

/**
 * Superfluid rings on azurium pylons and lanterns, in a real world.
 * <ul>
 *     <li>A tesseract used on a pylon, or on the bundle in its claws, winds a ring about it for a pearl ring's worth, and each ring has it pass four
 *     times as much again; a chain still passes only what its narrowest pylon does.</li>
 *     <li>Sneaking, the tesseract takes a ring back whole. It refuses with too little held, with no room, and past four rings.</li>
 *     <li>A broken pylon keeps its rings on its item, and set down again wears them.</li>
 *     <li>A lantern takes rings too, and both are captured wearing them.</li>
 * </ul>
 * The source and machine are stand-ins that offer and draw every tick from a server tick hook.
 */
public class PylonRingsClientTest implements FabricClientGameTest
{
    private static final int Y = FLAT_FEET;

    // A source in a medium pylon's field, a large pylon arcing to it, and a machine only the large one covers
    private static final BlockPos SOURCE  = new BlockPos(0, Y, 0);
    private static final BlockPos MEDIUM  = new BlockPos(2, Y, 0);
    private static final BlockPos LARGE   = new BlockPos(26, Y, 0);
    private static final BlockPos MACHINE = new BlockPos(29, Y, 0);
    private static final BlockPos LANTERN = new BlockPos(24, Y, 2);

    private static final long PLENTY = 1_000_000;
    private static final int  RING   = SuperfluidBalance.RING_UNITS;

    private static final Map<BlockPos, Long> ASKS   = new ConcurrentHashMap<>();
    private static final Map<BlockPos, Long> OFFERS = new ConcurrentHashMap<>();
    private static final Map<BlockPos, Long> LAST   = new ConcurrentHashMap<>();
    private static boolean hooked;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        hook();
        var camera = context.computeOnClient(minecraft -> minecraft.options.getCameraType());
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamerule spawn_mobs false");
            server.runCommand("gamemode survival @a");
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            clearArea(server, 0);
            clearScene(server);
            server.runCommand("tp @a 14.5 " + Y + " -3.5");
            context.waitTicks(5);

            build(server);
            ringsMultiply(context, server);
            sneakingTakesOneBack(context, server);
            refusals(context, server);
            brokenKeepsItsRings(context, server);
            show(context, server);
            server.runOnServer(minecraft ->
            {
                ASKS.clear();
                OFFERS.clear();
                LAST.clear();
            });
            clearScene(server);
        }
        finally
        {
            context.runOnClient(minecraft -> minecraft.options.setCameraType(camera));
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

    private static String at(BlockPos pos)
    {
        return pos.getX() + " " + pos.getY() + " " + pos.getZ();
    }

    private static void build(TestServerContext server)
    {
        server.runCommand("setblock " + at(MEDIUM) + " voidheart:azurium_pylon");
        server.runCommand("setblock " + at(MEDIUM.above()) + " voidheart:medium_azurium_bundle[facing=up]");
        server.runCommand("setblock " + at(LARGE) + " voidheart:azurium_pylon");
        server.runCommand("setblock " + at(LARGE.above()) + " voidheart:large_azurium_bundle[facing=up]");
        server.runCommand("setblock " + at(SOURCE) + " voidheart:voidstone_chiseled");
        server.runCommand("setblock " + at(MACHINE) + " voidheart:voidstone_chiseled");
        server.runOnServer(minecraft ->
        {
            OFFERS.put(SOURCE, PLENTY);
            ASKS.put(MACHINE, PLENTY);
            player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, TesseractItem.full());
        });
    }

    private static AzuriumPylonTile pylon(MinecraftServer minecraft, BlockPos pos)
    {
        return (AzuriumPylonTile) minecraft.overworld().getBlockEntity(pos);
    }

    private static int held(MinecraftServer minecraft)
    {
        return TesseractItem.held(player(minecraft).getMainHandItem());
    }

    private static void expectCarried(ClientGameTestContext context, TestServerContext server, long perTick, String what)
    {
        context.waitTicks(VoidGridBalance.REBUILD_TICKS + 2 * VoidGridBalance.DISPLAY_TICKS);
        server.runOnServer(minecraft ->
        {
            long last = LAST.getOrDefault(MACHINE, 0L);
            expect(last == perTick, what + ": the machine should get " + perTick + " a tick, it got " + last);
        });
    }

    private static void use(TestServerContext server, BlockPos pos, boolean sneaking)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.setShiftKeyDown(sneaking);
            useOn(player, pos);
            player.setShiftKeyDown(false);
        });
    }

    private static void ringsMultiply(ClientGameTestContext context, TestServerContext server)
    {
        expectCarried(context, server, VoidGridBalance.MEDIUM_CAP, "Bare, the medium pylon holds the chain");

        // Used on the bundle in the large pylon's claws, it winds the pylon; the medium one still holds the chain
        use(server, LARGE.above(), false);
        server.runOnServer(minecraft ->
        {
            expect(pylon(minecraft, LARGE).rings() == 1, "A tesseract used on a pylon's bundle should wind a ring about the pylon");
            expect(pylon(minecraft, LARGE).cap() == 4 * VoidGridBalance.LARGE_CAP, "One ring should pass four times as much, it passes " + pylon(minecraft, LARGE).cap());
            expect(held(minecraft) == SuperfluidBalance.TESSERACT_CAPACITY - RING, "A ring should cost a pearl ring's worth, the tesseract holds " + held(minecraft));
        });
        expectCarried(context, server, VoidGridBalance.MEDIUM_CAP, "A ring on the large pylon alone");

        use(server, MEDIUM, false);
        expectCarried(context, server, 4 * VoidGridBalance.MEDIUM_CAP, "A ring on each");

        use(server, MEDIUM, false);
        server.runOnServer(minecraft -> expect(pylon(minecraft, MEDIUM).cap() == 16 * VoidGridBalance.MEDIUM_CAP, "Two rings should pass sixteen times as much"));
        expectCarried(context, server, 4 * VoidGridBalance.LARGE_CAP, "Two rings on the medium, one on the large");

        context.waitTicks(5);
        context.runOnClient(minecraft ->
        {
            var medium = (AzuriumPylonTile) minecraft.level.getBlockEntity(MEDIUM);
            expect(medium != null && medium.rings() == 2, "The client should see the medium pylon's two rings");
        });
    }

    private static void sneakingTakesOneBack(ClientGameTestContext context, TestServerContext server)
    {
        use(server, LARGE, true);
        server.runOnServer(minecraft ->
        {
            expect(pylon(minecraft, LARGE).rings() == 0, "Sneaking, the tesseract should take the ring back");
            expect(held(minecraft) == SuperfluidBalance.TESSERACT_CAPACITY - 2 * RING, "The ring should come back whole, the tesseract holds " + held(minecraft));
        });
        expectCarried(context, server, VoidGridBalance.LARGE_CAP, "The large pylon bare again");

        use(server, LARGE, true);
        server.runOnServer(minecraft -> expect(held(minecraft) == SuperfluidBalance.TESSERACT_CAPACITY - 2 * RING,
                "With no ring to take, the tesseract should gain nothing"));
    }

    private static void refusals(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft -> TesseractItem.setHeld(player(minecraft).getMainHandItem(), RING - 1));
        use(server, LARGE, false);
        server.runOnServer(minecraft ->
        {
            expect(pylon(minecraft, LARGE).rings() == 0, "Less than a ring's worth should wind nothing");
            expect(held(minecraft) == RING - 1, "A refused ring should cost nothing");
        });

        server.runOnServer(minecraft -> TesseractItem.setHeld(player(minecraft).getMainHandItem(), SuperfluidBalance.TESSERACT_CAPACITY));
        use(server, MEDIUM, true);
        server.runOnServer(minecraft -> expect(pylon(minecraft, MEDIUM).rings() == 2, "A brimming tesseract has no room to take a ring back"));

        use(server, MEDIUM, false);
        use(server, MEDIUM, false);
        server.runOnServer(minecraft ->
        {
            expect(pylon(minecraft, MEDIUM).rings() == VoidGridBalance.MAX_RINGS, "Four rings should wind on");
            expect(held(minecraft) == SuperfluidBalance.TESSERACT_CAPACITY - 2 * RING, "Two more rings should cost two rings' worth");
        });
        use(server, MEDIUM, false);
        server.runOnServer(minecraft ->
        {
            expect(pylon(minecraft, MEDIUM).rings() == VoidGridBalance.MAX_RINGS, "No fifth ring should wind on");
            expect(held(minecraft) == SuperfluidBalance.TESSERACT_CAPACITY - 2 * RING, "A fifth ring should cost nothing");
        });
    }

    private static void brokenKeepsItsRings(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("kill @e[type=item]");
        server.runCommand("setblock " + at(MEDIUM) + " air destroy");
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            var items = minecraft.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(MEDIUM).inflate(3));
            var dropped = items.stream().map(ItemEntity::getItem).filter(stack -> stack.is(VoidGridContent.AZURIUM_PYLON.asItem())).findFirst();
            expect(dropped.isPresent(), "A broken pylon should drop itself");
            int rings = dropped.get().getOrDefault(VoidGridContent.SUPERFLUID_RINGS, 0);
            expect(rings == VoidGridBalance.MAX_RINGS, "A broken pylon should keep its four rings on its item, keeps " + rings);

            // Set down again, it wears them
            var player = player(minecraft);
            player.setItemInHand(InteractionHand.MAIN_HAND, dropped.get().copy());
            useOn(player, MEDIUM.below());
            expect(pylon(minecraft, MEDIUM) != null && pylon(minecraft, MEDIUM).rings() == VoidGridBalance.MAX_RINGS,
                    "A pylon set down from a ringed item should wear its rings");
        });
        server.runCommand("kill @e[type=item]");
        server.runCommand("setblock " + at(MEDIUM.above()) + " voidheart:medium_azurium_bundle[facing=up]");
        expectCarried(context, server, VoidGridBalance.LARGE_CAP, "The medium pylon back with four rings, the large bare");
    }

    private static void show(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("setblock " + at(LANTERN) + " voidheart:azurium_lantern");
        server.runOnServer(minecraft ->
        {
            player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, TesseractItem.full());
        });
        for (int ring = 0; ring < VoidGridBalance.MAX_RINGS; ring++)
            use(server, LARGE, false);
        server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, TesseractItem.full()));
        use(server, LANTERN, false);
        use(server, LANTERN, false);
        server.runOnServer(minecraft ->
        {
            expect(pylon(minecraft, LARGE).rings() == 4, "The large pylon should wear four rings");
            expect(pylon(minecraft, LANTERN).rings() == 2, "A lantern should take rings too");
            expect(pylon(minecraft, LANTERN).cap() == 16 * VoidGridBalance.LANTERN_CAP, "A lantern's two rings should pass sixteen times as much");
            player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        });
        context.waitTicks(10);

        context.getInput().pressKey(InputConstants.KEY_F1);
        aimFrom(context, server, 26.5, Y, -3.5, 26.5, Y + 1.5, 0.5, 5);
        context.takeScreenshot("pylon-rings-large-four");
        aimFrom(context, server, 23.5, Y + 0.5, 0.2, 24.5, Y + 0.3, 2.5, 5);
        context.takeScreenshot("pylon-rings-lantern-two");
        aimFrom(context, server, 14.5, Y + 2, -8.5, 14, Y + 1, 0.5, 5);
        context.takeScreenshot("pylon-rings-chain");
        context.getInput().pressKey(InputConstants.KEY_F1);
    }
}
