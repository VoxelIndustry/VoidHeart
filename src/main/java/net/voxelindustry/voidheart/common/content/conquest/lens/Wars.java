package net.voxelindustry.voidheart.common.content.conquest.lens;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.conquest.ConquestRewards;
import net.voxelindustry.voidheart.common.content.conquest.last.LastCall;
import net.voxelindustry.voidheart.common.content.conquest.portal.ConquestCoreTile;
import net.voxelindustry.voidheart.common.content.conquest.portal.GateBalance;
import net.voxelindustry.voidheart.common.content.conquest.portal.Gates;
import net.voxelindustry.voidheart.common.content.conquest.portal.Homecoming;
import net.voxelindustry.voidheart.common.content.conquest.war.Aid;
import net.voxelindustry.voidheart.common.content.conquest.war.Report;
import net.voxelindustry.voidheart.common.content.conquest.war.War;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSpec;
import net.voxelindustry.voidheart.common.content.covenant.CovenantPayloads;
import net.voxelindustry.voidheart.common.content.covenant.Covenants;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Stream;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The wars being fought, as many a player as their tables have daylight for, stepped once a second while whoever it belongs to or a mate of theirs is in
 * the game, wherever its portals are. Mates may open portals of their own onto one. Those fought through a portal are saved, those started by command are not.
 */
public final class Wars extends SavedData
{
    private static final int    TICKS_A_SECOND = 20;
    /** How far off the horn at a landing is heard blowing, toward its portal, and how loud. */
    private static final double HORN_AWAY      = 13;
    private static final float  HORN_VOLUME    = 64;

    public static final Codec<Wars> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            // A player had one war at most once, kept by itself
            Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.withAlternative(Waged.CODEC.listOf(), Waged.CODEC, List::of)).fieldOf("wars").forGetter(Wars::kept),
            Codec.LONG.fieldOf("last").forGetter(wars -> wars.last)
    ).apply(instance, Wars::new));

    public static final SavedDataType<Wars> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(MODID, "conquest_wars"), Wars::new, CODEC, null);

    private static @Nullable Wars current;

    /** Each player's, the oldest first. */
    private final Map<UUID, List<Waged>> byOwner = new HashMap<>();
    private       long                   last;

    public Wars()
    {
        this(Map.of(), 0);
    }

    private Wars(Map<UUID, List<Waged>> byOwner, long last)
    {
        byOwner.forEach((owner, wars) -> this.byOwner.put(owner, new ArrayList<>(wars.stream().map(waged -> waged.of(owner)).toList())));
        this.last = last;
    }

    private Map<UUID, List<Waged>> kept()
    {
        var kept = new HashMap<UUID, List<Waged>>();
        byOwner.forEach((owner, wars) ->
        {
            var through = wars.stream().filter(Waged::through).toList();
            if (!through.isEmpty())
                kept.put(owner, through);
        });
        return kept;
    }

    public static void load(MinecraftServer server)
    {
        current = server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public static void unload()
    {
        current = null;
    }

    /** Starts a war no portal leads to in place of every other of a player's, for review. */
    public static Waged start(UUID owner, WorldSpec spec, ReviewArmy army)
    {
        current.byOwner.remove(owner);
        return startBeside(owner, spec, army);
    }

    /** Starts one beside those a player is in. */
    public static Waged startBeside(UUID owner, WorldSpec spec, ReviewArmy army)
    {
        return current.put(owner, new Waged(++current.last, spec, army));
    }

    /** Opens a portal's war on a world adrift near a player. */
    public static Waged start(UUID owner, Adrift.Drifting world, Waged.Gate gate, long hold)
    {
        return current.put(owner, new Waged(++current.last, world, gate, hold));
    }

    /** Opens another portal onto a war already on, which then passes what all of them do. */
    public static void join(MinecraftServer server, Waged waged, Waged.Gate gate)
    {
        waged.join(gate);
        current.setDirty();
        gate.by().ifPresent(by -> tell(server, waged, Component.translatable(MODID + ".conquest.joined", CovenantPayloads.nameOf(server, by))));
    }

    /** Closes one of the portals a war is fought through, which goes on through the others. */
    public static void part(MinecraftServer server, Waged waged, GlobalPos core)
    {
        waged.part(core);
        current.setDirty();
        tell(server, waged, Component.translatable(MODID + ".conquest.parted"));
    }

    /** Those of a player and their mates another portal could be opened onto, each until its world is being hauled in. */
    public static List<Waged> joinable(MinecraftServer server, UUID player)
    {
        return Stream.concat(Stream.of(player), Covenants.matesOf(server, player).stream().sorted()).flatMap(owner -> allOf(owner).stream())
                .filter(waged -> waged.through() && waged.counts() && !waged.haul().begun()).toList();
    }

    /** Those of others a player has a portal of their own open onto. */
    public static List<Waged> joinedBy(UUID player)
    {
        return current == null ? List.of() : current.byOwner.values().stream().flatMap(List::stream)
                .filter(waged -> !waged.owner().equals(player) && waged.through(player)).sorted(Comparator.comparingLong(Waged::id)).toList();
    }

    private Waged put(UUID owner, Waged waged)
    {
        var wars = byOwner.computeIfAbsent(owner, id -> new ArrayList<>());
        wars.removeIf(other -> !other.counts());
        wars.add(waged.of(owner));
        setDirty();
        return waged;
    }

    /** A player's wars, the oldest first. */
    public static List<Waged> allOf(UUID owner)
    {
        return current == null ? List.of() : List.copyOf(current.byOwner.getOrDefault(owner, List.of()));
    }

    /** The oldest of a player's wars. */
    public static @Nullable Waged of(UUID owner)
    {
        return allOf(owner).stream().findFirst().orElse(null);
    }

    /** The one fought through a portal, by its core. */
    public static @Nullable Waged at(UUID owner, GlobalPos core)
    {
        return allOf(owner).stream().filter(waged -> waged.through(core)).findFirst().orElse(null);
    }

    /** The one that pays into a hold. */
    public static @Nullable Waged payingInto(UUID owner, long hold)
    {
        return allOf(owner).stream().filter(waged -> waged.through() && waged.hold() == hold).findFirst().orElse(null);
    }

    /**
     * @param payer whose tables keep what it costs
     * @return whether it was cast: the land takes it now and what it costs was kept, which is then spent
     */
    public static boolean cast(MinecraftServer server, UUID payer, Waged waged, Aid aid, int territory)
    {
        var war = waged.war();
        if (territory < 0 || territory >= war.plan().size() || war.taking(territory) != Aid.Taking.TAKES)
            return false;
        return AdriftWorlds.change(server, payer, (adrift, now) -> adrift.aid().spend(aid)) && war.cast(aid, territory);
    }

    public static boolean stop(UUID owner)
    {
        if (current == null || current.byOwner.remove(owner) == null)
            return false;
        current.setDirty();
        return true;
    }

    private static void stop(Waged waged)
    {
        var wars = current.byOwner.get(waged.owner());
        if (wars == null || !wars.remove(waged))
            return;
        if (wars.isEmpty())
            current.byOwner.remove(waged.owner());
        current.setDirty();
    }

    /** Loses a world whose last portal is gone: one that was won is gone for good with nothing hauled, and another drifts near in its place. */
    public static void letGo(MinecraftServer server, Waged waged)
    {
        if (waged.fought())
            return;
        if (waged.won())
            AdriftWorlds.change(server, waged.owner(), (adrift, now) -> adrift.letGo(waged.number(), now));
        stop(waged);
    }

    /** Gives up a war still being fought, as its landing falling would. */
    public static void lose(MinecraftServer server, Waged waged)
    {
        if (!waged.fought())
            return;
        waged.war().lose();
        end(server, waged);
        current.setDirty();
    }

    public static void tick(MinecraftServer server)
    {
        if (current == null || current.byOwner.isEmpty() || server.getTickCount() % TICKS_A_SECOND != 0)
            return;
        for (var owner : List.copyOf(current.byOwner.keySet()))
            allOf(owner).forEach(waged -> partStrangers(server, waged));
        for (var owner : List.copyOf(current.byOwner.keySet()))
            if (minded(server, owner))
                for (var waged : allOf(owner))
                {
                    run(server, waged, waged.pace());
                    if (waged.haul().over() || waged.war().outcome() == War.Outcome.LOST && waged.over() > GateBalance.TOLD_AFTER_SECONDS)
                        stop(waged);
                }
        current.setDirty();
    }

    /** Closes the portals of whoever is no mate of its owner any more, all but the last it is fought through. */
    private static void partStrangers(MinecraftServer server, Waged waged)
    {
        for (var gate : waged.gates())
            if (waged.gates().size() > 1 && gate.by().filter(by -> !Covenants.allied(server, by, waged.owner())).isPresent())
            {
                part(server, waged, gate.core());
                gate.by().map(server.getPlayerList()::getPlayer).ifPresent(by -> by.sendSystemMessage(Component.translatable(MODID + ".conquest.parted.stranger")));
            }
    }

    public static void run(MinecraftServer server, Waged waged, int seconds)
    {
        change(server, waged, () -> waged.run(seconds));
    }

    /** Steeps the whole of a world so far at once, for review. */
    public static void overrun(MinecraftServer server, Waged waged, double share)
    {
        change(server, waged, () -> waged.war().overrun(share));
    }

    private static void change(MinecraftServer server, Waged waged, Runnable change)
    {
        var war = waged.war();
        boolean fought = waged.fought();
        boolean out = war.championOut();
        boolean fell = war.championFell();
        int warned = war.warnings();
        int told = war.chronicle().size();
        change.run();
        String people = war.plan().spec().people().name().toLowerCase(Locale.ROOT);
        if (!out && war.championOut())
            tell(server, waged, Component.translatable(MODID + ".conquest.champion_out", Component.translatable(MODID + ".conquest.report.champion_rose." + people)));
        if (!fell && war.championFell() && waged.through())
        {
            var slayers = waged.slayers();
            tell(server, waged, player -> Component.translatable(MODID + ".conquest.champion_down" + (slayers.contains(player.getUUID()) ? "" : ".of_mates"),
                    Component.translatable(MODID + ".conquest.champion_down." + people)));
        }
        if (war.warnings() > warned && waged.fought())
            blow(server, waged);
        if (waged.through())
            reward(server, waged.owner(), war, told, !fell && war.championFell());
        if (fought && !waged.fought())
            end(server, waged);
        if (waged.haul().owes())
            give(server, waged);
        Homecoming.bring(server, waged);
    }

    private static void reward(MinecraftServer server, UUID owner, War war, int told, boolean championFell)
    {
        if (war.heldShare() > 0)
            ConquestRewards.landHeld(server, owner);
        if (championFell)
            ConquestRewards.championFell(server, owner);
        if (war.chronicle().subList(told, war.chronicle().size()).stream().anyMatch(report -> report.kind() == Report.Kind.STORM_HELD))
            ConquestRewards.stormHeld(server, owner);
    }

    /** Has a world that was won hauled in once all its land still owes lies in the hold, whether its portals are loaded or not. */
    public static boolean haul(MinecraftServer server, Waged waged)
    {
        if (!waged.callHaul())
            return false;
        Homecoming.bring(server, waged);
        current.setDirty();
        return true;
    }

    /** Its chains go out, now that its land owes nothing. */
    public static void throwChains(MinecraftServer server, Waged waged)
    {
        waged.haul().begin();
        tell(server, waged, Component.translatable(MODID + ".conquest.haul.begun"));
    }

    private static void give(MinecraftServer server, Waged waged)
    {
        var owner = waged.owner();
        waged.haul().give();
        Homecoming.leave(server, waged);
        for (var gate : waged.gates())
            if (Gates.reach(server, gate.core()) instanceof ConquestCoreTile core)
                core.hauled();
        AdriftWorlds.change(server, owner, (adrift, now) -> adrift.letGo(waged.number(), now));
        LastCall.hauled(server, owner, waged.war().plan().spec());
        ConquestRewards.hauled(server, owner, waged.war().plan().spec());
        tell(server, waged, Component.translatable(MODID + ".conquest.haul.done"));
    }

    /** Sends the world against its landing, enough to outweigh whoever stands there so many times over, for review. */
    public static boolean storm(MinecraftServer server, Waged waged, double weight)
    {
        var done = new boolean[1];
        change(server, waged, () -> done[0] = waged.war().sendStorm(weight));
        return done[0];
    }

    /** Sends the world's champion out, or fells it where it stands, for review. */
    public static boolean champion(MinecraftServer server, Waged waged, boolean falls, boolean near)
    {
        var done = new boolean[1];
        change(server, waged, () -> done[0] = falls ? waged.war().fellChampion() : waged.war().sendOutChampion(near));
        return done[0];
    }

    private static void tell(MinecraftServer server, Waged of, Component told)
    {
        tell(server, of, player -> told);
    }

    /** Tells of a war, naming its world first where its owner is in more than one. */
    private static void tell(MinecraftServer server, Waged of, Function<ServerPlayer, Component> told)
    {
        var world = Component.translatable(MODID + ".adrift.land." + of.war().plan().spec().land().name().toLowerCase(Locale.ROOT));
        boolean several = allOf(of.owner()).size() > 1;
        eachOf(server, of.owner(), player ->
                player.sendSystemMessage(several ? Component.translatable(MODID + ".conquest.of_world", world, told.apply(player)) : told.apply(player)));
    }

    private static void eachOf(MinecraftServer server, UUID owner, Consumer<ServerPlayer> each)
    {
        server.getPlayerList().getPlayers().stream().filter(player -> Covenants.allied(server, player.getUUID(), owner)).forEach(each);
    }

    /** Warns whoever's war it is that their landing may fall, by a horn they hear wherever they are, from toward the nearest portal onto it. */
    private static void blow(MinecraftServer server, Waged waged)
    {
        tell(server, waged, Component.translatable(MODID + ".conquest.storm"));
        var horn = BuiltInRegistries.SOUND_EVENT.wrapAsHolder(VoidHeartSounds.CONQUEST_HORN);
        long seed = server.overworld().getRandom().nextLong();
        eachOf(server, waged.owner(), player ->
        {
            var way = waged.gates().stream().filter(gate -> gate.core().dimension() == player.level().dimension())
                    .map(gate -> Vec3.atCenterOf(gate.core().pos()).subtract(player.position())).min(Comparator.comparingDouble(Vec3::length)).orElse(Vec3.ZERO);
            var from = player.position().add(way.length() > HORN_AWAY ? way.scale(HORN_AWAY / way.length()) : way);
            player.connection.send(new ClientboundSoundPacket(horn, SoundSource.NEUTRAL, from.x, from.y, from.z, HORN_VOLUME, 1, seed));
        });
    }

    private static boolean minded(MinecraftServer server, UUID owner)
    {
        var players = server.getPlayerList();
        return players.getPlayer(owner) != null || Covenants.matesOf(server, owner).stream().anyMatch(mate -> players.getPlayer(mate) != null);
    }

    private static void end(MinecraftServer server, Waged waged)
    {
        if (!waged.through())
            return;
        var owner = waged.owner();
        boolean won = waged.war().outcome() == War.Outcome.WON;
        AdriftWorlds.change(server, owner, (adrift, now) ->
        {
            if (won)
                adrift.setConquests(adrift.conquests() + 1);
            else
                adrift.throwBack(waged.number(), waged.war().past().told(waged.account()));
            return won;
        });
        tell(server, waged, Component.translatable(MODID + (won ? ".conquest.won" : ".conquest.lost")));
        if (won)
            ConquestRewards.taken(server, owner, waged.war().plan().spec());
    }

    public static void clear()
    {
        if (current != null)
            current.byOwner.clear();
    }
}
