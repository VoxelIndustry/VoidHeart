package net.voxelindustry.voidheart.common.content.body;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ByIdMap;
import net.minecraft.world.entity.player.Player;
import net.voxelindustry.voidheart.common.content.body.shedskin.Shedding;
import net.voxelindustry.voidheart.common.content.body.unfinished.Organ;
import net.voxelindustry.voidheart.common.content.body.unfinished.Unfinished;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** What an extended body does when asked to with the body key. */
public enum BodyAct
{
    FAR_HAND("far_hand", BodyExtension.FAR_HAND),
    SHED_SKIN("shed_skin", BodyExtension.SHED_SKIN),
    CHARGE("charge", BodyExtension.UNFINISHED_FLESH, Organ.HORNS),
    SPIT("spit", BodyExtension.UNFINISHED_FLESH, Organ.GLAND);

    public static final StreamCodec<ByteBuf, BodyAct> STREAM_CODEC =
            ByteBufCodecs.idMapper(ByIdMap.continuous(BodyAct::ordinal, values(), ByIdMap.OutOfBoundsStrategy.ZERO), BodyAct::ordinal);

    private final String          id;
    private final BodyExtension   from;
    private final @Nullable Organ with;

    BodyAct(String id, BodyExtension from)
    {
        this(id, from, null);
    }

    BodyAct(String id, BodyExtension from, @Nullable Organ with)
    {
        this.id = id;
        this.from = from;
        this.with = with;
    }

    public String id()
    {
        return id;
    }

    public boolean offered(ExtendedBody body)
    {
        return body.bears(from) && (with == null || body.organ().filter(with::equals).isPresent());
    }

    /** Whether the body key does anything with an extension. */
    public static boolean worksAny(BodyExtension extension)
    {
        for (var act : values())
            if (act.from == extension)
                return true;
        return false;
    }

    /** Whether it is a thing switched on and off and now on, rather than one done and over. */
    public boolean on(Player player)
    {
        return switch (this)
        {
            case FAR_HAND -> Body.of(player).reaching();
            case SHED_SKIN -> Shedding.isOut(player);
            case CHARGE, SPIT -> false;
        };
    }

    /** Whether it was done too lately to be done again. */
    public boolean rests(Player player)
    {
        return switch (this)
        {
            case FAR_HAND -> false;
            case SHED_SKIN -> Shedding.settles(player);
            case CHARGE, SPIT -> Unfinished.rests(player);
        };
    }

    public static List<BodyAct> offeredBy(ExtendedBody body)
    {
        var acts = new ArrayList<BodyAct>();
        for (var act : values())
            if (act.offered(body))
                acts.add(act);
        return List.copyOf(acts);
    }
}
