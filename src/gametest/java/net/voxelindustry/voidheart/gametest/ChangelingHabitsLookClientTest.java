package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.invasion.overgrowth.ChangelingGraft;
import net.voxelindustry.voidheart.common.invasion.overgrowth.ChangelingGraft.Mood;
import net.voxelindustry.voidheart.common.invasion.overgrowth.OvergrowthCommands;

import java.util.List;
import java.util.Locale;

import static net.voxelindustry.voidheart.gametest.ChangelingLookClientTest.*;
import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/** How a strain of each habit looks on a cow and a zombie, from around and at the moments of its motion, and all of them on the other hosts. */
public class ChangelingHabitsLookClientTest implements FabricClientGameTest
{
    private static final int    CLOSE_FOV   = 45;
    private static final int    NARROW_FOV  = 30;
    private static final double Z           = 0.5;
    private static final int    APART       = 5;

    private static final List<Allele> BEARING = List.of(Allele.CARPET, Allele.CREEPER, Allele.STALK, Allele.ROOT, Allele.CANOPY);
    private static final List<Allele> YIELDS  = List.of(Allele.GLOW, Allele.FRUIT, Allele.SAP, Allele.ESSENCE, Allele.SHADE, Allele.SPORES, Allele.ARMED);

    private static final List<Allele> HABITS = List.of(Allele.CARPET, Allele.CREEPER, Allele.ROOT, Allele.CANOPY);
    private static final List<Allele> TEMPERS = List.of(Allele.THORNED, Allele.SNARING, Allele.SOPORIFIC, Allele.HUNGRY);

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var saved = saveClient(context);
        int fov = context.computeOnClient(minecraft -> minecraft.options.fov().get());
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            try
            {
                freezeTime(server, "noon");
                server.runCommand("gamerule spawn_mobs false");
                server.runCommand("gamemode creative @a");
                clearArea(server, 0);
                context.waitTicks(20);
                context.runOnClient(minecraft ->
                {
                    minecraft.options.setCameraType(CameraType.FIRST_PERSON);
                    minecraft.options.fov().set(CLOSE_FOV);
                });
                hideGui(context, true);

                row(context, server, EntityTypes.COW, 1);
                each(context, server, "cow", 1.4, 4.2);
                moments(context, server, "cow");
                server.runCommand("tick unfreeze");

                cleared(context, server);
                row(context, server, EntityTypes.ZOMBIE, 2);
                each(context, server, "zombie", 1.8, 4.6);
                moments(context, server, "zombie");
                server.runCommand("tick unfreeze");

                for (var type : List.of(EntityTypes.SHEEP, EntityTypes.PIG, EntityTypes.VILLAGER))
                {
                    cleared(context, server);
                    row(context, server, type, 5);
                    var name = EntityType.getKey(type).getPath();
                    line(context, server, name);
                    server.runCommand("tick unfreeze");
                }

                yields(context, server);
            }
            finally
            {
                context.runOnClient(minecraft -> minecraft.options.fov().set(fov));
                restoreClient(context, server, saved);
            }
        }
    }

    /** What each strain may yield, hung from every habit, on a cow and a zombie, then a few at the moments they swing and at night. */
    private static void yields(ClientGameTestContext context, TestServerContext server)
    {
        for (var type : List.of(EntityTypes.COW, EntityTypes.ZOMBIE))
        {
            cleared(context, server);
            for (int i = 0; i < BEARING.size(); i++)
                host(server, type, OvergrowthCommands.strain(BEARING.get(i), Allele.INERT), (i - 2) * 3.6, 11 + i, false, null);
            context.waitTicks(10);
            server.runCommand("tick freeze");
            var host = EntityType.getKey(type).getPath();
            for (var yield : YIELDS)
            {
                bear(context, server, yield);
                line(context, server, host + "-" + yield.name().toLowerCase(Locale.ROOT));
                lineBehind(context, server, host + "-" + yield.name().toLowerCase(Locale.ROOT) + "-back");
            }
            // A different one close on each habit, no habit bearing the same on both hosts
            for (int i = 0; i < BEARING.size(); i++)
            {
                var yield = YIELDS.get((i + (type == EntityTypes.COW ? 0 : 3)) % YIELDS.size());
                bear(context, server, yield);
                double x = (i - 2) * 3.6, y = FLAT_FEET + (type == EntityTypes.COW ? 1.8 : 2.1);
                aimFrom(context, server, x + 1.7, y - 1.4, Z + 2, x, y, Z);
                context.takeScreenshot("changeling-habits-" + host + "-close-" + BEARING.get(i).name().toLowerCase(Locale.ROOT));
                aimFrom(context, server, x + 1.7, y - 1.2, Z - 2.2, x, y, Z);
                context.takeScreenshot("changeling-habits-" + host + "-close-" + BEARING.get(i).name().toLowerCase(Locale.ROOT) + "-back");
            }
            bear(context, server, Allele.GLOW);
            server.runCommand("time set midnight");
            context.waitTicks(5);
            line(context, server, host + "-glow-night");
            server.runCommand("time set noon");
            bear(context, server, Allele.FRUIT);
            hold(context, server, Mood.ROUSED, Mood.WALKING, 2);
            line(context, server, host + "-fruit-strike");
            hold(context, server, Mood.WALKING, Mood.KNEELING, 40);
            line(context, server, host + "-fruit-kneeling");
            hold(context, server, Mood.KNEELING, Mood.CUT, 24);
            line(context, server, host + "-fruit-cut");
            server.runCommand("tick unfreeze");
        }
    }

    private static void bear(ClientGameTestContext context, TestServerContext server, Allele yield)
    {
        server.runOnServer(minecraft ->
        {
            for (var mob : player(minecraft).level().getEntitiesOfClass(Mob.class, new AABB(-20, FLAT_FEET - 2, -20, 20, FLAT_FEET + 5, 20)))
            {
                var graft = mob.getAttached(ChangelingGraft.GRAFT);
                if (graft != null)
                    mob.setAttached(ChangelingGraft.GRAFT, new ChangelingGraft(graft.strain().bent(yield), graft.seed(), Mood.WALKING, Mood.WALKING, 0));
            }
        });
        told(context, server, graft -> graft.strain().expressed(yield.locus) == yield && graft.mood() == Mood.WALKING);
    }

    /** One of each habit side by side, each of a temper of its own, held still. */
    private static void row(ClientGameTestContext context, TestServerContext server, EntityType<? extends Mob> type, int seed)
    {
        for (int i = 0; i < HABITS.size(); i++)
            host(server, type, OvergrowthCommands.strain(HABITS.get(i), TEMPERS.get(i)), at(i), seed + i, false, null);
        context.waitTicks(10);
        server.runCommand("tick freeze");
        context.waitTicks(5);
    }

    private static double at(int habit)
    {
        return (habit - 1.5) * APART;
    }

    private static void each(ClientGameTestContext context, TestServerContext server, String host, double height, double reach)
    {
        for (int i = 0; i < HABITS.size(); i++)
            around(context, server, host + "-" + HABITS.get(i).name().toLowerCase(Locale.ROOT), at(i), height, reach);
    }

    private static void moments(ClientGameTestContext context, TestServerContext server, String host)
    {
        line(context, server, host);
        hold(context, server, Mood.WALKING, Mood.ROUSED, 10);
        line(context, server, host + "-roused");
        hold(context, server, Mood.ROUSED, Mood.WALKING, 2);
        line(context, server, host + "-strike");
        hold(context, server, Mood.WALKING, Mood.KNEELING, 40);
        line(context, server, host + "-kneeling");
        for (int ticks : new int[] { 14, 24, 32 })
        {
            hold(context, server, Mood.KNEELING, Mood.CUT, ticks);
            line(context, server, host + "-cut-" + ticks);
        }
    }

    /** All of them at once, from behind and to one side. */
    private static void lineBehind(ClientGameTestContext context, TestServerContext server, String name)
    {
        context.runOnClient(minecraft -> minecraft.options.fov().set(NARROW_FOV));
        aimFrom(context, server, 4, FLAT_FEET + 1.4, Z - 13, 1.5, FLAT_FEET + 1.4, Z);
        context.takeScreenshot(TestScreenshotOptions.of("changeling-habits-" + name).withSize(1500, 420));
        context.runOnClient(minecraft -> minecraft.options.fov().set(CLOSE_FOV));
    }

    /** All of them at once, from ahead and to one side. */
    private static void line(ClientGameTestContext context, TestServerContext server, String name)
    {
        context.runOnClient(minecraft -> minecraft.options.fov().set(NARROW_FOV));
        aimFrom(context, server, 2, FLAT_FEET + 0.2, Z + 11, 0, FLAT_FEET + 1.5, Z);
        context.takeScreenshot(TestScreenshotOptions.of("changeling-habits-" + name).withSize(1500, 420));
        context.runOnClient(minecraft -> minecraft.options.fov().set(CLOSE_FOV));
    }
}
