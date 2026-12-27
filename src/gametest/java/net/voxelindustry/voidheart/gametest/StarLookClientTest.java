package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import net.voxelindustry.voidheart.common.content.essence.RelayNetwork;
import net.voxelindustry.voidheart.common.content.sin.Sin;
import net.voxelindustry.voidheart.common.content.star.Star;
import net.voxelindustry.voidheart.common.content.star.StarTrait;
import net.voxelindustry.voidheart.common.content.star.Stars;
import net.voxelindustry.voidheart.common.content.star.nursery.KindlingLanceTile;
import net.voxelindustry.voidheart.common.content.star.nursery.NurseryContent;
import net.voxelindustry.voidheart.common.content.star.nursery.NurseryLayout;
import net.voxelindustry.voidheart.common.content.star.nursery.NurserySluiceTile;

import java.util.function.Consumer;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Captures a star in its nursery's mouth for review: its seed as it kindles, the beam forming and faltering, and its ignition; then an even star from its rim, from over it, from a way off and at night, then stars far out each
 * way and a few bred out in several, one fed by its sluices, and a flare. Checks that its lance tells its clients what it looks like.
 */
public class StarLookClientTest implements FabricClientGameTest
{
    private static final BlockPos LANCE = new BlockPos(0, FLAT_GROUND + NurseryLayout.HEIGHT, 0);
    /** Long enough for a change to be told and shown. */
    private static final int      SETTLE = 170;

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
                server.runCommand("gamemode creative @a");
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                hideGui(context, true);
                raise(context, server);

                kindling(context, server);

                breed(context, server, star -> star.setSize(1));
                rim(context, server, "even-rim");
                over(context, server, "even-over");
                aimFrom(context, server, 6.5, FLAT_FEET, 8.5, 0.5, FLAT_FEET - 1, 0.5, 5);
                context.takeScreenshot("star-even-away");
                sweep(context, server, "star-even-sweep-");
                freezeTime(server, "midnight");
                rim(context, server, "even-night");
                freezeTime(server, "noon");

                for (var trait : StarTrait.values())
                {
                    for (int way : new int[] { 1, -1 })
                    {
                        breed(context, server, star -> star.setTrait(trait, way));
                        rim(context, server, trait.word(way));
                    }
                }
                breed(context, server, star ->
                {
                    star.setSize(2);
                    star.setTrait(StarTrait.HEAT, 1);
                    star.setTrait(StarTrait.WEIGHT, 1);
                    star.setTrait(StarTrait.VOICE, -1);
                });
                rim(context, server, "hot-dense-serene");
                breed(context, server, star ->
                {
                    star.setSize(2);
                    star.setTrait(StarTrait.HEAT, -1);
                    star.setTrait(StarTrait.WEIGHT, -1);
                    star.setTrait(StarTrait.VOICE, 1);
                });
                rim(context, server, "cold-swollen-raging");
                breed(context, server, star ->
                {
                    star.feedSin(Sin.PRIDE, 64);
                    star.feedSin(Sin.WRATH, 24);
                });
                rim(context, server, "sins");
                var stains = context.computeOnClient(minecraft -> minecraft.level.getBlockEntity(LANCE) instanceof KindlingLanceTile lance && lance.look() != null ? lance.look().stains().size() : -1);
                expect(stains == 2, "The client should be told of both sins, not " + stains);
                breed(context, server, star -> star.restore(-star.fullBrilliance(), Long.MAX_VALUE / 4));
                rim(context, server, "spent");

                feeding(context, server);

                flare(context, server);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static void kindling(ClientGameTestContext context, TestServerContext server)
    {
        rim(context, server, "empty");
        server.runOnServer(minecraft -> Stars.get(minecraft).seed(player(minecraft).getUUID()));
        for (int percent : new int[] { 0, 30, 60, 95 })
        {
            // Cooling fast, so it is set again just before it is shown
            for (int time = 0; time < 12; time++)
            {
                kindle(server, percent);
                context.waitTicks(10);
            }
            aimFrom(context, server, 1.6, FLAT_FEET, 2.7, 0.5, FLAT_FEET - 1.9, 0.5, 2);
            context.takeScreenshot("star-seed-" + percent);
        }

        kindle(server, 50);
        aside(context, server);
        server.runOnServer(minecraft -> lance(minecraft).setFree(true));
        moments(context, "beam-forms", 8, 14, 20, 50);
        rim(context, server, "beam-in");
        kindle(server, 97);
        context.waitTicks(60);
        aside(context, server);
        context.takeScreenshot("star-beam-late");
        server.runOnServer(minecraft -> lance(minecraft).setFree(false));
        moments(context, "beam-falters", 3, 4, 9, 13, 18);

        server.runOnServer(minecraft -> lance(minecraft).setFree(true));
        kindle(server, 99);
        context.waitTicks(80);
        kindle(server, 100);
        moments(context, "ignites", 6, 14, 22, 30, 38, 46, 50, 56, 66, 84);
        server.runOnServer(minecraft -> lance(minecraft).setFree(false));
    }

    /** Stepped round it with everything held still, for what shifts and what flickers. */
    private static void sweep(ClientGameTestContext context, TestServerContext server, String name)
    {
        server.runCommand("tick freeze");
        try
        {
            for (int step = 0; step < 4; step++)
            {
                aimFrom(context, server, 2.9 - step * 0.25, FLAT_FEET + 0.6, 3.6, 0.5, FLAT_FEET - 2, 0.5, 2);
                context.takeScreenshot(name + step);
            }
        }
        finally
        {
            server.runCommand("tick unfreeze");
        }
    }

    /** Four sluices pouring at once, slowly enough that it doesn't tremble, then none. */
    private static void feeding(ClientGameTestContext context, TestServerContext server)
    {
        breed(context, server, star ->
        {
        });
        EssenceType[] all = { EssenceRegistry.FIERY, EssenceRegistry.VOID, EssenceRegistry.SUFFERING, EssenceRegistry.CONTRAVOID };
        aimFrom(context, server, 3, FLAT_FEET + 0.2, 3.9, 0.5, FLAT_FEET - 1.6, 0.5, 4);
        for (int tick = 1; tick <= 60; tick++)
        {
            pour(context, server, all);
            if (tick == 8 || tick == 14 || tick == 21 || tick == 60)
                context.takeScreenshot("star-feeds-" + (tick < 10 ? "0" : "") + tick);
        }
        expect(poured(context) == all.length, "The client should be told of all four sluices, not " + poured(context));
        sweep(context, server, "star-feeds-sweep-");
        aimFrom(context, server, 0.6, FLAT_FEET + 1.2, 1.5, 0.5, FLAT_FEET - 2, 0.5, 4);
        for (int tick = 0; tick < 5; tick++)
            pour(context, server, all);
        context.takeScreenshot("star-feeds-over");
        aside(context, server);
        pour(context, server, all);
        context.takeScreenshot("star-feeds-aside");
        aimFrom(context, server, 3, FLAT_FEET + 0.2, 3.9, 0.5, FLAT_FEET - 1.6, 0.5, 4);
        int left = 0;
        while (poured(context) > 0 && left++ < 60)
            context.waitTick();
        expect(poured(context) == 0, "Fed nothing more, none should be shown pouring");
        moments(context, "feeds-no-more", 4, 9, 16);

        EssenceType[] calm = { EssenceRegistry.STILLNESS, EssenceRegistry.OFFERING, EssenceRegistry.EMPTY, EssenceRegistry.EMPTY };
        for (int way : new int[] { 1, -1 })
        {
            breed(context, server, star ->
            {
                star.setSize(way > 0 ? 0 : 2);
                star.setTrait(StarTrait.WEIGHT, way);
            });
            for (int tick = 0; tick < 40; tick++)
                pour(context, server, calm);
            context.takeScreenshot("star-feeds-" + StarTrait.WEIGHT.word(way));
        }
        context.waitTicks(50);
        widths(context, server);
    }

    /** One sluice poured into as relays do, a trickle, then more, up to all it passes, then a trickle again. */
    private static void widths(ClientGameTestContext context, TestServerContext server)
    {
        breed(context, server, star ->
        {
        });
        // Suffering and Offering from corners across from one another
        EssenceType[] two = { EssenceRegistry.SUFFERING, EssenceRegistry.EMPTY, EssenceRegistry.OFFERING, EssenceRegistry.EMPTY };
        int[] routes = { 30, 62, 125, 250, 30 };
        int[] shown = { 1, 2, 3, 4, 1 };
        aimFrom(context, server, 3, FLAT_FEET + 0.2, 3.9, 0.5, FLAT_FEET - 1.6, 0.5, 4);
        for (int step = 0; step < routes.length; step++)
        {
            for (int route = 0; route < 9; route++)
            {
                pour(context, server, two, routes[step]);
                for (int tick = 1; tick < RelayNetwork.ROUTE_INTERVAL_TICKS; tick++)
                {
                    context.waitTick();
                    if (step == 3 && route < 5 && tick % 5 == 0)
                        context.takeScreenshot("star-width-swells-" + route + tick);
                }
            }
            int width = context.computeOnClient(minecraft -> ((KindlingLanceTile) minecraft.level.getBlockEntity(LANCE)).pouringWidth(0));
            expect(width == shown[step], "Poured " + routes[step] + " a route it should run " + shown[step] + " wide, not " + width);
            context.takeScreenshot("star-width-" + step + "-" + routes[step]);
        }
        context.waitTicks(50);
    }

    private static void pour(ClientGameTestContext context, TestServerContext server, EssenceType[] each)
    {
        pour(context, server, each, 8);
    }

    private static void pour(ClientGameTestContext context, TestServerContext server, EssenceType[] each, int amount)
    {
        server.runOnServer(minecraft ->
        {
            for (var placed : NurseryLayout.parts())
            {
                var at = placed.offset();
                var type = placed.part().kind() == NurseryLayout.Kind.SLUICE ? each[NurseryLayout.corner(at.getX(), at.getZ())] : EssenceRegistry.EMPTY;
                if (type != EssenceRegistry.EMPTY)
                    ((NurserySluiceTile) minecraft.overworld().getBlockEntity(LANCE.offset(at))).receive(type, amount);
            }
        });
        context.waitTick();
    }

    /** How many sluices the client shows pouring. */
    private static int poured(ClientGameTestContext context)
    {
        return context.computeOnClient(minecraft ->
        {
            int poured = 0;
            for (int corner = 0; corner < NurseryLayout.CORNERS; corner++)
            {
                if (minecraft.level.getBlockEntity(LANCE) instanceof KindlingLanceTile lance && lance.pouring(corner) != EssenceRegistry.EMPTY)
                    poured++;
            }
            return poured;
        });
    }

    private static void flare(ClientGameTestContext context, TestServerContext server)
    {
        breed(context, server, star ->
        {
        });
        aside(context, server);
        server.runOnServer(minecraft -> lance(minecraft).flare(minecraft.overworld()));
        moments(context, "flares", 4, 9, 14, 19, 25, 32, 40, 50);
    }

    /** Captures what goes on this many ticks after it began. */
    private static void moments(ClientGameTestContext context, String name, int... ticks)
    {
        int passed = 0;
        for (int tick : ticks)
        {
            context.waitTicks(tick - passed);
            passed = tick;
            context.takeScreenshot("star-" + name + "-" + (tick < 10 ? "0" : "") + tick);
        }
    }

    private static KindlingLanceTile lance(MinecraftServer minecraft)
    {
        return (KindlingLanceTile) minecraft.overworld().getBlockEntity(LANCE);
    }

    private static void kindle(TestServerContext server, int percent)
    {
        server.runOnServer(minecraft ->
        {
            Stars.get(minecraft).of(player(minecraft).getUUID()).kindleTo(percent / 100.0, Stars.now(minecraft));
            Stars.get(minecraft).setDirty();
        });
    }

    /** The whole nursery, and down into its mouth. */
    private static void aside(ClientGameTestContext context, TestServerContext server)
    {
        aimFrom(context, server, 4.8, FLAT_FEET + 2, 6.2, 0.5, FLAT_FEET + 0.8, 0.5, 4);
    }

    private static void raise(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            knowledge(minecraft).grant(id("per_aspera"));
            for (int spot = 1; spot <= NurseryLayout.MOUTHS; spot++)
                level.removeBlock(LANCE.offset(NurseryLayout.mouth(spot)), false);
            for (var placed : NurseryLayout.parts())
                level.setBlockAndUpdate(LANCE.offset(placed.offset()), NurseryContent.block(placed.part().kind()).defaultBlockState());
            level.setBlockAndUpdate(LANCE, NurseryContent.KINDLING_LANCE.defaultBlockState());
            ((KindlingLanceTile) level.getBlockEntity(LANCE)).setStarOwner(player(minecraft).getUUID());
        });
        context.waitTicks(20);
    }

    /** Shows a star fresh from its kindling, made into what is wanted. */
    private static void breed(ClientGameTestContext context, TestServerContext server, Consumer<Star> into)
    {
        server.runOnServer(minecraft ->
        {
            var stars = Stars.get(minecraft);
            var owner = player(minecraft).getUUID();
            stars.forget(owner);
            stars.seed(owner);
            var star = stars.of(owner);
            star.kindleTo(1, Stars.now(minecraft));
            into.accept(star);
            // What makes it bigger leaves it dimmer in review
            if (star.brilliance(Stars.now(minecraft)) > 0)
                star.restore(star.fullBrilliance(), Stars.now(minecraft));
            stars.setDirty();
        });
        context.waitTicks(SETTLE);
    }

    private static void rim(ClientGameTestContext context, TestServerContext server, String name)
    {
        aimFrom(context, server, 3, FLAT_FEET + 0.2, 3.9, 0.5, FLAT_FEET - 1.6, 0.5, 4);
        context.takeScreenshot("star-" + name);
    }

    private static void over(ClientGameTestContext context, TestServerContext server, String name)
    {
        aimFrom(context, server, 0.6, FLAT_FEET + 1.2, 1.5, 0.5, FLAT_FEET - 2, 0.5, 4);
        context.takeScreenshot("star-" + name);
    }
}
