package net.voxelindustry.voidheart.common.content.mob;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Who a Diver holds: the held creature carries the Diver's id, synced to it alone, since a player's own client moves them and must stop doing so. A hold
 * counts only while that Diver still stands and holds it, so one left behind by a Diver gone from the world holds nothing. It isn't saved.
 */
public final class DiverHold
{
    public static final AttachmentType<Integer> HOLD = AttachmentRegistry.create(Identifier.fromNamespaceAndPath(MODID, "diver_hold"),
            builder -> builder.syncWith(ByteBufCodecs.VAR_INT.cast(), AttachmentSyncPredicate.targetOnly()));

    private DiverHold()
    {
    }

    public static void register()
    {
        ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, origin, destination) -> player.removeAttached(HOLD));
        ServerEntityLevelChangeEvents.AFTER_ENTITY_CHANGE_LEVEL.register((original, copy, origin, destination) -> copy.removeAttached(HOLD));
    }

    public static boolean isHeld(Entity entity)
    {
        var diver = entity.getAttached(HOLD);
        return diver != null && entity.level().getEntity(diver) instanceof Diver holder && holder.isAlive() && holder.heldId() == entity.getId();
    }

    /** Whether another Diver holds it now, which leaves it to that one: a creature is held by one at a time. */
    static boolean heldByAnother(Entity entity, Diver diver)
    {
        var holder = entity.getAttached(HOLD);
        return holder != null && holder != diver.getId() && isHeld(entity);
    }

    static void hold(LivingEntity creature, Diver diver)
    {
        creature.setAttached(HOLD, diver.getId());
        if (creature instanceof Mob mob)
            mob.getNavigation().stop();
    }

    /** Lets it go, unless it has since come into another Diver's hold. */
    static void release(LivingEntity creature, Diver diver)
    {
        var holder = creature.getAttached(HOLD);
        if (holder != null && holder == diver.getId())
            creature.removeAttached(HOLD);
    }
}
