-- Draws the sheet of the tentacle a breach lowers out of the sky (SkyTentacleRender): four tiles of 64 pixels, four blocks a side, each repeating without a
-- seam. Muscle, its fibres running down the tile along the tentacle, in the palette of the mass round the sky tear; the wet dark of a sucker's hollow;
-- the gristle of its rim; and the bone of its hooks.
-- Run from the repository root:
--   "/c/Program Files (x86)/Steam/steamapps/common/Aseprite/Aseprite.exe" -b [--script-param "out=<file>"] --script ".claude/tools/sky_tentacle_texture.lua"
local OUT = app.params["out"] or "src/main/resources/assets/voidheart/textures/entity/sky_tentacle.png"
local pc = app.pixelColor
local T = 64

local function ramp(list)
  local colors = {}
  for i, h in ipairs(list) do
    colors[i] = pc.rgba(tonumber(h:sub(1, 2), 16), tonumber(h:sub(3, 4), 16), tonumber(h:sub(5, 6), 16), 255)
  end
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

-- Value noise on the tile's torus, a lattice of cx by cy cells
local function noise(seed, cx, cy)
  local r = random(seed)
  local grid = {}
  for i = 0, cx * cy - 1 do grid[i] = r() end
  return function(x, y)
    local fx, fy = x * cx / T, y * cy / T
    local x0, y0 = math.floor(fx), math.floor(fy)
    local tx, ty = fx - x0, fy - y0
    tx = tx * tx * (3 - 2 * tx)
    ty = ty * ty * (3 - 2 * ty)
    local function at(gx, gy) return grid[(gx % cx) + (gy % cy) * cx] end
    local a = at(x0, y0) + (at(x0 + 1, y0) - at(x0, y0)) * tx
    local b = at(x0, y0 + 1) + (at(x0 + 1, y0 + 1) - at(x0, y0 + 1)) * tx
    return a + (b - a) * ty
  end
end

local function pick(pal, t)
  return pal[math.floor(math.max(0, math.min(0.999, t)) * #pal) + 1]
end

local sheet = Image(T * 2, T * 2, ColorMode.RGB)
local function put(tx, ty, x, y, color)
  sheet:drawPixel(tx * T + math.floor(x) % T, ty * T + math.floor(y) % T, color)
end

-- Muscle: bundles of fibres of uneven widths, each lit along its ridge and dark in the crease beside it, wandering a little and pinched across now and then
local MEAT = ramp({ "300C18", "44121C", "541620", "641B24", "742229", "862C30", "983A3B", "AC504C" })
do
  local bounds = { 0, 9, 16, 27, 34, 45, 53, 64 }
  local bend, tone, grain, pinch = noise(3, 2, 3), noise(5, 4, 3), noise(9, 32, 8), noise(12, 3, 6)
  local r = random(21)
  for y = 0, T - 1 do
    for x = 0, T - 1 do
      local at = (x + (bend(x, y) - 0.5) * 9) % T
      local into, wide = 0, 1
      for i = 1, #bounds - 1 do
        if at >= bounds[i] and at < bounds[i + 1] then
          wide = bounds[i + 1] - bounds[i]
          into = at - bounds[i]
        end
      end
      local ridge = math.sin(math.pi * (into + 0.5) / wide)
      local t = 0.3 + 0.3 * ridge + (tone(x, y) - 0.5) * 0.5 + (grain(x, y) - 0.5) * 0.3
      if into < 1 then t = t - 0.16 end
      if pinch(x, y) > 0.68 then t = t - 0.14 end
      put(0, 0, x, y, pick(MEAT, t))
    end
  end
  -- Veins over the fibres, forking as they go
  local VEIN = ramp({ "2A1220", "3C1C2C" })
  local function vein(x, y, length, lean)
    for i = 1, length do
      put(0, 0, x, y, VEIN[1])
      if i % 3 ~= 0 then put(0, 0, x + 1, y, VEIN[2]) end
      y = y + 1
      if r() < 0.4 then x = x + (r() < 0.5 + lean and 1 or -1) end
      if length > 14 and i == length // 2 then vein(x, y, length // 3, -lean) end
    end
  end
  vein(12, 6, 30, 0.2)
  vein(41, 38, 26, -0.25)
  vein(56, 15, 15, 0.15)
  -- Wet glints along a few ridges
  local GLINT = ramp({ "CC7A70" })
  for _ = 1, 9 do
    local x, y = r(T), r(T)
    for i = 0, 1 + r(3) do put(0, 0, x, y + i, GLINT[1]) end
  end
end

local function plain(tx, ty, pal, seed, cells, grain)
  local n, g = noise(seed, cells, cells), noise(seed + 1, grain, grain)
  for y = 0, T - 1 do
    for x = 0, T - 1 do
      put(tx, ty, x, y, pick(pal, 0.5 + (n(x, y) - 0.5) * 0.8 + (g(x, y) - 0.5) * 0.45))
    end
  end
end
plain(1, 0, ramp({ "14060C", "1C0910", "240C14", "2E1018" }), 31, 8, 32)
plain(0, 1, ramp({ "7A4A48", "8C5A55", "9E6C64", "AE7E73", "BE9184" }), 41, 10, 32)
plain(1, 1, ramp({ "8E8168", "A49679", "B3A68A", "BFB296", "CDC2A7" }), 51, 10, 32)

sheet:saveAs(OUT)
