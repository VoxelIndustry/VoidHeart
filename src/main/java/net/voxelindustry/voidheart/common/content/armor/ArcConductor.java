package net.voxelindustry.voidheart.common.content.armor;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The arc conductor at work. Used from the frame's hotbar, it throws an arc at the mob its wearer looks at, up to {@value ArmorBalance#ARC_REACH} blocks
 * off, which leaps along superfluid threads on to the nearest hostile mobs within {@value ArmorBalance#ARC_LEAP} blocks of the last, striking them all at
 * once. Its harm is its own damage type, in the magic tag, so the Kernacian Dragoon takes it as magic. With nothing to strike it throws nothing and costs
 * nothing.
 * <p>
 * The last arc a wearer threw is kept on them and synced to every client, which draws it from where it ran.
 */
public final class ArcConductor
{
    public static final ResourceKey<DamageType> DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath(MODID, "arc_conductor"));

    /** How much wider than a mob's box the aim reaches, so a mob need not be under the crosshair to the pixel. */
    private static final double AIM_SLACK = 0.5;

    /**
     * An arc thrown: from the frame's hand through each mob struck, in order, when, and the seed of its jag.
     */
    public record Arc(List<Vec3> points, long at, long seed)
    {
        public static final StreamCodec<RegistryFriendlyByteBuf, Arc> STREAM_CODEC = StreamCodec.composite(
                Vec3.STREAM_CODEC.apply(ByteBufCodecs.list()), Arc::points,
                ByteBufCodecs.VAR_LONG, Arc::at,
                ByteBufCodecs.VAR_LONG, Arc::seed,
                Arc::new);
    }

    public static final AttachmentType<Arc> ARC = AttachmentRegistry.create(Identifier.fromNamespaceAndPath(MODID, "armor_arc"),
            builder -> builder.syncWith(Arc.STREAM_CODEC, AttachmentSyncPredicate.all()));

    private ArcConductor()
    {
    }

    /** Loads the class, so its attachment is registered with the rest at startup. */
    public static void register()
    {
    }

    /**
     * Throws the arc, if the frame has one working, the charge to pay for it, a mob in sight and it hasn't just thrown.
     *
     * @return whether it struck
     */
    public static boolean fire(ServerPlayer player)
    {
        var worn = ArmorWear.worn(player);
        if (worn == null || worn.phase() != WornArmor.Phase.WORN || !ArmorWear.load(player).arc())
            return false;
        var level = player.level();
        long now = level.getGameTime();
        var last = player.getAttached(ARC);
        if (last != null && now - last.at() < ArmorBalance.ARC_COOLDOWN_TICKS)
            return false;

        var first = aimedAt(player);
        if (first == null || ArmorWear.charge(player) < ArmorBalance.ARC_DRAIN)
        {
            level.playSound(null, player.getX(), player.getY() + 1.5, player.getZ(), SoundEvents.DISPENSER_FAIL, SoundSource.PLAYERS, 0.6F, 1.6F);
            return false;
        }

        var candidates = level.getEntitiesOfClass(LivingEntity.class, first.getBoundingBox().inflate(ArmorBalance.ARC_LEAP * ArmorBalance.ARC_TARGETS),
                entity -> entity != first && strikable(player, entity) && hostile(player, entity));
        var byId = new java.util.HashMap<Integer, LivingEntity>();
        byId.put(first.getId(), first);
        var points = new ArrayList<ArcChain.Point>();
        for (var candidate : candidates)
        {
            byId.put(candidate.getId(), candidate);
            points.add(point(candidate));
        }
        var chain = ArcChain.run(point(first), points, ArmorBalance.ARC_TARGETS, ArmorBalance.ARC_LEAP,
                (from, to) -> clear(level, byId.get(from.id()), byId.get(to.id())));

        // Struck all at once, so none is spared by the others falling first
        var source = level.damageSources().source(DAMAGE, player);
        var path = new ArrayList<Vec3>();
        path.add(hand(player));
        for (var point : chain)
        {
            var mob = byId.get(point.id());
            path.add(middle(mob));
            mob.hurtServer(level, source, ArmorBalance.ARC_DAMAGE);
        }
        ArmorWear.draw(player, ArmorBalance.ARC_DRAIN);
        player.setAttached(ARC, new Arc(List.copyOf(path), now, level.getRandom().nextLong()));

        level.playSound(null, player.getX(), player.getY() + 1.5, player.getZ(), SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 0.6F, 1.7F);
        var end = path.getLast();
        level.playSound(null, end.x, end.y, end.z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1, 0.6F);
        return true;
    }

    /** The nearest mob along the wearer's look, within reach and in plain sight. */
    private static @Nullable LivingEntity aimedAt(ServerPlayer player)
    {
        var level = player.level();
        var eye = player.getEyePosition();
        var look = player.getViewVector(1);
        var end = eye.add(look.scale(ArmorBalance.ARC_REACH));
        var wall = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        double wallDistance = wall.getType() == HitResult.Type.MISS ? ArmorBalance.ARC_REACH : wall.getLocation().distanceTo(eye);
        double nearest = wallDistance;

        LivingEntity aimed = null;
        var search = player.getBoundingBox().expandTowards(look.scale(ArmorBalance.ARC_REACH)).inflate(AIM_SLACK + 1);
        for (var entity : level.getEntitiesOfClass(LivingEntity.class, search, entity -> strikable(player, entity)))
        {
            var box = entity.getBoundingBox().inflate(AIM_SLACK);
            // A mob pressed up against the frame holds the eye inside its box, which a clip from there never finds
            var hit = box.contains(eye) ? java.util.Optional.of(eye) : box.clip(eye, end);
            if (hit.isEmpty())
                continue;
            double distance = hit.get().distanceTo(eye);
            if (distance < nearest && inSight(level, player, eye, end, entity, wallDistance))
            {
                nearest = distance;
                aimed = entity;
            }
        }
        return aimed;
    }

    /**
     * Whether the slack around a mob's box doesn't reach it through a wall: its real box lies before the wall along the look, or, aimed at only
     * through the slack, nothing stands between the eye and its middle.
     */
    private static boolean inSight(ServerLevel level, ServerPlayer player, Vec3 eye, Vec3 end, LivingEntity entity, double wallDistance)
    {
        var box = entity.getBoundingBox();
        if (box.contains(eye))
            return true;
        var real = box.clip(eye, end);
        if (real.isPresent())
            return real.get().distanceTo(eye) <= wallDistance;
        var hit = level.clip(new ClipContext(eye, middle(entity), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        return hit.getType() == HitResult.Type.MISS;
    }

    /** What an arc can strike at all: living, not its wearer nor any player, not their pet, and not a stand. */
    private static boolean strikable(Player player, LivingEntity entity)
    {
        if (entity == player || !entity.isAlive() || entity instanceof Player || entity instanceof ArmorStand || entity.isInvulnerable())
            return false;
        return !(entity instanceof OwnableEntity owned) || owned.getOwner() != player;
    }

    /** What an arc leaps on to: only what means harm, a hostile mob or one after the wearer. */
    private static boolean hostile(Player player, LivingEntity entity)
    {
        return entity instanceof Enemy || entity instanceof Mob mob && mob.getTarget() == player;
    }

    private static boolean clear(ServerLevel level, LivingEntity from, LivingEntity to)
    {
        var hit = level.clip(new ClipContext(middle(from), middle(to), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, from));
        return hit.getType() == HitResult.Type.MISS;
    }

    private static ArcChain.Point point(LivingEntity entity)
    {
        var middle = middle(entity);
        return new ArcChain.Point(entity.getId(), middle.x, middle.y, middle.z);
    }

    private static Vec3 middle(LivingEntity entity)
    {
        return entity.position().add(0, entity.getBbHeight() / 2, 0);
    }

    /** Where the arc leaves the frame: its right hand, held out a little. */
    public static Vec3 hand(Player player)
    {
        var right = Vec3.directionFromRotation(0, player.yBodyRot + 90);
        return player.position().add(0, player.getBbHeight() * 0.55, 0).add(right.scale(player.getBbWidth() * 0.6));
    }
}
