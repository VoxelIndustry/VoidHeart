package net.voxelindustry.voidheart.common.content.body.shedskin;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.armor.ShoulderRide;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

import java.util.Set;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Stepping out of one's skin and back into it. Out of it a player is raw, in the gear they wore, and their {@link ShedSkin} stands in for them for as long
 * as {@link Shed} says. Going back puts them where it stands. Left standing too long, lost or torn apart, they grow another where they are.
 */
public final class Shedding
{
    private static final AttachmentType<Shed> SHED = AttachmentRegistry.create(Identifier.fromNamespaceAndPath(MODID, "shed_skin"),
            builder -> builder.syncWith(Shed.STREAM_CODEC, AttachmentSyncPredicate.all()));

    private static final int    SCRAPS = 10;
    /** What sends whoever steps out back through the split, in blocks a tick, and how far that takes them. */
    private static final double SLIPS = 0.45, CLEAR = 1, STEP_DOWN = 0.6;

    private Shedding()
    {
    }

    public static void register()
    {
        ServerTickEvents.END_SERVER_TICK.register(server -> server.getPlayerList().getPlayers().forEach(Shedding::tick));
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, dealt, blocked) ->
        {
            if (!(entity instanceof Mob mob) || !(source.getEntity() instanceof ServerPlayer player))
                return;
            var skin = standing(player);
            if (skin != null)
                skin.rouse(mob, player);
        });
    }

    /** Whether this player has no skin on, on either side. */
    public static boolean isOut(Player player)
    {
        var shed = player.getAttached(SHED);
        return shed != null && shed.out();
    }

    public static boolean isOutOf(Player player, ShedSkin skin)
    {
        var shed = player.getAttached(SHED);
        return shed != null && shed.skin() == skin.getId() && player.isAlive() && player.level() == skin.level();
    }

    /** Whether their skin is too new to come off. */
    public static boolean settles(Player player)
    {
        var shed = player.getAttached(SHED);
        return shed != null && shed.settles(player.level().getGameTime());
    }

    /** The skin this player has out, unless it is gone. */
    public static @Nullable ShedSkin standing(Player player)
    {
        var shed = player.getAttached(SHED);
        return shed != null && shed.out() && player.level().getEntity(shed.skin()) instanceof ShedSkin skin && skin.isAlive() ? skin : null;
    }

    public static void act(ServerPlayer player)
    {
        if (settles(player))
            player.sendOverlayMessage(Component.translatable(MODID + ".shed_skin.settles"));
        else if (isOut(player))
            goBack(player);
        else
            stepOut(player);
    }

    private static void stepOut(ServerPlayer player)
    {
        var skin = ShedSkin.stand(player.level(), player);
        player.setAttached(SHED, new Shed(skin.getId(), player.level().getGameTime()));
        skin.scraps(player.level(), SCRAPS, 1);
        sound(player, VoidHeartSounds.SHED_SKIN_OUT);
        slipOut(player);
    }

    /** Back out of it, where there is room and a floor behind them: nobody is sent off a ledge. */
    private static void slipOut(ServerPlayer player)
    {
        var back = Vec3.directionFromRotation(0, player.getYRot()).reverse();
        var behind = player.getBoundingBox().move(back.scale(CLEAR));
        if (!player.onGround() || player.isPassenger() || !player.level().noCollision(player, behind)
                || player.level().noCollision(player, behind.move(0, -STEP_DOWN, 0)))
            return;
        player.setDeltaMovement(back.scale(SLIPS));
        player.connection.send(new ClientboundSetEntityMotionPacket(player));
    }

    private static void goBack(ServerPlayer player)
    {
        var skin = standing(player);
        if (skin == null)
        {
            grow(player);
            return;
        }
        if (ShoulderRide.held(player))
        {
            player.sendOverlayMessage(Component.translatable(MODID + ".shed_skin.held"));
            return;
        }
        player.stopRiding();
        player.teleportTo(player.level(), skin.getX(), skin.getY(), skin.getZ(), Set.of(), player.getYRot(), player.getXRot(), true);
        player.resetFallDistance();
        skin.handBack(player.level(), player);
        skin.discard();
        settle(player);
        sound(player, VoidHeartSounds.SHED_SKIN_BACK);
    }

    private static void tick(ServerPlayer player)
    {
        var shed = player.getAttached(SHED);
        if (shed == null)
            return;
        long now = player.level().getGameTime();
        if (!shed.out())
        {
            if (!shed.settles(now))
                player.removeAttached(SHED);
            return;
        }
        var skin = standing(player);
        if (skin == null || shed.spent(now) || !player.isAlive())
        {
            if (skin != null)
                skin.fallIn();
            grow(player);
        }
        else if (shed.warns(now))
        {
            player.sendOverlayMessage(Component.translatable(MODID + ".shed_skin.cold"));
            sound(player, VoidHeartSounds.SHED_SKIN_COLD);
        }
    }

    /** Another skin closes over the player where they are. */
    private static void grow(ServerPlayer player)
    {
        settle(player);
        if (!player.isAlive())
            return;
        player.sendOverlayMessage(Component.translatable(MODID + ".shed_skin.grown"));
        sound(player, VoidHeartSounds.SHED_SKIN_GROWN);
    }

    static void torn(Player owner, ShedSkin skin)
    {
        if (!(owner instanceof ServerPlayer player) || !isOutOf(player, skin))
            return;
        settle(player);
        player.sendOverlayMessage(Component.translatable(MODID + ".shed_skin.torn"));
        sound(player, VoidHeartSounds.SHED_SKIN_GROWN);
    }

    private static void settle(ServerPlayer player)
    {
        player.setAttached(SHED, Shed.settling(player.level().getGameTime()));
    }

    /** Has their skin come off again at once, for review. */
    public static void hurry(ServerPlayer player)
    {
        if (!isOut(player))
            player.removeAttached(SHED);
    }

    private static void sound(ServerPlayer player, SoundEvent sound)
    {
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), sound, SoundSource.PLAYERS, 1, 1);
    }
}
