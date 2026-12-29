package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.CameraType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Glebe;
import net.voxelindustry.voidheart.common.content.glebe.GlebeContent;
import net.voxelindustry.voidheart.common.content.glebe.GlebeState;
import net.voxelindustry.voidheart.common.content.glebe.HeadSeed;
import net.voxelindustry.voidheart.common.content.glebe.ScionItem;
import net.voxelindustry.voidheart.common.invasion.InvasionContent;
import net.voxelindustry.voidheart.common.invasion.overgrowth.BudPosture;
import net.voxelindustry.voidheart.common.invasion.overgrowth.GardenBud;
import net.voxelindustry.voidheart.common.invasion.overgrowth.GardenBuds;

import java.util.Arrays;
import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * What a garden's bud does: one at a time, growing on, saved with its level, facing whoever is near in its last minute, its head in the way of whoever walks
 * into it, cut by a sickle for its seed or beaten down for nothing, its garden back to sprouts either way.
 */
public class GardenBudClientTest implements FabricClientGameTest
{
    private static final int CELL = FLAT_FEET;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var saved = saveClient(context);
        TestWorldSave save;
        float grown;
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
                server.runCommand("gamemode creative @a");
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                tpFlying(server, 0.5, CELL, 0.5);
                context.waitTicks(20);
                run(server, "garden 3");
                context.waitTicks(100);
                run(server, "bud");
                context.waitTicks(20);
                alone(context, server);
                grown = grows(context, server);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
        try (var world = save.open())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            try
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                float left = grown;
                waitFor(context, server, 200, "a bud isn't there again once its level is loaded", minecraft -> buds(minecraft) == 1);
                context.waitTicks(20);
                expect(server.computeOnServer(minecraft -> buds(minecraft) == 1 && heads(minecraft) == 1), "a loaded bud stands more than once");
                float now = server.computeOnServer(minecraft -> bud(minecraft).grown(0));
                expect(now >= left && now < left + 1200, "a bud " + left + " ticks grown loaded " + now + " grown");
                faces(context, server);
                solid(context, server);
                cut(context, server);
                beaten(context, server);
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

    private static int buds(MinecraftServer minecraft)
    {
        return minecraft.overworld().getEntities(InvasionContent.GARDEN_BUD, any -> true).size();
    }

    private static int heads(MinecraftServer minecraft)
    {
        return minecraft.overworld().getEntities(InvasionContent.GARDEN_BUD_HEAD, any -> true).size();
    }

    private static GardenBud bud(MinecraftServer minecraft)
    {
        return first(minecraft, InvasionContent.GARDEN_BUD);
    }

    private static void alone(ClientGameTestContext context, TestServerContext server)
    {
        run(server, "bud");
        server.runCommand("execute as @a at @s positioned ~100 ~ ~ run voidheart invasion overgrowth bud mixed");
        context.waitTicks(10);
        expect(server.computeOnServer(minecraft -> buds(minecraft) == 1), "a second bud came up beside the first");
    }

    /** Grows a tick a tick, as each client sees it too, and more once it is told to. */
    private static float grows(ClientGameTestContext context, TestServerContext server)
    {
        float before = server.computeOnServer(minecraft -> bud(minecraft).grown(0));
        context.waitTicks(200);
        float after = server.computeOnServer(minecraft -> bud(minecraft).grown(0));
        expect(Math.abs(after - before - 200) <= 5, "a bud grew " + (after - before) + " ticks in 200");
        run(server, "bud at 30");
        context.waitTicks(5);
        run(server, "bud free");
        context.waitTicks(100);
        float now = server.computeOnServer(minecraft -> bud(minecraft).grown(0));
        expect(now > BudPosture.GROWS * 0.3F && now < BudPosture.GROWS * 0.3F + 200, "a bud let go at 30 percent has grown " + now);
        expectClient(context, "a client's bud isn't as far grown", minecraft ->
        {
            for (var entity : minecraft.level.entitiesForRendering())
                if (entity instanceof GardenBud bud)
                    return Math.abs(bud.grown(0) - now) <= 25;
            return false;
        });
        return now;
    }

    private static void faces(ClientGameTestContext context, TestServerContext server)
    {
        run(server, "bud at 90");
        context.waitTicks(20);
        float before = server.computeOnServer(minecraft -> bud(minecraft).yaw(0));
        context.waitTicks(40);
        expect(server.computeOnServer(minecraft -> bud(minecraft).yaw(0)) == before, "it turned before its last minute");
        run(server, "bud at 100");
        var foot = server.computeOnServer(minecraft -> bud(minecraft).position());
        for (int way = 0; way < 3; way++)
        {
            var at = foot.add(new Vec3(0, 0, 9).yRot(way * 2.1F));
            tpFlying(server, at.x, CELL, at.z);
            context.waitTicks(120);
            float off = server.computeOnServer(minecraft ->
            {
                var bud = bud(minecraft);
                var to = player(minecraft).position().subtract(bud.position());
                return Math.abs(Mth.wrapDegrees(bud.yaw(0) - (float) Math.toDegrees(Math.atan2(-to.x, to.z))));
            });
            expect(off < 12, "it looks " + off + " degrees past the player beside it");
        }
        expect(server.computeOnServer(minecraft -> bud(minecraft).posture(0).parted() == 1), "its husk is shut at the end of its time");
    }

    private static void solid(ClientGameTestContext context, TestServerContext server)
    {
        run(server, "bud at 50");
        context.waitTicks(20);
        expect(server.computeOnServer(minecraft ->
        {
            var player = player(minecraft);
            var head = bud(minecraft).headAt();
            var level = minecraft.overworld();
            return !level.getEntityCollisions(player, player.getBoundingBox().move(head.subtract(player.position()))).isEmpty();
        }), "a head two blocks across lets a player through");
        run(server, "bud at 5");
        context.waitTicks(20);
        expect(server.computeOnServer(minecraft -> minecraft.overworld().getEntityCollisions(player(minecraft), bud(minecraft).getBoundingBox().inflate(1)).isEmpty()),
                "a bud barely up is in the way");
    }

    /** With a sickle used on its head, by hand. */
    private static void cut(ClientGameTestContext context, TestServerContext server)
    {
        run(server, "bud at 60");
        server.runCommand("item replace entity @a weapon.mainhand with voidheart:sickle");
        context.waitTicks(20);
        expect(server.computeOnServer(GardenBudClientTest::grownCells) > 0, "nothing of the garden is grown before the cut");
        var head = server.computeOnServer(minecraft -> bud(minecraft).headAt());
        var away = server.computeOnServer(minecraft -> bud(minecraft).headAt().subtract(bud(minecraft).position()).multiply(1, 0, 1).normalize().scale(3));
        aimFrom(context, server, head.x + away.x, CELL, head.z + away.z, head.x, head.y, head.z, 10);
        rightClick(context);
        expect(server.computeOnServer(minecraft -> bud(minecraft).fallen(0) >= 0), "a sickle used on its head doesn't cut it");
        expect(server.computeOnServer(minecraft -> heads(minecraft) == 0), "its head can still be struck once cut");
        expect(server.computeOnServer(GardenBudClientTest::grownCells) == 0, "its garden didn't fall back to sprouts");
        // Out of reach of what it leaves
        tpFlying(server, head.x + away.x * 3, CELL, head.z + away.z * 3);
        context.waitTicks(GardenBuds.LIES + 10);
        expect(server.computeOnServer(minecraft -> buds(minecraft) == 0), "a cut bud never fell apart");
        var seeds = server.computeOnServer(GardenBudClientTest::seeds);
        expect(seeds.size() == 1, "a cut bud left " + seeds.size() + " seeds");
        var genome = ScionItem.genome(seeds.getFirst());
        long rare = Arrays.stream(HeadSeed.values()).filter(seed -> genome.expressed(seed.gene.locus) == seed.gene).count();
        expect(rare >= 2, "a bud cut past half its time left a seed of " + rare + " rare genes");
        server.runCommand("kill @e[type=item]");
    }

    /** Only a player's blows count, and they leave nothing. */
    private static void beaten(ClientGameTestContext context, TestServerContext server)
    {
        run(server, "bud mixed");
        context.waitTicks(10);
        run(server, "bud at 60");
        context.waitTicks(10);
        strike(server, true, 200);
        strike(server, false, 40);
        expect(server.computeOnServer(minecraft -> bud(minecraft).fallen(0) < 0), "a bud fell to a creature's blow or to too few of a player's");
        strike(server, false, 40);
        expect(server.computeOnServer(minecraft -> bud(minecraft).fallen(0) >= 0), "a bud beaten hard still stands");
        context.waitTicks(GardenBuds.LIES + 10);
        expect(server.computeOnServer(minecraft -> buds(minecraft) == 0 && seeds(minecraft).isEmpty()), "a bud beaten down left something");

        // A sickle swung at one takes it off as well
        run(server, "bud mixed");
        context.waitTicks(10);
        run(server, "bud at 95");
        server.runCommand("item replace entity @a weapon.mainhand with voidheart:sickle");
        // Its body takes after its size every so often
        context.waitTicks(25);
        // From behind it, clear of its head
        double[] stem = server.computeOnServer(minecraft ->
        {
            var bud = bud(minecraft);
            var away = bud.position().subtract(bud.headAt()).multiply(1, 0, 1).normalize().scale(2.2);
            return new double[] { bud.getX(), bud.getY(), bud.getZ(), away.x, away.z };
        });
        aimFrom(context, server, stem[0] + stem[3], stem[1], stem[2] + stem[4], stem[0], stem[1] + 1.3, stem[2], 20);
        expectClient(context, "the player isn't aiming at its stem", minecraft -> minecraft.hitResult instanceof EntityHitResult hit && hit.getEntity() instanceof GardenBud);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(5);
        expect(server.computeOnServer(minecraft -> bud(minecraft).fallen(0) >= 0), "a sickle swung at its stem doesn't cut it");
        // Out of reach of what it leaves, whichever way its head falls
        var stood = server.computeOnServer(minecraft -> bud(minecraft).position());
        tpFlying(server, stood.x + 12, CELL, stood.z);
        context.waitTicks(GardenBuds.LIES + 10);
        int held = server.computeOnServer(minecraft -> player(minecraft).getInventory().countItem(GlebeContent.SCION));
        expect(server.computeOnServer(minecraft -> seeds(minecraft).size() == 1), "a bud a sickle was swung at left no seed, and whoever cut it holds " + held);
    }

    private static void strike(TestServerContext server, boolean creature, float amount)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            var sources = level.damageSources();
            var zombie = EntityTypes.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
            bud(minecraft).hurtServer(level, creature ? sources.mobAttack(zombie) : sources.playerAttack(player(minecraft)), amount);
        });
    }

    private static List<ItemStack> seeds(MinecraftServer minecraft)
    {
        return minecraft.overworld().getEntities(EntityTypes.ITEM, item -> item.getItem().is(GlebeContent.SCION)).stream().map(ItemEntity::getItem).toList();
    }

    /** How many cells showing Teeming stand past sprouting. */
    private static int grownCells(MinecraftServer minecraft)
    {
        var glebe = GlebeState.get(minecraft.overworld()).glebe();
        int grown = 0;
        for (var planting : glebe.plantings())
            if (planting.genome().expressed(Allele.TEEMING.locus) == Allele.TEEMING)
                for (long cell : planting.cells())
                    if (glebe.cell(cell).stage() != Glebe.Stage.SPROUT)
                        grown++;
        return grown;
    }
}
