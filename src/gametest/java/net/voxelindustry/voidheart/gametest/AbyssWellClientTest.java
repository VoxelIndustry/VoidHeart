package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.world.InteractionHand;
import net.voxelindustry.voidheart.client.screen.ResearchScreen;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.abysswell.PalatineGate;
import net.voxelindustry.voidheart.common.content.abysswell.WellBalance;
import net.voxelindustry.voidheart.common.content.abysswell.WellContent;
import net.voxelindustry.voidheart.common.content.abysswell.WellHeartBlock;
import net.voxelindustry.voidheart.common.content.abysswell.WellHeartTile;
import net.voxelindustry.voidheart.common.content.abysswell.WellLayout;
import net.voxelindustry.voidheart.common.content.abysswell.WellPartBlock;
import net.voxelindustry.voidheart.common.content.abysswell.WellSearch.Phase;
import net.voxelindustry.voidheart.common.content.abysswell.WellThroatTile;
import net.voxelindustry.voidheart.common.content.blight.Blueprints;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.PilgrimState;
import net.voxelindustry.voidheart.common.energy.creative.CreativeEnergyContent;
import net.voxelindustry.voidheart.common.world.palatine.VoidPalatine;
import net.voxelindustry.voidheart.common.world.shores.ShoresPilgrim;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The Abyss Well, from its blocks to the halls and back: an unfinished one shows what is missing, a whole one forms and comes apart, a search takes its
 * energy and essences and waits while starved, its mirror draws, breaks and opens, whoever walks in stands on a threshold's dais, the gate there leads
 * back before the well, a starved portal shuts, and whoever saw the last pilgrim fall learns of it.
 */
public class AbyssWellClientTest implements FabricClientGameTest
{
    /** Set to have the threshold as seen from its dais captured, which the portal's view is made from by abyss_well_view.lua. */
    private static final boolean CAPTURE_VIEW = Boolean.parseBoolean(System.getenv("ABYSS_WELL_VIEW"));
    private static final int VIEW_SIZE = 1024;
    private static final int WIDE_FOV  = 110;

    private static final BlockPos HEART  = new BlockPos(0, FLAT_FEET + 1, 0);
    private static final Direction FACING = Direction.SOUTH;
    private static final BlockPos SOURCE = new BlockPos(6, FLAT_FEET, -4);
    private static final BlockPos LECTERN = new BlockPos(0, FLAT_FEET, 2);
    private static final int LAND_TICKS = 2400;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var saved = context.computeOnClient(minecraft -> new ClientSettings(minecraft.options.getCameraType(), minecraft.gui.hud.isHidden()));
        int fov = context.computeOnClient(minecraft -> minecraft.options.fov().get());
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            try
            {
                world.getConnection().waitForChunksRender();
                freezeTime(server, "noon");
                server.runCommand("gamerule show_advancement_messages false");
                server.runCommand("gamemode creative @a");
                context.waitTicks(20);
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));

                checkPreview(context, server);
                hideGui(context, true);
                checkForming(context, server);
                checkSearch(context, server);
                checkMirror(context, server);
                checkCrossing(context, world, server);
                checkStarving(context, server);
                checkBlueprint(context, server);
                checkItems(context, server);
                checkResearch(context, server);
            }
            finally
            {
                context.runOnClient(minecraft -> minecraft.options.fov().set(fov));
                restoreClient(context, server, saved);
            }
        }
    }

    private static WellHeartTile heart(MinecraftServer minecraft)
    {
        return (WellHeartTile) minecraft.overworld().getBlockEntity(HEART);
    }

    private static Phase phase(MinecraftServer minecraft)
    {
        return heart(minecraft).search().phase();
    }

    private static void view(ClientGameTestContext context, TestServerContext server, double x, double z, String name)
    {
        view(context, server, x, z, 4);
        context.takeScreenshot(name);
    }

    private static void view(ClientGameTestContext context, TestServerContext server, double x, double z, int settle)
    {
        aimFrom(context, server, x, FLAT_FEET, z, 0.5, HEART.getY() + 0.5, 0.5, settle);
    }

    private static void checkPreview(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            level.setBlockAndUpdate(HEART, WellContent.WELL_HEART.defaultBlockState().setValue(WellHeartBlock.FACING, FACING));
            heart(minecraft).setOwner(player(minecraft).getUUID());
            // All the back stands, and something is in the way of one pane
            for (var part : WellLayout.parts())
            {
                if (part.kind() != WellLayout.Kind.PANE && part.offset().getY() < 1)
                    level.setBlockAndUpdate(HEART.offset(part.offset(FACING)), WellContent.block(part.kind()).defaultBlockState());
            }
            level.setBlockAndUpdate(HEART.offset(WellLayout.part(WellLayout.Kind.PANE, 1).offset(FACING)), Blocks.COBBLESTONE.defaultBlockState());
        });
        aimFrom(context, server, 0.5, FLAT_FEET, 5, 0.5, HEART.getY() + 0.5, 1, 10);
        context.takeScreenshot("abyss-well-loose");
        rightClick(context);
        waitFor(context, server, 40, "An unfinished well should show what is missing once used", minecraft -> heart(minecraft).isPreviewActive());
        context.waitTicks(4);
        expect(overlay(context).contains("not finished"), "It should say it is not finished, not: " + overlay(context));
        view(context, server, 4, 6, "abyss-well-preview");
    }

    private static void checkForming(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            for (var part : WellLayout.parts())
                minecraft.overworld().setBlockAndUpdate(HEART.offset(part.offset(FACING)), WellContent.block(part.kind()).defaultBlockState());
        });
        waitFor(context, server, 40, "The whole well should form", minecraft -> heart(minecraft).isFormed());
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            for (var part : WellLayout.parts())
            {
                var state = minecraft.overworld().getBlockState(HEART.offset(part.offset(FACING)));
                expect(state.getBlock() instanceof WellPartBlock block && state.getValue(block.spot()) == part.spot() && state.getValue(WellPartBlock.FACING) == FACING,
                        part + " should show its piece, not " + state);
            }
        });
        // The abyss comes up slowly in a mirror just formed
        context.waitTicks(40);
        view(context, server, 0.5, 6, "abyss-well-formed-front");
        view(context, server, 5, 4.5, "abyss-well-formed-side");
        view(context, server, -4, -5, "abyss-well-formed-back");

        var pane = HEART.offset(WellLayout.part(WellLayout.Kind.PANE, 5).offset(FACING));
        server.runOnServer(minecraft -> minecraft.overworld().destroyBlock(pane, false));
        waitFor(context, server, 5, "A well losing a pane should come apart", minecraft -> !heart(minecraft).isFormed());
        server.runOnServer(minecraft ->
        {
            var loose = minecraft.overworld().getBlockState(pane.above());
            expect(loose == WellContent.ABYSSAL_PANE.defaultBlockState(), "Its other panes should be loose again, not " + loose);
            minecraft.overworld().setBlockAndUpdate(pane, WellContent.ABYSSAL_PANE.defaultBlockState());
        });
        waitFor(context, server, 40, "It should form again with the pane back", minecraft -> heart(minecraft).isFormed());
    }

    /** Started by hand with nothing to run on, it waits; fed, it goes on and spends what it is given. */
    private static void checkSearch(ClientGameTestContext context, TestServerContext server)
    {
        view(context, server, 0.5, 4.5, 10);
        rightClick(context);
        waitFor(context, server, 20, "Using the mirror should set the well searching", minecraft -> phase(minecraft) == Phase.SEARCHING);
        context.waitTicks(20);
        server.runOnServer(minecraft ->
        {
            var heart = heart(minecraft);
            expect(heart.search().done() == 0 && heart.lack() == WellHeartTile.Lack.VOID, "With nothing given it should wait for Void, not " + heart.lack());
            var throat = (WellThroatTile) minecraft.overworld().getBlockEntity(HEART.relative(FACING.getOpposite()));
            expect(throat.receive(EssenceRegistry.VOID, 100_000) == WellBalance.VOID_KEPT, "Its throat should fill it with Void");
            expect(throat.receive(EssenceRegistry.CONTRAVOID, 100_000) == WellBalance.CONTRAVOID_KEPT, "Its throat should fill it with Contravoid");
            expect(throat.receive(EssenceRegistry.FIERY, 100) == 0, "Its throat should take nothing else");
        });
        context.waitTicks(10);
        server.runOnServer(minecraft -> expect(heart(minecraft).lack() == WellHeartTile.Lack.ENERGY, "It should wait for void energy, not " + heart(minecraft).lack()));
        server.runOnServer(minecraft -> minecraft.overworld().setBlockAndUpdate(SOURCE, CreativeEnergyContent.CREATIVE_VOID_WELL.defaultBlockState()));
        waitFor(context, server, 100, "With all it takes the search should go on", minecraft -> heart(minecraft).search().done() > 40);
        server.runOnServer(minecraft ->
        {
            var heart = heart(minecraft);
            var throat = (WellThroatTile) minecraft.overworld().getBlockEntity(HEART.relative(FACING.getOpposite()));
            int done = heart.search().done();
            expect(throat.amountOf(EssenceRegistry.VOID) == WellBalance.VOID_KEPT - done * WellBalance.SEARCH_VOID, "It should spend Void as it searches");
            expect(throat.amountOf(EssenceRegistry.CONTRAVOID) == WellBalance.CONTRAVOID_KEPT - done * WellBalance.SEARCH_CONTRAVOID, "It should spend Contravoid as it searches");
        });
    }

    private static void checkMirror(ClientGameTestContext context, TestServerContext server)
    {
        for (int percent : new int[] { 12, 50, 96 })
        {
            server.runCommand("execute positioned 0 " + HEART.getY() + " 0 run voidheart abysswell search " + percent);
            context.waitTicks(30);
            view(context, server, 0.5, 4.2, "abyss-well-search-" + percent);
        }
        view(context, server, 3.6, 3.4, "abyss-well-search-aslant");
        view(context, server, 0.5, 3.8, 10);
        server.runCommand("execute positioned 0 " + HEART.getY() + " 0 run voidheart abysswell open");
        waitFor(context, server, 40, "The search should end", minecraft -> phase(minecraft) == Phase.FOUND);
        context.waitTicks(WellBalance.FADE_TICKS + 8);
        context.takeScreenshot("abyss-well-constellation");
        waitFor(context, server, 40, "The mirror should break", minecraft -> phase(minecraft) == Phase.COLLAPSING);
        for (int moment = 0; moment < 4; moment++)
        {
            context.takeScreenshot("abyss-well-collapse-" + moment);
            context.waitTicks(3);
        }
        waitFor(context, server, LAND_TICKS, "Its portal should open", minecraft -> phase(minecraft) == Phase.OPEN);
        for (int moment = 0; moment < 4; moment++)
        {
            context.takeScreenshot("abyss-well-opening-" + moment);
            context.waitTicks(3);
        }
        waitFor(context, server, 60, "Its portal should stand open", minecraft -> heart(minecraft).search().passable());
        server.runOnServer(minecraft ->
        {
            var pane = minecraft.overworld().getBlockState(HEART.relative(FACING));
            expect(pane.getValue(WellPartBlock.Pane.OPEN), "Its panes should let one walk in, not " + pane);
            expect(heart(minecraft).arrival() != null, "It should have somewhere to lead");
        });
        context.waitTicks(20);
        view(context, server, 0.5, 4.5, "abyss-well-portal-front");
        view(context, server, 3.5, 3.8, "abyss-well-portal-right");
        view(context, server, -2.5, 3.8, "abyss-well-portal-left");
        view(context, server, 0.5, 2.6, "abyss-well-portal-near");
        server.runCommand("time set midnight");
        view(context, server, 2, 6, "abyss-well-portal-night");
        server.runCommand("time set noon");
    }

    /** On foot into the mirror, and back by the gate behind the dais. */
    private static void checkCrossing(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server)
    {
        var arrival = server.computeOnServer(minecraft -> heart(minecraft).arrival());
        server.runCommand("gamemode survival @a");
        // On the ground rather than through aimFrom, which leaves them flying, and nobody flying steps up onto the rim
        server.runCommand("tp @a " + aimedPose(0.5, FLAT_FEET, 4, 0.5, FLAT_FEET + 1.62, 0.5));
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.getAbilities().flying = false;
            player.onUpdateAbilities();
        });
        context.waitTicks(10);
        context.getInput().holdKey(options -> options.keyUp);
        waitFor(context, server, 200, "Walking into the portal should lead to the halls", minecraft -> player(minecraft).level().dimension().equals(VoidPalatine.WORLD_KEY));
        context.getInput().releaseKey(options -> options.keyUp);
        waitForClient(context, LAND_TICKS, "The client should follow", minecraft -> minecraft.level != null && minecraft.level.dimension().equals(VoidPalatine.WORLD_KEY));
        context.waitTicks(20);
        world.getConnection().waitForChunksRender(false, LAND_TICKS);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            expect(player.position().distanceTo(net.minecraft.world.phys.Vec3.atBottomCenterOf(arrival.stand())) < 4, "They should stand on the dais at " + arrival + ", not " + player.position());
            expect(player.level().getEntitiesOfClass(PalatineGate.class, new AABB(arrival.stand()).inflate(24)).size() == 1, "One gate should stand behind the dais");
        });
        context.takeScreenshot("abyss-well-arrived");
        if (CAPTURE_VIEW)
            captureView(context, world, server, arrival);

        var gate = arrival.gate();
        var out = arrival.facing();
        double floor = arrival.stand().getY();
        String halls = "execute in " + VoidPalatine.WORLD_KEY.identifier() + " run tp @a ";
        server.runCommand(halls + aimedPose(gate.x + out.getStepX() * 14, floor, gate.z + out.getStepZ() * 14, gate.x, floor + 5, gate.z));
        context.waitTicks(PalatineGate.PARTING_TICKS + 20);
        context.takeScreenshot("abyss-well-gate-shut");
        server.runCommand(halls + aimedPose(gate.x + out.getStepX() * 7, floor, gate.z + out.getStepZ() * 7, gate.x, floor + 3, gate.z));
        context.waitTicks(PalatineGate.PARTING_TICKS / 2);
        context.takeScreenshot("abyss-well-gate-parting");
        context.waitTicks(PalatineGate.PARTING_TICKS);
        context.takeScreenshot("abyss-well-gate-parted");

        server.runCommand(halls + aimedPose(gate.x + out.getStepX() * 3, floor, gate.z + out.getStepZ() * 3, gate.x, floor + 1.62, gate.z));
        context.getInput().holdKey(options -> options.keyUp);
        waitFor(context, server, 200, "Walking into the gate should lead back", minecraft -> player(minecraft).level().dimension().equals(Level.OVERWORLD));
        context.getInput().releaseKey(options -> options.keyUp);
        waitForClient(context, LAND_TICKS, "The client should come back", minecraft -> minecraft.level != null && minecraft.level.dimension().equals(Level.OVERWORLD));
        world.getConnection().waitForChunksRender(false, LAND_TICKS);
        context.takeScreenshot("abyss-well-back");
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            expect(player.position().distanceTo(heart(minecraft).outside()) < 3, "They should come out before the well, not at " + player.position());
        });

        // Whoever comes to the halls another way finds the gate shut
        server.runCommand("gamemode creative @a");
        server.runCommand(halls + aimedPose(gate.x + out.getStepX() * 5, floor, gate.z + out.getStepZ() * 5, gate.x, floor + 3, gate.z));
        context.waitTicks(PalatineGate.PARTING_TICKS + 20);
        server.runOnServer(minecraft ->
        {
            var gates = VoidPalatine.level(minecraft).getEntitiesOfClass(PalatineGate.class, new AABB(gate, gate).inflate(3));
            expect(gates.size() == 1 && !gates.getFirst().isOpen(), "The gate should stay shut for whoever came another way");
        });
        server.runCommand("execute in minecraft:overworld run tp @a 0.5 " + FLAT_FEET + " 6 180 0");
        waitForClient(context, LAND_TICKS, "The client should come back again", minecraft -> minecraft.level != null && minecraft.level.dimension().equals(Level.OVERWORLD));
        world.getConnection().waitForChunksRender(false, LAND_TICKS);
    }

    /** The threshold from where the mirror's middle stands in it, straight at the Seat, as wide as the game sees. */
    private static void captureView(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server, VoidPalatine.Arrival arrival)
    {
        var stand = arrival.stand();
        server.runCommand("gamemode creative @a");
        context.runOnClient(minecraft -> minecraft.options.fov().set(WIDE_FOV));
        // The dais's middle line runs along the low edge of the block one stands on
        boolean alongX = arrival.facing().getAxis() == Direction.Axis.X;
        server.runCommand("execute in " + VoidPalatine.WORLD_KEY.identifier() + " run tp @a " + (stand.getX() + (alongX ? 0.5 : 0)) + " " + stand.getY() + " "
                          + (stand.getZ() + (alongX ? 0 : 0.5)) + " " + arrival.facing().toYRot() + " 0");
        context.waitTicks(200);
        world.getConnection().waitForChunksRender(false, LAND_TICKS);
        server.runCommand("voidheart palatine breath 50");
        context.waitTicks(20);
        // The darkest of a few moments apart has none of the motes drifting before the eye
        for (int moment = 0; moment < 3; moment++)
        {
            context.takeScreenshot(TestScreenshotOptions.of("abyss-well-view-" + moment).withSize(VIEW_SIZE, VIEW_SIZE));
            context.waitTicks(60);
        }
        server.runCommand("voidheart palatine breath free");
        server.runCommand("gamemode survival @a");
        context.runOnClient(minecraft -> minecraft.options.fov().set(70));
    }

    /** No longer run for nothing and cut off from its power, the portal starves and shuts; and used sneaking, a new one shuts at once. */
    private static void checkStarving(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            expect(phase(minecraft) == Phase.OPEN, "The portal should still stand, not be " + phase(minecraft));
            heart(minecraft).setFree(false);
        });
        context.waitTicks(WellBalance.STARVED_TICKS + 20);
        server.runOnServer(minecraft ->
        {
            expect(phase(minecraft) == Phase.OPEN, "Its power should hold the portal, not leave it " + phase(minecraft));
            minecraft.overworld().removeBlock(SOURCE, false);
        });
        waitFor(context, server, WellBalance.STARVED_TICKS + 60, "A starved portal should shut", minecraft -> phase(minecraft) == Phase.CLOSING);
        context.waitTicks(WellBalance.CLOSING_TICKS / 2);
        view(context, server, 0.5, 4.5, 0);
        context.takeScreenshot("abyss-well-closing");
        waitFor(context, server, 60, "It should be still again", minecraft -> phase(minecraft) == Phase.STILL);
        server.runOnServer(minecraft -> expect(!minecraft.overworld().getBlockState(HEART.relative(FACING)).getValue(WellPartBlock.Pane.OPEN), "Its panes should be shut again"));

        server.runCommand("execute positioned 0 " + HEART.getY() + " 0 run voidheart abysswell search 30");
        view(context, server, 0.5, 4.5, 5);
        context.getInput().holdKey(options -> options.keyShift);
        context.waitTicks(5);
        rightClick(context);
        context.waitTicks(5);
        context.getInput().releaseKey(options -> options.keyShift);
        server.runOnServer(minecraft -> expect(phase(minecraft) == Phase.STILL, "Used sneaking it should give up its search"));
    }

    private static void checkBlueprint(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            expect(!knowledge(minecraft).knowsBlueprint(Blueprints.ABYSS_WELL), "Nobody should know of the well before the last pilgrim falls");
            PilgrimState.get(minecraft).see(player(minecraft).getUUID(), ShoresPilgrim.PRECENTOR);
        });
        waitFor(context, server, 200, "Whoever saw the last pilgrim fall should learn of the well", minecraft -> knowledge(minecraft).knowsBlueprint(Blueprints.ABYSS_WELL));
    }

    /** Each of its blocks held and in the hotbar, and each dropping itself when the well is broken up. */
    private static void checkItems(ClientGameTestContext context, TestServerContext server)
    {
        hideGui(context, false);
        server.runCommand("gamemode creative @a");
        var kinds = WellLayout.Kind.values();
        server.runOnServer(minecraft ->
        {
            for (int slot = 0; slot < kinds.length; slot++)
                player(minecraft).getInventory().setItem(slot, new ItemStack(WellContent.block(kinds[slot])));
            player(minecraft).getInventory().setItem(kinds.length, new ItemStack(WellContent.WELL_HEART));
        });
        aimFrom(context, server, 3.5, FLAT_FEET, 6, 8, FLAT_FEET + 1, 0, 10);
        context.takeScreenshot("abyss-well-items");
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            for (var part : WellLayout.parts())
                level.destroyBlock(HEART.offset(part.offset(FACING)), true);
            level.destroyBlock(HEART, true);
            expect(level.getEntitiesOfClass(ItemEntity.class, new AABB(HEART).inflate(8)).stream().filter(drop -> drop.getItem().is(WellContent.WELL_HEART.asItem())).count() == 1,
                    "Its heart should drop itself");
            for (var kind : kinds)
            {
                var item = WellContent.block(kind).asItem();
                long placed = WellLayout.parts().stream().filter(part -> part.kind() == kind).count();
                long dropped = level.getEntitiesOfClass(ItemEntity.class, new AABB(HEART).inflate(8)).stream().filter(drop -> drop.getItem().is(item)).mapToLong(drop -> drop.getItem().getCount()).sum();
                expect(dropped == placed, "Broken up, the well should drop its " + placed + " " + kind + ", not " + dropped);
            }
        });
    }

    /** Its research stands on the star's face once the Rubicon is crossed and orichalcum studied, and its page reads whole. */
    private static void checkResearch(ClientGameTestContext context, TestServerContext server)
    {
        var research = id("abyss_well");
        server.runCommand("clear @a");
        server.runCommand("tp @a 0.5 " + FLAT_FEET + " 0.5 0 10");
        server.runCommand("execute as @a run voidheart research grant voidheart:rubicon");
        context.waitTicks(10);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            minecraft.overworld().setBlockAndUpdate(LECTERN, Blocks.LECTERN.defaultBlockState());
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(VoidHeartItems.KNOWLEDGE_TABLET));
            useOn(player, LECTERN);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        });
        openStar(context, server);
        expectClient(context, "The well should stay hidden before orichalcum is studied", client -> !((ResearchScreen) client.gui.screen()).isShown(research));
        server.runCommand("execute as @a run voidheart research grant voidheart:orichalcum");
        context.waitFor(client -> ((ResearchScreen) client.gui.screen()).isShown(research), 100);
        // The map turns to what was just studied, on the eye's face
        closeResearch(context);
        openStar(context, server);
        context.takeScreenshot("abyss-well-star-face");
        click(context, context.computeOnClient(client -> ((ResearchScreen) client.gui.screen()).nodePosition(research)));
        context.waitTicks(20);
        context.takeScreenshot("abyss-well-research");
        closeResearch(context);
    }

    private static void openStar(ClientGameTestContext context, TestServerContext server)
    {
        ResearchScreen.resetFace();
        ResearchScreen.resetPan();
        server.runOnServer(minecraft -> useOn(player(minecraft), LECTERN));
        context.waitFor(client -> client.gui.screen() instanceof ResearchScreen);
        context.waitTicks(20);
        click(context, context.computeOnClient(client -> ((ResearchScreen) client.gui.screen()).eyePosition()));
        context.waitTicks(35);
    }

    private static void closeResearch(ClientGameTestContext context)
    {
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(5);
        ResearchScreen.resetFace();
        ResearchScreen.resetPan();
    }
}
