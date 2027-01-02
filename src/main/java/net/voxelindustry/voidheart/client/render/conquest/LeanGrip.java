package net.voxelindustry.voidheart.client.render.conquest;

import net.minecraft.world.phys.Vec3;

/** A piece of ground held by the pointer, which the land is moved by. */
public final class LeanGrip
{
    private final LeanView view;
    private final Vec3     ground;

    LeanGrip(LeanView view, Vec3 ground)
    {
        this.view = view;
        this.ground = ground;
    }

    public void drag(double x, double y)
    {
        view.drag(ground, x, y);
    }
}
