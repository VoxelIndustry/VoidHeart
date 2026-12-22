package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.Glebe;
import net.voxelindustry.voidheart.common.content.glebe.GlebeContent;
import net.voxelindustry.voidheart.common.content.glebe.GlebeState;

import java.util.List;
import java.util.UUID;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The strikes of an Armed creeper, canopy and root: a creeper lashes a husk near its wall but not one further off, a canopy's pod strikes every husk under
 * it at once, and a root throws up a thicket that harms what touches it once, falls apart in time, lets its planter walk through and stops a stranger.
 */
public class GlebeArmedHabitsClientTest implements FabricClientGameTest
{
    private static final int GROUND = FLAT_GROUND;
    private static final int CELL   = FLAT_FEET;

    /** The mat, on the west face of its wall's one block of soil. */
    private static final BlockPos CREEPER    = new BlockPos(-60, CELL + 1, 0);
    private static final BlockPos CANOPY     = new BlockPos(-48, CELL + 2, 0);
    private static final BlockPos ROOT       = new BlockPos(-36, GROUND, 0);
    private static final BlockPos HUNGRY     = new BlockPos(-26, GROUND, 0);
    private static final BlockPos NOURISHING = new BlockPos(-16, GROUND, 0);
    private static final BlockPos GREAT      = new BlockPos(-4, GROUND, 0);
    private static final BlockPos STRANGERS  = new BlockPos(8, GROUND, 0);
    private static final List<BlockPos> SITES = List.of(CREEPER, CANOPY, ROOT, HUNGRY, NOURISHING, GREAT, STRANGERS);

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
                server.runCommand("gamerule spawn_mobs false");
                tpFlying(server, -26, CELL + 14, 12);
                context.waitTicks(10);
                server.runCommand("fill -68 " + GROUND + " -6 16 " + GROUND + " 6 stone_bricks");
                server.runCommand("fill -59 " + CELL + " -1 -59 " + (CELL + 2) + " 1 stone_bricks");
                server.runCommand("setblock -59 " + (CELL + 1) + " 0 grass_block");
                for (var pos : List.of(ROOT, HUNGRY, NOURISHING, STRANGERS))
                    server.runCommand("setblock " + pos.getX() + " " + GROUND + " 0 grass_block");
                server.runCommand("setblock " + CANOPY.getX() + " " + GROUND + " 0 grass_block");
                server.runCommand("fill -5 " + GROUND + " -1 -3 " + GROUND + " 1 grass_block");
                context.waitTicks(5);

                plant(server, Allele.CREEPER, Allele.THORNED, CREEPER, true);
                plant(server, Allele.CANOPY, Allele.THORNED, CANOPY, true);
                plant(server, Allele.ROOT, Allele.THORNED, ROOT, true);
                plant(server, Allele.ROOT, Allele.HUNGRY, HUNGRY, true);
                plant(server, Allele.ROOT, Allele.NOURISHING, NOURISHING, true);
                plant(server, Allele.ROOT, Allele.THORNED, GREAT, true);
                plant(server, Allele.ROOT, Allele.THORNED, STRANGERS, false);
                server.runCommand("voidheart glebe grow 160");
                context.waitTicks(5);
                for (var pos : SITES)
                    expect(heads(server, pos) == 1, heads(server, pos) + " heads rather than one at " + pos);

                creeper(context, server);
                canopy(context, server);
                root(context, server);
                nourishing(context, server);
                stranger(context, server);
                raised(context, server);
            }
            finally
            {
                context.getInput().releaseKey(options -> options.keyUp);
                restoreClient(context, server, saved);
            }
        }
    }

    private static void creeper(ClientGameTestContext context, TestServerContext server)
    {
        var far = new BlockPos(CREEPER.getX() - 6, CELL, 0);
        var near = new BlockPos(CREEPER.getX() - 3, CELL, 0);
        husk(server, far, "");
        context.waitTicks(25);
        expect(health(server, far) == 20 && heads(server, CREEPER) == 1, "the creeper lashed a husk past its reach");
        husk(server, near, "");
        context.waitTicks(25);
        expect(health(server, near) < 16 && heads(server, CREEPER) == 0, "the creeper didn't lash a husk near it, left with " + health(server, near));
    }

    private static void canopy(ClientGameTestContext context, TestServerContext server)
    {
        var east = new BlockPos(CANOPY.getX() + 1, CELL, 0);
        var south = new BlockPos(CANOPY.getX() - 1, CELL, 1);
        var out = new BlockPos(CANOPY.getX() + 4, CELL, 0);
        husk(server, out, "");
        context.waitTicks(15);
        expect(heads(server, CANOPY) == 1, "the canopy dropped its pod on a husk not under it");
        // Both at once, so one look finds them together
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            for (var pos : List.of(east, south))
            {
                var husk = net.minecraft.world.entity.EntityTypes.HUSK.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
                husk.setNoAi(true);
                husk.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0, 0);
                level.addFreshEntity(husk);
            }
        });
        context.waitTicks(15);
        expect(health(server, east) < 16 && health(server, south) < 16, "the pod left the husks under it with " + health(server, east) + " and " + health(server, south));
        expect(health(server, out) == 20 && heads(server, CANOPY) == 0, "the pod reached a husk out from under it, or its head wasn't spent");
    }

    private static void root(ClientGameTestContext context, TestServerContext server)
    {
        var foe = new BlockPos(ROOT.getX() + 2, CELL, 0);
        husk(server, foe, "");
        context.waitTicks(12);
        expect(thicket(server, ROOT) == 6, "the root threw up " + thicket(server, ROOT) + " blocks rather than six");
        expect(health(server, foe) == 20 && heads(server, ROOT) == 0, "the thicket harmed a husk it only stands before, or its head wasn't spent");
        hideGui(context, true);
        aimFrom(context, server, ROOT.getX() + 4.5, CELL + 2, -4.5, ROOT.getX() + 0.5, CELL + 0.5, 0.5);
        context.takeScreenshot("glebe-armed-thicket");
        hideGui(context, false);
        // Pressed against it, the husk is pricked once and no more
        server.runCommand("tp @e[type=husk,x=" + ROOT.getX() + ",y=" + CELL + ",z=0,distance=..4] " + (ROOT.getX() + 1.35) + " " + CELL + " 0.5");
        context.waitTicks(40);
        float left = health(server, new BlockPos(ROOT.getX() + 1, CELL, 0));
        expect(left > 13 && left < 16, "the thicket left the husk with " + left);
        context.waitTicks(90);
        expect(thicket(server, ROOT) == 0, "the thicket still stands past its time");
        expect(server.computeOnServer(minecraft -> minecraft.overworld().getBlockState(ROOT).is(GlebeContent.GLEBE_ROOT)), "the root was lost under its thicket");

        // One that devours its foe feeds the head that raised it
        husk(server, new BlockPos(HUNGRY.getX() + 2, CELL, 0), "Health:4f");
        context.waitTicks(12);
        expect(thicket(server, HUNGRY) == 6 && heads(server, HUNGRY) == 0, "the Hungry root threw up " + thicket(server, HUNGRY) + " blocks");
        server.runCommand("tp @e[type=husk,x=" + HUNGRY.getX() + ",y=" + CELL + ",z=0,distance=..4] " + (HUNGRY.getX() + 1.35) + " " + CELL + " 0.5");
        context.waitTicks(5);
        expect(heads(server, HUNGRY) == 1, "the Hungry thicket's kill didn't ripen its head again");

        husk(server, new BlockPos(GREAT.getX() + 3, CELL, 0), "");
        context.waitTicks(12);
        expect(thicket(server, GREAT) == 15, "the great root threw up " + thicket(server, GREAT) + " blocks rather than fifteen");
    }

    /** Raised before a husk, it lets its wounded planter walk through and mends them on the way. */
    private static void nourishing(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("kill @e[type=husk]");
        server.runCommand("gamemode survival @a");
        server.runOnServer(minecraft -> player(minecraft).setHealth(8));
        server.runCommand("tp @a " + (NOURISHING.getX() - 1.5) + " " + CELL + " 0.5 -90 0");
        husk(server, new BlockPos(NOURISHING.getX() + 2, CELL, 2), "");
        context.waitTicks(12);
        expect(thicket(server, NOURISHING) > 0, "the Nourishing root didn't rise before a husk");
        server.runCommand("kill @e[type=husk]");
        context.getInput().holdKey(options -> options.keyUp);
        context.waitTicks(30);
        context.getInput().releaseKey(options -> options.keyUp);
        context.waitTicks(3);
        expect(server.computeOnServer(minecraft -> player(minecraft).getX()) > NOURISHING.getX() + 2, "the planter was stopped by their own thicket at x "
                + server.computeOnServer(minecraft -> player(minecraft).getX()));
        expect(server.computeOnServer(minecraft -> player(minecraft).getHealth()) >= 12, "the Nourishing thicket didn't mend its planter");
    }

    /** Another planter's rises before the player, stops them and pricks them once. */
    private static void stranger(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft -> player(minecraft).setHealth(20));
        server.runCommand("tp @a " + (STRANGERS.getX() - 1.7) + " " + CELL + " 0.5 -90 0");
        context.waitTicks(12);
        expect(thicket(server, STRANGERS) == 6, "a stranger's root threw up " + thicket(server, STRANGERS) + " blocks before the player");
        context.getInput().holdKey(options -> options.keyUp);
        context.waitTicks(30);
        context.getInput().releaseKey(options -> options.keyUp);
        double x = server.computeOnServer(minecraft -> player(minecraft).getX());
        float health = server.computeOnServer(minecraft -> player(minecraft).getHealth());
        expect(x < STRANGERS.getX(), "the player walked through a stranger's thicket, to x " + x);
        expect(health < 16 && health > 12, "a stranger's thicket left the player with " + health);
        server.runCommand("gamemode creative @a");
    }

    /** The review command finds each a place to grow near the player. */
    private static void raised(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("kill @e[type=husk]");
        server.runCommand("fill 2 " + CELL + " 34 2 " + (CELL + 4) + " 46 dirt");
        for (var habit : List.of("creeper", "canopy", "root"))
        {
            int x = switch (habit) { case "creeper" -> 0; case "canopy" -> -30; default -> -60; };
            // The last one's husk goes first, or a head it spends meanwhile throws the count off
            server.runCommand("kill @e[type=husk]");
            tp(server, x + 0.5, CELL, 40.5);
            context.waitTicks(5);
            int before = allHeads(server);
            server.runCommand("execute as @a at @s run voidheart glebe armed " + habit + " thorned");
            context.waitTicks(5);
            expect(allHeads(server) > before, "the review command raised no " + habit + " head");
            husk(server, new BlockPos(x - 2, CELL, 41), "");
            hideGui(context, true);
            aimFrom(context, server, x - 7.5, CELL + 4, 33.5, x + 0.5, CELL + 1, 40.5);
            context.waitTicks(8);
            context.takeScreenshot("glebe-armed-" + habit);
            hideGui(context, false);
        }
    }

    private static void plant(TestServerContext server, Allele habit, Allele temper, BlockPos cell, boolean mine)
    {
        server.runOnServer(minecraft -> GlebeState.get(minecraft.overworld()).plant(minecraft.overworld(),
                Genome.pure(habit, Allele.SESSILE, Allele.LIGHT, Allele.ARMED, temper, Allele.YIELDS, Allele.FIXED), cell,
                mine ? player(minecraft).getUUID() : UUID.nameUUIDFromBytes("glebe-stranger".getBytes())));
    }

    private static void husk(TestServerContext server, BlockPos pos, String tag)
    {
        server.runCommand("summon husk " + (pos.getX() + 0.5) + " " + pos.getY() + " " + (pos.getZ() + 0.5) + " {NoAI:1b" + (tag.isEmpty() ? "" : "," + tag) + "}");
    }

    private static float health(TestServerContext server, BlockPos pos)
    {
        return server.computeOnServer(minecraft -> at(minecraft, pos).getHealth());
    }

    private static LivingEntity at(MinecraftServer minecraft, BlockPos pos)
    {
        var found = minecraft.overworld().getEntitiesOfClass(LivingEntity.class, new AABB(pos).inflate(0.2), living -> !(living instanceof Player));
        if (found.isEmpty())
            throw new AssertionError("nothing stands at " + pos);
        return found.getFirst();
    }

    private static int thicket(TestServerContext server, BlockPos head)
    {
        return server.computeOnServer(minecraft -> (int) BlockPos.betweenClosedStream(head.offset(-3, 1, -3), head.offset(3, 4, 3))
                .filter(pos -> minecraft.overworld().getBlockState(pos).is(GlebeContent.GLEBE_THICKET)).count());
    }

    private static int heads(TestServerContext server, BlockPos pos)
    {
        return server.computeOnServer(minecraft ->
        {
            var glebe = GlebeState.get(minecraft.overworld()).glebe();
            var cell = glebe.cell(pos.asLong());
            return cell == null ? 0 : glebe.heads(cell.planting()).length;
        });
    }

    private static int allHeads(TestServerContext server)
    {
        return server.computeOnServer(minecraft ->
        {
            var glebe = GlebeState.get(minecraft.overworld()).glebe();
            return glebe.plantings().stream().mapToInt((Glebe.Planting planting) -> glebe.heads(planting.id()).length).sum();
        });
    }
}
