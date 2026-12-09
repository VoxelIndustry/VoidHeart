package net.voxelindustry.voidheart.common.content.cathedral;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.cathedral.CantorChant.Stage;
import net.voxelindustry.voidheart.common.content.mob.FallenAdept;
import net.voxelindustry.voidheart.common.content.mob.FallenElder;
import net.voxelindustry.voidheart.common.content.mob.FallenNovice;
import net.voxelindustry.voidheart.common.content.mob.VoidMonster;
import net.voxelindustry.voidheart.common.content.salt.SaltWard;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds.MobSounds;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * The Cathedral's Cantor: a tall Fallen in a choir cope, singing from a hymnal of bone. It sings call and response on a slow phrase, heard through the
 * walls; every Fallen within earshot answers and is tied to it by a thread of incense, and takes up its foe. While any are tied, each blow to the Cantor is
 * shared out among them. A blow during its held note breaks the line and drops the threads for a while. Its own staff is weak: the fight is culling the
 * choir or breaking the rhythm.
 */
public class Cantor extends VoidMonster
{
    public static final float WIDTH = 0.8F;
    public static final float HEIGHT = 2.7F;

    private static final EntityDataAccessor<Integer> DATA_PHRASE = SynchedEntityData.defineId(Cantor.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_BROKEN = SynchedEntityData.defineId(Cantor.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_SHARED = SynchedEntityData.defineId(Cantor.class, EntityDataSerializers.INT);
    @SuppressWarnings("unchecked")
    private static final EntityDataAccessor<Integer>[] DATA_THREADS = new EntityDataAccessor[CantorChant.MOST_TIED];

    static
    {
        for (int i = 0; i < DATA_THREADS.length; i++)
            DATA_THREADS[i] = SynchedEntityData.defineId(Cantor.class, EntityDataSerializers.INT);
    }

    public static final int HEALTH = 100;
    private static final double ARMOR = 2;
    /** Its staff: weak, as it is tough through its choir. */
    private static final float STAFF_DAMAGE = 3;
    private static final double SPEED = 0.24;
    private static final double FOLLOW_RANGE = 32;
    private static final int EXPERIENCE = 25;
    /** How long a thread flares after carrying a share of a blow. */
    public static final int SHARE_FLASH_TICKS = 8;
    /** The call is heard far through the walls. */
    private static final float SONG_VOLUME = 3;
    private static final int NO_THREAD = -1;

    public Cantor(EntityType<? extends Cantor> type, Level level)
    {
        super(type, level);
        xpReward = EXPERIENCE;
        setPathfindingMalus(PathType.DAMAGE_CAUTIOUS, SaltWard.FALLEN_MALUS);
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return attributes(HEALTH, STAFF_DAMAGE, SPEED)
                .add(Attributes.ARMOR, ARMOR)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.2)
                .add(Attributes.FOLLOW_RANGE, FOLLOW_RANGE);
    }

    /** Whether a creature joins the Cantor's choir. */
    public static boolean answers(Entity entity)
    {
        return entity.isAlive() && (entity instanceof FallenNovice || entity instanceof FallenAdept || entity instanceof FallenElder);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_PHRASE, 0);
        builder.define(DATA_BROKEN, 0);
        builder.define(DATA_SHARED, 0);
        for (var thread : DATA_THREADS)
            builder.define(thread, NO_THREAD);
    }

    @Override
    protected void registerGoals()
    {
        goalSelector.addGoal(3, new MeleeAttackGoal(this, 0.9, true));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.6));
        addIdleGoals(6);
        addPlayerTarget(true);
    }

    @Override
    protected MobSounds sounds()
    {
        return VoidHeartSounds.CANTOR;
    }

    // State ---------------------------------------------------------------------------------------------------------------

    public int phrase()
    {
        return entityData.get(DATA_PHRASE);
    }

    /** Sets where it stands in its phrase, for commands and tests. */
    public void setPhrase(int tick)
    {
        entityData.set(DATA_PHRASE, Math.floorMod(tick, CantorChant.PHRASE_TICKS));
    }

    public Stage stage()
    {
        return CantorChant.stageAt(phrase());
    }

    /** How long its line stays broken, or 0. */
    public int broken()
    {
        return entityData.get(DATA_BROKEN);
    }

    public int sharedFlash()
    {
        return entityData.get(DATA_SHARED);
    }

    /** The ids of those tied to it, as the client knows them. */
    public List<Integer> threadIds()
    {
        var ids = new ArrayList<Integer>(DATA_THREADS.length);
        for (var thread : DATA_THREADS)
        {
            int id = entityData.get(thread);
            if (id != NO_THREAD)
                ids.add(id);
        }
        return ids;
    }

    /** Those tied to it, alive and in this level. */
    public List<LivingEntity> tied()
    {
        var tied = new ArrayList<LivingEntity>();
        for (int id : threadIds())
        {
            if (level().getEntity(id) instanceof LivingEntity living && living.isAlive())
                tied.add(living);
        }
        return tied;
    }

    @Override
    public void addAdditionalSaveData(ValueOutput output)
    {
        super.addAdditionalSaveData(output);
        output.putInt("Phrase", phrase());
        output.putInt("Broken", broken());
    }

    @Override
    public void readAdditionalSaveData(ValueInput input)
    {
        super.readAdditionalSaveData(input);
        setPhrase(input.getIntOr("Phrase", 0));
        entityData.set(DATA_BROKEN, input.getIntOr("Broken", 0));
    }

    // Blows ---------------------------------------------------------------------------------------------------------------

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount)
    {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || isInvulnerableTo(level, source))
            return super.hurtServer(level, source, amount);
        if (source.getEntity() != null && CantorChant.breaks(phrase(), broken()))
            breakLine(level);

        var tied = tied();
        // A blow its hurt cooldown would swallow is not shared either
        boolean cooling = damageCooldownTime > 10 && !source.is(DamageTypeTags.BYPASSES_COOLDOWN) && amount <= lastHurt;
        if (tied.isEmpty() || cooling)
            return super.hurtServer(level, source, amount);

        float share = CantorChant.share(amount, tied.size());
        var carried = level.damageSources().indirectMagic(this, source.getEntity());
        for (var answerer : tied)
        {
            // Each share is its own blow, whatever struck the answerer a moment ago
            answerer.damageCooldownTime = 0;
            answerer.hurtServer(level, carried, share);
        }
        entityData.set(DATA_SHARED, SHARE_FLASH_TICKS);
        return super.hurtServer(level, source, share);
    }

    /** Breaks its line: the threads drop for a while, and its phrase staggers back to rest. */
    public void breakLine(ServerLevel level)
    {
        entityData.set(DATA_BROKEN, CantorChant.BROKEN_TICKS);
        setPhrase(CantorChant.afterBreak());
        clearThreads();
        playSound(VoidHeartSounds.CANTOR_BREAK, 1.5F, 0.9F + random.nextFloat() * 0.2F);
        var mouth = mouth();
        level.sendParticles(ParticleTypes.WHITE_SMOKE, mouth.x, mouth.y, mouth.z, 16, 0.4, 0.3, 0.4, 0.04);
    }

    // Ticking -------------------------------------------------------------------------------------------------------------

    @Override
    public void aiStep()
    {
        super.aiStep();
        if (level() instanceof ServerLevel level)
            tickChant(level);
        else
            clientEffects();
    }

    private void tickChant(ServerLevel level)
    {
        if (broken() > 0)
            entityData.set(DATA_BROKEN, broken() - 1);
        if (sharedFlash() > 0)
            entityData.set(DATA_SHARED, sharedFlash() - 1);
        int tick = Math.floorMod(phrase() + 1, CantorChant.PHRASE_TICKS);
        setPhrase(tick);

        if (tick == 0)
            playSound(VoidHeartSounds.CANTOR_CALL, SONG_VOLUME, 0.95F + random.nextFloat() * 0.1F);
        else if (tick == CantorChant.CALL_TICKS)
            playSound(VoidHeartSounds.CANTOR_HOLD, SONG_VOLUME, 1);
        if (CantorChant.gathersAt(tick))
        {
            if (CantorChant.ties(broken()))
                gather(level);
            else
                clearThreads();
        }
        pruneThreads(level);
    }

    /** Ties every Fallen within earshot to it, nearest first, and sets them on its foe. */
    public void gather(ServerLevel level)
    {
        var rack = VotiveRacks.litNear(level, this);
        double earshot = CantorChant.earshot(rack != null);
        var answerers = new ArrayList<>(level.getEntitiesOfClass(Mob.class, getBoundingBox().inflate(earshot), Cantor::answers));
        answerers.removeIf(mob -> mob.distanceTo(this) > earshot);
        answerers.sort(Comparator.comparingDouble(mob -> mob.distanceToSqr(this)));
        clearThreads();
        int count = Math.min(answerers.size(), CantorChant.MOST_TIED);
        var foe = getTarget();
        for (int i = 0; i < count; i++)
        {
            var answerer = answerers.get(i);
            entityData.set(DATA_THREADS[i], answerer.getId());
            if (foe != null && foe.isAlive() && answerer.getTarget() == null)
                answerer.setTarget(foe);
            level.playSound(null, answerer.getX(), answerer.getEyeY(), answerer.getZ(), VoidHeartSounds.CANTOR_ANSWER, SoundSource.HOSTILE, 1.4F,
                    0.85F + random.nextFloat() * 0.3F);
            level.sendParticles(ParticleTypes.WHITE_SMOKE, answerer.getX(), answerer.getEyeY() + 0.1, answerer.getZ(), 4, 0.15, 0.1, 0.15, 0.01);
        }
        if (rack != null && count > 0)
            VotiveRacks.flare(level, rack, this);
    }

    private void pruneThreads(ServerLevel level)
    {
        double reach = CantorChant.EARSHOT_LIT * CantorChant.THREAD_SLACK;
        for (var thread : DATA_THREADS)
        {
            int id = entityData.get(thread);
            if (id == NO_THREAD)
                continue;
            var entity = level.getEntity(id);
            if (entity == null || !entity.isAlive() || entity.distanceTo(this) > reach)
                entityData.set(thread, NO_THREAD);
        }
    }

    private void clearThreads()
    {
        for (var thread : DATA_THREADS)
            entityData.set(thread, NO_THREAD);
    }

    public Vec3 mouth()
    {
        return new Vec3(getX(), getEyeY() - 0.15, getZ());
    }

    private void clientEffects()
    {
        // Incense drifting off its threads, and its breath while it sings
        var stage = stage();
        if ((stage == Stage.CALL || stage == Stage.HELD) && random.nextInt(6) == 0)
        {
            var mouth = mouth().add(getLookAngle().scale(0.4));
            level().addParticle(ParticleTypes.WHITE_SMOKE, mouth.x, mouth.y, mouth.z, 0, 0.02, 0);
        }
        for (int id : threadIds())
        {
            if (random.nextInt(10) != 0 || !(level().getEntity(id) instanceof LivingEntity answerer))
                continue;
            var along = mouth().lerp(answerer.getEyePosition().add(0, -0.3, 0), random.nextFloat());
            level().addParticle(ParticleTypes.WHITE_SMOKE, along.x, along.y, along.z, 0, 0.015, 0);
        }
    }
}
