package net.voxelindustry.voidheart.common.content.trawler.visitation;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.voxelindustry.voidheart.common.content.fight.FightParties;
import net.voxelindustry.voidheart.common.content.fight.FightParty;
import net.voxelindustry.voidheart.common.content.fight.PartyBoss;
import net.voxelindustry.voidheart.common.content.mob.VoidMonster;
import net.voxelindustry.voidheart.common.content.trawler.TrawlAnchorEntity;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds.MobSounds;

import java.util.EnumSet;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The flesh's visitation's head: a hunched hulk of wine-dark flesh that knuckle-walks on long forearms, a gullet of crooked teeth splitting its chest
 * from throat to belly. Sent at an anchor, it gorges on it: a rib its bite breaks it tears off and swallows, standing to chew it down, and the rib
 * doesn't grow back while it lives, see {@link GluttonGorge}. Each rib heals it, swells it and hardens its bite. Slain, it retches them up and they
 * stand again at once. Its bite has a windup, its gullet gaping, that a fighter can step back from.
 */
public class Glutton extends VoidMonster implements PartyBoss
{
    public static final float WIDTH  = 1.5F;
    public static final float HEIGHT = 2.3F;

    public static final int HEALTH     = 180;
    public static final float DAMAGE   = 12;
    private static final double ARMOR  = 6;
    private static final double SPEED  = 0.24;
    private static final double FOLLOW = 40;
    private static final int EXPERIENCE = 40;

    /** How far past the edge of its own body its bite reaches, and how long its gullet gapes before it closes. */
    public static final double BITE_REACH = 1.4;
    public static final int BITE_WINDUP   = 14;
    private static final int BITE_COOLDOWN = 30;
    private static final double CHASE_SPEED = 1.0;
    private static final int REPATH_TICKS = 10;

    public static final byte EVENT_BITE  = 71;
    public static final byte EVENT_GORGE = 72;

    private static final Identifier SWELL_MODIFIER = Identifier.fromNamespaceAndPath(MODID, "glutton_swell");
    private static final Identifier BITE_MODIFIER  = Identifier.fromNamespaceAndPath(MODID, "glutton_bite");

    private static final EntityDataAccessor<Integer> DATA_GORGED = SynchedEntityData.defineId(Glutton.class, EntityDataSerializers.INT);

    private final FightParty fightParty = new FightParty();
    private int biteTicks;
    private int biteCooldown;
    private int chewTicks;

    /** Client only: ticks since its last bite began, or -1. */
    public int biteAge = -1;
    /** Client only: ticks since it last began chewing a rib down, or -1. */
    public int chewAge = -1;

    public Glutton(EntityType<? extends Glutton> type, Level level)
    {
        super(type, level);
        xpReward = EXPERIENCE;
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return attributes(HEALTH, DAMAGE, SPEED)
                .add(Attributes.ARMOR, ARMOR)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.8)
                .add(Attributes.FOLLOW_RANGE, FOLLOW);
    }

    @Override
    protected MobSounds sounds()
    {
        return VoidHeartSounds.GLUTTON;
    }

    @Override
    protected void registerGoals()
    {
        addIdleGoals(6);
        goalSelector.addGoal(2, new ChaseGoal());
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.6));
        addPlayerTarget(true);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_GORGED, 0);
    }

    @Override
    public FightParty fightParty()
    {
        return fightParty;
    }

    /** Its strength comes from the bubble's depth, and its followers carry the party's size, so it doesn't grow with them. */
    @Override
    public double healthPerMate()
    {
        return 0;
    }

    /** @return the ribs it has swallowed */
    public int gorged()
    {
        return entityData.get(DATA_GORGED);
    }

    public boolean isChewing()
    {
        return chewTicks > 0;
    }

    /**
     * It tore a rib off the anchor: it swallows it, heals, swells and stands to chew it down.
     */
    public void gorge(ServerLevel level, TrawlAnchorEntity anchor)
    {
        int gorged = GluttonGorge.swallow(gorged());
        entityData.set(DATA_GORGED, gorged);
        applyGorge(gorged);
        heal(getMaxHealth() * GluttonGorge.HEAL);
        chewTicks = GluttonGorge.CHEW_TICKS;
        biteTicks = 0;
        getNavigation().stop();
        level.broadcastEntityEvent(this, EVENT_GORGE);
        playSound(VoidHeartSounds.GLUTTON_GORGE, 1.6F, 0.8F + random.nextFloat() * 0.15F);
        var stone = new BlockParticleOption(ParticleTypes.BLOCK, VoidHeartBlocks.VOIDSTONE_POLISHED.defaultBlockState());
        var mouth = getEyePosition();
        level.sendParticles(stone, mouth.x, mouth.y - 0.4, mouth.z, 18, 0.25, 0.25, 0.25, 0.05);
    }

    private void applyGorge(int gorged)
    {
        setModifier(Attributes.SCALE, SWELL_MODIFIER, GluttonGorge.swell(gorged));
        setModifier(Attributes.ATTACK_DAMAGE, BITE_MODIFIER, GluttonGorge.bite(gorged));
    }

    private void setModifier(net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute, Identifier id, double amount)
    {
        var instance = getAttribute(attribute);
        if (instance == null)
            return;
        instance.removeModifier(id);
        if (amount > 0)
            instance.addPermanentModifier(new AttributeModifier(id, amount, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
    }

    @Override
    protected void customServerAiStep(ServerLevel level)
    {
        super.customServerAiStep(level);
        FightParties.tick(this);
        if (biteCooldown > 0)
            biteCooldown--;
        if (chewTicks > 0)
        {
            chewTicks--;
            getNavigation().stop();
            return;
        }
        var target = getTarget();
        if (biteTicks > 0)
        {
            biteTicks--;
            if (target != null)
                getLookControl().setLookAt(target);
            if (biteTicks == 0 && target != null && target.isAlive() && reaches(target, BITE_REACH + 0.5) && hasLineOfSight(target))
            {
                playSound(VoidHeartSounds.GLUTTON_BITE, 1.2F, 0.8F + random.nextFloat() * 0.2F);
                doHurtTarget(level, target);
            }
            return;
        }
        if (target != null && target.isAlive() && biteCooldown == 0 && reaches(target, BITE_REACH) && hasLineOfSight(target))
        {
            biteTicks = BITE_WINDUP;
            biteCooldown = BITE_WINDUP + BITE_COOLDOWN;
            level.broadcastEntityEvent(this, EVENT_BITE);
        }
    }

    /** Whether its bite reaches the target's edge from its own, the scale it swelled to included. */
    private boolean reaches(LivingEntity target, double reach)
    {
        return getBoundingBox().inflate(reach * getScale(), 0.5, reach * getScale()).intersects(target.getBoundingBox());
    }

    @Override
    public void handleEntityEvent(byte event)
    {
        if (event == EVENT_BITE)
            biteAge = 0;
        else if (event == EVENT_GORGE)
        {
            chewAge = 0;
            biteAge = -1;
        }
        else
            super.handleEntityEvent(event);
    }

    @Override
    public void tick()
    {
        super.tick();
        if (!level().isClientSide())
            return;
        if (biteAge >= 0 && ++biteAge > BITE_WINDUP + 10)
            biteAge = -1;
        if (chewAge >= 0 && ++chewAge > GluttonGorge.CHEW_TICKS)
            chewAge = -1;
    }

    /** Slain, it retches up what it swallowed: the anchor's ribs stand again, see {@link Visitations}. */
    @Override
    public void die(DamageSource source)
    {
        if (level() instanceof ServerLevel level && !isRemoved() && gorged() > 0)
        {
            var flesh = new BlockParticleOption(ParticleTypes.BLOCK, VoidHeartBlocks.VILE_FLESH.defaultBlockState());
            level.sendParticles(flesh, getX(), getY() + getBbHeight() * 0.6, getZ(), 50, 0.5, 0.4, 0.5, 0.2);
            level.playSound(null, getX(), getY(), getZ(), VoidHeartSounds.GLUTTON_RETCH, SoundSource.HOSTILE, 1.6F, 0.8F);
        }
        super.die(source);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output)
    {
        super.addAdditionalSaveData(output);
        output.putInt("Gorged", gorged());
        output.store("Party", FightParty.CODEC, fightParty);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input)
    {
        super.readAdditionalSaveData(input);
        int gorged = Math.clamp(input.getIntOr("Gorged", 0), 0, GluttonGorge.MOST);
        entityData.set(DATA_GORGED, gorged);
        applyGorge(gorged);
        input.read("Party", FightParty.CODEC).ifPresent(fightParty::copyFrom);
    }

    /** Lumbers after its prey until its bite reaches, without pressing into it. */
    private class ChaseGoal extends Goal
    {
        private int repath;

        ChaseGoal()
        {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse()
        {
            var target = getTarget();
            return target != null && target.isAlive() && !isChewing();
        }

        @Override
        public void tick()
        {
            var target = getTarget();
            if (target == null)
                return;
            getLookControl().setLookAt(target, 30, 30);
            if (--repath > 0)
                return;
            repath = REPATH_TICKS;
            // Its bite needs sight, so prey just behind a wall is walked round to rather than stood at
            if (reaches(target, BITE_REACH * 0.6) && hasLineOfSight(target))
                getNavigation().stop();
            else
                getNavigation().moveTo(target, CHASE_SPEED);
        }
    }
}
