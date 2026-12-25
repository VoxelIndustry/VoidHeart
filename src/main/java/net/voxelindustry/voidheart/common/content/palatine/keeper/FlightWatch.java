package net.voxelindustry.voidheart.common.content.palatine.keeper;

import net.minecraft.server.MinecraftServer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * How long each player has been flying, by any means at all: gliding, wings, a belt, levitation or a mount that flies. Touching down for a moment doesn't
 * start it over. Never saved.
 */
public final class FlightWatch
{
    /** How long off their wings ends a flight. */
    static final int LANDED_TICKS = 60;

    /**
     * A flight so far. Pure and unit tested.
     *
     * @param aloft how long it has lasted
     * @param off   how long they haven't flown since
     */
    record Flight(int aloft, int off)
    {
        static final Flight NONE = new Flight(0, 0);

        Flight tick(boolean flying)
        {
            if (flying)
                return new Flight(aloft + 1, 0);
            return aloft == 0 || off + 1 >= LANDED_TICKS ? NONE : new Flight(aloft, off + 1);
        }
    }

    private static final Map<Player, Flight> FLIGHTS = new WeakHashMap<>();

    private FlightWatch()
    {
    }

    public static void tickServer(MinecraftServer server)
    {
        for (var player : server.getPlayerList().getPlayers())
        {
            StolenLift.hold(player);
            var before = FLIGHTS.getOrDefault(player, Flight.NONE);
            var after = before.tick(flies(player));
            if (after == Flight.NONE)
                FLIGHTS.remove(player);
            else
                FLIGHTS.put(player, after);
        }
    }

    /** Whether something other than a jump or a fall has them in the air right now. Nobody in creative is anyone's prey, so theirs is no flight. */
    public static boolean flies(Player player)
    {
        if (!player.isAlive() || player.isCreative() || player.isSpectator() || StolenLift.dropped(player))
            return false;
        var mount = player.getVehicle();
        if (mount != null)
            return mount.isFlyingVehicle() && !mount.onGround();
        return player.isFallFlying() || player.getAbilities().flying || player.hasEffect(MobEffects.LEVITATION) && !player.onGround();
    }

    /** How long a player's flight has lasted, 0 once they have come down. */
    public static int aloft(Player player)
    {
        return FLIGHTS.getOrDefault(player, Flight.NONE).aloft();
    }
}
