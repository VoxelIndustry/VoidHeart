-- Overworld traces: the ley-seared ground laid at the foot of ley menhirs, and the glint of an awake Old Anchor.
-- Params: vanilla = folder holding vanilla's block/dirt.png, stone.png and sand.png; out = the mod's assets/voidheart/textures folder.
-- Rerun after changing a vein colour or the glint's steps.

local pc = app.pixelColor
local vanilla = app.params["vanilla"]
local out = app.params["out"]

local function load(path)
  local sprite = app.open(path)
  local img = Image(sprite.width, sprite.height, ColorMode.RGB)
  img:drawSprite(sprite, 1)
  sprite:close()
  return img
end

local function mix(a, b, t)
  return pc.rgba(
    math.floor(pc.rgbaR(a) + (pc.rgbaR(b) - pc.rgbaR(a)) * t + 0.5),
    math.floor(pc.rgbaG(a) + (pc.rgbaG(b) - pc.rgbaG(a)) * t + 0.5),
    math.floor(pc.rgbaB(a) + (pc.rgbaB(b) - pc.rgbaB(a)) * t + 0.5),
    255)
end

-- Seared: dimmed and drained of some colour, as if the current scorched it
local SEAR_DARK = pc.rgba(38, 30, 44, 255)
local VEIN = pc.rgba(54, 197, 176, 255)       -- ley teal #36C5B0
local VEIN_DEEP = pc.rgba(20, 80, 55, 255)    -- #145037

-- Each block has a plain seared variant and veined ones. A vein is a short crooked run kept off the edges, so blocks side by side
-- never join into stripes, with a small fork. The blockstate picks a variant and a turn at random.
local function vein(img, seed)
  math.randomseed(seed)
  local function mark(x, y, strength)
    if x < 1 or x > 14 or y < 1 or y > 14 then return end
    img:drawPixel(x, y, mix(img:getPixel(x, y), strength > 0.5 and VEIN or VEIN_DEEP, strength))
  end
  local x, y = math.random(3, 6), math.random(3, 12)
  local dy = math.random() < 0.5 and -1 or 1
  local length = math.random(6, 9)
  local fork = math.random(2, length - 2)
  for i = 1, length do
    mark(x, y, (i == 1 or i == length) and 0.35 or 0.5)
    if i == fork then
      for f = 1, 2 do mark(x + f - 1, y - dy * f, 0.3) end
    end
    x = x + 1
    if math.random() < 0.45 then y = y + dy end
    if math.random() < 0.2 then dy = -dy end
  end
end

local function sear(name, base, amount, seeds)
  local plain = load(vanilla .. "/" .. base)
  for px in plain:pixels() do
    px(mix(px(), SEAR_DARK, amount))
  end
  plain:saveAs(out .. "/block/" .. name .. "_0.png")
  for i, seed in ipairs(seeds) do
    local img = Image(plain)
    vein(img, seed)
    img:saveAs(out .. "/block/" .. name .. "_" .. i .. ".png")
  end
end

sear("ley_seared_soil", "dirt.png", 0.28, { 11, 12, 13 })
sear("ley_seared_stone", "stone.png", 0.32, { 21, 22, 23 })
sear("ley_seared_sand", "sand.png", 0.22, { 31, 32, 33 })

-- The ley menhir: grey seared stone, nothing like a black monolith, dressed into a column with a teal vein running its whole height.
-- The vein leaves the top where it enters the bottom, so a stack reads as one stone and a fallen piece points along its line.
local function menhir()
  local base = load(vanilla .. "/stone.png")
  for px in base:pixels() do
    px(mix(px(), SEAR_DARK, 0.18))
  end
  local EDGE = pc.rgba(62, 58, 66, 255)

  local side = Image(base)
  for y = 0, 15 do
    side:drawPixel(0, y, mix(side:getPixel(0, y), EDGE, 0.6))
    side:drawPixel(15, y, mix(side:getPixel(15, y), EDGE, 0.6))
  end
  -- Wanders a pixel either side of the middle and comes back to it at both ends
  local path = { 7, 7, 7, 8, 8, 8, 7, 7, 6, 6, 7, 7, 8, 8, 7, 7 }
  for y = 0, 15 do
    local x = path[y + 1]
    side:drawPixel(x, y, VEIN)
    side:drawPixel(x + 1, y, mix(side:getPixel(x + 1, y), VEIN_DEEP, 0.7))
    if y > 0 and path[y] ~= x then
      side:drawPixel(path[y], y, mix(side:getPixel(path[y], y), VEIN, 0.6))
    end
  end
  side:saveAs(out .. "/block/ley_menhir_side.png")

  local top = Image(base)
  for i = 0, 15 do
    for _, p in ipairs({ { i, 0 }, { i, 15 }, { 0, i }, { 15, i } }) do
      top:drawPixel(p[1], p[2], mix(top:getPixel(p[1], p[2]), EDGE, 0.6))
    end
  end
  for _, p in ipairs({ { 7, 7 }, { 8, 7 }, { 7, 8 }, { 8, 8 } }) do
    top:drawPixel(p[1], p[2], VEIN)
  end
  for _, p in ipairs({ { 6, 7 }, { 9, 8 }, { 7, 6 }, { 8, 9 } }) do
    top:drawPixel(p[1], p[2], mix(top:getPixel(p[1], p[2]), VEIN_DEEP, 0.7))
  end
  top:saveAs(out .. "/block/ley_menhir_top.png")
end

menhir()

-- The glint: a small point, a cross flare it throws now and then, and a dark tint under both so it keeps its hue by day.
-- Few flat alpha steps, sized in block pixels.
local function sprite(name, paint)
  local img = Image(16, 16, ColorMode.RGB)
  img:clear(pc.rgba(0, 0, 0, 0))
  paint(img)
  img:saveAs(out .. "/misc/" .. name .. ".png")
end

-- Saturated enough to stay violet against a day sky and to tell apart from the white stars at night
local CORE = { 236, 222, 255 }
local LILAC = { 180, 140, 255 }
local VIOLET = { 138, 61, 240 }

local function put(img, x, y, c, a)
  if x >= 0 and x < 16 and y >= 0 and y < 16 then
    img:drawPixel(x, y, pc.rgba(c[1], c[2], c[3], a))
  end
end

local function ring(img, radius, c, a)
  for y = 0, 15 do
    for x = 0, 15 do
      local dx, dy = x - 7.5, y - 7.5
      local d = math.sqrt(dx * dx + dy * dy)
      if d <= radius and pc.rgbaA(img:getPixel(x, y)) == 0 then
        put(img, x, y, c, a)
      end
    end
  end
end

sprite("anchor_glint_point", function(img)
  ring(img, 1.0, CORE, 255)
  ring(img, 2.2, LILAC, 170)
  ring(img, 3.4, VIOLET, 80)
end)

sprite("anchor_glint_flare", function(img)
  local steps = { 230, 230, 160, 110, 60, 30 }
  for i, a in ipairs(steps) do
    local d = i - 1
    for _, p in ipairs({ { 7 - d, 7 }, { 8 + d, 7 }, { 7 - d, 8 }, { 8 + d, 8 }, { 7, 7 - d }, { 8, 7 - d }, { 7, 8 + d }, { 8, 8 + d } }) do
      if pc.rgbaA(img:getPixel(p[1], p[2])) == 0 then
        put(img, p[1], p[2], d < 2 and CORE or LILAC, a)
      end
    end
  end
end)

sprite("anchor_glint_tint", function(img)
  ring(img, 2.6, { 52, 22, 96 }, 170)
  ring(img, 4.0, { 52, 22, 96 }, 80)
end)
