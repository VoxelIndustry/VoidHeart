package net.voxelindustry.voidheart.common.content.mob;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.daedalus.SpeakingHornBlock;
import net.voxelindustry.voidheart.common.content.daedalus.SpeakingHornTile;
import net.voxelindustry.voidheart.common.content.daedalus.SpeakingHorns;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartEffects;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds.MobSounds;
import net.voxelindustry.voidheart.common.world.daedalus.CrierCry;
import net.voxelindustry.voidheart.common.world.daedalus.HornNetwork;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The Warren's warden: a hunched automaton whose head is a great brass bell-mouth, with bellows on its back. Idle, its cry comes out of distant speaking
 * horns rather than itself. In a fight it bellows whenever its foe stands before its own mouth or any horn within {@link CrierCry#REACH}: the bellows draw
 * in and the horns' throats light for {@link CrierCry#TELL_TICKS}, then every one of those mouths blasts a cone ({@link CrierCry}), striking, shoving and
 * deafening whatever stands in it, mobs too. Between cries it fights with its claws.
 */
public class Crier extends Automaton
{
    public static final ResourceKey<DamageType> CRY_DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath(MODID, "crier_cry"));
    public static final float CLAW_DAMAGE = 14;

    private static final EntityDataAccessor<Integer> DATA_CRY = SynchedEntityData.defineId(Crier.class, EntityDataSerializers.INT);

    private static final int    EXPERIENCE      = 90;
    private static final double SPEED           = 0.25;
    private static final double HEALTH          = 200;
    private static final double ARMOR           = 10;
    private static final double KNOCKBACK       = 0.6;
    private static final double SIGHT_RANGE     = 32;
    /** Ticks after it notices a foe before it may first cry, so it is first heard, not felt. */
    private static final int    FIRST_CRY_DELAY = 20;
    /** How far it turns toward its foe each tick of the tell, in degrees. */
    private static final float  CRY_TURN        = 18;
    /** The last ticks of the tell, through which it no longer turns: a foe who steps out of its mouth's way in time is spared. */
    private static final int    AIM_LOCK_TICKS  = 6;
    /** Where its bell-mouth opens, from its feet: how high, and how far ahead. */
    private static final double MOUTH_HEIGHT    = 1.65;
    private static final double MOUTH_FORWARD   = 1.0;
    /** The widest body a search for what a cry catches allows for. */
    private static final double WIDEST_CAUGHT   = 2.0;
    /** How loud its cry is out of its own mouth and out of a horn, and its idle cry out of a horn. */
    private static final float  CRY_VOLUME      = 3;
    private static final float  HORN_VOLUME     = 2;
    private static final float  AMBIENT_VOLUME  = 1.6F;
    /** Horns nearer than this are passed over for its idle cry while farther ones are in reach, so it is heard from afar. */
    private static final double DISTANT_HORN    = 8;

    private int cryCooldown = FIRST_CRY_DELAY;
    /** The horns that drew breath with its cry under way, the only ones that cry with it. */
    private final HashSet<BlockPos> warned = new HashSet<>();
    private boolean forceCry;

    /** A mouth the cry blasts out of: its own, or a horn's. */
    private record Mouth(Vec3 at, double dirX, double dirZ, double reach, @Nullable BlockPos horn)
    {
    }

    public Crier(EntityType<? extends Crier> type, Level level)
    {
        super(type, level);
        xpReward = EXPERIENCE;
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return attributes(HEALTH, CLAW_DAMAGE, SPEED)
                .add(Attributes.ARMOR, ARMOR)
                .add(Attributes.KNOCKBACK_RESISTANCE, KNOCKBACK)
                .add(Attributes.FOLLOW_RANGE, SIGHT_RANGE);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_CRY, 0);
    }

    /** Ticks into its cry, counting the tell, or 0 when it isn't crying. */
    public int cryTicks()
    {
        return entityData.get(DATA_CRY);
    }

    @Override
    protected void registerGoals()
    {
        goalSelector.addGoal(1, new CryGoal());
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1, true));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.6));
        addIdleGoals(6);
        addPlayerTarget(true);
    }

    @Override
    protected MobSounds sounds()
    {
        return VoidHeartSounds.CRIER;
    }

    /** While it draws breath its whole body turns with its head toward its foe, so its own mouth comes to bear and the tell faces them. */
    @Override
    protected void tickHeadTurn(float yBodyRotT)
    {
        if (cryTicks() > 0)
            yBodyRot = Mth.approachDegrees(yBodyRot, getYRot(), CRY_TURN);
        else
            super.tickHeadTurn(yBodyRotT);
    }

    @Override
    protected void customServerAiStep(ServerLevel level)
    {
        super.customServerAiStep(level);
        if (getTarget() == null)
            cryCooldown = Math.max(cryCooldown, FIRST_CRY_DELAY);
        else if (cryCooldown > 0)
            cryCooldown--;
    }

    /**
     * Cries at once if it has a target, wherever the target stands, whatever the cooldown: for review.
     *
     * @return whether it will
     */
    public boolean cryNow()
    {
        if (getTarget() == null || cryTicks() > 0)
            return false;
        cryCooldown = 0;
        forceCry = true;
        return true;
    }

    /** Idle, its cry comes out of a distant horn in reach, if there is one; otherwise, and in a fight, out of itself. */
    @Override
    public void playAmbientSound()
    {
        if (level() instanceof ServerLevel level && getTarget() == null && !isDormant() && !isSilent())
        {
            var from = ambientFrom(level);
            if (from != null)
            {
                level.playSound(null, from.x, from.y, from.z, getAmbientSound(), SoundSource.HOSTILE, AMBIENT_VOLUME, getVoicePitch());
                return;
            }
        }
        super.playAmbientSound();
    }

    /** Which horn's mouth its idle cry would come out of now, picked among the distant horns in reach, or null when none is. */
    public @Nullable Vec3 ambientFrom(ServerLevel level)
    {
        var horns = hornsInReach(level);
        var distant = horns.stream().filter(horn -> horn.distToCenterSqr(position()) >= DISTANT_HORN * DISTANT_HORN).toList();
        var from = distant.isEmpty() ? horns : distant;
        if (from.isEmpty())
            return null;
        var horn = from.get(random.nextInt(from.size()));
        return SpeakingHornTile.mouth(horn, level.getBlockState(horn));
    }

    /** The speaking horns standing within {@link CrierCry#REACH} of it, nearest first. */
    public List<BlockPos> hornsInReach(ServerLevel level)
    {
        var horns = new ArrayList<BlockPos>();
        for (var pos : SpeakingHorns.loaded(level))
        {
            if (CrierCry.inReach(pos.distToCenterSqr(position())) && level.getBlockState(pos).is(VoidHeartBlocks.SPEAKING_HORN))
                horns.add(pos);
        }
        horns.sort((a, b) -> Double.compare(a.distToCenterSqr(position()), b.distToCenterSqr(position())));
        return horns;
    }

    /** Its own mouth, facing the way it does, then every horn's in reach. */
    private List<Mouth> mouths(ServerLevel level)
    {
        var mouths = new ArrayList<Mouth>();
        double forwardX = -Mth.sin(getYRot() * Mth.DEG_TO_RAD);
        double forwardZ = Mth.cos(getYRot() * Mth.DEG_TO_RAD);
        mouths.add(new Mouth(new Vec3(getX() + forwardX * MOUTH_FORWARD, getY() + MOUTH_HEIGHT, getZ() + forwardZ * MOUTH_FORWARD), forwardX, forwardZ,
                CrierCry.OWN_REACH, null));
        for (var pos : hornsInReach(level))
        {
            var state = level.getBlockState(pos);
            var facing = state.getValue(SpeakingHornBlock.FACING);
            mouths.add(new Mouth(SpeakingHornTile.mouth(pos, state), facing.getStepX(), facing.getStepZ(), CrierCry.HORN_REACH, pos));
        }
        return mouths;
    }

    /** Whether its foe stands where a cry would reach them: before a horn in reach, or near enough before itself, once it has turned to them. */
    private boolean exposed(ServerLevel level, LivingEntity target)
    {
        double dx = target.getX() - getX();
        double dz = target.getZ() - getZ();
        double flat = Math.sqrt(dx * dx + dz * dz);
        // Measured from where its mouth will be once it has turned to them, as the cry will be
        double fromMouth = flat - Math.min(MOUTH_FORWARD, flat);
        if (fromMouth - target.getBbWidth() / 2 <= CrierCry.OWN_REACH && Math.abs(target.getY(0.5) - (getY() + MOUTH_HEIGHT)) <= CrierCry.VERTICAL
            && getSensing().hasLineOfSight(target))
            return true;
        for (var mouth : mouths(level))
        {
            if (mouth.horn() != null && caughtBy(level, mouth, target))
                return true;
        }
        return false;
    }

    private boolean caughtBy(ServerLevel level, Mouth mouth, LivingEntity creature)
    {
        if (!CrierCry.inCone(mouth.at().x, mouth.at().y, mouth.at().z, mouth.dirX(), mouth.dirZ(), mouth.reach(), creature.getX(), creature.getY(0.5), creature.getZ(),
                creature.getBbWidth() / 2))
            return false;
        var to = new Vec3(creature.getX(), creature.getY(0.5), creature.getZ());
        return level.clip(new ClipContext(mouth.at(), to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS;
    }

    private static boolean canBeCaught(LivingEntity entity)
    {
        return entity.isAlive() && !entity.isSpectator() && !(entity instanceof Player player && player.isCreative());
    }

    /** Draws breath through its own mouth and every horn in reach: the horns' throats light and wheeze, so whoever stands before one has warning. */
    private void drawBreath(ServerLevel level)
    {
        long until = level.getGameTime() + CrierCry.TELL_TICKS + HornNetwork.SOUNDING_TICKS;
        playSound(VoidHeartSounds.CRIER_DRAW, 1.6F, 1);
        warned.clear();
        for (var mouth : mouths(level))
        {
            if (mouth.horn() == null || !(level.getBlockEntity(mouth.horn()) instanceof SpeakingHornTile horn))
                continue;
            warned.add(mouth.horn());
            horn.glowUntil(level, until);
            level.playSound(null, mouth.at().x, mouth.at().y, mouth.at().z, VoidHeartSounds.CRIER_DRAW, SoundSource.HOSTILE, 0.8F, 1.1F);
        }
    }

    /** Blasts every mouth's cone at once, each creature struck once however many cones it stands in. */
    private void cry(ServerLevel level)
    {
        var struck = new HashSet<Integer>();
        long time = level.getGameTime();
        // Only the horns that drew breath with it cry, still standing and in reach: one it came near since gave no warning
        var mouths = mouths(level).stream().filter(mouth -> mouth.horn() == null || warned.contains(mouth.horn())).toList();
        warned.clear();
        // Every mouth is heard before anyone is deafened, or those it catches would never hear the cry that deafened them
        for (var mouth : mouths)
        {
            level.playSound(null, mouth.at().x, mouth.at().y, mouth.at().z, VoidHeartSounds.CRIER_CRY, SoundSource.HOSTILE,
                    mouth.horn() == null ? CRY_VOLUME : HORN_VOLUME, 0.9F + random.nextFloat() * 0.2F);
        }
        for (var mouth : mouths)
        {
            double reach = CrierCry.extent(mouth.reach(), WIDEST_CAUGHT);
            var around = new AABB(mouth.at(), mouth.at()).inflate(reach, CrierCry.VERTICAL + 1, reach);
            for (var creature : level.getEntitiesOfClass(LivingEntity.class, around, Crier::canBeCaught))
            {
                if (creature == this || struck.contains(creature.getId()) || !caughtBy(level, mouth, creature))
                    continue;
                struck.add(creature.getId());
                creature.hurtServer(level, damageSources().source(CRY_DAMAGE, this), CrierCry.DAMAGE);
                double[] shove = CrierCry.shove(mouth.at().x, mouth.at().z, mouth.dirX(), mouth.dirZ(), creature.getX(), creature.getZ(),
                        creature.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
                // What can't be moved keeps the way it was going
                if (shove[0] != 0 || shove[1] != 0 || shove[2] != 0)
                {
                    creature.setDeltaMovement(shove[0], shove[1], shove[2]);
                    // Only a velocity marked so reaches a player's own client, which moves them, even when the blow itself was refused
                    creature.syncVelocity = true;
                    creature.needsSync = true;
                }
                creature.addEffect(new MobEffectInstance(VoidHeartEffects.DEAFENED, CrierCry.DEAF_TICKS, 0, false, false, true), this);
            }
            gusts(level, mouth);
            if (mouth.horn() != null && level.getBlockEntity(mouth.horn()) instanceof SpeakingHornTile horn)
            {
                horn.glowUntil(level, time + HornNetwork.SOUNDING_TICKS);
                level.blockEvent(mouth.horn(), horn.getBlockState().getBlock(), SpeakingHornBlock.PUFF, 0);
            }
        }
    }

    /** Gusts of air down the cone, widening as it runs. */
    private static void gusts(ServerLevel level, Mouth mouth)
    {
        double spread = Math.tan(Math.toRadians(CrierCry.HALF_ANGLE_DEGREES));
        for (double along = 0.5; along <= mouth.reach(); along += 1)
        {
            double width = along * spread * 0.6;
            level.sendParticles(ParticleTypes.SMALL_GUST, mouth.at().x + mouth.dirX() * along, mouth.at().y - 0.4, mouth.at().z + mouth.dirZ() * along,
                    2, width * Math.abs(mouth.dirZ()) + 0.1, 0.35, width * Math.abs(mouth.dirX()) + 0.1, 0);
        }
    }

    @Override
    public void tick()
    {
        super.tick();
        if (level().isClientSide())
            drawIn();
    }

    /** Through the tell, air is drawn in at its bell-mouth. */
    private void drawIn()
    {
        int cry = cryTicks();
        if (cry <= 0 || cry > CrierCry.TELL_TICKS)
            return;
        double forwardX = -Mth.sin(yBodyRot * Mth.DEG_TO_RAD);
        double forwardZ = Mth.cos(yBodyRot * Mth.DEG_TO_RAD);
        double mouthX = getX() + forwardX * MOUTH_FORWARD;
        double mouthY = getY() + MOUTH_HEIGHT;
        double mouthZ = getZ() + forwardZ * MOUTH_FORWARD;
        double out = 1.2 + random.nextDouble() * 0.8;
        double x = mouthX + forwardX * out + (random.nextDouble() - 0.5) * 1.2;
        double y = mouthY + (random.nextDouble() - 0.5) * 1.2;
        double z = mouthZ + forwardZ * out + (random.nextDouble() - 0.5) * 1.2;
        level().addParticle(ParticleTypes.WHITE_ASH, x, y, z, (mouthX - x) * 0.25, (mouthY - y) * 0.25, (mouthZ - z) * 0.25);
    }

    /**
     * It draws breath for {@link CrierCry#TELL_TICKS}, turning to its foe until the last few, then cries out of every mouth at once and holds still a moment.
     */
    private final class CryGoal extends Goal
    {
        private CryGoal()
        {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        }

        @Override
        public boolean canUse()
        {
            var target = getTarget();
            if (cryCooldown > 0 || target == null || !target.isAlive() || !onGround() || isOverloaded())
                return false;
            return forceCry || exposed((ServerLevel) level(), target);
        }

        @Override
        public boolean canContinueToUse()
        {
            return cryTicks() > 0 && !isOverloaded();
        }

        @Override
        public boolean requiresUpdateEveryTick()
        {
            return true;
        }

        @Override
        public void start()
        {
            getNavigation().stop();
            entityData.set(DATA_CRY, 1);
            drawBreath((ServerLevel) level());
        }

        @Override
        public void stop()
        {
            entityData.set(DATA_CRY, 0);
            cryCooldown = CrierCry.COOLDOWN_TICKS;
            forceCry = false;
        }

        @Override
        public void tick()
        {
            // Running goals tick between the checks that would stop them, so a cry already over must not start another past its cooldown
            if (cryTicks() == 0)
                return;
            getNavigation().stop();
            var target = getTarget();
            int ticks = cryTicks() + 1;
            if (target != null && ticks <= CrierCry.TELL_TICKS - AIM_LOCK_TICKS)
            {
                getLookControl().setLookAt(target, 30, 30);
                float facing = (float) Math.toDegrees(Math.atan2(target.getZ() - getZ(), target.getX() - getX())) - 90;
                setYRot(Mth.approachDegrees(getYRot(), facing, CRY_TURN));
            }
            if (ticks == CrierCry.TELL_TICKS + 1)
                cry((ServerLevel) level());
            boolean done = ticks > CrierCry.TELL_TICKS + CrierCry.RECOVER_TICKS;
            entityData.set(DATA_CRY, done ? 0 : ticks);
        }
    }
}
