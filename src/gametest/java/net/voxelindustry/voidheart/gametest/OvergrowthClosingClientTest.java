package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.GlebeContent;
import net.voxelindustry.voidheart.common.content.glebe.GlebeState;
import net.voxelindustry.voidheart.common.content.essence.RavenousCollectorTile;
import net.voxelindustry.voidheart.common.content.essence.RavenousRelayTile;
import net.voxelindustry.voidheart.common.invasion.InvasionContent;
import net.voxelindustry.voidheart.common.invasion.overgrowth.Changelings;
import net.voxelindustry.voidheart.common.invasion.overgrowth.GraftRules;
import net.voxelindustry.voidheart.common.invasion.overgrowth.Monstrance;
import net.voxelindustry.voidheart.common.invasion.overgrowth.OvergrowthState;
import net.voxelindustry.voidheart.common.invasion.overgrowth.SutureRules;
import net.voxelindustry.voidheart.common.invasion.overgrowth.VerdureBlock;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import org.jspecify.annotations.Nullable;

import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A Monstrance breathes out Contravoid until it is grafted; once the graft has taken, a relay bound to it by hand pays its wound shut, slowly, and one left
 * unpaid is thrown off with what was paid lost. Shut, it lets go everybody it held unharmed, gives a seed to whoever is by, and its Verdure turns and falls
 * outward from it, giving back what it covered, where nobody is by too. Teeming only grows as a plain strain there ever after.
 */
public class OvergrowthClosingClientTest implements FabricClientGameTest
{
    private static final int    G    = FLAT_FEET, SPREAD = 22;
    /** What a Bloom's wound asks. */
    private static final int    COST = 2000;
    private static final AABB   ALL  = new AABB(-80, G - 5, -80, 80, G + 40, 80);
    private static final Genome KIND = Genome.pure(Allele.CARPET, Allele.RUNNER, Allele.LIGHT, Allele.ESSENCE, Allele.NOURISHING, Allele.OVERGROWS, Allele.DRIFTING);

    private static BlockPos spot, collector, relay;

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
                server.runCommand("gamerule random_tick_speed 0");
                server.runCommand("gamerule spawn_mobs false");
                server.runCommand("gamerule natural_health_regeneration false");
                server.runCommand("difficulty normal");
                server.runCommand("gamemode creative @a");
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                clearArea(server, 0);
                stands(context, server);
                leaks(context, server);
                lapses(context, server);
                closes(context, server);
                letsGo(context, server);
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
                late(context, server);
                scarred(context, server);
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

    private static @Nullable Monstrance flower(Minecraft minecraft)
    {
        for (var entity : minecraft.level.entitiesForRendering())
            if (entity instanceof Monstrance flower)
                return flower;
        return null;
    }

    private static int standing(MinecraftServer minecraft)
    {
        return minecraft.overworld().getEntities(InvasionContent.MONSTRANCE, any -> true).size();
    }

    private static boolean grafted(MinecraftServer minecraft)
    {
        return !minecraft.overworld().getEntities(InvasionContent.BARREN_GRAFT, any -> true).isEmpty();
    }

    private static int held(MinecraftServer minecraft)
    {
        return ((RavenousCollectorTile) minecraft.overworld().getBlockEntity(collector)).storage().amount();
    }

    private static @Nullable BlockPos cut(MinecraftServer minecraft)
    {
        for (var at : BlockPos.betweenClosed(spot, spot.above(3)))
            if (minecraft.overworld().getBlockState(at).is(InvasionContent.STEM_CUT))
                return at.immutable();
        return null;
    }

    private static int patches(MinecraftServer minecraft, int turn)
    {
        int patches = 0;
        for (var at : BlockPos.betweenClosed(spot.offset(-SPREAD - 12, -2, -SPREAD - 12), spot.offset(SPREAD + 12, 9, SPREAD + 12)))
        {
            var state = minecraft.overworld().getBlockState(at);
            if (state.getBlock() instanceof VerdureBlock && (turn < 0 || state.getValue(VerdureBlock.TURN) == turn))
                patches++;
        }
        return patches;
    }

    private static List<Mob> walked(MinecraftServer minecraft)
    {
        return minecraft.overworld().getEntitiesOfClass(Mob.class, ALL, Changelings::holds);
    }

    private static void stands(ClientGameTestContext context, TestServerContext server)
    {
        tpFlying(server, 0.5, G, 0.5);
        context.waitTicks(20);
        run(server, "bud mixed");
        context.waitTicks(5);
        run(server, "open");
        context.waitTicks(230);
        spot = server.computeOnServer(minecraft -> first(minecraft, InvasionContent.MONSTRANCE).blockPosition());
        server.runCommand("setblock " + (spot.getX() - 5) + " " + G + " " + (spot.getZ() + 1) + " minecraft:poppy");
        run(server, "verdure cover " + SPREAD);
        context.waitTicks(20);
        server.runOnServer(minecraft ->
        {
            expect(patches(minecraft, 0) > 500, "only " + patches(minecraft, 0) + " patches lie round it");
            expect(minecraft.overworld().getBlockState(spot.offset(-5, 0, 1)).getBlock() instanceof VerdureBlock, "the poppy wasn't covered");
        });
    }

    private static void leaks(ClientGameTestContext context, TestServerContext server)
    {
        collector = spot.offset(0, 2, 8);
        relay = spot.offset(0, 2, 4);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            level.setBlockAndUpdate(collector, VoidHeartBlocks.RAVENOUS_COLLECTOR.defaultBlockState());
            ((RavenousCollectorTile) level.getBlockEntity(collector)).storage().attune(EssenceRegistry.CONTRAVOID);
        });
        context.waitTicks(200);
        int leaked = server.computeOnServer(OvergrowthClosingClientTest::held);
        expect(leaked >= 4 && leaked <= 6, "a Bloom breathed out " + leaked + " Contravoid in ten seconds");
        tpFlying(server, spot.getX() + 3.5, G, spot.getZ() + 0.5);
        run(server, "graft set");
        context.waitTicks(5);
        int before = server.computeOnServer(OvergrowthClosingClientTest::held);
        context.waitTicks(100);
        expect(server.computeOnServer(OvergrowthClosingClientTest::held) == before, "it still breathes with a graft on it");
    }

    private static void fill(TestServerContext server, int amount)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            ((RavenousCollectorTile) level.getBlockEntity(collector)).storage().fill(EssenceRegistry.CONTRAVOID, amount);
            level.setBlockAndUpdate(relay, VoidHeartBlocks.RAVENOUS_RELAY.defaultBlockState());
        });
    }

    private static void takes(ClientGameTestContext context, TestServerContext server)
    {
        run(server, "graft at 99");
        // Its colour goes no faster than it would, so give it its time to
        waitForClient(context, 1500, "its colour doesn't go", minecraft -> flower(minecraft).dull(1) > 0.97F);
        run(server, "graft free");
        waitFor(context, server, 200, "nothing is there for a relay to bind to once it has taken", minecraft -> cut(minecraft) != null);
    }

    private static void binds(ClientGameTestContext context, TestServerContext server)
    {
        context.waitTicks(40);
        server.runOnServer(minecraft ->
        {
            var tile = (RavenousRelayTile) minecraft.overworld().getBlockEntity(relay);
            expect(!tile.linkedReceivers().contains(cut(minecraft)), "a relay nobody bound to it feeds it");
            expect(tile.toggleBound() == 1, "a relay in sight of the cut doesn't bind to it");
        });
    }

    /** Paid some of it and then let be for a minute, it throws the graft off and nothing paid is left. */
    private static void lapses(ClientGameTestContext context, TestServerContext server)
    {
        expect(server.computeOnServer(OvergrowthClosingClientTest::cut) == null, "relays can bind to a graft that hasn't taken");
        takes(context, server);
        waitForClient(context, 200, "its eye never sank away", minecraft -> flower(minecraft).open(1) >= 1);
        fill(server, 600);
        int full = server.computeOnServer(OvergrowthClosingClientTest::held);
        binds(context, server);
        waitFor(context, server, 200, "a relay bound to it never fed it", minecraft -> held(minecraft) < full - 100);
        int from = server.computeOnServer(OvergrowthClosingClientTest::held);
        context.waitTicks(60);
        int fed = from - server.computeOnServer(OvergrowthClosingClientTest::held);
        expect(fed > 100 && fed <= 450, "it drank " + fed + " in three seconds");
        waitForClient(context, 200, "nothing knits on the client as it is paid", minecraft -> flower(minecraft).knit(1) > 0.1F && flower(minecraft).knit(1) < 0.4F);
        expectClient(context, "no light climbs its stem while it is paid", minecraft -> flower(minecraft).fed(1) > 0.5F);
        server.runCommand("setblock " + relay.getX() + " " + relay.getY() + " " + relay.getZ() + " air");
        context.waitTicks(GraftRules.STAYS - 200);
        server.runOnServer(minecraft -> expect(grafted(minecraft), "it was thrown off before its minute was up"));
        waitFor(context, server, 300, "left unpaid for a minute it is still on", minecraft -> !grafted(minecraft));
        context.waitTicks(5);
        server.runOnServer(minecraft -> expect(cut(minecraft) == null, "the cut is left once its graft is thrown off"));
        waitForClient(context, 200, "its eye never came back", minecraft -> flower(minecraft).open(1) == 0 && flower(minecraft).knit(1) <= 0);
    }

    /** Paid all of it, with somebody of each kind it holds about. */
    private static void closes(ClientGameTestContext context, TestServerContext server)
    {
        tpFlying(server, spot.getX() + 3.5, G, spot.getZ() + 0.5);
        run(server, "graft set");
        takes(context, server);
        server.runOnServer(minecraft -> spawn(minecraft, EntityTypes.PIG, spot.getX() - 9.5, G, spot.getZ() + 0.5));
        context.waitTicks(3);
        server.runCommand("execute as @a positioned " + (spot.getX() - 9.5) + " " + G + " " + (spot.getZ() + 0.5) + " run voidheart invasion overgrowth pod lay");
        waitFor(context, server, 160, "a pig was never laid in a pod", minecraft -> first(minecraft, EntityTypes.PIG).isPassenger());
        server.runCommand("execute as @a positioned " + (spot.getX() + 12.5) + " " + G + " " + (spot.getZ() - 6.5) + " run voidheart invasion overgrowth changeling cow");
        server.runCommand("execute as @a positioned " + (spot.getX() + 8.5) + " " + G + " " + (spot.getZ() + 12.5) + " rotated 90 0 run voidheart invasion overgrowth espalier raise inert");
        context.waitTicks(40);
        server.runOnServer(minecraft ->
        {
            var cow = walked(minecraft).stream().filter(host -> host.getType() == EntityTypes.COW).findFirst().orElseThrow();
            cow.setHealth(1);
            // Left to wander while the wound is paid, it can be further out than the front has come once it is looked for
            cow.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
            expect(minecraft.overworld().getEntities(InvasionContent.ESPALIER, any -> true).size() == 1, "no Espalier stands");
            var level = minecraft.overworld();
            player(minecraft).getInventory().clearContent();
            var store = ((RavenousCollectorTile) level.getBlockEntity(collector)).storage();
            store.drain(EssenceRegistry.CONTRAVOID, store.amount());
        });
        fill(server, COST + 300);
        int full = server.computeOnServer(OvergrowthClosingClientTest::held);
        binds(context, server);
        waitFor(context, server, 1500, () -> "it was never paid: " + server.computeOnServer(OvergrowthClosingClientTest::held) + " left of " + full, minecraft -> full - held(minecraft) >= COST);
        waitForClient(context, 60, "the client isn't told it is knit shut", minecraft -> flower(minecraft) != null && flower(minecraft).knit(1) > 0.95F);
        String line = Component.translatable("voidheart.overgrowth.closes").getString();
        waitForClient(context, SutureRules.SHUTS + 80, "nobody is told it is closed", minecraft -> overlay(minecraft).contains(line));
        server.runOnServer(minecraft ->
        {
            expect(cut(minecraft) == null, "relays can still bind to one that is shut");
            expect(full - held(minecraft) <= COST + 40, "it took " + (full - held(minecraft)) + ", more than its cost");
            expect(player(minecraft).getInventory().countItem(GlebeContent.SCION) == 1, "whoever was by was given " + player(minecraft).getInventory().countItem(GlebeContent.SCION) + " seeds");
            expect(standing(minecraft) == 1, "its flower was gone at once");
        });
    }

    private static void letsGo(ClientGameTestContext context, TestServerContext server)
    {
        waitForClient(context, 60, "its flower doesn't wither on the client", minecraft -> flower(minecraft) != null && flower(minecraft).withers(1) > 0);
        waitFor(context, server, 100, "its Verdure doesn't turn gold", minecraft -> patches(minecraft, 1) > 5);
        waitFor(context, server, 160, "nor on to copper and brown", minecraft -> patches(minecraft, 2) > 5 && patches(minecraft, 3) > 5);
        server.runOnServer(minecraft -> expect(patches(minecraft, 0) > 100, "all of it turned at once"));
        waitFor(context, server, 400, () -> "it still walks " + server.computeOnServer(minecraft -> walked(minecraft).stream().map(host -> host.getType().toShortString() + " at " + host.position()).toList()),
                minecraft -> walked(minecraft).isEmpty());
        waitFor(context, server, 400, "an Espalier is left", minecraft -> minecraft.overworld().getEntities(InvasionContent.ESPALIER, any -> true).isEmpty());
        waitFor(context, server, 200, "a pod is left", minecraft -> minecraft.overworld().getEntities(InvasionContent.SLEEPER_POD, any -> true).isEmpty());
        server.runOnServer(minecraft ->
        {
            var pig = first(minecraft, EntityTypes.PIG);
            expect(!pig.isPassenger() && pig.getHealth() == pig.getMaxHealth(), "its sleeper woke with " + pig.getHealth());
            for (var mob : minecraft.overworld().getEntitiesOfClass(Mob.class, ALL, mob -> mob.getType() == EntityTypes.COW))
                expect(mob.getHealth() >= mob.getMaxHealth() / 2, "a cow it let go has " + mob.getHealth() + " left");
            expect(minecraft.overworld().getEntitiesOfClass(Mob.class, ALL, mob -> mob.getType() == EntityTypes.COW).size() >= 1, "no cow is left alive");
        });
        waitFor(context, server, 260, "its flower or the graft on it never went", minecraft -> standing(minecraft) == 0 && !grafted(minecraft));
    }

    /** What is left of it falls while nobody is by, and gives back what it covered. */
    private static void late(ClientGameTestContext context, TestServerContext server)
    {
        int left = server.computeOnServer(minecraft -> patches(minecraft, -1));
        expect(left > 0, "all of it was gone before it was left");
        tpFlying(server, 900.5, G + 10, 0.5);
        context.waitTicks(500);
        tpFlying(server, spot.getX() + 0.5, G + 10, spot.getZ() + 0.5);
        waitFor(context, server, 300, () -> server.computeOnServer(minecraft -> patches(minecraft, -1)) + " patches of " + left + " are left", minecraft -> patches(minecraft, -1) == 0);
        server.runOnServer(minecraft -> expect(minecraft.overworld().getBlockState(spot.offset(-5, 0, 1)).is(Blocks.POPPY), "the poppy it covered isn't back"));
    }

    private static void scarred(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var overgrowths = OvergrowthState.get(level);
            expect(overgrowths.scarred(spot.offset(30, 0, 30)) && !overgrowths.scarred(spot.offset(50, 0, 0)), "the scar isn't 48 blocks wide");
            var state = GlebeState.get(level);
            int here = state.glebe().lineage(state.plant(level, KIND.bent(Allele.TEEMING), spot.offset(12, 0, 0), null).lineage()).reach();
            int past = state.glebe().lineage(state.plant(level, KIND.bent(Allele.TEEMING), spot.offset(60, 0, 0), null).lineage()).reach();
            expect(here == KIND.reach(), "on the scar a strain showing Teeming reaches " + here);
            expect(past == KIND.bent(Allele.TEEMING).reach() && past > here, "past the scar it reaches " + past);
        });
        context.waitTicks(20);
        run(server, "scar forget");
        server.runOnServer(minecraft -> expect(!OvergrowthState.get(minecraft.overworld()).scarred(spot), "a scar is left once it is forgotten"));
    }
}
