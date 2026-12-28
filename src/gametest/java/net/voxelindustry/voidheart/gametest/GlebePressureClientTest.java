package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.client.glebe.ClientHerbal;
import net.voxelindustry.voidheart.client.screen.HerbalScreen;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.Glebe;
import net.voxelindustry.voidheart.common.content.glebe.GlebeCellBlock;
import net.voxelindustry.voidheart.common.content.glebe.GlebeContent;
import net.voxelindustry.voidheart.common.content.glebe.GlebeState;
import net.voxelindustry.voidheart.common.content.glebe.Locus;
import net.voxelindustry.voidheart.common.content.glebe.Pressure;
import net.voxelindustry.voidheart.common.content.glebe.ScionItem;
import net.voxelindustry.voidheart.common.content.glebe.herbal.Origin;
import org.jspecify.annotations.Nullable;

import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The place shapes the sports a glebe throws, once its planter has studied Sport: water, a wall, creatures crossing it, what is left lying or dies on it and
 * a blade cutting it twice each ask for a gene. A sport of the water takes the wet cells and no other, its first cell standing out as an odd plant, which it
 * still does once the world is loaded again; Jade says what the place asks and what shaped a strain, and a scion cut from it keeps that in the Herbal. The odd
 * plant is captured for every habit.
 */
public class GlebePressureClientTest implements FabricClientGameTest
{
    private static final int GROUND = FLAT_GROUND;
    private static final int CELL   = FLAT_FEET;

    /** The shore: a strip of grass running away from a channel, wet as far as the glebe finds water. */
    private static final int SHORE_LENGTH = 14;
    private static final int WET          = 4;
    private static final int SHORE_HALF   = 2;

    /** Where the marks are made, each on a patch of its own. */
    private static final int TREAD_X  = 24;
    private static final int LITTER_X = 34;
    private static final int DEATH_X  = 44;
    private static final int BLADE_X  = 54;
    private static final int WALL_X   = 64;

    private static final int CARPET_X  = 80;
    private static final int STALK_X   = 92;
    private static final int WALLED_X  = 104;
    private static final int CEILING_X = 116;
    private static final int CANOPY_X  = 128;
    private static final int ROOT_X    = 140;

    private static final BlockPos SMALL = new BlockPos(6, CELL, 14);

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var saved = saveClient(context);
        TestWorldSave save;
        try (var world = context.worldBuilder().create())
        {
            save = world.getWorldSave();
            var server = world.getServer();
            try
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                resize(context, 1280, 720, 2);
                world.getConnection().waitForChunksRender();
                freezeTime(server, "noon");
                server.runCommand("gamemode creative @a");
                server.runCommand("gamerule spawn_mobs false");
                hideGui(context, true);
                shore(context, server);
                marks(context, server);
                told(context, server);
                looks(context, server);
            }
            finally
            {
                hideGui(context, false);
                restoreClient(context, server, saved);
            }
        }
        try (var world = save.open())
        {
            world.getConnection().waitForChunksRender();
            world.getServer().runOnServer(minecraft ->
            {
                var glebe = GlebeState.get(minecraft.overworld()).glebe();
                expect(glebe.odd(new BlockPos(1, CELL, 0).asLong()), "after reopening the first of the shore's sport no longer stood out");
                expect(planting(minecraft, new BlockPos(1, CELL, 0)).shaped().equals(List.of(Pressure.WATER)), "after reopening the shore's sport forgot what shaped it");
            });
        }
    }

    /** Before Sport nothing is asked; after, water is where it is near, and the sport it calls for takes just those cells. */
    private static void shore(ClientGameTestContext context, TestServerContext server)
    {
        ground(context, server, SHORE_LENGTH / 2, SHORE_LENGTH / 2 + 2);
        server.runCommand("fill 0 " + GROUND + " " + -SHORE_HALF + " " + (SHORE_LENGTH - 1) + " " + GROUND + " " + SHORE_HALF + " grass_block");
        server.runCommand("fill -1 " + GROUND + " " + -SHORE_HALF + " -1 " + GROUND + " " + SHORE_HALF + " water");
        plant(server, new BlockPos(8, CELL, 0), Allele.FRUIT, Allele.HOLDS, Allele.FIXED);
        server.runCommand("voidheart glebe grow 1500");
        var wet = new BlockPos(1, CELL, 0);
        var dry = new BlockPos(10, CELL, 0);
        expect(asked(server, wet).isEmpty(), "a place asked something of a strain whose planter hasn't studied Sport: " + asked(server, wet));
        server.runCommand("execute as @a run voidheart research grant voidheart:climbing_things");
        server.runCommand("execute as @a run voidheart research grant voidheart:sport");
        context.waitTicks(5);
        expect(asked(server, wet).equals(List.of(Pressure.WATER)), "by the water the place asked for " + asked(server, wet));
        expect(asked(server, dry).isEmpty(), "on dry ground in the light the place asked for " + asked(server, dry));

        sport(server, wet, Pressure.WATER);
        server.runCommand("voidheart glebe grow 25");
        context.waitTicks(5);
        expect(oddBlock(server, wet), "the first cell of a sport doesn't stand out");
        shots(context, server, "shore-sprung", wet, new int[] { 4, 9 });
        int steps = 0;
        while (!strayed(server).isEmpty() && steps < 1200)
        {
            server.runCommand("voidheart glebe grow 20");
            context.waitTicks(1);
            steps += 20;
        }
        System.out.println("[Pressure] the shore's sport held its ground after " + steps + " steps more");
        expect(strayed(server).isEmpty(), "these cells of the shore aren't the strain their ground shapes: " + strayed(server));
        server.runCommand("voidheart glebe grow 1200");
        context.waitTicks(5);
        expect(strayed(server).isEmpty(), "once settled, these cells of the shore changed strain again: " + strayed(server));
        expect(oddBlock(server, wet) && odds(server, 0, SHORE_LENGTH) == 1, "the shore's sport stands out at " + odds(server, 0, SHORE_LENGTH) + " cells");
        aimFrom(context, server, 5.5, CELL + 5, -7.5, 4.5, CELL, 0.5);
        context.waitTicks(10);
        context.takeScreenshot("glebe-pressure-shore-settled");
    }

    /** The cells of the shore that are not the water's sport where it is wet and its mother where it is dry. */
    private static String strayed(TestServerContext server)
    {
        return server.computeOnServer(minecraft ->
        {
            var wrong = new StringBuilder();
            for (var pos : BlockPos.betweenClosed(0, CELL, -SHORE_HALF, SHORE_LENGTH - 1, CELL, SHORE_HALF))
            {
                var planting = planting(minecraft, pos);
                if (planting == null || planting.shaped().contains(Pressure.WATER) != pos.getX() < WET)
                    wrong.append(pos.getX()).append(' ').append(pos.getZ()).append(planting == null ? " bare; " : " " + planting.shaped() + "; ");
            }
            return wrong.toString();
        });
    }

    /** What befalls a cell marks it: feet, things left lying, a death, a blade twice; and a wall beside it asks by standing there. */
    private static void marks(ClientGameTestContext context, TestServerContext server)
    {
        for (int x : new int[] { TREAD_X, LITTER_X, DEATH_X, BLADE_X, WALL_X })
        {
            ground(context, server, x, 6);
            patch(server, x, 2);
            plant(server, new BlockPos(x, CELL, 0), Allele.HOLDS, Allele.FIXED);
        }
        server.runCommand("voidheart glebe grow 900");

        var trodden = new BlockPos(TREAD_X, CELL, 0);
        tpFlying(server, TREAD_X + 0.5, CELL + 6, -9.5);
        context.waitTicks(10);
        expect(asked(server, trodden).isEmpty(), "untrodden, the place asked for " + asked(server, trodden));
        server.runOnServer(minecraft -> spawn(minecraft, EntityTypes.COW, TREAD_X - 3.5, CELL, 0.5));
        int[] legs = { 1 };
        waitFor(context, server, 1600, "a cow walking to and fro to mark the cell it crosses", minecraft ->
        {
            var cow = first(minecraft, EntityTypes.COW);
            if (cow.getX() * legs[0] > (TREAD_X + 0.5 + legs[0] * 2.5) * legs[0])
                legs[0] = -legs[0];
            cow.getNavigation().moveTo(TREAD_X + 0.5 + legs[0] * 4, CELL, 0.5, 1.4);
            return pressures(minecraft, trodden).equals(List.of(Pressure.TREAD));
        });
        server.runOnServer(minecraft -> first(minecraft, EntityTypes.COW).discard());

        var littered = new BlockPos(LITTER_X, CELL, 0);
        tpFlying(server, LITTER_X + 0.5, CELL + 6, -9.5);
        server.runCommand("summon item " + (LITTER_X + 0.5) + " " + (CELL + 0.2) + " 0.5 {Item:{id:\"minecraft:stick\",count:1},Motion:[0.0,0.0,0.0]}");
        context.waitTicks(40);
        expect(asked(server, littered).isEmpty(), "a stack only just dropped already marked its cell");
        waitFor(context, server, 400, "a stack left lying to mark its cell", minecraft -> pressures(minecraft, littered).equals(List.of(Pressure.LITTER)));
        server.runCommand("kill @e[type=item]");

        var stained = new BlockPos(DEATH_X, CELL, 0);
        tpFlying(server, DEATH_X + 0.5, CELL + 6, -9.5);
        context.waitTicks(10);
        server.runOnServer(minecraft ->
        {
            var chicken = spawn(minecraft, EntityTypes.CHICKEN, DEATH_X + 0.5, CELL, 0.5);
            chicken.hurtServer(minecraft.overworld(), minecraft.overworld().damageSources().generic(), 100);
        });
        context.waitTicks(2);
        // A death feeds carrion as well as marking where it fell
        expect(asked(server, stained).equals(List.of(Pressure.CARRION, Pressure.LITTER)), "where a creature died the place asked for " + asked(server, stained));
        expect(asked(server, stained.offset(2, 0, 2)).equals(List.of(Pressure.CARRION)), "past where it fell the place asked for " + asked(server, stained.offset(2, 0, 2)));

        var cut = new BlockPos(BLADE_X, CELL, 0);
        tpFlying(server, BLADE_X + 0.5, CELL + 3, -3.5);
        context.waitTicks(10);
        expect(stage(server, cut) == Glebe.Stage.RIPE, "the cell to cut wasn't ripe");
        for (int time = 1; time <= 2; time++)
        {
            cut(server, cut);
            // A neighbour grows back into the cut cell by chance, so how long that takes varies
            for (int steps = 0; stage(server, cut) != Glebe.Stage.RIPE && steps < 1800; steps += 20)
                server.runCommand("voidheart glebe grow 20");
            expect(stage(server, cut) == Glebe.Stage.RIPE, "cut " + time + " times, the cell didn't ripen again");
            context.waitTicks(3);
            expect(asked(server, cut).contains(Pressure.BLADE) == (time == 2), "cut " + time + " times the place asked for " + asked(server, cut));
        }
        server.runCommand("kill @e[type=item]");

        var walled = new BlockPos(WALL_X + 2, CELL, 0);
        expect(asked(server, walled).isEmpty(), "in the open the place asked for " + asked(server, walled));
        server.runCommand("fill " + (WALL_X + 3) + " " + CELL + " -2 " + (WALL_X + 3) + " " + (CELL + 2) + " 2 stone");
        context.waitTicks(2);
        expect(asked(server, walled).equals(List.of(Pressure.WALL)), "against a wall the place asked for " + asked(server, walled));
        sport(server, walled, Pressure.WALL);
        server.runCommand("voidheart glebe grow 750");
        context.waitTicks(5);
        int climbing = server.computeOnServer(minecraft -> (int) BlockPos.betweenClosedStream(WALL_X - 2, CELL, -2, WALL_X + 2, CELL + 2, 2)
                .filter(pos -> minecraft.overworld().getBlockState(pos).is(GlebeContent.GLEBE_CREEPER)).count());
        System.out.println("[Pressure] the sport of the wall climbed " + climbing + " cells of it");
        expect(climbing > 5, "the sport of the wall climbed only " + climbing + " cells of it");
        aimFrom(context, server, WALL_X - 4.5, CELL + 4, -4.5, WALL_X + 2.5, CELL + 0.5, 0.5);
        context.waitTicks(10);
        context.takeScreenshot("glebe-pressure-wall");
    }

    /** Jade's lines, and what the Herbal keeps of a sport cut, on a patch too small to throw one by itself. */
    private static void told(ClientGameTestContext context, TestServerContext server)
    {
        tpFlying(server, SMALL.getX() + 0.5, CELL + 3, SMALL.getZ() - 5.5);
        context.waitTicks(10);
        server.runCommand("fill " + (SMALL.getX() - 6) + " " + GROUND + " " + (SMALL.getZ() - 6) + " " + (SMALL.getX() + 6) + " " + GROUND + " " + (SMALL.getZ() + 6) + " oak_planks");
        server.runCommand("fill " + (SMALL.getX() - 1) + " " + GROUND + " " + SMALL.getZ() + " " + (SMALL.getX() + 1) + " " + GROUND + " " + (SMALL.getZ() + 1) + " grass_block");
        // Its last column is past the water's reach, so the strain the sport comes of stays
        server.runCommand("setblock " + (SMALL.getX() - WET) + " " + GROUND + " " + SMALL.getZ() + " water");
        plant(server, SMALL, Allele.GLOW, Allele.HOLDS, Allele.WILD);
        server.runCommand("voidheart glebe grow 600");
        context.waitTicks(5);
        expect(server.computeOnServer(minecraft -> planting(minecraft, SMALL).size()) == 6, "the small patch isn't covered");
        hideGui(context, false);
        jade(context, server, "leans", "WATER", "glebe-pressure-jade-leans");

        var mother = server.computeOnServer(minecraft -> planting(minecraft, SMALL).genome());
        sport(server, SMALL, Pressure.WATER);
        server.runCommand("voidheart glebe grow 25");
        context.waitTicks(5);
        jade(context, server, "shaped", "water", "glebe-pressure-jade-shaped");

        var shaped = server.computeOnServer(minecraft -> planting(minecraft, SMALL).genome());
        expect(shaped.expressed(Locus.FEED) == Allele.WATER && shaped.equals(shaped.shown()), "a sport of the water should breed true, was " + shaped);
        cut(server, SMALL);
        waitForClient(context, 40, "the cut sport's gene wasn't written", minecraft -> ClientHerbal.get().met().containsKey(Allele.WATER));
        var met = context.computeOnClient(minecraft -> ClientHerbal.get().met().get(Allele.WATER));
        expect(met.equals(Origin.sport(null, Pressure.WATER)), "the Herbal has the sport's gene from " + met);
        server.runCommand("kill @e[type=item]");
        // Planted, the strain itself keeps where it came from
        server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, ScionItem.of(shaped)));
        aimFrom(context, server, SMALL.getX() + 0.5, CELL, SMALL.getZ() - 1.5, SMALL.getX() + 0.5, CELL, SMALL.getZ() + 0.5);
        rightClick(context);
        waitForClient(context, 40, "the planted sport wasn't written", minecraft -> ClientHerbal.get().grown().containsKey(shaped));
        var from = context.computeOnClient(minecraft -> ClientHerbal.get().grown().get(shaped));
        expect(from.equals(Origin.sport(mother, Pressure.WATER)), "the Herbal has the sport from " + from);
        context.runOnClient(minecraft -> minecraft.gui.setScreen(new HerbalScreen(null)));
        context.waitTicks(3);
        click(context, context.computeOnClient(minecraft -> ((HerbalScreen) minecraft.gui.screen()).strainMiddle(shaped)));
        context.waitTicks(2);
        context.takeScreenshot("glebe-pressure-herbal");
        context.runOnClient(minecraft -> minecraft.gui.setScreen(null));
        hideGui(context, true);
    }

    /** The odd plant of every habit, its gene no other colour than its mother's, so only its shoot gives it away. */
    private static void looks(ClientGameTestContext context, TestServerContext server)
    {
        for (int x : new int[] { CARPET_X, STALK_X, WALLED_X, CEILING_X, CANOPY_X, ROOT_X })
        {
            ground(context, server, x, 6);
            patch(server, x, 3);
        }
        server.runCommand("fill " + WALLED_X + " " + CELL + " -3 " + WALLED_X + " " + (CELL + 4) + " 3 stone");
        server.runCommand("fill " + (CEILING_X - 3) + " " + GROUND + " -3 " + (CEILING_X + 3) + " " + GROUND + " 3 oak_planks");
        server.runCommand("fill " + (CEILING_X - 3) + " " + (CELL + 4) + " -3 " + (CEILING_X + 3) + " " + (CELL + 4) + " 3 stone");
        plant(server, new BlockPos(CARPET_X, CELL, 0), Allele.GLOW, Allele.HOLDS, Allele.FIXED);
        plant(server, new BlockPos(STALK_X, CELL, 0), Allele.STALK, Allele.FRUIT, Allele.HOLDS, Allele.FIXED);
        plant(server, new BlockPos(WALLED_X - 1, CELL + 1, 0), Allele.CREEPER, Allele.GLOW, Allele.HOLDS, Allele.FIXED);
        plant(server, new BlockPos(CEILING_X, CELL + 3, 0), Allele.CREEPER, Allele.FRUIT, Allele.HOLDS, Allele.FIXED);
        plant(server, new BlockPos(CANOPY_X, CELL + 2, 0), Allele.CANOPY, Allele.FRUIT, Allele.HOLDS, Allele.FIXED);
        plant(server, new BlockPos(ROOT_X, GROUND, 0), Allele.ROOT, Allele.GLOW, Allele.HOLDS, Allele.FIXED);
        server.runCommand("voidheart glebe grow 1200");
        context.waitTicks(5);

        var carpet = shoot(context, server, CARPET_X, new BlockPos(CARPET_X, CELL, 0));
        shots(context, server, "carpet", carpet, new int[] { 3, 6, 12 });
        var stalk = shoot(context, server, STALK_X, server.computeOnServer(minecraft ->
        {
            var top = new BlockPos(STALK_X, CELL, 0);
            for (var pos : BlockPos.betweenClosed(STALK_X - 1, CELL, -1, STALK_X + 1, CELL + 3, 1))
                if (minecraft.overworld().getBlockState(pos).is(GlebeContent.GLEBE_STALK) && pos.getY() > top.getY())
                    top = pos.immutable();
            return top;
        }));
        shots(context, server, "stalk", stalk, new int[] { 3, 6, 12 });
        var walled = shoot(context, server, WALLED_X, new BlockPos(WALLED_X - 1, CELL + 2, 0));
        aimFrom(context, server, WALLED_X - 4.5, CELL + 1, -1.5, walled.getX() + 0.5, walled.getY() + 0.5, walled.getZ() + 0.5);
        context.waitTicks(10);
        context.takeScreenshot("glebe-pressure-odd-creeper-wall");
        var hung = shoot(context, server, CEILING_X, new BlockPos(CEILING_X, CELL + 3, 0));
        aimFrom(context, server, CEILING_X - 2.5, CELL, -3.5, hung.getX() + 0.5, hung.getY() + 0.5, hung.getZ() + 0.5);
        context.waitTicks(10);
        context.takeScreenshot("glebe-pressure-odd-creeper-ceiling");
        var canopy = shoot(context, server, CANOPY_X, new BlockPos(CANOPY_X + 1, CELL + 2, -1));
        aimFrom(context, server, CANOPY_X - 1.5, CELL, -4.5, canopy.getX() + 0.5, canopy.getY() + 0.3, canopy.getZ() + 0.5);
        context.waitTicks(10);
        context.takeScreenshot("glebe-pressure-odd-canopy-under");
        aimFrom(context, server, CANOPY_X + 0.5, CELL + 6, -5.5, canopy.getX() + 0.5, canopy.getY() + 0.5, canopy.getZ() + 0.5);
        context.waitTicks(10);
        context.takeScreenshot("glebe-pressure-odd-canopy-over");
        var root = shoot(context, server, ROOT_X, new BlockPos(ROOT_X, GROUND, 0));
        shots(context, server, "root", root, new int[] { 3, 6, 12 });
    }

    /** Throws a sport at a cell and lets it ripen, giving where its odd plant stands. */
    private static BlockPos shoot(ClientGameTestContext context, TestServerContext server, int x, BlockPos at)
    {
        sport(server, at, Pressure.TREAD);
        server.runCommand("voidheart glebe grow 23");
        context.waitTicks(5);
        expect(oddBlock(server, at), "the odd plant at " + at.toShortString() + " isn't shown");
        expect(odds(server, x - 5, x + 6) == 1, odds(server, x - 5, x + 6) + " plants stand out round " + x);
        return at;
    }

    private static void shots(ClientGameTestContext context, TestServerContext server, String name, BlockPos at, int[] distances)
    {
        for (int distance : distances)
        {
            aimFrom(context, server, at.getX() + 0.5 + distance * 0.4, CELL + distance * 0.45, at.getZ() + 0.5 - distance, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5);
            context.waitTicks(10);
            context.takeScreenshot("glebe-pressure-odd-" + name + "-" + distance);
        }
    }

    private static void jade(ClientGameTestContext context, TestServerContext server, String key, String value, String name)
    {
        JadeSeen.shown = null;
        JadeSeen.cellData = null;
        aimFrom(context, server, SMALL.getX() + 0.5, CELL, SMALL.getZ() - 1.5, SMALL.getX() + 0.5, CELL + 0.1, SMALL.getZ() + 0.5);
        context.waitFor(minecraft -> SMALL.equals(JadeSeen.shown) && JadeSeen.cellData != null && value.equals(JadeSeen.cellData.getStringOr(key, "")), 400);
        context.waitTicks(5);
        context.takeScreenshot(name);
    }

    /** Lays a plank floor round a spot, so a glebe keeps to its patch, and clears what stands over it. */
    private static void ground(ClientGameTestContext context, TestServerContext server, int x, int half)
    {
        tpFlying(server, x + 0.5, CELL + 6, -9.5);
        context.waitTicks(10);
        server.runCommand("fill " + (x - half) + " " + GROUND + " -7 " + (x + half) + " " + GROUND + " 7 oak_planks replace grass_block");
        server.runCommand("fill " + (x - half) + " " + (GROUND - 2) + " -7 " + (x + half) + " " + (GROUND - 1) + " 7 dirt");
    }

    private static void patch(TestServerContext server, int x, int half)
    {
        server.runCommand("fill " + (x - half) + " " + GROUND + " " + -half + " " + (x + half) + " " + GROUND + " " + half + " grass_block");
    }

    private static void plant(TestServerContext server, BlockPos at, Allele... alleles)
    {
        expect(server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            GlebeState.get(level).plant(level, Genome.pure(alleles), at, player(minecraft).getUUID());
            return GlebeState.get(level).glebe().cell(at.asLong()) != null;
        }), "nothing took at " + at.toShortString());
    }

    private static void sport(TestServerContext server, BlockPos at, Pressure pressure)
    {
        server.runCommand("execute positioned " + at.getX() + " " + at.getY() + " " + at.getZ() + " run voidheart glebe sport " + pressure.id());
        expect(server.computeOnServer(minecraft -> planting(minecraft, at) != null && planting(minecraft, at).shaped().contains(pressure)),
                "no sport of " + pressure + " sprang at " + at.toShortString());
    }

    private static void cut(TestServerContext server, BlockPos at)
    {
        server.runOnServer(minecraft ->
        {
            player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(GlebeContent.SICKLE));
            useOn(player(minecraft), at);
            expect(GlebeState.get(minecraft.overworld()).glebe().cell(at.asLong()) == null, "the sickle left the cell at " + at.toShortString());
        });
    }

    private static Glebe.@Nullable Planting planting(MinecraftServer minecraft, BlockPos at)
    {
        var glebe = GlebeState.get(minecraft.overworld()).glebe();
        var cell = glebe.cell(at.asLong());
        return cell == null ? null : glebe.planting(cell.planting());
    }

    private static Glebe.@Nullable Stage stage(TestServerContext server, BlockPos at)
    {
        return server.computeOnServer(minecraft ->
        {
            var cell = GlebeState.get(minecraft.overworld()).glebe().cell(at.asLong());
            return cell == null ? null : cell.stage();
        });
    }

    private static List<Pressure> pressures(MinecraftServer minecraft, BlockPos at)
    {
        return GlebeState.get(minecraft.overworld()).pressures(minecraft.overworld(), at);
    }

    private static List<Pressure> asked(TestServerContext server, BlockPos at)
    {
        return server.computeOnServer(minecraft ->
        {
            expect(planting(minecraft, at) != null, "nothing grows at " + at.toShortString() + " to ask anything of");
            return pressures(minecraft, at);
        });
    }

    /** Whether the block at a cell shows it as an odd plant, and the glebe holds it for one. */
    private static boolean oddBlock(TestServerContext server, BlockPos at)
    {
        return server.computeOnServer(minecraft ->
        {
            var state = minecraft.overworld().getBlockState(at);
            return state.getBlock() instanceof GlebeCellBlock && state.getValue(GlebeCellBlock.ODD) && GlebeState.get(minecraft.overworld()).glebe().odd(at.asLong());
        });
    }

    private static int odds(TestServerContext server, int fromX, int toX)
    {
        return server.computeOnServer(minecraft -> (int) BlockPos.betweenClosedStream(fromX, GROUND, -7, toX, CELL + 6, 7).filter(pos ->
        {
            var state = minecraft.overworld().getBlockState(pos);
            return state.getBlock() instanceof GlebeCellBlock && state.getValue(GlebeCellBlock.ODD);
        }).count());
    }
}
