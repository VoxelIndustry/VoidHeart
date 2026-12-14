package net.voxelindustry.voidheart.common.invasion.keep.army;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds.MobSounds;

/**
 * The keep's line: a tower shield on its arm and a short blade. Whatever is shot at it from the front glances off the shield, a blow from the front lands
 * a fraction of its weight, and its own blow shoves. It holds the gates and the keep's halls. Taken from the side or behind, it is only a man in half plate.
 */
public class FallenGuard extends KeepTroop
{
    private static final int EXPERIENCE = 10;
    /** Half the width of the shield's cover before it, in degrees. */
    public static final double SHIELD_HALF_ANGLE = 60;
    /** What a blow from the front still lands of its weight. */
    public static final float SHIELDED_SHARE = 0.25F;
    private static final double SHOVE = 1.1;

    public FallenGuard(EntityType<? extends FallenGuard> type, Level level)
    {
        super(type, level);
        xpReward = EXPERIENCE;
        getNavigation().setCanOpenDoors(true);
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return attributes(40, 6, 0.25)
                .add(Attributes.ARMOR, 10)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.6);
    }

    @Override
    protected void registerGoals()
    {
        goalSelector.addGoal(1, new OpenDoorGoal(this, true));
        addTroopGoals();
    }

    @Override
    protected void customServerAiStep(ServerLevel level)
    {
        super.customServerAiStep(level);
        setPose(GUARDING, getTarget() != null);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage)
    {
        if (!isIllusion() && comesFromFront(source, SHIELD_HALF_ANGLE))
        {
            playSound(SoundEvents.SHIELD_BLOCK.value(), 1, 0.7F + random.nextFloat() * 0.2F);
            if (source.getDirectEntity() instanceof Projectile)
                return false;
            damage *= SHIELDED_SHARE;
        }
        return super.hurtServer(level, source, damage);
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target)
    {
        boolean hit = super.doHurtTarget(level, target);
        if (hit && target instanceof LivingEntity living)
            living.knockback(SHOVE, getX() - target.getX(), getZ() - target.getZ(), damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE));
        return hit;
    }

    @Override
    protected MobSounds sounds()
    {
        return VoidHeartSounds.FALLEN_GUARD;
    }
}
