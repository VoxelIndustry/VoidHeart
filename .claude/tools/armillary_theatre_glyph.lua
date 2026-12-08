-- Draws the Grand Theatre's glyph on the armillary's bubbles, a proscenium arch with its curtains drawn back over the
-- stage, in theme id 11's cell. Like the others it is a white silhouette in a one-pixel dark outline, tinted by the
-- screen. Only that cell is cleared and drawn, so glyphs other sessions add to the same row are kept.
-- Usage: Aseprite.exe -b --script-param "sheet=src/main/resources/assets/voidheart/textures/gui/armillary.png" --script .claude/tools/armillary_theatre_glyph.lua
-- Optional: --script-param "out=<file>" to write elsewhere.
local path = app.params["sheet"]
local pc = app.pixelColor

local source = app.open(path)
local sheet = Image(source.width, source.height, ColorMode.RGB)
sheet:drawSprite(source, 1)
source:close()

local GLYPH_V = 104
local GLYPH_SIZE = 16
local ID = 11
local OUTLINE = pc.rgba(0x0B, 0x08, 0x10, 255)
local FILL = pc.rgba(255, 255, 255, 255)

-- X outline, o fill, . clear. The arch's frame and valance, the curtains swept back to their tie-backs and falling to
-- the boards, the open stage between them, and the stage's edge along the foot.
local GLYPH = {
  "..XXXXXXXXX..",
  ".XXoooooooXX.",
  "XXoooooooooXX",
  "XooooXXXooooX",
  "XoooX...XoooX",
  "XooX.....XooX",
  "XoX.......XoX",
  "XoX.......XoX",
  "XooX.....XooX",
  "XooX.....XooX",
  "XXXXXXXXXXXXX",
  "XoooooooooooX",
  "XXXXXXXXXXXXX",
}

local left = ID * GLYPH_SIZE
for y = 0, GLYPH_SIZE - 1 do
  for x = 0, GLYPH_SIZE - 1 do
    sheet:drawPixel(left + x, GLYPH_V + y, pc.rgba(0, 0, 0, 0))
  end
end

local gx = left + (GLYPH_SIZE - #GLYPH[1]) // 2
local gy = GLYPH_V + (GLYPH_SIZE - #GLYPH) // 2
for y = 1, #GLYPH do
  local row = GLYPH[y]
  for x = 1, #row do
    local c = row:sub(x, x)
    if c == "X" then
      sheet:drawPixel(gx + x - 1, gy + y - 1, OUTLINE)
    elseif c == "o" then
      sheet:drawPixel(gx + x - 1, gy + y - 1, FILL)
    end
  end
end

sheet:saveAs(app.params["out"] or path)
