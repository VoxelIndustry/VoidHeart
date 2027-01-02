package net.voxelindustry.voidheart.common.content.research;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.registry.DynamicRegistries;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.common.config.VoidHeartConfig;
import net.voxelindustry.voidheart.common.content.glebe.Allele;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Pays each player for their first encounters with the void's creatures and places, and for each gene their glebes first ripen. A creature counts for every player who hurt it, so nobody in a group
 * loses it to whoever struck last.
 */
public final class Discoveries
{
    private static final float SOUND_VOLUME = 0.6F;
    private static final float SOUND_PITCH  = 0.8F;

    /** The players who hurt each living creature, forgotten with the creature. */
    private static final Map<LivingEntity, Set<UUID>> HURT_BY = new WeakHashMap<>();

    private Discoveries()
    {
    }

    public static void register()
    {
        DynamicRegistries.registerSynced(Discovery.REGISTRY, Discovery.CODEC);
        ServerLivingEntityEvents.AFTER_DAMAGE.register(Discoveries::onHurt);
        ServerLivingEntityEvents.AFTER_DEATH.register(Discoveries::onDeath);
    }

    public static Map<Identifier, Discovery> all(RegistryAccess registries)
    {
        var all = new HashMap<Identifier, Discovery>();
        registries.lookupOrThrow(Discovery.REGISTRY).listElements().forEach(holder -> all.put(holder.key().identifier(), holder.value()));
        return all;
    }

    public static Optional<Map.Entry<Identifier, Discovery>> of(RegistryAccess registries, Discovery.Kind kind, Identifier target)
    {
        return all(registries).entrySet().stream()
                .filter(entry -> entry.getValue().kind() == kind && entry.getValue().target().equals(target))
                .findFirst();
    }

    private static void onHurt(LivingEntity entity, DamageSource source, float baseDamage, float damage, boolean blocked)
    {
        if (source.getEntity() instanceof ServerPlayer player)
            HURT_BY.computeIfAbsent(entity, hurt -> new HashSet<>()).add(player.getUUID());
    }

    private static void onDeath(LivingEntity entity, DamageSource source)
    {
        var players = new HashSet<UUID>();
        var hurt = HURT_BY.remove(entity);
        if (hurt != null)
            players.addAll(hurt);
        if (source.getEntity() instanceof ServerPlayer killer)
            players.add(killer.getUUID());
        // What fights for a player, such as a raised wraith, leaves its kill to them
        if (entity.getLastHurtByPlayer() instanceof ServerPlayer credited)
            players.add(credited.getUUID());
        if (players.isEmpty() || !(entity.level() instanceof ServerLevel level))
            return;

        var target = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
        of(level.registryAccess(), Discovery.Kind.SLAY, target)
                .ifPresent(entry -> players.forEach(player -> credit(level.getServer(), player, entry.getKey(), entry.getValue())));
    }

    /** Pays the player for reaching a kind of place, when some discovery names it. */
    public static void visit(ServerPlayer player, Identifier place)
    {
        visit(player.level().getServer(), player.getUUID(), place);
    }

    /** Pays a player who may be away. */
    public static void visit(MinecraftServer server, UUID player, Identifier place)
    {
        of(server.registryAccess(), Discovery.Kind.VISIT, place).ifPresent(entry -> credit(server, player, entry.getKey(), entry.getValue()));
    }

    /**
     * Pays a gardener for each of these genes that ripened in a strain of theirs for the first time. What to say of them is left to the caller, as several
     * ripen at once.
     *
     * @return the names of those new to them
     */
    public static List<Component> ripened(MinecraftServer server, UUID player, Collection<Allele> genes)
    {
        var fresh = new ArrayList<Component>();
        var all = all(server.registryAccess());
        for (var gene : genes)
        {
            all.forEach((id, discovery) ->
            {
                if (discovery.kind() == Discovery.Kind.RIPEN && discovery.target().equals(gene.id()) && pay(server, player, id, discovery))
                    fresh.add(nameOf(id, discovery));
            });
        }
        var online = fresh.isEmpty() ? null : server.getPlayerList().getPlayer(player);
        if (online != null)
            chime(online);
        return fresh;
    }

    /**
     * Pays a discovery the first time it is made, past the knowledge cap if need be, and says so to the player when they are there.
     *
     * @return whether it was new to them
     */
    public static boolean credit(MinecraftServer server, UUID player, Identifier id, Discovery discovery)
    {
        if (!pay(server, player, id, discovery))
            return false;
        var online = server.getPlayerList().getPlayer(player);
        if (online != null)
        {
            online.sendOverlayMessage(Component.translatable(MODID + ".discovery.remembered", nameOf(id, discovery)));
            chime(online);
        }
        return true;
    }

    private static boolean pay(MinecraftServer server, UUID player, Identifier id, Discovery discovery)
    {
        var data = Knowledge.of(server, player);
        if (!data.discover(id))
            return false;
        data.addInsights(discovery.worth());
        data.addKnowledge(discovery.knowledge(VoidHeartConfig.get().discoveryKnowledgePerWorth));
        KnowledgeState.get(server).setDirty();
        var online = server.getPlayerList().getPlayer(player);
        if (online != null)
            VoidHeart.DISCOVERY_TRIGGER.trigger(online, id);
        return true;
    }

    /** Lets a player hear that something was remembered, and see it in their repository if it is open. */
    private static void chime(ServerPlayer online)
    {
        online.connection.send(new ClientboundSoundPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.AMETHYST_BLOCK_RESONATE), SoundSource.PLAYERS,
                online.getX(), online.getY(), online.getZ(), SOUND_VOLUME, SOUND_PITCH, online.getRandom().nextLong()));
        if (online.containerMenu instanceof KnowledgeRepositoryMenu)
            Knowledge.sendSnapshot(online);
    }

    public static Component nameOf(Identifier id, Discovery discovery)
    {
        return switch (discovery.kind())
        {
            case SLAY -> BuiltInRegistries.ENTITY_TYPE.getValue(discovery.target()).getDescription();
            case VISIT -> Component.translatable("discovery." + id.getNamespace() + "." + id.getPath());
            case RIPEN -> Component.translatable(discovery.target().getNamespace() + ".glebe.allele." + discovery.target().getPath());
        };
    }
}
