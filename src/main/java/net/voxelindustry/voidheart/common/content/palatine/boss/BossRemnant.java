package net.voxelindustry.voidheart.common.content.palatine.boss;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * What a boss of the halls leaves where it fell, for each who fought it to choose their weapon from: the Seneschal's staff, stood in the floor. It stands until
 * nobody is owed anything by that boss.
 */
public class BossRemnant extends Entity
{
    private static final EntityDataAccessor<Byte> DATA_BOSS = SynchedEntityData.defineId(BossRemnant.class, EntityDataSerializers.BYTE);
    private static final int CHECK_TICKS = 100;

    public BossRemnant(EntityType<? extends BossRemnant> type, Level level)
    {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        builder.define(DATA_BOSS, (byte) 0);
    }

    public PalatineBoss boss()
    {
        return PalatineBoss.values()[Mth.clamp(entityData.get(DATA_BOSS), 0, PalatineBoss.values().length - 1)];
    }

    void setBoss(PalatineBoss boss)
    {
        entityData.set(DATA_BOSS, (byte) boss.ordinal());
    }

    @Override
    public void tick()
    {
        super.tick();
        if (level() instanceof ServerLevel level && tickCount % CHECK_TICKS == 0 && !PalatineBossState.get(level.getServer()).owesAnyone(boss()))
            discard();
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand, Vec3 location)
    {
        if (hand != InteractionHand.MAIN_HAND || player.isSpectator())
            return InteractionResult.PASS;
        if (player instanceof ServerPlayer chooser)
            PalatineBosses.open(chooser, this);
        return InteractionResult.SUCCESS;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage)
    {
        return false;
    }

    @Override
    public boolean isPickable()
    {
        return true;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input)
    {
        setBoss(input.read("Boss", PalatineBoss.CODEC).orElse(PalatineBoss.SENESCHAL));
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output)
    {
        output.store("Boss", PalatineBoss.CODEC, boss());
    }
}
