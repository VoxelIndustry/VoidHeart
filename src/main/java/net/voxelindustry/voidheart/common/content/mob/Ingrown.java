package net.voxelindustry.voidheart.common.content.mob;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds.MobSounds;
import net.voxelindustry.voidheart.common.world.daedalus.IngrownRidge;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The Writhing's warden: a citizen fused at the waist into a slab of the living stone, which it drags after it. Slow, and long in the arm. Its slam raises
 * a ridge of living stone along the floor toward its foe ({@link IngrownRidge}), throwing whatever stands on that line up against the stone, which swallows
 * as the walls do. The walls never swallow the Ingrown itself.
 */
public class Ingrown extends VoidMonster
{
    public static final ResourceKey<DamageType> RIDGE_DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath(MODID, "ingrown_ridge"));
    public static final float LASH_DAMAGE = 14;
    /** Ticks it stays bent over the floor after the slam lands, once the ridge has risen. */
    public static final int RECOVER_TICKS = 14;

    private static final EntityDataAccessor<Integer> DATA_SLAM = SynchedEntityData.defineId(Ingrown.class, EntityDataSerializers.INT);

    private static final int    EXPERIENCE       = 90;
    private static final double SPEED            = 0.2;
    private static final double HEALTH           = 230;
    private static final double ARMOR            = 8;
    private static final double SIGHT_RANGE      = 32;
    /** How much further its arms reach than a mob's of its size. */
    private static final double LASH_REACH       = 0.8;
    private static final int    SLAM_COOLDOWN    = 140;
    /** Ticks after it notices a foe before it may first slam, so the first sight of it is the drag, not the ridge. */
    private static final int    FIRST_SLAM_DELAY = 40;
    private static final double SLAM_MIN_RANGE   = 3.5;
    private static final double SLAM_MAX_RANGE   = 11;
    private static final double SLAM_MAX_RISE    = 1.5;
    /** A ridge shorter than this wouldn't reach past its own arms. */
    private static final int    SLAM_MIN_CELLS   = 3;
    private static final int    RIPPLE_EVERY     = 2;
    /** How far it hauls its slab round toward the line each tick of the tell, in degrees, so it faces it well before the slam lands. */
    private static final float  SLAM_TURN        = 18;

    private int slamCooldown = FIRST_SLAM_DELAY;

    public Ingrown(EntityType<? extends Ingrown> type, Level level)
    {
        super(type, level);
        xpReward = EXPERIENCE;
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return attributes(HEALTH, LASH_DAMAGE, SPEED)
                .add(Attributes.ARMOR, ARMOR)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.8)
                .add(Attributes.FOLLOW_RANGE, SIGHT_RANGE);
    }

    /** Ticks into its slam, counting the tell, or 0 when it isn't slamming. */
    public int slamTicks()
    {
        return entityData.get(DATA_SLAM);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_SLAM, 0);
    }

    @Override
    protected void registerGoals()
    {
        goalSelector.addGoal(1, new SlamGoal());
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1, true));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.6));
        addIdleGoals(6);
        addPlayerTarget(true);
    }

    @Override
    protected MobSounds sounds()
    {
        return VoidHeartSounds.INGROWN;
    }

    @Override
    protected AABB getAttackBoundingBox(double horizontalExpansion)
    {
        return super.getAttackBoundingBox(horizontalExpansion + LASH_REACH);
    }

    /**
     * While it slams, its slab turns with its yaw, which the slam sets along the line, on the clients too, which would otherwise only bring the body
     * round to the head a while after it stops.
     */
    @Override
    protected void tickHeadTurn(float yBodyRotT)
    {
        if (slamTicks() > 0)
            yBodyRot = Mth.approachDegrees(yBodyRot, getYRot(), SLAM_TURN);
        else
            super.tickHeadTurn(yBodyRotT);
    }

    @Override
    protected void customServerAiStep(ServerLevel level)
    {
        super.customServerAiStep(level);
        if (getTarget() == null)
            slamCooldown = Math.max(slamCooldown, FIRST_SLAM_DELAY);
        else if (slamCooldown > 0)
            slamCooldown--;
    }

    /**
     * Arms the slam for its next tick, whatever the cooldown, so it starts there if a ridge can rise toward the target: for review.
     *
     * @return whether it was armed
     */
    public boolean slamNow()
    {
        var target = getTarget();
        if (target == null || slamTicks() > 0)
            return false;
        slamCooldown = 0;
        return true;
    }

    private IngrownRidge.Ground ground(ServerLevel level)
    {
        return new IngrownRidge.Ground()
        {
            @Override
            public boolean isFloor(int x, int y, int z)
            {
                var pos = new BlockPos(x, y, z);
                return level.getBlockState(pos).isFaceSturdy(level, pos, Direction.UP);
            }

            @Override
            public boolean isOpen(int x, int y, int z)
            {
                var state = level.getBlockState(new BlockPos(x, y, z));
                return state.getFluidState().isEmpty() && (state.isAir() || state.canBeReplaced());
            }
        };
    }

    private final class SlamGoal extends Goal
    {
        private List<IngrownRidge.Cell> cells = List.of();
        private Vec3 from = Vec3.ZERO;
        private Vec3 toward = Vec3.ZERO;
        private final Set<Integer> thrown = new HashSet<>();

        private SlamGoal()
        {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        }

        @Override
        public boolean canUse()
        {
            var target = getTarget();
            if (slamCooldown > 0 || target == null || !target.isAlive() || !onGround() || !getSensing().hasLineOfSight(target))
                return false;
            double distance = distanceTo(target);
            if (distance < SLAM_MIN_RANGE || distance > SLAM_MAX_RANGE || Math.abs(target.getY() - getY()) > SLAM_MAX_RISE)
                return false;
            from = position();
            toward = target.position();
            cells = IngrownRidge.line(from.x, from.z, getBlockY(), toward.x, toward.z, ground((ServerLevel) level()));
            return cells.size() >= SLAM_MIN_CELLS;
        }

        @Override
        public boolean canContinueToUse()
        {
            return slamTicks() > 0;
        }

        @Override
        public boolean requiresUpdateEveryTick()
        {
            return true;
        }

        @Override
        public void start()
        {
            getNavigation().stop();
            thrown.clear();
            entityData.set(DATA_SLAM, 1);
            playSound(VoidHeartSounds.INGROWN_GATHER, 1.6F, 1);
        }

        @Override
        public void stop()
        {
            entityData.set(DATA_SLAM, 0);
            slamCooldown = SLAM_COOLDOWN;
            cells = List.of();
            thrown.clear();
        }

        @Override
        public void tick()
        {
            getNavigation().stop();
            getLookControl().setLookAt(toward.x, toward.y + 1, toward.z, 30, 30);
            // The body would only follow the head slowly, and the slam comes down along the line
            float facing = (float) Math.toDegrees(Math.atan2(toward.z - from.z, toward.x - from.x)) - 90;
            setYRot(Mth.approachDegrees(getYRot(), facing, SLAM_TURN));
            var level = (ServerLevel) level();
            int ticks = slamTicks() + 1;

            if (ticks <= IngrownRidge.WINDUP)
            {
                if (ticks % RIPPLE_EVERY == 0)
                    ripple(level, ticks);
            }
            else
            {
                int landed = ticks - IngrownRidge.WINDUP - 1;
                if (landed == 0)
                    playSound(VoidHeartSounds.INGROWN_SLAM, 2, 1);
                var ground = ground(level);
                for (int index = 0; index < cells.size(); index++)
                {
                    var cell = cells.get(index);
                    if (cell.throwAt() != landed && cell.risesAt() != landed)
                        continue;
                    // A block set in its way since the line was drawn ends the ridge there, as it would have had it stood there then
                    if (!IngrownRidge.passes(ground, cell.x(), cell.y(), cell.z()))
                    {
                        cells = List.copyOf(cells.subList(0, index));
                        break;
                    }
                    if (cell.throwAt() == landed)
                        throwOver(level, cell);
                    if (cell.risesAt() == landed)
                        rise(level, cell);
                }
            }
            boolean done = ticks > IngrownRidge.WINDUP + IngrownRidge.duration(cells) + RECOVER_TICKS;
            entityData.set(DATA_SLAM, done ? 0 : ticks);
        }

        /**
         * The tell: the floor stirs along the whole line, more toward its far end as the slam gathers.
         */
        private void ripple(ServerLevel level, int ticks)
        {
            int reached = Math.max(1, cells.size() * ticks / IngrownRidge.WINDUP);
            for (int index = 0; index < reached; index++)
            {
                var cell = cells.get(index);
                var floor = level.getBlockState(new BlockPos(cell.x(), cell.y() - 1, cell.z()));
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, floor), cell.x() + 0.5, cell.y() + 0.05, cell.z() + 0.5, 2, 0.3, 0.02, 0.3, 0.05);
            }
        }

        private void throwOver(ServerLevel level, IngrownRidge.Cell cell)
        {
            var column = new AABB(cell.x(), cell.y(), cell.z(), cell.x() + 1, cell.y() + IngrownRidge.HEIGHT, cell.z() + 1);
            for (var creature : level.getEntitiesOfClass(LivingEntity.class, column, Ingrown::canBeThrown))
            {
                if (creature == Ingrown.this || !thrown.add(creature.getId()))
                    continue;
                creature.hurtServer(level, damageSources().source(RIDGE_DAMAGE, Ingrown.this), IngrownRidge.DAMAGE);
                double[] velocity = IngrownRidge.throwOf(from.x, from.z, toward.x, toward.z, creature.getX(), creature.getZ());
                creature.setDeltaMovement(velocity[0], velocity[1], velocity[2]);
                // Only a velocity marked so reaches a player's own client, which moves them, even when the blow itself was refused
                creature.syncVelocity = true;
                creature.needsSync = true;
            }
        }

        private void rise(ServerLevel level, IngrownRidge.Cell cell)
        {
            var ground = ground(level);
            for (int up = 0; up < IngrownRidge.HEIGHT; up++)
            {
                if (!ground.isOpen(cell.x(), cell.y() + up, cell.z()))
                    return;
            }
            // A cell someone still stands in stays open, rather than closing over them
            var column = new AABB(cell.x(), cell.y(), cell.z(), cell.x() + 1, cell.y() + IngrownRidge.HEIGHT, cell.z() + 1);
            if (!level.getEntitiesOfClass(LivingEntity.class, column, LivingEntity::isAlive).isEmpty())
                return;

            var ridge = VoidHeartBlocks.INGROWN_RIDGE.defaultBlockState();
            for (int up = 0; up < IngrownRidge.HEIGHT; up++)
                level.setBlockAndUpdate(new BlockPos(cell.x(), cell.y() + up, cell.z()), ridge);
            // Out of its top, since dust inside the new stone is drawn unlit
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ridge), cell.x() + 0.5, cell.y() + IngrownRidge.HEIGHT + 0.1, cell.z() + 0.5, 10, 0.35, 0.05, 0.35, 0.15);
            level.playSound(null, cell.x() + 0.5, cell.y() + 1, cell.z() + 0.5, VoidHeartSounds.INGROWN_RIDGE_RISE, SoundSource.HOSTILE, 1, 0.85F + level.getRandom().nextFloat() * 0.3F);
        }
    }

    private static boolean canBeThrown(Entity entity)
    {
        return entity.isAlive() && EntitySelector.NO_CREATIVE_OR_SPECTATOR.test(entity) && !(entity instanceof Player player && player.getAbilities().flying);
    }
}
