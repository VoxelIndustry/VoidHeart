package net.voxelindustry.voidheart.common.content.blight;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.armor.ArmorHotbar;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.util.PlayerPull;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The spear blight in flight. Where it lands it opens a hole of darkness, see {@link SpearHole}, which draws mobs in and crushes them, then it flies back
 * to its thrower. Its kills are its thrower's. It never pulls or crushes players, its thrower's pets or raised wraiths, and what is tagged
 * {@link #UNPULLABLE} is crushed but not drawn in. The warp spear's hole is wider and longer, swallows the missiles that fly into it, and its thrower
 * may fall through it, see {@link #fallThrough}.
 */
public class ThrownBlightSpear extends AbstractArrow
{
    public static final ResourceKey<DamageType> CRUSH       = ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath(MODID, "abyss_crush"));
    /** What resists the hole's pull, bosses above all. */
    public static final TagKey<EntityType<?>>   UNPULLABLE  = TagKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(MODID, "unpullable"));
    /** Missiles that aren't projectiles which the warp spear's hole swallows as it does projectiles. */
    public static final TagKey<EntityType<?>>   SWALLOWED   = TagKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(MODID, "swallowed_by_holes"));

    /** The game time its hole opened at, or -1 while it hasn't. */
    private static final EntityDataAccessor<Long>     DATA_HOLE_AT = SynchedEntityData.defineId(ThrownBlightSpear.class, EntityDataSerializers.LONG);
    /** From the spear to its hole's middle. The spear hangs still while the hole lasts, and an offset stays exact however far out in the world. */
    private static final EntityDataAccessor<Vector3fc> DATA_OFFSET = SynchedEntityData.defineId(ThrownBlightSpear.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Boolean>  DATA_RETURN  = SynchedEntityData.defineId(ThrownBlightSpear.class, EntityDataSerializers.BOOLEAN);
    /** Whether it is the warp spear, whose hole is the larger one. */
    private static final EntityDataAccessor<Boolean>  DATA_WARP    = SynchedEntityData.defineId(ThrownBlightSpear.class, EntityDataSerializers.BOOLEAN);
    /** The game time its thrower fell through it, after which the hole collapses and bursts, or -1 while they haven't. */
    private static final EntityDataAccessor<Long>     DATA_FELL_AT = SynchedEntityData.defineId(ThrownBlightSpear.class, EntityDataSerializers.LONG);

    /** Close enough to its thrower to be caught. */
    private static final double CATCH_REACH = 1.5;
    /** How far up Fall Through looks for room to stand over the hole's middle, a step at a time. */
    private static final double STAND_LIFT_MOST = 1.5;
    private static final double STAND_LIFT_STEP = 0.25;
    /** Ink thrown out by a missile swallowed, and by the hole collapsing, and the glints at its collapse. */
    /** How far out of the hole a missile is looked for, which must outrun the fastest missile's flight in a tick. */
    private static final double SWALLOW_REACH   = 5;
    private static final int    SWALLOW_DROPS   = 4;
    private static final int    COLLAPSE_DROPS  = 24;
    private static final int    COLLAPSE_GLINTS = 6;
    /** How fast the burst throws its ink and glints out, and how much of it upward. */
    private static final double BURST_SPEED     = 0.55;
    private static final double BURST_LIFT      = 0.25;
    /** Ink lifting out of the ground where its thrower fell from. */
    private static final int    FALL_DROPS      = 6;

    private int     flight;
    /** What the collapse deals each mob it holds once it bursts: every crush the hole had left when its thrower fell through. */
    private float   collapseBlow;
    private boolean burst;

    public ThrownBlightSpear(EntityType<? extends ThrownBlightSpear> type, Level level)
    {
        super(type, level);
    }

    public ThrownBlightSpear(Level level, LivingEntity owner, ItemStack stack)
    {
        super(VoidHeartEntities.THROWN_BLIGHT_SPEAR, owner, level, stack, null);
        entityData.set(DATA_WARP, stack.is(VoidHeartItems.WARP_BLIGHT_SPEAR));
        if (!level.isClientSide() && owner instanceof Player player)
            ArmorHotbar.thrown(this, player);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_HOLE_AT, -1L);
        builder.define(DATA_OFFSET, new Vector3f());
        builder.define(DATA_RETURN, false);
        builder.define(DATA_WARP, false);
        builder.define(DATA_FELL_AT, -1L);
    }

    public boolean isWarp()
    {
        return entityData.get(DATA_WARP);
    }

    /** Its hole's size, the warp spear's or the void spear's. */
    public SpearHole.Size size()
    {
        return isWarp() ? SpearHole.WARP : SpearHole.VOID;
    }

    /** Ticks since its hole opened, by the world's clock, or -1 before it has. */
    public float holeAge(float partialTicks)
    {
        long at = entityData.get(DATA_HOLE_AT);
        return at < 0 ? -1 : Math.max(0, level().getGameTime() - at + partialTicks);
    }

    public boolean hasOpened()
    {
        return entityData.get(DATA_HOLE_AT) >= 0;
    }

    public boolean isHoleOpen()
    {
        return hasOpened() && !isCollapsing() && !SpearHole.isClosed(size(), (int) holeAge(0));
    }

    /** Whether its thrower has fallen through it, so the hole is collapsing or has burst. */
    public boolean isCollapsing()
    {
        return entityData.get(DATA_FELL_AT) >= 0;
    }

    /**
     * The hole's age to draw it at: held where it was when its thrower fell through, so it stays whole while it collapses however late they fell, the
     * collapse shrinking it apart from that.
     */
    public float drawnAge(float partialTicks)
    {
        long opened = entityData.get(DATA_HOLE_AT);
        long fell = entityData.get(DATA_FELL_AT);
        return fell < 0 || opened < 0 ? holeAge(partialTicks) : Math.max(0, fell - opened);
    }

    /** Ticks since its thrower fell through, by the world's clock, or -1 before they have. */
    public float collapseAge(float partialTicks)
    {
        long at = entityData.get(DATA_FELL_AT);
        return at < 0 ? -1 : Math.max(0, level().getGameTime() - at + partialTicks);
    }

    public boolean isReturning()
    {
        return entityData.get(DATA_RETURN);
    }

    public Vec3 holeCenter()
    {
        var offset = entityData.get(DATA_OFFSET);
        return position().add(offset.x(), offset.y(), offset.z());
    }

    @Override
    public void tick()
    {
        if (isCollapsing())
        {
            setDeltaMovement(Vec3.ZERO);
            if (level() instanceof ServerLevel level)
                collapse(level, (int) collapseAge(0));
            super.tick();
            setDeltaMovement(Vec3.ZERO);
            return;
        }
        if (isHoleOpen())
        {
            // It hangs where it struck while the hole lasts
            setDeltaMovement(Vec3.ZERO);
            if (level() instanceof ServerLevel level)
                draw(level, (int) holeAge(0));
            super.tick();
            setDeltaMovement(Vec3.ZERO);
            return;
        }
        if (hasOpened() && !isReturning() && !level().isClientSide())
            beginReturn();
        if (isReturning())
        {
            if (level() instanceof ServerLevel level)
                flyHome(level);
            super.tick();
            return;
        }

        super.tick();
        if (level().isClientSide() || hasOpened())
            return;
        // Thrown at nothing, or out of the world, it opens wherever it is
        if (++flight >= BlightBalance.SPEAR_FLIGHT_TICKS || getY() < level().getMinY())
            open(position());
    }

    @Override
    protected void onHitEntity(EntityHitResult result)
    {
        var target = result.getEntity();
        var owner = getOwner();
        var source = damageSources().trident(this, owner == null ? this : owner);
        if (owner instanceof BlightWielder wielder && level() instanceof ServerLevel)
        {
            if (target instanceof LivingEntity living && wielder.preysOn(living))
                target.hurtOrSimulate(source, wielder.spearDamage());
        }
        else if (!(target instanceof Player) && level() instanceof ServerLevel)
            target.hurtOrSimulate(source, isWarp() ? BlightBalance.WARP_SPEAR_THROW_DAMAGE : BlightBalance.SPEAR_THROW_DAMAGE);
        playSound(SoundEvents.TRIDENT_HIT, 1, 1);
        // Into the middle of what it struck, so that is the first thing in the dark
        open(target.getBoundingBox().getCenter());
    }

    @Override
    protected void onHitBlock(BlockHitResult result)
    {
        super.onHitBlock(result);
        if (hasOpened())
            return;
        var normal = Vec3.atLowerCornerOf(result.getDirection().getUnitVec3i());
        open(result.getLocation().add(normal.scale(BlightBalance.HOLE_STANDOFF)));
    }

    private void open(Vec3 center)
    {
        if (level().isClientSide() || hasOpened())
            return;
        var offset = center.subtract(position());
        entityData.set(DATA_OFFSET, new Vector3f((float) offset.x, (float) offset.y, (float) offset.z));
        entityData.set(DATA_HOLE_AT, level().getGameTime());
        setDeltaMovement(Vec3.ZERO);
        setNoPhysics(true);
        level().playSound(null, center.x, center.y, center.z, SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), SoundSource.PLAYERS, 1.2F, 0.5F);
    }

    /** Draws in what it may and crushes what is inside, on the crushing ticks, and the warp spear's swallows what flies into it. */
    private void draw(ServerLevel level, int age)
    {
        draw(level, SpearHole.crushesAt(size(), age));
    }

    private void draw(ServerLevel level, boolean crush)
    {
        var size = size();
        var center = holeCenter();
        var owner = getOwner();
        boolean crushed = false;
        for (var living : level.getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(size.pullRange() + 2)))
        {
            if (isSpared(living, owner))
                continue;
            var box = living.getBoundingBox();
            var toward = center.subtract(box.getCenter());
            if (living instanceof ServerPlayer player)
            {
                if (toward.length() <= size.pullRange() && owner instanceof BlightWielder wielder)
                    PlayerPull.toward(player, center.subtract(0, box.getYsize() / 2, 0), wielder.drag());
            }
            else if (toward.length() <= size.pullRange() && !living.getType().builtInRegistryHolder().is(UNPULLABLE))
            {
                living.setDeltaMovement(SpearHole.pulled(size, toward, living.getDeltaMovement()));
                living.needsSync = true;
                living.resetFallDistance();
            }
            if (crush && SpearHole.isInside(size, Math.sqrt(box.distanceToSqr(center))))
            {
                living.hurtServer(level, damageSources().source(CRUSH, this, owner == null ? this : owner), crush(owner));
                crushed = true;
            }
        }
        if (crushed)
            level.playSound(null, center.x, center.y, center.z, SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 1.2F, 0.5F);
        if (isWarp())
            swallow(level, center, owner);
    }

    /** Missiles that fly into the warp spear's hole are gone, but those its thrower's side loosed. */
    private void swallow(ServerLevel level, Vec3 center, @Nullable Entity owner)
    {
        var size = size();
        for (var missile : level.getEntities(this, new AABB(center, center).inflate(size.radius() + SWALLOW_REACH), entity -> isSwallowed(entity, owner)))
        {
            var from = missile.getBoundingBox().getCenter();
            if (!SpearHole.crosses(size, center, from, from.add(missile.getDeltaMovement()), missile.getBbWidth() / 2))
                continue;
            var at = missile.position();
            missile.discard();
            level.sendParticles(BlightParticles.INK, at.x, at.y, at.z, SWALLOW_DROPS, 0.15, 0.15, 0.15, 0.05);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.SCULK_CLICKING, SoundSource.PLAYERS, 1, 0.6F);
        }
    }

    private static boolean isSwallowed(Entity entity, @Nullable Entity owner)
    {
        if (!entity.isAlive() || entity instanceof ThrownBlightSpear)
            return false;
        if (entity instanceof Projectile projectile)
            return !(projectile.getOwner() instanceof LivingEntity shooter) || !isSpared(shooter, owner) || shooter instanceof HarvestWraith;
        return entity.getType().builtInRegistryHolder().is(SWALLOWED);
    }

    /**
     * Its thrower falls into the dark and comes out of it standing where the hole was, the spear in their hand, and the hole collapses round them: it
     * shrinks to a point holding what it held, then bursts, see {@link #collapse}.
     *
     * @return whether they fell through, which they can't where there is no room to stand
     */
    public boolean fallThrough(ServerPlayer player)
    {
        if (!(level() instanceof ServerLevel level) || !isWarp() || !isHoleOpen() || getOwner() != player || player.level() != level)
            return false;
        var size = size();
        var center = holeCenter();
        var feet = standingIn(level, player, center);
        if (feet == null)
            return false;

        collapseBlow = SpearHole.crushesLeft(size, (int) holeAge(0)) * crush(player);
        var from = player.position();
        player.teleportTo(feet.x, feet.y, feet.z);
        player.resetFallDistance();
        entityData.set(DATA_FELL_AT, level.getGameTime());
        FallThrough.fell(level, player, from);
        for (int i = 0; i < FALL_DROPS; i++)
            level.sendParticles(BlightParticles.INK, from.x + (random.nextDouble() - 0.5) * 0.8, from.y + 0.05, from.z + (random.nextDouble() - 0.5) * 0.8, 0,
                    0, 1, 0, 0.12 + random.nextDouble() * 0.1);
        level.playSound(null, from.x, from.y, from.z, SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), SoundSource.PLAYERS, 1, 0.35F);
        level.playSound(null, center.x, center.y, center.z, SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), SoundSource.PLAYERS, 1.5F, 0.35F);

        // Back in the hand it was thrown from, which is empty, or wherever it fits, and the spear left hanging gives nothing more
        var spear = pickup == Pickup.ALLOWED ? getPickupItem() : ItemStack.EMPTY;
        pickup = Pickup.DISALLOWED;
        if (!spear.isEmpty())
        {
            if (player.getMainHandItem().isEmpty())
                player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, spear);
            else if (!ArmorHotbar.pickUp(this, player, spear) && !player.getInventory().add(spear))
                player.spawnAtLocation(level, spear, 0.1F);
        }
        return true;
    }

    private float crush(@Nullable Entity owner)
    {
        return owner instanceof BlightWielder wielder ? wielder.crush(isWarp()) : size().crush();
    }

    /** A creature that threw it falls through as a player does, having gone into the dark and come to its middle by itself. */
    public void fallenThrough(BlightWielder wielder)
    {
        if (!isWarp() || !isHoleOpen() || getOwner() != wielder)
            return;
        collapseBlow = Math.min(wielder.burst(), SpearHole.crushesLeft(size(), (int) holeAge(0)) * wielder.crush(true));
        entityData.set(DATA_FELL_AT, level().getGameTime());
    }

    /**
     * The hole shrinking to a point once its thrower fell through, holding what it held, then bursting: everything it holds takes every crush it had
     * left in one blow and is thrown outward. The spear lingers a moment after, unseen, for the ring the burst leaves on the ground.
     */
    private void collapse(ServerLevel level, int age)
    {
        if (age < BlightBalance.FALL_THROUGH_COLLAPSE_TICKS)
        {
            draw(level, false);
            return;
        }
        if (!burst)
        {
            burst = true;
            burst(level);
        }
        if (age >= BlightBalance.FALL_THROUGH_COLLAPSE_TICKS + BlightBalance.FALL_THROUGH_RING_TICKS)
            discard();
    }

    private void burst(ServerLevel level)
    {
        var size = size();
        var center = holeCenter();
        var owner = getOwner();
        double reach = size.radius() + BlightBalance.FALL_THROUGH_HOLD_SLACK;
        var held = level.getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(reach + 2),
                living -> !isSpared(living, owner) && Math.sqrt(living.getBoundingBox().distanceToSqr(center)) <= reach);
        for (var living : held)
        {
            if (collapseBlow > 0)
                living.hurtServer(level, damageSources().source(CRUSH, this, owner == null ? this : owner), collapseBlow);
            var out = living.getBoundingBox().getCenter().subtract(center);
            out = new Vec3(out.x, 0, out.z);
            out = out.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : out.normalize();
            if (living instanceof ServerPlayer player)
                player.syncVelocity = true;
            if (!living.getType().builtInRegistryHolder().is(UNPULLABLE))
            {
                living.setDeltaMovement(out.scale(BlightBalance.FALL_THROUGH_THROW).add(0, BlightBalance.FALL_THROUGH_LIFT, 0));
                living.needsSync = true;
            }
        }
        // Thrown out all round with what it held, from where its edge was, so none burst in the face of the thrower standing in its middle
        for (int i = 0; i < COLLAPSE_DROPS + COLLAPSE_GLINTS; i++)
        {
            double angle = random.nextDouble() * Math.PI * 2;
            double speed = BURST_SPEED * (0.6 + random.nextDouble() * 0.6);
            var kind = i < COLLAPSE_DROPS ? BlightParticles.INK : BlightParticles.GLINT;
            double x = center.x + Math.cos(angle) * size.radius();
            double y = center.y + (random.nextDouble() - 0.5) * size.radius();
            double z = center.z + Math.sin(angle) * size.radius();
            level.sendParticles(kind, x, y, z, 0, Math.cos(angle), BURST_LIFT + random.nextDouble() * BURST_LIFT, Math.sin(angle), speed);
        }
        level.playSound(null, center.x, center.y, center.z, SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 0.6F, 1.6F);
    }

    /**
     * Where its thrower's feet go to stand in the hole: its middle, or a little higher where that is in a block, so long as the room is clear.
     *
     * @return where they stand, or null if there is no room near the hole
     */
    private static @Nullable Vec3 standingIn(ServerLevel level, ServerPlayer player, Vec3 center)
    {
        double height = player.getBbHeight();
        for (double lift = 0; lift <= STAND_LIFT_MOST; lift += STAND_LIFT_STEP)
        {
            var feet = new Vec3(center.x, center.y - height / 2 + lift, center.z);
            if (level.noCollision(player, player.getDimensions(player.getPose()).makeBoundingBox(feet)))
                return feet;
        }
        return null;
    }

    /** Players, its thrower and what belongs to them are never drawn in, unless a creature threw it that preys on others. */
    public static boolean isSpared(LivingEntity living, @Nullable Entity owner)
    {
        if (owner instanceof BlightWielder wielder)
            return !living.isAlive() || living == owner || !wielder.preysOn(living);
        if (!living.isAlive() || living.isSpectator() || living instanceof Player || living == owner || living instanceof ArmorStand || living instanceof HarvestWraith)
            return true;
        return owner != null && living instanceof OwnableEntity ownable && ownable.getOwner() == owner;
    }

    private void beginReturn()
    {
        entityData.set(DATA_RETURN, true);
        setNoPhysics(true);
        setInGround(false);
        playSound(SoundEvents.TRIDENT_RETURN, 2, 0.7F);
    }

    private void flyHome(ServerLevel level)
    {
        var owner = getOwner();
        if (!(owner instanceof LivingEntity living) || !living.isAlive() || owner.level() != level || owner instanceof ServerPlayer player && player.isSpectator())
        {
            // No one to go back to: it falls where it is for whoever finds it
            if (pickup == Pickup.ALLOWED)
                spawnAtLocation(level, getPickupItem(), 0.1F);
            discard();
            return;
        }
        var toward = owner.getEyePosition().subtract(position());
        if (toward.length() < CATCH_REACH)
        {
            if (owner instanceof Player player && pickup == Pickup.ALLOWED)
            {
                var spear = getPickupItem();
                if (!ArmorHotbar.pickUp(this, player, spear) && !player.getInventory().add(spear))
                    spawnAtLocation(level, spear, 0.1F);
            }
            discard();
            return;
        }
        setDeltaMovement(toward.normalize().scale(Math.min(toward.length(), BlightBalance.SPEAR_RETURN_SPEED)));
    }

    /**
     * Only the first mob its flight runs into in a step is struck, so two in its path don't both take the throw's damage. Picked from the arrow's own
     * lookup, which won't strike through a wall the way the single one can, by where each box meets the flight.
     */
    @Override
    protected Collection<EntityHitResult> findHitEntities(Vec3 from, Vec3 to)
    {
        if (hasOpened())
            return List.of();
        return super.findHitEntities(from, to).stream()
                .min(Comparator.comparingDouble(hit -> from.distanceToSqr(hit.getLocation())))
                .<Collection<EntityHitResult>>map(List::of)
                .orElse(List.of());
    }

    @Override
    protected @Nullable EntityHitResult findHitEntity(Vec3 from, Vec3 to)
    {
        return hasOpened() ? null : super.findHitEntity(from, to);
    }

    @Override
    protected boolean tryPickup(Player player)
    {
        // Only caught on its way back, from {@link #flyHome}
        return false;
    }

    @Override
    protected void tickDespawn()
    {
        // It always opens, then goes home or falls as an item, so it never lies about to despawn
    }

    @Override
    protected ItemStack getDefaultPickupItem()
    {
        return new ItemStack(isWarp() ? VoidHeartItems.WARP_BLIGHT_SPEAR : VoidHeartItems.VOID_BLIGHT_SPEAR);
    }

    @Override
    protected SoundEvent getDefaultHitGroundSoundEvent()
    {
        return SoundEvents.TRIDENT_HIT_GROUND;
    }

    @Override
    protected float getWaterInertia()
    {
        return 0.99F;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance)
    {
        return true;
    }

    /** The mobs it is drawing in, for game tests. */
    public List<LivingEntity> caught()
    {
        var center = holeCenter();
        var owner = getOwner();
        return level().getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(size().pullRange()), living -> !isSpared(living, owner));
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output)
    {
        super.addAdditionalSaveData(output);
        output.putLong("HoleAt", entityData.get(DATA_HOLE_AT));
        var offset = entityData.get(DATA_OFFSET);
        output.putFloat("HoleOffsetX", offset.x());
        output.putFloat("HoleOffsetY", offset.y());
        output.putFloat("HoleOffsetZ", offset.z());
        output.putBoolean("Returning", isReturning());
        output.putInt("Flight", flight);
        output.putBoolean("Warp", isWarp());
        output.putLong("FellAt", entityData.get(DATA_FELL_AT));
        output.putFloat("CollapseBlow", collapseBlow);
        output.putBoolean("Burst", burst);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input)
    {
        super.readAdditionalSaveData(input);
        entityData.set(DATA_HOLE_AT, input.getLongOr("HoleAt", -1L));
        entityData.set(DATA_OFFSET, new Vector3f(input.getFloatOr("HoleOffsetX", 0), input.getFloatOr("HoleOffsetY", 0), input.getFloatOr("HoleOffsetZ", 0)));
        entityData.set(DATA_RETURN, input.getBooleanOr("Returning", false));
        flight = input.getIntOr("Flight", 0);
        entityData.set(DATA_WARP, input.getBooleanOr("Warp", false));
        entityData.set(DATA_FELL_AT, input.getLongOr("FellAt", -1L));
        collapseBlow = input.getFloatOr("CollapseBlow", 0);
        burst = input.getBooleanOr("Burst", false);
        // A hole saved long ago has closed by now, and one that was open goes on where it was
        if (hasOpened())
            setNoPhysics(true);
    }
}
