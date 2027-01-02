package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.conquest.WarLean;
import net.voxelindustry.voidheart.client.render.conquest.WarTables;
import net.voxelindustry.voidheart.client.render.conquest.portal.GateDoors;
import net.voxelindustry.voidheart.client.screen.GateScreen;
import net.voxelindustry.voidheart.client.screen.WarLeanScreen;
import net.voxelindustry.voidheart.common.content.blight.Blueprints;
import net.voxelindustry.voidheart.common.content.conquest.ConquestContent;
import net.voxelindustry.voidheart.common.content.conquest.haul.HaulBalance;
import net.voxelindustry.voidheart.common.content.conquest.haul.HaulContent;
import net.voxelindustry.voidheart.common.content.conquest.haul.HaulSight.Stage;
import net.voxelindustry.voidheart.common.content.conquest.lens.AdriftWorlds;
import net.voxelindustry.voidheart.common.content.conquest.lens.Waged;
import net.voxelindustry.voidheart.common.content.conquest.lens.Wars;
import net.voxelindustry.voidheart.common.content.conquest.muster.MusterContent;
import net.voxelindustry.voidheart.common.content.conquest.portal.ConquestCoreTile;
import net.voxelindustry.voidheart.common.content.conquest.portal.GateBalance;
import net.voxelindustry.voidheart.common.content.conquest.portal.GateContent;
import net.voxelindustry.voidheart.common.content.conquest.portal.GateTelling;
import net.voxelindustry.voidheart.common.content.conquest.portal.GateTelling.State;
import net.voxelindustry.voidheart.common.content.conquest.war.War;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSize;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.RavenousStorageTile;
import net.voxelindustry.voidheart.common.content.oculus.OculusTableStructure;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;

import java.util.List;
import java.util.Optional;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A world won, then hauled in: fed by a relay, called from the table with two presses, held back while the hold has no room for what its land owes, pulled
 * while a squad waits at the portal, stopped by a broken ring, left in the middle and opened again, until its light lies in the hold and the portal stands
 * open on nothing and takes another world. That one is lost with its core broken out while its chains pull.
 */
public class ConquestHaulClientTest implements FabricClientGameTest
{
    private static final int      Y      = FLAT_FEET;
    private static final BlockPos TABLE  = new BlockPos(0, Y, 0), ANCHOR = TABLE.offset(-1, 0, -1);
    private static final Vec3     STANDS = new Vec3(0.5, Y, 3.1);
    private static final BlockPos CORE   = new BlockPos(23, Y + 2, 6);
    private static final double   MIDDLE = 21;
    private static final int      SQUAD_Z = -37;
    private static final int      WIDE   = 1280, HIGH = 720;
    private static final int      SENT   = 60, WAIT = 1200, GLIDE = 30;
    private static final int      LEFT_AT = 60;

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
                resize(context, WIDE, HIGH, 2);
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                hideGui(context, false);
                won(context, server);
                asks(context, server);
                called(context, server);
                pulls(context, server);
                snags(context, server);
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
                goesOn(context, server);
                gives(context, server);
                another(context, server);
            }
            finally
            {
                server.runOnServer(minecraft -> Wars.clear());
                restoreClient(context, server, saved);
            }
        }
    }

    private static void won(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("fill -1 " + Y + " -1 1 " + Y + " 1 voidheart:oculus_table");
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            for (int x = -1; x <= 1; x++)
                for (int z = -1; z <= 1; z++)
                    OculusTableStructure.getTile(minecraft.overworld(), TABLE.offset(x, 0, z)).setOwner(Optional.of(player.getUUID()));
            player.getInventory().setItem(0, new ItemStack(ConquestContent.DOMINION_LENS));
            player.getInventory().setSelectedSlot(0);
            useOn(player, TABLE);
            player.getInventory().setItem(0, ItemStack.EMPTY);
        });
        portal(context, server, "build");
        server.runOnServer(minecraft -> expect(core(minecraft) != null, "The portal should stand where the test looks for it"));
        portal(context, server, "give verdant holy");
        portal(context, server, "fill");
        portal(context, server, "cross 4 medium flesh claws biped");
        context.waitTicks(20);
        server.runOnServer(minecraft -> expect(core(minecraft).spaceFor(EssenceRegistry.CONTRAVOID) == 0, "A world still fought over asks for no Contravoid"));
        portal(context, server, "steep 100");
        waitFor(context, server, WAIT, "With all its land steeped the world should be won", minecraft -> waged(minecraft).war().outcome() == War.Outcome.WON);
        waitFor(context, server, WAIT, "A world taken is a discovery by its land and by its people", minecraft -> discovered(minecraft, "taken_land/verdant") && discovered(minecraft, "taken_people/holy"));
        waitFor(context, server, WAIT, "And an advancement", minecraft -> advanced(minecraft, "conquest_taken") && advanced(minecraft, "conquest_landing"));
        server.runOnServer(minecraft -> expect(!discovered(minecraft, "hauled_world") && !advanced(minecraft, "conquest_hauled"), "But it isn't hauled in yet"));
    }

    private static void asks(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            expect(stage(minecraft) == Stage.ASKS && !core(minecraft).haul(), "It can't be hauled for nothing");
            expect(core(minecraft).spaceFor(EssenceRegistry.CONTRAVOID) == HaulBalance.asks(size(minecraft)), "It should ask for Contravoid");
        });
        lean(context, server);
        expectClient(context, "With no Contravoid the plate shouldn't be there to press", minecraft -> screen(minecraft).haulPlate() == null);
        shot(context, "lean-asks");
        leave(context);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var relay = CORE.east(2);
            level.setBlockAndUpdate(relay, VoidHeartBlocks.RAVENOUS_RELAY.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.EAST));
            level.setBlockAndUpdate(relay.east(2), VoidHeartBlocks.RAVENOUS_STORAGE.defaultBlockState());
            ((RavenousStorageTile) level.getBlockEntity(relay.east(2))).receive(EssenceRegistry.CONTRAVOID, 4_000);
        });
        waitFor(context, server, WAIT, "A relay should bring it", minecraft -> waged(minecraft).haul().held() >= 4_000);
        open(context, server);
        shot(context, "gate-asks");
        close(context);
        portal(context, server, "haul fill");
        server.runOnServer(minecraft ->
        {
            expect(stage(minecraft) == Stage.READY && GateTelling.state(core(minecraft)) == State.READY, "Fed whole, it should be ready, not " + stage(minecraft));
            expect(core(minecraft).spaceFor(EssenceRegistry.CONTRAVOID) == 0, "And ask for no more");
        });
        open(context, server);
        shot(context, "gate-ready");
        close(context);
    }

    private static void called(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            for (int slot = 1; slot < GateBalance.HOLD; slot++)
                core(minecraft).setItem(slot, new ItemStack(Items.COBBLESTONE, 64));
        });
        lean(context, server);
        waitForClient(context, SENT, "The plate should be there to press", minecraft -> screen(minecraft).haulPlate() != null);
        hover(context, context.computeOnClient(minecraft -> screen(minecraft).haulPlate()));
        shot(context, "lean-ready");
        pressHaul(context);
        shot(context, "lean-sure");
        server.runOnServer(minecraft -> expect(!waged(minecraft).haul().called(), "One press should only ask"));
        pressHaul(context);
        waitFor(context, server, SENT, "The second should call it in", minecraft -> waged(minecraft).haul().called());
        waitFor(context, server, SENT, "With more owed than its hold takes it should wait", minecraft -> stage(minecraft) == Stage.FULL && core(minecraft).full());
        context.waitTicks(40);
        server.runOnServer(minecraft -> expect(!waged(minecraft).haul().begun(), "And no chain go out meanwhile"));
        context.getInput().setCursorPos(4, 4);
        shot(context, "lean-full");
        for (int tries = 0; !server.computeOnServer(ConquestHaulClientTest::emptied); tries++)
        {
            expect(tries < 60, "The chains should go out once the hold has room");
            context.waitTicks(4);
        }
        waitForClient(context, SENT, "The table should show them", minecraft -> WarTables.pulled(ANCHOR) > 0);
        expectClient(context, "With nothing more to press", minecraft -> screen(minecraft).haulPlate() == null);
        leave(context);
        portal(context, server, "haul 30");
        lean(context, server);
        shot(context, "lean-pulls");
        leave(context);
    }

    private static void pulls(ClientGameTestContext context, TestServerContext server)
    {
        stand(context, server, MIDDLE, SQUAD_Z, 180);
        server.runCommand("execute as @a at @s run voidheart conquest muster raise 8 medium flesh claws biped");
        stand(context, server, MIDDLE, SQUAD_Z - 1, 0);
        server.runCommand("execute as @a at @s run voidheart conquest muster road 30");
        waitFor(context, server, WAIT * 2, () -> "A squad should wait before it: " + told(server), minecraft -> minecraft.overworld()
                .getEntities(MusterContent.COMMANDING_SKULL, skull -> !skull.isRemoved()).stream().anyMatch(skull -> skull.told().getString().contains("taken")));
        server.runOnServer(minecraft ->
        {
            expect(waged(minecraft).war().bodies() == 4, "Nobody should go through to a world being hauled");
            expect(GateTelling.state(core(minecraft)) == State.HAULED, "Its portal should say so");
            expect(!player(minecraft).gameMode.destroyBlock(CORE), "Its core should take a second blow");
        });
        context.waitTicks(3);
        expect(!overlay(context).isEmpty(), "And warn at the first");
    }

    private static void snags(ClientGameTestContext context, TestServerContext server)
    {
        var brick = server.computeOnServer(minecraft -> core(minecraft).shape().ring().stream().filter(pos -> !pos.equals(CORE) && pos.getY() > CORE.getY()).findFirst().orElseThrow());
        server.runOnServer(minecraft -> minecraft.overworld().removeBlock(brick, false));
        waitFor(context, server, SENT, "A broken ring should hold it up", minecraft -> stage(minecraft) == Stage.SNAGGED);
        int held = server.computeOnServer(minecraft -> waged(minecraft).haul().pulled());
        context.waitTicks(60);
        server.runOnServer(minecraft ->
        {
            expect(waged(minecraft).haul().pulled() == held, "For as long as it is broken");
            minecraft.overworld().setBlockAndUpdate(brick, VoidHeartBlocks.VOIDSTONE_BRICKS.defaultBlockState());
        });
        waitFor(context, server, SENT, "Mended, the chains should pull again", minecraft -> stage(minecraft) == Stage.PULLS && waged(minecraft).haul().pulled() > held);
        portal(context, server, "haul " + LEFT_AT);
    }

    private static void goesOn(ClientGameTestContext context, TestServerContext server)
    {
        waitFor(context, server, SENT, "Opened again it should go on from where it was left", minecraft -> waged(minecraft) != null && waged(minecraft).haul().pulled() >= LEFT_AT
                && waged(minecraft).haul().pulled() < LEFT_AT + 20);
        before(context, server);
        waitForClient(context, WAIT, "And be shown folded as far on both", minecraft -> WarTables.pulled(ANCHOR) >= LEFT_AT && GateDoors.describe(CORE).contains("quads"));
        shot(context, "opened-again");
    }

    private static void gives(ClientGameTestContext context, TestServerContext server)
    {
        int number = server.computeOnServer(minecraft -> waged(minecraft).number());
        int shards = HaulBalance.gives(server.computeOnServer(ConquestHaulClientTest::size));
        expect(!server.computeOnServer(ConquestHaulClientTest::knowsShadowFlesh), "No blueprint should come of a world not yet hauled in");
        portal(context, server, "haul " + (HaulBalance.SECONDS - 3));
        before(context, server);
        waitForClient(context, WAIT, "What it leaves should drift out of the portal", minecraft -> GateDoors.leaving(CORE) == shards);
        server.runOnServer(minecraft ->
        {
            expect(light(minecraft) == shards, "Its Firstlight should lie in the hold, not " + light(minecraft));
            expect(GateTelling.state(core(minecraft)) == State.EMPTIED, "And its portal stand open on nothing, not " + GateTelling.state(core(minecraft)));
            expect(AdriftWorlds.of(minecraft, player(minecraft).getUUID()).find(number).isEmpty(), "That world is gone from near its owner");
            expect(minecraft.overworld().getBlockState(BlockPos.containing(MIDDLE, Y + 1, CORE.getZ())).is(GateContent.VEIL), "The opening is still filled");
        });
        waitFor(context, server, WAIT, "The first world hauled in should teach Shadow Flesh's blueprint", ConquestHaulClientTest::knowsShadowFlesh);
        waitFor(context, server, WAIT, "And be a discovery and an advancement", minecraft -> discovered(minecraft, "hauled_world") && advanced(minecraft, "conquest_hauled"));
        waitForClient(context, WAIT, "The last of it should be drawn into the core", minecraft -> GateDoors.leaving(CORE) == 0);
        open(context, server);
        shot(context, "gate-emptied");
        close(context);
        waitFor(context, server, WAIT, "The table should be done with it", minecraft -> waged(minecraft) == null);
        server.runOnServer(minecraft ->
        {
            expect(core(minecraft).look().emptied(), "Its portal stays open on nothing");
            player(minecraft).getInventory().setItem(0, new ItemStack(HaulContent.FIRSTLIGHT, 8));
        });
        before(context, server);
        context.waitTicks(20);
        shot(context, "firstlight-held");
        server.runOnServer(minecraft -> player(minecraft).getInventory().setItem(0, ItemStack.EMPTY));
    }

    private static void another(ClientGameTestContext context, TestServerContext server)
    {
        portal(context, server, "give frozen giants");
        server.runOnServer(minecraft -> expect(waged(minecraft) != null && core(minecraft).fought() && !core(minecraft).look().emptied(), "It should take another world"));
        portal(context, server, "haul");
        for (int tries = 0; !server.computeOnServer(ConquestHaulClientTest::emptied); tries++)
        {
            expect(tries < 60, "That one's chains should go out as well");
            context.waitTicks(4);
        }
        server.runOnServer(minecraft ->
        {
            expect(!player(minecraft).gameMode.destroyBlock(CORE), "The first blow on its core should break nothing");
            expect(player(minecraft).gameMode.destroyBlock(CORE), "The second should");
        });
        context.waitTicks(40);
        server.runOnServer(minecraft ->
        {
            expect(waged(minecraft) == null, "With its core gone so is that world");
            expect(minecraft.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(CORE).inflate(6)).stream().noneMatch(item -> item.getItem().is(HaulContent.FIRSTLIGHT)),
                    "With nothing hauled");
            expect(minecraft.overworld().isEmptyBlock(BlockPos.containing(MIDDLE, Y + 1, CORE.getZ())), "And the opening clear");
        });
    }

    // Working it ------------------------------------------------------------------------------------------------------

    private static void portal(ClientGameTestContext context, TestServerContext server, String what)
    {
        aimCamera(server, MIDDLE - 0.5, Y, 0.5, MIDDLE - 0.5, Y + 1.6, 10);
        context.waitTicks(3);
        server.runCommand("execute as @a at @s run voidheart conquest portal " + what);
        context.waitTicks(2);
    }

    private static void before(ClientGameTestContext context, TestServerContext server)
    {
        aimFrom(context, server, MIDDLE + 0.6, Y + 0.7, 0.5, MIDDLE, Y + 2.3, 6.5, 4);
    }

    private static void stand(ClientGameTestContext context, TestServerContext server, double x, double z, int yaw)
    {
        server.runCommand("tp @a " + x + " " + Y + " " + z + " " + yaw + " 0");
        context.waitTicks(3);
    }

    private static void lean(ClientGameTestContext context, TestServerContext server)
    {
        aimFrom(context, server, STANDS.x, STANDS.y, STANDS.z, 0.5, Y + 0.7, 0.8, 6);
        rightClick(context);
        waitForClient(context, GLIDE, "The view should come to rest over the table", minecraft -> minecraft.gui.screen() instanceof WarLeanScreen screen && screen.lean().over());
        context.getInput().setCursorPos(4, 4);
        context.waitTicks(4);
    }

    private static void leave(ClientGameTestContext context)
    {
        context.runOnClient(minecraft -> minecraft.gui.screen().onClose());
        waitForClient(context, GLIDE * 2, "The view should go back", minecraft -> !WarLean.leaning());
    }

    private static void pressHaul(ClientGameTestContext context)
    {
        click(context, context.computeOnClient(minecraft -> screen(minecraft).haulPlate()));
        context.waitTicks(2);
    }

    private static WarLeanScreen screen(Minecraft minecraft)
    {
        if (minecraft.gui.screen() instanceof WarLeanScreen screen)
            return screen;
        throw new AssertionError("The player should be leaning over the table, found " + minecraft.gui.screen());
    }

    private static void open(ClientGameTestContext context, TestServerContext server)
    {
        aimFrom(context, server, CORE.getX() + 0.4, Y, CORE.getZ() - 2.5, CORE.getX() + 0.5, CORE.getY() + 0.5, CORE.getZ() + 0.5, 6);
        rightClick(context);
        waitForClient(context, SENT, "The portal's screen should open", minecraft -> minecraft.gui.screen() instanceof GateScreen);
        context.waitTicks(10);
    }

    private static void close(ClientGameTestContext context)
    {
        context.runOnClient(minecraft -> minecraft.player.closeContainer());
        context.waitTicks(4);
    }

    private static void shot(ClientGameTestContext context, String name)
    {
        context.runOnClient(minecraft -> minecraft.gui.toastManager().clear());
        context.takeScreenshot(TestScreenshotOptions.of("haul-" + name).withSize(WIDE, HIGH));
    }

    private static ConquestCoreTile core(MinecraftServer minecraft)
    {
        return (ConquestCoreTile) minecraft.overworld().getBlockEntity(CORE);
    }

    private static Waged waged(MinecraftServer minecraft)
    {
        return Wars.of(player(minecraft).getUUID());
    }

    private static WorldSize size(MinecraftServer minecraft)
    {
        return waged(minecraft).war().plan().spec().size();
    }

    private static Stage stage(MinecraftServer minecraft)
    {
        return waged(minecraft).haulSight().orElseThrow().stage();
    }

    private static boolean knowsShadowFlesh(MinecraftServer minecraft)
    {
        return knowledge(minecraft).knowsBlueprint(Blueprints.SHADOW_FLESH);
    }

    private static boolean emptied(MinecraftServer minecraft)
    {
        core(minecraft).clearContent();
        return waged(minecraft).haul().begun();
    }

    private static int light(MinecraftServer minecraft)
    {
        int light = 0;
        for (int slot = 0; slot < GateBalance.HOLD; slot++)
            light += core(minecraft).getItem(slot).is(HaulContent.FIRSTLIGHT) ? core(minecraft).getItem(slot).getCount() : 0;
        return light;
    }

    private static List<String> told(TestServerContext server)
    {
        return server.computeOnServer(minecraft -> minecraft.overworld().getEntities(MusterContent.COMMANDING_SKULL, skull -> !skull.isRemoved()).stream()
                .map(skull -> skull.told().getString()).toList());
    }
}
