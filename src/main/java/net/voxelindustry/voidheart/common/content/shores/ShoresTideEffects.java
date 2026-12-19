package net.voxelindustry.voidheart.common.content.shores;

import net.voxelindustry.voidheart.common.content.armor.TideStride;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.voxelindustry.voidheart.common.world.shores.ShoresTide;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * What the tide does to what it covers. It hurts players a little every second and draws loose items seaward, over the strand's edge into nothing. Each
 * client draws its own player seaward, since players move themselves.
 */
public final class ShoresTideEffects
{
    public static final ResourceKey<DamageType> TIDE = ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath(MODID, "shores_tide"));

    public static final float  HURT       = 2;
    public static final int    HURT_EVERY = 20;
    /** How hard the tide draws a player seaward each tick, which they can still walk against, slowed. */
    public static final double PULL       = 0.03;
    /** How hard it draws loose items, enough to carry them off the edge in seconds. */
    public static final double ITEM_PULL  = 0.04;

    private ShoresTideEffects()
    {
    }

    public static void tickServer(MinecraftServer server)
    {
        var level = VoidShores.level(server);
        if (level == null || !level.tickRateManager().runsNormally())
            return;
        double time = level.getGameTime() + ShoresClocks.get(server).tideShift();
        if (ShoresTide.line(time) <= 0)
            return;
        boolean hurtNow = level.getGameTime() % HURT_EVERY == 0;
        for (var entity : level.getAllEntities())
        {
            if (!ShoresTide.inTide(time, entity.getY(), entity.getZ()))
                continue;
            if (entity instanceof ServerPlayer player)
            {
                if (hurtNow && !player.isSpectator() && !player.isCreative() && !TideStride.wading(player))
                    player.hurtServer(level, new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(TIDE)), HURT);
            }
            else if (entity instanceof ItemEntity || entity instanceof ExperienceOrb)
                entity.setDeltaMovement(entity.getDeltaMovement().add(0, 0, ITEM_PULL));
        }
    }
}
