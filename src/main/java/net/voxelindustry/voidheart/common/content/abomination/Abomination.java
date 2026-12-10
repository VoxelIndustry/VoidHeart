package net.voxelindustry.voidheart.common.content.abomination;

import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.abomination.chime.WindChimeTile;
import net.voxelindustry.voidheart.common.content.abomination.chime.WindChimes;
import net.voxelindustry.voidheart.common.content.abomination.labour.LabourBrain;
import net.voxelindustry.voidheart.common.content.mob.MalignantBoulder;
import net.voxelindustry.voidheart.common.content.rune.RuneAllies;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/**
 * A body made at the Amalgamation Organ. Its design, fixed at the making, sets its numbers, its form's strengths and weaknesses and its look; its seed varies
 * its proportions. A companion follows its maker, fights their foes and never a mate or a mate's creature; its maker can tell it to stay or follow. A
 * guardian keeps to the wind chime nearest where it was let out, and fights what comes into the ring around it; a labourer works the ring around its own
 * chime, carrying to the containers by its post, and only fights what strikes it. With no chime in reach either holds its ground where it was let out.
 * It dies for good, freeing its maker's place for a body of its size and leaving part of its frame and what it carried; put in a jar it keeps its place.
 */
public class Abomination extends PathfinderMob implements OwnableEntity
{
    private static final EntityDataAccessor<Integer> DATA_DESIGN  = SynchedEntityData.defineId(Abomination.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long>    DATA_SEED    = SynchedEntityData.defineId(Abomination.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Boolean> DATA_STAYING = SynchedEntityData.defineId(Abomination.class, EntityDataSerializers.BOOLEAN);

    private static final int REGEN_INTERVAL       = 20;
    private static final int CHIME_CHECK_INTERVAL = 40;
    private static final int ALARM_INTERVAL       = 20;

    private AbominationDesign                     design;
    private AbominationStats                      stats;
    private @Nullable EntityReference<LivingEntity> maker;
    /** Fractions of health owed by regeneration, paid out a whole half heart at a time. */
    private double                                mending;
    /** Put in a jar rather than killed, so it keeps its maker's place. */
    private boolean                               jarred;
    /** A guardian's chime, by the position of its lower half. */
    private @Nullable BlockPos                    chime;
    /** Where a guardian with no chime holds its ground. */
    private @Nullable BlockPos                    post;
    private final LabourBrain                     labour;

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
        setHealth(getMaxHealth());
    }

    private void setDesign(AbominationDesign design)
    {
        // The size comes from the entity type; a design saved under another size keeps the body's own
        this.design = design.size() == sizeOf(getType()) ? design : new AbominationDesign(sizeOf(getType()), design.form(), design.blood(), design.parts(),
                design.stops(), design.calling(), design.seed());
        stats = AbominationStats.of(this.design);
        entityData.set(DATA_DESIGN, this.design.pack());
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
        builder.define(DATA_STAYING, false);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor)
    {
        super.onSyncedDataUpdated(accessor);
        if (level().isClientSide() && (DATA_DESIGN.equals(accessor) || DATA_SEED.equals(accessor)))
        {
            design = AbominationDesign.unpack(entityData.get(DATA_DESIGN), entityData.get(DATA_SEED));
            stats = AbominationStats.of(design);
        }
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

    public boolean isStaying()
    {
        return entityData.get(DATA_STAYING);
    }

    public void setStaying(boolean staying)
    {
        entityData.set(DATA_STAYING, staying);
        if (staying)
        {
            navigation.stop();
            setTarget(null);
        }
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

    @Override
    public boolean canAttack(LivingEntity target)
    {
        return wantsToAttack(target) && super.canAttack(target);
    }

    boolean shouldFollowMaker()
    {
        var owner = getOwner();
        return owner != null && !keepsHome() && !isStaying() && !isPassenger() && !owner.isSpectator() && owner.level() == level();
    }

    /** Draws it to its maker's side when it has fallen too far behind, as a tamed animal is. */
    void teleportToMaker(LivingEntity owner)
    {
        var target = owner.blockPosition();
        for (int attempt = 0; attempt < 10; attempt++)
        {
            int dx = random.nextIntBetweenInclusive(-3, 3);
            int dz = random.nextIntBetweenInclusive(-3, 3);
            if (Math.abs(dx) < 2 && Math.abs(dz) < 2)
                continue;
            var pos = target.offset(dx, random.nextIntBetweenInclusive(-1, 1), dz);
            if (canTeleportTo(pos))
            {
                snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, getYRot(), getXRot());
                navigation.stop();
                return;
            }
        }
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
        return chime;
    }

    public LabourBrain labour()
    {
        return labour;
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

    /** Takes the chime nearest it as its own, or holds its ground where it stands when none is in reach. */
    public void settle(ServerLevel level)
    {
        if (!keepsHome())
            return;
        var found = WindChimes.nearest(level, position(), AbominationBalance.CHIME_REACH);
        if (found != null)
        {
            chime = found.getBlockPos();
            post = null;
            found.linked();
        }
        else
        {
            chime = null;
            post = blockPosition();
        }
    }

    /** Forgets its chime, post and work, before it is let out somewhere else. */
    public void unsettle()
    {
        chime = null;
        post = null;
        labour.forget();
    }

    // Jars ------------------------------------------------------------------------------------------------------------

    /** Leaves the world for a jar, keeping its maker's place. */
    public void enterJar()
    {
        jarred = true;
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
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.2, true));
        goalSelector.addGoal(3, new AbominationGoals.Labour(this));
        goalSelector.addGoal(4, new AbominationGoals.FollowMaker(this));
        goalSelector.addGoal(4, new AbominationGoals.KeepToChime(this));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 8));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));

        targetSelector.addGoal(1, new AbominationGoals.GuardRing(this));
        targetSelector.addGoal(1, new AbominationGoals.DefendMaker(this));
        targetSelector.addGoal(2, new AbominationGoals.AssistMaker(this));
        targetSelector.addGoal(3, new HurtByTargetGoal(this).setAlertOthers());
    }

    @Override
    public void setTarget(@Nullable LivingEntity target)
    {
        if (target != null && (!wantsToAttack(target) || isStaying()))
            return;
        super.setTarget(target);
    }

    @Override
    protected void customServerAiStep(ServerLevel level)
    {
        super.customServerAiStep(level);
        var target = getTarget();
        if (keepsHome())
            guard(level, target);
        else
        {
            // It strays no farther from its maker than its chase allows
            var owner = getOwner();
            if (owner != null && target != null && target.distanceTo(owner) > stats.chaseRange())
                setTarget(null);
        }
        if (tickCount % REGEN_INTERVAL == 0)
            regenerate();
    }

    private void guard(ServerLevel level, @Nullable LivingEntity target)
    {
        if (tickCount % CHIME_CHECK_INTERVAL == 0)
        {
            if (chime != null && WindChimes.gone(level, chime))
                chime = null;
            if (chime == null)
            {
                var found = WindChimes.nearest(level, position(), AbominationBalance.CHIME_REACH);
                if (found != null)
                {
                    chime = found.getBlockPos();
                    post = null;
                    found.linked();
                }
                else if (post == null)
                    post = blockPosition();
            }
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
               || below.is(BlockTags.STONE_BRICKS) || below.is(BlockTags.SAND);
    }

    // Harm ------------------------------------------------------------------------------------------------------------

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount)
    {
        return super.hurtServer(level, source, (float) (amount * taken(source)));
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
        if (hurt && stats.biteMend() > 0 && target instanceof LivingEntity living)
            heal((float) (Math.max(0, before - living.getHealth()) * stats.biteMend()));
        return hurt;
    }

    @Override
    public boolean killedEntity(ServerLevel level, LivingEntity entity, DamageSource source)
    {
        if (stats.killMend() > 0)
            heal((float) (getMaxHealth() * stats.killMend()));
        return super.killedEntity(level, entity, source);
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand)
    {
        if (!player.getUUID().equals(makerId()))
            return super.mobInteract(player, hand);

        var stack = player.getItemInHand(hand);
        if (design.form() == FrameForm.METAL && stack.is(AbominationContent.LISTLESS_LEAD_NUGGET) && getHealth() < getMaxHealth())
        {
            if (!level().isClientSide())
            {
                heal((float) (getMaxHealth() * AbominationBalance.METAL_PATCH));
                stack.consume(1, player);
                playSound(SoundEvents.IRON_GOLEM_REPAIR, 1, 0.8F + random.nextFloat() * 0.3F);
            }
            return InteractionResult.SUCCESS;
        }
        if (stack.isEmpty() && player.isSecondaryUseActive() && keepsHome())
        {
            if (!level().isClientSide())
            {
                var role = isGuardian() ? "guards" : "labours";
                player.sendOverlayMessage(chime != null
                        ? net.minecraft.network.chat.Component.translatable("voidheart.abomination." + role + "_chime", chime.getX(), chime.getY(), chime.getZ())
                        : net.minecraft.network.chat.Component.translatable("voidheart.abomination." + role + "_post"));
            }
            return InteractionResult.SUCCESS;
        }
        if (stack.isEmpty() && player.isSecondaryUseActive())
        {
            if (!level().isClientSide())
            {
                setStaying(!isStaying());
                player.sendOverlayMessage(net.minecraft.network.chat.Component.translatable(isStaying() ? "voidheart.abomination.stay"
                        : "voidheart.abomination.follow"));
            }
            return InteractionResult.SUCCESS;
        }
        return super.mobInteract(player, hand);
    }

    // Death -----------------------------------------------------------------------------------------------------------

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean killedByPlayer)
    {
        super.dropCustomDeathLoot(level, source, killedByPlayer);
        // Part of its frame stays behind
        var remains = switch (design.form())
        {
            case FLESH -> Items.ROTTEN_FLESH;
            case EARTH -> Items.CLAY_BALL;
            case METAL -> AbominationContent.LISTLESS_LEAD_NUGGET;
        };
        int count = 1 + random.nextInt(2) + design.size().ordinal() * 2;
        spawnAtLocation(level, new ItemStack(remains, count));
        // What a labourer carried falls with it
        for (var carried : labour.load().removeAllItems())
            spawnAtLocation(level, carried);
    }

    @Override
    public void remove(RemovalReason reason)
    {
        // Killed or discarded for good frees its maker's place; unloaded, carried elsewhere or put in a jar does not
        if (reason.shouldDestroy() && !jarred && level() instanceof ServerLevel level && maker != null)
            AbominationRoster.get(level.getServer()).release(maker.getUUID(), design.size(), getUUID());
        super.remove(reason);
    }

    @Override
    public boolean removeWhenFarAway(double distance)
    {
        return false;
    }

    // Sounds ----------------------------------------------------------------------------------------------------------

    @Override
    public SoundEvent getHurtSound(DamageSource source)
    {
        return switch (design.form())
        {
            case FLESH -> SoundEvents.SLIME_HURT;
            case EARTH -> SoundEvents.STONE_HIT;
            case METAL -> SoundEvents.IRON_GOLEM_HURT;
        };
    }

    @Override
    public SoundEvent getDeathSound()
    {
        return switch (design.form())
        {
            case FLESH -> SoundEvents.SLIME_DEATH;
            case EARTH -> SoundEvents.STONE_BREAK;
            case METAL -> SoundEvents.IRON_GOLEM_DEATH;
        };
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
        EntityReference.store(maker, output, "Maker");
        output.putBoolean("Staying", isStaying());
        output.storeNullable("Chime", BlockPos.CODEC, chime);
        output.storeNullable("Post", BlockPos.CODEC, post);
        labour.save(output);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input)
    {
        super.readAdditionalSaveData(input);
        input.read("Design", AbominationDesign.CODEC).ifPresent(this::setDesign);
        maker = EntityReference.read(input, "Maker");
        entityData.set(DATA_STAYING, input.getBooleanOr("Staying", false));
        chime = input.read("Chime", BlockPos.CODEC).orElse(null);
        post = input.read("Post", BlockPos.CODEC).orElse(null);
        labour.read(input);
    }
}
