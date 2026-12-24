package net.voxelindustry.voidheart.common.content.palatine.wreck;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;

/** A thrown disruption spike. Where it strikes it stands, and holds a small disruption field round it about a minute before it burns out. */
public class DisruptionSpike extends ThrowableItemProjectile
{
    public static final double REACH = 8;
    public static final int    STANDS_TICKS = 1200, FADE_TICKS = 100;
    private static final int   HUM_EVERY = 60;

    /** The tick of its own it struck at, or 0 while it flies. */
    private static final long NOT_PLANTED = Long.MIN_VALUE;
    /** The game time it was planted at. */
    private static final EntityDataAccessor<Long> DATA_PLANTED = SynchedEntityData.defineId(DisruptionSpike.class, EntityDataSerializers.LONG);

    public DisruptionSpike(EntityType<? extends DisruptionSpike> type, Level level)
    {
        super(type, level);
    }

    public DisruptionSpike(Level level, LivingEntity thrower, ItemStack stack)
    {
        super(WreckContent.SPIKE_ENTITY, thrower, level, stack);
    }

    public DisruptionSpike(Level level, double x, double y, double z, ItemStack stack)
    {
        super(WreckContent.SPIKE_ENTITY, x, y, z, level, stack);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_PLANTED, NOT_PLANTED);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output)
    {
        super.addAdditionalSaveData(output);
        output.putBoolean("Planted", isPlanted());
        output.putInt("Stood", stood());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input)
    {
        super.readAdditionalSaveData(input);
        // It stands as long as it had left, however long it was away
        entityData.set(DATA_PLANTED, input.getBooleanOr("Planted", false) ? level().getGameTime() - input.getIntOr("Stood", 0) : NOT_PLANTED);
    }

    @Override
    protected Item getDefaultItem()
    {
        return WreckContent.DISRUPTION_SPIKE;
    }

    public boolean isPlanted()
    {
        return entityData.get(DATA_PLANTED) != NOT_PLANTED;
    }

    /** How long it has stood. */
    public float stood(float partialTicks)
    {
        return isPlanted() ? stood() + partialTicks : 0;
    }

    private int stood()
    {
        return isPlanted() ? (int) Math.max(0, level().getGameTime() - entityData.get(DATA_PLANTED)) : 0;
    }

    @Override
    public void tick()
    {
        if (!isPlanted())
        {
            super.tick();
            return;
        }
        baseTick();
        setDeltaMovement(Vec3.ZERO);
        int stood = stood();
        DisruptionFields.file(level(), getUUID(), position(), REACH);
        if (level() instanceof ServerLevel level)
        {
            if (stood < STANDS_TICKS)
                return;
            level.playSound(null, getX(), getY(), getZ(), VoidHeartSounds.DISRUPTION_PYLON_OUT, SoundSource.PLAYERS, 0.8F, 1.7F);
            level.sendParticles(ParticleTypes.SMOKE, getX(), getY() + 0.6, getZ(), 14, 0.1, 0.3, 0.1, 0.02);
            discard();
        }
        else if (stood % HUM_EVERY == 1)
            level().playLocalSound(getX(), getY(), getZ(), VoidHeartSounds.DISRUPTION_PYLON_HUM, SoundSource.PLAYERS, 0.5F, 1.8F, false);
    }

    @Override
    protected void onHit(HitResult hit)
    {
        super.onHit(hit);
        if (!(level() instanceof ServerLevel level) || isPlanted())
            return;
        // Against a wall or a creature it drops to the floor under it
        var at = hit.getLocation();
        if (!(hit instanceof BlockHitResult block) || block.getDirection() != net.minecraft.core.Direction.UP)
        {
            var from = hit instanceof BlockHitResult block ? at.add(Vec3.atLowerCornerOf(block.getDirection().getUnitVec3i()).scale(0.25)) : at;
            var down = level.clip(new net.minecraft.world.level.ClipContext(from, from.subtract(0, 24, 0), net.minecraft.world.level.ClipContext.Block.COLLIDER,
                    net.minecraft.world.level.ClipContext.Fluid.NONE, this));
            at = down.getType() == HitResult.Type.MISS ? from : down.getLocation();
        }
        setPos(at.x, at.y, at.z);
        setDeltaMovement(Vec3.ZERO);
        entityData.set(DATA_PLANTED, level.getGameTime());
        level.playSound(null, at.x, at.y, at.z, VoidHeartSounds.DISRUPTION_SPIKE_PLANT, SoundSource.PLAYERS, 1.2F, 1);
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, at.x, at.y + 0.5, at.z, 40, 0.3, 0.4, 0.3, 0.12);
    }

    @Override
    public void onRemoval(RemovalReason reason)
    {
        super.onRemoval(reason);
        DisruptionFields.drop(level(), getUUID());
    }
}
