package net.voxelindustry.voidheart.common.invasion.overgrowth;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.invasion.InvasionContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

/**
 * An egg off a {@link Nuncio}'s halo, let fall or flung. It lies rocking a moment where it lands, then hatches; any blow before that breaks it. A dry one, off
 * a Nuncio that fell, only breaks. Never saved.
 */
public class NuncioEgg extends Entity
{
    private static final EntityDataAccessor<String>  DATA_KIND = SynchedEntityData.defineId(NuncioEgg.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> DATA_SLOT = SynchedEntityData.defineId(NuncioEgg.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_DRY  = SynchedEntityData.defineId(NuncioEgg.class, EntityDataSerializers.BOOLEAN);

    /** How long it lies before it hatches, and may be about at all, in ticks. */
    public static final int     HATCHES = 24;
    private static final int    LASTS = 200;
    private static final double FALLS = 0.045, KEEPS = 0.99;

    private @Nullable Nuncio of;
    /** For how long it has lain where it landed, on either side. */
    private int              lain;

    public NuncioEgg(EntityType<? extends NuncioEgg> type, Level level)
    {
        super(type, level);
    }

    static NuncioEgg let(ServerLevel level, Nuncio of, String kind, int slot, Vec3 at, Vec3 motion, boolean dry)
    {
        var egg = new NuncioEgg(InvasionContent.NUNCIO_EGG, level);
        egg.of = of;
        egg.entityData.set(DATA_KIND, kind);
        egg.entityData.set(DATA_SLOT, slot);
        egg.entityData.set(DATA_DRY, dry);
        egg.setPos(at.subtract(0, egg.getBbHeight() / 2, 0));
        egg.setDeltaMovement(motion);
        level.addFreshEntity(egg);
        return egg;
    }

    /** What speed lands one flung from a place on another after so many ticks. */
    static Vec3 flung(Vec3 from, Vec3 to, int ticks)
    {
        double kept = (1 - Math.pow(KEEPS, ticks)) / (1 - KEEPS);
        // What it would have fallen by then
        double fallen = 0, falling = 0;
        for (int i = 0; i < ticks; i++)
        {
            falling -= FALLS;
            fallen += falling;
            falling *= KEEPS;
        }
        var way = to.subtract(from);
        return new Vec3(way.x / kept, (way.y - fallen) / kept, way.z / kept);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        builder.define(DATA_KIND, "");
        builder.define(DATA_SLOT, 0);
        builder.define(DATA_DRY, false);
    }

    public String kind()
    {
        return entityData.get(DATA_KIND);
    }

    /** Its place in the halo, which its size goes by. */
    public int slot()
    {
        return entityData.get(DATA_SLOT);
    }

    public boolean dry()
    {
        return entityData.get(DATA_DRY);
    }

    public int lain()
    {
        return lain;
    }

    @Override
    protected double getDefaultGravity()
    {
        return FALLS;
    }

    @Override
    public void tick()
    {
        super.tick();
        applyGravity();
        move(MoverType.SELF, getDeltaMovement());
        setDeltaMovement(getDeltaMovement().scale(KEEPS));
        if (onGround())
        {
            setDeltaMovement(getDeltaMovement().multiply(0.5, 1, 0.5));
            lain++;
        }
        if (!(level() instanceof ServerLevel level))
            return;
        if (dry() && lain > 0 || tickCount > LASTS || isInLava() || !dry() && (of == null || !of.stands()))
            breaks(level);
        else if (lain >= HATCHES)
        {
            if (of.room(this) > 0)
            {
                discard();
                NuncioBrood.hatch(level, of, kind(), position(), getYRot() + random.nextInt(360));
            }
            else
                breaks(level);
        }
    }

    private void breaks(ServerLevel level)
    {
        NuncioBrood.shell(level, position().add(0, getBbHeight() / 2, 0), 12);
        level.playSound(null, getX(), getY(), getZ(), VoidHeartSounds.NUNCIO_EGG_BREAKS, SoundSource.HOSTILE, 0.8F, 0.95F + random.nextFloat() * 0.25F);
        discard();
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount)
    {
        if (isRemoved() || source.getEntity() instanceof LivingEntity by && (by instanceof Nuncio || Changelings.asleep(by) && !Blessing.lent(by)))
            return false;
        breaks(level);
        return true;
    }

    @Override
    public boolean isPickable()
    {
        return !isRemoved();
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
