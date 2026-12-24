package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.voxelindustry.voidheart.client.screen.ResearchScreen;
import net.voxelindustry.voidheart.common.content.blight.Blueprints;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.GlebeState;
import net.voxelindustry.voidheart.common.content.glebe.Locus;
import net.voxelindustry.voidheart.common.content.glebe.herbal.Herbals;
import net.voxelindustry.voidheart.common.content.sin.appetite.LoyalTools;
import net.voxelindustry.voidheart.common.content.research.Discoveries;
import net.voxelindustry.voidheart.common.content.research.Discovery;
import net.voxelindustry.voidheart.common.content.research.DiscoveryPlaces;
import net.voxelindustry.voidheart.common.content.research.KnowledgeState;
import net.voxelindustry.voidheart.common.content.underway.UnderwaySecurity;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusTheme;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;
import net.voxelindustry.voidheart.common.world.underway.UnderwayPlans;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The first Void Ghoul a player slays pays its discovery once, in insights and knowledge past the cap, with a line saying so. A ghoul only hurt by the player and
 * finished by something else still counts for them. The genes a strain of theirs first ripens with pay once each, told in one line, and stand on the
 * repository's plate once any has.
 */
public class DiscoveryClientTest implements FabricClientGameTest
{
    private static final int        GROUND    = -60;
    private static final Identifier GHOUL     = id("void_ghoul");
    private static final int        WORTH     = 3;
    private static final double     PER_WORTH = 200;
    private static final BlockPos   REPOSITORY = new BlockPos(3, GROUND, 0);
    private static final Genome     STRAIN     = Genome.pure(Allele.CARPET, Allele.RUNNER, Allele.LIGHT, Allele.FRUIT, Allele.THORNED, Allele.YIELDS, Allele.FIXED);

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("difficulty normal");
            server.runCommand("gamemode creative @a");
            server.runCommand("tp @a 0.5 " + GROUND + " 0.5 0 10");
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            context.waitTicks(10);

            var discovery = server.computeOnServer(minecraft -> Discoveries.all(minecraft.registryAccess()).get(GHOUL));
            expect(discovery != null && discovery.kind() == Discovery.Kind.SLAY && discovery.worth() == WORTH,
                    "The Void Ghoul should be a slay discovery worth " + WORTH + ", got " + discovery);

            double[] before = server.computeOnServer(minecraft -> new double[] { knowledge(minecraft).getInsights(), knowledge(minecraft).getKnowledge() });
            slayGhoul(server, true);
            context.waitTicks(5);

            double[] after = server.computeOnServer(minecraft -> new double[] { knowledge(minecraft).getInsights(), knowledge(minecraft).getKnowledge() });
            expect(after[0] - before[0] == WORTH, "The first ghoul should pay " + WORTH + " insights, paid " + (after[0] - before[0]));
            double knowledgeGained = after[1] - before[1];
            expect(Math.abs(knowledgeGained - WORTH * PER_WORTH) < 1, "The first ghoul should pay " + WORTH * PER_WORTH + " knowledge past the cap, paid " + knowledgeGained);
            String line = overlay(context);
            expect(line.contains("Remembered") && line.contains("Void Ghoul"), "The player should be told what they remembered, the overlay says: " + line);
            context.takeScreenshot("discovery-remembered");

            slayGhoul(server, true);
            context.waitTicks(5);
            double insights = server.computeOnServer(minecraft -> (double) knowledge(minecraft).getInsights());
            expect(insights == after[0], "A second ghoul should pay nothing, insights went from " + after[0] + " to " + insights);

            server.runOnServer(minecraft ->
            {
                knowledge(minecraft).forgetDiscoveries();
                KnowledgeState.get(minecraft).setDirty();
            });
            slayGhoul(server, false);
            context.waitTicks(5);
            double credited = server.computeOnServer(minecraft -> (double) knowledge(minecraft).getInsights());
            expect(credited - insights == WORTH, "A ghoul the player hurt and something else finished should still pay, paid " + (credited - insights));

            overworld(server);
            places(context, server);
            genes(context, server);
            plate(context, server);
        }
    }

    /** An old anchor is found long before the void, so it pays its insights and no knowledge, which would fill a new player's pool many times over. */
    private static void overworld(TestServerContext server)
    {
        double[] paid = server.computeOnServer(minecraft ->
        {
            var data = knowledge(minecraft);
            double insights = data.getInsights();
            double knowledge = data.getKnowledge();
            var anchor = Discoveries.of(minecraft.registryAccess(), Discovery.Kind.VISIT, net.voxelindustry.voidheart.common.content.research.DiscoveryPlaces.OLD_ANCHOR)
                    .orElseThrow();
            Discoveries.credit(minecraft, player(minecraft).getUUID(), anchor.getKey(), anchor.getValue());
            return new double[] { data.getInsights() - insights, data.getKnowledge() - knowledge, anchor.getValue().worth() };
        });
        expect(paid[0] == paid[2], "An old anchor should pay its " + paid[2] + " insights, paid " + paid[0]);
        expect(Math.abs(paid[1]) < 1e-6, "An old anchor should pay no knowledge, paid " + paid[1]);
    }

    /** Reaching a dungeon, the Daedalus and one of its districts, an Underway temple bay and the atelier each remembers what kind of place it was. */
    private static void places(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("execute as @a run voidheart dungeon open small_cathedral 2");
        expectRemembered(context, server, "dungeon_theme_cathedral", "dungeon_size_small");
        context.waitTicks(5);
        String line = overlay(context);
        expect(line.contains("Remembered") && line.contains("dungeon"), "Reaching the dungeon should say what was remembered, the overlay says: " + line);
        context.takeScreenshot("discovery-place-dungeon");

        expect(server.computeOnServer(minecraft -> !KnowledgeState.get(minecraft).of(player(minecraft).getUUID()).knowsBlueprint(Blueprints.HUNGER_BENEATH)),
                "The Deities should stay hidden before the Daedalus");
        // The visit lands on a bridge in the chasm, so the player steps into the district from there
        server.runCommand("execute as @a run voidheart daedalus visit archive");
        expectRemembered(context, server, "daedalus");
        // First setting foot in the Daedalus opens the Deities
        expect(server.computeOnServer(minecraft -> KnowledgeState.get(minecraft).of(player(minecraft).getUUID()).knowsBlueprint(Blueprints.HUNGER_BENEATH)),
                "Entering the Daedalus should open the Deities");
        var district = server.computeOnServer(minecraft -> DistrictPos.at(player(minecraft).getBlockX(), player(minecraft).getBlockZ()));
        server.runCommand("execute in voidheart:daedalus run tp @a " + (district.originX() + DistrictPos.SIZE / 2) + " 64 " + (district.originZ() + DistrictPos.SIZE / 2));
        expectRemembered(context, server, "daedalus_theme_" + server.computeOnServer(minecraft -> DaedalusTheme.at(district).getSerializedName()));

        expect(server.computeOnServer(minecraft -> !KnowledgeState.get(minecraft).of(player(minecraft).getUUID()).knowsBlueprint(LoyalTools.BLUEPRINT)),
                "Loyal Tools should stay hidden before the Underway");
        server.runCommand("execute as @a run voidheart underway temple dry");
        expectRemembered(context, server, "underway", "underway_temple");
        // First standing in the Underway finds the research that opens a Ravenous tool's outer rings
        expect(server.computeOnServer(minecraft -> KnowledgeState.get(minecraft).of(player(minecraft).getUUID()).knowsBlueprint(LoyalTools.BLUEPRINT)),
                "Standing in the Underway should find Loyal Tools");

        server.runCommand("execute as @a run voidheart atelier enter");
        expectRemembered(context, server, "kernacian_atelier");

        silenced(context, server);

        server.runCommand("execute in minecraft:overworld run tp @a 0.5 " + GROUND + " 0.5 0 10");
        context.waitTicks(20);
    }

    /** Every unit of the section at the hatch's foot falls: the section is remembered, and standing in it afterwards names it as silenced too. */
    private static void silenced(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("execute as @a run voidheart underway enter");
        waitFor(context, server, 200, "The player should reach an Underway section", minecraft -> UnderwaySecurity.Key.at(player(minecraft).blockPosition()) != null);
        int units = server.computeOnServer(minecraft ->
        {
            var key = UnderwaySecurity.Key.at(player(minecraft).blockPosition());
            return UnderwayPlans.fort(player(minecraft).level().getSeed(), key.district()).unitCount(key.section());
        });
        expect(units > 0, "The section at the hatch's foot should have units to silence");

        server.runOnServer(minecraft ->
        {
            var level = player(minecraft).level();
            var key = UnderwaySecurity.Key.at(player(minecraft).blockPosition());
            var security = UnderwaySecurity.of(level);
            for (int unit = 0; unit < units; unit++)
                security.destroyed(level, key, unit);
        });
        expectRemembered(context, server, "underway_section");
        expect(server.computeOnServer(minecraft -> DiscoveryPlaces.at(player(minecraft)).contains(DiscoveryPlaces.SECURED_SECTION)),
                "Standing in the silenced section should name it as such, for whoever comes after");
    }

    private static void expectRemembered(ClientGameTestContext context, TestServerContext server, String... discoveries)
    {
        for (var discovery : discoveries)
            waitFor(context, server, 400, "Reaching it should remember " + discovery, minecraft -> knowledge(minecraft).getDiscovered().contains(id(discovery)));
    }

    /** A strain ripening on the ground pays for its seven genes at once, and another sharing six of them only for the one that is new. */
    private static void genes(ClientGameTestContext context, TestServerContext server)
    {
        double before = insights(server);
        server.runCommand("gamemode creative @a");
        server.runCommand("fill -2 " + (GROUND - 1) + " 6 2 " + (GROUND - 1) + " 10 grass_block");
        context.waitTicks(3);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            GlebeState.get(level).plant(level, STRAIN, new BlockPos(0, GROUND, 8), player(minecraft).getUUID());
            GlebeState.get(level).grow(level, 40);
        });
        waitForClient(context, 60, "nothing told of the genes first ripened", minecraft -> overlay(minecraft).startsWith("First ripened: ") && overlay(minecraft).contains("Thorned"));
        context.runOnClient(minecraft ->
        {
            minecraft.gui.toastManager().clear();
            minecraft.gui.hud.getChat().clearMessages(false);
        });
        context.takeScreenshot("discovery-genes");
        expect(insights(server) - before == Locus.values().length, "seven genes ripened paid " + (insights(server) - before) + " insights");
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            GlebeState.get(level).grow(level, 20);
            Herbals.ripened(minecraft, player(minecraft).getUUID(), STRAIN);
        });
        expect(insights(server) - before == Locus.values().length, "genes ripened again paid again");
        server.runOnServer(minecraft -> Herbals.ripened(minecraft, player(minecraft).getUUID(), STRAIN.with(Locus.FEED, Allele.WATER, true).with(Locus.FEED, Allele.WATER, false)));
        expect(insights(server) - before == Locus.values().length + 1, "one more gene paid " + (insights(server) - before - Locus.values().length) + " insights");
        waitForClient(context, 60, "the one new gene wasn't told alone", minecraft -> overlay(minecraft).equals("First ripened: Water"));
        server.runCommand("fill -2 " + GROUND + " 6 2 " + GROUND + " 10 air");
    }

    private static double insights(TestServerContext server)
    {
        return server.computeOnServer(minecraft -> (double) knowledge(minecraft).getInsights());
    }

    /** The repository's tablet of what is remembered: the ghoul by name, and the regions still holding something unmet. */
    private static void plate(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("gamemode survival @a");
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.level().setBlockAndUpdate(REPOSITORY, Blocks.LECTERN.defaultBlockState());
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(VoidHeartItems.KNOWLEDGE_TABLET));
            useOn(player, REPOSITORY);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            useOn(player, REPOSITORY);
        });
        context.waitFor(client -> client.gui.screen() instanceof ResearchScreen);
        context.waitFor(client -> ResearchScreen.snapshot.discovered().contains(GHOUL), 100);
        context.waitTicks(20);

        click(context, context.computeOnClient(client -> ((ResearchScreen) client.gui.screen()).discoveryGlyphPosition()));
        context.waitTicks(5);
        expectClient(context, "A click on the memoriam glyph should open what is remembered", client -> ((ResearchScreen) client.gui.screen()).discoveriesOpen());
        context.takeScreenshot("discovery-plate");
        var glyph = context.computeOnClient(client -> ((ResearchScreen) client.gui.screen()).discoveryGlyphPosition());
        hover(context, new int[] { glyph[0] - 30, glyph[1] - 60 });
        // A row at each notch of the wheel, past the last of them
        for (int notch = 0; notch < 60; notch++)
            context.getInput().scroll(-1);
        context.runOnClient(minecraft -> minecraft.gui.toastManager().clear());
        context.waitTicks(3);
        context.takeScreenshot("discovery-plate-genes");
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(3);
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
    }

    /** Spawns a ghoul in front of the player and kills it, by the player's blow or after a scratch from them, by something else. */
    private static void slayGhoul(TestServerContext server, boolean byThePlayer)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            var level = minecraft.overworld();
            var ghoul = spawn(minecraft, VoidHeartEntities.VOID_GHOUL, 0.5, GROUND, 3.5);
            ghoul.setNoAi(true);
            if (byThePlayer)
                ghoul.hurtServer(level, player.damageSources().playerAttack(player), 1000);
            else
            {
                ghoul.hurtServer(level, player.damageSources().playerAttack(player), 1);
                ghoul.hurtServer(level, level.damageSources().genericKill(), 1000);
            }
            expect(!ghoul.isAlive(), "The ghoul should be dead");
        });
    }
}
