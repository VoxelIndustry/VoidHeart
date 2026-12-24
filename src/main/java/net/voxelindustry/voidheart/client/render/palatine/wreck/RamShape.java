package net.voxelindustry.voidheart.client.render.palatine.wreck;

import net.minecraft.util.Mth;

import static net.voxelindustry.voidheart.client.render.palatine.wreck.WreckShape.Material.*;
import static net.voxelindustry.voidheart.common.world.palatine.RamHull.*;

/**
 * The look of the tank over {@link net.voxelindustry.voidheart.common.world.palatine.RamHull}'s blocks: riveted plate over an iron frame, its lance ahead
 * along {@code z} and its left along {@code x}, stood on the floor about the middle of its turret. Its cabin is lit less than its outside.
 */
final class RamShape
{
    /** What its tracks run on: their outline, and their inner and outer faces. */
    private static final float[] BELT = { -7.2F, 0, 6.2F, 0, 7.35F, 1.3F, 7.35F, 2.1F, 6.4F, 2.95F, -7.4F, 2.95F, -8.4F, 2.2F, -8.4F, 1.2F };
    private static final float INNER = 2.5F, OUTER = 4.35F;
    private static final float SIDE = CABIN_HALF + 0.5F, END = BACK - 0.5F, ROOM_END = CABIN_FRONT + 0.5F;
    private static final float INSIDE = 0.5F;
    /** How far its lance hangs under level, and how far round its turret stopped, in radians. */
    private static final float DROOP = 0.17F, ASKEW = -0.12F;

    static final WreckShape SHAPE = WreckShape.of(RamShape::build);

    private RamShape()
    {
    }

    private static void build(WreckShape shape)
    {
        for (int side = -1; side <= 1; side += 2)
            track(shape, side);
        hull(shape);
        shape.shaded(INSIDE, RamShape::cabin);
        deck(shape);
        shape.placed(turn -> turn.rotateY(ASKEW), RamShape::turret);
        hatch(shape);
    }

    private static void track(WreckShape shape, int side)
    {
        float in = side * INNER, out = side * OUTER;
        shape.slab(FRAME, TRACK, Math.min(in, out), Math.max(in, out), BELT);
        // Its wheels, the idler and the sprocket larger, one gone to the hub on its right
        float[] wheels = { -7.1F, -5.1F, -3.1F, -1.1F, 0.9F, 2.9F, 4.9F, 6.2F };
        for (int i = 0; i < wheels.length; i++)
        {
            boolean end = i == 0 || i == wheels.length - 1;
            float z = wheels[i], y = end ? 1.55F : 0.95F, radius = end ? 1.05F : 0.85F;
            boolean lost = side < 0 && i == 5;
            shape.placed(turn -> turn.translate(out, y, z).rotateZ(-side * Mth.HALF_PI), part ->
            {
                if (!lost)
                {
                    part.drum(IRON, IRON, 8, 0, 0.14F, radius, radius);
                    part.drum(BRASS, BRASS, 8, 0.14F, 0.2F, radius * 0.55F, radius * 0.5F);
                }
                part.drum(IRON, STEEL, 6, 0, 0.27F, 0.22F, 0.18F);
            });
        }
        // Skirts hung over them, one of them hanging by a corner and one torn away
        for (int plate = 0; plate < 6; plate++)
        {
            if (side > 0 && plate == 1)
                continue;
            float z = -6.9F + plate * 2.2F;
            boolean loose = side < 0 && plate == 4;
            float x0 = Math.min(out, out + side * 0.24F), x1 = Math.max(out, out + side * 0.24F);
            shape.placed(turn ->
            {
                if (loose)
                    turn.translate(out, 2.9F, z).rotateX(0.38F).rotateZ(side * 0.14F).translate(-out, -2.9F, -z);
            }, part -> part.box(PLATE, x0 + (side > 0 ? 0.02F : 0), 1.75F, z, x1 - (side > 0 ? 0 : 0.02F), 3.06F, z + 2.12F));
        }
        // The guard over it, and its bracket at either end
        shape.box(PLATE, Math.min(in, side * 4.5F), 2.98F, -7.9F, Math.max(in, side * 4.5F), 3.12F, 6.1F);
        shape.box(BRASS, Math.min(in, side * 4.52F), 2.9F, 6.05F, Math.max(in, side * 4.52F), 3.2F, 6.25F);
    }

    private static void hull(WreckShape shape)
    {
        // Two walls, a floor, a roof and the nose round the cabin
        for (int side = -1; side <= 1; side += 2)
        {
            float x0 = side < 0 ? -INNER - 0.02F : SIDE, x1 = side < 0 ? -SIDE : INNER + 0.02F;
            shape.box(PLATE, x0, 0.4F, END, x1, DECK, ROOM_END);
            // The rim of the deck, and rivets of brass along the ends
            shape.box(IRON, side < 0 ? x0 - 0.06F : x1 - 0.1F, 4.7F, END - 0.03F, side < 0 ? x0 + 0.1F : x1 + 0.06F, DECK + 0.07F, 5.4F);
        }
        shape.box(PLATE, -SIDE, 0.4F, END, SIDE, CABIN_FLOOR - 0.02F, ROOM_END);
        shape.box(PLATE, -SIDE, CABIN_TOP, END, SIDE, DECK, ROOM_END);
        shape.slab(PLATE, PLATE, -INNER, INNER, ROOM_END, 0.4F, 6.9F, 0.55F, 7.5F, 1.5F, 7.45F, 2.95F, 5.5F, 4.55F, 5.45F, DECK, ROOM_END, DECK);
        // The ram it is named for: a wedge of iron on its nose, one side of it sheared off
        shape.slab(IRON, STEEL, -2.2F, 1.1F, 7.2F, 0.75F, 8.6F, 1.35F, 8.5F, 1.75F, 7.2F, 2.35F);
        shape.box(TORN, 1.05F, 0.95F, 7.3F, 2.1F, 2.1F, 7.6F);
        // Its driver's slit, and a lamp either side with its glass out
        shape.placed(turn -> turn.translate(0, 3.75F, 6.55F).rotateX(-0.69F), part ->
        {
            part.box(IRON, -0.9F, -0.35F, -0.1F, 0.9F, 0.35F, 0.2F);
            part.box(DARK, -0.7F, -0.12F, 0.1F, 0.7F, 0.1F, 0.22F);
        });
        for (int side = -1; side <= 1; side += 2)
        {
            float x = side * 1.85F;
            shape.placed(turn -> turn.translate(x, 3.55F, 6.75F).rotateX(Mth.HALF_PI - 0.2F), part ->
            {
                part.drum(BRASS, DARK, 8, 0, 0.45F, 0.3F, 0.36F);
            });
        }
        // What stopped it: its left flank laid open to the frame, the plate round the wound peeled back
        shape.box(TORN, INNER, 3.25F, -4.1F, INNER + 0.05F, 4.65F, -0.6F);
        shape.placed(turn -> turn.translate(INNER, 4.6F, -4.1F).rotateZ(-0.85F), part -> part.box(PLATE, 0, 0, 0, 0.12F, 0.9F, 1.5F));
        shape.placed(turn -> turn.translate(INNER, 4.6F, -2.4F).rotateZ(-1.35F).rotateX(0.2F), part -> part.box(PLATE, 0, 0, 0, 0.12F, 1.1F, 1.2F));
        shape.placed(turn -> turn.translate(INNER, 3.3F, -0.6F).rotateY(0.9F), part -> part.box(PLATE, 0, 0, 0, 0.12F, 1.2F, 0.8F));
    }

    /** What is seen through the hatch: its walls ribbed, a desk of gauges at the front under its slit, a seat, and a chain that held something up. */
    private static void cabin(WreckShape shape)
    {
        float high = CABIN_TOP;
        for (int side = -1; side <= 1; side += 2)
        {
            float wall = side * SIDE;
            for (float z = -7.4F; z < ROOM_END; z += 2.4F)
                shape.box(IRON, Math.min(wall, wall - side * 0.12F), 1, z, Math.max(wall, wall - side * 0.12F), high, z + 0.3F);
            shape.box(BRASS, Math.min(wall - side * 0.04F, wall - side * 0.16F), 2.7F, -8, Math.max(wall - side * 0.04F, wall - side * 0.16F), 2.82F, ROOM_END);
        }
        shape.box(GRILLE, -SIDE + 0.02F, 0.98F, END + 0.02F, SIDE - 0.02F, 1.01F, ROOM_END - 0.02F);
        shape.box(IRON, -1.4F, 1, 2.95F, 1.4F, 1.95F, ROOM_END);
        shape.placed(turn -> turn.translate(0, 1.95F, 2.95F).rotateX(-0.6F), part ->
        {
            part.box(BRASS, -1.35F, 0, 0, 1.35F, 0.65F, 0.12F);
            for (int gauge = 0; gauge < 3; gauge++)
            {
                float x = -0.9F + gauge * 0.9F;
                part.placed(turn -> turn.translate(x, 0.33F, 0).rotateX(-Mth.HALF_PI), dial -> dial.drum(IRON, DARK, 8, 0, 0.07F, 0.24F, 0.22F));
            }
        });
        shape.box(DARK, -0.8F, 3.1F, ROOM_END - 0.06F, 0.8F, 3.35F, ROOM_END - 0.01F);
        shape.box(CABLE, 0.5F, 1, 1.3F, 1.2F, 1.5F, 2);
        shape.box(CABLE, 0.5F, 1.5F, 1.3F, 1.2F, 2.4F, 1.45F);
        for (int lever = 0; lever < 3; lever++)
        {
            float x = -1.2F + lever * 0.28F, lean = 0.35F - lever * 0.3F;
            shape.placed(turn -> turn.translate(x, 1, 2.5F).rotateX(lean), part ->
            {
                part.box(STEEL, -0.04F, 0, -0.04F, 0.04F, 0.95F, 0.04F);
                part.box(BRASS, -0.08F, 0.95F, -0.08F, 0.08F, 1.1F, 0.08F);
            });
        }
        // The turret's basket, hung through the roof
        shape.placed(turn -> turn.translate(0, high - 0.12F, 0), part -> part.ring(BRASS, 12, 1.1F, 1.35F, 0.1F));
    }

    /** The engine under its grilles behind the turret, and its two stacks, one of them snapped short and lying by its foot. */
    private static void deck(WreckShape shape)
    {
        shape.box(GRILLE, -1.9F, DECK, -5.1F, 1.9F, DECK + 0.06F, -3.1F);
        shape.box(IRON, -2.1F, DECK, -7.4F, 2.1F, DECK + 0.3F, -5.4F);
        shape.placed(turn -> turn.translate(-1.2F, DECK + 0.3F, -6.4F), RamShape::stack);
        shape.placed(turn -> turn.translate(1.2F, DECK + 0.3F, -6.4F), part ->
        {
            part.drum(BRASS, IRON, 8, 0, 0.3F, 0.55F, 0.5F);
            part.drum(IRON, DARK, 8, 0.3F, 1.1F, 0.4F, 0.4F);
            part.drum(TORN, DARK, 8, 1.1F, 1.35F, 0.42F, 0.34F);
        });
        shape.box(IRON, -2.3F, 3.15F, -8.75F, -1.7F, 4.9F, -8.45F);
        shape.box(IRON, 1.7F, 3.15F, -8.75F, 2.3F, 4.9F, -8.45F);
    }

    private static void stack(WreckShape part)
    {
        part.drum(BRASS, IRON, 8, 0, 0.3F, 0.55F, 0.5F);
        part.drum(IRON, IRON, 8, 0.3F, 2.6F, 0.4F, 0.4F);
        part.drum(BRASS, BRASS, 8, 1.35F, 1.55F, 0.45F, 0.45F);
        part.drum(BRASS, DARK, 8, 2.6F, 3, 0.46F, 0.62F);
    }

    private static void turret(WreckShape shape)
    {
        float flat = TURRET_FLAT;
        shape.drum(BRASS, BRASS, 16, DECK + 0.02F, DECK + 0.28F, 2.55F, 2.55F);
        shape.drum(PLATE, PLATE, 8, DECK + 0.28F, TOP - 0.45F, flat, flat * 0.97F);
        shape.drum(IRON, PLATE, 8, TOP - 0.45F, TOP, flat, flat * 0.86F);
        // Cut deep across its cheek by something long and sharp, twice
        for (int cut = 0; cut < 2; cut++)
        {
            float y = 6.55F + cut * 0.5F, tilt = 0.5F - cut * 0.16F;
            shape.placed(turn -> turn.rotateY(-0.785F).translate(0.1F, y, flat * 0.92F + 0.02F).rotateZ(tilt), part ->
            {
                part.box(DARK, -0.85F, -0.09F, -0.2F, 0.85F, 0.09F, 0.08F);
                part.box(STEEL, -0.9F, 0.09F, -0.2F, 0.9F, 0.14F, 0.1F);
            });
        }
        // The cupola, its lid thrown back
        shape.placed(turn -> turn.translate(-0.8F, TOP, -0.7F), part ->
        {
            part.drum(IRON, DARK, 8, 0, 0.4F, 0.85F, 0.8F);
            part.placed(turn -> turn.translate(0, 0.42F, -0.8F).rotateX(-0.35F), lid -> lid.box(PLATE, -0.65F, 0, -0.08F, 0.65F, 1.25F, 0.08F));
        });
        shape.box(BRASS, 0.7F, TOP, 0.3F, 1.2F, TOP + 0.35F, 0.8F);
        shape.box(DARK, 0.75F, TOP + 0.05F, 0.78F, 1.15F, TOP + 0.3F, 0.83F);
        // The ball its lance turns in, and the lance: a barrel in four rings, its last throw split its mouth open
        shape.placed(turn -> turn.translate(0, 6.45F, flat * 0.9F), part ->
        {
            part.box(IRON, -1.05F, -0.95F, -0.4F, 1.05F, 0.95F, 0.25F);
            part.placed(turn -> turn.rotateX(Mth.HALF_PI + DROOP), RamShape::lance);
        });
    }

    private static final float TURRET_FLAT = 2.7F;

    private static void lance(WreckShape part)
    {
        part.drum(STEEL, STEEL, 8, -0.2F, 0.75F, 0.8F, 0.55F);
        part.drum(IRON, IRON, 8, 0.75F, 5.9F, 0.34F, 0.28F);
        for (int ring = 0; ring < 4; ring++)
        {
            float y = 1.4F + ring * 1.15F;
            part.drum(BRASS, BRASS, 8, y, y + 0.28F, 0.5F, 0.46F);
        }
        for (int rail = 0; rail < 3; rail++)
        {
            float turned = rail * Mth.TWO_PI / 3 + 0.5F;
            part.placed(turn -> turn.rotateY(turned), rod -> rod.box(BRASS, -0.05F, 0.8F, 0.4F, 0.05F, 5.2F, 0.5F));
        }
        for (int petal = 0; petal < 5; petal++)
        {
            float turned = petal * Mth.TWO_PI / 5, open = 0.35F + petal * 37 % 5 * 0.14F;
            part.placed(turn -> turn.rotateY(turned).translate(0, 5.85F, 0.24F).rotateX(open), leaf -> leaf.box(STEEL, -0.16F, 0, -0.05F, 0.16F, 0.75F, 0.05F));
        }
        part.drum(DARK, DARK, 8, 5.6F, 5.95F, 0.2F, 0.2F);
    }

    /** Its way in at the back: one leaf hung open, the other off its hinges on the floor, and the step before it. */
    private static void hatch(WreckShape shape)
    {
        float back = END - 0.04F;
        shape.box(IRON, -SIDE - 0.18F, CABIN_TOP, back, SIDE + 0.18F, CABIN_TOP + 0.2F, END + 0.1F);
        for (int side = -1; side <= 1; side += 2)
            shape.box(IRON, side < 0 ? -SIDE - 0.18F : SIDE, 0.9F, back, side < 0 ? -SIDE : SIDE + 0.18F, CABIN_TOP, END + 0.1F);
        shape.placed(turn -> turn.translate(SIDE + 0.05F, 1, END).rotateY(0.35F), part ->
        {
            part.box(PLATE, 0, 0, -1.5F, 0.16F, 3, 0);
            part.box(BRASS, -0.05F, 1.3F, -1.35F, 0.21F, 1.7F, -1.05F);
        });
        shape.placed(turn -> turn.translate(-2.6F, 0.02F, END - 2).rotateY(0.6F), part ->
        {
            part.box(PLATE, -0.75F, 0, -1.5F, 0.75F, 0.16F, 1.5F);
            part.box(BRASS, 0.3F, 0.02F, -0.2F, 0.6F, 0.24F, 0.2F);
        });
        shape.box(IRON, -SIDE, 0, END - 1, SIDE, 0.5F, END);
    }
}
