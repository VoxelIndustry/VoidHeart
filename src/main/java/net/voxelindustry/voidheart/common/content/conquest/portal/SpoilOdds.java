package net.voxelindustry.voidheart.common.content.conquest.portal;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

/**
 * What a loot table of a war's may pay at once, read off the table as it is written so that its pages follow a datapack's. Pure and unit tested.
 *
 * @param odds how often it is among what is paid, from 0 to 1
 */
public record SpoilOdds(Identifier item, int least, int most, float odds)
{
    public static final Codec<SpoilOdds> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Identifier.CODEC.fieldOf("item").forGetter(SpoilOdds::item),
            Codec.INT.fieldOf("least").forGetter(SpoilOdds::least),
            Codec.INT.fieldOf("most").forGetter(SpoilOdds::most),
            Codec.FLOAT.fieldOf("odds").forGetter(SpoilOdds::odds)
    ).apply(instance, SpoilOdds::new));

    public static final StreamCodec<ByteBuf, SpoilOdds> STREAM_CODEC = StreamCodec.composite(
            Identifier.STREAM_CODEC, SpoilOdds::item,
            ByteBufCodecs.VAR_INT, SpoilOdds::least,
            ByteBufCodecs.VAR_INT, SpoilOdds::most,
            ByteBufCodecs.FLOAT, SpoilOdds::odds,
            SpoilOdds::new);

    /** An item two pools pay is told once, with the chance that either does. */
    private SpoilOdds with(SpoilOdds other)
    {
        return new SpoilOdds(item, Math.min(least, other.least), most + other.most, 1 - (1 - odds) * (1 - other.odds));
    }

    /** What a table's pools pay, the likeliest first. */
    public static List<SpoilOdds> of(JsonObject table)
    {
        var found = new LinkedHashMap<Identifier, SpoilOdds>();
        for (var pool : table.getAsJsonArray("pools"))
        {
            var entries = pool.getAsJsonObject().getAsJsonArray("entries");
            int rolls = number(pool.getAsJsonObject().get("rolls"), true);
            float all = 0;
            for (var entry : entries)
                all += weight(entry.getAsJsonObject());
            for (var entry : entries)
            {
                var written = entry.getAsJsonObject();
                if (!written.has("name"))
                    continue;
                var item = Identifier.parse(written.get("name").getAsString());
                var count = count(written.get("modifier"));
                float odds = 1 - (float) Math.pow(1 - weight(written) / all, rolls);
                found.merge(item, new SpoilOdds(item, number(count, false), number(count, true) * rolls, odds), SpoilOdds::with);
            }
        }
        var odds = new ArrayList<>(found.values());
        odds.sort((one, other) -> Float.compare(other.odds, one.odds));
        return odds;
    }

    private static float weight(JsonObject entry)
    {
        return entry.has("weight") ? entry.get("weight").getAsInt() : 1;
    }

    private static JsonElement count(JsonElement modifiers)
    {
        if (modifiers == null)
            return null;
        if (!modifiers.isJsonArray())
            return modifiers.getAsJsonObject().get("count");
        for (var modifier : modifiers.getAsJsonArray())
            if (modifier.getAsJsonObject().has("count"))
                return modifier.getAsJsonObject().get("count");
        return null;
    }

    private static int number(JsonElement number, boolean most)
    {
        if (number == null)
            return 1;
        if (!number.isJsonObject())
            return Math.round(number.getAsFloat());
        var bounds = number.getAsJsonObject();
        return bounds.has(most ? "max" : "min") ? number(bounds.get(most ? "max" : "min"), most) : bounds.has("value") ? number(bounds.get("value"), most) : 1;
    }
}
