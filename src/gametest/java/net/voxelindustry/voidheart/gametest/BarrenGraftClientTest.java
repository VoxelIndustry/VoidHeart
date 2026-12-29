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
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.GlebeContent;
import net.voxelindustry.voidheart.common.content.glebe.Locus;
import net.voxelindustry.voidheart.common.content.glebe.ScionItem;
import net.voxelindustry.voidheart.common.invasion.InvasionContent;
import net.voxelindustry.voidheart.common.invasion.overgrowth.BarrenGraft;
import net.voxelindustry.voidheart.common.invasion.overgrowth.Changelings;
import net.voxelindustry.voidheart.common.invasion.overgrowth.GraftRules;
import net.voxelindustry.voidheart.common.invasion.overgrowth.Monstrance;
import net.voxelindustry.voidheart.common.invasion.overgrowth.OvergrowthTruce;
import org.jspecify.annotations.Nullable;

import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A Monstrance's stem takes only a Barren scion of its founder's habit, spread and feed, which ends the truce and rouses whoever sleeps in its pods and stands
 * in its Verdure; its creatures come for the graft from far off, turn on whoever strikes them and can beat it off; it takes only with a way in to it, is kept
 * with the level, is let be once taken and thrown off if nothing follows.
 */
public class BarrenGraftClientTest implements FabricClientGameTest
{
    private static final int  G   = FLAT_FEET;
    private static final AABB ALL = new AABB(-80, G - 5, -80, 80, G + 40, 80);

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
                refuses(context, server);
                rouses(context, server);
                besieged(context, server);
                walledIn(context, server);
                takes(context, server);
                // Left on it for the next time
                run(server, "graft set");
                run(server, "graft at 50");
                run(server, "graft free");
                context.waitTicks(20);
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
                waitForClient(context, 400, "a graft isn't there again once its level is loaded", minecraft -> flower(minecraft) != null && flower(minecraft).grafted() > 0.45F);
                context.waitTicks(20);
                server.runOnServer(minecraft ->
                {
                    expect(minecraft.overworld().getEntities(InvasionContent.BARREN_GRAFT, any -> true).size() == 1, "a loaded graft stands more or less than once");
                    expect(stem(minecraft).grafted() < 0.6F, "a loaded graft is at " + stem(minecraft).grafted());
                });
                expectClient(context, "a loaded one's stem has its colour back", minecraft -> flower(minecraft).dull(1) > 0.45F);
                run(server, "monstrance forget");
                context.waitTicks(10);
                server.runOnServer(minecraft -> expect(graft(minecraft) == null, "a graft is left once its flower is forgotten"));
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

    private static Monstrance stem(MinecraftServer minecraft)
    {
        return first(minecraft, InvasionContent.MONSTRANCE);
    }

    private static @Nullable BarrenGraft graft(MinecraftServer minecraft)
    {
        var all = minecraft.overworld().getEntities(InvasionContent.BARREN_GRAFT, any -> true);
        return all.isEmpty() ? null : (BarrenGraft) all.getFirst();
    }

    private static @Nullable Monstrance flower(Minecraft minecraft)
    {
        for (var entity : minecraft.level.entitiesForRendering())
            if (entity instanceof Monstrance flower)
                return flower;
        return null;
    }

    private static List<Mob> walked(MinecraftServer minecraft)
    {
        return minecraft.overworld().getEntitiesOfClass(Mob.class, ALL, Changelings::holds);
    }

    private static String told(TestServerContext server)
    {
        return server.computeOnServer(minecraft -> (graft(minecraft) == null ? "no graft" : "a graft with " + graft(minecraft).getHealth() + " left, at " + stem(minecraft).grafted())
                + ", and " + walked(minecraft).stream().map(host -> host.getType().toShortString() + " at " + host.position() + " after " + host.getTarget()).toList());
    }

    private static void cull(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("kill @e[type=!player,type=!voidheart:monstrance,type=!voidheart:garden_bud_head,type=!voidheart:barren_graft]");
        context.waitTicks(30);
        server.runCommand("kill @e[type=item]");
    }

    private static void stands(ClientGameTestContext context, TestServerContext server)
    {
        tpFlying(server, 0.5, G, 0.5);
        context.waitTicks(20);
        run(server, "bud mixed");
        context.waitTicks(5);
        run(server, "open");
        context.waitTicks(230);
        run(server, "verdure cover 8");
        context.waitTicks(20);
    }

    private static String offers(MinecraftServer minecraft, ItemStack scion)
    {
        var player = player(minecraft);
        player.setItemInHand(InteractionHand.MAIN_HAND, scion);
        stem(minecraft).interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO);
        return player.getMainHandItem().isEmpty() ? "spent" : "kept";
    }

    /** What it won't have is told apart, and spends nothing. */
    private static void refuses(ClientGameTestContext context, TestServerContext server)
    {
        run(server, "graft scion");
        server.runCommand("gamemode survival @a");
        run(server, "truce spare");
        context.waitTicks(5);
        var right = server.computeOnServer(minecraft ->
        {
            var held = ItemStack.EMPTY;
            for (int slot = 0; slot < player(minecraft).getInventory().getContainerSize(); slot++)
                if (player(minecraft).getInventory().getItem(slot).is(GlebeContent.SCION))
                    held = player(minecraft).getInventory().getItem(slot);
            player(minecraft).getInventory().clearContent();
            return held.copy();
        });
        var genome = ScionItem.genome(right);
        var habit = Allele.CARPET == genome.expressed(Locus.HABIT) ? Allele.STALK : Allele.CARPET;
        refused(context, server, ScionItem.of(genome.bent(Allele.WILD)), "voidheart.overgrowth.graft.barren");
        refused(context, server, ScionItem.of(genome.bent(habit)), "voidheart.glebe.locus.habit");
        server.runOnServer(minecraft ->
        {
            expect(graft(minecraft) == null, "a scion it refuses was grafted");
            expect(OvergrowthTruce.get(minecraft.overworld()).spares(player(minecraft).getUUID()), "a scion it refuses ended its truce");
            player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, right);
        });
    }

    private static void refused(ClientGameTestContext context, TestServerContext server, ItemStack scion, String told)
    {
        expect(server.computeOnServer(minecraft -> offers(minecraft, scion)).equals("kept"), "a scion it refuses was spent");
        String line = Component.translatable(told).getString();
        waitForClient(context, 20, "it isn't told why: \"" + line + "\"", minecraft -> overlay(minecraft).contains(line));
    }

    /** Cut in by hand, with a creature asleep in a pod and two of its hosts and one of nobody's in its Verdure. */
    private static void rouses(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var at = stem(minecraft).position();
            spawn(minecraft, EntityTypes.COW, at.x + 5, G, at.z);
        });
        context.waitTicks(3);
        server.runCommand("execute as @a at @e[type=cow,limit=1] run voidheart invasion overgrowth pod lay");
        waitFor(context, server, 100, "it was never laid in a pod", minecraft -> first(minecraft, EntityTypes.COW).isPassenger());
        server.runOnServer(minecraft ->
        {
            var at = stem(minecraft).position();
            spawn(minecraft, EntityTypes.PIG, at.x - 4, G, at.z - 3);
            spawn(minecraft, EntityTypes.SHEEP, at.x - 7, G, at.z - 3);
            spawn(minecraft, EntityTypes.CHICKEN, at.x - 3, G, at.z - 3);
            minecraft.overworld().getEntitiesOfClass(Mob.class, ALL).forEach(mob -> mob.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0));
        });
        var at = server.computeOnServer(minecraft -> stem(minecraft).position());
        aimFrom(context, server, at.x, G, at.z + 2.4, at.x, G + 1, at.z);
        context.waitTicks(5);
        rightClick(context);
        waitFor(context, server, 20, () -> "its own scion wasn't taken by a click: " + told(server), minecraft -> graft(minecraft) != null);
        server.runOnServer(minecraft ->
        {
            expect(player(minecraft).getMainHandItem().isEmpty(), "a scion cut in isn't spent");
            expect(!OvergrowthTruce.get(minecraft.overworld()).spares(player(minecraft).getUUID()), "it still spares whoever cut a graft in it");
        });
        context.waitTicks(3);
        server.runOnServer(minecraft ->
        {
            var types = walked(minecraft).stream().<EntityType<?>>map(Mob::getType).toList();
            expect(types.size() == 2 && types.contains(EntityTypes.COW) && types.contains(EntityTypes.PIG), "it roused " + types + ", not its sleeper and the nearest of its hosts");
        });
        server.runCommand("gamemode creative @a");
        cull(context, server);
    }

    /** From far past where one sees a player, turned aside by a blow, and at last through it. */
    private static void besieged(ClientGameTestContext context, TestServerContext server)
    {
        var at = server.computeOnServer(minecraft -> stem(minecraft).position());
        tpFlying(server, at.x, G + 14, at.z - 6);
        server.runCommand("execute positioned " + (at.x + 38) + " " + G + " " + at.z + " run voidheart invasion overgrowth changeling cow");
        context.waitTicks(20);
        float whole = server.computeOnServer(minecraft ->
        {
            expect(walked(minecraft).size() == 1 && walked(minecraft).getFirst().getTarget() == graft(minecraft), "one far off goes for " + walked(minecraft).getFirst().getTarget());
            float before = graft(minecraft).getHealth();
            graft(minecraft).hurtServer(minecraft.overworld(), player(minecraft).damageSources().playerAttack(player(minecraft)), 30);
            expect(graft(minecraft).getHealth() == before, "a player's blow harmed the graft");
            return before;
        });
        waitFor(context, server, 900, () -> "it never beat at the graft: " + told(server), minecraft -> graft(minecraft) != null && graft(minecraft).getHealth() < whole);
        waitForClient(context, 60, "the client isn't told how it fares", minecraft ->
        {
            for (var entity : minecraft.level.entitiesForRendering())
                if (entity instanceof BarrenGraft seen)
                    return seen.getHealth() < whole && seen.stem() != null;
            return false;
        });

        server.runCommand("gamemode survival @a");
        server.runOnServer(minecraft ->
        {
            heal(minecraft);
            walked(minecraft).getFirst().hurtServer(minecraft.overworld(), player(minecraft).damageSources().playerAttack(player(minecraft)), 1);
        });
        context.waitTicks(3);
        server.runOnServer(minecraft -> expect(walked(minecraft).getFirst().getTarget() == player(minecraft), "a blow left it after " + walked(minecraft).getFirst().getTarget()));
        server.runCommand("gamemode creative @a");
        tpFlying(server, at.x, G + 14, at.z - 6);
        waitFor(context, server, 200, () -> "it never went back to the graft: " + told(server), minecraft -> walked(minecraft).getFirst().getTarget() == graft(minecraft));

        // An Espalier's arms reach it as well
        server.runCommand("kill @e[type=cow]");
        context.waitTicks(30);
        float left = server.computeOnServer(minecraft -> graft(minecraft).getHealth());
        server.runCommand("execute positioned " + (at.x + 10) + " " + G + " " + at.z + " rotated 90 0 run voidheart invasion overgrowth espalier raise inert");
        waitFor(context, server, 500, () -> "an Espalier never beat at the graft: " + told(server), minecraft -> graft(minecraft) == null || graft(minecraft).getHealth() < left - 1);
        cull(context, server);

        // Four of them, unopposed
        for (int i = 0; i < 4; i++)
            server.runCommand("execute positioned " + (at.x + 6) + " " + G + " " + (at.z + i * 3 - 3) + " run voidheart invasion overgrowth changeling cow");
        waitFor(context, server, GraftRules.TAKES, () -> "four of them never beat it off: " + told(server), minecraft -> graft(minecraft) == null);
        context.waitTicks(20);
        server.runOnServer(minecraft ->
        {
            expect(stem(minecraft).grafted() == 0, "a graft beaten off still takes");
            expect(walked(minecraft).stream().noneMatch(host -> host.getTarget() instanceof BarrenGraft), "they still go for one beaten off");
        });
        waitForClient(context, 100, "its colour never came back", minecraft -> flower(minecraft).dull(1) == 0);
        cull(context, server);
    }

    /** No way in and it stops, which whoever is by is told; a doorway and it goes on. */
    private static void walledIn(ClientGameTestContext context, TestServerContext server)
    {
        var spot = server.computeOnServer(minecraft -> stem(minecraft).blockPosition());
        tpFlying(server, spot.getX() + 0.5, G, spot.getZ() + 2.5);
        for (int side = -5; side <= 5; side += 10)
        {
            server.runCommand("fill " + (spot.getX() + side) + " " + G + " " + (spot.getZ() - 5) + " " + (spot.getX() + side) + " " + (G + 3) + " " + (spot.getZ() + 5) + " minecraft:stone");
            server.runCommand("fill " + (spot.getX() - 5) + " " + G + " " + (spot.getZ() + side) + " " + (spot.getX() + 5) + " " + (G + 3) + " " + (spot.getZ() + side) + " minecraft:stone");
        }
        run(server, "graft set");
        context.waitTicks(200);
        server.runOnServer(minecraft -> expect(graft(minecraft) != null && stem(minecraft).grafted() == 0, "one walled in takes all the same"));
        String line = Component.translatable("voidheart.overgrowth.graft.shut").getString();
        waitForClient(context, 100, "nobody is told why it doesn't take", minecraft -> overlay(minecraft).equals(line));
        server.runCommand("setblock " + (spot.getX() + 5) + " " + G + " " + spot.getZ() + " minecraft:air");
        context.waitTicks(100);
        server.runOnServer(minecraft -> expect(stem(minecraft).grafted() == 0, "a hole one block high is way in enough"));
        server.runCommand("setblock " + (spot.getX() + 5) + " " + (G + 1) + " " + spot.getZ() + " minecraft:air");
        waitFor(context, server, 200, () -> "a doorway doesn't have it take: " + told(server), minecraft -> stem(minecraft).grafted() > 0);
        server.runCommand("fill " + (spot.getX() - 5) + " " + G + " " + (spot.getZ() - 5) + " " + (spot.getX() + 5) + " " + (G + 3) + " " + (spot.getZ() + 5) + " minecraft:air replace minecraft:stone");
    }

    private static void takes(ClientGameTestContext context, TestServerContext server)
    {
        var at = server.computeOnServer(minecraft -> stem(minecraft).position());
        server.runCommand("execute positioned " + (at.x + 9) + " " + G + " " + at.z + " run voidheart invasion overgrowth changeling pig");
        run(server, "graft at 99");
        run(server, "graft free");
        waitFor(context, server, 200, () -> "it never took: " + told(server), minecraft -> stem(minecraft).grafted() == 1);
        context.waitTicks(30);
        server.runOnServer(minecraft ->
        {
            var host = walked(minecraft).getFirst();
            expect(host.getTarget() != graft(minecraft), "they still go for one that has taken");
            float before = graft(minecraft).getHealth();
            graft(minecraft).hurtServer(minecraft.overworld(), minecraft.overworld().damageSources().mobAttack(host), 30);
            expect(graft(minecraft).getHealth() == before, "one that has taken can still be harmed");
        });
        waitForClient(context, 200, "its last colour never went", minecraft -> flower(minecraft).dull(1) == 1);
        waitFor(context, server, GraftRules.STAYS + 40, () -> "it was never thrown off: " + told(server), minecraft -> graft(minecraft) == null && stem(minecraft).grafted() == 0);
        cull(context, server);
        expect(server.computeOnServer(minecraft -> minecraft.overworld().getBlockState(BlockPos.containing(at).below()).isSolid()), "it left no ground under it");
    }
}
