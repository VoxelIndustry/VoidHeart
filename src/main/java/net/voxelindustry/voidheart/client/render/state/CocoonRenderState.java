package net.voxelindustry.voidheart.client.render.state;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

public class CocoonRenderState extends LivingEntityRenderState
{
    /** How grown, from 0 to 1 */
    public float growth;
    /** How near to waking the noise it heard has brought it, from 0 to 1 */
    public float unrest;
    /** How far into bursting open, from 0 to 1 */
    public float breaking;
    /** The side of the block it hangs from, or null standing */
    public net.minecraft.core.@org.jspecify.annotations.Nullable Direction cling;
}
