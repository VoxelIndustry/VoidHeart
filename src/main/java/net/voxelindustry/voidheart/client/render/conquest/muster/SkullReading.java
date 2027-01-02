package net.voxelindustry.voidheart.client.render.conquest.muster;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.HitResult;
import net.voxelindustry.voidheart.common.content.conquest.muster.CommandingSkull;
import org.jspecify.annotations.Nullable;

/** Shows over the hotbar what a commanding skull says of itself, once it has been looked at a moment and again whenever that changes. */
public final class SkullReading
{
    public static final  int    STARE_TICKS = 15;
    private static final int    SAID_EVERY  = 40;
    private static final double REACH       = 24;

    private static @Nullable CommandingSkull skull;
    private static @Nullable Component       said;
    private static           int             stare;

    private SkullReading()
    {
    }

    static void register()
    {
        ClientTickEvents.END_CLIENT_TICK.register(SkullReading::tick);
    }

    private static void tick(Minecraft minecraft)
    {
        var looked = looked(minecraft);
        if (looked == null || looked != skull)
        {
            skull = looked;
            said = null;
            stare = 0;
            return;
        }
        if (++stare < STARE_TICKS || looked.told().equals(said) && stare % SAID_EVERY != 0)
            return;
        said = looked.told();
        minecraft.player.sendOverlayMessage(said);
    }

    private static @Nullable CommandingSkull looked(Minecraft minecraft)
    {
        var player = minecraft.player;
        if (player == null || minecraft.level == null || minecraft.gui.screen() != null)
            return null;
        var from = player.getEyePosition();
        var hit = player.pick(REACH, 1, false);
        double far = hit.getType() == HitResult.Type.MISS ? REACH : hit.getLocation().distanceTo(from);
        var way = player.getViewVector(1).scale(far);
        var found = ProjectileUtil.getEntityHitResult(player, from, from.add(way), player.getBoundingBox().expandTowards(way).inflate(1), CommandingSkull.class::isInstance, far * far);
        return found != null && found.getEntity() instanceof CommandingSkull seen ? seen : null;
    }
}
