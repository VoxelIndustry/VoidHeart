package net.voxelindustry.voidheart.common.content.palatine.reliquary;

import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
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
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.advancement.Milestone;
import net.voxelindustry.voidheart.common.content.blight.BlessedContraptionItem;
import net.voxelindustry.voidheart.common.content.blight.BlueprintPayloads;
import net.voxelindustry.voidheart.common.content.blight.Blueprints;
import net.voxelindustry.voidheart.common.content.palatine.PalatineContent;
import net.voxelindustry.voidheart.common.content.palatine.reliquary.ReliquaryGifts.Bundle;
import net.voxelindustry.voidheart.common.content.palatine.reliquary.ReliquaryGifts.Gift;
import net.voxelindustry.voidheart.common.content.palatine.reliquary.ReliquaryState.Opened;
import net.voxelindustry.voidheart.common.content.research.Constellation;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.content.research.Research;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.world.palatine.Palatine;
import net.voxelindustry.voidheart.common.world.palatine.PalatinePlans;
import net.voxelindustry.voidheart.common.world.palatine.Reliquary;
import net.voxelindustry.voidheart.common.world.palatine.VoidPalatine;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The halls' reliquaries. A warp shard used on one is set in its socket and spent, and its case then holds out three things to whoever set it, of which they
 * take one ({@link ReliquaryGifts}), once for each player and reliquary; left untaken, what it holds out waits for them. Its socket lit, the nearest
 * company of Footmen comes to see who lit it ({@link DrawnFootmen}). A reliquary is found from the plan by any block of it.
 */
public final class Reliquaries
{
    /** How far from its case one may take something from it. */
    private static final double REACH = 12;

    private Reliquaries()
    {
    }

    public static void register()
    {
        ReliquaryPayloads.register();
        DrawnFootmen.register();
        UseBlockCallback.EVENT.register(Reliquaries::use);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> send(handler.getPlayer()));
        ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, origin, destination) -> send(player));
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> send(newPlayer));
    }

    /** The reliquary a block of the halls belongs to, or null. */
    public static Reliquary.@Nullable Site siteAt(ServerLevel halls, BlockPos pos)
    {
        // Its case may stand in the cell beside
        return PalatinePlans.around(Palatine.key(halls.getSeed()), pos.getX(), pos.getZ(), Reliquary.Site.REACH).stream()
                .flatMap(plan -> plan.reliquaries.stream()).filter(site -> site.holds(pos.getX(), pos.getY(), pos.getZ())).findFirst().orElse(null);
    }

    public static BlockPos caseOf(Reliquary.Site site)
    {
        return new BlockPos(site.x(), site.y(), site.z());
    }

    private static InteractionResult use(Player player, Level level, InteractionHand hand, BlockHitResult hit)
    {
        if (hand != InteractionHand.MAIN_HAND || !(player instanceof ServerPlayer opener) || player.isSpectator() || !(level instanceof ServerLevel halls)
                || halls.dimension() != VoidPalatine.WORLD_KEY)
            return InteractionResult.PASS;
        var state = level.getBlockState(hit.getBlockPos());
        if (!state.is(PalatineContent.GLASS) && !state.is(PalatineContent.METAL) && !state.is(PalatineContent.SOCKET))
            return InteractionResult.PASS;
        var site = siteAt(halls, hit.getBlockPos());
        if (site == null)
            return InteractionResult.PASS;
        var opened = ReliquaryState.get(halls).at(opener.getUUID(), caseOf(site));
        if (opened != null)
        {
            if (opened.taken())
                return InteractionResult.PASS;
            show(opener, halls, opened);
            return InteractionResult.SUCCESS_SERVER;
        }
        var shard = shardOf(opener);
        if (shard.isEmpty())
        {
            // Building against one is no reason to be told off
            if (player.getMainHandItem().getItem() instanceof BlockItem)
                return InteractionResult.PASS;
            opener.sendOverlayMessage(Component.translatable(MODID + ".reliquary.empty_socket"));
            return InteractionResult.SUCCESS_SERVER;
        }
        shard.consume(1, opener);
        open(opener, halls, site);
        return InteractionResult.SUCCESS_SERVER;
    }

    private static ItemStack shardOf(Player player)
    {
        for (var hand : InteractionHand.values())
        {
            if (player.getItemInHand(hand).is(VoidHeartItems.WARP_SHARD))
                return player.getItemInHand(hand);
        }
        return ItemStack.EMPTY;
    }

    /** Opens a reliquary to a player, a shard set in its socket. */
    public static void open(ServerPlayer player, ServerLevel halls, Reliquary.Site site)
    {
        var tree = Knowledge.tree(halls.registryAccess());
        var known = known(player);
        var lacking = Blueprints.all(tree).stream().filter(Blueprints.WARP_BLIGHTS::contains).filter(blueprint -> !known.contains(blueprint)).toList();
        var opened = new Opened(caseOf(site), socketOf(site), ReliquaryGifts.draw(lacking, hasDesigns(player), new Random(player.getRandom().nextLong())), false);
        ReliquaryState.get(halls).put(player.getUUID(), opened);

        var socket = Vec3.atCenterOf(socketOf(site));
        halls.playSound(null, socket.x, socket.y, socket.z, VoidHeartSounds.PALATINE_SOCKET_KINDLE, SoundSource.BLOCKS, 2, 0.7F);
        halls.playSound(null, socket.x, socket.y, socket.z, SoundEvents.AMETHYST_CLUSTER_PLACE, SoundSource.BLOCKS, 1.2F, 0.5F);
        send(player);
        show(player, halls, opened);
        DrawnFootmen.draw(halls, site, player);
    }

    public static BlockPos socketOf(Reliquary.Site site)
    {
        return new BlockPos(site.socketX(), site.socketY(), site.socketZ());
    }

    private static Set<Identifier> known(ServerPlayer player)
    {
        return Set.copyOf(Knowledge.of(player.level().getServer(), player.getUUID()).getBlueprints());
    }

    private static boolean hasDesigns(ServerPlayer player)
    {
        return !Blueprints.unknown(Blueprints.pool(Knowledge.tree(player.registryAccess())), known(player)).isEmpty();
    }

    private static void show(ServerPlayer player, ServerLevel halls, Opened opened)
    {
        var gifts = ReliquaryGifts.mend(opened.gifts(), known(player), hasDesigns(player), new Random(player.getRandom().nextLong()));
        if (!gifts.equals(opened.gifts()))
        {
            ReliquaryState.get(halls).put(player.getUUID(), new Opened(opened.at(), opened.socket(), gifts, false));
            send(player);
        }
        ServerPlayNetworking.send(player, new ReliquaryPayloads.Offer(opened.at(), gifts.stream().map(gift -> shown(player, halls, gift)).toList()));
    }

    private static ReliquaryPayloads.Shown shown(ServerPlayer player, ServerLevel halls, Gift gift)
    {
        if (gift.blueprint().isEmpty())
            return new ReliquaryPayloads.Shown(java.util.Optional.empty(), gift.bundle().nameKey(), roll(player, halls, gift.bundle(), gift.seed()));
        var blueprint = gift.blueprint().get();
        var research = Blueprints.researchOf(blueprint, Knowledge.tree(halls.registryAccess())).map(Map.Entry::getValue);
        var design = new BlueprintPayloads.Design(blueprint, research.map(Research::icon).orElse(Identifier.withDefaultNamespace("paper")),
                research.map(Research::constellation).orElse(Constellation.ARTIFICES));
        return new ReliquaryPayloads.Shown(java.util.Optional.of(design), "", List.of());
    }

    /** What a bundle holds, the same for a seed. */
    public static List<ItemStack> roll(ServerPlayer player, ServerLevel halls, Bundle bundle, long seed)
    {
        var params = new LootParams.Builder(halls)
                .withParameter(LootContextParams.ORIGIN, player.position())
                .withParameter(LootContextParams.THIS_ENTITY, player)
                .create(LootContextParamSets.CHEST);
        var table = halls.getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, bundle.table()));
        var rolled = new ArrayList<ItemStack>(table.getRandomItems(params, seed));
        rolled.removeIf(ItemStack::isEmpty);
        return rolled;
    }

    /** Gives a player one of the things a reliquary they opened holds out to them, and lets the others go. */
    public static void take(ServerPlayer player, BlockPos at, int index)
    {
        if (!(player.level() instanceof ServerLevel halls) || halls.dimension() != VoidPalatine.WORLD_KEY || player.isSpectator()
                || !net.voxelindustry.voidheart.common.content.body.farhand.FarHand.keeps(player, at, REACH))
            return;
        var state = ReliquaryState.get(halls);
        var opened = state.at(player.getUUID(), at);
        if (opened == null || opened.taken() || index < 0 || index >= opened.gifts().size())
            return;
        var gift = opened.gifts().get(index);
        Component said;
        if (gift.blueprint().isPresent())
        {
            // Learned elsewhere while the choice was open, it is held on to rather than wasted
            if (!BlessedContraptionItem.learn(player, gift.blueprint().get()))
                return;
            said = Component.translatable(MODID + ".blessed_contraption.learned", Component.translatable(Blueprints.nameKey(gift.blueprint().get())));
        }
        else
        {
            for (var stack : roll(player, halls, gift.bundle(), gift.seed()))
                player.getInventory().placeItemBackInInventory(stack, Prediction.SERVER_ONLY);
            said = Component.translatable(MODID + ".reliquary.taken");
        }
        state.put(player.getUUID(), new Opened(opened.at(), opened.socket(), List.of(), true));
        Milestone.PALATINE_RELIQUARY.reach(player);
        player.sendOverlayMessage(said);
        halls.playSound(null, at, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 1.5F, 0.5F);
        halls.playSound(null, at, SoundEvents.VAULT_CLOSE_SHUTTER, SoundSource.BLOCKS, 1, 0.6F);
        send(player);
    }

    /** Forgets that a player opened a reliquary, for review. */
    public static void forget(ServerPlayer player, ServerLevel halls, Reliquary.Site site)
    {
        ReliquaryState.get(halls).forget(player.getUUID(), caseOf(site));
        send(player);
    }

    private static void send(ServerPlayer player)
    {
        var lit = new ArrayList<ReliquaryPayloads.Lit>();
        if (player.level() instanceof ServerLevel halls && halls.dimension() == VoidPalatine.WORLD_KEY)
        {
            for (var opened : ReliquaryState.get(halls).of(player.getUUID()))
            {
                var holds = opened.gifts().stream().map(gift -> icon(player, halls, gift)).toList();
                lit.add(new ReliquaryPayloads.Lit(opened.at(), opened.socket(), holds));
            }
        }
        ServerPlayNetworking.send(player, new ReliquaryPayloads.Sync(lit));
    }

    private static ItemStack icon(ServerPlayer player, ServerLevel halls, Gift gift)
    {
        var shown = shown(player, halls, gift);
        if (shown.design().isPresent())
            return new ItemStack(BuiltInRegistries.ITEM.getOptional(shown.design().get().icon()).orElse(Items.PAPER));
        return shown.items().isEmpty() ? ItemStack.EMPTY : shown.items().getFirst().copyWithCount(1);
    }
}
