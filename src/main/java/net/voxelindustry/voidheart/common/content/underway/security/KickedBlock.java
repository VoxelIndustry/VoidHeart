package net.voxelindustry.voidheart.common.content.underway.security;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.voxelindustry.voidheart.common.content.underway.SecurityBalance;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * A block of a thin wall a machine kicked out, tumbling along the way of the kick. It strikes everyone in its way once but the fort's own machines, throwing
 * them along with it, and breaks against the first wall or once it has skidded to a stop, dropping what it would have if mined.
 */
public class KickedBlock extends Entity
{
    private static final EntityDataAccessor<BlockState> DATA_STATE = SynchedEntityData.defineId(KickedBlock.class, EntityDataSerializers.BLOCK_STATE);

    private static final double GRAVITY   = 0.04;
    private static final double LIFT      = 0.12;
    private static final double SKID      = 0.86;
    private static final double SPENT     = 0.2;
    private static final int    MAX_TICKS = 60;
    private static final int    SHARDS    = 24;

    private final List<ItemStack> drops  = new ArrayList<>();
    private final Set<UUID>       struck = new HashSet<>();
    private @Nullable LivingEntity kicker;

    public KickedBlock(EntityType<? extends KickedBlock> type, Level level)
    {
        super(type, level);
    }

    /** Sends a block flying. What it held spills where it stood. */
    static void kick(ServerLevel level, LivingEntity kicker, BlockPos pos, Direction way)
    {
        var state = level.getBlockState(pos);
        var holder = level.getBlockEntity(pos);
        var flying = new KickedBlock(VoidHeartEntities.KICKED_BLOCK, level);
        flying.kicker = kicker;
        flying.entityData.set(DATA_STATE, state);
        if (level.getGameRules().get(GameRules.BLOCK_DROPS))
        {
            var drops = Block.getDrops(state, level, pos, holder);
            // One that may carry things inside its own item is left where it stood, never in the air
            if (holder != null)
                drops.forEach(drop -> Block.popResource(level, pos, drop));
            else
                flying.drops.addAll(drops);
        }
        level.removeBlock(pos, false);
        // What breaking it lets out, such as an ore's experience or what infests it
        state.spawnAfterBreak(level, pos, ItemStack.EMPTY, true);
        level.gameEvent(GameEvent.BLOCK_DESTROY, pos, GameEvent.Context.of(kicker, state));
        flying.setPos(pos.getX() + 0.5, pos.getY() + 0.05, pos.getZ() + 0.5);
        flying.setDeltaMovement(way.getStepX() * SecurityBalance.KICK_FLIGHT, LIFT, way.getStepZ() * SecurityBalance.KICK_FLIGHT);
        level.addFreshEntity(flying);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, SHARDS / 2, 0.4, 0.4, 0.4, 0.1);
    }

    public BlockState state()
    {
        return entityData.get(DATA_STATE);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        builder.define(DATA_STATE, Blocks.COBBLESTONE.defaultBlockState());
    }

    @Override
    public void tick()
    {
        super.tick();
        var motion = getDeltaMovement().add(0, -GRAVITY, 0);
        setDeltaMovement(motion);
        var before = getBoundingBox();
        move(MoverType.SELF, motion);
        boolean walled = horizontalCollision;
        if (level() instanceof ServerLevel level)
        {
            strike(level, before.minmax(getBoundingBox()));
            if (walled || tickCount > MAX_TICKS || getDeltaMovement().horizontalDistance() < SPENT)
            {
                burst(level);
                return;
            }
        }
        if (onGround())
            setDeltaMovement(getDeltaMovement().multiply(SKID, 1, SKID));
    }

    private void strike(ServerLevel level, net.minecraft.world.phys.AABB swept)
    {
        var motion = getDeltaMovement();
        for (var body : level.getEntitiesOfClass(LivingEntity.class, swept.inflate(0.1), this::strikes))
        {
            struck.add(body.getUUID());
            var source = level.damageSources().mobProjectile(this, kicker);
            if (body.hurtServer(level, source, SecurityBalance.KICK_BLOCK_DAMAGE))
                body.knockback(SecurityBalance.KICK_BLOCK_KNOCKBACK, -motion.x, -motion.z, source, SecurityBalance.KICK_BLOCK_DAMAGE);
        }
    }

    private boolean strikes(LivingEntity body)
    {
        return body.isAlive() && body != kicker && !struck.contains(body.getUUID()) && !(body instanceof SecurityMob) && !(body instanceof MountedUnit)
                && !(body instanceof Player player && (player.isCreative() || player.isSpectator()));
    }

    private void burst(ServerLevel level)
    {
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state()), getX(), getY() + 0.45, getZ(), SHARDS, 0.35, 0.3, 0.35, 0.15);
        level.playSound(null, getX(), getY(), getZ(), state().getSoundType().getBreakSound(), SoundSource.BLOCKS, 1.2F, 0.7F);
        for (var drop : drops)
            spawnAtLocation(level, drop);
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
        entityData.set(DATA_STATE, input.read("state", BlockState.CODEC).orElse(state()));
        drops.clear();
        drops.addAll(input.read("drops", ItemStack.CODEC.listOf()).orElse(List.of()));
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output)
    {
        output.store("state", BlockState.CODEC, state());
        output.store("drops", ItemStack.CODEC.listOf(), List.copyOf(drops));
    }
}
