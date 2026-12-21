package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.HopperMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;
import net.voxelindustry.voidheart.common.content.shores.mark.AlmsBowlBlock;
import net.voxelindustry.voidheart.common.content.shores.mark.AlmsTableBlock;
import net.voxelindustry.voidheart.common.content.shores.mark.PaleUrnBlock;
import net.voxelindustry.voidheart.common.content.shores.mark.PaleUrnTile;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.AlmonerPattern;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.BitingCoin;
import net.voxelindustry.voidheart.common.world.shores.AlmsGreed;
import net.voxelindustry.voidheart.common.world.shores.AlmsShrine;
import net.voxelindustry.voidheart.common.world.shores.ShoresPilgrim;
import net.voxelindustry.voidheart.common.world.shores.ShoresPlan;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;

import java.util.Comparator;
import java.util.Objects;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The Almoner's marks for review: an alms table, a pale dais up a flight of steps, a long stone table across it set with heaped bowls, and a back wall with
 * a lintel on two posts over the urn. The first stack taken from the urn is free; another soon after makes a bowl fling biting coins round the taker,
 * which bite whoever stays on them and miss whoever steps clear. A while later a take is free again, the bowl heaps again on its own, and no hopper draws
 * from the urn.
 */
public class ShoresAlmsClientTest implements FabricClientGameTest
{
    private static final int CHUNK_TIMEOUT_TICKS = 1200;
    private static final int SETTLE_TICKS        = 20;
    /** How long a flung handful takes to land, and to snap once landed, with slack. */
    private static final int LAND_TICKS          = AlmonerPattern.flight(AlmsGreed.COINS) + 4;
    private static final int SNAP_TICKS          = AlmonerPattern.flight(AlmsGreed.COINS) + AlmsGreed.LIES + 20;
    /** How long a hopper under the urn is given to draw from it. */
    private static final int HOPPER_TICKS        = 60;

    private static final String IN_SHORES = "execute in " + VoidShores.WORLD_KEY.identifier() + " run ";

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            server.runCommand("voidheart shores weep calm 600");
            server.runCommand("difficulty normal");
            world.getConnection().waitForChunksRender();
            var saved = saveClient(context);
            try
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                var plan = server.computeOnServer(minecraft -> ShoresPlan.of(VoidShores.level(minecraft).getSeed()));
                int dominion = plan.dominionOf(ShoresPilgrim.ALMONER);
                var marks = plan.marks(dominion).marks();
                expect(!marks.isEmpty(), "The Almoner's dominion " + dominion + " should have marks");
                for (var each : marks)
                    expect(each instanceof AlmsShrine, "Every mark of the Almoner's should be an alms table, not " + each);
                // The one with the most bowls
                var shrine = (AlmsShrine) marks.stream().max(Comparator.comparingInt(each -> ((AlmsShrine) each).bowls().size())).orElseThrow();
                int index = marks.indexOf(shrine);
                int dais = shrine.dais();
                var head = shrine.head();
                var right = head.getClockWise();
                var urn = new BlockPos(shrine.urn()[0], shrine.urn()[1], shrine.urn()[2]);
                int[] entry = shrine.entry();
                int[] before = shrine.beforeUrn();
                int[] top = shrine.step(1);
                double midX = shrine.x() + 0.5, midZ = shrine.z() + 0.5;

                server.runCommand("gamemode spectator @a");
                server.runCommand("execute as @a run voidheart shores mark " + dominion + " " + index);
                context.waitTicks(SETTLE_TICKS);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                server.runCommand("execute as @a run voidheart shores fret stop");
                server.runCommand("voidheart shores tide low");
                hideGui(context, true);

                // Laid: the flight, the table under each heaped bowl, the urn sealed under its lintel and the back wall behind it
                server.runOnServer(minecraft ->
                {
                    var level = VoidShores.level(minecraft);
                    for (int step = 1; step <= shrine.rise(); step++)
                    {
                        int[] block = shrine.step(step);
                        var state = level.getBlockState(new BlockPos(block[0], block[1], block[2]));
                        expect(state.is(ShoresContent.PALE_ASHLAR_STAIRS) && state.getValue(StairBlock.FACING) == head,
                                "Step " + step + " should climb " + head + ", not " + state);
                    }
                    for (int[] bowl : shrine.bowls())
                    {
                        var pos = new BlockPos(bowl[0], bowl[1], bowl[2]);
                        expect(AlmsBowlBlock.heaped(level.getBlockState(pos)), "A heaped bowl should stand at " + pos + ", not " + level.getBlockState(pos));
                        var table = level.getBlockState(pos.below());
                        expect(table.is(ShoresContent.ALMS_TABLE) && table.getValue(AlmsTableBlock.FACING) == head.getOpposite(),
                                "The table should stand under a bowl, its front toward the flight, not " + table);
                    }
                    var urnState = level.getBlockState(urn);
                    expect(urnState.is(ShoresContent.PALE_URN) && !urnState.getValue(PaleUrnBlock.OPEN), "A sealed urn should stand at " + urn + ", not " + urnState);
                    expect(level.getBlockState(urn.above(AlmsShrine.WALL - 1)).is(ShoresContent.RUNE_CUT_ASHLAR), "The lintel's rune should hang over the urn");
                    expect(level.getBlockState(urn.relative(head)).is(ShoresContent.PALE_ASHLAR), "The back wall should stand behind the urn");
                    var tile = (PaleUrnTile) Objects.requireNonNull(level.getBlockEntity(urn));
                    expect(tile.isAlms(), "The urn should know it stands on an alms table");
                });

                // The shrine before its flight, from above, the table close to and the urn under its lintel
                double frontX = entry[0] + 0.5 - head.getStepX() * 4 + right.getStepX() * 3, frontZ = entry[2] + 0.5 - head.getStepZ() * 4 + right.getStepZ() * 3;
                server.runCommand(IN_SHORES + "tp @a " + aimedPose(frontX, entry[1] + 2.5, frontZ, midX, dais + 1.5, midZ));
                context.waitTicks(SETTLE_TICKS);
                context.takeScreenshot("shores-alms-foot");
                server.runCommand(IN_SHORES + "tp @a " + aimedPose(midX - head.getStepX() * 11 + right.getStepX() * 8, dais + 8, midZ - head.getStepZ() * 11
                                                                    + right.getStepZ() * 8, midX, dais, midZ));
                context.waitTicks(SETTLE_TICKS);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                context.takeScreenshot("shores-alms-above");
                int[] bowl0 = shrine.bowls().get(shrine.bowls().size() / 2);
                server.runCommand(IN_SHORES + "tp @a " + aimedPose(bowl0[0] + 0.5 - head.getStepX() * 2.2 + right.getStepX() * 0.6, dais + 1.3,
                        bowl0[2] + 0.5 - head.getStepZ() * 2.2 + right.getStepZ() * 0.6, bowl0[0] + 0.5, bowl0[1] + 0.3, bowl0[2] + 0.5));
                context.waitTicks(SETTLE_TICKS);
                context.takeScreenshot("shores-alms-table");
                server.runCommand(IN_SHORES + "tp @a " + aimedPose(before[0] + 0.5 - head.getStepX() * 0.6 + right.getStepX() * 1.4, dais + 1.2,
                        before[2] + 0.5 - head.getStepZ() * 0.6 + right.getStepZ() * 1.4, urn.getX() + 0.5, urn.getY() + 0.8, urn.getZ() + 0.5));
                context.waitTicks(SETTLE_TICKS);
                context.takeScreenshot("shores-alms-urn");

                // In survival before the urn, the throne's light just gone past: the first take is free
                String atUrn = IN_SHORES + "tp @a " + aimedPose(before[0] + 0.5, before[1], before[2] + 0.5, urn.getX() + 0.5, urn.getY() + 0.5, urn.getZ() + 0.5);
                survive(server);
                server.runCommand(atUrn);
                context.waitTicks(2);
                take(server, urn);
                context.waitTicks(LAND_TICKS);
                expect(server.computeOnServer(minecraft -> coins(minecraft) == 0 && spent(minecraft, shrine) == 0), "The first take should be free");

                // Taken again at once, a bowl flings a handful round the taker, which bites them standing there
                float health = server.computeOnServer(minecraft -> player(minecraft).getHealth());
                take(server, urn);
                server.runOnServer(minecraft -> player(minecraft).closeContainer());
                waitFor(context, server, LAND_TICKS, "Greed should make a bowl fling a whole handful round the taker", minecraft -> coins(minecraft) == AlmsGreed.COINS);
                System.out.println("[ShoresAlms] shrine " + index + " of dominion " + dominion + ", " + server.computeOnServer(ShoresAlmsClientTest::coins)
                                   + " coins flung of " + AlmsGreed.COINS);
                expect(server.computeOnServer(minecraft -> spent(minecraft, shrine)) == 1, "One bowl should lie empty after flinging");
                waitForClient(context, SETTLE_TICKS, "The urn should have closed on the client", minecraft -> minecraft.gui.screen() == null);
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK));
                context.takeScreenshot("shores-alms-flung");
                context.waitTicks(AlmsGreed.LIES - AlmonerPattern.OPENS / 2);
                context.takeScreenshot("shores-alms-opening");
                waitFor(context, server, SNAP_TICKS, "The coin under a taker who stays should bite them",
                        minecraft -> player(minecraft).getHealth() <= health - AlmsGreed.BITE + 0.5F);
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                waitFor(context, server, SNAP_TICKS, "The handful should be gone once it has snapped", minecraft -> coins(minecraft) == 0);

                // Taken a third time, the taker steps down to the flight's top before the coins snap, and is spared
                server.runOnServer(minecraft -> player(minecraft).setHealth(player(minecraft).getMaxHealth()));
                take(server, urn);
                server.runOnServer(minecraft -> player(minecraft).closeContainer());
                server.runCommand(IN_SHORES + "tp @a " + aimedPose(top[0] + 0.5, top[1] + 1, top[2] + 0.5, before[0] + 0.5, dais, before[2] + 0.5));
                waitFor(context, server, LAND_TICKS, "Greed again should fling another whole handful", minecraft -> coins(minecraft) == AlmsGreed.COINS);
                expect(server.computeOnServer(minecraft -> spent(minecraft, shrine)) == Math.min(2, shrine.bowls().size()), "A second bowl should lie empty");
                waitFor(context, server, SNAP_TICKS, "The handful should snap and go", minecraft -> coins(minecraft) == 0);
                expect(server.computeOnServer(minecraft -> player(minecraft).getHealth() >= player(minecraft).getMaxHealth()),
                        "A taker who stepped clear should be spared");

                // A minute on, a take is free again
                server.runCommand("gamemode creative @a");
                context.waitTicks(AlmsGreed.WINDOW);
                survive(server);
                server.runCommand(atUrn);
                context.waitTicks(2);
                take(server, urn);
                server.runOnServer(minecraft -> player(minecraft).closeContainer());
                context.waitTicks(LAND_TICKS);
                expect(server.computeOnServer(minecraft -> coins(minecraft) == 0), "A take a minute after the last should be free");

                // No hopper draws from the urn
                server.runCommand("gamemode creative @a");
                int held = server.computeOnServer(minecraft -> total(minecraft, urn));
                server.runOnServer(minecraft -> VoidShores.level(minecraft).setBlockAndUpdate(urn.below(), Blocks.HOPPER.defaultBlockState()));
                context.waitTicks(HOPPER_TICKS);
                expect(server.computeOnServer(minecraft -> total(minecraft, urn)) == held, "A hopper should draw nothing from an alms table's urn");
                server.runOnServer(minecraft ->
                {
                    var level = VoidShores.level(minecraft);
                    level.setBlockAndUpdate(urn.below(), ShoresContent.PALE_FLAGSTONE.defaultBlockState());
                });

                // The bowls flung from heap again on their own
                waitFor(context, server, AlmsGreed.REFILL, "A bowl flung from should heap again", minecraft -> spent(minecraft, shrine) == 0);
                server.runCommand("execute as @a run voidheart shores mark urn reset");
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    /** Survival, with corruption cleared and the throne's light just gone past, so nothing but the bowls bites. */
    private static void survive(TestServerContext server)
    {
        server.runCommand("gamemode survival @a");
        server.runCommand("voidheart corruption set 0 @a");
        server.runCommand("execute as @a run voidheart shores sight 100");
        server.runOnServer(minecraft -> player(minecraft).setHealth(player(minecraft).getMaxHealth()));
    }

    /** Opens the urn if it isn't open and moves its first stack into the player's pack, as a shift-click does. */
    private static void take(TestServerContext server, BlockPos urn)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            if (!(player.containerMenu instanceof HopperMenu))
                useOn(player, urn);
            expect(player.containerMenu instanceof HopperMenu, "Using the urn should open it, not " + player.containerMenu);
            var menu = player.containerMenu;
            for (int slot = 0; slot < PaleUrnTile.SIZE; slot++)
            {
                if (!menu.getSlot(slot).getItem().isEmpty())
                {
                    menu.clicked(slot, InputConstants.MOUSE_BUTTON_LEFT, ContainerInput.QUICK_MOVE, player);
                    // Put back in from the pack, so the urn never runs dry; putting in is never a take
                    for (int back = PaleUrnTile.SIZE; back < menu.slots.size(); back++)
                    {
                        ItemStack stack = menu.getSlot(back).getItem();
                        if (!stack.isEmpty())
                        {
                            menu.clicked(back, InputConstants.MOUSE_BUTTON_LEFT, ContainerInput.QUICK_MOVE, player);
                            break;
                        }
                    }
                    return;
                }
            }
            throw new AssertionError("The urn should hold something to take");
        });
    }

    private static int coins(MinecraftServer minecraft)
    {
        var player = player(minecraft);
        return VoidShores.level(minecraft).getEntitiesOfClass(BitingCoin.class, new AABB(player.blockPosition()).inflate(8)).size();
    }

    private static int spent(MinecraftServer minecraft, AlmsShrine shrine)
    {
        int spent = 0;
        for (int[] bowl : shrine.bowls())
            if (!AlmsBowlBlock.heaped(VoidShores.level(minecraft).getBlockState(new BlockPos(bowl[0], bowl[1], bowl[2]))))
                spent++;
        return spent;
    }

    private static int total(MinecraftServer minecraft, BlockPos urn)
    {
        var tile = (PaleUrnTile) Objects.requireNonNull(VoidShores.level(minecraft).getBlockEntity(urn));
        int total = 0;
        for (int slot = 0; slot < tile.getContainerSize(); slot++)
            total += tile.getItem(slot).getCount();
        return total;
    }
}
