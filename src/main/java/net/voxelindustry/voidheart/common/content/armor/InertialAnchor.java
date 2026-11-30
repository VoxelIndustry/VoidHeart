package net.voxelindustry.voidheart.common.content.armor;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The inertial anchor at work: knockback, kicks, pulls and blasts leave the frame where it stands, each one held paid for from its charge, while its wearer
 * moves as they please. It goes with exoskeleton power when the frame runs low. Every push that would move the wearer asks here first, on both sides, since
 * a blast's push reaches the wearer's own client too; only the server pays.
 * <p>
 * When it last held is kept on the wearer and synced to every client, which shows the blow soaked as a ripple at the frame's feet.
 */
public final class InertialAnchor
{
    public static final AttachmentType<Long> HELD_AT = AttachmentRegistry.create(Identifier.fromNamespaceAndPath(MODID, "armor_anchor_held"),
            builder -> builder.syncWith(ByteBufCodecs.VAR_LONG, AttachmentSyncPredicate.all()));

    private InertialAnchor()
    {
    }

    /** Loads the class, so its attachment is registered with the rest at startup. */
    public static void register()
    {
    }

    /** Whether the frame on this player holds against pushes right now: closed around them, with the anchor fitted and not cut. */
    public static boolean anchored(Player player)
    {
        var worn = ArmorWear.worn(player);
        return worn != null && worn.phase() == WornArmor.Phase.WORN && ArmorWear.load(player).anchor();
    }

    /**
     * Whether a push on this entity is held. On the server the anchor pays for it, once a tick however many pushes come together, such as a kick's
     * knockback and its lift; on a client it only says whether it would.
     */
    public static boolean holds(Entity entity)
    {
        if (!(entity instanceof Player player))
            return false;
        if (!(player instanceof ServerPlayer server))
            return anchored(player);

        // A push later in a tick already paid for is held, even if that payment took the charge under the anchor's cutoff
        var worn = ArmorWear.worn(server);
        if (worn == null || worn.phase() != WornArmor.Phase.WORN)
            return false;
        long now = server.level().getGameTime();
        var last = server.getAttached(HELD_AT);
        if (last != null && last == now)
            return true;
        if (!ArmorWear.load(server).anchor())
            return false;
        ArmorWear.draw(server, ArmorBalance.ANCHOR_HOLD_DRAIN);
        server.setAttached(HELD_AT, now);
        server.level().playSound(null, server.getX(), server.getY(), server.getZ(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.35F, 0.5F);
        return true;
    }
}
