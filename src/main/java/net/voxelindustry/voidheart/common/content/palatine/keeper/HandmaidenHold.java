package net.voxelindustry.voidheart.common.content.palatine.keeper;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.scorpion.KernacianScorpion;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Whom a Handmaiden's hands have closed on: the held creature carries its id, synced, since a player's own client moves them, or the scorpion they drive,
 * and is what draws them to the stone. A hold counts only while that Handmaiden stands and holds them, so none outlives it. It isn't saved.
 */
public final class HandmaidenHold
{
    public static final AttachmentType<Integer> HOLD = AttachmentRegistry.create(Identifier.fromNamespaceAndPath(MODID, "handmaiden_hold"),
            builder -> builder.syncWith(ByteBufCodecs.VAR_INT.cast(), AttachmentSyncPredicate.all()));

    private HandmaidenHold()
    {
    }

    public static void register()
    {
        ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, origin, destination) -> player.removeAttached(HOLD));
        ServerEntityLevelChangeEvents.AFTER_ENTITY_CHANGE_LEVEL.register((original, copy, origin, destination) -> copy.removeAttached(HOLD));
    }

    private static @Nullable Handmaiden holder(Entity entity)
    {
        var id = entity.getAttached(HOLD);
        return id != null && entity.level().getEntity(id) instanceof Handmaiden holder && holder.isAlive() && holder.heldId() == entity.getId() ? holder : null;
    }

    public static boolean isHeld(Entity entity)
    {
        return holder(entity) != null;
    }

    /** What its hands close on to have a player: themselves, or the scorpion they sit in, whose seats they can't be taken from. */
    static LivingEntity taken(Player player)
    {
        return player.getVehicle() instanceof KernacianScorpion scorpion ? scorpion : player;
    }

    static void hold(LivingEntity creature, Handmaiden handmaiden)
    {
        creature.stopRiding();
        creature.setAttached(HOLD, handmaiden.getId());
    }

    static void release(LivingEntity creature, Handmaiden handmaiden)
    {
        var holder = creature.getAttached(HOLD);
        if (holder != null && holder == handmaiden.getId())
            creature.removeAttached(HOLD);
    }

    /** Draws whoever is held toward the stone they are pressed to, in place of any way they would go themselves. */
    public static boolean drag(LivingEntity creature)
    {
        var holder = holder(creature);
        if (holder == null)
            return false;
        var way = holder.grip().subtract(creature.position());
        double far = way.length();
        creature.setDeltaMovement(Vec3.ZERO);
        creature.resetFallDistance();
        if (far > 0.01)
            creature.move(MoverType.SELF, way.scale(Math.min(HandmaidenBalance.DRAG, far) / far));
        return true;
    }
}
