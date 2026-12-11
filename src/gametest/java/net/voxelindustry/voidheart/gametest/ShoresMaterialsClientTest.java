package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.shores.BlackBloodPoolBlock;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;
import net.voxelindustry.voidheart.common.curse.Corruption;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.world.shores.ShoresTerrain;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The Shores materials and where each is gathered: a glass bottle takes up a pool of black blood but not blood the Weeper's Veil spilled; the high
 * tide soaks the black glass it covers into tide glass, on random ticks and by the review command, but not glass under a block, glass inland of its
 * line, or any at low tide; a Standard a player kills drops pilgrim cloth; a Kiln Crucible broken with a pickaxe gives one of each. Takes pictures of
 * the soaked strand beside black glass and of the three in the hotbar.
 */
public class ShoresMaterialsClientTest implements FabricClientGameTest
{
    private static final int CHUNK_TIMEOUT_TICKS = 1200;
    private static final int SETTLE_TICKS        = 20;
    private static final int DOMINION            = 1;
    /** How far inland the wet blocks lie, well inside the tide zone, and the dry one, past its line. */
    private static final int WET = 12, DRY = ShoresTerrain.TIDE + 20;
    private static final int FAST_RANDOM_TICKS = 4096;
    private static final int SOAK_WAIT_TICKS   = 200;
    private static final int DROP_WAIT_TICKS   = 20;
    private static final int DROP_SEARCH       = 4;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            server.runCommand("voidheart shores weep calm 600");
            world.getConnection().waitForChunksRender();
            server.runCommand("gamemode spectator @a");
            var saved = context.computeOnClient(minecraft -> new ClientSettings(minecraft.options.getCameraType(), minecraft.gui.hud.isHidden()));
            try
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                hideGui(context, true);
                server.runCommand("execute as @a run voidheart shores enter " + DOMINION);
                context.waitTicks(SETTLE_TICKS);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                server.runCommand("voidheart shores tide low");

                var landing = VoidShores.landing(DOMINION);
                int x = landing.getX();
                String in = "execute in " + VoidShores.WORLD_KEY.identifier() + " run tp @a ";
                server.runCommand(in + aimedPose(x + 0.5, landing.getY() + 4, -WET + 0.5, x + 0.5, landing.getY(), -WET + 6.5));
                context.waitTicks(SETTLE_TICKS);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                int ground = server.computeOnServer(minecraft -> top(minecraft, x, -WET));
                server.runCommand(in + aimedPose(x + 0.5, ground + 1, -WET + 0.5, x + 0.5, ground, -WET + 6.5));
                server.runCommand("effect give @a minecraft:resistance 1000 3 true");
                server.runCommand("gamemode survival @a");
                context.waitTicks(2);

                // A bottle takes up a pool of black blood, raising corruption, but not blood the Veil spilled
                server.runOnServer(minecraft ->
                {
                    var shores = VoidShores.level(minecraft);
                    var player = player(minecraft);
                    var pool = (BlackBloodPoolBlock) ShoresContent.BLACK_BLOOD_POOL;
                    var wept = new BlockPos(x + 2, top(minecraft, x + 2, -WET) + 1, -WET);
                    var spilled = new BlockPos(x - 2, top(minecraft, x - 2, -WET) + 1, -WET);
                    shores.setBlockAndUpdate(wept, pool.placed(shores, wept));
                    shores.setBlockAndUpdate(spilled, pool.spilled(shores, spilled));
                    Corruption.set(player, 0);
                    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GLASS_BOTTLE, 2));
                    useOn(player, wept);
                    expect(count(minecraft, VoidHeartItems.BLACK_BLOOD) == 1, "A glass bottle used on a pool of black blood should fill with it");
                    expect(!shores.getBlockState(wept).is(ShoresContent.BLACK_BLOOD_POOL), "Bottling a pool should take it up");
                    expect(Corruption.get(player) > 0, "Bottling black blood should raise corruption");
                    useOn(player, spilled);
                    expect(count(minecraft, VoidHeartItems.BLACK_BLOOD) == 1, "Blood the Weeper's Veil spilled should not bottle");
                    expect(shores.getBlockState(spilled).is(ShoresContent.BLACK_BLOOD_POOL), "Spilled blood should stay where it lies");
                });

                // The low tide soaks nothing; the high tide soaks open glass under it, not glass under a block or past its line
                var open = server.computeOnServer(minecraft -> lay(minecraft, x, -WET - 2));
                var roofed = server.computeOnServer(minecraft -> lay(minecraft, x + 1, -WET - 2));
                var dry = server.computeOnServer(minecraft -> lay(minecraft, x, -DRY));
                server.runOnServer(minecraft -> VoidShores.level(minecraft).setBlockAndUpdate(roofed.above(), ShoresContent.SHORE_ROCK.defaultBlockState()));
                server.runCommand("execute as @a run voidheart shores soak 64");
                server.runOnServer(minecraft -> expect(is(minecraft, open, ShoresContent.BLACK_GLASS), "The low tide should soak no black glass"));
                server.runCommand("voidheart shores tide high");
                server.runCommand("execute as @a run voidheart shores soak 64");
                server.runOnServer(minecraft ->
                {
                    expect(is(minecraft, open, ShoresContent.TIDE_GLASS), "The high tide should soak open black glass it covers into tide glass");
                    expect(is(minecraft, roofed, ShoresContent.BLACK_GLASS), "Black glass under a block should not soak");
                    expect(is(minecraft, dry, ShoresContent.BLACK_GLASS), "Black glass inland of the tide's line should not soak");
                });
                var ticked = server.computeOnServer(minecraft -> lay(minecraft, x + 3, -WET - 2));
                server.runCommand("gamerule random_tick_speed " + FAST_RANDOM_TICKS);
                waitFor(context, server, SOAK_WAIT_TICKS, "Open black glass under the high tide should soak on its own", minecraft ->
                        is(minecraft, ticked, ShoresContent.TIDE_GLASS));
                server.runCommand("gamerule random_tick_speed 3");

                // Pilgrim cloth from a Standard a player kills, and one of each from a broken crucible
                var fallen = server.computeOnServer(minecraft ->
                {
                    var shores = VoidShores.level(minecraft);
                    var player = player(minecraft);
                    var standard = VoidHeartEntities.STANDARD.create(shores, EntitySpawnReason.COMMAND);
                    standard.snapTo(x + 0.5, top(minecraft, x, -WET - 5) + 1, -WET - 4.5, 0, 0);
                    shores.addFreshEntity(standard);
                    standard.hurtServer(shores, shores.damageSources().playerAttack(player), 10000);
                    return standard.blockPosition();
                });
                waitFor(context, server, DROP_WAIT_TICKS, "A Standard a player kills should drop pilgrim cloth", minecraft -> dropped(minecraft, fallen, VoidHeartItems.PILGRIM_CLOTH));
                server.runOnServer(minecraft -> VoidShores.level(minecraft).getEntitiesOfClass(ItemEntity.class, new AABB(fallen).inflate(DROP_SEARCH * 2)).forEach(ItemEntity::discard));
                var crucible = server.computeOnServer(minecraft ->
                {
                    var shores = VoidShores.level(minecraft);
                    var pos = new BlockPos(x - 3, top(minecraft, x - 3, -WET - 3) + 1, -WET - 3);
                    shores.setBlockAndUpdate(pos, ShoresContent.KILN_CRUCIBLE.defaultBlockState());
                    var player = player(minecraft);
                    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_PICKAXE));
                    expect(player.gameMode.destroyBlock(pos), "A survival player should break a Kiln Crucible with a pickaxe");
                    return pos;
                });
                waitFor(context, server, DROP_WAIT_TICKS, "A broken Kiln Crucible should give black blood, pilgrim cloth and tide glass", minecraft ->
                        dropped(minecraft, crucible, VoidHeartItems.BLACK_BLOOD) && dropped(minecraft, crucible, VoidHeartItems.PILGRIM_CLOTH)
                        && dropped(minecraft, crucible, ShoresContent.TIDE_GLASS.asItem()));

                // Pictures: a patch of tide glass beside black glass from just over it, then the three in the hotbar
                server.runOnServer(minecraft ->
                {
                    for (int dx = 0; dx < 4; dx++)
                    {
                        for (int dz = 0; dz < 3; dz++)
                        {
                            var shores = VoidShores.level(minecraft);
                            int gx = x - 4 + dx, gz = -WET - 8 - dz;
                            var pos = new BlockPos(gx, top(minecraft, gx, gz), gz);
                            shores.setBlockAndUpdate(pos, (dx < 2 ? ShoresContent.TIDE_GLASS : ShoresContent.BLACK_GLASS).defaultBlockState());
                        }
                    }
                    var player = player(minecraft);
                    player.getInventory().clearContent();
                    player.getInventory().add(new ItemStack(VoidHeartItems.BLACK_BLOOD, 3));
                    player.getInventory().add(new ItemStack(VoidHeartItems.PILGRIM_CLOTH, 5));
                    player.getInventory().add(new ItemStack(ShoresContent.TIDE_GLASS, 12));
                });
                server.runCommand("voidheart shores tide low");
                server.runCommand("gamemode spectator @a");
                server.runCommand(in + aimedPose(x - 2 + 0.5, ground + 3, -WET - 5 + 0.5, x - 2 + 0.5, ground, -WET - 9 + 0.5));
                context.waitTicks(SETTLE_TICKS);
                context.takeScreenshot("shores-materials-tide-glass");
                server.runCommand("gamemode survival @a");
                hideGui(context, false);
                context.waitTicks(5);
                context.takeScreenshot("shores-materials-hotbar");
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static int top(MinecraftServer minecraft, int x, int z)
    {
        return VoidShores.level(minecraft).getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
    }

    /** Lays black glass as the top block of a column, open to the sky. */
    private static BlockPos lay(MinecraftServer minecraft, int x, int z)
    {
        var pos = new BlockPos(x, top(minecraft, x, z), z);
        VoidShores.level(minecraft).setBlockAndUpdate(pos, ShoresContent.BLACK_GLASS.defaultBlockState());
        return pos;
    }

    private static boolean is(MinecraftServer minecraft, BlockPos pos, Block block)
    {
        return VoidShores.level(minecraft).getBlockState(pos).is(block);
    }

    private static boolean dropped(MinecraftServer minecraft, BlockPos near, Item item)
    {
        ServerLevel shores = VoidShores.level(minecraft);
        return !shores.getEntitiesOfClass(ItemEntity.class, new AABB(near).inflate(DROP_SEARCH), entity -> entity.getItem().is(item)).isEmpty();
    }

    private static int count(MinecraftServer minecraft, Item item)
    {
        int count = 0;
        for (var stack : player(minecraft).getInventory())
        {
            if (stack.is(item))
                count += stack.getCount();
        }
        return count;
    }
}
