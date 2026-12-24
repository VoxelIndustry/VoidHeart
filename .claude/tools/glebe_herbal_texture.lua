-- The Herbal: a gardener's book in worn violet leather, a pressed sprig on its cover and another marking its page.
--   Aseprite.exe -b --script-param "out=src/main/resources/assets/voidheart/textures/item/herbal.png" --script .claude/tools/glebe_herbal_texture.lua
local pc = app.pixelColor
local function hex(v) return pc.rgba(v >> 16, (v >> 8) & 255, v & 255, 255) end

-- o outline, s spine, c cover, l its lit edge, d its worn shade, p pages, q their shade, b cord,
-- g sprig, t its lit leaves, k its stem
local COLOURS = {
  o = 0x1E1420, s = 0x38243F, c = 0x4C3056, l = 0x6A4676, d = 0x412949, p = 0xD8CBA6, q = 0xA99B78,
  b = 0x8A6A3A, g = 0x5E8A4C, t = 0x9CC474, k = 0x3F5E38,
}
local ROWS = {
  "...........t....",
  "..oooooooogtgo..",
  ".oslllllllkgllo.",
  ".osccccccccccco.",
  ".oscccccctccdco.",
  ".oscdctccgtccco.",
  ".oscccgtckgccco.",
  ".obbccggkkccbbo.",
  ".oscccckgctcdco.",
  ".oscdccckgtccco.",
  ".osccccckgcccco.",
  ".osccccckccccco.",
  ".osccdcccccccdo.",
  ".osddddddddddoo.",
  ".oqppppppppppqo.",
  "..oooooooooooo..",
}

local image = Image(16, 16, ColorMode.RGB)
for y, row in ipairs(ROWS) do
  assert(#row == 16, "row " .. y .. " is " .. #row)
  for x = 1, 16 do
    local colour = COLOURS[row:sub(x, x)]
    if colour then image:drawPixel(x - 1, y - 1, hex(colour)) end
  end
end
image:saveAs(app.params["out"])
