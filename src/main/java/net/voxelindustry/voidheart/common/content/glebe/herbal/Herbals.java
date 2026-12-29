package net.voxelindustry.voidheart.common.content.glebe.herbal;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.voxelindustry.voidheart.common.advancement.Milestone;
import net.voxelindustry.voidheart.common.content.covenant.CovenantBook;
import net.voxelindustry.voidheart.common.content.covenant.CovenantPayloads;
import net.voxelindustry.voidheart.common.content.covenant.Covenants;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Bower;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.GlebeContent;
import net.voxelindustry.voidheart.common.content.glebe.GlebeState;
import net.voxelindustry.voidheart.common.content.glebe.Harmony;
import net.voxelindustry.voidheart.common.content.glebe.Locus;
import net.voxelindustry.voidheart.common.content.glebe.WildStock;
import net.voxelindustry.voidheart.common.content.research.Discoveries;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.UUID;
import java.util.function.BiConsumer;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Every gardener's {@link Herbal}, kept in the overworld's saved data and written as they cut, graft and plant, whether they are there or not. What each
 * writes is sent to them as it is written, and to their covenant mates, who read each other's beside their own for as long as they stand together. Names are
 * read through their whole covenant's Herbals, and stay with everyone who saw them once it parts.
 */
public final class Herbals extends SavedData
{
    public static final SavedDataType<Herbals> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(MODID, "herbals"),
            Herbals::new,
            Codec.unboundedMap(UUIDUtil.STRING_CODEC, HerbalCodecs.HERBAL).xmap(Herbals::new, herbals -> herbals.byPlayer),
            null);

    private final Map<UUID, Herbal> byPlayer = new HashMap<>();
    /** The mates each gardener in the game holds a copy of the Herbals of. Not saved. */
    private final Map<UUID, Set<UUID>> shown = new HashMap<>();

    public Herbals()
    {
    }

    private Herbals(Map<UUID, Herbal> saved)
    {
        byPlayer.putAll(saved);
    }

    public static Herbals get(MinecraftServer server)
    {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public static void register()
    {
        HerbalPayloads.register();
        Covenants.onParting(Herbals::parted);
        Covenants.onRollsChanged(server ->
        {
            var herbals = get(server);
            for (var player : server.getPlayerList().getPlayers())
            {
                herbals.share(player);
                sendNames(player);
            }
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> get(server).shown.remove(handler.getPlayer().getUUID()));
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> joined(handler.getPlayer(), server));
    }

    /** A gardener's Herbal, blank if they never wrote in one. */
    public Herbal of(UUID player)
    {
        return byPlayer.computeIfAbsent(player, any -> new Herbal());
    }

    private static void joined(ServerPlayer player, MinecraftServer server)
    {
        var herbals = get(server);
        var herbal = herbals.opened(server, player.getUUID());
        if (seesHidden(server, player.getUUID()))
            herbal.seeHidden();
        var news = herbal.news();
        if (news != null)
            herbals.tellMates(server, player.getUUID(), news);
        ServerPlayNetworking.send(player, new HerbalPayloads.Written(herbal.whole()));
        herbals.shown.remove(player.getUUID());
        herbals.share(player);
        sendNames(player);
    }

    /** Sends a player who their mates are, if that changed, and the Herbals of those they hold no copy of yet. */
    private void share(ServerPlayer player)
    {
        var server = player.level().getServer();
        var mates = Covenants.matesOf(server, player.getUUID());
        var before = shown.getOrDefault(player.getUUID(), Set.of());
        if (mates.equals(before))
            return;
        shown.put(player.getUUID(), Set.copyOf(mates));
        var names = new LinkedHashMap<UUID, String>();
        mates.forEach(mate -> names.put(mate, CovenantPayloads.nameOf(server, mate)));
        ServerPlayNetworking.send(player, new HerbalPayloads.Mates(names));
        for (var mate : mates)
        {
            if (!before.contains(mate))
                ServerPlayNetworking.send(player, new HerbalPayloads.MateWritten(mate, opened(server, mate).whole()));
        }
    }

    /** Sends what a gardener wrote to every mate in the game who holds a copy of their Herbal. */
    private void tellMates(MinecraftServer server, UUID gardener, Herbal.Page page)
    {
        shown.forEach((viewer, mates) ->
        {
            var online = mates.contains(gardener) ? server.getPlayerList().getPlayer(viewer) : null;
            if (online != null)
                ServerPlayNetworking.send(online, new HerbalPayloads.MateWritten(gardener, page));
        });
    }

    /** A gardener's Herbal, started from what they had planted if nothing was written in it yet, whether they are there or not. */
    private Herbal opened(MinecraftServer server, UUID player)
    {
        if (!byPlayer.containsKey(player))
            begin(server, player);
        return of(player);
    }

    /** Starts a gardener's Herbal from the glebes they had planted before it was kept. */
    private void begin(MinecraftServer server, UUID player)
    {
        var strains = new LinkedHashSet<Genome>();
        for (var level : server.getAllLevels())
        {
            if (GlebeState.growsIn(level))
                strains.addAll(GlebeState.get(level).plantedBy(player));
        }
        if (strains.isEmpty())
            return;
        strains.forEach(strain -> of(player).grow(strain, seesHidden(server, player)));
        setDirty();
    }

    private static boolean seesHidden(MinecraftServer server, UUID player)
    {
        return Knowledge.of(server, player).getCompleted().contains(GlebeContent.HIDDEN_SEED);
    }

    private static void write(MinecraftServer server, UUID player, BiConsumer<Herbal, Boolean> writing)
    {
        var herbals = get(server);
        var herbal = herbals.opened(server, player);
        boolean seesHidden = seesHidden(server, player);
        if (seesHidden)
            herbal.seeHidden();
        writing.accept(herbal, seesHidden);
        herbals.setDirty();
        var news = herbal.news();
        if (news == null)
            return;
        var online = server.getPlayerList().getPlayer(player);
        if (online != null)
            ServerPlayNetworking.send(online, new HerbalPayloads.Written(news));
        herbals.tellMates(server, player, news);
    }

    /** Writes a scion a player cut. */
    public static void cut(ServerPlayer player, Genome strain, Origin origin)
    {
        write(player.level().getServer(), player.getUUID(), (herbal, seesHidden) ->
        {
            if (origin.where() == Origin.Where.HEDGE && origin.mother() != null && origin.father() != null)
                herbal.hedge(origin.mother(), origin.father(), strain, seesHidden);
            else
                herbal.cut(strain, origin, seesHidden);
        });
        if (origin.where() == Origin.Where.HEDGE)
            Milestone.HEDGE_CROSS.reach(player);
        if (origin.where() == Origin.Where.SPORT && origin.shaped() != null)
            Milestone.SHAPED_SPORT.reach(player);
    }

    /** Writes a graft of whoever set the bench to grafting, there or not. */
    public static void grafted(MinecraftServer server, UUID gardener, Genome mother, Genome father, Genome child, @Nullable Allele forced)
    {
        write(server, gardener, (herbal, seesHidden) -> herbal.graft(mother, father, child, forced, seesHidden));
        Milestone.STRAIN_GRAFTED.reach(server, gardener);
    }

    /**
     * Writes a strain a player planted.
     *
     * @param scionName what its scion was called at an anvil, which names a strain nobody named yet; null for none
     */
    public static void planted(ServerPlayer player, Genome strain, @Nullable String scionName)
    {
        write(player.level().getServer(), player.getUUID(), (herbal, seesHidden) -> herbal.grow(strain, seesHidden));
        if (scionName != null && nameOf(player.level().getServer(), player.getUUID(), strain) == null)
            rename(player, strain, scionName);
    }

    /**
     * Writes that a strain a player planted ripened, a sport of it as much as itself, pays them for each gene it is the first to show ripe, and says so,
     * and of any harmony it is the first to show to one who studied how to see it.
     */
    public static void ripened(MinecraftServer server, UUID gardener, Genome strain)
    {
        var fresh = new ArrayList<Harmony.Chord>();
        write(server, gardener, (herbal, seesHidden) ->
        {
            var found = herbal.ripen(strain);
            if (seesHidden)
                fresh.addAll(found);
        });
        Milestone.STRAIN_RIPENED.reach(server, gardener);
        // Asked of the strain rather than of what is new, so one found before this was asked counts as it ripens again
        if (!Harmony.of(strain).isEmpty() && seesHidden(server, gardener))
            Milestone.HARMONY.reach(server, gardener);
        var genes = Discoveries.ripened(server, gardener, Arrays.stream(Locus.values()).map(strain::expressed).toList());
        var lines = new ArrayList<Component>();
        if (!genes.isEmpty())
            lines.add(Component.translatable(MODID + ".discovery.ripened", ComponentUtils.formatList(genes, Component.literal(", "))));
        if (!fresh.isEmpty())
            lines.add(Component.translatable(MODID + ".herbal.harmony.found", ComponentUtils.formatList(
                    fresh.stream().map(chord -> Component.translatable(chord.harmony().nameKey())).toList(), Component.literal(", "))));
        var online = server.getPlayerList().getPlayer(gardener);
        if (online != null && !lines.isEmpty())
            online.sendOverlayMessage(ComponentUtils.formatList(lines, Component.literal(". ")));
    }

    /** Writes that bowers stand round a Trellis a player set, and says so of those that never did before. */
    public static void raised(MinecraftServer server, UUID gardener, Collection<Bower> bowers)
    {
        var fresh = new ArrayList<Bower>();
        write(server, gardener, (herbal, seesHidden) -> fresh.addAll(herbal.raise(bowers)));
        if (!bowers.isEmpty())
            Milestone.BOWER.reach(server, gardener);
        var online = server.getPlayerList().getPlayer(gardener);
        if (online != null && !fresh.isEmpty())
            online.sendOverlayMessage(Component.translatable(MODID + ".herbal.harmony.found", ComponentUtils.formatList(
                    fresh.stream().map(bower -> Component.translatable(bower.nameKey())).toList(), Component.literal(", "))));
    }

    /**
     * Has a note its gardener never wrote turn up by one of their strains of a garden, a page turning for whoever carries the Herbal it is in. False with
     * nothing left to say.
     */
    public static boolean annotate(ServerLevel level, UUID gardener, Collection<Genome> garden)
    {
        var server = level.getServer();
        var wrote = new boolean[1];
        write(server, gardener, (herbal, seesHidden) -> wrote[0] = herbal.annotate(garden, seesHidden, new SplittableRandom(level.getRandom().nextLong())));
        var online = server.getPlayerList().getPlayer(gardener);
        if (wrote[0] && online != null && online.getInventory().contains(stack -> stack.is(GlebeContent.HERBAL)))
            online.connection.send(new ClientboundSoundPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.BOOK_PAGE_TURN), SoundSource.PLAYERS,
                    online.getX(), online.getY(), online.getZ(), 0.6F, 0.7F, level.getRandom().nextLong()));
        return wrote[0];
    }

    /** Whether a gardener or any of their mates has grown a strain. */
    private boolean grewTogether(MinecraftServer server, UUID gardener, Genome strain)
    {
        return of(gardener).grown().containsKey(strain)
               || Covenants.matesOf(server, gardener).stream().anyMatch(mate -> byPlayer.containsKey(mate) && byPlayer.get(mate).grown().containsKey(strain));
    }

    /** Names a strain the player or a mate has grown for them and their covenant, or takes its name back given a blank one. */
    public static void rename(ServerPlayer player, Genome strain, String name)
    {
        var server = player.level().getServer();
        var herbals = get(server);
        var herbal = herbals.of(player.getUUID());
        if (!herbals.grewTogether(server, player.getUUID(), strain))
            return;
        var everyones = herbals.byPlayer.values().stream().map(Herbal::named).toList();
        herbal.name(strain, name, StrainNames.next(server.overworld().getGameTime(), everyones));
        herbals.setDirty();
        sendNames(player);
        for (var mate : Covenants.matesOf(server, player.getUUID()))
        {
            var online = server.getPlayerList().getPlayer(mate);
            if (online != null && online != player)
                sendNames(online);
        }
    }

    /** What a player and their covenant call a strain, or null for one without a name. */
    public static @Nullable String nameOf(MinecraftServer server, UUID player, Genome strain)
    {
        return StrainNames.latest(strain, get(server).given(server, player));
    }

    /** The names a player and their covenant mates gave. */
    private List<Map<Genome, StrainNames.Given>> given(MinecraftServer server, UUID player)
    {
        var given = new ArrayList<Map<Genome, StrainNames.Given>>();
        var covenant = new ArrayList<UUID>();
        covenant.add(player);
        covenant.addAll(Covenants.matesOf(server, player));
        // Asked of one not there, theirs isn't begun: it would then never be from what they planted
        for (var one : covenant)
        {
            if (byPlayer.containsKey(one))
                given.add(byPlayer.get(one).named());
        }
        return given;
    }

    private static void sendNames(ServerPlayer player)
    {
        var server = player.level().getServer();
        ServerPlayNetworking.send(player, new HerbalPayloads.Names(StrainNames.standing(StrainNames.together(get(server).given(server, player.getUUID())))));
    }

    /** Leaves whoever parted, and whoever stayed, with everything as it was called while they were together. */
    private static void parted(MinecraftServer server, CovenantBook.Parting parting)
    {
        var herbals = get(server);
        var everyone = new LinkedHashSet<>(parting.left());
        if (!parting.dissolved())
        {
            everyone.add(parting.owner());
            everyone.addAll(Covenants.matesOf(server, parting.owner()));
        }
        var together = StrainNames.together(everyone.stream().map(player -> herbals.opened(server, player).named()).toList());
        everyone.forEach(player -> herbals.of(player).keep(together));
        herbals.setDirty();
    }

    /** Writes this many strains of any bred gene, grafted from one another, for review. */
    public static void fill(ServerPlayer player, int strains, SplittableRandom random)
    {
        write(player.level().getServer(), player.getUUID(), (herbal, seesHidden) ->
        {
            var grown = new ArrayList<Genome>();
            for (int i = 0; i < strains; i++)
            {
                Genome strain;
                if (i < 4 || random.nextInt(4) == 0)
                {
                    var source = WildStock.Source.values()[random.nextInt(WildStock.Source.values().length)];
                    strain = WildStock.cut(source, random);
                    herbal.cut(strain, Origin.wild(source), seesHidden);
                }
                else
                {
                    var mother = grown.get(random.nextInt(grown.size()));
                    var father = grown.get(random.nextInt(grown.size()));
                    strain = Genome.cross(mother, father, random);
                    herbal.graft(mother, father, strain, null, seesHidden);
                }
                herbal.grow(strain, seesHidden);
                grown.add(strain);
            }
        });
    }

    /** Starts a gardener's Herbal over blank, for review. */
    public static void forget(ServerPlayer player)
    {
        var herbals = get(player.level().getServer());
        herbals.byPlayer.put(player.getUUID(), new Herbal());
        herbals.setDirty();
        var blank = herbals.of(player.getUUID()).whole();
        ServerPlayNetworking.send(player, new HerbalPayloads.Written(blank));
        herbals.tellMates(player.level().getServer(), player.getUUID(), blank);
        sendNames(player);
    }
}
