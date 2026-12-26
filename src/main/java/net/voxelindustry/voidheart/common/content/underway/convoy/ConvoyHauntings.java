package net.voxelindustry.voidheart.common.content.underway.convoy;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.voxelindustry.voidheart.common.advancement.Milestone;
import net.voxelindustry.voidheart.common.content.blight.BlessedContraptionItem;
import net.voxelindustry.voidheart.common.content.blight.Blueprints;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.content.underway.convoy.FormingPlace.Walker;
import net.voxelindustry.voidheart.common.content.underway.convoy.HauntClock.Event;
import net.voxelindustry.voidheart.common.content.underway.convoy.HauntClock.Phase;
import net.voxelindustry.voidheart.common.content.underway.convoy.pylon.ContravoidField;
import net.voxelindustry.voidheart.common.content.underway.convoy.pylon.ContravoidFields;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;
import net.voxelindustry.voidheart.common.world.underway.ConvoyHaunt;
import net.voxelindustry.voidheart.common.world.underway.ConvoyHaunts;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

import static net.voxelindustry.voidheart.VoidHeart.MODID;
import static net.voxelindustry.voidheart.common.content.underway.convoy.ConvoyBalance.*;

/**
 * Runs every haunt that holds a player or still remembers one: ticks its {@link HauntClock}, sounds its whistles to those inside, lets darkness fall
 * where the convoy will form, raises the {@link ArmoredConvoy} and takes it away again. Nothing of it is saved: a convoy left standing when the world
 * closes is gone when it opens, and its haunt's clock starts over.
 */
public final class ConvoyHauntings
{
    private static final Map<ServerLevel, Map<String, Haunting>> LEVELS = new WeakHashMap<>();
    /** A whistle is sent to each player from this far toward where it comes from, so it is heard from that way at the loudness asked. */
    private static final double WHISTLE_OFFSET = 12;
    private static final float WHISTLE_PITCH = 1.0F;
    private static final double MOVING = 0.02;

    /** What is known of one haunt while anyone is in it, or was lately. */
    public static final class Haunting
    {
        final ConvoyHaunt haunt;
        final HauntClock clock = new HauntClock();
        final List<ServerPlayer> inside = new ArrayList<>();
        /** Those who worked it by command, who count as inside it whatever their game mode. */
        final Set<UUID> reviewers = new HashSet<>();
        @Nullable ArmoredConvoy convoy;
        int formAt = -1;
        int formHeading = 1;
        long lastActive;

        Haunting(ConvoyHaunt haunt)
        {
            this.haunt = haunt;
        }

        public ConvoyHaunt haunt()
        {
            return haunt;
        }

        public HauntClock clock()
        {
            return clock;
        }

        public @Nullable ArmoredConvoy convoy()
        {
            return convoy;
        }
    }

    private ConvoyHauntings()
    {
    }

    public static void register()
    {
        ServerTickEvents.END_LEVEL_TICK.register(ConvoyHauntings::tick);
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> LEVELS.clear());
    }

    /** @return whether a convoy is one this level's haunts raised and still keep, which every other is not and goes */
    static boolean owns(ServerLevel level, ArmoredConvoy convoy)
    {
        var haunt = convoy.haunt();
        var haunting = haunt == null ? null : hauntings(level).get(haunt.id());
        return haunting != null && haunting.convoy == convoy;
    }

    /** @return the haunting of the haunt a player stands in, started if need be, or null when they stand in none */
    public static @Nullable Haunting at(ServerLevel level, ServerPlayer player)
    {
        if (level.dimension() != VoidDaedalus.WORLD_KEY)
            return null;
        var haunt = ConvoyHaunts.at(level.getSeed(), player.getBlockX(), player.getBlockY(), player.getBlockZ());
        if (haunt == null)
            return null;
        var haunting = hauntings(level).computeIfAbsent(haunt.id(), id -> new Haunting(haunt));
        haunting.lastActive = level.getGameTime();
        return haunting;
    }

    /** Has a player who works a haunt by command count as inside it, so it runs for them in creative. */
    public static void review(Haunting haunting, ServerPlayer player)
    {
        haunting.reviewers.add(player.getUUID());
    }

    private static Map<String, Haunting> hauntings(ServerLevel level)
    {
        return LEVELS.computeIfAbsent(level, key -> new HashMap<>());
    }

    private static void tick(ServerLevel level)
    {
        // A frozen world's clocks stand still with it
        if (level.dimension() != VoidDaedalus.WORLD_KEY || !level.tickRateManager().runsNormally())
            return;
        var hauntings = hauntings(level);
        hauntings.values().forEach(haunting -> haunting.inside.clear());
        long seed = level.getSeed();
        long now = level.getGameTime();
        if (level.getDifficulty() != Difficulty.PEACEFUL)
        {
            for (var player : level.players())
            {
                if (!player.isAlive() || player.isSpectator())
                    continue;
                var haunt = ConvoyHaunts.at(seed, player.getBlockX(), player.getBlockY(), player.getBlockZ());
                if (haunt == null)
                    continue;
                var haunting = hauntings.computeIfAbsent(haunt.id(), id -> new Haunting(haunt));
                if (!player.isCreative() || haunting.reviewers.contains(player.getUUID()))
                    haunting.inside.add(player);
            }
        }

        var it = hauntings.values().iterator();
        while (it.hasNext())
        {
            var haunting = it.next();
            if (!haunting.inside.isEmpty())
                haunting.lastActive = now;
            run(level, haunting, now);
            if (haunting.clock.phase() == Phase.QUIET && haunting.inside.isEmpty() && now - haunting.lastActive > MEMORY)
                it.remove();
        }
    }

    private static void run(ServerLevel level, Haunting haunting, long now)
    {
        var clock = haunting.clock;
        boolean canForm = true;
        OptionalInt place = OptionalInt.empty();
        if (clock.phase() == Phase.QUIET && !haunting.inside.isEmpty())
        {
            var spheres = ContravoidFields.in(level).stream().map(ContravoidField::sphere).toList();
            place = FormingPlace.pick(haunting.haunt.covered(spheres), walkers(haunting));
            canForm = place.isPresent();
        }
        var event = clock.tick(!haunting.inside.isEmpty(), canForm, now);
        switch (event)
        {
            case WHISTLE_FAR -> whistle(haunting, place, FAR_VOLUME);
            case WHISTLE_NEAR -> whistle(haunting, place, NEAR_VOLUME);
            case WHISTLE_CLOSE -> whistle(haunting, place, CLOSE_VOLUME);
            case DARKEN -> darken(level, haunting, place.orElseThrow());
            case ASSEMBLE -> assemble(level, haunting);
            case HUNT -> {
                if (haunting.convoy != null)
                    haunting.convoy.hunt();
            }
            case COME_APART -> {
                if (haunting.convoy != null)
                    haunting.convoy.comeApart();
            }
            case GONE -> {
                if (haunting.convoy != null)
                    haunting.convoy.discard();
                haunting.convoy = null;
                haunting.formAt = -1;
            }
            case NONE -> {
            }
        }
        if (clock.phase().isPresent())
            keepDark(level, haunting);
    }

    private static List<Walker> walkers(Haunting haunting)
    {
        var walkers = new ArrayList<Walker>();
        for (var player : haunting.inside)
        {
            // A player counted in by their block may stand just past a closed end, where they count as at that end
            double along = haunting.haunt.along(player.getX(), player.getZ());
            if (along < 0)
            {
                double[] in = haunting.haunt.clamp(player.getX(), player.getZ(), 0);
                along = Math.max(0, haunting.haunt.along(in[0], in[1]));
            }
            int[] step = haunting.haunt.heading(along);
            var moved = player.getKnownMovement();
            double down = moved.x * step[0] + moved.z * step[1];
            walkers.add(new Walker(along, Math.abs(down) < MOVING ? 0 : (int) Math.signum(down)));
        }
        return walkers;
    }

    /** Each player hears it from where it will form, or from the far end of the haunt while nowhere is free, quiet when far off and loud when close. */
    private static void whistle(Haunting haunting, OptionalInt place, float volume)
    {
        var sound = BuiltInRegistries.SOUND_EVENT.wrapAsHolder(VoidHeartSounds.ARMORED_CONVOY_WHISTLE);
        var haunt = haunting.haunt;
        for (var player : haunting.inside)
        {
            double along = haunt.along(player.getX(), player.getZ());
            double from = place.isPresent() ? place.getAsInt() : (along < haunt.length() / 2 ? haunt.length() : 0);
            double[] source = haunt.point(from);
            double dx = source[0] - player.getX(), dz = source[1] - player.getZ();
            double away = Math.max(1e-3, Math.hypot(dx, dz));
            double reach = Math.min(away, WHISTLE_OFFSET);
            player.connection.send(new ClientboundSoundPacket(sound, SoundSource.HOSTILE, player.getX() + dx / away * reach, player.getEyeY(), player.getZ() + dz / away * reach,
                    volume, WHISTLE_PITCH, player.getRandom().nextLong()));
        }
    }

    private static void darken(ServerLevel level, Haunting haunting, int place)
    {
        haunting.formAt = place;
        // It forms facing whoever is nearest, so it comes on toward them
        double nearest = Double.MAX_VALUE;
        for (var walker : walkers(haunting))
        {
            double away = Math.abs(walker.along() - place);
            if (away < nearest)
            {
                nearest = away;
                haunting.formHeading = walker.along() > place ? 1 : -1;
            }
        }
        var fields = ContravoidFields.in(level);
        for (var player : haunting.inside)
        {
            if (!ContravoidField.anyReaches(fields, player.getX(), player.getEyeY(), player.getZ(), 0))
                player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, DARKNESS_TICKS + DARKENING + ASSEMBLING, 0, false, false));
        }
        double[] at = haunting.haunt.point(place);
        level.sendParticles(ParticleTypes.SQUID_INK, at[0], haunting.haunt.feetY() + 2, at[1], 80, 3, 2, 3, 0.02);
    }

    private static void assemble(ServerLevel level, Haunting haunting)
    {
        var convoy = VoidHeartEntities.ARMORED_CONVOY.create(level, EntitySpawnReason.MOB_SUMMONED);
        if (convoy == null || haunting.formAt < 0)
            return;
        convoy.form(haunting.haunt, haunting.formAt + 0.5, haunting.formHeading);
        haunting.convoy = convoy;
        convoy.huntAmong(haunting.inside);
        level.addFreshEntity(convoy);
        haunting.inside.forEach(ConvoyHauntings::recall);
        level.playSound(null, convoy.getX(), convoy.getY(), convoy.getZ(), VoidHeartSounds.ARMORED_CONVOY_ASSEMBLE, SoundSource.HOSTILE, 3, 0.8F);
    }

    /** While it stands, darkness lies on everyone in its haunt, and it hunts them. */
    private static void keepDark(ServerLevel level, Haunting haunting)
    {
        if (haunting.convoy != null)
        {
            if (haunting.convoy.isRemoved())
            {
                // Something took it away, as a kill command: the haunt lets it go
                haunting.convoy = null;
                haunting.clock.banish();
                return;
            }
            haunting.convoy.huntAmong(haunting.inside);
        }
        if (level.getGameTime() % DARKNESS_RENEW != 0)
            return;
        var fields = ContravoidFields.in(level);
        for (var player : haunting.inside)
        {
            // A field holds its dark back
            if (!ContravoidField.anyReaches(fields, player.getX(), player.getEyeY(), player.getZ(), 0))
                player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, DARKNESS_TICKS, 0, false, false));
        }
    }

    /** Whoever first meets the convoy, formed round them or struck by it, thinks of what might hold it off. */
    static void recall(ServerPlayer player)
    {
        if (!Knowledge.of(player.level().getServer(), player.getUUID()).knowsBlueprint(Blueprints.CONTRAVOID_PYLON)
            && BlessedContraptionItem.learn(player, Blueprints.CONTRAVOID_PYLON))
            player.sendSystemMessage(Component.translatable(MODID + ".contravoid_pylon.recalled"));
    }

    /** Breaks a haunt's convoy apart, if one stands, and sets its clock back to nothing, for review. */
    public static void banish(Haunting haunting)
    {
        var convoy = haunting.convoy;
        if (haunting.clock.banish() == Event.COME_APART && convoy != null && convoy.stage() != ArmoredConvoy.Stage.COMING_APART)
            convoy.comeApart();
    }

    /** Breaks a convoy apart as a Contravoid field rises round it, and sets its haunt's clock back to nothing. */
    static void banish(ServerLevel level, ArmoredConvoy convoy)
    {
        var haunt = convoy.haunt();
        var haunting = haunt == null ? null : hauntings(level).get(haunt.id());
        if (haunting != null && haunting.convoy == convoy && haunting.clock.banish() == Event.COME_APART)
        {
            convoy.comeApart();
            Milestone.CONVOY_BANISHED.reach(haunting.inside);
        }
    }

    /** @return the haunting of every haunt in a level that is running, for review */
    public static Map<String, Haunting> running(ServerLevel level)
    {
        return Map.copyOf(hauntings(level));
    }
}
