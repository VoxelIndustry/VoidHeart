package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.Glebe;
import net.voxelindustry.voidheart.common.content.glebe.GlebeHewing;
import net.voxelindustry.voidheart.common.content.glebe.GlebeState;
import net.voxelindustry.voidheart.common.content.glebe.GlebeStudies;
import net.voxelindustry.voidheart.common.content.glebe.ScionItem;
import net.voxelindustry.voidheart.common.invasion.InvasionBalance;
import net.voxelindustry.voidheart.common.invasion.InvasionContent;
import net.voxelindustry.voidheart.common.invasion.keep.KeepBalance;
import net.voxelindustry.voidheart.common.invasion.keep.army.KeepSorties;
import net.voxelindustry.voidheart.common.invasion.keep.army.KeepTroop;
import net.voxelindustry.voidheart.common.invasion.keep.army.SortieOrders;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Set;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Invaders in a glebe: a gorger grazes a carpet down to sprouts and swells on it, a siege ram crushes only what it rolls over, a stalk to its top, a guard on
 * a sortie struck by a head hews it and the one beside it, then marches on, and one with no orders leaves the head that struck it be. No cell dies of it, and
 * the grazed carpet grows back. Captures each as glebe-invaders-*.png.
 */
public class GlebeInvadersClientTest implements FabricClientGameTest
{
    private static final int GROUND = FLAT_GROUND;
    private static final int CELL   = FLAT_FEET;
    private static final int GRAZED_HALF  = 2;
    private static final int CRUSHED_HALF = 4;

    private static final BlockPos GRAZED  = new BlockPos(-40, CELL, 0);
    private static final BlockPos CRUSHED = new BlockPos(-10, CELL, 0);
    private static final BlockPos TOWER   = new BlockPos(-4, CELL, 0);
    /** A head on the guard's way, and one beside it that the guard never passes near enough to be struck by. */
    private static final BlockPos STRIKER = new BlockPos(-20, CELL, 31);
    private static final BlockPos BESIDE  = new BlockPos(-20, CELL, 34);
    private static final BlockPos LEFT    = new BlockPos(-44, CELL, 32);
    /** A creeper's head that strikes a guard from further than it hews. */
    private static final BlockPos ASIDE   = new BlockPos(-20, CELL, 18);

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var saved = saveClient(context);
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            try
            {
                world.getConnection().waitForChunksRender();
                freezeTime(server, "noon");
                server.runCommand("difficulty normal");
                server.runCommand("gamemode creative @a");
                server.runCommand("gamerule spawn_mobs false");
                // A gorger goes for an animal before any plant
                server.runCommand("kill @e[type=!player]");
                tpFlying(server, -24, CELL + 14, 16);
                context.waitTicks(10);
                // Soil only where each strain is to grow, and round it bricks, which hold no glebe and which nothing grazes
                server.runCommand("fill -60 " + GROUND + " -14 14 " + GROUND + " 46 stone_bricks");
                soil(server, GRAZED, GRAZED_HALF, GRAZED_HALF);
                soil(server, CRUSHED, 1, CRUSHED_HALF);
                for (var pos : List.of(TOWER, STRIKER, BESIDE, LEFT))
                    soil(server, pos, 0, 0);
                context.waitTicks(5);
                for (var research : List.of(GlebeStudies.ROGATION, GlebeStudies.HUNGRY_GROUND, GlebeStudies.LAMMAS, GlebeStudies.CLIMBING_THINGS,
                        GlebeStudies.THORNS_AND_THISTLES))
                    server.runCommand("execute as @a run voidheart research grant " + research);
                context.waitTicks(5);
                plant(server, Allele.CARPET, Allele.RUNNER, Allele.NOTHING, GRAZED);
                plant(server, Allele.CARPET, Allele.RUNNER, Allele.NOTHING, CRUSHED);
                plant(server, Allele.STALK, Allele.RUNNER, Allele.NOTHING, TOWER);
                for (var pos : List.of(STRIKER, BESIDE, LEFT))
                    plant(server, Allele.CARPET, Allele.SESSILE, Allele.ARMED, pos);
                // A creeper holds to a wall
                server.runCommand("setblock " + ASIDE.getX() + " " + CELL + " " + (ASIDE.getZ() + 1) + " grass_block");
                server.runOnServer(minecraft -> GlebeState.get(minecraft.overworld()).plant(minecraft.overworld(),
                        Genome.pure(Allele.CREEPER, Allele.SESSILE, Allele.LIGHT, Allele.ARMED, Allele.THORNED, Allele.YIELDS, Allele.FIXED), ASIDE, player(minecraft).getUUID()));
                server.runCommand("voidheart glebe grow 1200");
                context.waitTicks(5);
                hideGui(context, true);

                grazed(context, server);
                crushed(context, server);
                hewn(context, server);
                walkedUpTo(context, server);
                left(context, server);
            }
            finally
            {
                hideGui(context, false);
                restoreClient(context, server, saved);
            }
        }
    }

    private static void grazed(ClientGameTestContext context, TestServerContext server)
    {
        int cells = (GRAZED_HALF * 2 + 1) * (GRAZED_HALF * 2 + 1);
        int stood = standing(server, GRAZED);
        expect(stood == cells, stood + " of the " + cells + " cells to graze stand");
        aimFrom(context, server, GRAZED.getX() - 3.5, CELL + 2.5, GRAZED.getZ() - 3.5, GRAZED.getX() + 0.5, CELL, GRAZED.getZ() + 0.5);
        server.runOnServer(minecraft -> spawn(minecraft, InvasionContent.GORGER, GRAZED.getX() + 0.5, CELL, GRAZED.getZ() + 0.5).setPersistenceRequired());
        waitFor(context, server, 2400, () -> "the gorger to graze six cells; " + standing(server, GRAZED) + " still stand, " + eater(server), minecraft ->
                standing(minecraft, GRAZED) <= cells - 6);
        context.waitTicks(3);
        context.takeScreenshot("glebe-invaders-gorger");
        server.runOnServer(minecraft ->
        {
            var gorger = first(minecraft, InvasionContent.GORGER);
            expect(gorger.mass() >= InvasionBalance.MASS_CROP * 6, "the gorger ate six cells and weighs " + gorger.mass());
            gorger.discard();
            expect(BlockPos.betweenClosedStream(GRAZED.offset(-GRAZED_HALF, 0, -GRAZED_HALF), GRAZED.offset(GRAZED_HALF, 0, GRAZED_HALF))
                    .allMatch(pos -> stage(minecraft, pos) != null), "a grazed cell died");
        });
        server.runCommand("voidheart glebe grow 40");
        context.waitTicks(3);
        expect(standing(server, GRAZED) == cells, "the grazed carpet didn't grow back");
    }

    private static void crushed(ClientGameTestContext context, TestServerContext server)
    {
        int height = height(server, TOWER);
        expect(height > 1, "the stalk to crush stands " + height + " high");
        aimFrom(context, server, CRUSHED.getX() - 3.5, CELL + 4, CRUSHED.getZ() - 5.5, CRUSHED.getX() + 2, CELL, CRUSHED.getZ() + 0.5);
        march(server, VoidHeartEntities.KEEP_SIEGE_RAM, CRUSHED.west(8), CRUSHED.east(18));
        waitFor(context, server, 900, () -> "the ram to roll past the carpet; " + where(server), minecraft -> troop(minecraft).getX() > CRUSHED.getX() + 2);
        context.takeScreenshot("glebe-invaders-ram");
        waitFor(context, server, 900, () -> "the ram to roll past the stalk; " + where(server), minecraft -> troop(minecraft).getX() > TOWER.getX() + 3);
        server.runOnServer(minecraft ->
        {
            troop(minecraft).discard();
            for (int x = -1; x <= 1; x++)
            {
                expect(stage(minecraft, CRUSHED.east(x)) == Glebe.Stage.SPROUT, "the ram left the cell at " + CRUSHED.east(x) + " " + stage(minecraft, CRUSHED.east(x)));
                for (int side : new int[] { -CRUSHED_HALF, CRUSHED_HALF })
                    expect(stage(minecraft, CRUSHED.offset(x, 0, side)) == Glebe.Stage.RIPE, "the ram crushed a cell it never rolled over");
            }
            for (int y = 0; y < height; y++)
                expect(stage(minecraft, TOWER.above(y)) == Glebe.Stage.SPROUT, "the ram left the stalk's cell " + y + " " + stage(minecraft, TOWER.above(y)));
        });
    }

    private static void hewn(ClientGameTestContext context, TestServerContext server)
    {
        expect(stage(server, STRIKER) == Glebe.Stage.RIPE && stage(server, BESIDE) == Glebe.Stage.RIPE, "the heads to hew aren't ripe");
        aimFrom(context, server, STRIKER.getX() - 4.5, CELL + 3, STRIKER.getZ() - 4.5, STRIKER.getX() + 0.5, CELL + 0.8, STRIKER.getZ() + 1);
        var from = STRIKER.west(8);
        march(server, VoidHeartEntities.FALLEN_GUARD, from, from.east(28));
        waitFor(context, server, 400, () -> "the guard to hew the head that struck it; " + where(server), minecraft -> stage(minecraft, STRIKER) == Glebe.Stage.SPROUT);
        context.takeScreenshot("glebe-invaders-guard");
        waitFor(context, server, 200, () -> "the guard to hew the head beside it; " + where(server), minecraft -> stage(minecraft, BESIDE) == Glebe.Stage.SPROUT);
        waitFor(context, server, 600, () -> "the guard to march on; " + where(server), minecraft -> troop(minecraft).getX() > STRIKER.getX() + 8);
        server.runOnServer(minecraft ->
        {
            var guard = troop(minecraft);
            expect(guard.getHealth() < guard.getMaxHealth(), "no head struck the guard");
            expect(guard.orders() != null && guard.orders().phase() == SortieOrders.Phase.OUT, "the guard forgot its orders");
            guard.discard();
        });
    }

    /** Struck from out of its reach, a guard turns off its way to the head; one a strain that isn't Armed took over is no head to it any more. */
    private static void walkedUpTo(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft -> expect(GlebeHewing.nearestHead(minecraft.overworld(), Vec3.atCenterOf(GRAZED), KeepBalance.HEW_RANGE, GRAZED, Set.of()) == null,
                "a cell of a strain that isn't Armed counts as a head for having struck"));
        expect(stage(server, ASIDE) == Glebe.Stage.RIPE, "the head to walk up to isn't ripe");
        var from = ASIDE.offset(-8, 0, -3);
        march(server, VoidHeartEntities.FALLEN_GUARD, from, from.east(28));
        waitFor(context, server, 400, () -> "the guard to walk up to the head that struck it and hew it; it stands at "
                        + server.computeOnServer(minecraft -> troop(minecraft).position()) + ", the head " + stage(server, ASIDE),
                minecraft -> stage(minecraft, ASIDE) == Glebe.Stage.SPROUT);
        server.runOnServer(minecraft -> troop(minecraft).discard());
    }

    private static void left(ClientGameTestContext context, TestServerContext server)
    {
        expect(stage(server, LEFT) == Glebe.Stage.RIPE, "the head to leave isn't ripe");
        server.runOnServer(minecraft ->
        {
            var guard = spawn(minecraft, VoidHeartEntities.FALLEN_GUARD, LEFT.getX() + 1.5, CELL, LEFT.getZ() + 0.5);
            guard.setPersistenceRequired();
            guard.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        });
        waitFor(context, server, 100, "the head to strike the guard with no orders", minecraft -> stage(minecraft, LEFT) != Glebe.Stage.RIPE);
        context.waitTicks(120);
        expect(stage(server, LEFT) == Glebe.Stage.GROWN, "the guard with no orders hewed the head that struck it, now " + stage(server, LEFT));
        server.runOnServer(minecraft -> troop(minecraft).discard());
    }

    private static void soil(TestServerContext server, BlockPos cell, int halfX, int halfZ)
    {
        server.runCommand("fill " + (cell.getX() - halfX) + " " + GROUND + " " + (cell.getZ() - halfZ) + " " + (cell.getX() + halfX) + " " + GROUND + " "
                + (cell.getZ() + halfZ) + " grass_block");
    }

    private static void plant(TestServerContext server, Allele habit, Allele spread, Allele yield, BlockPos cell)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            // Thorns would kill the gorger grazing among them
            var temper = yield == Allele.ARMED ? Allele.THORNED : Allele.INERT;
            player.setItemInHand(InteractionHand.MAIN_HAND, ScionItem.of(Genome.pure(habit, spread, Allele.LIGHT, yield, temper, Allele.YIELDS, Allele.FIXED)));
            useOn(player, cell.below());
            expect(stage(minecraft, cell) != null, "no " + habit + " took at " + cell);
        });
    }

    /** Sends a troop on a sortie of no keep's from one place to another, its keep's walls set far off. */
    private static void march(TestServerContext server, EntityType<? extends KeepTroop> type, BlockPos from, BlockPos to)
    {
        server.runOnServer(minecraft ->
        {
            var troop = spawn(minecraft, type, from.getX() + 0.5, CELL, from.getZ() + 0.5);
            troop.setPersistenceRequired();
            var stop = new int[] { to.getX(), to.getZ() };
            var home = new int[] { from.getX(), from.getZ() };
            troop.setOrders(SortieOrders.of(0, new BlockPos(4000, CELL, 4000), to, new KeepSorties.Plan(stop, home, List.<int[]>of(stop), List.<int[]>of(home)),
                    minecraft.overworld().getGameTime()));
        });
    }

    private static KeepTroop troop(MinecraftServer minecraft)
    {
        for (var entity : minecraft.overworld().getAllEntities())
        {
            if (entity instanceof KeepTroop troop && troop.isAlive())
                return troop;
        }
        throw new AssertionError("The troop is gone");
    }

    private static String eater(TestServerContext server)
    {
        return server.computeOnServer(minecraft ->
        {
            var gorger = first(minecraft, InvasionContent.GORGER);
            return "the gorger at " + gorger.position() + " weighs " + gorger.mass() + (gorger.getTarget() == null ? "" : " and hunts " + gorger.getTarget());
        });
    }

    private static String where(TestServerContext server)
    {
        return server.computeOnServer(minecraft -> "it stands at " + troop(minecraft).position() + ", the striker " + stage(minecraft, STRIKER)
                + " and the head beside it " + stage(minecraft, BESIDE));
    }

    private static Glebe.@Nullable Stage stage(MinecraftServer minecraft, BlockPos pos)
    {
        var cell = GlebeState.get(minecraft.overworld()).glebe().cell(pos.asLong());
        return cell == null ? null : cell.stage();
    }

    private static Glebe.@Nullable Stage stage(TestServerContext server, BlockPos pos)
    {
        return server.computeOnServer(minecraft -> stage(minecraft, pos));
    }

    private static int height(TestServerContext server, BlockPos foot)
    {
        return server.computeOnServer(minecraft ->
        {
            int height = 0;
            while (stage(minecraft, foot.above(height)) != null)
                height++;
            return height;
        });
    }

    /** How many cells past sprouting stand in the carpet to graze. */
    private static int standing(MinecraftServer minecraft, BlockPos middle)
    {
        return (int) BlockPos.betweenClosedStream(middle.offset(-GRAZED_HALF, 0, -GRAZED_HALF), middle.offset(GRAZED_HALF, 0, GRAZED_HALF))
                .map(pos -> stage(minecraft, pos)).filter(stage -> stage != null && stage != Glebe.Stage.SPROUT).count();
    }

    private static int standing(TestServerContext server, BlockPos middle)
    {
        return server.computeOnServer(minecraft -> standing(minecraft, middle));
    }
}
