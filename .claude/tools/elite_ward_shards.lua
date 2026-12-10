-- Draws the shards a warded elite's ward breaks into where a blow glances off it, three shapes per dungeon mob family, in the shades of
-- that family's elite flame (see elite_flame.lua): a dark rim so they read by day, a bright face and a near-white glint.
-- Run from the repository root after changing a shape or a ramp:
--   Aseprite.exe -b --script .claude/tools/elite_ward_shards.lua
local root = "src/main/resources/assets/voidheart/textures/block/"
local pc = app.pixelColor

local function hex(s)
  return pc.rgba(tonumber(s:sub(2, 3), 16), tonumber(s:sub(4, 5), 16), tonumber(s:sub(6, 7), 16), 255)
end

-- The same ramps as the elite flames, darkest first; the shards take the rim from the 2nd, the face from the 4th and 5th, the glint from the 7th
local RAMPS = {
  generic = { "#0E0814", "#1C1028", "#4A2478", "#7A3CC0", "#A466E8", "#D2A8FF", "#F2E4FF" },
  pest = { "#140406", "#2A080C", "#7A1420", "#C02434", "#E84858", "#FF9AA0", "#FFE4E4" },
  fallen = { "#120E06", "#261E0C", "#6E5418", "#B08A2A", "#DDB848", "#FFE690", "#FFF8DC" },
  eye = { "#04100E", "#0A201E", "#125A60", "#1E94A0", "#3CCCD8", "#94F2FF", "#E2FDFF" },
  marionette = { "#140804", "#2A1006", "#7A2E0C", "#C24E14", "#F07A28", "#FFB870", "#FFEEDC" },
  sentinel = { "#04081A", "#0A1230", "#1A3478", "#2A56B8", "#4C86EC", "#9CC4FF", "#E6F0FF" },
}

-- Angular shards, 8 pixels square: '#' rim, 'o' face, 'x' face in the brighter shade, '+' glint, '.' clear
local SHAPES = {
  {
    "...##...",
    "..#+x#..",
    ".#xxoo#.",
    ".#xooo#.",
    "#xoooo#.",
    "#oooo#..",
    ".#oo#...",
    "..##....",
  },
  {
    "........",
    ".###....",
    ".#+x##..",
    "..#xxo#.",
    "..#xooo#",
    "...#ooo#",
    "....#o#.",
    ".....#..",
  },
  {
    "....#...",
    "...#+#..",
    "..#xx#..",
    ".#xxo#..",
    ".#xoo#..",
    "#xooo#..",
    "#ooo#...",
    "####....",
  },
}

for family, ramp in pairs(RAMPS) do
  local shades = { ["#"] = hex(ramp[2]), o = hex(ramp[4]), x = hex(ramp[5]), ["+"] = hex(ramp[7]) }
  for index, shape in ipairs(SHAPES) do
    local img = Image(8, 8, ColorMode.RGB)
    img:clear(pc.rgba(0, 0, 0, 0))
    for y, row in ipairs(shape) do
      for x = 1, #row do
        local shade = shades[row:sub(x, x)]
        if shade then img:drawPixel(x - 1, y - 1, shade) end
      end
    end
    local name = "elite_ward_shard_" .. family .. "_" .. (index - 1)
    img:saveAs(root .. name .. ".png")
    print(name)
  end
end
