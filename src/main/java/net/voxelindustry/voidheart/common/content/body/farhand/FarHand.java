package net.voxelindustry.voidheart.common.content.body.farhand;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BoatItem;
import net.minecraft.world.item.BottleItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PlaceOnWaterBlockItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.body.Body;
import net.voxelindustry.voidheart.common.content.body.BodyExtension;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A Far Hand at work: its bearer breaks, places and opens what they look at as far as {@link #REACH}, a hand of theirs coming out of a stain beside it. It
 * is the game's own reach lengthened, so whatever asks how far a player reaches allows it, and nothing but blocks is in it.
 */
public final class FarHand
{
    /** How far a hand goes, in blocks from its bearer's eyes, beside the half block a creative player has over others. */
    public static final double REACH = 16;
    private static final double VANILLA_REACH = 4.5;
    private static final int    RETOLD = 10;
    /** How much further than they reach a player may go from a screen of their own, as vanilla lets them. */
    private static final double KEPT_OPEN = 4;

    private static final Identifier REACH_ID = Identifier.fromNamespaceAndPath(MODID, "far_hand_reach");

    private static final AttachmentType<FarWork> WORK = AttachmentRegistry.create(Identifier.fromNamespaceAndPath(MODID, "far_hand_work"),
            builder -> builder.syncWith(FarWork.STREAM_CODEC, AttachmentSyncPredicate.allButTarget()));

    private FarHand()
    {
    }

    public static void register()
    {
        ServerTickEvents.END_SERVER_TICK.register(server ->
        {
            for (var player : server.getPlayerList().getPlayers())
                stretch(player);
        });
    }

    public static boolean reaches(Player player)
    {
        var body = Body.of(player);
        return body.bears(BodyExtension.FAR_HAND) && body.reaching();
    }

    public static void toggle(ServerPlayer player)
    {
        boolean now = !Body.of(player).reaching();
        Body.set(player, Body.of(player).reaching(now));
        player.sendOverlayMessage(Component.translatable(MODID + ".far_hand." + (now ? "on" : "off")));
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), now ? VoidHeartSounds.FAR_HAND_OUT : VoidHeartSounds.FAR_HAND_BACK,
                SoundSource.PLAYERS, 0.5F, 1);
    }

    public static void stretch(ServerPlayer player)
    {
        var reach = player.getAttribute(Attributes.BLOCK_INTERACTION_RANGE);
        if (reach == null)
            return;
        boolean far = reaches(player), has = reach.getModifier(REACH_ID) != null;
        if (far && !has)
            reach.addTransientModifier(new AttributeModifier(REACH_ID, REACH - VANILLA_REACH, AttributeModifier.Operation.ADD_VALUE));
        else if (!far && has)
            reach.removeModifier(REACH_ID);
    }

    /** Whether this block is past what the player's own arms would reach, so that a far hand is what works it. */
    public static boolean isFar(Player player, BlockPos at)
    {
        var reach = player.getAttribute(Attributes.BLOCK_INTERACTION_RANGE);
        var far = reach == null ? null : reach.getModifier(REACH_ID);
        if (far == null)
            return false;
        double own = reach.getValue() - far.amount();
        return new AABB(at).distanceToSqr(player.getEyePosition()) > own * own;
    }

    /** Whether a player is near enough to something they opened to go on with it: within so many blocks, or as far as their hands go. */
    public static boolean keeps(Player player, BlockPos at, double within)
    {
        return player.distanceToSqr(Vec3.atCenterOf(at)) <= within * within || reaches(player) && player.isWithinBlockInteractionRange(at, KEPT_OPEN);
    }

    /**
     * What a far hand is at once it has used something on a block: what was set down before that block's face, if anything was, or else the block itself.
     */
    public static FarWork used(Level level, BlockPos at, Direction face, InteractionHand hand)
    {
        var before = at.relative(face);
        boolean placed = !level.getBlockState(before).getCollisionShape(level, before).isEmpty();
        return new FarWork(placed ? before : at, face, hand == InteractionHand.OFF_HAND, level.getGameTime());
    }

    /** Whether using this on nothing in particular still does something to the block looked at, so that it takes a hand there. */
    public static boolean worksAtLook(ItemStack stack)
    {
        var item = stack.getItem();
        return item instanceof BucketItem || item instanceof BottleItem || item instanceof PlaceOnWaterBlockItem || item instanceof BoatItem;
    }

    public static void worked(ServerPlayer player, @Nullable FarWork work)
    {
        if (work == null || !isFar(player, work.at()))
            return;
        var last = player.getAttached(WORK);
        if (last == null || !last.sameAs(work) || work.when() - last.when() >= RETOLD || work.when() < last.when())
            player.setAttached(WORK, work);
    }

    public static @Nullable FarWork lastWork(Player player)
    {
        return player.getAttached(WORK);
    }
}
