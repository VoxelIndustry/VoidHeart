package net.voxelindustry.voidheart.common.content.conquest.portal;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.GlobalPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** Every {@link Hold}, by a number of its own its portals and the war that fills it keep. */
public final class Holds extends SavedData
{
    public static final long NONE = 0;

    private static final Codec<Holds> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.unboundedMap(Codec.STRING.xmap(Long::valueOf, String::valueOf), Hold.CODEC).fieldOf("holds").forGetter(holds -> holds.byNumber),
            Codec.LONG.fieldOf("last").forGetter(holds -> holds.last)
    ).apply(instance, Holds::new));

    private static final SavedDataType<Holds> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(MODID, "conquest_holds"), Holds::new, CODEC, null);

    private final Map<Long, Hold> byNumber = new HashMap<>();
    private       long            last;

    private Holds()
    {
    }

    private Holds(Map<Long, Hold> byNumber, long last)
    {
        byNumber.forEach((number, hold) -> this.byNumber.put(number, hold.telling(this::setDirty)));
        this.last = last;
    }

    private static Holds get(MinecraftServer server)
    {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public static @Nullable Hold of(MinecraftServer server, long number)
    {
        return number == NONE ? null : get(server).byNumber.get(number);
    }

    static long open(MinecraftServer server, GlobalPos core)
    {
        var holds = get(server);
        var hold = new Hold().telling(holds::setDirty);
        holds.byNumber.put(++holds.last, hold);
        hold.join(core);
        return holds.last;
    }

    /** @return the hold, forgotten and with whatever lies in it, once its last portal has left it */
    static @Nullable Hold leave(MinecraftServer server, long number, GlobalPos core)
    {
        var hold = of(server, number);
        if (hold == null || !hold.leave(core))
            return null;
        get(server).byNumber.remove(number);
        return hold;
    }
}
