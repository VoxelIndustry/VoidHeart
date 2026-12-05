package net.voxelindustry.voidheart.common.invasion;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import net.voxelindustry.voidheart.common.content.sanctum.BilePool;

/**
 * Acid burns whatever living thing wades in it, gorgers aside, drags at it like mud, and dissolves any item dropped in it.
 */
public class BreachAcidBlock extends LiquidBlock
{
    private static final double WADE = 0.55;

    public BreachAcidBlock(FlowingFluid fluid, Properties properties)
    {
        super(fluid, properties);
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effects, boolean intersects)
    {
        super.entityInside(state, level, pos, entity, effects, intersects);
        // Dragged on both sides, as a player's own client moves it
        if (entity instanceof LivingEntity && !(entity instanceof Gorger))
            entity.setDeltaMovement(entity.getDeltaMovement().multiply(WADE, 1, WADE));
        if (!(level instanceof ServerLevel server))
            return;
        if (entity instanceof ItemEntity item)
        {
            if (item.getAge() >= InvasionBalance.ACID_DISSOLVE_TICKS && item.isAlive())
            {
                server.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.4F, 1.6F);
                Breaches.feed(server, pos, item.getItem().getCount() * InvasionBalance.ACID_ITEM_MASS);
                item.discard();
            }
            return;
        }
        if (!(entity instanceof LivingEntity living) || entity instanceof Gorger)
            return;
        if (living.tickCount % InvasionBalance.ACID_TICKS == 0)
            living.hurtServer(server, server.damageSources().source(BilePool.DAMAGE), InvasionBalance.ACID_DAMAGE);
    }
}
