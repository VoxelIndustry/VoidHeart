package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.HitResult;
import net.voxelindustry.voidheart.client.screen.LeafScreen;
import net.voxelindustry.voidheart.common.content.atelier.AtelierContent;
import net.voxelindustry.voidheart.common.content.atelier.AtelierPropBlock;
import net.voxelindustry.voidheart.common.content.shores.FolioItem;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.PilgrimState;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import net.voxelindustry.voidheart.common.world.atelier.AtelierProp;
import net.voxelindustry.voidheart.common.world.shores.ShoresFolio;
import net.voxelindustry.voidheart.common.world.shores.ShoresLanding;
import net.voxelindustry.voidheart.common.world.shores.ShoresPlan;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The atelier's maker's folios on the Shores: the review command stands the player by each; using the camp's lectern opens its leaf and gives one
 * folio, a second use none, and a survival player can't break the lectern; using the folio opens its leaf again; opening the chest holding a pilgrim's
 * notes slips them into the pack and opens the chest as ever; the sealed dais's lecterns give the last two. Takes pictures of a leaf, the dais and the
 * folios in the hotbar.
 */
public class ShoresFolioClientTest implements FabricClientGameTest
{
    private static final int CHUNK_TIMEOUT_TICKS = 1200;
    private static final int SETTLE_TICKS        = 20;
    private static final int READ_TICKS          = 40;
    /** The dais is pictured from over the hall's floor, high enough to see both lecterns over its edge. */
    private static final int DAIS_VIEW_UP = 3, DAIS_VIEW_BACK = 11;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            server.runCommand("voidheart shores weep calm 600");
            world.getConnection().waitForChunksRender();
            server.runCommand("gamemode survival @a");
            var saved = context.computeOnClient(minecraft -> new ClientSettings(minecraft.options.getCameraType(), minecraft.gui.hud.isHidden()));
            try
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                hideGui(context, true);

                long seed = server.computeOnServer(minecraft -> VoidShores.level(minecraft).getSeed());
                var plan = ShoresPlan.of(seed);
                String in = "execute in " + VoidShores.WORLD_KEY.identifier() + " run tp @a ";

                int[] study = ShoresFolio.STUDY.site(plan);
                stand(context, () -> world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS), server, ShoresFolio.STUDY, study);
                server.runOnServer(minecraft ->
                {
                    var shores = VoidShores.level(minecraft);
                    expect(shores.getBlockState(pos(study)).is(AtelierContent.prop(AtelierProp.CHAINED_LECTERN)), "The study's folio should lie on the pavilion's lectern");
                    useOn(player(minecraft), pos(study));
                });
                waitForClient(context, READ_TICKS, "Using the lectern should open its folio's leaf", minecraft -> minecraft.gui.screen() instanceof LeafScreen);
                server.runOnServer(minecraft -> expect(count(minecraft, ShoresFolio.STUDY) == 1, "Using the lectern should give one study folio"));
                context.takeScreenshot("shores-folio-study-leaf");
                context.runOnClient(minecraft -> minecraft.gui.setScreen(null));

                server.runOnServer(minecraft ->
                {
                    var player = player(minecraft);
                    useOn(player, pos(study));
                    expect(count(minecraft, ShoresFolio.STUDY) == 1, "Using the lectern again should give no second folio");
                    expect(!player.gameMode.destroyBlock(pos(study)), "A survival player should not break a folio's lectern");
                    expect(VoidShores.level(minecraft).getBlockState(pos(study)).is(AtelierContent.prop(AtelierProp.CHAINED_LECTERN)), "The lectern should still stand");
                });
                context.waitTicks(10);
                context.runOnClient(minecraft -> minecraft.gui.setScreen(null));

                // Held up to the open sky at the camp's edge, clear of any lectern, the folio is used by hand
                var camp = plan.camp(ShoresLanding.SEALED);
                int[] edge = camp.entrance();
                server.runCommand(in + (edge[0] + 0.5) + " " + camp.level() + " " + (edge[2] + 0.5) + " 90 -90");
                server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, FolioItem.of(ShoresFolio.WORKSHOP)));
                waitForClient(context, SETTLE_TICKS, "The client should hold the workshop folio, looking up at open sky", minecraft ->
                        minecraft.player.getMainHandItem().get(VoidHeartDataComponents.FOLIO) == ShoresFolio.WORKSHOP && minecraft.hitResult != null
                        && minecraft.hitResult.getType() == HitResult.Type.MISS);
                context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
                waitForClient(context, READ_TICKS, "Using a folio should open its leaf", minecraft -> minecraft.gui.screen() instanceof LeafScreen);
                expectClient(context, "A workshop folio should be named for its leaf",
                        minecraft -> minecraft.player.getMainHandItem().getHoverName().getString().equals("Folio: The Frame"));
                context.runOnClient(minecraft -> minecraft.gui.setScreen(null));
                server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY));

                server.runCommand("gamemode creative @a");
                int[] chest = ShoresFolio.WEEPER.site(plan);
                stand(context, () -> world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS), server, ShoresFolio.WEEPER, chest);
                server.runOnServer(minecraft -> useOn(player(minecraft), pos(chest)));
                context.waitTicks(10);
                server.runOnServer(minecraft ->
                {
                    var player = player(minecraft);
                    expect(count(minecraft, ShoresFolio.WEEPER) == 1, "Opening the wreck's chest should slip the Weeper's folio into the pack");
                    expect(player.containerMenu != player.inventoryMenu, "The folio's chest should still open");
                    player.closeContainer();
                });
                context.waitTicks(10);

                for (var folio : new ShoresFolio[] { ShoresFolio.TEST, ShoresFolio.BREAKING })
                {
                    int[] lectern = folio.site(plan);
                    stand(context, () -> world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS), server, folio, lectern);
                    server.runOnServer(minecraft ->
                    {
                        var state = VoidShores.level(minecraft).getBlockState(pos(lectern));
                        expect(state.is(AtelierContent.prop(AtelierProp.CHAINED_LECTERN)) && state.getValue(AtelierPropBlock.FACING) == Direction.SOUTH,
                                "The " + folio.getSerializedName() + " folio should lie on a lectern on the sealed dais, facing the hall");
                        useOn(player(minecraft), pos(lectern));
                    });
                    waitForClient(context, READ_TICKS, "Using a dais lectern should open its leaf", minecraft -> minecraft.gui.screen() instanceof LeafScreen);
                    server.runOnServer(minecraft -> expect(count(minecraft, folio) == 1, "Using a dais lectern should give its folio"));
                    if (folio == ShoresFolio.BREAKING)
                        context.takeScreenshot("shores-folio-breaking-leaf");
                    context.runOnClient(minecraft -> minecraft.gui.setScreen(null));
                }
                server.runOnServer(minecraft -> expect(PilgrimState.get(minecraft).has(player(minecraft).getUUID(), ShoresFolio.BREAKING),
                        "The breaking folio should be kept as taken"));

                hideGui(context, false);
                context.waitTicks(5);
                context.takeScreenshot("shores-folio-hotbar");

                hideGui(context, true);
                server.runCommand("gamemode spectator @a");
                int[] before = plan.citadel(ShoresLanding.SEALED).beforeThrone();
                server.runCommand(in + aimedPose(before[0] + 0.5, before[1] + DAIS_VIEW_UP, before[2] + DAIS_VIEW_BACK, before[0] + 0.5, before[1] + 0.5, before[2] - 1));
                context.waitTicks(SETTLE_TICKS);
                context.takeScreenshot("shores-folio-dais");
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    /** Stands the player by a folio with its review command, waits for the land round it, and checks they stand near it. */
    private static void stand(ClientGameTestContext context, Runnable waitForChunks, TestServerContext server, ShoresFolio folio, int[] site)
    {
        server.runCommand("execute as @a run voidheart shores folio " + folio.getSerializedName());
        context.waitTicks(SETTLE_TICKS);
        waitForChunks.run();
        server.runOnServer(minecraft ->
        {
            var at = player(minecraft).blockPosition();
            expect(player(minecraft).level() == VoidShores.level(minecraft) && Math.abs(at.getX() - site[0]) <= 3 && Math.abs(at.getZ() - site[2]) <= 3,
                    "The folio command should stand the player by the " + folio.getSerializedName() + " folio, not at " + at.toShortString());
        });
    }

    private static int count(MinecraftServer minecraft, ShoresFolio folio)
    {
        int count = 0;
        for (var stack : player(minecraft).getInventory())
        {
            if (stack.get(VoidHeartDataComponents.FOLIO) == folio)
                count += stack.getCount();
        }
        return count;
    }

    private static BlockPos pos(int[] at)
    {
        return new BlockPos(at[0], at[1], at[2]);
    }
}
