package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.conquest.WarTables;
import net.voxelindustry.voidheart.client.screen.LastScreen;
import net.voxelindustry.voidheart.common.content.conquest.ConquestContent;
import net.voxelindustry.voidheart.common.content.conquest.lens.Wars;
import net.voxelindustry.voidheart.common.content.oculus.OculusTableStructure;

import java.util.Optional;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/** A table of worlds adrift and its player beside it, where the last scene begins. */
final class LastSceneKit
{
    static final int      Y      = FLAT_FEET;
    static final BlockPos TABLE  = new BlockPos(0, Y, 0);
    static final BlockPos ANCHOR = TABLE.offset(-1, 0, -1);
    static final Vec3     STANDS = new Vec3(0.5, Y, 3.1);

    private LastSceneKit()
    {
    }

    static void build(ClientGameTestContext context, TestServerContext server)
    {
        freezeTime(server, "midnight");
        server.runCommand("gamerule spawn_mobs false");
        server.runCommand("gamemode survival @a");
        server.runCommand("fill -9 " + FLAT_GROUND + " -9 9 " + FLAT_GROUND + " 9 voidheart:voidstone_bricks");
        server.runCommand("fill -1 " + Y + " -1 1 " + Y + " 1 voidheart:oculus_table");
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
        stand(context, server);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            for (int x = -1; x <= 1; x++)
                for (int z = -1; z <= 1; z++)
                    OculusTableStructure.getTile(minecraft.overworld(), TABLE.offset(x, 0, z)).setOwner(Optional.of(player.getUUID()));
            player.getInventory().setItem(0, new ItemStack(ConquestContent.DOMINION_LENS));
            player.getInventory().setSelectedSlot(0);
            useOn(player, TABLE);
            Wars.clear();
        });
    }

    static void stand(ClientGameTestContext context, TestServerContext server)
    {
        aimFrom(context, server, STANDS.x, STANDS.y, STANDS.z, 0.5, Y + 0.7, 0.8, 6);
    }

    static void last(TestServerContext server, String what)
    {
        server.runCommand("execute as @a run voidheart conquest last " + what);
    }

    static void waitUntilDark(ClientGameTestContext context)
    {
        waitForClient(context, 400, "The table's lights should go out", minecraft -> WarTables.dark(ANCHOR) >= 1);
        context.waitTicks(34);
    }

    static LastScreen screen(Minecraft minecraft)
    {
        if (minecraft.gui.screen() instanceof LastScreen screen)
            return screen;
        throw new AssertionError("The last scene should be on, found " + minecraft.gui.screen());
    }
}
