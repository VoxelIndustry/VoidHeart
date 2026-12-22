package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Mob;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.GlebeBalance;
import net.voxelindustry.voidheart.common.content.glebe.GlebePot;
import net.voxelindustry.voidheart.common.content.glebe.PottedCutting;
import net.voxelindustry.voidheart.common.content.trawler.TrawlBalance;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonAddress;
import net.voxelindustry.voidheart.common.world.dungeon.VoidDungeons;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/** Three potted stalks round a set Trawl Anchor, deep in a bubble no glebe grows in: they thin the wave it draws, and none of the wave leaves it for them. */
public class GlebePotAnchorClientTest implements FabricClientGameTest
{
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
                var bubble = TrawlVisitKit.setAnchorIn(context, world, "cathedral");
                hold(context, server, bubble);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static List<GlebePot> pots(MinecraftServer minecraft)
    {
        return new ArrayList<>(VoidDungeons.level(minecraft).getEntities(VoidHeartEntities.GLEBE_POT, GlebePot::isAlive));
    }

    private static List<Mob> wave(MinecraftServer minecraft, DungeonAddress bubble)
    {
        return TrawlVisitKit.waveMobs(minecraft, bubble).stream().filter(mob -> !(mob instanceof GlebePot)).toList();
    }

    private static int struck(MinecraftServer minecraft)
    {
        return pots(minecraft).stream().mapToInt(pot -> GlebeBalance.POT_STRIKES - pot.cutting().strikes()).sum();
    }

    private static void hold(ClientGameTestContext context, TestServerContext server, DungeonAddress bubble)
    {
        server.runOnServer(minecraft ->
        {
            // Whatever the bubble held before the wave
            wave(minecraft, bubble).forEach(Mob::discard);
            var level = VoidDungeons.level(minecraft);
            var site = TrawlVisitKit.site(minecraft, bubble);
            var strain = Genome.pure(Allele.STALK, Allele.RUNNER, Allele.DARK, Allele.ARMED, Allele.THORNED, Allele.YIELDS, Allele.FIXED);
            int set = 0;
            for (var pos : BlockPos.withinBoxByManhattanDistance(site, 5, 1, 5))
            {
                int across = Math.max(Math.abs(pos.getX() - site.getX()), Math.abs(pos.getZ() - site.getZ()));
                if (set == GlebeBalance.POTS_STANDING || across < 3 || !level.getBlockState(pos).isAir() || !level.getBlockState(pos.above()).isAir()
                    || !level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)
                    || pots(minecraft).stream().anyMatch(pot -> pot.blockPosition().closerThan(pos, 4)))
                    continue;
                GlebePot.set(level, pos.immutable(), Direction.DOWN, new PottedCutting(strain, GlebeBalance.POT_STRIKES, false), player(minecraft).getUUID());
                set++;
            }
            expect(set == GlebeBalance.POTS_STANDING, "only " + set + " pots found room round the anchor");
        });
        context.waitTicks(GlebeBalance.POT_ROOT_TICKS + 5);
        server.runCommand("execute as @p at @p run voidheart trawler wave");
        waitFor(context, server, 200, "the wave to take shape", minecraft -> wave(minecraft, bubble).size() >= TrawlBalance.WAVE_SIZE - 1);
        waitFor(context, server, 900, () -> "the pots to strike the wave six times; " + server.computeOnServer(minecraft -> struck(minecraft) + " so far, " + wave(minecraft, bubble).size()
                + " standing"), minecraft ->
        {
            // Steered back every so often, so only what still hunts a pot past that would have left the anchor
            for (var mob : wave(minecraft, bubble))
                expect(!(mob.getTarget() instanceof GlebePot), mob.getType().toShortString() + " left the anchor for a pot");
            return struck(minecraft) >= 6;
        });
        hideGui(context, true);
        context.takeScreenshot("glebe-pot-anchor");
        hideGui(context, false);
        server.runOnServer(minecraft ->
        {
            var anchor = TrawlVisitKit.anchor(minecraft, bubble);
            expect(anchor != null, "the anchor is gone");
            var left = wave(minecraft, bubble);
            expect(left.size() < TrawlBalance.WAVE_SIZE || left.stream().anyMatch(mob -> mob.getHealth() < mob.getMaxHealth()), "six strikes neither slew nor wounded any of the wave");
            for (var mob : left)
                expect(mob.getTarget() == anchor, mob.getType().toShortString() + " hunts " + mob.getTarget() + ", not the anchor");
            left.forEach(Mob::discard);
        });
    }
}
