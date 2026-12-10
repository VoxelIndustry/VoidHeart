-- Draws the sheet of the thing riding a player's back: a gaunt, child-sized body of ashen grey skin over bone. 4x4 swatches that each face of its
-- boxes samples whole, speckled a shade up or down so no face is a flat fill. Top row: skin, lit skin, shaded skin, hollow. Below them nail and
-- knuckle, then the back of its skull. Then an 8x8 back with its spine and shoulder blades, an 8x8 side with its ribs, and an 8x12 face with smooth
-- skin where its eyes would be, all read with their top toward the head.
-- Run from the repository root:
--   "/c/Program Files (x86)/Steam/steamapps/common/Aseprite/Aseprite.exe" -b --script-param "out=src/main/resources/assets/voidheart/textures/entity/curse_stigma.png" --script .claude/tools/stigma_textures.lua

local pc = app.pixelColor
local out = app.params["out"] or "curse_stigma.png"

local function hex(value)
  return { (value >> 16) & 0xFF, (value >> 8) & 0xFF, value & 0xFF }
end

-- Ash grey with no warmth left in it, darker than the bearer's skin so it reads against them
local SKIN    = { hex(0x8E8C88), hex(0x9A9894), hex(0x82807C) }
local LIT     = { hex(0xACAAA5), hex(0xB8B6B0), hex(0xA09E99) }
local SHADE   = { hex(0x5C5A58), hex(0x66645F), hex(0x514F4D) }
local HOLLOW  = { hex(0x161312), hex(0x1F1A19), hex(0x0C0A0A) }
local NAIL    = { hex(0x34302D), hex(0x3E3936), hex(0x2A2725) }
local KNUCKLE = { hex(0x7A7874), hex(0x86847F), hex(0x6E6C68) }

local SWATCHES = {
  { 0, 0, SKIN },
  { 4, 0, LIT },
  { 8, 0, SHADE },
  { 12, 0, HOLLOW },
  { 0, 4, NAIL },
  { 4, 4, KNUCKLE },
}

-- About two pixels in five a shade off, in a fixed scatter
local SCATTER = {
  { 0, 1, 0, 2 },
  { 2, 0, 0, 1 },
  { 0, 0, 1, 0 },
  { 1, 2, 0, 0 },
}

-- s skin, l lit, d shaded, h hollow
local TONES = { s = SKIN, l = LIT, d = SHADE, h = HOLLOW }

local SPINE = {
  "ssdlldss",
  "slsddsls",
  "ldsllsdl",
  "sdsddsds",
  "sssllsss",
  "dssddssd",
  "sssllsss",
  "dssddssd",
}

local RIBS = {
  "ssssssss",
  "llllllld",
  "ddsddsdd",
  "llllllld",
  "ddsddsdd",
  "llllllld",
  "ddsddsdd",
  "ssssssss",
}

local SKULL = {
  "ssllllss",
  "slssssls",
  "ssssdsss",
  "sdssssss",
  "ssssssds",
  "sssdssss",
  "dsssssds",
  "ddssssdd",
}

-- No eyes: smooth skin bulging a little where they would be, with nothing dark until the narrow nose and the thin mouth hanging open
local FACE = {
  "ssssssss",
  "slllllls",
  "ssssssss",
  "ssssssss",
  "sllsslls",
  "ssssssss",
  "sssllsss",
  "sssddsss",
  "dssssssd",
  "ddhhhhdd",
  "dsdhhdsd",
  "sddssdds",
}

local img = Image(32, 16, ColorMode.RGB)
img:clear(pc.rgba(0, 0, 0, 0))

local function put(x, y, tone, pick)
  local c = tone[1 + pick]
  img:drawPixel(x, y, pc.rgba(c[1], c[2], c[3], 255))
end

for _, swatch in ipairs(SWATCHES) do
  for y = 0, 3 do
    for x = 0, 3 do
      put(swatch[1] + x, swatch[2] + y, swatch[3], SCATTER[y + 1][x + 1])
    end
  end
end

local function pattern(rows, sx, sy)
  for y = 0, #rows - 1 do
    assert(#rows[y + 1] == 8, "row " .. y .. " is not 8 wide")
    for x = 0, 7 do
      local tone = TONES[rows[y + 1]:sub(x + 1, x + 1)]
      put(sx + x, sy + y, tone, SCATTER[(y % 4) + 1][(x % 4) + 1])
    end
  end
end

pattern(SKULL, 0, 8)
pattern(FACE, 8, 4)
pattern(SPINE, 16, 0)
pattern(RIBS, 24, 0)

img:saveAs(out)
print("Saved " .. out)
