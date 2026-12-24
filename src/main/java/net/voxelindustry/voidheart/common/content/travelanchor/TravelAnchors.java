package net.voxelindustry.voidheart.common.content.travelanchor;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.secondheart.SecondHeart;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;
import net.voxelindustry.voidheart.common.world.dungeon.VoidDungeons;
import net.voxelindustry.voidheart.common.world.palatine.VoidPalatine;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;
import org.jspecify.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * What the Travel Anchor does. Outside the depths, the dungeons, the Daedalus with the Underway under it, the Shores and the palatine halls, the last few places each player
 * stood are remembered; stepping into the depths from outside holds the one a step clear of the portal taken, kept on the player. Used in the depths, the
 * anchor draws its holder home over {@link TravelAnchorRules#OPENING_TICKS}, unless a blow breaks it off, then rests a while.
 */
public final class TravelAnchors
{
    public static final Identifier RESEARCH = Identifier.fromNamespaceAndPath(MODID, "travel_anchor");

    /** The depths an anchor draws its holder out of. Going from one to another keeps the way in from outside. */
    public static final Set<ResourceKey<Level>> DEPTHS = Set.of(VoidDungeons.WORLD_KEY, VoidDaedalus.WORLD_KEY, VoidShores.WORLD_KEY,
            VoidPalatine.WORLD_KEY);

    /** Where each player came into the depths from, kept across saves since they may log out down there. */
    public static final AttachmentType<TravelAnchorHold> HOLD = AttachmentRegistry.create(Identifier.fromNamespaceAndPath(MODID, "travel_anchor_hold"),
            builder -> builder.persistent(TravelAnchorHold.CODEC).copyOnDeath());

    /** The last places each player stood outside the depths, oldest first. Never saved: only the moment before a crossing matters. */
    private static final Map<UUID, Trail> TRAILS = new HashMap<>();

    /** The anchors drawing their holders home, by holder, from the tick they were used. Never saved: one left drawing lets go. */
    private static final Map<UUID, Long> DRAWING = new HashMap<>();

    private record Trail(ResourceKey<Level> dimension, ArrayDeque<double[]> places)
    {
    }

    private TravelAnchors()
    {
    }

    public static void register()
    {
        ServerTickEvents.END_SERVER_TICK.register(TravelAnchors::tick);
        ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register(TravelAnchors::crossed);
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamage, damage, blocked) ->
        {
            if (damage > 0 && entity instanceof ServerPlayer player && DRAWING.remove(player.getUUID()) != null)
                player.sendOverlayMessage(Component.translatable(MODID + ".travel_anchor.broken"));
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> DRAWING.remove(entity.getUUID()));
        // Where they died is no step on the way to a portal taken after
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> startTrail(newPlayer));
        ServerPlayerEvents.LEAVE.register(player ->
        {
            DRAWING.remove(player.getUUID());
            TRAILS.remove(player.getUUID());
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server ->
        {
            DRAWING.clear();
            TRAILS.clear();
        });
    }

    public static boolean inDepths(ResourceKey<Level> dimension)
    {
        return DEPTHS.contains(dimension);
    }

    public static @Nullable TravelAnchorHold hold(Player player)
    {
        return player.getAttached(HOLD);
    }

    /** Forgets the places a player stood before, starting from where they are if that is outside the depths. */
    private static void startTrail(ServerPlayer player)
    {
        TRAILS.remove(player.getUUID());
        var dimension = player.level().dimension();
        if (inDepths(dimension) || player.isSpectator())
            return;
        var trail = new Trail(dimension, new ArrayDeque<>());
        trail.places().addLast(place(player));
        TRAILS.put(player.getUUID(), trail);
    }

    private static double[] place(ServerPlayer player)
    {
        return new double[] { player.getX(), player.getY(), player.getZ() };
    }

    /** Remembers the place a player stands, while outside the depths. */
    private static void tick(MinecraftServer server)
    {
        for (var player : server.getPlayerList().getPlayers())
        {
            var dimension = player.level().dimension();
            if (inDepths(dimension) || player.isSpectator())
                continue;
            var trail = TRAILS.get(player.getUUID());
            var now = place(player);
            if (trail == null || !trail.dimension().equals(dimension) || TravelAnchorRules.leapt(trail.places().getLast(), now))
            {
                startTrail(player);
                continue;
            }
            if (Arrays.equals(trail.places().getLast(), now))
                continue;
            trail.places().addLast(now);
            while (trail.places().size() > TravelAnchorRules.TRAIL)
                trail.places().removeFirst();
        }
        drawHome(server);
    }

    /**
     * Stepping into the depths from outside holds where they stood beside the portal they took. Coming outside starts their trail at once, so that going
     * back down before the next tick still holds the way taken.
     */
    private static void crossed(ServerPlayer player, ServerLevel origin, ServerLevel destination)
    {
        DRAWING.remove(player.getUUID());
        if (!inDepths(destination.dimension()))
        {
            startTrail(player);
            return;
        }
        if (inDepths(origin.dimension()))
            return;
        var trail = TRAILS.get(player.getUUID());
        if (trail == null || !trail.dimension().equals(origin.dimension()))
        {
            // Nothing known of the way in, as for a spectator: an older one would draw them to a portal they never took
            player.removeAttached(HOLD);
            return;
        }
        var places = List.copyOf(trail.places());
        var beside = places.get(TravelAnchorRules.beside(places));
        player.setAttached(HOLD, new TravelAnchorHold(origin.dimension(), new Vec3(beside[0], beside[1], beside[2])));
    }

    /**
     * Starts drawing its holder home, or lets go if it already is.
     *
     * @return whether the use took
     */
    public static boolean use(ServerPlayer player, ItemStack stack)
    {
        var level = player.level();
        if (DRAWING.remove(player.getUUID()) != null)
        {
            player.sendOverlayMessage(Component.translatable(MODID + ".travel_anchor.let_go"));
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), SoundSource.PLAYERS, 0.6F, 1.4F);
            return true;
        }
        if (!inDepths(level.dimension()))
        {
            player.sendOverlayMessage(Component.translatable(MODID + ".travel_anchor.not_deep"));
            return false;
        }
        var hold = hold(player);
        if (hold == null || level.getServer().getLevel(hold.dimension()) == null)
        {
            player.sendOverlayMessage(Component.translatable(MODID + ".travel_anchor.no_hold"));
            return false;
        }
        DRAWING.put(player.getUUID(), (long) level.getServer().getTickCount());
        player.sendOverlayMessage(Component.translatable(MODID + ".travel_anchor.drawing"));
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.PLAYERS, 0.7F, 0.8F);
        return true;
    }

    /** Whether the player's anchor is drawing them home, for tests. */
    public static boolean drawing(Player player)
    {
        return DRAWING.containsKey(player.getUUID());
    }

    private static void drawHome(MinecraftServer server)
    {
        if (DRAWING.isEmpty())
            return;
        long now = server.getTickCount();
        var iterator = DRAWING.entrySet().iterator();
        while (iterator.hasNext())
        {
            var entry = iterator.next();
            var player = server.getPlayerList().getPlayer(entry.getKey());
            if (player == null || !player.isAlive())
            {
                iterator.remove();
                continue;
            }
            int elapsed = (int) (now - entry.getValue());
            if (elapsed < TravelAnchorRules.OPENING_TICKS)
            {
                pull(player, TravelAnchorRules.drawing(elapsed));
                continue;
            }
            iterator.remove();
            home(player);
        }
    }

    /** The chain of the way home drawing taut round its holder. */
    private static void pull(ServerPlayer player, float drawn)
    {
        var level = player.level();
        int count = 2 + Math.round(drawn * 8);
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, player.getX(), player.getY() + 0.1, player.getZ(), count, 0.45, 0.05, 0.45, 0.02);
        if (drawn > 0.5F)
            level.sendParticles(ParticleTypes.ENCHANT, player.getX(), player.getY() + 1.2, player.getZ(), count, 0.3, 0.6, 0.3, 0.4);
    }

    private static void home(ServerPlayer player)
    {
        var hold = hold(player);
        var level = hold == null ? null : player.level().getServer().getLevel(hold.dimension());
        if (level == null)
        {
            player.sendOverlayMessage(Component.translatable(MODID + ".travel_anchor.no_hold"));
            return;
        }
        var from = player.position();
        player.level().sendParticles(ParticleTypes.REVERSE_PORTAL, from.x, from.y + 1, from.z, 50, 0.3, 0.8, 0.3, 0.2);
        player.level().playSound(null, from.x, from.y, from.z, SoundEvents.PLAYER_TELEPORT, SoundSource.PLAYERS, 1, 0.7F);

        var spot = SecondHeart.standingSpot(player, level, hold.at());
        player.stopRiding();
        player.teleport(new TeleportTransition(level, spot, Vec3.ZERO, player.getYRot(), player.getXRot(), TeleportTransition.DO_NOTHING));
        player.resetFallDistance();
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, spot.x, spot.y + 1, spot.z, 50, 0.3, 0.8, 0.3, 0.2);
        level.playSound(null, spot.x, spot.y, spot.z, SoundEvents.PLAYER_TELEPORT, SoundSource.PLAYERS, 1, 1.0F);
        player.getCooldowns().addCooldown(new ItemStack(TravelAnchorContent.TRAVEL_ANCHOR), TravelAnchorRules.COOLDOWN_TICKS);
    }
}
