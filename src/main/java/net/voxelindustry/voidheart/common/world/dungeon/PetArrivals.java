package net.voxelindustry.voidheart.common.world.dungeon;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.Animal;
import net.voxelindustry.voidheart.common.content.mob.VoidMonster;
import net.voxelindustry.voidheart.common.setup.VoidHeartTags;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusReinforcements;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;

import java.util.HashSet;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Function;

/**
 * A player's pet that fights, as a wolf, brings its share of a wave the first time it comes into a dungeon or district not yet cleared, as a Small made
 * creature does. Pets are looked for round the players there, since a pet keeps by its player; which kinds count is the {@link VoidHeartTags#PETS_BRING_WAVES}
 * tag, and the party's record of who came in is all that is saved.
 */
public final class PetArrivals
{
    private static final int    INTERVAL_TICKS = 20;
    /** Round each player, past where a pet following them keeps. */
    private static final double REACH          = 32;

    /** Where each pet was last seen, so one that stays put isn't weighed again; forgotten with the pet. */
    private static final Map<Entity, Object> LAST_PLACE = new WeakHashMap<>();

    private PetArrivals()
    {
    }

    public static void tickServer(MinecraftServer server)
    {
        if (server.getTickCount() % INTERVAL_TICKS != 0)
            return;
        var dungeons = VoidDungeons.level(server);
        if (dungeons != null)
            look(server, dungeons, pet -> DungeonAddress.at(pet.getBlockX(), pet.getBlockZ()));
        var daedalus = VoidDaedalus.level(server);
        if (daedalus != null)
            look(server, daedalus, pet -> DaedalusReinforcements.districtAt(pet.getBlockX(), pet.getBlockY(), pet.getBlockZ()));
    }

    private static void look(MinecraftServer server, ServerLevel level, Function<Animal, Object> placeOf)
    {
        if (level.players().isEmpty())
            return;
        var pets = new HashSet<Animal>();
        for (var player : level.players())
            pets.addAll(level.getEntitiesOfClass(Animal.class, player.getBoundingBox().inflate(REACH),
                    pet -> pet.isAlive() && pet.getType().builtInRegistryHolder().is(VoidHeartTags.PETS_BRING_WAVES) && VoidMonster.isPet(pet)));
        for (var pet : pets)
        {
            var place = placeOf.apply(pet);
            var last = LAST_PLACE.put(pet, place);
            if (place == null || place.equals(last))
                continue;
            if (place instanceof DungeonAddress address)
                DungeonReinforcements.creatureArrives(server, pet.getUUID(), DungeonBalance.PET_WAVE_SHARE, address);
            else if (place instanceof DistrictPos district)
                DaedalusReinforcements.creatureArrives(server, pet.getUUID(), DungeonBalance.PET_WAVE_SHARE, district);
        }
    }
}
