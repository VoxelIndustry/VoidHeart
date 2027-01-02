package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.sounds.SoundEventListener;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.client.screen.LineScreen;
import net.voxelindustry.voidheart.common.content.abomination.AbominationContent;
import net.voxelindustry.voidheart.common.content.conquest.factory.ArmouryTile;
import net.voxelindustry.voidheart.common.content.conquest.factory.FactoryContent;
import net.voxelindustry.voidheart.common.content.conquest.factory.HungBody;
import net.voxelindustry.voidheart.common.content.conquest.factory.LineMenu;
import net.voxelindustry.voidheart.common.content.conquest.factory.ScoreDrumTile;
import net.voxelindustry.voidheart.common.content.conquest.factory.Soldier;
import net.voxelindustry.voidheart.common.content.conquest.factory.Station;
import net.voxelindustry.voidheart.common.content.conquest.factory.StationGeometry;
import net.voxelindustry.voidheart.common.content.conquest.factory.StationStock;
import net.voxelindustry.voidheart.common.content.conquest.factory.StationTile;
import net.voxelindustry.voidheart.common.content.crystal.BundleSize;
import net.voxelindustry.voidheart.common.content.crystal.CrystalBundles;
import net.voxelindustry.voidheart.common.content.crystal.CrystalKind;
import net.voxelindustry.voidheart.common.content.hoard.HoardCofferTile;
import net.voxelindustry.voidheart.common.content.hoard.HoardContent;
import net.voxelindustry.voidheart.common.content.hoard.PocketHoard;
import net.voxelindustry.voidheart.common.content.works.OfficiantTile;
import net.voxelindustry.voidheart.common.content.works.WorksContent;
import net.voxelindustry.voidheart.common.energy.creative.CreativeEnergyContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.world.VoidPocketState;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * An Armoury on a line: set down, stocked and broken by hand, then handing weapons and shields to upright bodies of every size while beasts go by, then on a
 * line that has to be fed, using up what it gives, holding the line when it has nothing left and stocked again by a hopper and an Officiant. What it gave is
 * still in its bearers' hands on the rail, in the ranks and in a world opened again.
 */
public class ConquestArmouryClientTest implements FabricClientGameTest
{
    private static final int      Y       = FLAT_FEET;
    private static final BlockPos DRUM    = new BlockPos(-5, Y, -5);
    private static final BlockPos PRESS   = DRUM.east(5), VAT = DRUM.east(10), ARMOURY = DRUM.east(15), KILN = DRUM.east(25);
    private static final BlockPos ALONE   = new BlockPos(20, Y, 20);
    private static final int      WIDE    = 1280, HIGH = 720;
    private static final int      WAIT    = 1200, MADE = 6000, SENT = 40;

    private static final Set<Identifier>    HEARD = ConcurrentHashMap.newKeySet();
    private static final SoundEventListener EAR   = (sound, events, range) -> HEARD.add(sound.getIdentifier());

    @Override
    public void runTest(ClientGameTestContext context)
    {
        TestWorldSave save;
        List<HungBody> left;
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
                server.runCommand("fill -16 " + FLAT_GROUND + " -16 38 " + FLAT_GROUND + " 12 minecraft:polished_deepslate");
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                resize(context, WIDE, HIGH, 2);
                hideGui(context, true);

                byHand(context, server);
                context.runOnClient(minecraft -> minecraft.getSoundManager().addListener(EAR));
                handingOver(context, server);
                context.runOnClient(minecraft -> minecraft.getSoundManager().removeListener(EAR));
                for (var sound : List.of(VoidHeartSounds.ARMOURY_TAKE, VoidHeartSounds.ARMOURY_CLASP))
                    expect(HEARD.contains(sound.location()), sound.location() + " should have been heard, not only " + HEARD);
                everyBody(context, server);
                ranked(context, server);
                beasts(context, server);
                fed(context, server);
                left = leftArmed(context, server);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
        try (var world = save.open())
        {
            world.getServer().runOnServer(minecraft ->
            {
                // The line may have gone on a beat by now, so only who holds what is compared
                var hung = drum(minecraft).run().bodies();
                for (var body : left)
                    expect(body.arms() == null || hung.stream().anyMatch(found -> found.number() == body.number() && body.arms().equals(found.arms())),
                            "Body " + body.number() + " should still hold " + body.arms());
                expect(soldiers(minecraft).stream().anyMatch(soldier -> !soldier.getMainHandItem().isEmpty()), "And so should whoever stands in the ranks");
            });
        }
    }

    // By hand ---------------------------------------------------------------------------------------------------------

    private static void byHand(ClientGameTestContext context, TestServerContext server)
    {
        tp(server, ALONE.getX() + 0.5, Y, ALONE.getZ() + 4.5);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var player = player(minecraft);
            player.setGameMode(GameType.SURVIVAL);
            player.setYRot(180);
            player.getInventory().setSelectedSlot(0);
            give(player(minecraft), new ItemStack(FactoryContent.ARMOURY));
            useOn(player, ALONE.below());
            for (int part = 0; part < StationGeometry.parts(Station.ARMOURY); part++)
                expect(level.getBlockState(ALONE.offset(StationGeometry.offset(part, Direction.SOUTH))).is(FactoryContent.ARMOURY), "Part " + part + " should stand");
            for (var item : List.of(Items.IRON_SWORD, Items.BOW, Items.SHIELD))
            {
                give(player, new ItemStack(item));
                useOn(player, ALONE.above().south());
                expect(player.getMainHandItem().isEmpty(), item + " should be laid in it");
            }
            var armoury = (ArmouryTile) level.getBlockEntity(ALONE);
            expect(armoury.getItem(0).is(Items.IRON_SWORD) && armoury.getItem(1).is(Items.BOW) && armoury.getItem(StationStock.WEAPONS).is(Items.SHIELD), "Each in a place of its kind");
            expect(!armoury.takes(new ItemStack(Items.STICK)) && !armoury.takes(new ItemStack(Items.ROTTEN_FLESH)), "And nothing nobody could fight with");
            level.destroyBlock(ALONE.offset(1, 2, 1), true);
            for (int part = 0; part < StationGeometry.parts(Station.ARMOURY); part++)
                expect(level.getBlockState(ALONE.offset(StationGeometry.offset(part, Direction.SOUTH))).isAir(), "Part " + part + " should go with the rest");
        });
        context.waitTicks(2);
        server.runOnServer(minecraft ->
        {
            var dropped = minecraft.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(ALONE).inflate(5));
            for (var item : new Item[] { FactoryContent.ARMOURY.asItem(), Items.IRON_SWORD, Items.BOW, Items.SHIELD })
                expect(dropped.stream().map(ItemEntity::getItem).filter(stack -> stack.is(item)).mapToInt(ItemStack::getCount).sum()
                        + player(minecraft).getInventory().countItem(item) == 1, item + " should be given back once");
            dropped.forEach(ItemEntity::discard);
            player(minecraft).getInventory().clearContent();
        });
        server.runCommand("gamemode creative @a");
    }

    private static void give(net.minecraft.world.entity.player.Player player, ItemStack stack)
    {
        player.getInventory().setItem(0, stack);
    }

    // At work ---------------------------------------------------------------------------------------------------------

    /** From where the station is looked at, and what of it, from the middle of its floor. */
    private record View(double x, double up, double z, double atX, double atUp, double atZ)
    {
    }

    private static final View FRONT = new View(0.5, 1.9, 2.9, 0, 1.75, 0), EAST = new View(2.7, 2.2, 1.2, 0, 1.75, -0.2), WEST = new View(-2.7, 2.3, 1.2, 0, 1.75, -0.2);

    private static void handingOver(ClientGameTestContext context, TestServerContext server)
    {
        lay(context, server, "medium flesh claws+horns biped armed");
        aimFrom(context, server, ARMOURY.getX() + 0.2, Y + 2, ARMOURY.getZ() + 1.9, ARMOURY.getX() + 0.5, Y + 1.7, ARMOURY.getZ() - 0.6);
        context.waitTicks(5);
        context.takeScreenshot(TestScreenshotOptions.of("armoury-rack").withSize(WIDE, HIGH));
        bringTo(server, ARMOURY);
        for (int[] moment : new int[][] { { 0, 6 }, { 1, 9 }, { 2, 3 }, { 2, 9 }, { 3, 4 }, { 3, 12 }, { 4, 9 }, { 5, 9 }, { 6, 9 }, { 7, 4 }, { 7, 12 }, { 8, 9 }, { 10, 9 } })
            shot(context, server, "front-" + moment[0] + "-" + moment[1], FRONT, moment[0], moment[1]);
        bringNext(server, ARMOURY);
        for (int[] moment : new int[][] { { 1, 9 }, { 2, 9 }, { 3, 12 } })
            shot(context, server, "west-" + moment[0] + "-" + moment[1], WEST, moment[0], moment[1]);
        bringNext(server, ARMOURY);
        for (int[] moment : new int[][] { { 1, 9 }, { 2, 9 }, { 3, 12 }, { 6, 9 }, { 10, 9 } })
            shot(context, server, "bow-" + moment[0] + "-" + moment[1], EAST, moment[0], moment[1]);
        server.runOnServer(minecraft ->
        {
            var armed = drum(minecraft).run().bodies().stream().filter(body -> body.arms() != null).toList();
            expect(armed.size() >= 2, "Those past it should be armed: " + drum(minecraft).run().bodies());
            expect(armed.stream().map(body -> body.arms().weaponStack().getItem()).distinct().count() == armed.size(), "Each with the next weapon in turn: " + armed);
        });
        freezeTime(server, "midnight");
        shot(context, server, "night", FRONT, 5, 9);
        freezeTime(server, "noon");
        aimFrom(context, server, 14.5, Y + 1.6, 1.5, 12.5, Y + 2, -5);
        context.waitTicks(5);
        context.takeScreenshot(TestScreenshotOptions.of("armoury-line").withSize(WIDE, HIGH));
    }

    private static void everyBody(ClientGameTestContext context, TestServerContext server)
    {
        for (var body : new String[] { "large metal horns", "small earth claws", "medium wraith claws", "large flesh carapace+spines" })
        {
            var name = body.replace(' ', '-').replace('+', '-');
            lay(context, server, body + " biped armed");
            bringTo(server, ARMOURY);
            shot(context, server, name + "-carried", EAST, 2, 12);
            shot(context, server, name + "-set", FRONT, 4, 9);
            shot(context, server, name + "-shield", WEST, 7, 12);
            shot(context, server, name + "-done", FRONT, 11, 9);
        }
    }

    private static void ranked(ClientGameTestContext context, TestServerContext server)
    {
        lay(context, server, "medium flesh claws+horns biped armed");
        for (int body = 0; body < 60 && server.computeOnServer(minecraft -> soldiers(minecraft).size()) < 8; body++)
        {
            hurry(server, 20);
            context.waitTicks(100);
        }
        waitFor(context, server, WAIT, "Eight should stand armed in the ranks", minecraft -> soldiers(minecraft).size() >= 8 && soldiers(minecraft).stream().limit(8)
                .allMatch(soldier -> soldier.phase() == Soldier.Phase.RANKED && !soldier.getMainHandItem().isEmpty()));
        server.runOnServer(minecraft ->
        {
            var held = soldiers(minecraft).stream().map(soldier -> soldier.getMainHandItem().getItem()).distinct().toList();
            expect(held.size() == 6, "All six weapons should be among them, not " + held);
            for (var soldier : soldiers(minecraft))
                expect(soldier.getOffhandItem().is(Items.SHIELD) != (soldier.getMainHandItem().is(Items.BOW) || soldier.getMainHandItem().is(Items.CROSSBOW)),
                        "A shield goes with everything but a bow: " + soldier.arms());
        });
        aimFrom(context, server, KILN.getX() + 11.5, Y + 2.4, KILN.getZ() + 5, KILN.getX() + 5, Y + 1, KILN.getZ() + 0.5);
        context.waitTicks(20);
        context.takeScreenshot(TestScreenshotOptions.of("armoury-ranks").withSize(WIDE, HIGH));
        aimFrom(context, server, KILN.getX() + 9.5, Y + 1.7, KILN.getZ() + 1, KILN.getX() + 4, Y + 1.1, KILN.getZ() + 0.5);
        context.waitTicks(20);
        context.takeScreenshot(TestScreenshotOptions.of("armoury-ranks-near").withSize(WIDE, HIGH));
    }

    private static void beasts(ClientGameTestContext context, TestServerContext server)
    {
        lay(context, server, "medium flesh claws beast armed");
        hurry(server, 200);
        waitFor(context, server, MADE, "A beast should go by the Armoury and come out with nothing", minecraft -> soldiers(minecraft).stream().anyMatch(soldier -> soldier.getMainHandItem().isEmpty()));
        hideGui(context, false);
        openLine(context, server, ARMOURY);
        expectLack(context, "Arms upright bodies, and no score here has one");
        closeScreen(context);
        hideGui(context, true);
    }

    // Fed -------------------------------------------------------------------------------------------------------------

    /** Stuff for three bodies, weapons for two, then one brought by a hopper and the rest by an Officiant. */
    private static void fed(ClientGameTestContext context, TestServerContext server)
    {
        lay(context, server, "small flesh none biped supplied");
        server.runCommand("gamemode survival @a");
        server.runOnServer(minecraft -> move(minecraft, ARMOURY, VAT));
        hideGui(context, false);
        openLine(context, server, VAT);
        expectLack(context, "Stands before the vat, where bodies have no blood to hold a weapon");
        closeScreen(context);

        lay(context, server, "small flesh none biped supplied");
        server.runOnServer(minecraft -> move(minecraft, ARMOURY, ARMOURY));
        waitFor(context, server, SENT, "The line should be walked again", minecraft -> drum(minecraft).path().stops().stream().anyMatch(stop -> stop.station() == Station.ARMOURY));
        openLine(context, server, ARMOURY);
        expectLack(context, "Has no weapon left to give");
        lineShot(context, "screen-bare", 14 + 8, 101 + 8);

        server.runOnServer(minecraft ->
        {
            var worn = new ItemStack(Items.IRON_SWORD);
            worn.setDamageValue(40);
            for (var stack : List.of(worn, new ItemStack(Items.BOW), new ItemStack(Items.SHIELD), new ItemStack(Items.SHIELD)))
                station(minecraft, ARMOURY).give(stack, null);
            station(minecraft, PRESS).give(new ItemStack(Items.ROTTEN_FLESH, 12), null);
            station(minecraft, VAT).give(new ItemStack(Items.ROTTEN_FLESH, 6), null);
            station(minecraft, VAT).give(new ItemStack(AbominationContent.VOID_CLOT), null);
            for (var foot : new BlockPos[] { PRESS, VAT, KILN })
            {
                var type = StationStock.essence(station(minecraft, foot).station(), drum(minecraft).scores().getFirst());
                station(minecraft, foot).receive(type, 4_000);
            }
            minecraft.overworld().setBlockAndUpdate(KILN.below(), CreativeEnergyContent.CREATIVE_VOID_WELL.defaultBlockState());
        });
        context.waitTicks(5);
        lineShot(context, "screen-stocked", 0, 0);
        waitForClient(context, MADE, "It should be arming one", minecraft -> minecraft.player.containerMenu instanceof LineMenu menu
                && menu.sight().stops().stream().anyMatch(stop -> stop.station() == Station.ARMOURY && stop.worked() > 5));
        lineShot(context, "screen-arming", 0, 0);
        closeScreen(context);

        waitFor(context, server, MADE, "With two given out the third should wait for a weapon", minecraft -> soldiers(minecraft).size() == 2
                && station(minecraft, ARMOURY).hung() instanceof HungBody body && body.arms() == null && body.worked() == 0);
        context.waitTicks(200);
        server.runOnServer(minecraft ->
        {
            expect(station(minecraft, ARMOURY).hung().worked() == 0, "And go on waiting");
            var held = soldiers(minecraft).stream().sorted((a, b) -> a.tickCount - b.tickCount).toList();
            expect(held.stream().anyMatch(soldier -> soldier.getMainHandItem().is(Items.IRON_SWORD) && soldier.getMainHandItem().getDamageValue() == 40
                            && soldier.getOffhandItem().is(Items.SHIELD)),
                    "One should hold the worn sword and a shield: " + held.stream().map(Soldier::arms).toList());
            expect(held.stream().anyMatch(soldier -> soldier.getMainHandItem().is(Items.BOW) && soldier.getOffhandItem().isEmpty()), "And one the bow alone");
            expect(station(minecraft, ARMOURY).countItem(Items.SHIELD) == 1 && station(minecraft, ARMOURY).countItem(Items.BOW) == 0, "What was given should be gone from the rack");
        });
        aimFrom(context, server, ARMOURY.getX() + 0.5, Y, ARMOURY.getZ() + 4.5, ARMOURY.getX() + 0.5, Y + 0.5, ARMOURY.getZ() + 1.4);
        context.waitTicks(60);
        context.takeScreenshot(TestScreenshotOptions.of("armoury-jade-held").withSize(WIDE, HIGH));

        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            level.setBlockAndUpdate(ARMOURY.offset(0, 1, 2), Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.NORTH));
            var hopper = (HopperBlockEntity) level.getBlockEntity(ARMOURY.offset(0, 1, 2));
            hopper.setItem(0, new ItemStack(Items.STICK, 2));
            hopper.setItem(1, new ItemStack(Items.IRON_AXE));
        });
        waitFor(context, server, MADE, "A hopper's axe should arm the third", minecraft -> soldiers(minecraft).stream()
                .anyMatch(soldier -> soldier.getMainHandItem().is(Items.IRON_AXE) && soldier.getOffhandItem().is(Items.SHIELD)));
        officiant(context, server);
        lost(context, server);
        hideGui(context, true);
    }

    private static void officiant(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var owner = player(minecraft).getUUID();
            level.setBlockAndUpdate(ARMOURY.below(2), CreativeEnergyContent.CREATIVE_VOID_WELL.defaultBlockState());
            level.setBlockAndUpdate(ARMOURY.below(), WorksContent.OFFICIANT.defaultBlockState());
            var pockets = VoidPocketState.getVoidPocketState(level);
            var voidLevel = minecraft.getLevel(VoidHeart.VOID_WORLD_KEY);
            pockets.createPocket(voidLevel, owner);
            var coffer = pockets.getHeartData(owner).pocketPos().offset(3, 0, 3);
            voidLevel.setBlockAndUpdate(coffer, HoardContent.HOARD_COFFER.defaultBlockState());
            ((HoardCofferTile) voidLevel.getBlockEntity(coffer)).setBundle(new ItemStack(CrystalBundles.bundle(CrystalKind.MEMORIAM, BundleSize.LARGE)));
            ((OfficiantTile) level.getBlockEntity(ARMOURY.below())).setOwner(owner);
            var named = new ItemStack(Items.IRON_SWORD);
            named.set(DataComponents.CUSTOM_NAME, Component.literal("Kept"));
            var hoard = PocketHoard.get(minecraft).of(owner);
            hoard.insert(ItemVariant.of(named), 1);
            hoard.insert(ItemVariant.of(Items.DIAMOND_SWORD), 2);
            hoard.insert(ItemVariant.of(Items.IRON_SWORD), 5);
            hoard.insert(ItemVariant.of(Items.SHIELD), 5);
        });
        waitFor(context, server, MADE, "The Officiant should lay three bodies' worth", minecraft -> station(minecraft, ARMOURY).countItem(Items.IRON_SWORD) == 3
                && station(minecraft, ARMOURY).countItem(Items.SHIELD) == 3);
        context.waitTicks(400);
        server.runOnServer(minecraft ->
        {
            var hoard = PocketHoard.get(minecraft).of(player(minecraft).getUUID());
            expect(hoard.count(ItemVariant.of(Items.IRON_SWORD)) == 2 && hoard.count(ItemVariant.of(Items.SHIELD)) == 2, "And no more");
            expect(hoard.count(ItemVariant.of(Items.DIAMOND_SWORD)) == 2 && station(minecraft, ARMOURY).countItem(Items.DIAMOND_SWORD) == 0, "Nor what is too good for a soldier");
            for (int slot = 0; slot < StationStock.WEAPONS; slot++)
                expect(!station(minecraft, ARMOURY).getItem(slot).has(DataComponents.CUSTOM_NAME), "Nor what somebody named");
        });
    }

    /** What a soldier carries is lost with it. */
    private static void lost(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("kill @e[type=item]");
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            for (var soldier : List.copyOf(soldiers(minecraft)))
                soldier.hurtServer(level, level.damageSources().playerAttack(player(minecraft)), 1000);
        });
        waitFor(context, server, 100, "They should fall", minecraft -> soldiers(minecraft).isEmpty());
        server.runOnServer(minecraft -> expect(minecraft.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(KILN).inflate(20)).isEmpty(), "And leave nothing"));
        server.runCommand("gamemode creative @a");
    }

    private static List<HungBody> leftArmed(ClientGameTestContext context, TestServerContext server)
    {
        lay(context, server, "medium flesh claws+horns biped armed");
        hurry(server, 220);
        waitFor(context, server, MADE, "One should be in the ranks and one hang armed", minecraft -> soldiers(minecraft).stream().anyMatch(soldier -> soldier.phase() == Soldier.Phase.RANKED)
                && drum(minecraft).run().bodies().stream().anyMatch(body -> body.arms() != null));
        server.runCommand("tick freeze");
        context.waitTicks(5);
        return server.computeOnServer(minecraft -> drum(minecraft).run().bodies());
    }

    // The line --------------------------------------------------------------------------------------------------------

    private static void lay(ClientGameTestContext context, TestServerContext server, String line)
    {
        server.runCommand("kill @e[type=voidheart:conquest_soldier]");
        server.runCommand("fill -12 " + Y + " -12 34 " + (Y + 8) + " -1 air");
        server.runCommand("tp @a 7.5 " + Y + " 0.5 180 0");
        context.waitTicks(2);
        server.runCommand("execute as @a at @s run voidheart conquest line lay " + line);
        waitForClient(context, 200, "The client should walk the rail to the kiln", minecraft -> drum(minecraft) != null
                && drum(minecraft).path().stops().size() == 5 && drum(minecraft).path().cells().getLast().equals(KILN.above(StationGeometry.RAIL_ROW)));
    }

    /** Puts an Armoury where another station stands, and a vat in its place if it takes the vat's. */
    private static void move(MinecraftServer minecraft, BlockPos from, BlockPos to)
    {
        var level = minecraft.overworld();
        for (var foot : List.of(from, to))
            level.destroyBlock(foot, false);
        FactoryContent.ARMOURY.build(level, to, Direction.SOUTH);
        if (!from.equals(to))
            FactoryContent.BLOOD_VAT.build(level, from, Direction.SOUTH);
    }

    private static void hurry(TestServerContext server, int beats)
    {
        server.runCommand("execute positioned " + DRUM.getX() + " " + Y + " " + DRUM.getZ() + " run voidheart conquest line beats " + beats);
    }

    private static void bringTo(TestServerContext server, BlockPos foot)
    {
        for (int beat = 0; beat < 600; beat++)
        {
            if (server.computeOnServer(minecraft -> drum(minecraft).run().at(foot.above(StationGeometry.RAIL_ROW)) instanceof HungBody body && body.arms() == null))
                return;
            hurry(server, 1);
        }
        throw new AssertionError("Nothing came to " + foot);
    }

    /** Hurries on until the body being armed is done with and another has come. */
    private static void bringNext(TestServerContext server, BlockPos foot)
    {
        for (int beat = 0; beat < 20 && server.computeOnServer(minecraft -> drum(minecraft).run().at(foot.above(StationGeometry.RAIL_ROW)) instanceof HungBody body && body.arms() == null); beat++)
            hurry(server, 1);
        bringTo(server, foot);
    }

    private static void shot(ClientGameTestContext context, TestServerContext server, String name, View view, int beat, int tick)
    {
        aimFrom(context, server, ARMOURY.getX() + 0.5 + view.x, Y + view.up, ARMOURY.getZ() + 0.5 + view.z,
                ARMOURY.getX() + 0.5 + view.atX, Y + view.atUp, ARMOURY.getZ() + 0.5 + view.atZ);
        waitForClient(context, WAIT, "The Armoury should come to beat " + beat, minecraft ->
        {
            var drum = drum(minecraft);
            var body = drum == null ? null : drum.run().bodies().stream().filter(hung -> hung.at().equals(ARMOURY.above(StationGeometry.RAIL_ROW))).findFirst().orElse(null);
            long since = drum == null ? 0 : minecraft.level.getGameTime() - drum.heardAt();
            return body != null && (body.arms() == null ? body.worked() : Station.ARMOURY.beats()) == beat && since >= tick && since <= tick + 1;
        });
        context.takeScreenshot(TestScreenshotOptions.of("armoury-" + name).withSize(WIDE, HIGH));
    }

    private static void openLine(ClientGameTestContext context, TestServerContext server, BlockPos foot)
    {
        aimFrom(context, server, foot.getX() + 0.5, Y, foot.getZ() + 4, foot.getX() - 0.6, Y + 0.4, foot.getZ() + 1.4, 3);
        rightClick(context);
        waitForClient(context, SENT, "The line's screen should open", minecraft -> minecraft.gui.screen() instanceof LineScreen
                && minecraft.player.containerMenu instanceof LineMenu menu && menu.station() == Station.ARMOURY);
        context.waitTicks(4);
    }

    private static void expectLack(ClientGameTestContext context, String lack)
    {
        waitForClient(context, SENT, "The Armoury should say: " + lack, minecraft -> minecraft.player.containerMenu instanceof LineMenu menu
                && menu.sight().stops().stream().filter(stop -> stop.station() == Station.ARMOURY).anyMatch(stop -> stop.lack().map(Component::getString).orElse("").equals(lack)));
    }

    private static void closeScreen(ClientGameTestContext context)
    {
        context.runOnClient(minecraft -> minecraft.player.closeContainer());
        context.waitTicks(4);
    }

    private static void lineShot(ClientGameTestContext context, String name, int x, int y)
    {
        hover(context, context.computeOnClient(minecraft -> new int[] { (minecraft.getWindow().getGuiScaledWidth() - 248) / 2 + x, (minecraft.getWindow().getGuiScaledHeight() - 236) / 2 + y }));
        context.runOnClient(minecraft -> minecraft.gui.toastManager().clear());
        context.takeScreenshot("armoury-" + name);
    }

    private static @Nullable ScoreDrumTile drum(Minecraft minecraft)
    {
        return minecraft.level != null && minecraft.level.getBlockEntity(DRUM) instanceof ScoreDrumTile drum ? drum : null;
    }

    private static ScoreDrumTile drum(MinecraftServer minecraft)
    {
        return (ScoreDrumTile) minecraft.overworld().getBlockEntity(DRUM);
    }

    private static StationTile station(MinecraftServer minecraft, BlockPos foot)
    {
        return (StationTile) minecraft.overworld().getBlockEntity(foot);
    }

    private static List<? extends Soldier> soldiers(MinecraftServer minecraft)
    {
        return minecraft.overworld().getEntities(FactoryContent.SOLDIER, soldier -> true);
    }
}
