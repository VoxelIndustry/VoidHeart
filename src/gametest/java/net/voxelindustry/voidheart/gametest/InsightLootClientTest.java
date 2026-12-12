package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.BlockHitResult;
import net.voxelindustry.voidheart.common.content.daedalus.DaedalusStrongboxBlock;
import net.voxelindustry.voidheart.common.content.essence.ContravoidAmpouleItem;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.RavenousCollectorTile;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.content.daedalus.DaedalusStrongboxTile;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonAddress;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonSize;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonTheme;
import net.voxelindustry.voidheart.common.world.dungeon.VoidDungeons;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Insight loot: rolled from real chest tables by where the chest stands, dropped by the Dragoon, stashed in Daedalus caches, and taken in by use.
 */
public class InsightLootClientTest implements FabricClientGameTest
{
    private static final int ROLLS = 600;
    private static final ResourceKey<LootTable> CACHE = ResourceKey.create(Registries.LOOT_TABLE, Identifier.fromNamespaceAndPath(MODID, "chests/daedalus_cache/archive"));
    private static final ResourceKey<LootTable> STRONGBOX = ResourceKey.create(Registries.LOOT_TABLE, Identifier.fromNamespaceAndPath(MODID, "chests/daedalus_strongbox/archive"));

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            server.runCommand("gamemode creative @a");
            context.waitTicks(10);

            server.runOnServer(minecraft ->
            {
                var dungeons = minecraft.getLevel(VoidDungeons.WORLD_KEY);
                expect(dungeons != null, "The dungeon dimension should exist");
                var table = table(minecraft, "chests/dungeon_cathedral");

                // Every size rolls an idea at the same chance, and only large ones a spark
                checkShare(table, dungeons, inside(DungeonSize.SMALL), VoidHeartItems.IDEA_ABOUT_THE_VOID, 0.4, 0.6, "small");
                checkShare(table, dungeons, inside(DungeonSize.MEDIUM), VoidHeartItems.IDEA_ABOUT_THE_VOID, 0.4, 0.6, "medium");
                checkShare(table, dungeons, inside(DungeonSize.LARGE), VoidHeartItems.SPARK_OF_UNDERSTANDING, 0.07, 0.17, "large");
                checkShare(table, dungeons, inside(DungeonSize.LARGE), VoidHeartItems.IDEA_ABOUT_THE_VOID, 0.4, 0.6, "large ideas");
                checkShare(table, dungeons, inside(DungeonSize.SMALL), VoidHeartItems.SPARK_OF_UNDERSTANDING, 0, 0, "small sparks");
                checkShare(table, minecraft.overworld(), inside(DungeonSize.SMALL), VoidHeartItems.IDEA_ABOUT_THE_VOID, 0, 0, "outside the dungeons");

                // Every theme's chests hold riches, more of them the deeper the dungeon
                for (var theme : DungeonTheme.values())
                {
                    var chests = table(minecraft, "chests/dungeon_" + theme.getSerializedName());
                    int shallow = riches(chests, dungeons, atDepth(DungeonAddress.MIN_DIFFICULTY));
                    int deep = riches(chests, dungeons, atDepth(DungeonAddress.MAX_DIFFICULTY));
                    System.out.println("[Riches] " + theme + ": " + shallow + " shallow, " + deep + " deep in " + ROLLS + " chests");
                    expect(shallow > 0 && deep > shallow * 4, theme + " chests should hold more riches deeper, got " + shallow + " and " + deep);
                    expect(riches(chests, minecraft.overworld(), atDepth(DungeonAddress.MAX_DIFFICULTY)) == 0, "No riches outside the dungeons");
                }

                // Every dungeon chest past the first depth holds a fixed count of Contravoid ampoules, more the deeper, and none outside the dungeons
                var cathedral = table(minecraft, "chests/dungeon_cathedral");
                int[] ampoules = { 0, 1, 1, 2, 2 };
                for (int depth = DungeonAddress.MIN_DIFFICULTY; depth <= DungeonAddress.MAX_DIFFICULTY; depth++)
                    checkShare(cathedral, dungeons, atDepth(depth), VoidHeartItems.CONTRAVOID_AMPOULE, ampoules[depth - 1], ampoules[depth - 1], "depth " + depth + " ampoules");
                checkShare(cathedral, minecraft.overworld(), atDepth(DungeonAddress.MAX_DIFFICULTY), VoidHeartItems.CONTRAVOID_AMPOULE, 0, 0, "ampoules outside the dungeons");

                // Netherite scrap is rare in every Daedalus chest, and rarer in a cache than in a strongbox
                for (var theme : new String[]{"archive", "cistern", "gallery", "stairwell", "warren", "writhing"})
                {
                    checkShare(table(minecraft, "chests/daedalus_cache/" + theme), VoidDaedalus.level(minecraft), Vec3.ZERO, Items.NETHERITE_SCRAP, 0.01, 0.08, theme + " cache");
                    checkShare(table(minecraft, "chests/daedalus_strongbox/" + theme), VoidDaedalus.level(minecraft), Vec3.ZERO, Items.NETHERITE_SCRAP, 0.05, 0.16, theme + " strongbox");
                    // Every strongbox holds one Contravoid ampoule, and caches none
                    checkShare(table(minecraft, "chests/daedalus_strongbox/" + theme), VoidDaedalus.level(minecraft), Vec3.ZERO, VoidHeartItems.CONTRAVOID_AMPOULE, 1, 1, theme + " strongbox ampoules");
                    checkShare(table(minecraft, "chests/daedalus_cache/" + theme), VoidDaedalus.level(minecraft), Vec3.ZERO, VoidHeartItems.CONTRAVOID_AMPOULE, 0, 0, theme + " cache ampoules");
                }

                checkShare(minecraft.reloadableRegistries().getLootTable(CACHE), VoidDaedalus.level(minecraft), Vec3.ZERO, VoidHeartItems.SPARK_OF_UNDERSTANDING, 0.4, 0.6, "Daedalus cache");
                var strongbox = minecraft.reloadableRegistries().getLootTable(STRONGBOX);
                checkShare(strongbox, VoidDaedalus.level(minecraft), Vec3.ZERO, VoidHeartItems.SPARK_OF_UNDERSTANDING, 0.15, 0.35, "Daedalus strongbox");
                checkShare(strongbox, VoidDaedalus.level(minecraft), Vec3.ZERO, VoidHeartItems.IDEA_ABOUT_THE_VOID, 0.5, 0.7, "Daedalus strongbox");
            });

            // The Dragoon always carries a breakthrough
            server.runCommand("summon voidheart:kernacian_dragoon 4 -60 4");
            context.waitTicks(5);
            server.runCommand("kill @e[type=voidheart:kernacian_dragoon]");
            context.waitTicks(30);
            server.runOnServer(minecraft ->
            {
                var drops = minecraft.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(new BlockPos(4, -60, 4)).inflate(8));
                expect(drops.stream().anyMatch(item -> item.getItem().is(VoidHeartItems.TAINTED_BREAKTHROUGH)), "A slain Dragoon should drop a Tainted Breakthrough, dropped " + drops);
                drops.forEach(ItemEntity::discard);
            });

            // Taken in by use, for between its least and most, and in survival only one is used up
            server.runCommand("gamemode survival @a");
            context.waitTicks(5);
            server.runOnServer(minecraft ->
            {
                var player = minecraft.getPlayerList().getPlayers().getFirst();
                var data = Knowledge.of(minecraft, player.getUUID());
                int before = data.getInsights();
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(VoidHeartItems.TAINTED_BREAKTHROUGH, 2));
                VoidHeartItems.TAINTED_BREAKTHROUGH.use(player.level(), player, InteractionHand.MAIN_HAND);
                int gained = Knowledge.of(minecraft, player.getUUID()).getInsights() - before;
                expect(gained >= 10 && gained <= 15, "A Tainted Breakthrough should give 10 to 15 insights, gave " + gained);
                expect(player.getMainHandItem().getCount() == 1, "Using one should take only one");
            });

            // An ampoule pours whole into a collector attuned to Contravoid, but never into one attuned to another aspect
            server.runOnServer(minecraft ->
            {
                var level = minecraft.overworld();
                var player = minecraft.getPlayerList().getPlayers().getFirst();
                var attuned = new BlockPos(8, -60, 8);
                var other = new BlockPos(10, -60, 8);
                for (var pos : new BlockPos[]{ attuned, other })
                    level.setBlockAndUpdate(pos, VoidHeartBlocks.RAVENOUS_COLLECTOR.defaultBlockState());
                ((RavenousCollectorTile) level.getBlockEntity(attuned)).storage().attune(EssenceRegistry.CONTRAVOID);
                ((RavenousCollectorTile) level.getBlockEntity(other)).storage().attune(EssenceRegistry.SUFFERING);

                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(VoidHeartItems.CONTRAVOID_AMPOULE, 3));
                for (var pos : new BlockPos[]{ attuned, other })
                    VoidHeartItems.CONTRAVOID_AMPOULE.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false)));
                int held = ((RavenousCollectorTile) level.getBlockEntity(attuned)).storage().amount();
                int wrong = ((RavenousCollectorTile) level.getBlockEntity(other)).storage().amount();
                expect(held == ContravoidAmpouleItem.AMOUNT, "An ampoule should pour " + ContravoidAmpouleItem.AMOUNT + " Contravoid into the attuned collector, it holds " + held);
                expect(wrong == 0, "An ampoule should pour nothing into a Suffering collector, it holds " + wrong);
                expect(player.getMainHandItem().getCount() == 2, "Only the poured ampoule should be used, " + player.getMainHandItem().getCount() + " left");
                level.removeBlock(attuned, false);
                level.removeBlock(other, false);
            });

            // A district generated for real holds caches whose barrels roll their theme's cache table, and sealed strongboxes
            server.runOnServer(minecraft ->
            {
                var level = VoidDaedalus.level(minecraft);
                int[] found = new int[2];
                for (int districtX = 0; districtX < 2; districtX++)
                    cachesIn(level, new DistrictPos(districtX, 0), found);
                System.out.println("[Insights] caches in two generated districts: " + found[0] + ", strongboxes: " + found[1]);
                expect(found[0] > 0, "Two districts should hold at least one cache");
                expect(found[1] > 20, "Two districts should hold a strongbox in most of their garrisons, found " + found[1]);
            });
        }
    }

    /** Somewhere inside the first dungeon of that size, as the chest would be. */
    private static Vec3 inside(DungeonSize size)
    {
        var origin = new DungeonAddress(size, DungeonTheme.CATHEDRAL, DungeonAddress.MIN_DIFFICULTY, 0).origin();
        var at = new Vec3(origin.getX() + 8.5, origin.getY(), origin.getZ() + 8.5);
        var found = DungeonAddress.at(origin.getX() + 8, origin.getZ() + 8);
        expect(found != null && found.size() == size, "The test spot should be inside a " + size + " dungeon, found " + found);
        return at;
    }

    private static Vec3 atDepth(int depth)
    {
        var origin = new DungeonAddress(DungeonSize.LARGE, DungeonTheme.CATHEDRAL, depth, 0).origin();
        return new Vec3(origin.getX() + 8.5, origin.getY(), origin.getZ() + 8.5);
    }

    private static int riches(LootTable table, ServerLevel level, Vec3 origin)
    {
        int found = 0;
        for (int roll = 0; roll < ROLLS; roll++)
        {
            var params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, origin).create(LootContextParamSets.CHEST);
            for (var stack : table.getRandomItems(params))
                if (stack.is(Items.DIAMOND) || stack.is(Items.GOLD_INGOT) || stack.is(Items.EMERALD) || stack.is(Items.AMETHYST_SHARD))
                    found += stack.getCount();
        }
        return found;
    }

    private static void checkShare(LootTable table, ServerLevel level, Vec3 origin, Item item, double least, double most, String what)
    {
        int found = 0;
        for (int roll = 0; roll < ROLLS; roll++)
        {
            var params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, origin).create(LootContextParamSets.CHEST);
            for (var stack : table.getRandomItems(params))
                if (stack.is(item))
                    found += stack.getCount();
        }
        double share = found / (double) ROLLS;
        System.out.println("[Insights] " + what + ": " + item + " in " + share + " of chests");
        expect(share >= least && share <= most, "Expected " + item + " in " + least + " to " + most + " of " + what + " chests, got " + share);
    }

    private static void cachesIn(ServerLevel level, DistrictPos district, int[] found)
    {
        int fromX = district.originX() >> 4;
        int fromZ = district.originZ() >> 4;
        int chunks = DistrictPos.SIZE >> 4;
        for (int cz = fromZ; cz < fromZ + chunks; cz++)
        {
            for (int cx = fromX; cx < fromX + chunks; cx++)
            {
                var chunk = level.getChunk(cx, cz);
                for (var entity : chunk.getBlockEntities().values())
                {
                    if (entity instanceof RandomizableContainerBlockEntity container && entity.getBlockState().is(Blocks.BARREL))
                    {
                        expect(rolls(container, "chests/daedalus_cache/"), "A barrel in the Daedalus at " + entity.getBlockPos() + " should roll a cache table, it rolls " + container.getLootTable());
                        found[0]++;
                    }
                    else if (entity instanceof DaedalusStrongboxTile strongbox)
                    {
                        expect(rolls(strongbox, "chests/daedalus_strongbox/"), "A strongbox at " + entity.getBlockPos() + " should roll a strongbox table, it rolls " + strongbox.getLootTable());
                        expect(entity.getBlockState().getValue(DaedalusStrongboxBlock.SEALED), "A strongbox at " + entity.getBlockPos() + " should start sealed");
                        found[1]++;
                    }
                }
            }
        }
    }

    private static boolean rolls(RandomizableContainerBlockEntity container, String folder)
    {
        var table = container.getLootTable();
        return table != null && table.identifier().getNamespace().equals(MODID) && table.identifier().getPath().startsWith(folder);
    }

    private static LootTable table(MinecraftServer minecraft, String path)
    {
        var table = minecraft.reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, Identifier.fromNamespaceAndPath(MODID, path)));
        expect(table != LootTable.EMPTY, "Missing loot table " + path);
        return table;
    }
}
