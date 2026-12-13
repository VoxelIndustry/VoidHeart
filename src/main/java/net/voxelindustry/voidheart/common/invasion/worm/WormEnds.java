package net.voxelindustry.voidheart.common.invasion.worm;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.abomination.BloodClots;
import net.voxelindustry.voidheart.common.content.research.Discoveries;
import net.voxelindustry.voidheart.common.content.research.Discovery;
import net.voxelindustry.voidheart.common.world.belly.BellyPlan;
import net.voxelindustry.voidheart.common.world.dungeon.VoidDungeons;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * How a worm's end goes, whichever way it comes: killed outside, it lays its cadaver, its heart bursts and portals open at its maw and where its heart
 * beat; its heart broken inside, it dies outside as it next ticks. Once both are dead, everyone who fought it, outside or in, makes a discovery of it,
 * takes their Gilded Clot and learns the worm's gulp.
 */
public final class WormEnds
{
    public static final Identifier SLAIN = Identifier.fromNamespaceAndPath(MODID, "slain_jormungandr");

    private WormEnds()
    {
    }

    /** The worm died outside: its cadaver laid, its portals opened, its heart broken. */
    static void wormDied(ServerLevel level, Jormungandr worm)
    {
        var server = level.getServer();
        var state = BellyState.get(server);
        int index = worm.belly();
        var maw = WormCadaver.lay(level, worm);
        level.playSound(null, worm.getX(), worm.getY(), worm.getZ(), SoundEvents.RAVAGER_DEATH, SoundSource.HOSTILE, 5, 0.3F);
        var belly = state.get(index);
        if (belly == null)
            return;
        long now = server.overworld().getGameTime();
        state.breakHeart(index);
        var mawPos = GlobalPos.of(level.dimension(), BlockPos.containing(maw[0], maw[1], maw[2]));
        if (!belly.wormDead())
            state.wormDied(index, mawPos, (float) maw[3], now);
        else
        {
            // Its heart was broken while it lay unloaded: its portals opened then, and now its maw is where it lies
            state.moveMaw(index, mawPos, (float) maw[3]);
        }
        if (belly.portalsOpen(now))
            MawGate.open(level, index, false, maw[0], maw[1] + 0.2, maw[2], (float) maw[3], belly.portalUntil());
        // Whoever is inside at its heart fought it too, though the heart only bursts as it next ticks, after the reward is paid
        state.fought(index, fightingInside(server, index));
        reward(server, index);
    }

    /** @return the players in a belly now, and whoever struck its heart if it is loaded */
    private static Set<UUID> fightingInside(MinecraftServer server, int index)
    {
        var inside = new HashSet<UUID>();
        var bellyLevel = VoidDungeons.level(server);
        if (bellyLevel == null)
            return inside;
        for (var player : bellyLevel.players())
            if (Bellies.at(bellyLevel, player.getX(), player.getZ()) == index)
                inside.add(player.getUUID());
        var at = Bellies.heart(index);
        for (var heart : bellyLevel.getEntitiesOfClass(JormungandrHeart.class, new AABB(at, at).inflate(8), JormungandrHeart::isAlive))
            inside.addAll(heart.fightParty().participants());
        return inside;
    }

    /** Its heart broke inside: the worm outside dies, now or as it next loads, and the way out opens. */
    static void heartDied(ServerLevel bellyLevel, int index)
    {
        var server = bellyLevel.getServer();
        var state = BellyState.get(server);
        var belly = state.get(index);
        if (belly == null)
            return;
        state.breakHeart(index);
        var inside = new HashSet<java.util.UUID>();
        for (var player : bellyLevel.players())
            if (Bellies.at(bellyLevel, player.getX(), player.getZ()) == index)
                inside.add(player.getUUID());
        state.fought(index, inside);
        if (!belly.wormDead())
        {
            var seen = belly.seen();
            var worldOf = seen == null ? null : server.getLevel(seen.dimension());
            var worm = worldOf == null ? null : worldOf.getEntity(belly.worm());
            if (worm instanceof Jormungandr living && living.isAlive())
                living.hurtServer(worldOf, worldOf.damageSources().genericKill(), Float.MAX_VALUE);
            else if (seen != null)
                state.wormDied(index, seen, 0, server.overworld().getGameTime());
        }
        openInside(bellyLevel, index);
        reward(server, index);
    }

    /** Opens the belly's way out where its heart beat, while its portals stand open. */
    static void openInside(ServerLevel bellyLevel, int index)
    {
        var belly = BellyState.get(bellyLevel.getServer()).get(index);
        long now = bellyLevel.getServer().overworld().getGameTime();
        if (belly == null || !belly.portalsOpen(now))
            return;
        var at = Bellies.heart(index);
        var box = new net.minecraft.world.phys.AABB(at, at).inflate(4);
        if (!bellyLevel.getEntitiesOfClass(MawGate.class, box, gate -> gate.inside()).isEmpty())
            return;
        // Facing back toward the ledge
        MawGate.open(bellyLevel, index, true, at.x, at.y + MawGate.RADIUS, at.z, 180, belly.portalUntil());
    }

    /** Pays everyone who fought a worm, once both it and its heart are dead. */
    static void reward(MinecraftServer server, int index)
    {
        var state = BellyState.get(server);
        var belly = state.get(index);
        if (belly == null || !belly.over() || belly.rewarded())
            return;
        state.rewarded(index);
        var entry = Discoveries.of(server.registryAccess(), Discovery.Kind.VISIT, SLAIN).orElse(null);
        for (var uuid : belly.fighters())
        {
            if (entry != null)
                Discoveries.credit(server, uuid, entry.getKey(), entry.getValue());
            ServerPlayer player = server.getPlayerList().getPlayer(uuid);
            if (player != null)
                pay(player, 1);
            else
                state.owe(uuid);
        }
    }

    /** Pays a fighter who was away at a worm's end what they are owed, as they come back. */
    static void payOwed(ServerPlayer player)
    {
        int clots = BellyState.get(player.level().getServer()).takeOwed(player.getUUID());
        if (clots > 0)
            pay(player, clots);
    }

    private static void pay(ServerPlayer player, int clots)
    {
        for (int i = 0; i < clots; i++)
            BloodClots.gild(player);
        // Whoever fought only one of its two halves still learns its gulp
        net.voxelindustry.voidheart.common.content.rune.FoughtLitanies.teach(player, net.voxelindustry.voidheart.common.content.rune.FoughtLitanies.WORMS_GULP);
    }

    /** @return whether a place lies in a belly the plan says is hollow, for review */
    static boolean inBelly(ServerLevel level, double x, double y, double z)
    {
        int index = Bellies.at(level, x, z);
        if (index < 0 || level.dimension() != VoidDungeons.WORLD_KEY)
            return false;
        var origin = Bellies.origin(index);
        return BellyPlan.within(x - origin.getX(), y - origin.getY(), z - origin.getZ());
    }
}
