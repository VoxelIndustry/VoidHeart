package net.voxelindustry.voidheart.common.content.palatine.wreck;

import net.minecraft.core.Direction;
import net.minecraft.core.Position;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileItem;
import net.minecraft.world.level.Level;

/** A disruption pylon in small, thrown to stand where it lands and hold the halls' servants off round it for about a minute. */
public class DisruptionSpikeItem extends Item implements ProjectileItem
{
    private static final int REST_TICKS = 20;

    public DisruptionSpikeItem(Properties properties)
    {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand)
    {
        var stack = player.getItemInHand(hand);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.TRIDENT_THROW.value(), SoundSource.PLAYERS, 0.6F, 1.3F);
        if (level instanceof ServerLevel server)
            Projectile.spawnProjectileFromRotation(DisruptionSpike::new, server, stack, player, 0.0F, 1.1F, 0.5F);
        player.awardStat(Stats.ITEM_USED.get(this));
        player.getCooldowns().addCooldown(stack, REST_TICKS);
        stack.consume(1, player);
        return InteractionResult.SUCCESS;
    }

    @Override
    public Projectile asProjectile(Level level, Position position, ItemStack stack, Direction direction)
    {
        return new DisruptionSpike(level, position.x(), position.y(), position.z(), stack);
    }
}
