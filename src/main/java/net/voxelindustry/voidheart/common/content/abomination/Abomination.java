package net.voxelindustry.voidheart.common.content.abomination;

import net.minecraft.core.BlockPos;
import net.minecraft.core.PositionAndRotation;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.WallClimberNavigation;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.armor.ArmorHotbar;
import net.voxelindustry.voidheart.common.content.armor.ArmorWear;
import net.voxelindustry.voidheart.common.content.abomination.chime.WindChimeTile;
import net.voxelindustry.voidheart.common.content.abomination.chime.WindChimes;
import net.voxelindustry.voidheart.common.content.abomination.graven.GravenHide;
import net.voxelindustry.voidheart.common.content.abomination.indwelling.Indwelling;
import net.voxelindustry.voidheart.common.content.abomination.indwelling.IndwellingPayloads;
import net.voxelindustry.voidheart.common.content.abomination.indwelling.IndwellingRules;
import net.voxelindustry.voidheart.common.content.abomination.labour.LabourBrain;
import net.voxelindustry.voidheart.common.content.abomination.labour.Load;
import net.voxelindustry.voidheart.common.content.abomination.wraith.WraithBody;
import net.voxelindustry.voidheart.common.content.abomination.wraith.WraithPhase;
import net.voxelindustry.voidheart.common.content.covenant.Covenants;
import net.voxelindustry.voidheart.common.content.mob.MalignantBoulder;
import net.voxelindustry.voidheart.common.content.covenant.Allies;
import net.voxelindustry.voidheart.common.content.glebe.SapUses;
import net.voxelindustry.voidheart.common.content.rune.RuneAllies;
import net.voxelindustry.voidheart.common.content.palatine.keeper.StolenLift;
import net.voxelindustry.voidheart.common.invasion.overgrowth.Changelings;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusReinforcements;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonAddress;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonReinforcements;
import net.voxelindustry.voidheart.common.world.dungeon.VoidDungeons;
import net.voxelindustry.voidheart.common.setup.VoidHeartTags;
import net.voxelindustry.voidheart.common.content.underway.security.SecurityMob;
import net.voxelindustry.voidheart.common.content.mob.VoidMonster;
import net.minecraft.world.entity.monster.Enemy;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import org.jspecify.annotations.Nullable;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * A body made at the Amalgamation Organ. Its design, fixed at the making, sets its numbers, its form's strengths and weaknesses and its look; its seed varies
 * its proportions. A companion follows its maker, fights their foes and never a mate or a mate's creature; its maker can tell it to stay or follow. A
 * guardian keeps to the wind chime nearest where it was let out, and fights what comes into the ring around it; a labourer works the ring around its own
 * chime, carrying to the containers by its post, and only fights what strikes it. With no chime in reach either holds its ground where it was let out.
 * It dies for good, freeing its maker's place for a body of its size and leaving part of its frame and what it carried; put in a jar it keeps its place.
 * <p>
 * A mount with a saddle back carries its maker or their mates, one on a Medium frame and two on a Large; the first steers it as a horse is steered, and
 * unridden it follows its maker. Hooked legs climb walls as a spider does. Fins breathe water, and a ridden finned mount swims where its rider looks.
 * Wings carry a ridden mount where its rider looks, jump to rise, and let an unridden body glide; in the dungeons and the Daedalus they stay folded.
 * <p>
 * An upright body is frailer, carries nobody, and fights with what its maker puts in its hands, see {@link BipedArms}.
 * <p>
 * A body on a Wraith frame slips out of the way of a blow now and then, and goes through walls, see {@link WraithBody}.
 */
public class Abomination extends PathfinderMob implements OwnableEntity
{
    private static final org.slf4j.Logger LOGGER = com.mojang.logging.LogUtils.getLogger();

    private static final EntityDataAccessor<Integer> DATA_DESIGN  = SynchedEntityData.defineId(Abomination.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long>    DATA_SEED    = SynchedEntityData.defineId(Abomination.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Long>    DATA_PARTS   = SynchedEntityData.defineId(Abomination.class, EntityDataSerializers.LONG);
    /** Its graft's expressed genes, {@link AbominationDesign#graftBits}. */
    private static final EntityDataAccessor<Long>    DATA_GRAFT   = SynchedEntityData.defineId(Abomination.class, EntityDataSerializers.LONG);
    /** Whether its graft's feed was met when last looked at, see {@link Grafts}. */
    private static final EntityDataAccessor<Boolean> DATA_GRAFT_FED = SynchedEntityData.defineId(Abomination.class, EntityDataSerializers.BOOLEAN);
    /** Whether its Fruit or Sap graft has ripened on its back, see {@link Grafts}. */
    private static final EntityDataAccessor<Boolean> DATA_GRAFT_RIPE = SynchedEntityData.defineId(Abomination.class, EntityDataSerializers.BOOLEAN);
    /** Its chime, synced so the link can be drawn to whoever looks at it or the chime. */
    private static final EntityDataAccessor<Optional<BlockPos>> DATA_CHIME = SynchedEntityData.defineId(Abomination.class, EntityDataSerializers.OPTIONAL_BLOCK_POS);
    private static final EntityDataAccessor<Boolean> DATA_STUNNED = SynchedEntityData.defineId(Abomination.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_RAMMING = SynchedEntityData.defineId(Abomination.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_PATCHED = SynchedEntityData.defineId(Abomination.class, EntityDataSerializers.INT);
    /** Its maker and the mate it is lent to, synced so their clients know a click that arms it, see {@link #armedBy}. */
    private static final EntityDataAccessor<Optional<EntityReference<LivingEntity>>> DATA_MAKER    = SynchedEntityData.defineId(Abomination.class,
            EntityDataSerializers.OPTIONAL_LIVING_ENTITY_REFERENCE);
    private static final EntityDataAccessor<Optional<EntityReference<LivingEntity>>> DATA_BORROWER = SynchedEntityData.defineId(Abomination.class,
            EntityDataSerializers.OPTIONAL_LIVING_ENTITY_REFERENCE);

    /** Whether a Wraith body is out of phase, by {@link WraithPhase}. */
    private static final EntityDataAccessor<Byte>    DATA_PHASE    = SynchedEntityData.defineId(Abomination.class, EntityDataSerializers.BYTE);

    private static final int REGEN_INTERVAL       = 20;
    private static final int CHIME_CHECK_INTERVAL = 40;
    /** Ticks between looks at whether its maker dismissed or renamed it, the first on the tick it loads. */
    private static final int DISMISSAL_CHECK_INTERVAL = 10;
    private static final int ALARM_INTERVAL       = 20;
    /** How much of the way its wings open or fold each tick. */
    private static final float WING_FOLD_STEP     = 0.2F;
    /** A rider's blow older than this, in ticks, is not spat after. */
    private static final int   RIDER_STRIKE_MEMORY = 20;
    /** How much higher a gob is aimed for each square block of its flight, to fall onto its foe. */
    private static final double SPIT_ARC          = 0.012;

    private AbominationDesign                     design;
    private AbominationStats                      stats;
    private @Nullable EntityReference<LivingEntity> maker;
    /** Fractions of health owed by regeneration, paid out a whole half heart at a time. */
    private double                                mending;
    /** What it dies of when no blow tells, see {@link #perish}. */
    private @Nullable Component                   perishing;
    /** The game time it was made at, or -1 when unknown. */
    private long                                  born = -1;
    /** Whether it has yet to be let loose for the first time. */
    private boolean                               unborn;
    /** Put in a jar rather than killed, so it keeps its maker's place. */
    private boolean                               jarred;
    /** A guardian's chime, by the position of its lower half. */
    private @Nullable BlockPos                    chime;
    /** Where a guardian with no chime holds its ground. */
    private @Nullable BlockPos                    post;
    /** How a companion or mount keeps: by its maker, still, or roaming about {@link #wanderCenter}. */
    private MovementStance                        movement = MovementStance.FOLLOW;
    private @Nullable BlockPos                    wanderCenter;
    /** How readily it fights, or its calling's own way while no bell has rung it. */
    private @Nullable CombatStance                combat;
    private final LabourBrain                     labour;
    private final WraithBody                      wraith = new WraithBody(this);
    /** Whether hooked legs held a wall on its last move, so it climbs as a spider does. Each side works it out from its own moves. */
    private boolean                               climbing;
    /** On the client, how far its wings are spread, now and on the last tick. */
    private float                                 wingSpread;
    private float                                 wingSpreadO;
    /** The mate who let it out of its jar, whom it follows and defends in its maker's stead until it is jarred again. */
    private @Nullable UUID                        borrower;
    /** The dungeon or district it last stood in, so it looks for a wave to bring only on coming into a new one. Not saved. */
    private @Nullable Object                      lastPlace;
    private int                                   stunTicks;
    private int                                   stunGrace;
    private int                                   ramCooldown;
    private int                                   spitCooldown;
    /** When its rider last struck something, so a ridden spitter spits once at each new blow. */
    private int                                   riderStruck;
    /** What it last told its player it senses, and whom, so it only speaks again on a change. Not saved. */
    private List<Integer>                         sensed = List.of();
    private @Nullable ServerPlayer                sensedFor;
    /** The player looking out of it and driving it, on the server, and how they drive it. Not saved: a hold ends with the session. */
    private @Nullable UUID                        indweller;
    private IndwellingPayloads.Drive              drive = IndwellingPayloads.Drive.STILL;
    private int                                   biteCooldown;
    private int                                   gatherCooldown;
    /** Ticks left of a ram its player drove it into, along {@link #drivenHeading}. */
    private int                                   drivenRam;
    private Vec3                                  drivenHeading = Vec3.ZERO;
    /** Ticks until its bellows may sound again, and the monsters its bellows hold. Not saved: a reload lets them go. */
    int                                           bellowCooldown;
    private final Set<Integer>                    bellowHeld = new HashSet<>();
    /** On a client, the tick it last bellowed, for the sac's swell and the ring running out. */
    private int                                   bellowedAt = Integer.MIN_VALUE / 2;

    /** On a client, the creature its player looks out of, whose view turns with their mouse rather than with the server. */
    public interface View
    {
        boolean sees(Abomination body);

        float yRot(float partialTick);

        float xRot(float partialTick);
    }

    public static @Nullable View VIEW;

    public Abomination(EntityType<? extends Abomination> type, Level level)
    {
        super(type, level);
        design = new AbominationDesign(sizeOf(type), FrameForm.FLESH, BloodTier.MAKER, List.of(), java.util.Set.of(), Calling.COMPANION, 0);
        stats = AbominationStats.of(design);
        labour = new LabourBrain(this, stats.carrySlots());
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, AbominationBalance.health(FrameSize.SMALL))
                .add(Attributes.ATTACK_DAMAGE, AbominationBalance.damage(FrameSize.SMALL))
                .add(Attributes.MOVEMENT_SPEED, AbominationBalance.speed(FrameSize.SMALL))
                .add(Attributes.ARMOR, 0)
                .add(Attributes.FOLLOW_RANGE, AbominationBalance.FOLLOW_RANGE);
    }

    private static FrameSize sizeOf(EntityType<?> type)
    {
        if (type == AbominationContent.MEDIUM_ABOMINATION)
            return FrameSize.MEDIUM;
        if (type == AbominationContent.LARGE_ABOMINATION)
            return FrameSize.LARGE;
        return FrameSize.SMALL;
    }

    public static EntityType<Abomination> typeOf(FrameSize size)
    {
        return switch (size)
        {
            case SMALL -> AbominationContent.SMALL_ABOMINATION;
            case MEDIUM -> AbominationContent.MEDIUM_ABOMINATION;
            case LARGE -> AbominationContent.LARGE_ABOMINATION;
        };
    }

    // Design ----------------------------------------------------------------------------------------------------------

    /** The planting its graft sows into, kept so every cell it sows is one lineage; -1 before it first sows. */
    private int graftPlanting = -1;

    int graftPlanting()
    {
        return graftPlanting;
    }

    void setGraftPlanting(int planting)
    {
        graftPlanting = planting;
    }

    /** Fed ticks its graft has ripened for, unsaved, as ripening only takes minutes. */
    private int graftRipening;

    /** Whether its graft's feed is met where it stands, as last looked at. */
    public boolean graftFed()
    {
        return entityData.get(DATA_GRAFT_FED);
    }

    void setGraftFed(boolean fed)
    {
        if (fed != graftFed())
            entityData.set(DATA_GRAFT_FED, fed);
    }

    /** Whether its Fruit or Sap graft has ripened, ready to take. */
    public boolean graftRipe()
    {
        return entityData.get(DATA_GRAFT_RIPE);
    }

    void setGraftRipe(boolean ripe)
    {
        entityData.set(DATA_GRAFT_RIPE, ripe);
        if (!ripe)
            graftRipening = 0;
    }

    /** Counts a fed tick toward its graft's ripening; how many it has counted. */
    int ripenGraft()
    {
        return ++graftRipening;
    }

    public AbominationDesign design()
    {
        return design;
    }

    public AbominationStats stats()
    {
        return stats;
    }

    /** Gives a freshly made body its design and its maker, at full health. */
    public void form(AbominationDesign design, @Nullable LivingEntity maker)
    {
        setDesign(design);
        this.maker = maker == null ? null : EntityReference.of(maker);
        born = level().getGameTime();
        unborn = true;
        setHealth(getMaxHealth());
    }

    /** Gives a freshly made body its design and its maker by id, for a maker who may not be in the game. */
    public void formFor(AbominationDesign design, UUID maker)
    {
        setDesign(design);
        this.maker = EntityReference.of(maker);
        born = level().getGameTime();
        unborn = true;
        setHealth(getMaxHealth());
    }

    /** Gives a freshly made body the design, name and age of a creature its maker lost; what it remembers is the roster's to keep. */
    void formAgain(AbominationLegacy.Entry lost, UUID maker)
    {
        formFor(lost.design(), maker);
        born = lost.lived().map(lived -> level().getGameTime() - lived).orElse(-1L);
        unborn = false;
        lost.name().ifPresent(name -> setCustomName(Component.literal(name)));
    }

    private void setDesign(AbominationDesign design)
    {
        // The size comes from the entity type; a design saved under another size keeps the body's own
        this.design = design.size() == sizeOf(getType()) ? design : new AbominationDesign(sizeOf(getType()), design.form(), design.blood(), design.parts(),
                design.stops(), design.calling(), design.seed(), design.graft(), design.shape());
        stats = AbominationStats.of(this.design);
        setLeftHanded(this.design.biped() && BipedBuild.leftHanded(this.design.seed()));
        refreshDimensions();
        navigation = this.design.has(AbominationPart.HOOKED_LEGS) ? new WallClimberNavigation(this, level()) : new GroundPathNavigation(this, level());
        navigation.setCanFloat(floats());
        entityData.set(DATA_DESIGN, this.design.pack());
        entityData.set(DATA_PARTS, this.design.partBits());
        entityData.set(DATA_GRAFT, this.design.graftBits());
        entityData.set(DATA_SEED, this.design.seed());
        applyStats();
        if (level() instanceof ServerLevel level)
            for (var spilled : labour.resize(stats.carrySlots()))
                spawnAtLocation(level, spilled);
    }

    private void applyStats()
    {
        setBase(Attributes.MAX_HEALTH, stats.health());
        setBase(Attributes.ATTACK_DAMAGE, stats.damage());
        setBase(Attributes.MOVEMENT_SPEED, stats.speed());
        setBase(Attributes.ARMOR, stats.armor());
        setBase(Attributes.FOLLOW_RANGE, stats.followRange());
        setBase(Attributes.SCALE, stats.scale());
        setBase(Attributes.STEP_HEIGHT, stats.stepHeight());
        setBase(Attributes.WATER_MOVEMENT_EFFICIENCY, stats.waterEfficiency());
        setBase(Attributes.KNOCKBACK_RESISTANCE, stats.knockbackResist());
        if (getHealth() > getMaxHealth())
            setHealth(getMaxHealth());
    }

    private void setBase(net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute, double value)
    {
        var instance = getAttribute(attribute);
        if (instance != null)
            instance.setBaseValue(value);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_DESIGN, 0);
        builder.define(DATA_SEED, 0L);
        builder.define(DATA_PARTS, 0L);
        builder.define(DATA_GRAFT, 0L);
        builder.define(DATA_GRAFT_FED, false);
        builder.define(DATA_GRAFT_RIPE, false);
        builder.define(DATA_CHIME, Optional.empty());
        builder.define(DATA_STUNNED, false);
        builder.define(DATA_RAMMING, false);
        builder.define(DATA_PATCHED, 0);
        builder.define(DATA_MAKER, Optional.empty());
        builder.define(DATA_BORROWER, Optional.empty());
        builder.define(DATA_PHASE, (byte) 0);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor)
    {
        super.onSyncedDataUpdated(accessor);
        if (level().isClientSide() && (DATA_DESIGN.equals(accessor) || DATA_SEED.equals(accessor) || DATA_PARTS.equals(accessor)
                                         || DATA_GRAFT.equals(accessor)))
        {
            design = AbominationDesign.unpack(entityData.get(DATA_DESIGN), entityData.get(DATA_PARTS), entityData.get(DATA_SEED), entityData.get(DATA_GRAFT));
            stats = AbominationStats.of(design);
            refreshDimensions();
        }
        if (DATA_PHASE.equals(accessor))
        {
            noPhysics = phase() == WraithPhase.CROSSING;
            if (level().isClientSide())
            {
                wraith.phaseSeen(phase());
                // The server moved it through the wall; its rider's client takes it up again from where that left it
                if (phase() == WraithPhase.SOLID && isLocalInstanceAuthoritative() && getInterpolation().target() instanceof PositionAndRotation left)
                {
                    getInterpolation().cancel();
                    setPos(left.position());
                }
            }
        }
    }

    // Out of phase ----------------------------------------------------------------------------------------------------

    /** Whether it is there to be struck, which only a Wraith body ever isn't. */
    public WraithPhase phase()
    {
        return WraithPhase.byId(entityData.get(DATA_PHASE));
    }

    public void setPhase(WraithPhase phase)
    {
        entityData.set(DATA_PHASE, (byte) phase.ordinal());
        noPhysics = phase == WraithPhase.CROSSING;
    }

    /** What a Wraith body does out of phase. */
    public WraithBody wraith()
    {
        return wraith;
    }

    /** Which way the player looking out of it drives it forward at a sprint, or null while they don't. */
    public @Nullable Float sprintDriven()
    {
        return indweller != null && drive.sprint() && drive.forward() > 0 ? drive.yaw() : null;
    }

    @Override
    public boolean isPickable()
    {
        return phase() != WraithPhase.CROSSING && super.isPickable();
    }

    @Override
    public boolean canBeHitByProjectile()
    {
        return phase() == WraithPhase.SOLID && super.canBeHitByProjectile();
    }

    @Override
    public boolean isPushable()
    {
        return phase() != WraithPhase.CROSSING && super.isPushable();
    }

    @Override
    public boolean isInvulnerableTo(ServerLevel level, DamageSource source)
    {
        return design.form() == FrameForm.WRAITH && source.is(DamageTypes.IN_WALL) || super.isInvulnerableTo(level, source);
    }

    /** A rider who leaves it inside a wall is put down where it was to come out. */
    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger)
    {
        var exit = wraith.exitFor(passenger);
        return exit != null ? exit : super.getDismountLocationForPassenger(passenger);
    }

    /** The room a body of this design takes, before Bulk swells it. */
    public static EntityDimensions dimensionsOf(AbominationDesign design)
    {
        return design.biped() ? BipedArms.dimensions(design) : typeOf(design.size()).getDimensions();
    }

    @Override
    protected EntityDimensions getDefaultDimensions(Pose pose)
    {
        // Asked for while the entity is still being built, before it has a design
        return design == null ? super.getDefaultDimensions(pose) : dimensionsOf(design);
    }

    // Maker -----------------------------------------------------------------------------------------------------------

    @Override
    public @Nullable EntityReference<LivingEntity> getOwnerReference()
    {
        return maker;
    }

    public @Nullable UUID makerId()
    {
        return maker == null ? null : maker.getUUID();
    }

    public @Nullable UUID borrowerId()
    {
        return borrower;
    }

    /** Lent to the mate who let it out, or kept by its maker when they did. A guardian or labourer keeps to its home and is lent to no one. */
    public void lendTo(@Nullable UUID player)
    {
        borrower = player == null || player.equals(makerId()) || keepsHome() ? null : player;
        if (borrower != null && level() instanceof ServerLevel level)
        {
            var name = AbominationRoster.nameOf(level.getServer(), borrower);
            remember(AbominationMemoir.Moment.LENT, name.isEmpty() ? null : Component.literal(name));
        }
    }

    /** Whether this player may tell it to stay or follow: its maker, or the mate it is lent to. */
    public boolean answersTo(Player player)
    {
        return player.getUUID().equals(makerId()) || player.getUUID().equals(borrower);
    }

    /** On a client, whether this player may arm it, as {@link #answersTo} says on the server. */
    private boolean armedBy(Player player)
    {
        return entityData.get(DATA_MAKER).filter(maker -> maker.getUUID().equals(player.getUUID())).isPresent()
               || entityData.get(DATA_BORROWER).filter(borrower -> borrower.getUUID().equals(player.getUUID())).isPresent();
    }

    /** On a client, whether it is this player's, lent to them, or a mate's. */
    public boolean sidesWith(Player player)
    {
        return armedBy(player) || entityData.get(DATA_MAKER).filter(maker -> Allies.allied(player, maker.getUUID())).isPresent();
    }

    /** Whom it follows and defends: the mate it is lent to, or else its maker, while they are in the game. */
    public @Nullable LivingEntity followed()
    {
        if (borrower == null)
            return getOwner();
        return level() instanceof ServerLevel level ? level.getServer().getPlayerList().getPlayer(borrower) : null;
    }

    /** The deepest of its wounds plated over with lead, which a Metal body keeps. */
    public int patched()
    {
        return entityData.get(DATA_PATCHED);
    }

    public boolean isStaying()
    {
        return movement == MovementStance.STAY;
    }

    public void setStaying(boolean staying)
    {
        setMovement(staying ? MovementStance.STAY : MovementStance.FOLLOW);
    }

    public MovementStance movement()
    {
        return movement;
    }

    /** Whether it keeps by its maker's side: a follower told neither to stay nor to wander. */
    public boolean followsMaker()
    {
        return !keepsHome() && movement == MovementStance.FOLLOW;
    }

    /** Tells it how to keep; told to wander, it roams about where it stands now. */
    public void setMovement(MovementStance movement)
    {
        this.movement = movement;
        wanderCenter = movement == MovementStance.WANDER ? blockPosition() : null;
        if (movement != MovementStance.FOLLOW)
            navigation.stop();
        if (movement == MovementStance.STAY)
            setTarget(null);
    }

    public CombatStance combat()
    {
        return combat != null ? combat : CombatStance.of(design.calling());
    }

    public void setCombat(CombatStance combat)
    {
        this.combat = combat;
        if (combat == CombatStance.PASSIVE)
            setTarget(null);
    }

    /** Whether it would turn on this creature: never its maker, a mate, or a creature of either. */
    public boolean wantsToAttack(LivingEntity target)
    {
        if (target == this || !(level() instanceof ServerLevel level))
            return false;
        var makerId = makerId();
        if (makerId == null)
            return !(target instanceof Player);
        return !RuneAllies.allied(level, makerId, target);
    }

    /**
     * Whether a monster is one to go looking for: an Underway unit asleep off its section's power and a dormant Daedalus mob take no harm, so a creature
     * would only clank at them and wake nothing.
     */
    static boolean stirring(LivingEntity candidate)
    {
        if (Changelings.hostile(candidate))
            return true;
        if (!(candidate instanceof Enemy))
            return false;
        if (candidate instanceof SecurityMob unit)
            return unit.isUnderPressure();
        return !(candidate instanceof VoidMonster monster) || !monster.isDormant();
    }

    @Override
    public boolean canAttack(LivingEntity target)
    {
        return wantsToAttack(target) && super.canAttack(target);
    }

    public boolean shouldFollowMaker()
    {
        var owner = followed();
        return owner != null && indweller == null && followsMaker() && !isPassenger() && !isVehicle() && !owner.isSpectator() && owner.level() == level();
    }

    /** Draws it to its maker's side when it has fallen too far behind, as a tamed animal is. */
    void teleportToMaker(LivingEntity owner)
    {
        var spot = spotBeside(owner.blockPosition());
        if (spot != null)
        {
            snapTo(spot.x, spot.y, spot.z, getYRot(), getXRot());
            navigation.stop();
        }
    }

    /** A free spot a few blocks from this one where it could stand, or null when none was found. */
    public @Nullable Vec3 spotBeside(BlockPos target)
    {
        for (int attempt = 0; attempt < 10; attempt++)
        {
            int dx = random.nextIntBetweenInclusive(-3, 3);
            int dz = random.nextIntBetweenInclusive(-3, 3);
            if (Math.abs(dx) < 2 && Math.abs(dz) < 2)
                continue;
            var pos = target.offset(dx, random.nextIntBetweenInclusive(-1, 1), dz);
            if (canTeleportTo(pos))
                return Vec3.atBottomCenterOf(pos);
        }
        return null;
    }

    private boolean canTeleportTo(BlockPos pos)
    {
        if (WalkNodeEvaluator.getPathTypeStatic(this, pos) != PathType.WALKABLE)
            return false;
        return level().noCollision(this, getBoundingBox().move(pos.subtract(blockPosition())));
    }

    // Guarding --------------------------------------------------------------------------------------------------------

    public boolean isGuardian()
    {
        return design.calling() == Calling.GUARDIAN;
    }

    public boolean isLabourer()
    {
        return design.calling() == Calling.LABOURER;
    }

    /** Whether it keeps to a chime or a post rather than following its maker: a guardian or a labourer. */
    public boolean keepsHome()
    {
        return isGuardian() || isLabourer();
    }

    public @Nullable BlockPos chime()
    {
        return level().isClientSide() ? entityData.get(DATA_CHIME).orElse(null) : chime;
    }

    private void setChime(@Nullable BlockPos chime)
    {
        this.chime = chime;
        entityData.set(DATA_CHIME, Optional.ofNullable(chime));
    }

    /** Unbinds it from its chime, as a body grown back is. */
    public void forgetChime()
    {
        setChime(null);
    }

    /** Binds it to this chime, rung there on a Tending Bell: it keeps to its ring from now on. */
    public void bindChime(WindChimeTile tile)
    {
        setChime(tile.getBlockPos());
        remember(AbominationMemoir.Moment.CHIME);
        post = null;
        labour.forget();
        tile.linked();
    }

    /** Frees it from its chime: it holds its ground where it stands. */
    public void unbindChime()
    {
        setChime(null);
        post = blockPosition();
        labour.forget();
    }

    public LabourBrain labour()
    {
        return labour;
    }

    /** Where it roams while nothing calls it away: a guardian or labourer's home, or where a wanderer was told to wander. */
    public @Nullable Vec3 roamCenter()
    {
        if (keepsHome())
            return home();
        return movement == MovementStance.WANDER && wanderCenter != null ? Vec3.atBottomCenterOf(wanderCenter) : null;
    }

    /** Where a guardian or labourer keeps: under its chime's ring, or at its post. */
    public @Nullable Vec3 home()
    {
        if (chime != null && WindChimes.at(level(), chime) instanceof WindChimeTile tile)
        {
            var ring = tile.ringCenter();
            return new Vec3(ring.x, chime.getY(), ring.z);
        }
        if (chime != null)
            return Vec3.atBottomCenterOf(chime);
        return post == null ? null : Vec3.atBottomCenterOf(post);
    }

    /** How far around its home a guardian fights, and a labourer works. */
    public double ring()
    {
        return design.has(OrganStop.VIGIL) ? AbominationBalance.VIGIL_RING : AbominationBalance.RING;
    }

    /** How far from its home a guardian or labourer chases before giving up. */
    public double guardLeash()
    {
        return Math.max(stats.chaseRange(), ring() + AbominationBalance.GUARD_LEASH_MARGIN);
    }

    /**
     * Let out here, keeps to the chime it was bound to while that still stands within reach, or else holds its ground where it stands. Only a Tending Bell
     * binds it to a chime.
     */
    public void settle(ServerLevel level)
    {
        if (!keepsHome())
            return;
        var tile = chime == null ? null : WindChimes.at(level, chime);
        if (tile != null && tile.ringCenter().distanceTo(position()) <= AbominationBalance.CHIME_REACH)
            post = null;
        else
        {
            setChime(null);
            post = blockPosition();
        }
    }

    /** Forgets its post and work before it is let out somewhere else, keeping its chime for {@link #settle} to weigh. */
    public void unsettle()
    {
        post = null;
        labour.forget();
    }

    // Jars ------------------------------------------------------------------------------------------------------------

    /** Leaves the world for a jar, keeping its maker's place. */
    public void enterJar()
    {
        jarred = true;
        borrower = null;
        remember(AbominationMemoir.Moment.JARRED);
        setTarget(null);
        if (level() instanceof ServerLevel level)
            labour.stop(level);
        navigation.stop();
        discard();
    }

    // Goals -----------------------------------------------------------------------------------------------------------

    @Override
    protected void registerGoals()
    {
        goalSelector.addGoal(0, new WraithBody.Hold(this));
        goalSelector.addGoal(0, new FloatGoal(this)
        {
            @Override
            public boolean canUse()
            {
                return floats() && super.canUse();
            }
        });
        goalSelector.addGoal(1, new AbominationGoals.Ram(this));
        goalSelector.addGoal(1, new BipedArms.Shoot(this));
        goalSelector.addGoal(2, new BipedArms.Strike(this));
        goalSelector.addGoal(3, new AbominationGoals.Labour(this));
        goalSelector.addGoal(3, new AbominationGoals.Graze(this));
        goalSelector.addGoal(4, new AbominationGoals.FollowMaker(this));
        goalSelector.addGoal(4, new AbominationGoals.KeepToChime(this));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 8));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));

        targetSelector.addGoal(1, new AbominationGoals.GuardRing(this));
        targetSelector.addGoal(1, new AbominationGoals.DefendMaker(this));
        targetSelector.addGoal(2, new AbominationGoals.AssistMaker(this));
        targetSelector.addGoal(2, new AbominationGoals.Watch(this));
        targetSelector.addGoal(3, new AbominationGoals.Alarm(this));
        targetSelector.addGoal(4, new AbominationGoals.Hunt(this));
    }

    @Override
    public void setTarget(@Nullable LivingEntity target)
    {
        if (target != null && (indweller != null || !wantsToAttack(target) || isStaying() || combat() == CombatStance.PASSIVE))
            return;
        super.setTarget(target);
    }

    @Override
    protected void customServerAiStep(ServerLevel level)
    {
        super.customServerAiStep(level);
        // Its player's jump goes through its jump control, which swims it up in water as it leaps on land
        if (indweller != null && drive.jump())
            getJumpControl().jump();
        var target = getTarget();
        if (keepsHome())
            guard(level, target);
        else
        {
            // It strays no farther from its maker than its chase allows
            var owner = followed();
            if (owner != null && target != null && target.distanceTo(owner) > stats.chaseRange())
                setTarget(null);
        }
        if (tickCount % REGEN_INTERVAL == 0)
            regenerate();
        if (tickCount % AbominationBalance.PLACE_INTERVAL == 0)
        {
            endBrokenLoan(level);
            lookAtPlace(level);
        }
    }

    /** A loan ends once its maker and the mate are no longer of one covenant: it goes back to its maker. */
    private void endBrokenLoan(ServerLevel level)
    {
        var makerId = makerId();
        if (borrower == null || makerId == null || Covenants.allied(level.getServer(), makerId, borrower))
            return;
        borrower = null;
        if (getOwner() instanceof ServerPlayer owner && followsMaker())
            AbominationTravel.bring(this, owner);
    }

    /** Coming into a dungeon or district for the first time brings its share of a wave there. */
    private void lookAtPlace(ServerLevel level)
    {
        Object place = null;
        if (level.dimension() == VoidDungeons.WORLD_KEY)
            place = DungeonAddress.at(getBlockX(), getBlockZ());
        else if (level.dimension() == VoidDaedalus.WORLD_KEY)
            place = DaedalusReinforcements.districtAt(getBlockX(), getBlockY(), getBlockZ());
        if (place == null || place.equals(lastPlace))
        {
            lastPlace = place;
            return;
        }
        lastPlace = place;
        double share = AbominationBalance.waveShare(design.size());
        if (place instanceof DungeonAddress address)
            DungeonReinforcements.creatureArrives(level.getServer(), getUUID(), share, address);
        else if (place instanceof DistrictPos district)
            DaedalusReinforcements.creatureArrives(level.getServer(), getUUID(), share, district);
    }

    // Stun ------------------------------------------------------------------------------------------------------------

    /** Whether lightning goes to ground through it: a Metal body draws an arc or a ring of current to itself alone. */
    public static boolean isLightningRod(Entity entity)
    {
        return entity instanceof Abomination body && body.isAlive() && body.design.form() == FrameForm.METAL;
    }

    /** Holds it where it stands for this long, or longer if it already was: a Metal body struck by an arc or a ring of current. */
    public void stun(int ticks)
    {
        if (stunGrace > 0)
            return;
        stunTicks = Math.max(stunTicks, ticks);
        remember(AbominationMemoir.Moment.STUNNED);
        entityData.set(DATA_STUNNED, true);
        navigation.stop();
    }

    public boolean isStunned()
    {
        return entityData.get(DATA_STUNNED);
    }

    @Override
    protected boolean isImmobile()
    {
        return super.isImmobile() || isStunned();
    }

    // Horns, spit and senses ------------------------------------------------------------------------------------------

    public boolean isRamming()
    {
        return entityData.get(DATA_RAMMING);
    }

    void setRamming(boolean ramming)
    {
        entityData.set(DATA_RAMMING, ramming);
    }

    boolean ramReady()
    {
        return design.has(AbominationPart.HORNS) && ramCooldown <= 0 && !isStunned() && phase() != WraithPhase.CROSSING;
    }

    void startRamCooldown()
    {
        ramCooldown = AbominationBalance.RAM_COOLDOWN;
    }

    /** The strength of its own blow, without what an upright body's weapon adds: its horns and its spit are no sharper for a sword in its hand. */
    private double ownDamage()
    {
        return getAttributeValue(Attributes.ATTACK_DAMAGE) - (design.biped() ? BipedArms.weaponDamage(getMainHandItem()) : 0);
    }

    /** Strikes a foe with its lowered head, throwing it on along the way it ran. */
    void ramInto(ServerLevel level, LivingEntity foe, Vec3 heading)
    {
        float amount = (float) (ownDamage() * AbominationBalance.RAM_DAMAGE);
        var source = damageSources().mobAttack(this);
        if (foe.hurtServer(level, source, amount))
        {
            foe.knockback(AbominationBalance.ramThrow(design.size()), -heading.x, -heading.z, source, amount);
            foe.push(0, AbominationBalance.RAM_LIFT * (1 - foe.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE)), 0);
            foe.needsSync = true;
            setLastHurtMob(foe);
        }
        playSound(VoidHeartSounds.ABOMINATION_RAM, 1.2F, getVoicePitch());
    }

    /** Whether its ears catch this creature through any wall. */
    public boolean hears(LivingEntity candidate)
    {
        return stats.hearRange() > 0 && distanceTo(candidate) <= stats.hearRange() && CreatureSenses.heard(candidate);
    }

    /** Whether it makes this creature out by eye: in its line of sight, and only with eyes when it is invisible. */
    public boolean sees(LivingEntity candidate)
    {
        return getSensing().hasLineOfSight(candidate) && (!candidate.isInvisible() || design.has(AbominationPart.EYES));
    }

    int searchInterval()
    {
        return design.has(OrganStop.VIGIL) ? AbominationBalance.VIGIL_SEARCH_INTERVAL : AbominationBalance.SEARCH_INTERVAL;
    }

    /** Whether a fellow creature's cry draws it into the fight: a companion's or a guardian's, for a creature of its maker or a mate. */
    boolean answersAlarmOf(Abomination struck)
    {
        var makerId = makerId();
        return !isLabourer() && !isMount() && makerId != null && level() instanceof ServerLevel level && RuneAllies.allied(level, makerId, struck);
    }

    private void weaponsTick(ServerLevel level)
    {
        if (ramCooldown > 0)
            ramCooldown--;
        if (spitCooldown > 0)
            spitCooldown--;
        if (biteCooldown > 0)
            biteCooldown--;
        if (gatherCooldown > 0)
            gatherCooldown--;
        if (indweller != null)
        {
            if (!Indwelling.holds(indweller, this))
                letGo();
            else
            {
                // Sent every tick, so the view its player looks out of keeps up with it
                needsSync = true;
                drivenRamTick(level);
            }
        }
        else if (getControllingPassenger() instanceof Player rider)
            ridden(level, rider);
        else if (design.has(AbominationPart.SPIT) && spitCooldown == 0 && !isStunned() && phase() != WraithPhase.CROSSING && getTarget() instanceof LivingEntity aim && aim.isAlive())
        {
            double distance = distanceTo(aim);
            if (distance >= AbominationBalance.SPIT_MIN && distance <= AbominationBalance.SPIT_MAX && getSensing().hasLineOfSight(aim))
                spitAt(level, aim);
        }
        if (tickCount % AbominationBalance.SENSE_INTERVAL == 0 && (stats.hearRange() > 0 || design.has(AbominationPart.EYES)))
            senseAround(level);
        if (design.has(AbominationPart.BELLOWS))
            Bellows.tick(this, level, bellowHeld);
    }

    /** Whether its player looks out of it and drives it. */
    boolean indwelt()
    {
        return indweller != null;
    }

    @Override
    public void handleEntityEvent(byte event)
    {
        if (event == Bellows.EVENT)
            bellowedAt = tickCount;
        else
            super.handleEntityEvent(event);
    }

    /**
     * On a client, how far its throat sac swells with a bellow, from 0 at rest to 1 at the height of the call.
     */
    public float bellow(float partialTicks)
    {
        float age = tickCount - bellowedAt + partialTicks;
        if (age < 0 || age > AbominationBalance.BELLOWS_RING_TICKS)
            return 0;
        return Mth.sin(age / AbominationBalance.BELLOWS_RING_TICKS * Mth.PI);
    }

    /** On a client, the dull red ring a bellow sends out along the ground to the bellows' reach. */
    private void bellowRing()
    {
        int age = tickCount - bellowedAt;
        if (age < 0 || age > AbominationBalance.BELLOWS_RING_TICKS || age % 2 != 0)
            return;
        double radius = AbominationBalance.bellowsReach(design.size()) * age / AbominationBalance.BELLOWS_RING_TICKS;
        int points = Math.max(10, (int) (radius * 4));
        double turn = random.nextDouble() * Mth.TWO_PI;
        for (int i = 0; i < points; i++)
        {
            double angle = turn + i * Mth.TWO_PI / points;
            level().addParticle(BELLOW_RING, getX() + Math.cos(angle) * radius, getY() + 0.1, getZ() + Math.sin(angle) * radius, 0, 0.01, 0);
        }
    }

    private static final net.minecraft.core.particles.DustParticleOptions BELLOW_RING = new net.minecraft.core.particles.DustParticleOptions(0x7A2228, 1.5F);

    /** Ridden, a horned mount rams what it is sprinted into, and a spitter spits at what its rider strikes. */
    private void ridden(ServerLevel level, Player rider)
    {
        if (isStunned())
            return;
        if (design.has(AbominationPart.HORNS) && ramCooldown == 0 && rider.isSprinting())
        {
            var heading = Vec3.directionFromRotation(0, getYRot());
            var reach = getBoundingBox().move(heading.scale(AbominationBalance.RAM_REACH));
            for (var foe : level.getEntitiesOfClass(LivingEntity.class, reach, foe -> foe != this && foe.isAlive() && !hasPassenger(foe) && wantsToAttack(foe)))
            {
                ramInto(level, foe, heading);
                startRamCooldown();
                break;
            }
        }
        int struckAt = rider.getLastHurtMobTimestamp();
        if (design.has(AbominationPart.SPIT) && spitCooldown == 0 && struckAt != riderStruck && rider.tickCount - struckAt <= RIDER_STRIKE_MEMORY
            && rider.getLastHurtMob() instanceof LivingEntity struck)
        {
            riderStruck = struckAt;
            if (struck.isAlive() && wantsToAttack(struck) && distanceTo(struck) <= AbominationBalance.SPIT_MAX)
                spitAt(level, struck);
        }
    }

    private void spitAt(ServerLevel level, LivingEntity aim)
    {
        var from = spitFrom(Vec3.directionFromRotation(0, yBodyRot));
        double dx = aim.getX() - from.x;
        double dz = aim.getZ() - from.z;
        double flat = Math.sqrt(dx * dx + dz * dz);
        // Aimed above the foe by as much as the gob falls on its way there
        spit(level, from, new Vec3(dx, aim.getY(0.5) - from.y + flat * flat * SPIT_ARC, dz), 2);
    }

    private Vec3 spitFrom(Vec3 forward)
    {
        return getEyePosition().add(forward.multiply(1, 0, 1).normalize().scale(getBbWidth() / 2 + 0.2)).subtract(0, 0.1, 0);
    }

    private void spit(ServerLevel level, Vec3 from, Vec3 toward, float inaccuracy)
    {
        var gob = new AcidGob(level, this, from, (float) (ownDamage() * AbominationBalance.SPIT_DAMAGE), design.size().ordinal());
        gob.shoot(toward.x, toward.y, toward.z, AbominationBalance.SPIT_SPEED, inaccuracy);
        level.addFreshEntity(gob);
        playSound(VoidHeartSounds.ABOMINATION_SPIT, 1, getVoicePitch());
        spitCooldown = AbominationBalance.SPIT_INTERVAL;
    }

    /** Tells the player it follows what its eyes and ears take in, when that changes or the player comes or goes. */
    private void senseAround(ServerLevel level)
    {
        // Whoever looks out of it sees what it senses, however far their body stands
        var indwelling = indweller == null ? null : level.getServer().getPlayerList().getPlayer(indweller);
        var player = indwelling != null ? indwelling
                : followed() instanceof ServerPlayer followed && followed.level() == level && followed.distanceTo(this) <= AbominationBalance.SENSE_SHOWN_RANGE
                ? followed : null;
        var now = player == null ? List.<Integer>of() : CreatureSenses.sense(level, this);
        if (sensedFor != null && sensedFor != player && !sensed.isEmpty())
            CreatureSenses.send(sensedFor, this, List.of());
        if (player != null && (player != sensedFor || !now.equals(sensed)))
            CreatureSenses.send(player, this, now);
        sensed = now;
        sensedFor = player;
    }

    private void guard(ServerLevel level, @Nullable LivingEntity target)
    {
        if (tickCount % CHIME_CHECK_INTERVAL == 0)
        {
            if (chime != null && WindChimes.gone(level, chime))
                setChime(null);
            if (chime == null && post == null)
                post = blockPosition();
        }
        var home = home();
        if (target != null && home != null && target.position().distanceTo(home) > guardLeash())
        {
            setTarget(null);
            target = null;
        }
        // A guardian's chime turns fast and rings out while it fights
        if (isGuardian() && target != null && chime != null && tickCount % ALARM_INTERVAL == 0 && WindChimes.at(level, chime) instanceof WindChimeTile tile)
            tile.alarm();
    }

    private void regenerate()
    {
        if (stats.regen() <= 0 || getHealth() >= getMaxHealth())
            return;
        mending += stats.regenPerSecond(design.form(), grounded()) * REGEN_INTERVAL / 20D;
        if (mending >= 1)
        {
            heal((float) Math.floor(mending));
            mending -= Math.floor(mending);
        }
    }

    /** Whether an Earth body stands on stone or soil, which it mends faster on. */
    private boolean grounded()
    {
        if (!onGround())
            return false;
        var below = level().getBlockState(getBlockPosBelowThatAffectsMyMovement());
        return below.is(BlockTags.BASE_STONE_OVERWORLD) || below.is(BlockTags.BASE_STONE_NETHER) || below.is(BlockTags.SUBSTRATE_OVERWORLD)
               || below.is(BlockTags.STONE_BRICKS) || below.is(BlockTags.SAND) || below.is(VoidHeartTags.EARTH_GROUND);
    }

    // Moving ----------------------------------------------------------------------------------------------------------

    public boolean isMount()
    {
        return design.calling() == Calling.MOUNT;
    }

    /** How many riders it carries: one on a Medium mount and two on a Large, none without a saddle back or upright. */
    public int seats()
    {
        if (!isMount() || design.biped() || !design.has(AbominationPart.SADDLE_BACK))
            return 0;
        return switch (design.size())
        {
            case SMALL -> 0;
            case MEDIUM -> 1;
            case LARGE -> 2;
        };
    }

    /** Whether its saddle bears a rider in the Void Armor, which only a Large body's does. */
    public boolean bearsFrame()
    {
        return seats() > 0 && design.size() == FrameSize.LARGE;
    }

    /** How far its wings are spread, from 0 folded to 1 open. */
    public float wingSpread(float partialTick)
    {
        return Mth.lerp(partialTick, wingSpreadO, wingSpread);
    }

    /** Whether its wings open where it stands, so it flies ridden and glides unridden. */
    public boolean wingsOpen()
    {
        return design.has(AbominationPart.WINGS) && !WingFold.folds(level().dimension().identifier()) && !StolenLift.dropped(this);
    }

    /** Whether it keeps to the surface of water: all but Metal without fins, which sinks and walks the bottom. */
    boolean floats()
    {
        return design.form() != FrameForm.METAL || design.has(AbominationPart.FINS);
    }

    /** Whether a rider flies it, so it moves where they look and gravity lets it be. */
    public boolean flying()
    {
        return (getControllingPassenger() instanceof Player || indweller != null) && wingsOpen() && !isInWater();
    }

    /** Open wings carry a rider through the air, so the server's float check, which kicks for flying, leaves the rider be, as it does a happy ghast's. */
    @Override
    public boolean isFlyingVehicle()
    {
        return wingsOpen();
    }

    @Override
    public boolean canBreatheUnderwater()
    {
        return design.has(AbominationPart.FINS) || design.form() == FrameForm.METAL || super.canBreatheUnderwater();
    }

    @Override
    public boolean dismountsUnderwater()
    {
        return !design.has(AbominationPart.FINS);
    }

    @Override
    public boolean onClimbable()
    {
        return climbing || super.onClimbable();
    }

    @Override
    public boolean causeFallDamage(double fallDistance, float damageModifier, DamageSource damageSource)
    {
        // Open wings break its fall and its riders'
        if (wingsOpen())
            return false;
        GravenHide.landed(this, fallDistance);
        return super.causeFallDamage(fallDistance, damageModifier, damageSource);
    }

    /** A body its maker dismissed dies the moment it is found loaded; whether it did. */
    public boolean dieIfDismissed(ServerLevel level)
    {
        if (!isAlive() || !AbominationRoster.get(level.getServer()).doomed(getUUID()))
            return false;
        ejectPassengers();
        kill(level);
        return true;
    }

    /**
     * Gives it a name, cleaned as {@link AbominationRoster#cleanName} has it, or takes its name away if that leaves it blank. A name given from the organ
     * while it was away is dropped, this one being the newer.
     */
    public void rename(String name)
    {
        var clean = AbominationRoster.cleanName(name);
        setCustomName(clean.isEmpty() ? null : Component.literal(clean));
        if (level() instanceof ServerLevel level)
        {
            AbominationRoster.get(level.getServer()).takeName(getUUID());
            sight(false);
            if (!clean.isEmpty())
                remember(AbominationMemoir.Moment.NAMED, Component.literal(clean));
        }
    }

    /** Takes the name its maker gave it from the organ while it was away, if any. */
    private void takeGivenName(ServerLevel level)
    {
        AbominationRoster.get(level.getServer()).takeName(getUUID()).ifPresent(this::rename);
    }

    @Override
    public void tick()
    {
        if (unborn && !level().isClientSide())
        {
            unborn = false;
            remember(AbominationMemoir.Moment.BREATH);
        }
        if (level() instanceof ServerLevel level && tickCount % DISMISSAL_CHECK_INTERVAL == 0)
        {
            if (dieIfDismissed(level))
                return;
            takeGivenName(level);
            // One dying has no more of its life to tell, or a fallow one would carry it into the next
            if (isAlive())
                lookBack(level);
            GravenHide.show(level, this);
        }
        // Its graft works whether it thinks or not, a body held still included
        if (level() instanceof ServerLevel level && isAlive())
            Grafts.tick(level, this);
        if (!level().isClientSide() && stunTicks > 0 && --stunTicks == 0)
        {
            entityData.set(DATA_STUNNED, false);
            stunGrace = AbominationBalance.STUN_GRACE_TICKS;
        }
        else if (stunGrace > 0)
            stunGrace--;
        super.tick();
        // Ridden, the server only sees how far down its rider's client brought it and never that it flew, so every descent would add up to one deadly fall,
        // struck once its wings fold
        if (wingsOpen())
            resetFallDistance();
        if (!level().isClientSide())
        {
            entityData.set(DATA_MAKER, Optional.ofNullable(maker));
            entityData.set(DATA_BORROWER, borrower == null ? Optional.empty() : Optional.of(EntityReference.of(borrower)));
        }
        if (level() instanceof ServerLevel level && isAlive())
        {
            if (WraithBody.isWraith(this))
                wraith.tick(level);
            weaponsTick(level);
            for (var part : design.parts())
                if (part.behaviour() != null)
                    part.behaviour().tick(this);
        }
        // A fed Glow graft sheds light off its back as motes
        if (level().isClientSide() && graftFed() && design.graft() != null
            && design.graft().expressed(net.voxelindustry.voidheart.common.content.glebe.Locus.YIELD) == net.voxelindustry.voidheart.common.content.glebe.Allele.GLOW
            && random.nextInt(4) == 0)
            level().addParticle(ParticleTypes.GLOW, getRandomX(0.6), getY() + getBbHeight() * (0.6 + random.nextDouble() * 0.4), getRandomZ(0.6),
                    0, 0.02, 0);
        if (level().isClientSide())
            bellowRing();
        if (level().isClientSide() && WraithBody.isWraith(this))
            wraith.clientTick();
        if (level().isClientSide() && isStunned() && random.nextInt(2) == 0)
            level().addParticle(ParticleTypes.ELECTRIC_SPARK, getRandomX(0.7), getY() + random.nextDouble() * getBbHeight(), getRandomZ(0.7),
                    (random.nextDouble() - 0.5) * 0.2, random.nextDouble() * 0.15, (random.nextDouble() - 0.5) * 0.2);
        climbing = design.has(AbominationPart.HOOKED_LEGS) && horizontalCollision;
        if (tickCount % AbominationBalance.SIGHTING_INTERVAL == 1 && isAlive())
            sight(false);
        if (level().isClientSide())
        {
            // Wings open once it leaves the ground and fold as it lands
            wingSpreadO = wingSpread;
            float target = wingsOpen() && !onGround() && !isInWater() ? 1 : 0;
            wingSpread += Mth.clamp(target - wingSpread, -WING_FOLD_STEP, WING_FOLD_STEP);
        }
        // Its riders keep their breath while it swims, from the moment it enters the water, whoever sits on a Void Armor's shoulder too
        if (!level().isClientSide() && design.has(AbominationPart.FINS) && isVehicle() && isInWater())
            for (var passenger : getIndirectPassengers())
                if (passenger instanceof LivingEntity rider)
                {
                    var breath = rider.getEffect(MobEffects.BREATH_OF_THE_NAUTILUS);
                    if (breath == null || breath.getDuration() <= 20)
                        rider.addEffect(new MobEffectInstance(MobEffects.BREATH_OF_THE_NAUTILUS, 60, 0, true, false, true));
                }
    }

    @Override
    public void travel(Vec3 input)
    {
        // Its crossing moves it
        if (phase() == WraithPhase.CROSSING)
            return;
        if (indweller != null && !level().isClientSide())
            input = indweltInput();
        if (flying())
        {
            travelFlying(input, getSpeed());
            resetFallDistance();
            return;
        }
        super.travel(input);
        // Unridden, open wings slow its fall to a glide
        if (wingsOpen() && !onGround() && !isInWater() && getDeltaMovement().y < -AbominationBalance.GLIDE_FALL)
        {
            var motion = getDeltaMovement();
            setDeltaMovement(motion.x, -AbominationBalance.GLIDE_FALL, motion.z);
        }
    }

    @Override
    protected void travelInWater(Vec3 input, double baseGravity, boolean isFalling, double oldY)
    {
        // A ridden finned mount swims where its rider looks, neither sinking nor rising on its own
        if (design.has(AbominationPart.FINS) && (getControllingPassenger() instanceof Player || indweller != null))
        {
            moveRelative(getSpeed(), input);
            move(MoverType.SELF, getDeltaMovement());
            setDeltaMovement(getDeltaMovement().scale(0.9));
            return;
        }
        super.travelInWater(input, baseGravity, isFalling, oldY);
    }

    /** Metal without fins goes through water as through air: it drops to the floor and walks it. */
    @Override
    protected boolean shouldTravelInFluid(FluidState fluid)
    {
        return (floats() || !fluid.is(FluidTags.WATER)) && super.shouldTravelInFluid(fluid);
    }

    @Override
    public boolean isPushedByFluid()
    {
        return floats() && super.isPushedByFluid();
    }

    // Riding ----------------------------------------------------------------------------------------------------------

    /** Whether this player may ride it: its maker or a mate of theirs. */
    public boolean mayRide(Player player)
    {
        var makerId = makerId();
        if (makerId == null || player.getUUID().equals(makerId))
            return true;
        return level() instanceof ServerLevel level && RuneAllies.allied(level, makerId, player);
    }

    @Override
    protected boolean canAddPassenger(Entity passenger)
    {
        return indweller == null && getPassengers().size() < seats();
    }

    @Override
    public @Nullable LivingEntity getControllingPassenger()
    {
        // Through a wall it goes where it was driven, moved by the server alone
        if (phase() == WraithPhase.CROSSING)
            return null;
        return seats() > 0 && getFirstPassenger() instanceof Player player ? player : super.getControllingPassenger();
    }

    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float scale)
    {
        // The rider sits on its back; on a Large frame the second sits behind the first
        float forward = 0;
        if (getPassengers().size() > 1)
            forward = getPassengers().indexOf(passenger) == 0 ? 0.2F : -0.45F;
        return new Vec3(0, dimensions.height() * 0.92F, forward * scale).yRot(-getYRot() * Mth.DEG_TO_RAD);
    }

    @Override
    protected void addPassenger(Entity passenger)
    {
        super.addPassenger(passenger);
        if (passenger instanceof Player)
            remember(AbominationMemoir.Moment.RIDDEN, passenger.getName());
        navigation.stop();
        setTarget(null);
    }

    @Override
    protected Vec3 getRiddenInput(Player controller, Vec3 selfInput)
    {
        // Stunned, it carries its rider nowhere
        if (isStunned())
            return Vec3.ZERO;
        if (flying() || isInWater() && design.has(AbominationPart.FINS))
        {
            // Where the rider looks, as a happy ghast or a nautilus goes; jump rises
            float forward = 0;
            float up = 0;
            if (controller.zza != 0)
            {
                forward = Mth.cos(controller.getXRot() * Mth.DEG_TO_RAD);
                up = -Mth.sin(controller.getXRot() * Mth.DEG_TO_RAD);
                if (controller.zza < 0)
                {
                    forward *= -0.5F;
                    up *= -0.5F;
                }
            }
            if (controller.isJumping())
                up += 0.5F;
            return new Vec3(controller.xxa * 0.5F, up, forward);
        }
        float forward = controller.zza <= 0 ? controller.zza * 0.25F : controller.zza;
        return new Vec3(controller.xxa * 0.5F, 0, forward);
    }

    @Override
    protected void tickRidden(Player controller, Vec3 riddenInput)
    {
        super.tickRidden(controller, riddenInput);
        setRot(controller.getYRot(), controller.getXRot() * 0.5F);
        yRotO = yBodyRot = yHeadRot = getYRot();
        // On the ground a rider's jump makes it leap
        if (isLocalInstanceAuthoritative() && controller.isJumping() && onGround() && !flying() && !isInWater() && !isStunned())
        {
            var motion = getDeltaMovement();
            setDeltaMovement(motion.x, AbominationBalance.MOUNT_JUMP, motion.z);
            needsSync = true;
        }
    }

    @Override
    protected float getRiddenSpeed(Player controller)
    {
        if (flying())
            return (float) stats.flySpeed();
        if (isInWater() && design.has(AbominationPart.FINS))
            return (float) stats.swimSpeed();
        return (float) getAttributeValue(Attributes.MOVEMENT_SPEED);
    }

    // Indwelling ------------------------------------------------------------------------------------------------------

    public @Nullable UUID indweller()
    {
        return indweller;
    }

    /** A player now looks out of it and drives it: it drops what it was doing and its goals rest until they let go. */
    public void indwell(ServerPlayer player)
    {
        indweller = player.getUUID();
        remember(AbominationMemoir.Moment.INDWELT, player.getName());
        drive = new IndwellingPayloads.Drive(0, 0, false, false, getYRot(), getXRot());
        setTarget(null);
        navigation.stop();
        updateControlFlags();
    }

    /** Its player let go: it takes up again what it was told to do. */
    public void letGo()
    {
        indweller = null;
        drive = IndwellingPayloads.Drive.STILL;
        if (drivenRam > 0)
        {
            drivenRam = 0;
            setRamming(false);
            startRamCooldown();
        }
        setXRot(0);
        updateControlFlags();
    }

    public void drive(IndwellingPayloads.Drive drive)
    {
        this.drive = drive;
    }

    /** What its player can do through it, on the first slots of their hotbar. */
    public List<IndwellingRules.Action> indwellingBar()
    {
        return IndwellingRules.bar(design.has(AbominationPart.HORNS), design.has(AbominationPart.SPIT), isLabourer());
    }

    @Override
    protected void updateControlFlags()
    {
        super.updateControlFlags();
        // Driven by a player, its goals neither move nor turn it, nor pick its foes
        boolean free = indweller == null;
        if (!free)
        {
            goalSelector.setControlFlag(Goal.Flag.MOVE, false);
            goalSelector.setControlFlag(Goal.Flag.JUMP, false);
            goalSelector.setControlFlag(Goal.Flag.LOOK, false);
        }
        targetSelector.setControlFlag(Goal.Flag.TARGET, free);
    }

    /** Where its player drives it, as a rider steers a mount: where they look when it flies or swims, else along the ground. */
    private Vec3 indweltInput()
    {
        setYRot(drive.yaw());
        setXRot(drive.pitch() * 0.5F);
        yBodyRot = yHeadRot = drive.yaw();
        if (drivenRam > 0)
            yBodyRot = yHeadRot = (float) (Math.atan2(drivenHeading.z, drivenHeading.x) * (180 / Math.PI)) - 90;
        if (isStunned() || drivenRam > 0)
            return Vec3.ZERO;
        boolean swims = isInWater() && design.has(AbominationPart.FINS);
        float speed = flying() ? (float) stats.flySpeed() : swims ? (float) stats.swimSpeed() : (float) getAttributeValue(Attributes.MOVEMENT_SPEED);
        if (drive.sprint() && !flying())
            speed *= (float) IndwellingRules.SPRINT_SPEED;
        setSpeed(speed);
        if (flying() || swims)
        {
            float forward = 0;
            float up = 0;
            if (drive.forward() != 0)
            {
                forward = Mth.cos(drive.pitch() * Mth.DEG_TO_RAD);
                up = -Mth.sin(drive.pitch() * Mth.DEG_TO_RAD);
                if (drive.forward() < 0)
                {
                    forward *= -0.5F;
                    up *= -0.5F;
                }
            }
            if (drive.jump())
                up += 0.5F;
            return new Vec3(drive.strafe() * 0.5F, up, forward);
        }
        return new Vec3(drive.strafe() * 0.5F, 0, drive.forward() <= 0 ? drive.forward() * 0.5F : drive.forward());
    }

    /**
     * Takes an action its player picked, at what they aim at if it suits; returns how long before it can be taken again, or 0 when it could not be taken.
     */
    public int actIndwelt(ServerLevel level, IndwellingRules.Action action, @Nullable Entity aimed)
    {
        if (isStunned() || phase() == WraithPhase.CROSSING)
            return 0;
        switch (action)
        {
            case BITE ->
            {
                if (biteCooldown > 0)
                    return 0;
                // An upright body swings what it holds, at its pace
                int interval = design.biped() || WraithBody.isWraith(this) ? BipedArms.blowInterval(this) : IndwellingRules.BITE_INTERVAL;
                biteCooldown = interval;
                if (design.biped())
                    swingForAttack(InteractionHand.MAIN_HAND);
                var foe = biteTarget(level, aimed);
                if (foe != null)
                    doHurtTarget(level, foe);
                return interval;
            }
            case RAM ->
            {
                if (!ramReady() || drivenRam > 0 || !onGround())
                    return 0;
                drivenRam = IndwellingRules.RAM_RUN;
                drivenHeading = Vec3.directionFromRotation(0, drive.yaw());
                setRamming(true);
                playSound(voice().hurt(), 1, getVoicePitch() * 0.8F);
                return IndwellingRules.RAM_RUN + AbominationBalance.RAM_COOLDOWN;
            }
            case SPIT ->
            {
                if (!design.has(AbominationPart.SPIT) || spitCooldown > 0)
                    return 0;
                var look = Vec3.directionFromRotation(drive.pitch(), drive.yaw());
                spit(level, spitFrom(look), look.add(0, 0.05, 0), 0.5F);
                return AbominationBalance.SPIT_INTERVAL;
            }
            case GATHER ->
            {
                if (!isLabourer() || gatherCooldown > 0)
                    return 0;
                gatherCooldown = IndwellingRules.GATHER_INTERVAL;
                gather(level);
                return IndwellingRules.GATHER_INTERVAL;
            }
            default ->
            {
                return 0;
            }
        }
    }

    /** What its player's bite lands on: what they aim at within its reach, or else the nearest foe in reach before it. */
    private @Nullable LivingEntity biteTarget(ServerLevel level, @Nullable Entity aimed)
    {
        if (aimed instanceof LivingEntity living && bites(living))
            return living;
        var look = Vec3.directionFromRotation(0, drive.yaw());
        LivingEntity best = null;
        double bestDistance = Double.MAX_VALUE;
        for (var foe : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(getBbWidth() + 2), this::bites))
        {
            var toward = foe.position().subtract(position()).multiply(1, 0, 1);
            double distance = toward.length();
            if (distance > 1.0E-3 && toward.scale(1 / distance).dot(look) < 0.5)
                continue;
            if (distance < bestDistance)
            {
                best = foe;
                bestDistance = distance;
            }
        }
        return best;
    }

    private boolean bites(LivingEntity foe)
    {
        return foe != this && foe.isAlive() && !foe.getUUID().equals(indweller) && wantsToAttack(foe) && isWithinMeleeAttackRange(foe);
    }

    /** A ram its player drove it into runs on along its line until it strikes a foe or a wall, or gives out. */
    private void drivenRamTick(ServerLevel level)
    {
        if (drivenRam <= 0)
            return;
        drivenRam--;
        var motion = getDeltaMovement();
        setDeltaMovement(drivenHeading.x * AbominationBalance.RAM_SPEED, motion.y, drivenHeading.z * AbominationBalance.RAM_SPEED);
        for (var foe : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(0.4),
                foe -> foe != this && foe.isAlive() && !foe.getUUID().equals(indweller) && wantsToAttack(foe)))
        {
            ramInto(level, foe, drivenHeading);
            drivenRam = 0;
            break;
        }
        if (horizontalCollision && drivenRam < IndwellingRules.RAM_RUN - 1)
            drivenRam = 0;
        if (drivenRam == 0)
        {
            setRamming(false);
            startRamCooldown();
            // Cut short by a foe or a wall, the cooldown starts sooner than its player's bar was told
            Indwelling.spent(level, this, IndwellingRules.Action.RAM, AbominationBalance.RAM_COOLDOWN);
        }
    }

    /** A labourer takes up the loose things around it into what it carries, to haul to its depot once let go. */
    private void gather(ServerLevel level)
    {
        boolean took = false;
        for (var item : level.getEntitiesOfClass(ItemEntity.class, getBoundingBox().inflate(IndwellingRules.GATHER_REACH), ItemEntity::isAlive))
        {
            int before = item.getItem().getCount();
            var left = Load.add(labour.load(), item.getItem().copy());
            if (left.getCount() == before)
                continue;
            took = true;
            if (left.isEmpty())
                item.discard();
            else
                item.setItem(left);
        }
        if (took)
            playSound(SoundEvents.ITEM_PICKUP, 0.6F, 0.6F + random.nextFloat() * 0.3F);
    }

    @Override
    public float getViewYRot(float partialTick)
    {
        var view = VIEW;
        return view != null && view.sees(this) ? view.yRot(partialTick) : super.getViewYRot(partialTick);
    }

    @Override
    public float getViewXRot(float partialTick)
    {
        var view = VIEW;
        return view != null && view.sees(this) ? view.xRot(partialTick) : super.getViewXRot(partialTick);
    }

    // Harm ------------------------------------------------------------------------------------------------------------

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount)
    {
        if (WraithBody.isWraith(this) && wraith.slips(level, source, amount))
            return false;
        float dealt = (float) (amount * taken(source));
        float before = getHealth();
        boolean hurt = super.hurtServer(level, source, dealt);
        // A snowball lands without wounding
        boolean wounded = hurt && getHealth() < before;
        if (hurt)
            GravenHide.hurt(level, this, source, before, getHealth());
        if (wounded && isAlive())
        {
            remember(AbominationMemoir.Moment.STRUCK, source.getEntity() == null ? null : source.getEntity().getName());
            if (getHealth() <= getMaxHealth() * AbominationBalance.BRINK_REMEMBERED)
                remember(AbominationMemoir.Moment.BRINK);
        }
        if (hurt)
            Grafts.struckBy(level, this);
        // Its spines prick whatever struck it in reach, never a rider, a mate or their creatures
        if (hurt && stats.spinesShare() > 0 && source.isDirect() && source.getEntity() instanceof LivingEntity striker && striker != this
            && !source.is(DamageTypeTags.IS_PROJECTILE) && !source.is(DamageTypeTags.IS_EXPLOSION) && !source.is(DamageTypes.THORNS) && wantsToAttack(striker))
            striker.hurtServer(level, damageSources().thorns(this), (float) (dealt * stats.spinesShare()));
        return hurt;
    }

    /** A horned mount's rider may sprint it, to ram what it runs into, and a Wraith's, to go through a wall. */
    @Override
    public boolean canSprint()
    {
        return isMount() && (design.has(AbominationPart.HORNS) || design.form() == FrameForm.WRAITH);
    }

    private double taken(DamageSource source)
    {
        if (source.is(DamageTypeTags.IS_FIRE))
            return stats.fireTaken();
        if (source.is(MalignantBoulder.MAGIC))
            return stats.magicTaken();
        // Blows and arrows: whatever struck it, short of an explosion
        if (source.getDirectEntity() != null && !source.is(DamageTypeTags.IS_EXPLOSION))
            return stats.physicalTaken();
        return 1;
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target)
    {
        float before = target instanceof LivingEntity living ? living.getHealth() : 0;
        boolean hurt = super.doHurtTarget(level, target);
        if (hurt)
            playSound(design.biped() ? SoundEvents.PLAYER_ATTACK_STRONG : VoidHeartSounds.ABOMINATION_BITE, 1, getVoicePitch());
        if (hurt && stats.biteMend() > 0 && target instanceof LivingEntity living)
            heal((float) (Math.max(0, before - living.getHealth()) * stats.biteMend()));
        if (hurt && target instanceof LivingEntity living)
            Grafts.struck(level, this, living);
        if (hurt && target instanceof LivingEntity living)
            for (var part : design.parts())
                if (part.behaviour() != null)
                    part.behaviour().struck(this, living);
        return hurt;
    }

    @Override
    public boolean killedEntity(ServerLevel level, LivingEntity entity, DamageSource source)
    {
        if (stats.killMend() > 0)
            heal((float) (getMaxHealth() * stats.killMend()));
        Grafts.killed(this);
        remember(AbominationMemoir.Moment.KILL, entity.getName());
        if (entity.getType().builtInRegistryHolder().is(VoidHeartTags.SHRUGS_OFF_CREATURES) || entity.getType().builtInRegistryHolder().is(VoidHeartTags.MOBS_BOSSES))
            remember(AbominationMemoir.Moment.GREAT_KILL, entity.getName());
        return super.killedEntity(level, entity, source);
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand)
    {
        var stack = player.getItemInHand(hand);
        // A ripe graft's fruit is taken by hand, its sap with a bottle, by its maker or a mate, before a mount is mounted
        if ((answersTo(player) || (makerId() != null && mayRide(player))) && Grafts.take(this, player, stack))
            return InteractionResult.SUCCESS;
        // A mount takes its maker or a mate on an empty hand, while it has a seat free
        if (stack.isEmpty() && !player.isSecondaryUseActive() && seats() > 0 && canAddPassenger(player) && !isPassenger())
        {
            if (!level().isClientSide() && mayRide(player) && ArmorWear.wearing(player) && !bearsFrame())
                player.sendOverlayMessage(Component.translatable("voidheart.abomination.framed"));
            else if (!level().isClientSide() && mayRide(player))
            {
                setMovement(MovementStance.FOLLOW);
                player.startRiding(this);
            }
            return InteractionResult.SUCCESS;
        }
        // A Graven Mark is eaten into its hide, and salt scours one out, by its maker or a mate
        if (GravenHide.handles(stack))
        {
            var graven = GravenHide.use(player, this, stack);
            if (graven != InteractionResult.PASS)
                return graven;
        }
        // Nourishing sap mends what mends by itself, for its maker, a mate or whoever has it on loan
        if (answersTo(player) || (makerId() != null && Allies.allied(player, makerId())))
        {
            var sap = SapUses.nourishes(stack) ? stack
                    : player.isSecondaryUseActive() || getHealth() >= getMaxHealth() || !SapUses.feeds(design) ? ItemStack.EMPTY
                    : ArmorHotbar.fromPack(player, SapUses::nourishes);
            if (!sap.isEmpty())
            {
                boolean feeds = SapUses.feeds(design);
                if (!level().isClientSide())
                {
                    if (!feeds || getHealth() >= getMaxHealth())
                        player.sendOverlayMessage(Component.translatable("voidheart.abomination.sap." + (feeds ? "whole" : "never")));
                    else
                    {
                        heal(SapUses.mended(getHealth(), getMaxHealth()) - getHealth());
                        playSound(SoundEvents.HONEY_DRINK.value(), 0.8F, 0.7F + random.nextFloat() * 0.2F);
                        ((ServerLevel) level()).sendParticles(ParticleTypes.HAPPY_VILLAGER, getX(), getY(0.6), getZ(), 8, getBbWidth() * 0.4, getBbHeight() * 0.3,
                                getBbWidth() * 0.4, 0);
                        if (!player.hasInfiniteMaterials())
                            SapUses.useUp(sap, player);
                    }
                }
                return InteractionResult.SUCCESS;
            }
        }
        // Its player's client claims the click that arms it, or it would go on to use the item held and then try the off hand
        if (level().isClientSide() && design.biped() && !player.isSecondaryUseActive() && armedBy(player)
            && (BipedArms.give(this, player, hand) || stack.isEmpty() && BipedArms.take(this, player, hand)))
            return InteractionResult.SUCCESS;
        if (!answersTo(player))
            return super.mobInteract(player, hand);
        if (design.biped() && !player.isSecondaryUseActive() && BipedArms.give(this, player, hand))
            return InteractionResult.SUCCESS;

        // A Void Armor's wearer holds only its racks, so the frame reaches into their pack for a nugget, unless they sneak to ask how it stands
        var nugget = design.form() != FrameForm.METAL || getHealth() >= getMaxHealth() ? ItemStack.EMPTY
                : stack.is(AbominationContent.LISTLESS_LEAD_NUGGET) ? stack
                : player.isSecondaryUseActive() ? ItemStack.EMPTY
                : ArmorHotbar.fromPack(player, carried -> carried.is(AbominationContent.LISTLESS_LEAD_NUGGET));
        if (!nugget.isEmpty())
        {
            if (!level().isClientSide())
            {
                entityData.set(DATA_PATCHED, Wounds.patchedAfter(patched(), getHealth(), getMaxHealth()));
                heal((float) (getMaxHealth() * AbominationBalance.METAL_PATCH));
                nugget.consume(1, player);
                playSound(SoundEvents.IRON_GOLEM_REPAIR, 1, 0.8F + random.nextFloat() * 0.3F);
            }
            return InteractionResult.SUCCESS;
        }
        // A sneaking touch tells where it keeps and how it fights; a Tending Bell changes either
        if (stack.isEmpty() && player.isSecondaryUseActive())
        {
            if (!level().isClientSide())
                player.sendOverlayMessage(standing());
            return InteractionResult.SUCCESS;
        }
        if (stack.isEmpty() && design.biped() && BipedArms.take(this, player, hand))
            return InteractionResult.SUCCESS;
        return super.mobInteract(player, hand);
    }

    /** Where it keeps and how it fights, in a line for its maker. */
    public Component standing()
    {
        Component keeping;
        if (keepsHome())
        {
            var role = isGuardian() ? "guards" : "labours";
            keeping = chime != null
                    ? Component.translatable("voidheart.abomination." + role + "_chime", chime.getX(), chime.getY(), chime.getZ())
                    : Component.translatable("voidheart.abomination." + role + "_post");
        }
        else
            keeping = Component.translatable("voidheart.abomination.movement." + movement.getSerializedName());
        return Component.translatable("voidheart.abomination.standing", keeping,
                Component.translatable("voidheart.abomination.combat." + combat().getSerializedName()));
    }

    // Death -----------------------------------------------------------------------------------------------------------

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean killedByPlayer)
    {
        super.dropCustomDeathLoot(level, source, killedByPlayer);
        // Part of its frame stays behind
        var remains = switch (design.form().kind())
        {
            case null -> design.form().behaviour().remains();
            case FLESH -> Items.ROTTEN_FLESH;
            case EARTH -> Items.CLAY_BALL;
            case METAL -> AbominationContent.LISTLESS_LEAD_NUGGET;
            case WRAITH -> Items.BONE;
        };
        int count = 1 + random.nextInt(2) + design.size().ordinal() * 2;
        spawnAtLocation(level, new ItemStack(remains, count));
        // What a labourer carried falls with it
        for (var carried : labour.load().removeAllItems())
            spawnAtLocation(level, carried);
    }

    /** Kills it for a reason no blow would tell, which its maker's covenant is told in its place. */
    public void perish(ServerLevel level, Component cause)
    {
        perishing = cause;
        kill(level);
    }

    @Override
    public void die(DamageSource source)
    {
        // Read first, as dying forgets the blows it took
        // A dismissed one's covenant heard of it as it was dismissed
        if (!isRemoved() && !dead && maker != null && level() instanceof ServerLevel level && !AbominationRoster.get(level.getServer()).doomed(getUUID()))
            AbominationDeaths.lost(level, maker.getUUID(), this, perishing != null ? perishing : getCombatTracker().getDeathMessage());
        super.die(source);
        if (indweller != null && level() instanceof ServerLevel level)
            Indwelling.died(level, this);
    }

    // Memories --------------------------------------------------------------------------------------------------------

    /** Keeps the first moment of each kind in its maker's roster, to be told once it is dead, see {@link AbominationMemoir}. */
    public void remember(AbominationMemoir.Moment moment, @Nullable Component detail)
    {
        if (level() instanceof ServerLevel level && maker != null)
            AbominationRoster.get(level.getServer()).remember(maker.getUUID(), getUUID(),
                    new AbominationMemoir.Event(moment, level.getGameTime(), Optional.ofNullable(detail)));
    }

    public void remember(AbominationMemoir.Moment moment)
    {
        remember(moment, null);
    }

    /** Remembers what no single call tells: seeing its maker, a name tag's name, where it has come and how long it has lived. */
    private void lookBack(ServerLevel level)
    {
        if (maker == null)
            return;
        var roster = AbominationRoster.get(level.getServer());
        // One made before its life was kept saw its maker, and was named, long ago
        boolean kept = roster.remembers(getUUID(), AbominationMemoir.Moment.BREATH);
        // A name tag names it without a call of its own
        if (kept && getCustomName() != null)
            remember(AbominationMemoir.Moment.NAMED, Component.literal(getCustomName().getString()));
        if (kept && !roster.remembers(getUUID(), AbominationMemoir.Moment.MAKER)
            && getOwner() instanceof Player owner && owner.level() == level && distanceTo(owner) <= AbominationBalance.MAKER_SEEN && hasLineOfSight(owner))
            remember(AbominationMemoir.Moment.MAKER, owner.getName());
        var arrival = AbominationMemoir.arrival(level.dimension());
        if (arrival != null)
            remember(arrival);
        if (born < 0)
            return;
        long age = level.getGameTime() - born;
        if (age >= AbominationMemoir.WEARY)
            remember(AbominationMemoir.Moment.WEARY);
        if (age >= AbominationMemoir.OLD)
            remember(AbominationMemoir.Moment.OLD);
    }

    /** The creatures of a player who dies before their eyes remember it. */
    static void watchMakers()
    {
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) ->
        {
            if (entity instanceof Player player && player.level() instanceof ServerLevel level)
                for (var body : level.getEntitiesOfClass(Abomination.class, player.getBoundingBox().inflate(AbominationBalance.MAKER_SEEN),
                        body -> body.isAlive() && player.getUUID().equals(body.makerId()) && body.hasLineOfSight(player)))
                    body.remember(AbominationMemoir.Moment.MAKER_DIED, player.getName());
        });
    }

    /** Notes in its maker's roster where it stands, or that it went into a jar from here. */
    public void sight(boolean intoJar)
    {
        if (!(level() instanceof ServerLevel level) || maker == null)
            return;
        AbominationRoster.get(level.getServer()).sight(maker.getUUID(), design.size(), getUUID(), new AbominationRoster.Sighting(design, intoJar,
                level.dimension(), blockPosition(), Wounds.stage(getHealth(), getMaxHealth()), Optional.ofNullable(borrower),
                Optional.ofNullable(getCustomName()).map(Component::getString), born()));
    }

    /** The game time it was made at, empty for a body made before that was kept. */
    public Optional<Long> born()
    {
        return born < 0 ? Optional.empty() : Optional.of(born);
    }

    @Override
    public void remove(RemovalReason reason)
    {
        // Killed or discarded for good frees its maker's place; unloaded, carried elsewhere or put in a jar does not
        if (reason.shouldDestroy() && !jarred && level() instanceof ServerLevel level && maker != null)
        {
            // Killed with a living Perennial Seed cut of it, an earth or flesh body lies fallow, its place held to be grown back
            var roster = AbominationRoster.get(level.getServer());
            // One unloaded as it toppled comes back dying, its death already told and its dead flag not saved
            if (!dead && !isDeadOrDying() && roster.placeOf(maker.getUUID(), getUUID()).isPresent())
            {
                // Nothing but a command should ever do this, so what did is worth finding
                LOGGER.warn("{} was removed from the world without dying, at {} in {}", this, blockPosition(), level.dimension().identifier(), new Throwable());
                AbominationDeaths.lost(level, maker.getUUID(), this, AbominationDeaths.vanished(getDisplayName()));
            }
            boolean fallow = reason == RemovalReason.KILLED && Perennials.regrows(design)
                             && roster.layFallow(maker.getUUID(), design.size(), getUUID(), net.voxelindustry.voidheart.common.content.abomination.jar.GlassJarItem.wholeOf(this));
            if (!fallow)
                roster.release(maker.getUUID(), design.size(), getUUID());
        }
        else if (jarred || reason == RemovalReason.UNLOADED_TO_CHUNK || reason == RemovalReason.UNLOADED_WITH_PLAYER)
            sight(jarred);
        if (sensedFor != null && !sensed.isEmpty())
            CreatureSenses.send(sensedFor, this, List.of());
        super.remove(reason);
    }

    /** Its bow never runs out of plain arrows. */
    @Override
    public ItemStack getProjectile(ItemStack weapon)
    {
        return design.biped() && BipedArms.isBow(weapon) ? new ItemStack(Items.ARROW) : super.getProjectile(weapon);
    }

    @Override
    public boolean removeWhenFarAway(double distance)
    {
        return false;
    }

    // Sounds ----------------------------------------------------------------------------------------------------------

    private VoidHeartSounds.MobSounds voice()
    {
        return switch (design.form().kind())
        {
            case null -> design.form().behaviour().voice();
            case FLESH -> VoidHeartSounds.ABOMINATION_FLESH;
            case EARTH -> VoidHeartSounds.ABOMINATION_EARTH;
            case METAL -> VoidHeartSounds.ABOMINATION_METAL;
            case WRAITH -> VoidHeartSounds.ABOMINATION_WRAITH;
        };
    }

    @Override
    public SoundEvent getAmbientSound()
    {
        return voice().ambient();
    }

    @Override
    public int getAmbientSoundInterval()
    {
        return AbominationBalance.AMBIENT_INTERVAL;
    }

    @Override
    public SoundEvent getHurtSound(DamageSource source)
    {
        return voice().hurt();
    }

    @Override
    public SoundEvent getDeathSound()
    {
        return voice().death();
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state)
    {
        playSound(voice().step(), AbominationBalance.stepVolume(design.size()), getVoicePitch());
    }

    @Override
    public float getVoicePitch()
    {
        return super.getVoicePitch() * switch (design.size())
        {
            case SMALL -> 1.3F;
            case MEDIUM -> 1;
            case LARGE -> 0.7F;
        };
    }

    // Saving ----------------------------------------------------------------------------------------------------------

    @Override
    protected void addAdditionalSaveData(ValueOutput output)
    {
        super.addAdditionalSaveData(output);
        output.store("Design", AbominationDesign.CODEC, design);
        if (graftPlanting >= 0)
            output.putInt("GraftPlanting", graftPlanting);
        EntityReference.store(maker, output, "Maker");
        output.storeNullable("Born", com.mojang.serialization.Codec.LONG, born < 0 ? null : (Long) born);
        output.putBoolean("Unborn", unborn);
        output.store("Movement", MovementStance.CODEC, movement);
        output.storeNullable("WanderCenter", BlockPos.CODEC, wanderCenter);
        output.storeNullable("Combat", CombatStance.CODEC, combat);
        output.putInt("Patched", patched());
        output.storeNullable("Chime", BlockPos.CODEC, chime);
        output.storeNullable("Post", BlockPos.CODEC, post);
        output.storeNullable("Borrower", UUIDUtil.CODEC, borrower);
        labour.save(output);
        wraith.save(output);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input)
    {
        super.readAdditionalSaveData(input);
        input.read("Design", AbominationDesign.CODEC).ifPresent(this::setDesign);
        graftPlanting = input.getIntOr("GraftPlanting", -1);
        maker = EntityReference.read(input, "Maker");
        born = input.getLongOr("Born", -1L);
        unborn = input.getBooleanOr("Unborn", false);
        // Bodies saved before the bell kept only whether they stayed
        movement = input.read("Movement", MovementStance.CODEC).orElse(input.getBooleanOr("Staying", false) ? MovementStance.STAY : MovementStance.FOLLOW);
        wanderCenter = input.read("WanderCenter", BlockPos.CODEC).orElse(null);
        if (movement == MovementStance.WANDER && wanderCenter == null)
            movement = MovementStance.FOLLOW;
        combat = input.read("Combat", CombatStance.CODEC).orElse(null);
        entityData.set(DATA_PATCHED, Math.clamp(input.getIntOr("Patched", 0), 0, Wounds.DEEPEST));
        setChime(input.read("Chime", BlockPos.CODEC).orElse(null));
        post = input.read("Post", BlockPos.CODEC).orElse(null);
        borrower = input.read("Borrower", UUIDUtil.CODEC).orElse(null);
        labour.read(input);
        wraith.read(input);
    }
}
