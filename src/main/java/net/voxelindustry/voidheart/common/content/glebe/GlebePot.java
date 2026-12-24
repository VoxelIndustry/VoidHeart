package net.voxelindustry.voidheart.common.content.glebe;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.rune.RuneAllies;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A potted cutting of an Armed strain, set down by a player: it roots, then strikes as its habit does ({@link GlebeStrikes}) until its strikes run out, never
 * spreading. Fed, it strikes twice as often, and a Carrion one wins strikes back from what dies near it instead. Spent, or its owner having set more than may
 * stand at once ({@link GlebePots}), it wilts until its owner takes it up with an empty hand. A creature with nobody to fight turns on the pot that struck it
 * a while, and felled it drops spent.
 */
public class GlebePot extends Mob implements OwnableEntity
{
    /** How wide its hitbox is, and how tall over its habit's plant. */
    private static final float WIDTH         = 0.75F;
    private static final float HEIGHT        = 1.25F;
    private static final float CANOPY_HEIGHT = 1.9F;
    /** Against a wall or ceiling it is as deep as it is wide. */
    private static final float HUNG_HEIGHT   = 0.75F;

    /** How often it looks at what it stands on, its feed and whether it may still stand. */
    private static final int CHECK_TICKS = 20;
    /** How far its head is raised when it is first seen up, long enough before it strikes to be seen loaded. */
    private static final int SHOWN_UP = GlebeBalance.POT_STRIKE_TICKS - GlebeBalance.STRIKE_LOOK_TICKS;

    private static final EntityDataAccessor<BlockState> DATA_PLANT   = SynchedEntityData.defineId(GlebePot.class, EntityDataSerializers.BLOCK_STATE);
    private static final EntityDataAccessor<Direction>  DATA_AGAINST = SynchedEntityData.defineId(GlebePot.class, EntityDataSerializers.DIRECTION);
    private static final EntityDataAccessor<Boolean>    DATA_WILTED  = SynchedEntityData.defineId(GlebePot.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer>    DATA_TEMPER  = SynchedEntityData.defineId(GlebePot.class, EntityDataSerializers.INT);

    private @Nullable EntityReference<LivingEntity> owner;
    private PottedCutting cutting = new PottedCutting(WildStock.PLAIN, 0, false);
    private int     rooted;
    /** How far on its head is since it last struck, up to {@link GlebeBalance#POT_STRIKE_TICKS}. */
    private int     raised;
    /** Ticks before a raised head next looks for a foe, not saved. */
    private int     rest;
    /** Whether it has looked at where it stands since it was loaded, as it may have been set aside meanwhile. Not saved. */
    private boolean checked;
    /** Set aside for a newer one of its owner's, for good until it is taken up. */
    private boolean displaced;
    private boolean fed;
    /** Whom its strikes turned on it, and until when. Not saved, as what a creature hunts isn't. */
    private final Map<UUID, Long> hunters = new HashMap<>();

    public GlebePot(EntityType<? extends GlebePot> type, Level level)
    {
        super(type, level);
        setPersistenceRequired();
        setNoGravity(true);
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, GlebeBalance.POT_HEALTH)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.MOVEMENT_SPEED, 0);
    }

    // Where it stands

    private static float height(Direction against, Allele habit)
    {
        return against != Direction.DOWN ? HUNG_HEIGHT : habit == Allele.CANOPY ? CANOPY_HEIGHT : HEIGHT;
    }

    /** Where its feet are for the block it stands in and the side of it it stands against. */
    private static Vec3 standing(BlockPos foot, Direction against, Allele habit)
    {
        double height = height(against, habit);
        double up = switch (against)
        {
            case DOWN -> 0;
            case UP -> 1 - height;
            default -> 0.5 - height / 2;
        };
        double out = 0.5 - WIDTH / 2;
        return new Vec3(foot.getX() + 0.5 + against.getStepX() * out, foot.getY() + up, foot.getZ() + 0.5 + against.getStepZ() * out);
    }

    static AABB boxAt(BlockPos foot, Direction against, Allele habit)
    {
        // A hair in from what it stands against
        return EntityDimensions.fixed(WIDTH, height(against, habit)).makeBoundingBox(standing(foot, against, habit)).deflate(1.0E-3);
    }

    /** Whether the side of the block it would stand against holds it. */
    static boolean holds(Level level, BlockPos foot, Direction against)
    {
        var support = foot.relative(against);
        return level.getBlockState(support).isFaceSturdy(level, support, against.getOpposite());
    }

    /** Sets a cutting down in a player's name, wilting their oldest if they had as many as may stand; null when it can't be made. */
    public static @Nullable GlebePot set(ServerLevel level, BlockPos foot, Direction against, PottedCutting cutting, UUID owner)
    {
        var pot = VoidHeartEntities.GLEBE_POT.create(level, EntitySpawnReason.SPAWN_ITEM_USE);
        if (pot == null)
            return null;
        pot.entityData.set(DATA_AGAINST, against);
        pot.cutting = cutting;
        pot.show();
        pot.refreshDimensions();
        pot.owner = EntityReference.of(owner);
        var at = standing(foot, against, cutting.habit());
        pot.snapTo(at.x, at.y, at.z, 0, 0);
        var aside = GlebePots.get(level.getServer()).set(owner, pot.getUUID());
        level.addFreshEntity(pot);
        if (aside != null)
        {
            for (var other : level.getServer().getAllLevels())
            {
                if (other.getEntity(aside) instanceof GlebePot old)
                    old.displace(other);
            }
            if (level.getServer().getPlayerList().getPlayer(owner) instanceof Player player)
                player.sendOverlayMessage(Component.translatable(MODID + ".glebe_pot.oldest_wilts"));
        }
        level.playSound(null, at.x, at.y, at.z, SoundEvents.DECORATED_POT_PLACE, SoundSource.BLOCKS, 1, 0.8F);
        return pot;
    }

    /** The side of its block it stands against: the ground, or a wall or ceiling for a creeper. */
    public Direction against()
    {
        return entityData.get(DATA_AGAINST);
    }

    /** What grows in it as it stands, a cell of its habit. */
    public BlockState plant()
    {
        return entityData.get(DATA_PLANT);
    }

    /** The temper of what grows in it, whose marks it bears. */
    public @Nullable Allele temper()
    {
        return Alleles.byRawId(entityData.get(DATA_TEMPER));
    }

    /** Whether it is spent or set aside, and strikes nothing. */
    public boolean wilted()
    {
        return entityData.get(DATA_WILTED);
    }

    public PottedCutting cutting()
    {
        return cutting;
    }

    public boolean rooting()
    {
        return rooted < GlebeBalance.POT_ROOT_TICKS;
    }

    public boolean displaced()
    {
        return displaced;
    }

    public boolean isFed()
    {
        return fed;
    }

    @Override
    public @Nullable EntityReference<LivingEntity> getOwnerReference()
    {
        return owner;
    }

    public @Nullable UUID ownerId()
    {
        return owner == null ? null : owner.getUUID();
    }

    // Striking

    @Override
    public void tick()
    {
        super.tick();
        if (level() instanceof ServerLevel level && isAlive())
            grow(level);
    }

    private void grow(ServerLevel level)
    {
        if (!checked || tickCount % CHECK_TICKS == 0)
        {
            checked = true;
            if (!check(level))
                return;
        }
        if (displaced || cutting.spent())
            return;
        if (rooting())
        {
            if (++rooted == GlebeBalance.POT_ROOT_TICKS)
            {
                raiseAtOnce();
                level.playSound(null, getX(), getY(), getZ(), SoundEvents.ROOTED_DIRT_PLACE, SoundSource.BLOCKS, 1, 0.9F);
                show();
            }
            return;
        }
        if (raised < GlebeBalance.POT_STRIKE_TICKS)
        {
            raised = Math.min(raised + (fed ? GlebeBalance.POT_FED_PACE : 1), GlebeBalance.POT_STRIKE_TICKS);
            if (raised >= SHOWN_UP)
                show();
            if (raised < GlebeBalance.POT_STRIKE_TICKS)
                return;
            rest = 0;
        }
        // A foe already there is struck the moment the head is up, one that comes later within a look
        if (rest > 0)
        {
            rest--;
            return;
        }
        rest = GlebeBalance.STRIKE_LOOK_TICKS - 1;
        if (GlebeStrikes.strike(level, this))
        {
            raised = 0;
            cutting = cutting.changed(-1);
            if (cutting.spent())
                wilt(level);
            show();
        }
    }

    /** Looks at what it stands on, its feed and its hunters; false once it is gone. */
    private boolean check(ServerLevel level)
    {
        if (!holds(level, blockPosition(), against()))
        {
            takeUp(level);
            spawnAtLocation(level, GlebePotItem.of(cutting));
            return false;
        }
        calm(level);
        var keeper = ownerId();
        if (!displaced && !cutting.spent() && keeper != null && !GlebePots.get(level.getServer()).stands(keeper, getUUID()))
            displace(level);
        fed = !displaced && !cutting.spent() && !cutting.feedsOnDeaths() && GlebeFeeds.met(level, this, cutting.feed());
        return true;
    }

    /** Sets it aside for a newer one: it keeps its strikes but strikes no more where it stands. */
    private void displace(ServerLevel level)
    {
        displaced = true;
        wilt(level);
        show();
    }

    private void wilt(ServerLevel level)
    {
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.AZALEA_LEAVES_BREAK, SoundSource.BLOCKS, 1, 0.6F);
        // A Carrion one may yet win strikes back where it stands, so only it keeps its place spent
        if (ownerId() != null && !(cutting.feedsOnDeaths() && !displaced))
            GlebePots.get(level.getServer()).gone(ownerId(), getUUID());
    }

    /** A head that devoured its foe is fed by it, and stands ripe again at once. */
    void feast()
    {
        if (!isAlive() || cutting.spent() || displaced || rooting())
            return;
        raiseAtOnce();
        show();
    }

    /** Raises its head whole, seen up a moment before it strikes. */
    private void raiseAtOnce()
    {
        raised = GlebeBalance.POT_STRIKE_TICKS;
        rest = GlebeBalance.STRIKE_LOOK_TICKS;
    }

    /** Gives every standing Carrion pot near a death a strike back. */
    static void died(ServerLevel level, BlockPos pos)
    {
        for (var pot : level.getEntitiesOfClass(GlebePot.class, new AABB(pos).inflate(GlebeBalance.CARRION_REACH), GlebePot::isAlive))
        {
            if (pot.displaced || !pot.cutting.feedsOnDeaths() || pot.cutting.full() || pot.blockPosition().distSqr(pos) > GlebeBalance.CARRION_REACH * GlebeBalance.CARRION_REACH)
                continue;
            pot.cutting = pot.cutting.changed(1);
            pot.show();
        }
    }

    /** Has a creature its strike landed on turn on it, unless it has someone to fight. */
    void provoke(LivingEntity struck)
    {
        if (!isAlive() || !(struck instanceof Mob mob) || !mob.isAlive() || !mob.canAttack(this))
            return;
        var target = mob.getTarget();
        if (target != null && target != this && target.isAlive())
            return;
        mob.setTarget(this);
        hunters.put(mob.getUUID(), level().getGameTime() + GlebeBalance.POT_HUNT_TICKS);
    }

    /** Lets go those who have hunted it long enough, so one that can't come up to it doesn't stand there for good. */
    private void calm(ServerLevel level)
    {
        long now = level.getGameTime();
        hunters.entrySet().removeIf(hunter ->
        {
            if (now < hunter.getValue())
                return false;
            if (level.getEntity(hunter.getKey()) instanceof Mob mob && mob.getTarget() == this)
                mob.setTarget(null);
            return true;
        });
    }

    /** Where its strikes leave it, out from what it stands against. */
    Vec3 mouth()
    {
        double out = switch (cutting.habit().kind())
        {
            case STALK -> 1.3;
            case CANOPY -> 1.1;
            case CREEPER -> 0.7;
            default -> 0.6;
        };
        var against = against().getUnitVec3();
        return Vec3.atCenterOf(blockPosition()).add(against.scale(0.5 - out));
    }

    /** Shows its plant as it is: sprouting while it roots, grown while it raises its head, a head from just before it may strike. */
    private void show()
    {
        boolean wilted = displaced || cutting.spent();
        var stage = wilted ? Glebe.Stage.GROWN : rooting() ? Glebe.Stage.SPROUT : raised < SHOWN_UP ? Glebe.Stage.GROWN : Glebe.Stage.RIPE;
        entityData.set(DATA_PLANT, plant(cutting, stage));
        entityData.set(DATA_WILTED, wilted);
        entityData.set(DATA_TEMPER, Alleles.rawId(cutting.genome().expressed(Locus.TEMPER)));
    }

    /** A cutting as the cell of its habit it is drawn as. */
    public static BlockState plant(PottedCutting cutting, Glebe.Stage stage)
    {
        var state = GlebeContent.blockFor(cutting.habit()).defaultBlockState()
                .setValue(GlebeCellBlock.STAGE, stage.ordinal())
                .setValue(GlebeCellBlock.FEED, Allele.of(Locus.FEED).indexOf(cutting.feed()))
                .setValue(GlebeCellBlock.YIELD, cutting.great() ? GlebeCellBlock.GREAT : Allele.of(Locus.YIELD).indexOf(Allele.ARMED));
        if (state.hasProperty(GlebeStalkBlock.TOP))
            state = state.setValue(GlebeStalkBlock.TOP, true);
        // Drawn growing from the pot as it would from a wall to its north
        return state.getBlock() instanceof GlebeCreeperBlock ? state.setValue(GlebeCreeperBlock.FACES.get(Direction.NORTH), true) : state;
    }

    // Taking it up and felling it

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand)
    {
        if (player.isSpectator() || !player.getItemInHand(hand).isEmpty())
            return InteractionResult.PASS;
        if (!(level() instanceof ServerLevel level))
            return InteractionResult.SUCCESS;
        if (!player.getUUID().equals(ownerId()))
            return InteractionResult.PASS;
        takeUp(level);
        player.setItemInHand(hand, GlebePotItem.of(cutting));
        return InteractionResult.SUCCESS_SERVER;
    }

    private void takeUp(ServerLevel level)
    {
        if (ownerId() != null)
            GlebePots.get(level.getServer()).gone(ownerId(), getUUID());
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.DECORATED_POT_HIT, SoundSource.BLOCKS, 1, 0.8F);
        discard();
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount)
    {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY))
            return super.hurtServer(level, source, amount);
        if (source.is(DamageTypes.IN_WALL) || source.is(DamageTypes.CRAMMING))
            return false;
        if (ownerId() != null && source.getEntity() instanceof LivingEntity striker
            && (RuneAllies.allied(level, ownerId(), striker) || striker instanceof Player player && !RuneAllies.mayHarm(level, ownerId(), player)))
            return false;
        return super.hurtServer(level, source, amount);
    }

    @Override
    public void die(DamageSource source)
    {
        super.die(source);
        if (!(level() instanceof ServerLevel level))
            return;
        if (ownerId() != null)
            GlebePots.get(level.getServer()).gone(ownerId(), getUUID());
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, GlebeContent.GLEBE_POT_BLOCK.defaultBlockState()), getX(), getY(0.3), getZ(), 24, 0.2, 0.2, 0.2, 0.05);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, plant()), getX(), getY(0.6), getZ(), 16, 0.3, 0.3, 0.3, 0.05);
        spawnAtLocation(level, GlebePotItem.of(cutting.emptied()));
    }

    /** It breaks at once, rather than keeling over. */
    @Override
    protected void tickDeath()
    {
        if (!level().isClientSide())
            remove(RemovalReason.KILLED);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder data)
    {
        super.defineSynchedData(data);
        data.define(DATA_PLANT, GlebeContent.GLEBE_CARPET.defaultBlockState());
        data.define(DATA_AGAINST, Direction.DOWN);
        data.define(DATA_WILTED, false);
        data.define(DATA_TEMPER, Alleles.rawId(Allele.INERT));
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> changed)
    {
        super.onSyncedDataUpdated(changed);
        // The server sizes it before it is placed, and nothing about its size changes after
        if (level().isClientSide() && (DATA_PLANT.equals(changed) || DATA_AGAINST.equals(changed)))
            refreshDimensions();
    }

    @Override
    protected EntityDimensions getDefaultDimensions(Pose pose)
    {
        var type = super.getDefaultDimensions(pose);
        // Asked for while it is still being made, before it holds anything
        if (entityData == null)
            return type;
        float height = height(against(), plant().is(GlebeContent.GLEBE_CANOPY) ? Allele.CANOPY : Allele.CARPET);
        return EntityDimensions.fixed(WIDTH, height).withEyeHeight(height * 0.7F);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output)
    {
        super.addAdditionalSaveData(output);
        EntityReference.store(owner, output, "owner");
        output.store("cutting", PottedCutting.CODEC, cutting);
        output.store("against", Direction.CODEC, against());
        output.putInt("rooted", rooted);
        output.putInt("raised", raised);
        output.putBoolean("displaced", displaced);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input)
    {
        super.readAdditionalSaveData(input);
        owner = EntityReference.read(input, "owner");
        cutting = input.read("cutting", PottedCutting.CODEC).orElse(cutting);
        entityData.set(DATA_AGAINST, input.read("against", Direction.CODEC).orElse(Direction.DOWN));
        rooted = input.getIntOr("rooted", 0);
        raised = input.getIntOr("raised", 0);
        displaced = input.getBooleanOr("displaced", false);
        setNoGravity(true);
        show();
        refreshDimensions();
    }

    // It stands where it was set, and is no beast

    @Override
    protected void registerGoals()
    {
    }

    @Override
    public void travel(Vec3 input)
    {
    }

    @Override
    public void knockback(double power, double xd, double zd, DamageSource source, float damage, boolean comesFromEffect)
    {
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
    public boolean isPushedByFluid()
    {
        return false;
    }

    @Override
    public boolean canBreatheUnderwater()
    {
        return true;
    }

    @Override
    public boolean isAffectedByPotions()
    {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distance)
    {
        return false;
    }

    @Override
    public boolean canUsePortal(boolean ignorePassenger)
    {
        return false;
    }

    @Override
    public boolean canBeLeashed()
    {
        return false;
    }

    @Override
    protected boolean shouldDropLoot(ServerLevel level)
    {
        return false;
    }

    @Override
    public SoundEvent getHurtSound(DamageSource source)
    {
        return SoundEvents.DECORATED_POT_HIT;
    }

    @Override
    public SoundEvent getDeathSound()
    {
        return SoundEvents.DECORATED_POT_SHATTER;
    }
}
