package net.voxelindustry.voidheart.api.glebe;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.ApiStatus;

/**
 * One touch of a strain's temper on a creature. Creatures the strain may not harm, such as a player where PvP is off, never reach it, nor players in
 * creative or spectator.
 *
 * @param level    where it happens
 * @param creature whom it touches
 * @param ally     whether they are the planter's side: the planter, their covenant, and the pets and creatures of either. VoidHeart's harsh tempers
 *                 spare them, and its kind one serves them alone
 * @param ripe     whether the cell is ripe, whose touch should do more than one only grown. Spores and a graft's blow
 *                 come as a grown one's
 * @param boss     whether it is one of the creatures that shrug off most of what the Glebe does
 * @param strength how strong the touch is: 1, or more for a great plant's strike
 * @param source   what touched them
 */
@ApiStatus.Experimental
public record TemperContact(ServerLevel level, LivingEntity creature, boolean ally, boolean ripe, boolean boss, float strength, Source source)
{
    /** What brings a temper to a creature. */
    @ApiStatus.Experimental
    public enum Source
    {
        /** It stands in a cell, called every tick and once for each cell it touches: lay effects that renew, and keep your own pace for harm. */
        CELL,
        /** A ripe Spores cell, or a graft's, puffed over it. */
        SPORES,
        /** An Armed strain's head struck it; never an ally. */
        STRIKE,
        /** A creature with the strain grafted on its back struck it. */
        GRAFT
    }
}
