package net.voxelindustry.voidheart.common.content.geode;

import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.mob.VoidMonster;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds.MobSounds;
import org.jspecify.annotations.Nullable;

import java.util.EnumSet;
import java.util.List;

/**
 * The Geode Reliquary's Peacock: an enamel and crystal bird the size of a horse. It runs from players on sight and grazes the geodes' clusters as it
 * goes, each one growing a gem eye in its train. With a full train, or cornered, it turns and fans: the gems fly at its foe in a volley and the
 * resonant crystal around rings apart. Then it runs again, its train bare. Blows on its train knock gems loose, and it drops what it carried.
 */
public class Peacock extends VoidMonster
{
    public static final float WIDTH = 1.3F;
    public static final float HEIGHT = 2.1F;

    private static final EntityDataAccessor<Integer> DATA_TRAIN = SynchedEntityData.defineId(Peacock.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_FAN = SynchedEntityData.defineId(Peacock.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_GRAZE = SynchedEntityData.defineId(Peacock.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_PECK = SynchedEntityData.defineId(Peacock.class, EntityDataSerializers.INT);

    public static final int HEALTH = 80;
    private static final double ARMOR = 4;
    private static final double SPEED = 0.3;
    private static final double FOLLOW_RANGE = 32;
    private static final int EXPERIENCE = 25;

    private static final double FLEE_SPEED = 1.4;
    private static final double GRAZE_WALK_SPEED = 0.9;
    private static final int REPATH_TICKS = 8;
    /** Where it may run to, and how many places it weighs each time. */
    private static final int FLEE_HORIZONTAL = 14;
    private static final int FLEE_VERTICAL = 5;
    private static final int FLEE_CANDIDATES = 8;
    /** A place to run to with a cluster beside it is worth this many blocks further from its foe. */
    private static final double CLUSTER_BONUS = 6;
    private static final int CLUSTER_NEAR = 3;
    /** A failed search for somewhere to run counts this many ticks toward being cornered. */
    private static final int NOWHERE_TO_RUN = 3;

    /** How far it looks for clusters to walk to while at ease, and how often. */
    private static final int GRAZE_SEARCH = 14;
    private static final int GRAZE_SEARCH_HEIGHT = 4;
    private static final int GRAZE_SEARCH_EVERY = 40;
    /** A cluster within this of its middle it stoops to, even while running. */
    private static final double SNATCH_REACH = 2.1;
    private static final int SNATCH_CHECK_EVERY = 4;

    /** Where the train's gems leave from when it fans: above and behind its back. */
    private static final double VOLLEY_HEIGHT = 1.8;
    private static final double VOLLEY_BACK = 0.6;

    private final PeacockTrain train = new PeacockTrain();
    private int fanCooldown;
    private int peckCooldown;
    private int cornerTicks;
    private float fanYaw;
    private @Nullable BlockPos grazing;
    private @Nullable BlockPos clusterSpot;
    private int searchDelay;

    public Peacock(EntityType<? extends Peacock> type, Level level)
    {
        super(type, level);
        xpReward = EXPERIENCE;
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return attributes(HEALTH, PeacockTrain.PECK_DAMAGE, SPEED)
                .add(Attributes.ARMOR, ARMOR)
                .add(Attributes.STEP_HEIGHT, 1)
                .add(Attributes.FOLLOW_RANGE, FOLLOW_RANGE);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_TRAIN, 0);
        builder.define(DATA_FAN, 0);
        builder.define(DATA_GRAZE, 0);
        builder.define(DATA_PECK, 0);
    }

    @Override
    protected void registerGoals()
    {
        goalSelector.addGoal(1, new FanGoal());
        goalSelector.addGoal(2, new FleeGoal());
        goalSelector.addGoal(3, new GrazeGoal());
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.7));
        addIdleGoals(6);
        addPlayerTarget(true);
    }

    @Override
    protected MobSounds sounds()
    {
        return VoidHeartSounds.PEACOCK;
    }

    // State ---------------------------------------------------------------------------------------------------------------

    /** The gem eyes in its train, as the client last heard. */
    public List<GeodeCrystal> gems()
    {
        return PeacockTrain.decode(entityData.get(DATA_TRAIN));
    }

    public int fanTicks()
    {
        return entityData.get(DATA_FAN);
    }

    public int grazeTicks()
    {
        return entityData.get(DATA_GRAZE);
    }

    public int peckTicks()
    {
        return entityData.get(DATA_PECK);
    }

    public boolean isCornered()
    {
        return cornerTicks >= PeacockTrain.CORNER_TICKS;
    }

    /** Sets its train, for loading, commands and tests. */
    public void setTrain(List<GeodeCrystal> gems)
    {
        train.set(gems);
        syncTrain();
    }

    private void syncTrain()
    {
        entityData.set(DATA_TRAIN, PeacockTrain.encode(train.gems()));
    }

    @Override
    public void addAdditionalSaveData(ValueOutput output)
    {
        super.addAdditionalSaveData(output);
        output.putInt("Train", PeacockTrain.encode(train.gems()));
    }

    @Override
    public void readAdditionalSaveData(ValueInput input)
    {
        super.readAdditionalSaveData(input);
        setTrain(PeacockTrain.decode(input.getIntOr("Train", 0)));
    }

    // Blows -------------------------------------------------------------------------------------------------------------

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount)
    {
        boolean hurt = super.hurtServer(level, source, amount);
        if (!hurt || train.isBare())
            return hurt;
        var from = source.getSourcePosition();
        if (from == null && source.getEntity() != null)
            from = source.getEntity().position();
        // A blow on the train knocks its outermost gem loose
        if (from != null && PeacockTrain.onTrain(from.x - getX(), from.z - getZ(), yBodyRot))
        {
            train.knockLoose().ifPresent(crystal ->
            {
                var behind = trainPoint(1.0);
                var gem = spawnAtLocation(level, new ItemStack(shard(crystal)), new Vec3(behind.x - getX(), behind.y - getY(), behind.z - getZ()));
                if (gem != null)
                    gem.setDeltaMovement(gem.getDeltaMovement().add((random.nextDouble() - 0.5) * 0.2, 0.25, (random.nextDouble() - 0.5) * 0.2));
                playSound(VoidHeartSounds.PEACOCK_GEM_LOOSE, 1.0F, 0.9F + random.nextFloat() * 0.3F);
                level.sendParticles(GeodeContent.shardParticle(crystal), behind.x, behind.y, behind.z, 10, 0.2, 0.2, 0.2, 0.15);
            });
            syncTrain();
        }
        return hurt;
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean killedByPlayer)
    {
        super.dropCustomDeathLoot(level, source, killedByPlayer);
        // The crystal it grazed comes back as the shards it was
        for (var crystal : train.fan())
            spawnAtLocation(level, shard(crystal));
        syncTrain();
    }

    public static Item shard(GeodeCrystal crystal)
    {
        return crystal == GeodeCrystal.RUBRUM ? VoidHeartItems.RUBRUM_SHARD : VoidHeartItems.AZURIUM_SHARD;
    }

    /** A point along its train behind it, from 0 at its rump outward. */
    private Vec3 trainPoint(double along)
    {
        float yaw = yBodyRot * Mth.DEG_TO_RAD;
        return new Vec3(getX() + Mth.sin(yaw) * (0.6 + along), getY() + 1.0, getZ() - Mth.cos(yaw) * (0.6 + along));
    }

    // Ticking ----------------------------------------------------------------------------------------------------------

    @Override
    public void aiStep()
    {
        super.aiStep();
        if (level() instanceof ServerLevel level)
        {
            if (fanCooldown > 0)
                fanCooldown--;
            if (peckCooldown > 0)
                peckCooldown--;
            if (peckTicks() > 0)
                entityData.set(DATA_PECK, peckTicks() >= PeacockTrain.PECK_TICKS ? 0 : peckTicks() + 1);
            tickCornered();
            tickFan(level);
            tickGraze(level);
            if (grazeTicks() == 0 && fanTicks() == 0 && !train.isFull() && (tickCount + getId()) % SNATCH_CHECK_EVERY == 0)
            {
                var cluster = clusterWithin(level, SNATCH_REACH);
                if (cluster != null)
                    startGraze(cluster);
            }
        }
        else
            clientEffects();
    }

    private void tickCornered()
    {
        var target = getTarget();
        if (target != null && target.isAlive() && distanceTo(target) <= PeacockTrain.CORNER_REACH)
            cornerTicks++;
        else
            cornerTicks = Math.max(0, cornerTicks - 2);
    }

    private void clientEffects()
    {
        int fan = fanTicks();
        if (fan > 0 && fan < PeacockTrain.FAN_WINDUP)
        {
            var gems = gems();
            if (!gems.isEmpty() && random.nextInt(2) == 0)
            {
                var crystal = gems.get(random.nextInt(gems.size()));
                float yaw = yBodyRot * Mth.DEG_TO_RAD;
                double spread = (random.nextDouble() - 0.5) * 2.4;
                level().addParticle(GeodeContent.sparkleParticle(crystal), getX() + Mth.sin(yaw) * 0.8 + Mth.cos(yaw) * spread,
                        getY() + 1.4 + random.nextDouble() * 1.2, getZ() - Mth.cos(yaw) * 0.8 + Mth.sin(yaw) * spread, 0, 0.02, 0);
            }
        }
    }

    // Grazing ----------------------------------------------------------------------------------------------------------

    private static boolean isCluster(BlockState state)
    {
        return state.is(GeodeContent.GEODE_CLUSTER);
    }

    /** Stoops over a cluster to take it into its train. */
    public boolean startGraze(BlockPos cluster)
    {
        if (grazeTicks() > 0 || fanTicks() > 0 || train.isFull() || !isCluster(level().getBlockState(cluster)))
            return false;
        grazing = cluster.immutable();
        entityData.set(DATA_GRAZE, 1);
        return true;
    }

    private void tickGraze(ServerLevel level)
    {
        int graze = grazeTicks();
        if (graze == 0)
            return;
        if (grazing == null || !isCluster(level.getBlockState(grazing)))
        {
            entityData.set(DATA_GRAZE, 0);
            grazing = null;
            return;
        }
        getLookControl().setLookAt(grazing.getX() + 0.5, grazing.getY() + 0.3, grazing.getZ() + 0.5);
        if (graze < PeacockTrain.GRAZE_TICKS)
        {
            entityData.set(DATA_GRAZE, graze + 1);
            return;
        }
        var state = level.getBlockState(grazing);
        var crystal = state.getValue(GeodeClusterBlock.CRYSTAL);
        level.levelEvent(LevelEvent.PARTICLES_AND_SOUND_DESTROY_BLOCK, grazing, Block.getId(state));
        level.setBlock(grazing, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        train.graze(crystal);
        syncTrain();
        playSound(VoidHeartSounds.PEACOCK_GRAZE, 1.0F, 0.9F + random.nextFloat() * 0.2F);
        entityData.set(DATA_GRAZE, 0);
        grazing = null;
        clusterSpot = null;
    }

    /** The nearest cluster within reach of its middle. */
    private @Nullable BlockPos clusterWithin(ServerLevel level, double reach)
    {
        var middle = position().add(0, 0.6, 0);
        int span = Mth.ceil(reach);
        BlockPos best = null;
        double bestDistance = reach * reach;
        for (var pos : BlockPos.betweenClosed(BlockPos.containing(middle).offset(-span, -span, -span), BlockPos.containing(middle).offset(span, span, span)))
        {
            double distance = Vec3.atCenterOf(pos).distanceToSqr(middle);
            if (distance <= bestDistance && isCluster(level.getBlockState(pos)))
            {
                bestDistance = distance;
                best = pos.immutable();
            }
        }
        return best;
    }

    private boolean clusterNear(ServerLevel level, BlockPos at)
    {
        for (var pos : BlockPos.betweenClosed(at.offset(-CLUSTER_NEAR, -1, -CLUSTER_NEAR), at.offset(CLUSTER_NEAR, 2, CLUSTER_NEAR)))
        {
            if (isCluster(level.getBlockState(pos)))
                return true;
        }
        return false;
    }

    /** The nearest cluster it could walk up to, while at ease. */
    private @Nullable BlockPos findCluster(ServerLevel level)
    {
        var origin = blockPosition();
        BlockPos best = null;
        double bestDistance = Double.MAX_VALUE;
        var cursor = new BlockPos.MutableBlockPos();
        for (int dy = -GRAZE_SEARCH_HEIGHT; dy <= GRAZE_SEARCH_HEIGHT; dy++)
        {
            for (int dz = -GRAZE_SEARCH; dz <= GRAZE_SEARCH; dz++)
            {
                for (int dx = -GRAZE_SEARCH; dx <= GRAZE_SEARCH; dx++)
                {
                    cursor.set(origin.getX() + dx, origin.getY() + dy, origin.getZ() + dz);
                    if (!isCluster(level.getBlockState(cursor)))
                        continue;
                    double distance = dx * dx + dy * dy + dz * dz;
                    if (distance < bestDistance)
                    {
                        bestDistance = distance;
                        best = cursor.immutable();
                    }
                }
            }
        }
        return best;
    }

    // The fan ----------------------------------------------------------------------------------------------------------

    /** Turns, raises its train and spreads it, to throw its gems once it is open. */
    public boolean startFan()
    {
        if (fanTicks() > 0 || fanCooldown > 0 || train.isBare())
            return false;
        entityData.set(DATA_FAN, 1);
        fanYaw = yBodyRot;
        entityData.set(DATA_GRAZE, 0);
        grazing = null;
        getNavigation().stop();
        playSound(VoidHeartSounds.PEACOCK_FAN, 1.4F, 0.9F + random.nextFloat() * 0.2F);
        return true;
    }

    private void tickFan(ServerLevel level)
    {
        int fan = fanTicks();
        if (fan == 0)
            return;
        // It holds still and faces its foe while the train is up
        setYRot(fanYaw);
        setYBodyRot(fanYaw);
        if (fan == PeacockTrain.FAN_WINDUP)
            volley(level);
        if (fan >= PeacockTrain.FAN_TICKS)
        {
            entityData.set(DATA_FAN, 0);
            fanCooldown = PeacockTrain.FAN_COOLDOWN;
            cornerTicks = 0;
        }
        else
            entityData.set(DATA_FAN, fan + 1);
    }

    private void volley(ServerLevel level)
    {
        var gems = train.fan();
        syncTrain();
        if (gems.isEmpty())
            return;
        float yaw = fanYaw * Mth.DEG_TO_RAD;
        var from = new Vec3(getX() + Mth.sin(yaw) * VOLLEY_BACK, getY() + VOLLEY_HEIGHT, getZ() - Mth.cos(yaw) * VOLLEY_BACK);
        var target = getTarget();
        var toward = target != null && target.isAlive()
                     ? target.getEyePosition().add(0, -0.3, 0).subtract(from)
                     : new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw));
        if (toward.lengthSqr() < 1.0E-6)
            toward = new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw));
        toward = toward.normalize();
        var offsets = PeacockTrain.volleyYaws(gems.size());
        for (int i = 0; i < gems.size(); i++)
        {
            double turn = Math.toRadians(offsets[i]);
            double cos = Math.cos(turn);
            double sin = Math.sin(turn);
            var direction = new Vec3(toward.x * cos - toward.z * sin, toward.y, toward.x * sin + toward.z * cos).normalize();
            level.addFreshEntity(new PeacockGem(level, this, from, direction, gems.get(i)));
        }
        playSound(VoidHeartSounds.PEACOCK_VOLLEY, 1.6F, 0.9F + random.nextFloat() * 0.2F);
        ringApart(level);
    }

    /** The fan's ring shatters the resonant crystal around it. */
    private void ringApart(ServerLevel level)
    {
        int radius = PeacockTrain.FAN_SHATTER_RADIUS;
        var center = blockPosition().above();
        for (var pos : BlockPos.betweenClosed(center.offset(-radius, -radius, -radius), center.offset(radius, radius, radius)))
        {
            if (pos.distSqr(center) > radius * radius)
                continue;
            var state = level.getBlockState(pos);
            if (GeodeHazards.isResonant(state))
                GeodeHazards.shatter(level, pos.immutable(), state);
        }
    }

    private void peck(ServerLevel level, LivingEntity target)
    {
        peckCooldown = PeacockTrain.PECK_COOLDOWN;
        entityData.set(DATA_PECK, 1);
        turnToward(target);
        playSound(VoidHeartSounds.PEACOCK_PECK, 1.0F, 0.9F + random.nextFloat() * 0.2F);
        target.hurtServer(level, damageSources().mobAttack(this), PeacockTrain.PECK_DAMAGE);
    }

    private void turnToward(LivingEntity target)
    {
        float yaw = (float) (Mth.atan2(target.getZ() - getZ(), target.getX() - getX()) * Mth.RAD_TO_DEG) - 90;
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
    }

    // Goals ------------------------------------------------------------------------------------------------------------

    /** Full, or cornered with gems to throw, it turns on its foe and fans. */
    private final class FanGoal extends Goal
    {
        private FanGoal()
        {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse()
        {
            var target = getTarget();
            return target != null && target.isAlive() && fanCooldown == 0 && grazeTicks() == 0 && distanceTo(target) <= PeacockTrain.GEM_RANGE
                   && PeacockTrain.shouldFan(train.size(), isCornered(), hasLineOfSight(target));
        }

        @Override
        public boolean canContinueToUse()
        {
            return fanTicks() > 0;
        }

        @Override
        public boolean requiresUpdateEveryTick()
        {
            return true;
        }

        @Override
        public void start()
        {
            var target = getTarget();
            if (target != null)
                turnToward(target);
            startFan();
        }

        @Override
        public void tick() // java_guard: ok, an extra tick only turns or moves it
        {
            var target = getTarget();
            if (target == null)
                return;
            getLookControl().setLookAt(target, 30, 30);
            if (fanTicks() < PeacockTrain.FAN_WINDUP)
            {
                turnToward(target);
                fanYaw = yBodyRot;
            }
        }
    }

    /** A player near sends it running, toward clusters where it can; cornered and bare, it pecks. */
    private final class FleeGoal extends Goal
    {
        private int repathDelay;

        private FleeGoal()
        {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse()
        {
            var target = getTarget();
            return target != null && target.isAlive() && fanTicks() == 0 && distanceTo(target) <= PeacockTrain.FLEE_REACH;
        }

        @Override
        public boolean requiresUpdateEveryTick()
        {
            return true;
        }

        @Override
        public void start()
        {
            repathDelay = 0;
        }

        @Override
        public void stop()
        {
            getNavigation().stop();
        }

        @Override
        public void tick()
        {
            // Running goals tick between the checks that would stop them, so nothing may start once this goal is due to stop
            if (!canContinueToUse())
                return;
            var target = getTarget();
            if (target == null || !(level() instanceof ServerLevel level))
                return;
            if (isCornered() && peckCooldown == 0 && distanceTo(target) <= PeacockTrain.PECK_REACH)
                peck(level, target);
            if (--repathDelay > 0 && !getNavigation().isDone())
                return;
            repathDelay = REPATH_TICKS;
            Vec3 best = null;
            double bestScore = -Double.MAX_VALUE;
            for (int i = 0; i < FLEE_CANDIDATES; i++)
            {
                var spot = LandRandomPos.getPosAway(Peacock.this, FLEE_HORIZONTAL, FLEE_VERTICAL, target.position());
                if (spot == null || spot.distanceToSqr(target.position()) <= distanceToSqr(target))
                    continue;
                double score = spot.distanceTo(target.position()) + (train.isFull() ? 0 : clusterNear(level, BlockPos.containing(spot)) ? CLUSTER_BONUS : 0);
                if (score > bestScore)
                {
                    bestScore = score;
                    best = spot;
                }
            }
            if (best == null)
            {
                cornerTicks += NOWHERE_TO_RUN;
                return;
            }
            getNavigation().moveTo(best.x, best.y, best.z, FLEE_SPEED);
        }
    }

    /** At ease, it walks to the nearest cluster to graze it. */
    private final class GrazeGoal extends Goal
    {
        private int repathDelay;

        private GrazeGoal()
        {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse()
        {
            if (train.isFull() || fanTicks() > 0 || isHunted())
                return false;
            if (--searchDelay <= 0 && level() instanceof ServerLevel server)
            {
                searchDelay = GRAZE_SEARCH_EVERY;
                clusterSpot = findCluster(server);
            }
            return clusterSpot != null;
        }

        private boolean isHunted()
        {
            var target = getTarget();
            return target != null && target.isAlive() && distanceTo(target) <= PeacockTrain.FLEE_REACH;
        }

        @Override
        public boolean canContinueToUse()
        {
            return clusterSpot != null && !train.isFull() && fanTicks() == 0 && !isHunted();
        }

        @Override
        public void start()
        {
            repathDelay = 0;
        }

        @Override
        public void stop()
        {
            getNavigation().stop();
        }

        @Override
        public void tick()
        {
            if (clusterSpot == null)
                return;
            if (grazeTicks() > 0)
            {
                getNavigation().stop();
                return;
            }
            if (!isCluster(level().getBlockState(clusterSpot)))
            {
                clusterSpot = null;
                searchDelay = 0;
                return;
            }
            if (--repathDelay <= 0)
            {
                repathDelay = REPATH_TICKS;
                getNavigation().moveTo(clusterSpot.getX() + 0.5, clusterSpot.getY(), clusterSpot.getZ() + 0.5, GRAZE_WALK_SPEED);
            }
        }
    }
}
