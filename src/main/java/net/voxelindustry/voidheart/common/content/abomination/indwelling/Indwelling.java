package net.voxelindustry.voidheart.common.content.abomination.indwelling;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.voxelindustry.voidheart.common.advancement.Milestone;
import net.voxelindustry.voidheart.common.content.abomination.Abomination;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Players looking out of and driving one of their creatures. Each holds at most one, kept here by player and on the creature itself, and never saved: a
 * restart or a lost connection lets go. The hold ends when they let go, when the creature dies, which throws them back into their body, when their body is
 * struck, and when the creature leaves their level or carries them past {@link IndwellingRules#REACH} from their body.
 */
public final class Indwelling
{
    public static final Identifier RESEARCH = Identifier.fromNamespaceAndPath(MODID, "indwelling");

    /** Each holding player's creature, by their ids. */
    private static final Map<UUID, UUID> HELD = new HashMap<>();

    private Indwelling()
    {
    }

    public static void register()
    {
        IndwellingPayloads.register();
        ServerTickEvents.END_SERVER_TICK.register(Indwelling::tick);
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamage, damage, blocked) ->
        {
            if (entity instanceof ServerPlayer player && damage > 0 && HELD.containsKey(player.getUUID()))
                release(player, "struck");
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) ->
        {
            if (entity instanceof ServerPlayer player)
                release(player, null);
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> release(handler.getPlayer(), null));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> HELD.clear());
    }

    /** The player now looks out of this creature, letting go of any other first. */
    public static void begin(ServerPlayer player, Abomination body)
    {
        if (HELD.containsKey(player.getUUID()))
            release(player, null);
        HELD.put(player.getUUID(), body.getUUID());
        body.indwell(player);
        Milestone.INDWELLING.reach(player);
        ServerPlayNetworking.send(player, new IndwellingPayloads.Hold(body.getId()));
        player.sendOverlayMessage(Component.translatable("voidheart.indwelling.enter"));
        player.level().playSound(null, body.getX(), body.getY(), body.getZ(), SoundEvents.SCULK_CLICKING, SoundSource.PLAYERS, 1, 0.6F);
    }

    public static boolean holding(ServerPlayer player)
    {
        return HELD.containsKey(player.getUUID());
    }

    /** Whether this player still holds this creature, so the creature knows to let go once they don't. */
    public static boolean holds(UUID player, Abomination body)
    {
        return body.getUUID().equals(HELD.get(player));
    }

    /** The creature this player holds, if it stands in their level. */
    public static @Nullable Abomination creature(ServerPlayer player)
    {
        var id = HELD.get(player.getUUID());
        return id != null && player.level().getEntity(id) instanceof Abomination body ? body : null;
    }

    /**
     * Ends a player's hold, telling them why under a translation key's last part, or saying nothing for a null reason.
     */
    public static void release(ServerPlayer player, @Nullable String reason)
    {
        var id = HELD.remove(player.getUUID());
        if (id == null)
            return;
        if (player.level().getEntity(id) instanceof Abomination body && player.getUUID().equals(body.indweller()))
            body.letGo();
        if (player.hasDisconnected())
            return;
        ServerPlayNetworking.send(player, new IndwellingPayloads.Hold(-1));
        if (reason != null)
            player.sendOverlayMessage(Component.translatable("voidheart.indwelling." + reason));
    }

    /** A held creature died: its player is thrown back into their body. */
    public static void died(ServerLevel level, Abomination body)
    {
        var id = body.indweller();
        if (id == null || !(level.getServer().getPlayerList().getPlayer(id) instanceof ServerPlayer player) || !holds(id, body))
            return;
        release(player, "torn");
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 1.5F, 0.7F);
    }

    static void drive(ServerPlayer player, IndwellingPayloads.Drive drive)
    {
        var body = creature(player);
        if (body != null && player.getUUID().equals(body.indweller()))
            body.drive(drive);
    }

    static void act(ServerPlayer player, IndwellingPayloads.Act act)
    {
        var body = creature(player);
        if (body == null || !player.getUUID().equals(body.indweller()) || !(player.level() instanceof ServerLevel level))
            return;
        var action = act.slot() == IndwellingPayloads.Act.ATTACK ? IndwellingRules.Action.BITE : IndwellingRules.at(body.indwellingBar(), act.slot());
        if (action == null)
            return;
        if (action == IndwellingRules.Action.RETURN)
        {
            release(player, null);
            return;
        }
        int spent = body.actIndwelt(level, action, act.target() < 0 ? null : level.getEntity(act.target()));
        if (spent > 0)
            ServerPlayNetworking.send(player, new IndwellingPayloads.Spent(action.ordinal(), spent));
    }

    /** Tells the player looking out of this creature that an action recovers in this many ticks from now. */
    public static void spent(ServerLevel level, Abomination body, IndwellingRules.Action action, int ticks)
    {
        var id = body.indweller();
        if (id != null && level.getServer().getPlayerList().getPlayer(id) instanceof ServerPlayer player && holds(id, body))
            ServerPlayNetworking.send(player, new IndwellingPayloads.Spent(action.ordinal(), ticks));
    }

    private static void tick(MinecraftServer server)
    {
        if (HELD.isEmpty())
            return;
        for (var id : java.util.List.copyOf(HELD.keySet()))
        {
            var player = server.getPlayerList().getPlayer(id);
            if (player == null)
            {
                HELD.remove(id);
                continue;
            }
            var body = creature(player);
            if (body == null || !body.isAlive())
                release(player, "lost");
            else if (player.isSpectator() || !player.isAlive())
                release(player, null);
            // A mate who left the covenant loses the creature they were looking out of
            else if (!body.mayRide(player))
                release(player, "lost");
            else if (!IndwellingRules.holds(body.level() == player.level(), body.distanceTo(player)))
                release(player, "far");
        }
    }
}
