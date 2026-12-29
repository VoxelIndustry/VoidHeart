package net.voxelindustry.voidheart.common.invasion.overgrowth;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.invasion.InvasionContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

/**
 * A Barren scion cut into a Monstrance's stem, for the overgrowth's creatures to beat off it: nothing else harms it. {@link Grafts} runs it, and
 * {@link OvergrowthState} keeps what is left of it. Never saved.
 */
public class BarrenGraft extends Mob
{
    /** How far up the stem its foot is, how tall it is and how far out from the stem it stands to every side, in blocks. */
    public static final float UP = 0.75F;
    private static final float TALL = 1.15F, PROUD = 0.35F;

    private static final EntityDataAccessor<Integer> DATA_STEM = SynchedEntityData.defineId(BarrenGraft.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_SIDE = SynchedEntityData.defineId(BarrenGraft.class, EntityDataSerializers.INT);

    private long struck;
    /** What it is on in a picture, where neither is in any world. */
    private @Nullable Monstrance staged;

    public BarrenGraft(EntityType<? extends BarrenGraft> type, Level level)
    {
        super(type, level);
        setNoGravity(true);
        noPhysics = true;
    }

    static BarrenGraft stand(ServerLevel level, OvergrowthState.Overgrowth overgrowth)
    {
        var graft = new BarrenGraft(InvasionContent.BARREN_GRAFT, level);
        graft.entityData.set(DATA_STEM, overgrowth.standing.getId());
        graft.entityData.set(DATA_SIDE, overgrowth.graft.side);
        graft.snapTo(Vec3.atBottomCenterOf(overgrowth.spot).add(0, UP, 0), 0, 0);
        graft.setHealth(overgrowth.graft.health);
        graft.refreshDimensions();
        level.addFreshEntity(graft);
        return graft;
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, GraftRules.HEALTH).add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.MOVEMENT_SPEED, 0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_STEM, -1);
        builder.define(DATA_SIDE, 0);
    }

    /**
     * Sets one that is in no world on a stem of a picture's.
     *
     * @param hurt for how many ticks more it shakes from a blow, and {@code left} what share of its health it has
     */
    public void stage(Monstrance stem, int side, int hurt, float left)
    {
        staged = stem;
        entityData.set(DATA_SIDE, side);
        hurtTime = hurt;
        setHealth(getMaxHealth() * left);
    }

    /** What it was cut into, or null before that is known. */
    public @Nullable Monstrance stem()
    {
        if (staged != null)
            return staged;
        return level().getEntity(entityData.get(DATA_STEM)) instanceof Monstrance stem && !stem.isRemoved() ? stem : null;
    }

    /** Which of its stem's four sides it is on, a quarter turn each from the one its flower faces. */
    public int side()
    {
        return entityData.get(DATA_SIDE);
    }

    /** Whatever is used on it is used on what it is cut into. */
    @Override
    public InteractionResult interact(Player player, InteractionHand hand, Vec3 at)
    {
        var stem = stem();
        return stem == null ? InteractionResult.PASS : stem.interact(player, hand, at);
    }

    @Override
    public void tick()
    {
        super.tick();
        if (tickCount % 20 == 1)
            refreshDimensions();
        if (!(level() instanceof ServerLevel level) || !isAlive())
            return;
        // It goes with what it is cut into
        var stem = stem();
        if (stem == null || stem.standing() * stem.posture(0).stem().length() < UP + TALL)
        {
            discard();
            return;
        }
        long rested = level.getGameTime() - struck;
        if (rested > GraftRules.MENDS_AFTER && rested % GraftRules.MENDS_EVERY == 0)
            heal(1);
    }

    @Override
    protected EntityDimensions getDefaultDimensions(Pose pose)
    {
        // Asked for while it is still being made, before it is on anything
        var stem = entityData == null || level() == null ? null : stem();
        return stem == null ? super.getDefaultDimensions(pose) : EntityDimensions.fixed(stem.getBbWidth() + PROUD * 2, TALL).withEyeHeight(TALL / 2);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount)
    {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY))
            return super.hurtServer(level, source, amount);
        if (!(source.getEntity() instanceof Mob by) || !(by instanceof Espalier) && !Changelings.holds(by) || Grafts.sought(level, by) != this)
            return false;
        if (!super.hurtServer(level, source, amount * GraftRules.TAKES_OF_A_BLOW))
            return false;
        struck = level.getGameTime();
        return true;
    }

    @Override
    public void die(DamageSource source)
    {
        super.die(source);
        if (level() instanceof ServerLevel level)
            Grafts.felled(level, this);
    }

    /** It comes off at once, rather than keeling over. */
    @Override
    protected void tickDeath()
    {
        if (!level().isClientSide())
            remove(RemovalReason.KILLED);
    }

    @Override
    public SoundEvent getHurtSound(DamageSource source)
    {
        return VoidHeartSounds.BARREN_GRAFT_STRUCK;
    }

    @Override
    public @Nullable SoundEvent getDeathSound()
    {
        return null;
    }

    // It stays where it was cut in, and is no beast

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
    public boolean canBeAffected(MobEffectInstance effect)
    {
        return false;
    }

    @Override
    public boolean canBeLeashed()
    {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distance)
    {
        return false;
    }

    @Override
    public boolean shouldBeSaved()
    {
        return false;
    }
}
