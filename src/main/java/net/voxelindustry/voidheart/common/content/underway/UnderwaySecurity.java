package net.voxelindustry.voidheart.common.content.underway;

import net.voxelindustry.voidheart.common.content.underway.security.WalkersGait;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.voxelindustry.voidheart.common.content.crystal.CrystalHabit;
import net.voxelindustry.voidheart.common.content.underway.security.UnderwayUnitSpawner;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;
import net.voxelindustry.voidheart.common.world.underway.UnderwayFort;
import net.voxelindustry.voidheart.common.world.underway.UnderwayLevels;
import net.voxelindustry.voidheart.common.world.underway.UnderwayMaterial;
import net.voxelindustry.voidheart.common.world.underway.UnderwayPlans;
import net.voxelindustry.voidheart.common.world.underway.UnderwayProp;
import net.voxelindustry.voidheart.common.world.underway.UnderwayRoomKind;
import net.voxelindustry.voidheart.common.world.underway.UnderwayRuin;
import net.voxelindustry.voidheart.common.world.underway.UnderwaySection;
import net.voxelindustry.voidheart.common.world.underway.UnderwayStroke;
import net.voxelindustry.voidheart.common.world.underway.UnderwayUnitKind;
import org.jspecify.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;
import net.minecraft.server.level.ServerPlayer;
import net.voxelindustry.voidheart.common.content.research.Discoveries;
import net.voxelindustry.voidheart.common.content.research.DiscoveryPlaces;

/**
 * The state of every section of the Underway that something happened to, and what that state does to the world: lamps, cabinets, klaxons, doors, and the word given to whoever stands there.
 * <p>
 * Lamps tell a section's state at a glance: steady red while it only watches, strobing red while its alarm sounds, warm once it has power, and dark once nothing is left to guard it. While an alarm sounds in a section with power, its armoured doors are held shut.
 * <p>
 * A sealed fort never lost its power, so its sections are live and wide awake with no cell.
 */
public class UnderwaySecurity extends SavedData
{
    /** A section of the fort under a district. */
    public record Key(int x, int z, UnderwaySection section)
    {
        /** @return the section holding a block of the Daedalus, or null above the Underway or between two districts */
        public static @Nullable Key at(int blockX, int blockY, int blockZ)
        {
            if (blockY > UnderwayLevels.TOP_Y || !DistrictPos.isInsideDistrict(blockX, blockZ))
                return null;
            var district = DistrictPos.at(blockX, blockZ);
            return new Key(district.x(), district.z(), UnderwaySection.at(blockY));
        }

        public static @Nullable Key at(BlockPos pos)
        {
            return at(pos.getX(), pos.getY(), pos.getZ());
        }

        public DistrictPos district()
        {
            return new DistrictPos(x, z);
        }
    }

    private record Entry(int x, int z, int section, boolean cell, long charge, CrystalHabit cellHabit, int wake, int alarm, List<Integer> destroyed, List<Integer> stripped,
                         UnderwayParty party, int blown)
    {
        static final Codec<Entry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.fieldOf("x").forGetter(Entry::x),
                Codec.INT.fieldOf("z").forGetter(Entry::z),
                Codec.INT.fieldOf("section").forGetter(Entry::section),
                Codec.BOOL.fieldOf("cell").forGetter(Entry::cell),
                Codec.LONG.fieldOf("charge").forGetter(Entry::charge),
                CrystalHabit.CODEC.optionalFieldOf("cell_habit", CrystalHabit.NONE).forGetter(Entry::cellHabit),
                Codec.INT.fieldOf("wake").forGetter(Entry::wake),
                Codec.INT.fieldOf("alarm").forGetter(Entry::alarm),
                Codec.INT.listOf().fieldOf("destroyed").forGetter(Entry::destroyed),
                Codec.INT.listOf().optionalFieldOf("stripped", List.of()).forGetter(Entry::stripped),
                UnderwayParty.CODEC.optionalFieldOf("party", UnderwayParty.NONE).forGetter(Entry::party),
                Codec.INT.optionalFieldOf("blown", 0).forGetter(Entry::blown)
        ).apply(instance, Entry::new));
    }


    public static final Codec<UnderwaySecurity> CODEC = Entry.CODEC.listOf().fieldOf("sections").codec().xmap(UnderwaySecurity::new, UnderwaySecurity::entries);

    public static final SavedDataType<UnderwaySecurity> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(MODID, "underway_security"), UnderwaySecurity::new, CODEC, null);

    private static final SectionState UNTOUCHED = new SectionState();
    private static final int SECTIONS = UnderwaySection.values().length;
    /** How far the word of a section's state carries past its district. */
    private static final int HEARD = 8;
    private static final UnderwayProp[] CEILING_LAMPS = { UnderwayProp.EMERGENCY_LAMP, UnderwayProp.EMERGENCY_LAMP_ALARM, UnderwayProp.EMERGENCY_LAMP_DARK, UnderwayProp.CEILING_LAMP_LIT };
    private static final UnderwayProp[] WALL_LAMPS = { UnderwayProp.EMERGENCY_WALL_LAMP, UnderwayProp.EMERGENCY_WALL_LAMP_ALARM, UnderwayProp.WALL_LAMP, UnderwayProp.WALL_LAMP_LIT };
    private static final UnderwayProp[] CABINETS = { UnderwayProp.BREAKER_CABINET, UnderwayProp.BREAKER_CABINET_LIVE };
    /** How often the machinery round the players is looked over, and so how many beats a hum's round is cut into. */
    private static final int HUM_STEP = 20;
    private static final int HUM_PHASES = SecurityBalance.HUM_EVERY / HUM_STEP;

    private final Map<Key, SectionState> sections = new HashMap<>();
    /**
     * Whoever a searchlight caught in each section, each known to the whole section until the game time given, so a party is hunted together rather
     * than only its last caught. Not saved: a restart loses sight of them.
     */
    private final Map<Key, Map<UUID, Long>> spotted = new HashMap<>();
    /** Whom each section's Marshal marked, the whole section turning on them. Not saved: a restart lifts every mark. */
    private final Map<Key, MarshalMark> marks = new HashMap<>();
    private final Queue<ChunkPos> loaded = new ArrayDeque<>();

    public UnderwaySecurity()
    {
    }

    private UnderwaySecurity(List<Entry> entries)
    {
        for (var entry : entries)
        {
            if (entry.section() < 0 || entry.section() >= SECTIONS)
                continue;
            var state = new SectionState(entry.cell(), entry.charge(), entry.cellHabit(), SectionState.Wake.of(entry.wake()), entry.alarm(), entry.destroyed(),
                    entry.stripped(), entry.party());
            state.blow(entry.blown());
            sections.put(new Key(entry.x(), entry.z(), UnderwaySection.of(entry.section())), state);
        }
    }

    private List<Entry> entries()
    {
        return sections.entrySet().stream().filter(entry -> !entry.getValue().isBlank()).map(entry ->
        {
            var key = entry.getKey();
            var state = entry.getValue();
            return new Entry(key.x(), key.z(), key.section().ordinal(), state.hasCell(), state.charge(), state.cellHabit(), state.wake().ordinal(), state.alarm(), state.destroyed(),
                    state.stripped(), state.party(), state.blown());
        }).toList();
    }

    /** @return the security of the Daedalus, or null in any other dimension */
    public static @Nullable UnderwaySecurity of(ServerLevel level)
    {
        return level.dimension() == VoidDaedalus.WORLD_KEY ? level.getDataStorage().computeIfAbsent(TYPE) : null;
    }

    public static void tickLevel(ServerLevel level)
    {
        var security = of(level);
        if (security != null)
            security.tick(level);
    }

    public static void chunkLoaded(ServerLevel level, ChunkPos chunk)
    {
        var security = of(level);
        // Blocks are set a tick later, once the chunk is fully part of the level
        if (security != null)
            security.loaded.add(chunk);
    }

    private static UnderwayFort fort(ServerLevel level, Key key)
    {
        return UnderwayPlans.fort(level.getSeed(), key.district());
    }

    private SectionState peek(Key key)
    {
        return sections.getOrDefault(key, UNTOUCHED);
    }

    private SectionState touch(Key key)
    {
        setDirty();
        return sections.computeIfAbsent(key, missing -> new SectionState());
    }

    public boolean hasCell(Key key)
    {
        return peek(key).hasCell();
    }

    public long charge(Key key)
    {
        return peek(key).charge();
    }

    public boolean isLive(ServerLevel level, Key key)
    {
        var state = peek(key);
        return state.isLive() || !state.isBlown() && fort(level, key).ruin() == UnderwayRuin.SEALED;
    }

    /** @return whether a blown fuse holds the section's board dead, so its mounted machinery stands idle and its eyes are blind */
    public boolean isBlown(Key key)
    {
        return peek(key).isBlown();
    }

    /**
     * Blows a Breaker Fuse in the section's cabinet: the power goes for {@link SecurityBalance#FUSE_BLOWN_TICKS}, its alarm and lockdown drop and whoever a
     * searchlight caught is lost. The walking units that woke stay awake.
     *
     * @return why it was refused, or null once it blew
     */
    public @Nullable String blowFuse(ServerLevel level, Key key)
    {
        // A sealed fort's board was never wired to fuse, its power its own
        if (fort(level, key).ruin() == UnderwayRuin.SEALED)
            return "sealed_fuse";
        if (peek(key).isBlown())
            return "blown";
        if (!isLive(level, key))
            return "dark_fuse";
        touch(key).blow(SecurityBalance.FUSE_BLOWN_TICKS);
        spotted.remove(key);
        refresh(level, key, null);
        tell(level, key, "blown", SoundEvents.BEACON_DEACTIVATE, 0.4F);
        return null;
    }

    public boolean isAlarmed(Key key)
    {
        return peek(key).isAlarmed();
    }

    /** @return whether the section's armoured doors are held shut: it has power and its alarm sounds */
    public boolean isLockedDown(ServerLevel level, Key key)
    {
        return peek(key).isAlarmed() && isLive(level, key);
    }

    /** @return whether a unit of that section is awake, given whether it runs on the emergency circuit */
    public boolean isAwake(ServerLevel level, Key key, boolean emergency)
    {
        return peek(key).isAwake(emergency) || fort(level, key).ruin() == UnderwayRuin.SEALED;
    }

    public boolean isSecured(ServerLevel level, Key key)
    {
        return peek(key).isSecured(fort(level, key).unitCount(key.section()));
    }

    /** Whether the section had units to fall and all of them have, which a section posted with none never counts as. */
    public boolean isSilenced(ServerLevel level, Key key)
    {
        int units = fort(level, key).unitCount(key.section());
        return units > 0 && peek(key).isSecured(units);
    }

    public int destroyedCount(Key key)
    {
        return peek(key).destroyed().size();
    }

    public boolean isDestroyed(Key key, int unit)
    {
        return peek(key).destroyed().contains(unit);
    }

    /** @return the section's units that are wrecks, by their place in the fort's list */
    public List<Integer> wrecks(Key key)
    {
        return peek(key).destroyed();
    }

    /**
     * Strips a wreck of the section for its rubrum, once the section is secured: before then a fitter may still need it.
     *
     * @return whether it was a wreck left to strip, which it no longer is
     */
    public boolean strip(ServerLevel level, Key key, int unit)
    {
        if (!isSecured(level, key) || !peek(key).destroyed().contains(unit) || peek(key).stripped().contains(unit))
            return false;
        return touch(key).strip(unit);
    }

    public boolean isStripped(Key key, int unit)
    {
        return peek(key).stripped().contains(unit);
    }

    /** Sets a cell in the section's cabinet, which wakes all of its security and locks it down if the cell holds any charge. */
    public void insertCell(ServerLevel level, Key key, long charge)
    {
        insertCell(level, key, charge, CrystalHabit.NONE);
    }

    /** Sets a cell with a habit in the cabinet, which keeps the habit to hand it back with the cell. */
    public void insertCell(ServerLevel level, Key key, long charge, CrystalHabit habit)
    {
        var state = touch(key);
        boolean wasLive = state.isLive();
        state.insert(charge, habit);
        boolean woke = state.isLive() && !wasLive;
        boolean secured = woke && isSecured(level, key);
        if (secured)
            state.standDown();
        refresh(level, key, null);
        if (!woke)
            return;
        if (!secured)
            shutDoors(level, key, null, 0);
        tell(level, key, secured ? "live_secured" : "live", SoundEvents.BEACON_ACTIVATE, 0.7F);
    }

    /** @return the habit of the cell in the section's cabinet */
    public CrystalHabit cellHabit(Key key)
    {
        return peek(key).cellHabit();
    }

    /** @return how full a section's cell is, from 0 to 1. A sealed fort's power never runs low. */
    public float fill(ServerLevel level, Key key)
    {
        if (fort(level, key).ruin() == UnderwayRuin.SEALED)
            return 1;
        return Math.clamp(peek(key).charge() / (float) net.voxelindustry.voidheart.common.energy.storage.RubrumBalance.CELL_CAPACITY, 0, 1);
    }

    /** Burns more of a section's cell at once, as its Stoker does while it fights. A sealed fort's has none to burn. */
    public void burn(ServerLevel level, Key key, long amount)
    {
        if (!peek(key).isLive())
            return;
        if (touch(key).burn(amount))
        {
            refresh(level, key, null);
            tell(level, key, "spent", SoundEvents.BEACON_DEACTIVATE, 0.5F);
        }
    }

    /** @return the charge left in the cell taken out of the section's cabinet */
    public long removeCell(ServerLevel level, Key key)
    {
        var state = touch(key);
        boolean wasLive = state.isLive();
        long left = state.remove();
        refresh(level, key, null);
        if (wasLive)
            tell(level, key, "dark", SoundEvents.BEACON_DEACTIVATE, 0.7F);
        return left;
    }

    /** Sounds a section's alarm, or keeps it sounding. It wakes the emergency circuit, and locks down a section with power. Nothing answers in a section already secured. */
    public void raiseAlarm(ServerLevel level, Key key)
    {
        // A blown board has nothing left to sound with
        if (isSecured(level, key) || peek(key).isBlown())
            return;
        var state = touch(key);
        boolean wasAlarmed = state.isAlarmed();
        state.raiseAlarm();
        if (wasAlarmed)
            return;
        refresh(level, key, null);
        boolean locked = isLive(level, key);
        if (locked)
            shutDoors(level, key, null, 0);
        tell(level, key, locked ? "lockdown" : "alarm", SoundEvents.BELL_RESONATE, 1.6F);
    }

    /** Answers a broken tripwire: the grating of a pit close by drops, the doors around shut, and the alarm sounds. */
    public void trip(ServerLevel level, Key key, BlockPos wire)
    {
        releasePit(level, key, wire);
        shutDoors(level, key, wire, SecurityBalance.TRIPWIRE_DOOR_REACH);
        raiseAlarm(level, key);
    }

    /** Tells the whole section where someone is, for a while. */
    public void spot(ServerLevel level, Key key, Player player)
    {
        spotted.computeIfAbsent(key, any -> new HashMap<>()).put(player.getUUID(), level.getGameTime() + SecurityBalance.SPOTTED_TICKS);
        // Reported, a wearer of Walker's gait loses their cover a while
        WalkersGait.reveal(player);
        raiseAlarm(level, key);
    }

    /**
     * A section's Marshal marks whom it signalled: the whole section turns on them.
     *
     * @return whether it marked them, which chaff round them prevents
     */
    public boolean mark(ServerLevel level, Key key, Player player)
    {
        if (JamFields.hides(level, player))
            return false;
        marks.put(key, marks.getOrDefault(key, MarshalMark.NONE).signalled(player.getUUID(), level.getGameTime()));
        WalkersGait.reveal(player);
        raiseAlarm(level, key);
        return true;
    }

    /** The mark passes to whoever struck the section's Marshal. */
    public void markStruck(ServerLevel level, Key key, Player player)
    {
        if (JamFields.hides(level, player))
            return;
        marks.put(key, marks.getOrDefault(key, MarshalMark.NONE).struck(player.getUUID(), level.getGameTime()));
        WalkersGait.reveal(player);
    }

    /** The section's Marshal still sees whom it marked, which keeps the mark from fading. */
    public void markSeen(ServerLevel level, Key key, Player player)
    {
        var mark = marks.get(key);
        if (mark != null && !JamFields.hides(level, player))
        {
            marks.put(key, mark.seen(player.getUUID(), level.getGameTime()));
            WalkersGait.reveal(player);
        }
    }

    /** The section's Marshal fell, and its mark with it. */
    public void unmark(Key key)
    {
        marks.remove(key);
    }

    /** @return whom the section's Marshal marked, while the mark holds and they can still be hunted, or null */
    public @Nullable Player marked(ServerLevel level, Key key)
    {
        var mark = marks.get(key);
        if (mark == null || level.getDifficulty() == Difficulty.PEACEFUL)
            return null;
        if (!mark.holds(level.getGameTime()))
        {
            marks.remove(key);
            return null;
        }
        var player = level.getPlayerByUUID(mark.marked());
        // Chaff round them hides them from the mark while it hangs
        return player != null && player.isAlive() && !player.isCreative() && !player.isSpectator() && !JamFields.hides(level, player) ? player : null;
    }

    /**
     * A section's Marshal calls its reserve: the next of its waves, as a newcomer would bring it, stood up out of sight. A Fitter comes among it only
     * when there are wrecks for it to rebuild.
     *
     * @return the units of the wave called, by their index, or nothing once the reserve is spent or the section secured
     */
    public List<Integer> callReserve(ServerLevel level, Key key)
    {
        var fort = fort(level, key);
        var party = peek(key).party();
        if (isSecured(level, key) || party.waves() >= fort.waveCount(key.section()))
            return List.of();
        var wave = new ArrayList<>(fort.wave(key.section(), party.waves()));
        if (peek(key).destroyed().isEmpty())
            wave.removeIf(index -> fort.unit(index).kind() == UnderwayUnitKind.FITTER);
        touch(key).party(party.called(wave));
        return wave;
    }

    /** @return the nearest to that place of those a searchlight of the section caught lately and who can still be hunted */
    public @Nullable Player spotted(ServerLevel level, Key key, net.minecraft.world.phys.Vec3 near)
    {
        return spotted(level, key, near, player -> true);
    }

    /** @return the nearest to that place of those a searchlight of the section caught lately, can still be hunted, and pass the filter */
    public @Nullable Player spotted(ServerLevel level, Key key, net.minecraft.world.phys.Vec3 near, java.util.function.Predicate<Player> filter)
    {
        var seen = spotted.get(key);
        // Nothing hunts in peaceful, whoever was caught
        if (seen == null || level.getDifficulty() == Difficulty.PEACEFUL)
            return null;
        long now = level.getGameTime();
        seen.values().removeIf(until -> now > until);
        if (seen.isEmpty())
        {
            spotted.remove(key);
            return null;
        }
        Player nearest = null;
        for (var id : seen.keySet())
        {
            var player = level.getPlayerByUUID(id);
            if (player != null && player.isAlive() && !player.isCreative() && !player.isSpectator() && filter.test(player)
                && (nearest == null || player.distanceToSqr(near) < nearest.distanceToSqr(near)))
                nearest = player;
        }
        return nearest;
    }

    /** Records a unit as a wreck, for good unless a fitter rebuilds it. */
    public void destroyed(ServerLevel level, Key key, int unit)
    {
        var fort = fort(level, key);
        // A wave's machine left standing from before the section was reset no longer counts toward it
        if (fort.isWaveUnit(unit) && !peek(key).party().stood().contains(unit))
            return;
        var state = touch(key);
        if (!state.destroy(unit))
            return;
        state.withdrawIfCleared(fort.unitCount(key.section()));
        secureIfCleared(level, key, state);
    }

    /** @return who has come into a section and what of its reserve they brought */
    public UnderwayParty party(Key key)
    {
        return peek(key).party();
    }

    /**
     * Someone comes into a section. The first finds it as it was built; each newcomer after, while it is not secured, calls its next wave, a Fitter
     * among it only when there are wrecks for it to rebuild.
     *
     * @return the units of the wave called, by their index, still to stand up
     */
    public List<Integer> arrive(ServerLevel level, Key key, UUID player)
    {
        var fort = fort(level, key);
        var party = peek(key).party();
        if (!party.bringsWave(player, isSecured(level, key), fort.waveCount(key.section())))
        {
            if (!party.arrivals().contains(player))
                touch(key).party(party.arrive(player));
            return List.of();
        }
        var wave = new ArrayList<>(fort.wave(key.section(), party.waves()));
        if (peek(key).destroyed().isEmpty())
            wave.removeIf(index -> fort.unit(index).kind() == UnderwayUnitKind.FITTER);
        touch(key).party(party.arrive(player).called(wave));
        return wave;
    }

    /** @return the sections whose called waves still owe units, with those units */
    public Map<Key, java.util.Set<Integer>> owed()
    {
        var owed = new HashMap<Key, java.util.Set<Integer>>();
        sections.forEach((key, state) ->
        {
            if (!state.party().owed().isEmpty())
                owed.put(key, state.party().owed());
        });
        return owed;
    }

    /** An owed unit of a wave stood up at its post. */
    public void stoodUp(Key key, int unit)
    {
        var state = touch(key);
        state.party(state.party().stoodUp(unit));
    }

    /** An owed unit of a wave will never come, its post taken. */
    public void withdraw(ServerLevel level, Key key, int unit)
    {
        var state = touch(key);
        state.party(state.party().withdrawn(unit));
        secureIfCleared(level, key, state);
    }

    private void secureIfCleared(ServerLevel level, Key key, SectionState state)
    {
        int units = fort(level, key).unitCount(key.section());
        if (units == 0 || !state.isSecured(units))
            return;
        state.standDown();
        refresh(level, key, null);
        // Remembered first, so the word that the section is secured is what stays on screen
        level.players().stream().filter(player -> inSection(player, key)).forEach(player -> Discoveries.visit(player, DiscoveryPlaces.SECURED_SECTION));
        tell(level, key, "secured", SoundEvents.NOTE_BLOCK_BELL.value(), 0.6F);
    }

    /** Puts a wreck back to work, as a fitter does: the unit stands again where it was posted. */
    public boolean rebuild(ServerLevel level, Key key, int unit)
    {
        var state = sections.get(key);
        if (state == null || !state.restore(unit))
            return false;
        setDirty();
        UnderwayUnitSpawner.post(level, key.district(), unit);
        return true;
    }

    /** Forgets everything that happened to a section, for review. Its wrecks stay wrecks in the world. */
    public void reset(ServerLevel level, Key key)
    {
        // What is loaded turns back now, and the rest as its chunks load
        sections.remove(key);
        spotted.remove(key);
        marks.remove(key);
        setDirty();
        refresh(level, key, null);
    }

    private void tick(ServerLevel level)
    {
        // A chunk that loads is brought to what is saved for its sections, even when nothing is: a section whose state was
        // forgotten or lost while the chunk was away must not keep showing it
        for (var chunk = loaded.poll(); chunk != null; chunk = loaded.poll())
        {
            DistrictPos last = null;
            for (int corner = 0; corner < 4; corner++)
            {
                int x = (corner & 1) == 0 ? chunk.getMinBlockX() : chunk.getMaxBlockX();
                int z = (corner & 2) == 0 ? chunk.getMinBlockZ() : chunk.getMaxBlockZ();
                if (!DistrictPos.isInsideDistrict(x, z) || DistrictPos.at(x, z).equals(last))
                    continue;
                last = DistrictPos.at(x, z);
                for (var section : UnderwaySection.values())
                    refresh(level, new Key(last.x(), last.z(), section), chunk);
            }
        }
        long time = level.getGameTime();
        if (time % HUM_STEP == 0)
            hum(level, time);
        for (var entry : sections.entrySet())
        {
            var state = entry.getValue();
            if (state.isBlown())
            {
                setDirty();
                if (state.tickBlown())
                {
                    refresh(level, entry.getKey(), null);
                    if (isLive(level, entry.getKey()))
                        tell(level, entry.getKey(), "restored", SoundEvents.BEACON_ACTIVATE, 0.8F);
                }
            }
            if (state.isAlarmed())
            {
                state.tick();
                setDirty();
                if (!state.isAlarmed())
                {
                    refresh(level, entry.getKey(), null);
                    tell(level, entry.getKey(), "calm", SoundEvents.BELL_BLOCK, 0.5F);
                }
                else if (time % SecurityBalance.KLAXON_EVERY == 0)
                    klaxon(level, entry.getKey(), time / SecurityBalance.KLAXON_EVERY % 2 == 0);
            }
            if (!state.isLive())
                continue;
            setDirty();
            if (state.drain())
            {
                refresh(level, entry.getKey(), null);
                tell(level, entry.getKey(), "spent", SoundEvents.BEACON_DEACTIVATE, 0.5F);
            }
        }
    }

    /**
     * Sounds the machinery of every live section round each player in the Underway: the cabinet hums and the boilers, dynamos and pumps throb, each on a
     * beat of its own once every {@link SecurityBalance#HUM_EVERY}, so a section with power sounds apart from a dark one. A machine that is gone is quiet.
     */
    private void hum(ServerLevel level, long time)
    {
        int phase = (int) (time / HUM_STEP % HUM_PHASES);
        var heard = new HashMap<BlockPos, SoundEvent>();
        for (var player : level.players())
        {
            var near = player.blockPosition();
            var key = Key.at(near);
            if (key == null)
                continue;
            var fort = fort(level, key);
            var frame = fort.frame();
            for (var spot : fort.props())
            {
                var sound = humOf(spot.prop());
                if (sound == null)
                    continue;
                var pos = new BlockPos(frame.x(spot.along(), spot.across()), spot.y(), frame.z(spot.along(), spot.across()));
                if (Math.floorMod(pos.hashCode(), HUM_PHASES) != phase || heard.containsKey(pos) || !pos.closerThan(near, SecurityBalance.HUM_REACH) || !level.isLoaded(pos)
                        || !isLive(level, new Key(key.x(), key.z(), UnderwaySection.at(spot.y()))) || !isStanding(level.getBlockState(pos), spot.prop()))
                    continue;
                heard.put(pos, sound);
            }
        }
        heard.forEach((pos, sound) -> level.playSound(null, pos, sound, SoundSource.BLOCKS, 1.0F, 0.95F + 0.1F * Math.floorMod(pos.hashCode() >> 4, 5) / 4));
    }

    private static @Nullable SoundEvent humOf(UnderwayProp prop)
    {
        return switch (prop)
        {
            case BREAKER_CABINET -> VoidHeartSounds.UNDERWAY_CABINET_HUM;
            case BOILER, DYNAMO, PUMP -> VoidHeartSounds.UNDERWAY_MACHINE_THROB;
            default -> null;
        };
    }

    /** @return whether the machine planned there still stands, the cabinet live or dark as its section left it */
    private static boolean isStanding(BlockState state, UnderwayProp prop)
    {
        if (prop == UnderwayProp.BREAKER_CABINET)
            return state.is(VoidHeartBlocks.underwayProp(UnderwayProp.BREAKER_CABINET)) || state.is(VoidHeartBlocks.underwayProp(UnderwayProp.BREAKER_CABINET_LIVE));
        return state.is(VoidHeartBlocks.underwayProp(prop));
    }

    /** Sounds one of the two notes of the alarm from every klaxon of the section, or from its cabinet when it has none. */
    private void klaxon(ServerLevel level, Key key, boolean high)
    {
        var fort = fort(level, key);
        var frame = fort.frame();
        float pitch = high ? 0.84F : 0.63F;
        boolean sounded = false;
        for (var spot : fort.props())
        {
            if (spot.prop() != UnderwayProp.KLAXON || UnderwaySection.at(spot.y()) != key.section())
                continue;
            var pos = new BlockPos(frame.x(spot.along(), spot.across()), spot.y(), frame.z(spot.along(), spot.across()));
            if (level.isLoaded(pos))
                level.playSound(null, pos, SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.BLOCKS, 2.5F, pitch);
            sounded = true;
        }
        var cabinet = fort.cabinet(key.section());
        if (!sounded && cabinet != null)
            level.playSound(null, new BlockPos(frame.x(cabinet.along(), cabinet.across()), cabinet.y(), frame.z(cabinet.along(), cabinet.across())), SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.BLOCKS, 2.5F, pitch);
    }

    /** Turns a section's lamps and its cabinet to what its state makes them, wherever they are loaded. */
    private void refresh(ServerLevel level, Key key, @Nullable ChunkPos only)
    {
        var fort = fort(level, key);
        pressurise(level, key, fort, only);
        if (fort.ruin() == UnderwayRuin.SEALED)
            return;
        var state = peek(key);
        boolean live = state.isLive();
        // A level that was built with nothing to guard it keeps its red lamps: dark means something was cleared
        int units = fort.unitCount(key.section());
        boolean secured = units > 0 && state.isSecured(units);
        var ceiling = state.isAlarmed() ? UnderwayProp.EMERGENCY_LAMP_ALARM : live ? UnderwayProp.CEILING_LAMP_LIT : secured ? UnderwayProp.EMERGENCY_LAMP_DARK : UnderwayProp.EMERGENCY_LAMP;
        var wall = state.isAlarmed() ? UnderwayProp.EMERGENCY_WALL_LAMP_ALARM : live ? UnderwayProp.WALL_LAMP_LIT : secured ? UnderwayProp.WALL_LAMP : UnderwayProp.EMERGENCY_WALL_LAMP;
        var frame = fort.frame();
        for (var spot : fort.props())
        {
            if (UnderwaySection.at(spot.y()) != key.section())
                continue;
            var pos = new BlockPos(frame.x(spot.along(), spot.across()), spot.y(), frame.z(spot.along(), spot.across()));
            if (spot.prop() == UnderwayProp.BREAKER_CABINET)
                turn(level, pos, CABINETS, live ? UnderwayProp.BREAKER_CABINET_LIVE : UnderwayProp.BREAKER_CABINET, only);
            else if (spot.prop() == UnderwayProp.EMERGENCY_WALL_LAMP)
                turn(level, pos, WALL_LAMPS, wall, only);
        }
        for (var stroke : fort.strokes())
        {
            if (stroke.material() != UnderwayMaterial.EMERGENCY_LAMP || UnderwaySection.at(stroke.y0()) != key.section())
                continue;
            for (int along = stroke.a0(); along <= stroke.a1(); along++)
            {
                for (int across = stroke.c0(); across <= stroke.c1(); across++)
                    turn(level, new BlockPos(frame.x(along, across), stroke.y0(), frame.z(along, across)), CEILING_LAMPS, ceiling, only);
            }
        }
    }

    /** Brings the section's steam mains under pressure while it has power, a sealed fort's from the start, and lets them go cold when it goes dark. */
    private void pressurise(ServerLevel level, Key key, UnderwayFort fort, @Nullable ChunkPos only)
    {
        boolean live = isLive(level, key);
        var frame = fort.frame();
        for (var spot : fort.props())
        {
            if (!UnderwayMainBlock.isMain(spot.prop()) || UnderwaySection.at(spot.y()) != key.section())
                continue;
            var pos = new BlockPos(frame.x(spot.along(), spot.across()), spot.y(), frame.z(spot.along(), spot.across()));
            if ((only == null || pos.getX() >> 4 == only.x() && pos.getZ() >> 4 == only.z()) && level.isLoaded(pos))
                UnderwayMainBlock.pressurise(level, pos, live);
        }
    }

    /** Swaps a prop for another of its family, facing the same way, unless something else took its place. */
    private static void turn(ServerLevel level, BlockPos pos, UnderwayProp[] family, UnderwayProp wanted, @Nullable ChunkPos only)
    {
        if (only != null && (pos.getX() >> 4 != only.x() || pos.getZ() >> 4 != only.z()) || !level.isLoaded(pos))
            return;
        var state = level.getBlockState(pos);
        if (state.is(VoidHeartBlocks.underwayProp(wanted)))
            return;
        for (var member : family)
        {
            if (!state.is(VoidHeartBlocks.underwayProp(member)))
                continue;
            level.setBlock(pos, VoidHeartBlocks.underwayProp(wanted).defaultBlockState().setValue(UnderwayPropBlock.FACING, state.getValue(UnderwayPropBlock.FACING)), Block.UPDATE_CLIENTS);
            return;
        }
    }

    /**
     * Shuts the section's armoured doors that stand open.
     *
     * @param near  the only place around which doors shut, or null for all of them
     * @param reach how far from that place
     */
    private void shutDoors(ServerLevel level, Key key, @Nullable BlockPos near, int reach)
    {
        var fort = fort(level, key);
        var frame = fort.frame();
        for (var stroke : fort.strokes())
        {
            if (stroke.material() != UnderwayMaterial.DOOR || UnderwaySection.at(stroke.y0()) != key.section())
                continue;
            for (int along = stroke.a0(); along <= stroke.a1(); along++)
            {
                for (int across = stroke.c0(); across <= stroke.c1(); across++)
                {
                    var pos = new BlockPos(frame.x(along, across), stroke.y0(), frame.z(along, across));
                    if (near != null && !pos.closerThan(near, reach) || !level.isLoaded(pos))
                        continue;
                    var state = level.getBlockState(pos);
                    if (state.getBlock() instanceof DoorBlock door && door.isOpen(state))
                        door.setOpen(null, level, state, pos, false);
                }
            }
        }
    }

    /** Drops the grating over the pit nearest to a place, if one lies close by. What stood on it falls. */
    private void releasePit(ServerLevel level, Key key, BlockPos near)
    {
        var fort = fort(level, key);
        var frame = fort.frame();
        UnderwayStroke nearest = null;
        double reach = SecurityBalance.TRIPWIRE_PIT_REACH * SecurityBalance.TRIPWIRE_PIT_REACH;
        for (var stroke : fort.strokes())
        {
            if (stroke.material() != UnderwayMaterial.GRATING || UnderwaySection.at(stroke.y0()) != key.section() || !isOverPit(fort, stroke))
                continue;
            double x = (frame.x(stroke.a0(), stroke.c0()) + frame.x(stroke.a1(), stroke.c1())) / 2.0 + 0.5;
            double z = (frame.z(stroke.a0(), stroke.c0()) + frame.z(stroke.a1(), stroke.c1())) / 2.0 + 0.5;
            double distance = near.distToCenterSqr(x, stroke.y0() + 0.5, z);
            if (distance < reach)
            {
                reach = distance;
                nearest = stroke;
            }
        }
        if (nearest == null)
            return;
        boolean dropped = false;
        for (int along = nearest.a0(); along <= nearest.a1(); along++)
        {
            for (int across = nearest.c0(); across <= nearest.c1(); across++)
            {
                var pos = new BlockPos(frame.x(along, across), nearest.y0(), frame.z(along, across));
                if (level.isLoaded(pos) && level.getBlockState(pos).is(VoidHeartBlocks.UNDERWAY_GRATING))
                    dropped |= level.destroyBlock(pos, false);
            }
        }
        if (dropped)
            level.playSound(null, near, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 1.5F, 0.5F);
    }

    private static boolean isOverPit(UnderwayFort fort, UnderwayStroke grating)
    {
        for (var room : fort.rooms())
        {
            if (room.kind() == UnderwayRoomKind.PIT && grating.a0() >= room.a0() && grating.a1() <= room.a1() && grating.c0() >= room.c0() && grating.c1() <= room.c1())
                return true;
        }
        return false;
    }

    /** Gives everyone standing in a section the word of what just happened to it, with a sound from its cabinet. */
    private void tell(ServerLevel level, Key key, String what, SoundEvent sound, float pitch)
    {
        var fort = fort(level, key);
        var cabinet = fort.cabinet(key.section());
        if (cabinet != null)
            level.playSound(null, new BlockPos(fort.frame().x(cabinet.along(), cabinet.across()), cabinet.y(), fort.frame().z(cabinet.along(), cabinet.across())), sound, SoundSource.BLOCKS, 3.0F, pitch);
        for (var player : level.players())
        {
            if (inSection(player, key))
                player.sendOverlayMessage(Component.translatable("voidheart.underway_section." + what));
        }
    }

    private static boolean inSection(ServerPlayer player, Key key)
    {
        var origin = key.district();
        return player.getX() >= origin.originX() - HEARD && player.getX() < origin.originX() + DistrictPos.SIZE + HEARD
               && player.getZ() >= origin.originZ() - HEARD && player.getZ() < origin.originZ() + DistrictPos.SIZE + HEARD
               && player.getBlockY() <= UnderwayLevels.TOP_Y && UnderwaySection.at(player.getBlockY()) == key.section();
    }
}
