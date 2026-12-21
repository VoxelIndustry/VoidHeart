package net.voxelindustry.voidheart.common.content.trawler.visitation;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Who the dark's head has seated: the seated player carries the seat, synced to every client so all draw its column of dark and the player's own client
 * stops moving them. A seat counts only while its head still stands in the level and its time hasn't run, so one left by a head gone from the world holds
 * nothing. Seated, a player acts on nothing. It isn't saved.
 */
public final class UsherSeats
{
    /** A seat taken at a game time for so many ticks, from the head with that entity id. */
    public record Seat(int usher, long from, int ticks)
    {
        public static final StreamCodec<io.netty.buffer.ByteBuf, Seat> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Seat::usher,
                ByteBufCodecs.VAR_LONG, Seat::from,
                ByteBufCodecs.VAR_INT, Seat::ticks,
                Seat::new);
    }

    public static final AttachmentType<Seat> SEAT = AttachmentRegistry.create(Identifier.fromNamespaceAndPath(MODID, "usher_seat"),
            builder -> builder.syncWith(Seat.STREAM_CODEC, AttachmentSyncPredicate.all()));

    private UsherSeats()
    {
    }

    public static void register()
    {
        ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, origin, destination) -> player.removeAttached(SEAT));
        UseItemCallback.EVENT.register((player, level, hand) -> isSeated(player) ? InteractionResult.FAIL : InteractionResult.PASS);
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> isSeated(player) ? InteractionResult.FAIL : InteractionResult.PASS);
        UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> isSeated(player) ? InteractionResult.FAIL : InteractionResult.PASS);
        AttackBlockCallback.EVENT.register((player, level, hand, pos, direction) -> isSeated(player) ? InteractionResult.FAIL : InteractionResult.PASS);
        AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> isSeated(player) ? InteractionResult.FAIL : InteractionResult.PASS);
    }

    /** @return its seat while it holds, or null */
    public static @Nullable Seat seatOf(Entity entity)
    {
        var seat = entity.getAttached(SEAT);
        if (seat == null || !UsherSeating.holds(seat.from(), seat.ticks(), entity.level().getGameTime()))
            return null;
        return entity.level().getEntity(seat.usher()) instanceof Usher usher && usher.isAlive() ? seat : null;
    }

    public static boolean isSeated(Entity entity)
    {
        return entity instanceof Player && seatOf(entity) != null;
    }

    /** Whether that head seated it, its seat holding or not. */
    static boolean seatedBy(Entity entity, Usher usher)
    {
        var seat = entity.getAttached(SEAT);
        return seat != null && seat.usher() == usher.getId();
    }

    static void seat(Player player, Usher usher, int ticks)
    {
        player.setAttached(SEAT, new Seat(usher.getId(), player.level().getGameTime(), ticks));
        player.stopUsingItem();
    }

    /** Lets it up, unless another head has since seated it. */
    static void release(Player player, Usher usher)
    {
        if (seatedBy(player, usher))
            player.removeAttached(SEAT);
    }
}
