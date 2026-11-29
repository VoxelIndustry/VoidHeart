package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.common.content.research.Discoveries;
import net.voxelindustry.voidheart.common.content.research.Discovery;
import net.voxelindustry.voidheart.common.content.research.KnowledgeState;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The first Void Ghoul a player slays pays its discovery once, in insights and knowledge past the cap, with a line saying so. A ghoul only hurt by the player and
 * finished by something else still counts for them.
 */
public class DiscoveryClientTest implements FabricClientGameTest
{
    private static final int        GROUND    = -60;
    private static final Identifier GHOUL     = id("void_ghoul");
    private static final int        WORTH     = 3;
    private static final double     PER_WORTH = 200;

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
        }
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
