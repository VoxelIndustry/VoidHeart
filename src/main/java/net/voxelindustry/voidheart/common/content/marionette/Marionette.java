package net.voxelindustry.voidheart.common.content.marionette;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.voxelindustry.voidheart.common.content.mob.EliteMobs;
import net.voxelindustry.voidheart.common.content.mob.VoidMonster;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds.MobSounds;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;

/**
 * A puppet of painted wood, hanging from strings that rise into the dark over the Grand Theatre and that nobody holds. Its body shrugs off most blows; each
 * string is a thin target of its own ({@link MarionetteString}), and once every one is cut it falls into a heap and is done. It glides in lurches with its feet
 * just touching the boards, can be drawn up a ledge or let down one on its strings, and sags toward a side whose string is gone.
 * <p>
 * Not a creature of the void, but the house keeps it as the void keeps its own: it never despawns and fights only players.
 */
public abstract class Marionette extends VoidMonster
{
    private static final EntityDataAccessor<Integer> DATA_CUT = SynchedEntityData.defineId(Marionette.class, EntityDataSerializers.INT);

    private static final int EXPERIENCE = 10;
    private static final float SWAY_SMOOTHING = 0.25F;
    /** Ticks a snapped string's upper end takes to whip up out of sight, kept for drawing. */
    public static final int SNAP_TICKS = 8;
    private static final int NEVER = Integer.MIN_VALUE / 2;

    private final MarionetteString[] strings;
    /** On the client, the tick each string was seen to snap, for its whip and the limb dropping. */
    private final int[] snappedAt;
    private Vec3 sway = Vec3.ZERO;
    private Vec3 swayO = Vec3.ZERO;
    private boolean collapsing;
    /** An elite's strings that one blow has frayed, which the next cuts. */
    private int frayed;

    protected Marionette(EntityType<? extends Marionette> type, Level level)
    {
        super(type, level);
        xpReward = EXPERIENCE;
        strings = new MarionetteString[kind().strings()];
        snappedAt = new int[kind().strings()];
        Arrays.fill(snappedAt, NEVER);
        moveControl = new JerkyMoveControl(this);
    }

    public static AttributeSupplier.Builder marionetteAttributes(double health, double damage, double speed)
    {
        return attributes(health, damage, speed).add(Attributes.STEP_HEIGHT, MarionetteBalance.STEP_HEIGHT);
    }

    public abstract MarionetteRig.Kind kind();

    @Override
    protected MobSounds sounds()
    {
        return VoidHeartSounds.MARIONETTE;
    }

    /**
     * Its lurching steps, which Soldiers keep in time with each other.
     */
    protected long stepClock()
    {
        return level().getGameTime() + getId() * 7L;
    }

    public double stepPulse()
    {
        return MarionetteRig.stepPulse(stepClock());
    }

    /** How far through its current step it is, zero to one, for drawing its lurch. */
    public float stepPhase(float partialTicks)
    {
        return (Math.floorMod(stepClock(), MarionetteBalance.STEP_TICKS) + partialTicks) / MarionetteBalance.STEP_TICKS;
    }

    // Strings ---------------------------------------------------------------------------------------------------------

    public int cutMask()
    {
        return entityData.get(DATA_CUT);
    }

    public boolean isCut(int index)
    {
        return MarionetteRig.isCut(cutMask(), index);
    }

    public MarionetteRig.Sag sag()
    {
        return MarionetteRig.sag(kind(), cutMask());
    }

    public Vec3 sway(float partialTicks)
    {
        return swayO.lerp(sway, partialTicks);
    }

    /**
     * Where its string runs now, the same on server and client.
     */
    public MarionetteRig.StringLine stringLine(int index)
    {
        return stringLine(index, position(), yBodyRot, sway);
    }

    /**
     * Where its string runs between ticks, for drawing.
     */
    public MarionetteRig.StringLine stringLine(int index, float partialTicks)
    {
        return stringLine(index, getPosition(partialTicks), getPreciseBodyRotation(partialTicks), sway(partialTicks));
    }

    private MarionetteRig.StringLine stringLine(int index, Vec3 feet, float yaw, Vec3 sway)
    {
        var rough = MarionetteRig.line(kind(), index, feet, yaw, sag(), sway, Double.POSITIVE_INFINITY);
        return MarionetteRig.line(kind(), index, feet, yaw, sag(), sway, ceilingOver(level(), rough.bottom(), rough.fullTop().y));
    }

    /**
     * The height of the first surface that would stop a string rising from {@code from}, or positive infinity when the dark above is open.
     */
    public static double ceilingOver(Level level, Vec3 from, double upTo)
    {
        var pos = new BlockPos.MutableBlockPos();
        int x = Mth.floor(from.x);
        int z = Mth.floor(from.z);
        for (int y = Mth.floor(from.y); y <= Mth.floor(upTo); y++)
        {
            pos.set(x, y, z);
            var shape = level.getBlockState(pos).getCollisionShape(level, pos, CollisionContext.empty());
            if (shape.isEmpty())
                continue;
            double bottom = y + shape.min(net.minecraft.core.Direction.Axis.Y);
            if (bottom > from.y)
                return bottom;
        }
        return Double.POSITIVE_INFINITY;
    }

    public int snappedAt(int index)
    {
        return snappedAt[index];
    }

    /**
     * Cuts one string, by a blow or a projectile crossing it, or by a sweep reaching it. The last one brings the whole puppet down.
     */
    public void cutString(int index, @Nullable Entity cutter)
    {
        if (!(level() instanceof ServerLevel level) || isCut(index) || isDeadOrDying())
            return;
        if (cutter instanceof Player player && !player.isCreative() && !player.isSpectator())
            setTarget(player);
        // An elite's strings are as much its health as its body is: the ward turns blows aside from them, and each takes a blow to fray before one cuts it
        var line = stringLine(index);
        if (EliteMobs.wardTurnsAside(this, line.bottom().lerp(line.top(), 0.3), cutter == null ? null : cutter instanceof LivingEntity swinger ? swinger.getEyePosition() : cutter.position()))
            return;
        if (EliteMobs.isElite(this) && (frayed & 1 << index) == 0)
        {
            frayed |= 1 << index;
            level.playSound(null, line.bottom().x, line.bottom().y + 0.5, line.bottom().z, VoidHeartSounds.MARIONETTE_SNAP, SoundSource.HOSTILE, 0.5F, 1.6F);
            var middle = line.bottom().lerp(line.top(), 0.3);
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.COBWEB.defaultBlockState()), middle.x, middle.y, middle.z, 6, 0.05, 0.2, 0.05, 0.05);
            return;
        }

        entityData.set(DATA_CUT, cutMask() | 1 << index);
        level.playSound(null, line.bottom().x, line.bottom().y + 0.5, line.bottom().z, VoidHeartSounds.MARIONETTE_SNAP, SoundSource.HOSTILE, 1, 0.9F + random.nextFloat() * 0.3F);
        if (strings[index] != null)
        {
            strings[index].discard();
            strings[index] = null;
        }

        if (MarionetteRig.cutCount(cutMask()) >= kind().strings())
            collapse(level, cutter);
    }

    private void collapse(ServerLevel level, @Nullable Entity cutter)
    {
        collapsing = true;
        level.playSound(null, getX(), getY(), getZ(), VoidHeartSounds.MARIONETTE_COLLAPSE, SoundSource.HOSTILE, 1, 1);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SPRUCE_PLANKS.defaultBlockState()), getX(), getY(0.5), getZ(),
                24, getBbWidth() / 2, getBbHeight() / 3, getBbWidth() / 2, 0.1);
        DamageSource source;
        if (cutter instanceof Player player)
            source = damageSources().playerAttack(player);
        else if (cutter instanceof LivingEntity living)
            source = damageSources().mobAttack(living);
        else
            source = damageSources().generic();
        hurtServer(level, source, Float.MAX_VALUE);
        collapsing = false;
    }

    @Override
    public void tick()
    {
        super.tick();
        swayO = sway;
        sway = sway.lerp(MarionetteRig.sway(new Vec3(getX() - xo, 0, getZ() - zo)), SWAY_SMOOTHING);
        if (level() instanceof ServerLevel level && !isRemoved())
            holdStrings(level);
    }

    /**
     * Keeps a hit target along each uncut string, raising one for any that came loose, as after a reload.
     */
    private void holdStrings(ServerLevel level)
    {
        if (isDeadOrDying())
            return;
        for (int i = 0; i < strings.length; i++)
        {
            if (isCut(i))
                continue;
            var string = strings[i];
            if (string == null || string.isRemoved())
            {
                string = new MarionetteString(level, this, i);
                strings[i] = string;
                level.addFreshEntity(string);
            }
            string.follow(this);
        }
    }

    @Override
    public void remove(RemovalReason reason)
    {
        super.remove(reason);
        for (int i = 0; i < strings.length; i++)
        {
            if (strings[i] != null)
                strings[i].discard();
            strings[i] = null;
        }
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor)
    {
        super.onSyncedDataUpdated(accessor);
        if (DATA_CUT.equals(accessor) && level().isClientSide())
        {
            int mask = cutMask();
            for (int i = 0; i < snappedAt.length; i++)
            {
                boolean cut = MarionetteRig.isCut(mask, i);
                if (cut && snappedAt[i] == NEVER)
                    snappedAt[i] = tickCount == 0 ? NEVER + 1 : tickCount;
                else if (!cut)
                    snappedAt[i] = NEVER;
            }
        }
    }

    // Body ------------------------------------------------------------------------------------------------------------

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage)
    {
        if (!collapsing && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY))
            damage *= MarionetteBalance.BODY_DAMAGE_SHARE;
        return super.hurtServer(level, source, damage);
    }

    @Override
    public void die(DamageSource source)
    {
        super.die(source);
        // Nothing holds it up any more, even a Jester hanging high
        setNoGravity(false);
        if (level() instanceof ServerLevel level)
            applaud(level);
    }

    /**
     * Somewhere in the dark house, at the edge of hearing, someone claps.
     */
    private void applaud(ServerLevel level)
    {
        for (var player : level.players())
        {
            if (player.distanceToSqr(this) < MarionetteBalance.APPLAUSE_RANGE * MarionetteBalance.APPLAUSE_RANGE)
                level.playSound(null, player.getX(), player.getY() + 6, player.getZ(), VoidHeartSounds.MARIONETTE_APPLAUSE, SoundSource.AMBIENT,
                        MarionetteBalance.APPLAUSE_VOLUME, 0.9F + random.nextFloat() * 0.2F);
        }
    }

    @Override
    public boolean causeFallDamage(double fallDistance, float multiplier, DamageSource source)
    {
        return false;
    }

    @Override
    public int getMaxFallDistance()
    {
        return MarionetteBalance.MAX_DROP;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_CUT, 0);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output)
    {
        super.addAdditionalSaveData(output);
        output.putInt("CutStrings", cutMask());
        output.putInt("FrayedStrings", frayed);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input)
    {
        super.readAdditionalSaveData(input);
        entityData.set(DATA_CUT, input.getIntOr("CutStrings", 0) & kind().allCut());
        frayed = input.getIntOr("FrayedStrings", 0) & kind().allCut();
    }

    /**
     * Lurches along at its pulse, slower for each string it has lost.
     */
    static class JerkyMoveControl extends MoveControl<Marionette>
    {
        JerkyMoveControl(Marionette marionette)
        {
            super(marionette);
        }

        @Override
        public void tick()
        {
            double wanted = speedModifier;
            speedModifier = wanted * mob.stepPulse() * MarionetteRig.speedShare(mob.kind(), mob.cutMask());
            super.tick();
            speedModifier = wanted;
        }
    }
}
