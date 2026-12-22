-- Travel Anchor item texture: a voidstone anchor with bronze arms and a violet glint of folded space in its ring and shank.
-- Run: Aseprite.exe -b --script-param "dir=src/main/resources/assets/voidheart/textures/item" --script .claude/tools/travel_anchor_texture.lua
local pc = app.pixelColor
local function hex(h)
  return pc.rgba(tonumber(h:sub(2, 3), 16), tonumber(h:sub(4, 5), 16), tonumber(h:sub(6, 7), 16), 255)
end

local COLOURS = {
  O = hex("#130D0E"), -- outline
  L = hex("#C89D5E"), -- bronze lit
  B = hex("#9C7444"), -- bronze
  D = hex("#6A4A2A"), -- bronze shaded
  S = hex("#45464B"), -- voidstone lit
  s = hex("#2D262F"), -- voidstone shaded
  V = hex("#9D7BFF"), -- folded space
  W = hex("#D9CCFF"), -- folded space, its glint
  v = hex("#4A3880"), -- folded space, deep
}

local ROWS = {
  "......OOOO......",
  ".....OLBBDO.....",
  ".....OBWVDO.....",
  ".....OLDDDO.....",
  "..OOOOOSsOOOOO..",
  "..OLLBBSsBBBDO..",
  "..OOOOOSsOOOOO..",
  "......OSsO......",
  "......OSvO......",
  "......OSVO......",
  ".O....OSvO....O.",
  "OLO...OSsO...ODO",
  "OBBO..OSsO..ODDO",
  ".OBBOOOSsOOODDO.",
  "..OOBBBSsDDDOO..",
  "....OOOOOOOO....",
}

local img = Image(16, 16, ColorMode.RGB)
img:clear(pc.rgba(0, 0, 0, 0))
for y, row in ipairs(ROWS) do
  for x = 1, 16 do
    local c = COLOURS[row:sub(x, x)]
    if c then img:drawPixel(x - 1, y - 1, c) end
  end
end
img:saveAs(app.params["dir"] .. "/travel_anchor.png")
