package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.conquest.portal.GateDoors;
import net.voxelindustry.voidheart.client.screen.GateScreen;
import net.voxelindustry.voidheart.common.content.conquest.factory.FactoryContent;
import net.voxelindustry.voidheart.common.content.conquest.lens.AdriftWorlds;
import net.voxelindustry.voidheart.common.content.conquest.lens.Waged;
import net.voxelindustry.voidheart.common.content.conquest.lens.Wars;
import net.voxelindustry.voidheart.common.content.conquest.muster.MusterContent;
import net.voxelindustry.voidheart.common.content.conquest.muster.MusterState;
import net.voxelindustry.voidheart.common.content.conquest.portal.ConquestCoreTile;
import net.voxelindustry.voidheart.common.content.conquest.portal.GateBalance;
import net.voxelindustry.voidheart.common.content.conquest.portal.GateContent;
import net.voxelindustry.voidheart.common.content.conquest.portal.GateMenu;
import net.voxelindustry.voidheart.common.content.conquest.portal.GateShape;
import net.voxelindustry.voidheart.common.content.conquest.portal.GateTelling;
import net.voxelindustry.voidheart.common.content.conquest.war.War;
import net.voxelindustry.voidheart.common.content.conquest.world.Land;
import net.voxelindustry.voidheart.common.content.conquest.world.Site;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import net.voxelindustry.voidheart.common.content.essence.RavenousStorageTile;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;

import java.util.List;
import java.util.Locale;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A war fought through a portal from end to end: its core set in a ring by hand, two squads waiting before a dark portal, then crossing side by side as it is
 * given a world, whoever else comes to it thrown back, essence brought by relays, the world left in the middle of it and opened again, what the land pays
 * taken by hopper and by hand, the won world called in from the core's screen, and another lost by breaking the ring.
 */
public class ConquestGateClientTest implements FabricClientGameTest
{
    private static final int      Y      = FLAT_FEET;
    /** Eight wide and five high, its core at the foot of a pillar with room for a hopper under it. */
    private static final int      LOW    = 4, WIDTH = 8, HEIGHT = 5, PLANE = 50;
    private static final BlockPos CORE   = new BlockPos(LOW - 1, Y, PLANE), BRICK = new BlockPos(LOW + WIDTH, Y + 2, PLANE);
    private static final double   MIDDLE = LOW + WIDTH / 2D;
    private static final int      WIDE   = 1280, HIGH = 720, PANEL_W = 290, PANEL_H = 236;
    private static final int      SENT   = 60, WAIT = 1200;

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
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                resize(context, WIDE, HIGH, 2);
                hideGui(context, false);

                coreSet(context, server);
                waiting(context, server);
                crossing(context, server);
                thrownBack(context, server);
                fed(context, server);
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
                pays(context, server);
                hauled(context, server);
                lost(context, server);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    // Raised ----------------------------------------------------------------------------------------------------------

    private static void coreSet(ClientGameTestContext context, TestServerContext server)
    {
        fill(server, LOW - 1, Y - 1, LOW + WIDTH, Y + HEIGHT, "voidheart:voidstone_bricks");
        fill(server, LOW, Y, LOW + WIDTH - 1, Y + HEIGHT - 1, "air");
        server.runCommand("setblock " + BRICK.getX() + " " + BRICK.getY() + " " + BRICK.getZ() + " air");
        hold(server, new ItemStack(GateContent.CORE));
        useAt(context, server, new Vec3(CORE.getX() - 1.5, Y, PLANE + 0.5), new Vec3(0, 1.5, -3));
        expect(overlay(context).startsWith("It must be set in a Voidstone Brick"), "Set in the ground, it should say where it goes, not " + overlay(context));
        useAt(context, server, Vec3.atCenterOf(CORE), new Vec3(0.6, 1, -3));
        expect(overlay(context).startsWith("The ring isn't whole"), "In a ring lacking a brick, it should say so, not " + overlay(context));
        server.runCommand("setblock " + BRICK.getX() + " " + BRICK.getY() + " " + BRICK.getZ() + " voidheart:voidstone_bricks");
        useAt(context, server, Vec3.atCenterOf(CORE), new Vec3(0.6, 1, -3));
        expect(overlay(context).startsWith("The ring waits for a world"), "In a whole one it should be set, not " + overlay(context));
        context.waitTicks(20);
        server.runOnServer(minecraft ->
        {
            expect(minecraft.overworld().getBlockState(CORE).is(GateContent.CORE), "The core should take the brick's place");
            expect(minecraft.overworld().getBlockState(BRICK).is(GateContent.FRAME), "And the ring be dressed");
            expect(core(minecraft).shape().wide() == WIDTH && core(minecraft).shape().tall() == HEIGHT, "The whole opening should be found, not " + core(minecraft).shape());
            expect(GateTelling.state(core(minecraft)) == GateTelling.State.NO_WORLD, "It should wait for a world, not " + GateTelling.state(core(minecraft)));
        });
        hold(server, ItemStack.EMPTY);
        aimFrom(context, server, CORE.getX() + 0.5, Y, PLANE - 2.5, CORE.getX() + 0.5, Y + 0.5, PLANE, 60);
        shot(context, "jade");
    }

    /** Two squads, each on a road of its own, come up to a portal that opens onto nothing yet. */
    private static void waiting(ClientGameTestContext context, TestServerContext server)
    {
        for (int x : new int[] { 2, 14 })
        {
            stand(context, server, x + 0.5, 6.5, 180);
            server.runCommand("execute as @a at @s run voidheart conquest muster raise 8 medium flesh claws+horns biped");
            stand(context, server, x + 0.5, 5.5, 0);
            server.runCommand("execute as @a at @s run voidheart conquest muster road 36");
        }
        waitFor(context, server, WAIT * 2, () -> "Both squads should wait before the dark portal: " + where(server), minecraft -> told(minecraft)
                .filter("Its road leads into a portal that opens onto nothing"::equals).count() == 2);
    }

    private static void crossing(ClientGameTestContext context, TestServerContext server)
    {
        stand(context, server, MIDDLE, PLANE - 12, 0);
        gate(server, "give verdant feudal");
        context.waitTicks(4);
        server.runOnServer(minecraft ->
        {
            expect(waged(minecraft) != null && waged(minecraft).gates().getFirst().core().pos().equals(CORE), "A war should begin through it");
            expect(minecraft.overworld().getBlockState(new BlockPos(LOW, Y, PLANE)).is(GateContent.VEIL), "And its opening be filled");
        });
        hideGui(context, true);
        aimFrom(context, server, MIDDLE - 6, Y + 3.5, PLANE - 11, MIDDLE, Y + 2, PLANE, 4);
        waitFor(context, server, WAIT, () -> "Both squads should be going through side by side: " + where(server), minecraft -> soldiers(minecraft) <= 11 && soldiers(minecraft) > 0);
        server.runCommand("tick freeze");
        context.waitTicks(3);
        shot(context, "crossing");
        aimFrom(context, server, MIDDLE - 2.5, Y + 1, PLANE - 6, MIDDLE, Y + 1.4, PLANE, 3);
        shot(context, "crossing-near");
        aimFrom(context, server, MIDDLE + 5, Y + 2, PLANE + 9, MIDDLE, Y + 1.4, PLANE, 3);
        shot(context, "crossing-behind");
        server.runCommand("tick unfreeze");
        waitFor(context, server, WAIT, () -> "Everybody should go through: " + where(server), minecraft -> soldiers(minecraft) == 0
                && MusterState.of(minecraft.overworld()).squads().stream().allMatch(squad -> squad.toString().isEmpty() || told(minecraft).count() == 0));
        waitFor(context, server, SENT, "All sixteen should be on the landing", minecraft -> waged(minecraft).war().bodies() == 16);
        aimFrom(context, server, MIDDLE - 2.5, Y + 1, PLANE - 6, MIDDLE, Y + 1.4, PLANE, 80);
        shot(context, "garrison");
        hideGui(context, false);
    }

    private static void thrownBack(ClientGameTestContext context, TestServerContext server)
    {
        for (int side = -1; side <= 1; side += 2)
        {
            stand(context, server, MIDDLE, PLANE + 0.5 + side * 3, side < 0 ? 0 : 180);
            context.getInput().holdKey(options -> options.keyUp);
            context.waitTicks(16);
            shot(context, side < 0 ? "refused" : "refused-behind");
            context.waitTicks(20);
            context.getInput().releaseKey(options -> options.keyUp);
            expect(overlay(context).equals("This world is too weak in Void to allow an entity such as you to enter"), "They should be told why, not " + overlay(context));
            double out = server.computeOnServer(minecraft -> player(minecraft).getZ() - PLANE - 0.5) * side;
            expect(out > 0.3 && out < 6, "A player should be kept out on their own side, not " + out + " from its plane");
        }
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var cow = spawn(minecraft, EntityTypes.COW, MIDDLE, Y, PLANE - 0.7);
            cow.addTag("thrown");
            var item = new ItemEntity(level, MIDDLE + 1, Y + 1.5, PLANE - 1.5, new ItemStack(Items.EMERALD), 0, 0.1, 0.4);
            item.addTag("thrown");
            level.addFreshEntity(item);
            var arrow = new Arrow(level, MIDDLE - 2, Y + 2, PLANE - 4, new ItemStack(Items.ARROW), null);
            arrow.setDeltaMovement(0, 0.1, 1.6);
            arrow.addTag("thrown");
            level.addFreshEntity(arrow);
        });
        for (int tick = 0; tick < 60; tick++)
        {
            server.runOnServer(minecraft -> thrown(minecraft).forEach(entity -> expect(entity.getZ() < PLANE + 0.5, entity + " should never get past its plane")));
            context.waitTick();
        }
        expect(server.computeOnServer(minecraft -> thrown(minecraft).size()) == 3, "A cow, an item and an arrow should all still lie on the near side");
        expect(server.computeOnServer(minecraft -> thrown(minecraft).stream().filter(Arrow.class::isInstance).allMatch(arrow -> arrow.getZ() < PLANE - 1)), "The arrow well back from it");
        server.runCommand("kill @e[tag=thrown]");
    }

    // Fed -------------------------------------------------------------------------------------------------------------

    private static void fed(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft -> expect(GateTelling.state(core(minecraft)) == GateTelling.State.LACKS, "Unfed, it should ask for essence, not " + GateTelling.state(core(minecraft))));
        var lacks = server.computeOnServer(minecraft -> waged(minecraft).war().plan().spec().land().lacks());
        server.runOnServer(minecraft ->
        {
            relay(minecraft, Direction.WEST, EssenceRegistry.VOID);
            relay(minecraft, Direction.SOUTH, lacks);
            expect(core(minecraft).spaceFor(lacks.equals(EssenceRegistry.FIERY) ? EssenceRegistry.STILLNESS : EssenceRegistry.FIERY) == 0,
                    "It should take nothing the land doesn't drink");
        });
        waitFor(context, server, WAIT, () -> server.computeOnServer(minecraft -> "Relays should bring both, not " + waged(minecraft).store().held(true) + " and "
                + waged(minecraft).store().held(false)), minecraft -> waged(minecraft).store().held(true) > 0 && waged(minecraft).store().held(false) > 0);
        waitFor(context, server, WAIT, "And the landing begin to be steeped", minecraft -> landing(minecraft) > 0);
        gate(server, "fill");
        aimFrom(context, server, CORE.getX() + 0.5, Y, PLANE - 2.5, CORE.getX() + 0.5, Y + 0.5, PLANE, 60);
        shot(context, "jade-open");
        open(context, server);
        screenShot(context, "screen-fought", 200, 100);
        close(context);
        server.runOnServer(minecraft -> Wars.run(minecraft, waged(minecraft), 60));
    }

    private static void goesOn(ClientGameTestContext context, TestServerContext server)
    {
        var before = server.computeOnServer(minecraft -> new int[] { waged(minecraft).war().second(), waged(minecraft).war().bodies(), waged(minecraft).store().held(true) });
        expect(before[0] >= 60 && before[1] > 0 && before[2] > 0, "The war should come back as it was left, not " + before[0] + " s in, " + before[1] + " bodies, " + before[2] + " Void");
        waitFor(context, server, WAIT, "And go on", minecraft -> waged(minecraft).war().second() > before[0] + 2);
        stand(context, server, MIDDLE, PLANE - 8, 0);
        waitForClient(context, WAIT, "Its land should be raised again", minecraft -> GateDoors.describe(CORE).contains("quads"));
        hideGui(context, true);
        aimFrom(context, server, MIDDLE - 2.5, Y + 1, PLANE - 6, MIDDLE, Y + 1.4, PLANE, 60);
        shot(context, "opened-again");
        hideGui(context, false);
    }

    // Pays ------------------------------------------------------------------------------------------------------------

    private static void pays(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var tables = Stream.concat(Stream.of(Land.values()).map(land -> "land/" + land), Stream.of(Site.values()).filter(site -> site != Site.NONE).map(site -> "site/" + site));
            tables.map(name -> "conquest/" + name.toLowerCase(Locale.ROOT)).forEach(name ->
            {
                var table = minecraft.reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, id(name)));
                var params = new LootParams.Builder(minecraft.overworld()).create(LootContextParamSets.EMPTY);
                expect(IntStream.range(0, 200).anyMatch(payment -> !table.getRandomItems(params).isEmpty()), name + " should pay something");
            });
            for (int slot = 0; slot < GateBalance.HOLD; slot++)
                core(minecraft).setItem(slot, new ItemStack(Items.COBBLESTONE, 64));
        });
        gate(server, "steep 100");
        context.waitTicks(20);
        server.runOnServer(minecraft ->
        {
            expect(waged(minecraft).war().outcome() == War.Outcome.WON, "With all its land steeped the world should be won");
            Wars.run(minecraft, waged(minecraft), GateBalance.PAYS_EVERY_SECONDS);
        });
        waitFor(context, server, SENT * 2, "With its hold full the land should wait", minecraft -> core(minecraft).full() && GateTelling.state(core(minecraft)) == GateTelling.State.FULL);
        server.runOnServer(minecraft ->
        {
            core(minecraft).clearContent();
            minecraft.overworld().setBlockAndUpdate(CORE.below(), Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.DOWN));
        });
        waitFor(context, server, WAIT, "Then pay, a hopper under the core taking it out", minecraft -> minecraft.overworld().getBlockEntity(CORE.below()) instanceof HopperBlockEntity hopper && !hopper.isEmpty());
        server.runOnServer(minecraft ->
        {
            minecraft.overworld().setBlockAndUpdate(CORE.below(), VoidHeartBlocks.VOIDSTONE_BRICKS.defaultBlockState());
            for (int minute = 0; minute < 3; minute++)
                Wars.run(minecraft, waged(minecraft), GateBalance.PAYS_EVERY_SECONDS);
        });
        waitFor(context, server, WAIT * 2, "More should lie in it as minutes pass", minecraft -> held(minecraft) >= 4);
        open(context, server);
        screenShot(context, "screen-yields", 220, 160);
        int before = server.computeOnServer(ConquestGateClientTest::held);
        context.runOnClient(minecraft -> minecraft.gameMode.handleContainerInput(minecraft.player.containerMenu.containerId, 0, 0, ContainerInput.QUICK_MOVE, minecraft.player));
        waitFor(context, server, SENT, "A stack should be taken by hand", minecraft -> held(minecraft) == before - 1);
        close(context);
    }

    private static void hauled(ClientGameTestContext context, TestServerContext server)
    {
        gate(server, "haul fill");
        int conquests = server.computeOnServer(minecraft -> AdriftWorlds.of(minecraft, player(minecraft).getUUID()).conquests());
        expect(conquests == 1, "A world won should be counted, not " + conquests);
        open(context, server);
        press(context, 232, 161);
        screenShot(context, "screen-sure", 232, 161);
        expect(server.computeOnServer(minecraft -> !waged(minecraft).haul().called()), "One press should only ask");
        press(context, 232, 161);
        waitFor(context, server, SENT, "The second should call the world in", minecraft -> waged(minecraft).haul().called());
        close(context);
        for (int tries = 0; !server.computeOnServer(minecraft -> waged(minecraft).haul().begun()); tries++)
        {
            expect(tries < 60, "Its chains should go out once the hold has room");
            server.runOnServer(minecraft -> core(minecraft).clearContent());
            context.waitTicks(4);
        }
        gate(server, "haul 180");
        waitFor(context, server, SENT, "Given in, it should leave its portal open on nothing", minecraft -> core(minecraft).look().emptied() && held(minecraft) > 0);
    }

    // Lost ------------------------------------------------------------------------------------------------------------

    private static void lost(ClientGameTestContext context, TestServerContext server)
    {
        gate(server, "give frozen giants");
        gate(server, "cross 4 medium flesh claws biped");
        context.waitTicks(20);
        int number = server.computeOnServer(minecraft -> waged(minecraft).number());
        server.runOnServer(minecraft ->
        {
            player(minecraft).setGameMode(GameType.SURVIVAL);
            player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.NETHERITE_PICKAXE));
            expect(waged(minecraft).war().bodies() == 4, "Four should be beyond it");
            expect(!player(minecraft).gameMode.destroyBlock(BRICK), "The first blow should break nothing");
        });
        context.waitTicks(3);
        expect(overlay(context).startsWith("Break it and everyone beyond is lost"), "But warn, not " + overlay(context));
        server.runOnServer(minecraft -> expect(player(minecraft).gameMode.destroyBlock(BRICK), "The second should"));
        waitFor(context, server, SENT, "Its war should be lost with the ring", minecraft -> !core(minecraft).look().open() && core(minecraft).look().fell());
        server.runOnServer(minecraft ->
        {
            var world = AdriftWorlds.of(minecraft, player(minecraft).getUUID()).find(number).orElseThrow();
            expect(world.past().beaten() == 1, "The world should stay near and remember it, not " + world.past());
            expect(held(minecraft) > 0, "The hold is kept");
            expect(minecraft.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(BRICK).inflate(3)).stream().anyMatch(item -> item.getItem().is(VoidHeartBlocks.VOIDSTONE_BRICKS.asItem())),
                    "The ring gives its brick back");
            minecraft.overworld().setBlockAndUpdate(BRICK, VoidHeartBlocks.VOIDSTONE_BRICKS.defaultBlockState());
        });
        waitFor(context, server, SENT, "Mended, it should wait again", minecraft -> core(minecraft).trouble() == GateShape.Trouble.NONE);
        server.runOnServer(minecraft -> expect(player(minecraft).gameMode.destroyBlock(CORE), "Dark, one blow takes its core out"));
        context.waitTicks(3);
        server.runOnServer(minecraft ->
        {
            var dropped = minecraft.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(CORE).inflate(4));
            expect(dropped.stream().anyMatch(item -> item.getItem().is(GateContent.CORE.asItem())) && dropped.size() > 2, "The core and what lay in it should drop, not " + dropped);
            expect(minecraft.overworld().getBlockState(BRICK).is(VoidHeartBlocks.VOIDSTONE_BRICKS), "And the ring be plain bricks again");
        });
    }

    // Working it ------------------------------------------------------------------------------------------------------

    /** A relay against the core on a side, with a full storage behind it. */
    private static void relay(MinecraftServer minecraft, Direction side, EssenceType essence)
    {
        var level = minecraft.overworld();
        var relay = CORE.relative(side, 2);
        level.setBlockAndUpdate(relay, VoidHeartBlocks.RAVENOUS_RELAY.defaultBlockState().setValue(BlockStateProperties.FACING, side));
        level.setBlockAndUpdate(relay.relative(side, 2), VoidHeartBlocks.RAVENOUS_STORAGE.defaultBlockState());
        ((RavenousStorageTile) level.getBlockEntity(relay.relative(side, 2))).receive(essence, 8_000);
    }

    private static void fill(TestServerContext server, int fromX, int fromY, int toX, int toY, String block)
    {
        server.runCommand("fill %d %d %d %d %d %d %s".formatted(fromX, fromY, PLANE, toX, toY, PLANE, block));
    }

    private static void gate(TestServerContext server, String what)
    {
        server.runCommand("execute as @a at @s run voidheart conquest portal " + what);
    }

    private static void stand(ClientGameTestContext context, TestServerContext server, double x, double z, int yaw)
    {
        server.runCommand("tp @a " + x + " " + Y + " " + z + " " + yaw + " 0");
        context.waitTicks(3);
    }

    private static void hold(TestServerContext server, ItemStack stack)
    {
        server.runOnServer(minecraft ->
        {
            player(minecraft).getInventory().setSelectedSlot(0);
            player(minecraft).getInventory().setItem(0, stack);
        });
    }

    private static void useAt(ClientGameTestContext context, TestServerContext server, Vec3 at, Vec3 off)
    {
        aimFrom(context, server, at.x + off.x, Y, at.z + off.z, at.x, at.y, at.z, 6);
        rightClick(context);
    }

    private static void open(ClientGameTestContext context, TestServerContext server)
    {
        hold(server, ItemStack.EMPTY);
        useAt(context, server, Vec3.atCenterOf(CORE), new Vec3(0.4, 0, -3));
        waitForClient(context, SENT, "The portal's screen should open", minecraft -> minecraft.gui.screen() instanceof GateScreen);
        waitForClient(context, SENT, "And be told of it", minecraft -> minecraft.player.containerMenu instanceof GateMenu menu && menu.sight().world().isPresent());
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
        context.takeScreenshot(TestScreenshotOptions.of("portal-" + name).withSize(WIDE, HIGH));
    }

    private static ConquestCoreTile core(MinecraftServer minecraft)
    {
        return (ConquestCoreTile) minecraft.overworld().getBlockEntity(CORE);
    }

    private static Waged waged(MinecraftServer minecraft)
    {
        return Wars.of(player(minecraft).getUUID());
    }

    private static double landing(MinecraftServer minecraft)
    {
        var war = waged(minecraft).war();
        return war.steeped(war.plan().landing());
    }

    private static int held(MinecraftServer minecraft)
    {
        int stacks = 0;
        for (int slot = 0; slot < GateBalance.HOLD; slot++)
            stacks += core(minecraft).getItem(slot).isEmpty() ? 0 : 1;
        return stacks;
    }

    private static List<? extends Entity> thrown(MinecraftServer minecraft)
    {
        return minecraft.overworld().getEntitiesOfClass(Entity.class, new AABB(CORE).inflate(40), entity -> entity.entityTags().contains("thrown"));
    }

    private static int soldiers(MinecraftServer minecraft)
    {
        return minecraft.overworld().getEntities(FactoryContent.SOLDIER, Entity::isAlive).size();
    }

    private static Stream<String> told(MinecraftServer minecraft)
    {
        return minecraft.overworld().getEntities(MusterContent.COMMANDING_SKULL, skull -> !skull.isRemoved()).stream().map(skull -> skull.told().getString());
    }

    private static String where(TestServerContext server)
    {
        return server.computeOnServer(minecraft -> MusterState.of(minecraft.overworld()).squads() + ", told " + told(minecraft).toList() + ", " + soldiers(minecraft) + " soldiers");
    }
}
