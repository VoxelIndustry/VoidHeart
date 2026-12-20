package net.voxelindustry.voidheart.common.content.trawler.visitation;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntityType;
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
import net.voxelindustry.voidheart.common.content.mob.VoidMonster;
import net.voxelindustry.voidheart.common.content.trawler.TrawlAnchorEntity;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds.MobSounds;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * The dark's visitation's head: a tall shape of the dark between stars holding a black rod. It never strikes the anchor. It goes for the anchor's
 * defenders and shows them to their seats, see {@link UsherSeating}: it lifts its rod at the defender nearest the anchor and a ring of dark closes at their
 * feet; unless they step out of it or someone strikes it first, they are seated in a column of dark, out of the fight, and the anchor counts them gone.
 * A blow on it frees everyone it seated. Whoever comes within its rod's reach is struck with it.
 */
public class Usher extends VoidMonster implements PartyBoss
{
    public static final float WIDTH  = 0.7F;
    public static final float HEIGHT = 2.9F;

    public static final int HEALTH    = 150;
    public static final float DAMAGE  = 9;
    private static final double ARMOR = 4;
    private static final double SPEED = 0.24;
    private static final double FOLLOW = 40;
    private static final int EXPERIENCE = 40;

    private static final int REPATH_TICKS = 10;
    private static final double WALK_SPEED = 1.0;
    /** How far off an offer holds before the defender is taken to have left it, past its reach. */
    private static final double OFFER_LOST = UsherSeating.REACH + 6;
    /** Ticks a seated player is kept untouchable past each of its own, so nothing slips in between. */
    private static final int UNTOUCHABLE_TICKS = 2;

    public static final byte EVENT_STRIKE  = 79;
    public static final byte EVENT_SEAT    = 80;
    public static final byte EVENT_REFUSED = 81;
    public static final byte EVENT_FREE    = 82;

    private static final EntityDataAccessor<Integer> DATA_OFFERED = SynchedEntityData.defineId(Usher.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Vector3fc> DATA_OFFER_AT = SynchedEntityData.defineId(Usher.class, EntityDataSerializers.VECTOR3);

    private final FightParty fightParty = new FightParty();
    /** The players it seated, whose seats it keeps until they run out or it frees them. */
    private final List<UUID> seated = new ArrayList<>();
    private @Nullable UUID offeredTo;
    private int offerTicks;
    private int offerCooldown = UsherSeating.FIRST;
    private int rodCooldown;
    private int repath;
    private int depth = 1;

    /** Client only: ticks since it offered the seat it is offering now, or -1 with none. */
    public int offerAge = -1;
    /** Client only: ticks since its rod last struck, or -1. */
    public int strikeAge = -1;
    /** Client only: ticks since it last seated someone, or -1. */
    public int seatAge = -1;
    /** Client only: ticks since an offer was last refused, or -1. */
    public int refusedAge = -1;
    /** Client only: ticks since it last freed those it seated, or -1. */
    public int freeAge = -1;

    public Usher(EntityType<? extends Usher> type, Level level)
    {
        super(type, level);
        xpReward = EXPERIENCE;
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return attributes(HEALTH, DAMAGE, SPEED)
                .add(Attributes.ARMOR, ARMOR)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.6)
                .add(Attributes.FOLLOW_RANGE, FOLLOW);
    }

    @Override
    protected MobSounds sounds()
    {
        return VoidHeartSounds.USHER;
    }

    @Override
    protected void registerGoals()
    {
        addIdleGoals(6);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_OFFERED, -1);
        builder.define(DATA_OFFER_AT, new Vector3f());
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

    /** Sets the depth it came at, which lengthens its seats. */
    public void setDepth(int depth)
    {
        this.depth = depth;
    }

    /** @return the entity id of the player it is offering a seat now, or -1 */
    public int offeredId()
    {
        return entityData.get(DATA_OFFERED);
    }

    /** @return where the ring of the seat it offers now closes, at the floor */
    public Vector3fc offerAt()
    {
        return entityData.get(DATA_OFFER_AT);
    }

    /** @return the players it seated whose seats still hold */
    public List<Player> seatedPlayers()
    {
        var players = new ArrayList<Player>();
        for (var player : level().players())
        {
            var seat = UsherSeats.seatOf(player);
            if (seat != null && seat.usher() == getId())
                players.add(player);
        }
        return players;
    }

    /** The anchor it was sent at, while it stands in this level. */
    private @Nullable TrawlAnchorEntity anchor(ServerLevel level)
    {
        var id = getAttached(Visitations.ANCHOR);
        return id != null && level.getEntity(id) instanceof TrawlAnchorEntity anchor && anchor.isAlive() ? anchor : null;
    }

    @Override
    protected void customServerAiStep(ServerLevel level)
    {
        super.customServerAiStep(level);
        FightParties.tick(this);
        if (rodCooldown > 0)
            rodCooldown--;
        tickSeated(level);
        var anchor = anchor(level);
        tickOffer(level, anchor);
        approach(defender(level, anchor, false), anchor);
        strike(level);
    }

    /**
     * The defender standing nearest the anchor, or nearest it with no anchor, that it could still seat. A rider is passed over, since nothing holds their
     * mount still.
     *
     * @param offering whether only those it could offer a seat now count, within its reach and in sight; otherwise any it could walk to
     */
    private @Nullable Player defender(ServerLevel level, @Nullable TrawlAnchorEntity anchor, boolean offering)
    {
        var from = anchor != null ? anchor.position() : position();
        return level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(offering ? UsherSeating.REACH : FOLLOW), EntitySelector.NO_CREATIVE_OR_SPECTATOR.and(
                        player -> player.isAlive() && !player.isPassenger() && !UsherSeats.isSeated(player)
                                  && (!offering || distanceTo(player) <= UsherSeating.REACH && hasLineOfSight(player))))
                .stream()
                .min(Comparator.comparingDouble(player -> player.distanceToSqr(from)))
                .orElse(null);
    }

    /** Keeps the seats it gave: whoever is seated stays out of reach until their seat runs out. */
    private void tickSeated(ServerLevel level)
    {
        for (var iterator = seated.iterator(); iterator.hasNext(); )
        {
            var player = level.getPlayerByUUID(iterator.next());
            if (player == null || !UsherSeats.seatedBy(player, this))
            {
                iterator.remove();
                continue;
            }
            if (UsherSeats.seatOf(player) == null)
            {
                iterator.remove();
                rise(level, player);
                continue;
            }
            player.setInvulnerableTime(Math.max(player.getInvulnerableTime(), UNTOUCHABLE_TICKS));
        }
    }

    /** Offers a seat when it may, and follows the one it offers: refused if they step out of the ring, taken once it has closed. */
    private void tickOffer(ServerLevel level, @Nullable TrawlAnchorEntity anchor)
    {
        if (offeredTo == null)
        {
            if (--offerCooldown > 0)
                return;
            var defender = defender(level, anchor, true);
            if (defender != null)
                offer(level, defender);
            else
                offerCooldown = REPATH_TICKS;
            return;
        }

        var player = level.getPlayerByUUID(offeredTo);
        if (player == null || !player.isAlive() || player.isCreative() || player.isSpectator() || UsherSeats.isSeated(player) || distanceTo(player) > OFFER_LOST)
        {
            endOffer(UsherSeating.cooldownAfter(false));
            return;
        }
        getLookControl().setLookAt(player, 30, 30);
        var at = offerAt();
        if (UsherSeating.escaped(player.getX() - at.x(), player.getZ() - at.z()))
        {
            refuse(level);
            return;
        }
        if (++offerTicks >= UsherSeating.WINDUP)
            seat(level, player);
    }

    private void offer(ServerLevel level, Player player)
    {
        offeredTo = player.getUUID();
        offerTicks = 0;
        entityData.set(DATA_OFFER_AT, new Vector3f((float) player.getX(), (float) player.getY(), (float) player.getZ()));
        entityData.set(DATA_OFFERED, player.getId());
        getNavigation().stop();
        level.playSound(null, player.getX(), player.getY(), player.getZ(), VoidHeartSounds.USHER_OFFER, SoundSource.HOSTILE, 1.4F, 0.9F + random.nextFloat() * 0.1F);
    }

    private void endOffer(int cooldown)
    {
        offeredTo = null;
        offerTicks = 0;
        offerCooldown = cooldown;
        entityData.set(DATA_OFFERED, -1);
    }

    /** The defender stepped out of the ring or it was struck first: the seat goes untaken. */
    private void refuse(ServerLevel level)
    {
        var at = offerAt();
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, at.x(), at.y() + 0.2, at.z(), 24, 0.6, 0.1, 0.6, 0.05);
        level.playSound(null, at.x(), at.y(), at.z(), VoidHeartSounds.USHER_REFUSED, SoundSource.HOSTILE, 1.2F, 0.9F + random.nextFloat() * 0.2F);
        level.broadcastEntityEvent(this, EVENT_REFUSED);
        endOffer(UsherSeating.cooldownAfter(false));
    }

    /** Seats them: held in its column of dark until the seat runs out, nothing reaching them and they reaching nothing. */
    public void seat(ServerLevel level, Player player)
    {
        UsherSeats.seat(player, this, UsherSeating.seatTicks(depth));
        player.setDeltaMovement(Vec3.ZERO);
        player.setInvulnerableTime(Math.max(player.getInvulnerableTime(), UNTOUCHABLE_TICKS));
        if (!seated.contains(player.getUUID()))
            seated.add(player.getUUID());
        level.playSound(null, player.getX(), player.getY(), player.getZ(), VoidHeartSounds.USHER_SEAT, SoundSource.HOSTILE, 1.4F, 0.9F + random.nextFloat() * 0.1F);
        level.broadcastEntityEvent(this, EVENT_SEAT);
        endOffer(UsherSeating.cooldownAfter(true));
    }

    /** Frees everyone it seated. */
    public void freeAll(ServerLevel level)
    {
        if (seated.isEmpty())
            return;
        for (var id : List.copyOf(seated))
        {
            var player = level.getPlayerByUUID(id);
            if (player != null && UsherSeats.seatedBy(player, this))
                rise(level, player);
        }
        seated.clear();
        level.broadcastEntityEvent(this, EVENT_FREE);
    }

    private void rise(ServerLevel level, Player player)
    {
        UsherSeats.release(player, this);
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, player.getX(), player.getY() + 1, player.getZ(), 30, 0.3, 0.8, 0.3, 0.05);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), VoidHeartSounds.USHER_FREE, SoundSource.HOSTILE, 1.2F, 1);
    }

    /** Walks within a few blocks of the defender it means to seat, or back near the anchor with none, and stands while it offers. */
    private void approach(@Nullable Player defender, @Nullable TrawlAnchorEntity anchor)
    {
        if (defender != null)
            getLookControl().setLookAt(defender, 30, 30);
        if (offeredTo != null || --repath > 0)
            return;
        repath = REPATH_TICKS;
        if (defender == null)
        {
            if (anchor != null && distanceTo(anchor) > UsherSeating.KEEP_MAX)
                getNavigation().moveTo(anchor, WALK_SPEED);
            return;
        }
        if (distanceTo(defender) > UsherSeating.KEEP_MAX || !hasLineOfSight(defender))
            getNavigation().moveTo(defender, WALK_SPEED);
        else if (distanceTo(defender) >= UsherSeating.KEEP_MIN)
            getNavigation().stop();
    }

    /** Strikes with its rod whoever stands within its reach. */
    private void strike(ServerLevel level)
    {
        if (rodCooldown > 0)
            return;
        var near = level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(UsherSeating.ROD_REACH), EntitySelector.NO_CREATIVE_OR_SPECTATOR.and(
                player -> player.isAlive() && !UsherSeats.isSeated(player) && distanceToSqr(player) <= UsherSeating.ROD_REACH * UsherSeating.ROD_REACH
                          && hasLineOfSight(player)));
        if (near.isEmpty())
            return;
        var player = near.stream().min(Comparator.comparingDouble(this::distanceToSqr)).get();
        getLookControl().setLookAt(player, 30, 30);
        swingForAttack(InteractionHand.MAIN_HAND);
        level.broadcastEntityEvent(this, EVENT_STRIKE);
        playSound(VoidHeartSounds.USHER_STRIKE, 1.2F, 0.9F + random.nextFloat() * 0.2F);
        doHurtTarget(level, player);
        rodCooldown = UsherSeating.ROD_COOLDOWN;
    }

    /** A blow refuses the seat it offers and frees everyone it seated. */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage)
    {
        boolean hurt = super.hurtServer(level, source, damage);
        if (!hurt || source.getEntity() == null)
            return hurt;
        if (offeredTo != null)
            refuse(level);
        freeAll(level);
        return hurt;
    }

    /** Slain or lost, everyone it seated rises. */
    @Override
    public void die(DamageSource source)
    {
        if (level() instanceof ServerLevel level && !isRemoved())
            freeAll(level);
        super.die(source);
    }

    @Override
    public void remove(RemovalReason reason)
    {
        if (level() instanceof ServerLevel level)
            freeAll(level);
        super.remove(reason);
    }

    @Override
    public void handleEntityEvent(byte event)
    {
        switch (event)
        {
            case EVENT_STRIKE -> strikeAge = 0;
            case EVENT_SEAT -> seatAge = 0;
            case EVENT_REFUSED -> refusedAge = 0;
            case EVENT_FREE -> freeAge = 0;
            default -> super.handleEntityEvent(event);
        }
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor)
    {
        super.onSyncedDataUpdated(accessor);
        if (DATA_OFFERED.equals(accessor))
            offerAge = offeredId() >= 0 ? 0 : -1;
    }

    @Override
    public void tick()
    {
        super.tick();
        if (!level().isClientSide())
            return;
        if (offerAge >= 0)
            offerAge++;
        if (strikeAge >= 0 && ++strikeAge > 20)
            strikeAge = -1;
        if (seatAge >= 0 && ++seatAge > 20)
            seatAge = -1;
        if (refusedAge >= 0 && ++refusedAge > 20)
            refusedAge = -1;
        if (freeAge >= 0 && ++freeAge > 20)
            freeAge = -1;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output)
    {
        super.addAdditionalSaveData(output);
        output.putInt("Depth", depth);
        output.putInt("OfferCooldown", offerCooldown);
        output.store("Party", FightParty.CODEC, fightParty);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input)
    {
        super.readAdditionalSaveData(input);
        depth = input.getIntOr("Depth", 1);
        offerCooldown = input.getIntOr("OfferCooldown", UsherSeating.FIRST);
        input.read("Party", FightParty.CODEC).ifPresent(fightParty::copyFrom);
    }
}
