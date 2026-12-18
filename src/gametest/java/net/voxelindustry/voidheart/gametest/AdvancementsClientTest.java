package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.voxelindustry.voidheart.common.advancement.Milestone;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import net.voxelindustry.voidheart.common.content.crystal.CrystalHabit;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;
import net.minecraft.world.item.ItemStack;

import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;
import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * VoidHeart's advancements load as three tabs, each with a translated title and description, and the three ways the mod grants them work: picking an
 * item up, a milestone reached in play, and standing in one of the mod's biomes.
 */
public class AdvancementsClientTest implements FabricClientGameTest
{
    private static final List<String> TABS     = List.of("root", "beyond", "artifices");
    private static final int          EXPECTED = 63;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamemode creative @a");
            // All tests share one client, so the camera goes back as it was, whether this passes or not
            var saved = context.computeOnClient(minecraft -> new ClientSettings(minecraft.options.getCameraType(), minecraft.gui.hud.isHidden()));
            try
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                context.waitTicks(10);
                scene(context, server);
            } finally
            {
                context.runOnClient(minecraft -> minecraft.gui.setScreen(null));
                restoreClient(context, server, saved);
            }
        }
    }

    private static void scene(ClientGameTestContext context, TestServerContext server)
    {
        int loaded = server.computeOnServer(minecraft -> (int) minecraft.getAdvancements().getAllAdvancements().stream()
                .filter(holder -> holder.id().getNamespace().equals(MODID) && !holder.id().getPath().startsWith("recipes/"))
                .count());
        expect(loaded == EXPECTED, "VoidHeart should load " + EXPECTED + " advancements, loaded " + loaded);
        for (var tab : TABS)
            expect(server.computeOnServer(minecraft -> minecraft.getAdvancements().get(id(tab)) != null && minecraft.getAdvancements().get(id(tab)).value().parent().isEmpty()),
                    tab + " should load as the root of a tab");
        expect(server.computeOnServer(minecraft -> minecraft.getAdvancements().get(id("temple_found")).value().display().orElseThrow().hidden()),
                "The temple should stay hidden until found");

        expect(!done(server, "wraith_veil") && !done(server, "artifices"), "A fresh player should not hold the Wraith Veil advancements");
        server.runCommand("give @a " + MODID + ":wraith_veil");
        waitFor(context, server, 40, "Picking up a Wraith Veil should grant its advancement and open the Artifices tab",
                minecraft -> done(minecraft, "wraith_veil") && done(minecraft, "artifices"));

        expect(!done(server, "reckoning"), "Reckoning should start undone");
        server.runOnServer(minecraft -> Milestone.RECKONING.reach(player(minecraft)));
        waitFor(context, server, 20, "Reaching the Reckoning milestone should grant its advancement", minecraft -> done(minecraft, "reckoning"));
        expect(!done(server, "section_restored"), "One milestone should not grant another");

        expect(!done(server, "underway"), "The Underway should start unvisited");
        // The Underway's biome blurs up onto the Daedalus floor, so the biome alone is not the Underway: neither in the overworld nor in the maze above
        // The superflat floor sits at the world's bottom, so the box starts there rather than below the feet
        server.runCommand("execute as @a at @s run fillbiome ~-8 -64 ~-8 ~8 ~8 ~8 " + MODID + ":underway");
        waitFor(context, server, 40, "The player should stand in the Underway's biome in the overworld", AdvancementsClientTest::inUnderwayBiome);
        context.waitTicks(60);
        expect(!done(server, "underway"), "The Underway's biome in the overworld should not count as the Underway");
        server.runCommand("execute as @a run voidheart daedalus enter");
        waitFor(context, server, 200, "The player should reach the Daedalus",
                minecraft -> player(minecraft).level().dimension() == VoidDaedalus.WORLD_KEY && player(minecraft).getY() >= 0
                             && player(minecraft).level().hasChunksAt(player(minecraft).blockPosition().offset(-8, 0, -8), player(minecraft).blockPosition().offset(8, 0, 8)));
        server.runCommand("execute as @a at @s run fillbiome ~-8 ~-8 ~-8 ~8 ~8 ~8 " + MODID + ":underway");
        waitFor(context, server, 40, "The player should stand in the Underway's biome on the Daedalus floor", AdvancementsClientTest::inUnderwayBiome);
        context.waitTicks(60);
        expect(!done(server, "underway"), "Standing on the Daedalus floor over the Underway's biome should not count as the Underway");

        server.runCommand("execute as @a run voidheart underway enter");
        waitFor(context, server, 200, () -> "Entering the Underway should grant its advancement, the player stands in "
                        + server.computeOnServer(minecraft -> player(minecraft).level().getBiome(player(minecraft).blockPosition()).getRegisteredName()),
                minecraft -> done(minecraft, "underway"));
        expect(!done(server, "atelier"), "Standing in the Underway should not count as the Atelier");

        // A cradle that finished while its owner was away still counts once they hold what it grew
        expect(!done(server, "crystal_habit"), "No crystal habit should start earned");
        server.runOnServer(minecraft ->
        {
            var shard = new ItemStack(VoidHeartItems.AZURIUM_SHARD);
            shard.set(VoidHeartDataComponents.CRYSTAL_HABIT, CrystalHabit.CLEAR);
            player(minecraft).getInventory().add(shard);
        });
        waitFor(context, server, 80, "Holding a crystal with a grown habit should catch the advancement up", minecraft -> done(minecraft, "crystal_habit"));

        for (var tab : TABS)
            server.runCommand("advancement grant @a from " + MODID + ":" + tab);
        waitFor(context, server, 40, "Granting every tab should complete its deepest advancements",
                minecraft -> done(minecraft, "superfluid") && done(minecraft, "atelier_diary") && done(minecraft, "warp_blight"));

        context.waitFor(minecraft -> minecraft.player.connection.getAdvancements().get(id("warp_blight")) != null, 100);
        context.runOnClient(minecraft ->
        {
            var advancements = minecraft.player.connection.getAdvancements();
            for (var holder : advancements.tree().nodes())
            {
                if (!holder.holder().id().getNamespace().equals(MODID) || holder.holder().value().display().isEmpty())
                    continue;
                var display = holder.holder().value().display().get();
                for (var text : List.of(display.title(), display.description()))
                    if (text.getContents() instanceof TranslatableContents translatable && !Language.getInstance().has(translatable.getKey()))
                        throw new AssertionError("Missing translation " + translatable.getKey());
            }
        });

        for (var tab : TABS)
        {
            context.runOnClient(minecraft ->
            {
                var advancements = minecraft.player.connection.getAdvancements();
                minecraft.gui.setScreen(new AdvancementsScreen(advancements));
                advancements.setSelectedTab(advancements.get(id(tab)), false);
            });
            context.waitTicks(10);
            context.takeScreenshot("advancements-tab-" + tab);
        }
    }

    private static boolean inUnderwayBiome(MinecraftServer minecraft)
    {
        return player(minecraft).level().getBiome(player(minecraft).blockPosition()).unwrapKey()
                .map(key -> key.identifier().equals(Identifier.fromNamespaceAndPath(MODID, "underway")))
                .orElse(false);
    }

    private static boolean done(TestServerContext server, String advancement)
    {
        return server.computeOnServer(minecraft -> done(minecraft, advancement));
    }

    private static boolean done(MinecraftServer minecraft, String advancement)
    {
        var holder = minecraft.getAdvancements().get(Identifier.fromNamespaceAndPath(MODID, advancement));
        return holder != null && player(minecraft).getAdvancements().getOrStartProgress(holder).isDone();
    }
}
