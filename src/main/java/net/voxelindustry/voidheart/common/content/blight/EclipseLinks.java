package net.voxelindustry.voidheart.common.content.blight;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The crossbow blight's links, kept on each wielder: its bolts stitch the mobs they strike together, and damage any of them takes runs out to the rest
 * at a share, never passed on again. A link comes apart once its time is up, or once two of its mobs stand too far apart.
 */
public final class EclipseLinks
{
    public static final AttachmentType<EclipseLink> LINK = AttachmentRegistry.create(
            Identifier.fromNamespaceAndPath(MODID, "eclipse_link"),
            builder -> builder.syncWith(EclipseLink.STREAM_CODEC, AttachmentSyncPredicate.all()));

    /** The game time a wielder may next draw their link taut, see {@link Cinch}, synced to them alone so their client asks only then. Not saved. */
    public static final AttachmentType<Long> CINCH_READY = AttachmentRegistry.create(
            Identifier.fromNamespaceAndPath(MODID, "cinch_ready"),
            builder -> builder.syncWith(ByteBufCodecs.VAR_LONG, AttachmentSyncPredicate.targetOnly()));

    /** Damage shared along a link, which is never shared again. */
    public static final ResourceKey<DamageType> SHARE = ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath(MODID, "eclipse_share"));

    private EclipseLinks()
    {
    }

    public static void register()
    {
        ServerTickEvents.END_SERVER_TICK.register(EclipseLinks::tick);
    }

    /** Something stitched a mob as a bolt does, keeping the link the warp crossbow's if it already is. */
    public static void struck(ServerPlayer wielder, LivingEntity target)
    {
        var link = wielder.getAttachedOrElse(LINK, EclipseLink.NONE);
        struck(wielder, target, link.warp() && !link.isOver(wielder.level().getGameTime()));
    }

    /** A wielder's bolt struck a mob, the warp crossbow's or the void one's. */
    public static void struck(ServerPlayer wielder, LivingEntity target, boolean warp)
    {
        if (!target.isAlive() || ThrownBlightSpear.isSpared(target, wielder))
            return;
        var link = wielder.getAttachedOrElse(LINK, EclipseLink.NONE);
        wielder.setAttached(LINK, link.struck(target.getId(), wielder.level().getGameTime(), warp));
    }

    /**
     * A threaded mob lost this much health, after its armor and with a killing blow included: each other mob of its link takes a share. Called from
     * {@code MixinLivingEntityEclipseShare}, where the damage is applied.
     *
     * @param overkill what a killing blow did past the health it had, which a warp link runs on too
     */
    public static void shareFrom(ServerLevel level, LivingEntity hurt, DamageSource source, float lost, float overkill)
    {
        if (lost <= 0 || source.is(SHARE) || source.is(Cinch.DAMAGE))
            return;
        // What kills outright, as /kill or the void below the world does, has no blow worth running on past the health it took
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || !Float.isFinite(overkill))
            overkill = 0;
        long now = level.getGameTime();
        for (var wielder : level.players())
        {
            var link = wielder.getAttached(LINK);
            if (link == null || !link.contains(hurt.getId()) || !link.holds(now))
                continue;
            // Stretched since the last tick, it comes apart before anything runs along it
            if (EclipseLink.isStretched(link.members().stream().map(level::getEntity).filter(member -> member != null).map(member -> member.position()).toList()))
            {
                wielder.removeAttached(LINK);
                continue;
            }
            float share = link.shareOf(lost, overkill);
            for (int id : link.othersThan(hurt.getId()))
                if (level.getEntity(id) instanceof LivingEntity other && other.isAlive())
                    other.hurtServer(level, level.damageSources().source(SHARE, wielder), share);
            // Read again: a member may have died of its share and been let go meanwhile
            wielder.setAttached(LINK, wielder.getAttachedOrElse(LINK, link).shared(hurt.getId(), now));
        }
    }

    /** Lets go of members gone from the world, and comes apart once its time is up or it is stretched too far. */
    private static void tick(MinecraftServer server)
    {
        for (var wielder : server.getPlayerList().getPlayers())
        {
            var link = wielder.getAttached(LINK);
            if (link == null)
                continue;
            var level = wielder.level();
            long now = level.getGameTime();
            var kept = link;
            var places = new ArrayList<Vec3>();
            for (int id : link.members())
            {
                if (level.getEntity(id) instanceof LivingEntity member && member.isAlive())
                    places.add(member.position());
                else
                    kept = kept.without(id);
            }
            if (kept.isOver(now) || EclipseLink.isStretched(places))
                wielder.removeAttached(LINK);
            else if (kept != link)
                wielder.setAttached(LINK, kept);
        }
    }
}
