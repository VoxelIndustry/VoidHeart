package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.Container;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.item.Item;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonBalance;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonSize;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonTheme;
import net.voxelindustry.voidheart.common.world.dungeon.VoidDungeons;
import net.minecraft.resources.Identifier;

import static net.voxelindustry.voidheart.VoidHeart.MODID;
import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Opens every chest a generated dungeon's plan placed, through the real unpacking, and checks the carving fragments and insights it holds:
 * each dungeon gives exactly its size's fragments, and its chests roll insights at the rate the tables set.
 */
public class DungeonLootClientTest implements FabricClientGameTest
{
    private static final int    ROLLS       = 400;
    /** Deep enough for the bonus fragment. */
    private static final int    DIFFICULTY  = 4;
    private static final double IDEA_CHANCE = 0.5;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            server.runCommand("gamemode creative @a");
            context.waitTicks(20);

            var fragment = item("daedalus_carving_fragment");
            var idea = item("idea_about_the_void");
            var spark = item("spark_of_understanding");
            for (var size : DungeonSize.values())
            {
                server.runOnServer(minecraft ->
                {
                    var player = player(minecraft);
                    var level = VoidDungeons.level(minecraft);
                    var address = VoidDungeons.open(minecraft, size, DungeonTheme.CATHEDRAL, DIFFICULTY);
                    var plan = VoidDungeons.plan(level.getSeed(), address);
                    var origin = address.origin();

                    int fragments = 0, ideas = 0, sparks = 0, chests = 0, missing = 0;
                    int rolledIdeas = 0, rolledSparks = 0, rolledFragments = 0, rolls = 0;
                    for (var chest : plan.chests())
                    {
                        var pos = origin.offset(chest[0], chest[1], chest[2]);
                        level.getChunk(pos);
                        if (!(level.getBlockEntity(pos) instanceof RandomizableContainer container) || container.getLootTable() == null)
                        {
                            missing++;
                            System.out.println("[DungeonLoot] " + size + " chest at " + pos + " is " + level.getBlockState(pos) + " with " + level.getBlockEntity(pos));
                            continue;
                        }
                        chests++;
                        var table = container.getLootTable();
                        container.unpackLootTable(player);
                        fragments += count((Container) container, fragment);
                        ideas += count((Container) container, idea);
                        sparks += count((Container) container, spark);

                        // The same chest rolled again and again through the real unpacking, for the rates
                        for (int roll = 0; roll < ROLLS / plan.chests().size() + 1; roll++)
                        {
                            ((Container) container).clearContent();
                            container.setLootTable(table, level.getRandom().nextLong());
                            container.unpackLootTable(player);
                            rolledIdeas += count((Container) container, idea);
                            rolledSparks += count((Container) container, spark);
                            rolledFragments += count((Container) container, fragment);
                            rolls++;
                        }
                        ((Container) container).clearContent();
                    }
                    System.out.printf("[DungeonLoot] %s %s: %d planned chests, %d with loot, %d missing; first opening: %d fragments, %d ideas, %d sparks%n",
                            size, address, plan.chests().size(), chests, missing, fragments, ideas, sparks);
                    System.out.printf("[DungeonLoot] %s rerolled %d times: %.3f ideas, %.3f sparks, %.3f fragments per chest%n",
                            size, rolls, rolledIdeas / (double) rolls, rolledSparks / (double) rolls, rolledFragments / (double) rolls);

                    if (missing > 0)
                        throw new AssertionError(missing + " planned chests of a " + size + " dungeon hold no loot table");
                    int expected = DungeonBalance.carvingFragments(size, DIFFICULTY);
                    if (fragments != expected)
                        throw new AssertionError("A " + size + " dungeon gave " + fragments + " fragments, expected " + expected);
                    // Every chest rolls an idea at the same chance, so bigger dungeons give more
                    double ideaRate = rolledIdeas / (double) rolls;
                    if (ideaRate < IDEA_CHANCE - 0.08 || ideaRate > IDEA_CHANCE + 0.08)
                        throw new AssertionError("A " + size + " dungeon's chests rolled " + ideaRate + " ideas each, expected about " + IDEA_CHANCE);
                });
            }
        }
    }

    private static Item item(String id)
    {
        return BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath(MODID, id));
    }

    private static int count(Container container, Item item)
    {
        int total = 0;
        for (int slot = 0; slot < container.getContainerSize(); slot++)
            if (container.getItem(slot).is(item))
                total += container.getItem(slot).getCount();
        return total;
    }
}
