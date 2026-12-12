package net.voxelindustry.voidheart.common.content.sin.appetite;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.sin.DiggingProficiency;
import net.voxelindustry.voidheart.common.content.sin.RavenousBite;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Second mouth: while the wielder holds the attack into a hole a square bite bored, the tool strikes the next layer itself once the time its hardest block
 * would take has passed, a full bite each time, up to {@link AppetiteBalance#MOUTH_REACH} blocks from the face first struck. It stops when the attack is
 * let go, when the wielder sneaks, starves (unless the tool eats them), looks away, or comes to a layer it can't eat.
 * <p>
 * The server can't see an attack held at nothing in reach, so the client says when it starts and stops holding one with such a tool.
 */
public final class SecondMouth
{
    /** The client holds, or lets go of, the attack with a tool that has a second mouth. */
    public record Held(boolean held) implements CustomPacketPayload
    {
        public static final Type<Held> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "second_mouth_held"));

        public static final StreamCodec<RegistryFriendlyByteBuf, Held> STREAM_CODEC = ByteBufCodecs.BOOL.<RegistryFriendlyByteBuf> cast().map(Held::new, Held::held);

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    /**
     * A hole being eaten on.
     *
     * @param first the block first struck
     * @param face  the face struck, toward the wielder
     * @param next  the block the mouth strikes next
     * @param at      the game tick it strikes, or struck at, while waiting
     * @param waiting whether it struck and waits for that bite to finish eating
     * @param level   the level the hole is in
     */
    private record Chain(BlockPos first, Direction face, BlockPos next, long at, boolean waiting, ServerLevel level)
    {
    }

    /** How long a strike waits for its bite to finish before the chain is let go. */
    private static final int               WAIT_TICKS = 200;
    private static final Set<UUID>         HOLDING = new HashSet<>();
    private static final Map<UUID, Chain>  CHAINS  = new HashMap<>();

    private SecondMouth()
    {
    }

    public static void register()
    {
        PayloadTypeRegistry.serverboundPlay().register(Held.TYPE, Held.STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Held.TYPE, (held, context) ->
        {
            if (held.held())
                HOLDING.add(context.player().getUUID());
            else
            {
                HOLDING.remove(context.player().getUUID());
                CHAINS.remove(context.player().getUUID());
            }
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
        {
            HOLDING.remove(handler.getPlayer().getUUID());
            CHAINS.remove(handler.getPlayer().getUUID());
            Appetites.forget(handler.getPlayer().getUUID());
        });
        ServerTickEvents.END_SERVER_TICK.register(SecondMouth::tick);
    }

    public static boolean holding(ServerPlayer player)
    {
        return HOLDING.contains(player.getUUID());
    }

    /**
     * A square bite finished: the mouth readies the next layer straight on, if the wielder still holds into the hole.
     *
     * @param face the face struck, toward the wielder
     */
    public static void bitten(ServerLevel level, ServerPlayer player, ItemStack tool, BlockPos origin, Direction face)
    {
        var id = player.getUUID();
        if (!Appetites.has(tool, AppetiteUpgrade.SECOND_MOUTH) || !holding(player))
        {
            CHAINS.remove(id);
            return;
        }
        var chain = CHAINS.get(id);
        var first = chain != null && chain.waiting() && chain.next().equals(origin) && chain.face() == face ? chain.first() : origin;
        var next = origin.relative(face.getOpposite(), DiggingProficiency.squareDepth(DiggingProficiency.stage(player)));
        if (Math.abs(next.get(face.getAxis()) - first.get(face.getAxis())) >= AppetiteBalance.MOUTH_REACH)
        {
            CHAINS.remove(id);
            return;
        }
        var state = level.getBlockState(next);
        // Already slowed to the bite's hardest block, by MixinBlockStateRavenousBite
        float progress = state.isAir() ? 0 : state.getDestroyProgress(player, level, next);
        if (progress <= 0)
        {
            CHAINS.remove(id);
            return;
        }
        CHAINS.put(id, new Chain(first, face, next, level.getGameTime() + Mth.ceil(1 / progress), false, level));
    }

    private static void tick(MinecraftServer server)
    {
        if (CHAINS.isEmpty())
            return;
        var iterator = CHAINS.entrySet().iterator();
        while (iterator.hasNext())
        {
            var entry = iterator.next();
            var chain = entry.getValue();
            var player = server.getPlayerList().getPlayer(entry.getKey());
            if (player == null)
            {
                iterator.remove();
                continue;
            }
            long now = player.level().getGameTime();
            if (chain.waiting())
            {
                // A strike that started no bite never finishes one
                if (now - chain.at() > WAIT_TICKS)
                    iterator.remove();
                continue;
            }
            if (now < chain.at())
                continue;
            if (!keepsEating(player, chain))
            {
                iterator.remove();
                continue;
            }
            // The bite this strike starts tells the chain where it goes next once it has eaten
            entry.setValue(new Chain(chain.first(), chain.face(), chain.next(), now, true, chain.level()));
            var level = player.level();
            level.playSound(null, chain.next(), SoundEvents.GENERIC_EAT.value(), SoundSource.PLAYERS, 0.8F, 0.6F);
            if (!player.gameMode.destroyBlock(chain.next()))
                iterator.remove();
        }
    }

    private static boolean keepsEating(ServerPlayer player, Chain chain)
    {
        // Still beside the hole it was eating, and allowed to break there, as a strike of their own would be
        var level = player.level();
        double near = AppetiteBalance.MOUTH_REACH + player.blockInteractionRange();
        if (level != chain.level() || player.getEyePosition().distanceToSqr(Vec3.atCenterOf(chain.next())) > near * near || !level.mayInteract(player, chain.next()))
            return false;
        var tool = player.getMainHandItem();
        var state = level.getBlockState(chain.next());
        var into = chain.face().getOpposite().getUnitVec3();
        return holding(player) && Appetites.has(tool, AppetiteUpgrade.SECOND_MOUTH) && player.isAlive() && RavenousBite.canBite(player, tool, state)
               && player.getLookAngle().dot(into) >= AppetiteBalance.MOUTH_LOOK && looksIntoHole(player, chain);
    }

    /**
     * Whether the wielder's view goes in through the hole's opening, or they stand in the hole, not only along it from beside the hole.
     */
    private static boolean looksIntoHole(ServerPlayer player, Chain chain)
    {
        var axis = chain.face().getAxis();
        var eye = player.getEyePosition();
        var look = player.getLookAngle();
        // The face first struck, which the hole opens through
        double opening = chain.first().get(axis) + (chain.face().getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1 : 0);
        double distance = (opening - eye.get(axis)) / look.get(axis);
        var through = distance > 0 ? eye.add(look.scale(distance)) : eye;
        double half = DiggingProficiency.squareRadius(DiggingProficiency.stage(player)) + 0.5;
        for (var other : Direction.Axis.values())
        {
            if (other != axis && Math.abs(through.get(other) - (chain.first().get(other) + 0.5)) > half)
                return false;
        }
        return true;
    }
}
