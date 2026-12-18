package net.voxelindustry.voidheart.client.screen;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.common.content.research.SharedPages;

/**
 * Both ends of a research page sent to chat on the client: a page's share button asks the server to name it, and a click on the name opens it in the
 * reader's own research, read away from any repository, only if it is in their sight, so a shared page never shows what they have yet to find.
 */
public final class SharedPageLinks
{
    private SharedPageLinks()
    {
    }

    static void share(SharedPages.Kind kind, Identifier id)
    {
        ClientPlayNetworking.send(new SharedPages.Share(kind, id));
    }

    /** Opens the page a shared name links to, or says it lies past what the reader knows. */
    public static void open(SharedPages.Link link)
    {
        var player = Minecraft.getInstance().player;
        if (player == null)
            return;
        boolean known = switch (link.kind())
        {
            case ITEM -> ResearchScreen.destinationOf(link.id()).leadsAnywhere();
            case LITANY -> ResearchScreen.litanyInSight(link.id());
            case GUIDE -> ResearchScreen.guideInSight(link.id());
        };
        if (!known)
        {
            player.sendOverlayMessage(Component.translatable("voidheart.page.shared.unknown"));
            return;
        }
        switch (link.kind())
        {
            case ITEM -> ResearchScreen.read(link.id());
            case LITANY -> ResearchScreen.readLitany(link.id());
            case GUIDE -> ResearchScreen.readGuide(link.id());
        }
    }
}
