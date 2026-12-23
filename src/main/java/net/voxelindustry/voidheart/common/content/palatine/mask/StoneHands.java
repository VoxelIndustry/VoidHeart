package net.voxelindustry.voidheart.common.content.palatine.mask;

import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

/**
 * Two hands out of a wall, called by the Handmaiden's Mask ({@link HandmaidensMask}): they come, close on a foe, draw it to the stone and hold it there,
 * still able to strike whoever stands in its reach, then draw back ({@link WallHands}). It lies on the wall's face, turned out of it. Never saved.
 */
public class StoneHands extends Entity
{
    private static final EntityDataAccessor<Integer> DATA_FOE   = SynchedEntityData.defineId(StoneHands.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_LOOSE = SynchedEntityData.defineId(StoneHands.class, EntityDataSerializers.BOOLEAN);

    private static final int    INK  = 10;
    /** How far a foe is held off the stone, and how far off it these lie, to take the light before the wall. */
    private static final double CLEAR = 0.04, OFF = 0.02;

    private @Nullable LivingEntity foe;
    private Vec3 press = Vec3.ZERO;
    private int  loose;

    public StoneHands(EntityType<? extends StoneHands> type, Level level)
    {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    /** Has hands come for a foe out of the wall at a place, on the side facing out. */
    static StoneHands reach(ServerLevel level, LivingEntity foe, Vec3 wall, Direction out)
    {
        var hands = new StoneHands(MaskEntities.STONE_HANDS, level);
        hands.foe = foe;
        hands.press = new Vec3(wall.x, foe.getY(), wall.z).add(out.getUnitVec3().scale(foe.getBbWidth() / 2 + CLEAR));
        hands.entityData.set(DATA_FOE, foe.getId());
        hands.setPos(wall.add(out.getUnitVec3().scale(OFF)));
        hands.setYRot(out.toYRot());
        level.addFreshEntity(hands);
        level.sendParticles(ParticleTypes.SQUID_INK, hands.getX(), hands.getY(), hands.getZ(), INK, 0.25, 0.3, 0.25, 0.02);
        level.playSound(null, hands.getX(), hands.getY(), hands.getZ(), VoidHeartSounds.HANDMAIDENS_MASK_GRASP, SoundSource.PLAYERS, 1,
                0.9F + level.getRandom().nextFloat() * 0.2F);
        return hands;
    }

    boolean holds()
    {
        return !isRemoved() && !entityData.get(DATA_LOOSE);
    }

    /** Whom they are for, on either side. */
    public @Nullable Entity foe()
    {
        return foe != null ? foe : level().getEntity(entityData.get(DATA_FOE));
    }

    /** How far they are out of the stone and how closed, from 0 to 1. */
    public float out(float partialTicks)
    {
        return WallHands.out(tickCount + partialTicks, loose(partialTicks));
    }

    public float grip(float partialTicks)
    {
        return WallHands.grip(tickCount + partialTicks, loose(partialTicks));
    }

    private float loose(float partialTicks)
    {
        return entityData.get(DATA_LOOSE) ? loose + partialTicks : 0;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        builder.define(DATA_FOE, -1);
        builder.define(DATA_LOOSE, false);
    }

    @Override
    public void tick()
    {
        super.tick();
        if (entityData.get(DATA_LOOSE))
            loose++;
        if (!(level() instanceof ServerLevel level))
            return;
        if (!holds())
        {
            if (loose > WallHands.DRAWS)
                discard();
            return;
        }
        if (foe == null || !foe.isAlive() || foe.level() != level || WallHands.done(tickCount) || foe.position().distanceToSqr(press) > 36)
        {
            entityData.set(DATA_LOOSE, true);
            return;
        }
        if (WallHands.has(tickCount))
            hold(foe);
    }

    private void hold(LivingEntity foe)
    {
        // A player's own client moves them, so all the stone can do is weigh them down
        if (foe instanceof Player)
        {
            foe.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 5, 6, false, false, true));
            return;
        }
        if (foe.isPassenger())
            foe.stopRiding();
        if (foe instanceof Mob mob)
            mob.getNavigation().stop();
        foe.setDeltaMovement(Vec3.ZERO);
        foe.resetFallDistance();
        var way = press.subtract(foe.position());
        double far = way.length();
        if (far > 0.01)
            foe.move(MoverType.SELF, way.scale(Math.min(WallHands.DRAG, far) / far));
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount)
    {
        return false;
    }

    @Override
    public boolean isPickable()
    {
        return false;
    }

    @Override
    public boolean shouldBeSaved()
    {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input)
    {
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output)
    {
    }
}
