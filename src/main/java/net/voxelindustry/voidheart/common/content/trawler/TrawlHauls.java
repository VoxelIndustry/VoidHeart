package net.voxelindustry.voidheart.common.content.trawler;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.advancement.Milestone;
import net.voxelindustry.voidheart.common.content.armillary.ArmillaryConnections;
import net.voxelindustry.voidheart.common.content.armillary.ArmillaryPayloads;
import net.voxelindustry.voidheart.common.content.armillary.ArmillaryRiftBlock;
import net.voxelindustry.voidheart.common.content.secondheart.SecondHeart;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.util.VoidVoice;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonAddress;
import net.voxelindustry.voidheart.common.world.dungeon.VoidDungeons;
import org.jspecify.annotations.Nullable;

import net.voxelindustry.voidheart.common.content.creation.CreationContent;
import net.voxelindustry.voidheart.common.content.creation.CreationStrandItem;
import net.voxelindustry.voidheart.common.content.glebe.ScionItem;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.PilgrimState;
import net.voxelindustry.voidheart.common.world.shores.ShoresFolio;
import net.voxelindustry.voidheart.common.content.glebe.WildStock;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.TreeMap;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Every bubble a World Trawler is hauling home, and every harvest waiting in an armillary's rings. Kept with the dungeons, since the trawler and the
 * players are often far off or unloaded.
 * <p>
 * A haul starts when a set anchor locks. After {@link TrawlBalance#GRAPPLE_DELAY_TICKS} the grapple comes down over it, boring a shaft through
 * whatever stands above, and hooks it; from then the connection runs out over the haul while the bubble tears apart from the anchor toward the entry
 * as {@link HaulTear} orders it. When the connection ends, those still inside go with the bubble, unless a Second Heart throws them out, and the
 * harvest waits at the trawler's armillary until its crown takes it in.
 */
public final class TrawlHauls extends SavedData
{
    public static final ResourceKey<DamageType> TORN_AWAY = ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath(MODID, "torn_away"));

    private static final int RUMBLE_VOLUME   = 3;
    /** How far around a player who died in a haul their dropped things are gathered for the hold. */
    private static final double SPOILS_REACH = 3;
    /** One rubble burst in this many blocks of the shaft, so its boring doesn't drown everything else. */
    private static final int SHAFT_BURST_EVERY = 3;

    public enum Phase implements StringRepresentable
    {
        /** The anchor has locked, and the grapple is on its way down to it. */
        GRAPPLE,
        /** Hooked: the bubble tears apart while the connection runs out. */
        HAUL;

        public static final Codec<Phase> CODEC = StringRepresentable.fromEnum(Phase::values);

        @Override
        public String getSerializedName()
        {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /**
     * A bubble being hauled.
     *
     * @param anchor  where its anchor stands
     * @param trawler the crown the anchor came from, where the harvest goes
     * @param since   when its phase began, in the overworld's game time
     * @param ticks   how long its haul lasts once hooked
     * @param spoils  what the players who died in it carried
     * @param visited whether the head of the visitation at its anchor was slain, which swells its harvest
     */
    public record Haul(DungeonAddress address, BlockPos anchor, GlobalPos trawler, Phase phase, long since, int ticks, List<ItemStack> spoils, boolean visited)
    {
        private static final Codec<Haul> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                DungeonAddress.CODEC.fieldOf("address").forGetter(Haul::address),
                BlockPos.CODEC.fieldOf("anchor").forGetter(Haul::anchor),
                GlobalPos.CODEC.fieldOf("trawler").forGetter(Haul::trawler),
                Phase.CODEC.fieldOf("phase").forGetter(Haul::phase),
                Codec.LONG.fieldOf("since").forGetter(Haul::since),
                Codec.INT.optionalFieldOf("ticks", 0).forGetter(Haul::ticks),
                ItemStack.CODEC.listOf().optionalFieldOf("spoils", List.of()).forGetter(Haul::spoils),
                Codec.BOOL.optionalFieldOf("visited", false).forGetter(Haul::visited)
        ).apply(instance, (address, anchor, trawler, phase, since, ticks, spoils, visited) -> new Haul(address, anchor, trawler, phase, since, ticks,
                new ArrayList<>(spoils), visited)));

        /**
         * @return ticks since the grapple started down, negative before it does
         */
        public int grappleAge(long now)
        {
            return phase == Phase.GRAPPLE
                   ? (int) (now - since) - TrawlBalance.GRAPPLE_DELAY_TICKS
                   : TrawlBalance.GRAPPLE_DROP_TICKS + TrawlBalance.GRAPPLE_CLOSE_TICKS + (int) (now - since);
        }
    }

    /**
     * A hauled bubble in its trawler's armillary, coming apart into the hold.
     *
     * @param done    ticks of its coming apart so far
     * @param waiting what it gave that found no room in the hold yet
     * @param visited whether the head of the visitation at its anchor was slain, which swells what it gives
     */
    public record Harvest(GlobalPos trawler, DungeonAddress address, int done, List<ItemStack> spoils, boolean yielded, List<ItemStack> waiting, boolean visited)
    {
        private static final Codec<Harvest> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                GlobalPos.CODEC.fieldOf("trawler").forGetter(Harvest::trawler),
                DungeonAddress.CODEC.fieldOf("address").forGetter(Harvest::address),
                Codec.INT.fieldOf("done").forGetter(Harvest::done),
                ItemStack.CODEC.listOf().optionalFieldOf("spoils", List.of()).forGetter(Harvest::spoils),
                Codec.BOOL.optionalFieldOf("yielded", false).forGetter(Harvest::yielded),
                ItemStack.CODEC.listOf().optionalFieldOf("waiting", List.of()).forGetter(Harvest::waiting),
                Codec.BOOL.optionalFieldOf("visited", false).forGetter(Harvest::visited)
        ).apply(instance, Harvest::new));

        /** Whether it has come apart and only waits for room in the hold. */
        public boolean isWaiting()
        {
            return done >= TrawlBalance.HARVEST_TICKS;
        }
    }

    private static final Codec<TrawlHauls> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Haul.CODEC.listOf().optionalFieldOf("hauls", List.of()).forGetter(state -> List.copyOf(state.hauls.values())),
            Harvest.CODEC.listOf().optionalFieldOf("harvests", List.of()).forGetter(state -> List.copyOf(state.harvests))
    ).apply(instance, TrawlHauls::new));

    public static final SavedDataType<TrawlHauls> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(MODID, "trawl_hauls"), TrawlHauls::new, CODEC, null);

    private final Map<DungeonAddress, Haul> hauls     = new HashMap<>();
    private final List<Harvest>             harvests  = new ArrayList<>();
    // Not saved: worked out again from the plan, and blocks that missed their tick go at once
    private final Map<DungeonAddress, Tearing> tearing = new HashMap<>();

    /** How far a haul's tear has got, and the blocks due to go. */
    private static final class Tearing
    {
        final HaulTear              tear;
        int                         next;
        final TreeMap<Long, LongArrayList> removals = new TreeMap<>();
        final Long2ObjectOpenHashMap<IntArrayList> unloaded = new Long2ObjectOpenHashMap<>();

        Tearing(HaulTear tear)
        {
            this.tear = tear;
        }
    }

    public TrawlHauls()
    {
    }

    private TrawlHauls(List<Haul> hauls, List<Harvest> harvests)
    {
        hauls.forEach(haul -> this.hauls.put(haul.address(), haul));
        this.harvests.addAll(harvests);
    }

    public static TrawlHauls get(MinecraftServer server)
    {
        return VoidDungeons.level(server).getDataStorage().computeIfAbsent(TYPE);
    }

    public @Nullable Haul haul(DungeonAddress address)
    {
        return hauls.get(address);
    }

    /**
     * Starts the grapple down for an anchor that has just locked. One already on its way keeps its time.
     *
     * @param visited whether the head of the visitation at the anchor was slain
     */
    public void start(MinecraftServer server, DungeonAddress address, BlockPos anchor, GlobalPos trawler, boolean visited)
    {
        if (hauls.containsKey(address))
            return;
        hauls.put(address, new Haul(address, anchor, trawler, Phase.GRAPPLE, ArmillaryConnections.now(server), 0, new ArrayList<>(), visited));
        setDirty();
    }

    /**
     * The head of the visitation at a haul's anchor was slain after the anchor locked: its harvest swells all the same.
     *
     * @return whether a haul of that bubble was waiting for it
     */
    public boolean visit(DungeonAddress address)
    {
        var haul = hauls.get(address);
        if (haul == null || haul.visited())
            return false;
        hauls.put(address, new Haul(address, haul.anchor(), haul.trawler(), haul.phase(), haul.since(), haul.ticks(), haul.spoils(), true));
        setDirty();
        return true;
    }

    /** Brings a haul's grapple to the moment it bites, for commands. */
    public boolean hookNow(MinecraftServer server, DungeonAddress address)
    {
        var haul = hauls.get(address);
        if (haul == null || haul.phase() != Phase.GRAPPLE)
            return false;
        long lockedAt = ArmillaryConnections.now(server) - TrawlBalance.GRAPPLE_DELAY_TICKS - TrawlBalance.GRAPPLE_DROP_TICKS - TrawlBalance.GRAPPLE_CLOSE_TICKS + 1;
        hauls.put(address, new Haul(address, haul.anchor(), haul.trawler(), haul.phase(), lockedAt, haul.ticks(), haul.spoils(), haul.visited()));
        setDirty();
        return true;
    }

    /** Moves a hooked haul on to that share of its length, the tear catching up at once, for commands. */
    public boolean skipHaul(MinecraftServer server, DungeonAddress address, int percent)
    {
        var haul = hauls.get(address);
        if (haul == null || haul.phase() != Phase.HAUL)
            return false;
        long now = ArmillaryConnections.now(server);
        long through = (long) haul.ticks() * percent / 100;
        if (through < now - haul.since())
            return false;
        long since = now - through;
        hauls.put(address, new Haul(address, haul.anchor(), haul.trawler(), Phase.HAUL, since, haul.ticks(), haul.spoils(), haul.visited()));
        ArmillaryConnections.get(server).decayIn(address, since + haul.ticks());
        setDirty();
        return true;
    }

    // Ticking

    public static void tickServer(MinecraftServer server)
    {
        var level = VoidDungeons.level(server);
        if (level == null)
            return;
        var state = get(server);
        if (state.hauls.isEmpty())
            return;
        long now = ArmillaryConnections.now(server);
        for (var haul : List.copyOf(state.hauls.values()))
        {
            if (ArmillaryConnections.get(server).get(haul.address()) == null)
            {
                // Its bubble closed some other way: nothing to bring home
                state.hauls.remove(haul.address());
                state.tearing.remove(haul.address());
                state.setDirty();
                continue;
            }
            if (haul.phase() == Phase.GRAPPLE)
                state.tickGrapple(level, haul, now);
            else
                state.tickTear(level, haul, now);
        }
    }

    private void tickGrapple(ServerLevel level, Haul haul, long now)
    {
        int age = haul.grappleAge(now);
        var inside = playersInside(level, haul.address());
        if (age == 0)
        {
            for (var player : inside)
            {
                VoidVoice.sendUrgent(player, Component.translatable("voidheart.haul.grapple"));
                player.level().playSound(null, player.getX(), player.getY(), player.getZ(), VoidHeartSounds.CONNECTION_RUMBLE_FAR, SoundSource.AMBIENT, RUMBLE_VOLUME, 0.7F);
            }
            level.playSound(null, haul.anchor(), SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 3F, 0.4F);
        }
        if (age >= 0 && age <= TrawlBalance.GRAPPLE_DROP_TICKS)
            bore(level, haul, age);
        if (age == TrawlBalance.GRAPPLE_DROP_TICKS)
        {
            level.playSound(null, haul.anchor(), SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 1.5F, 0.4F);
            level.playSound(null, haul.anchor(), SoundEvents.CHAIN_HIT, SoundSource.BLOCKS, 2F, 0.5F);
        }
        if (age < TrawlBalance.GRAPPLE_DROP_TICKS + TrawlBalance.GRAPPLE_CLOSE_TICKS)
            return;

        // The tines close: the bubble is hooked
        var plan = VoidDungeons.plan(level.getSeed(), haul.address());
        var tear = HaulTear.of(plan, AnchorSite.of(plan));
        if (!ArmillaryConnections.get(level.getServer()).haul(haul.address(), now + tear.haulTicks()))
        {
            hauls.remove(haul.address());
            setDirty();
            return;
        }
        tearing.put(haul.address(), new Tearing(tear));
        hauls.put(haul.address(), new Haul(haul.address(), haul.anchor(), haul.trawler(), Phase.HAUL, now, tear.haulTicks(), haul.spoils(), haul.visited()));
        setDirty();
        level.playSound(null, haul.anchor(), SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), SoundSource.BLOCKS, 3F, 0.4F);
        for (var player : inside)
        {
            if (!player.isSpectator())
                Milestone.WORLD_HAULED.reach(player);
            VoidVoice.sendUrgent(player, Component.translatable("voidheart.haul.hooked"));
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(), VoidHeartSounds.CONNECTION_RUMBLE_NEAR, SoundSource.AMBIENT, RUMBLE_VOLUME, 0.8F);
            ServerPlayNetworking.send(player, new ArmillaryPayloads.Tremor(0.6F));
        }
    }

    /**
     * Breaks out the shaft over the anchor down to where the grapple has got, rubble bursting as it goes.
     */
    private static void bore(ServerLevel level, Haul haul, int age)
    {
        int top = shaftTop(haul.address());
        // The ribs stand under the third block up, and the hook's shank reaches into it
        int bottom = haul.anchor().getY() + (int) Math.ceil(TrawlAnchorEntity.RIB_HEIGHT);
        if (top <= bottom)
            return;
        int reached = top - (int) Math.floor((top - bottom) * Math.min(1, age / (float) TrawlBalance.GRAPPLE_DROP_TICKS));
        var pos = new BlockPos.MutableBlockPos();
        int burst = 0;
        for (int y = top; y >= reached; y--)
        {
            for (int dx = -TrawlBalance.SHAFT_REACH; dx <= TrawlBalance.SHAFT_REACH; dx++)
            {
                for (int dz = -TrawlBalance.SHAFT_REACH; dz <= TrawlBalance.SHAFT_REACH; dz++)
                {
                    pos.set(haul.anchor().getX() + dx, y, haul.anchor().getZ() + dz);
                    var state = level.getBlockState(pos);
                    if (state.isAir() || state.getBlock() instanceof ArmillaryRiftBlock || !level.isLoaded(pos))
                        continue;
                    if (burst++ % SHAFT_BURST_EVERY == 0)
                        level.levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, pos, Block.getId(state));
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), TEAR_FLAGS);
                }
            }
        }
    }

    /** The top of a bubble's cube, where the grapple's shaft starts. */
    public static int shaftTop(DungeonAddress address)
    {
        return address.origin().getY() + address.size().edge() - 1;
    }

    private static final int TEAR_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS | Block.UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS
                                          | Block.UPDATE_SKIP_ON_PLACE;

    /**
     * Loosens the cells whose time has come, a seam's length ahead so those watching see them seam first, and takes the blocks due.
     */
    private void tickTear(ServerLevel level, Haul haul, long now)
    {
        var tearing = this.tearing.computeIfAbsent(haul.address(), address ->
        {
            var plan = VoidDungeons.plan(level.getSeed(), address);
            return new Tearing(HaulTear.of(plan, AnchorSite.of(plan)));
        });
        var tear = tearing.tear;
        int elapsed = (int) (now - haul.since());
        var origin = haul.address().origin();
        var cells = new ArrayList<Integer>();
        var delays = new ArrayList<Integer>();
        var pos = new BlockPos.MutableBlockPos();
        while (tearing.next < tear.orderedCount())
        {
            int cell = tear.ordered(tearing.next);
            if (tear.timeOf(cell) - TrawlBalance.SEAM_TICKS > elapsed)
                break;
            tearing.next++;
            long chunk = ChunkPos.pack(origin.offset(cellX(tear, cell) * HaulTear.CELL, 0, cellZ(tear, cell) * HaulTear.CELL));
            if (level.hasChunk(ChunkPos.getX(chunk), ChunkPos.getZ(chunk)))
                loosen(level, haul, tearing, cell, elapsed, cells, delays);
            else
                tearing.unloaded.computeIfAbsent(chunk, key -> new IntArrayList()).add(cell);
        }
        for (var waiting = tearing.unloaded.long2ObjectEntrySet().fastIterator(); waiting.hasNext(); )
        {
            var entry = waiting.next();
            if (!level.hasChunk(ChunkPos.getX(entry.getLongKey()), ChunkPos.getZ(entry.getLongKey())))
                continue;
            var waitingCells = entry.getValue();
            for (int index = 0; index < waitingCells.size(); index++)
                loosen(level, haul, tearing, waitingCells.getInt(index), elapsed, cells, delays);
            waiting.remove();
        }
        if (!cells.isEmpty())
        {
            var payload = new TrawlPayloads.Loosen(origin, tear.jitterTicks(), cells, delays);
            for (var player : playersInside(level, haul.address()))
                ServerPlayNetworking.send(player, payload);
        }

        int budget = TrawlBalance.TEAR_BUDGET;
        while (budget > 0 && !tearing.removals.isEmpty() && tearing.removals.firstKey() <= now)
        {
            var due = tearing.removals.firstEntry();
            var positions = due.getValue();
            while (budget > 0 && !positions.isEmpty())
            {
                pos.set(positions.removeLong(positions.size() - 1));
                var state = level.getBlockState(pos);
                if (!state.isAir() && !(state.getBlock() instanceof ArmillaryRiftBlock))
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), TEAR_FLAGS);
                budget--;
            }
            if (positions.isEmpty())
                tearing.removals.pollFirstEntry();
        }
    }

    private static int cellX(HaulTear tear, int cell)
    {
        return cell % tear.cells();
    }

    private static int cellZ(HaulTear tear, int cell)
    {
        return cell / (tear.cells() * tear.cells());
    }

    private static void loosen(ServerLevel level, Haul haul, Tearing tearing, int cell, int elapsed, List<Integer> cells, List<Integer> delays)
    {
        var tear = tearing.tear;
        var origin = haul.address().origin();
        int time = tear.timeOf(cell);
        int cx = cellX(tear, cell), cy = cell / tear.cells() % tear.cells(), cz = cellZ(tear, cell);
        int x0 = cx * HaulTear.CELL, y0 = cy * HaulTear.CELL, z0 = cz * HaulTear.CELL;
        var pos = new BlockPos.MutableBlockPos();
        boolean any = false;
        for (int x = x0; x < x0 + HaulTear.CELL; x++)
        {
            for (int y = y0; y < y0 + HaulTear.CELL; y++)
            {
                for (int z = z0; z < z0 + HaulTear.CELL; z++)
                {
                    pos.set(origin.getX() + x, origin.getY() + y, origin.getZ() + z);
                    if (level.getBlockState(pos).isAir())
                        continue;
                    any = true;
                    long at = haul.since() + time + HaulTear.jitter(x, y, z, tear.jitterTicks());
                    tearing.removals.computeIfAbsent(at, tick -> new LongArrayList()).add(pos.asLong());
                }
            }
        }
        if (any)
        {
            cells.add(TrawlPayloads.Loosen.pack(cx, cy, cz));
            delays.add(Math.max(0, time - elapsed));
        }
    }

    private static List<ServerPlayer> playersInside(ServerLevel level, DungeonAddress address)
    {
        var inside = new ArrayList<ServerPlayer>();
        for (var player : level.players())
        {
            if (address.equals(DungeonAddress.at(player.getBlockX(), player.getBlockZ())))
                inside.add(player);
        }
        return inside;
    }

    // The end of a haul

    /**
     * The connection of a hauled bubble has run out: whoever is still inside goes with it, unless their Second Heart throws them out through the rift
     * alive, and what the dead carried goes to the hold with the harvest. Creative and spectating players are only sent back.
     *
     * @param sendBack sends a player back out through the rift, as a connection's end does
     */
    public static void collapse(MinecraftServer server, DungeonAddress address, List<ServerPlayer> inside, java.util.function.Consumer<ServerPlayer> sendBack)
    {
        var state = get(server);
        var haul = state.hauls.remove(address);
        state.tearing.remove(address);
        state.setDirty();
        var spoils = haul == null ? new ArrayList<ItemStack>() : new ArrayList<>(haul.spoils());

        for (var player : inside)
        {
            if (!player.isAlive())
                continue;
            if (player.isCreative() || player.isSpectator())
            {
                sendBack.accept(player);
                continue;
            }
            boolean reforming = SecondHeart.sequence(player) != null;
            if (reforming || SecondHeart.isReady(player))
            {
                sendBack.accept(player);
                if (reforming)
                    SecondHeart.carrySequence(player);
                else
                    SecondHeart.fireRite(player);
                VoidVoice.sendUrgent(player, Component.translatable("voidheart.haul.heart_saved"));
                continue;
            }
            var level = player.level();
            player.hurtServer(level, new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(TORN_AWAY)), Float.MAX_VALUE);
            gather(player, spoils);
        }

        if (haul != null)
        {
            state.harvests.add(new Harvest(haul.trawler(), address, 0, spoils, false, List.of(), haul.visited()));
            state.setDirty();
        }
    }

    /** Takes what a player just dropped dying into the spoils. */
    private static void gather(ServerPlayer player, List<ItemStack> spoils)
    {
        var box = new AABB(player.blockPosition()).inflate(SPOILS_REACH);
        for (var item : player.level().getEntitiesOfClass(ItemEntity.class, box, item -> item.tickCount == 0 && item.isAlive()))
        {
            spoils.add(item.getItem().copy());
            item.discard();
        }
    }

    /**
     * A player died in a bubble being hauled, by a mob, a fall into the void or anything else: what they carried is kept for the hold.
     */
    public static void onDeath(LivingEntity entity, DamageSource source)
    {
        if (!(entity instanceof ServerPlayer player) || player.level().dimension() != VoidDungeons.WORLD_KEY || source.is(TORN_AWAY))
            return;
        var address = DungeonAddress.at(player.getBlockX(), player.getBlockZ());
        var state = address == null ? null : get(player.level().getServer());
        var haul = state == null ? null : state.hauls.get(address);
        if (haul == null)
            return;
        gather(player, haul.spoils());
        state.setDirty();
    }

    // Harvests

    public @Nullable Harvest harvestAt(GlobalPos trawler)
    {
        for (var harvest : harvests)
        {
            if (harvest.trawler().equals(trawler))
                return harvest;
        }
        return null;
    }

    /** Lays a harvest of a bubble in a trawler's armillary, for commands. */
    public void addHarvest(GlobalPos trawler, DungeonAddress address)
    {
        harvests.add(new Harvest(trawler, address, 0, List.of(), false, List.of(), false));
        setDirty();
    }

    /** Brings a trawler's harvest to its last moment, for commands. */
    public boolean finishHarvest(GlobalPos trawler)
    {
        var harvest = harvestAt(trawler);
        if (harvest == null)
            return false;
        replace(harvest, new Harvest(harvest.trawler(), harvest.address(), TrawlBalance.HARVEST_TICKS - 1, harvest.spoils(), harvest.yielded(), harvest.waiting(), harvest.visited()));
        return true;
    }

    /**
     * Works a crown's harvest one tick on: the globe comes apart, then what it gave goes into the hold as room allows.
     *
     * @return the harvest as it now stands, or null once there is none
     */
    public static @Nullable Harvest tickHarvest(TrawlerCrownTile crown, ServerLevel level)
    {
        var state = get(level.getServer());
        var trawler = GlobalPos.of(level.dimension(), crown.getBlockPos());
        var harvest = state.harvestAt(trawler);
        if (harvest == null)
            return null;
        if (!harvest.isWaiting())
        {
            harvest = new Harvest(harvest.trawler(), harvest.address(), harvest.done() + 1, harvest.spoils(), false, List.of(), harvest.visited());
            state.replace(state.harvestAt(trawler), harvest);
            if (!harvest.isWaiting())
                return harvest;
        }
        if (!harvest.yielded())
        {
            var gives = new ArrayList<ItemStack>(yieldOf(harvest.address(), harvest.visited()));
            int strands = HarvestYield.strands(harvest.address().difficulty(), level.getRandom().nextDouble());
            if (strands > 0)
                gives.add(CreationStrandItem.fresh(new ItemStack(CreationContent.STRAND_OF_CREATION, strands), level.getGameTime()));
            // Rolled only where the theme grows flora, so a harvest without leaves the level's random as it was
            var theme = harvest.address().theme();
            var flora = HarvestYield.flora(theme).isEmpty() ? null : HarvestYield.scion(theme, level.getRandom().nextDouble());
            if (flora != null)
                gives.add(ScionItem.of(WildStock.cut(flora, new SplittableRandom(level.getRandom().nextLong()))));
            // Rolled only for an owner who has read the last folio, so other harvests leave the level's random as it was
            if (readTheBreaking(crown))
            {
                int shards = HarvestYield.warpShards(harvest.address().difficulty(), level.getRandom().nextDouble());
                if (shards > 0)
                    gives.add(new ItemStack(VoidHeartItems.WARP_SHARD, shards));
            }
            gives.addAll(harvest.spoils());
            harvest = new Harvest(harvest.trawler(), harvest.address(), harvest.done(), List.of(), true, gives, harvest.visited());
            state.replace(state.harvestAt(trawler), harvest);
        }
        var left = new ArrayList<ItemStack>();
        for (var stack : harvest.waiting())
        {
            var rest = crown.addToHold(stack);
            if (!rest.isEmpty())
                left.add(rest);
        }
        if (left.isEmpty())
        {
            state.harvests.remove(state.harvestAt(trawler));
            state.setDirty();
            level.playSound(null, crown.getBlockPos(), SoundEvents.CHAIN_BREAK, SoundSource.BLOCKS, 1.2F, 0.5F);
            level.playSound(null, crown.getBlockPos(), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.BLOCKS, 1F, 0.6F);
            return null;
        }
        if (left.size() != harvest.waiting().size() || !sameCounts(left, harvest.waiting()))
        {
            harvest = new Harvest(harvest.trawler(), harvest.address(), harvest.done(), List.of(), true, left, harvest.visited());
            state.replace(state.harvestAt(trawler), harvest);
        }
        return harvest;
    }

    /** Whether the trawler's owner has taken the last of the atelier's maker's folios, the one telling of the breaking whose shards are still out there. */
    private static boolean readTheBreaking(TrawlerCrownTile crown)
    {
        var armillary = crown.armillary();
        var owner = armillary == null ? null : armillary.getOwner();
        return owner != null && crown.getLevel() != null && crown.getLevel().getServer() != null
               && PilgrimState.get(crown.getLevel().getServer()).has(owner, ShoresFolio.BREAKING);
    }

    private static boolean sameCounts(List<ItemStack> a, List<ItemStack> b)
    {
        for (int i = 0; i < a.size(); i++)
        {
            if (a.get(i).getCount() != b.get(i).getCount())
                return false;
        }
        return true;
    }

    private void replace(@Nullable Harvest old, Harvest harvest)
    {
        int index = harvests.indexOf(old);
        if (index < 0)
            harvests.add(harvest);
        else
            harvests.set(index, harvest);
        setDirty();
    }

    /** What a bubble gives, as items. */
    public static List<ItemStack> yieldOf(DungeonAddress address)
    {
        return yieldOf(address, false);
    }

    /** What a bubble gives, as items, the more when the head of the visitation at its anchor was slain. */
    public static List<ItemStack> yieldOf(DungeonAddress address, boolean visited)
    {
        var yield = HarvestYield.of(address.difficulty(), address.size(), visited);
        var items = new ArrayList<ItemStack>();
        add(items, new ItemStack(TrawlerContent.WORLD_THREAD), yield.threads());
        add(items, new ItemStack(VoidHeartItems.IDEA_ABOUT_THE_VOID), yield.ideas());
        add(items, new ItemStack(VoidHeartItems.SPARK_OF_UNDERSTANDING), yield.sparks());
        add(items, new ItemStack(VoidHeartItems.TAINTED_BREAKTHROUGH), yield.breakthroughs());
        add(items, new ItemStack(TrawlerContent.WORLD_KERNEL), yield.kernels());
        add(items, new ItemStack(VoidHeartItems.SHORES_MOSAIC_FRAGMENT), yield.fragments());
        return items;
    }

    private static void add(List<ItemStack> items, ItemStack kind, int count)
    {
        while (count > 0)
        {
            int take = Math.min(count, kind.getMaxStackSize());
            items.add(kind.copyWithCount(take));
            count -= take;
        }
    }
}
