package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.carving.CarvingRender;
import net.voxelindustry.voidheart.common.content.carving.Carving;
import net.voxelindustry.voidheart.common.content.carving.CarvingKind;
import net.voxelindustry.voidheart.common.content.carving.CarvingPlacement;
import net.voxelindustry.voidheart.common.content.carving.CarvingReading;
import net.voxelindustry.voidheart.common.content.carving.Carvings;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonAddress;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonBalance;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonSize;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonTheme;
import net.voxelindustry.voidheart.common.world.dungeon.VoidDungeons;
import org.jetbrains.annotations.Nullable;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The Daedalus carving: fragments dealt into dungeon chests by size, laid on a wall by real clicks with nothing previewed before the first, the bounds and
 * the cell to fill previewed after, refused off an unfinished carving's panel, made whole, read by looking at it once studied, and broken back into fragments.
 */
public class DaedalusCarvingClientTest implements FabricClientGameTest
{
    /** The wall faces north, its carving rising from this block. */
    private static final BlockPos ANCHOR = new BlockPos(0, -60, 10);
    private static final double FACE_Z = ANCHOR.getZ();
    private static final double FEET_X = 0.5;
    private static final double FEET_Y = -60;
    private static final double FEET_Z = 7.5;
    private static final int GLOW_SETTLE_TICKS = 80;
    private static final int READ_TIMEOUT_TICKS = CarvingReading.READ_TICKS + 60;
    private static final int SWEEP_STEPS = 6;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var cameraBefore = context.computeOnClient(minecraft -> minecraft.options.getCameraType());
        boolean hudWasHidden = context.computeOnClient(minecraft -> minecraft.gui.hud.isHidden());
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            try
            {
                server.runCommand("difficulty peaceful");
                freezeTime(server, "noon");
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                hideGui(context, true);

                checkLoot(server);
                checkItem(context, server);
                server.runCommand("fill -4 -60 10 4 -54 11 minecraft:polished_deepslate");
                server.runCommand("gamemode survival @a");
                server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(VoidHeartItems.DAEDALUS_CARVING_FRAGMENT, 3)));
                context.waitTicks(10);

                layFirst(context, server);
                laySecond(context, server);
                refuseOffPanel(context, server);
                finish(context, server);
                read(context, server);
                sweep(context, server);
                breakApart(context, server);
            } finally
            {
                server.runCommand("tick unfreeze");
                server.runCommand("gamemode creative @a");
            }
        } finally
        {
            context.runOnClient(minecraft -> minecraft.options.setCameraType(cameraBefore));
            hideGui(context, hudWasHidden);
        }
    }

    /** Each dungeon's chests hold exactly its share of fragments, rolled from the real tables at the chests the plan placed, and no chest elsewhere holds any. */
    private static void checkLoot(TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var dungeons = minecraft.getLevel(VoidDungeons.WORLD_KEY);
            expect(dungeons != null, "The dungeon dimension should exist");
            var table = minecraft.reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, id("chests/dungeon_cathedral")));
            for (var size : DungeonSize.values())
            {
                for (int index = 0; index < 3; index++)
                {
                    var address = new DungeonAddress(size, DungeonTheme.CATHEDRAL, DungeonAddress.MIN_DIFFICULTY + index * 2, index);
                    var plan = VoidDungeons.plan(dungeons.getSeed(), address);
                    var origin = address.origin();
                    int found = 0;
                    for (var chest : plan.chests())
                        found += fragments(table, dungeons, Vec3.atCenterOf(origin.offset(chest[0], chest[1], chest[2])));
                    int expected = DungeonBalance.carvingFragments(size, address.difficulty());
                    expect(found == expected, "A " + size + " dungeon of difficulty " + address.difficulty() + "'s " + plan.chests().size() + " chests should hold " + expected + " fragments, held " + found);
                    expect(fragments(table, dungeons, Vec3.atCenterOf(origin.offset(7, 7, 7))) == 0, "A chest the plan did not place should hold no fragment");
                }
            }
            expect(fragments(table, minecraft.overworld(), new Vec3(0.5, 64.5, 0.5)) == 0, "A dungeon table rolled outside the dungeons should give no fragment");
        });
    }

    private static int fragments(LootTable table, net.minecraft.server.level.ServerLevel level, Vec3 origin)
    {
        int found = 0;
        var params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, origin).create(LootContextParamSets.CHEST);
        for (var stack : table.getRandomItems(params))
            if (stack.is(VoidHeartItems.DAEDALUS_CARVING_FRAGMENT))
                found += stack.getCount();
        return found;
    }

    private static void checkItem(ClientGameTestContext context, TestServerContext server)
    {
        var stack = new ItemStack(VoidHeartItems.DAEDALUS_CARVING_FRAGMENT);
        expect(stack.getRarity() == Rarity.RARE, "A fragment should be rare, it is " + stack.getRarity());
        server.runCommand("gamemode creative @a");
        server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, stack.copy()));
        hideGui(context, false);
        aimFrom(context, server, FEET_X, FEET_Y, FEET_Z, FEET_X, FEET_Y + 1.6, FEET_Z + 4, 10);
        context.takeScreenshot("carving-fragment-in-hand");
        hideGui(context, true);
    }

    /** With no carving near, aiming shows nothing; the first fragment laid by a real click begins one rising from the clicked block. */
    private static void layFirst(ClientGameTestContext context, TestServerContext server)
    {
        aimAt(context, server, ANCHOR.getX() + 0.5, ANCHOR.getY() + 0.5);
        expect(clientTarget(context) instanceof CarvingPlacement.Start, "With no carving near, the wall should offer a new one, not " + clientTarget(context));
        context.takeScreenshot("carving-aim-nothing-near");

        rightClick(context);
        var carving = onlyCarving(server);
        expect(carving.frame().anchor().equals(ANCHOR) && carving.frame().facing() == Direction.NORTH,
                "The carving should rise from the clicked block on its north face, it lies at " + carving.frame().anchor() + " facing " + carving.frame().facing());
        expect(carving.count() == 1, "One fragment should be laid, " + carving.count() + " are");
        expect(server.computeOnServer(minecraft -> player(minecraft).getMainHandItem().getCount()) == 2, "Laying should use up one fragment");
        waitForClient(context, 20, "The client should hear of the carving", minecraft -> !CarvingRender.carvings().isEmpty());
        context.takeScreenshot("carving-first-laid");
    }

    /** Held on the panel, the bounds and the cell it would fill show; laid, it fills that cell. */
    private static void laySecond(ClientGameTestContext context, TestServerContext server)
    {
        // The top left block, as seen from in front: east of the anchor, three up
        aimAt(context, server, ANCHOR.getX() + 1.5, ANCHOR.getY() + 3.5);
        var target = clientTarget(context);
        expect(target instanceof CarvingPlacement.Fill, "Held on the panel, a fragment should fill a cell, not " + target);
        int cell = ((CarvingPlacement.Fill) target).cell();
        context.takeScreenshot("carving-preview-top-left");

        rightClick(context);
        var carving = onlyCarving(server);
        expect(carving.count() == 2 && carving.isFilled(cell), "The previewed cell " + cell + " should be filled");
        aimFrom(context, server, FEET_X, FEET_Y, FEET_Z - 1, ANCHOR.getX() + 0.5, ANCHOR.getY() + 2, FACE_Z);
        context.takeScreenshot("carving-two-laid");
    }

    /** Beside an unfinished carving but off its panel, a fragment is refused rather than beginning another, and nothing is previewed. */
    private static void refuseOffPanel(ClientGameTestContext context, TestServerContext server)
    {
        aimAt(context, server, ANCHOR.getX() + 3.5, ANCHOR.getY() + 1.5);
        expect(clientTarget(context) == CarvingPlacement.Refusal.OFF_THE_PANEL, "Off the panel, the fragment should be refused, not " + clientTarget(context));
        context.takeScreenshot("carving-off-panel");
        rightClick(context);
        expect(onlyCarving(server).count() == 2, "A refused fragment should not be laid");
        expect(overlay(context).contains("belongs with"), "The refusal should be told, the action bar says " + overlay(context));
    }

    /** Short of one fragment the seams show; the last laid, they vanish and the lines light. */
    private static void finish(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("execute as @a at @a run voidheart daedalus carving almost");
        context.waitTicks(5);
        aimFrom(context, server, FEET_X, FEET_Y, FEET_Z - 1, ANCHOR.getX() + 0.5, ANCHOR.getY() + 2, FACE_Z);
        context.takeScreenshot("carving-almost");

        aimAt(context, server, ANCHOR.getX() + 0.5, ANCHOR.getY() + 1.5);
        context.takeScreenshot("carving-preview-last");
        rightClick(context);
        expect(onlyCarving(server).isComplete(), "Laying the last fragment should make the carving whole");
        aimFrom(context, server, FEET_X, FEET_Y, FEET_Z - 1, ANCHOR.getX() + 0.5, ANCHOR.getY() + 2, FACE_Z);
        context.waitTicks(10);
        context.takeScreenshot("carving-whole-rising");
        context.waitTicks(GLOW_SETTLE_TICKS);
        context.takeScreenshot("carving-whole");
        server.runCommand("time set midnight");
        context.waitTicks(10);
        context.takeScreenshot("carving-whole-night");
        server.runCommand("time set noon");
    }

    /** Looked at before it is studied, it only says so; studied, looking at it reads it. */
    private static void read(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("execute as @a at @a run voidheart daedalus carving forget");
        aimAt(context, server, ANCHOR.getX() + 0.5, ANCHOR.getY() + 2);
        context.waitTicks(READ_TIMEOUT_TICKS);
        expect(!server.computeOnServer(DaedalusCarvingClientTest::hasRead), "An unstudied player should not read the carving");
        expect(overlay(context).contains("mean nothing"), "An unstudied player should be told they cannot read it, the action bar says " + overlay(context));

        server.runCommand("execute as @a at @a run voidheart research grant voidheart:daedalus");
        waitFor(context, server, READ_TIMEOUT_TICKS, "A studied player looking at the whole carving should read it", minecraft -> hasRead(minecraft));
    }

    /** Held still and swept past at a grazing angle, where the carving lying on the wall would z-fight if it could. */
    private static void sweep(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("tick freeze");
        for (int step = 0; step < SWEEP_STEPS; step++)
        {
            aimFrom(context, server, ANCHOR.getX() - 3 - step * 0.1, FEET_Y + 1, FACE_Z - 1.2 - step * 0.05, ANCHOR.getX() + 1, ANCHOR.getY() + 2, FACE_Z, 2);
            context.takeScreenshot("carving-grazing-sweep-" + step);
        }
        server.runCommand("tick unfreeze");
    }

    /** A block taken from under it drops the fragments touching it, and the carving is no longer whole. */
    private static void breakApart(ClientGameTestContext context, TestServerContext server)
    {
        int before = onlyCarving(server).count();
        var top = ANCHOR.above(3).east();
        server.runCommand("setblock " + top.getX() + " " + top.getY() + " " + top.getZ() + " minecraft:air");
        waitFor(context, server, 40, "Breaking a block under the carving should drop its fragments",
                minecraft -> Carvings.get(minecraft.overworld()).all().stream().noneMatch(Carving::isComplete));
        int left = onlyCarving(server).count();
        int dropped = server.computeOnServer(minecraft -> minecraft.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(top).inflate(3)).stream()
                .filter(item -> item.getItem().is(VoidHeartItems.DAEDALUS_CARVING_FRAGMENT)).mapToInt(item -> item.getItem().getCount()).sum());
        expect(dropped == before - left && dropped > 0, "The lost fragments should drop, " + (before - left) + " lost and " + dropped + " dropped");
        aimFrom(context, server, FEET_X, FEET_Y, FEET_Z - 1, ANCHOR.getX() + 0.5, ANCHOR.getY() + 2, FACE_Z);
        context.takeScreenshot("carving-broken");
    }

    private static void aimAt(ClientGameTestContext context, TestServerContext server, double x, double y)
    {
        aimFrom(context, server, FEET_X, FEET_Y, FEET_Z, x, y, FACE_Z, 5);
        waitForClient(context, 20, "The player should be aiming at the wall", minecraft -> minecraft.hitResult instanceof BlockHitResult hit && hit.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK
                                                                                     && hit.getDirection() == Direction.NORTH);
    }

    private static Object clientTarget(ClientGameTestContext context)
    {
        return context.computeOnClient(minecraft ->
        {
            var hit = (BlockHitResult) minecraft.hitResult;
            return CarvingPlacement.target(CarvingKind.DAEDALUS, CarvingRender.carvings(), hit.getBlockPos(), hit.getDirection(), hit.getLocation());
        });
    }

    private static Carving onlyCarving(TestServerContext server)
    {
        var carving = onlyCarvingOrNull(server);
        expect(carving != null, "There should be one carving");
        return carving;
    }

    private static @Nullable Carving onlyCarvingOrNull(TestServerContext server)
    {
        return server.computeOnServer(minecraft ->
        {
            var all = Carvings.get(minecraft.overworld()).all();
            return all.size() == 1 ? all.iterator().next() : null;
        });
    }

    private static boolean hasRead(net.minecraft.server.MinecraftServer minecraft)
    {
        return Knowledge.of(minecraft, player(minecraft).getUUID()).hasRead(CarvingKind.DAEDALUS.getSerializedName());
    }
}
