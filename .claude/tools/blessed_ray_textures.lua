-- What goes with the ray of light on a blessed contraption: the pool where it lands, and the feathers and motes drifting down it. The beam itself is
-- worked out as it is drawn (BlessedRay). White, tinted as they are drawn; the light is in the alpha, in flat steps.
-- Run: Aseprite.exe -b --script-param "dir=src/main/resources/assets/voidheart/textures/misc" --script .claude/tools/blessed_ray_textures.lua
local pc = app.pixelColor
local dir = app.params["dir"]

local function hash(x, y, seed)
  local n = math.sin(x * 127.1 + y * 311.7 + seed * 74.7) * 43758.5453
  return n - math.floor(n)
end

-- Smooth noise along a length, coming round after `period` cells
local function wander(y, cell, period, seed)
  local at = y / cell
  local i = math.floor(at)
  local f = at - i
  f = f * f * (3 - 2 * f)
  return hash(i % period, 0, seed) * (1 - f) + hash((i + 1) % period, 0, seed) * f
end

local function stepped(a, steps)
  a = math.max(0, math.min(1, a))
  return math.floor(math.floor(a * steps + 0.5) / steps * 255 + 0.5)
end

local function put(img, x, y, a, steps)
  local alpha = stepped(a, steps)
  if alpha > 0 then img:drawPixel(x, y, pc.rgba(255, 255, 255, alpha)) end
end

-- A pool with a worn edge, brightest in its middle: one for open ground, one for a dish
local function pool(size, name)
  local img = Image(size, size, ColorMode.RGB)
  local mid = (size - 1) / 2
  for y = 0, size - 1 do
    for x = 0, size - 1 do
      local dx, dy = x - mid, y - mid
      local r = math.sqrt(dx * dx + dy * dy)
      local turn = (math.atan(dy, dx) / (2 * math.pi) + 0.5) * 10
      local edge = size * (0.36 + wander(turn, 1, 10, 77) * 0.16)
      if r < edge then put(img, x, y, (1 - r / edge) ^ 0.8 + 0.1, 5) end
    end
  end
  img:saveAs(dir .. "/" .. name .. ".png")
end
pool(16, "blessed_ray_pool")
pool(8, "blessed_ray_pool_small")

-- Two small feathers and a mote of a single pixel, in cells of 8: 1 to 9 is how bright
local drift = Image(24, 8, ColorMode.RGB)
local shapes = {
  { "........", "........", "....79..", "...797..", "..797...", "..5.....", "........", "........" },
  { "........", "........", "...77...", "..7997..", "..97....", ".5......", "........", "........" },
  { "........", "........", "........", "...9....", "........", "........", "........", "........" },
}
for i, rows in ipairs(shapes) do
  for y, row in ipairs(rows) do
    for x = 1, 8 do
      local c = row:sub(x, x)
      if c ~= "." then put(drift, (i - 1) * 8 + x - 1, y - 1, tonumber(c) / 9, 9) end
    end
  end
end
drift:saveAs(dir .. "/blessed_ray_drift.png")
