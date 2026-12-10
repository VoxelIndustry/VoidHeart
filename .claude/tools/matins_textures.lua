-- Draws the sheet of the figure at the foot of the bed: pale, cold, dead-looking skin, never the enderman's black. 4x4 swatches that each face of its
-- boxes samples whole, speckled a shade up or down so no face is a flat fill. Top row: skin, lit skin, shaded skin, hollow. Second row: nail, knuckle.
-- Then an 8x8 chest with its ribs showing through, and an 8x12 face, as tall as the head, with sunken sockets and a wide gaping mouth, both read with
-- their top toward the head.
-- Run from the repository root:
--   "/c/Program Files (x86)/Steam/steamapps/common/Aseprite/Aseprite.exe" -b --script-param "out=src/main/resources/assets/voidheart/textures/entity/curse_matins.png" --script .claude/tools/matins_textures.lua

local pc = app.pixelColor
local out = app.params["out"] or "curse_matins.png"

local function hex(value)
  return { (value >> 16) & 0xFF, (value >> 8) & 0xFF, value & 0xFF }
end

-- Waxy and a little sallow, its shade going cold, so it reads as skin rather than a skeleton's bone
local SKIN    = { hex(0xC4BEAF), hex(0xD0CABB), hex(0xB4AE9F) }
local LIT     = { hex(0xD8D2C4), hex(0xE4DED0), hex(0xCCC6B8) }
local SHADE   = { hex(0x88867B), hex(0x96948A), hex(0x76746A) }
local HOLLOW  = { hex(0x1A0E0E), hex(0x241416), hex(0x0C0606) }
local NAIL    = { hex(0x9A8E70), hex(0xAC9F80), hex(0x847A60) }
local KNUCKLE = { hex(0x9A968E), hex(0xACA8A0), hex(0x86827A) }

-- Each swatch: its corner and its tones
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

local RIBS = {
  "ssssssss",
  "dllsslld",
  "ssssssss",
  "dllsslld",
  "ssssssss",
  "dllsslld",
  "ssssssss",
  "sssddsss",
}

local FACE = {
  "ssssssss",
  "slllllls",
  "ssssssss",
  "ddssssdd",
  "dddssddd",
  "dhhsshhd",
  "sdhllhds",
  "lsdssdsl",
  "dssssssd",
  "dhhhhhhd",
  "dhhhhhhd",
  "sdhhhhds",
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
    for x = 0, 7 do
      local tone = TONES[rows[y + 1]:sub(x + 1, x + 1)]
      put(sx + x, sy + y, tone, SCATTER[(y % 4) + 1][(x % 4) + 1])
    end
  end
end

pattern(RIBS, 16, 0)
pattern(FACE, 24, 0)

img:saveAs(out)
print("Saved " .. out)
