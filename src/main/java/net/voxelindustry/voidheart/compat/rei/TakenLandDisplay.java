package net.voxelindustry.voidheart.compat.rei;

import com.google.gson.JsonObject;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import me.shedaniel.rei.api.common.category.CategoryIdentifier;
import me.shedaniel.rei.api.common.display.DisplaySerializer;
import me.shedaniel.rei.api.common.display.basic.BasicDisplay;
import me.shedaniel.rei.api.common.entry.EntryIngredient;
import me.shedaniel.rei.api.common.util.EntryIngredients;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootTable;
import net.voxelindustry.voidheart.common.content.conquest.haul.HaulBalance;
import net.voxelindustry.voidheart.common.content.conquest.haul.HaulContent;
import net.voxelindustry.voidheart.common.content.conquest.portal.SpoilOdds;
import net.voxelindustry.voidheart.common.content.conquest.world.Land;
import net.voxelindustry.voidheart.common.content.conquest.world.Site;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSize;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * One page of what a war's world pays: a kind of land, a seat of its people, its champion or its hauling. Made on the server, which alone has the tables.
 *
 * @see #subject()
 */
public class TakenLandDisplay extends BasicDisplay
{
    public static final CategoryIdentifier<TakenLandDisplay> CATEGORY = CategoryIdentifier.of(MODID, "taken_land");

    static final String LAND = "land/", SITE = "site/", CHAMPION = "champion", HAUL = "haul";

    public static final DisplaySerializer<TakenLandDisplay> SERIALIZER = DisplaySerializer.of(
            RecordCodecBuilder.mapCodec(instance -> instance.group(
                    Codec.STRING.fieldOf("subject").forGetter(TakenLandDisplay::subject),
                    SpoilOdds.CODEC.listOf().fieldOf("pays").forGetter(TakenLandDisplay::pays)
            ).apply(instance, TakenLandDisplay::new)),
            StreamCodec.composite(
                    ByteBufCodecs.STRING_UTF8, TakenLandDisplay::subject,
                    SpoilOdds.STREAM_CODEC.apply(ByteBufCodecs.list()), TakenLandDisplay::pays,
                    TakenLandDisplay::new));

    private final String          subject;
    private final List<SpoilOdds> pays;

    public TakenLandDisplay(String subject, List<SpoilOdds> pays)
    {
        super(List.of(), pays.stream().map(TakenLandDisplay::entry).toList());
        this.subject = subject;
        this.pays = pays;
    }

    private static EntryIngredient entry(SpoilOdds paid)
    {
        return EntryIngredients.of(new ItemStack(BuiltInRegistries.ITEM.getValue(paid.item()), paid.most()));
    }

    /** What the page is about: {@code land/<land>}, {@code site/<site>}, {@code champion} or {@code haul}. */
    public String subject()
    {
        return subject;
    }

    public List<SpoilOdds> pays()
    {
        return pays;
    }

    public static List<TakenLandDisplay> all(MinecraftServer server)
    {
        var pages = new ArrayList<TakenLandDisplay>();
        for (var land : Land.values())
            pages.add(read(server, LAND + name(land)));
        for (var site : Site.values())
            if (site != Site.NONE)
                pages.add(read(server, SITE + name(site)));
        pages.add(read(server, CHAMPION));
        pages.add(new TakenLandDisplay(HAUL, List.of(new SpoilOdds(BuiltInRegistries.ITEM.getKey(HaulContent.FIRSTLIGHT), HaulBalance.gives(WorldSize.SMALL),
                HaulBalance.gives(WorldSize.GRAND), 1))));
        return pages;
    }

    private static TakenLandDisplay read(MinecraftServer server, String subject)
    {
        var table = server.reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, Identifier.fromNamespaceAndPath(MODID, "conquest/" + subject)));
        var written = LootTable.DIRECT_CODEC.encodeStart(server.registryAccess().createSerializationContext(JsonOps.INSTANCE), table).result();
        return new TakenLandDisplay(subject, written.filter(json -> json instanceof JsonObject object && object.has("pools"))
                .map(json -> SpoilOdds.of(json.getAsJsonObject())).orElse(List.of()));
    }

    private static String name(Enum<?> value)
    {
        return value.name().toLowerCase(Locale.ROOT);
    }

    @Override
    public CategoryIdentifier<?> getCategoryIdentifier()
    {
        return CATEGORY;
    }

    @Override
    public DisplaySerializer<? extends TakenLandDisplay> getSerializer()
    {
        return SERIALIZER;
    }
}
