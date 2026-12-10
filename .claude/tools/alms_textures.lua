-- Draws the alms hand's sheet: 4x4 swatches in the maw's flesh palette that each face of its boxes samples whole, speckled a shade up or down so no
-- face is a flat fill. Top row: flesh, lit flesh, dark flesh, bone. Second row: wet knuckle, bone shade.
-- Run from the repository root:
--   "/c/Program Files (x86)/Steam/steamapps/common/Aseprite/Aseprite.exe" -b --script-param "out=src/main/resources/assets/voidheart/textures/entity/curse_alms.png" --script .claude/tools/alms_textures.lua

local pc = app.pixelColor
local out = app.params["out"] or "curse_alms.png"

local function hex(value)
  return { (value >> 16) & 0xFF, (value >> 8) & 0xFF, value & 0xFF }
end

-- Each swatch: its main tone, then a shade up and a shade down
local SWATCHES = {
  { 0, 0, hex(0x5E2A33), hex(0x72363F), hex(0x54242D) },
  { 4, 0, hex(0x7A3E46), hex(0x8C4C55), hex(0x6E3840) },
  { 8, 0, hex(0x2A1218), hex(0x3E1C24), hex(0x1E0A10) },
  { 12, 0, hex(0xA49A88), hex(0xB8AE9A), hex(0x7E766A) },
  { 0, 4, hex(0x8C4C55), hex(0xA4626A), hex(0x7A3E46) },
  { 4, 4, hex(0x7E766A), hex(0xA49A88), hex(0x5E574E) },
}

-- About two pixels in five a shade off, in a fixed scatter
local SCATTER = {
  { 0, 1, 0, 2 },
  { 2, 0, 0, 1 },
  { 0, 0, 1, 0 },
  { 1, 2, 0, 0 },
}

local img = Image(16, 16, ColorMode.RGB)
img:clear(pc.rgba(0, 0, 0, 0))
for _, swatch in ipairs(SWATCHES) do
  local sx, sy = swatch[1], swatch[2]
  for y = 0, 3 do
    for x = 0, 3 do
      local pick = SCATTER[y + 1][x + 1]
      local c = swatch[3 + pick]
      img:drawPixel(sx + x, sy + y, pc.rgba(c[1], c[2], c[3], 255))
    end
  end
end
img:saveAs(out)
print("Saved " .. out)
