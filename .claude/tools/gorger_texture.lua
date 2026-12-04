-- Draws the gorger's skin, 64 x 48, on the box layout of GorgerModel: dark raw muscle for its body and legs, gummy jaws, a black throat, bone teeth,
-- and a pale stretched sac laced with veins.
-- Run from the repository root:
--   "/c/Program Files (x86)/Steam/steamapps/common/Aseprite/Aseprite.exe" -b [--script-param "out=<file>"] --script ".claude/tools/gorger_texture.lua"
local OUT = app.params["out"] or "src/main/resources/assets/voidheart/textures/entity/gorger.png"
local pc = app.pixelColor

local function hex(h) return pc.rgba(tonumber(h:sub(1, 2), 16), tonumber(h:sub(3, 4), 16), tonumber(h:sub(5, 6), 16), 255) end
local function ramp(list)
  local colors = {}
  for i, h in ipairs(list) do colors[i] = hex(h) end
  return colors
end

local function random(seed)
  local state = seed * 2654435761 % 4294967296
  return function(n)
    state = (state * 1103515245 + 12345) % 2147483648
    local value = state // 65536
    if n then return value % n end
    return value / 32768
  end
end
local r = random(7)

local img = Image(64, 48, ColorMode.RGB)
img:clear(pc.rgba(0, 0, 0, 0))

-- Fills a rectangle with a palette picked at random, leaning toward `lean` (0 dark to 1 light)
local function fill(x0, y0, w, h, pal, lean)
  for y = y0, y0 + h - 1 do
    for x = x0, x0 + w - 1 do
      local t = math.max(0, math.min(0.999, lean + (r() - 0.5) * 0.6))
      img:drawPixel(x, y, pal[math.floor(t * #pal) + 1])
    end
  end
end

-- One box's faces by vanilla's layout, its top lit and its underside dark
local function box(u, v, w, h, d, pal, lean)
  -- Fractional boxes sample the texture off whole texels, so the whole layout is filled first and no texel of a face is left clear
  fill(u, v, math.ceil(2 * (w + d)), math.ceil(d + h), pal, lean)
  w, h, d = math.ceil(w), math.ceil(h), math.ceil(d)
  fill(u + d, v, w, d, pal, lean + 0.25)
  fill(u + d + w, v, w, d, pal, lean - 0.3)
  fill(u, v + d, d, h, pal, lean - 0.05)
  fill(u + d, v + d, w, h, pal, lean)
  fill(u + d + w, v + d, d, h, pal, lean - 0.05)
  fill(u + d + w + d, v + d, w, h, pal, lean - 0.1)
end

local MUSCLE = ramp({ "2A1218", "3E1C24", "54242D", "5E2A33", "6B3038", "7A3E46" })
local GUM = ramp({ "54242D", "6B3038", "72363F", "7A3E46", "8C4C55", "A4626A" })
local THROAT = ramp({ "0A0408", "1E0A10", "2A1218", "3A161E" })
local BONE = ramp({ "7E766A", "A49A88", "B4AA94", "C8BEA8" })
local SAC = ramp({ "A86A72", "B8747E", "C88A90", "D8A0A4", "E2B4B4" })
local VEIN = ramp({ "7A2030", "9A3440" })

box(0, 0, 10, 4, 8, MUSCLE, 0.45)
box(18, 14, 4, 4.4, 0.6, THROAT, 0.3)
box(0, 14, 4.7, 5.5, 3.5, GUM, 0.5)
box(32, 14, 1, 1.2, 0.9, BONE, 0.6)
box(0, 24, 9, 7, 7.5, SAC, 0.55)
box(38, 0, 3, 1, 1, MUSCLE, 0.3)
box(38, 4, 0.8, 3.2, 0.8, MUSCLE, 0.25)

-- Veins wander over the sac's faces
for _ = 1, 9 do
  local x, y = 1 + r(31), 25 + r(14)
  local dx, dy = r() - 0.5, r() - 0.5
  for _ = 1, 4 + r(5) do
    img:drawPixel(math.floor(x), math.floor(y), VEIN[1 + r(2)])
    x = math.max(0, math.min(33, x + dx * 2 + (r() - 0.5)))
    y = math.max(24, math.min(39, y + dy * 2 + (r() - 0.5)))
  end
end

-- A wet pale lip along each jaw's inner front edge
for y = 18, 22 do img:drawPixel(7, y, GUM[6]) end

local sprite = Sprite(64, 48, ColorMode.RGB)
sprite.cels[1].image = img
sprite:saveAs(OUT)
sprite:close()
