package net.voxelindustry.voidheart.common.content.glebe.herbal;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.voxelindustry.voidheart.common.content.covenant.CovenantBook;
import net.voxelindustry.voidheart.common.content.covenant.Covenants;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.GlebeContent;
import net.voxelindustry.voidheart.common.content.glebe.GlebeState;
import net.voxelindustry.voidheart.common.content.glebe.Harmony;
import net.voxelindustry.voidheart.common.content.glebe.WildStock;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.UUID;
import java.util.function.BiConsumer;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Every gardener's {@link Herbal}, kept in the overworld's saved data and written as they cut, graft and plant, whether they are there or not. What each
 * writes is sent to them as it is written. Names are read through their whole covenant's Herbals, and stay with everyone who saw them once it parts.
 */
public final class Herbals extends SavedData
{
    public static final SavedDataType<Herbals> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(MODID, "herbals"),
            Herbals::new,
            Codec.unboundedMap(UUIDUtil.STRING_CODEC, HerbalCodecs.HERBAL).xmap(Herbals::new, herbals -> herbals.byPlayer),
            null);

    private final Map<UUID, Herbal> byPlayer = new HashMap<>();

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
        Covenants.onRollsChanged(server -> server.getPlayerList().getPlayers().forEach(Herbals::sendNames));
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
        herbal.news();
        ServerPlayNetworking.send(player, new HerbalPayloads.Written(herbal.whole()));
        sendNames(player);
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
        var online = server.getPlayerList().getPlayer(player);
        if (news != null && online != null)
            ServerPlayNetworking.send(online, new HerbalPayloads.Written(news));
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
    }

    /** Writes a graft of whoever set the bench to grafting, there or not. */
    public static void grafted(MinecraftServer server, UUID gardener, Genome mother, Genome father, Genome child, @Nullable Allele forced)
    {
        write(server, gardener, (herbal, seesHidden) -> herbal.graft(mother, father, child, forced, seesHidden));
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
     * Writes that a strain a player planted ripened, a sport of it as much as itself, and says of any harmony it is the first to show that it does, to
     * one who studied how to see it.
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
        var online = server.getPlayerList().getPlayer(gardener);
        if (online != null && !fresh.isEmpty())
            online.sendOverlayMessage(Component.translatable(MODID + ".herbal.harmony.found", ComponentUtils.formatList(
                    fresh.stream().map(chord -> Component.translatable(chord.harmony().nameKey())).toList(), Component.literal(", "))));
    }

    /** Names a strain the player has grown for them and their covenant, or takes its name back given a blank one. */
    public static void rename(ServerPlayer player, Genome strain, String name)
    {
        var server = player.level().getServer();
        var herbals = get(server);
        var herbal = herbals.of(player.getUUID());
        if (!herbal.grown().containsKey(strain))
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
        ServerPlayNetworking.send(player, new HerbalPayloads.Written(herbals.of(player.getUUID()).whole()));
        sendNames(player);
    }
}
