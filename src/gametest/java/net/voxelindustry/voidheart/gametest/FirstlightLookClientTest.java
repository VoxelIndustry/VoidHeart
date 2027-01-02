package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;

/** Captures Firstlight in the hand, lying about and framed, by day and at night, beside an item of the game's own for its size. */
public class FirstlightLookClientTest implements FabricClientGameTest
{
    private static final int WIDE = 1280, HIGH = 720, Y = -60;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            for (String command : new String[] { "gamerule advance_time false", "gamemode creative @a", "fill -3 -60 5 3 -57 5 minecraft:smooth_stone", "tp @a 0.5 " + Y + " 0.5 0 15",
                    "summon item_frame 1 -58 4 {Facing:2,Item:{id:\"voidheart:firstlight\",count:1}}", "summon item_frame -1 -58 4 {Facing:2,Item:{id:\"minecraft:diamond\",count:1}}",
                    "summon item 1.5 -60 2.6 {Item:{id:\"voidheart:firstlight\",count:1},PickupDelay:32767}", "summon item -0.5 -60 2.6 {Item:{id:\"minecraft:diamond\",count:1},PickupDelay:32767}" })
                server.runCommand(command);
            for (String time : new String[] { "noon", "midnight" })
            {
                server.runCommand("time set " + time);
                for (String held : new String[] { "voidheart:firstlight", "minecraft:diamond" })
                {
                    server.runCommand("item replace entity @a weapon.mainhand with " + held);
                    String name = time + "-" + held.substring(held.indexOf(':') + 1);
                    shot(context, CameraType.FIRST_PERSON, name);
                    shot(context, CameraType.THIRD_PERSON_FRONT, name + "-worn");
                }
            }
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
        }
    }

    private static void shot(ClientGameTestContext context, CameraType camera, String name)
    {
        context.runOnClient(minecraft -> minecraft.options.setCameraType(camera));
        context.waitTicks(25);
        context.runOnClient(minecraft -> minecraft.gui.toastManager().clear());
        context.takeScreenshot(TestScreenshotOptions.of("firstlight-" + name).withSize(WIDE, HIGH));
    }
}
