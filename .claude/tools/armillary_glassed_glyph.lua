-- Widens the armillary sprite sheet to 256 wide, so the theme glyph row holds ids up to 15, and draws the Glassed Wastes glyph, an hourglass,
-- in theme id 8's cell. Like the others it is a white silhouette in a one-pixel dark outline, tinted by the screen.
-- Usage: Aseprite.exe -b --script-param "sheet=src/main/resources/assets/voidheart/textures/gui/armillary.png" --script .claude/tools/armillary_glassed_glyph.lua
local path = app.params["sheet"]
local pc = app.pixelColor

local source = app.open(path)
local old = Image(source.width, source.height, ColorMode.RGB)
old:drawSprite(source, 1)
source:close()

local WIDTH = 256
local sheet = Image(WIDTH, old.height, ColorMode.RGB)
sheet:drawImage(old, Point(0, 0))

local GLYPH_V = 104
local GLYPH_SIZE = 16
local ID = 8
local OUTLINE = pc.rgba(0x0B, 0x08, 0x10, 255)
local FILL = pc.rgba(255, 255, 255, 255)

-- X outline, o fill. Sand stands in the lower bulb and a grain falls through the neck; the upper bulb is emptying.
local GLYPH = {
  "XXXXXXXXXXX",
  "XoooooooooX",
  "XXXoooooXXX",
  ".XXXoooXXX.",
  "..XXoooXX..",
  "...XXoXX...",
  "....XoX....",
  "...XXoXX...",
  "..XXoooXX..",
  ".XoooooooX.",
  "XXoooooooXX",
  "XoooooooooX",
  "XXXXXXXXXXX",
}

local left = ID * GLYPH_SIZE + (GLYPH_SIZE - #GLYPH[1]) // 2
local top = GLYPH_V + (GLYPH_SIZE - #GLYPH) // 2
for y = 1, #GLYPH do
  local row = GLYPH[y]
  for x = 1, #row do
    local c = row:sub(x, x)
    if c == "X" then
      sheet:drawPixel(left + x - 1, top + y - 1, OUTLINE)
    elseif c == "o" then
      sheet:drawPixel(left + x - 1, top + y - 1, FILL)
    end
  end
end

sheet:saveAs(app.params["out"] or path)
