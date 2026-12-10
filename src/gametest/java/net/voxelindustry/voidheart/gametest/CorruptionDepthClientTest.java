package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.content.research.Strain;
import net.voxelindustry.voidheart.common.curse.Corruption;
import net.voxelindustry.voidheart.common.curse.CorruptionBalance;
import net.voxelindustry.voidheart.common.curse.CurseKind;
import net.voxelindustry.voidheart.common.curse.Curses;
import net.voxelindustry.voidheart.common.curse.VoidDepth;
import net.voxelindustry.voidheart.common.curse.VoidExposure;
import org.jspecify.annotations.Nullable;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Corruption climbs in each depth of the void to that depth's ceiling and fades out of it, curses only strike past the strain the player bears, and the
 * curse that strikes is the one graded nearest the player's corruption among those their surroundings allow.
 */
public class CorruptionDepthClientTest implements FabricClientGameTest
{
    private static final int GROUND = -60;
    private static final int FILL   = CorruptionBalance.FILL_MINUTES * 60;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("difficulty peaceful");
            server.runCommand("gamemode survival @a");
            overworld(context, server);

            tolerance(server);
            depths(context, server);
            grades(context, server);

            server.runCommand("voidheart curse stop @a");
            server.runCommand("voidheart corruption set 0 @a");
            server.runCommand("gamemode creative @a");
        }
    }

    /** A player bears nothing before the void heart, then what their rites allow, and only corruption past that can strike. */
    private static void tolerance(TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            expect(Curses.tolerance(player) == 0, "A player without the heart should bear nothing, bears " + Curses.tolerance(player));
            Corruption.set(player, 5);
            expect(Curses.strikeChance(player) > 0, "Any corruption should strike a player who bears nothing");

            Knowledge.attune(minecraft, player.getUUID(), 3);
            expect(Curses.tolerance(player) == 45, "The marrow should bear 45, bears " + Curses.tolerance(player));
            Corruption.set(player, 45);
            expect(Curses.strikeChance(player) == 0, "Corruption up to what the player bears should never strike");
            Corruption.set(player, 46);
            float barely = Curses.strikeChance(player);
            Corruption.set(player, 90);
            float far = Curses.strikeChance(player);
            expect(barely > 0 && far > barely, "Strikes should come more often further past what the player bears: " + barely + " then " + far);

            // Every rite and every proxy the repository counts still leaves the atelier above what the player bears
            Knowledge.attune(minecraft, player.getUUID(), Strain.MAX_ATTUNEMENT);
            var proxies = new HashMap<UUID, Double>();
            for (int proxy = 0; proxy < Knowledge.rules().proxies(); proxy++)
                proxies.put(UUID.randomUUID(), Knowledge.proxySeconds());
            var knowledge = Knowledge.of(minecraft, player.getUUID());
            knowledge.reportProxies(proxies);
            int fullest = Curses.tolerance(player);
            expect(fullest == Strain.tolerance(Strain.MAX_ATTUNEMENT) + Knowledge.rules().proxies() * Knowledge.rules().proxyStrain(),
                    "Every rite and proxy should count toward what the player bears, bears " + fullest);
            Corruption.set(player, CorruptionBalance.UNDERWAY.ceiling());
            expect(Curses.strikeChance(player) == 0, "The Underway should spare a player bearing " + fullest);
            Corruption.set(player, CorruptionBalance.ATELIER.ceiling());
            expect(Curses.strikeChance(player) > 0, "The atelier should strike even a player bearing " + fullest);
            knowledge.reportProxies(Map.of());
            Corruption.set(player, 0);
        });
    }

    private static void depths(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("execute as @a run voidheart dungeon open small_cathedral 2");
        reach(context, server, CorruptionBalance.DUNGEONS[1]);
        expectDrift(server, 0, FILL, CorruptionBalance.DUNGEONS[1].ceiling(), "a difficulty 2 dungeon filled");
        expectDrift(server, 0, FILL / 2, CorruptionBalance.DUNGEONS[1].ceiling() / 2, "a difficulty 2 dungeon half filled");
        expectDrift(server, 70, FILL, 70, "corruption above a shallow dungeon's ceiling");

        server.runCommand("gamemode creative @a");
        expectDrift(server, 10, FILL, 10, "a creative player in a dungeon");
        server.runCommand("gamemode survival @a");

        server.runCommand("execute as @a run voidheart daedalus enter");
        reach(context, server, CorruptionBalance.DAEDALUS);
        expectDrift(server, 0, FILL * 3, CorruptionBalance.DAEDALUS.ceiling(), "the Daedalus a long while");

        server.runCommand("execute as @a run voidheart underway enter");
        reach(context, server, CorruptionBalance.UNDERWAY);
        expectDrift(server, CorruptionBalance.DAEDALUS.ceiling(), FILL, CorruptionBalance.UNDERWAY.ceiling(), "the Underway after the Daedalus");

        server.runCommand("execute as @a run voidheart atelier enter");
        reach(context, server, CorruptionBalance.ATELIER);
        // Two minutes rise a whole number of points, so what the waiting ticks carried can't add one
        expectDrift(server, CorruptionBalance.UNDERWAY.ceiling(), 120, CorruptionBalance.UNDERWAY.ceiling() + (int) (CorruptionBalance.ATELIER.perMinute() * 2),
                "two minutes in the atelier");

        overworld(context, server);
        reach(context, server, null);
        expectDrift(server, 50, 10 * 60, 50 - Math.round(10 * CorruptionBalance.FADE_PER_MINUTE), "ten minutes out of the void");
        expectDrift(server, 50, 24 * 60 * 60, 0, "a day out of the void");
    }

    /**
     * By day the night-sky curses can't strike, so the gauge's top falls to the worst curse left and its bottom to the mildest; at night under the sky the
     * worst one strikes.
     */
    private static void grades(ClientGameTestContext context, TestServerContext server)
    {
        expectRolled(context, server, Corruption.MAX, EnumSet.of(CurseKind.STIGMA), "the top of the gauge by day in the light");
        expectRolled(context, server, 0, EnumSet.of(CurseKind.ECHO, CurseKind.KNELL, CurseKind.HOMILY), "the bottom of the gauge");
        for (int roll = 0; roll < 4; roll++)
            expectRolled(context, server, 70, EnumSet.of(CurseKind.ALMS, CurseKind.REQUIEM, CurseKind.HYMN, CurseKind.VIGIL, CurseKind.CREED),
                    "between two grades by day");

        server.runCommand("execute as @a run voidheart corruption get");
        freezeTime(server, "midnight");
        context.waitTicks(3);
        // The one graded just under it still weighs a little
        expectRolled(context, server, Corruption.MAX, EnumSet.of(CurseKind.RAPTURE, CurseKind.STIGMA), "the top of the gauge at night under the sky");
        freezeTime(server, "noon");
        overworld(context, server);
    }

    private static void expectRolled(ClientGameTestContext context, TestServerContext server, int level, Set<CurseKind> expected, String where)
    {
        server.runCommand("voidheart corruption set " + level + " @a");
        server.runCommand("execute as @a run voidheart curse roll");
        context.waitTicks(2);
        var running = server.computeOnServer(minecraft -> Curses.running(player(minecraft)));
        expect(running != null && expected.contains(running), "Expected one of " + expected + " for " + where + ", got " + running);
        server.runCommand("voidheart curse stop @a");
        context.waitTicks(2);
    }

    private static void reach(ClientGameTestContext context, TestServerContext server, @Nullable VoidDepth depth)
    {
        waitFor(context, server, 400, () -> "Expected the player to stand in " + (depth == null ? "no depth" : depth.name()),
                minecraft -> VoidExposure.depthAt(player(minecraft)) == depth);
    }

    /** Sets corruption, lets that many seconds pass where the player stands in one go, and checks where it drifted. */
    private static void expectDrift(TestServerContext server, int from, int seconds, int expected, String where)
    {
        int actual = server.computeOnServer(minecraft ->
        {
            var player = player(minecraft);
            Corruption.set(player, from);
            VoidExposure.gather(player, seconds);
            return Corruption.get(player);
        });
        expect(actual == expected, "Expected " + expected + " corruption after " + where + ", from " + from + " over " + seconds + " s, got " + actual);
    }

    private static void overworld(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("execute in minecraft:overworld run tp @a 0.5 " + GROUND + " 0.5 0 0");
        context.waitTicks(20);
    }
}
