package net.voxelindustry.voidheart.common.content.palatine.mask;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

/**
 * The reflection in steel the Gisant's Mask stands across a foe from its wearer ({@link GisantsMask}): it keeps to the far side as they move, moves as they
 * do, since each client draws it from them, and strikes with them now and then. Nothing touches it and it is never saved.
 */
public class SteelReflection extends Entity
{
    private static final EntityDataAccessor<Integer> DATA_WEARER = SynchedEntityData.defineId(SteelReflection.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_SINKS  = SynchedEntityData.defineId(SteelReflection.class, EntityDataSerializers.BOOLEAN);

    private static final double NEARER = 0.5, STEP_UP = 1.5, STEP_DOWN = 4;

    private @Nullable ServerPlayer wearer;
    private @Nullable LivingEntity foe;
    private int   idle, sinking;
    private float owed;

    public SteelReflection(EntityType<? extends SteelReflection> type, Level level)
    {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    static SteelReflection stand(ServerLevel level, ServerPlayer wearer, LivingEntity foe)
    {
        var reflection = new SteelReflection(MaskEntities.STEEL_REFLECTION, level);
        reflection.wearer = wearer;
        reflection.foe = foe;
        reflection.entityData.set(DATA_WEARER, wearer.getId());
        reflection.setPos(reflection.across(wearer, foe));
        reflection.face(foe);
        level.addFreshEntity(reflection);
        level.playSound(null, reflection.getX(), reflection.getY(), reflection.getZ(), VoidHeartSounds.GISANTS_MASK_RISE, SoundSource.PLAYERS, 0.8F,
                0.95F + level.getRandom().nextFloat() * 0.1F);
        return reflection;
    }

    /** Whether it stands across from a foe, and will go on doing so. */
    boolean faces(LivingEntity foe)
    {
        return !isRemoved() && !sinks() && this.foe == foe;
    }

    /** Its wearer landed a blow. With one to strike too, it does as soon as it moves. */
    void struck(float blow)
    {
        idle = 0;
        // One with nothing to strike never takes back what is still owed
        if (blow > 0)
            owed = blow;
    }

    void sink()
    {
        entityData.set(DATA_SINKS, true);
    }

    public boolean sinks()
    {
        return entityData.get(DATA_SINKS);
    }

    public @Nullable Player wearer()
    {
        return level().getEntity(entityData.get(DATA_WEARER)) instanceof Player player ? player : null;
    }

    /** How far it is out of the floor, from 0 to 1. */
    public float risen(float partialTicks)
    {
        float rise = Mth.clamp((tickCount + partialTicks) / MirrorStance.RISES, 0, 1);
        float sink = sinks() ? Mth.clamp((sinking + partialTicks) / MirrorStance.RISES, 0, 1) : 0;
        rise = 1 - (1 - rise) * (1 - rise);
        return rise * (1 - sink * sink);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        builder.define(DATA_WEARER, -1);
        builder.define(DATA_SINKS, false);
    }

    @Override
    public void tick()
    {
        super.tick();
        if (sinks())
            sinking++;
        if (!(level() instanceof ServerLevel level))
            return;
        if (sinks())
        {
            if (sinking > MirrorStance.RISES)
                discard();
            return;
        }
        if (wearer == null || foe == null || !wearer.isAlive() || wearer.level() != level || !foe.isAlive() || foe.level() != level || ++idle > MirrorStance.STAYS
                || wearer.distanceToSqr(this) > MirrorStance.STRAYS * MirrorStance.STRAYS || !KeeperMasks.wears(wearer, KeeperMask.GISANT))
        {
            // One struck to its fall still has its answer
            if (owed > 0 && wearer != null && foe != null && wearer.level() == level && foe.level() == level)
                strike(level);
            sink();
            return;
        }
        setPos(across(wearer, foe));
        face(foe);
        if (owed > 0)
            strike(level);
    }

    private void face(LivingEntity foe)
    {
        setYRot((float) Math.toDegrees(Mth.atan2(getX() - foe.getX(), foe.getZ() - getZ())));
    }

    /** The place across a foe from its wearer, nearer where that one is in a wall. */
    private Vec3 across(ServerPlayer wearer, LivingEntity foe)
    {
        var way = foe.position().subtract(wearer.position()).multiply(1, 0, 1);
        double far = way.length(), radius = foe.getBbWidth() / 2;
        way = far < 1.0E-3 ? Vec3.directionFromRotation(0, wearer.getYRot()) : way.scale(1 / far);
        double off = MirrorStance.off(far, radius);
        for (double at = off; at > radius; at -= NEARER)
        {
            var place = floor(foe.position().add(way.scale(at)), wearer.getY());
            if (place != null)
                return place;
        }
        var place = foe.position().add(way.scale(off));
        return new Vec3(place.x, wearer.getY(), place.z);
    }

    private @Nullable Vec3 floor(Vec3 at, double level)
    {
        for (int y = Mth.floor(level + STEP_UP); y >= Mth.floor(level - STEP_DOWN); y--)
        {
            var pos = BlockPos.containing(at.x, y, at.z);
            var shape = level().getBlockState(pos).getCollisionShape(level(), pos);
            if (shape.isEmpty())
                continue;
            var place = new Vec3(at.x, y + shape.max(net.minecraft.core.Direction.Axis.Y), at.z);
            if (level().noBlockCollision(this, getType().getDimensions().makeBoundingBox(place).deflate(0.05)))
                return place;
        }
        return null;
    }

    private void strike(ServerLevel level)
    {
        float damage = owed * MirrorStance.SHARE;
        owed = 0;
        var toward = foe.position().subtract(position());
        double reach = MirrorStance.REACH + foe.getBbWidth();
        var box = new AABB(position(), position()).inflate(reach, 0, reach).expandTowards(0, 2.4, 0).expandTowards(0, -1, 0);
        for (var struck : level.getEntitiesOfClass(LivingEntity.class, box, found -> found == foe || KeeperMasks.mayStrike(level, wearer, found)))
        {
            if (struck != foe && !MirrorStance.before(struck.getX() - getX(), struck.getZ() - getZ(), struck.getBbWidth() / 2, toward.x, toward.z))
                continue;
            GisantsMask.answer(level, wearer, struck, damage);
        }
        var before = position().add(toward.multiply(1, 0, 1).normalize()).add(0, 1.1, 0);
        level.sendParticles(ParticleTypes.SWEEP_ATTACK, before.x, before.y, before.z, 1, 0, 0, 0, 0);
        level.playSound(null, getX(), getY(), getZ(), VoidHeartSounds.GISANTS_MASK_STRIKE, SoundSource.PLAYERS, 1, 0.9F + random.nextFloat() * 0.2F);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount)
    {
        return false;
    }

    @Override
    public boolean isPickable()
    {
        return false;
    }

    @Override
    public boolean shouldBeSaved()
    {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input)
    {
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output)
    {
    }
}
