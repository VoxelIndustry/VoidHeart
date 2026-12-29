package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.glebe.GlebeContent;
import net.voxelindustry.voidheart.common.invasion.InvasionContent;
import net.voxelindustry.voidheart.common.invasion.overgrowth.DaughterFlower;
import net.voxelindustry.voidheart.common.invasion.overgrowth.DaughterRules;
import net.voxelindustry.voidheart.common.invasion.overgrowth.GardenBudHead;
import net.voxelindustry.voidheart.common.invasion.overgrowth.OvergrowthReading;
import net.voxelindustry.voidheart.common.invasion.overgrowth.OvergrowthTruce;
import net.voxelindustry.voidheart.common.invasion.overgrowth.VerdureBlock;
import org.jspecify.annotations.Nullable;

import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A Monstrance at Eden throws a runner to open ground of its own finding, far off, and a daughter garden comes up where it roots, with nobody near either
 * end. One struck at its tip withers and ends the truce. A daughter grows Verdure and sends a Suitor, gives its mother every kind it takes, snaps shut on
 * whoever stands by it and doesn't step back, is there with what was done to it when the world is opened again, and is peeled by hand whorl by whorl, faster
 * with a sickle. Cut down it gives a seed and its Verdure falls, while its mother stands; closed, she takes hers with her.
 */
public class DaughterGardenClientTest implements FabricClientGameTest
{
    private static final int  G    = FLAT_FEET, FAR = 40;

    private static BlockPos mother, spot;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var saved = saveClient(context);
        TestWorldSave save;
        try (var world = context.worldBuilder().create())
        {
            save = world.getWorldSave();
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            try
            {
                freezeTime(server, "noon");
                server.runCommand("gamerule spawn_mobs false");
                server.runCommand("gamerule natural_health_regeneration false");
                server.runCommand("difficulty normal");
                server.runCommand("gamemode creative @a");
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                finds(context, server);
                struck(context, server);
                grows(context, server);
                snaps(context, server);
                peeled(context, server);
            }
            finally
            {
                server.runCommand("gamemode creative @a");
                restoreClient(context, server, saved);
            }
        }
        try (var world = save.open())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            try
            {
                cut(context, server);
                closed(context, server);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static void run(TestServerContext server, String command)
    {
        server.runCommand("execute as @a at @s run voidheart invasion overgrowth " + command);
    }

    private static List<? extends DaughterFlower> flowers(MinecraftServer minecraft)
    {
        return minecraft.overworld().getEntities(InvasionContent.DAUGHTER_FLOWER, any -> true);
    }

    private static @Nullable DaughterFlower flower(Minecraft minecraft)
    {
        for (var entity : minecraft.level.entitiesForRendering())
            if (entity instanceof DaughterFlower flower)
                return flower;
        return null;
    }

    private static List<? extends Entity> pieces(MinecraftServer minecraft)
    {
        return minecraft.overworld().getEntities(InvasionContent.RUNNER, any -> true);
    }

    private static int patches(MinecraftServer minecraft, BlockPos about, int within)
    {
        int patches = 0;
        for (var at : BlockPos.betweenClosed(about.offset(-within, -1, -within), about.offset(within, 3, within)))
            if (minecraft.overworld().getBlockState(at).getBlock() instanceof VerdureBlock)
                patches++;
        return patches;
    }

    private static void told(ClientGameTestContext context, String key)
    {
        String line = Component.translatable(key).getString();
        waitForClient(context, 100, "nobody is told " + key, minecraft -> overlay(minecraft).contains(line));
    }

    /** By itself, to ground nobody ever stood on. */
    private static void finds(ClientGameTestContext context, TestServerContext server)
    {
        tpFlying(server, 0.5, G, 0.5);
        context.waitTicks(10);
        run(server, "open");
        run(server, "monstrance stage choir");
        run(server, "monstrance at 100");
        run(server, "monstrance free");
        run(server, "runner due");
        context.waitTicks(60);
        server.runOnServer(minecraft -> expect(pieces(minecraft).isEmpty(), "one at the Choir throws a runner"));
        mother = server.computeOnServer(minecraft -> first(minecraft, InvasionContent.MONSTRANCE).blockPosition());
        run(server, "monstrance stage eden");
        waitFor(context, server, 600, "it throws none at Eden", minecraft -> !pieces(minecraft).isEmpty());
        told(context, "voidheart.overgrowth.runner.throws");
        run(server, "runner at 99");
        run(server, "runner free");
        // Neither end of the last of its way has anybody near but its mother's
        waitFor(context, server, 2000, "it never rooted", minecraft -> server(minecraft, "voidheart invasion overgrowth daughter where") > 0);
        run(server, "daughter go");
        waitFor(context, server, 400, "no flower stands where it rooted", minecraft -> !flowers(minecraft).isEmpty());
        server.runOnServer(minecraft ->
        {
            double away = Math.sqrt(flowers(minecraft).getFirst().blockPosition().distSqr(mother));
            expect(away >= 178 && away <= 256, "it rooted " + away + " blocks off");
        });
        waitForClient(context, 100, "its flower never swells", minecraft -> flower(minecraft) != null && flower(minecraft).swollen(1) > 0.2F);
        waitForClient(context, DaughterRules.SWELLS + 100, "its flower never opens for who is near", minecraft -> flower(minecraft) != null && flower(minecraft).open(1) >= 1);
        run(server, "daughter forget");
        tpFlying(server, mother.getX() + 4.5, G, mother.getZ() + 6.5);
        context.waitTicks(40);
    }

    private static int server(MinecraftServer minecraft, String command)
    {
        try
        {
            return minecraft.getCommands().getDispatcher().execute(command, minecraft.createCommandSourceStack().withSuppressedOutput());
        }
        catch (com.mojang.brigadier.exceptions.CommandSyntaxException exception)
        {
            throw new AssertionError(exception);
        }
    }

    private static void struck(ClientGameTestContext context, TestServerContext server)
    {
        run(server, "truce spare");
        server.runCommand("execute as @a at @s rotated -90 0 run voidheart invasion overgrowth runner throw " + FAR);
        run(server, "runner at 50");
        run(server, "runner free");
        waitFor(context, server, 60, "its tip can't be struck", minecraft -> tip(minecraft) != null);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var player = player(minecraft);
            expect(OvergrowthTruce.get(level).spares(player.getUUID()), "the player isn't spared to begin with");
            player.getInventory().clearContent();
        });
        // By hand once, for 1
        clickOn(context, server, minecraft -> tip(minecraft).getBoundingBox().getCenter(), new Vec3(0, 1.2, 2.4), 5, InputConstants.MOUSE_BUTTON_LEFT, "the runner's tip", entity -> entity instanceof GardenBudHead);
        server.runOnServer(minecraft ->
        {
            expect(!OvergrowthTruce.get(minecraft.overworld()).spares(player(minecraft).getUUID()), "striking a runner leaves the truce");
            tip(minecraft).hurtServer(minecraft.overworld(), minecraft.overworld().damageSources().playerAttack(player(minecraft)), 11);
        });
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            expect(tip(minecraft) != null, "it withers from less than it takes");
            tip(minecraft).hurtServer(minecraft.overworld(), minecraft.overworld().damageSources().playerAttack(player(minecraft)), 9);
        });
        waitFor(context, server, 160, "it never withers", minecraft -> pieces(minecraft).isEmpty());
    }

    private static GardenBudHead tip(MinecraftServer minecraft)
    {
        return minecraft.overworld().getEntities(InvasionContent.GARDEN_BUD_HEAD, head -> head.position().distanceTo(Vec3.atCenterOf(mother)) > 10).stream().findFirst().orElse(null);
    }

    private static void roots(ClientGameTestContext context, TestServerContext server)
    {
        tpFlying(server, mother.getX() + 0.5, G + 8, mother.getZ() + 3.5);
        server.runCommand("execute as @a at @s rotated -90 0 run voidheart invasion overgrowth daughter root " + FAR);
        waitFor(context, server, 60, "no daughter roots", minecraft -> !flowers(minecraft).isEmpty());
        spot = server.computeOnServer(minecraft -> flowers(minecraft).getFirst().blockPosition());
    }

    private static void grows(ClientGameTestContext context, TestServerContext server)
    {
        roots(context, server);
        told(context, "voidheart.overgrowth.daughter.roots");
        tpFlying(server, spot.getX() + 8.5, G + 2, spot.getZ() + 0.5);
        // It comes on as slowly as its mother's did
        run(server, "daughter away 10");
        waitFor(context, server, 1200, "no Verdure comes up round it", minecraft -> patches(minecraft, spot, 6) > 6);
        server.runOnServer(minecraft -> expect(!(minecraft.overworld().getBlockState(spot).getBlock() instanceof VerdureBlock), "its flower is grown over"));
        // Her wheel is full by now, so what she is given shows in her tally alone
        server.runOnServer(minecraft -> expect(!OvergrowthReading.of(minecraft.overworld(), mother).taken().contains("minecraft:goat"), "its mother has a goat already"));
        run(server, "daughter take minecraft:goat");
        server.runOnServer(minecraft -> expect(OvergrowthReading.of(minecraft.overworld(), mother).taken().contains("minecraft:goat"), "its mother isn't given what it takes"));
        waitForClient(context, 60, "what it takes makes it no petal", minecraft ->
        {
            for (var entity : minecraft.level.entitiesForRendering())
                if (entity instanceof DaughterFlower flower)
                    return flower.petals().stream().anyMatch(petal -> petal.kinds().contains("minecraft:goat"));
            return false;
        });
        server.runOnServer(minecraft -> spawn(minecraft, net.minecraft.world.entity.EntityTypes.RABBIT, spot.getX() + 5.5, G, spot.getZ() + 5.5).getAttribute(
                net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED).setBaseValue(0));
        waitFor(context, server, 2400, "it sends no Suitor", minecraft -> minecraft.overworld().getEntities(InvasionContent.SUITOR, suitor -> suitor.distanceToSqr(Vec3.atCenterOf(spot)) < 400).size() == 1);
        server.runCommand("kill @e[type=rabbit]");
        server.runCommand("kill @e[type=voidheart:suitor]");
    }

    private static void snaps(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft -> player(minecraft).setHealth(20));
        tpFlying(server, spot.getX() + 5.5, G, spot.getZ() + 0.5);
        server.runCommand("gamemode survival @a");
        context.waitTicks(130);
        server.runOnServer(minecraft -> expect(player(minecraft).getHealth() == 20, "it reaches five blocks out"));
        server.runCommand("tp @a " + (spot.getX() + 2.4) + " " + G + " " + (spot.getZ() + 0.5));
        waitFor(context, server, 160, "it doesn't snap shut on who stands by it", minecraft -> player(minecraft).getHealth() < 20);
        server.runOnServer(minecraft ->
        {
            float took = 20 - player(minecraft).getHealth();
            expect(took >= 6 && took <= 8, "it took " + took);
            player(minecraft).setHealth(20);
        });
        // Stepped away while its petals lie flat
        context.waitTicks(40);
        server.runCommand("tp @a " + (spot.getX() + 2.4) + " " + G + " " + (spot.getZ() + 0.5));
        waitForClient(context, 160, "its petals never lie flat before that", minecraft ->
        {
            for (var entity : minecraft.level.entitiesForRendering())
                if (entity instanceof DaughterFlower flower && flower.snap(0) < 8)
                    return true;
            return false;
        });
        server.runCommand("tp @a " + (spot.getX() + 5.5) + " " + G + " " + (spot.getZ() + 0.5));
        context.waitTicks(30);
        server.runOnServer(minecraft -> expect(player(minecraft).getHealth() == 20, "it strikes who stepped back in time"));
        server.runCommand("gamemode creative @a");
    }

    private static void strike(TestServerContext server, float amount)
    {
        server.runOnServer(minecraft -> flowers(minecraft).getFirst().hurtServer(minecraft.overworld(), minecraft.overworld().damageSources().playerAttack(player(minecraft)), amount));
    }

    private static void whorls(ClientGameTestContext context, TestServerContext server, int whorls, String what)
    {
        float wide = new float[] { 0.9F, 1.4F, 1.9F, 2.4F }[whorls];
        waitFor(context, server, 20, what, minecraft -> Math.abs(flowers(minecraft).getFirst().getBbWidth() - wide) < 0.05F);
    }

    private static void peeled(ClientGameTestContext context, TestServerContext server)
    {
        strike(server, 39);
        context.waitTicks(10);
        whorls(context, server, 3, "a whorl falls too soon");
        // The last of it by hand
        server.runOnServer(minecraft -> player(minecraft).getInventory().clearContent());
        clickOn(context, server, minecraft -> flowers(minecraft).getFirst().getBoundingBox().getCenter(), new Vec3(3, 1, 0), 10, InputConstants.MOUSE_BUTTON_LEFT, "the flower",
                entity -> entity instanceof DaughterFlower);
        tpFlying(server, spot.getX() + 5.5, G, spot.getZ() + 0.5);
        whorls(context, server, 2, "a whorl doesn't fall to 40");
        context.waitTicks(1180);
        whorls(context, server, 2, "it grows back before a minute is over");
        context.waitTicks(40);
        whorls(context, server, 3, "a whorl doesn't grow back in a minute");
        server.runOnServer(minecraft -> player(minecraft).getInventory().setSelectedItem(new ItemStack(GlebeContent.SICKLE)));
        strike(server, 20);
        whorls(context, server, 2, "a sickle doesn't count twice");
        strike(server, 20);
        whorls(context, server, 1, "nor on the next");
        server.runOnServer(minecraft -> minecraft.overworld().save(null, true, false));
    }

    private static void cut(ClientGameTestContext context, TestServerContext server)
    {
        waitFor(context, server, 200, "it is gone once the world is opened again", minecraft -> flowers(minecraft).size() == 1);
        whorls(context, server, 1, "it is whole again once the world is opened again");
        int before = server.computeOnServer(minecraft -> patches(minecraft, spot, 6));
        expect(before > 0, "its Verdure is gone once the world is opened again");
        server.runOnServer(minecraft -> player(minecraft).getInventory().clearContent());
        strike(server, 40);
        strike(server, 19);
        server.runOnServer(minecraft -> expect(player(minecraft).getInventory().countItem(GlebeContent.SCION) == 0, "it falls before its eye does"));
        strike(server, 1);
        told(context, "voidheart.overgrowth.daughter.falls");
        server.runOnServer(minecraft -> expect(player(minecraft).getInventory().countItem(GlebeContent.SCION) == 1, "who cut it has " + player(minecraft).getInventory().countItem(GlebeContent.SCION) + " seeds"));
        waitFor(context, server, 400, "its flower or its runner never goes", minecraft -> flowers(minecraft).isEmpty() && pieces(minecraft).isEmpty());
        waitFor(context, server, 1600, "its Verdure never falls", minecraft -> patches(minecraft, spot, 6) == 0);
        server.runOnServer(minecraft -> expect(server(minecraft, "voidheart invasion overgrowth monstrance where") > 0, "its mother fell with it"));
    }

    private static void closed(ClientGameTestContext context, TestServerContext server)
    {
        roots(context, server);
        tpFlying(server, spot.getX() + 8.5, G + 2, spot.getZ() + 0.5);
        run(server, "autumn");
        waitFor(context, server, 400, "a daughter outlives her", minecraft -> flowers(minecraft).isEmpty() && pieces(minecraft).isEmpty());
        server.runOnServer(minecraft -> expect(server(minecraft, "voidheart invasion overgrowth daughter where") == 0, "one is still kept"));
    }
}
