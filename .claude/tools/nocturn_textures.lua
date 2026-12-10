-- Draws the nocturn's sheet: three shapes of a single pale left eye in 4x3 cells along the top row, wide, narrowed and half-lidded. The right eye is
-- drawn as the left one's mirror.
-- Run from the repository root:
--   "/c/Program Files (x86)/Steam/steamapps/common/Aseprite/Aseprite.exe" -b --script-param "out=src/main/resources/assets/voidheart/textures/entity/curse_nocturn.png" --script .claude/tools/nocturn_textures.lua

local pc = app.pixelColor
local out = app.params["out"] or "curse_nocturn.png"

local COLORS = {
  w = pc.rgba(255, 250, 236, 255),
  b = pc.rgba(232, 224, 203, 220),
  d = pc.rgba(184, 174, 150, 120),
}

-- Wide | narrowed, its inner corner low | half-lidded
local SHEET = {
  "dwwd" .. "bw.." .. "...." .. "....",
  "dwwd" .. ".wwb" .. "dwwd" .. "....",
  "...." .. "...." .. ".bb." .. "....",
}
for _ = 4, 16 do
  table.insert(SHEET, "................")
end

local img = Image(16, 16, ColorMode.RGB)
img:clear(pc.rgba(0, 0, 0, 0))
for y, row in ipairs(SHEET) do
  for x = 1, #row do
    local color = COLORS[row:sub(x, x)]
    if color then
      img:drawPixel(x - 1, y - 1, color)
    end
  end
end
img:saveAs(out)
print("Saved " .. out)
