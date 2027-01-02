package net.voxelindustry.voidheart.client.body.unfinished;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.voxelindustry.voidheart.client.armor.VoidArmorLook;
import net.voxelindustry.voidheart.common.content.body.Body;
import net.voxelindustry.voidheart.common.content.body.BodyExtension;
import net.voxelindustry.voidheart.common.content.body.unfinished.Growth;
import net.voxelindustry.voidheart.common.content.body.unfinished.Organ;
import net.voxelindustry.voidheart.common.content.body.unfinished.OrganBalance;
import net.voxelindustry.voidheart.common.content.body.unfinished.Unfinished;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * How a player's unfinished flesh looks at a moment, its shares from 0 to 1.
 *
 * @param old   the organ another takes the place of, until it lies on the ground
 * @param since ticks since that began to wither
 */
public record OrganLook(@Nullable Organ organ, float out, @Nullable Organ old, float since, float age, float open, float hurt, float full, boolean slim)
{
    private static final float OPENS = 0.12F, HALF_OPEN = 0.55F, HURT_FOR = 10, LOWERS_IN = 3, LOWERED = 48;

    private static final Map<UUID, Fins> FINS = new HashMap<>();

    private static final class Fins
    {
        private float last, open;
    }

    public static void register()
    {
        ClientTickEvents.END_CLIENT_TICK.register(OrganLook::tick);
    }

    private static void tick(Minecraft minecraft)
    {
        if (minecraft.level == null)
        {
            FINS.clear();
            return;
        }
        if (minecraft.isPaused())
            return;
        FINS.keySet().removeIf(id -> minecraft.level.getPlayerByUUID(id) == null);
        for (var player : minecraft.level.players())
        {
            if (!Unfinished.has(player, Organ.FINS))
                continue;
            var fins = FINS.computeIfAbsent(player.getUUID(), id -> new Fins());
            fins.last = fins.open;
            fins.open = Mth.approach(fins.open, player.isSwimming() ? 1 : player.isInWater() ? HALF_OPEN : 0, OPENS);
        }
    }

    public static @Nullable OrganLook of(Player player, boolean slim, float partialTicks)
    {
        if (!Body.bears(player, BodyExtension.UNFINISHED_FLESH) || VoidArmorLook.of(player, partialTicks).shown())
            return null;
        var growth = Unfinished.growth(player);
        float since = growth == null ? Growth.TICKS : Math.max(0, player.level().getGameTime() - growth.since() + partialTicks);
        var old = growth == null || since >= Growth.FALLEN ? null : growth.old().orElse(null);
        var fins = FINS.get(player.getUUID());
        float worked = Math.min(OrganBalance.SPIT_RESTS, Unfinished.sinceWorked(player) + partialTicks);
        return new OrganLook(Body.of(player).organ().orElse(null), growth == null ? 1 : growth.out(since), old, since, player.tickCount + partialTicks,
                fins == null ? 0 : Mth.lerp(partialTicks, fins.last, fins.open), Math.max(0, player.hurtTime - partialTicks) / HURT_FOR,
                worked / OrganBalance.SPIT_RESTS, slim);
    }

    /** Where a charging player's head looks, in degrees: down, horns first. */
    public static float lowered(Player player, float xRot, float partialTicks)
    {
        if (!Unfinished.charges(player))
            return xRot;
        float into = Unfinished.sinceWorked(player) + partialTicks;
        return Mth.lerp(Math.clamp(Math.min(into, OrganBalance.CHARGE_TICKS - into) / LOWERS_IN, 0, 1), xRot, LOWERED);
    }
}
