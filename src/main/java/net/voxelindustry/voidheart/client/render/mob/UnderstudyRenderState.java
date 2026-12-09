package net.voxelindustry.voidheart.client.render.mob;

import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.voxelindustry.voidheart.common.content.theatre.UnderstudyRepertoire.Act;
import org.jspecify.annotations.Nullable;

public class UnderstudyRenderState extends HumanoidRenderState
{
    public @Nullable Act act;
    /** Ticks into the act it plays, with the partial tick. */
    public float actTicks;
    public boolean performing;
    public @Nullable Act prop;
    public boolean lit;
    public float learnTicks;
    public boolean airborne;
}
