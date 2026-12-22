package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.voxelindustry.voidheart.client.glebe.GlebeStrikeRender;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.GlebeBalance;
import net.voxelindustry.voidheart.common.content.glebe.GlebePot;
import net.voxelindustry.voidheart.common.content.glebe.Locus;
import net.voxelindustry.voidheart.common.content.glebe.PottedCutting;

import java.util.List;
import java.util.UUID;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/** Pictures potted plants: every habit's rooting, ripe and wilted, then great ones, by day and at night, creepers hung on a wall and a ceiling, and their strikes. */
public class GlebePotLookClientTest implements FabricClientGameTest
{
    private static final int FEET = FLAT_FEET;
    private static final List<Allele> HABITS = List.of(Allele.CARPET, Allele.STALK, Allele.CREEPER, Allele.CANOPY, Allele.ROOT);

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var saved = saveClient(context);
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            try
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
                world.getConnection().waitForChunksRender();
                freezeTime(server, "noon");
                server.runCommand("difficulty normal");
                server.runCommand("gamemode creative @a");
                server.runCommand("gamerule spawn_mobs false");
                server.runCommand("kill @e[type=!player]");
                server.runCommand("fill -12 " + FLAT_GROUND + " -12 60 " + FLAT_GROUND + " 40 stone_bricks");
                hideGui(context, true);
                row(context, server, 0, false);
                row(context, server, 16, true);
                hung(context, server);
                strikes(context, server);
            }
            finally
            {
                hideGui(context, false);
                restoreClient(context, server, saved);
            }
        }
    }

    private static PottedCutting cutting(Allele habit, boolean great, int strikes)
    {
        return new PottedCutting(Genome.pure(habit, great ? Allele.SESSILE : Allele.RUNNER, feed(habit), Allele.ARMED, Allele.THORNED, Allele.YIELDS, Allele.FIXED), strikes, great);
    }

    /** Each habit in a feed of its own, to see their colours side by side. */
    private static Allele feed(Allele habit)
    {
        return Allele.of(Locus.FEED).get(HABITS.indexOf(habit));
    }

    /** Sets one down for an owner of its own, so none makes another wilt. */
    private static void set(TestServerContext server, BlockPos pos, Direction against, PottedCutting cutting)
    {
        server.runOnServer(minecraft -> GlebePot.set(minecraft.overworld(), pos, against, cutting, UUID.randomUUID()));
    }

    private static void row(ClientGameTestContext context, TestServerContext server, int z, boolean great)
    {
        String name = great ? "glebe-pot-look-great" : "glebe-pot-look";
        for (int i = 0; i < HABITS.size(); i++)
        {
            set(server, new BlockPos(i * 2, FEET, z), Direction.DOWN, cutting(HABITS.get(i), great, GlebeBalance.POT_STRIKES));
            set(server, new BlockPos(i * 2, FEET, z + 6), Direction.DOWN, cutting(HABITS.get(i), great, 0));
        }
        aimFrom(context, server, 4.5, FEET + 0.8, z - 3.2, 4.5, FEET + 0.6, z + 0.5, 10);
        context.takeScreenshot(name + "-rooting");
        context.waitTicks(GlebeBalance.POT_ROOT_TICKS);
        context.takeScreenshot(name + "-ripe");
        aimFrom(context, server, 1.5, FEET + 0.5, z - 1.3, 1.5, FEET + 0.7, z + 0.5, 10);
        context.takeScreenshot(name + "-near-left");
        aimFrom(context, server, 7.2, FEET + 0.5, z - 1.5, 7.2, FEET + 0.8, z + 0.5, 10);
        context.takeScreenshot(name + "-near-right");
        aimFrom(context, server, 4.5, FEET + 0.8, z + 2.8, 4.5, FEET + 0.6, z + 6.5, 10);
        context.takeScreenshot(name + "-wilted");
        freezeTime(server, "midnight");
        aimFrom(context, server, 4.5, FEET + 0.8, z - 3.2, 4.5, FEET + 0.6, z + 0.5, 10);
        context.takeScreenshot(name + "-night");
        freezeTime(server, "noon");
        server.runCommand("kill @e[type=!player]");
        context.waitTicks(10);
    }

    private static void hung(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("fill 30 " + FEET + " 0 37 " + (FEET + 3) + " 0 stone_bricks");
        server.runCommand("fill 30 " + (FEET + 3) + " -2 37 " + (FEET + 3) + " 0 stone_bricks");
        for (int i = 0; i < 3; i++)
        {
            var cutting = cutting(Allele.CREEPER, i == 1, i == 2 ? 0 : GlebeBalance.POT_STRIKES);
            set(server, new BlockPos(31 + i * 2, FEET + 1, -1), Direction.SOUTH, cutting);
            set(server, new BlockPos(32 + i * 2, FEET + 2, -2), Direction.UP, cutting);
        }
        context.waitTicks(GlebeBalance.POT_ROOT_TICKS);
        aimFrom(context, server, 31.5, FEET, -5.5, 33.8, FEET + 1.7, -1, 10);
        context.takeScreenshot("glebe-pot-look-hung");
        server.runCommand("kill @e[type=!player]");
        context.waitTicks(10);
    }

    /** Each habit's strike leaving its pot, on its way and as it lands. */
    private static void strikes(ClientGameTestContext context, TestServerContext server)
    {
        for (var habit : HABITS)
        {
            String name = "glebe-pot-look-strike-" + habit.name().toLowerCase(java.util.Locale.ROOT);
            var foot = new BlockPos(48, FEET, 4);
            double off = habit == Allele.STALK ? 5 : habit == Allele.ROOT || habit == Allele.CREEPER ? 2.6 : 1.4;
            set(server, foot, Direction.DOWN, cutting(habit, false, GlebeBalance.POT_STRIKES));
            aimFrom(context, server, foot.getX() + 0.5 + off / 2, FEET + 0.4, foot.getZ() - 3.4 - off / 4, foot.getX() + 0.5 + off / 2, FEET + 0.8, foot.getZ() + 0.5, 10);
            context.waitTicks(GlebeBalance.POT_ROOT_TICKS - 20);
            GlebeArmedLookClientTest.target(server, foot.getX() + 0.5 + off, FEET, foot.getZ() + 0.5, false);
            if (habit == Allele.ROOT)
            {
                context.waitTicks(35);
                context.takeScreenshot(name);
            }
            else
            {
                context.waitFor(minecraft -> GlebeStrikeRender.active() > 0);
                for (int moment : new int[] { 1, 3 })
                {
                    context.waitFor(minecraft -> GlebeStrikeRender.age(minecraft.level) >= moment || GlebeStrikeRender.active() == 0);
                    System.out.println(name + " pictured " + moment + " at " + context.computeOnClient(minecraft -> GlebeStrikeRender.age(minecraft.level)));
                    context.takeScreenshot(name + "-" + moment);
                }
            }
            server.runCommand("kill @e[type=!player]");
            context.waitTicks(habit == Allele.ROOT ? GlebeBalance.THICKET_TICKS : 45);
        }
    }
}
