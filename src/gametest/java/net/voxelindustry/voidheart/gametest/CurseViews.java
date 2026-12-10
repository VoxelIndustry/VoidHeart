package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.voxelindustry.voidheart.client.curse.ClientCurse;
import net.voxelindustry.voidheart.client.curse.CurseDirector;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.gametest.GameTestKit.first;

/**
 * Shared by the curse tests: the curse running on the client, and captures from a hidden stand, which isn't the player looking and so doesn't set off
 * what waits to be looked at.
 */
public final class CurseViews
{
    private CurseViews()
    {
    }

    public static <T extends ClientCurse> @Nullable T curse(Minecraft minecraft, Class<T> type)
    {
        return type.isInstance(CurseDirector.active()) ? type.cast(CurseDirector.active()) : null;
    }

    /**
     * A capture from the given eye position looking at a point, through an invisible stand.
     */
    public static void view(ClientGameTestContext context, TestServerContext server, double x, double y, double z, double atX, double atY, double atZ,
                            String name)
    {
        double dx = atX - x;
        double dy = atY - y;
        double dz = atZ - z;
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)));
        // An armor stand's eyes sit this far over its feet
        double feetY = y - 1.7775;
        server.runOnServer(minecraft ->
        {
            var stand = EntityTypes.ARMOR_STAND.create(minecraft.overworld(), EntitySpawnReason.COMMAND);
            stand.snapTo(x, feetY, z, yaw, pitch);
            stand.setYHeadRot(yaw);
            stand.setNoGravity(true);
            stand.setInvisible(true);
            minecraft.overworld().addFreshEntity(stand);
        });
        context.waitFor(minecraft -> stand(minecraft) != null, 20);
        context.runOnClient(minecraft -> minecraft.setCameraEntity(stand(minecraft)));
        context.waitTicks(2);
        context.takeScreenshot(TestScreenshotOptions.of(name).withSize(1280, 720));
        context.runOnClient(minecraft -> minecraft.setCameraEntity(minecraft.player));
        server.runOnServer(minecraft -> first(minecraft, EntityTypes.ARMOR_STAND).discard());
        context.waitTicks(2);
    }

    private static @Nullable ArmorStand stand(Minecraft minecraft)
    {
        for (var entity : minecraft.level.entitiesForRendering())
            if (entity instanceof ArmorStand stand)
                return stand;
        return null;
    }
}
