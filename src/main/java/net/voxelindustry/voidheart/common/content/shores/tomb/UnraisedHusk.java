package net.voxelindustry.voidheart.common.content.shores.tomb;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.apparatus.ShieldingApparatus;
import net.voxelindustry.voidheart.common.content.mob.VoidMonster;
import net.voxelindustry.voidheart.common.content.mob.WraithStain;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.RuneAct;
import net.voxelindustry.voidheart.common.content.rune.RuneCarrier;
import net.voxelindustry.voidheart.common.content.rune.RuneCasting;
import net.voxelindustry.voidheart.common.content.rune.RuneColour;
import net.voxelindustry.voidheart.common.content.rune.RuneContent;
import net.voxelindustry.voidheart.common.content.rune.RuneEffects;
import net.voxelindustry.voidheart.common.content.rune.RuneGlyphParticleOptions;
import net.voxelindustry.voidheart.common.content.rune.RuneScript;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds.MobSounds;
import org.jspecify.annotations.Nullable;

import java.util.EnumSet;

/**
 * One of the Unraised: a void-walker who came to the Shores to be raised and was not, laid in the cliff in their gear, dried to grey ash. It lies in its
 * sarcophagus until someone steps into its chamber, then rises, and fights with the kit it died with, never leaving its tomb: it casts the rune graven on
 * its staff after drawing a circle of glyphs round its feet, steps into the nearest wall as a black mark spreads on it and out of one behind whoever it
 * hunts after a mark spreads there, and raises its apparatus's rune shield, which soaks every blow until one hard enough breaks it, and which it can't
 * raise again for a while. With nobody to fight it goes back before its sarcophagus and mends.
 */
public class UnraisedHusk extends VoidMonster
{
    private static final EntityDataAccessor<Integer> DATA_RISING = SynchedEntityData.defineId(UnraisedHusk.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Byte>    DATA_ACT    = SynchedEntityData.defineId(UnraisedHusk.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Boolean> DATA_SHIELD = SynchedEntityData.defineId(UnraisedHusk.class, EntityDataSerializers.BOOLEAN);

    private static final int    EXPERIENCE = 25;
    private static final double HEALTH     = 70;
    private static final double DAMAGE     = 7;
    private static final double SPEED      = 0.25;
    private static final double ARMOR      = 6;
    private static final double CHASE      = 1.0;

    /** How long it takes to rise out of its sarcophagus, untouchable meanwhile. */
    public static final int RISE_TICKS = 40;

    /** How long its circle of glyphs turns before the cast leaves, how long it rests after, and how near and how far it casts. */
    public static final int    TELL_TICKS = 24;
    public static final int    CAST_REST  = 90;
    static final double        CAST_LEAST = 2.5;
    static final double        CAST_REACH = 20;
    private static final float CIRCLE_SIZE = 0.3F;
    private static final int   CIRCLE_GLYPHS = 8;
    private static final double CIRCLE_FROM = 0.5, CIRCLE_TO = 1.3;

    /** The steps of a veil step: the mark spreading where it sinks, sinking, out of sight, the mark spreading where it comes out, and coming out. */
    public static final int ENTRY_MARK  = 20;
    public static final int SINK_TICKS  = 10;
    public static final int HIDE_TICKS  = 12;
    public static final int EXIT_MARK   = 18;
    public static final int EMERGE_TICKS = 8;
    public static final int VEIL_REST   = 240;
    /** How far its quarry stands, or how long it hasn't seen them, before it would rather step through the walls. */
    static final double     VEIL_FROM   = 5;
    static final int        UNSEEN_TICKS = 40;
    private static final float MARK_HALF_U = 0.7F, MARK_HALF_V = 1.1F;

    /** The rune shield: the share of its health under which a blow makes it raise it, how long it holds, how hard a blow breaks it and how long until it can again. */
    static final float      SHIELD_FROM  = 0.85F;
    public static final int SHIELD_HOLD  = 300;
    public static final float SHIELD_BREAK = 9;
    public static final int SHIELD_REST  = 400;
    /** While it holds, a few glyphs of the shield's mosaic turn round it now and then, so it can be seen before it is struck. */
    private static final int   SHIELD_GLYPH_EVERY = 6;
    private static final int   SHIELD_GLYPHS      = 3;
    private static final int   SHIELD_RGB         = 0xB89CF0;
    private static final float SHIELD_GLYPH_SIZE  = 0.22F;

    /** How much it mends, and how often, with nobody to fight. */
    private static final float MEND       = 1;
    private static final int   MEND_EVERY = 20;
    /** How far past its tomb's box it still turns on someone, stepping out onto its ledge at most. */
    static final double        SIGHT      = 1;
    private static final double EDGE      = 1.0E-3;

    public enum Act
    {
        NONE,
        TELL,
        SINK,
        HIDDEN,
        EMERGE
    }

    private @Nullable Rune rune;
    /** Its tomb's box, low and high corners in x, y and z, inclusive. */
    private int @Nullable [] bounds;
    private @Nullable BlockPos home;
    private Act act = Act.NONE;
    private int actTicks;
    private long castReady, veilReady, shieldReady, shieldUntil;
    private int unseen;
    private VeilStep.@Nullable Face entry, exit;
    private Vec3 sinkFrom = Vec3.ZERO;

    public UnraisedHusk(EntityType<? extends UnraisedHusk> type, Level level)
    {
        super(type, level);
        xpReward = EXPERIENCE;
        setDropChance(EquipmentSlot.MAINHAND, 0);
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return attributes(HEALTH, DAMAGE, SPEED).add(Attributes.ARMOR, ARMOR);
    }

    /**
     * Raises a husk out of a sarcophagus: standing on its foot, turned away from its niche, rising for a moment before it moves, its staff in hand.
     */
    public static UnraisedHusk rise(ServerLevel level, BlockPos foot, Direction headward, @Nullable Rune rune, int @Nullable [] bounds)
    {
        var husk = VoidHeartEntities.UNRAISED_HUSK.create(level, EntitySpawnReason.TRIGGERED);
        var out = headward.getOpposite();
        husk.snapTo(foot.getX() + 0.5, foot.getY() + PaleSarcophagusBlock.HEIGHT / 16.0, foot.getZ() + 0.5, out.toYRot(), 0);
        husk.setYHeadRot(out.toYRot());
        husk.yBodyRot = out.toYRot();
        husk.rune = rune;
        husk.bounds = bounds;
        husk.home = foot.relative(out);
        husk.setPersistenceRequired();
        husk.finalizeSpawn(level, level.getCurrentDifficultyAt(foot), EntitySpawnReason.TRIGGERED, null);
        husk.entityData.set(DATA_RISING, RISE_TICKS);
        level.addFreshEntity(husk);
        return husk;
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, @Nullable SpawnGroupData data)
    {
        var spawned = super.finalizeSpawn(level, difficulty, reason, data);
        setItemSlot(EquipmentSlot.MAINHAND, staff());
        return spawned;
    }

    /** Its staff, its rune set in it. */
    private ItemStack staff()
    {
        var staff = new ItemStack(RuneContent.RUNE_STAFF);
        if (rune != null)
            staff.set(VoidHeartDataComponents.RUNE, rune);
        return staff;
    }

    public @Nullable Rune rune()
    {
        return rune;
    }

    /** How much of its rising is left, 1 as it starts and 0 once it stands. */
    public float rising(float partial)
    {
        int left = entityData.get(DATA_RISING);
        return left <= 0 ? 0 : Math.clamp((left - partial) / RISE_TICKS, 0, 1);
    }

    public boolean isRising()
    {
        return entityData.get(DATA_RISING) > 0;
    }

    public Act act()
    {
        return Act.values()[entityData.get(DATA_ACT)];
    }

    public boolean shielded()
    {
        return entityData.get(DATA_SHIELD);
    }

    /** Whether a place lies within its tomb's box, widened by some blocks. */
    public boolean inBounds(Vec3 at, double widen)
    {
        if (bounds == null)
            return home == null || home.distToCenterSqr(at) < (12 + widen) * (12 + widen);
        return at.x >= bounds[0] - widen && at.x < bounds[3] + 1 + widen && at.y >= bounds[1] - 1 - widen && at.y < bounds[4] + 1 + widen
               && at.z >= bounds[2] - widen && at.z < bounds[5] + 1 + widen;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_RISING, 0);
        builder.define(DATA_ACT, (byte) 0);
        builder.define(DATA_SHIELD, false);
    }

    @Override
    protected void registerGoals()
    {
        addIdleGoals(7);
        goalSelector.addGoal(3, new MeleeAttackGoal(this, CHASE, true)
        {
            @Override
            public boolean canUse()
            {
                return free() && super.canUse();
            }

            @Override
            public boolean canContinueToUse()
            {
                return free() && super.canContinueToUse();
            }
        });
        goalSelector.addGoal(4, new GoHomeGoal());
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, false, (target, level) -> inBounds(target.position(), SIGHT)));
        addCreatureTargets(false, target -> inBounds(target.position(), SIGHT));
    }

    /** Whether it is free to walk and strike: risen, and neither casting nor in the walls. */
    private boolean free()
    {
        return !isRising() && act == Act.NONE;
    }

    @Override
    protected void customServerAiStep(ServerLevel level)
    {
        super.customServerAiStep(level);
        int rising = entityData.get(DATA_RISING);
        if (rising > 0)
        {
            entityData.set(DATA_RISING, rising - 1);
            getNavigation().stop();
            if (rising % 6 == 0)
                level.sendParticles(ParticleTypes.WHITE_ASH, getX(), getY() + 0.8, getZ(), 12, 0.3, 0.5, 0.3, 0.01);
            return;
        }
        long now = level.getGameTime();
        var target = getTarget();
        if (target != null && (!target.isAlive() || target instanceof Player player && (player.isCreative() || player.isSpectator())
                               || !inBounds(target.position(), SIGHT)))
        {
            setTarget(null);
            target = null;
        }
        if (shielded() && now >= shieldUntil)
            lowerShield(now, false);
        else if (shielded() && tickCount % SHIELD_GLYPH_EVERY == 0)
            shieldGlyphs(level);

        switch (act)
        {
            case NONE -> choose(level, target, now);
            case TELL -> tell(level, target, now);
            case SINK -> sink(level);
            case HIDDEN -> hide(level, target);
            case EMERGE -> emerge(level, now);
        }

        // Saved in a wall mid-step, it comes back out before its sarcophagus
        if (act == Act.NONE && isInWall() && home != null)
            moveThrough(new Vec3(home.getX() + 0.5, home.getY(), home.getZ() + 0.5));
        if (act == Act.NONE && !inBounds(position(), 0) && home != null)
            getNavigation().moveTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, 1);
        if (target == null && act == Act.NONE && tickCount % MEND_EVERY == 0 && getHealth() < getMaxHealth())
        {
            heal(MEND);
            level.sendParticles(ParticleTypes.WHITE_ASH, getX(), getY() + 1.4, getZ(), 4, 0.3, 0.5, 0.3, 0);
        }
    }

    /** Picks what to do next: step through the walls to a quarry far off or out of sight, else cast at one in reach. */
    private void choose(ServerLevel level, @Nullable LivingEntity target, long now)
    {
        if (target == null)
        {
            unseen = 0;
            return;
        }
        boolean sees = hasLineOfSight(target);
        unseen = sees ? 0 : unseen + 1;
        double distance = distanceTo(target);
        if (now >= veilReady && (distance > VEIL_FROM || unseen > UNSEEN_TICKS))
        {
            entry = VeilStep.entry(this::stone, getX(), getBlockY(), getZ(), bounds);
            if (entry != null)
            {
                start(Act.SINK);
                var face = entry;
                WraithStain.onFace(level, markOn(face), Direction.getNearest(face.outX(), 0, face.outZ(), Direction.NORTH), MARK_HALF_U, MARK_HALF_V, ENTRY_MARK,
                        SINK_TICKS + HIDE_TICKS);
                getNavigation().moveTo(face.standX() + 0.5, getY(), face.standZ() + 0.5, CHASE);
                playSound(VoidHeartSounds.UNRAISED_HUSK_VEIL, 1, 0.9F);
                return;
            }
            veilReady = now + UNSEEN_TICKS;
        }
        var cast = cast();
        if (cast != null && now >= castReady && sees && distance >= CAST_LEAST && distance <= CAST_REACH)
        {
            start(Act.TELL);
            getNavigation().stop();
            playSound(VoidHeartSounds.UNRAISED_HUSK_TELL, 1, 1);
        }
    }

    private void start(Act next)
    {
        act = next;
        actTicks = 0;
        entityData.set(DATA_ACT, (byte) next.ordinal());
    }

    private RuneEffects.@Nullable Cast cast()
    {
        return rune == null ? null : RuneEffects.resolve(rune, RuneCarrier.STAFF);
    }

    /** Draws its circle of glyphs round its feet, widening, then lets its rune go at its quarry. */
    private void tell(ServerLevel level, @Nullable LivingEntity target, long now)
    {
        var cast = cast();
        if (target == null || cast == null)
        {
            start(Act.NONE);
            return;
        }
        getNavigation().stop();
        getLookControl().setLookAt(target, 30, 30);
        actTicks++;
        if (actTicks % 2 == 0)
        {
            int rgb = RuneCasting.rgb(cast.element());
            double reach = Mth.lerp(actTicks / (double) TELL_TICKS, CIRCLE_FROM, CIRCLE_TO);
            double turn = actTicks * 0.15;
            for (int glyph = 0; glyph < CIRCLE_GLYPHS; glyph++)
            {
                double angle = turn + glyph * Math.PI * 2 / CIRCLE_GLYPHS;
                var options = new RuneGlyphParticleOptions(Math.floorMod(glyph * 5 + actTicks, RuneScript.CHARACTERS), rgb, CIRCLE_SIZE, 6, Direction.UP.get3DDataValue());
                level.sendParticles(options, getX() + Math.cos(angle) * reach, getY() + 0.05, getZ() + Math.sin(angle) * reach, 1, 0, 0, 0, 0);
            }
        }
        if (actTicks < TELL_TICKS)
            return;
        var runeAct = RuneAct.of(level, cast, this, getMainHandItem(), RuneColour.PLAIN);
        var eye = getEyePosition();
        var toward = target.getBoundingBox().getCenter().subtract(eye).normalize();
        level.playSound(null, getX(), getEyeY(), getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.HOSTILE, 0.9F, 1.2F);
        RuneCasting.release(runeAct, new RuneCasting.Aim(eye.add(toward.scale(0.6)), this, target, target.getBoundingBox().getCenter(), toward));
        castReady = now + CAST_REST;
        start(Act.NONE);
    }

    /** Walks to the wall as the mark spreads on it, then sinks into it. */
    private void sink(ServerLevel level)
    {
        actTicks++;
        if (entry == null)
        {
            start(Act.NONE);
            return;
        }
        if (actTicks == ENTRY_MARK)
        {
            getNavigation().stop();
            sinkFrom = position();
            noPhysics = true;
            setNoGravity(true);
        }
        if (actTicks >= ENTRY_MARK)
        {
            float share = Math.min(1, (actTicks - ENTRY_MARK) / (float) SINK_TICKS);
            var inside = new Vec3(entry.wallX() + 0.5, entry.wallY(), entry.wallZ() + 0.5);
            moveThrough(sinkFrom.lerp(inside, share));
        }
        if (actTicks >= ENTRY_MARK + SINK_TICKS)
        {
            start(Act.HIDDEN);
            entityData.set(DATA_ACT, (byte) Act.HIDDEN.ordinal());
            setInvisible(true);
            level.sendParticles(ParticleTypes.SQUID_INK, getX(), getY() + 1, getZ(), 10, 0.2, 0.6, 0.2, 0.01);
        }
    }

    /** Out of sight in the walls, then picks where it comes out behind its quarry and spreads the mark there. */
    private void hide(ServerLevel level, @Nullable LivingEntity target)
    {
        setDeltaMovement(Vec3.ZERO);
        actTicks++;
        if (actTicks < HIDE_TICKS)
            return;
        exit = target == null ? null : VeilStep.exit(this::stone, target.getX(), target.getBlockY(), target.getZ(), target.getYRot(), bounds);
        if (exit == null)
            exit = entry;
        if (exit == null)
        {
            finishVeil(level.getGameTime());
            return;
        }
        var face = exit;
        WraithStain.onFace(level, markOn(face), Direction.getNearest(face.outX(), 0, face.outZ(), Direction.NORTH), MARK_HALF_U, MARK_HALF_V, EXIT_MARK, EMERGE_TICKS + 10);
        moveThrough(new Vec3(face.wallX() + 0.5, face.wallY(), face.wallZ() + 0.5));
        float yaw = Direction.getNearest(face.outX(), 0, face.outZ(), Direction.NORTH).toYRot();
        setYRot(yaw);
        setYHeadRot(yaw);
        yBodyRot = yaw;
        level.playSound(null, face.standX() + 0.5, face.wallY() + 1, face.standZ() + 0.5, VoidHeartSounds.UNRAISED_HUSK_VEIL, SoundSource.HOSTILE, 1, 1.1F);
        start(Act.EMERGE);
    }

    /** Waits as the mark spreads behind its quarry, then steps out of it. */
    private void emerge(ServerLevel level, long now)
    {
        setDeltaMovement(Vec3.ZERO);
        actTicks++;
        if (exit == null)
        {
            finishVeil(now);
            return;
        }
        if (actTicks == EXIT_MARK)
        {
            setInvisible(false);
            level.sendParticles(ParticleTypes.SQUID_INK, exit.standX() + 0.5, exit.wallY() + 1, exit.standZ() + 0.5, 16, 0.3, 0.7, 0.3, 0.02);
            playSound(VoidHeartSounds.UNRAISED_HUSK_EMERGE, 1, 1);
        }
        if (actTicks >= EXIT_MARK)
        {
            float share = Math.min(1, (actTicks - EXIT_MARK) / (float) EMERGE_TICKS);
            var inside = new Vec3(exit.wallX() + 0.5, exit.wallY(), exit.wallZ() + 0.5);
            moveThrough(inside.lerp(new Vec3(exit.standX() + 0.5, exit.wallY(), exit.standZ() + 0.5), share));
        }
        if (actTicks >= EXIT_MARK + EMERGE_TICKS)
            finishVeil(now);
    }

    private void finishVeil(long now)
    {
        setInvisible(false);
        noPhysics = false;
        setNoGravity(false);
        veilReady = now + VEIL_REST;
        entry = null;
        exit = null;
        start(Act.NONE);
    }

    private void moveThrough(Vec3 at)
    {
        setPos(at);
        setDeltaMovement(Vec3.ZERO);
    }

    /** The middle of a wall's face two blocks tall, where a mark spreads. */
    private static Vec3 markOn(VeilStep.Face face)
    {
        return new Vec3(face.wallX() + 0.5 + face.outX() * 0.5, face.wallY() + 1, face.wallZ() + 0.5 + face.outZ() * 0.5);
    }

    private boolean stone(int x, int y, int z)
    {
        var pos = new BlockPos(x, y, z);
        return !level().getBlockState(pos).getCollisionShape(level(), pos).isEmpty();
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage)
    {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY))
            return super.hurtServer(level, source, damage);
        if (isRising() || act == Act.HIDDEN || act == Act.EMERGE && isInvisible())
            return false;
        long now = level.getGameTime();
        if (shielded())
        {
            if (damage < SHIELD_BREAK)
            {
                ShieldingApparatus.showHit(this, source, damage / SHIELD_BREAK, false);
                level.playSound(null, getX(), getY() + 1, getZ(), VoidHeartSounds.UNRAISED_HUSK_SHIELD, SoundSource.HOSTILE, 0.7F, 1.4F);
                if (source.getEntity() instanceof LivingEntity by && by != this && getTarget() == null)
                    setTarget(by);
                return false;
            }
            ShieldingApparatus.showHit(this, source, 1, true);
            lowerShield(now, true);
        }
        boolean hurt = super.hurtServer(level, source, damage);
        if (hurt && isAlive() && !shielded() && now >= shieldReady && getHealth() < getMaxHealth() * SHIELD_FROM)
            raiseShield(level, source, now);
        return hurt;
    }

    private void raiseShield(ServerLevel level, DamageSource source, long now)
    {
        entityData.set(DATA_SHIELD, true);
        shieldUntil = now + SHIELD_HOLD;
        ShieldingApparatus.showHit(this, source, 1, false);
        level.playSound(null, getX(), getY() + 1, getZ(), VoidHeartSounds.UNRAISED_HUSK_SHIELD, SoundSource.HOSTILE, 1, 0.8F);
    }

    private void shieldGlyphs(ServerLevel level)
    {
        for (int glyph = 0; glyph < SHIELD_GLYPHS; glyph++)
        {
            double angle = getRandom().nextDouble() * Math.PI * 2;
            double height = 0.2 + getRandom().nextDouble() * 1.7;
            var options = new RuneGlyphParticleOptions(getRandom().nextInt(RuneScript.CHARACTERS), SHIELD_RGB, SHIELD_GLYPH_SIZE, 14,
                    RuneGlyphParticleOptions.FACING_CAMERA);
            level.sendParticles(options, getX() + Math.cos(angle) * 0.7, getY() + height, getZ() + Math.sin(angle) * 0.7, 1, 0, 0, 0, 0);
        }
    }

    private void lowerShield(long now, boolean broken)
    {
        entityData.set(DATA_SHIELD, false);
        shieldReady = now + (broken ? SHIELD_REST : SHIELD_REST / 2);
        if (broken)
            level().playSound(null, getX(), getY() + 1, getZ(), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.HOSTILE, 1, 0.6F);
    }

    /** Nothing carries it out of its tomb, its own steps, blows or a piston, though it may always step back in. */
    @Override
    public void move(MoverType type, Vec3 delta)
    {
        if (bounds != null && !noPhysics)
            delta = new Vec3(keptIn(getX(), delta.x, bounds[0], bounds[3] + 1), delta.y, keptIn(getZ(), delta.z, bounds[2], bounds[5] + 1));
        super.move(type, delta);
    }

    private static double keptIn(double at, double step, double low, double high)
    {
        if (step < 0 && at + step < low)
            return Math.min(0, low - at);
        if (step > 0 && at + step >= high)
            return Math.max(0, high - EDGE - at);
        return step;
    }

    @Override
    public boolean isResting()
    {
        return !isRising() && act == Act.NONE && getHealth() >= getMaxHealth() && super.isResting();
    }

    @Override
    public boolean isPushable()
    {
        return !isRising() && act == Act.NONE && super.isPushable();
    }

    @Override
    protected MobSounds sounds()
    {
        return VoidHeartSounds.UNRAISED_HUSK;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output)
    {
        super.addAdditionalSaveData(output);
        if (rune != null)
            output.store("rune", Rune.CODEC, rune);
        if (home != null)
            output.store("home", BlockPos.CODEC, home);
        if (bounds != null)
            output.putIntArray("bounds", bounds);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input)
    {
        super.readAdditionalSaveData(input);
        rune = input.read("rune", Rune.CODEC).orElse(null);
        home = input.read("home", BlockPos.CODEC).orElse(null);
        bounds = input.getIntArray("bounds").filter(read -> read.length == 6).orElse(null);
        // Saved in a wall or mid-cast, it stands where it was and starts again
        noPhysics = false;
        setNoGravity(false);
        setInvisible(false);
    }

    /** Back before its sarcophagus once it has nobody to fight. */
    private final class GoHomeGoal extends Goal
    {
        GoHomeGoal()
        {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse()
        {
            return free() && getTarget() == null && home != null && home.distToCenterSqr(position()) > 4;
        }

        @Override
        public boolean canContinueToUse()
        {
            return free() && getTarget() == null && home != null && home.distToCenterSqr(position()) > 1 && !getNavigation().isDone();
        }

        @Override
        public void start()
        {
            getNavigation().moveTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, 0.9);
        }
    }
}
