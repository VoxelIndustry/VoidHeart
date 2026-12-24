package net.voxelindustry.voidheart.client.glebe;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.voxelindustry.voidheart.client.ResearchUnlocks;
import net.voxelindustry.voidheart.client.screen.HerbalScreen;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.GlebeContent;
import net.voxelindustry.voidheart.common.content.glebe.Harmony;
import net.voxelindustry.voidheart.common.content.glebe.ScionItem;
import net.voxelindustry.voidheart.common.content.glebe.herbal.Herbal;
import net.voxelindustry.voidheart.common.content.glebe.herbal.HerbalItem;
import net.voxelindustry.voidheart.common.content.glebe.herbal.HerbalPayloads;
import net.voxelindustry.voidheart.common.content.glebe.herbal.Lookalikes;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** The client's copy of its player's {@link Herbal}, kept up as the server writes in it, and what they and their covenant call each strain. */
public final class ClientHerbal
{
    private static Herbal herbal = new Herbal();
    /** Read by the integrated server's thread too, as it asks a scion's name. */
    private static volatile Map<Genome, String> names = Map.of();
    private static int revision;
    private static Lookalikes lookalikes = Lookalikes.NONE;
    private static int lookalikesAt = -1;

    private ClientHerbal()
    {
    }

    public static void register()
    {
        ClientPlayNetworking.registerGlobalReceiver(HerbalPayloads.Written.TYPE, (written, context) ->
        {
            herbal.read(written.page());
            revision++;
        });
        ClientPlayNetworking.registerGlobalReceiver(HerbalPayloads.Names.TYPE, (sent, context) ->
        {
            names = Map.copyOf(sent.names());
            revision++;
        });
        ScionItem.strainNames = strain -> names.get(strain);
        ScionItem.harmonyLines = ClientHerbal::harmonyLines;
        HerbalItem.open = () -> Minecraft.getInstance().gui.setScreen(new HerbalScreen(null));
    }

    public static void clear()
    {
        herbal = new Herbal();
        names = Map.of();
        revision++;
        HerbalScreen.close();
    }

    public static Herbal get()
    {
        return herbal;
    }

    /** Counts what the server has written since the game started, so a screen knows to lay itself out again. */
    public static int revision()
    {
        return revision;
    }

    /** What tells apart the strains grown that read the same, worked out again once something was written. */
    public static Lookalikes lookalikes()
    {
        if (lookalikesAt != revision)
        {
            lookalikes = Lookalikes.of(herbal.grown().keySet());
            lookalikesAt = revision;
        }
        return lookalikes;
    }

    public static @Nullable String nameOf(Genome strain)
    {
        return names.get(strain);
    }

    /** What a scion tells of the harmonies its strain's genes make: each one found, and that there is another where there is. */
    private static List<Component> harmonyLines(Genome strain)
    {
        var lines = new ArrayList<Component>();
        if (!seesHidden())
            return lines;
        boolean unfound = false;
        for (var chord : Harmony.of(strain))
        {
            if (herbal.found().contains(chord))
                lines.add(Component.translatable(MODID + ".scion.harmony", Component.translatable(chord.harmony().nameKey()), Component.translatable(chord.lineKey()))
                        .withStyle(ChatFormatting.GOLD));
            else
                unfound = true;
        }
        if (unfound)
            lines.add(Component.translatable(MODID + ".scion.harmony.unfound").withStyle(ChatFormatting.DARK_GRAY));
        return lines;
    }

    public static boolean seesHidden()
    {
        return ResearchUnlocks.knows(GlebeContent.HIDDEN_SEED);
    }

    public static void rename(Genome strain, String name)
    {
        ClientPlayNetworking.send(new HerbalPayloads.Rename(strain, name));
    }
}
