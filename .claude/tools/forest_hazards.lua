-- The Corrupted Forest's hazard textures: the tide's toxic water, a pool bed's seep, a snare root hanging, twitching and drawn up, and the tangle it lashes.
-- Run from Bash in a scratch folder holding vanilla's water_still.png, water_still.png.mcmeta, mud.png and cobweb.png:
--   Aseprite.exe -b --script-param "vanilla=vanilla" --script-param "out=." --script C:/.../forest_hazards.lua
-- then copy the PNGs (and toxic_flood.png.mcmeta) into textures/block once the preview looks right.

local pc = app.pixelColor
local vanilla = app.params["vanilla"] or "vanilla"
local out = app.params["out"] or "."

local function load(path)
  local sprite = app.open(path)
  local img = Image(sprite.width, sprite.height, ColorMode.RGB)
  img:drawSprite(sprite, 1)
  sprite:close()
  return img
end

local function rgba(hex, a)
  return pc.rgba(tonumber(hex:sub(1, 2), 16), tonumber(hex:sub(3, 4), 16), tonumber(hex:sub(5, 6), 16), a or 255)
end

-- A small seeded random, so every run draws the same
local seed = 1337
local function rand(n)
  seed = (seed * 1103515245 + 12345) % 2147483648
  return seed % n
end

-- Toxic flood: vanilla's still water, tinted the forest's water colour (#7FC22A), a touch more opaque than water so it reads as a sheet over the ground
do
  local water = load(vanilla .. "/water_still.png")
  local tint = { 0x7F, 0xC2, 0x2A }
  for px in water:pixels() do
    local v = px()
    local a = pc.rgbaA(v)
    if a > 0 then
      local r = math.floor(pc.rgbaR(v) * tint[1] / 255)
      local g = math.floor(pc.rgbaG(v) * tint[2] / 255)
      local b = math.floor(pc.rgbaB(v) * tint[3] / 255)
      px(pc.rgba(r, g, b, math.max(170, math.min(230, a + 40))))
    else
      -- Water leaves a few cells clear; the flood is a sheet, so fill them with its mid tone
      px(pc.rgba(0x5C, 0x8C, 0x1E, 170))
    end
  end
  water:saveAs(out .. "/toxic_flood.png")
  local meta = io.open(out .. "/toxic_flood.png.mcmeta", "w")
  meta:write('{\n  "animation": {\n    "frametime": 3\n  }\n}\n')
  meta:close()
end

-- Tide spring: mud with a seep in its middle, a dark mouth ringed by a glint of the pool's green
do
  local img = load(vanilla .. "/mud.png")
  local mouth = { "1E1B21", "24202A" }
  local glint = { "3E5A26", "52782E", "7FC22A" }
  for y = 0, 15 do
    for x = 0, 15 do
      local dx, dy = x - 7.5, y - 7.5
      local d = math.sqrt(dx * dx + dy * dy * 1.2)
      if d < 2.2 then
        img:drawPixel(x, y, rgba(mouth[1 + (x + y) % 2]))
      elseif d < 3.2 then
        img:drawPixel(x, y, rgba(glint[1 + (x * 3 + y) % 2]))
      elseif d < 3.9 and (x + y * 2) % 3 == 0 then
        img:drawPixel(x, y, rgba(glint[1]))
      end
    end
  end
  -- A few cracks running out from the mouth
  for _, crack in ipairs({ { 11, 6, 1, -1 }, { 4, 10, -1, 1 }, { 10, 11, 1, 1 } }) do
    local x, y = crack[1], crack[2]
    for step = 0, 2 do
      img:drawPixel(x, y, rgba(step == 0 and glint[2] or "2A262E"))
      x = x + crack[3]
      if step % 2 == 0 then y = y + crack[4] end
    end
  end
  img:saveAs(out .. "/tide_spring_top.png")
end

-- Roots: dark mangrove browns, lit along one edge with vanilla's hanging-root tan, with a fleck of moss
local bark = { "3C2F23", "443522", "4E3F27", "5A482C" }
local lit = { "79553A", "905740", "AD7D65" }
local moss = { "4F6B2A", "5E7F31" }

-- Paints one row of a root, width wide from x: lit on its left edge, darkest on its right, a rare fleck of moss
local function rootRow(img, x, y, width)
  for i = 0, width - 1 do
    local color
    if i == 0 and width > 1 then color = lit[1 + (x + y) % 2]
    elseif i == width - 1 and width > 2 then color = bark[1]
    elseif (x * 7 + y * 13 + i * 5) % 17 == 0 then color = moss[1 + y % 2]
    else color = bark[2 + (x + y + i) % 3] end
    if x + i >= 0 and x + i <= 15 then img:drawPixel(x + i, y, rgba(color)) end
  end
end

-- A thick root down the middle, splitting into two tendrils that spread toward its end, with a thin side root
-- length: the last row it reaches; spread: how far the tendrils have flicked out
local function hanging(name, length, spread)
  local img = Image(16, 16, ColorMode.RGB)
  local trunkEnd = math.floor(length * 0.55)
  for y = 0, trunkEnd do
    rootRow(img, 6, y, y < trunkEnd - 1 and 4 or 3)
  end
  for y = trunkEnd + 1, length do
    local out = math.floor((y - trunkEnd) * (1 + spread) / 2)
    local width = y < length - 1 and 2 or 1
    rootRow(img, 6 - out, y, width)
    if y < length then rootRow(img, 8 + out, y, width) end
  end
  -- A thin side root from under the crown
  for y = 1, math.floor(length * 0.45) do
    rootRow(img, 3 + (y > 3 and 0 or 1), y, 1)
  end
  for y = 0, math.floor(length * 0.35) do
    rootRow(img, 11 + (y > 2 and 1 or 0), y, 1)
  end
  img:saveAs(out .. "/" .. name .. ".png")
end

hanging("snare_root", 13, 0)
hanging("snare_root_twitch", 14, 1)

-- Drawn up: the root coiled short under the crown, its tendrils curled back up beside it
do
  local img = Image(16, 16, ColorMode.RGB)
  for y = 0, 4 do rootRow(img, 6, y, 4) end
  rootRow(img, 5, 5, 6)
  rootRow(img, 5, 6, 2)
  rootRow(img, 9, 6, 2)
  rootRow(img, 4, 5, 1)
  rootRow(img, 4, 4, 1)
  rootRow(img, 11, 5, 1)
  rootRow(img, 11, 4, 1)
  for y = 1, 3 do rootRow(img, 3, y, 1) end
  for y = 0, 2 do rootRow(img, 12, y, 1) end
  img:saveAs(out .. "/snare_root_drawn.png")
end

-- Tangle: vanilla's web for the weave, its threads thickened into roots
do
  local web = load(vanilla .. "/cobweb.png")
  local img = Image(16, 16, ColorMode.RGB)
  seed = 99
  for y = 0, 15 do
    for x = 0, 15 do
      local a = pc.rgbaA(web:getPixel(x, y))
      if a > 0 then
        local g = pc.rgbaR(web:getPixel(x, y))
        local color = g > 0xF0 and lit[1 + rand(2)] or (g > 0xD0 and bark[3 + rand(2)] or bark[1 + rand(2)])
        if rand(10) == 0 then color = moss[1 + rand(2)] end
        img:drawPixel(x, y, rgba(color))
        -- Thicken each thread down and to the right, darker, so it reads as roots rather than silk
        if x < 15 and pc.rgbaA(web:getPixel(x + 1, y)) == 0 and rand(2) == 0 then
          img:drawPixel(x + 1, y, rgba(bark[1 + rand(2)]))
        end
      end
    end
  end
  img:saveAs(out .. "/snare_tangle.png")
end
