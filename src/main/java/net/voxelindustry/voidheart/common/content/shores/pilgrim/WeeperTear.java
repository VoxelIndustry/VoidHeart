package net.voxelindustry.voidheart.common.content.shores.pilgrim;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.shores.BlackBloodPoolBlock;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;
import net.voxelindustry.voidheart.common.content.shores.army.ArmyMob;
import net.voxelindustry.voidheart.common.curse.Corruption;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.world.shores.WeepingPools;
import org.jspecify.annotations.Nullable;

/**
 * A place the Weeper weeps onto: a dark mark spreading on the floor for {@link #FUSE} ticks, then black blood falls on it, hurting, slowing and corrupting
 * whoever stands in it, and pools there. Whoever steps out of it in time is spared, but the pool stays.
 */
public class WeeperTear extends Entity
{
    public static final int    FUSE     = 34;
    /** How long the blood takes to fall before it strikes, the last of the fuse. */
    public static final int    FALL     = 8;
    public static final double RADIUS   = 1.5;
    /** How high over the mark the blood starts falling. */
    public static final double FALL_FROM = 7;
    public static final float  DAMAGE   = 20;
    public static final int    SLOWED   = 3 * 20;
    private static final int   SLOWNESS = 1;
    /** How much the blood corrupts whoever it falls on. */
    public static final int    TAINT    = 2;
    private static final int   BURST    = 30;

    private @Nullable Pilgrim weeper;

    public WeeperTear(EntityType<? extends WeeperTear> type, Level level)
    {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    /** Marks a place on the floor to weep onto. */
    public static void mark(ServerLevel level, Pilgrim weeper, BlockPos floor)
    {
        var tear = new WeeperTear(VoidHeartEntities.WEEPER_TEAR, level);
        tear.weeper = weeper;
        tear.setPos(Vec3.atBottomCenterOf(floor));
        level.addFreshEntity(tear);
    }

    /** How far the mark has spread, 0 to 1. */
    public static float spread(float age)
    {
        return Math.min(1, age / (FUSE - FALL));
    }

    /** How far the blood has fallen toward the mark, 0 before it starts to 1 as it strikes. */
    public static float fallen(float age)
    {
        return Math.clamp((age - (FUSE - FALL)) / FALL, 0, 1);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
    }

    @Override
    public void tick()
    {
        super.tick();
        if (weeper != null && weeper.isRemoved())
        {
            discard();
            return;
        }
        if (!(level() instanceof ServerLevel level) || tickCount < FUSE)
            return;
        strike(level);
        discard();
    }

    private void strike(ServerLevel level)
    {
        var box = new AABB(getX() - RADIUS, getY() - 0.2, getZ() - RADIUS, getX() + RADIUS, getY() + 2.5, getZ() + RADIUS);
        DamageSource source = weeper != null ? weeper.rite(this) : level.damageSources().magic();
        for (var living : level.getEntitiesOfClass(LivingEntity.class, box, living -> living.isAlive() && !(living instanceof ArmyMob) && !(living instanceof Pilgrim)))
        {
            double dx = living.getX() - getX(), dz = living.getZ() - getZ();
            if (dx * dx + dz * dz > RADIUS * RADIUS || living.isSpectator() || living instanceof Player player && player.isCreative())
                continue;
            living.hurtServer(level, source, DAMAGE);
            living.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, SLOWED, SLOWNESS), weeper);
            if (living instanceof ServerPlayer player)
                Corruption.raise(player, TAINT);
        }
        pool(level);
        level.sendParticles(new DustParticleOptions(Pilgrim.BLOOD, 2), getX(), getY() + 0.3, getZ(), BURST, RADIUS * 0.5, 0.2, RADIUS * 0.5, 0.08);
        level.playSound(null, getX(), getY(), getZ(), VoidHeartSounds.WEEPER_TEAR, SoundSource.HOSTILE, 1.5F, 0.9F + random.nextFloat() * 0.2F);
    }

    /** The blood pools where it fell, on the same floor only. */
    private void pool(ServerLevel level)
    {
        var pool = (BlackBloodPoolBlock) ShoresContent.BLACK_BLOOD_POOL;
        var middle = blockPosition();
        for (int[] cell : WeepingPools.cells(random.nextLong()))
        {
            var pos = middle.offset(cell[0], 0, cell[1]);
            if (!level.getBlockState(pos).canBeReplaced() || weeper != null && weeper.citadel() != null
                                                               && !weeper.citadel().inHall(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5))
                continue;
            var state = pool.placed(level, pos);
            if (state == null)
                continue;
            level.setBlock(pos, state, BlackBloodPoolBlock.UPDATE_ALL);
            if (weeper != null)
                weeper.remember(pos);
        }
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage)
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
