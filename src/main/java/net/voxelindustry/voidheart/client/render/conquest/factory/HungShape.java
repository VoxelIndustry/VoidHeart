package net.voxelindustry.voidheart.client.render.conquest.factory;

import net.voxelindustry.voidheart.client.model.abomination.AbominationBodyPlan;
import net.voxelindustry.voidheart.client.model.abomination.AbominationBodyPlan.Bone;
import net.voxelindustry.voidheart.client.model.abomination.PartsGrown;
import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;
import net.voxelindustry.voidheart.common.content.abomination.AbominationPart;
import net.voxelindustry.voidheart.common.content.conquest.factory.StationGeometry;
import org.joml.Matrix4f;
import org.joml.Vector2f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Where a design's body hangs from its hooks and where each of its parts goes on it, in blocks from under its middle, looking north. A beast hangs by its back
 * along the rail, an upright body by its shoulders across it.
 */
record HungShape(boolean upright, List<Vector3f> hooks, float feet, Vector2f half, float heart, Map<AbominationPart, List<Vector3f>> parts)
{
    static final float HIGHEST = 1.62F, LOWEST = 0.55F, ROD = 0.24F;
    /** How far under the chain an upright body's head has to be, clear of its carriage. */
    private static final float HEADROOM = 0.24F;
    private static final float APART = 0.68F;

    static HungShape of(AbominationDesign design)
    {
        var places = new HashMap<String, Matrix4f>();
        var parts = new HashMap<AbominationPart, List<Vector3f>>();
        var hooks = new ArrayList<Vector3f>();
        var half = new Vector2f();
        float heart = 0, head = 0;
        for (var bone : AbominationBodyPlan.of(design).bones())
        {
            var place = place(bone, bone.parent() == null ? new Matrix4f() : places.get(bone.parent()));
            places.put(bone.name(), place);
            for (int i = 0; i < bone.cubes().size(); i++)
            {
                var cube = bone.cubes().get(i);
                if (design.biped() && bone.role() == AbominationBodyPlan.Role.HEAD)
                    for (int corner = 0; corner < 4; corner++)
                        head = Math.max(head, stood(place.transformPosition(cube.x(), cube.y() + corner / 2 * cube.height(), cube.z() + corner % 2 * cube.depth(),
                                new Vector3f())).y + HEADROOM - ROD);
                var part = PartsGrown.part(design, bone, i);
                if (part != null)
                    parts.computeIfAbsent(part, key -> new ArrayList<>()).add(stood(place.transformPosition(cube.x() + cube.width() / 2, cube.y() + cube.height() / 2,
                            cube.z() + cube.depth() / 2, new Vector3f())));
            }
            if (bone.role() != AbominationBodyPlan.Role.TORSO)
                continue;
            var trunk = bone.cubes().getFirst();
            half.set(trunk.width() / 32, (design.biped() ? trunk.height() : trunk.depth()) / 32);
            heart = stood(place.transformPosition(0, 0, 0, new Vector3f())).y;
            for (int side = -1; side <= 1; side += 2)
                hooks.add(stood(place.transformPosition(design.biped() ? new Vector3f(side * Math.min(APART * 8, trunk.width() / 2 - 1.5F), 0, trunk.z() + 0.5F)
                        : new Vector3f(0, trunk.y() + 0.5F, side * Math.min(APART * 8, trunk.depth() / 2 - 1.5F)))));
        }
        float back = Math.max(head, Math.max(hooks.getFirst().y, hooks.getLast().y));
        return new HungShape(design.biped(), List.copyOf(hooks), Math.clamp(StationGeometry.CHAIN - ROD - back, LOWEST, HIGHEST), half, heart, Map.copyOf(parts));
    }

    static Matrix4f place(Bone bone, Matrix4f parent)
    {
        return new Matrix4f(parent).translate(bone.pivotX(), bone.pivotY(), bone.pivotZ()).rotateZYX(bone.roll(), 0, bone.pitch());
    }

    /** From a model's pixels, down from over its head, to blocks up from its feet, as the renderer stands it. */
    static Vector3f stood(Vector3f at)
    {
        return new Vector3f(-at.x / 16, (AbominationBodyPlan.GROUND - at.y) / 16, at.z / 16);
    }
}
