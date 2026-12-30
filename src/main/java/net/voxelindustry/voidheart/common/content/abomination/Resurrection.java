package net.voxelindustry.voidheart.common.content.abomination;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.abomination.organ.KeptPayloads;

import java.util.UUID;

/** Stands a creature its maker lost up again as it was made, with its name, age and memories, for an operator. What it carried and its marks stay lost. */
public final class Resurrection
{
    public enum Result
    {
        DONE,
        /** Every place it could take is held by another. */
        NO_PLACE,
        /** It would stand in the watch, which keeps out of the depths, or there is no room for it, or the level refused it. */
        BARRED
    }

    private Resurrection()
    {
    }

    public static Result raise(ServerLevel level, UUID maker, AbominationLegacy.Entry lost, Vec3 at, float yaw)
    {
        var server = level.getServer();
        var roster = AbominationRoster.get(server);
        var design = lost.design();
        var open = AbominationRoster.openTo(server, maker);
        // One lying fallow, or still toppling and about to, takes its own place back, which withers its seed, or it could grow back beside itself
        var held = roster.placeOf(maker, lost.body());
        var place = held.or(() -> roster.placeFor(maker, design.size(), design.calling(), open));
        if (place.isEmpty())
            return Result.NO_PLACE;
        if (Watch.barred(level, place.get()))
            return Result.BARRED;

        // A body of its own rather than the old one's id, which its maker may have doomed by releasing it
        var body = Abomination.typeOf(design.size()).create(level, EntitySpawnReason.COMMAND);
        if (body == null)
            return Result.BARRED;
        body.snapTo(at.x, at.y, at.z, yaw, 0);
        body.formAgain(lost, maker);
        if (!level.noCollision(body, body.getBoundingBox()) || !level.addFreshEntity(body))
            return Result.BARRED;
        body.settle(level);
        if (held.isPresent())
            roster.keep(maker, held.get(), body.getUUID());
        else
            roster.claim(maker, design.size(), design.calling(), open, body.getUUID());
        long born = body.born().orElse(0L);
        roster.restore(body.getUUID(), lost.life().stream().map(event -> event.from(born)).toList());
        body.sight(false);
        AbominationLegacy.get(server).forget(maker, lost.body());
        KeptPayloads.refreshLegacy(server, maker);
        return Result.DONE;
    }
}
