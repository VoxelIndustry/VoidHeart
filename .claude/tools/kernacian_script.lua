-- Gathers the Kernacian script into one atlas for rune glyphs: the twelve characters the Shatter Forge's runes show, each centred in an 8x8 cell.
-- The monoliths' glyphs are left out: worn thin by weather, they read as a lighter hand. Row r holds every character turned r quarters clockwise, the way ComponentShape turns a glyph.
-- Main strokes are white and lesser strokes grey, so a tint shades them.
-- Run from the repository root:
-- "/c/Program Files (x86)/Steam/steamapps/common/Aseprite/Aseprite.exe" -b --script-param "out=src/main/resources/assets/voidheart/textures/gui/kernacian_script.png" --script .claude/tools/kernacian_script.lua
local pc = app.pixelColor
local textures = "src/main/resources/assets/voidheart/textures"
local out = app.params["out"] or (textures .. "/gui/kernacian_script.png")
local CELL = 8

local WHITE = pc.rgba(255, 255, 255, 255)
local GREY  = pc.rgba(170, 184, 214, 255)

local function load(path)
  local sprite = app.open(path)
  local img = Image(sprite.width, sprite.height, ColorMode.RGB)
  img:drawSprite(sprite, 1)
  sprite:close()
  return img
end

-- A character as a list of {x, y, tone}, cropped to its strokes
local function character(img, toneOf)
  local points = {}
  local minX, minY, maxX, maxY = 99, 99, -1, -1
  for y = 0, img.height - 1 do
    for x = 0, img.width - 1 do
      local tone = toneOf(img:getPixel(x, y))
      if tone then
        points[#points + 1] = { x, y, tone }
        minX = math.min(minX, x); minY = math.min(minY, y)
        maxX = math.max(maxX, x); maxY = math.max(maxY, y)
      end
    end
  end
  local w, h = maxX - minX + 1, maxY - minY + 1
  local offX = math.floor((CELL - w) / 2) - minX
  local offY = math.floor((CELL - h) / 2) - minY
  for _, p in ipairs(points) do
    p[1] = p[1] + offX
    p[2] = p[2] + offY
  end
  return points
end

local characters = {}
for i = 1, 12 do
  characters[#characters + 1] = character(load(textures .. "/particle/glyph" .. i .. ".png"), function(v)
    if pc.rgbaA(v) < 255 then return nil end
    return (pc.rgbaR(v) == 255 and pc.rgbaG(v) == 255) and WHITE or GREY
  end)
end
local atlas = Image(#characters * CELL, 4 * CELL, ColorMode.RGB)
atlas:clear(pc.rgba(0, 0, 0, 0))
for index, points in ipairs(characters) do
  for turn = 0, 3 do
    for _, p in ipairs(points) do
      local x, y = p[1], p[2]
      for _ = 1, turn do
        x, y = CELL - 1 - y, x
      end
      if x >= 0 and x < CELL and y >= 0 and y < CELL then
        atlas:drawPixel((index - 1) * CELL + x, turn * CELL + y, p[3])
      end
    end
  end
end
atlas:saveAs(out)
print("characters " .. #characters)
