package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.voxelindustry.voidheart.client.render.blight.BlessedRay;
import net.voxelindustry.voidheart.common.content.sanctum.BlessedCradleTile;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Checks that a ray of light falls on a blessed contraption lying loose and on no other item, from far off and with the item itself out of view, that a
 * ceiling cuts it short, and captures it by day, at night, in a dark room, from above and on a cradle. {@link MausoleumClientTest} captures the
 * sarcophagus's.
 */
public class BlessedRayClientTest implements FabricClientGameTest
{
    private static final int Y = FLAT_FEET;
    private static final int FALLEN_TICKS = 60;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamemode creative @a");
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            hideGui(context, true);

            drop(server, new ItemStack(VoidHeartItems.BLESSED_CONTRAPTION), 0.5, Y, 0.5);
            drop(server, new ItemStack(Items.NETHER_STAR), 3.5, Y, 0.5);
            aimFrom(context, server, 0.5, Y + 0.5, -7, 0.5, Y + 2, 0.5, 4);
            shot(context, "falling");
            context.waitTicks(FALLEN_TICKS);
            shot(context, "day");
            expectClient(context, "Only the contraption should have a ray", minecraft -> rays(minecraft) == 1);
            expectClient(context, "Under the open sky the ray should stand tall", minecraft -> look(minecraft).height() > 10);

            aimFrom(context, server, 2, Y, -1.5, 0.5, Y + 0.3, 0.5, 4);
            shot(context, "day-close");
            aimFrom(context, server, 0.6, Y + 5, 0.2, 0.5, Y, 0.5, 4);
            shot(context, "day-above");
            aimFrom(context, server, 0.5, Y, -50, 0.5, Y + 5, 0.5, 20);
            shot(context, "day-far");
            // Looking at the ray's height, the item itself under the view
            aimFrom(context, server, 0.5, Y, -2.5, 0.5, Y + 9, 0.5, 4);
            shot(context, "item-out-of-view");

            freezeTime(server, "midnight");
            aimFrom(context, server, 0.5, Y + 0.5, -7, 0.5, Y + 2, 0.5, 10);
            shot(context, "night");
            for (int step = 0; step < 4; step++)
            {
                double angle = Math.toRadians(20 + step * 25);
                aimFrom(context, server, 0.5 + Math.sin(angle) * 6, Y + step * 0.6, 0.5 - Math.cos(angle) * 6, 0.5, Y + 1.8, 0.5, 4);
                shot(context, "sweep-" + step);
            }

            // A dark room with a low ceiling, and a cradle in it
            clearScene(server);
            server.runCommand("fill 20 " + (Y - 1) + " -8 34 " + (Y + 7) + " 6 voidheart:voidstone_polished hollow");
            drop(server, new ItemStack(VoidHeartItems.BLESSED_CONTRAPTION), 24.5, Y, 0.5);
            var cradleAt = new BlockPos(29, Y + 1, 0);
            server.runCommand("setblock 29 " + Y + " 0 voidheart:voidstone_pillar");
            server.runCommand("setblock 29 " + (Y + 1) + " 0 voidheart:blessed_cradle");
            aimFrom(context, server, 27, Y, -6.5, 27, Y + 2, 0.5, 10);
            server.runOnServer(minecraft -> ((BlessedCradleTile) minecraft.overworld().getBlockEntity(cradleAt)).hold(new ItemStack(VoidHeartItems.BLESSED_CONTRAPTION)));
            context.waitTicks(15);
            shot(context, "room-falling");
            context.waitTicks(FALLEN_TICKS);
            shot(context, "room");
            expectClient(context, "The room's ceiling should cut the ray short", minecraft -> look(minecraft).height() < 7.2F);
            aimFrom(context, server, 28, Y, -2, 29.5, Y + 1.8, 0.5, 4);
            shot(context, "cradle-close");
            server.runOnServer(minecraft -> ((BlessedCradleTile) minecraft.overworld().getBlockEntity(cradleAt)).take());
            context.waitTicks(5);
            shot(context, "cradle-taken");
            hideGui(context, false);
        }
    }

    private static void drop(TestServerContext server, ItemStack stack, double x, double y, double z)
    {
        server.runOnServer(minecraft ->
        {
            var item = new ItemEntity(minecraft.overworld(), x, y, z, stack, 0, 0, 0);
            item.setNeverPickUp();
            minecraft.overworld().addFreshEntity(item);
        });
    }

    private static long rays(Minecraft minecraft)
    {
        long rays = 0;
        for (var entity : minecraft.level.entitiesForRendering())
        {
            if (entity instanceof ItemEntity && ray(minecraft, entity) != null)
                rays++;
        }
        return rays;
    }

    private static BlessedRay.Look look(Minecraft minecraft)
    {
        for (var entity : minecraft.level.entitiesForRendering())
        {
            if (entity instanceof ItemEntity && ray(minecraft, entity) != null)
                return ray(minecraft, entity);
        }
        throw new AssertionError("No ray falls on anything near " + minecraft.player.position());
    }

    private static BlessedRay.Look ray(Minecraft minecraft, net.minecraft.world.entity.Entity entity)
    {
        return minecraft.getEntityRenderDispatcher().extractEntity(entity, 0).getData(BlessedRay.KEY);
    }

    private static void shot(ClientGameTestContext context, String name)
    {
        context.takeScreenshot(TestScreenshotOptions.of("blessed-ray-" + name).withSize(1280, 720));
    }
}
