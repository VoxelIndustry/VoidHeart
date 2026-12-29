package net.voxelindustry.voidheart.common.invasion.overgrowth;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.GlebeState;
import net.voxelindustry.voidheart.common.content.glebe.TeemingGarden;
import net.voxelindustry.voidheart.common.content.glebe.herbal.Herbals;
import net.voxelindustry.voidheart.common.util.VoidVoice;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.DoubleSupplier;

/**
 * What a garden showing Teeming does to those round it, beside its lids and its leaning: with one lineage creatures bred near it bear twins, with two notes
 * turn up in its gardeners' Herbals, and with three it speaks to whoever is near until its bud is up.
 */
public final class GardenSigns
{
    private static final Logger LOGGER = LoggerFactory.getLogger(GardenSigns.class);

    private static final int    MINUTE = 1200;
    /** How many lineages have notes turn up, and how many speak. */
    static final int            WRITES = 2, SPEAKS = 3;
    /** How near a garden's strains twins are born and its voice is heard, in blocks. */
    static final double         TWINS_WITHIN = 16, HEARD_WITHIN = 24;
    /** How far off the first the second of two twins is born, or none could push them apart. */
    private static final double BESIDE = 0.3;
    /** The odds a minute that a note turns up for each garden, and that somebody near is spoken to. */
    private static final double NOTE_ODDS = 1 / 10D, VOICE_ODDS = 1 / 4D;
    /** The least a player is left in peace between two lines, in ticks, and how far a bud hushes the voice, in blocks. */
    private static final int    PEACE = 3 * MINUTE, HUSHED = 96;

    private record Said(int line, long at)
    {
    }

    /** What each player was last told. Not saved. */
    private static final Map<UUID, Said> SAID = new HashMap<>();

    private GardenSigns()
    {
    }

    static void register()
    {
        ServerTickEvents.END_LEVEL_TICK.register(level ->
        {
            if (level.getGameTime() % MINUTE == 0 && GlebeState.growsIn(level))
                everyMinute(level, level.getRandom()::nextDouble);
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> SAID.remove(handler.getPlayer().getUUID()));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> SAID.clear());
    }

    /** Has each garden do what it is far enough along for, if what is rolled for it is under its odds. */
    static void everyMinute(ServerLevel level, DoubleSupplier rolled)
    {
        var gardens = GlebeState.get(level).teemingGardens();
        var spokenTo = new HashSet<UUID>();
        for (var garden : gardens)
        {
            if (garden.lineages().size() >= WRITES && ticks(level, garden) && rolled.getAsDouble() < NOTE_ODDS)
                note(level, garden);
            if (garden.lineages().size() < SPEAKS)
                continue;
            for (var player : level.players())
            {
                if (player.isSpectator() || !garden.near(player.position(), HEARD_WITHIN) || !spokenTo.add(player.getUUID()) || hushed(level, player))
                    continue;
                var last = SAID.get(player.getUUID());
                if ((last == null || Math.abs(level.getGameTime() - last.at()) >= PEACE) && rolled.getAsDouble() < VOICE_ODDS)
                    speak(player);
            }
        }
    }

    /** Whether the ground of a garden ticks, going by the first cell of each of its strains. */
    private static boolean ticks(ServerLevel level, TeemingGarden garden)
    {
        return garden.teeming().stream().map(planting -> planting.cells()).anyMatch(cells -> cells.length > 0 && level.isPositionEntityTicking(BlockPos.of(cells[0])));
    }

    /** With a bud up, or open, it has eyes for that alone. */
    private static boolean hushed(ServerLevel level, ServerPlayer player)
    {
        return OvergrowthState.get(level).near(player.blockPosition(), HUSHED);
    }

    /** Says something to a player it didn't say last. */
    static boolean speak(ServerPlayer player)
    {
        var last = SAID.get(player.getUUID());
        int line = GardenVoice.next(last == null ? -1 : last.line(), player.getRandom().nextInt(Integer.MAX_VALUE));
        SAID.put(player.getUUID(), new Said(line, player.level().getGameTime()));
        VoidVoice.whisper(player, GardenVoice.key(line));
        return true;
    }

    /** Has a note turn up in the Herbal of one of a garden's gardeners. False with nothing left to say to any. */
    static boolean note(ServerLevel level, TeemingGarden garden)
    {
        var state = GlebeState.get(level);
        var planted = new HashMap<UUID, Set<Genome>>();
        for (var planting : garden.plantings())
        {
            var owner = state.ownerOf(planting.lineage());
            if (owner != null)
                planted.computeIfAbsent(owner, any -> new LinkedHashSet<>()).add(planting.genome());
        }
        var gardeners = new ArrayList<>(planted.keySet());
        while (!gardeners.isEmpty())
        {
            var gardener = gardeners.remove(level.getRandom().nextInt(gardeners.size()));
            if (Herbals.annotate(level, gardener, List.copyOf(planted.get(gardener))))
                return true;
        }
        return false;
    }

    /** Gives a creature just bred near a garden a twin the same in all it is. */
    public static void bred(ServerLevel level, AgeableMob child)
    {
        if (!GlebeState.growsIn(level) || GlebeState.get(level).teemingGardens().stream()
                .noneMatch(garden -> !garden.lineages().isEmpty() && garden.near(child.position(), TWINS_WITHIN)))
            return;
        try (var reporter = new ProblemReporter.ScopedCollector(child.problemPath(), LOGGER))
        {
            var whole = TagValueOutput.createWithContext(reporter, level.registryAccess());
            child.saveWithoutId(whole);
            if (!(child.getType().create(level, EntitySpawnReason.BREEDING) instanceof AgeableMob twin))
                return;
            twin.load(TagValueInput.create(reporter, level.registryAccess(), whole.buildResult()));
            twin.setUUID(UUID.randomUUID());
            var beside = child.position().add(BESIDE, 0, 0);
            if (level.noCollision(twin, twin.getBoundingBox().move(beside.subtract(twin.position()))))
                twin.snapTo(beside);
            level.addFreshEntity(twin);
        }
    }
}
