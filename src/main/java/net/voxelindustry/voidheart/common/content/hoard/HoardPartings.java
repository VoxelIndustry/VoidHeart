package net.voxelindustry.voidheart.common.content.hoard;

import net.minecraft.server.MinecraftServer;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.common.content.covenant.CovenantBook.Parting;
import net.voxelindustry.voidheart.common.content.works.WorksContent;
import net.voxelindustry.voidheart.common.content.works.WorksState;
import net.voxelindustry.voidheart.common.world.VoidPocketState;

import java.util.List;
import java.util.Objects;

/**
 * What a covenant's hoard and works do as members part from it. A member who leaves or is sent away has every order they placed for the covenant
 * cancelled and every level they set it to keep forgotten, and their coffers and storages stop lending it room at once, even while their pocket stands
 * unloaded; their widened Folds and Officiants already open onto nothing once they are no longer members. A covenant dissolved passes its hoard to its
 * former owner and forgets its works and its log.
 */
final class HoardPartings
{
    private HoardPartings()
    {
    }

    static void parted(MinecraftServer server, Parting parting)
    {
        var key = HoardKey.covenant(parting.covenant());
        var state = WorksState.get(server);
        var works = state.works(key);

        // An Officiant laying out one of these orders sees it gone and gives back what it took
        for (var job : List.copyOf(works.queue().jobs()))
        {
            if (parting.dissolved() || parting.left().contains(job.orderer()))
                WorksContent.cancel(server, key, job.id(), Objects.requireNonNullElse(job.orderer(), parting.owner()));
        }
        works.keeps().keySet().removeIf(item -> parting.dissolved() || parting.left().contains(works.keepers().get(item)));
        state.edit(key);

        var hoards = PocketHoard.get(server);
        if (parting.dissolved())
        {
            state.covenants().remove(parting.covenant());
            hoards.bequeath(parting.covenant(), parting.owner());
            HoardLogs.get(server).forget(parting.covenant());
            return;
        }
        var voidLevel = server.getLevel(VoidHeart.VOID_WORLD_KEY);
        if (voidLevel == null)
            return;
        var pockets = VoidPocketState.getVoidPocketState(voidLevel);
        hoards.withdrawRoom(parting.covenant(), pos -> pockets.ownerAt(pos).map(owner -> !parting.left().contains(owner)).orElse(true));
    }
}
