package net.voxelindustry.voidheart.client.render.conquest;

import java.util.List;
import java.util.Map;

/** What each kind of fighter looks like as a figurine: a few boxes on a grid of half cells, standing on its middle and facing z. */
final class WarShapes
{
    /** @param glows whether it keeps its colour whatever way it faces */
    record Box(float x, float y, float z, float wide, float high, float deep, int rgb, boolean glows)
    {
        Box tinted(int tint, float share)
        {
            return new Box(x, y, z, wide, high, deep, WarLand.mix(rgb, tint, share), glows);
        }
    }

    /** @param hovers cells it keeps over the ground */
    record Shape(List<Box> boxes, float hovers)
    {
    }

    private static final int GLINT = 0xE9C8FF;
    private static final int SKIN  = 0xD9A988;
    private static final int STEEL = 0xC9CED6;
    private static final int BROWN = 0x6B4A30;
    private static final int BRASS = 0xB98C4A;
    private static final int STONE = 0x9A958A;

    private static final Shape LEVY = person(0xB9A67C, 0xB8432F);

    private static final Map<String, Shape> WORLD = Map.ofEntries(
            Map.entry("levy", LEVY),
            Map.entry("bowman", person(0x5C7A44, 0x44602F)),
            Map.entry("acolyte", person(0xEDE6D4, 0xD0A545)),
            Map.entry("healer", person(0xF4F2EC, 0x7FC46A)),
            Map.entry("firebrand", person(0x8C3B26, 0xFF9A3C)),
            Map.entry("sorcerer", person(0x3C5C9C, 0x8FC0F0)),
            Map.entry("knight", rider(1, BROWN, STEEL, 0xC8352A)),
            Map.entry("king", rider(1.5F, 0xE8E2D4, STEEL, 0xF2C04A)),
            Map.entry("templar", new Shape(List.of(box(0, 0, 0, 1, 1, 1, 0x8C8778), box(0, 1, 0, 1.5F, 1.5F, 1, 0xEDEAE2),
                    box(0, 2.5F, 0, 1, 0.5F, 1, 0xD0A545)), 0)),
            Map.entry("saint", new Shape(List.of(box(0, 0, 0, 1, 2.5F, 1, 0xF6F3EA), box(0, 2.5F, 0, 0.5F, 0.5F, 0.5F, SKIN),
                    glow(0, 3.5F, 0, 1.5F, 0.5F, 1.5F, 0xFFE08A)), 1)),
            Map.entry("automaton", new Shape(List.of(box(-0.4F, 0, 0, 0.5F, 1, 0.5F, 0x4B4A50), box(0.4F, 0, 0, 0.5F, 1, 0.5F, 0x4B4A50),
                    box(0, 1, 0, 1.25F, 1.25F, 0.75F, BRASS), box(-0.85F, 1, 0, 0.4F, 1.25F, 0.5F, 0x8A6636), box(0.85F, 1, 0, 0.4F, 1.25F, 0.5F, 0x8A6636),
                    box(0, 2.25F, 0, 0.6F, 0.5F, 0.6F, 0x6C7078), glow(0, 2.4F, 0.3F, 0.4F, 0.2F, 0.1F, 0xFFB050)), 0)),
            Map.entry("gun", new Shape(List.of(box(0, 0, -0.25F, 1.5F, 1, 1.5F, 0x5A5A62), box(0, 1, 0.5F, 0.5F, 0.5F, 2.5F, 0x34343A)), 0)),
            Map.entry("engine", new Shape(List.of(box(0, 0, 0, 4, 1, 4, 0x34343A), box(0, 1, 0, 3, 2, 3.5F, 0x6C7078), box(-1, 3, -1, 0.5F, 2, 0.5F, 0x4B4A50),
                    box(1, 3, -1, 0.5F, 2, 0.5F, 0x4B4A50), box(0, 2, 2.5F, 1, 1, 2, 0x34343A), glow(0, 1.5F, 1.75F, 2, 0.5F, 0.5F, 0xFF9A3C)), 0)),
            Map.entry("packbeast", new Shape(List.of(box(0, 0.5F, 0, 0.5F, 0.5F, 1.5F, 0x7C7466), box(0, 0, 0, 0.5F, 0.5F, 1, 0x5A5348),
                    box(0, 0.5F, 1, 0.5F, 1, 0.5F, 0x8C8474)), 0)),
            Map.entry("brute", beast(2.5F, 0x6E5138, 0x523A28, 0xE8DCC0)),
            Map.entry("eldest", beast(3.5F, 0x4F6A3C, 0x5B4430, 0xE8E0CC)),
            Map.entry("flier", new Shape(List.of(box(0, 0, 0, 0.5F, 0.5F, 1.5F, 0xE0D4B8), box(-1, 0.5F, 0, 1.5F, 0.5F, 0.5F, 0xC8B890),
                    box(1, 0.5F, 0, 1.5F, 0.5F, 0.5F, 0xC8B890)), 5)),
            Map.entry("giant", giant(1)),
            Map.entry("oldest", giant(1.5F)));

    private WarShapes()
    {
    }

    static Shape of(String kind, boolean army, int size)
    {
        return army ? soldier(kind, size) : WORLD.getOrDefault(kind, LEVY);
    }

    private static Box box(float x, float y, float z, float wide, float high, float deep, int rgb)
    {
        return new Box(x, y, z, wide, high, deep, rgb, false);
    }

    private static Box glow(float x, float y, float z, float wide, float high, float deep, int rgb)
    {
        return new Box(x, y, z, wide, high, deep, rgb, true);
    }

    private static Shape person(int cloth, int hood)
    {
        return new Shape(List.of(box(0, 0, 0, 0.5F, 0.5F, 0.5F, 0x4A3A2C), box(0, 0.5F, 0, 1, 1, 0.5F, cloth), box(0, 1.5F, 0, 0.5F, 0.5F, 0.5F, hood)), 0);
    }

    private static Shape rider(float grown, int horse, int armour, int plume)
    {
        return new Shape(List.of(box(0, 0, -0.75F * grown, 0.5F, 0.5F, 0.5F, 0x3E2C1E), box(0, 0, 0.75F * grown, 0.5F, 0.5F, 0.5F, 0x3E2C1E),
                box(0, 0.5F, 0, grown, grown, 2 * grown, horse), box(0, 0.5F + grown * 0.5F, 1.25F * grown, 0.5F, grown, 0.5F, horse),
                box(0, 0.5F + grown, 0, grown, grown, 0.5F * grown, armour), box(0, 0.5F + 2 * grown, 0, 0.5F, 0.5F, 0.5F, plume)), 0);
    }

    private static Shape beast(float long_, int hide, int legs, int horn)
    {
        float wide = long_ * 0.6F;
        return new Shape(List.of(box(-wide / 3, 0, -long_ / 3, 0.5F, 1, 0.5F, legs), box(wide / 3, 0, -long_ / 3, 0.5F, 1, 0.5F, legs),
                box(-wide / 3, 0, long_ / 3, 0.5F, 1, 0.5F, legs),
                box(wide / 3, 0, long_ / 3, 0.5F, 1, 0.5F, legs), box(0, 1, 0, wide, wide, long_, hide), box(0, 1 + wide / 2, long_ / 2 + 0.5F, 1, 1, 1, hide),
                box(0, 1.5F + wide / 2 + 0.5F, long_ / 2 + 0.75F, 2, 0.5F, 0.5F, horn)), 0);
    }

    private static Shape giant(float grown)
    {
        return new Shape(List.of(box(-0.75F * grown, 0, 0, grown, 2 * grown, grown, 0x6F6456), box(0.75F * grown, 0, 0, grown, 2 * grown, grown, 0x6F6456),
                box(0, 2 * grown, 0, 2.5F * grown, 2.5F * grown, 1.5F * grown, STONE),
                box(-1.75F * grown, 1.5F * grown, 0, grown, 2.5F * grown, grown, 0x8C877C),
                box(1.75F * grown, 1.5F * grown, 0, grown, 2.5F * grown, grown, 0x8C877C), box(0, 4.5F * grown, 0, grown, grown, grown, 0xA9A294)), 0);
    }

    /** The army's own, dark and violet whatever they are made of, each with its lit eyes. */
    private static Shape soldier(String kind, int size)
    {
        int hide = kind.endsWith("flesh") ? 0x8C4F78 : kind.endsWith("earth") ? 0x6C5A92 : kind.endsWith("metal") ? 0x7B7CB4 : 0x4E3A7E;
        int dark = WarLand.shade(hide, 0.6);
        if (size == 1)
            return new Shape(List.of(box(0, 0, 0, 0.5F, 0.5F, 0.75F, dark), box(0, 0.5F, 0, 0.75F, 0.75F, 0.75F, hide),
                    glow(0, 0.75F, 0.375F, 0.5F, 0.25F, 0.25F, GLINT)), 0);
        float grown = size == 2 ? 0.7F : size == 3 ? 1.05F : 1.4F;
        return new Shape(List.of(
                box(-0.5F * grown, 0, -grown, 0.5F * grown, grown, 0.5F * grown, dark), box(0.5F * grown, 0, -grown, 0.5F * grown, grown, 0.5F * grown, dark),
                box(-0.5F * grown, 0, 0.25F * grown, 0.5F * grown, grown, 0.5F * grown, dark),
                box(0.5F * grown, 0, 0.25F * grown, 0.5F * grown, grown, 0.5F * grown, dark),
                box(0, 0.75F * grown, -0.4F * grown, 1.6F * grown, 1.4F * grown, 1.7F * grown, hide),
                box(0, 2.15F * grown, -0.6F * grown, 0.8F * grown, 0.4F * grown, 0.8F * grown, WarLand.shade(hide, 1.25)),
                box(0, 1.25F * grown, 0.8F * grown, 0.9F * grown, 0.9F * grown, 0.8F * grown, WarLand.shade(hide, 1.15)),
                glow(-0.25F * grown, 1.65F * grown, 1.2F * grown, 0.25F * grown, 0.25F * grown, 0.15F * grown, GLINT),
                glow(0.25F * grown, 1.65F * grown, 1.2F * grown, 0.25F * grown, 0.25F * grown, 0.15F * grown, GLINT)), 0);
    }
}
