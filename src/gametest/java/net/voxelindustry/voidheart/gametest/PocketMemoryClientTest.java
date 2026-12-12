package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.client.render.oculus.OculusRenderer;
import net.voxelindustry.voidheart.common.content.crystal.BundleSize;
import net.voxelindustry.voidheart.common.content.crystal.CrystalBundles;
import net.voxelindustry.voidheart.common.content.crystal.CrystalHabit;
import net.voxelindustry.voidheart.common.content.crystal.CrystalKind;
import net.voxelindustry.voidheart.common.content.crystal.CrystalRecordings;
import net.voxelindustry.voidheart.common.content.oculus.OculusTableStructure;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import net.voxelindustry.voidheart.common.world.VoidPocketState;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A Deep memoriam grown in a pocket shows the pocket's inside on a table, not the shell around it.
 */
public class PocketMemoryClientTest implements FabricClientGameTest
{
    private static final int      Y     = FLAT_FEET;
    private static final BlockPos TABLE = new BlockPos(0, Y, 20);

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamerule spawn_mobs false");
            server.runCommand("gamemode creative @a");
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            server.runCommand("fill " + (TABLE.getX() - 1) + " " + Y + " " + (TABLE.getZ() - 1) + " " + (TABLE.getX() + 1) + " " + Y + " " + (TABLE.getZ() + 1)
                              + " voidheart:oculus_table");
            context.waitTicks(10);

            server.runOnServer(minecraft ->
            {
                var player = player(minecraft);
                var voidLevel = minecraft.getLevel(VoidHeart.VOID_WORLD_KEY);
                var pockets = VoidPocketState.getVoidPocketState(minecraft.overworld());
                if (!pockets.hasPocket(player.getUUID()))
                    pockets.createPocket(voidLevel, player.getUUID());
                var heart = pockets.getHeartData(player.getUUID()).pocketPos();
                var ref = CrystalRecordings.record(voidLevel, heart.offset(3, 0, 3));
                var recording = CrystalRecordings.find(minecraft, ref.id());
                expect(recording != null && recording.dimension().equals(VoidHeart.VOID_WORLD_KEY), "The pocket should be recorded in the void");
                var memory = CrystalBundles.bundleItem(CrystalKind.MEMORIAM, BundleSize.SMALL, CrystalHabit.DEEP);
                memory.set(VoidHeartDataComponents.CRYSTAL_RECORDING, ref);
                player.setItemInHand(InteractionHand.MAIN_HAND, memory);
                useOn(player, TABLE);
                expect(OculusTableStructure.getTile(minecraft.overworld(), TABLE).getView().memory().isPresent(), "The memory should be set");
                for (int dx = -1; dx <= 1; dx++)
                    for (int dz = -1; dz <= 1; dz++)
                    {
                        var tile = OculusTableStructure.getTile(minecraft.overworld(), TABLE.offset(dx, 0, dz));
                        var view = tile.getView();
                        while (view.scale() > 16)
                            view = view.zoomIn();
                        tile.setView(view);
                    }
            });

            context.getInput().pressKey(InputConstants.KEY_F1);
            tp(server, TABLE.getX() + 0.5, Y, TABLE.getZ() - 3.5);
            // The recorded land arrives in packets: wait for every chunk to be built, then for the hollows to glide in
            waitForClient(context, 600, "The pocket memory should be built on the table", minecraft -> OculusRenderer.isSettled());
            context.waitTicks(20);
            aimFrom(context, server, TABLE.getX() + 0.5, Y + 1.2, TABLE.getZ() - 2.8, TABLE.getX() + 0.5, Y + 0.6, TABLE.getZ() + 0.5, 60);
            context.takeScreenshot("pocket-memory-side");
            aimFrom(context, server, TABLE.getX() + 0.5, Y + 3.5, TABLE.getZ() - 0.5, TABLE.getX() + 0.5, Y + 0.6, TABLE.getZ() + 0.5, 10);
            context.takeScreenshot("pocket-memory-top");

            context.getInput().pressKey(InputConstants.KEY_F1);
        }
    }
}
