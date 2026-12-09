-- The Void Temple's hazards, drawn from the theme's own blocks: a breathing vein's top, a watching monolith's face and the glowing iris its renderer
-- moves, and phasing voidstone, solid and fading.
--
-- "C:/Program Files (x86)/Steam/steamapps/common/Aseprite/Aseprite.exe" -b --script-param "src=src/main/resources/assets/voidheart/textures/block" --script-param "out=src/main/resources/assets/voidheart/textures/block" --script .claude/tools/void_temple_textures.lua

local src = app.params["src"] or "."
local out = app.params["out"] or "."
local pc = app.pixelColor

local function hex(h, a)
  return pc.rgba(tonumber(h:sub(2, 3), 16), tonumber(h:sub(4, 5), 16), tonumber(h:sub(6, 7), 16), a or 255)
end

local function load(path)
  local sprite = app.open(src .. "/" .. path)
  local img = Image(sprite.width, sprite.height, ColorMode.RGB)
  img:drawSprite(sprite, 1)
  sprite:close()
  return img
end

-- A fixed scatter, so a texture comes out the same every run
local seed = 4242
local function rand(n)
  seed = (seed * 1103515245 + 12345) % 2147483648
  return seed % n
end

local HOLLOW = hex("#130D0E")
local DEEP = hex("#1B1017")
local DUSK = hex("#261B29")
local TEAL_DARK = hex("#145037")
local TEAL = hex("#277D63")
local TEAL_LIT = hex("#36C5B0")
local TEAL_PALE = hex("#73D1DF")
local VIOLET_DARK = hex("#3B2C43")
local VIOLET = hex("#523654")
local VIOLET_LIT = hex("#8A3DF0")
local VIOLET_PALE = hex("#BFA9E8")

-- The vein's top: the eldritch stone with a pore, the veins running into a dark mouth ringed in teal. Two pores, one central and one smaller off to a
-- side, each turned four ways by the blockstate, so a patch never shows a grid of the same mouth
local function breathingVein(name, cx, cy, scale)
  local img = load("eldritch_voidstone_top.png")
  for y = 0, 15 do
    for x = 0, 15 do
      local d = math.sqrt((x - cx) ^ 2 + (y - cy) ^ 2) / scale
      if d < 1.6 then
        img:drawPixel(x, y, HOLLOW)
      elseif d < 2.4 then
        img:drawPixel(x, y, DEEP)
      elseif d < 3.3 then
        img:drawPixel(x, y, (x + y) % 2 == 0 and TEAL_LIT or TEAL)
      elseif d < 4.1 and rand(3) == 0 then
        img:drawPixel(x, y, TEAL_DARK)
      end
    end
  end
  -- Four veins drawn in toward the mouth
  local spokes = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }
  for _, s in ipairs(spokes) do
    local x, y = math.floor(cx) + (s[1] > 0 and 1 or 0), math.floor(cy) + (s[2] > 0 and 1 or 0)
    for step = math.floor(4 * scale), 7 do
      local px, py = x + s[1] * step, y + s[2] * step
      if rand(4) == 0 then py = py + (rand(3) - 1) * math.abs(s[1]); px = px + (rand(3) - 1) * math.abs(s[2]) end
      if px >= 0 and px < 16 and py >= 0 and py < 16 then img:drawPixel(px, py, step == math.floor(4 * scale) and TEAL_PALE or TEAL) end
    end
  end
  img:saveAs(out .. "/" .. name .. ".png")
end

-- The monolith's face with an almond hollow in its recessed panel, lids of the panel's own stone
local function monolithFace()
  local img = load("monolith/monolith10.png")
  for y = 5, 10 do
    for x = 3, 12 do
      local nx = (x - 7.5) / 5.0
      local ny = (y - 7.5) / 2.6
      local inside = nx * nx + ny * ny * (1 + nx * nx * 0.6)
      if inside < 0.55 then
        img:drawPixel(x, y, HOLLOW)
      elseif inside < 1.0 then
        img:drawPixel(x, y, y < 8 and DEEP or DUSK)
      end
    end
  end
  -- The lids' edges catch a little light
  for x = 5, 10 do
    img:drawPixel(x, 4, hex("#45464B"))
  end
  img:saveAs(out .. "/watching_monolith_front.png")
end

-- The iris the renderer lays in the hollow: a violet ring split by a slit, clear elsewhere, drawn as glow
local function iris()
  local img = Image(16, 16, ColorMode.RGB)
  img:clear(pc.rgba(0, 0, 0, 0))
  local cx, cy = 7.5, 7.5
  for y = 0, 15 do
    for x = 0, 15 do
      local d = math.sqrt((x - cx) ^ 2 + (y - cy) ^ 2)
      local slit = math.abs(x - cx) < 1 and math.abs(y - cy) < 6
      if not slit then
        if d < 3.2 then
          img:drawPixel(x, y, d < 2.0 and VIOLET_PALE or VIOLET_LIT)
        elseif d < 5.0 then
          img:drawPixel(x, y, (x + y) % 2 == 0 and VIOLET_LIT or VIOLET)
        elseif d < 6.0 then
          img:drawPixel(x, y, VIOLET_DARK)
        end
      end
    end
  end
  img:saveAs(out .. "/watching_monolith_iris.png")
end

-- Phasing voidstone: polished voidstone crossed by a faint violet seam where the masonry will part
local SEAM = { { 2, 3 }, { 3, 3 }, { 4, 4 }, { 5, 4 }, { 6, 5 }, { 7, 5 }, { 8, 6 }, { 9, 6 }, { 10, 7 }, { 11, 8 }, { 11, 9 }, { 12, 10 }, { 13, 11 },
               { 6, 6 }, { 5, 7 }, { 5, 8 }, { 4, 9 }, { 4, 10 }, { 3, 11 } }
local function phasing(base)
  local img = base:clone()
  for _, p in ipairs(SEAM) do
    img:drawPixel(p[1], p[2], VIOLET)
  end
  return img
end

local function phasingVoidstone()
  local base = load("voidstone_polished.png")
  phasing(base):saveAs(out .. "/phasing_voidstone.png")

  -- Fading: four frames, the stone thinning and flickering, the seam lit
  local alphas = { 190, 120, 165, 80 }
  local sheet = Image(16, 16 * #alphas, ColorMode.RGB)
  for f, alpha in ipairs(alphas) do
    local frame = phasing(base)
    for y = 0, 15 do
      for x = 0, 15 do
        local v = frame:getPixel(x, y)
        local a = alpha
        if rand(6) == 0 then a = math.max(40, alpha - 70) end
        sheet:drawPixel(x, (f - 1) * 16 + y, pc.rgba(pc.rgbaR(v), pc.rgbaG(v), pc.rgbaB(v), a))
      end
    end
    for _, p in ipairs(SEAM) do
      sheet:drawPixel(p[1], (f - 1) * 16 + p[2], f % 2 == 1 and hex("#8F78B8", 230) or hex("#BFA9E8", 200))
    end
  end
  sheet:saveAs(out .. "/phasing_voidstone_fading.png")
  local meta = io.open(out .. "/phasing_voidstone_fading.png.mcmeta", "w")
  meta:write('{\n  "animation": {\n    "frametime": 2\n  }\n}\n')
  meta:close()
end

breathingVein("breathing_vein_top", 7.5, 7.5, 1)
breathingVein("breathing_vein_top_offset", 5, 10, 0.75)
monolithFace()
iris()
phasingVoidstone()
print("void temple textures written to " .. out)
