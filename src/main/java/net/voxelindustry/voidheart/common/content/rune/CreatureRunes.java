package net.voxelindustry.voidheart.common.content.rune;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;
import java.util.List;
import java.util.function.BooleanSupplier;

/**
 * Runes a creature lets go in answer to a blow, a drop below the brink or a hard landing, judging allies and foes as whoever it stands for would: a Graven
 * Hide's marks and a tamed creature's armor. They answer as a player's armor and marks do, from the creature instead.
 */
public final class CreatureRunes
{
    private CreatureRunes()
    {
    }

    /**
     * Lets the rune answer as its trigger asks: Wound a blow from anyone but an ally, Brink a drop below the brink, Fall a landing from high enough.
     *
     * @param attacker who dealt the blow, or null for a fall or a hurt from no creature
     * @param landing  whether this is a landing from high enough, which Fall answers and Wound never does
     * @param price    takes the answer's price, only once it is sure to answer
     * @return the ticks it rests now that it answered, or 0 when it didn't
     */
    public static int answer(ServerLevel level, LivingEntity creature, RuneAct act, Rune rune, @Nullable LivingEntity attacker, boolean landing, boolean brink,
                             BooleanSupplier price)
    {
        var trigger = rune.single(GlyphRole.TRIGGER).orElse(null);
        if (trigger == null)
            return 0;
        var center = creature.getBoundingBox().getCenter();
        boolean answered = switch (trigger.kind())
        {
            case WOUND -> !landing && attacker != null && !act.allied(attacker) && answerFoe(level, creature, act, attacker, price);
            case BRINK -> brink && answerFoe(level, creature, act,
                    attacker != null && !act.allied(attacker) ? attacker : nearestFoe(level, act, creature, center, RuneBalance.LEAP_REACH), price);
            case FALL -> landing && answerFall(level, creature, act, price);
            case null, default -> false;
        };
        if (!answered)
            return 0;
        return rune.has(Glyph.SEARING) ? Math.round(GearTriggers.rest(trigger) * RuneBalance.SEARING_REST) : GearTriggers.rest(trigger);
    }

    private static boolean answerFoe(ServerLevel level, LivingEntity creature, RuneAct act, @Nullable LivingEntity foe, BooleanSupplier price)
    {
        var cast = act.cast();
        var self = creature.getBoundingBox().getCenter();
        var target = cast.gives() ? offeringAlly(level, act, creature, self, creature.position()) : foe;
        if (target == null)
            return false;
        if (!cast.spreads())
        {
            double reach = cast.form().delivery() == FormDelivery.TOUCH && !cast.gives()
                           ? RuneBalance.TOUCH_REACH + creature.getBbWidth() / 2 + target.getBbWidth() / 2 : RuneBalance.BOLT_RANGE;
            if (target.distanceTo(creature) > reach)
                return false;
        }
        if (!price.getAsBoolean())
            return false;
        var heading = target.getBoundingBox().getCenter().subtract(self);
        release(act, new RuneCasting.Aim(self, creature, target, cast.form().delivery() == FormDelivery.WARD ? creature.position() : self, heading));
        return true;
    }

    private static boolean answerFall(ServerLevel level, LivingEntity creature, RuneAct act, BooleanSupplier price)
    {
        var cast = act.cast();
        var center = creature.position();
        var self = creature.getBoundingBox().getCenter();
        if (cast.form().delivery() == FormDelivery.TOUCH && !cast.gives())
        {
            var around = foes(level, act, creature, center, RuneBalance.FALL_RADIUS + creature.getBbWidth() / 2);
            if (around.isEmpty() || !price.getAsBoolean())
                return false;
            for (var foe : around)
                release(act, new RuneCasting.Aim(center, creature, foe, foe.position(), foe.position().subtract(center)));
            return true;
        }
        if (cast.spreads())
        {
            boolean anyone = cast.gives() ? offeringAlly(level, act, creature, self, center) != null
                             : nearestFoe(level, act, creature, center, RuneBalance.LEAP_REACH) != null;
            if (!anyone || !price.getAsBoolean())
                return false;
            release(act, new RuneCasting.Aim(self, creature, null, cast.form().delivery() == FormDelivery.WARD ? center : self, creature.getLookAngle()));
            return true;
        }
        var target = cast.gives() ? offeringAlly(level, act, creature, self, center) : nearestFoe(level, act, creature, center, RuneBalance.LEAP_REACH);
        if (target == null || !price.getAsBoolean())
            return false;
        release(act, new RuneCasting.Aim(self, creature, target, self, target.getBoundingBox().getCenter().subtract(self)));
        return true;
    }

    private static void release(RuneAct act, RuneCasting.Aim aim)
    {
        GearRunes.quietly(() -> RuneCasting.release(act, aim));
    }

    // Who it reaches --------------------------------------------------------------------------------------------------

    private static List<LivingEntity> foes(ServerLevel level, RuneAct act, LivingEntity creature, Vec3 center, double radius)
    {
        return level.getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(radius),
                entity -> entity != creature && act.foe(entity) && entity.getBoundingBox().getCenter().distanceToSqr(center) <= radius * radius);
    }

    private static @Nullable LivingEntity nearestFoe(ServerLevel level, RuneAct act, LivingEntity creature, Vec3 center, double radius)
    {
        return foes(level, act, creature, center, radius).stream()
                .min(Comparator.comparingDouble(entity -> entity.getBoundingBox().getCenter().distanceToSqr(center)))
                .orElse(null);
    }

    /** The ally most in need of what an Offering gives, never the creature itself: within a Ward's footprint for a Ward, else within reach. */
    private static @Nullable LivingEntity offeringAlly(ServerLevel level, RuneAct act, LivingEntity creature, Vec3 center, Vec3 wardAt)
    {
        double reach = GearRunes.offeringReach(level, act.cast());
        var around = act.cast().form().delivery() == FormDelivery.WARD
                     ? RuneCasting.inside(level, wardAt, reach, RuneWard.HEIGHT)
                     : level.getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(reach),
                             entity -> entity.getBoundingBox().getCenter().distanceToSqr(center) <= reach * reach);
        return around.stream()
                .filter(entity -> entity != creature && entity.isAlive() && !entity.isSpectator() && act.allied(entity))
                .min(Comparator.comparingDouble(entity -> entity.getHealth() / entity.getMaxHealth()))
                .orElse(null);
    }
}
