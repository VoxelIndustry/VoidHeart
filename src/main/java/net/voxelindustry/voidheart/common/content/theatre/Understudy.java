package net.voxelindustry.voidheart.common.content.theatre;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.mob.VoidMonster;
import net.voxelindustry.voidheart.common.content.theatre.UnderstudyRepertoire.Act;
import net.voxelindustry.voidheart.common.content.theatre.UnderstudyRepertoire.Blow;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds.MobSounds;
import org.jspecify.annotations.Nullable;

import java.util.EnumSet;
import java.util.List;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The Grand Theatre's Understudy: a blank tailor's dummy from the wardrobe. On sight it dresses in a copy of its foe's armour and mirrors how they
 * stand. Every kind of blow a player lands on it (sword, axe, bow, trident or spear, mace) it learns and plays back with a prop of its own from then
 * on, so one weapon keeps it simple and swapping builds it a repertoire. In a limelight's beam it performs: faster, but each act opens on a flourish.
 */
public class Understudy extends VoidMonster
{
    public static final float WIDTH = 0.7F;
    public static final float HEIGHT = 2.15F;
    /** How much larger than a player it is drawn. */
    public static final float SCALE = 1.1F;

    private static final EntityDataAccessor<Integer> DATA_REPERTOIRE = SynchedEntityData.defineId(Understudy.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ACT = SynchedEntityData.defineId(Understudy.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ACT_TICKS = SynchedEntityData.defineId(Understudy.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_PERFORMING = SynchedEntityData.defineId(Understudy.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_PROP = SynchedEntityData.defineId(Understudy.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_LIT = SynchedEntityData.defineId(Understudy.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_LEARN = SynchedEntityData.defineId(Understudy.class, EntityDataSerializers.INT);
    private static final List<EquipmentSlot> COSTUME_SLOTS = List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);
    @SuppressWarnings("unchecked")
    private static final EntityDataAccessor<ItemStack>[] DATA_COSTUME = new EntityDataAccessor[] {
            SynchedEntityData.defineId(Understudy.class, EntityDataSerializers.ITEM_STACK),
            SynchedEntityData.defineId(Understudy.class, EntityDataSerializers.ITEM_STACK),
            SynchedEntityData.defineId(Understudy.class, EntityDataSerializers.ITEM_STACK),
            SynchedEntityData.defineId(Understudy.class, EntityDataSerializers.ITEM_STACK) };

    public static final int HEALTH = 100;
    private static final double ARMOR = 4;
    private static final double SPEED = 0.27;
    private static final double FOLLOW_RANGE = 32;
    private static final int EXPERIENCE = 25;
    public static final Identifier LIT_SPEED = Identifier.fromNamespaceAndPath(MODID, "understudy_limelight");

    private static final int LEARN_TICKS = 20;
    /** How often it checks whether its foe is in sight to dress as them. */
    private static final int DRESS_CHECK_EVERY = 10;
    /** How near its foe must be for it to mirror their crouch. */
    private static final double MIRROR_REACH = 16;
    private static final int REPATH_TICKS = 8;
    private static final double CHASE_SPEED = 1.0;
    private static final double BACK_OFF_SPEED = 1.15;
    private static final float ARROW_VELOCITY = 1.6F;
    private static final float ARROW_INACCURACY = 4;
    /** What an arrow loses in height each tick it flies, as {@code AbstractArrow} pulls it. */
    private static final double ARROW_GRAVITY = 0.05;

    private int actCooldown;
    private long litUntil = Long.MIN_VALUE;
    private float actYaw;
    private @Nullable LivingEntity actTarget;
    private boolean actLanded;
    private boolean leapt;
    private @Nullable UUID dressedAs;

    public Understudy(EntityType<? extends Understudy> type, Level level)
    {
        super(type, level);
        xpReward = EXPERIENCE;
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return attributes(HEALTH, Act.SLAP.damage, SPEED)
                .add(Attributes.ARMOR, ARMOR)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.3)
                .add(Attributes.FOLLOW_RANGE, FOLLOW_RANGE);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_REPERTOIRE, 0);
        builder.define(DATA_ACT, 0);
        builder.define(DATA_ACT_TICKS, 0);
        builder.define(DATA_PERFORMING, false);
        builder.define(DATA_PROP, 0);
        builder.define(DATA_LIT, false);
        builder.define(DATA_LEARN, 0);
        for (var costume : DATA_COSTUME)
            builder.define(costume, ItemStack.EMPTY);
    }

    @Override
    protected void registerGoals()
    {
        goalSelector.addGoal(1, new PlayGoal());
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.7));
        addIdleGoals(6);
        addPlayerTarget(true);
    }

    @Override
    protected MobSounds sounds()
    {
        return VoidHeartSounds.UNDERSTUDY;
    }

    // State ---------------------------------------------------------------------------------------------------------------

    public int repertoire()
    {
        return entityData.get(DATA_REPERTOIRE);
    }

    public boolean knows(Act act)
    {
        return UnderstudyRepertoire.knows(repertoire(), act);
    }

    /** Sets what it knows, for loading, commands and tests. */
    public void setRepertoire(int repertoire)
    {
        entityData.set(DATA_REPERTOIRE, repertoire);
    }

    /** The act it is playing, or null. */
    public @Nullable Act act()
    {
        return UnderstudyRepertoire.decode(entityData.get(DATA_ACT));
    }

    public int actTicks()
    {
        return entityData.get(DATA_ACT_TICKS);
    }

    /** Whether the act it is playing opened on a flourish, in the light. */
    public boolean isPerforming()
    {
        return entityData.get(DATA_PERFORMING);
    }

    /** The prop in its hands: the act it plays, or the last it played or learned. */
    public @Nullable Act prop()
    {
        return UnderstudyRepertoire.decode(entityData.get(DATA_PROP));
    }

    public boolean isLit()
    {
        return entityData.get(DATA_LIT);
    }

    public int learnTicks()
    {
        return entityData.get(DATA_LEARN);
    }

    /** The copy of its foe's armour it is dressed in, for that slot, or empty. */
    public ItemStack costume(EquipmentSlot slot)
    {
        int index = COSTUME_SLOTS.indexOf(slot);
        return index < 0 ? ItemStack.EMPTY : entityData.get(DATA_COSTUME[index]);
    }

    public int actCooldown()
    {
        return actCooldown;
    }

    /** Called by a limelight whose beam falls on it. */
    public void light(long now)
    {
        litUntil = now + UnderstudyRepertoire.LIT_GRACE;
    }

    @Override
    public void addAdditionalSaveData(ValueOutput output)
    {
        super.addAdditionalSaveData(output);
        output.putInt("Repertoire", repertoire());
        output.putInt("Prop", entityData.get(DATA_PROP));
        for (int i = 0; i < COSTUME_SLOTS.size(); i++)
            output.store("Costume" + COSTUME_SLOTS.get(i).getName(), ItemStack.OPTIONAL_CODEC, entityData.get(DATA_COSTUME[i]));
    }

    @Override
    public void readAdditionalSaveData(ValueInput input)
    {
        super.readAdditionalSaveData(input);
        setRepertoire(input.getIntOr("Repertoire", 0));
        entityData.set(DATA_PROP, input.getIntOr("Prop", 0));
        for (int i = 0; i < COSTUME_SLOTS.size(); i++)
            entityData.set(DATA_COSTUME[i], input.read("Costume" + COSTUME_SLOTS.get(i).getName(), ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY));
    }

    // Learning ---------------------------------------------------------------------------------------------------------

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount)
    {
        var blow = blowOf(source);
        boolean hurt = super.hurtServer(level, source, amount);
        if (hurt && isAlive())
            learn(level, blow);
        return hurt;
    }

    /** What kind of blow a player landed: what they struck with in hand, or what they shot or threw. */
    public static Blow blowOf(DamageSource source)
    {
        if (!(source.getEntity() instanceof Player player))
            return Blow.OTHER;
        var direct = source.getDirectEntity();
        if (direct instanceof ThrownTrident)
            return Blow.TRIDENT;
        if (direct instanceof AbstractArrow)
            return Blow.ARROW;
        if (direct != player)
            return Blow.OTHER;
        var weapon = source.getWeaponItem();
        if (weapon == null || weapon.isEmpty())
            return Blow.OTHER;
        if (weapon.is(ItemTags.SWORDS))
            return Blow.SWORD;
        if (weapon.is(ItemTags.AXES))
            return Blow.AXE;
        if (weapon.is(Items.MACE))
            return Blow.MACE;
        if (weapon.is(Items.TRIDENT))
            return Blow.TRIDENT;
        if (weapon.is(ItemTags.SPEARS))
            return Blow.SPEAR;
        return Blow.OTHER;
    }

    private void learn(ServerLevel level, Blow blow)
    {
        int before = repertoire();
        int after = UnderstudyRepertoire.learn(before, blow);
        if (after == before)
            return;
        setRepertoire(after);
        if (act() == null)
            entityData.set(DATA_PROP, UnderstudyRepertoire.encode(blow.act()));
        entityData.set(DATA_LEARN, 1);
        playSound(VoidHeartSounds.UNDERSTUDY_LEARN, 1.2F, 0.9F + random.nextFloat() * 0.2F);
        level.sendParticles(ParticleTypes.NOTE, getX(), getY() + HEIGHT + 0.3, getZ(), 3, 0.4, 0.1, 0.4, 1);
    }

    // Dressing ---------------------------------------------------------------------------------------------------------

    /** Dresses in a copy of a player's armour, as they wear it. */
    public void dressAs(ServerLevel level, Player player)
    {
        dressedAs = player.getUUID();
        boolean changed = false;
        for (int i = 0; i < COSTUME_SLOTS.size(); i++)
        {
            var worn = player.getItemBySlot(COSTUME_SLOTS.get(i));
            var copy = worn.isEmpty() ? ItemStack.EMPTY : worn.copyWithCount(1);
            if (!ItemStack.matches(copy, entityData.get(DATA_COSTUME[i])))
                changed = true;
            entityData.set(DATA_COSTUME[i], copy);
        }
        if (!changed)
            return;
        playSound(VoidHeartSounds.UNDERSTUDY_DRESS, 1.2F, 0.9F + random.nextFloat() * 0.2F);
        level.sendParticles(ParticleTypes.POOF, getX(), getY() + 1.1, getZ(), 14, 0.3, 0.6, 0.3, 0.02);
    }

    // Ticking ----------------------------------------------------------------------------------------------------------

    @Override
    public void aiStep()
    {
        super.aiStep();
        if (level() instanceof ServerLevel level)
        {
            if (actCooldown > 0)
                actCooldown--;
            if (learnTicks() > 0)
                entityData.set(DATA_LEARN, learnTicks() >= LEARN_TICKS ? 0 : learnTicks() + 1);
            tickLight(level);
            tickMirror(level);
            tickAct(level);
        }
        else
            clientEffects();
    }

    private void tickLight(ServerLevel level)
    {
        boolean lit = level.getGameTime() < litUntil;
        if (lit == isLit())
            return;
        entityData.set(DATA_LIT, lit);
        var speed = getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null)
            return;
        speed.removeModifier(LIT_SPEED);
        if (lit)
            speed.addTransientModifier(new AttributeModifier(LIT_SPEED, UnderstudyRepertoire.LIT_SPEED - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }

    /** It dresses as its foe once it sees them, and stands as they stand. */
    private void tickMirror(ServerLevel level)
    {
        var target = getTarget();
        if (!(target instanceof Player player) || !player.isAlive())
        {
            if (getPose() == Pose.CROUCHING)
                setPose(Pose.STANDING);
            return;
        }
        if ((tickCount + getId()) % DRESS_CHECK_EVERY == 0 && !player.getUUID().equals(dressedAs) && hasLineOfSight(player))
            dressAs(level, player);
        boolean crouch = act() == null && player.isCrouching() && distanceTo(player) <= MIRROR_REACH;
        var pose = crouch ? Pose.CROUCHING : Pose.STANDING;
        if (getPose() != pose && (getPose() == Pose.STANDING || getPose() == Pose.CROUCHING))
            setPose(pose);
    }

    private void clientEffects()
    {
        var act = act();
        if (act != null && isPerforming() && actTicks() <= UnderstudyRepertoire.FLOURISH_TICKS && random.nextInt(2) == 0)
            level().addParticle(ParticleTypes.WAX_ON, getRandomX(0.8), getY() + 0.4 + random.nextDouble() * 1.8, getRandomZ(0.8), 0, 0.05, 0);
        if (isLit() && random.nextInt(6) == 0)
            level().addParticle(ParticleTypes.END_ROD, getRandomX(0.6), getY() + random.nextDouble() * 2, getRandomZ(0.6), 0, 0.01, 0);
    }

    // Acts -------------------------------------------------------------------------------------------------------------

    /** Opens an act at its foe, or straight ahead with none. False when it is busy or doesn't know it. */
    public boolean startAct(Act act, @Nullable LivingEntity target)
    {
        if (act() != null || !knows(act))
            return false;
        actTarget = target == this ? null : target;
        actLanded = false;
        leapt = false;
        if (actTarget != null)
            turnToward(actTarget);
        actYaw = yBodyRot;
        boolean lit = isLit();
        entityData.set(DATA_ACT, UnderstudyRepertoire.encode(act));
        entityData.set(DATA_ACT_TICKS, 1);
        entityData.set(DATA_PERFORMING, lit);
        if (act != Act.SLAP)
            entityData.set(DATA_PROP, UnderstudyRepertoire.encode(act));
        if (getPose() == Pose.CROUCHING)
            setPose(Pose.STANDING);
        getNavigation().stop();
        if (lit)
            playSound(VoidHeartSounds.UNDERSTUDY_FLOURISH, 1.4F, 0.95F + random.nextFloat() * 0.1F);
        return true;
    }

    private void tickAct(ServerLevel level)
    {
        var act = act();
        if (act == null)
            return;
        int ticks = actTicks();
        boolean lit = isPerforming();
        int strike = UnderstudyRepertoire.strikeAt(act, lit);
        var target = actTarget != null && actTarget.isAlive() ? actTarget : null;
        // It follows its foe through the windup, then holds the way it struck
        if (ticks < strike && target != null)
        {
            turnToward(target);
            actYaw = yBodyRot;
        }
        else if (act != Act.MACE || onGround())
        {
            setYRot(actYaw);
            setYBodyRot(actYaw);
            setYHeadRot(actYaw);
        }
        if (ticks == strike)
            strike(level, act, target);
        else if (ticks > strike)
            follow(level, act, target, ticks - strike);

        boolean airborne = act == Act.MACE && leapt && !actLanded && ticks - strike < UnderstudyRepertoire.MACE_AIR_LIMIT;
        if (ticks >= UnderstudyRepertoire.length(act, lit) && !airborne)
        {
            entityData.set(DATA_ACT, 0);
            entityData.set(DATA_ACT_TICKS, 0);
            actCooldown = UnderstudyRepertoire.recovery(act, lit);
            actTarget = null;
        }
        else
            entityData.set(DATA_ACT_TICKS, ticks + 1);
    }

    private void strike(ServerLevel level, Act act, @Nullable LivingEntity target)
    {
        switch (act)
        {
            case SLAP ->
            {
                playSound(VoidHeartSounds.UNDERSTUDY_SWING, 1.0F, 1.3F);
                if (target != null && distanceTo(target) <= act.reachTo + 0.5)
                    target.hurtServer(level, damageSources().mobAttack(this), act.damage);
            }
            case SWORD, AXE ->
            {
                playSound(act == Act.AXE ? VoidHeartSounds.UNDERSTUDY_CHOP : VoidHeartSounds.UNDERSTUDY_SWING, 1.2F, 0.9F + random.nextFloat() * 0.2F);
                swing(level, act);
            }
            case BOW -> loose(level, target);
            case TRIDENT ->
            {
                playSound(VoidHeartSounds.UNDERSTUDY_THRUST, 1.2F, 0.9F + random.nextFloat() * 0.2F);
                dash(null, UnderstudyRepertoire.THRUST_SPEED, 0.1);
            }
            case MACE ->
            {
                playSound(VoidHeartSounds.UNDERSTUDY_SWING, 1.2F, 0.7F);
                leapt = true;
                double distance = target == null ? 3 : Math.sqrt(Mth.square(target.getX() - getX()) + Mth.square(target.getZ() - getZ()));
                dash(target, Mth.clamp(distance * 0.12, 0.2, 0.8), UnderstudyRepertoire.MACE_LEAP_LIFT);
            }
        }
    }

    /** What an act does after its strike: a thrust carries on into whoever it meets, a leap slams down where it lands. */
    private void follow(ServerLevel level, Act act, @Nullable LivingEntity target, int after)
    {
        if (actLanded)
            return;
        if (act == Act.TRIDENT && after <= UnderstudyRepertoire.STRIKE_TICKS)
        {
            // The thrust is a short charge, driven on until it meets someone
            if (onGround())
                dash(null, UnderstudyRepertoire.THRUST_SPEED, getDeltaMovement().y);
            for (var struck : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(0.5), this::isFoe))
            {
                actLanded = true;
                struck.hurtServer(level, damageSources().mobAttack(this), act.damage);
                push(struck, 0.7);
            }
        }
        else if (act == Act.MACE && after > 2 && onGround())
            slam(level);
    }

    private boolean isFoe(LivingEntity entity)
    {
        return entity != this && entity.isAlive() && !entity.isSpectator() && !(entity instanceof Understudy)
               && !(entity instanceof Player player && player.isCreative());
    }

    /** A sword's slash or an axe's chop: everything in the arc before it within reach. */
    private void swing(ServerLevel level, Act act)
    {
        var source = damageSources().mobAttack(this);
        for (var struck : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(act.reachTo, 1, act.reachTo), this::isFoe))
        {
            if (distanceTo(struck) > act.reachTo + struck.getBbWidth() / 2 || !UnderstudyRepertoire.inFront(struck.getX() - getX(), struck.getZ() - getZ(), actYaw))
                continue;
            if (act == Act.AXE && struck.applyItemBlocking(level, source, act.damage) > 0)
            {
                // Like any axe, it knocks a raised shield aside
                var shield = struck.getItemBlockingWith();
                var blocks = shield == null ? null : shield.get(DataComponents.BLOCKS_ATTACKS);
                if (blocks != null)
                    blocks.disable(level, struck, UnderstudyRepertoire.AXE_SHIELD_SECONDS, shield);
                continue;
            }
            if (struck.hurtServer(level, source, act.damage))
                push(struck, act == Act.AXE ? 0.5 : 0.3);
        }
        float yaw = actYaw * Mth.DEG_TO_RAD;
        level.sendParticles(ParticleTypes.SWEEP_ATTACK, getX() - Mth.sin(yaw) * 1.4, getY() + 1.2, getZ() + Mth.cos(yaw) * 1.4, 1, 0, 0, 0, 0);
    }

    private void loose(ServerLevel level, @Nullable LivingEntity target)
    {
        var arrow = ProjectileUtil.getMobArrow(this, new ItemStack(Items.ARROW), 1, new ItemStack(Items.BOW));
        arrow.setBaseDamage(Act.BOW.damage / ARROW_VELOCITY);
        arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
        double dx;
        double dy;
        double dz;
        if (target != null)
        {
            dx = target.getX() - getX();
            dy = target.getY(1.0 / 3) - arrow.getY();
            dz = target.getZ() - getZ();
            // Lift the aim by what gravity takes over the flight, rather than a skeleton's rule of thumb, which overshoots from its height
            double flight = Math.sqrt(dx * dx + dz * dz) / ARROW_VELOCITY;
            dy += ARROW_GRAVITY * flight * (flight + 1) / 2;
        }
        else
        {
            float yaw = actYaw * Mth.DEG_TO_RAD;
            dx = -Mth.sin(yaw);
            dy = 0;
            dz = Mth.cos(yaw);
        }
        Projectile.spawnProjectileUsingShoot(arrow, level, new ItemStack(Items.ARROW), dx, dy, dz, ARROW_VELOCITY, ARROW_INACCURACY);
        playSound(VoidHeartSounds.UNDERSTUDY_LOOSE, 1.0F, 0.9F + random.nextFloat() * 0.2F);
    }

    private void slam(ServerLevel level)
    {
        actLanded = true;
        playSound(VoidHeartSounds.UNDERSTUDY_SLAM, 1.6F, 0.8F + random.nextFloat() * 0.2F);
        level.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 0.2, getZ(), 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.POOF, getX(), getY() + 0.2, getZ(), 24, 1.2, 0.1, 1.2, 0.05);
        var source = damageSources().mobAttack(this);
        double radius = UnderstudyRepertoire.MACE_RADIUS;
        for (var struck : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(radius, 1, radius), this::isFoe))
        {
            float damage = UnderstudyRepertoire.slamDamage(Math.sqrt(Mth.square(struck.getX() - getX()) + Mth.square(struck.getZ() - getZ())));
            if (damage > 0 && struck.hurtServer(level, source, damage))
                push(struck, 0.6);
        }
    }

    /** Throws itself at its foe, or straight ahead with none. */
    private void dash(@Nullable LivingEntity target, double speed, double lift)
    {
        float yaw = actYaw * Mth.DEG_TO_RAD;
        var toward = target != null ? new Vec3(target.getX() - getX(), 0, target.getZ() - getZ()) : new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw));
        var flat = toward.lengthSqr() < 1.0E-4 ? Vec3.ZERO : toward.normalize().scale(speed);
        setDeltaMovement(flat.x, lift, flat.z);
        needsSync = true;
    }

    private void push(LivingEntity target, double strength)
    {
        double resist = 1 - target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
        var away = new Vec3(target.getX() - getX(), 0, target.getZ() - getZ());
        if (away.lengthSqr() < 1.0E-4 || resist <= 0)
            return;
        away = away.normalize().scale(strength * resist);
        target.setDeltaMovement(target.getDeltaMovement().add(away.x, 0.3 * resist, away.z));
        if (target instanceof ServerPlayer player)
        {
            player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket(player));
            player.syncVelocity = false;
        }
        else
            target.needsSync = true;
    }

    private void turnToward(LivingEntity target)
    {
        float yaw = (float) (Mth.atan2(target.getZ() - getZ(), target.getX() - getX()) * Mth.RAD_TO_DEG) - 90;
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
    }

    @Override
    public boolean causeFallDamage(double fallDistance, float multiplier, DamageSource source)
    {
        // Its own leaps never hurt it
        return act() == Act.MACE ? false : super.causeFallDamage(fallDistance, multiplier, source);
    }

    // Goals ------------------------------------------------------------------------------------------------------------

    /** Closes on its foe and plays what it knows at them; knowing only the bow, it keeps its distance and shoots. */
    private final class PlayGoal extends Goal
    {
        private int repathDelay;

        private PlayGoal()
        {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse()
        {
            var target = getTarget();
            return target != null && target.isAlive();
        }

        @Override
        public boolean canContinueToUse()
        {
            return canUse() || act() != null;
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
        }

        @Override
        public void tick()
        {
            // Running goals tick between the checks that would stop them, so nothing may start once this goal is due to stop
            if (!canContinueToUse())
                return;
            var target = getTarget();
            if (target == null)
                return;
            getLookControl().setLookAt(target, 30, 30);
            if (act() != null)
            {
                getNavigation().stop();
                return;
            }
            double distance = distanceTo(target);
            if (actCooldown == 0 && hasLineOfSight(target))
            {
                var playable = UnderstudyRepertoire.playable(repertoire(), distance);
                if (!playable.isEmpty() && startAct(playable.get(random.nextInt(playable.size())), target))
                    return;
            }
            if (--repathDelay > 0)
                return;
            repathDelay = REPATH_TICKS;
            if (UnderstudyRepertoire.keepsDistance(repertoire()))
            {
                if (distance < UnderstudyRepertoire.BOW_STANDOFF - 2)
                {
                    var away = LandRandomPos.getPosAway(Understudy.this, 10, 4, target.position());
                    if (away != null)
                        getNavigation().moveTo(away.x, away.y, away.z, BACK_OFF_SPEED);
                    return;
                }
                if (distance <= Act.BOW.reachTo - 2 && hasLineOfSight(target))
                {
                    getNavigation().stop();
                    return;
                }
            }
            getNavigation().moveTo(target, CHASE_SPEED);
        }
    }
}
