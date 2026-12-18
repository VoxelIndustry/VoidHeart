package net.voxelindustry.voidheart.common.content.glassed;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.glassed.SandcladShell.Source;
import net.voxelindustry.voidheart.common.content.mob.VoidMonster;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds.MobSounds;
import org.jspecify.annotations.Nullable;

import java.util.EnumSet;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The Glassed Wastes' Sandclad: packed sand over a skeleton of glass. Clad, it is slow and heavily armoured, sweeps an arm that throws sand in the
 * face, and is heavy enough to break brittle glass under it at once, landing hard when it falls through. Every blow that lands knocks a plate of its
 * coat loose. Bare, its glass shows: it is fast and lunges, takes double damage, and makes for the nearest sandfall, sinking sand or dune to gather
 * its coat back, clad again only once the coat is whole.
 */
public class Sandclad extends VoidMonster
{
    public static final float WIDTH = 0.95F;
    public static final float HEIGHT = 2.3F;

    private static final EntityDataAccessor<Integer> DATA_PLATES = SynchedEntityData.defineId(Sandclad.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_BARE = SynchedEntityData.defineId(Sandclad.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_GATHERING = SynchedEntityData.defineId(Sandclad.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_SWEEP = SynchedEntityData.defineId(Sandclad.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_LUNGE = SynchedEntityData.defineId(Sandclad.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_STUN = SynchedEntityData.defineId(Sandclad.class, EntityDataSerializers.INT);

    public static final int HEALTH = 110;
    private static final double BASE_ARMOR = 2;
    private static final double FOLLOW_RANGE = 32;
    private static final int EXPERIENCE = 25;
    private static final float CLOSE_DAMAGE = 6;
    private static final double CLOSE_REACH = 2.2;
    private static final int CLOSE_COOLDOWN = 20;

    private static final Identifier CLAD_ARMOR_ID = Identifier.fromNamespaceAndPath(MODID, "sandclad_clad_armor");
    private static final Identifier CLAD_WEIGHT_ID = Identifier.fromNamespaceAndPath(MODID, "sandclad_clad_weight");
    private static final Identifier BARE_SPEED_ID = Identifier.fromNamespaceAndPath(MODID, "sandclad_bare_speed");

    /** How far it looks for sand to gather, and how often. */
    private static final int SAND_SEARCH = 14;
    private static final int SAND_SEARCH_HEIGHT = 4;
    private static final int SAND_SEARCH_EVERY = 20;
    /** How far up it looks for a sandfall pouring over it. */
    private static final int SANDFALL_REACH = 32;
    private static final int SANDFALL_CHECK_EVERY = 5;
    /** A sinking patch or a sandfall is worth this many blocks more walking than a plain dune. */
    private static final double SINKING_PREFERENCE = 4;
    private static final double SANDFALL_PREFERENCE = 8;
    private static final double SEEK_SPEED = 1.0;
    private static final double CHASE_SPEED = 1.0;
    private static final int REPATH_TICKS = 10;

    private final SandcladShell shell = new SandcladShell();
    private int sweepCooldown;
    private int lungeCooldown;
    private int closeCooldown;
    private boolean lungeLanded;
    private double airborneFrom = Double.NaN;
    private boolean inSandfall;
    private @Nullable BlockPos sandSpot;
    private int sandSearchDelay;
    /** The way it faced as it drew its arm back, held until the sweep is spent so the arc lands where the windup showed. */
    private float sweepYaw;

    public Sandclad(EntityType<? extends Sandclad> type, Level level)
    {
        super(type, level);
        xpReward = EXPERIENCE;
        // Born clad: its coat's armour and weight hold from the first tick, not only once something changes it
        syncShell();
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return attributes(HEALTH, SandcladShell.SWEEP_DAMAGE, SandcladShell.CLAD_SPEED)
                .add(Attributes.ARMOR, BASE_ARMOR)
                .add(Attributes.STEP_HEIGHT, 1)
                .add(Attributes.FOLLOW_RANGE, FOLLOW_RANGE);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_PLATES, SandcladShell.PLATES);
        builder.define(DATA_BARE, false);
        builder.define(DATA_GATHERING, false);
        builder.define(DATA_SWEEP, 0);
        builder.define(DATA_LUNGE, 0);
        builder.define(DATA_STUN, 0);
    }

    @Override
    protected void registerGoals()
    {
        goalSelector.addGoal(1, new SeekSandGoal());
        goalSelector.addGoal(2, new FightGoal());
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
        addIdleGoals(6);
        addPlayerTarget(true);
    }

    @Override
    protected MobSounds sounds()
    {
        return VoidHeartSounds.SANDCLAD;
    }

    // State ---------------------------------------------------------------------------------------------------------------

    /** Plates of its coat it wears, from none to {@link SandcladShell#PLATES}. */
    public int plates()
    {
        return entityData.get(DATA_PLATES);
    }

    public boolean isBare()
    {
        return entityData.get(DATA_BARE);
    }

    /** Whether it stands in sand gathering its coat back. */
    public boolean isGathering()
    {
        return entityData.get(DATA_GATHERING);
    }

    public int sweepTicks()
    {
        return entityData.get(DATA_SWEEP);
    }

    public int lungeTicks()
    {
        return entityData.get(DATA_LUNGE);
    }

    public int stunTicks()
    {
        return entityData.get(DATA_STUN);
    }

    public boolean isBusy()
    {
        return sweepTicks() > 0 || lungeTicks() > 0 || stunTicks() > 0;
    }

    /** Its weight breaks brittle glass under it at once, while clad. */
    public boolean breaksGlass()
    {
        return shell.breaksGlass();
    }

    @Override
    public void addAdditionalSaveData(ValueOutput output)
    {
        super.addAdditionalSaveData(output);
        output.putInt("Plates", shell.plates());
        output.putBoolean("Bare", shell.isBare());
    }

    @Override
    public void readAdditionalSaveData(ValueInput input)
    {
        super.readAdditionalSaveData(input);
        setShell(input.getIntOr("Plates", SandcladShell.PLATES), input.getBooleanOr("Bare", false));
    }

    /** Sets its coat, for loading, commands and tests. */
    public void setShell(int plates, boolean bare)
    {
        shell.set(plates, bare);
        syncShell();
    }

    private void syncShell()
    {
        entityData.set(DATA_PLATES, shell.plates());
        entityData.set(DATA_BARE, shell.isBare());
        var armor = getAttribute(Attributes.ARMOR);
        var weight = getAttribute(Attributes.KNOCKBACK_RESISTANCE);
        var speed = getAttribute(Attributes.MOVEMENT_SPEED);
        if (armor == null || weight == null || speed == null)
            return;
        if (shell.isBare())
        {
            armor.removeModifier(CLAD_ARMOR_ID);
            weight.removeModifier(CLAD_WEIGHT_ID);
            set(speed, BARE_SPEED_ID, SandcladShell.BARE_SPEED - SandcladShell.CLAD_SPEED);
        }
        else
        {
            set(armor, CLAD_ARMOR_ID, SandcladShell.CLAD_ARMOR);
            set(weight, CLAD_WEIGHT_ID, 1);
            speed.removeModifier(BARE_SPEED_ID);
        }
    }

    private static void set(net.minecraft.world.entity.ai.attributes.AttributeInstance attribute, Identifier id, double amount)
    {
        attribute.removeModifier(id);
        attribute.addTransientModifier(new AttributeModifier(id, amount, AttributeModifier.Operation.ADD_VALUE));
    }

    // Blows -------------------------------------------------------------------------------------------------------------

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount)
    {
        boolean wasBare = shell.isBare();
        boolean hurt = super.hurtServer(level, source, amount * shell.damageFactor());
        // Only a blow knocks its coat loose: something struck it, not fire, falling or the sand pouring on it
        if (hurt && source.getEntity() != null && shell.struck() > 0)
        {
            shedEffects(level, 1);
            if (shell.isBare() && !wasBare)
                strippedEffects(level);
            syncShell();
        }
        return hurt;
    }

    private void shedEffects(ServerLevel level, int plates)
    {
        playSound(VoidHeartSounds.SANDCLAD_SHED, 1.1F, 0.85F + random.nextFloat() * 0.3F);
        level.sendParticles(sand(), getX(), getY() + getBbHeight() * 0.55, getZ(), 14 * plates, getBbWidth() * 0.5, getBbHeight() * 0.3, getBbWidth() * 0.5, 0.15);
    }

    private void strippedEffects(ServerLevel level)
    {
        playSound(VoidHeartSounds.SANDCLAD_BARE, 1.3F, 0.9F);
        level.sendParticles(ParticleTypes.END_ROD, getX(), getY() + getBbHeight() * 0.6, getZ(), 6, 0.3, 0.5, 0.3, 0.02);
        sandSearchDelay = 0;
    }

    private static BlockParticleOption sand()
    {
        return new BlockParticleOption(ParticleTypes.BLOCK, VoidHeartBlocks.VOID_SAND.defaultBlockState());
    }

    // Ticking ----------------------------------------------------------------------------------------------------------

    @Override
    public void tick()
    {
        super.tick();
        if (level() instanceof ServerLevel server)
            tickServer(server);
        else
            tickClient();
    }

    private void tickServer(ServerLevel level)
    {
        if (isDormant())
            return;
        if (sweepCooldown > 0)
            sweepCooldown--;
        if (lungeCooldown > 0)
            lungeCooldown--;
        if (closeCooldown > 0)
            closeCooldown--;

        tickLanding(level);
        tickGathering(level);

        int stun = stunTicks();
        if (stun > 0)
        {
            getNavigation().stop();
            entityData.set(DATA_STUN, stun >= SandcladShell.STUN_TICKS ? 0 : stun + 1);
        }
        tickSweep(level);
        tickLunge(level);
    }

    /** Clad, a drop of a block or more lands it hard: plates shaken loose and stunned a moment. */
    private void tickLanding(ServerLevel level)
    {
        if (!onGround())
        {
            airborneFrom = Double.isNaN(airborneFrom) ? getY() : Math.max(airborneFrom, getY());
            return;
        }
        if (Double.isNaN(airborneFrom))
            return;
        double drop = airborneFrom - getY();
        airborneFrom = Double.NaN;
        if (lungeTicks() > 0)
            return;
        int shed = shell.landed(drop);
        if (shed > 0)
        {
            playSound(VoidHeartSounds.SANDCLAD_LAND, 1.4F, 0.8F);
            shedEffects(level, shed);
            if (shell.isBare())
                strippedEffects(level);
            entityData.set(DATA_STUN, 1);
            entityData.set(DATA_SWEEP, 0);
            syncShell();
        }
    }

    private void tickGathering(ServerLevel level)
    {
        if (shell.plates() >= SandcladShell.PLATES)
        {
            entityData.set(DATA_GATHERING, false);
            return;
        }
        if (tickCount % SANDFALL_CHECK_EVERY == 0)
            inSandfall = underPouringSandfall(level);
        var source = sourceHere(level);
        entityData.set(DATA_GATHERING, source != Source.NONE);
        boolean wasBare = shell.isBare();
        if (shell.gather(source))
        {
            level.sendParticles(sand(), getX(), getY() + 0.4, getZ(), 6, 0.4, 0.2, 0.4, 0.02);
            if (wasBare && !shell.isBare())
            {
                playSound(VoidHeartSounds.SANDCLAD_CLAD, 1.3F, 0.8F);
                sandSpot = null;
            }
            syncShell();
        }
    }

    /** What it stands in that gives sand back, the best of them. */
    private Source sourceHere(Level level)
    {
        if (inSandfall)
            return Source.SANDFALL;
        var feet = blockPosition();
        if (level.getBlockState(feet).is(VoidHeartBlocks.SINKING_SAND) || level.getBlockState(feet.below()).is(VoidHeartBlocks.SINKING_SAND))
            return Source.SINKING;
        return onGround() && isSand(level.getBlockState(getOnPos())) ? Source.DUNE : Source.NONE;
    }

    private static boolean isSand(BlockState state)
    {
        return state.is(VoidHeartBlocks.VOID_SAND) || state.is(BlockTags.SAND);
    }

    /** Whether a sandfall pouring now reaches it, from any source over its column or beside it. */
    private boolean underPouringSandfall(ServerLevel level)
    {
        var box = getBoundingBox();
        long time = level.getGameTime();
        var cursor = new BlockPos.MutableBlockPos();
        var feet = blockPosition();
        for (int dx = -1; dx <= 1; dx++)
        {
            for (int dz = -1; dz <= 1; dz++)
            {
                for (int up = 1; up <= SANDFALL_REACH; up++)
                {
                    cursor.set(feet.getX() + dx, feet.getY() + up, feet.getZ() + dz);
                    if (!level.getBlockState(cursor).is(VoidHeartBlocks.SANDFALL_SOURCE))
                        continue;
                    if (level.getBlockEntity(cursor) instanceof SandfallSourceTile source)
                    {
                        var sheet = source.sheetBox(time, 0);
                        if (sheet != null && sheet.intersects(box))
                            return true;
                    }
                    break;
                }
            }
        }
        return false;
    }

    private void tickClient()
    {
        if (isDormant() || isInvisible())
            return;
        if (isGathering() && tickCount % 2 == 0)
        {
            // Sand drawn in to its glass from the ground around it
            double angle = random.nextDouble() * Math.PI * 2;
            double reach = 1.2 + random.nextDouble() * 0.6;
            double x = getX() + Math.cos(angle) * reach;
            double z = getZ() + Math.sin(angle) * reach;
            level().addParticle(sand(), x, getY() + 0.1, z, (getX() - x) * 0.25, 0.25, (getZ() - z) * 0.25);
        }
        if (!isBare() && getDeltaMovement().horizontalDistanceSqr() > 1.0E-4 && tickCount % 4 == 0)
            level().addParticle(new BlockParticleOption(ParticleTypes.FALLING_DUST, VoidHeartBlocks.VOID_SAND.defaultBlockState()),
                    getX() + (random.nextDouble() - 0.5) * getBbWidth(), getY() + getBbHeight() * random.nextDouble(), getZ() + (random.nextDouble() - 0.5) * getBbWidth(), 0, 0, 0);
    }

    // The sweep --------------------------------------------------------------------------------------------------------

    /** Draws its arm back to sweep, clad. */
    public boolean startSweep()
    {
        if (isBusy() || sweepCooldown > 0 || shell.isBare())
            return false;
        entityData.set(DATA_SWEEP, 1);
        sweepYaw = yBodyRot;
        getNavigation().stop();
        return true;
    }

    private void tickSweep(ServerLevel level)
    {
        int sweep = sweepTicks();
        if (sweep == 0)
            return;
        setYRot(sweepYaw);
        setYBodyRot(sweepYaw);
        setYHeadRot(sweepYaw);
        if (sweep == SandcladShell.SWEEP_WINDUP)
            sweep(level);
        if (sweep >= SandcladShell.SWEEP_TICKS)
        {
            entityData.set(DATA_SWEEP, 0);
            sweepCooldown = SandcladShell.SWEEP_COOLDOWN;
        }
        else
            entityData.set(DATA_SWEEP, sweep + 1);
    }

    private void sweep(ServerLevel level)
    {
        playSound(VoidHeartSounds.SANDCLAD_SWEEP, 1.4F, 0.8F + random.nextFloat() * 0.2F);
        float yaw = sweepYaw;
        var source = damageSources().mobAttack(this);
        for (var target : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(SandcladShell.SWEEP_REACH, 1, SandcladShell.SWEEP_REACH),
                entity -> entity != this && entity.isAlive() && !entity.isSpectator() && !(entity instanceof Sandclad)))
        {
            if (!SandcladShell.inSweep(target.getX() - getX(), target.getZ() - getZ(), yaw))
                continue;
            if (target.hurtServer(level, source, SandcladShell.SWEEP_DAMAGE))
            {
                push(target, 0.8);
                if (target instanceof Player)
                    target.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, SandcladShell.SWEEP_BLIND_TICKS, 0, false, false, true), this);
            }
        }
        // Sand thrown off its arm across the arc
        for (int step = -3; step <= 3; step++)
        {
            float angle = (yaw + step * (float) SandcladShell.SWEEP_ARC_DEGREES / 6) * Mth.DEG_TO_RAD;
            double x = getX() - Mth.sin(angle) * 2;
            double z = getZ() + Mth.cos(angle) * 2;
            level.sendParticles(sand(), x, getY() + 1.2, z, 6, 0.3, 0.3, 0.3, 0.05);
            level.sendParticles(ParticleTypes.CLOUD, x, getY() + 1.2, z, 1, 0.2, 0.2, 0.2, 0.01);
        }
    }

    // The lunge --------------------------------------------------------------------------------------------------------

    private @Nullable LivingEntity lungeTarget;

    /** Crouches to lunge, bare, at the target or, with none, straight ahead. */
    public boolean startLunge(@Nullable LivingEntity target)
    {
        if (isBusy() || lungeCooldown > 0 || !shell.isBare() || !onGround())
            return false;
        lungeTarget = target == this ? null : target;
        lungeLanded = false;
        entityData.set(DATA_LUNGE, 1);
        getNavigation().stop();
        return true;
    }

    private void tickLunge(ServerLevel level)
    {
        int lunge = lungeTicks();
        if (lunge == 0)
            return;
        var target = lungeTarget;
        if (lunge < SandcladShell.LUNGE_WINDUP && target != null)
            turnToward(target);
        if (lunge == SandcladShell.LUNGE_WINDUP)
            leap(target);
        if (lunge > SandcladShell.LUNGE_WINDUP && !lungeLanded && target != null && target.isAlive()
            && getBoundingBox().inflate(0.4).intersects(target.getBoundingBox()))
        {
            lungeLanded = true;
            target.hurtServer(level, damageSources().mobAttack(this), SandcladShell.LUNGE_DAMAGE);
            push(target, 0.6);
        }
        boolean landed = lunge > SandcladShell.LUNGE_WINDUP + 2 && onGround();
        if (landed || lunge >= SandcladShell.LUNGE_TICKS)
        {
            entityData.set(DATA_LUNGE, 0);
            lungeCooldown = SandcladShell.LUNGE_COOLDOWN;
            lungeTarget = null;
        }
        else
            entityData.set(DATA_LUNGE, lunge + 1);
    }

    private void leap(@Nullable LivingEntity target)
    {
        playSound(VoidHeartSounds.SANDCLAD_LUNGE, 1.2F, 0.9F + random.nextFloat() * 0.2F);
        Vec3 toward;
        double distance;
        if (target != null)
        {
            toward = new Vec3(target.getX() - getX(), 0, target.getZ() - getZ());
            distance = toward.length();
        }
        else
        {
            float yaw = yBodyRot * Mth.DEG_TO_RAD;
            toward = new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw));
            distance = SandcladShell.LUNGE_MIN;
        }
        var flat = toward.lengthSqr() < 1.0E-4 ? Vec3.ZERO : toward.normalize().scale(SandcladShell.lungeSpeed(distance));
        setDeltaMovement(flat.x, SandcladShell.LUNGE_LIFT, flat.z);
        needsSync = true;
    }

    /** Throws a creature it struck away from it, a little up. */
    private void push(LivingEntity target, double strength)
    {
        double resist = 1 - target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
        var away = new Vec3(target.getX() - getX(), 0, target.getZ() - getZ());
        if (away.lengthSqr() < 1.0E-4 || resist <= 0)
            return;
        away = away.normalize().scale(strength * resist);
        target.setDeltaMovement(target.getDeltaMovement().add(away.x, 0.3 * resist, away.z));
        if (target instanceof net.minecraft.server.level.ServerPlayer player)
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

    // Sand to gather ---------------------------------------------------------------------------------------------------

    /** The best spot of sand near it to stand on and gather: a pouring sandfall's foot, sinking sand or a dune, worth walking further for in that order. */
    private @Nullable BlockPos findSand(ServerLevel level)
    {
        var origin = blockPosition();
        BlockPos best = null;
        double bestScore = Double.MAX_VALUE;
        var cursor = new BlockPos.MutableBlockPos();
        for (int dy = -SAND_SEARCH_HEIGHT; dy <= SAND_SEARCH_HEIGHT; dy++)
        {
            for (int dz = -SAND_SEARCH; dz <= SAND_SEARCH; dz++)
            {
                for (int dx = -SAND_SEARCH; dx <= SAND_SEARCH; dx++)
                {
                    cursor.set(origin.getX() + dx, origin.getY() + dy, origin.getZ() + dz);
                    var state = level.getBlockState(cursor);
                    boolean sinking = state.is(VoidHeartBlocks.SINKING_SAND);
                    if (!sinking && !isSand(state))
                        continue;
                    var over = cursor.above();
                    if (!level.getBlockState(over).getCollisionShape(level, over).isEmpty()
                        || !level.getBlockState(over.above()).getCollisionShape(level, over.above()).isEmpty())
                        continue;
                    double score = Math.sqrt(dx * dx + dy * dy + dz * dz) - (sinking ? SINKING_PREFERENCE : 0);
                    if (score < bestScore)
                    {
                        bestScore = score;
                        best = over.immutable();
                    }
                }
            }
        }

        int chunkReach = SectionPos.blockToSectionCoord(SAND_SEARCH) + 1;
        for (int cx = -chunkReach; cx <= chunkReach; cx++)
        {
            for (int cz = -chunkReach; cz <= chunkReach; cz++)
            {
                var chunk = level.getChunkSource().getChunkNow(SectionPos.blockToSectionCoord(origin.getX()) + cx, SectionPos.blockToSectionCoord(origin.getZ()) + cz);
                if (chunk == null)
                    continue;
                for (var tile : chunk.getBlockEntities().values())
                {
                    if (!(tile instanceof SandfallSourceTile source) || source.length() <= 0)
                        continue;
                    var foot = source.getBlockPos().below(Math.round(source.length()));
                    if (Math.abs(foot.getX() - origin.getX()) > SAND_SEARCH || Math.abs(foot.getZ() - origin.getZ()) > SAND_SEARCH
                        || Math.abs(foot.getY() - origin.getY()) > SAND_SEARCH_HEIGHT * 2)
                        continue;
                    double score = Math.sqrt(foot.distSqr(origin)) - SANDFALL_PREFERENCE;
                    if (score < bestScore)
                    {
                        bestScore = score;
                        best = foot;
                    }
                }
            }
        }
        return best;
    }

    // Goals ------------------------------------------------------------------------------------------------------------

    /** Bare, it makes for sand and stands in it until its coat is whole, unless a foe is close enough to leap at. */
    private final class SeekSandGoal extends Goal
    {
        private int repathDelay;

        private SeekSandGoal()
        {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse()
        {
            if (!shell.isBare() || isBusy() || leapable())
                return false;
            if (--sandSearchDelay <= 0 && level() instanceof ServerLevel server)
            {
                sandSearchDelay = SAND_SEARCH_EVERY;
                sandSpot = findSand(server);
            }
            return sandSpot != null;
        }

        private boolean leapable()
        {
            var target = getTarget();
            return target != null && target.isAlive() && lungeCooldown == 0 && SandcladShell.canLunge(distanceTo(target)) && hasLineOfSight(target);
        }

        @Override
        public boolean canContinueToUse()
        {
            return shell.isBare() && sandSpot != null && !isBusy() && !leapable();
        }

        @Override
        public void start()
        {
            repathDelay = 0;
        }

        @Override
        public void tick()
        {
            if (sandSpot == null)
                return;
            if (isGathering())
            {
                getNavigation().stop();
                return;
            }
            if (--repathDelay <= 0)
            {
                repathDelay = REPATH_TICKS;
                getNavigation().moveTo(sandSpot.getX() + 0.5, sandSpot.getY(), sandSpot.getZ() + 0.5, SEEK_SPEED);
            }
        }

        @Override
        public void stop()
        {
            getNavigation().stop();
        }
    }

    /** Clad, it closes slowly and sweeps; bare, it leaps at its foe from a few blocks off and strikes close in. */
    private final class FightGoal extends Goal
    {
        private int repathDelay;

        private FightGoal()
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
            return canUse() || sweepTicks() > 0 || lungeTicks() > 0;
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
            if (stunTicks() > 0 || lungeTicks() > 0)
                return;
            if (sweepTicks() > 0)
            {
                if (sweepTicks() < SandcladShell.SWEEP_WINDUP)
                    turnToward(target);
                return;
            }
            double distance = distanceTo(target);
            if (shell.isBare())
            {
                if (SandcladShell.canLunge(distance) && lungeCooldown == 0 && hasLineOfSight(target))
                {
                    turnToward(target);
                    startLunge(target);
                    return;
                }
                if (distance <= CLOSE_REACH && closeCooldown == 0 && level() instanceof ServerLevel server)
                {
                    closeCooldown = CLOSE_COOLDOWN;
                    target.hurtServer(server, damageSources().mobAttack(Sandclad.this), CLOSE_DAMAGE);
                }
            }
            else if (distance <= SandcladShell.SWEEP_REACH - 0.4 && sweepCooldown == 0)
            {
                turnToward(target);
                startSweep();
                return;
            }
            if (--repathDelay <= 0)
            {
                repathDelay = REPATH_TICKS;
                getNavigation().moveTo(target, CHASE_SPEED);
            }
        }
    }
}
