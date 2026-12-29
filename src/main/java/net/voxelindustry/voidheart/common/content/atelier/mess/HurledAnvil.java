package net.voxelindustry.voidheart.common.content.atelier.mess;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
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
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.shores.army.HurlArc;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.common.content.atelier.mess.AtelierBalance.*;

/**
 * An anvil dropped on the Kernacian Mess, which it caught and threw: it flies in a low arc to where its target stood, strikes whoever it meets or lands
 * next to, and is left there to be picked up.
 */
public class HurledAnvil extends Entity
{
    private static final EntityDataAccessor<BlockState> DATA_STATE = SynchedEntityData.defineId(HurledAnvil.class, EntityDataSerializers.BLOCK_STATE);

    private static final int MAX_TICKS = 100;

    private @Nullable KernacianMess thrower;

    public HurledAnvil(EntityType<? extends HurledAnvil> type, Level level)
    {
        super(type, level);
    }

    /** @param from the middle of the hand it leaves */
    public static void hurl(ServerLevel level, KernacianMess thrower, BlockState state, Vec3 from, Vec3 at)
    {
        var anvil = new HurledAnvil(VoidHeartEntities.HURLED_ANVIL, level);
        anvil.thrower = thrower;
        anvil.entityData.set(DATA_STATE, state);
        var feet = from.subtract(0, anvil.getBbHeight() / 2, 0);
        anvil.setPos(feet);
        int ticks = Math.max(ANVIL_FLIGHT_LEAST, (int) Math.ceil(at.subtract(feet).horizontalDistance() / ANVIL_PACE));
        anvil.setDeltaMovement(HurlArc.launch(feet, at, ticks));
        level.addFreshEntity(anvil);
    }

    public BlockState state()
    {
        return entityData.get(DATA_STATE);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        builder.define(DATA_STATE, Blocks.ANVIL.defaultBlockState());
    }

    @Override
    public void tick()
    {
        super.tick();
        var motion = getDeltaMovement();
        setDeltaMovement(motion.x, motion.y - HurlArc.GRAVITY, motion.z);
        var before = getBoundingBox();
        move(MoverType.SELF, getDeltaMovement());
        if (!(level() instanceof ServerLevel level))
            return;
        // It covers more than its own size in a tick, so whoever it went through on the way counts
        boolean met = !level.getEntitiesOfClass(LivingEntity.class, before.minmax(getBoundingBox()), this::strikes).isEmpty();
        if (met || onGround() || horizontalCollision || verticalCollision || tickCount > MAX_TICKS)
            land(level, before.minmax(getBoundingBox()));
    }

    private boolean strikes(LivingEntity body)
    {
        return body != thrower && body.isAlive() && !(body instanceof Player player && (player.isCreative() || player.isSpectator()));
    }

    private void land(ServerLevel level, AABB passed)
    {
        for (var body : level.getEntitiesOfClass(LivingEntity.class, passed.inflate(ANVIL_HIT_RADIUS), this::strikes))
        {
            if (Math.sqrt(body.getBoundingBox().distanceToSqr(position())) > ANVIL_HIT_RADIUS && !body.getBoundingBox().intersects(passed))
                continue;
            // As with the blows of its own arms, none is lost to the moment of grace after another
            body.damageCooldownTime = 0;
            body.hurtServer(level, level.damageSources().source(KernacianMess.BLOW, this, thrower), ANVIL_DAMAGE);
        }
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 1.5F, 0.7F);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state()), getX(), getY() + 0.3, getZ(), 24, 0.4, 0.2, 0.4, 0.15);
        if (level.getGameRules().get(GameRules.ENTITY_DROPS))
            spawnAtLocation(level, state().getBlock());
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
    protected void readAdditionalSaveData(ValueInput input)
    {
        input.read("anvil", BlockState.CODEC).ifPresent(state -> entityData.set(DATA_STATE, state));
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output)
    {
        output.store("anvil", BlockState.CODEC, state());
    }
}
