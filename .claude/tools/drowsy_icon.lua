-- Draws the Drowsy effect's icon, a closed eye asleep.
-- Aseprite -b --script .claude/tools/drowsy_icon.lua
local OUT = "src/main/resources/assets/voidheart/textures/gui/sprites/mob_effect/drowsy.png"
local COLOURS = { o = 0x1B1017, l = 0xC6CEF6, m = 0x9AA8E8, d = 0x6470B4, k = 0x3E4478, s = 0xE4E8FF }
local ROWS = {
    "..................",
    "...........oooooo.",
    "...........osssso.",
    "...........oooslo.",
    "......ooooo.oslo..",
    "......ossso.osooo.",
    "......oolso.ossso.",
    "......oslo..ooooo.",
    "......ossso.......",
    ".oo...ooooo....oo.",
    "omlo..........omdo",
    "omlloo......oomddo",
    ".ommlloooooollmdo.",
    "..ommmlllllmmmdo..",
    ".oooddmmmmmmddooo.",
    "odko.oodoodoo.okdo",
    ".oo.okdo.okdo..oo.",
    ".....oo...oo......",
}
local sprite = Sprite(18, 18, ColorMode.RGB)
local image = Image(18, 18, ColorMode.RGB)
for y, row in ipairs(ROWS) do
    assert(#row == 18, "row " .. y)
    for x = 1, 18 do
        local colour = COLOURS[row:sub(x, x)]
        if colour then
            image:drawPixel(x - 1, y - 1, app.pixelColor.rgba(colour >> 16, (colour >> 8) & 255, colour & 255, 255))
        end
    end
end
sprite.cels[1].image = image
sprite.cels[1].position = Point(0, 0)
sprite:saveCopyAs(OUT)
