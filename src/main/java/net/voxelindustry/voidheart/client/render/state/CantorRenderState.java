package net.voxelindustry.voidheart.client.render.state;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.voxelindustry.voidheart.common.content.cathedral.CantorChant;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

public class CantorRenderState extends LivingEntityRenderState
{
    public CantorChant.Stage stage = CantorChant.Stage.REST;
    /** How far into its stage the phrase stands, from 0 to 1. */
    public float progress;
    /** How long its line has been broken, in ticks, or -1 when whole. */
    public float brokenAge = -1;
    /** How bright the threads flare from a shared blow, from 0 to 1. */
    public float flash;
    public float attack;
    public float bodyYaw;
    /** Where each thread ends, from the Cantor's feet. */
    public final List<Vector3f> threads = new ArrayList<>();
}
