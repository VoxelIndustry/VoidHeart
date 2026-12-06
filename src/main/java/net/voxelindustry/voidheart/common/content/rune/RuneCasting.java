package net.voxelindustry.voidheart.common.content.rune;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.voxelindustry.voidheart.common.content.armor.ArcChain;
import net.voxelindustry.voidheart.common.content.blight.EclipseLinks;
import net.voxelindustry.voidheart.common.setup.VoidHeartEffects;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

/**
 * Where a rune's form carries it and what its element does there, on the server. A Touch lands on one creature, a Bolt flies to one, a Beam runs along a line
 * through all it crosses, a Chain leaps from one creature to the next, a Burst spreads over all around a point and a Ward lingers there; a profane Gullet
 * drags all around a point into its throat before its element lands on them. Every landing leaves the rune's element glyph lit where it struck, burning out,
 * and a rune meeting its opposite where it lands is quenched with it.
 */
public final class RuneCasting
{
    private static final float MARK_SIZE     = 0.35F;
    private static final int   MARK_LIFETIME = 10;
    private static final float LINE_SIZE     = 0.12F;
    private static final int   LINE_LIFETIME = 8;
    private static final double LINE_STEP    = 0.6;

    private RuneCasting()
    {
    }

    /**
     * Where a rune answering from gear or a staff is let go.
     *
     * @param from    where it leaves: the staff's head, the wearer, the struck or the slain
     * @param leaving what it leaves, which a Bolt or Beam doesn't strike first
     * @param target  the creature it is meant for, if any: what a Touch lands on, a Bolt flies to, a Beam aims at and a Chain starts from
     * @param point   where a Burst spreads and a Ward lingers
     * @param heading which way a Bolt or Beam goes when it has no target
     */
    public record Aim(Vec3 from, @Nullable Entity leaving, @Nullable LivingEntity target, Vec3 point, Vec3 heading)
    {
        public Vec3 toward()
        {
            if (target == null)
                return heading.normalize();
            var toward = target.getBoundingBox().getCenter().subtract(from);
            return toward.lengthSqr() < 1.0E-6 ? heading.normalize() : toward.normalize();
        }
    }

    /**
     * Whether the hurt being dealt now is a rune's own, which its weapon's sin has already coloured.
     */
    public static boolean isLanding()
    {
        return RuneAct.isLanding();
    }

    /**
     * Casts from a staff, aimed where the caster looks.
     */
    public static void cast(ServerLevel level, Player caster, ItemStack staff, RuneEffects.Cast cast)
    {
        var act = RuneAct.of(level, cast, caster, staff, RuneColour.PLAIN);
        var eye = caster.getEyePosition();
        var look = caster.getLookAngle();
        level.playSound(null, caster.getX(), caster.getEyeY(), caster.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.9F,
                cast.flies() ? 1.4F : 1.1F);
        switch (cast.form())
        {
            // Left from the staff's head, which already stands clear of the caster
            case BOLT -> release(act, new Aim(eye.add(look.scale(0.6)).add(0, -0.15, 0), null, null, eye, look));
            case BEAM -> release(act, new Aim(eye.add(look.scale(0.4)).add(0, -0.15, 0), caster, null, eye, look));
            case WARD ->
            {
                var reach = act.tempering().reach(RuneBalance.WARD_REACH);
                release(act, new Aim(eye, caster, null, ground(level, caster, sight(level, caster, eye, look, reach).point()), look));
            }
            default ->
            {
                double reach = switch (cast.form())
                {
                    case CHAIN -> RuneBalance.CHAIN_REACH;
                    case BURST, GULLET -> RuneBalance.BURST_REACH;
                    default -> RuneBalance.TOUCH_REACH;
                };
                var sight = sight(level, caster, eye, look, act.tempering().reach(reach));
                if (sight.creature() == null && cast.form() != Glyph.BURST && cast.form() != Glyph.GULLET)
                {
                    if (sight.block() != null)
                        markFace(level, cast.element(), sight.block());
                    return;
                }
                release(act, new Aim(eye, caster, sight.creature(), sight.point(), look));
            }
        }
    }

    record Sight(@Nullable LivingEntity creature, @Nullable BlockHitResult block, Vec3 point)
    {
    }

    /**
     * What the caster looks at within reach: the first creature, else the block, else the end of reach.
     */
    static Sight sight(ServerLevel level, Player caster, Vec3 eye, Vec3 look, double reach)
    {
        var end = eye.add(look.scale(reach));
        var block = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster));
        var until = block.getType() == HitResult.Type.MISS ? end : block.getLocation();
        EntityHitResult touched = ProjectileUtil.getEntityHitResult(caster, eye, until, caster.getBoundingBox().expandTowards(look.scale(reach)).inflate(1),
                entity -> entity instanceof LivingEntity living && living.isAlive() && entity.isPickable() && !entity.isSpectator(), reach * reach);
        if (touched != null && touched.getEntity() instanceof LivingEntity living)
            return new Sight(living, null, living.getBoundingBox().getCenter());
        return new Sight(null, block.getType() == HitResult.Type.BLOCK ? block : null, until);
    }

    /**
     * The ground under a point, a few blocks down at most, where a Ward lies.
     */
    private static Vec3 ground(ServerLevel level, Entity caster, Vec3 point)
    {
        var below = level.clip(new ClipContext(point.add(0, 0.5, 0), point.add(0, -6, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster));
        return below.getType() == HitResult.Type.MISS ? point : below.getLocation();
    }

    /**
     * Lets a rune go by its form.
     */
    public static void release(RuneAct act, Aim aim)
    {
        // A Still rune gathers where it will land before it acts
        if (RuneWaits.waits(act.cast()))
        {
            RuneWaits.hold(act, aim);
            return;
        }
        releaseNow(act, aim);
    }

    /** Lets the rune's form go at once. */
    static void releaseNow(RuneAct act, Aim aim)
    {
        var level = act.level();
        var cast = act.cast();
        switch (cast.form())
        {
            case TOUCH ->
            {
                if (aim.target() != null)
                    land(act, aim.target(), act.caster() != null ? act.caster() : aim.leaving(), aim.toward(), 0);
            }
            case BOLT ->
            {
                var heading = aim.toward();
                // Sent from the edge of what it leaves, so it doesn't strike that first
                var start = aim.leaving() == null ? aim.from() : aim.from().add(heading.scale(aim.leaving().getBbWidth() * 0.75 + 0.3));
                // A bolt let go against a wall, a pane or a door breaks on it rather than starting on its far side
                var origin = aim.leaving() == null && act.caster() != null ? act.caster().getEyePosition() : aim.from();
                var wall = level.clip(new ClipContext(origin, start, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()));
                if (wall.getType() == HitResult.Type.BLOCK)
                {
                    markFace(level, act.element(), wall);
                    return;
                }
                level.addFreshEntity(new RuneBolt(level, act, start, heading));
                level.playSound(null, start.x, start.y, start.z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.8F, 1.5F);
            }
            case BEAM -> beam(act, aim);
            case CHAIN ->
            {
                if (aim.target() != null)
                    chain(act, aim.from(), aim.target());
            }
            case BURST -> burst(act, aim.point());
            case GULLET -> gullet(act, aim.point());
            case WARD -> RuneWard.lay(act, aim.point(), false);
            default ->
            {
            }
        }
    }

    // Forms

    private static void beam(RuneAct act, Aim aim)
    {
        var level = act.level();
        var from = aim.from();
        var heading = aim.toward();
        var end = from.add(heading.scale(act.tempering().reach(RuneBalance.BEAM_RANGE)));
        // Void folds the line through walls, hitting what is behind them
        if (act.element() != Glyph.VOID)
        {
            // Let go from a staff's head, a wall between the caster's eye and the head stops it there, rather than the line starting beyond it
            if (act.caster() != null && aim.leaving() == act.caster())
            {
                var wall = level.clip(new ClipContext(act.caster().getEyePosition(), from, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, act.caster()));
                if (wall.getType() == HitResult.Type.BLOCK)
                {
                    markFace(level, act.element(), wall);
                    return;
                }
            }
            var block = level.clip(new ClipContext(from, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, aim.leaving() != null ? aim.leaving() : act.caster()));
            if (block.getType() != HitResult.Type.MISS)
            {
                end = block.getLocation();
                markFace(level, act.element(), block);
            }
        }
        // An opposed ward on the line stops the beam there and is quenched with it
        var quench = RuneWard.firstOpposedOn(level, from, end, act.element());
        // Cut short where the line enters the field, so it keeps its course rather than bending to the field's middle
        if (quench != null)
            end = quench.at();

        var line = end.subtract(from);
        double length = line.length();
        var direction = length < 1.0E-6 ? heading : line.scale(1 / length);
        var box = new AABB(from, end).inflate(RuneBalance.BEAM_WIDTH + 1);
        var struck = new ArrayList<LivingEntity>();
        for (var living : level.getEntitiesOfClass(LivingEntity.class, box, act::reaches))
        {
            if (living == act.caster() || living == aim.leaving() && aim.target() != living)
                continue;
            // Only Void's line reaches through walls; any other strikes only what it has a clear line to, its width never reaching round a wall
            if (crosses(living.getBoundingBox(), RuneBalance.BEAM_WIDTH, from, end) && (act.element() == Glyph.VOID || inSight(level, from, living.getBoundingBox())))
                struck.add(living);
        }
        drawLine(level, act.element(), from, end);
        level.playSound(null, from.x, from.y, from.z, SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.6F, 1.8F);
        if (quench != null)
            quench.ward().quench();
        // An Offering Beam stays as a tether, giving for as long as it holds, but only on those it landed on, not those it was quenched on
        for (var living : struck)
            if (land(act, living, act.caster() != null ? act.caster() : aim.leaving(), direction, 0) && act.element() == Glyph.OFFERING && living.isAlive())
                RuneTethers.bind(act, living, from, act.tempering().reach(RuneBalance.BEAM_RANGE));
    }

    private static void chain(RuneAct act, Vec3 from, LivingEntity first)
    {
        var level = act.level();
        var leap = act.tempering().reach(RuneBalance.CHAIN_LEAP);
        int links = Math.max(1, Math.round(RuneBalance.CHAIN_LINKS * act.tempering().range()));
        var byId = new HashMap<Integer, LivingEntity>();
        byId.put(first.getId(), first);
        var candidates = new ArrayList<ArcChain.Point>();
        for (var living : level.getEntitiesOfClass(LivingEntity.class, first.getBoundingBox().inflate(leap * links), act::leapsTo))
        {
            if (living == first)
                continue;
            byId.put(living.getId(), living);
            candidates.add(point(living));
        }
        var run = ArcChain.run(point(first), candidates, links, leap, (a, b) -> clear(level, byId.get(a.id()), byId.get(b.id())));
        var struck = new ArrayList<LivingEntity>();
        for (var point : run)
            struck.add(byId.get(point.id()));

        var last = from;
        for (var living : struck)
        {
            var at = living.getBoundingBox().getCenter();
            drawLine(level, act.element(), last, at);
            last = at;
        }
        level.playSound(null, first.getX(), first.getY(), first.getZ(), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 0.8F, 1.6F);

        switch (act.element())
        {
            case SUFFERING ->
            {
                // Scoured, it only cleanses each link, as every other form does
                if (!act.tempering().harms())
                {
                    for (var living : struck)
                        land(act, living, direct(act, living), living.position().subtract(from), 0);
                    return;
                }
                // Only the links the rune reaches are stitched, and the one it lands on last, so a link holding three keeps it when four are struck and
                // the harm done to it runs out to the rest
                var stitched = struck.stream().filter(living -> act.reaches(living) && !quenched(act, living)).toList();
                if (stitched.isEmpty())
                    return;
                if (act.caster() instanceof ServerPlayer player)
                    for (int i = stitched.size() - 1; i >= 0; i--)
                        EclipseLinks.struck(player, stitched.get(i));
                var target = stitched.getFirst();
                land(act, target, direct(act, target), target.position().subtract(from), 0);
            }
            case VOID ->
            {
                // Scoured, it only cleanses each link, as every other form does
                if (!act.tempering().harms())
                {
                    for (var living : struck)
                        land(act, living, direct(act, living), living.position().subtract(from), 0);
                    return;
                }
                // Folded toward each other, meeting where they stood in the middle
                var middle = Vec3.ZERO;
                for (var living : struck)
                    middle = middle.add(living.getBoundingBox().getCenter());
                middle = middle.scale(1D / struck.size());
                for (var living : struck)
                {
                    if (!act.reaches(living) || quenched(act, living))
                        continue;
                    act.pull(living, middle, RuneBalance.VOID_PULL);
                    markCreature(level, act.element(), living);
                }
            }
            default ->
            {
                for (int i = 0; i < struck.size(); i++)
                {
                    var living = struck.get(i);
                    land(act, living, direct(act, living), living.position().subtract(from), i);
                }
            }
        }
    }

    private static void burst(RuneAct act, Vec3 center)
    {
        var level = act.level();
        if (RuneWard.quenchAt(level, center, act.element()))
            return;
        if (act.element() == Glyph.VOID)
        {
            RuneWard.lay(act, center, true);
            return;
        }
        double radius = act.tempering().reach(RuneBalance.BURST_RADIUS);
        drawRing(level, act.element(), center, radius);
        level.playSound(null, center.x, center.y, center.z, act.element() == Glyph.FIERY ? SoundEvents.GENERIC_EXPLODE.value() : SoundEvents.AMETHYST_BLOCK_BREAK,
                SoundSource.PLAYERS, act.element() == Glyph.FIERY ? 1.2F : 1.6F, 1.3F);
        if (act.element() == Glyph.FIERY && act.tempering().harms())
            level.sendParticles(ParticleTypes.FLAME, center.x, center.y, center.z, 24, radius / 3, 0.3, radius / 3, 0.05);
        for (var living : level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(center, radius * 2, radius * 2, radius * 2), act::reaches))
        {
            if (Math.sqrt(living.getBoundingBox().distanceToSqr(center)) > radius)
                continue;
            if (!quenched(act, living))
                landSpread(act, living, center, false);
        }
    }

    /**
     * A throat opens at the point: its element lands on everything around it as a Burst's would, and all of it is dragged inward. Void opens its hole there
     * as from a Burst.
     */
    private static void gullet(RuneAct act, Vec3 center)
    {
        var level = act.level();
        if (RuneWard.quenchAt(level, center, act.element()))
            return;
        if (act.element() == Glyph.VOID)
        {
            RuneWard.lay(act, center, true);
            return;
        }
        double radius = act.tempering().reach(RuneBalance.GULLET_RADIUS);
        drawRing(level, act.element(), center, radius);
        drawRing(level, act.element(), center, radius * 0.5);
        level.playSound(null, center.x, center.y, center.z, SoundEvents.EVOKER_FANGS_ATTACK, SoundSource.PLAYERS, 1.2F, 0.6F);
        for (var living : level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(center, radius * 2, radius * 2, radius * 2), act::reaches))
        {
            // A creature whose opposite quenches the rune is neither dragged nor touched
            if (Math.sqrt(living.getBoundingBox().distanceToSqr(center)) > radius || quenched(act, living))
                continue;
            landSpread(act, living, center, true);
            // What it gives to is not dragged. Dragged after the blow, so the blow's knockback can't carry it back out, nor can what it was already moving
            if (act.tempering().harms() && !act.cast().gives())
                act.pull(living, center, RuneBalance.GULLET_PULL, true);
        }
    }

    // What each element does

    /**
     * What a rune reaching one creature does to it: a Touch, a Bolt, a link of a Chain or a creature on a Beam's line.
     *
     * @param direct  what struck it: the bolt, or the caster for the rest
     * @param heading which way it was going when it struck
     * @param link    how many links of a Chain came before it
     * @return whether it landed, false when it was spared or quenched
     */
    public static boolean land(RuneAct act, LivingEntity target, @Nullable Entity direct, Vec3 heading, int link)
    {
        var level = act.level();
        // A Clear rune spares its user and their allies, and a Clear Offering gives only to them, whatever form brought it
        if (!act.reaches(target) || quenched(act, target))
            return false;
        if (direct == null)
            direct = target;
        var form = act.cast().form();
        if (!act.tempering().harms())
        {
            act.cleanse(target);
            if (act.element() == Glyph.OFFERING)
                give(act, target, form);
            markCreature(level, act.element(), target);
            return true;
        }
        switch (act.element())
        {
            case FIERY ->
            {
                if (form == Glyph.BOLT)
                {
                    // Pushed before the hurt, which sends the new motion to a player struck; what the bolt fails to hurt, it neither throws back nor sets
                    // alight
                    var motion = target.getDeltaMovement();
                    act.push(target, heading, RuneBalance.FIERY_BOLT_KNOCKBACK);
                    if (!act.lands(target, direct, RuneBalance.FIERY_BOLT_DAMAGE))
                    {
                        target.setDeltaMovement(motion);
                        break;
                    }
                }
                else if (form != Glyph.TOUCH)
                    act.hurt(target, direct, RuneBalance.FIERY_LINE_DAMAGE);
                act.ignite(target, RuneBalance.FIERY_BURN_SECONDS);
            }
            case STILLNESS ->
            {
                switch (form)
                {
                    case BOLT -> act.hold(target, RuneContent.PINNED, RuneBalance.PINNED_TICKS);
                    case BEAM -> act.afflict(target, new MobEffectInstance(MobEffects.SLOWNESS, act.colour().holdTicks(act.tempering().ticks(RuneBalance.STILLNESS_SLOW_TICKS)), 2));
                    case CHAIN -> act.hold(target, RuneContent.STILLED, Math.round(RuneBalance.STILLED_TICKS * (float) Math.pow(RuneBalance.STILLNESS_CHAIN_FADE, link)));
                    default -> act.hold(target, RuneContent.STILLED, RuneBalance.STILLED_TICKS);
                }
            }
            case SUFFERING ->
            {
                switch (form)
                {
                    case TOUCH -> act.afflict(target, new MobEffectInstance(RuneContent.BLEEDING, act.tempering().ticks(RuneBalance.BLEED_TICKS), 0));
                    case BOLT -> act.feed(act.hurt(target, direct, RuneBalance.SUFFERING_DAMAGE) * RuneBalance.SUFFERING_FEED);
                    case BEAM -> act.pourBack(Math.round(act.hurt(target, direct, RuneBalance.SUFFERING_LINE_DAMAGE) * RuneBalance.SUFFERING_DRAIN));
                    default -> act.hurt(target, direct, RuneBalance.SUFFERING_LINE_DAMAGE);
                }
            }
            case CONTRAVOID ->
            {
                if (form == Glyph.TOUCH)
                    act.strip(target);
                else
                    act.afflict(target, new MobEffectInstance(VoidHeartEffects.RADIANT, act.tempering().ticks(RuneBalance.RADIANT_TICKS), 0));
            }
            case VOID ->
            {
                if (form == Glyph.BOLT)
                    foldAround(act, target.getBoundingBox().getCenter(), target);
                else
                    act.fold(target, form == Glyph.BEAM ? RuneBalance.FOLD_LINE_TICKS : RuneBalance.FOLD_TICKS);
            }
            case OFFERING -> give(act, target, form);
            case HUNGER -> devour(act, target, direct, switch (form)
            {
                case TOUCH -> RuneBalance.HUNGER_DAMAGE;
                case BOLT -> RuneBalance.HUNGER_BOLT_DAMAGE;
                default -> RuneBalance.HUNGER_LINE_DAMAGE;
            });
            default ->
            {
            }
        }
        markCreature(level, act.element(), target);
        return true;
    }

    /**
     * Hunger eats at the creature and keeps what it takes: its user's flesh knits from the harm done, and a player it reaches is left starving.
     */
    private static void devour(RuneAct act, LivingEntity target, Entity direct, float base)
    {
        act.devoured(act.hurt(target, direct, base));
        if (target instanceof Player)
            act.afflict(target, new MobEffectInstance(MobEffects.HUNGER, act.tempering().ticks(RuneBalance.HUNGER_STARVE_TICKS), 1));
    }

    private static void give(RuneAct act, LivingEntity target, Glyph form)
    {
        switch (form)
        {
            case TOUCH -> act.heal(target, RuneBalance.OFFERING_HEAL);
            case BOLT ->
            {
                act.heal(target, RuneBalance.OFFERING_HEAL);
                act.bless(target, new MobEffectInstance(MobEffects.ABSORPTION, act.tempering().ticks(RuneBalance.OFFERING_SHIELD_TICKS), 0));
            }
            case BURST ->
            {
                act.bless(target, new MobEffectInstance(MobEffects.SPEED, act.tempering().ticks(RuneBalance.QUICKEN_TICKS), 0));
                act.bless(target, new MobEffectInstance(MobEffects.HASTE, act.tempering().ticks(RuneBalance.QUICKEN_TICKS), 0));
            }
            case WARD -> act.bless(target, new MobEffectInstance(MobEffects.REGENERATION, act.tempering().ticks(RuneBalance.SHRINE_TICKS), 0));
            // A Beam binds a tether instead, fed pulse by pulse (see beam)
            case BEAM ->
            {
            }
            default -> act.heal(target, RuneBalance.OFFERING_LINE_HEAL);
        }
    }

    /**
     * What a Burst does to a creature around its point, once it is sure the rune isn't quenched there.
     *
     * @param throat whether a Gullet drew it in, which its fire doesn't then blow back out
     */
    private static void landSpread(RuneAct act, LivingEntity target, Vec3 center, boolean throat)
    {
        var level = act.level();
        if (!act.tempering().harms())
        {
            act.cleanse(target);
            if (act.element() == Glyph.OFFERING)
                give(act, target, Glyph.BURST);
            markCreature(level, act.element(), target);
            return;
        }
        var direct = direct(act, target);
        switch (act.element())
        {
            case FIERY ->
            {
                if (!throat)
                    act.push(target, target.position().subtract(center), RuneBalance.FIERY_BURST_PUSH);
                act.hurt(target, direct, RuneBalance.FIERY_BURST_DAMAGE);
                act.ignite(target, RuneBalance.FIERY_BURN_SECONDS);
            }
            // Stasis on all around, as the apparatus's core holds
            case STILLNESS -> act.hold(target, RuneContent.PINNED, RuneBalance.PINNED_TICKS);
            case SUFFERING ->
            {
                act.afflict(target, new MobEffectInstance(RuneContent.BLEEDING, act.tempering().ticks(RuneBalance.BLEED_TICKS), 0));
                act.pourBack(RuneBalance.SUFFERING_BURST_FEED);
            }
            case CONTRAVOID ->
            {
                act.strip(target);
                act.afflict(target, new MobEffectInstance(VoidHeartEffects.RADIANT, act.tempering().ticks(RuneBalance.RADIANT_TICKS), 0));
            }
            case OFFERING -> give(act, target, Glyph.BURST);
            case HUNGER -> devour(act, target, direct, RuneBalance.HUNGER_SPREAD_DAMAGE);
            default ->
            {
            }
        }
        markCreature(level, act.element(), target);
    }

    /**
     * What a Ward does each pulse to a creature inside it.
     */
    static void pulse(RuneAct act, LivingEntity target, Entity ward)
    {
        if (!act.tempering().harms())
        {
            act.cleanse(target);
            if (act.element() == Glyph.OFFERING)
                give(act, target, Glyph.WARD);
            return;
        }
        switch (act.element())
        {
            // Ground of embers
            case FIERY -> act.ignite(target, RuneBalance.EMBER_SECONDS);
            // Still air
            case STILLNESS -> act.afflict(target, new MobEffectInstance(MobEffects.SLOWNESS, act.tempering().ticks(RuneBalance.STILL_AIR_TICKS), 1));
            // No effect holds inside, and void creatures burn
            case CONTRAVOID ->
            {
                act.strip(target);
                if (RuneAct.voidCreature(target))
                    act.afflict(target, new MobEffectInstance(VoidHeartEffects.RADIANT, RuneBalance.WARD_PULSE + 10, 0));
            }
            // A shrine: those inside slowly mend
            case OFFERING -> give(act, target, Glyph.WARD);
            // A pit of teeth
            case HUNGER -> devour(act, target, ward, RuneBalance.HUNGER_PIT_DAMAGE);
            default ->
            {
            }
        }
    }

    /**
     * A Void Bolt lands: whatever stands around where it struck is pulled toward it.
     */
    static void foldAround(RuneAct act, Vec3 point, @Nullable LivingEntity struck)
    {
        var level = act.level();
        if (RuneWard.quenchAt(level, point, act.element()))
            return;
        double radius = act.tempering().reach(RuneBalance.VOID_PULL_RADIUS);
        for (var living : level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(point, radius * 2, radius * 2, radius * 2),
                living -> living != act.caster() && act.reaches(living)))
        {
            if (living == struck || living.getBoundingBox().getCenter().distanceTo(point) > radius)
                continue;
            if (act.tempering().harms())
                act.pull(living, point, RuneBalance.VOID_PULL);
        }
        drawRing(level, act.element(), point, radius * 0.5);
        level.playSound(null, point.x, point.y, point.z, SoundEvents.PORTAL_TRAVEL, SoundSource.PLAYERS, 0.15F, 1.8F);
    }

    // Quenching

    /**
     * Whether the creature carries what this rune's opposite left on it: fire against Stillness, a hold against Fiery, an open wound against Offering, a gift
     * against Suffering, a fold against Contravoid, radiance against Void. When it does, the two quench each other: what was left is taken away and this rune
     * does nothing more.
     */
    static boolean quenched(RuneAct act, LivingEntity target)
    {
        var level = act.level();
        if (RuneWard.quenchAt(level, target.position(), act.element()))
            return true;
        var opposed = RuneEffects.opposed(act.element());
        if (opposed == null)
            return false;
        boolean met = switch (opposed)
        {
            case FIERY ->
            {
                boolean burning = target.getRemainingFireTicks() > 0;
                target.clearFire();
                yield burning;
            }
            case STILLNESS -> target.removeEffect(RuneContent.STILLED) | target.removeEffect(RuneContent.PINNED);
            case SUFFERING -> target.removeEffect(RuneContent.BLEEDING);
            case OFFERING -> target.removeEffect(MobEffects.REGENERATION) | target.removeEffect(MobEffects.ABSORPTION);
            case CONTRAVOID -> target.removeEffect(VoidHeartEffects.RADIANT);
            case VOID -> target.removeEffect(RuneContent.FOLDED);
            default -> false;
        };
        if (met)
            puff(level, target.getBoundingBox().getCenter());
        return met;
    }

    static void puff(ServerLevel level, Vec3 at)
    {
        level.sendParticles(ParticleTypes.SMOKE, at.x, at.y, at.z, 12, 0.25, 0.25, 0.25, 0.02);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.6F, 1.4F);
    }

    // Helpers

    private static Entity direct(RuneAct act, Entity fallback)
    {
        return act.caster() != null ? act.caster() : fallback;
    }

    static ArcChain.Point point(LivingEntity living)
    {
        var middle = living.getBoundingBox().getCenter();
        return new ArcChain.Point(living.getId(), middle.x, middle.y, middle.z);
    }

    static boolean clear(ServerLevel level, LivingEntity from, LivingEntity to)
    {
        var hit = level.clip(new ClipContext(from.getBoundingBox().getCenter(), to.getBoundingBox().getCenter(), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, from));
        return hit.getType() == HitResult.Type.MISS;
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
            case HUNGER -> 0xB23A48;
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

    /**
     * Whether a beam as wide as {@code width} from {@code from} to {@code end} crosses the box. Its width reaches out across the line only, never on past its
     * end, so what stands just behind the wall that stopped it is spared, even close enough for that width to reach back over where the beam began.
     */
    static boolean crosses(AABB box, double width, Vec3 from, Vec3 end)
    {
        var wide = box.inflate(width);
        if (!wide.contains(from) && wide.clip(from, end).isEmpty())
            return false;
        var line = end.subtract(from);
        double length = line.length();
        // A beam stopped where it began reaches only what stands right there
        if (length < 1.0E-6)
            return box.contains(from);
        var direction = line.scale(1 / length);
        // How far along the line the box's nearest corner lies
        double nearest = (direction.x >= 0 ? box.minX : box.maxX) * direction.x + (direction.y >= 0 ? box.minY : box.maxY) * direction.y
                         + (direction.z >= 0 ? box.minZ : box.maxZ) * direction.z - from.dot(direction);
        return nearest <= length;
    }

    /**
     * Whether nothing solid stands between where a beam began and the nearest point of a creature's own box. A beam's width only widens what it reaches in the
     * open, so this keeps that width from reaching a creature behind the wall that stopped it, whatever the angle.
     */
    static boolean inSight(Level level, Vec3 from, AABB box)
    {
        if (box.contains(from))
            return true;
        var nearest = new Vec3(Mth.clamp(from.x, box.minX, box.maxX), Mth.clamp(from.y, box.minY, box.maxY), Mth.clamp(from.z, box.minZ, box.maxZ));
        var hit = level.clip(new ClipContext(from, nearest, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()));
        // A block met only where the line ends, at the creature's own face, stands behind it rather than between
        return hit.getType() == HitResult.Type.MISS || hit.getLocation().distanceToSqr(from) >= nearest.distanceToSqr(from) - 1.0E-4;
    }

    /**
     * Glyphs of the script lit along a line, burning out.
     */
    static void drawLine(ServerLevel level, Glyph element, Vec3 from, Vec3 to)
    {
        var line = to.subtract(from);
        int steps = Math.max(1, (int) Math.ceil(line.length() / LINE_STEP));
        var random = level.getRandom();
        for (int i = 0; i <= steps; i++)
        {
            var at = from.add(line.scale(i / (double) steps));
            var options = new RuneGlyphParticleOptions(random.nextInt(RuneScript.CHARACTERS), rgb(element), LINE_SIZE, LINE_LIFETIME,
                    RuneGlyphParticleOptions.FACING_CAMERA);
            level.sendParticles(options, at.x, at.y, at.z, 1, 0, 0, 0, 0);
        }
    }

    /**
     * Glyphs of the script lit flat in a ring around a point, burning out.
     */
    static void drawRing(ServerLevel level, Glyph element, Vec3 center, double radius)
    {
        int count = Math.max(8, (int) Math.round(radius * 2 * Math.PI / LINE_STEP));
        var random = level.getRandom();
        for (int i = 0; i < count; i++)
        {
            double angle = i * 2 * Math.PI / count;
            var options = new RuneGlyphParticleOptions(random.nextInt(RuneScript.CHARACTERS), rgb(element), LINE_SIZE * 1.5F, LINE_LIFETIME * 2,
                    Direction.UP.ordinal());
            level.sendParticles(options, center.x + Math.cos(angle) * radius, center.y + 0.05, center.z + Math.sin(angle) * radius, 1, 0, 0, 0, 0);
        }
        var options = new RuneGlyphParticleOptions(character(element), rgb(element), MARK_SIZE * 2, MARK_LIFETIME * 2, Direction.UP.ordinal());
        level.sendParticles(options, center.x, center.y + 0.05, center.z, 1, 0, 0, 0, 0);
    }

    static BlockPos below(Vec3 point)
    {
        return BlockPos.containing(point.x, point.y - 0.01, point.z);
    }

    static List<LivingEntity> inside(ServerLevel level, Vec3 center, double radius, double height)
    {
        return level.getEntitiesOfClass(LivingEntity.class, new AABB(center.x - radius, center.y - 0.5, center.z - radius, center.x + radius, center.y + height,
                center.z + radius), living -> living.isAlive() && Math.hypot(living.getX() - center.x, living.getZ() - center.z) <= radius);
    }
}
