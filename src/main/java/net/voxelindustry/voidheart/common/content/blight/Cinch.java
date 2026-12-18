package net.voxelindustry.voidheart.common.content.blight;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The warp crossbow's art: on a left click at the air or a mob, every thread of its wielder's link draws taut at once. Its mobs are dragged together
 * over a fifth of a second, each struck through armor for every other it meets, and held bound a while after. One that won't be dragged stays put, and
 * the others are dragged to it instead. Vanilla sends nothing for a left click at the air, so the client asks with {@link Request}.
 */
public final class Cinch
{
    /** What meeting another mob of the link deals, never shared along it. */
    public static final ResourceKey<DamageType> DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath(MODID, "eclipse_cinch"));

    /** How much of its half width a dragged mob stops short of the middle by, so the bunch closes round it touching. */
    private static final double PACK  = 0.8;
    /** How near two mobs' boxes must come to meet. */
    private static final double MEET  = 0.3;

    /** Each wielder's Cinch while it drags and binds. Not saved: it lasts under two seconds. */
    private static final Map<UUID, Pulling> PULLING = new HashMap<>();

    /** Its wielder asking to draw their link taut. */
    public record Request() implements CustomPacketPayload
    {
        public static final Type<Request> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "cinch"));

        public static final StreamCodec<FriendlyByteBuf, Request> STREAM_CODEC = StreamCodec.unit(new Request());

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    /** The server refused a wielder's Cinch, so their client lets the attack key strike as ever a moment. */
    public record Refused() implements CustomPacketPayload
    {
        public static final Type<Refused> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "cinch_refused"));

        public static final StreamCodec<FriendlyByteBuf, Refused> STREAM_CODEC = StreamCodec.unit(new Refused());

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    /** A mob of the link as Cinch sees it: where it stands, half its width, and whether it won't be dragged. */
    public record Member(Vec3 feet, double halfWidth, boolean unpullable)
    {
    }

    /** Where the mobs are dragged to, and how far out from it the nearest stops. */
    public record Anchor(Vec3 at, double radius)
    {
    }

    private static final class Pulling
    {
        final List<Integer> members;
        final Anchor        anchor;
        final long          start;
        final Set<Long>     met = new HashSet<>();
        /** The game time it last acted at, so a frozen world's ticks drag nothing further. */
        long                acted = -1;

        Pulling(List<Integer> members, Anchor anchor, long start)
        {
            this.members = members;
            this.anchor = anchor;
            this.start = start;
        }
    }

    private Cinch()
    {
    }

    public static void register()
    {
        PayloadTypeRegistry.serverboundPlay().register(Request.TYPE, Request.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Refused.TYPE, Refused.STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Request.TYPE, (request, context) ->
        {
            var player = context.player();
            if (!player.isAlive() || player.isSpectator() || !cinch(player))
                ServerPlayNetworking.send(player, new Refused());
        });
        ServerTickEvents.END_SERVER_TICK.register(Cinch::tick);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> PULLING.clear());
    }

    /** Whether this wielder holds a link Cinch may draw taut now, two of its mobs still living where they stand, on either side. */
    public static boolean canCinch(Player wielder)
    {
        if (!(wielder.getMainHandItem().getItem() instanceof WarpCrossbowItem))
            return false;
        long now = wielder.level().getGameTime();
        var link = wielder.getAttached(EclipseLinks.LINK);
        if (link == null || !link.holds(now) || link.isCinching(now) || now < wielder.getAttachedOrElse(EclipseLinks.CINCH_READY, 0L))
            return false;
        var living = 0;
        for (int id : link.members())
            if (wielder.level().getEntity(id) instanceof LivingEntity member && member.isAlive() && ++living >= 2)
                return true;
        return false;
    }

    /**
     * Draws the wielder's link taut, unless it can't be.
     *
     * @return whether it was
     */
    public static boolean cinch(ServerPlayer wielder)
    {
        if (!canCinch(wielder))
            return false;
        var level = wielder.level();
        long now = level.getGameTime();
        var link = wielder.getAttached(EclipseLinks.LINK);
        var ids = new ArrayList<Integer>();
        var members = new ArrayList<Member>();
        for (int id : link.members())
        {
            if (!(level.getEntity(id) instanceof LivingEntity living) || !living.isAlive())
                continue;
            ids.add(id);
            members.add(new Member(living.position(), living.getBbWidth() / 2, living.getType().builtInRegistryHolder().is(ThrownBlightSpear.UNPULLABLE)));
        }
        if (ids.size() < 2)
            return false;

        var anchor = anchor(members);
        wielder.setAttached(EclipseLinks.LINK, link.cinched(now));
        wielder.setAttached(EclipseLinks.CINCH_READY, now + BlightBalance.CINCH_COOLDOWN_TICKS);
        PULLING.put(wielder.getUUID(), new Pulling(List.copyOf(ids), anchor, now));
        wielder.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
        level.playSound(null, wielder.getX(), wielder.getY(), wielder.getZ(), SoundEvents.CROSSBOW_LOADING_END.value(), SoundSource.PLAYERS, 1, 0.5F);
        level.playSound(null, anchor.at().x, anchor.at().y, anchor.at().z, SoundEvents.CROSSBOW_QUICK_CHARGE_3.value(), SoundSource.PLAYERS, 1.2F, 0.6F);
        return true;
    }

    /** Drags each Cinch's mobs a step, strikes those that meet, binds them once drawn together, and lets them go in time. */
    private static void tick(MinecraftServer server)
    {
        var done = new ArrayList<UUID>();
        for (var entry : PULLING.entrySet())
        {
            var wielder = server.getPlayerList().getPlayer(entry.getKey());
            if (wielder == null || !(wielder.level() instanceof ServerLevel level))
            {
                done.add(entry.getKey());
                continue;
            }
            var pulling = entry.getValue();
            if (pulling.acted == level.getGameTime())
                continue;
            pulling.acted = level.getGameTime();
            long elapsed = level.getGameTime() - pulling.start;
            var members = new ArrayList<LivingEntity>();
            for (int id : pulling.members)
                if (level.getEntity(id) instanceof LivingEntity living && living.isAlive())
                    members.add(living);

            if (elapsed < BlightBalance.CINCH_PULL_TICKS)
            {
                for (var member : members)
                    drag(member, pulling.anchor, (int) (BlightBalance.CINCH_PULL_TICKS - elapsed));
                strikeMeetings(level, wielder, members, pulling.met);
            }
            else if (elapsed < BlightBalance.CINCH_PULL_TICKS + BlightBalance.CINCH_BOUND_TICKS)
            {
                for (var member : members)
                    HarvestWraith.hold(member);
            }
            else
            {
                done.add(entry.getKey());
                if (!members.isEmpty())
                {
                    var at = members.getFirst().position();
                    level.playSound(null, at.x, at.y, at.z, SoundEvents.CROSSBOW_SHOOT, SoundSource.PLAYERS, 0.9F, 1.6F);
                }
            }
        }
        done.forEach(PULLING::remove);
    }

    /** One step of a mob toward where it stops, or held where it stands if it won't be dragged. */
    private static void drag(LivingEntity member, Anchor anchor, int ticksLeft)
    {
        if (!member.getType().builtInRegistryHolder().is(ThrownBlightSpear.UNPULLABLE))
            member.move(MoverType.SELF, step(member.position(), stop(anchor, member.position(), member.getBbWidth() / 2), ticksLeft));
        HarvestWraith.hold(member);
        member.resetFallDistance();
    }

    /** Strikes each two mobs that meet for the first time this Cinch, both of them. */
    private static void strikeMeetings(ServerLevel level, ServerPlayer wielder, List<LivingEntity> members, Set<Long> met)
    {
        Vec3 struck = null;
        for (int i = 0; i < members.size(); i++)
        {
            for (int j = i + 1; j < members.size(); j++)
            {
                var a = members.get(i);
                var b = members.get(j);
                long pair = pair(a.getId(), b.getId());
                if (met.contains(pair) || !meet(a.getBoundingBox(), b.getBoundingBox()))
                    continue;
                met.add(pair);
                a.hurtServer(level, level.damageSources().source(DAMAGE, wielder), BlightBalance.CINCH_DAMAGE);
                b.hurtServer(level, level.damageSources().source(DAMAGE, wielder), BlightBalance.CINCH_DAMAGE);
                struck = a.position().add(b.position()).scale(0.5);
            }
        }
        if (struck != null)
            level.playSound(null, struck.x, struck.y, struck.z, SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.PLAYERS, 1, 0.6F);
    }

    private static long pair(int a, int b)
    {
        return ((long) Math.min(a, b) << 32) | (Math.max(a, b) & 0xFFFFFFFFL);
    }

    /** Where Cinch drags its mobs: to the first that won't be dragged, or else to the middle of them all. */
    public static Anchor anchor(List<Member> members)
    {
        for (var member : members)
            if (member.unpullable())
                return new Anchor(member.feet(), member.halfWidth());
        var sum = Vec3.ZERO;
        for (var member : members)
            sum = sum.add(member.feet());
        return new Anchor(sum.scale(1D / members.size()), 0);
    }

    /**
     * Where a mob stops, on the level ground between it and the anchor: as far out as the anchor's radius and most of its own half width, so the
     * bunch closes round it touching. One already that near stays where it stands.
     */
    public static Vec3 stop(Anchor anchor, Vec3 feet, double halfWidth)
    {
        var away = new Vec3(feet.x - anchor.at().x, 0, feet.z - anchor.at().z);
        double out = anchor.radius() + halfWidth * PACK;
        double length = away.length();
        if (length <= out)
            return feet;
        return new Vec3(anchor.at().x, feet.y, anchor.at().z).add(away.scale(out / length));
    }

    /** The step a mob takes this tick: the rest of the way to where it stops, shared over the ticks left. */
    public static Vec3 step(Vec3 feet, Vec3 stop, int ticksLeft)
    {
        return new Vec3(stop.x - feet.x, 0, stop.z - feet.z).scale(1D / Math.max(1, ticksLeft));
    }

    /** Whether two mobs' boxes come near enough to meet. */
    public static boolean meet(AABB a, AABB b)
    {
        return a.inflate(MEET).intersects(b);
    }
}
