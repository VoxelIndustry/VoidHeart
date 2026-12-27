package net.voxelindustry.voidheart.common.content.scorpion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.advancement.Milestone;
import net.voxelindustry.voidheart.common.content.armor.ArmorWear;
import net.voxelindustry.voidheart.common.content.covenant.Allies;
import net.voxelindustry.voidheart.common.content.mob.VoidFireBeam;
import net.voxelindustry.voidheart.common.content.palatine.keeper.HandmaidenHold;
import net.voxelindustry.voidheart.common.content.palatine.keeper.PalatineKeeper;
import net.voxelindustry.voidheart.common.content.palatine.keeper.StolenLift;
import net.voxelindustry.voidheart.common.energy.storage.RubrumCellItem;
import net.voxelindustry.voidheart.common.energy.storage.RubrumContent;
import net.voxelindustry.voidheart.common.world.palatine.PalatineAbyss;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.world.palatine.VoidPalatine;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;
import static net.voxelindustry.voidheart.common.content.scorpion.ScorpionBalance.*;

/**
 * The Kernacian Scorpion, a walking machine for two. The first aboard drives, their client moving it as any mount's does: it runs while they sprint, walks
 * up walls it is driven into and leaps when they jump. One charge pays for all of it and for every blow it and its riders take; out of it, it kneels and
 * lets them off. Its box never turns: {@link ScorpionFrame} has how its body lies, and {@link ScorpionGait} where its feet are.
 */
public class KernacianScorpion extends LivingEntity
{
    private static final EntityDataAccessor<Integer> DATA_CHARGE  = SynchedEntityData.defineId(KernacianScorpion.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Byte>    DATA_WALL    = SynchedEntityData.defineId(KernacianScorpion.class, EntityDataSerializers.BYTE);
    /** Where the tail strikes or its lance ends, from its position, sent before {@link #DATA_TAIL} so that both are known together. */
    private static final EntityDataAccessor<Vector3fc> DATA_TAIL_AT = SynchedEntityData.defineId(KernacianScorpion.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Byte>      DATA_TAIL    = SynchedEntityData.defineId(KernacianScorpion.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Boolean>   DATA_GUARD   = SynchedEntityData.defineId(KernacianScorpion.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean>   DATA_PLANTED = SynchedEntityData.defineId(KernacianScorpion.class, EntityDataSerializers.BOOLEAN);
    /** The keeper's limb its pincers hold, -1 when they hold none. */
    private static final EntityDataAccessor<Integer> DATA_GRIP    = SynchedEntityData.defineId(KernacianScorpion.class, EntityDataSerializers.INT);
    /** How far it is folded, 0 standing and 1 all folded up. */
    private static final EntityDataAccessor<Float>   DATA_FOLD    = SynchedEntityData.defineId(KernacianScorpion.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> DATA_LEAPING = SynchedEntityData.defineId(KernacianScorpion.class, EntityDataSerializers.BOOLEAN);

    /** The entity event of its right pincer striking, the left one's being the next. */
    static final byte PINCER_EVENT = 100;
    private static final float GUARD_RATE = 0.25F;

    /** What its tail is doing. */
    public enum Tail
    {
        REST, COCK, STRIKE, CHARGE, POUR
    }

    /** How far past its side it feels for a wall, and how far in from its box's edges. */
    private static final double FEEL = 0.2, FEEL_IN = 0.3;
    /** What it is driven at must stand higher than this over its feet to be climbed rather than stepped on. */
    private static final double WALL_FROM = 1.3, WALL_TO = 2.2;
    /** How squarely it must face a wall to go up it, so that brushing one along a passage doesn't. */
    private static final double SQUARE = 0.85;
    /** What holds it to a wall, and what takes it over the top of one. */
    private static final double PRESS = 0.08, OVER_TOP = 0.3, OVER_TOP_UP = 0.14;
    /** How far over and under its place a foot looks for something to stand on. */
    private static final double FOOT_OVER = 1.3, FOOT_UNDER = 1.6;
    /** Further than this in a tick it was moved, not driven. */
    private static final double DRIVEN_MOST = 3;
    private static final int    CHARGE_SYNC = 10;
    /** How often it looks whether it is still the one its owner has, and may be ridden where it is. */
    private static final int    LOOKS_EVERY = 10;
    /** How near somebody must be for what comes out of it to go to their hands. */
    private static final double HANDS_NEAR = 8;
    private static final float  SWAY = 0.12F, SWAY_MOST = 35;

    private final ScorpionCharge charge = new ScorpionCharge(CAPACITY);
    private final ScorpionFrame  frame  = new ScorpionFrame();
    private final ScorpionGait   gait   = new ScorpionGait();
    private final ScorpionWeapons weapons = new ScorpionWeapons(this);
    private @Nullable Direction  wall;
    private Tail    tailWas = Tail.REST;
    private int     tailTicks, stingRest, lanceRest, plant;
    private Vec3    tailAt = Vec3.ZERO, tailAtBefore = Vec3.ZERO;
    private ScorpionTail.Pose tailPose = ScorpionTail.REST, tailPoseBefore = ScorpionTail.REST;
    private int     guardTicks = -1;
    private float   raised, raisedBefore;
    private final int[] strikes = { ScorpionPincers.STRIKE_TICKS, ScorpionPincers.STRIKE_TICKS };
    private float   lift, liftBefore;
    private int     pounceRest, aloft;
    private boolean stoodBefore;
    private Vec3    lastAt = Vec3.ZERO;
    private boolean lastKnown;
    private float   tailSway, tailSwayBefore;
    private float   fold, foldBefore;
    private boolean folding;
    private @Nullable UUID owner, folder, feeder;
    /** The rubrum cell set in it to fill it by hand. */
    private ItemStack cell = ItemStack.EMPTY;

    public KernacianScorpion(EntityType<? extends KernacianScorpion> type, Level level)
    {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return LivingEntity.createLivingAttributes()
                .add(Attributes.MAX_HEALTH, 40)
                .add(Attributes.MOVEMENT_SPEED, WALK)
                .add(Attributes.STEP_HEIGHT, STEP)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_CHARGE, CAPACITY);
        builder.define(DATA_WALL, (byte) 0);
        builder.define(DATA_LEAPING, false);
        builder.define(DATA_FOLD, 0F);
        builder.define(DATA_GRIP, -1);
        builder.define(DATA_TAIL_AT, new Vector3f());
        builder.define(DATA_TAIL, (byte) 0);
        builder.define(DATA_GUARD, false);
        builder.define(DATA_PLANTED, false);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key)
    {
        super.onSyncedDataUpdated(key);
        // Whoever drives it knows better than what the server heard from them a while ago
        if (DATA_WALL.equals(key) && level().isClientSide() && !isLocalInstanceAuthoritative())
            wall = ScorpionPayloads.unpack(entityData.get(DATA_WALL));
        if (DATA_TAIL_AT.equals(key) && level().isClientSide())
            tailAt = position().add(new Vec3(entityData.get(DATA_TAIL_AT)));
        if (DATA_TAIL.equals(key) && level().isClientSide())
            tailTurned();
    }

    // Charge ----------------------------------------------------------------------------------------------------------

    /** How full it is, 0 to 1. */
    public float charged()
    {
        return (float) charge() / CAPACITY;
    }

    public int charge()
    {
        return level().isClientSide() ? entityData.get(DATA_CHARGE) : charge.get();
    }

    public void setCharge(int amount)
    {
        charge.set(amount);
        syncCharge();
    }

    /** Takes this much in, as far as it has room. */
    int fill(long amount)
    {
        return charge.fill(amount);
    }

    private void syncCharge()
    {
        entityData.set(DATA_CHARGE, charge.get());
        if (charge.empty() && isVehicle())
        {
            level().playSound(null, getX(), getY(), getZ(), VoidHeartSounds.SCORPION_DARK, getSoundSource(), 1, 1);
            ejectPassengers();
        }
    }

    /** Whether it takes this for a rider: what somebody or something deals, but not hunger, the void or a command. */
    boolean shield(DamageSource source, float amount)
    {
        if (charge.empty() || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY))
            return false;
        if (source.getEntity() == null && source.getDirectEntity() == null && !source.is(DamageTypeTags.IS_EXPLOSION) && !source.is(DamageTypeTags.IS_FALL))
            return false;
        struck(source, amount);
        return true;
    }

    private void struck(DamageSource source, float amount)
    {
        var by = source.getEntity();
        if (by != null && hasPassenger(by) || !(level() instanceof ServerLevel level))
            return;
        var from = source.getSourcePosition();
        boolean turned = from != null && ScorpionPincers.turns(guardTicks, frame.way(new Vec3(0, 0, 1), 1), from.subtract(position()));
        if (charge.struck(level.getGameTime(), by == null ? -1 : by.getId(), amount, turned) <= 0)
            return;
        if (turned)
        {
            var at = place(ScorpionPincers.strikesAt(0).multiply(0, 1.5, 0.8));
            level.playSound(null, at.x, at.y, at.z, VoidHeartSounds.SCORPION_PARRY, getSoundSource(), 1.2F, 1);
            level.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 16, 0.6, 0.4, 0.6, 0.3);
            if (by instanceof PalatineKeeper keeper)
                keeper.parried();
            syncCharge();
            return;
        }
        level.broadcastDamageEvent(this, source);
        level.playSound(null, getX(), getY(), getZ(), VoidHeartSounds.SCORPION_HURT, getSoundSource(), 1, 0.95F + random.nextFloat() * 0.15F);
        syncCharge();
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage)
    {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY))
            return super.hurtServer(level, source, damage);
        // Nothing breaks it: with its charge gone there is nothing more to take
        if (charge.empty() || source.getEntity() == null && source.getDirectEntity() == null && !source.is(DamageTypeTags.IS_EXPLOSION))
            return false;
        struck(source, damage);
        return true;
    }

    @Override
    public boolean causeFallDamage(double fallDistance, float damageModifier, DamageSource source)
    {
        if (!level().isClientSide() && fallDistance > FREE_FALL)
        {
            charge.fell(fallDistance);
            syncCharge();
        }
        return false;
    }

    // Weapons ---------------------------------------------------------------------------------------------------------

    /** Whose the tail is: the gunner's, or a lone driver's while it stands planted. */
    public @Nullable Player tailHolder()
    {
        if (charge() <= 0)
            return null;
        if (getPassengers().size() > 1)
            return getPassengers().get(1) instanceof Player gunner ? gunner : null;
        return plant >= PLANT_TICKS && getFirstPassenger() instanceof Player driver ? driver : null;
    }

    /** Whether it is planted, or on its way to it or up from it, and so stands where it is. */
    public boolean planting()
    {
        return plant > 0 || entityData.get(DATA_PLANTED);
    }

    public boolean planted()
    {
        return entityData.get(DATA_PLANTED);
    }

    void plant(boolean planted)
    {
        entityData.set(DATA_PLANTED, planted && getPassengers().size() == 1 && (onGround() || wall != null) && charge() > 0);
    }

    void held(Player rider, boolean attack, boolean use)
    {
        weapons.hold(rider, new ScorpionWeapons.Held(attack, use));
    }

    /** Pays for something it does, or refuses for want of charge. */
    boolean pays(int cost)
    {
        if (charge.get() < cost)
            return false;
        charge.spend(cost);
        syncCharge();
        return true;
    }

    public Tail tail()
    {
        return Tail.values()[Mth.clamp(entityData.get(DATA_TAIL), 0, Tail.values().length - 1)];
    }

    public int tailTicks()
    {
        return tailTicks;
    }

    void setTail(Tail tail)
    {
        entityData.set(DATA_TAIL, (byte) tail.ordinal());
        tailTurned();
    }

    /** Its tail went on to something else, known on both sides, so each counts how long it rests. */
    private void tailTurned()
    {
        tailTicks = 0;
        tailAtBefore = tailAt;
        switch (tail())
        {
            case COCK -> stingRest = STING_EVERY;
            case POUR -> lanceRest = LANCE_REST + VoidFireBeam.FIRE_TICKS;
            case REST ->
            {
                // Left off before it poured, it still has to cool
                if (tailWas == Tail.CHARGE)
                    lanceRest = LANCE_REST;
            }
            default ->
            {
            }
        }
        tailWas = tail();
    }

    public Vec3 tailAt()
    {
        return tailAt;
    }

    public Vec3 tailAt(float partialTicks)
    {
        return tailAtBefore.lerp(tailAt, partialTicks);
    }

    void setTailAt(Vec3 at)
    {
        tailAt = at;
        entityData.set(DATA_TAIL_AT, at.subtract(position()).toVector3f());
    }

    /** How long until it can sting, or pour its lance, again. */
    public int stingRest()
    {
        return stingRest;
    }

    public int lanceRest()
    {
        return lanceRest;
    }

    public ScorpionTail.Pose tailPose(float partialTicks)
    {
        return tailPoseBefore.toward(tailPose, partialTicks);
    }

    /** Where a part of its body is, given as {@link ScorpionFrame#place} takes it. */
    Vec3 place(Vec3 own)
    {
        return position().add(frame.place(own, 1));
    }

    private void tickTail()
    {
        tailTicks++;
        if (stingRest > 0)
            stingRest--;
        if (lanceRest > 0)
            lanceRest--;
        tailPoseBefore = tailPose;
        var tail = tail();
        tailPose = switch (tail)
        {
            case REST -> fold > 0 ? ScorpionTail.REST.toward(ScorpionTail.FOLDED, ScorpionFold.tuck(fold)) : tailPose.toward(ScorpionTail.REST, 0.2F);
            case COCK -> tailPose.toward(ScorpionTail.COCKED, 0.35F);
            // It is down a tick before its blow lands, as it is drawn a tick behind, stays in a moment, then goes home
            case STRIKE -> tailTicks <= STING_LANDS + 2
                    ? tailPose.toward(ScorpionTail.reaching(own(tailAt)), 1F / Math.max(1, STING_LANDS - tailTicks))
                    : tailPose.toward(ScorpionTail.REST, 0.25F);
            case CHARGE, POUR -> tailPose.toward(ScorpionTail.aiming(own(tailAt).subtract(ScorpionTail.tip(tailPose)).normalize()), tail == Tail.POUR ? 0.7F : 0.25F);
        };
    }

    /** A place in the world as {@link ScorpionFrame#place} takes it. */
    private Vec3 own(Vec3 place)
    {
        return frame.own(place.subtract(position()).subtract(frame.offset(1)));
    }

    /** How long its pincers have been raised, under 0 if they aren't. */
    int guard()
    {
        return guardTicks;
    }

    void setGuard(boolean guard)
    {
        entityData.set(DATA_GUARD, guard);
        guardTicks = guard ? 0 : -1;
    }

    /** How far its pincers are raised, 0 to 1. */
    public float raised(float partialTicks)
    {
        return Mth.lerp(partialTicks, raisedBefore, raised);
    }

    /** How long ago a pincer struck, 0 the right one and 1 the left. */
    public float strike(int side, float partialTicks)
    {
        return strikes[side] >= ScorpionPincers.STRIKE_TICKS || grip() != null ? strikes[side] : strikes[side] + partialTicks;
    }

    /** The keeper's limb its pincers hold, or null. */
    public @Nullable Entity grip()
    {
        int id = entityData.get(DATA_GRIP);
        return id < 0 ? null : level().getEntity(id);
    }

    void setGrip(int limb)
    {
        entityData.set(DATA_GRIP, limb);
    }

    /** How steeply its arms point up at what they hold, in radians. */
    public float lift(float partialTicks)
    {
        return Mth.lerp(partialTicks, liftBefore, lift);
    }

    private void tickPincers()
    {
        raisedBefore = raised;
        raised = Mth.approach(raised, entityData.get(DATA_GUARD) ? 1 : 0, GUARD_RATE);
        if (guardTicks >= 0)
            guardTicks++;
        var grip = grip();
        for (int side = 0; side < strikes.length; side++)
        {
            if (strikes[side] < ScorpionPincers.STRIKE_TICKS)
                strikes[side]++;
            // Shut on something they stay out until they let go
            if (grip != null)
                strikes[side] = Math.min(strikes[side], PINCER_LANDS);
        }
        liftBefore = lift;
        lift = Mth.lerp(0.5F, lift, grip == null ? 0 : ScorpionPincers.lift(grip.getBoundingBox().minY - getY(), grip.getBoundingBox().maxY - getY()));
    }

    @Override
    public void handleEntityEvent(byte event)
    {
        if (event == PINCER_EVENT || event == PINCER_EVENT + 1)
            strikes[event - PINCER_EVENT] = 0;
        else
            super.handleEntityEvent(event);
    }

    @Override
    protected void removePassenger(Entity passenger)
    {
        super.removePassenger(passenger);
        if (!level().isClientSide())
            weapons.left(passenger);
    }

    // Its owner -------------------------------------------------------------------------------------------------------

    /** Whose it is, or null for one that is nobody's and anybody's. */
    public @Nullable UUID owner()
    {
        return owner;
    }

    public void setOwner(@Nullable UUID owner)
    {
        this.owner = owner;
    }

    public boolean answersTo(Player player)
    {
        return owner == null || Allies.allied(player, owner);
    }

    private @Nullable Scorpions scorpions()
    {
        return owner != null && level() instanceof ServerLevel level ? Scorpions.get(level.getServer()) : null;
    }

    /** It is gone from here, with whatever it fell into, and stands on its dock again, or on the next its owner sets down. */
    public void lose()
    {
        ejectPassengers();
        discard();
        lost();
    }

    private void lost()
    {
        var scorpions = scorpions();
        if (scorpions == null || !scorpions.book().lose(owner, getUUID()))
            return;
        scorpions.setDirty();
        Scorpions.tell((ServerLevel) level(), owner, scorpions.book().of(owner).dock().isPresent() ? "lost" : "lost_undocked");
    }

    /** What is left where it was, once it has another body. */
    void vanish()
    {
        if (!(level() instanceof ServerLevel level))
            return;
        ejectPassengers();
        dropCell(level);
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, getX(), getY() + 1, getZ(), 80, 1.2, 0.6, 1.2, 0.1);
        level.playSound(null, getX(), getY(), getZ(), VoidHeartSounds.SCORPION_VANISH, getSoundSource(), 1, 1);
        discard();
    }

    @Override
    protected void onBelowWorld()
    {
        if (!level().isClientSide())
            lose();
    }

    @Override
    public void remove(RemovalReason reason)
    {
        super.remove(reason);
        if (reason == RemovalReason.KILLED && !level().isClientSide())
            lost();
    }

    // Folding ---------------------------------------------------------------------------------------------------------

    /** How far it is folded, 0 to 1. */
    public float fold(float partialTicks)
    {
        return Mth.lerp(partialTicks, foldBefore, fold);
    }

    /** Has it start folded and stand up from there. */
    void unfold()
    {
        fold = foldBefore = 1;
        folding = false;
        entityData.set(DATA_FOLD, fold);
    }

    /** Whether it is all there to be driven, neither folding nor on its way up. */
    private boolean unfolded()
    {
        return entityData.get(DATA_FOLD) <= 0;
    }

    private InteractionResult turnFold(Player player)
    {
        if (level().isClientSide())
            return InteractionResult.SUCCESS;
        if (!answersTo(player))
            tell(player, "not_yours");
        else if (isVehicle())
            tell(player, "aboard");
        else
        {
            folding = !folding;
            folder = player.getUUID();
            level().playSound(null, getX(), getY(), getZ(), folding ? VoidHeartSounds.SCORPION_FOLD : VoidHeartSounds.SCORPION_UNFOLD, getSoundSource(), 1, 1);
            tell(player, folding ? "folding" : "unfolding");
        }
        return InteractionResult.SUCCESS_SERVER;
    }

    private void tickFold(ServerLevel level)
    {
        if (!folding && fold <= 0)
            return;
        fold = ScorpionFold.step(fold, folding);
        entityData.set(DATA_FOLD, fold);
        if (folding && fold >= 1)
            carryOff(level);
    }

    /** Folds it at once, for review. */
    public void foldNow()
    {
        ejectPassengers();
        carryOff((ServerLevel) level());
    }

    private void carryOff(ServerLevel level)
    {
        dropCell(level);
        UUID body = null;
        var scorpions = scorpions();
        if (scorpions != null)
        {
            body = UUID.randomUUID();
            scorpions.write().embody(owner, body);
        }
        give(level, folder, FoldedScorpionItem.holding(owner, body, charge.get()));
        level.playSound(null, getX(), getY(), getZ(), VoidHeartSounds.SCORPION_FOLDED, getSoundSource(), 1, 1);
        discard();
    }

    /** Into the hands of whoever it is for while they are near, or else dropped where it is. */
    private void give(ServerLevel level, @Nullable UUID to, ItemStack stack)
    {
        var player = to == null ? null : level.getPlayerByUUID(to);
        if (player != null && player.isAlive() && player.distanceToSqr(this) < HANDS_NEAR * HANDS_NEAR)
            player.getInventory().placeItemBackInInventory(stack, Prediction.SERVER_ONLY);
        else
            spawnAtLocation(level, stack);
    }

    private static void tell(Player player, String what)
    {
        player.sendOverlayMessage(Component.translatable(MODID + ".kernacian_scorpion." + what));
    }

    // Filling by hand -------------------------------------------------------------------------------------------------

    private InteractionResult feed(Player player, ItemStack held)
    {
        if (level().isClientSide())
            return InteractionResult.SUCCESS;
        if (!cell.isEmpty())
            tell(player, "cell_in");
        else
        {
            cell = held.consumeAndReturn(1, player);
            feeder = player.getUUID();
            level().playSound(null, getX(), getY(), getZ(), VoidHeartSounds.SCORPION_CELL, getSoundSource(), 1, 1);
        }
        return InteractionResult.SUCCESS_SERVER;
    }

    /** Only while it kneels: with somebody aboard its cell waits. */
    private void tickCell(ServerLevel level)
    {
        if (cell.isEmpty() || isVehicle() || !unfolded())
            return;
        long held = RubrumCellItem.charge(cell);
        long taken = charge.fill(Math.min(held, CELL_INTAKE));
        RubrumCellItem.setCharge(cell, held - taken);
        if (tickCount % 5 == 0)
        {
            var core = place(new Vec3(0, HIP_UP + 0.6, -0.2));
            level.sendParticles(ParticleTypes.REVERSE_PORTAL, core.x, core.y, core.z, 4, 0.5, 0.2, 0.3, 0.02);
        }
        if (held - taken > 0 && charge.get() < CAPACITY)
            return;
        syncCharge();
        level.playSound(null, getX(), getY(), getZ(), VoidHeartSounds.SCORPION_FED, getSoundSource(), 1, 1);
        dropCell(level);
    }

    private void dropCell(ServerLevel level)
    {
        if (cell.isEmpty())
            return;
        var spent = cell;
        cell = ItemStack.EMPTY;
        give(level, feeder, spent);
    }

    public ItemStack cell()
    {
        return cell;
    }

    // Riders ----------------------------------------------------------------------------------------------------------

    @Override
    public InteractionResult interact(Player player, InteractionHand hand, Vec3 location)
    {
        var held = player.getItemInHand(hand);
        if (!player.isPassenger() && player.isSecondaryUseActive() && hand == InteractionHand.MAIN_HAND && held.isEmpty())
            return turnFold(player);
        if (player.isSecondaryUseActive() || player.isPassenger() || getPassengers().size() >= SEATS)
            return super.interact(player, hand, location);
        if (held.is(RubrumContent.RUBRUM_CELL) && RubrumCellItem.charge(held) > 0 && !isVehicle() && unfolded() && charge() < CAPACITY)
            return feed(player, held);
        if (level().isClientSide())
            return InteractionResult.SUCCESS;
        if (!unfolded())
            return InteractionResult.SUCCESS_SERVER;
        // Anyone may ride along, but only with somebody it answers to at the front
        if (!isVehicle() && !answersTo(player))
            tell(player, "not_yours");
        else if (Scorpions.barred((ServerLevel) level(), position()))
            tell(player, "barred");
        else if (charge.empty())
            player.sendOverlayMessage(Component.translatable(MODID + ".kernacian_scorpion.empty"));
        else if (ArmorWear.wearing(player))
            player.sendOverlayMessage(Component.translatable(MODID + ".kernacian_scorpion.framed"));
        else
            player.startRiding(this);
        return InteractionResult.SUCCESS_SERVER;
    }

    @Override
    protected boolean canAddPassenger(Entity passenger)
    {
        return passenger instanceof Player player && getPassengers().size() < SEATS && charge() > 0 && unfolded() && !ArmorWear.wearing(player);
    }

    @Override
    public @Nullable LivingEntity getControllingPassenger()
    {
        return getFirstPassenger() instanceof Player player && charge() > 0 ? player : null;
    }

    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float scale)
    {
        return getPassengers().indexOf(passenger) <= 0 ? frame.seat(DRIVER_ALONG, DRIVER_UP) : frame.seat(GUNNER_ALONG, GUNNER_UP);
    }

    // Moving ----------------------------------------------------------------------------------------------------------

    /** Its driver may sprint, which has it run. */
    @Override
    public boolean canSprint()
    {
        return true;
    }

    @Override
    protected float getRiddenSpeed(Player driver)
    {
        return driver.isSprinting() ? RUN : WALK;
    }

    @Override
    protected Vec3 getRiddenInput(Player driver, Vec3 selfInput)
    {
        if (planting() || grip() != null)
            return Vec3.ZERO;
        return new Vec3(driver.xxa * 0.6F, 0, driver.zza < 0 ? driver.zza * 0.6F : driver.zza);
    }

    @Override
    protected void tickRidden(Player driver, Vec3 riddenInput)
    {
        super.tickRidden(driver, riddenInput);
        // Planted by a lone driver, it still turns to what it holds
        if (planting() && grip() == null)
            return;
        var grip = grip();
        float wanted = wall != null ? wall.toYRot() : grip != null ? (float) Math.toDegrees(Math.atan2(getX() - grip.getX(), grip.getZ() - getZ())) : driver.getYRot();
        setRot(Mth.approachDegrees(getYRot(), wanted, TURN), 0);
        yBodyRot = yHeadRot = getYRot();
    }

    @Override
    protected void tickHeadTurn(float bodyRot)
    {
        yBodyRotO = yRotO;
        yBodyRot = getYRot();
        yHeadRot = getYRot();
    }

    @Override
    public void travel(Vec3 input)
    {
        if (HandmaidenHold.isHeld(this))
        {
            // Torn off whatever wall it was on, and drawn along by what super does
            cling(null);
            super.travel(input);
            return;
        }
        var driver = getControllingPassenger() instanceof Player player ? player : null;
        if (driver != null && pounceRest <= 0 && !StolenLift.dropped(this) && !planting() && driver.isJumping() && (onGround() || wall != null))
        {
            pounce(driver);
            super.travel(input);
            return;
        }
        if (wall != null && climb(driver, wall))
            return;

        boolean stood = onGround();
        var grip = grip();
        if (grip != null && stood)
        {
            var haul = ScorpionPincers.haul(position(), grip.position());
            setDeltaMovement(haul.x, getDeltaMovement().y, haul.z);
        }
        else if (!stood && entityData.get(DATA_LEAPING))
            setDeltaMovement(getDeltaMovement().add(0, -StolenLift.mountPull(StolenLift.taken(this)), 0));
        super.travel(input);
        boolean against = horizontalCollision;
        if (driver == null || isInWater() || isInLava())
            return;
        if (stood && !onGround() && getDeltaMovement().y <= 0)
            followDown();
        if (against && driver.zza > 0 && !planting() && grip == null)
        {
            var facing = Direction.fromYRot(getYRot());
            if (facing.getUnitVec3().dot(Vec3.directionFromRotation(0, getYRot())) > SQUARE && wallAt(facing, getBoundingBox(), WALL_FROM, WALL_TO))
                cling(facing);
        }
    }

    private void pounce(Player driver)
    {
        var look = Vec3.directionFromRotation(0, driver.getYRot());
        double up = POUNCE_UP + Math.max(0, driver.getLookAngle().y) * POUNCE_LOOK_UP;
        var leap = look.scale(POUNCE_AHEAD);
        if (wall != null)
        {
            // Off the wall, never into it
            var into = wall.getUnitVec3();
            leap = leap.subtract(into.scale(Math.max(0, leap.dot(into)) + POUNCE_OFF_WALL));
        }
        // Weaker by as much lift as has been stolen from it
        double left = 1 - (double) StolenLift.taken(this) / StolenLift.THIRDS;
        setDeltaMovement(leap.x * left, up * left, leap.z * left);
        needsSync = true;
        pounceRest = POUNCE_REST;
        wall = null;
        if (level().isClientSide())
            ScorpionPayloads.toServer.accept(new ScorpionPayloads.Moves((byte) 0, true));
    }

    /** One tick on a wall, or false once it no longer holds one. Nobody driving, it comes down to the ground. */
    private boolean climb(@Nullable Player driver, Direction side)
    {
        var into = side.getUnitVec3();
        var way = driver == null ? new ScorpionClimb.Way(0, -1) : planting() || grip() != null ? ScorpionClimb.Way.NONE : ScorpionClimb.steer(driver.getLookAngle(), into, driver.zza, driver.xxa);
        if (charge() <= 0 || !holds(side, getBoundingBox()))
        {
            cling(null);
            if (charge() > 0)
                setDeltaMovement(into.scale(OVER_TOP).add(0, OVER_TOP_UP, 0));
            return false;
        }
        var along = ScorpionClimb.along(into).scale(way.along() * CLIMB);
        // It doesn't go round an outer corner, and stops short of it
        if (!holds(side, getBoundingBox().move(along)))
            along = Vec3.ZERO;
        var motion = along.add(0, way.up() * CLIMB, 0);
        setDeltaMovement(motion);
        move(MoverType.SELF, motion.add(into.scale(PRESS)));
        setDeltaMovement(motion);
        resetFallDistance();
        if (onGround() && way.up() < 0)
            cling(null);
        else if (Math.abs(way.along()) > Math.abs(way.up()))
        {
            // Into an inner corner it goes on along the next wall
            var next = Direction.getApproximateNearest(along);
            if (along.lengthSqr() > 0 && next.getAxis().isHorizontal() && next != side && wallAt(next, getBoundingBox(), WALL_FROM, WALL_TO))
                cling(next);
        }
        return true;
    }

    private void cling(@Nullable Direction side)
    {
        if (wall == side)
            return;
        wall = side;
        if (!level().isClientSide())
            entityData.set(DATA_WALL, ScorpionPayloads.pack(side));
        else if (isLocalInstanceAuthoritative())
            ScorpionPayloads.toServer.accept(new ScorpionPayloads.Moves(ScorpionPayloads.pack(side), false));
    }

    private boolean holds(Direction side, AABB box)
    {
        return wallAt(side, box, 0, HEIGHT);
    }

    /** Whether something solid stands against one side of it, between two heights over its feet. */
    private boolean wallAt(Direction side, AABB box, double from, double to)
    {
        var slab = box.inflate(-FEEL_IN, 0, -FEEL_IN).move(side.getUnitVec3().scale(FEEL_IN + FEEL));
        return !level().noBlockCollision(this, new AABB(slab.minX, box.minY + from + 0.01, slab.minZ, slab.maxX, box.minY + to - 0.01, slab.maxZ));
    }

    private void followDown()
    {
        if (level().noBlockCollision(this, getBoundingBox().move(0, -FOLLOW_DOWN, 0)))
            return;
        move(MoverType.SELF, new Vec3(0, -FOLLOW_DOWN, 0));
        // Landing stops its fall outright, and with nothing pressing it down it would count as off the ground on the next tick
        setDeltaMovement(getDeltaMovement().with(Direction.Axis.Y, -getGravity()));
    }

    /** What its driver's client says it did, taken only as far as the server sees it could. */
    void driven(@Nullable Direction side, boolean pounced)
    {
        if (charge.empty())
            return;
        if (pounced && pounceRest <= 0 && !planted() && !StolenLift.dropped(this))
        {
            weapons.letGo();
            // A little sooner than the driver's own, whose word may come early
            pounceRest = POUNCE_REST - 4;
            charge.spend(POUNCE_COST);
            syncCharge();
            entityData.set(DATA_LEAPING, true);
            level().playSound(null, getX(), getY(), getZ(), VoidHeartSounds.SCORPION_POUNCE, getSoundSource(), 1, 1);
        }
        cling(side != null && wallAt(side, getBoundingBox().inflate(0.4), 0, HEIGHT) ? side : null);
    }

    public @Nullable Direction wall()
    {
        return wall;
    }

    /** Held to a wall it falls no further. */
    @Override
    public boolean onClimbable()
    {
        return wall != null;
    }

    /** A long leap carries it through the air as wings would, for whatever minds flyers; a hop doesn't, nor does climbing. */
    @Override
    public boolean isFlyingVehicle()
    {
        return aloft > FLIGHT_AFTER;
    }

    /** Whether its driver has it running, which is heard far off. */
    public boolean runs()
    {
        return wall == null && getControllingPassenger() instanceof Player driver && driver.isSprinting();
    }

    @Override
    public void tick()
    {
        super.tick();
        foldBefore = fold;
        if (level().isClientSide())
        {
            fold = entityData.get(DATA_FOLD);
            if (tickCount <= 1)
                foldBefore = fold;
        }
        if (pounceRest > 0)
            pounceRest--;
        aloft = entityData.get(DATA_LEAPING) ? aloft + 1 : 0;
        var moved = lastKnown ? position().subtract(lastAt) : Vec3.ZERO;
        lastAt = position();
        lastKnown = true;
        if (level() instanceof ServerLevel level)
        {
            serverTick(level, moved);
            if (isRemoved())
                return;
        }

        plant = Mth.clamp(plant + (planted() ? 1 : -1), 0, PLANT_TICKS);

        float turned = Mth.wrapDegrees(getYRot() - yRotO);
        frame.tick(getYRot(), wall, moved, stoodBefore && onGround() && wall == null, !isVehicle() || charge() <= 0 ? 1 : (double) plant / PLANT_TICKS * PLANT_LOWERS);
        stoodBefore = onGround();
        tailAtBefore = tailAt;
        // Where its lance ends goes with it as it moves, and that alone is not sent again
        if (level().isClientSide() && (tail() == Tail.CHARGE || tail() == Tail.POUR))
            tailAt = position().add(new Vec3(entityData.get(DATA_TAIL_AT)));
        tickTail();
        tickPincers();
        if (level() instanceof ServerLevel level)
            weapons.tick(level);
        else
            tailLooks();
        if (level().isClientSide())
        {
            tailSwayBefore = tailSway;
            tailSway += ((tail() == Tail.REST ? Mth.clamp(turned * 4, -SWAY_MOST, SWAY_MOST) : 0) - tailSway) * SWAY;
            gait.tick(frame.stance(position()), moved, this::footing);
            for (int leg = 0; leg < ScorpionGait.LEGS; leg++)
                if (gait.landed(leg) && moved.lengthSqr() > 1e-4)
                    level().playLocalSound(getX(), getY(), getZ(), VoidHeartSounds.SCORPION_STEP, getSoundSource(), 0.35F, 0.9F + random.nextFloat() * 0.25F, false);
        }
    }

    /** On the client, what its lance throws off as it charges and pours. */
    private void tailLooks()
    {
        var tail = tail();
        if (tail != Tail.CHARGE && tail != Tail.POUR)
            return;
        var tip = place(ScorpionTail.tip(tailPose));
        if (tail == Tail.POUR)
            VoidFireBeam.firing(level(), random, tip, tailAt, tailTicks);
        else
            VoidFireBeam.charging(level(), random, tip, tailAt.subtract(tip).normalize(), tailTicks);
    }

    private void serverTick(ServerLevel level, Vec3 moved)
    {
        if (level.dimension() == VoidPalatine.WORLD_KEY && PalatineAbyss.swallows(getY()))
        {
            lose();
            return;
        }
        if (tickCount % LOOKS_EVERY == 1)
        {
            var scorpions = scorpions();
            if (scorpions != null && !scorpions.book().isCurrent(owner, getUUID()))
            {
                vanish();
                return;
            }
            letOff(level);
            if (level.dimension() == VoidPalatine.WORLD_KEY)
                for (var rider : getPassengers())
                    if (rider instanceof ServerPlayer player)
                        Milestone.PALATINE_SCORPION.reach(player);
        }
        tickFold(level);
        if (isRemoved())
            return;
        tickCell(level);
        if (planted() && (getPassengers().size() != 1 || charge.empty()))
            entityData.set(DATA_PLANTED, false);
        if (entityData.get(DATA_LEAPING) && pounceRest < POUNCE_REST - 8 && (onGround() || wall != null || isInWater()))
            entityData.set(DATA_LEAPING, false);
        if (isVehicle() && !charge.empty() && moved.length() < DRIVEN_MOST)
            charge.went(wall != null ? moved.length() : moved.horizontalDistance(), wall != null);
        if (tickCount % CHARGE_SYNC == 0 || charge.empty())
            syncCharge();
    }

    /** It kneels before the halls' bosses, and for whoever is left at the front that it doesn't answer to. */
    private void letOff(ServerLevel level)
    {
        if (!isVehicle())
            return;
        boolean barred = Scorpions.barred(level, position());
        if (!barred && !(getFirstPassenger() instanceof Player driver && !answersTo(driver)))
            return;
        for (var rider : getPassengers())
            if (rider instanceof Player player)
                tell(player, barred ? "barred" : "not_yours");
        ejectPassengers();
    }

    /** What a foot finds at its place: never past something standing between it and the body. */
    private @Nullable Vec3 footing(int leg, Vec3 place, ScorpionGait.Stance stance)
    {
        var up = stance.up();
        var over = place.add(up.scale(FOOT_OVER));
        var side = level().clip(new ClipContext(stance.at().add(up.scale(FOOT_OVER)), over, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        if (side.getType() != HitResult.Type.MISS)
            over = side.getLocation().add(stance.at().subtract(place).normalize().scale(0.15));
        var under = level().clip(new ClipContext(over, over.subtract(up.scale(FOOT_OVER + FOOT_UNDER)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        return under.getType() == HitResult.Type.MISS || under.isInside() ? null : under.getLocation();
    }

    // Looks -----------------------------------------------------------------------------------------------------------

    public ScorpionFrame frame()
    {
        return frame;
    }

    public ScorpionGait gait()
    {
        return gait;
    }

    /** How far its tail lags behind its turning, in degrees. */
    public float tailSway(float partialTicks)
    {
        return Mth.lerp(partialTicks, tailSwayBefore, tailSway);
    }

    // The rest --------------------------------------------------------------------------------------------------------

    @Override
    public boolean isPushable()
    {
        return false;
    }

    @Override
    protected void pushEntities()
    {
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state)
    {
        // Heard foot by foot instead, as each comes down
    }

    @Override
    public HumanoidArm getMainArm()
    {
        return HumanoidArm.RIGHT;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output)
    {
        super.addAdditionalSaveData(output);
        output.putInt("Charge", charge.get());
        output.putFloat("Fold", fold);
        output.storeNullable("Owner", UUIDUtil.CODEC, owner);
        if (!cell.isEmpty())
            output.store("Cell", ItemStack.CODEC, cell);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input)
    {
        super.readAdditionalSaveData(input);
        setCharge(input.getIntOr("Charge", CAPACITY));
        // Left halfway folded, it stands up again
        fold = foldBefore = Mth.clamp(input.getFloatOr("Fold", 0), 0, 1);
        entityData.set(DATA_FOLD, fold);
        owner = input.read("Owner", UUIDUtil.CODEC).orElse(null);
        cell = input.read("Cell", ItemStack.CODEC).orElse(ItemStack.EMPTY);
    }
}
