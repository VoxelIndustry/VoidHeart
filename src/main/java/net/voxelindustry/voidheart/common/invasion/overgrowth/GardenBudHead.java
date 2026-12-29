package net.voxelindustry.voidheart.common.invasion.overgrowth;

import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.invasion.InvasionContent;
import org.jspecify.annotations.Nullable;

/**
 * The head of a {@link GardenBud}, the heart of a {@link Monstrance} or the halo of a {@link Nuncio}, struck on its own as its stem is. It draws nothing, is never saved, and goes when
 * what it belongs to is cut or gone.
 */
public class GardenBudHead extends Entity
{
    private static final EntityDataAccessor<Integer> DATA_STEM = SynchedEntityData.defineId(GardenBudHead.class, EntityDataSerializers.INT);

    public GardenBudHead(EntityType<? extends GardenBudHead> type, Level level)
    {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    static <T extends Entity & Headed> GardenBudHead on(ServerLevel level, T stem)
    {
        var head = new GardenBudHead(InvasionContent.GARDEN_BUD_HEAD, level);
        head.entityData.set(DATA_STEM, stem.getId());
        head.hang(stem);
        level.addFreshEntity(head);
        return head;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        builder.define(DATA_STEM, -1);
    }

    @Nullable Entity stem()
    {
        var stem = level().getEntity(entityData.get(DATA_STEM));
        return stem instanceof Headed && !stem.isRemoved() ? stem : null;
    }

    private @Nullable Headed headed()
    {
        return stem() instanceof Headed headed && headed.headed() ? headed : null;
    }

    private void hang(Headed on)
    {
        var size = on.headSize();
        if (Math.abs(size.width() - getBbWidth()) + Math.abs(size.height() - getBbHeight()) > 0.02F)
            refreshDimensions();
        setPos(on.headAt().subtract(0, size.height() / 2, 0));
    }

    @Override
    public void tick()
    {
        super.tick();
        var on = headed();
        if (on != null)
            hang(on);
        else if (!level().isClientSide())
            discard();
    }

    @Override
    public EntityDimensions getDimensions(Pose pose)
    {
        // Asked for before anything of it is known, too
        var on = entityData == null || level() == null ? null : headed();
        return on == null ? super.getDimensions(pose) : on.headSize();
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount)
    {
        return stem() instanceof Headed headed && headed.struckHead(level, source, amount);
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand, Vec3 at)
    {
        var stem = stem();
        return stem == null ? InteractionResult.PASS : stem.interact(player, hand, at);
    }

    @Override
    public boolean is(Entity other)
    {
        return this == other || other == stem();
    }

    @Override
    public boolean isPickable()
    {
        return headed() != null;
    }

    @Override
    public boolean canBeCollidedWith(@Nullable Entity other)
    {
        var on = headed();
        return on != null && on.headSolid();
    }

    @Override
    protected Component getTypeName()
    {
        var stem = stem();
        return stem == null ? super.getTypeName() : stem.getName();
    }

    @Override
    public boolean isPushable()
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
