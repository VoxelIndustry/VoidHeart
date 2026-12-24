package net.voxelindustry.voidheart.common.content.palatine.boss;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.blight.BlessedContraptionItem;
import net.voxelindustry.voidheart.common.content.blight.Blueprints;
import net.voxelindustry.voidheart.common.content.palatine.quickening.QuickeningBalance;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * What the halls' bosses leave to those who fought them. Every fall gives each a warp shard back, handed over as soon as they are about; the first fall of the
 * Seneschal and of the forge master each owes one a warp blight besides, chosen from what is left of them ({@link BossRemnant}) among those neither has given
 * them yet. The last of the three gives a handful of shards and what it taught them of the Seat.
 */
public final class PalatineBosses
{
    private static final int    DELIVER_TICKS = 20;
    private static final double REACH         = 8;

    public static EntityType<BossRemnant> REMNANT;

    private PalatineBosses()
    {
    }

    public static void registerEntities()
    {
        var key = ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(MODID, "palatine_boss_remnant"));
        REMNANT = Registry.register(BuiltInRegistries.ENTITY_TYPE, key, EntityType.Builder.<BossRemnant>of(BossRemnant::new, MobCategory.MISC)
                .sized(1, 4)
                .clientTrackingRange(10)
                .fireImmune()
                .build(key));
    }

    public static void register()
    {
        BossPayloads.register();
        ServerTickEvents.END_SERVER_TICK.register(PalatineBosses::deliver);
    }

    /** The weapons, in the order they are kept count of. */
    private static List<Item> weapons()
    {
        return List.of(VoidHeartItems.WARP_BLIGHT_RAPIER, VoidHeartItems.WARP_BLIGHT_SCYTHE, VoidHeartItems.WARP_BLIGHT_SPEAR, VoidHeartItems.WARP_BLIGHT_CROSSBOW);
    }

    public static void fell(MinecraftServer server, PalatineBoss boss, Collection<UUID> fighters)
    {
        PalatineBossState.get(server).fall(boss, server.overworld().getGameTime(), fighters, boss != PalatineBoss.QUICKENING,
                boss == PalatineBoss.QUICKENING ? QuickeningBalance.SHARDS : 1);
    }

    /** The weapons neither boss has given a player yet. */
    private static List<Item> left(ServerPlayer player)
    {
        var state = PalatineBossState.get(player.level().getServer());
        var left = new ArrayList<Item>();
        for (int n = 0; n < weapons().size(); n++)
        {
            if (!state.given(player.getUUID(), n))
                left.add(weapons().get(n));
        }
        return left;
    }

    /** Which weapons a remnant holds out to a player: those neither boss has given them, but for those they carry already, unless they carry them all. */
    private static List<Item> offers(ServerPlayer player)
    {
        var left = left(player);
        var lacked = left.stream().filter(item -> !player.getInventory().contains(stack -> stack.is(item))).toList();
        return lacked.isEmpty() ? left : lacked;
    }

    /** A player reaches for what a boss left. */
    static void open(ServerPlayer player, BossRemnant remnant)
    {
        if (!PalatineBossState.get(player.level().getServer()).owes(player.getUUID(), remnant.boss()))
        {
            player.sendOverlayMessage(Component.translatable(MODID + ".palatine_boss.nothing"));
            return;
        }
        ServerPlayNetworking.send(player, new BossPayloads.Offer(remnant.getId(), offers(player).stream().map(ItemStack::new).toList()));
    }

    static void take(ServerPlayer player, BossRemnant remnant, Item weapon)
    {
        var state = PalatineBossState.get(player.level().getServer());
        if (!left(player).contains(weapon) || remnant.isRemoved() || player.distanceTo(remnant) > REACH || !state.owes(player.getUUID(), remnant.boss()))
            return;
        state.give(player.getUUID(), remnant.boss(), weapons().indexOf(weapon));
        player.getInventory().placeItemBackInInventory(new ItemStack(weapon), Prediction.SERVER_ONLY);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), VoidHeartSounds.PILGRIM_RELIC, SoundSource.PLAYERS, 1, 0.6F);
    }

    private static void deliver(MinecraftServer server)
    {
        if (server.getTickCount() % DELIVER_TICKS != 0)
            return;
        for (var player : server.getPlayerList().getPlayers())
        {
            int shards = player.isAlive() ? PalatineBossState.get(server).takeShards(player.getUUID()) : 0;
            if (shards > 0)
                player.getInventory().placeItemBackInInventory(new ItemStack(VoidHeartItems.WARP_SHARD, shards), Prediction.SERVER_ONLY);
            if (PalatineBossState.get(server).saw(player.getUUID(), PalatineBoss.QUICKENING))
                BlessedContraptionItem.learn(player, Blueprints.EMPTY_SEAT);
        }
    }

    /**
     * Whether a boss stands where the world no longer runs, everyone having left. It is never saved, and what isn't saved isn't taken out with its chunk
     * either, so whoever keeps it must have it give up as it would with nobody before it.
     */
    public static boolean isLeftBehind(ServerLevel level, @Nullable Entity boss)
    {
        return boss != null && !level.isPositionEntityTicking(boss.blockPosition());
    }

    /** Leaves what is left of a boss where it fell, to show once it has gone. It stands from its fall on, so that a world left meanwhile keeps it. */
    public static void leave(ServerLevel level, PalatineBoss boss, Vec3 at, float yaw, int ticks)
    {
        var remnant = new BossRemnant(REMNANT, level);
        remnant.setPos(at);
        remnant.riseIn(ticks);
        remnant.setYRot(yaw);
        remnant.setBoss(boss);
        level.addFreshEntity(remnant);
    }
}
