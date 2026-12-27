package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Pictures of the player from anywhere, looking wherever they please. The game never draws them while the camera belongs to something else, so it stays theirs
 * and is only moved, see {@code SideViewCameraMixin}.
 */
public final class SideView
{
    public record Eye(Vec3 at, float yaw, float pitch)
    {
    }

    public static volatile @Nullable Eye eye;

    private SideView()
    {
    }

    /** A capture from there toward a point, both from the player's feet. */
    public static void capture(ClientGameTestContext context, Vec3 from, Vec3 to, String name)
    {
        var look = to.subtract(from).normalize();
        context.runOnClient(minecraft ->
        {
            eye = new Eye(minecraft.player.position().add(from), (float) Math.toDegrees(Math.atan2(-look.x, look.z)), (float) -Math.toDegrees(Math.asin(look.y)));
            minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        });
        try
        {
            context.waitTicks(1);
            context.takeScreenshot(TestScreenshotOptions.of(name).withSize(1280, 720));
        }
        finally
        {
            context.runOnClient(minecraft ->
            {
                eye = null;
                minecraft.options.setCameraType(CameraType.FIRST_PERSON);
            });
        }
    }
}
