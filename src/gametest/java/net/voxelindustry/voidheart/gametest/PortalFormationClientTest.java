package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.common.block.PortalFrameStateProperties;
import net.voxelindustry.voidheart.common.block.PortalFrameStateProperties.FrameConnection;
import net.voxelindustry.voidheart.common.content.portalframe.PortalFormer;
import net.voxelindustry.voidheart.common.content.portalframe.PortalFormerState;
import net.voxelindustry.voidheart.common.content.portalframe.PortalFrameCoreTile;
import net.voxelindustry.voidheart.common.content.portalframe.PortalFrameTile;
import net.voxelindustry.voidheart.common.content.portalframe.PortalLinker;
import net.voxelindustry.voidheart.common.content.portalinterior.PortalInteriorTile;
import net.voxelindustry.voidheart.common.energy.creative.CreativeEnergyContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.util.TeleportUtil;
import net.voxelindustry.voidheart.common.world.VoidPocketState;
import net.voxelindustry.voidheart.common.world.pocket.VoidHeartData;

import java.util.List;
import java.util.Locale;
import java.util.function.Function;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Portals formed and linked on real blocks, every way the early playtests broke them: each facing, frames with any corners, the shapes and places a
 * link must refuse without touching the world, breaking a core, a frame blown up, a far side that vanished, an interior left without a core, a pair
 * between the pocket and the overworld made by hand, and a pair kept across a reload. After each, either the pair is open on both sides or no
 * interior is left on either.
 */
public class PortalFormationClientTest implements FabricClientGameTest
{
    private static final int F = FLAT_FEET;

    // Each facing, as pairs that may link: two walls at a right angle, and a floor with a ceiling
    private static final Wall NORTH_WALL = new Wall(new BlockPos(0, F, 30), Direction.NORTH, 4, 5);
    private static final Wall EAST_WALL  = new Wall(new BlockPos(8, F, 30), Direction.EAST, 4, 5);
    private static final Wall SOUTH_WALL = new Wall(new BlockPos(20, F, 30), Direction.SOUTH, 3, 4);
    private static final Wall WEST_WALL  = new Wall(new BlockPos(28, F, 30), Direction.WEST, 3, 4);
    private static final Wall FLOOR      = new Wall(new BlockPos(40, F, 30), Direction.UP, 4, 5);
    private static final Wall CEILING    = new Wall(new BlockPos(50, F + 5, 30), Direction.DOWN, 4, 5);
    // Corners of stone on one side, of air on the other
    private static final Wall STONE_CORNERED = new Wall(new BlockPos(60, F, 30), Direction.NORTH, 4, 4);
    private static final Wall OPEN_CORNERED  = new Wall(new BlockPos(70, F, 30), Direction.NORTH, 4, 4);

    private static final Wall OPEN_FRAME = new Wall(new BlockPos(0, F, 60), Direction.NORTH, 4, 5);
    private static final Wall FIRST      = new Wall(new BlockPos(10, F, 60), Direction.NORTH, 4, 5);
    private static final Wall WIDER      = new Wall(new BlockPos(20, F, 60), Direction.NORTH, 5, 5);
    private static final Wall SECOND     = new Wall(new BlockPos(30, F, 60), Direction.NORTH, 4, 5);
    private static final Wall FLOOR_A    = new Wall(new BlockPos(40, F, 60), Direction.UP, 3, 3);
    private static final Wall FLOOR_B    = new Wall(new BlockPos(50, F, 60), Direction.UP, 3, 3);

    private static final Wall CORE_BROKEN_A = new Wall(new BlockPos(0, F, 90), Direction.NORTH, 4, 4);
    private static final Wall CORE_BROKEN_B = new Wall(new BlockPos(10, F, 90), Direction.NORTH, 4, 4);
    private static final Wall BLOWN_A       = new Wall(new BlockPos(20, F, 90), Direction.NORTH, 4, 4);
    private static final Wall BLOWN_B       = new Wall(new BlockPos(30, F, 90), Direction.NORTH, 4, 4);
    private static final Wall DANGLING_A    = new Wall(new BlockPos(40, F, 90), Direction.NORTH, 4, 4);
    private static final Wall DANGLING_B    = new Wall(new BlockPos(50, F, 90), Direction.NORTH, 4, 4);
    private static final BlockPos STRAY_INTERIOR = new BlockPos(60, F + 1, 90);

    private static final Wall OUTSIDE = new Wall(new BlockPos(70, F, 90), Direction.NORTH, 4, 5);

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
            server.runCommand("gamemode survival @a");
            context.waitTicks(10);

            server.runOnServer(minecraft ->
            {
                VoidPocketState.getVoidPocketState(minecraft.overworld()).createPocket(minecraft.getLevel(VoidHeart.VOID_WORLD_KEY), player(minecraft).getUUID());
                // Many pairs at once, more than a heart holds by itself
                heart(minecraft).bonusFlexion(20);
            });

            everyFacing(context, server);
            anyCorners(context, server);
            refusals(context, server);
            coreBroken(context, server);
            blownUp(context, server);
            danglingLink(context, server);
            strayInterior(context, server);
            pocketByHand(context, server);
        }

        try (var world = save.open())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            context.waitTicks(10);
            afterReload(context, server);
        }
    }

    private static void everyFacing(ClientGameTestContext context, TestServerContext server)
    {
        build(server, NORTH_WALL, EAST_WALL, SOUTH_WALL, WEST_WALL, FLOOR, CEILING);
        context.waitTicks(5);
        // The eye is used on a bottom edge for one, on a side for the other
        link(context, server, NORTH_WALL, NORTH_WALL.edge(), EAST_WALL, EAST_WALL.side());
        link(context, server, SOUTH_WALL, SOUTH_WALL.side(), WEST_WALL, WEST_WALL.edge());
        link(context, server, FLOOR, FLOOR.edge(), CEILING, CEILING.side());

        expectOpen(server, NORTH_WALL, NORTH_WALL.edge(), EAST_WALL, EAST_WALL.side(), "A north wall linked to an east one");
        expectOpen(server, SOUTH_WALL, SOUTH_WALL.side(), WEST_WALL, WEST_WALL.edge(), "A south wall linked to a west one");
        expectOpen(server, FLOOR, FLOOR.edge(), CEILING, CEILING.side(), "A floor linked to a ceiling");

        expectCrossing(context, server, NORTH_WALL, EAST_WALL, EAST_WALL.side(), "Through a north wall");
        expectCrossing(context, server, EAST_WALL, NORTH_WALL, NORTH_WALL.edge(), "Back through an east wall");
        expectCrossing(context, server, SOUTH_WALL, WEST_WALL, WEST_WALL.edge(), "Through a south wall");
        expectCrossing(context, server, WEST_WALL, SOUTH_WALL, SOUTH_WALL.side(), "Back through a west wall");
        expectCrossing(context, server, FLOOR, CEILING, CEILING.side(), "Down through a floor");
        expectCrossing(context, server, CEILING, FLOOR, FLOOR.edge(), "Up through a ceiling");
    }

    /**
     * Corners can be anything, and are left as they were.
     */
    private static void anyCorners(ClientGameTestContext context, TestServerContext server)
    {
        build(server, STONE_CORNERED, OPEN_CORNERED);
        server.runOnServer(minecraft ->
        {
            for (var corner : STONE_CORNERED.corners())
                minecraft.overworld().setBlockAndUpdate(corner, Blocks.STONE.defaultBlockState());
            for (var corner : OPEN_CORNERED.corners())
                minecraft.overworld().setBlockAndUpdate(corner, Blocks.AIR.defaultBlockState());
        });
        context.waitTicks(5);
        link(context, server, STONE_CORNERED, STONE_CORNERED.edge(), OPEN_CORNERED, OPEN_CORNERED.edge());
        expectOpen(server, STONE_CORNERED, STONE_CORNERED.edge(), OPEN_CORNERED, OPEN_CORNERED.edge(), "Frames with stone and open corners");
        server.runOnServer(minecraft ->
        {
            for (var corner : STONE_CORNERED.corners())
                expect(minecraft.overworld().getBlockState(corner).is(Blocks.STONE), "A stone corner should stay stone, " + corner.toShortString() + " is "
                        + minecraft.overworld().getBlockState(corner));
            for (var corner : OPEN_CORNERED.corners())
                expect(minecraft.overworld().getBlockState(corner).isAir(), "An open corner should stay open, " + corner.toShortString() + " is "
                        + minecraft.overworld().getBlockState(corner));
        });
        expectCrossing(context, server, STONE_CORNERED, OPEN_CORNERED, OPEN_CORNERED.edge(), "Through a stone cornered frame");
    }

    /**
     * Every refused link leaves the world as it was, and says why.
     */
    private static void refusals(ClientGameTestContext context, TestServerContext server)
    {
        build(server, OPEN_FRAME, FIRST, WIDER, SECOND, FLOOR_A, FLOOR_B);
        server.runOnServer(minecraft -> minecraft.overworld().setBlockAndUpdate(OPEN_FRAME.from().offset(2, 4, 0), Blocks.AIR.defaultBlockState()));
        context.waitTicks(5);

        var eye = new ItemStack(VoidHeartItems.PORTAL_CORE, 2);
        refused(context, server, OPEN_FRAME, OPEN_FRAME.edge(), eye, "Invalid shape", "A frame with a gap");
        expect(!eye.has(VoidHeartDataComponents.PORTAL_LINK), "A refused frame should not start a link");
        expectUntouched(server, OPEN_FRAME, "A frame with a gap");

        expect(onServer(server, minecraft -> interact(minecraft.overworld(), player(minecraft), FIRST.edge(), FIRST.facing(), eye)), "The first frame should form");
        refused(context, server, WIDER, WIDER.edge(), eye, "not of the same shape", "A wider frame");
        expectUntouched(server, WIDER, "A wider frame");
        expect(eye.has(VoidHeartDataComponents.PORTAL_LINK), "A refused link should keep its start");

        server.runOnServer(minecraft -> minecraft.overworld().setBlockAndUpdate(FIRST.inner().getFirst(), Blocks.COBBLESTONE.defaultBlockState()));
        refused(context, server, SECOND, SECOND.edge(), eye, "obstructed", "A link onto an obstructed portal");
        expectUntouched(server, SECOND, "A frame refused for an obstructed partner");
        server.runOnServer(minecraft -> minecraft.overworld().setBlockAndUpdate(FIRST.inner().getFirst(), Blocks.AIR.defaultBlockState()));

        refused(context, server, FIRST, FIRST.edge(), eye, "linked to itself", "The first portal again");

        expect(onServer(server, minecraft -> interact(minecraft.overworld(), player(minecraft), SECOND.edge(), SECOND.facing(), eye)), "The second frame should link");
        expectOpen(server, FIRST, FIRST.edge(), SECOND, SECOND.edge(), "A pair linked after refusals");

        var another = new ItemStack(VoidHeartItems.PORTAL_CORE, 1);
        refused(context, server, FIRST, FIRST.side(), another, "part of another portal", "A frame of a linked portal");
        refused(context, server, FIRST, FIRST.edge(), another, "already linked", "A linked core");
        expectOpen(server, FIRST, FIRST.edge(), SECOND, SECOND.edge(), "A pair after refused uses of its frame");

        var floors = new ItemStack(VoidHeartItems.PORTAL_CORE, 2);
        expect(onServer(server, minecraft -> interact(minecraft.overworld(), player(minecraft), FLOOR_A.edge(), Direction.UP, floors)), "A floor should form");
        refused(context, server, FLOOR_B, FLOOR_B.edge(), floors, "not of the same shape", "Two floors");
        expectUntouched(server, FLOOR_B, "A floor refused for another floor");
    }

    /**
     * Breaking a core turns its partner back into bricks, takes every interior with it, and leaves frames that form again.
     */
    private static void coreBroken(ClientGameTestContext context, TestServerContext server)
    {
        build(server, CORE_BROKEN_A, CORE_BROKEN_B);
        context.waitTicks(5);
        link(context, server, CORE_BROKEN_A, CORE_BROKEN_A.edge(), CORE_BROKEN_B, CORE_BROKEN_B.edge());
        expectOpen(server, CORE_BROKEN_A, CORE_BROKEN_A.edge(), CORE_BROKEN_B, CORE_BROKEN_B.edge(), "A pair before its core breaks");
        int held = onServer(server, minecraft -> heart(minecraft).currentFlexionCount());

        server.runOnServer(minecraft -> minecraft.overworld().destroyBlock(CORE_BROKEN_A.edge(), false));
        context.waitTicks(5);
        expectClosed(server, CORE_BROKEN_A, "A portal whose core broke");
        expectClosed(server, CORE_BROKEN_B, "The partner of a broken core");
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            expect(level.getBlockState(CORE_BROKEN_B.edge()).is(VoidHeartBlocks.VOIDSTONE_BRICKS),
                    "The partner of a broken core should turn back into bricks, it is " + level.getBlockState(CORE_BROKEN_B.edge()));
            for (var wall : new Wall[] { CORE_BROKEN_A, CORE_BROKEN_B })
                for (var pos : wall.frame())
                    if (level.getBlockEntity(pos) instanceof PortalFrameTile frame && !frame.isCore())
                        expect(frame.getLinkedCores().isEmpty(), "A frame of a broken pair should belong to no portal, " + pos.toShortString() + " still lists "
                                + frame.getLinkedCores());
            expect(heart(minecraft).currentFlexionCount() == held - 1, "A broken pair should free its flexion, " + heart(minecraft).currentFlexionCount()
                    + " held, " + held + " before");
        });

        var eye = new ItemStack(VoidHeartItems.PORTAL_CORE, 1);
        expect(onServer(server, minecraft -> interact(minecraft.overworld(), player(minecraft), CORE_BROKEN_B.edge(), Direction.NORTH, eye)),
                "The bricks left of a broken pair should form a portal again");
    }

    /**
     * An explosion through a pair's frame cuts it cleanly.
     */
    private static void blownUp(ClientGameTestContext context, TestServerContext server)
    {
        build(server, BLOWN_A, BLOWN_B);
        context.waitTicks(5);
        link(context, server, BLOWN_A, BLOWN_A.edge(), BLOWN_B, BLOWN_B.edge());
        expectOpen(server, BLOWN_A, BLOWN_A.edge(), BLOWN_B, BLOWN_B.edge(), "A pair before it is blown up");

        var side = BLOWN_A.side();
        server.runOnServer(minecraft -> minecraft.overworld().explode(null, side.getX() + 0.5, side.getY() + 0.5, side.getZ() - 0.5, 4F, Level.ExplosionInteraction.TNT));
        context.waitTicks(5);
        server.runOnServer(minecraft -> expect(minecraft.overworld().getBlockState(side).isAir(), "The explosion should have broken the side, it is "
                                                                                              + minecraft.overworld().getBlockState(side)));
        expectClosed(server, BLOWN_A, "A blown up portal");
        expectClosed(server, BLOWN_B, "The partner of a blown up portal");
    }

    /**
     * A far side gone without a word, as from a lost chunk: walking in finds it missing and cuts the link, and its orphaned interiors clear themselves.
     */
    private static void danglingLink(ClientGameTestContext context, TestServerContext server)
    {
        build(server, DANGLING_A, DANGLING_B);
        context.waitTicks(5);
        link(context, server, DANGLING_A, DANGLING_A.edge(), DANGLING_B, DANGLING_B.edge());
        expectOpen(server, DANGLING_A, DANGLING_A.edge(), DANGLING_B, DANGLING_B.edge(), "A pair before its far side vanishes");

        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            level.setBlock(DANGLING_B.edge(), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS);
            expect(core(minecraft, DANGLING_A.edge()).isLinked(), "Removing the far core without side effects should leave the near one linked");
        });
        var entry = DANGLING_A.entry();
        tpTo(server, entry);
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            expect(player(minecraft).position().distanceTo(entry) < 1.5, "A portal with no far side should not move the player, they are at " + player(minecraft).position());
            expect(!core(minecraft, DANGLING_A.edge()).isLinked(), "Walking into a portal with no far side should cut its link");
        });
        expectClosed(server, DANGLING_A, "A portal whose far side vanished");
        stepAway(context, server);

        fastRandomTicks(server, true);
        waitFor(context, server, 200, "The interiors left of a vanished core should clear themselves", minecraft -> interiors(minecraft.overworld(), DANGLING_B) == 0);
        fastRandomTicks(server, false);
    }

    private static void strayInterior(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft -> minecraft.overworld().setBlockAndUpdate(STRAY_INTERIOR, VoidHeartBlocks.PORTAL_INTERIOR.defaultBlockState()));
        context.waitTicks(2);
        fastRandomTicks(server, true);
        waitFor(context, server, 200, "An interior with no core should clear itself",
                minecraft -> !minecraft.overworld().getBlockState(STRAY_INTERIOR).is(VoidHeartBlocks.PORTAL_INTERIOR));
        fastRandomTicks(server, false);
    }

    /**
     * A pair between the overworld and the pocket made the way a player makes it, by using the eye on bricks, and crossed both ways.
     */
    private static void pocketByHand(ClientGameTestContext context, TestServerContext server)
    {
        var inside = onServer(server, minecraft ->
        {
            var heart = heart(minecraft).pocketPos();
            var wall = new Wall(heart.offset(-1, 1, 5), Direction.NORTH, 4, 5);
            var level = voidWorld(minecraft);
            for (var pos : wall.frame())
                expect(PortalFormer.isInPocket(level, pos, player(minecraft).getUUID()), "The pocket's frame at " + pos.toShortString() + " should lie in the pocket");
            return wall;
        });
        server.runOnServer(minecraft ->
        {
            var level = voidWorld(minecraft);
            BlockPos.betweenClosedStream(inside.from().offset(-1, 0, -2), inside.to().offset(1, 1, 1))
                    .forEach(pos -> level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState()));
            for (var pos : inside.frame())
                level.setBlockAndUpdate(pos, VoidHeartBlocks.VOIDSTONE_BRICKS.defaultBlockState());
        });
        build(server, OUTSIDE);
        context.waitTicks(5);
        int held = onServer(server, minecraft -> heart(minecraft).currentFlexionCount());

        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(VoidHeartItems.PORTAL_CORE));
            var result = use(player, minecraft.overworld(), OUTSIDE.edge(), Direction.NORTH);
            expect(result.consumesAction(), "Using the eye on outside bricks should start a link, got " + result);
            expect(player.getMainHandItem().has(VoidHeartDataComponents.PORTAL_LINK), "The eye should hold the link's start");
        });
        context.waitTicks(3);
        expect(overlay(context).contains("hit a portal in your Pocket"), "The player should be sent into their pocket, the action bar shows: " + overlay(context));

        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            var result = use(player, voidWorld(minecraft), inside.edge(), Direction.NORTH);
            expect(result.consumesAction(), "Using the eye on the pocket's bricks should link, got " + result);
            expect(player.getMainHandItem().isEmpty(), "A link should spend the eye, the hand holds " + player.getMainHandItem());
            expect(heart(minecraft).currentFlexionCount() == held + 1, "The pair should hold a flexion, " + heart(minecraft).currentFlexionCount() + " held, "
                    + held + " before");
            var outsideCore = core(minecraft, OUTSIDE.edge());
            var insideCore = (PortalFrameCoreTile) voidWorld(minecraft).getBlockEntity(inside.edge());
            expect(outsideCore != null && outsideCore.isLinked() && insideCore != null && insideCore.isLinked(), "Both ends should be linked");
            expect(interiors(voidWorld(minecraft), inside) == inside.inner().size(), "The pocket's end should be open");
        });
        context.waitTicks(3);
        expect(overlay(context).contains("Successfully linked"), "The player should be told the link worked, the action bar shows: " + overlay(context));

        tpTo(server, OUTSIDE.entry());
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            var landing = ((PortalFrameCoreTile) voidWorld(minecraft).getBlockEntity(inside.edge())).getPortalMiddlePos(false);
            expect(player.level() == voidWorld(minecraft), "Going through should lead into the pocket, the player is in " + player.level().dimension());
            expect(horizontal(player.position(), landing) < 0.75, "Going through should land in front of the pocket's end at " + landing + ", the player is at "
                    + player.position());
        });
        waitFor(context, server, 40, "The player's portal cooldown should run out in front of the pocket's end", minecraft -> !player(minecraft).isOnPortalCooldown());
        server.runOnServer(minecraft -> TeleportUtil.teleport(player(minecraft), voidWorld(minecraft), inside.entry(), 0, 0));
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            var landing = core(minecraft, OUTSIDE.edge()).getPortalMiddlePos(false);
            expect(player.level() == minecraft.overworld(), "Going back should lead out of the pocket, the player is in " + player.level().dimension());
            expect(horizontal(player.position(), landing) < 0.75, "Going back should land in front of the outside end at " + landing + ", the player is at "
                    + player.position());
        });
        stepAway(context, server);
    }

    private static void afterReload(ClientGameTestContext context, TestServerContext server)
    {
        expectOpen(server, NORTH_WALL, NORTH_WALL.edge(), EAST_WALL, EAST_WALL.side(), "A pair after a reload");
        expectOpen(server, FIRST, FIRST.edge(), SECOND, SECOND.edge(), "A pair linked after refusals, after a reload");
        expectClosed(server, DANGLING_A, "A cut portal after a reload");
        expectCrossing(context, server, NORTH_WALL, EAST_WALL, EAST_WALL.side(), "Through a north wall after a reload");
        server.runOnServer(minecraft -> expect(core(minecraft, OUTSIDE.edge()).findLinkedPortal().isPresent(), "The pocket pair should still be linked after a reload"));
    }

    // Building and linking

    private static void build(TestServerContext server, Wall... walls)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            for (var wall : walls)
            {
                BlockPos.betweenClosedStream(wall.from(), wall.to()).forEach(pos -> level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState()));
                for (var pos : wall.frame())
                    level.setBlockAndUpdate(pos, VoidHeartBlocks.VOIDSTONE_BRICKS.defaultBlockState());
                // Powered from under the side the eye is used on first, so no pair goes dark while it is checked
                var well = wall.edge().atY(FLAT_GROUND - 2);
                level.setBlockAndUpdate(well, CreativeEnergyContent.CREATIVE_VOID_WELL.defaultBlockState());
            }
        });
    }

    private static void link(ClientGameTestContext context, TestServerContext server, Wall first, BlockPos firstPos, Wall second, BlockPos secondPos)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var player = player(minecraft);
            var eye = new ItemStack(VoidHeartItems.PORTAL_CORE, 2);
            expect(interact(level, player, firstPos, first.facing(), eye), first.facing() + " frame at " + firstPos.toShortString() + " should form");
            expect(interact(level, player, secondPos, second.facing(), eye), second.facing() + " frame at " + secondPos.toShortString() + " should link to the "
                    + first.facing() + " one");
        });
        context.waitTicks(3);
    }

    private static boolean interact(Level level, ServerPlayer player, BlockPos pos, Direction face, ItemStack eye)
    {
        var tile = level.getBlockEntity(pos) instanceof PortalFrameTile frame ? frame : null;
        return PortalLinker.voidIronEyeInteract(tile, level, pos, face, player, eye);
    }

    /**
     * Uses the held item on a face of a block, as a click would.
     */
    private static InteractionResult use(ServerPlayer player, ServerLevel level, BlockPos pos, Direction face)
    {
        var hit = new BlockHitResult(Vec3.atCenterOf(pos).relative(face, 0.5), face, pos, false);
        return player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
    }

    private static void refused(ClientGameTestContext context, TestServerContext server, Wall wall, BlockPos pos, ItemStack eye, String told, String what)
    {
        expect(!onServer(server, minecraft -> interact(minecraft.overworld(), player(minecraft), pos, wall.facing(), eye)), what + " should be refused");
        context.waitTicks(3);
        expect(overlay(context).contains(told), what + " should tell the player \"" + told + "\", the action bar shows: " + overlay(context));
    }

    // Checks

    /**
     * Both cores linked to each other and lit, every frame lit and joined to the interior, and every interior there, facing out, owned by its core.
     */
    private static void expectOpen(TestServerContext server, Wall first, BlockPos firstCore, Wall second, BlockPos secondCore, String what)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            for (var side : List.of(new Object[] { first, firstCore, secondCore }, new Object[] { second, secondCore, firstCore }))
            {
                var wall = (Wall) side[0];
                var corePos = (BlockPos) side[1];
                var partnerPos = (BlockPos) side[2];
                var at = what + ", " + wall.facing() + " side";

                expect(level.getBlockEntity(corePos) instanceof PortalFrameCoreTile, at + ": no core at " + corePos.toShortString() + ", " + level.getBlockState(corePos));
                var core = core(minecraft, corePos);
                expect(core.isLinked() && core.getLink().pointsTo(level, partnerPos), at + " should link to " + partnerPos.toShortString() + ", links to " + core.getLink());
                expect(core.findLinkedPortal().isPresent(), at + " should find its partner linked back");
                expect(core.isFormed() && !core.isBroken() && !core.isDark(), at + " should be formed and open");
                expect(core.getFacing() == wall.facing(), at + " should face " + wall.facing() + ", faces " + core.getFacing());
                expect(core.getPortalState().equals(wall.shape()), at + " should span " + wall.shape() + ", spans " + core.getPortalState());
                expect(level.getBlockState(corePos).getValue(BlockStateProperties.LIT), at + ": its core should be lit");

                var shape = wall.shape();
                for (var pos : wall.frame())
                {
                    if (shape.isCorner(pos))
                        continue;
                    var state = level.getBlockState(pos);
                    expect(state.is(VoidHeartBlocks.PORTAL_FRAME) || pos.equals(corePos), at + ": " + pos.toShortString() + " should be a frame, is " + state);
                    expect(state.getValue(BlockStateProperties.LIT), at + ": the frame at " + pos.toShortString() + " should be lit");
                    for (var toward : shape.interiorSides(pos))
                        expect(connection(state, toward) == FrameConnection.INTERIOR, at + ": the frame at " + pos.toShortString() + " should join the interior "
                                + toward + ", is " + state);
                }

                for (var pos : wall.inner())
                {
                    var state = level.getBlockState(pos);
                    expect(state.is(VoidHeartBlocks.PORTAL_INTERIOR), at + ": " + pos.toShortString() + " should be an interior, is " + state);
                    expect(state.getValue(BlockStateProperties.FACING) == wall.facing(), at + ": the interior at " + pos.toShortString() + " should face "
                            + wall.facing() + ", is " + state);
                    expect(level.getBlockEntity(pos) instanceof PortalInteriorTile interior && corePos.equals(interior.getCorePos()),
                            at + ": the interior at " + pos.toShortString() + " should belong to its core");
                }
                expect(core.getLinkedInteriors().size() == wall.inner().size(), at + " should hold " + wall.inner().size() + " interiors, holds "
                        + core.getLinkedInteriors().size());
            }
        });
    }

    private static void expectClosed(TestServerContext server, Wall wall, String what)
    {
        server.runOnServer(minecraft ->
        {
            int left = interiors(minecraft.overworld(), wall);
            expect(left == 0, what + " should have no interior left, " + left + " remain");
        });
    }

    /**
     * Nothing in the frame was turned into a portal block.
     */
    private static void expectUntouched(TestServerContext server, Wall wall, String what)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            BlockPos.betweenClosedStream(wall.from(), wall.to()).forEach(pos ->
            {
                var state = level.getBlockState(pos);
                expect(!state.is(VoidHeartBlocks.PORTAL_FRAME) && !state.is(VoidHeartBlocks.PORTAL_FRAME_CORE) && !state.is(VoidHeartBlocks.PORTAL_INTERIOR),
                        what + " should be left as built, " + pos.toShortString() + " is " + state);
            });
        });
    }

    /**
     * Walks into one portal and comes out in front of the other, and stays out rather than being sent straight back.
     */
    private static void expectCrossing(ClientGameTestContext context, TestServerContext server, Wall from, Wall to, BlockPos toCore, String what)
    {
        tpTo(server, from.entry());
        context.waitTicks(5);
        var landing = onServer(server, minecraft -> core(minecraft, toCore).getPortalMiddlePos(false));
        var arrived = onServer(server, minecraft -> player(minecraft).position());
        expect(horizontal(arrived, landing) < 0.75, what + " should land in front of the " + to.facing() + " portal at " + landing + ", the player is at " + arrived);
        context.waitTicks(30);
        var stayed = onServer(server, minecraft -> player(minecraft).position());
        expect(horizontal(stayed, landing) < 1.5, what + " should leave the player out of the " + to.facing() + " portal, they went on to " + stayed);
        stepAway(context, server);
    }

    private static int interiors(Level level, Wall wall)
    {
        return (int) BlockPos.betweenClosedStream(wall.from(), wall.to()).filter(pos -> level.getBlockState(pos).is(VoidHeartBlocks.PORTAL_INTERIOR)).count();
    }

    private static FrameConnection connection(BlockState state, Direction side)
    {
        EnumProperty<FrameConnection> property = switch (side)
        {
            case UP -> PortalFrameStateProperties.UP;
            case DOWN -> PortalFrameStateProperties.DOWN;
            case NORTH -> PortalFrameStateProperties.NORTH;
            case SOUTH -> PortalFrameStateProperties.SOUTH;
            case EAST -> PortalFrameStateProperties.EAST;
            case WEST -> PortalFrameStateProperties.WEST;
        };
        return state.getValue(property);
    }

    // Moving the player

    private static void tpTo(TestServerContext server, Vec3 pos)
    {
        server.runCommand(String.format(Locale.ROOT, "tp @a %.4f %.4f %.4f 0 0", pos.x, pos.y, pos.z));
    }

    /** Back to the open ground by spawn, away from every portal, until the last one would take the player again. */
    private static void stepAway(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft -> TeleportUtil.teleport(player(minecraft), minecraft.overworld(), new Vec3(-10.5, F, 0.5), 0, 0));
        context.waitTicks(5);
        waitFor(context, server, 40, "The player's portal cooldown should run out off the portals", minecraft -> !player(minecraft).isOnPortalCooldown());
    }

    private static double horizontal(Vec3 a, Vec3 b)
    {
        return Math.hypot(a.x - b.x, a.z - b.z);
    }

    private static void fastRandomTicks(TestServerContext server, boolean fast)
    {
        server.runCommand("gamerule random_tick_speed " + (fast ? 4096 : 3));
    }

    // Lookups

    private static PortalFrameCoreTile core(MinecraftServer minecraft, BlockPos pos)
    {
        return minecraft.overworld().getBlockEntity(pos) instanceof PortalFrameCoreTile core ? core : null;
    }

    private static VoidHeartData heart(MinecraftServer minecraft)
    {
        return VoidPocketState.getVoidPocketState(minecraft.overworld()).getHeartData(player(minecraft).getUUID());
    }

    private static ServerLevel voidWorld(MinecraftServer minecraft)
    {
        return minecraft.getLevel(VoidHeart.VOID_WORLD_KEY);
    }

    private static <T> T onServer(TestServerContext server, Function<MinecraftServer, T> function)
    {
        return server.computeOnServer(function::apply);
    }

    /**
     * A portal's frame as built: {@code width} along its first axis in the plane and {@code height} along the second, up for a wall, south for a floor.
     */
    private record Wall(BlockPos from, Direction facing, int width, int height)
    {
        BlockPos to()
        {
            return switch (facing.getAxis())
            {
                case Z -> from.offset(width - 1, height - 1, 0);
                case X -> from.offset(0, height - 1, width - 1);
                case Y -> from.offset(width - 1, 0, height - 1);
            };
        }

        PortalFormerState shape()
        {
            return new PortalFormerState(from, to(), facing);
        }

        private BlockPos along(int across, int up)
        {
            return switch (facing.getAxis())
            {
                case Z -> from.offset(across, up, 0);
                case X -> from.offset(0, up, across);
                case Y -> from.offset(across, 0, up);
            };
        }

        /** On the first edge, one in from its corner. */
        BlockPos edge()
        {
            return along(1, 0);
        }

        /** Halfway up the first side. */
        BlockPos side()
        {
            return along(0, height / 2);
        }

        List<BlockPos> corners()
        {
            return List.of(along(0, 0), along(width - 1, 0), along(0, height - 1), along(width - 1, height - 1));
        }

        List<BlockPos> frame()
        {
            var inner = inner();
            return BlockPos.betweenClosedStream(from, to()).map(BlockPos::immutable).filter(pos -> !inner.contains(pos)).toList();
        }

        List<BlockPos> inner()
        {
            var bounds = PortalFormer.excludeBorders(shape());
            return BlockPos.betweenClosedStream(bounds.getLeft(), bounds.getRight()).map(BlockPos::immutable).toList();
        }

        /**
         * Where a player stands to be in the interior: on its lowest row for a wall, on it for a floor, with their head in it for a ceiling.
         */
        Vec3 entry()
        {
            var block = inner().getFirst();
            double y = switch (facing)
            {
                case UP -> block.getY() + 0.57;
                case DOWN -> block.getY() - 1.2;
                default -> block.getY();
            };
            return new Vec3(block.getX() + 0.5, y, block.getZ() + 0.5);
        }
    }
}
