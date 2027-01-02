package net.voxelindustry.voidheart.gametest;

import me.shedaniel.rei.api.client.view.ViewSearchBuilder;
import me.shedaniel.rei.api.common.category.CategoryIdentifier;
import me.shedaniel.rei.api.common.util.EntryStacks;
import me.shedaniel.rei.plugin.common.BuiltinPlugin;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.world.level.ItemLike;
import net.voxelindustry.voidheart.common.content.conquest.ConquestContent;
import net.voxelindustry.voidheart.common.content.conquest.factory.FactoryContent;
import net.voxelindustry.voidheart.common.content.conquest.haul.HaulContent;
import net.voxelindustry.voidheart.common.content.conquest.muster.MusterContent;
import net.voxelindustry.voidheart.common.content.conquest.portal.GateContent;
import net.voxelindustry.voidheart.compat.rei.SoldierLineDisplay;
import net.voxelindustry.voidheart.compat.rei.TakenLandDisplay;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/** REI's pages on conquest, hidden until their research is done. REI is no part of the dev game, so this does nothing but with -PwithRei. */
public class ReiPagesClientTest implements FabricClientGameTest
{
    private static final int          WIDE   = 1280, HIGH = 1000;
    private static final int          WAIT   = 1200;
    private static final List<String> ASKED  = List.of("abomination_factory", "the_muster", "worlds_adrift", "conquest_core", "poured_rites", "borrowed_daylight");

    @Override
    public void runTest(ClientGameTestContext context)
    {
        if (!FabricLoader.getInstance().isModLoaded("roughlyenoughitems"))
            return;
        var saved = saveClient(context);
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            try
            {
                world.getConnection().waitForChunksRender();
                resize(context, WIDE, HIGH, 2);
                hideGui(context, false);
                Pages.all(context, server);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static final class Pages
    {
        private static void all(ClientGameTestContext context, TestServerContext server)
        {
            expectClient(context, "No soldier's page should show before its research", minecraft -> shown(SoldierLineDisplay.CATEGORY) == 0);
            expectClient(context, "Nor any of a taken world's", minecraft -> shown(TakenLandDisplay.CATEGORY) == 0);
            for (var research : ASKED)
                server.runCommand("execute as @a run voidheart research grant voidheart:" + research);
            waitForClient(context, WAIT, "A page to each size of each form should show once it is studied", minecraft -> shown(SoldierLineDisplay.CATEGORY) >= 9);
            waitForClient(context, WAIT, "And one to each land, site, the champion and the haul", minecraft -> shown(TakenLandDisplay.CATEGORY) == 11);
            open(context, "soldiers", ViewSearchBuilder.builder().addCategory(SoldierLineDisplay.CATEGORY));
            open(context, "taken", ViewSearchBuilder.builder().addCategory(TakenLandDisplay.CATEGORY));
            for (var told : told().entrySet())
                open(context, told.getKey(), ViewSearchBuilder.builder().addRecipesFor(EntryStacks.of(told.getValue())).setPreferredOpenedCategory(BuiltinPlugin.INFO));
        }

        private static Map<String, ItemLike> told()
        {
            return new TreeMap<>(Map.of("drum", FactoryContent.SCORE_DRUM, "armoury", FactoryContent.ARMOURY, "kiln", FactoryContent.QUICKENING_KILN, "perch", MusterContent.PERCH,
                    "waymark", MusterContent.WAYMARK, "core", GateContent.CORE, "lens", ConquestContent.DOMINION_LENS, "firstlight", HaulContent.FIRSTLIGHT));
        }

        private static long shown(CategoryIdentifier<?> category)
        {
            return ViewSearchBuilder.builder().addCategory(category).streamDisplays().count();
        }

        private static void open(ClientGameTestContext context, String name, ViewSearchBuilder pages)
        {
            expectClient(context, "REI should open its pages on " + name, minecraft -> pages.open());
            context.waitTicks(20);
            context.takeScreenshot(TestScreenshotOptions.of("rei-" + name).withSize(WIDE, HIGH));
            context.runOnClient(minecraft -> minecraft.gui.setScreen(null));
            context.waitTicks(4);
        }
    }
}
