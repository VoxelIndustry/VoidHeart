package net.voxelindustry.voidheart.common.content.trawler.visitation;

import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.fight.FightParties;
import net.voxelindustry.voidheart.common.content.fight.FightParty;
import net.voxelindustry.voidheart.common.content.fight.PartyBoss;
import net.voxelindustry.voidheart.common.content.mob.EyeMaw;
import net.voxelindustry.voidheart.common.content.mob.FloatingEye;
import net.voxelindustry.voidheart.common.content.mob.LargeEyeMaw;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds.MobSounds;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonAddress;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The brood's visitation's head: two interlocked rings of pale gold set with eyes, turning about a great eye, a halo of eggs over them. It never strikes
 * the anchor itself. It hangs over the floor off to the side of what it hunts and multiplies its followers, see {@link GyreBrood}: a gold thread from
 * its eye onto one it sees, which buds a small maw once the thread holds, a blow on the Gyre snapping it, or with none in sight a maw laid from its halo.
 * Its brood withers when it falls. Close under it, it gathers its light and flares, throwing whoever it catches.
 */
public class Gyre extends FloatingEye implements PartyBoss
{
    public static final float WIDTH  = 1.6F;
    public static final float HEIGHT = 1.6F;

    public static final int HEALTH    = 140;
    public static final float DAMAGE  = 8;
    private static final double ARMOR = 4;
    private static final double SPEED = 0.12;
    private static final double FOLLOW = 40;
    private static final int EXPERIENCE = 40;

    /** How high it hangs over the floor, and how near and far from what it hunts. */
    public static final double HOVER = 2.4;
    private static final double KEEP_MIN = 5;
    private static final double KEEP_MAX = 9;
    private static final int FLOOR_SCAN = 10;
    private static final double ORBIT_SHARE = 0.35;
    private static final double TURN_RATE = 0.05;
    private static final double WALL_REACH = 1.2;
    /** Ticks between looks at where its brood has gone. */
    private static final int BROOD_LOOK_TICKS = 20;

    private static final Codec<Map<UUID, Long>> BROOD_CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.LONG);

    public static final byte EVENT_FLARE = 73;
    public static final byte EVENT_BUD   = 74;
    public static final byte EVENT_SNAP  = 75;

    private static final EntityDataAccessor<Integer> DATA_THREAD = SynchedEntityData.defineId(Gyre.class, EntityDataSerializers.INT);

    private final FightParty fightParty = new FightParty();
    // Its brood, each by the chunk it was last seen in, so one only unloaded still counts and one gone from a loaded chunk doesn't
    private final Map<UUID, Long> brood = new LinkedHashMap<>();
    private int depth = 1;
    private int blessCooldown = GyreBrood.FIRST_TICKS;
    private int threadTicks;
    private int flareTicks;
    private int flareCooldown;
    private float orbit = 1;

    /** Client only: ticks since its thread was cast, or -1 with none out. */
    public int threadAge = -1;
    /** Client only: ticks since it began gathering a flare, or -1. */
    public int flareAge = -1;
    /** Client only: ticks since it last budded or laid a maw, or -1. */
    public int budAge = -1;

    public Gyre(EntityType<? extends Gyre> type, Level level)
    {
        super(type, level);
        xpReward = EXPERIENCE;
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return eyeAttributes(HEALTH, DAMAGE, SPEED)
                .add(Attributes.ARMOR, ARMOR)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.6)
                .add(Attributes.FOLLOW_RANGE, FOLLOW);
    }

    @Override
    protected MobSounds sounds()
    {
        return VoidHeartSounds.GYRE;
    }

    @Override
    protected void registerGoals()
    {
        addPlayerTarget(false);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_THREAD, -1);
    }

    @Override
    public FightParty fightParty()
    {
        return fightParty;
    }

    /** Its strength comes from the bubble's depth, and its followers carry the party's size, so it doesn't grow with them. */
    @Override
    public double healthPerMate()
    {
        return 0;
    }

    /** Sets the bubble's depth, which sets how large a brood it keeps. */
    public void setDepth(int depth)
    {
        this.depth = depth;
    }

    /** @return the entity id of the follower its thread is on, or -1 */
    public int threadId()
    {
        return entityData.get(DATA_THREAD);
    }

    public boolean isThreading()
    {
        return threadTicks > 0;
    }

    /** @return how many of its brood still live, counting those only unloaded */
    public int aliveBrood(ServerLevel level)
    {
        brood.entrySet().removeIf(member ->
        {
            if (level.getEntity(member.getKey()) instanceof Mob mob)
            {
                member.setValue(mob.chunkPosition().pack());
                return !mob.isAlive();
            }
            return level.areEntitiesLoaded(member.getValue());
        });
        return brood.size();
    }

    @Override
    protected void customServerAiStep(ServerLevel level)
    {
        super.customServerAiStep(level);
        FightParties.tick(this);
        if (tickCount % BROOD_LOOK_TICKS == 0)
            aliveBrood(level);
        var target = getTarget();
        if (target != null && !stillHunted(target))
        {
            setTarget(null);
            target = null;
        }
        tickThread(level, target);
        tickFlare(level);
        drift(level, target);
    }

    private void tickThread(ServerLevel level, @Nullable LivingEntity target)
    {
        if (threadTicks > 0)
        {
            var blessed = level.getEntity(threadId());
            if (!(blessed instanceof Mob mob) || !mob.isAlive() || distanceTo(mob) > GyreBrood.SNAP_REACH || !hasLineOfSight(mob))
            {
                snapThread(level);
                return;
            }
            if (--threadTicks == 0)
            {
                entityData.set(DATA_THREAD, -1);
                bud(level, mob.getBoundingBox().getCenter(), mob.getTarget() != null ? mob.getTarget() : target);
            }
            return;
        }
        if (target == null || --blessCooldown > 0)
            return;

        var follower = followerInSight(level);
        var act = GyreBrood.act(aliveBrood(level), depth, follower != null);
        switch (act)
        {
            case BLESS ->
            {
                threadTicks = GyreBrood.THREAD_TICKS;
                entityData.set(DATA_THREAD, follower.getId());
                playSound(VoidHeartSounds.GYRE_BLESS, 1.4F, 0.9F + random.nextFloat() * 0.2F);
            }
            case LAY -> bud(level, position().add(0, -0.3, 0), target);
            case WAIT ->
            {
            }
        }
        blessCooldown = GyreBrood.cooldownAfter(act);
    }

    /** The nearest of its power's followers it sees within reach, none of them its own brood or a maw already spat. */
    private @Nullable Mob followerInSight(ServerLevel level)
    {
        return level.getEntitiesOfClass(Mob.class, getBoundingBox().inflate(GyreBrood.REACH), mob -> mob.isAlive() && isFollower(mob)
                                                                                                      && !brood.containsKey(mob.getUUID())
                                                                                                      && distanceTo(mob) <= GyreBrood.REACH
                                                                                                      && hasLineOfSight(mob))
                .stream().min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
    }

    private static boolean isFollower(Mob mob)
    {
        return mob instanceof LargeEyeMaw || mob instanceof EyeMaw maw && !maw.wasSpat();
    }

    /** Casts its thread onto that follower at once, for review. */
    public void bless(Mob follower)
    {
        threadTicks = GyreBrood.THREAD_TICKS;
        entityData.set(DATA_THREAD, follower.getId());
    }

    /** A blow on it, or the blessed out of sight, snaps the thread before it holds. */
    private void snapThread(ServerLevel level)
    {
        threadTicks = 0;
        entityData.set(DATA_THREAD, -1);
        level.broadcastEntityEvent(this, EVENT_SNAP);
        playSound(VoidHeartSounds.GYRE_SNAP, 1.2F, 1.1F + random.nextFloat() * 0.2F);
        blessCooldown = GyreBrood.RETRY_TICKS;
    }

    /** A small maw comes out of the blessed, or drops from its halo, already hunting. */
    private void bud(ServerLevel level, Vec3 at, @Nullable LivingEntity prey)
    {
        var maw = VoidHeartEntities.EYE_MAW.create(level, EntitySpawnReason.MOB_SUMMONED);
        if (maw == null)
            return;
        maw.snapTo(at.x, at.y - maw.getBbHeight() / 2, at.z, random.nextFloat() * 360, 0);
        if (!level.noCollision(maw))
        {
            var center = getBoundingBox().getCenter();
            maw.snapTo(center.x, center.y - getBbHeight() / 2 - maw.getBbHeight(), center.z, getYRot(), 0);
        }
        maw.setSpat();
        maw.setPersistenceRequired();
        if (prey != null)
            maw.setTarget(prey);
        maw.setDeltaMovement((random.nextDouble() - 0.5) * 0.3, 0.15, (random.nextDouble() - 0.5) * 0.3);
        level.addFreshEntity(maw);
        brood.put(maw.getUUID(), maw.chunkPosition().pack());
        level.broadcastEntityEvent(this, EVENT_BUD);
        level.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 14, 0.25, 0.25, 0.25, 0.05);
        level.playSound(null, at.x, at.y, at.z, VoidHeartSounds.GYRE_BUD, SoundSource.HOSTILE, 1.2F, 0.9F + random.nextFloat() * 0.2F);
    }

    private void tickFlare(ServerLevel level)
    {
        if (flareTicks > 0)
        {
            if (--flareTicks == 0)
                flare(level);
            return;
        }
        if (flareCooldown > 0)
        {
            flareCooldown--;
            return;
        }
        if (!level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(GyreBrood.FLARE_REACH), Gyre::flaredAt).isEmpty())
        {
            flareTicks = GyreBrood.FLARE_WINDUP;
            level.broadcastEntityEvent(this, EVENT_FLARE);
            playSound(VoidHeartSounds.GYRE_GATHER, 1.4F, 1);
        }
    }

    /** Whom its flare is for: players and their pets. */
    private static boolean flaredAt(LivingEntity living)
    {
        return living instanceof Player ? EntitySelector.NO_CREATIVE_OR_SPECTATOR.test(living) : isPet(living);
    }

    /** Its gathered light bursts: whoever stands near it, player or pet, is struck and thrown out. */
    private void flare(ServerLevel level)
    {
        flareCooldown = GyreBrood.FLARE_COOLDOWN;
        var center = getBoundingBox().getCenter();
        float damage = (float) getAttributeValue(Attributes.ATTACK_DAMAGE);
        for (var struck : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(GyreBrood.FLARE_REACH + 0.5), Gyre::flaredAt))
        {
            struck.hurtServer(level, damageSources().mobAttack(this), damage);
            var out = struck.position().subtract(center).multiply(1, 0, 1);
            out = out.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : out.normalize();
            struck.push(out.x * GyreBrood.FLARE_PUSH, GyreBrood.FLARE_LIFT, out.z * GyreBrood.FLARE_PUSH);
            struck.needsSync = true;
        }
        playSound(VoidHeartSounds.GYRE_FLARE, 1.8F, 0.9F + random.nextFloat() * 0.15F);
        level.sendParticles(ParticleTypes.END_ROD, center.x, center.y, center.z, 40, 0.6, 0.6, 0.6, 0.25);
        level.sendParticles(ColorParticleOption.create(ParticleTypes.FLASH, 0xFFF4D890), center.x, center.y, center.z, 1, 0, 0, 0, 0);
    }

    /**
     * It hangs over the floor at the edge of a ring round what it hunts, drifting slowly round it; with nothing to hunt it hangs where it is.
     */
    private void drift(ServerLevel level, @Nullable LivingEntity target)
    {
        var wish = Vec3.ZERO;
        if (target != null)
        {
            var threaded = level.getEntity(threadId());
            faceTarget(threaded instanceof LivingEntity living ? living : target);
            var out = position().subtract(target.position()).multiply(1, 0, 1);
            double distance = out.length();
            if (distance < KEEP_MIN && distance > 1e-3)
                wish = out.scale(1 / distance);
            else if (distance > KEEP_MAX || !getSensing().hasLineOfSight(target))
                wish = headingTo(target, target.getEyePosition()).multiply(1, 0, 1);
            else if (distance > 1e-3)
            {
                // Round the ring, turning back now and then
                if (random.nextInt(200) == 0)
                    orbit = -orbit;
                wish = new Vec3(-out.z, 0, out.x).scale(orbit * ORBIT_SHARE / distance);
            }
        }
        double floor = floorBelow(level);
        if (!Double.isNaN(floor))
            wish = wish.add(0, Mth.clamp((floor + HOVER - getY()) * 0.5, -1, 1), 0);
        var wanted = wish.add(wallPush(WALL_REACH));
        if (wanted.lengthSqr() > 1)
            wanted = wanted.normalize();
        steer(wanted.scale(flightSpeed()), TURN_RATE);
    }

    /** @return the top of the first solid block under it, or NaN with none near */
    private double floorBelow(ServerLevel level)
    {
        var pos = BlockPos.containing(getX(), getY() + 0.5, getZ()).mutable();
        for (int step = 0; step < FLOOR_SCAN; step++)
        {
            pos.move(0, -1, 0);
            var shape = level.getBlockState(pos).getCollisionShape(level, pos);
            if (!shape.isEmpty())
                return pos.getY() + shape.max(Direction.Axis.Y);
        }
        return Double.NaN;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage)
    {
        boolean hurt = super.hurtServer(level, source, damage);
        if (hurt && threadTicks > 0)
            snapThread(level);
        return hurt;
    }

    @Override
    public void handleEntityEvent(byte event)
    {
        switch (event)
        {
            case EVENT_FLARE -> flareAge = 0;
            case EVENT_BUD -> budAge = 0;
            case EVENT_SNAP -> threadAge = -1;
            default -> super.handleEntityEvent(event);
        }
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor)
    {
        super.onSyncedDataUpdated(accessor);
        if (DATA_THREAD.equals(accessor))
            threadAge = threadId() >= 0 ? 0 : -1;
    }

    @Override
    public void tick()
    {
        super.tick();
        if (!level().isClientSide())
            return;
        if (threadAge >= 0)
            threadAge++;
        if (flareAge >= 0 && ++flareAge > GyreBrood.FLARE_WINDUP + 10)
            flareAge = -1;
        if (budAge >= 0 && ++budAge > 20)
            budAge = -1;
    }

    /** Slain or lost, its brood withers with it. */
    @Override
    public void die(DamageSource source)
    {
        if (level() instanceof ServerLevel level && !isRemoved())
            witherBrood(level);
        super.die(source);
    }

    @Override
    public void remove(RemovalReason reason)
    {
        if (reason.shouldDestroy() && level() instanceof ServerLevel level)
            witherBrood(level);
        super.remove(reason);
    }

    private void witherBrood(ServerLevel level)
    {
        var address = DungeonAddress.at(getBlockX(), getBlockZ());
        for (var member : brood.entrySet())
        {
            if (level.getEntity(member.getKey()) instanceof Mob mob)
            {
                if (mob.isAlive())
                    wither(level, mob);
            }
            // Away in a chunk not loaded, it withers once it loads
            else if (!level.areEntitiesLoaded(member.getValue()) && address != null)
                VisitationLedger.get(level).wither(member.getKey(), address);
        }
        brood.clear();
    }

    /** A maw of a fallen Gyre's brood withers away. */
    static void wither(ServerLevel level, Mob maw)
    {
        var at = maw.getBoundingBox().getCenter();
        level.sendParticles(ParticleTypes.SMOKE, at.x, at.y, at.z, 10, 0.2, 0.2, 0.2, 0.02);
        maw.kill(level);
    }

    /** It hangs in the air on its own, so nothing it stands on matters. */
    @Override
    public boolean isPushable()
    {
        return false;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output)
    {
        super.addAdditionalSaveData(output);
        output.store("Brood", BROOD_CODEC, brood);
        output.putInt("Depth", depth);
        output.putInt("BlessCooldown", blessCooldown);
        output.store("Party", FightParty.CODEC, fightParty);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input)
    {
        super.readAdditionalSaveData(input);
        brood.clear();
        input.read("Brood", BROOD_CODEC).ifPresent(brood::putAll);
        depth = input.getIntOr("Depth", 1);
        blessCooldown = input.getIntOr("BlessCooldown", GyreBrood.FIRST_TICKS);
        input.read("Party", FightParty.CODEC).ifPresent(fightParty::copyFrom);
    }
}
