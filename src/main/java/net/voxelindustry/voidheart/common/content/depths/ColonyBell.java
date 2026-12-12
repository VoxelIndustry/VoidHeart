package net.voxelindustry.voidheart.common.content.depths;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.GameEventTags;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.gameevent.DynamicGameEventListener;
import net.minecraft.world.level.gameevent.EntityPositionSource;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.gameevent.GameEventListener;
import net.minecraft.world.level.gameevent.PositionSource;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.mob.FloatingEye;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds.MobSounds;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonAddress;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonMobSpawner;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.UUID;
import java.util.function.BiConsumer;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * One bell of the Still Depths' Colony, the theme's head mob: a chain of glowing bells adrift over the trench floor, each trailing a curtain of threads that
 * sting with poison and slowness. A colony is its bells, each holding the one before it and the one after; the first steers and the rest follow.
 * <p>
 * It never chases. Its head drifts toward the last noise it heard, a player's step or blow, an arrow landing or a smoker erupting, and failing that toward the
 * brightest light near it, so a sneaking player goes unheard and a thrown torch or a loosed arrow draws it off. Cutting a bell out of the middle parts the
 * chain in two colonies drifting apart, cutting one from an end shortens it, and a bell left alone sinks and dies. The last bell to fall drops what the
 * colony leaves, and only it counts toward the dungeon being cleared.
 * <p>
 * See {@link ColonyChain} for its rules.
 */
public class ColonyBell extends FloatingEye
{
    public static final float WIDTH = 0.9F;
    public static final float HEIGHT = 0.9F;

    /** The bell before it, by its id on the client, so its stem is drawn to it, or -1 for the head. */
    private static final EntityDataAccessor<Integer> DATA_LEADER = SynchedEntityData.defineId(ColonyBell.class, EntityDataSerializers.INT);
    /** How far its threads reach down, worked out on the server, so the client draws what stings. */
    private static final EntityDataAccessor<Float> DATA_THREADS = SynchedEntityData.defineId(ColonyBell.class, EntityDataSerializers.FLOAT);
    /** When it was left alone, by the game's clock, or -1 while linked. */
    private static final EntityDataAccessor<Long> DATA_LONE_SINCE = SynchedEntityData.defineId(ColonyBell.class, EntityDataSerializers.LONG);

    public static final ResourceKey<LootTable> REMAINS = ResourceKey.create(net.minecraft.core.registries.Registries.LOOT_TABLE,
            Identifier.fromNamespaceAndPath(MODID, "entities/colony"));

    private static final double ARMOR = 0;
    private static final double KNOCKBACK_RESISTANCE = 0.5;
    private static final int EXPERIENCE = 3;
    /** A colony grown away from any dungeon, from an egg or a command. */
    private static final int LENGTH_ELSEWHERE = 8;
    /** How far it looks for the rest of its colony, for the last one standing. */
    private static final double COLONY_REACH = 64;
    private static final double TURN_RATE = 0.05;
    private static final double RISE_RATE = 0.04;
    private static final double WALL_REACH = 0.7;
    private static final double FOLLOW_RATE = 0.35;
    private static final double MOST_FOLLOW = 0.4;
    private static final int FLOOR_SCAN = 10;
    private static final int FLOOR_CHECK_TICKS = 10;
    /** A slow rise and fall of the whole bell, apart from its drift. */
    private static final double BOB = 0.006;
    /** How many blocks up from just under its floor it looks for light. */
    private static final int LIGHT_BAND = 5;
    private static final float CHIME_VOLUME = 1.6F;

    private final DynamicGameEventListener<Hearing> hearing = new DynamicGameEventListener<>(new Hearing());

    private @Nullable UUID leaderId;
    private @Nullable UUID followerId;
    private @Nullable UUID colonyId;
    private @Nullable UUID cutBy;
    private @Nullable Vec3 noise;
    private long noiseAt = Long.MIN_VALUE;
    private @Nullable Vec3 light;
    private long lightAt = Long.MIN_VALUE;
    private Vec3 parting = Vec3.ZERO;
    /** Its own way, kept apart from its motion: the game stills motion under a few thousandths a tick, which a slow drift never climbs out of. */
    private Vec3 way = Vec3.ZERO;
    private long partUntil;
    private int snagTicks;
    private double floorY = Double.NaN;
    private boolean severed;

    public ColonyBell(EntityType<? extends ColonyBell> type, Level level)
    {
        super(type, level);
        xpReward = EXPERIENCE;
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return eyeAttributes(ColonyChain.BELL_HEALTH, ColonyChain.STING_DAMAGE, ColonyChain.DRIFT_SPEED)
                .add(Attributes.ARMOR, ARMOR)
                .add(Attributes.KNOCKBACK_RESISTANCE, KNOCKBACK_RESISTANCE);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_LEADER, -1);
        builder.define(DATA_THREADS, (float) ColonyChain.THREAD_LENGTH);
        builder.define(DATA_LONE_SINCE, -1L);
    }

    @Override
    protected void registerGoals()
    {
        // It hunts nothing: it only drifts toward what it hears and sees
    }

    @Override
    protected MobSounds sounds()
    {
        return VoidHeartSounds.COLONY;
    }

    // The chain ----------------------------------------------------------------------------------------------------------

    /** The bell before it on the client, from its synced id. */
    public @Nullable ColonyBell leaderSeen()
    {
        int id = entityData.get(DATA_LEADER);
        return id >= 0 && level().getEntity(id) instanceof ColonyBell bell ? bell : null;
    }

    /** Sets how far its threads reach down, for a bell that keeps its own. */
    protected void setThreads(float length)
    {
        entityData.set(DATA_THREADS, length);
    }

    public float threadLength()
    {
        return entityData.get(DATA_THREADS);
    }

    /** How long it has been alone, or -1 while it is linked. */
    public long loneTicks()
    {
        long since = entityData.get(DATA_LONE_SINCE);
        return since < 0 ? -1 : level().getGameTime() - since;
    }

    public @Nullable UUID colonyId()
    {
        return colonyId;
    }

    private @Nullable ColonyBell resolve(@Nullable UUID id)
    {
        if (id == null)
            return null;
        return level().getEntity(id) instanceof ColonyBell bell && bell.isAlive() ? bell : null;
    }

    public @Nullable ColonyBell leader()
    {
        return resolve(leaderId);
    }

    public @Nullable ColonyBell follower()
    {
        return resolve(followerId);
    }

    /** The first bell of its chain, the one that steers. */
    public ColonyBell head()
    {
        var bell = this;
        for (int link = 0; link < ColonyChain.MOST_BELLS * 2; link++)
        {
            var next = bell.leader();
            if (next == null)
                break;
            bell = next;
        }
        return bell;
    }

    /** How many bells its chain holds, counting both ways from it. */
    public int chainLength()
    {
        int length = 1;
        for (var bell = leader(); bell != null && length <= ColonyChain.MOST_BELLS * 2; bell = bell.leader())
            length++;
        for (var bell = follower(); bell != null && length <= ColonyChain.MOST_BELLS * 2; bell = bell.follower())
            length++;
        return length;
    }

    /**
     * Grows the rest of its colony behind it, as it first takes shape: a bell where it hangs for each link, spread out as they follow.
     */
    public void grow(ServerLevelAccessor level, int length)
    {
        colonyId = getUUID();
        var bells = new ArrayList<ColonyBell>();
        var before = this;
        for (int link = 1; link < length; link++)
        {
            var bell = VoidHeartEntities.COLONY_BELL.create(level.getLevel(), EntitySpawnReason.MOB_SUMMONED);
            if (bell == null)
                break;
            // Laid in a line inside its own block, so all of it takes shape in the chunk being made; following spreads them out
            bell.snapTo(getX() - link * 0.04, getY(), getZ() + link * 0.03, getYRot(), 0);
            bell.colonyId = colonyId;
            bell.leaderId = before.getUUID();
            before.followerId = bell.getUUID();
            bell.setPersistenceRequired();
            bells.add(bell);
            before = bell;
        }
        // Added only once all are linked: a chunk being generated saves an entity as it is added, so later links would be lost
        bells.forEach(level::addFreshEntity);
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData data)
    {
        var result = super.finalizeSpawn(level, difficulty, reason, data);
        // A bell set down by itself grows its colony behind it, as long as the dungeon it is in is hard
        if (leaderId == null && followerId == null)
        {
            var address = DungeonAddress.at(getBlockX(), getBlockZ());
            int length = address != null && level.getLevel().dimension() == net.voxelindustry.voidheart.common.world.dungeon.VoidDungeons.WORLD_KEY
                         ? ColonyChain.length(address.difficulty(), getBlockX() * 31L + getBlockZ() * 17L + getBlockY())
                         : LENGTH_ELSEWHERE;
            grow(level, length);
        }
        return result;
    }

    // Hearing and seeing -------------------------------------------------------------------------------------------------

    /** A noise reaches it, and its head drifts toward it. */
    public void hear(Vec3 at)
    {
        var head = head();
        head.noise = at;
        head.noiseAt = level().getGameTime();
    }

    @Override
    public void updateDynamicGameEventListener(BiConsumer<DynamicGameEventListener<?>, ServerLevel> action)
    {
        if (level() instanceof ServerLevel server)
            action.accept(hearing, server);
    }

    /** Hears what players and their things do, never the creatures of the deep around it. A careful step goes unheard, as with sculk. */
    private final class Hearing implements GameEventListener
    {
        private final PositionSource source = new EntityPositionSource(ColonyBell.this, HEIGHT / 2);

        @Override
        public PositionSource getListenerSource()
        {
            return source;
        }

        @Override
        public int getListenerRadius()
        {
            return ColonyChain.HEARING;
        }

        @Override
        public boolean handleGameEvent(ServerLevel level, Holder<GameEvent> event, GameEvent.Context context, Vec3 sourcePosition)
        {
            if (!isAlive() || isNoAi() || !event.is(GameEventTags.VIBRATIONS))
                return false;
            var entity = context.sourceEntity();
            if (entity instanceof Mob || entity instanceof Player player && (player.isSpectator() || player.isCreative()))
                return false;
            if (entity != null && entity.isSteppingCarefully() && event.is(GameEventTags.IGNORE_VIBRATIONS_SNEAKING))
                return false;
            hear(sourcePosition);
            return true;
        }
    }

    /** Looks round its head now and then for a brighter light than the one it remembers. */
    private void look(ServerLevel level)
    {
        if ((tickCount + getId()) % ColonyChain.LIGHT_INTERVAL != 0)
            return;
        long now = level.getGameTime();
        int best = light != null && now - lightAt < ColonyChain.LIGHT_MEMORY ? level.getBrightness(LightLayer.BLOCK, BlockPos.containing(light)) : -1;
        var pos = new BlockPos.MutableBlockPos();
        for (int sample = 0; sample < ColonyChain.LIGHT_SAMPLES; sample++)
        {
            int reach = ColonyChain.LIGHT_REACH;
            // Lamps and torches stand on the floor, so it looks there, a little above or below where its own floor lies
            double floor = Double.isNaN(floorY) ? getY() - ColonyChain.HOVER : floorY;
            pos.set(getBlockX() + random.nextInt(reach * 2 + 1) - reach, Mth.floor(floor) + random.nextInt(LIGHT_BAND) - 1,
                    getBlockZ() + random.nextInt(reach * 2 + 1) - reach);
            if (!level.isLoaded(pos) || !level.getBlockState(pos).isAir())
                continue;
            int bright = level.getBrightness(LightLayer.BLOCK, pos);
            if (bright >= ColonyChain.LIGHT_LEAST && bright > best)
            {
                best = bright;
                light = Vec3.atCenterOf(pos);
                lightAt = now;
            }
        }
        if (light != null && best >= ColonyChain.LIGHT_LEAST)
            lightAt = now;
    }

    // Ticking ------------------------------------------------------------------------------------------------------------

    @Override
    protected void customServerAiStep(ServerLevel level)
    {
        super.customServerAiStep(level);
        if (colonyId == null)
            colonyId = getUUID();

        var leader = leader();
        var follower = follower();
        if (leader == null && leaderId != null && !(level.getEntity(leaderId) instanceof ColonyBell))
            leaderId = null;
        if (follower == null && followerId != null && !(level.getEntity(followerId) instanceof ColonyBell))
            followerId = null;
        entityData.set(DATA_LEADER, leader != null ? leader.getId() : -1);

        if ((tickCount + getId()) % FLOOR_CHECK_TICKS == 0 || Double.isNaN(floorY))
        {
            floorY = floorUnder();
            entityData.set(DATA_THREADS, (float) ColonyChain.threadLength(Double.isNaN(floorY) ? ColonyChain.THREAD_LENGTH + 1 : getY() - floorY));
        }

        if (leaderId == null && followerId == null)
        {
            wilt(level);
            return;
        }
        if (entityData.get(DATA_LONE_SINCE) >= 0)
            entityData.set(DATA_LONE_SINCE, -1L);

        if ((tickCount + getId()) % ColonyChain.STING_INTERVAL == 0)
            sting(level);

        if (leader == null)
            steer(level);
        else
            trail(leader);
    }

    /** Alone, it sinks and dims for a moment, then dies, to whoever cut it loose. */
    private void wilt(ServerLevel level)
    {
        if (entityData.get(DATA_LONE_SINCE) < 0)
        {
            entityData.set(DATA_LONE_SINCE, level.getGameTime());
            playSound(VoidHeartSounds.COLONY_LONE, 1, 0.8F + random.nextFloat() * 0.2F);
        }
        setDeltaMovement(getDeltaMovement().scale(0.8).add(0, -0.01, 0));
        if (loneTicks() < ColonyChain.LONE_TICKS)
            return;
        if (cutBy != null && level.getEntity(cutBy) instanceof Player player)
            setLastHurtByPlayer(player, 100);
        kill(level);
    }

    /** The head drifts toward a lure, or apart from the half it was cut from, or idly, keeping its height over the floor. */
    private void steer(ServerLevel level)
    {
        look(level);
        long now = level.getGameTime();
        Vec3 wanted;
        if (now < partUntil)
            wanted = parting.scale(ColonyChain.PART_SPEED);
        else
        {
            var lure = ColonyChain.lure(noise, now - noiseAt, light, now - lightAt);
            wanted = lure != null ? ColonyChain.drift(position(), lure) : horizontal(wander()).scale(ColonyChain.WANDER_SPEED);
        }
        faceAlong(new Vec3(wanted.x, 0, wanted.z));

        double height = Double.isNaN(floorY) ? 0 : floorY + ColonyChain.HOVER - getY();
        double rise = Math.clamp(height * 0.1, -RISE_RATE, RISE_RATE) + Math.sin((tickCount + getId() * 7) * 0.05) * BOB;
        wanted = new Vec3(wanted.x, rise, wanted.z).add(wallPush(WALL_REACH).scale(ColonyChain.DRIFT_SPEED));
        way = way.lerp(wanted, TURN_RATE);
        setDeltaMovement(way);
    }

    private static Vec3 horizontal(Vec3 direction)
    {
        var across = new Vec3(direction.x, 0, direction.z);
        return across.lengthSqr() < 1.0E-6 ? Vec3.ZERO : across.normalize();
    }

    /** A follower hangs one spacing behind the bell before it, pulled back to it if something snags it far behind. */
    private void trail(ColonyBell leader)
    {
        var spot = ColonyChain.follow(position(), leader.position(), ColonyChain.SPACING);
        var pull = spot.subtract(position()).scale(FOLLOW_RATE);
        if (pull.length() > MOST_FOLLOW)
            pull = pull.normalize().scale(MOST_FOLLOW);
        setDeltaMovement(pull);
        faceAlong(leader.position().subtract(position()).multiply(1, 0, 1));

        snagTicks = distanceTo(leader) > ColonyChain.SNAG_DISTANCE ? snagTicks + 1 : 0;
        if (snagTicks > ColonyChain.SNAG_TICKS)
        {
            snapTo(leader.getX(), leader.getY(), leader.getZ(), getYRot(), 0);
            snagTicks = 0;
        }
    }

    /** Its threads sting whatever is caught in them, but its own kind. */
    private void sting(ServerLevel level)
    {
        double length = threadLength();
        if (length <= 0)
            return;
        var curtain = ColonyChain.threads(new Vec3(getX(), getY() + 0.1, getZ()), length + 0.1);
        for (var caught : level.getEntitiesOfClass(LivingEntity.class, curtain, this::stings))
        {
            if (caught.hurtServer(level, damageSources().mobAttack(this), ColonyChain.STING_DAMAGE))
                playSound(VoidHeartSounds.COLONY_STING, 0.8F, 0.9F + random.nextFloat() * 0.3F);
            caught.addEffect(new MobEffectInstance(MobEffects.POISON, ColonyChain.POISON_TICKS), this);
            caught.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, ColonyChain.SLOW_TICKS, ColonyChain.SLOW_AMPLIFIER), this);
        }
    }

    private boolean stings(LivingEntity entity)
    {
        if (entity instanceof ColonyBell || !entity.isAlive())
            return false;
        return !(entity instanceof Player player) || !player.isSpectator() && !player.isCreative();
    }

    /** The top of the floor under it, or NaN when there is none within reach. */
    protected double floorUnder()
    {
        var pos = BlockPos.containing(getX(), getY() + 0.5, getZ()).mutable();
        for (int down = 0; down < FLOOR_SCAN; down++)
        {
            pos.move(0, -1, 0);
            var shape = level().getBlockState(pos).getCollisionShape(level(), pos);
            if (!shape.isEmpty())
                return pos.getY() + shape.max(Direction.Axis.Y);
        }
        return Double.NaN;
    }

    // Being cut ----------------------------------------------------------------------------------------------------------

    @Override
    public boolean isInvulnerableTo(ServerLevel level, DamageSource source)
    {
        // Snagged and pulled back through a wall, it is never crushed by it
        if (source.is(DamageTypes.IN_WALL))
            return true;
        return super.isInvulnerableTo(level, source);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount)
    {
        boolean hurt = super.hurtServer(level, source, amount);
        if (hurt && source.getEntity() instanceof Player player)
            cutBy = player.getUUID();
        return hurt;
    }

    @Override
    public void die(DamageSource source)
    {
        if (level() instanceof ServerLevel level && !severed)
        {
            severed = true;
            sever(level, source);
        }
        super.die(source);
    }

    /**
     * Cut out of its chain: the bells either side of it let go, the one behind turns away to drift off as a colony of its own, and a bell left alone
     * starts to die. The dungeon counts its colony once, as its last bell falls.
     */
    private void sever(ServerLevel level, DamageSource source)
    {
        var killer = source.getEntity() instanceof Player player ? player.getUUID() : cutBy;
        var leader = leader();
        var follower = follower();
        if (leader != null)
        {
            leader.followerId = null;
            leader.cutBy = killer;
        }
        if (follower != null)
        {
            follower.leaderId = null;
            follower.cutBy = killer;
            var away = horizontal(follower.position().subtract(leader != null ? leader.position() : position()));
            follower.parting = away.lengthSqr() > 0 ? away : horizontal(follower.position().subtract(position()));
            follower.partUntil = level.getGameTime() + ColonyChain.PART_TICKS;
        }
        leaderId = null;
        followerId = null;
        if (leader != null || follower != null)
            playSound(VoidHeartSounds.COLONY_SEVER, 1.2F, 0.9F + random.nextFloat() * 0.2F);

        // Only its last bell counts toward the dungeon being cleared: a tracked bell hands the count on while others of its colony live
        if (entityTags().contains(DungeonMobSpawner.TRACKED_TAG))
        {
            var heir = anotherOfColony(level);
            if (heir != null)
            {
                removeTag(DungeonMobSpawner.TRACKED_TAG);
                heir.addTag(DungeonMobSpawner.TRACKED_TAG);
            }
        }
    }

    private @Nullable ColonyBell anotherOfColony(ServerLevel level)
    {
        if (colonyId == null)
            return null;
        var around = getBoundingBox().inflate(COLONY_REACH);
        var others = level.getEntitiesOfClass(ColonyBell.class, around, bell -> bell != this && bell.isAlive() && colonyId.equals(bell.colonyId));
        return others.isEmpty() ? null : others.getFirst();
    }

    /** Whether no other bell of its colony is left, so it drops what the colony leaves. */
    public boolean isLastOfColony()
    {
        return level() instanceof ServerLevel level && anotherOfColony(level) == null;
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean killedByPlayer)
    {
        super.dropCustomDeathLoot(level, source, killedByPlayer);
        if (isLastOfColony())
            dropFromLootTable(level, source, killedByPlayer, REMAINS);
    }

    // Saving -------------------------------------------------------------------------------------------------------------

    @Override
    public void addAdditionalSaveData(ValueOutput output)
    {
        super.addAdditionalSaveData(output);
        if (leaderId != null)
            output.store("Leader", UUIDUtil.CODEC, leaderId);
        if (followerId != null)
            output.store("Follower", UUIDUtil.CODEC, followerId);
        if (colonyId != null)
            output.store("Colony", UUIDUtil.CODEC, colonyId);
    }

    @Override
    public void readAdditionalSaveData(ValueInput input)
    {
        super.readAdditionalSaveData(input);
        leaderId = input.read("Leader", UUIDUtil.CODEC).orElse(null);
        followerId = input.read("Follower", UUIDUtil.CODEC).orElse(null);
        colonyId = input.read("Colony", UUIDUtil.CODEC).orElse(null);
    }

    // Moving and looks ---------------------------------------------------------------------------------------------------

    @Override
    public void aiStep()
    {
        super.aiStep();
        if (level().isClientSide())
            effects();
    }

    private void effects()
    {
        if (random.nextInt(14) == 0)
        {
            // Specks of its light drift off its threads
            double down = random.nextDouble() * threadLength();
            level().addParticle(ParticleTypes.GLOW, getX() + (random.nextDouble() - 0.5) * 0.6, getY() - down, getZ() + (random.nextDouble() - 0.5) * 0.6,
                    0, -0.01, 0);
        }
    }

    @Override
    public void playAmbientSound()
    {
        // Only its head chimes, so a long colony isn't a din
        if (leaderSeen() == null && leaderId == null && !isDormant())
            playSound(getAmbientSound(), CHIME_VOLUME, getVoicePitch());
    }

    @Override
    public void travel(Vec3 input)
    {
        move(MoverType.SELF, getDeltaMovement());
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
    public boolean shouldRenderAtSqrDistance(double distance)
    {
        // Its glow carries through the trench's fog further than a body of its size would be drawn
        double far = 96 * getViewScale();
        return distance < far * far;
    }

    /** The curtain under it, for a renderer or test. */
    public AABB curtain()
    {
        return ColonyChain.threads(position(), threadLength());
    }
}
