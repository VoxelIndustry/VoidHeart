package net.voxelindustry.voidheart.common.energy.fissure;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Void Sickness: a void creature out of the void can't subsist, and wastes away by a share of its full health every few seconds, through armor, until it
 * is gone.
 */
public class VoidSicknessEffect extends MobEffect
{
    public static final ResourceKey<DamageType> DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath(MODID, "void_sickness"));

    public VoidSicknessEffect(int color)
    {
        super(MobEffectCategory.HARMFUL, color);
    }

    @Override
    public boolean applyEffectTick(ServerLevel level, LivingEntity entity, int amplifier)
    {
        var share = entity.getMaxHealth() * VoidFissureBalance.SICKNESS_INTERVAL / (VoidFissureBalance.SICKNESS_SECONDS * 20F);
        entity.hurtServer(level, entity.damageSources().source(DAMAGE), share * (amplifier + 1));
        return true;
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier)
    {
        return duration % VoidFissureBalance.SICKNESS_INTERVAL == 0;
    }
}
