package net.voxelindustry.voidheart.common.content.abomination;

import static net.voxelindustry.voidheart.common.content.abomination.AbominationBalance.*;

/**
 * What a design makes of a body: its frame's numbers, raised by the blood, bent by the form, and tuned by its parts and stops.
 *
 * @param regen         share of its most health mended each second, before the ground it stands on
 * @param fireTaken     what fire harm is multiplied by
 * @param magicTaken    what magic harm is multiplied by
 * @param physicalTaken what blows and arrows are multiplied by
 * @param killMend      share of its most health mended for each kill
 * @param biteMend      share of the harm its blows do that it mends
 * @param chaseRange    how far from its maker it chases a foe
 * @param carrySlots    stacks a labourer carries on each trip
 * @param flySpeed      a ridden winged body's push through the air each tick, 0 without wings
 * @param swimSpeed     a ridden finned body's push through water each tick, 0 without fins
 * @param waterEfficiency how freely it moves through water unridden, from 0 to 1
 * @param stepHeight    how high a step it takes in its stride
 * @param spinesShare   share of a melee blow handed back to the striker
 * @param hearRange     how far it hears through walls, 0 without ears
 */
public record AbominationStats(double health, double damage, double speed, double armor, double scale, double followRange, double regen, double fireTaken,
                               double magicTaken, double physicalTaken, double killMend, double biteMend, double chaseRange, int carrySlots, double flySpeed,
                               double swimSpeed, double waterEfficiency, float stepHeight, double knockbackResist, double spinesShare, double hearRange)
{
    public static AbominationStats of(AbominationDesign design)
    {
        var size = design.size();
        double vigour = vigour(design.blood());

        double health = AbominationBalance.health(size) * vigour;
        double damage = AbominationBalance.damage(size) * vigour;
        // Richer blood quickens a little, never as much as it strengthens
        double speed = AbominationBalance.speed(size) * (1 + (vigour - 1) * 0.2);
        double armor = AbominationBalance.armor(size);
        double scale = 1;
        double followRange = FOLLOW_RANGE;
        double regen = 0;
        double fireTaken = 1;
        double magicTaken = 1;
        double physicalTaken = 1;
        double killMend = 0;
        double biteMend = 0;
        double chaseRange = CHASE_RANGE;
        double edge = 1;

        switch (design.form().kind())
        {
            case null ->
            {
                var numbers = design.form().behaviour().numbers();
                regen = numbers.regen();
                fireTaken = numbers.fireTaken();
                magicTaken = numbers.magicTaken();
                physicalTaken = numbers.physicalTaken();
                edge += numbers.damage() - 1;
                speed *= numbers.speed();
                armor += numbers.armor();
                health *= numbers.health();
            }
            case FLESH ->
            {
                regen = FLESH_REGEN;
                fireTaken = FLESH_FIRE_TAKEN;
                killMend = FLESH_KILL_MEND;
            }
            case EARTH ->
            {
                regen = EARTH_REGEN;
                magicTaken = EARTH_MAGIC_TAKEN;
                physicalTaken = EARTH_PHYSICAL_TAKEN;
                edge += EARTH_DAMAGE - 1;
                speed *= EARTH_SPEED;
            }
            case METAL ->
            {
                physicalTaken = METAL_PHYSICAL_TAKEN;
                speed *= METAL_SPEED;
                armor += METAL_ARMOR;
                health *= METAL_HEALTH;
            }
            case WRAITH ->
            {
                regen = WRAITH_REGEN;
                edge += WRAITH_DAMAGE - 1;
            }
        }

        if (design.has(AbominationPart.LEGS))
            speed *= LEGS_SPEED;
        if (design.has(AbominationPart.CLAWS))
            edge += CLAWS_DAMAGE - 1;
        if (design.has(AbominationPart.MAW))
        {
            edge += MAW_DAMAGE - 1;
            if (design.form() == FrameForm.FLESH)
                biteMend = MAW_MEND;
        }
        // A Feeding Mouth drains whatever it bites to heal any body, the more the bigger it is
        if (design.has(AbominationPart.FEEDING_MOUTH))
            biteMend = Math.max(biteMend, FEEDING_MEND[design.size().ordinal()]);

        if (design.has(OrganStop.BULK))
        {
            health *= BULK_HEALTH;
            scale *= BULK_SCALE;
            speed *= BULK_SPEED;
        }
        if (design.has(OrganStop.HASTE))
        {
            speed *= HASTE_SPEED;
            health *= HASTE_HEALTH;
        }
        // Standing upright is paid for in health
        if (design.biped())
            health *= BIPED_HEALTH;
        if (design.has(OrganStop.FEROCITY))
        {
            edge += FEROCITY_DAMAGE - 1;
            chaseRange = FEROCITY_CHASE_RANGE;
        }
        if (design.has(OrganStop.VIGIL))
            followRange = VIGIL_FOLLOW_RANGE;
        if (design.has(AbominationPart.EYES))
            followRange += EYES_SIGHT;
        double hearRange = design.has(AbominationPart.EARS) ? design.has(OrganStop.VIGIL) ? VIGIL_EARS_RANGE : EARS_RANGE : 0;
        double knockbackResist = 0;
        if (design.has(AbominationPart.CARAPACE))
        {
            armor += carapaceArmor(size);
            knockbackResist = CARAPACE_KNOCKBACK;
            speed *= CARAPACE_SPEED;
        }
        double spinesShare = design.has(AbominationPart.SPINES) ? SPINES_SHARE : 0;
        damage *= edge;

        int carrySlots = design.has(AbominationPart.POUCH) ? AbominationBalance.pouchSlots(size) : AbominationBalance.BARE_SLOTS;
        double flySpeed = design.has(AbominationPart.WINGS) ? speed * WINGS_FLY_SHARE : 0;
        double swimSpeed = design.has(AbominationPart.FINS) ? speed * FINS_SWIM_SHARE : 0;
        double waterEfficiency = design.has(AbominationPart.FINS) ? FINS_WATER_EFFICIENCY : 0;
        var stats = new AbominationStats(health, damage, speed, armor, scale, followRange, regen, fireTaken, magicTaken, physicalTaken, killMend, biteMend,
                chaseRange, carrySlots, flySpeed, swimSpeed, waterEfficiency, AbominationBalance.stepHeight(size), knockbackResist, spinesShare, hearRange);
        // An addon's parts tune what the rest set, each in turn
        for (var part : design.parts())
            if (part.behaviour() != null)
                stats = part.behaviour().stats(design, stats);
        return stats;
    }

    /**
     * The same body with its health, blows and speed multiplied and armor and knockback resistance added to, as an addon's part tunes it. Winged and finned
     * bodies keep their push through the air and water in step with their speed.
     */
    public AbominationStats tuned(double healthFactor, double damageFactor, double speedFactor, double armorAdded, double knockbackAdded)
    {
        return new AbominationStats(health * healthFactor, damage * damageFactor, speed * speedFactor, armor + armorAdded, scale, followRange, regen, fireTaken,
                magicTaken, physicalTaken, killMend, biteMend, chaseRange, carrySlots, flySpeed * speedFactor, swimSpeed * speedFactor, waterEfficiency,
                stepHeight, Math.min(1, knockbackResist + knockbackAdded), spinesShare, hearRange);
    }

    /**
     * Health mended per second where it stands.
     *
     * @param grounded whether an Earth body stands on stone or soil
     */
    public double regenPerSecond(FrameForm form, boolean grounded)
    {
        double perSecond = regen * health;
        if (form == FrameForm.EARTH)
            perSecond *= grounded ? EARTH_GROUND_FACTOR : EARTH_UNGROUNDED;
        return perSecond;
    }
}
