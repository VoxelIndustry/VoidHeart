package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.voxelindustry.voidheart.common.content.atelier.AtelierContent;
import net.voxelindustry.voidheart.common.content.atelier.AtelierPropBlock;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;
import net.voxelindustry.voidheart.common.world.atelier.AtelierProp;
import net.voxelindustry.voidheart.common.world.shores.ShoresCamp;
import net.voxelindustry.voidheart.common.world.shores.ShoresLanding;
import net.voxelindustry.voidheart.common.world.shores.ShoresPlan;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The camp in the Shores' sealed dominion: the review command stands the player at its west edge, its fire lies cold, its pavilion's ridge, lectern,
 * telescope and lamps stand where its plan lays them, unlit. Takes pictures of it from the west, from above, into the pavilion and inside it, of the tent,
 * the workshop and the sighting post.
 */
public class ShoresCampClientTest implements FabricClientGameTest
{
    private static final int    CHUNK_TIMEOUT_TICKS = 1200;
    private static final int    SETTLE_TICKS        = 20;
    private static final double EYE                 = 1.6;
    /** The pavilion's ridge runs over the lectern's column two blocks east, four over the floor. */
    private static final int    RIDGE_EAST = 2, RIDGE_UP = 4;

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

                long seed = server.computeOnServer(minecraft -> VoidShores.level(minecraft).getSeed());
                var camp = ShoresPlan.of(seed).camp(ShoresLanding.SEALED);
                int level = camp.level();
                String in = "execute in " + VoidShores.WORLD_KEY.identifier() + " run tp @a ";

                server.runCommand("execute as @a run voidheart shores camp");
                context.waitTicks(SETTLE_TICKS);
                var entrance = camp.entrance();
                server.runOnServer(minecraft ->
                {
                    var player = player(minecraft);
                    expect(player.level() == VoidShores.level(minecraft) && player.blockPosition().getX() == entrance[0] && player.blockPosition().getZ() == entrance[2],
                            "The camp command should stand the player at the camp's west edge");
                });
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);

                var fire = camp.fire();
                var lectern = camp.folios().getFirst();
                var drafting = camp.folios().get(1);
                var telescope = camp.telescope();
                look(context, server, in, entrance[0] - 14.5, level + EYE + 1, entrance[2] + 0.5, fire[0] + 0.5, level + 1, fire[2] + 0.5);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                server.runOnServer(minecraft ->
                {
                    var shores = VoidShores.level(minecraft);
                    var fireState = shores.getBlockState(pos(fire));
                    expect(fireState.is(Blocks.CAMPFIRE) && !fireState.getValue(CampfireBlock.LIT), "The camp's fire should lie cold");
                    expect(shores.getBlockState(pos(lectern)).is(AtelierContent.prop(AtelierProp.CHAINED_LECTERN)), "The pavilion's lectern should stand where its folio lies");
                    expect(shores.getBlockState(pos(telescope)).is(AtelierContent.prop(AtelierProp.TELESCOPE_TRIPOD)), "The telescope should stand on the sighting post");
                    var lamp = shores.getBlockState(new BlockPos(lectern[0] + 4, level, lectern[2] + 5));
                    expect(lamp.is(AtelierContent.prop(AtelierProp.LAMP_STANDARD)) && !lamp.getValue(AtelierPropBlock.LIT), "The pavilion's lamp should stand unlit");
                    expect(shores.getBlockState(new BlockPos(lectern[0] + RIDGE_EAST, level + RIDGE_UP, lectern[2])).is(ShoresContent.FIELD_CANVAS_SLAB),
                            "The pavilion's ridge should run over its middle");
                    expect(shores.getBlockState(new BlockPos(entrance[0], level - 1, entrance[2])).isSolid(), "The camp's pad should be ground to stand on");
                });
                context.takeScreenshot("shores-camp-approach");

                double middleX = camp.west() + ShoresCamp.WIDTH / 2.0;
                double middleZ = -(ShoresCamp.SOUTH + ShoresCamp.DEPTH / 2.0);
                look(context, server, in, camp.west() - 6, level + 26, -(ShoresCamp.SOUTH - 6), middleX, level, middleZ);
                context.takeScreenshot("shores-camp-above");

                double ridgeX = lectern[0] + RIDGE_EAST + 0.5;
                look(context, server, in, ridgeX, level + EYE, -(ShoresCamp.SOUTH + 15.5), ridgeX, level + 1.5, lectern[2] - 6);
                context.takeScreenshot("shores-camp-pavilion");
                look(context, server, in, ridgeX, level + EYE, -(ShoresCamp.SOUTH + 21.5), ridgeX - 1, level + 0.6, lectern[2] - 5);
                context.takeScreenshot("shores-camp-study");

                look(context, server, in, camp.west() + 5.5, level + EYE, -(ShoresCamp.SOUTH + 16.5), camp.west() + 5.5, level + 0.6, -(ShoresCamp.SOUTH + 7.5));
                context.takeScreenshot("shores-camp-tent");

                look(context, server, in, drafting[0] + 3.5, level + EYE + 0.5, drafting[2] + 6.5, drafting[0] + 2.5, level + 0.6, drafting[2] - 2);
                context.takeScreenshot("shores-camp-workshop");

                look(context, server, in, telescope[0] + 4.5, level + EYE + 0.8, telescope[2] + 4.5, telescope[0] - 1.5, level + 0.8, telescope[2] - 1.5);
                context.takeScreenshot("shores-camp-sighting");
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static BlockPos pos(int[] at)
    {
        return new BlockPos(at[0], at[1], at[2]);
    }

    private static void look(ClientGameTestContext context, TestServerContext server, String in, double x, double y, double z, double atX, double atY,
            double atZ)
    {
        server.runCommand(in + aimedPose(x, y, z, atX, atY, atZ));
        context.waitTicks(10);
    }
}
