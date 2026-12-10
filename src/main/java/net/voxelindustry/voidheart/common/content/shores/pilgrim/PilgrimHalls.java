package net.voxelindustry.voidheart.common.content.shores.pilgrim;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.shores.ShoresClocks;
import net.voxelindustry.voidheart.common.content.shores.army.MusterMending;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.world.shores.ShoresCitadel;
import net.voxelindustry.voidheart.common.world.shores.ShoresPilgrim;
import net.voxelindustry.voidheart.common.world.shores.ShoresPlan;
import net.voxelindustry.voidheart.common.world.shores.ShoresTerrain;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;
import java.util.UUID;

/**
 * Keeps the pilgrims in their halls. A standing pilgrim is raised before its throne once someone comes near its citadel; a fallen one re-forms, bound in
 * the void, {@link #REFORM} after its fall once nobody is in its dominion, its muster's kilns standing again and its pens full. Relics owed for a fall
 * are given to whoever earned them as soon as they are about.
 */
public final class PilgrimHalls
{
    /** How long after its fall a pilgrim re-forms, once its dominion is empty. */
    public static final int REFORM = 30 * 60 * 20;

    private static final int    CHECK_EVERY = 20;
    /** How near its throne someone must come for a pilgrim to be raised there. */
    private static final double RAISE_NEAR  = 96;

    /** Per dominion, until when its pilgrim's fight keeps the blood in its hall from drying. */
    private static final long[] FIGHT_UNTIL = new long[VoidShores.DOMINIONS];

    static
    {
        reset();
    }

    private PilgrimHalls()
    {
    }

    public static void reset()
    {
        Arrays.fill(FIGHT_UNTIL, Long.MIN_VALUE);
    }

    /** The kind of creature a pilgrim is, or null for one that can't be fought yet. */
    public static @Nullable EntityType<? extends Pilgrim> type(ShoresPilgrim kind)
    {
        return switch (kind)
        {
            case WEEPER -> VoidHeartEntities.WEEPER;
            case FERRYMAN -> VoidHeartEntities.FERRYMAN;
            case LAMPLIGHTER -> VoidHeartEntities.LAMPLIGHTER;
            case TALLYMAN -> VoidHeartEntities.TALLYMAN;
            case ALMONER -> VoidHeartEntities.ALMONER;
            case THURIFER -> VoidHeartEntities.THURIFER;
            case PRECENTOR -> VoidHeartEntities.PRECENTOR;
            default -> null;
        };
    }

    /** The relic a pilgrim leaves each of those who saw it fall, or empty for one that has none yet. */
    public static ItemStack relic(ShoresPilgrim kind)
    {
        return switch (kind)
        {
            case WEEPER -> new ItemStack(net.voxelindustry.voidheart.common.setup.VoidHeartItems.WEEPERS_VEIL);
            case FERRYMAN -> new ItemStack(net.voxelindustry.voidheart.common.setup.VoidHeartItems.FERRYMANS_OAR);
            case LAMPLIGHTER -> new ItemStack(net.voxelindustry.voidheart.common.setup.VoidHeartItems.LAMPLIGHTERS_SNUFFER);
            case TALLYMAN -> new ItemStack(net.voxelindustry.voidheart.common.setup.VoidHeartItems.TALLYMANS_LEDGER);
            case ALMONER -> new ItemStack(net.voxelindustry.voidheart.common.setup.VoidHeartItems.ALMONERS_PURSE);
            case THURIFER -> new ItemStack(net.voxelindustry.voidheart.common.setup.VoidHeartItems.THURIFERS_CENSER);
            case PRECENTOR -> new ItemStack(net.voxelindustry.voidheart.common.setup.VoidHeartItems.PRECENTORS_BATON);
            default -> ItemStack.EMPTY;
        };
    }

    public static void tickServer(MinecraftServer server)
    {
        if (server.getTickCount() % CHECK_EVERY != 0)
            return;
        var level = VoidShores.level(server);
        if (level == null)
            return;
        var plan = ShoresPlan.of(level.getSeed());
        var state = PilgrimState.get(server);
        long now = level.getGameTime();
        for (int dominion = 0; dominion < VoidShores.DOMINIONS; dominion++)
        {
            if (type(plan.pilgrim(dominion)) == null)
                continue;
            if (!state.stands(dominion))
            {
                if (now - state.fellAt(dominion) >= REFORM && !anyoneIn(level, dominion))
                    reform(level, dominion);
                continue;
            }
            raise(level, dominion, false);
        }
        deliver(server, state);
    }

    /**
     * Raises a dominion's pilgrim before its throne unless it stands in its hall already, once someone is near or when forced, and only with its hall's
     * creatures loaded so it is never raised twice.
     *
     * @return the pilgrim standing in its hall, or null if none is and none could be raised
     */
    public static @Nullable Pilgrim raise(ServerLevel level, int dominion, boolean force)
    {
        var plan = ShoresPlan.of(level.getSeed());
        var type = type(plan.pilgrim(dominion));
        var state = PilgrimState.get(level.getServer());
        if (type == null || !state.stands(dominion))
            return null;
        var citadel = plan.citadel(dominion);
        var throne = citadel.stations().getFirst();
        if (!force && level.getNearestPlayer(throne[0], throne[1], throne[2], RAISE_NEAR, player -> true) == null)
            return null;
        if (!hallLoaded(level, citadel))
            return null;

        var found = find(level, citadel, state.pilgrim(dominion));
        if (found != null)
        {
            if (!found.getUUID().equals(state.pilgrim(dominion)))
                state.setPilgrim(dominion, found.getUUID());
            return found;
        }
        var pilgrim = type.create(level, EntitySpawnReason.EVENT);
        if (pilgrim == null)
            return null;
        pilgrim.setDominion(dominion);
        pilgrim.snapTo(throne[0], throne[1], throne[2], 0, 0);
        pilgrim.setYHeadRot(0);
        pilgrim.setYBodyRot(0);
        pilgrim.finalizeSpawn(level, level.getCurrentDifficultyAt(BlockPos.containing(throne[0], throne[1], throne[2])), EntitySpawnReason.EVENT, null);
        level.addFreshEntity(pilgrim);
        state.setPilgrim(dominion, pilgrim.getUUID());
        return pilgrim;
    }

    /** The pilgrim standing in a hall, by the one the state keeps or any found there. */
    public static @Nullable Pilgrim find(ServerLevel level, ShoresCitadel citadel, @Nullable UUID kept)
    {
        if (kept != null && level.getEntity(kept) instanceof Pilgrim pilgrim && pilgrim.isAlive())
            return pilgrim;
        int[] hall = citadel.hall();
        var box = new AABB(hall[0], hall[1] - 1, hall[2], hall[3] + 1, hall[4] + 1, hall[5] + 1);
        var found = level.getEntitiesOfClass(Pilgrim.class, box, Pilgrim::isAlive);
        return found.isEmpty() ? null : found.getFirst();
    }

    private static boolean hallLoaded(ServerLevel level, ShoresCitadel citadel)
    {
        int[] hall = citadel.hall();
        for (int x = hall[0] >> 4; x <= hall[3] >> 4; x++)
            for (int z = hall[2] >> 4; z <= hall[5] >> 4; z++)
                if (!level.areEntitiesLoaded(ChunkPos.pack(x, z)))
                    return false;
        return true;
    }

    private static boolean anyoneIn(ServerLevel level, int dominion)
    {
        for (var player : level.players())
        {
            if (!player.isSpectator() && ShoresTerrain.dominionNear(player.getBlockX()) == dominion)
                return true;
        }
        return false;
    }

    /** A fallen pilgrim re-forms: its throne watches again, its muster's kilns stand and its pens are full. It stands in its hall once someone comes near. */
    public static void reform(ServerLevel level, int dominion)
    {
        var server = level.getServer();
        PilgrimState.get(server).reform(dominion);
        MusterMending.mend(level, dominion);
        ShoresClocks.get(server).sync(server);
    }

    private static void deliver(MinecraftServer server, PilgrimState state)
    {
        for (var player : server.getPlayerList().getPlayers())
        {
            int owed = state.owed(player.getUUID());
            if (owed == 0 || !player.isAlive())
                continue;
            for (var kind : ShoresPilgrim.values())
            {
                if ((owed & 1 << kind.ordinal()) == 0)
                    continue;
                var relic = relic(kind);
                if (relic.isEmpty())
                    continue;
                player.getInventory().placeItemBackInInventory(relic.copy(), net.minecraft.util.Prediction.SERVER_ONLY);
                state.give(player.getUUID(), kind);
                player.level().playSound(null, player.getX(), player.getY(), player.getZ(), VoidHeartSounds.PILGRIM_RELIC, SoundSource.PLAYERS, 1, 1);
            }
        }
    }

    /** Marks a dominion's pilgrim's fight as going on until a time, so the blood in its hall doesn't dry. */
    static void fighting(int dominion, long until)
    {
        if (dominion >= 0 && dominion < FIGHT_UNTIL.length)
            FIGHT_UNTIL[dominion] = until;
    }

    /** Whether a fight in a throne hall keeps the black blood at a place from drying. */
    public static boolean holdsBlood(Level level, BlockPos pos)
    {
        if (!(level instanceof ServerLevel server) || level.dimension() != VoidShores.WORLD_KEY)
            return false;
        int dominion = ShoresTerrain.dominionNear(pos.getX());
        return level.getGameTime() <= FIGHT_UNTIL[dominion]
               && ShoresPlan.of(server.getSeed()).citadel(dominion).inHall(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
    }
}
