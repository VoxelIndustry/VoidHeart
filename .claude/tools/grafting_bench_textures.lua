-- The Grafting Bench: polished voidstone, a thin bronze inlay round its top with two stems crossed and bound at its middle, and a bronze lip on its sides.
-- Run with --script-param "base=src/main/resources/assets/voidheart/textures/block/voidstone_polished.png" --script-param "out=src/main/resources/assets/voidheart/textures/block"
local pc = app.pixelColor

local function hex(s)
  return pc.rgba(tonumber(s:sub(2, 3), 16), tonumber(s:sub(4, 5), 16), tonumber(s:sub(6, 7), 16), 255)
end

local function load(path)
  local sprite = app.open(path)
  local img = Image(sprite.width, sprite.height, ColorMode.RGB)
  img:drawSprite(sprite, 1)
  sprite:close()
  return img
end

local BRONZE_DARK = hex("#4A3220")
local BRONZE = hex("#6A4A2E")
local BRONZE_LIGHT = hex("#8A6238")
local GLINT = hex("#B48A58")
local STEM_DARK = hex("#3E2446")
local STEM = hex("#7A4E82")
local BUD = hex("#C99AD0")

local top = load(app.params["base"])
for i = 2, 13 do
  top:drawPixel(i, 2, BRONZE)
  top:drawPixel(i, 13, BRONZE_DARK)
  top:drawPixel(2, i, BRONZE)
  top:drawPixel(13, i, BRONZE_DARK)
end
top:drawPixel(2, 2, BRONZE_LIGHT)
-- Two stems crossing, bound where they meet
for i = 0, 6 do
  top:drawPixel(5 + i, 10 - i, i % 2 == 0 and STEM or STEM_DARK)
  top:drawPixel(5 + i, 5 + i, i % 2 == 0 and STEM_DARK or STEM)
end
top:drawPixel(7, 7, BRONZE_LIGHT)
top:drawPixel(8, 8, BRONZE_LIGHT)
top:drawPixel(8, 7, GLINT)
top:drawPixel(11, 4, BUD)
top:drawPixel(11, 11, BUD)
top:saveAs(app.params["out"] .. "/grafting_bench_top.png")

local side = load(app.params["base"])
for x = 0, 15 do
  side:drawPixel(x, 0, BRONZE_LIGHT)
  side:drawPixel(x, 1, BRONZE)
  side:drawPixel(x, 2, BRONZE_DARK)
end
side:drawPixel(7, 1, GLINT)
side:drawPixel(8, 1, GLINT)
side:saveAs(app.params["out"] .. "/grafting_bench_side.png")
