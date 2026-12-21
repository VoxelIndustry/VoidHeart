package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.shores.MooringChainBlock;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;
import net.voxelindustry.voidheart.common.world.shores.MooringChain;
import net.voxelindustry.voidheart.common.world.shores.ShoresBuild;
import net.voxelindustry.voidheart.common.world.shores.ShoresLanding;
import net.voxelindustry.voidheart.common.world.shores.ShoresMooring;
import net.voxelindustry.voidheart.common.world.shores.ShoresPlan;
import net.voxelindustry.voidheart.common.world.shores.ShoresWreck;
import net.voxelindustry.voidheart.common.world.shores.ShoresWreckBlocks;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A dominion's moorings as the generator writes them: the tower and its chain checked block for block, a link struck in vain, the chain walked with real
 * input from the tower's top to the world it holds, and that world's chests, lamps and creatures; then a picture of a mooring of each kind and of the sealed
 * dominion's snapped chain.
 */
public class ShoresMooringClientTest implements FabricClientGameTest
{
    private static final int CHUNK_TIMEOUT_TICKS = 1200;
    private static final int SETTLE_TICKS        = 20;
    /** How long the attack key is held on a link, more than any breakable block of its kind would take. */
    private static final int STRIKE_TICKS        = 60;
    /** Ticks of walking allowed a cell of the chain, at walking pace about five, and the slack for chunks to load ahead. */
    private static final int WALK_TICKS_PER_CELL = 8;
    private static final int WALK_SLACK_TICKS    = 600;
    /** How far under the chain's walk the player may be and still be on it, a half step and a little. */
    private static final double FELL_BELOW       = 1.2;
    /** How long the moored creatures are left in the Shores' light, which no sun burns them in. */
    private static final int CREATURE_TICKS      = 100;

    /** A server command's coordinates are its own level's, the overworld, unless it runs in the Shores. */
    private static final String IN_SHORES = "execute in " + VoidShores.WORLD_KEY.identifier() + " run ";

    private static final Set<String> INSIGHTS   = Set.of("spark_of_understanding", "idea_about_the_void");
    private static final Set<String> SIN_METALS = Set.of("ravenous_gold_nugget", "covetous_copper_nugget", "ravenous_gold_ingot", "covetous_copper_ingot",
            "seething_steel_ingot", "listless_lead_ingot", "arrogant_iron_ingot");

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            server.runCommand("voidheart shores weep calm 600");
            world.getConnection().waitForChunksRender();
            var saved = saveClient(context);
            try
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                var plan = server.computeOnServer(minecraft -> ShoresPlan.of(VoidShores.level(minecraft).getSeed()));
                // The shortest walk of any dominion's
                int[] pick = { -1, -1 };
                for (int dominion = 0; dominion < ShoresLanding.SEALED; dominion++)
                {
                    var moorings = plan.moorings(dominion).moorings();
                    for (int index = 0; index < moorings.size(); index++)
                    {
                        if (pick[0] < 0 || moorings.get(index).chain().cells() < plan.moorings(pick[0]).moorings().get(pick[1]).chain().cells())
                        {
                            pick[0] = dominion;
                            pick[1] = index;
                        }
                    }
                }
                int dominion = pick[0];
                var mooring = plan.moorings(dominion).moorings().get(pick[1]);
                var kind = mooring.world().kind().name().toLowerCase(Locale.ROOT);

                server.runCommand("gamemode creative @a");
                server.runCommand("execute as @a run voidheart shores mooring top " + kind + " " + dominion);
                context.waitTicks(SETTLE_TICKS);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                server.runCommand("execute as @a run voidheart shores fret stop");
                server.runCommand("voidheart shores tide low");
                server.runOnServer(minecraft -> checkStandsOnTop(minecraft, mooring));
                server.runOnServer(minecraft -> checkTower(minecraft, plan, mooring));
                server.runOnServer(minecraft -> checkChain(minecraft, mooring, true));

                // Struck by hand in survival, a link stays
                server.runCommand("gamemode survival @a");
                server.runCommand("effect give @a minecraft:resistance 600 4 true");
                server.runCommand("effect give @a minecraft:saturation 600 0 true");
                var link = new BlockPos(mooring.x() + 1, mooring.deck() - 1, mooring.chain().firstZ() + 1);
                server.runCommand(IN_SHORES + "tp @a " + aimedPose(mooring.x() + 0.5, mooring.deck(), mooring.chain().firstZ() + 0.5,
                        link.getX() + 0.5, link.getY() + 0.75, link.getZ() + 0.5));
                context.waitTicks(SETTLE_TICKS);
                context.getInput().holdKeyFor(options -> options.keyAttack, STRIKE_TICKS);
                expect(server.computeOnServer(minecraft -> VoidShores.level(minecraft).getBlockState(link).is(ShoresContent.MOORING_CHAIN)),
                        "A link of the chain at " + link + " should not break when struck");

                walk(context, world, server, mooring);

                server.runCommand("gamemode creative @a");
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                server.runOnServer(minecraft -> checkChain(minecraft, mooring, false));
                server.runOnServer(minecraft -> checkWorld(minecraft, mooring));
                context.waitTicks(CREATURE_TICKS);
                server.runOnServer(minecraft -> checkCreatures(minecraft, mooring));

                server.runCommand("gamemode spectator @a");
                hideGui(context, true);
                shootWorld(context, world, server, "shores-mooring-walked", mooring);
                for (var choice : List.of("dungeon", "daedalus", "overworld", "snapped"))
                    shootMooring(context, world, server, plan, choice);
            }
            finally
            {
                context.getInput().releaseKey(options -> options.keyUp);
                restoreClient(context, server, saved);
            }
        }
    }

    /** The command stands the player on the tower's top where the chain starts, on its first link. */
    private static void checkStandsOnTop(MinecraftServer minecraft, ShoresMooring mooring)
    {
        var player = player(minecraft);
        var feet = new BlockPos(mooring.x(), mooring.deck(), mooring.chain().firstZ());
        expect(player.blockPosition().equals(feet), "The mooring command should stand the player at " + feet + ", not " + player.blockPosition());
        expect(VoidShores.level(minecraft).getBlockState(feet.below()).is(ShoresContent.MOORING_CHAIN), "The chain should start under the player at " + feet);
    }

    /** Every block of the tower is written where its plan has one and open where it has none. */
    private static void checkTower(MinecraftServer minecraft, ShoresPlan plan, ShoresMooring mooring)
    {
        var level = VoidShores.level(minecraft);
        var wrong = new ArrayList<String>();
        int stairs = 0;
        for (int in = mooring.south(); in < mooring.south() + ShoresMooring.TOWER_LENGTH; in++)
        {
            for (int x = mooring.x() - ShoresMooring.TOWER_HALF; x <= mooring.x() + ShoresMooring.TOWER_HALF; x++)
            {
                for (int y = mooring.base(); y <= mooring.deck() + ShoresMooring.ROOF; y++)
                {
                    var build = mooring.at(x, y, -in);
                    var written = level.getBlockState(new BlockPos(x, y, -in));
                    if (build == ShoresBuild.STAIR || build == ShoresBuild.STAIR_SOUTH)
                        stairs += written.hasProperty(BlockStateProperties.HALF) ? 1 : 0;
                    if (build == ShoresBuild.CHAIN ? !written.is(ShoresContent.MOORING_CHAIN) : build.solid() == written.isAir() && wrong.size() < 8)
                        wrong.add(x + " " + y + " " + -in + " holds " + written + " where the tower has " + build);
                }
            }
        }
        expect(wrong.isEmpty(), "The tower should be written as planned: " + String.join("; ", wrong));
        expect(stairs == 3 * ShoresMooring.FLIGHT * 2, "The tower's three flights should be stairs two wide, " + stairs + " found");
    }

    /** Every link of the chain in loaded chunks is the block of its shape, turned as its corner faces. */
    private static void checkChain(MinecraftServer minecraft, ShoresMooring mooring, boolean nearOnly)
    {
        var level = VoidShores.level(minecraft);
        var chain = mooring.chain();
        var wrong = new ArrayList<String>();
        int links = 0;
        for (int cell = 0; cell < chain.cells(); cell++)
        {
            int z = chain.firstZ() + cell;
            for (int x = chain.x() - MooringChain.HALF_WIDTH; x <= chain.x() + MooringChain.HALF_WIDTH; x++)
            {
                if (!level.hasChunkAt(new BlockPos(x, 0, z)))
                    continue;
                var span = chain.span(x, z);
                if (span == null)
                    continue;
                for (int y = span[0]; y <= span[1]; y++)
                {
                    var piece = chain.at(x, y, z);
                    if (piece == null)
                        continue;
                    var written = level.getBlockState(new BlockPos(x, y, z));
                    links++;
                    boolean right = written.is(ShoresContent.MOORING_CHAIN) && written.getValue(MooringChainBlock.SHAPE) == piece.shape()
                                    && written.getValue(MooringChainBlock.FACING) == (piece.shape().turns() ? piece.facing() : Direction.NORTH);
                    if (!right && wrong.size() < 8)
                        wrong.add(x + " " + y + " " + z + " holds " + written + ", not " + piece);
                }
            }
        }
        expect(links > (nearOnly ? 20 : chain.cells()), "The chain should be written in the loaded chunks, " + links + " links found");
        expect(wrong.isEmpty(), "The chain should be written as planned: " + String.join("; ", wrong));
    }

    /** Walks the chain with the forward key from the tower's top to the world's landing, halfway first for a picture, failing if the player falls off. */
    private static void walk(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server, ShoresMooring mooring)
    {
        var chain = mooring.chain();
        int[] entry = mooring.world().entry();
        server.runCommand(IN_SHORES + "tp @a " + (mooring.x() + 0.5) + " " + mooring.deck() + " " + (chain.firstZ() + 0.5) + " 0 10");
        server.runCommand("voidheart curse stop @a");
        server.runCommand("voidheart corruption set 0 @a");
        context.waitTicks(SETTLE_TICKS);
        int half = chain.firstZ() + chain.cells() / 2;
        int[] stops = { half, entry[2] };
        for (int stop : stops)
        {
            context.getInput().holdKey(options -> options.keyUp);
            String[] fell = { null };
            waitFor(context, server, chain.cells() * WALK_TICKS_PER_CELL + WALK_SLACK_TICKS, () -> fell[0] != null ? fell[0]
                    : "The player should walk the chain to z " + stop, minecraft ->
            {
                var player = player(minecraft);
                heal(minecraft);
                int cell = Math.clamp(player.getBlockZ() - chain.firstZ(), 0, chain.cells() - 1);
                double walk = chain.halves(cell) / 2D;
                if (player.getBlockZ() < entry[2] && player.getY() < Math.min(walk, chain.halves(Math.max(0, cell - 1)) / 2D) - FELL_BELOW)
                {
                    fell[0] = "The player fell off the chain at " + player.blockPosition() + ", its walk there at " + walk;
                    return true;
                }
                return player.getZ() >= stop + 0.5;
            });
            context.getInput().releaseKey(options -> options.keyUp);
            expect(fell[0] == null, fell[0]);
            context.waitTicks(SETTLE_TICKS);
            if (stop == half)
            {
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                hideGui(context, true);
                context.takeScreenshot("shores-mooring-on-the-chain");
                hideGui(context, false);
            }
        }
        expect(server.computeOnServer(minecraft -> Math.abs(player(minecraft).getY() - entry[1]) < 1.01),
                "The chain should bring the player onto the world's ground at " + entry[1]);
    }

    /**
     * The world brought is written as {@link ShoresWreckBlocks} lays it, its lamps still lit and lighting it, and its chests hold the moored loot: an
     * insight, sin metal and more.
     */
    private static void checkWorld(MinecraftServer minecraft, ShoresMooring mooring)
    {
        var level = VoidShores.level(minecraft);
        var world = mooring.world();
        var wrong = new ArrayList<String>();
        int blocks = 0;
        int lamps = 0;
        int lit = 0;
        for (int x = world.minX(); x <= world.maxX(); x++)
        {
            for (int z = world.minZ(); z <= world.maxZ(); z++)
            {
                var span = world.span(x, z);
                if (span == null || !level.hasChunkAt(new BlockPos(x, 0, z)))
                    continue;
                for (int y = span[0]; y <= span[1]; y++)
                {
                    if (world.code(x, y, z) == 0)
                        continue;
                    var pos = new BlockPos(x, y, z);
                    var expected = ShoresWreckBlocks.stateAt(world, x, y, z);
                    var written = level.getBlockState(pos);
                    blocks++;
                    if (!written.is(expected.getBlock()) && wrong.size() < 8)
                        wrong.add(pos + " holds " + written + ", not " + expected);
                    if (written.getLightEmission() > 0)
                    {
                        lamps++;
                        if (level.getBrightness(LightLayer.BLOCK, pos) > 0)
                            lit++;
                    }
                }
            }
        }
        expect(blocks > 0, "A moored " + world.kind() + " should hold blocks");
        expect(wrong.isEmpty(), "A moored " + world.kind() + " should be written as planned: " + String.join("; ", wrong));
        expect(lamps > 0 && lit == lamps, "A moored " + world.kind() + "'s lamps should still burn: " + lit + " of " + lamps + " lit");

        for (var chest : world.chests())
        {
            var pos = new BlockPos(chest[0], chest[1], chest[2]);
            expect(level.getBlockEntity(pos) instanceof RandomizableContainerBlockEntity container
                   && ShoresWreckBlocks.MOORED_LOOT.equals(container.getLootTable()), "A moored world's chest at " + pos + " should hold the moored loot");
        }
        var chest = world.chests().getFirst();
        var container = (RandomizableContainerBlockEntity) level.getBlockEntity(new BlockPos(chest[0], chest[1], chest[2]));
        container.unpackLootTable(player(minecraft));
        var held = new ArrayList<String>();
        for (int slot = 0; slot < container.getContainerSize(); slot++)
        {
            var stack = container.getItem(slot);
            if (!stack.isEmpty())
                held.add(BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath());
        }
        expect(held.stream().anyMatch(INSIGHTS::contains), "A moored chest should hold an insight, not " + held);
        expect(held.stream().anyMatch(SIN_METALS::contains), "A moored chest should hold sin metal, not " + held);
        expect(held.size() >= 6, "A moored chest should hold more than a wreck's, not " + held);
    }

    /** The world's own creatures stand in it, of the kinds its plan stood, and none of them burns. */
    private static void checkCreatures(MinecraftServer minecraft, ShoresMooring mooring)
    {
        var level = VoidShores.level(minecraft);
        var world = mooring.world();
        var box = new AABB(world.minX() - 4, world.minY(), world.minZ() - 4, world.maxX() + 5, world.maxY() + 1, world.maxZ() + 5);
        var mobs = level.getEntitiesOfClass(Mob.class, box, Mob::isAlive);
        var expected = mooring.stands().size();
        expect(expected > 0, "A moored " + world.kind() + " should bring creatures");
        expect(mobs.size() * 2 >= expected, "A moored " + world.kind() + " should hold most of its " + expected + " creatures, " + mobs.size() + " found");
        expect(mobs.stream().noneMatch(Mob::isOnFire), "No moored creature should burn: " + mobs.stream().filter(Mob::isOnFire).toList());
        expect(mobs.stream().allMatch(Mob::isPersistenceRequired), "Every moored creature should be kept");
    }

    /** A mooring of a kind, in whichever dominion holds the first: its tower from the strand, and its world from aside and from under. */
    private static void shootMooring(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server, ShoresPlan plan, String choice)
    {
        ShoresMooring found = null;
        for (int dominion = 0; dominion < ShoresLanding.DOMINIONS && found == null; dominion++)
        {
            found = plan.moorings(dominion).moorings().stream()
                    .filter(each -> choice.equals("snapped") ? each.snapped() : each.world() != null && each.world().kind().name().equalsIgnoreCase(choice))
                    .min(Comparator.comparingInt(each -> each.chain().cells()))
                    .orElse(null);
        }
        expect(found != null, "Some dominion should hold a " + choice + " mooring");
        var mooring = found;
        int x = mooring.x();
        int towerZ = -(mooring.south() + ShoresMooring.TOWER_LENGTH / 2);
        shoot(context, world, server, "shores-mooring-" + choice + "-tower", x - 16.5, mooring.base() + 7, towerZ + 22.5, x + 0.5, mooring.base() + 9, towerZ + 0.5);
        if (mooring.world() == null)
        {
            var chain = mooring.chain();
            int end = chain.lastZ();
            shoot(context, world, server, "shores-mooring-snapped-end", x + 18.5, chain.halves(chain.cells() - 1) / 2D + 6, end - 10.5,
                    x + 0.5, chain.halves(chain.cells() - 1) / 2D, end + 0.5);
            return;
        }
        shootWorld(context, world, server, "shores-mooring-" + choice, mooring);
        var moored = mooring.world();
        int ground = moored.entry()[1] - 1;
        double middleZ = (moored.minZ() + moored.maxZ()) / 2D;
        shoot(context, world, server, "shores-mooring-" + choice + "-under", moored.maxX() + 16.5, ground - 24, middleZ + 0.5,
                (moored.minX() + moored.maxX()) / 2D, ground - 8, middleZ);
    }

    /** A moored world from high off its side, its chain coming in from the coast. */
    private static void shootWorld(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server, String name, ShoresMooring mooring)
    {
        var moored = mooring.world();
        int ground = moored.entry()[1] - 1;
        double middleX = (moored.minX() + moored.maxX()) / 2D;
        double middleZ = (moored.minZ() + moored.maxZ()) / 2D;
        shoot(context, world, server, name, moored.maxX() + 18.5, ground + 20, moored.minZ() - 14.5, middleX, ground + 2, middleZ);
    }

    private static void shoot(ClientGameTestContext context, TestSingleplayerContext world, TestServerContext server, String name,
                              double feetX, double feetY, double feetZ, double x, double y, double z)
    {
        server.runCommand(IN_SHORES + "tp @a " + aimedPose(feetX, feetY, feetZ, x, y, z));
        context.waitTicks(SETTLE_TICKS);
        world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
        context.waitTicks(SETTLE_TICKS);
        context.takeScreenshot(name);
    }
}
