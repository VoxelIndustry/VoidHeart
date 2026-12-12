package net.voxelindustry.voidheart.common.content.shores.army;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

/**
 * A piece of a wreck a Wreck-engine tore from itself and hurled: one block of a taken world, lobbed in an arc ({@link HurlArc}) to where its target stood, tumbling, and
 * bursting where it lands or on whatever it strikes, hurting every creature near but the army. It leaves nothing behind.
 */
public class WreckDebris extends Entity
{
    private static final EntityDataAccessor<BlockState> DATA_STATE = SynchedEntityData.defineId(WreckDebris.class, EntityDataSerializers.BLOCK_STATE);

    /** What a wreck is made of, the overworld's, the dungeons' and the districts' alike. */
    private static final BlockState[] PIECES = {
            Blocks.COBBLESTONE.defaultBlockState(), Blocks.MOSSY_COBBLESTONE.defaultBlockState(), Blocks.OAK_PLANKS.defaultBlockState(),
            Blocks.SPRUCE_PLANKS.defaultBlockState(), Blocks.CRACKED_STONE_BRICKS.defaultBlockState(), Blocks.POLISHED_ANDESITE.defaultBlockState(),
            Blocks.DEEPSLATE_TILES.defaultBlockState() };

    public static final float  DAMAGE   = 10;
    public static final double RADIUS   = 1.6;
    private static final int   MAX_TICKS = 120;
    private static final int   SHARDS    = 30;

    private @Nullable LivingEntity thrower;

    public WreckDebris(EntityType<? extends WreckDebris> type, Level level)
    {
        super(type, level);
    }

    /** Hurls a piece from a thrower's hands at a place. */
    public static void hurl(ServerLevel level, LivingEntity thrower, Vec3 from, Vec3 at)
    {
        var debris = new WreckDebris(VoidHeartEntities.WRECK_DEBRIS, level);
        debris.thrower = thrower;
        debris.entityData.set(DATA_STATE, PIECES[level.getRandom().nextInt(PIECES.length)]);
        debris.setPos(from);
        debris.setDeltaMovement(HurlArc.launch(from, at));
        level.addFreshEntity(debris);
    }

    public BlockState state()
    {
        return entityData.get(DATA_STATE);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        builder.define(DATA_STATE, PIECES[0]);
    }

    @Override
    public void tick()
    {
        super.tick();
        var motion = getDeltaMovement();
        setDeltaMovement(motion.x, motion.y - HurlArc.GRAVITY, motion.z);
        move(MoverType.SELF, getDeltaMovement());
        if (!(level() instanceof ServerLevel level))
            return;
        if (onGround() || horizontalCollision || verticalCollision || tickCount > MAX_TICKS || struckSomeone(level))
            burst(level);
    }

    private boolean struckSomeone(ServerLevel level)
    {
        return !level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(0.2), this::hurts).isEmpty();
    }

    private boolean hurts(LivingEntity living)
    {
        return living.isAlive() && !(living instanceof ArmyMob) && !living.isSpectator() && !(living instanceof Player player && player.isCreative());
    }

    private void burst(ServerLevel level)
    {
        DamageSource source = level.damageSources().mobProjectile(this, thrower);
        var box = new AABB(position(), position()).inflate(RADIUS);
        for (var living : level.getEntitiesOfClass(LivingEntity.class, box, this::hurts))
        {
            if (living.distanceToSqr(position()) <= RADIUS * RADIUS * 1.5)
                living.hurtServer(level, source, DAMAGE);
        }
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state()), getX(), getY() + 0.4, getZ(), SHARDS, 0.4, 0.3, 0.4, 0.15);
        level.playSound(null, getX(), getY(), getZ(), VoidHeartSounds.WRECK_DEBRIS_BURST, SoundSource.HOSTILE, 1, 0.9F + random.nextFloat() * 0.2F);
        discard();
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
