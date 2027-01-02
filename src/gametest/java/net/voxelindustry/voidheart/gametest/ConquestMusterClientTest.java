package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.client.screen.PerchScreen;
import net.voxelindustry.voidheart.common.content.conquest.factory.FactoryContent;
import net.voxelindustry.voidheart.common.content.conquest.factory.Soldier;
import net.voxelindustry.voidheart.common.content.conquest.muster.CommandingSkull;
import net.voxelindustry.voidheart.common.content.conquest.muster.MusterBalance;
import net.voxelindustry.voidheart.common.content.conquest.muster.MusterContent;
import net.voxelindustry.voidheart.common.content.conquest.muster.MusterState;
import net.voxelindustry.voidheart.common.content.conquest.muster.PerchMenu;
import net.voxelindustry.voidheart.common.content.conquest.muster.PerchTile;
import net.voxelindustry.voidheart.common.content.conquest.muster.Wait;
import net.voxelindustry.voidheart.common.content.conquest.muster.WaymarkBlock;
import net.voxelindustry.voidheart.common.content.conquest.war.Doctrine;
import net.voxelindustry.voidheart.common.content.conquest.war.Losses;
import net.voxelindustry.voidheart.common.content.conquest.war.Role;
import net.voxelindustry.voidheart.common.content.conquest.war.Seek;
import net.voxelindustry.voidheart.common.content.crystal.BundleSize;
import net.voxelindustry.voidheart.common.content.crystal.CrystalBundles;
import net.voxelindustry.voidheart.common.content.crystal.CrystalKind;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.RavenousStorageTile;
import net.voxelindustry.voidheart.common.content.hoard.HoardCofferTile;
import net.voxelindustry.voidheart.common.content.hoard.HoardContent;
import net.voxelindustry.voidheart.common.content.hoard.PocketHoard;
import net.voxelindustry.voidheart.common.content.works.OfficiantTile;
import net.voxelindustry.voidheart.common.content.works.WorksContent;
import net.voxelindustry.voidheart.common.energy.creative.CreativeEnergyContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.world.VoidPocketState;

import java.util.Comparator;
import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A muster from its perch to the end of its road, worked by hand: the perch set down and stocked, a squad picked and told its doctrine on its screen, soldiers
 * called from a line's kiln, a road of waymarks laid with its preview, then a column passing a door, stopping at what bars its way and saying so, a second
 * squad waiting behind the first, a skull struck down, a world left on the march and opened again, and everything given back as it is broken.
 */
public class ConquestMusterClientTest implements FabricClientGameTest
{
    private static final int      Y     = FLAT_FEET;
    private static final BlockPos DRUM  = new BlockPos(-5, Y, -5), KILN = DRUM.east(20);
    private static final BlockPos PERCH = new BlockPos(6, Y, 6);
    /** The road goes south from the perch, past a wall with a door in it, to its last mark. */
    private static final int      FIRST = 24, WALL = 34, SECOND = 48, LAST = 66;
    private static final int      WIDE  = 1280, HIGH = 720, PANEL_W = 248, PANEL_H = 236;
    private static final int      SENT  = 60, WAIT = 1200, MADE = 8000;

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
                freezeTime(server, "noon");
                server.runCommand("gamerule spawn_mobs false");
                server.runCommand("gamemode creative @a");
                server.runCommand("fill -16 " + FLAT_GROUND + " -16 38 " + FLAT_GROUND + " 78 minecraft:polished_deepslate");
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                resize(context, WIDE, HIGH, 2);
                hideGui(context, false);

                setDown(context, server);
                picked(context, server);
                supplied(context, server);
                called(context, server);
                road(context, server);
                barred(context, server);
                throughTheDoor(context, server);
                behind(context, server);
                struckDown(context, server);
                leftMarching(context, server);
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
                openedAgain(context, server);
                broken(context, server);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    // The perch -------------------------------------------------------------------------------------------------------

    private static void setDown(ClientGameTestContext context, TestServerContext server)
    {
        hold(server, new ItemStack(MusterContent.PERCH));
        aimFrom(context, server, PERCH.getX() + 0.5, Y, PERCH.getZ() + 4.5, PERCH.getX() + 0.5, Y, PERCH.getZ() + 0.5, 6);
        shot(context, "ghost");
        aimFrom(context, server, PERCH.getX() + 7.5, Y + 5, PERCH.getZ() - 1.5, PERCH.getX() + 0.5, Y, PERCH.getZ() + 5.5, 4);
        rightClickAt(context, server, PERCH.getX() + 0.5, PERCH.getZ() + 4.5, PERCH.getX() + 0.5, PERCH.getZ() + 0.5);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            expect(level.getBlockState(PERCH).is(MusterContent.PERCH) && level.getBlockState(PERCH.above()).is(MusterContent.PERCH), "A perch should stand two high");
            expect(perch(minecraft).front() == Direction.SOUTH, "Facing whoever set it down, not " + perch(minecraft).front());
        });
        open(context, server);
        expectClient(context, "It should ask for nothing yet", minecraft -> minecraft.player.containerMenu instanceof PerchMenu menu && menu.sight().rows().isEmpty());
        screenShot(context, "screen-no-line", 0, 0);
        close(context);
    }

    private static void picked(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("tp @a 7.5 " + Y + " 0.5 180 0");
        context.waitTicks(2);
        server.runCommand("execute as @a at @s run voidheart conquest line lay medium flesh claws+horns biped");
        waitFor(context, server, WAIT, "The perch should hear of the line's scores", minecraft -> minecraft.overworld().getBlockEntity(DRUM) != null);
        open(context, server);
        waitForClient(context, WAIT, "Its score should be there to pick", minecraft -> minecraft.player.containerMenu instanceof PerchMenu menu && !menu.sight().rows().isEmpty());
        context.waitTicks(4);
        for (int more = 0; more < 9; more++)
            press(context, 116, 29);
        press(context, 16, 29);
        press(context, 210, 42);
        press(context, 184, 74);
        press(context, 184, 89);
        press(context, 184, 104);
        waitFor(context, server, SENT, "Eight sieging, for the weakest, to the last, behind vanguards", minecraft -> perch(minecraft).roll().total() == 8
                && perch(minecraft).doctrine().equals(new Doctrine(Role.SIEGE, Seek.WEAKEST, Losses.TO_THE_LAST, Role.VANGUARD)));
        screenShot(context, "screen-picked", 0, 0);
        screenShot(context, "screen-role", 157, 27);
        screenShot(context, "screen-mould", 22, 136);
        close(context);
    }

    // Supplied --------------------------------------------------------------------------------------------------------

    /** Its mould by hand, bone by hopper, lead by Officiant, Offering by relay, and experience poured in on its screen. */
    private static void supplied(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft -> expect(perch(minecraft).waits() == Wait.MOULD, "It should ask for its mould, not " + perch(minecraft).waits()));
        hold(server, new ItemStack(VoidHeartBlocks.EXPERIENCE_SKULL));
        rightClickAt(context, server, PERCH.getX() + 0.5, PERCH.getZ() + 4, PERCH.getX() + 0.5, PERCH.getZ() + 0.6);
        server.runOnServer(minecraft ->
        {
            expect(perch(minecraft).moulded(), "Its mould should be laid in it by hand");
            var level = minecraft.overworld();
            var owner = player(minecraft).getUUID();
            // Bone
            level.setBlockAndUpdate(PERCH.west(), Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.EAST));
            var hopper = (HopperBlockEntity) level.getBlockEntity(PERCH.west());
            hopper.setItem(0, new ItemStack(Items.STICK, 2));
            hopper.setItem(1, new ItemStack(Items.BONE, 20));
            // Offering
            var relay = PERCH.north(2);
            level.setBlockAndUpdate(relay, VoidHeartBlocks.RAVENOUS_RELAY.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.NORTH));
            level.setBlockAndUpdate(relay.north(2), VoidHeartBlocks.RAVENOUS_STORAGE.defaultBlockState());
            ((RavenousStorageTile) level.getBlockEntity(relay.north(2))).receive(EssenceRegistry.OFFERING, 4_000);
            // Lead
            level.setBlockAndUpdate(PERCH.below(2), CreativeEnergyContent.CREATIVE_VOID_WELL.defaultBlockState());
            level.setBlockAndUpdate(PERCH.below(), WorksContent.OFFICIANT.defaultBlockState());
            var pockets = VoidPocketState.getVoidPocketState(level);
            var voidLevel = minecraft.getLevel(VoidHeart.VOID_WORLD_KEY);
            pockets.createPocket(voidLevel, owner);
            var coffer = pockets.getHeartData(owner).pocketPos().offset(3, 0, 3);
            voidLevel.setBlockAndUpdate(coffer, HoardContent.HOARD_COFFER.defaultBlockState());
            ((HoardCofferTile) voidLevel.getBlockEntity(coffer)).setBundle(new ItemStack(CrystalBundles.bundle(CrystalKind.MEMORIAM, BundleSize.LARGE)));
            ((OfficiantTile) level.getBlockEntity(PERCH.below())).setOwner(owner);
            PocketHoard.get(minecraft).of(owner).insert(ItemVariant.of(VoidHeartItems.LISTLESS_LEAD_INGOT), 40);
        });
        waitFor(context, server, MADE, () -> server.computeOnServer(minecraft -> "Everything should be brought, not " + perch(minecraft).getItem(PerchTile.BONE) + ", "
                + perch(minecraft).getItem(PerchTile.LEAD) + " and " + perch(minecraft).offering() + " Offering"), minecraft -> perch(minecraft).getItem(PerchTile.BONE).getCount() >= 18
                && perch(minecraft).getItem(PerchTile.LEAD).getCount() == MusterBalance.LEADS * MusterBalance.KEPT_SKULLS && perch(minecraft).offering() > 0);
        server.runOnServer(minecraft -> expect(PocketHoard.get(minecraft).of(player(minecraft).getUUID()).count(ItemVariant.of(VoidHeartItems.LISTLESS_LEAD_INGOT))
                == 40 - MusterBalance.LEADS * MusterBalance.KEPT_SKULLS, "An Officiant should lay three skulls' lead and no more"));

        // Twelve want a mould full of experience
        open(context, server);
        context.waitTicks(6);
        for (int more = 0; more < 5; more++)
            press(context, 116, 29);
        server.runCommand("experience add @a 2000 points");
        waitForClient(context, WAIT, "It should lack experience for twelve", minecraft -> minecraft.player.containerMenu instanceof PerchMenu menu
                && menu.sight().total() == MusterBalance.MOST && menu.sight().lacking() > 0 && minecraft.player.totalExperience > 1000);
        screenShot(context, "screen-pour", 215, 136);
        press(context, 215, 136);
        waitFor(context, server, SENT, "Its mould should be filled", minecraft -> perch(minecraft).lacksExperience() == 0 && perch(minecraft).experience() > 1000
                && player(minecraft).totalExperience < 1000);
        for (int fewer = 0; fewer < 4; fewer++)
            press(context, 16, 29);
        close(context);
        waitFor(context, server, SENT, "And eight are enough again", minecraft -> perch(minecraft).roll().total() == 8);
    }

    private static void called(ClientGameTestContext context, TestServerContext server)
    {
        hurry(context, server, 3);
        open(context, server);
        waitForClient(context, WAIT, "Some should be called", minecraft -> minecraft.player.containerMenu instanceof PerchMenu menu && menu.sight().rows().getFirst().standing() >= 2);
        screenShot(context, "screen-calling", 60, 26);
        close(context);
        hurry(context, server, 8);
        waitFor(context, server, MADE, () -> "All eight should stand before it: " + where(server), minecraft -> perch(minecraft).waits() == Wait.ROAD);
        server.runOnServer(minecraft -> expect(perch(minecraft).hooded() && skulls(minecraft).size() == 1 && skulls(minecraft).getFirst().pieces() == MusterBalance.PIECES,
                "And a whole skull wait hooded over them"));
        hold(server, ItemStack.EMPTY);
        aimFrom(context, server, PERCH.getX() + 0.5, Y, PERCH.getZ() + 5, PERCH.getX() + 0.5, Y + 2.2, PERCH.getZ() + 0.5, 60);
        expect(overlay(context).equals("No waymark leads away from it"), "Its skull should say why it stays, not " + overlay(context));
        shot(context, "skull-tells");
        aimFrom(context, server, PERCH.getX() + 3, Y, PERCH.getZ() + 0.5, PERCH.getX() + 0.5, Y + 0.6, PERCH.getZ() + 0.6, 60);
        shot(context, "jade-perch");
    }

    // The road --------------------------------------------------------------------------------------------------------

    private static void road(ClientGameTestContext context, TestServerContext server)
    {
        wall(server, true);
        hold(server, new ItemStack(MusterContent.WAYMARK, 8));
        // The first is set down with the perch in reach, so it leads on from there
        aimFrom(context, server, PERCH.getX() + 3.5, Y, FIRST + 3.5, PERCH.getX() + 0.5, Y, FIRST + 0.5, 40);
        shot(context, "road-first");
        rightClickAt(context, server, PERCH.getX() + 0.5, FIRST + 3.5, PERCH.getX() + 0.5, FIRST + 0.5);
        waitFor(context, server, SENT, "A mark should follow the perch", minecraft -> leads(minecraft, PERCH, mark(FIRST)));
        server.runOnServer(minecraft -> expect(minecraft.overworld().getBlockState(mark(FIRST)).getValue(WaymarkBlock.LIT), "And be lit"));
    }

    /** With its way shut the column comes as far as its first mark, and its skull says what is wrong until the wall is opened. */
    private static void barred(ClientGameTestContext context, TestServerContext server)
    {
        hold(server, new ItemStack(MusterContent.WAYMARK, 8));
        aimFrom(context, server, PERCH.getX() + 3.5, Y + 2, SECOND + 4.5, PERCH.getX() + 0.5, Y, SECOND + 0.5, 60);
        rightClickAt(context, server, PERCH.getX() + 0.5, SECOND + 3.5, PERCH.getX() + 0.5, SECOND + 0.5);
        waitFor(context, server, SENT, "The second should follow the first", minecraft -> leads(minecraft, mark(FIRST), mark(SECOND)));
        aimFrom(context, server, PERCH.getX() + 9.5, Y + 9, FIRST - 2.5, PERCH.getX() + 0.5, Y, WALL - 2.5, 60);
        shot(context, "road-barred");
        waitFor(context, server, WAIT * 2, () -> "The column should come up to its first mark and stay: " + where(server), minecraft -> skulls(minecraft).stream()
                .anyMatch(skull -> skull.getZ() > FIRST - 1 && skull.troubled()));
        hold(server, ItemStack.EMPTY);
        var at = server.computeOnServer(minecraft -> first(minecraft).position());
        aimFrom(context, server, at.x + 4, Y, at.z + 4, at.x, at.y + 0.3, at.z, 60);
        expect(overlay(context).equals("Something bars its road"), "Its skull should say so, not " + overlay(context));
        shot(context, "skull-barred");
        wall(server, false);
    }

    /** A door one wide: they go through one behind another, and nobody is left on the near side. */
    private static void throughTheDoor(ClientGameTestContext context, TestServerContext server)
    {
        aimFrom(context, server, PERCH.getX() + 8.5, Y + 4, WALL + 9.5, PERCH.getX() + 0.5, Y + 1, WALL + 0.5, 4);
        waitFor(context, server, WAIT * 2, () -> "Half the column should be through the door: " + where(server), minecraft -> marching(minecraft).stream()
                .filter(soldier -> soldier.getZ() > WALL + 1).count() >= 4);
        server.runCommand("tick freeze");
        context.waitTicks(3);
        shot(context, "door");
        server.runCommand("tick unfreeze");
        waitFor(context, server, WAIT * 2, () -> "All eight should come through it: " + where(server), minecraft -> marching(minecraft).size() == 8
                && marching(minecraft).stream().allMatch(soldier -> soldier.getZ() > WALL + 1));
        waitFor(context, server, WAIT, "And stop at the last mark", minecraft -> skulls(minecraft).stream().anyMatch(skull -> skull.getZ() > SECOND - 1 && !skull.troubled()));
        hold(server, new ItemStack(MusterContent.WAYMARK, 8));
        aimFrom(context, server, PERCH.getX() + 2.2, Y + 1.8, LAST + 2.2, PERCH.getX() + 0.5, Y, LAST + 0.5, 60);
        shot(context, "road-on");
        rightClickAt(context, server, PERCH.getX() + 0.5, LAST + 3.5, PERCH.getX() + 0.5, LAST + 0.5);
        waitFor(context, server, SENT, "The last should follow the second", minecraft -> leads(minecraft, mark(SECOND), mark(LAST)));
        waitFor(context, server, WAIT, () -> "And the column go on to it: " + where(server), minecraft -> skulls(minecraft).stream().anyMatch(skull -> skull.getZ() > LAST - 1));
        hold(server, ItemStack.EMPTY);
        aimFrom(context, server, PERCH.getX() + 2.5, Y, LAST + 2.5, PERCH.getX() + 0.5, Y, LAST + 0.5, 60);
        shot(context, "jade-waymark");
    }

    private static void behind(ClientGameTestContext context, TestServerContext server)
    {
        hurry(context, server, 10);
        waitFor(context, server, MADE, () -> "A second squad should come up behind the first and wait: " + where(server), minecraft -> skulls(minecraft).stream()
                .filter(skull -> skull.getZ() > WALL).count() == 2 && marching(minecraft).size() == 16);
        context.waitTicks(100);
        server.runOnServer(minecraft ->
        {
            var both = skulls(minecraft).stream().filter(skull -> skull.getZ() > WALL).sorted(Comparator.comparingDouble(CommandingSkull::getZ)).toList();
            expect(both.getLast().getZ() - both.getFirst().getZ() > 8, "The second should wait clear of the first, not " + where(minecraft));
            expect(both.getFirst().told().getString().equals("Waits behind the squad ahead"), "And say so, not " + both.getFirst().told().getString());
        });
        aimFrom(context, server, PERCH.getX() + 14.5, Y + 6, LAST - 2, PERCH.getX() + 0.5, Y + 1, LAST - 12, 10);
        shot(context, "two-squads");
    }

    /** A skull struck down takes its squad with it, and the next goes on. */
    private static void struckDown(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var lead = skulls(minecraft).stream().max(Comparator.comparingDouble(CommandingSkull::getZ)).orElseThrow();
            expect(lead.hurtServer(level, level.damageSources().playerAttack(player(minecraft)), 4), "It should take a blow");
        });
        waitFor(context, server, SENT, () -> "Its squad should fall with it: " + where(server), minecraft -> marching(minecraft).size() == 8);
        waitFor(context, server, WAIT, () -> "The second should come up to the last mark: " + where(server), minecraft -> skulls(minecraft).stream().anyMatch(skull -> skull.getZ() > LAST - 1));
        server.runOnServer(minecraft -> expect(minecraft.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(mark(LAST)).inflate(24)).isEmpty(), "Leaving nothing"));
    }

    // Left and opened again -------------------------------------------------------------------------------------------

    private static void leftMarching(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft -> perch(minecraft).setItem(PerchTile.BONE, new ItemStack(Items.BONE, 32)));
        hurry(context, server, 10);
        waitFor(context, server, MADE, () -> "A third squad should be on the march: " + where(server), minecraft -> skulls(minecraft).stream()
                .anyMatch(skull -> skull.getZ() > FIRST - 3 && skull.getZ() < WALL));
    }

    private static void openedAgain(ClientGameTestContext context, TestServerContext server)
    {
        waitFor(context, server, WAIT, () -> "All three squads should stand again: " + where(server), minecraft -> marching(minecraft).size() == 24);
        waitFor(context, server, WAIT * 2, () -> "And the last march on until it waits behind the others: " + where(server), minecraft -> skulls(minecraft).stream()
                .filter(skull -> skull.getZ() > FIRST + 4 && skull.told().getString().equals("Waits behind the squad ahead")).count() == 2);
        server.runOnServer(minecraft ->
        {
            expect(perch(minecraft).doctrine().role() == Role.SIEGE && perch(minecraft).roll().total() == 8, "The perch should remember what it was set to");
            expect(leads(minecraft, PERCH, mark(FIRST)) && leads(minecraft, mark(SECOND), mark(LAST)), "And the road stand");
        });
    }

    private static void broken(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            level.destroyBlock(PERCH.west(), false);
            level.destroyBlock(mark(FIRST), true);
            player(minecraft).setGameMode(GameType.SURVIVAL);
            player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.NETHERITE_PICKAXE));
            expect(player(minecraft).gameMode.destroyBlock(PERCH.above()), "A player should break it by its top");
        });
        context.waitTicks(3);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            expect(level.getBlockState(PERCH).isAir() && MusterState.of(level).at(PERCH) == null, "Broken above, all of it should go, its squad let go of");
            var dropped = level.getEntitiesOfClass(ItemEntity.class, new AABB(PERCH).inflate(4)).stream().map(ItemEntity::getItem).toList();
            for (var item : List.of(MusterContent.PERCH.asItem(), VoidHeartBlocks.EXPERIENCE_SKULL.asItem(), VoidHeartItems.LISTLESS_LEAD_INGOT))
                expect(dropped.stream().anyMatch(stack -> stack.is(item)), item + " should be given back, not only " + dropped);
            expect(level.getEntitiesOfClass(ItemEntity.class, new AABB(mark(FIRST)).inflate(3)).stream().anyMatch(item -> item.getItem().is(MusterContent.WAYMARK.asItem())),
                    "And so should a mark");
        });
    }

    // Working it ------------------------------------------------------------------------------------------------------

    /** A long wall across the road, with a door one wide in it unless it is shut. */
    private static void wall(TestServerContext server, boolean shut)
    {
        server.runCommand("fill -30 " + Y + " " + WALL + " 42 " + (Y + 3) + " " + WALL + " minecraft:polished_blackstone_bricks");
        if (!shut)
            server.runCommand("fill " + PERCH.getX() + " " + Y + " " + WALL + " " + PERCH.getX() + " " + (Y + 2) + " " + WALL + " air");
    }

    private static void hurry(ClientGameTestContext context, TestServerContext server, int more)
    {
        int now = server.computeOnServer(minecraft -> soldiers(minecraft).size());
        for (int turn = 0; turn < 80 && server.computeOnServer(minecraft -> soldiers(minecraft).size()) < now + more; turn++)
        {
            server.runCommand("execute positioned " + DRUM.getX() + " " + Y + " " + DRUM.getZ() + " run voidheart conquest line beats 20");
            context.waitTicks(60);
        }
    }

    private static void hold(TestServerContext server, ItemStack stack)
    {
        server.runOnServer(minecraft ->
        {
            player(minecraft).getInventory().setSelectedSlot(0);
            player(minecraft).getInventory().setItem(0, stack);
        });
    }

    private static void rightClickAt(ClientGameTestContext context, TestServerContext server, double x, double z, double atX, double atZ)
    {
        aimFrom(context, server, x, Y, z, atX, Y + 0.02, atZ, 6);
        rightClick(context);
    }

    private static void open(ClientGameTestContext context, TestServerContext server)
    {
        hold(server, ItemStack.EMPTY);
        aimFrom(context, server, PERCH.getX() + 0.5, Y, PERCH.getZ() + 3.5, PERCH.getX() + 0.5, Y + 0.3, PERCH.getZ() + 0.6, 4);
        rightClick(context);
        waitForClient(context, SENT, "The perch's screen should open", minecraft -> minecraft.gui.screen() instanceof PerchScreen);
        context.waitTicks(4);
    }

    private static void close(ClientGameTestContext context)
    {
        context.runOnClient(minecraft -> minecraft.player.closeContainer());
        context.waitTicks(4);
    }

    private static int[] at(ClientGameTestContext context, int x, int y)
    {
        return context.computeOnClient(minecraft -> new int[] { (minecraft.getWindow().getGuiScaledWidth() - PANEL_W) / 2 + x, (minecraft.getWindow().getGuiScaledHeight() - PANEL_H) / 2 + y });
    }

    private static void press(ClientGameTestContext context, int x, int y)
    {
        click(context, at(context, x, y));
        context.waitTicks(2);
    }

    private static void screenShot(ClientGameTestContext context, String name, int x, int y)
    {
        hover(context, at(context, x, y));
        shot(context, name);
    }

    private static void shot(ClientGameTestContext context, String name)
    {
        context.runOnClient(minecraft -> minecraft.gui.toastManager().clear());
        context.takeScreenshot(TestScreenshotOptions.of("muster-" + name).withSize(WIDE, HIGH));
    }

    private static BlockPos mark(int z)
    {
        return new BlockPos(PERCH.getX(), Y, z);
    }

    private static boolean leads(MinecraftServer minecraft, BlockPos from, BlockPos to)
    {
        return to.equals(MusterState.of(minecraft.overworld()).roads().next(from));
    }

    private static PerchTile perch(MinecraftServer minecraft)
    {
        return (PerchTile) minecraft.overworld().getBlockEntity(PERCH);
    }

    private static CommandingSkull first(MinecraftServer minecraft)
    {
        return skulls(minecraft).stream().max(Comparator.comparingDouble(CommandingSkull::getZ)).orElseThrow();
    }

    private static List<? extends CommandingSkull> skulls(MinecraftServer minecraft)
    {
        return minecraft.overworld().getEntities(MusterContent.COMMANDING_SKULL, skull -> !skull.isRemoved());
    }

    private static List<? extends Soldier> soldiers(MinecraftServer minecraft)
    {
        return minecraft.overworld().getEntities(FactoryContent.SOLDIER, soldier -> soldier.isAlive());
    }

    /** Those out on the road, rather than in any ranks. */
    private static List<? extends Soldier> marching(MinecraftServer minecraft)
    {
        return soldiers(minecraft).stream().filter(soldier -> soldier.getZ() > PERCH.getZ() + 10).toList();
    }

    private static String where(MinecraftServer minecraft)
    {
        return MusterState.of(minecraft.overworld()).squads().toString();
    }

    private static String where(TestServerContext server)
    {
        return server.computeOnServer(minecraft -> where(minecraft) + ", soldiers at " + soldiers(minecraft).stream().map(Soldier::position).map(Vec3::toString).toList());
    }
}
