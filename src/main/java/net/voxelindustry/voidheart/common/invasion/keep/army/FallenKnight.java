package net.voxelindustry.voidheart.common.invasion.keep.army;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.BreakDoorGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds.MobSounds;

import java.util.EnumSet;

/**
 * The keep's officer, in full plate under a crested great helm, taller than a door: it breaks the doors it can't pass. Within a run of its foe it plants
 * its feet, lowers its sword and charges straight at them, striking hard and throwing whoever it meets; a wall stops it short.
 */
public class FallenKnight extends KeepTroop
{
    private static final int EXPERIENCE = 25;
    /** How far its foe must stand for a charge, in blocks. */
    public static final double CHARGE_FROM = 5;
    public static final double CHARGE_TO   = 14;
    /** Ticks it plants its feet before it runs, the longest it runs, and its rest after. */
    public static final int    WIND_UP     = 14;
    public static final int    RUSH        = 26;
    public static final int    CHARGE_REST = 140;
    private static final double RUSH_SPEED  = 0.55;
    private static final float  RUSH_HIT    = 1.6F;
    private static final double RUSH_THROW  = 2.2;
    /** Ticks to break a wooden door, against a zombie's 240 on hard. */
    private static final int    DOOR_BREAK  = 100;

    private int chargeRest;

    public FallenKnight(EntityType<? extends FallenKnight> type, Level level)
    {
        super(type, level);
        xpReward = EXPERIENCE;
        getNavigation().setCanOpenDoors(true);
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return attributes(70, 11, 0.26)
                .add(Attributes.ARMOR, 14)
                .add(Attributes.ARMOR_TOUGHNESS, 4)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.8);
    }

    @Override
    protected void registerGoals()
    {
        goalSelector.addGoal(1, new BreakDoorGoal(this, DOOR_BREAK, difficulty -> true));
        goalSelector.addGoal(2, new ChargeGoal());
        addTroopGoals();
    }

    @Override
    protected void customServerAiStep(ServerLevel level)
    {
        super.customServerAiStep(level);
        if (chargeRest > 0)
            chargeRest--;
    }

    @Override
    protected MobSounds sounds()
    {
        return VoidHeartSounds.FALLEN_KNIGHT;
    }

    /** Plants its feet, then runs straight at where its foe stood when it set off, striking the first one it meets. */
    private final class ChargeGoal extends Goal
    {
        private int ticks;
        private Vec3 heading = Vec3.ZERO;

        ChargeGoal()
        {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        }

        @Override
        public boolean canUse()
        {
            var foe = getTarget();
            if (chargeRest > 0 || foe == null || !onGround() || !getSensing().hasLineOfSight(foe))
                return false;
            double distance = distanceTo(foe);
            return distance >= CHARGE_FROM && distance <= CHARGE_TO && Math.abs(foe.getY() - getY()) < 2;
        }

        @Override
        public void start()
        {
            ticks = 0;
            getNavigation().stop();
            setPose(WINDING, true);
            playSound(SoundEvents.ARMOR_EQUIP_IRON.value(), 1.4F, 0.6F);
        }

        @Override
        public boolean canContinueToUse()
        {
            return ticks < WIND_UP + RUSH && isAlive();
        }

        @Override
        public boolean requiresUpdateEveryTick()
        {
            return true;
        }

        @Override
        public void tick()
        {
            // Running goals tick between the checks that would stop them, so a charge already over must not run on and strike again
            if (ticks >= WIND_UP + RUSH)
                return;
            ticks++;
            var foe = getTarget();
            if (ticks <= WIND_UP)
            {
                if (foe != null)
                {
                    getLookControl().setLookAt(foe, 30, 30);
                    heading = foe.position().subtract(position()).multiply(1, 0, 1).normalize();
                    setYRot((float) (Math.atan2(-heading.x, heading.z) * (180 / Math.PI)));
                    yBodyRot = getYRot();
                }
                if (ticks == WIND_UP)
                {
                    setPose(WINDING, false);
                    setPose(RUSHING, true);
                    playSound(SoundEvents.RAVAGER_ROAR, 0.8F, 1.6F);
                }
                return;
            }
            if (heading.lengthSqr() < 1.0E-4 || horizontalCollision && ticks > WIND_UP + 2)
            {
                ticks = WIND_UP + RUSH;
                return;
            }
            setDeltaMovement(heading.x * RUSH_SPEED, getDeltaMovement().y, heading.z * RUSH_SPEED);
            yBodyRot = getYRot();
            if (level() instanceof ServerLevel level && (ticks & 1) == 0)
                level.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 0.1, getZ(), 2, 0.3, 0, 0.3, 0.01);
            if (level() instanceof ServerLevel level && strike(level))
                ticks = WIND_UP + RUSH;
        }

        private boolean strike(ServerLevel level)
        {
            var reach = getBoundingBox().inflate(0.4, 0, 0.4).move(heading.scale(0.4));
            for (var other : level.getEntitiesOfClass(LivingEntity.class, reach, EntitySelector.NO_CREATIVE_OR_SPECTATOR))
            {
                if (other == FallenKnight.this || other instanceof Enemy && !other.isVehicle())
                    continue;
                float damage = (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * RUSH_HIT;
                swingForAttack(net.minecraft.world.InteractionHand.MAIN_HAND);
                other.hurtServer(level, damageSources().mobAttack(FallenKnight.this), damage);
                other.knockback(RUSH_THROW, -heading.x, -heading.z, damageSources().mobAttack(FallenKnight.this), damage);
                playSound(SoundEvents.GOAT_RAM_IMPACT, 1.4F, 0.7F);
                return true;
            }
            return false;
        }

        @Override
        public void stop()
        {
            setPose(WINDING, false);
            setPose(RUSHING, false);
            chargeRest = CHARGE_REST;
        }
    }
}
