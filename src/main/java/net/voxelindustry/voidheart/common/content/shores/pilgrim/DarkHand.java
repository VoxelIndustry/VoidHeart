package net.voxelindustry.voidheart.common.content.shores.pilgrim;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

/**
 * A pale hand reaching up out of the Lamplighter's dark at whoever lingers in it: the dark stirs where it will come, its fingers break through and it
 * rises, clawing, then closes on whoever still stands within its reach, hurting and slowing them, holds a moment and sinks away. Its timings and reach
 * are {@link LamplighterHands}'. It is never saved and nothing can strike it.
 */
public class DarkHand extends Entity
{
    /** Ink stirred up where it will come, a puff every so many ticks while the dark stirs and as it breaks through. */
    private static final int STIR_EVERY = 2;
    private static final int STIR_INK   = 3;

    private @Nullable Lamplighter keeper;
    private boolean               caught;

    public DarkHand(EntityType<? extends DarkHand> type, Level level)
    {
        super(type, level);
        noPhysics = true;
    }

    /** Raises a hand with its base on a floor at x, y, z, turned toward a heading in degrees. */
    public static void raise(ServerLevel level, Lamplighter keeper, double x, double y, double z, float heading)
    {
        var hand = new DarkHand(VoidHeartEntities.DARK_HAND, level);
        hand.keeper = keeper;
        hand.setPos(x, y, z);
        hand.setYRot(heading);
        level.addFreshEntity(hand);
    }

    /** Ticks since it began, with the part of the next one passed, for drawing it. */
    public float age(float partialTicks)
    {
        return tickCount + partialTicks;
    }

    /** Whether it closed on someone. */
    public boolean caught()
    {
        return caught;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
    }

    @Override
    public void tick()
    {
        super.tick();
        if (!(level() instanceof ServerLevel level))
            return;
        if (keeper != null && (!keeper.isAlive() || !keeper.isAwake()))
        {
            discard();
            return;
        }
        if (tickCount <= LamplighterHands.STIR + 2 && tickCount % STIR_EVERY == 0)
            level.sendParticles(ParticleTypes.SQUID_INK, getX(), getY() + 0.1, getZ(), STIR_INK, 0.25, 0.05, 0.25, 0.01);
        if (tickCount == LamplighterHands.STIR)
            level.playSound(null, getX(), getY(), getZ(), VoidHeartSounds.DARK_HAND_RISE, SoundSource.HOSTILE, 1, 0.9F + random.nextFloat() * 0.2F);
        if (tickCount == LamplighterHands.CLOSES)
            close(level);
        if (tickCount >= LamplighterHands.LIFE)
            discard();
    }

    /** It closes on every player still within its reach. */
    private void close(ServerLevel level)
    {
        var box = new AABB(position(), position()).inflate(LamplighterHands.REACH, LamplighterHands.REACH_ABOVE, LamplighterHands.REACH);
        DamageSource source = keeper != null && keeper.isAlive() ? level.damageSources().mobAttack(keeper) : level.damageSources().magic();
        for (var player : level.getEntitiesOfClass(Player.class, box, player -> player.isAlive() && !player.isSpectator() && !player.isCreative()))
        {
            if (!LamplighterHands.grasps(getX(), getY(), getZ(), player.getX(), player.getY(), player.getZ()))
                continue;
            player.hurtServer(level, source, LamplighterHands.DAMAGE);
            player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, LamplighterHands.SLOWED, 1), keeper);
            caught = true;
        }
        level.playSound(null, getX(), getY(), getZ(), VoidHeartSounds.DARK_HAND_GRASP, SoundSource.HOSTILE, 1, caught ? 0.8F : 1.1F);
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
