package net.voxelindustry.voidheart.common.content.daedalus;

import com.mojang.serialization.Codec;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.palatine.GlyphBlock;
import net.voxelindustry.voidheart.common.content.palatine.PalatineLeafBlock;
import net.voxelindustry.voidheart.common.content.palatine.JoiningBlock;
import net.voxelindustry.voidheart.common.content.palatine.PalatineContent;
import net.voxelindustry.voidheart.common.content.palatine.keeper.Handmaiden;
import net.voxelindustry.voidheart.common.content.palatine.keeper.PalatineKeeper;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.setup.VoidHeartTags;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusCanvas;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusGarrisonState;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusMaterial;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusPalette;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusTheme;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPlans;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;
import net.voxelindustry.voidheart.common.world.daedalus.WallKnit;
import net.voxelindustry.voidheart.common.world.palatine.MendedSites;
import net.voxelindustry.voidheart.common.world.palatine.Palatine;
import net.voxelindustry.voidheart.common.world.palatine.PalatineBlocks;
import net.voxelindustry.voidheart.common.world.palatine.PalatinePlans;
import net.voxelindustry.voidheart.common.world.palatine.VoidPalatine;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Runs {@link WallKnit} in the Daedalus and the palatine halls. Every block changed there is told here ({@code MixinLevelChunkKnittingWalls}), so a wall lost to a pick, a
 * bite, a blast or a machine alike is filed in the level's {@link Ledger} with when it knits, and its place in the plan is read again when it does,
 * so only where and when is saved. A wall lost near a player who isn't in creative counts against their {@link WallKnit.DigAlarm}, groaning through
 * the stone, and enough of it rouses the nearest garrison, whose mobs part the stone to them ({@link WallBurrowers}). In the halls it is their
 * {@link Handmaiden} that feels it, and that shuts what was dug sooner than it would knit.
 */
public final class KnittingWalls
{
    /** How far from a lost wall the player is looked for who dug it. */
    private static final double DIGGER_REACH = 8;
    /** How far from the digger the garrison is looked for that comes for them. */
    private static final double ROUSE_REACH = 96;
    private static final int KNIT_CHECK_TICKS = 10;
    /** At most this many walls knit at once, so a crater fills over a few moments rather than in one tick. */
    private static final int KNITS_PER_CHECK = 48;

    private static final int CANVASES = 16;
    private static final Map<Long, DaedalusCanvas> CANVAS_CACHE = new LinkedHashMap<>(CANVASES, 0.75F, true)
    {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Long, DaedalusCanvas> eldest)
        {
            return size() > CANVASES;
        }
    };
    private static long cachedSeed;

    /** Walls lost this tick, waiting for the end of it to be heard, since they are told mid change. */
    private static final Map<ResourceKey<Level>, List<BlockPos>> DUG = new HashMap<>();
    private static final Map<UUID, WallKnit.DigAlarm> ALARMS = new HashMap<>();

    /** Moves of the maze's own, such as a swinging flight's, which take nothing away. */
    private static int hushed;
    /** Moves that take walls away without a player digging them, which knit but count against no one. */
    private static int unheard;
    /** Set while a roused mob parts the stone, which knits sooner behind it and tells no one. */
    private static boolean parting;

    private KnittingWalls()
    {
    }

    public static final class Ledger extends SavedData
    {
        /**
         * Each wall waiting, its place and when it knits one after the other, the places of the walls that knitted, of the holes plugged, and since when
         * those have been open whose knitting doesn't tell it.
         */
        private static final Codec<Ledger> CODEC = com.mojang.serialization.codecs.RecordCodecBuilder.create(instance -> instance.group(
                Codec.LONG.listOf().fieldOf("due").forGetter(ledger -> flat(ledger.due)),
                Codec.LONG.listOf().optionalFieldOf("knitted", List.of()).forGetter(ledger -> List.copyOf(ledger.knitted)),
                Codec.LONG.listOf().optionalFieldOf("plugged", List.of()).forGetter(ledger -> List.copyOf(ledger.plugged)),
                Codec.LONG.listOf().optionalFieldOf("opened", List.of()).forGetter(ledger -> flat(ledger.opened))
        ).apply(instance, Ledger::new));

        public static final SavedDataType<Ledger> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(MODID, "daedalus_knitting_walls"), Ledger::new, CODEC, null);

        private final Long2LongOpenHashMap due = new Long2LongOpenHashMap();
        /** When a wall was lost, for those that don't knit a set time after it: parted ones, and those somebody stood in as they came to knit. */
        private final Long2LongOpenHashMap opened = new Long2LongOpenHashMap();
        /** Where a wall knitted: its stone grew back from nothing and gives nothing when taken again. */
        private final LongOpenHashSet knitted = new LongOpenHashSet();
        /** Where a hole was plugged with something else when it came to knit: it knits once the plug is gone. */
        private final LongOpenHashSet plugged = new LongOpenHashSet();

        public Ledger()
        {
        }

        private Ledger(List<Long> flat, List<Long> knitted, List<Long> plugged, List<Long> opened)
        {
            for (int index = 0; index + 1 < flat.size(); index += 2)
                due.put((long) flat.get(index), (long) flat.get(index + 1));
            for (int index = 0; index + 1 < opened.size(); index += 2)
                this.opened.put((long) opened.get(index), (long) opened.get(index + 1));
            this.knitted.addAll(knitted);
            this.plugged.addAll(plugged);
        }

        /** Whether a hole here is plugged, waiting for its plug to go before it knits. */
        public boolean isPlugged(BlockPos pos)
        {
            return plugged.contains(pos.asLong());
        }

        private boolean unplug(BlockPos pos)
        {
            if (!plugged.remove(pos.asLong()))
                return false;
            setDirty();
            return true;
        }

        void knitted(BlockPos pos)
        {
            if (knitted.add(pos.asLong()))
                setDirty();
        }

        /** Whether the wall standing here knitted back, and so drops nothing. */
        public boolean isKnitted(BlockPos pos)
        {
            return knitted.contains(pos.asLong());
        }

        private static List<Long> flat(Long2LongOpenHashMap times)
        {
            var flat = new ArrayList<Long>(times.size() * 2);
            for (var entry : times.long2LongEntrySet())
            {
                flat.add(entry.getLongKey());
                flat.add(entry.getLongValue());
            }
            return flat;
        }

        /** Files a wall lost now, to knit in so many ticks. */
        void lost(BlockPos pos, long now, int ticks)
        {
            due.put(pos.asLong(), now + ticks);
            if (ticks == WallKnit.KNIT_TICKS)
                opened.remove(pos.asLong());
            else
                opened.put(pos.asLong(), now);
            setDirty();
        }

        /** Puts a wall's knitting off to another time, open since it was lost all the same. */
        void putOff(long pos, long time)
        {
            opened.putIfAbsent(pos, due.get(pos) - WallKnit.KNIT_TICKS);
            due.put(pos, time);
            setDirty();
        }

        /** The places of the walls that knit by a time, apart from the ledger so that it may change while they are gone through. */
        private LongArrayList dueBy(long time)
        {
            var places = new LongArrayList();
            for (var entry : due.long2LongEntrySet())
            {
                if (entry.getLongValue() <= time)
                    places.add(entry.getLongKey());
            }
            return places;
        }

        private void forget(long pos)
        {
            due.remove(pos);
            opened.remove(pos);
            setDirty();
        }

        void remove(BlockPos pos)
        {
            if (due.containsKey(pos.asLong()))
                forget(pos.asLong());
        }

        public int size()
        {
            return due.size();
        }

        /** When the wall here knits, or -1 if it isn't waiting to. */
        public long dueAt(BlockPos pos)
        {
            return due.getOrDefault(pos.asLong(), -1L);
        }

        /** When the wall here was lost, or -1 if it isn't waiting to knit. */
        public long openedAt(BlockPos pos)
        {
            long at = dueAt(pos);
            return at < 0 ? -1 : opened.getOrDefault(pos.asLong(), at - WallKnit.KNIT_TICKS);
        }
    }

    public static void register()
    {
        ServerTickEvents.END_LEVEL_TICK.register(level ->
        {
            if (knits(level))
                tick(level);
        });
        // Each world keeps its own clock, so a digger's noise from the last one opened would read as far in the future of the next
        ServerLifecycleEvents.SERVER_STOPPED.register(server ->
        {
            ALARMS.clear();
            DUG.clear();
        });
    }

    /** Whether a level's walls knit back: the Daedalus' and the palatine halls'. */
    public static boolean knits(ServerLevel level)
    {
        return level.dimension() == VoidDaedalus.WORLD_KEY || level.dimension() == VoidPalatine.WORLD_KEY;
    }

    public static Ledger ledger(ServerLevel level)
    {
        return level.getDataStorage().computeIfAbsent(Ledger.TYPE);
    }

    /** Runs the maze's own moves of its stone without filing anything they take away. */
    public static void hush(Runnable moves)
    {
        hushed++;
        try
        {
            moves.run();
        } finally
        {
            hushed--;
        }
    }

    /**
     * The block the district's or cell's plan sets here, if it is stone that knits back.
     */
    public static @Nullable BlockState planned(ServerLevel level, BlockPos pos)
    {
        if (level.dimension() == VoidPalatine.WORLD_KEY)
            return plannedInHalls(level, pos);
        int x = pos.getX();
        int y = pos.getY();
        int z = pos.getZ();
        if (!WallKnit.withinBounds(y))
            return null;
        long seed = level.getSeed();
        var canvas = canvas(seed, x >> 4, z >> 4);
        int raw = canvas.raw(x, y, z);
        if (raw >= DaedalusCanvas.PROP_BASE || !WallKnit.knits(DaedalusMaterial.of(raw)))
            return null;
        DaedalusPalette palette;
        if (DistrictPos.isInsideDistrict(x, z))
        {
            var district = DistrictPos.at(x, z);
            for (var flight : DistrictPlans.get(seed, district).flights())
            {
                if (WallKnit.swungBy(flight, x, y, z))
                    return null;
            }
            palette = DaedalusPalette.of(DaedalusTheme.at(district));
        }
        else
            palette = DaedalusPalette.chasm();
        return palette.state(raw, canvas.raw(x, y - 1, z), x, y, z);
    }

    /** Everything a cell's plan writes knits back, glass, light and stairs too, since all of it is the halls'. */
    private static @Nullable BlockState plannedInHalls(ServerLevel level, BlockPos pos)
    {
        int y = pos.getY();
        if (y < Palatine.MIN_Y || y > Palatine.MAX_Y)
            return null;
        long key = Palatine.key(level.getSeed());
        // Nothing is mended in a disruption pylon's field, nor what the machines broke past its edge, until their site is
        if (PalatinePlans.siteAt(key, pos.getX(), y, pos.getZ(), MendedSites.MENDED) != null)
            return null;
        var material = PalatinePlans.materialAt(key, pos.getX(), y, pos.getZ(), MendedSites.MENDED);
        return material.isAir() || material.ruined() ? null
                : PalatineBlocks.state(material, pos.getX(), y, pos.getZ(), (x, ny, z) -> PalatinePlans.materialAt(key, x, ny, z, MendedSites.MENDED));
    }

    private static synchronized DaedalusCanvas canvas(long seed, int chunkX, int chunkZ)
    {
        if (seed != cachedSeed)
        {
            CANVAS_CACHE.clear();
            cachedSeed = seed;
        }
        long key = (long) chunkX << 32 | chunkZ & 0xFFFFFFFFL;
        var canvas = CANVAS_CACHE.get(key);
        if (canvas == null)
        {
            canvas = new DaedalusCanvas(16, 16);
            canvas.reset(chunkX << 4, chunkZ << 4);
            DistrictPlans.paint(seed, canvas);
            CANVAS_CACHE.put(key, canvas);
        }
        return canvas;
    }

    /** Told of every block changed in the Daedalus, as it changes. */
    public static void changed(ServerLevel level, BlockPos pos, BlockState old, BlockState now)
    {
        if (hushed > 0 || old == now || old.isAir())
            return;
        var ledger = ledger(level);
        // Only stone taken away is lost: a lamp lit, copper scraped or a slab waterlogged is still the wall. Most changes are such, a block
        // entity's phase or a lamp, so the plan is only read when one may matter
        if (!now.isAir() && !now.canBeReplaced())
        {
            if ((ledger.dueAt(pos) >= 0 || ledger.isPlugged(pos)) && asPlanned(now, planned(level, pos)))
            {
                ledger.remove(pos);
                ledger.unplug(pos);
            }
            return;
        }
        // A plug taken out of a hole lets it knit, as the wall's own loss did; the plug was the player's, so no one is blamed for it
        if (ledger.unplug(pos))
        {
            ledger.lost(pos.immutable(), level.getGameTime(), WallKnit.KNIT_TICKS);
            return;
        }
        var planned = planned(level, pos);
        if (planned == null || !asPlanned(old, planned))
            return;
        var at = pos.immutable();
        ledger.lost(at, level.getGameTime(), parting ? WallKnit.PARTED_TICKS : WallKnit.KNIT_TICKS);
        if (!parting && unheard == 0)
            DUG.computeIfAbsent(level.dimension(), key -> new ArrayList<>()).add(at);
    }

    /** Runs moves that take walls away but aren't a player's digging, such as a boulder's: the walls knit, and no one is blamed. */
    public static void unheard(Runnable moves)
    {
        unheard++;
        try
        {
            moves.run();
        } finally
        {
            unheard--;
        }
    }

    /** Parts a wall before a roused mob, with no drop, to knit soon behind it. */
    static void part(ServerLevel level, BlockPos pos)
    {
        parting = true;
        try
        {
            level.removeBlock(pos, false);
        } finally
        {
            parting = false;
        }
    }

    private static void tick(ServerLevel level)
    {
        if (!level.tickRateManager().runsNormally())
            return;
        hear(level);
        if (level.getGameTime() % KNIT_CHECK_TICKS == 0)
            knit(level);
    }

    /** Lays the walls lost this tick against whoever dug them. */
    private static void hear(ServerLevel level)
    {
        var dug = DUG.remove(level.dimension());
        if (dug == null)
            return;
        long time = level.getGameTime();
        var groaned = new HashSet<UUID>();
        for (var pos : dug)
        {
            var digger = level.getNearestPlayer(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, DIGGER_REACH,
                    entity -> entity instanceof Player player && !player.isCreative() && !player.isSpectator());
            if (!(digger instanceof ServerPlayer player))
                continue;
            if (level.dimension() == VoidPalatine.WORLD_KEY)
            {
                Handmaiden.dug(level, player, pos);
                continue;
            }
            var alarm = ALARMS.computeIfAbsent(player.getUUID(), id -> new WallKnit.DigAlarm()).dig(time);
            // A blast takes many walls at once, and is heard once
            if (groaned.add(player.getUUID()))
                level.playSound(null, pos, VoidHeartSounds.DAEDALUS_WALL_GROAN, SoundSource.BLOCKS, 0.5F + alarm.strain(), 0.55F + 0.3F * alarm.strain());
            if (alarm.rouse())
                rouse(level, player);
        }
    }

    /**
     * Rouses the garrison nearest the player, which parts the stone to reach them.
     *
     * @return how many mobs came
     */
    public static int rouse(ServerLevel level, ServerPlayer player)
    {
        var garrisons = new HashMap<String, List<Mob>>();
        var nearest = new HashMap<String, Double>();
        for (var mob : level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(ROUSE_REACH, ROUSE_REACH / 2, ROUSE_REACH),
                mob -> mob.isAlive() && !mob.isNoAi() && !mob.getType().builtInRegistryHolder().is(VoidHeartTags.SHRUGS_OFF_CREATURES)))
        {
            var garrison = DaedalusGarrisonState.garrisonOf(mob);
            if (garrison == null)
                continue;
            garrisons.computeIfAbsent(garrison, key -> new ArrayList<>()).add(mob);
            nearest.merge(garrison, mob.distanceToSqr(player), Math::min);
        }
        var chosen = nearest.entrySet().stream().min(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse(null);
        if (chosen == null)
            return 0;
        // Only told when something is coming
        level.playSound(null, player.blockPosition(), VoidHeartSounds.DAEDALUS_WALL_ROUSE, SoundSource.BLOCKS, 2, 0.7F);
        player.sendOverlayMessage(Component.translatable("voidheart.daedalus_wall.roused"));
        long time = level.getGameTime();
        for (var mob : garrisons.get(chosen))
            WallBurrowers.rouse(mob, player, time);
        return garrisons.get(chosen).size();
    }

    private static void knit(ServerLevel level)
    {
        var ledger = ledger(level);
        if (ledger.due.isEmpty())
            return;
        long time = level.getGameTime();
        int knitted = 0;
        var cursor = new BlockPos.MutableBlockPos();
        // Laying a wall or squeezing a creature changes blocks, which changed() files in the ledger at once: it is never gone through meanwhile, and
        // each place is settled in it before the level is touched, so that a wall lost again by the laying stays filed
        for (long key : ledger.dueBy(time))
        {
            if (ledger.due.getOrDefault(key, Long.MAX_VALUE) > time)
                continue;
            cursor.set(key);
            if (!level.isLoaded(cursor) || !level.isPositionEntityTicking(cursor))
                continue;
            var state = level.getBlockState(cursor);
            var planned = planned(level, cursor);
            if (planned == null || asPlanned(state, planned))
            {
                // Put back by hand
                ledger.forget(key);
                continue;
            }
            if (!state.isAir() && !state.canBeReplaced())
            {
                // Plugged with something else, which the maze lets stand until it is taken out
                ledger.forget(key);
                ledger.plugged.add(key);
                continue;
            }
            var inside = level.getEntitiesOfClass(LivingEntity.class, new AABB(cursor), creature -> creature.isAlive() && !creature.isSpectator() && !(creature instanceof PalatineKeeper));
            if (!inside.isEmpty())
            {
                ledger.putOff(key, time + WallKnit.RETRY_TICKS);
                for (var creature : inside)
                    squeeze(level, cursor, creature);
                continue;
            }
            if (knitted++ >= KNITS_PER_CHECK)
                break;
            ledger.forget(key);
            lay(level, ledger, cursor.immutable(), planned, knitted <= 4 || level.getRandom().nextInt(8) == 0);
        }
    }

    private static void lay(ServerLevel level, Ledger ledger, BlockPos pos, BlockState planned, boolean heard)
    {
        level.setBlock(pos, planned, Block.UPDATE_ALL);
        ledger.knitted(pos);
        if (heard)
            level.playSound(null, pos, VoidHeartSounds.DAEDALUS_WALL_KNIT, SoundSource.BLOCKS, 0.8F, 0.8F + level.getRandom().nextFloat() * 0.3F);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, planned), pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 6, 0.3, 0.3, 0.3, 0.02);
    }

    /** Leaves a place of the plan to knit in a moment, as a wall lost there would. */
    public static void leaveOpen(ServerLevel level, BlockPos pos)
    {
        ledger(level).lost(pos, level.getGameTime(), WallKnit.RETRY_TICKS);
    }

    /** Files a block of the plan something else set back as knitted, so that it drops nothing. */
    public static void grownBack(ServerLevel level, BlockPos pos)
    {
        ledger(level).knitted(pos);
    }

    /** Every wall still open within reach of a place, the nearest first. */
    public static List<BlockPos> openNear(ServerLevel level, Vec3 centre, double reach)
    {
        var open = new ArrayList<BlockPos>();
        for (long key : ledger(level).due.keySet())
        {
            var pos = BlockPos.of(key);
            if (pos.distToCenterSqr(centre) <= reach * reach && level.isLoaded(pos) && (level.getBlockState(pos).isAir() || level.getBlockState(pos).canBeReplaced()))
                open.add(pos);
        }
        open.sort(Comparator.comparingDouble(pos -> pos.distToCenterSqr(centre)));
        return open;
    }

    /** How long a wall has been open, or -1 if it isn't waiting to knit. */
    public static long openFor(ServerLevel level, BlockPos pos)
    {
        long opened = ledger(level).openedAt(pos);
        return ledger(level).dueAt(pos) < 0 ? -1 : level.getGameTime() - opened;
    }

    /**
     * Shuts one open wall now, as a Handmaiden's hands do, squeezing whoever stands in it out first.
     *
     * @return whether it shut
     */
    public static boolean close(ServerLevel level, BlockPos pos)
    {
        var ledger = ledger(level);
        var planned = ledger.dueAt(pos) < 0 ? null : planned(level, pos);
        if (planned == null || !level.getBlockState(pos).isAir() && !level.getBlockState(pos).canBeReplaced())
            return false;
        var inside = level.getEntitiesOfClass(LivingEntity.class, new AABB(pos), creature -> creature.isAlive() && !creature.isSpectator() && !(creature instanceof PalatineKeeper));
        for (var creature : inside)
            squeeze(level, pos, creature);
        if (!inside.isEmpty())
            return false;
        ledger.remove(pos);
        lay(level, ledger, pos, planned, true);
        return true;
    }

    /** Presses on whoever still stands where a wall would knit, and shoves them out of it, as the living stone does. */
    private static void squeeze(ServerLevel level, BlockPos pos, LivingEntity creature)
    {
        if (!(creature instanceof Player player && (player.isCreative() || player.getAbilities().flying)))
            creature.hurtServer(level, level.damageSources().source(WrithingWalls.DAMAGE), WallKnit.SQUEEZE);
        var away = creature.position().subtract(pos.getX() + 0.5, creature.getY(), pos.getZ() + 0.5);
        if (away.lengthSqr() < 1.0E-4)
            away = new net.minecraft.world.phys.Vec3(level.getRandom().nextFloat() - 0.5, 0, level.getRandom().nextFloat() - 0.5);
        away = away.normalize().scale(0.35);
        creature.push(away.x, 0.05, away.z);
        // Only a velocity marked so reaches a player's own client, which moves them
        creature.syncVelocity = true;
        creature.needsSync = true;
        level.playSound(null, pos, VoidHeartSounds.DAEDALUS_WALL_KNIT, SoundSource.BLOCKS, 1, 0.5F);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, level.getBlockState(pos.below())), creature.getX(), creature.getY(0.5), creature.getZ(),
                8, creature.getBbWidth() * 0.5, creature.getBbHeight() * 0.3, creature.getBbWidth() * 0.5, 0.05);
    }

    /**
     * Whether this block, about to drop, is a knitted wall of the plan: stone the maze grew back, which drops nothing, so no wall can be mined
     * for its block over and over.
     */
    public static boolean dropsNothing(ServerLevel level, BlockPos pos, BlockState state)
    {
        if (!knits(level) || !ledger(level).isKnitted(pos))
            return false;
        return asPlanned(state, planned(level, pos));
    }

    /**
     * Whether a block stands as the plan has it. The halls' carved bands, light strips and glyphs join the neighbours they have now, and their stairs
     * turn their corners to them, so one whose neighbour was taken still counts as the plan's own once it differs only in how it meets them.
     */
    public static boolean asPlanned(BlockState state, @Nullable BlockState planned)
    {
        if (planned == null)
            return false;
        if (state == planned)
            return true;
        if (state.getBlock() != planned.getBlock())
            return false;
        var block = planned.getBlock();
        if (block instanceof JoiningBlock || block instanceof GlyphBlock)
            return true;
        // A narrow way's leaf is the plan's own whether it stands open or shut
        if (block instanceof PalatineLeafBlock)
            return true;
        return block == PalatineContent.STAIRS && state.getValue(StairBlock.FACING) == planned.getValue(StairBlock.FACING)
               && state.getValue(StairBlock.HALF) == planned.getValue(StairBlock.HALF);
    }

    /** Knits every lost wall within reach of a place now, for review. */
    public static int knitNear(ServerLevel level, BlockPos centre, int radius)
    {
        var ledger = ledger(level);
        long time = level.getGameTime();
        int count = 0;
        for (var entry : ledger.due.long2LongEntrySet())
        {
            if (BlockPos.of(entry.getLongKey()).distSqr(centre) <= (double) radius * radius)
            {
                ledger.putOff(entry.getLongKey(), time);
                count++;
            }
        }
        return count;
    }
}
