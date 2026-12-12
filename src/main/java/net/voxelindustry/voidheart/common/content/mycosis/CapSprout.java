package net.voxelindustry.voidheart.common.content.mycosis;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.mycosis.CapSowing.Stage;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

import java.util.UUID;
import java.util.function.Consumer;

/**
 * A sprout the Cap Mother sowed: it takes root, grows and ripens, glowing brighter, and bursts eight seconds after it landed into a flash of burning spores
 * that hurts and sets alight every creature round it, its mother too, and wakes the ember carpets and puffballs it reaches. One blow or a player's step
 * crushes it, and its mother may stoop to eat it ripe. It keeps no save: a sprout is only ever a few seconds old.
 */
public class CapSprout extends Mob
{
    public static final float WIDTH = 0.5F;
    public static final float HEIGHT = 0.5F;

    private static final EntityDataAccessor<Long> DATA_BORN = SynchedEntityData.defineId(CapSprout.class, EntityDataSerializers.LONG);
    /** How many ticks of its growth pass in one: 1 for the Cap Mother's, faster for a litany's. */
    private static final EntityDataAccessor<Float> DATA_PACE = SynchedEntityData.defineId(CapSprout.class, EntityDataSerializers.FLOAT);
    /** How far a litany's sprout's burst sets off the ripe sprouts round it. */
    public static final double SET_OFF_REACH = 3;
    private static final long UNBORN = Long.MIN_VALUE;
    /** How far over its root a player's feet may be and still crush it. */
    private static final double TREAD_HEIGHT = 0.6;

    private @Nullable UUID mother;
    /** For a sprout a litany sowed, what its burst does to each creature it reaches in place of the spores' own flash; never saved. */
    private @Nullable Consumer<LivingEntity> sownFlash;

    public CapSprout(EntityType<? extends CapSprout> type, Level level)
    {
        super(type, level);
        xpReward = 0;
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 1).add(Attributes.MOVEMENT_SPEED, 0).add(Attributes.KNOCKBACK_RESISTANCE, 1);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_BORN, UNBORN);
        builder.define(DATA_PACE, 1F);
    }

    public void sowedBy(LivingEntity mother)
    {
        this.mother = mother.getUUID();
    }

    public boolean sowedBy(UUID mother)
    {
        return mother.equals(this.mother);
    }

    /**
     * Makes it a litany's sprout: it grows at that pace, its burst does what the litany says to each creature it reaches and sets off the ripe sprouts round
     * it, and it is never saved.
     */
    public void sowByLitany(float pace, Consumer<LivingEntity> flash)
    {
        entityData.set(DATA_PACE, pace);
        sownFlash = flash;
    }

    /** How far along its growth is, in the Cap Mother's ticks. */
    public long age()
    {
        long born = entityData.get(DATA_BORN);
        return born == UNBORN ? 0 : (long) ((level().getGameTime() - born) * entityData.get(DATA_PACE));
    }

    /** Sets how far along its growth is, for commands, tests and a neighbour's burst setting it off. */
    public void setAge(long age)
    {
        entityData.set(DATA_BORN, level().getGameTime() - (long) Math.ceil(age / entityData.get(DATA_PACE)));
    }

    public Stage stage()
    {
        return CapSowing.stage(age());
    }

    public boolean isRipe()
    {
        return stage() == Stage.RIPE;
    }

    // Ticking ----------------------------------------------------------------------------------------------------------------------------------------------

    @Override
    public void tick()
    {
        super.tick();
        if (!(level() instanceof ServerLevel level) || isRemoved() || isDeadOrDying())
            return;
        if (entityData.get(DATA_BORN) == UNBORN)
            entityData.set(DATA_BORN, level.getGameTime());
        if (stage() == Stage.BURST)
            burst(level);
        else if (trodden(level))
            wither(level, true);
    }

    private boolean trodden(ServerLevel level)
    {
        var box = getBoundingBox();
        for (var player : level.getEntitiesOfClass(Player.class, box.inflate(0.05), player -> player.isAlive() && !player.isSpectator()))
        {
            if (player.getY() <= box.minY + TREAD_HEIGHT && player.getY() >= box.minY - 0.2)
                return true;
        }
        return false;
    }

    /**
     * Bursts into a flash of burning spores: every creature in it is hurt and set alight, sprouts excepted, and ember carpets and ripe puffballs in reach
     * wake.
     */
    public void burst(ServerLevel level)
    {
        var middle = position().add(0, HEIGHT * 0.5, 0);
        double radius = CapSowing.BURST_RADIUS;
        level.sendParticles(ParticleTypes.FLAME, middle.x, middle.y, middle.z, 60, radius * 0.45, radius * 0.3, radius * 0.45, 0.05);
        level.sendParticles(ParticleTypes.CRIMSON_SPORE, middle.x, middle.y + 0.3, middle.z, 50, radius * 0.5, radius * 0.4, radius * 0.5, 0.02);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, middle.x, middle.y + 0.4, middle.z, 12, radius * 0.3, 0.3, radius * 0.3, 0.02);
        level.playSound(null, middle.x, middle.y, middle.z, VoidHeartSounds.CAP_SPROUT_BURST, SoundSource.HOSTILE, 1.4F, 0.85F + random.nextFloat() * 0.3F);

        var source = level.damageSources().source(MycosisContent.SPORE_FLASH);
        for (var living : level.getEntitiesOfClass(LivingEntity.class, new AABB(middle, middle).inflate(radius + 1), CapSprout::burns))
        {
            var chest = living.position().add(0, living.getBbHeight() * 0.5, 0);
            if (!PuffballCycle.inCloud(chest.x - middle.x, chest.y - middle.y, chest.z - middle.z, radius + living.getBbWidth() * 0.5))
                continue;
            if (sownFlash != null)
            {
                sownFlash.accept(living);
                continue;
            }
            living.hurtServer(level, source, CapSowing.BURST_DAMAGE);
            if (!living.fireImmune())
                living.igniteForSeconds(CapSowing.BURST_FIRE_SECONDS);
        }
        // A litany's burst sets off whatever ripe sprout stands near, on the next tick, and the caster's harm goes with it, sparing whom they spare
        if (sownFlash != null)
        {
            for (var near : level.getEntitiesOfClass(CapSprout.class, getBoundingBox().inflate(SET_OFF_REACH), sprout -> sprout != this && sprout.isRipe()))
            {
                if (near.sownFlash == null)
                    near.sownFlash = sownFlash;
                near.setAge(CapSowing.BURST_AT);
            }
        }

        int reach = (int) Math.ceil(radius);
        var origin = blockPosition();
        var cursor = new BlockPos.MutableBlockPos();
        for (int dy = -reach - 1; dy <= reach; dy++)
        {
            for (int dz = -reach; dz <= reach; dz++)
            {
                for (int dx = -reach; dx <= reach; dx++)
                {
                    if (!PuffballCycle.inCloud(dx, dy + 0.5, dz, radius + 0.5))
                        continue;
                    cursor.setWithOffset(origin, dx, dy, dz);
                    EmberMyceliumBlock.wake(level, cursor.immutable());
                    var state = level.getBlockState(cursor);
                    if (state.is(MycosisContent.SPORE_PUFFBALL) && level.getBlockEntity(cursor) instanceof SporePuffballTile puffball)
                        puffball.swell(level, state);
                }
            }
        }
        discard();
    }

    private static boolean burns(LivingEntity living)
    {
        return living.isAlive() && !(living instanceof CapSprout) && !living.isSpectator() && !(living instanceof Player player && player.isCreative());
    }

    /** Crushes it, or its mother eats it: it goes with a squelch and no burst. */
    public void wither(ServerLevel level, boolean crushed)
    {
        var middle = position().add(0, HEIGHT * 0.4, 0);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.CRIMSON_FUNGUS.defaultBlockState()), middle.x, middle.y, middle.z, 14, 0.15,
                0.1, 0.15, 0.05);
        level.sendParticles(ParticleTypes.CRIMSON_SPORE, middle.x, middle.y, middle.z, 8, 0.2, 0.1, 0.2, 0.01);
        if (crushed)
            level.playSound(null, middle.x, middle.y, middle.z, VoidHeartSounds.CAP_SPROUT_CRUSH, SoundSource.HOSTILE, 1, 0.9F + random.nextFloat() * 0.3F);
        discard();
    }

    // Blows ------------------------------------------------------------------------------------------------------------------------------------------------

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount)
    {
        if (isRemoved() || isInvulnerableTo(level, source) || amount <= 0)
            return false;
        // Another sprout's flash, or the embers it stands in, leave it to its own burst
        if (source.is(MycosisContent.SPORE_FLASH) || source.getEntity() == null && source.getDirectEntity() == null
                                                          && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY))
            return false;
        wither(level, true);
        return true;
    }

    @Override
    public boolean isPushable()
    {
        return false;
    }

    @Override
    protected void doPush(Entity entity)
    {
    }

    @Override
    protected void pushEntities()
    {
    }

    @Override
    public boolean shouldBeSaved()
    {
        return sownFlash == null && super.shouldBeSaved();
    }

    @Override
    public boolean isPersistenceRequired()
    {
        return true;
    }

    @Override
    public boolean removeWhenFarAway(double distanceSqr)
    {
        return false;
    }

    @Override
    public boolean shouldDropExperience()
    {
        return false;
    }
}
