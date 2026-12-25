package net.voxelindustry.voidheart.common.content.palatine.mask;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;

/**
 * The Verger's Mask, of the keeper whose plates turn blows while it lies coiled on its pier. With their back to a wall, its wearer has blows from the front
 * mostly turned ({@link WallGuard}), whatever a shield could have stopped; stepping off it leaves them open again.
 */
public final class VergersMask
{
    private static final int SPARKS = 8;

    private VergersMask()
    {
    }

    /** Whether a wall stands at someone's back, both at their hips and at their shoulders. */
    public static boolean braced(LivingEntity wearer)
    {
        var back = Vec3.directionFromRotation(0, wearer.getYRot()).scale(-WallGuard.BACK);
        return stops(wearer, wearer.getBbHeight() * 0.35, back) && stops(wearer, wearer.getBbHeight() * 0.75, back);
    }

    private static boolean stops(LivingEntity wearer, double up, Vec3 back)
    {
        var from = wearer.position().add(0, up, 0);
        return wearer.level().clip(new ClipContext(from, from.add(back), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, wearer)).getType() == HitResult.Type.BLOCK;
    }

    static float weigh(ServerLevel level, LivingEntity struck, DamageSource source, float amount)
    {
        if (!(struck instanceof Player wearer) || source.is(DamageTypeTags.BYPASSES_SHIELD) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY))
            return amount;
        var from = source.getSourcePosition();
        if (from == null || !KeeperMasks.wears(wearer, KeeperMask.VERGER) || !WallGuard.fromFront(wearer.getYRot(), from.x - wearer.getX(), from.z - wearer.getZ())
                || !braced(wearer))
            return amount;
        // Still within the grace of the last blow, it is stopped anyway and only the first is told
        if (wearer.damageCooldownTime <= 10)
        {
            var at = wearer.position().add(0, wearer.getBbHeight() * 0.6, 0).add(Vec3.directionFromRotation(0, wearer.getYRot()).scale(0.5));
            level.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, SPARKS, 0.25, 0.3, 0.25, 0.15);
            level.playSound(null, at.x, at.y, at.z, VoidHeartSounds.VERGERS_MASK_TURN, SoundSource.PLAYERS, 0.8F, 0.9F + wearer.getRandom().nextFloat() * 0.2F);
        }
        return WallGuard.weigh(amount);
    }
}
