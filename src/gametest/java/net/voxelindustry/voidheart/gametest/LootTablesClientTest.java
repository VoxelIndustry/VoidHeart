package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.research.KnowledgeColumnBlock;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;
import net.voxelindustry.voidheart.common.content.shores.tomb.PaleSarcophagusTile;
import net.voxelindustry.voidheart.common.content.shores.tomb.TombRunes;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonTheme;

import java.util.Objects;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * What the mod's loot tables really hand out, since a field the game does not read fails silently and a table that cannot be read is simply empty.
 */
public class LootTablesClientTest implements FabricClientGameTest
{
    private static final int FEET = -60;
    private static final int CHEST_ROLLS = 40;
    private static final int STAR_ROLLS = 4000;
    private static final int CHEST_SLOTS = 27;
    /** Slots of a pale urn and of a bundle of flotsam, and how many tables fill one or the other. */
    private static final int SMALL_SLOTS = 5;
    private static final int SMALL_TABLES = 22;
    private static final int SARCOPHAGUS_ROLLS = 200;
    private static final int EXPLOSION_ROLLS = 400;
    private static final float EXPLOSION_RADIUS = 8;
    private static final String FOLDER = "loot_table/";
    private static final String EXTENSION = ".json";

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            context.waitTicks(10);
            server.runOnServer(minecraft ->
            {
                checkEveryTableLoads(minecraft);
                checkChests(minecraft);
                checkShores(minecraft);
                checkSarcophagus(minecraft);
                checkExplosions(minecraft);
                checkKnowledgeColumn(minecraft);
            });
        }
    }

    private static void checkEveryTableLoads(MinecraftServer minecraft)
    {
        var files = minecraft.getResourceManager().listResources("loot_table", id -> id.getNamespace().equals(MODID) && id.getPath().endsWith(EXTENSION));
        expect(!files.isEmpty(), "The mod should have loot tables");
        for (var file : files.keySet())
        {
            var path = file.getPath().substring(FOLDER.length(), file.getPath().length() - EXTENSION.length());
            var key = ResourceKey.create(Registries.LOOT_TABLE, Identifier.fromNamespaceAndPath(MODID, path));
            expect(minecraft.reloadableRegistries().getLootTable(key) != LootTable.EMPTY, "A loot table failed to load: " + key);
        }
    }

    /**
     * Every theme fills chests with stacks rather than single items.
     */
    private static void checkChests(MinecraftServer minecraft)
    {
        var level = minecraft.overworld();
        for (var theme : DungeonTheme.values())
        {
            var key = ResourceKey.create(Registries.LOOT_TABLE, Identifier.fromNamespaceAndPath(MODID, "chests/dungeon_" + theme.getSerializedName()));
            var table = minecraft.reloadableRegistries().getLootTable(key);
            expect(table != LootTable.EMPTY, "No chest table for " + theme);

            int largest = 0;
            int items = 0;
            for (int roll = 0; roll < CHEST_ROLLS; roll++)
            {
                var params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, Vec3.ZERO).create(LootContextParamSets.CHEST);
                for (var stack : table.getRandomItems(params))
                {
                    largest = Math.max(largest, stack.getCount());
                    items += stack.getCount();
                }
            }
            System.out.println("[Loot] " + theme + " chests hold " + (items / (double) CHEST_ROLLS) + " items on average, largest stack " + largest);
            expect(largest > 1, "Chests in " + theme + " should hold stacks, the largest was " + largest);
        }
    }

    /**
     * Nether stars turn up now and then in the Shores' wrecks, moored worlds and tombs, likeliest in the moored ones, and never in what is small or comes
     * back with the tide, whose tables must also fit the five slots that hold them.
     */
    private static void checkShores(MinecraftServer minecraft)
    {
        double wreck = starShare(minecraft, "shores_wreck", CHEST_SLOTS);
        double tide = starShare(minecraft, "shores_wreck_tide", CHEST_SLOTS);
        double tomb = starShare(minecraft, "shores_tomb", CHEST_SLOTS - 1);
        double moored = starShare(minecraft, "shores_moored", CHEST_SLOTS);
        expect(wreck > 0 && tide > 0 && tomb > 0, "Wrecks, tide wrecks and tombs should each hold a star now and then, got " + wreck + ", " + tide + " and " + tomb);
        expect(moored > wreck && moored > tide && moored > tomb && moored < 0.12, "Moored worlds should hold stars the most often, yet rarely, got " + moored);

        int small = 0;
        for (var id : minecraft.getResourceManager().listResources("loot_table/chests", file -> file.getNamespace().equals(MODID)
                && (file.getPath().contains("/shores_mark_") || file.getPath().contains("/shores_flotsam_"))).keySet())
        {
            var name = id.getPath().substring("loot_table/chests/".length(), id.getPath().length() - EXTENSION.length());
            expect(starShare(minecraft, name, SMALL_SLOTS) == 0, name + " should hold no star");
            small++;
        }
        expect(small == SMALL_TABLES, "Expected " + SMALL_TABLES + " urn and flotsam tables, found " + small);
    }

    /** Rolls a chest table many times, checks that it always fits its container, and returns the share of rolls that held a nether star. */
    private static double starShare(MinecraftServer minecraft, String name, int slots)
    {
        var table = minecraft.reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, Identifier.fromNamespaceAndPath(MODID, "chests/" + name)));
        expect(table != LootTable.EMPTY, "No chest table " + name);
        var params = new LootParams.Builder(minecraft.overworld()).withParameter(LootContextParams.ORIGIN, Vec3.ZERO).create(LootContextParamSets.CHEST);
        int stars = 0;
        int most = 0;
        for (int roll = 0; roll < STAR_ROLLS; roll++)
        {
            var stacks = table.getRandomItems(params, roll + 1);
            most = Math.max(most, stacks.size());
            if (stacks.stream().anyMatch(stack -> stack.is(Items.NETHER_STAR)))
                stars++;
        }
        System.out.println("[Loot] " + name + " holds at most " + most + " stacks, a star in " + stars + " of " + STAR_ROLLS);
        expect(most > 0 && most <= slots, name + " should fit " + slots + " slots, it rolled " + most + " stacks");
        return stars / (double) STAR_ROLLS;
    }

    /** However full its table fills a sarcophagus, the slate graven with its husk's rune lies in it rather than on the floor. */
    private static void checkSarcophagus(MinecraftServer minecraft)
    {
        var level = minecraft.overworld();
        var pos = new BlockPos(0, FEET + 30, 0);
        level.setBlockAndUpdate(pos, ShoresContent.PALE_SARCOPHAGUS.defaultBlockState());
        var tile = (PaleSarcophagusTile) Objects.requireNonNull(level.getBlockEntity(pos));
        var rune = TombRunes.of(1);
        int[] nowhere = new int[6];
        int full = 0;
        for (int roll = 1; roll <= SARCOPHAGUS_ROLLS; roll++)
        {
            tile.clearContent();
            tile.lay(rune, nowhere, nowhere, roll);
            tile.unpackLootTable(null);
            int stacks = 0;
            int slates = 0;
            for (int slot = 0; slot < tile.getContainerSize(); slot++)
            {
                var stack = tile.getItem(slot);
                stacks += stack.isEmpty() ? 0 : 1;
                slates += rune.equals(stack.get(VoidHeartDataComponents.RUNE)) ? 1 : 0;
            }
            full += stacks == tile.getContainerSize() ? 1 : 0;
            expect(slates == 1, "A sarcophagus should hold its slate, roll " + roll + " held " + slates + " among " + stacks + " stacks");
        }
        System.out.println("[Loot] " + full + " of " + SARCOPHAGUS_ROLLS + " sarcophagi were full");
        expect(full > 0, "Some sarcophagi should be full, or this checks nothing");
        tile.clearContent();
        level.removeBlock(pos, false);
    }

    private static void checkExplosions(MinecraftServer minecraft)
    {
        var level = minecraft.overworld();
        var state = VoidHeartBlocks.VOIDSTONE.defaultBlockState();

        var mined = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, Vec3.ZERO).withParameter(LootContextParams.TOOL, ItemStack.EMPTY);
        expect(state.getDrops(mined).size() == 1, "A mined block should always drop");

        int survived = 0;
        for (int roll = 0; roll < EXPLOSION_ROLLS; roll++)
        {
            var blown = new LootParams.Builder(level)
                    .withParameter(LootContextParams.ORIGIN, Vec3.ZERO)
                    .withParameter(LootContextParams.TOOL, ItemStack.EMPTY)
                    .withParameter(LootContextParams.EXPLOSION_RADIUS, EXPLOSION_RADIUS);
            if (!state.getDrops(blown).isEmpty())
                survived++;
        }
        double expected = EXPLOSION_ROLLS / EXPLOSION_RADIUS;
        double spread = 4.5 * Math.sqrt(expected * (1 - 1 / EXPLOSION_RADIUS));
        expect(Math.abs(survived - expected) < spread, "A block should survive an explosion about " + expected + " times, did " + survived);
    }

    /**
     * A column block holds up to four columns, and gives back as many as it holds.
     */
    private static void checkKnowledgeColumn(MinecraftServer minecraft)
    {
        for (int quarters = 1; quarters <= 4; quarters++)
        {
            int dropped = breakColumn(minecraft, quarters);
            expect(dropped == quarters, "A block of " + quarters + " columns should drop " + quarters + ", dropped " + dropped);
        }
    }

    private static int breakColumn(MinecraftServer minecraft, int quarters)
    {
        var level = minecraft.overworld();
        var pos = new BlockPos(0, FEET + 20, 0);
        var state = VoidHeartBlocks.KNOWLEDGE_COLUMN.defaultBlockState()
                .setValue(KnowledgeColumnBlock.NORTH_WEST, quarters >= 1)
                .setValue(KnowledgeColumnBlock.NORTH_EAST, quarters >= 2)
                .setValue(KnowledgeColumnBlock.SOUTH_WEST, quarters >= 3)
                .setValue(KnowledgeColumnBlock.SOUTH_EAST, quarters >= 4);
        level.setBlockAndUpdate(pos, state);
        level.destroyBlock(pos, true);

        int count = 0;
        for (var item : level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(3)))
        {
            count += item.getItem().getCount();
            item.discard();
        }
        return count;
    }
}
