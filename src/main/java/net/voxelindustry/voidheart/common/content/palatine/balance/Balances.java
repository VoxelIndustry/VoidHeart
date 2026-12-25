package net.voxelindustry.voidheart.common.content.palatine.balance;

import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.palatine.PalatineContent;
import net.voxelindustry.voidheart.common.content.palatine.balance.BalanceState.Weighed;
import net.voxelindustry.voidheart.common.content.palatine.mask.KeeperMaskItem;
import net.voxelindustry.voidheart.common.content.palatine.mask.KeeperMasks;
import net.voxelindustry.voidheart.common.content.palatine.reliquary.Reliquaries;
import net.voxelindustry.voidheart.common.content.palatine.reliquary.ReliquaryPayloads.Shown;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.world.palatine.Balance;
import net.voxelindustry.voidheart.common.world.palatine.NodePos;
import net.voxelindustry.voidheart.common.world.palatine.Palatine;
import net.voxelindustry.voidheart.common.world.palatine.PalatinePlans;
import net.voxelindustry.voidheart.common.world.palatine.VoidPalatine;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The balances of the halls' weighing halls. A keeper's mask or a warp shard laid in the low pan's socket is answered in the high one with others of its worth
 * ({@link BalanceOffers}), of which one is taken in its place; until then an empty hand takes it back. Each player has the pans to themselves, and the pans
 * never tire.
 */
public final class Balances
{
    /** How far past the high pan's rim one may take something from it. */
    private static final double REACH = 6;
    /** Loud enough to be heard from one pan to the other. */
    private static final float VOLUME = 6;

    private Balances()
    {
    }

    public static void register()
    {
        BalancePayloads.register();
        UseBlockCallback.EVENT.register(Balances::use);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> send(handler.getPlayer()));
        ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, origin, destination) -> send(player));
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> send(newPlayer));
    }

    private static boolean canWeigh(ItemStack stack)
    {
        return stack.is(VoidHeartItems.WARP_SHARD) || stack.getItem() instanceof KeeperMaskItem;
    }

    /** The balance whose socket a block of the halls is, or null. */
    public static @Nullable Balance bySocket(ServerLevel halls, BlockPos pos)
    {
        return PalatinePlans.get(Palatine.key(halls.getSeed()), NodePos.containing(pos.getX(), pos.getZ())).balances.stream()
                .filter(balance -> balance.isSocket(pos.getX(), pos.getY(), pos.getZ())).findFirst().orElse(null);
    }

    private static InteractionResult use(Player player, Level level, InteractionHand hand, BlockHitResult hit)
    {
        if (hand != InteractionHand.MAIN_HAND || player.isSpectator() || level.dimension() != VoidPalatine.WORLD_KEY)
            return InteractionResult.PASS;
        var pos = hit.getBlockPos();
        boolean socket = level.getBlockState(pos).is(PalatineContent.SOCKET);
        if (!(player instanceof ServerPlayer weigher) || !(level instanceof ServerLevel halls))
            // Else the client would go on to put the mask on
            return socket && player.getMainHandItem().getItem() instanceof KeeperMaskItem ? InteractionResult.SUCCESS : InteractionResult.PASS;
        if (socket)
        {
            var balance = bySocket(halls, pos);
            return balance == null ? InteractionResult.PASS : lowPan(weigher, halls, balance);
        }
        if (player.getMainHandItem().getItem() instanceof BlockItem)
            return InteractionResult.PASS;
        for (var weighed : BalanceState.get(halls).laid(weigher.getUUID()))
        {
            if (!weighed.balance().isHighPan(pos.getX(), pos.getY(), pos.getZ()))
                continue;
            ServerPlayNetworking.send(weigher, new BalancePayloads.Offer(weighed.socket(), offers(weigher, halls, weighed)));
            return InteractionResult.SUCCESS_SERVER;
        }
        return InteractionResult.PASS;
    }

    private static InteractionResult lowPan(ServerPlayer player, ServerLevel halls, Balance balance)
    {
        var state = BalanceState.get(halls);
        var held = player.getMainHandItem();
        var weighed = state.at(player.getUUID(), new BlockPos(balance.x(), balance.y(), balance.z()));
        if (weighed == null)
            weighed = Weighed.of(balance);
        if (!weighed.laid().isEmpty())
        {
            if (!held.isEmpty())
            {
                player.sendOverlayMessage(Component.translatable(MODID + ".balance.answered"));
                return InteractionResult.SUCCESS_SERVER;
            }
            player.setItemInHand(InteractionHand.MAIN_HAND, weighed.laid().copy());
            state.put(player.getUUID(), weighed.with(ItemStack.EMPTY));
            sound(halls, balance, 0.8F);
            send(player);
            return InteractionResult.SUCCESS_SERVER;
        }
        if (!canWeigh(held))
        {
            if (held.getItem() instanceof BlockItem)
                return InteractionResult.PASS;
            player.sendOverlayMessage(Component.translatable(MODID + ".balance.empty"));
            return InteractionResult.SUCCESS_SERVER;
        }
        state.put(player.getUUID(), weighed.with(held.copyWithCount(1)));
        held.consume(1, player);
        sound(halls, balance, 0.6F);
        halls.playSound(null, balance.panX(), balance.panY(), balance.panZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, VOLUME, 0.5F);
        player.sendOverlayMessage(Component.translatable(MODID + ".balance.answered"));
        send(player);
        return InteractionResult.SUCCESS_SERVER;
    }

    private static void sound(ServerLevel halls, Balance balance, float pitch)
    {
        halls.playSound(null, balance.x(), balance.y(), balance.z(), SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 1.5F, pitch);
        halls.playSound(null, balance.x(), balance.y(), balance.z(), VoidHeartSounds.PALATINE_SOCKET_KINDLE, SoundSource.BLOCKS, 1.5F, pitch);
        halls.playSound(null, balance.panX(), balance.panY(), balance.panZ(), SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, VOLUME, pitch);
    }

    /** What a balance offers for what lies in it, whole. */
    private static List<Shown> offers(ServerPlayer player, ServerLevel halls, Weighed weighed)
    {
        if (weighed.laid().getItem() instanceof KeeperMaskItem laid)
            return BalanceOffers.masks(laid.mask()).stream().map(KeeperMasks::item)
                    .map(mask -> new Shown(Optional.empty(), mask.getDescriptionId(), List.of(new ItemStack(mask)))).toList();
        if (!weighed.laid().is(VoidHeartItems.WARP_SHARD))
            return List.of();
        return BalanceOffers.bundles(BalanceOffers.seed(player.getUUID(), weighed.socket().asLong(), weighed.trades())).stream()
                .map(offered -> new Shown(Optional.empty(), offered.bundle().nameKey(), Reliquaries.roll(player, halls, offered.bundle(), offered.seed()))).toList();
    }

    /** Gives a player one of the things a balance offers them, and keeps what they laid in it. */
    static void take(ServerPlayer player, BlockPos socket, int index)
    {
        if (!(player.level() instanceof ServerLevel halls) || halls.dimension() != VoidPalatine.WORLD_KEY || player.isSpectator())
            return;
        var state = BalanceState.get(halls);
        var weighed = state.at(player.getUUID(), socket);
        if (weighed == null || weighed.laid().isEmpty())
            return;
        var pan = Vec3.atBottomCenterOf(weighed.pan());
        var offers = offers(player, halls, weighed);
        if (index < 0 || index >= offers.size() || player.position().distanceTo(pan) > weighed.radius() + REACH)
            return;
        state.put(player.getUUID(), weighed.traded());
        for (var stack : offers.get(index).items())
            player.getInventory().placeItemBackInInventory(stack.copy(), Prediction.SERVER_ONLY);
        sound(halls, weighed.balance(), 0.5F);
        player.sendOverlayMessage(Component.translatable(MODID + ".balance.taken"));
        send(player);
    }

    private static void send(ServerPlayer player)
    {
        var laid = new ArrayList<BalancePayloads.Laid>();
        if (player.level() instanceof ServerLevel halls && halls.dimension() == VoidPalatine.WORLD_KEY)
        {
            for (var weighed : BalanceState.get(halls).laid(player.getUUID()))
            {
                var icons = offers(player, halls, weighed).stream().map(offer -> offer.items().isEmpty() ? ItemStack.EMPTY : offer.items().getFirst().copyWithCount(1)).toList();
                laid.add(new BalancePayloads.Laid(weighed.socket(), weighed.pan(), weighed.laid(), icons));
            }
        }
        ServerPlayNetworking.send(player, new BalancePayloads.Sync(laid));
    }
}
