package net.voxelindustry.voidheart.mixin.client;

import net.minecraft.client.gui.Hud;
import net.minecraft.client.gui.components.SubtitleOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Hud.class)
public interface HudAccessor
{
    @Accessor("subtitleOverlay")
    SubtitleOverlay voidheart$subtitleOverlay();

    @Accessor("toolHighlightTimer")
    int voidheart$toolHighlightTimer();

    @Accessor("toolHighlightTimer")
    void voidheart$setToolHighlightTimer(int ticks);
}
