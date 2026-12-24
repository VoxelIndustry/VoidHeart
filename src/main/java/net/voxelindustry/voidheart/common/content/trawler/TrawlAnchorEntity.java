package net.voxelindustry.voidheart.common.content.trawler;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.mob.BatterGoal;
import net.voxelindustry.voidheart.common.content.armillary.ArmillaryConnections;
import net.voxelindustry.voidheart.common.content.trawler.visitation.Glutton;
import net.voxelindustry.voidheart.common.content.trawler.visitation.Visitation;
import net.voxelindustry.voidheart.common.content.trawler.visitation.VisitationLedger;
import net.voxelindustry.voidheart.common.content.trawler.visitation.Visitations;
import net.voxelindustry.voidheart.common.content.trawler.visitation.Visitor;
import net.voxelindustry.voidheart.common.content.trawler.visitation.UsherSeats;
import net.voxelindustry.voidheart.common.content.trawler.visitation.VotaryUnwinding;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonAddress;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonMob;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonMobSpawner;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonReinforcements;
import net.voxelindustry.voidheart.common.world.dungeon.EliteAffix;
import net.voxelindustry.voidheart.common.world.dungeon.VoidDungeons;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * A Trawl Anchor set at its site in a bubble. It is a living thing only so that mobs can go for it: it never moves, and it charges while a player
 * stays near, holding the bubble's connection still meanwhile, until its opener severs it. Four ribs arch over it, see {@link AnchorDefence}: while
 * one stands the anchor is as wide as they are, so mobs strike them from outside. It draws waves of the bubble's own mobs, see {@link AnchorWaves},
 * and keeps turning them back to itself. Only mobs can harm it. Broken, it is lost, and the bubble carries on as before. Charged full, it locks and
 * calls the trawler's grapple down, see {@link TrawlHauls}, holding the connection until the grapple bites. With the wave nearest half its charge
 * comes the visitation of its theme's power, see {@link Visitation}: its head slain, the haul's harvest gives more.
 */
public class TrawlAnchorEntity extends Mob
{
    public static final float WIDTH = 0.6F;
    public static final float HEIGHT = 1.4F;
    /** The ribs' feet stand this far from the anchor, and their arch meets over it at this height. */
    public static final float RIB_RADIUS = 21 / 16F;
    public static final float RIB_HEIGHT = 37 / 16F;
    /** How high the dark filament reaches at most, for a bubble open to the sky. */
    public static final int MAX_ROOF = 32;
    /** How far past the top of its bubble the grapple's braid is drawn, into the dark it comes from. */
    public static final int LINE_PAST_TOP = 8;
    private static final int GRAPPLE_SYNC_TICKS = 20;

    /** How fast a mob on top of the ribs slides off them, quicker than it can walk back to the middle. */
    private static final double SHED_SPEED = 0.35;
    private static final EntityDimensions SHIELDED = EntityDimensions.fixed(RIB_RADIUS * 2 + 0.3F, RIB_HEIGHT);
    private static final double MESSAGE_RANGE = 48;
    private static final int PLACE_INTERVAL_TICKS = 10;
    private static final int SPOT_TRIES = 12;
    private static final int FLAKES = 14;
    /** Steers without finding its visitation's head before it is counted gone. */
    private static final int HEAD_LOST_STEERS = 20;

    private static final Codec<DungeonMob> MOB_CODEC = Codec.STRING.comapFlatMap(name -> Arrays.stream(DungeonMob.values())
            .filter(mob -> mob.name().equals(name)).findFirst().map(DataResult::success)
            .orElseGet(() -> DataResult.error(() -> "No dungeon mob " + name)), DungeonMob::name);
    private static final Codec<AnchorWaves.Arrival> ARRIVAL_CODEC = RecordCodecBuilder.create(instance -> instance.group(
            MOB_CODEC.fieldOf("mob").forGetter(AnchorWaves.Arrival::mob),
            EliteAffix.CODEC.optionalFieldOf("elite").forGetter(arrival -> Optional.ofNullable(arrival.elite()))
    ).apply(instance, (mob, elite) -> new AnchorWaves.Arrival(mob, elite.orElse(null))));
    private static final Codec<Visitation.Arrival> VISITOR_CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Visitor.CODEC.fieldOf("visitor").forGetter(Visitation.Arrival::visitor),
            EliteAffix.CODEC.optionalFieldOf("elite").forGetter(arrival -> Optional.ofNullable(arrival.elite()))
    ).apply(instance, (visitor, elite) -> new Visitation.Arrival(visitor, elite.orElse(null))));

    private static final EntityDataAccessor<Integer> DATA_CHARGE = SynchedEntityData.defineId(TrawlAnchorEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_TOTAL = SynchedEntityData.defineId(TrawlAnchorEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_RIBS = SynchedEntityData.defineId(TrawlAnchorEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ANCHOR_HITS = SynchedEntityData.defineId(TrawlAnchorEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_RINGS = SynchedEntityData.defineId(TrawlAnchorEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_ROOF = SynchedEntityData.defineId(TrawlAnchorEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> DATA_LOCKED = SynchedEntityData.defineId(TrawlAnchorEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_GRAPPLE = SynchedEntityData.defineId(TrawlAnchorEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_LINE = SynchedEntityData.defineId(TrawlAnchorEntity.class, EntityDataSerializers.FLOAT);

    private final ServerBossEvent bossEvent = new ServerBossEvent(getUUID(), Component.translatable("voidheart.trawl_anchor.charging"), BossEvent.BossBarColor.PURPLE,
            BossEvent.BossBarOverlay.NOTCHED_6);

    private @Nullable AnchorCharge anchor;
    private AnchorDefence defence = new AnchorDefence();
    private int lastHitTick = -TrawlBalance.HIT_INTERVAL_TICKS;
    private int wavesSent;
    // The wave mobs sent at the anchor, kept so they can be turned back to it
    private final List<UUID> breakers = new ArrayList<>();
    // Mobs of a wave still to take shape, waiting for a spot no one watches
    private final List<AnchorWaves.Arrival> pending = new ArrayList<>();
    // The visitation's creatures still to take shape, its head first
    private final List<Visitation.Arrival> visitors = new ArrayList<>();
    private @Nullable UUID visitHead;
    // Steers since the head was last found, so one taken out of the world without dying still gives back what it swallowed
    private int headMissing;
    private boolean visited;
    // The charge when its visitation came, which no unwinding goes back past, or -1 before one came
    private int visitedAt = -1;
    private @Nullable List<int[]> spots;

    /** Kept by the client for show: ticks since a rib or the anchor was last hit while a rib is down. */
    public int ribLull;
    /** Kept by the client for show: ticks since the grapple started down, counted on from each sync, or -1 before. */
    private int grappleSeen = -1;

    public TrawlAnchorEntity(EntityType<? extends TrawlAnchorEntity> type, Level level)
    {
        super(type, level);
        setNoGravity(true);
        setNoAi(true);
        setPersistenceRequired();
        noPhysics = true;
        refreshDimensions();
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.KNOCKBACK_RESISTANCE, 1);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder entityData)
    {
        super.defineSynchedData(entityData);
        entityData.define(DATA_CHARGE, 0);
        entityData.define(DATA_TOTAL, TrawlBalance.setChargeTicks(1));
        entityData.define(DATA_RIBS, AnchorDefence.ALL_RIBS);
        entityData.define(DATA_ANCHOR_HITS, TrawlBalance.ANCHOR_HITS);
        entityData.define(DATA_RINGS, 0);
        entityData.define(DATA_ROOF, 4F);
        entityData.define(DATA_LOCKED, false);
        entityData.define(DATA_GRAPPLE, -1);
        entityData.define(DATA_LINE, (float) MAX_ROOF);
    }

    /**
     * Readies a freshly made anchor entity before it joins the world: what the item carried, the depth of its bubble and the air over it.
     */
    public void setUp(AnchorCharge anchor, int bubbleDepth)
    {
        this.anchor = anchor;
        entityData.set(DATA_RINGS, anchor.depth());
        entityData.set(DATA_TOTAL, TrawlBalance.setChargeTicks(bubbleDepth));
        entityData.set(DATA_ROOF, (float) roofOver(level(), blockPosition()));
    }

    /** @return blocks of air over the anchor's feet up to the first solid block, at most {@link #MAX_ROOF} */
    private static int roofOver(Level level, BlockPos feet)
    {
        var pos = feet.mutable();
        for (int up = 1; up <= MAX_ROOF; up++)
        {
            pos.setY(feet.getY() + up);
            if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty())
                return up;
        }
        return MAX_ROOF;
    }

    public @Nullable AnchorCharge anchor()
    {
        return anchor;
    }

    public int charge()
    {
        return entityData.get(DATA_CHARGE);
    }

    public int totalCharge()
    {
        return entityData.get(DATA_TOTAL);
    }

    public float chargeProgress()
    {
        return Math.clamp(charge() / (float) totalCharge(), 0, 1);
    }

    private void setCharge(int charge)
    {
        entityData.set(DATA_CHARGE, Math.clamp(charge, 0, totalCharge()));
    }

    /** @return a bit for each rib still standing */
    public int ribs()
    {
        return entityData.get(DATA_RIBS) & AnchorDefence.ALL_RIBS;
    }

    /** @return a bit for each rib a glutton swallowed, which doesn't grow back */
    public int eatenRibs()
    {
        return entityData.get(DATA_RIBS) >> AnchorDefence.RIBS & AnchorDefence.ALL_RIBS;
    }

    public boolean isShielded()
    {
        return ribs() != 0;
    }

    /** @return the hits the bare anchor can still take */
    public int anchorHits()
    {
        return entityData.get(DATA_ANCHOR_HITS);
    }

    /** @return the depth the anchor's rings reach, which it shows lit */
    public int rings()
    {
        return entityData.get(DATA_RINGS);
    }

    /** @return blocks of air between the anchor's feet and the roof over it */
    public float roof()
    {
        return entityData.get(DATA_ROOF);
    }

    public boolean isLocked()
    {
        return entityData.get(DATA_LOCKED);
    }

    /**
     * @return ticks since the grapple started down to the anchor, as the client sees them, or a negative number before it does
     */
    public float grappleAge(float partialTick)
    {
        return grappleSeen < 0 ? -1 : grappleSeen + partialTick;
    }

    /** @return blocks from the anchor's feet up to where the grapple's braid comes from */
    public float lineTop()
    {
        return entityData.get(DATA_LINE);
    }

    public int wavesSent()
    {
        return wavesSent;
    }

    /** @return whether the head of its visitation was slain, so its haul's harvest gives more */
    public boolean visited()
    {
        return visited;
    }

    /** @return the head of its visitation while it stands, or null */
    public @Nullable UUID visitHead()
    {
        return visitHead;
    }

    /** Sets the charge and passes over the waves due before it, for commands and tests that skip the wait. */
    public void skipTo(int charge)
    {
        setCharge(charge);
        wavesSent = Math.max(wavesSent, AnchorWaves.due(charge(), bubbleDepth()));
    }

    /**
     * A visitation's head turns the charge back as long as its threads hold that many ticks, never past where it stood when the visitation came.
     *
     * @return whether the charge went back
     */
    public boolean unwind(int ticks)
    {
        if (isLocked())
            return false;
        int next = VotaryUnwinding.unwound(charge(), ticks, visitedAt >= 0 ? visitedAt : VotaryUnwinding.floor(bubbleDepth()));
        if (next == charge())
            return false;
        setCharge(next);
        return true;
    }

    private int bubbleDepth()
    {
        var address = address();
        return address == null ? 1 : address.difficulty();
    }

    private @Nullable DungeonAddress address()
    {
        return DungeonAddress.at(getBlockX(), getBlockZ());
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor)
    {
        super.onSyncedDataUpdated(accessor);
        if (DATA_RIBS.equals(accessor))
            refreshDimensions();
        if (DATA_GRAPPLE.equals(accessor) && level().isClientSide())
            grappleSeen = entityData.get(DATA_GRAPPLE);
        if ((DATA_RIBS.equals(accessor) || DATA_ANCHOR_HITS.equals(accessor)) && level().isClientSide())
            ribLull = 0;
    }

    @Override
    protected EntityDimensions getDefaultDimensions(Pose pose)
    {
        return isShielded() ? SHIELDED : super.getDefaultDimensions(pose);
    }

    @Override
    public void tick()
    {
        super.tick();
        if (level() instanceof ServerLevel level)
            serverTick(level);
        else
        {
            if (ribs() != AnchorDefence.ALL_RIBS)
                ribLull++;
            if (grappleSeen >= 0)
                grappleSeen++;
        }
    }

    private void serverTick(ServerLevel level)
    {
        var address = address();
        if (level.dimension() != VoidDungeons.WORLD_KEY || address == null)
        {
            discard();
            return;
        }
        var connections = ArmillaryConnections.get(level.getServer());
        if (connections.get(address) == null)
        {
            // Its bubble closed around it
            discard();
            return;
        }
        // Its visitation's head was slain while it lay unloaded
        if (VisitationLedger.get(level).takeSlain(getUUID()))
            headSlain(level);
        var haul = TrawlHauls.get(level.getServer()).haul(address);
        if (haul == null && anchor != null && !AnchorSerials.get(level.getServer()).isCurrent(anchor))
        {
            shatter(level, "voidheart.trawl_anchor.dead");
            return;
        }
        // Hooked, the haul ends the connection in its own time
        if (haul == null || haul.phase() == TrawlHauls.Phase.GRAPPLE)
            connections.hold(address);
        bossEvent.setProgress(chargeProgress());
        boolean severed = connections.isSevered(address);
        if (isLocked())
        {
            if (haul == null && !severed && !connections.isHauled(address))
                startHaul(level, address);
            else if (haul != null)
                syncGrapple(haul.grappleAge(ArmillaryConnections.now(level.getServer())));
            return;
        }

        if (defence.tick())
        {
            syncDefence();
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.DRIPSTONE_BLOCK_PLACE, getSoundSource(), 1.2F, 0.6F);
        }
        // A defender the dark's head has seated is out of the fight, and the anchor counts them gone
        if (severed || level.getNearestPlayer(getX(), getY(), getZ(), TrawlBalance.SET_PLAYER_RANGE,
                EntitySelector.NO_SPECTATORS.and(player -> !UsherSeats.isSeated(player))) == null)
            return;
        setCharge(charge() + 1);
        if (wavesSent < AnchorWaves.due(charge(), address.difficulty()))
            callWave(level, address);
        if (tickCount % TrawlBalance.STEER_INTERVAL_TICKS == 0)
            steer(level);
        shed(level);
        if (tickCount % PLACE_INTERVAL_TICKS == 0)
            placePending(level, address);
        if (charge() >= totalCharge())
            lock(level);
    }

    /** Charges the anchor full and locks it now, calling the grapple down, for commands. */
    public void lockNow()
    {
        if (level() instanceof ServerLevel level && !isLocked())
        {
            setCharge(totalCharge());
            lock(level);
        }
    }

    /** Brings the next wave now, whatever the charge. */
    public void callWave()
    {
        var address = address();
        if (level() instanceof ServerLevel level && address != null)
            callWave(level, address);
    }

    private void callWave(ServerLevel level, DungeonAddress address)
    {
        int wave = wavesSent++;
        if (level.getDifficulty() == Difficulty.PEACEFUL)
            return;
        int defenders = defenders(level);
        pending.addAll(AnchorWaves.compose(address.theme(), address.difficulty(), wave, defenders, RandomSource.create(level.getRandom().nextLong())));
        if (wave == Visitation.wave(address.difficulty()))
            callVisitation(level, address, Visitation.of(address.theme()), defenders);
        placePending(level, address);
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.RAID_HORN.value(), getSoundSource(), 6, 0.5F);
    }

    /**
     * The players standing by it, at least one. Those the dark's head has seated count too: they rise within seconds and face the wave as the others do,
     * though the charge waits on the others alone.
     */
    private int defenders(ServerLevel level)
    {
        return Math.max(1, (int) level.players().stream()
                .filter(player -> player.isAlive() && !player.isCreative() && !player.isSpectator()
                                  && player.distanceToSqr(this) < TrawlBalance.SET_PLAYER_RANGE * TrawlBalance.SET_PLAYER_RANGE)
                .count());
    }

    /**
     * Brings a power's visitation now, whatever the charge, for commands.
     *
     * @return whether the power sends one
     */
    public boolean callVisitation(Visitation power)
    {
        var address = address();
        if (!(level() instanceof ServerLevel level) || address == null || !power.comes())
            return false;
        callVisitation(level, address, power, defenders(level));
        placePending(level, address);
        return true;
    }

    private void callVisitation(ServerLevel level, DungeonAddress address, Visitation power, int defenders)
    {
        if (!power.comes())
            return;
        visitors.addAll(power.compose(address.difficulty(), defenders, RandomSource.create(level.getRandom().nextLong())));
        if (visitedAt < 0)
            visitedAt = charge();
        Visitations.announce(level, this, address, power);
    }

    /**
     * Stands up waiting mobs where nobody sees them come, a short walk from the anchor.
     */
    private void placePending(ServerLevel level, DungeonAddress address)
    {
        if (pending.isEmpty() && visitors.isEmpty())
            return;
        if (spots == null)
        {
            var plan = VoidDungeons.plan(level.getSeed(), address);
            spots = AnchorSite.waveSpots(plan, AnchorSite.of(plan));
        }
        if (spots.isEmpty())
            return;

        var players = level.players().stream()
                .filter(player -> !player.isSpectator() && address.equals(DungeonAddress.at(player.getBlockX(), player.getBlockZ())))
                .map(ServerPlayer.class::cast)
                .toList();
        var origin = address.origin();
        for (var iterator = pending.iterator(); iterator.hasNext(); )
        {
            var arrival = iterator.next();
            for (int attempt = 0; attempt < SPOT_TRIES; attempt++)
            {
                var spot = spots.get(level.getRandom().nextInt(spots.size()));
                var pos = origin.offset(spot[0], spot[1], spot[2]);
                if (!level.isPositionEntityTicking(pos) || DungeonReinforcements.isWatched(level, players, pos) || !DungeonMobSpawner.canStand(level, pos, arrival.mob()))
                    continue;
                var mob = DungeonMobSpawner.summon(level, arrival.mob(), arrival.elite(), pos);
                if (mob != null)
                {
                    var range = mob.getAttribute(Attributes.FOLLOW_RANGE);
                    if (range != null && range.getBaseValue() < TrawlBalance.WAVE_FOLLOW_RANGE)
                        range.setBaseValue(TrawlBalance.WAVE_FOLLOW_RANGE);
                    breakers.add(mob.getUUID());
                    mob.setTarget(this);
                }
                iterator.remove();
                break;
            }
        }
        for (var iterator = visitors.iterator(); iterator.hasNext(); )
        {
            var arrival = iterator.next();
            for (int attempt = 0; attempt < SPOT_TRIES; attempt++)
            {
                var spot = spots.get(level.getRandom().nextInt(spots.size()));
                var pos = origin.offset(spot[0], spot[1], spot[2]);
                if (!level.isPositionEntityTicking(pos) || DungeonReinforcements.isWatched(level, players, pos) || !Visitations.canStand(level, pos, arrival.visitor()))
                    continue;
                var mob = Visitations.summon(level, arrival, pos, address.difficulty(), this);
                if (mob != null)
                {
                    var range = mob.getAttribute(Attributes.FOLLOW_RANGE);
                    if (range != null && range.getBaseValue() < TrawlBalance.WAVE_FOLLOW_RANGE)
                        range.setBaseValue(TrawlBalance.WAVE_FOLLOW_RANGE);
                    breakers.add(mob.getUUID());
                    mob.setTarget(this);
                    if (arrival.visitor().head)
                        visitHead = mob.getUUID();
                }
                iterator.remove();
                break;
            }
        }
    }

    /**
     * Its visitation's head was slain by those who fought it: the haul's harvest will give more, and whatever it swallowed comes back.
     */
    public void headSlain(ServerLevel level)
    {
        visitHead = null;
        visited = true;
        retch(level);
        // Slain after the anchor locked, the haul already on its way still swells
        var address = address();
        if (isLocked() && address != null)
            TrawlHauls.get(level.getServer()).visit(address);
    }

    /** Its visitation's head went without being slain, as by falling out of the bubble: whatever it swallowed comes back all the same. */
    public void headGone(ServerLevel level)
    {
        visitHead = null;
        headMissing = 0;
        retch(level);
    }

    private void retch(ServerLevel level)
    {
        int eaten = defence.eaten();
        if (defence.retch())
        {
            syncDefence();
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.DRIPSTONE_BLOCK_PLACE, getSoundSource(), 1.2F, 0.6F);
            for (int rib = 0; rib < AnchorDefence.RIBS; rib++)
            {
                if ((eaten & 1 << rib) != 0)
                    crack(level, rib);
            }
        }
    }

    /**
     * Turns back to the anchor the mobs sent at it, unless a player has just hurt them: a defender can draw one off for a while by striking it. What they
     * are walled out by they batter down, see {@link BatterGoal}.
     */
    private void steer(ServerLevel level)
    {
        if (visitHead != null)
        {
            if (level.getEntity(visitHead) instanceof Mob head && head.isAlive())
                headMissing = 0;
            else if (++headMissing >= HEAD_LOST_STEERS)
                headGone(level);
        }
        for (var iterator = breakers.iterator(); iterator.hasNext(); )
        {
            if (!(level.getEntity(iterator.next()) instanceof Mob mob) || !mob.isAlive())
            {
                iterator.remove();
                continue;
            }
            BatterGoal.attach(mob, this);
            boolean distracted = mob.getLastHurtByMob() instanceof Player && mob.tickCount - mob.getLastHurtByMobTimestamp() < TrawlBalance.DISTRACTION_TICKS;
            if (mob.getTarget() != this && !distracted)
                mob.setTarget(this);
        }
    }

    /** Slides off the mobs that come down on the ribs' arch, where they would stand for good: over the anchor, but out of reach of it. */
    private void shed(ServerLevel level)
    {
        if (!isShielded())
            return;
        var box = getBoundingBox();
        var arch = new AABB(box.minX, box.maxY - 0.1, box.minZ, box.maxX, box.maxY + 0.2, box.maxZ);
        for (var mob : level.getEntitiesOfClass(Mob.class, arch, mob -> mob != this && mob.onGround() && mob.getY() >= box.maxY - 0.1))
        {
            var out = new Vec3(mob.getX() - getX(), 0, mob.getZ() - getZ());
            // One right over the middle goes whichever way its number says, so a pile of them parts
            if (out.lengthSqr() < 1.0E-2)
                out = new Vec3(Math.cos(mob.getId()), 0, Math.sin(mob.getId()));
            out = out.normalize().scale(SHED_SPEED);
            mob.setDeltaMovement(out.x, mob.getDeltaMovement().y, out.z);
        }
    }

    private void syncGrapple(int age)
    {
        int synced = entityData.get(DATA_GRAPPLE);
        int shown = Math.max(-1, age);
        if (shown != synced && (tickCount % GRAPPLE_SYNC_TICKS == 0 || (synced < 0) != (shown < 0)))
            entityData.set(DATA_GRAPPLE, shown);
    }

    /**
     * Calls the trawler's grapple down: the ribs stand whole for it to close on, and the braid it comes on runs up out of the bubble.
     */
    private void startHaul(ServerLevel level, DungeonAddress address)
    {
        defence = new AnchorDefence();
        syncDefence();
        entityData.set(DATA_LINE, (float) (TrawlHauls.shaftTop(address) + 1 - getY() + LINE_PAST_TOP));
        var trawler = anchor == null ? GlobalPos.of(Level.OVERWORLD, BlockPos.ZERO) : anchor.trawler();
        TrawlHauls.get(level.getServer()).start(level.getServer(), address, blockPosition(), trawler, visited);
    }

    private void lock(ServerLevel level)
    {
        entityData.set(DATA_LOCKED, true);
        pending.clear();
        visitors.clear();
        bossEvent.setProgress(1);
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.BEACON_POWER_SELECT, getSoundSource(), 1.5F, 0.5F);
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.CHAIN_PLACE, getSoundSource(), 1.5F, 0.4F);
        tell(level, "voidheart.trawl_anchor.locked");
        var address = address();
        if (address != null && !ArmillaryConnections.get(level.getServer()).isSevered(address))
            startHaul(level, address);
    }

    private void syncDefence()
    {
        entityData.set(DATA_RIBS, defence.ribs() | defence.eaten() << AnchorDefence.RIBS);
        entityData.set(DATA_ANCHOR_HITS, defence.anchorHits());
    }

    /**
     * Only the blows of hostile mobs count, one hit each whatever their strength, and never two within {@link TrawlBalance#HIT_INTERVAL_TICKS}.
     */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage)
    {
        if (isLocked() || !(source.getEntity() instanceof Enemy) || tickCount - lastHitTick < TrawlBalance.HIT_INTERVAL_TICKS)
            return false;
        var from = source.getEntity().position();
        int rib = strike(level, from.x - getX(), from.z - getZ());
        // Only this anchor's own head swallows, since only its fall is told to this anchor and brings the ribs back
        if (rib >= 0 && source.getEntity() instanceof Glutton glutton && glutton.isAlive() && getUUID().equals(glutton.getAttached(Visitations.ANCHOR)))
        {
            defence.eat(rib);
            syncDefence();
            glutton.gorge(level, this);
        }
        return true;
    }

    /**
     * A blow from that side, as a mob's would land.
     *
     * @return the rib it broke, or -1 when it struck the anchor itself
     */
    public int strike(ServerLevel level, double dx, double dz)
    {
        lastHitTick = tickCount;
        int rib = defence.ribFor(dx, dz);
        var outcome = defence.hit(dx, dz);
        syncDefence();
        if (rib >= 0)
            crack(level, rib);
        switch (outcome)
        {
            case ABSORBED -> level.playSound(null, getX(), getY(), getZ(), SoundEvents.DEEPSLATE_BREAK, getSoundSource(), 1.4F, 0.7F);
            case RIBS_DOWN ->
            {
                level.playSound(null, getX(), getY(), getZ(), SoundEvents.DEEPSLATE_BREAK, getSoundSource(), 1.6F, 0.5F);
                level.playSound(null, getX(), getY(), getZ(), SoundEvents.CHAIN_BREAK, getSoundSource(), 1.2F, 0.6F);
            }
            case ANCHOR_HIT -> level.playSound(null, getX(), getY(), getZ(), SoundEvents.ANVIL_LAND, getSoundSource(), 0.8F, 1.4F);
            case ANCHOR_BROKEN -> shatter(level, "voidheart.trawl_anchor.lost");
        }
        return rib;
    }

    /** The rib falls apart into flakes of its stone along its arch. */
    private void crack(ServerLevel level, int rib)
    {
        double angle = AnchorDefence.angleOf(rib);
        var stone = new BlockParticleOption(ParticleTypes.BLOCK, VoidHeartBlocks.VOIDSTONE_POLISHED.defaultBlockState());
        for (int flake = 0; flake < FLAKES; flake++)
        {
            float along = flake / (float) (FLAKES - 1);
            double reach = RIB_RADIUS * Math.cos(along * Math.PI / 2);
            double height = RIB_HEIGHT * Math.sin(along * Math.PI / 2);
            level.sendParticles(stone, getX() + Math.cos(angle) * reach, getY() + height, getZ() + Math.sin(angle) * reach, 3, 0.08, 0.08, 0.08, 0.05);
        }
    }

    private void shatter(ServerLevel level, String why)
    {
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.ANVIL_DESTROY, getSoundSource(), 1.2F, 0.5F);
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.BEACON_DEACTIVATE, getSoundSource(), 1.5F, 0.6F);
        level.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 0.7, getZ(), 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, getX(), getY() + 0.7, getZ(), 40, 0.3, 0.5, 0.3, 0.4);
        tell(level, why);
        discard();
    }

    private void tell(ServerLevel level, String key)
    {
        for (var player : level.players())
        {
            if (player.distanceToSqr(this) < MESSAGE_RANGE * MESSAGE_RANGE)
                player.sendOverlayMessage(Component.translatable(key));
        }
    }

    /** However it goes, broken, torn with its bubble or put away by a command, the connection decays again, unless a haul has it. Unloading keeps its hold. */
    @Override
    public void remove(RemovalReason reason)
    {
        if (reason.shouldDestroy() && level() instanceof ServerLevel level)
        {
            var address = address();
            if (address != null)
                ArmillaryConnections.get(level.getServer()).release(address);
        }
        super.remove(reason);
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player)
    {
        super.startSeenByPlayer(player);
        bossEvent.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player)
    {
        super.stopSeenByPlayer(player);
        bossEvent.removePlayer(player);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output)
    {
        super.addAdditionalSaveData(output);
        if (anchor != null)
            output.store("Anchor", AnchorCharge.CODEC, anchor);
        output.putInt("Charge", charge());
        output.putInt("Total", totalCharge());
        output.putInt("Rings", rings());
        output.putFloat("Roof", roof());
        output.putBoolean("Locked", isLocked());
        output.putFloat("Line", lineTop());
        output.putInt("Ribs", defence.ribs());
        output.putInt("AnchorHits", defence.anchorHits());
        output.putInt("Lull", defence.lull());
        output.putInt("Eaten", defence.eaten());
        output.putInt("Waves", wavesSent);
        output.store("Breakers", UUIDUtil.CODEC.listOf(), breakers);
        output.store("Pending", ARRIVAL_CODEC.listOf(), pending);
        output.store("Visitors", VISITOR_CODEC.listOf(), visitors);
        if (visitHead != null)
            output.store("VisitHead", UUIDUtil.CODEC, visitHead);
        output.putBoolean("Visited", visited);
        output.putInt("VisitedAt", visitedAt);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input)
    {
        super.readAdditionalSaveData(input);
        anchor = input.read("Anchor", AnchorCharge.CODEC).orElse(null);
        entityData.set(DATA_TOTAL, Math.max(1, input.getIntOr("Total", TrawlBalance.setChargeTicks(1))));
        setCharge(input.getIntOr("Charge", 0));
        entityData.set(DATA_RINGS, input.getIntOr("Rings", anchor == null ? 0 : anchor.depth()));
        entityData.set(DATA_ROOF, input.getFloatOr("Roof", 4F));
        entityData.set(DATA_LOCKED, input.getBooleanOr("Locked", false));
        entityData.set(DATA_LINE, input.getFloatOr("Line", (float) MAX_ROOF));
        defence = new AnchorDefence(input.getIntOr("Ribs", AnchorDefence.ALL_RIBS), Math.max(1, input.getIntOr("AnchorHits", TrawlBalance.ANCHOR_HITS)),
                input.getIntOr("Lull", 0), input.getIntOr("Eaten", 0));
        syncDefence();
        wavesSent = input.getIntOr("Waves", 0);
        breakers.clear();
        breakers.addAll(input.read("Breakers", UUIDUtil.CODEC.listOf()).orElse(List.of()));
        pending.clear();
        pending.addAll(input.read("Pending", ARRIVAL_CODEC.listOf()).orElse(List.of()));
        visitors.clear();
        visitors.addAll(input.read("Visitors", VISITOR_CODEC.listOf()).orElse(List.of()));
        visitHead = input.read("VisitHead", UUIDUtil.CODEC).orElse(null);
        visited = input.getBooleanOr("Visited", false);
        visitedAt = input.getIntOr("VisitedAt", -1);
    }

    @Override
    public void knockback(double power, double xd, double zd, DamageSource source, float damage, boolean comesFromEffect)
    {
    }

    @Override
    public boolean isPickable()
    {
        return false;
    }

    @Override
    public boolean isPushable()
    {
        return false;
    }

    /** Its standing ribs are a cage: those come to break it stop at them and strike, and no one walks in. */
    @Override
    public boolean canBeCollidedWith(@Nullable Entity entity)
    {
        return isAlive() && isShielded();
    }

    @Override
    protected void pushEntities()
    {
    }

    @Override
    public void travel(Vec3 input)
    {
    }

    @Override
    public boolean isAffectedByPotions()
    {
        return false;
    }

    @Override
    public boolean canBeLeashed()
    {
        return false;
    }

    @Override
    public void checkDespawn()
    {
    }

    @Override
    public boolean removeWhenFarAway(double distSqr)
    {
        return false;
    }

    @Override
    public boolean canUsePortal(boolean ignorePassenger)
    {
        return false;
    }

    @Override
    public boolean shouldDropExperience()
    {
        return false;
    }

    @Override
    public @Nullable SoundEvent getAmbientSound()
    {
        return null;
    }
}
