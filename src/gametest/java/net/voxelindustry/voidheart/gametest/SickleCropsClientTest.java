package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.glebe.GlebeContent;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/** The sickle used on a ripe crop, nether wart or cocoa pod reaps it and plants it back, wearing by one; what is still growing it leaves alone. */
public class SickleCropsClientTest implements FabricClientGameTest
{
    private static final BlockPos WHEAT  = new BlockPos(0, FLAT_FEET, 0);
    private static final BlockPos YOUNG  = new BlockPos(6, FLAT_FEET, 0);
    private static final BlockPos CARROT = new BlockPos(12, FLAT_FEET, 0);
    private static final BlockPos WART   = new BlockPos(18, FLAT_FEET, 0);
    private static final BlockPos COCOA  = new BlockPos(24, FLAT_FEET, 0);

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var saved = saveClient(context);
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            try
            {
                world.getConnection().waitForChunksRender();
                freezeTime(server, "noon");
                server.runCommand("gamemode survival @a");
                server.runCommand("gamerule spawn_mobs false");
                server.runCommand("gamerule random_tick_speed 0");
                for (var pos : new BlockPos[] { WHEAT, YOUNG, CARROT })
                    set(server, pos.below(), "farmland[moisture=7]");
                set(server, WART.below(), "soul_sand");
                set(server, COCOA.north(), "jungle_log");
                set(server, WHEAT, "wheat[age=7]");
                set(server, YOUNG, "wheat[age=6]");
                set(server, CARROT, "carrots[age=7]");
                set(server, WART, "nether_wart[age=3]");
                set(server, COCOA, "cocoa[age=2,facing=north]");
                server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(GlebeContent.SICKLE)));

                // By hand, through the client
                aimFrom(context, server, 0.5, FLAT_FEET, -2.5, 0.5, FLAT_FEET + 0.5, 0.5);
                rightClick(context);
                context.waitTicks(5);
                context.takeScreenshot("sickle-crops-wheat");
                expect(is(server, WHEAT, "wheat", "age=0"), "the wheat wasn't planted back");
                expect(dropped(server, WHEAT, Items.WHEAT) == 1, "the wheat gave no wheat");
                expect(worn(server) == 1, "one crop wore the sickle by " + worn(server));

                server.runOnServer(minecraft ->
                {
                    for (var pos : new BlockPos[] { WHEAT, YOUNG, CARROT, WART, COCOA })
                        useOn(player(minecraft), pos);
                });
                context.waitTicks(3);
                expect(dropped(server, WHEAT, Items.WHEAT) == 1, "the wheat just planted back was reaped");
                expect(is(server, YOUNG, "wheat", "age=6"), "the sickle took growing wheat");
                expect(is(server, CARROT, "carrots", "age=0"), "the carrots weren't planted back");
                expect(dropped(server, CARROT, Items.CARROT) >= 1, "the carrots gave none");
                expect(is(server, WART, "nether_wart", "age=0"), "the nether wart wasn't planted back");
                expect(dropped(server, WART, Items.NETHER_WART) >= 1, "the nether wart gave none");
                expect(is(server, COCOA, "cocoa", "age=0") && is(server, COCOA, "cocoa", "facing=north"), "the cocoa wasn't planted back on its log");
                expect(dropped(server, COCOA, Items.COCOA_BEANS) == 2, "the cocoa gave " + dropped(server, COCOA, Items.COCOA_BEANS) + " beans");
                expect(worn(server) == 4, "four crops wore the sickle by " + worn(server));

                // From the off hand it wears itself, not what the main hand holds
                set(server, CARROT, "carrots[age=7]");
                server.runOnServer(minecraft ->
                {
                    var player = player(minecraft);
                    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
                    player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(GlebeContent.SICKLE));
                    player.gameMode.useItemOn(player, player.level(), player.getOffhandItem(), InteractionHand.OFF_HAND,
                            new BlockHitResult(Vec3.atCenterOf(CARROT), Direction.UP, CARROT, false));
                });
                expect(is(server, CARROT, "carrots", "age=0"), "the sickle in the off hand didn't reap");
                expect(worn(server) == 0, "the sickle in the off hand wore what the main hand held");
                expect(server.computeOnServer(minecraft -> player(minecraft).getOffhandItem().getDamageValue()) == 1, "the sickle in the off hand didn't wear");
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static void set(TestServerContext server, BlockPos pos, String block)
    {
        server.runCommand("setblock " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + " " + block);
    }

    private static boolean is(TestServerContext server, BlockPos pos, String block, String property)
    {
        var state = server.computeOnServer(minecraft -> minecraft.overworld().getBlockState(pos).toString());
        return state.contains("minecraft:" + block + "}") && state.contains(property);
    }

    private static int dropped(TestServerContext server, BlockPos pos, Item item)
    {
        return server.computeOnServer(minecraft -> minecraft.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(2),
                entity -> entity.getItem().is(item)).stream().mapToInt(entity -> entity.getItem().getCount()).sum());
    }

    private static int worn(TestServerContext server)
    {
        return server.computeOnServer(minecraft -> player(minecraft).getMainHandItem().getDamageValue());
    }
}
