package net.voxelindustry.voidheart.common.content.rune;

import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.setup.VoidHeartTags;
import org.jspecify.annotations.Nullable;

/**
 * Where a cast lands and what it does there, on the server. Every landing leaves the rune's element glyph lit where it struck, burning out.
 */
public final class RuneCasting
{
    private static final float MARK_SIZE     = 0.35F;
    private static final int   MARK_LIFETIME = 10;

    private RuneCasting()
    {
    }

    /**
     * Casts from a staff: a Touch reaches what the caster looks at within reach, a Bolt leaves the staff's head toward it.
     */
    public static void cast(ServerLevel level, Player caster, Rune rune, RuneEffects.Cast cast)
    {
        var element = cast.element();
        var eye = caster.getEyePosition();
        var look = caster.getLookAngle();
        if (cast.flies())
        {
            var start = eye.add(look.scale(0.6)).add(0, -0.15, 0);
            // A bolt cast against a wall, a pane or a door breaks on it rather than starting on its far side
            var wall = level.clip(new ClipContext(eye, start, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster));
            if (wall.getType() == HitResult.Type.BLOCK)
            {
                markFace(level, element, wall);
                level.playSound(null, caster.getX(), caster.getEyeY(), caster.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.9F, 1.4F);
                return;
            }
            var bolt = new RuneBolt(level, caster, start, look, cast, character(element));
            level.addFreshEntity(bolt);
            level.playSound(null, caster.getX(), caster.getEyeY(), caster.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.9F, 1.4F);
            return;
        }

        var end = eye.add(look.scale(RuneBalance.TOUCH_REACH));
        var block = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster));
        var reach = block.getType() == HitResult.Type.MISS ? end : block.getLocation();
        EntityHitResult touched = ProjectileUtil.getEntityHitResult(caster, eye, reach, caster.getBoundingBox().expandTowards(look.scale(RuneBalance.TOUCH_REACH)).inflate(1),
                entity -> entity instanceof LivingEntity && entity.isPickable() && !entity.isSpectator(), RuneBalance.TOUCH_REACH * RuneBalance.TOUCH_REACH);
        level.playSound(null, caster.getX(), caster.getEyeY(), caster.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.7F, 1.1F);
        if (touched != null && touched.getEntity() instanceof LivingEntity living)
            land(level, cast, living, caster, caster, look);
        else if (block.getType() == HitResult.Type.BLOCK)
            markFace(level, element, block);
    }

    /**
     * What the cast does to a creature it lands on.
     *
     * @param direct what struck it: the bolt, or the caster for a touch
     */
    public static void land(ServerLevel level, RuneEffects.Cast cast, LivingEntity target, Entity direct, @Nullable Entity caster, Vec3 heading)
    {
        // A player the caster may not harm, with PvP off or on a team sparing its own, is only marked
        if (target instanceof Player struck && caster instanceof Player by && struck != by && !by.canHarmPlayer(struck))
        {
            markCreature(level, cast.element(), target);
            return;
        }
        boolean boss = target.getType().builtInRegistryHolder().is(VoidHeartTags.MOBS_BOSSES);
        switch (cast)
        {
            case FIERY_TOUCH -> target.igniteForSeconds(RuneBalance.FIERY_BURN_SECONDS);
            case FIERY_BOLT ->
            {
                // Pushed before the hurt, which sends the new motion to a player struck; what the bolt fails to hurt, a creative player or one still in a
                // fresh hurt's grace, it neither throws back nor sets alight
                var motion = target.getDeltaMovement();
                var push = new Vec3(heading.x, 0, heading.z).normalize().scale(RuneBalance.FIERY_BOLT_KNOCKBACK);
                target.push(push.x, 0.2, push.z);
                if (!target.hurtServer(level, level.damageSources().indirectMagic(direct, caster), RuneBalance.FIERY_BOLT_DAMAGE))
                {
                    target.setDeltaMovement(motion);
                    break;
                }
                target.igniteForSeconds(RuneBalance.FIERY_BURN_SECONDS);
            }
            case STILLNESS_TOUCH -> target.addEffect(boss
                                                     ? new MobEffectInstance(MobEffects.SLOWNESS, RuneBalance.BOSS_SLOW_TICKS, 0)
                                                     : new MobEffectInstance(RuneContent.STILLED, RuneBalance.STILLED_TICKS, 0), caster);
            case STILLNESS_BOLT -> target.addEffect(boss
                                                    ? new MobEffectInstance(MobEffects.SLOWNESS, RuneBalance.BOSS_SLOW_TICKS, 1)
                                                    : new MobEffectInstance(RuneContent.PINNED, RuneBalance.PINNED_TICKS, 0), caster);
        }
        markCreature(level, cast.element(), target);
    }

    public static int character(Glyph element)
    {
        return RuneScript.characters(element)[0];
    }

    public static int rgb(Glyph element)
    {
        return switch (element)
        {
            case FIERY -> 0xFF8A3D;
            case STILLNESS -> 0x7FB8FF;
            case SUFFERING -> 0xE0303F;
            case CONTRAVOID -> 0x9B5CF0;
            case VOID -> 0x7A4FE0;
            default -> 0xE8C46A;
        };
    }

    static void markCreature(ServerLevel level, Glyph element, LivingEntity target)
    {
        var options = new RuneGlyphParticleOptions(character(element), rgb(element), MARK_SIZE, MARK_LIFETIME, RuneGlyphParticleOptions.FACING_CAMERA);
        level.sendParticles(options, target.getX(), target.getY() + target.getBbHeight() * 0.6, target.getZ(), 1, 0, 0, 0, 0);
    }

    static void markFace(ServerLevel level, Glyph element, BlockHitResult hit)
    {
        Direction face = hit.getDirection();
        var at = hit.getLocation().add(face.getStepX() * 0.01, face.getStepY() * 0.01, face.getStepZ() * 0.01);
        var options = new RuneGlyphParticleOptions(character(element), rgb(element), MARK_SIZE, MARK_LIFETIME, face.ordinal());
        level.sendParticles(options, at.x, at.y, at.z, 1, 0, 0, 0, 0);
    }
}
