package net.voxelindustry.voidheart.mixin.client;

import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.util.List;

/**
 * Takes back lines only this client ever wrote into its chat, leaving no trace in the history.
 */
@Mixin(ChatComponent.class)
public interface ChatComponentAccessor
{
    @Accessor("allMessages")
    List<GuiMessage> voidheart$allMessages();

    @Invoker("refreshTrimmedMessages")
    void voidheart$refreshTrimmedMessages();
}
