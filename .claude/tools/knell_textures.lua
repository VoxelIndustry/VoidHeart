-- Draws the knell's marks: two bare, too long left prints side by side, each in an 8x16 cell, wet black with a little sheen.
-- The toes stand apart from the ball, as a bare foot leaves them. Run from the repository root:
--   "/c/Program Files (x86)/Steam/steamapps/common/Aseprite/Aseprite.exe" -b --script-param "out=src/main/resources/assets/voidheart/textures/entity/curse_knell.png" --script .claude/tools/knell_textures.lua

local pc = app.pixelColor
local out = app.params["out"] or "curse_knell.png"

local COLORS = {
  c = pc.rgba(20, 12, 18, 232),
  e = pc.rgba(30, 20, 26, 160),
  s = pc.rgba(74, 60, 70, 214),
}

-- Toes up, the big toe on the inner side, which is the right for a left foot seen from above
local VARIANTS = {
  {
    "........",
    "........",
    "........",
    ".e.e.ee.",
    ".c.c.cc.",
    "........",
    ".ecccce.",
    ".ccccsc.",
    ".cccce..",
    ".ccc....",
    ".eccc...",
    ".cscce..",
    "..ece...",
    "........",
    "........",
    "........",
  },
  {
    "........",
    "........",
    "...e.ee.",
    "e.ec.cc.",
    "c.cc.cc.",
    "........",
    ".ecccce.",
    ".ccccsc.",
    ".cccce..",
    ".ecc....",
    ".ccc....",
    ".ecse...",
    "..ec....",
    "........",
    "........",
    "........",
  },
}

local img = Image(16, 16, ColorMode.RGB)
img:clear(pc.rgba(0, 0, 0, 0))

for v, rows in ipairs(VARIANTS) do
  for y, row in ipairs(rows) do
    for x = 1, #row do
      local color = COLORS[row:sub(x, x)]
      if color then
        img:drawPixel((v - 1) * 8 + x - 1, y - 1, color)
      end
    end
  end
end

img:saveAs(out)
print("Saved " .. out)
