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
 */
public record AbominationStats(double health, double damage, double speed, double armor, double scale, double followRange, double regen, double fireTaken,
                               double magicTaken, double physicalTaken, double killMend, double biteMend, double chaseRange, int carrySlots)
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

        switch (design.form())
        {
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
                damage *= EARTH_DAMAGE;
                speed *= EARTH_SPEED;
            }
            case METAL ->
            {
                physicalTaken = METAL_PHYSICAL_TAKEN;
                speed *= METAL_SPEED;
                armor += METAL_ARMOR;
            }
        }

        if (design.has(AbominationPart.LEGS))
            speed *= LEGS_SPEED;
        if (design.has(AbominationPart.CLAWS))
            damage *= CLAWS_DAMAGE;
        if (design.has(AbominationPart.MAW))
        {
            damage *= MAW_DAMAGE;
            if (design.form() == FrameForm.FLESH)
                biteMend = MAW_MEND;
        }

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
        if (design.has(OrganStop.FEROCITY))
        {
            damage *= FEROCITY_DAMAGE;
            chaseRange = FEROCITY_CHASE_RANGE;
        }
        if (design.has(OrganStop.VIGIL))
            followRange = VIGIL_FOLLOW_RANGE;

        int carrySlots = design.has(AbominationPart.POUCH) ? AbominationBalance.pouchSlots(size) : AbominationBalance.BARE_SLOTS;
        return new AbominationStats(health, damage, speed, armor, scale, followRange, regen, fireTaken, magicTaken, physicalTaken, killMend, biteMend,
                chaseRange, carrySlots);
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
