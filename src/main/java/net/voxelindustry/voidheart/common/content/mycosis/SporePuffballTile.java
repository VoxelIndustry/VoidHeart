package net.voxelindustry.voidheart.common.content.mycosis;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.steamlayer.tile.TileBase;

/**
 * Runs a puffball on {@link PuffballCycle}: the server watches for a player coming near, swells it, bursts it into a cloud that it holds round the
 * puffball for as long as the cloud lingers, touching what breathes it and flashing it into fire if it reaches a flame, and sets the stage it grows back
 * through. The burst's time is synced, so a client's cloud spreads as the server's does.
 */
public class SporePuffballTile extends TileBase
{
    private static final long NEVER = Long.MIN_VALUE;
    private static final int  SPORE = 0xC8B489;
    private static final int  FEEL_TICKS = 4;

    private final long seed;
    private long burstAt = NEVER;
    private long swellUntil = -1;

    public SporePuffballTile(BlockPos pos, BlockState state)
    {
        super(MycosisContent.SPORE_PUFFBALL_TILE, pos, state);
        seed = PuffballCycle.seed(pos.asLong());
    }

    public long seed()
    {
        return seed;
    }

    /** When it last burst, or {@link Long#MIN_VALUE} if it never has. */
    public long burstAt()
    {
        return burstAt;
    }

    /** How far its cloud reaches now, or 0 with no cloud. */
    public double cloudRadius(long time)
    {
        if (burstAt == NEVER || !getBlockState().getValue(SporePuffballBlock.CLOUD))
            return 0;
        return PuffballCycle.cloudRadius(time - burstAt);
    }

    private Vec3 middle()
    {
        return Vec3.atBottomCenterOf(getBlockPos()).add(0, 0.5, 0);
    }

    void tick(Level level, BlockState state)
    {
        long time = level.getGameTime();
        if (level.isClientSide())
        {
            effects(level, state, time);
            return;
        }
        var server = (ServerLevel) level;
        var next = state;

        if (state.getValue(SporePuffballBlock.CLOUD))
        {
            double radius = burstAt == NEVER ? 0 : PuffballCycle.cloudRadius(time - burstAt);
            if (radius <= 0)
                next = next.setValue(SporePuffballBlock.CLOUD, false);
            else if ((time - burstAt) % PuffballCycle.PULSE_TICKS == 0)
            {
                if (touchesFlame(server, radius))
                {
                    flash(server, radius);
                    next = next.setValue(SporePuffballBlock.CLOUD, false);
                }
                else
                    breathe(server, middle(), radius);
            }
        }

        if (state.getValue(SporePuffballBlock.SWELLING))
        {
            if (swellUntil < 0)
                swellUntil = time + PuffballCycle.SWELL_TICKS;
            if (time >= swellUntil)
                next = burst(server, next, time);
        }
        else
        {
            int stage = burstAt == NEVER ? PuffballCycle.RIPE : PuffballCycle.stage(seed, time - burstAt);
            if (stage != state.getValue(SporePuffballBlock.GROWTH))
                next = next.setValue(SporePuffballBlock.GROWTH, stage);
            else if (stage == PuffballCycle.RIPE && Math.floorMod(time + seed, FEEL_TICKS) == 0 && playerNear(server))
                next = startSwell(server, next, time);
        }

        if (next != state)
            level.setBlock(getBlockPos(), next, Block.UPDATE_CLIENTS);
    }

    /**
     * Swells a ripe puffball to burst after its wheeze, when it is struck or shot.
     */
    public void swell(Level level, BlockState state)
    {
        if (!(level instanceof ServerLevel server) || !SporePuffballBlock.isRipe(state) || state.getValue(SporePuffballBlock.SWELLING))
            return;
        level.setBlock(getBlockPos(), startSwell(server, state, level.getGameTime()), Block.UPDATE_CLIENTS);
    }

    private BlockState startSwell(ServerLevel level, BlockState state, long time)
    {
        swellUntil = time + PuffballCycle.SWELL_TICKS;
        level.playSound(null, getBlockPos(), MycosisSounds.PUFFBALL_SWELL, SoundSource.BLOCKS, 1, 0.9F + level.getRandom().nextFloat() * 0.2F);
        return state.setValue(SporePuffballBlock.SWELLING, true);
    }

    private boolean playerNear(ServerLevel level)
    {
        var middle = Vec3.atBottomCenterOf(getBlockPos());
        var box = new AABB(middle, middle).inflate(PuffballCycle.TRIGGER_RANGE + 1);
        for (var player : level.getEntitiesOfClass(Player.class, box, player -> !player.isSpectator() && !player.isCreative() && player.isAlive()))
        {
            if (PuffballCycle.senses(player.getX() - middle.x, player.getY() - middle.y, player.getZ() - middle.z))
                return true;
        }
        return false;
    }

    private BlockState burst(ServerLevel level, BlockState state, long time)
    {
        burstAt = time;
        swellUntil = -1;
        var middle = middle();
        level.sendParticles(new DustParticleOptions(SPORE, 2.5F), middle.x, middle.y, middle.z, 50, 0.8, 0.5, 0.8, 0.02);
        level.sendParticles(ParticleTypes.CRIMSON_SPORE, middle.x, middle.y, middle.z, 40, 1, 0.6, 1, 0.05);
        level.playSound(null, getBlockPos(), MycosisSounds.PUFFBALL_BURST, SoundSource.BLOCKS, 1.2F, 0.8F + level.getRandom().nextFloat() * 0.2F);
        breathe(level, middle, PuffballCycle.CLOUD_LEAST_RADIUS);
        setChanged();
        sync();
        return state.setValue(SporePuffballBlock.SWELLING, false).setValue(SporePuffballBlock.GROWTH, PuffballCycle.SPENT)
                .setValue(SporePuffballBlock.CLOUD, true);
    }

    /**
     * A puffball broken ripe: one breath of spores round it and no cloud, since nothing is left to hold one.
     */
    static void puff(ServerLevel level, BlockPos pos)
    {
        var middle = Vec3.atBottomCenterOf(pos).add(0, 0.5, 0);
        level.sendParticles(new DustParticleOptions(SPORE, 2.5F), middle.x, middle.y, middle.z, 30, 0.6, 0.4, 0.6, 0.02);
        level.playSound(null, pos, MycosisSounds.PUFFBALL_BURST, SoundSource.BLOCKS, 1, 1);
        breathe(level, middle, PuffballCycle.CLOUD_LEAST_RADIUS);
    }

    private static void breathe(ServerLevel level, Vec3 middle, double radius)
    {
        for (var living : level.getEntitiesOfClass(LivingEntity.class, new AABB(middle, middle).inflate(radius + 1), SporePuffballTile::breathes))
        {
            var chest = living.position().add(0, living.getBbHeight() * 0.5, 0);
            if (!PuffballCycle.inCloud(chest.x - middle.x, chest.y - middle.y, chest.z - middle.z, radius + living.getBbWidth() * 0.5))
                continue;
            living.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, PuffballCycle.BLIND_TICKS));
            living.addEffect(new MobEffectInstance(MobEffects.NAUSEA, PuffballCycle.NAUSEA_TICKS));
        }
    }

    private static boolean breathes(LivingEntity living)
    {
        return living.isAlive() && !living.isSpectator() && !(living instanceof Player player && player.isCreative());
    }

    /**
     * Whether the cloud reaches a flame: a lit campfire, magma, lava, fire, a burning ember carpet, or anything burning, an arrow on fire among them.
     */
    private boolean touchesFlame(ServerLevel level, double radius)
    {
        var middle = middle();
        int reach = (int) Math.ceil(radius);
        var cursor = new BlockPos.MutableBlockPos();
        var origin = getBlockPos();
        for (int dy = -reach; dy <= reach; dy++)
        {
            for (int dz = -reach; dz <= reach; dz++)
            {
                for (int dx = -reach; dx <= reach; dx++)
                {
                    cursor.setWithOffset(origin, dx, dy, dz);
                    // The block's nearest point to the cloud's middle
                    double nx = Math.clamp(middle.x, cursor.getX(), cursor.getX() + 1) - middle.x;
                    double ny = Math.clamp(middle.y, cursor.getY(), cursor.getY() + 1) - middle.y;
                    double nz = Math.clamp(middle.z, cursor.getZ(), cursor.getZ() + 1) - middle.z;
                    if (PuffballCycle.inCloud(nx, ny, nz, radius) && isFlame(level.getBlockState(cursor)))
                        return true;
                }
            }
        }
        return !level.getEntities((Entity) null, new AABB(middle, middle).inflate(radius), entity -> entity.isOnFire() && !entity.isSpectator()
                && PuffballCycle.inCloud(entity.getX() - middle.x, entity.getY() + entity.getBbHeight() * 0.5 - middle.y, entity.getZ() - middle.z,
                radius + entity.getBbWidth() * 0.5)).isEmpty();
    }

    public static boolean isFlame(BlockState state)
    {
        return CampfireBlock.isLitCampfire(state) || state.is(Blocks.MAGMA_BLOCK) || state.is(BlockTags.FIRE) || state.getFluidState().is(FluidTags.LAVA)
               || EmberMyceliumBlock.isBurning(state);
    }

    /**
     * The cloud goes up at once: everything in it is hurt a little and set alight, ember carpets under it wake, and the cloud is gone.
     */
    private void flash(ServerLevel level, double radius)
    {
        var middle = middle();
        level.sendParticles(ParticleTypes.FLAME, middle.x, middle.y, middle.z, 80, radius * 0.5, radius * 0.4, radius * 0.5, 0.06);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, middle.x, middle.y + 0.5, middle.z, 20, radius * 0.4, 0.4, radius * 0.4, 0.02);
        level.sendParticles(ParticleTypes.LAVA, middle.x, middle.y, middle.z, 8, radius * 0.4, 0.2, radius * 0.4, 0);
        level.playSound(null, getBlockPos(), MycosisSounds.PUFFBALL_FLASH, SoundSource.BLOCKS, 1.5F, 0.8F + level.getRandom().nextFloat() * 0.2F);

        var source = level.damageSources().source(MycosisContent.SPORE_FLASH);
        for (var living : level.getEntitiesOfClass(LivingEntity.class, new AABB(middle, middle).inflate(radius + 1), SporePuffballTile::breathes))
        {
            var chest = living.position().add(0, living.getBbHeight() * 0.5, 0);
            if (!PuffballCycle.inCloud(chest.x - middle.x, chest.y - middle.y, chest.z - middle.z, radius + living.getBbWidth() * 0.5))
                continue;
            living.hurtServer(level, source, PuffballCycle.FLASH_DAMAGE);
            if (!living.fireImmune())
                living.igniteForSeconds(PuffballCycle.FLASH_FIRE_SECONDS);
        }

        int reach = (int) Math.ceil(radius);
        var origin = getBlockPos();
        for (int dy = -reach - 1; dy <= reach; dy++)
        {
            for (int dz = -reach; dz <= reach; dz++)
            {
                for (int dx = -reach; dx <= reach; dx++)
                {
                    if (PuffballCycle.inCloud(dx, dy + 0.5, dz, radius + 0.5))
                        EmberMyceliumBlock.wake(level, origin.offset(dx, dy, dz));
                }
            }
        }
    }

    private void effects(Level level, BlockState state, long time)
    {
        var random = level.getRandom();
        var middle = middle();
        if (state.getValue(SporePuffballBlock.SWELLING))
        {
            level.addParticle(ParticleTypes.CRIMSON_SPORE, middle.x + (random.nextDouble() - 0.5) * 0.6, middle.y, middle.z + (random.nextDouble() - 0.5) * 0.6,
                    0, 0.05, 0);
            level.addParticle(new DustParticleOptions(SPORE, 1), middle.x + (random.nextDouble() - 0.5) * 0.5, middle.y + 0.1,
                    middle.z + (random.nextDouble() - 0.5) * 0.5, 0, 0.04, 0);
        }
        double radius = cloudRadius(time);
        if (radius > 0)
        {
            // Fills the cloud's sphere evenly, thicker near the middle, drifting slowly
            for (int i = 0; i < 4; i++)
            {
                double u = random.nextDouble() * 2 - 1, v = random.nextDouble() * 2 - 1, w = random.nextDouble() * 2 - 1;
                if (u * u + v * v + w * w > 1)
                    continue;
                double x = middle.x + u * radius, y = middle.y + v * radius * 0.7, z = middle.z + w * radius;
                level.addParticle(new DustParticleOptions(SPORE, 2.2F), x, y, z, 0, 0.005, 0);
                if (random.nextInt(3) == 0)
                    level.addParticle(ParticleTypes.CRIMSON_SPORE, x, y, z, 0, 0, 0);
            }
        }
        else if (SporePuffballBlock.isRipe(state) && random.nextInt(40) == 0)
            level.addParticle(ParticleTypes.CRIMSON_SPORE, middle.x, middle.y + 0.1, middle.z, 0, 0.01, 0);
    }

    @Override
    protected void loadAdditional(ValueInput input)
    {
        super.loadAdditional(input);
        burstAt = input.getLongOr("burst_at", NEVER);
    }

    @Override
    protected void saveAdditional(ValueOutput output)
    {
        super.saveAdditional(output);
        if (burstAt != NEVER)
            output.putLong("burst_at", burstAt);
    }
}
