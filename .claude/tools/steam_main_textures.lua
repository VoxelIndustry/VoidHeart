-- Draws the spinning gauge of a struck steam main: the Underway's dials, with the needle of the top left dial (the one a main's gauge shows)
-- turned an eighth further each frame, stacked as an animated texture.
--
--   Aseprite.exe -b --script .claude/tools/steam_main_textures.lua
--
-- Writes textures/block/underway/main_dial_spin.png from dials.png. Its .mcmeta plays a frame a tick.

local dir = "src/main/resources/assets/voidheart/textures/block/underway/"
local source = Image{ fromFile = dir .. "dials.png" }

-- The needle turns on its hub, its tail behind and its red tip ahead
local HUB = { 3, 4 }
local OLD = { { 4, 3 }, { 3, 4 }, { 2, 5 } }
local TURNS = { { 0, -1 }, { 1, -1 }, { 1, 0 }, { 1, 1 }, { 0, 1 }, { -1, 1 }, { -1, 0 }, { -1, -1 } }

local face = source:getPixel(2, 3)
local dark = source:getPixel(4, 3)
local red = source:getPixel(2, 5)

local out = Image(16, 16 * #TURNS, ColorMode.RGB)
for frame, turn in ipairs(TURNS) do
  local top = (frame - 1) * 16
  for y = 0, 15 do
    for x = 0, 15 do
      out:drawPixel(x, top + y, source:getPixel(x, y))
    end
  end
  for _, pixel in ipairs(OLD) do
    out:drawPixel(pixel[1], top + pixel[2], face)
  end
  out:drawPixel(HUB[1] - turn[1], top + HUB[2] - turn[2], dark)
  out:drawPixel(HUB[1], top + HUB[2], dark)
  out:drawPixel(HUB[1] + turn[1], top + HUB[2] + turn[2], red)
end
out:saveAs(dir .. "main_dial_spin.png")
