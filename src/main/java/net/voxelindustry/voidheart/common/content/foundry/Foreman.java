package net.voxelindustry.voidheart.common.content.foundry;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.voxelindustry.voidheart.common.content.saltpits.SaltPitsContent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.armor.InertialAnchor;
import net.voxelindustry.voidheart.common.content.foundry.ForemanHeat.Stage;
import net.voxelindustry.voidheart.common.content.mob.Automaton;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds.MobSounds;
import org.jspecify.annotations.Nullable;

import java.util.EnumSet;

/**
 * The Foundry's foreman, a riveted hulk with a firebox for a chest, a hammer for one hand and tongs for the other. It heats as it fights and with every
 * blow it lands, swinging faster and burning what it hits, until it must vent (see {@link ForemanHeat}): it stands with its chest plates open and steam
 * jetting from its flanks, and its bare firebox takes double from the front. A drop press striking it forces a vent at any heat and tears a plate off
 * for good. Its tongs seize whoever stands close and throw them, onto a press's die or a belt if one is near.
 */
public class Foreman extends Automaton
{
    public static final float WIDTH = 1.4F;
    public static final float HEIGHT = 2.6F;

    private static final EntityDataAccessor<Float> DATA_HEAT = SynchedEntityData.defineId(Foreman.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_VENT = SynchedEntityData.defineId(Foreman.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_PLATES = SynchedEntityData.defineId(Foreman.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_HAMMER = SynchedEntityData.defineId(Foreman.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_TONGS = SynchedEntityData.defineId(Foreman.class, EntityDataSerializers.INT);

    public static final float HAMMER_DAMAGE = 8;
    public static final int HEALTH = 140;
    private static final int EXPERIENCE = 30;
    private static final double SPEED = 0.22;
    private static final double FOLLOW_RANGE = 32;

    /** How far its hammer reaches from its middle, and the ticks it hangs after a blow before the arm comes back. */
    private static final double HAMMER_REACH = 3.2;
    public static final int HAMMER_FOLLOW_THROUGH = 8;
    private static final double HAMMER_START_RANGE = 2.9;

    /** The tongs: how close it must be to try them, the share of chances it takes, how long they open first, and how long before it tries again. */
    private static final double TONGS_START_RANGE = 2.5;
    private static final double TONGS_REACH = 2.9;
    private static final float TONGS_CHANCE = 0.4F;
    public static final int TONGS_WINDUP = 12;
    public static final int TONGS_FOLLOW_THROUGH = 10;
    private static final int TONGS_COOLDOWN = 140;
    private static final float TONGS_DAMAGE = 4;
    /** How far it looks for a die or a belt to throw onto, and how far a throw carries at most and at least. */
    private static final int THROW_SEARCH = 8;
    private static final double THROW_MOST = 6, THROW_LEAST = 3, THROW_PLAIN = 5;
    /**
     * Horizontal ground covered per unit of launch speed, with the lift below, slide included: the first tick still pays ground friction, then air drag
     * until it lands. Measured on a thrown player in {@code ForemanClientTest}.
     */
    private static final double THROW_CARRY = 5.6;
    private static final double THROW_LIFT = 0.5;

    private static final int REPATH_TICKS = 10;
    private static final int EMBER_EVERY_HOT = 8;
    private static final int EMBER_EVERY_WHITE = 3;
    /** How hard an ember pops out of a seam, forward and up */
    private static final double EMBER_OUT = 0.08, EMBER_UP = 0.14;
    /** The share of the gap to its heat its glow closes each tick, so a blow landing doesn't snap the colour. */
    private static final float GLOW_EASE = 0.3F;
    /** Degrees a tick it squares its body to its target while winding up a blow */
    private static final float WINDUP_TURN = 20;

    private int rest;
    private int tongsCooldown;

    /** On the client, the heat its glow shows, eased toward its heat each tick and pushed to the top while its plates stand open, then and now. */
    private float shownHeat = -1;
    private float shownHeatO = -1;

    public Foreman(EntityType<? extends Foreman> type, Level level)
    {
        super(type, level);
        xpReward = EXPERIENCE;
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return attributes(HEALTH, HAMMER_DAMAGE, SPEED)
                .add(Attributes.ARMOR, ForemanHeat.armor(ForemanHeat.PLATES))
                .add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.STEP_HEIGHT, 1)
                .add(Attributes.FOLLOW_RANGE, FOLLOW_RANGE);
    }

    public float heat()
    {
        return entityData.get(DATA_HEAT);
    }

    public Stage stage()
    {
        return ForemanHeat.stage(heat());
    }

    /** @return ticks into its vent, or 0 while it isn't venting */
    public int ventTicks()
    {
        return entityData.get(DATA_VENT);
    }

    public boolean isVenting()
    {
        return ventTicks() > 0;
    }

    public int plates()
    {
        return entityData.get(DATA_PLATES);
    }

    /** @return ticks into a hammer blow, from its wind-up through its follow-through, or 0 */
    public int hammerTicks()
    {
        return entityData.get(DATA_HAMMER);
    }

    /** @return ticks into a reach of its tongs, or 0 */
    public int tongsTicks()
    {
        return entityData.get(DATA_TONGS);
    }

    /**
     * The heat its glow shows on the client, between the last tick and this one.
     */
    public float shownHeat(float partialTicks)
    {
        return shownHeat < 0 ? heat() : Mth.lerp(partialTicks, shownHeatO, shownHeat);
    }

    /**
     * The way its body faces, which its blows, its open firebox and its steam all follow, as they are drawn. A mob's yaw lags its body, so it is never
     * used here.
     */
    public float facing()
    {
        return yBodyRot;
    }

    /** Squares its body to the target by a step, as it winds up a blow. */
    private void turnToward(LivingEntity target)
    {
        float want = (float) (Mth.atan2(target.getZ() - getZ(), target.getX() - getX()) * Mth.RAD_TO_DEG) - 90;
        float yaw = Mth.approachDegrees(yBodyRot, want, WINDUP_TURN);
        setYRot(yaw);
        setYBodyRot(yaw);
    }

    public void setHeat(float heat)
    {
        entityData.set(DATA_HEAT, Math.clamp(heat, 0, ForemanHeat.MAX));
    }

    private void setPlates(int plates)
    {
        entityData.set(DATA_PLATES, Math.clamp(plates, 0, ForemanHeat.PLATES));
        var armor = getAttribute(Attributes.ARMOR);
        if (armor != null)
            armor.setBaseValue(ForemanHeat.armor(plates()));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_HEAT, 0F);
        builder.define(DATA_VENT, 0);
        builder.define(DATA_PLATES, ForemanHeat.PLATES);
        builder.define(DATA_HAMMER, 0);
        builder.define(DATA_TONGS, 0);
    }

    @Override
    protected void registerGoals()
    {
        goalSelector.addGoal(1, new VentGoal());
        goalSelector.addGoal(3, new FightGoal());
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.6));
        addIdleGoals(6);
        addPlayerTarget(true);
    }

    @Override
    protected MobSounds sounds()
    {
        return FoundrySounds.FOREMAN;
    }

    @Override
    public void tick()
    {
        super.tick();
        if (level() instanceof ServerLevel server)
            tickServer(server);
        else
            tickClient();
    }

    private void tickServer(ServerLevel level)
    {
        if (isDormant())
            return;
        if (tongsCooldown > 0)
            tongsCooldown--;

        var target = getTarget();
        boolean fighting = target != null && target.isAlive();
        var before = stage();
        setHeat(ForemanHeat.afterTick(heat(), fighting, isVenting()));
        if (stage() == Stage.WHITE && before != Stage.WHITE)
            playSound(FoundrySounds.FOREMAN_WHITE, 1.2F, 1);

        if (isVenting())
            tickVent(level);
        else if (ForemanHeat.mustVent(heat()) && hammerTicks() == 0 && tongsTicks() == 0)
            startVent();
    }

    /**
     * Forces it open whatever its heat, as a drop press's blow does; one already venting starts its vent over.
     */
    public void startVent()
    {
        entityData.set(DATA_VENT, 1);
        entityData.set(DATA_HAMMER, 0);
        entityData.set(DATA_TONGS, 0);
        getNavigation().stop();
        playSound(FoundrySounds.FOREMAN_VENT, 1.6F, 0.9F + random.nextFloat() * 0.2F);
    }

    private void tickVent(ServerLevel level)
    {
        int ticks = ventTicks();
        setDeltaMovement(0, getDeltaMovement().y, 0);
        if (ticks >= ForemanHeat.VENT_OPEN_TICKS && ticks < ForemanHeat.VENT_OPEN_TICKS + ForemanHeat.VENT_HOLD_TICKS && ticks % ForemanHeat.STEAM_EVERY_TICKS == 0)
            scald(level);
        if (ticks == ForemanHeat.VENT_OPEN_TICKS + ForemanHeat.VENT_HOLD_TICKS)
            playSound(FoundrySounds.FOREMAN_SHUT, 1.4F, 0.9F + random.nextFloat() * 0.15F);
        if (ticks >= ForemanHeat.VENT_TICKS)
        {
            entityData.set(DATA_VENT, 0);
            setHeat(0);
            rest = ForemanHeat.restTicks(Stage.COLD);
        }
        else
            entityData.set(DATA_VENT, ticks + 1);
    }

    /**
     * The steam jetting from its flanks scalds and shoves whatever stands in it, mobs as well as players.
     */
    private void scald(ServerLevel level)
    {
        double reach = ForemanHeat.STEAM_FROM + ForemanHeat.STEAM_REACH + 0.5;
        var area = new AABB(position(), position()).inflate(reach, 1, reach).expandTowards(0, getBbHeight(), 0);
        float yaw = facing();
        for (var entity : level.getEntitiesOfClass(LivingEntity.class, area, entity -> entity != this && entity.isAlive() && EntitySelector.NO_CREATIVE_OR_SPECTATOR.test(entity)))
        {
            double dx = entity.getX() - getX();
            double dz = entity.getZ() - getZ();
            if (!ForemanHeat.inSteam(yaw, dx, dz))
                continue;
            if (entity.hurtServer(level, level.damageSources().hotFloor(), ForemanHeat.STEAM_DAMAGE) && !InertialAnchor.holds(entity))
            {
                var out = ForemanHeat.flank(yaw, ForemanHeat.side(yaw, dx, dz));
                entity.push(out[0] * ForemanHeat.STEAM_PUSH, 0.05, out[1] * ForemanHeat.STEAM_PUSH);
                sendMotion(entity);
            }
        }
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage)
    {
        if (source.is(DropPressTile.DAMAGE))
        {
            if (plates() > 0)
            {
                setPlates(plates() - 1);
                playSound(FoundrySounds.FOREMAN_TEAR, 1.6F, 0.8F + random.nextFloat() * 0.2F);
            }
            startVent();
        }
        else if (isOpenTo(source))
            damage *= ForemanHeat.FRONT_DAMAGE_FACTOR;
        return super.hurtServer(level, source, damage);
    }

    /**
     * Whether a blow comes at its bare firebox: while it vents with its plates open far enough, from before it.
     */
    private boolean isOpenTo(DamageSource source)
    {
        if (ForemanHeat.plateOpening(ventTicks()) < ForemanHeat.OPEN_ENOUGH)
            return false;
        var from = source.getSourcePosition();
        return from != null && ForemanHeat.isFront(facing(), from.x - getX(), from.z - getZ());
    }

    @Override
    protected boolean isImmobile()
    {
        return super.isImmobile() || isVenting();
    }

    @Override
    public boolean isPushable()
    {
        return !isVenting() && super.isPushable();
    }

    // Client -----------------------------------------------------------------------------------------------------------

    /**
     * Embers pop from its seams once hot, and at white steam wisps rise off its shoulders; while it vents steam rolls off its jets.
     */
    private void tickClient()
    {
        float shown = Math.max(heat(), ForemanHeat.MAX * ForemanHeat.plateOpening(ventTicks()));
        shownHeatO = shownHeat < 0 ? shown : shownHeat;
        shownHeat = shownHeat < 0 ? shown : Mth.lerp(GLOW_EASE, shownHeat, shown);
        if (isInvisible())
            return;
        var stage = stage();
        double radians = Math.toRadians(facing());
        double aheadX = -Math.sin(radians), aheadZ = Math.cos(radians);
        if (stage != Stage.COLD && !isVenting() && tickCount % (stage == Stage.WHITE ? EMBER_EVERY_WHITE : EMBER_EVERY_HOT) == 0)
        {
            double across = (random.nextDouble() - 0.5) * 0.8;
            double x = getX() + aheadX * 0.62 + Math.cos(radians) * across;
            double z = getZ() + aheadZ * 0.62 + Math.sin(radians) * across;
            // Small sparks that pop out of a seam and fall: lava's pop would trail smoke and read as a mob on fire
            level().addParticle(SaltPitsContent.SPARK_PARTICLE, x, getY() + 1.3 + random.nextDouble() * 0.7, z,
                    aheadX * EMBER_OUT + (random.nextDouble() - 0.5) * 0.04, EMBER_UP * (0.6 + random.nextDouble() * 0.4), aheadZ * EMBER_OUT + (random.nextDouble() - 0.5) * 0.04);
        }
        if (stage == Stage.WHITE && !isVenting() && tickCount % 4 == 0)
        {
            double side = random.nextBoolean() ? 1 : -1;
            level().addParticle(ParticleTypes.WHITE_SMOKE, getX() + Math.cos(radians) * 0.6 * side, getY() + 2.1, getZ() + Math.sin(radians) * 0.6 * side,
                    0, 0.04, 0);
        }
        if (isVenting() && ForemanHeat.plateOpening(ventTicks()) >= 1 && tickCount % 2 == 0)
        {
            for (int side = -1; side <= 1; side += 2)
            {
                double x = getX() + Math.cos(radians) * 0.8 * side;
                double z = getZ() + Math.sin(radians) * 0.8 * side;
                level().addParticle(ParticleTypes.CLOUD, x, getY() + 1.4, z, Math.cos(radians) * 0.25 * side, 0.01, Math.sin(radians) * 0.25 * side);
            }
        }
    }

    // Saving -----------------------------------------------------------------------------------------------------------

    @Override
    protected void addAdditionalSaveData(ValueOutput output)
    {
        super.addAdditionalSaveData(output);
        output.putFloat("Heat", heat());
        output.putInt("Vent", ventTicks());
        output.putInt("Plates", plates());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input)
    {
        super.readAdditionalSaveData(input);
        setHeat(input.getFloatOr("Heat", 0));
        entityData.set(DATA_VENT, Math.clamp(input.getIntOr("Vent", 0), 0, ForemanHeat.VENT_TICKS));
        setPlates(input.getIntOr("Plates", ForemanHeat.PLATES));
    }

    // Moves ------------------------------------------------------------------------------------------------------------

    private void strike(ServerLevel level, LivingEntity target, Stage stage)
    {
        playSound(FoundrySounds.FOREMAN_SLAM, 1.4F, 0.85F + random.nextFloat() * 0.15F);
        var middle = position().add(0, getBbHeight() * 0.4, 0);
        if (target.distanceToSqr(middle) > HAMMER_REACH * HAMMER_REACH && distanceTo(target) > HAMMER_REACH)
            return;
        if (!ForemanHeat.isFront(facing(), target.getX() - getX(), target.getZ() - getZ()) || !hasLineOfSight(target))
            return;
        if (!doHurtTarget(level, target))
            return;
        int burn = ForemanHeat.burnSeconds(stage);
        if (burn > 0)
            target.igniteForSeconds(burn);
        setHeat(ForemanHeat.afterBlow(heat()));
    }

    /**
     * Seizes its target in its tongs and throws it: onto the nearest press's die or belt around it if there is one, otherwise straight away from itself.
     */
    /**
     * Tells whoever was thrown or shoved of their new motion. A player moves themselves, so their client is sent it at once, and the hurt's own sync is
     * dropped: sent at the end of the tick, it would carry the motion after a tick of ground friction and cut the throw short.
     */
    private static void sendMotion(LivingEntity entity)
    {
        if (entity instanceof ServerPlayer player)
        {
            player.connection.send(new ClientboundSetEntityMotionPacket(player));
            player.syncVelocity = false;
        }
        else
            entity.needsSync = true;
    }

    private void seize(ServerLevel level, LivingEntity target)
    {
        if (distanceTo(target) > TONGS_REACH || !ForemanHeat.isFront(facing(), target.getX() - getX(), target.getZ() - getZ()) || !hasLineOfSight(target))
            return;
        playSound(FoundrySounds.FOREMAN_GRAB, 1.3F, 0.9F + random.nextFloat() * 0.2F);
        if (!target.hurtServer(level, damageSources().mobAttack(this), TONGS_DAMAGE) || InertialAnchor.holds(target))
            return;

        var onto = throwTarget(level, target);
        double dx, dz, distance;
        if (onto != null)
        {
            dx = onto.x - target.getX();
            dz = onto.z - target.getZ();
            distance = Mth.clamp(Math.sqrt(dx * dx + dz * dz), THROW_LEAST, THROW_MOST);
        }
        else
        {
            dx = target.getX() - getX();
            dz = target.getZ() - getZ();
            distance = THROW_PLAIN;
        }
        double length = Math.sqrt(dx * dx + dz * dz);
        if (length < 1.0E-4)
        {
            double radians = Math.toRadians(facing());
            dx = -Math.sin(radians);
            dz = Math.cos(radians);
            length = 1;
        }
        double speed = distance / THROW_CARRY;
        target.setDeltaMovement(dx / length * speed, THROW_LIFT, dz / length * speed);
        sendMotion(target);
    }

    /**
     * The middle of the nearest die within reach, or else the nearest belt, taking the one closest to where its target stands.
     */
    private @Nullable Vec3 throwTarget(ServerLevel level, LivingEntity target)
    {
        var center = blockPosition();
        BlockPos die = null, belt = null;
        double dieDistance = Double.MAX_VALUE, beltDistance = Double.MAX_VALUE;
        for (var pos : BlockPos.betweenClosed(center.offset(-THROW_SEARCH, -2, -THROW_SEARCH), center.offset(THROW_SEARCH, 1, THROW_SEARCH)))
        {
            Block block = level.getBlockState(pos).getBlock();
            if (block != FoundryContent.PRESS_DIE && block != FoundryContent.CONVEYOR)
                continue;
            double distance = target.distanceToSqr(pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5);
            if (block == FoundryContent.PRESS_DIE && distance < dieDistance)
            {
                dieDistance = distance;
                die = pos.immutable();
            }
            else if (block == FoundryContent.CONVEYOR && distance < beltDistance)
            {
                beltDistance = distance;
                belt = pos.immutable();
            }
        }
        var onto = die != null ? die : belt;
        return onto == null ? null : new Vec3(onto.getX() + 0.5, onto.getY() + 1, onto.getZ() + 0.5);
    }

    /**
     * Holds every other goal back while it vents, so it stands where it was caught.
     */
    private final class VentGoal extends Goal
    {
        private VentGoal()
        {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        }

        @Override
        public boolean canUse()
        {
            return isVenting();
        }

        @Override
        public void start()
        {
            getNavigation().stop();
        }
    }

    private final class FightGoal extends Goal
    {
        private int repathDelay;
        private Stage swingStage = Stage.COLD;

        private FightGoal()
        {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse()
        {
            var target = getTarget();
            return target != null && target.isAlive() && !isVenting();
        }

        @Override
        public boolean canContinueToUse()
        {
            return canUse();
        }

        @Override
        public boolean requiresUpdateEveryTick()
        {
            return true;
        }

        @Override
        public void start()
        {
            setAggressive(true);
            repathDelay = 0;
        }

        @Override
        public void stop()
        {
            setAggressive(false);
            getNavigation().stop();
            entityData.set(DATA_HAMMER, 0);
            entityData.set(DATA_TONGS, 0);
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

            if (hammerTicks() > 0)
            {
                tickHammer(level, target);
                return;
            }
            if (tongsTicks() > 0)
            {
                tickTongs(level, target);
                return;
            }

            getLookControl().setLookAt(target, 30, 30);
            if (rest > 0)
                rest--;

            double distance = distanceTo(target);
            if (rest == 0 && distance <= TONGS_START_RANGE && tongsCooldown == 0 && target instanceof Player && random.nextFloat() < TONGS_CHANCE
                    && hasLineOfSight(target))
            {
                getNavigation().stop();
                entityData.set(DATA_TONGS, 1);
                playSound(FoundrySounds.FOREMAN_TONGS, 1.1F, 1);
                return;
            }
            if (rest == 0 && distance <= HAMMER_START_RANGE && hasLineOfSight(target))
            {
                getNavigation().stop();
                swingStage = stage();
                entityData.set(DATA_HAMMER, 1);
                playSound(FoundrySounds.FOREMAN_WINDUP, 1.2F, swingStage == Stage.COLD ? 0.8F : swingStage == Stage.HOT ? 0.95F : 1.1F);
                return;
            }

            if (--repathDelay <= 0)
            {
                repathDelay = REPATH_TICKS;
                getNavigation().moveTo(target, 1);
            }
        }

        private void tickHammer(ServerLevel level, LivingEntity target)
        {
            int ticks = hammerTicks();
            int windup = ForemanHeat.windupTicks(swingStage);
            if (ticks < windup)
            {
                getLookControl().setLookAt(target, 10, 30);
                turnToward(target);
            }
            if (ticks == windup)
                strike(level, target, swingStage);
            if (ticks >= windup + HAMMER_FOLLOW_THROUGH)
            {
                entityData.set(DATA_HAMMER, 0);
                rest = ForemanHeat.restTicks(swingStage);
            }
            else
                entityData.set(DATA_HAMMER, ticks + 1);
        }

        private void tickTongs(ServerLevel level, LivingEntity target)
        {
            int ticks = tongsTicks();
            if (ticks < TONGS_WINDUP)
            {
                getLookControl().setLookAt(target, 10, 30);
                turnToward(target);
            }
            if (ticks == TONGS_WINDUP)
                seize(level, target);
            if (ticks >= TONGS_WINDUP + TONGS_FOLLOW_THROUGH)
            {
                entityData.set(DATA_TONGS, 0);
                tongsCooldown = TONGS_COOLDOWN;
                rest = ForemanHeat.restTicks(stage());
            }
            else
                entityData.set(DATA_TONGS, ticks + 1);
        }
    }
}
