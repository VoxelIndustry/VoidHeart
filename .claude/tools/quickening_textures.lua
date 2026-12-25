-- Draws the sheet quickening_void.fsh reads for what grows at the Seat's foot, 16 texels a block over 8 blocks and tiling: red its veins, green the order it
-- dissolves in, blue its crystal's facets.
-- Params: out=<dir> (textures/entity/palatine)
local out = app.params["out"]
local pc = app.pixelColor
local SIZE = 128

local seed = 4177
local function rand()
  seed = (seed * 1103515245 + 12345) % 2147483648
  return (seed >> 8) / (2147483648 >> 8)
end
local function wrap(v) return math.floor(v) % SIZE end
local function clamp(v, lo, hi) return math.max(lo, math.min(hi, v)) end

local function field(value)
  local f = {}
  for i = 0, SIZE * SIZE - 1 do f[i] = value end
  return f
end

-- Smooth noise tiling over the sheet
local function noise(cells)
  local at = {}
  for i = 0, cells * cells - 1 do at[i] = rand() end
  local f = {}
  for y = 0, SIZE - 1 do
    for x = 0, SIZE - 1 do
      local u, v = x * cells / SIZE, y * cells / SIZE
      local i, j = math.floor(u), math.floor(v)
      local s, t = u - i, v - j
      s, t = s * s * (3 - 2 * s), t * t * (3 - 2 * t)
      local function g(a, b) return at[(b % cells) * cells + a % cells] end
      local top = g(i, j) * (1 - s) + g(i + 1, j) * s
      local low = g(i, j + 1) * (1 - s) + g(i + 1, j + 1) * s
      f[y * SIZE + x] = top * (1 - t) + low * t
    end
  end
  return f
end

-- Veins: long walks down the sheet that wander and branch, a texel wide, bright at their middle and fading along a branch
local veins = field(0)
local function walk(x, y, angle, length, strength, depth)
  for step = 1, length do
    local i = wrap(y) * SIZE + wrap(x)
    veins[i] = math.max(veins[i], strength * (depth == 0 and 1 or 1 - step / length * 0.7))
    angle = angle + (rand() - 0.5) * 0.7
    angle = angle * 0.92 + (math.pi / 2) * 0.08
    x, y = x + math.cos(angle), y + math.sin(angle)
    if depth < 2 and rand() < 0.05 then
      walk(x, y, angle + (rand() < 0.5 and -1 or 1) * (0.7 + rand() * 0.5), 10 + math.floor(rand() * 18), strength * 0.75, depth + 1)
    end
  end
end
for n = 0, 8 do walk(n * SIZE / 9 + rand() * 8, rand() * SIZE, math.pi / 2, SIZE, 1, 0) end

-- Facets: uneven shards of glass, each a shade of its own, a paler ridge where two meet
local points = {}
for n = 1, 46 do points[n] = { x = rand() * SIZE, y = rand() * SIZE, shade = 0.12 + rand() * 0.6 } end
local function apart(a, b)
  local d = math.abs(a - b)
  return math.min(d, SIZE - d)
end
local coarse, fine, order = noise(8), noise(32), noise(16)

local img = Image(SIZE, SIZE, ColorMode.RGB)
for y = 0, SIZE - 1 do
  for x = 0, SIZE - 1 do
    local first, second, shade = 1e9, 1e9, 0
    for _, p in ipairs(points) do
      -- Longer than wide, as crystal splits
      local d = math.sqrt(apart(x, p.x) ^ 2 * 1.8 + apart(y, p.y) ^ 2 * 0.6)
      if d < first then second = first; first = d; shade = p.shade elseif d < second then second = d end
    end
    local i = y * SIZE + x
    local facet = shade + (coarse[i] - 0.5) * 0.2 + (rand() - 0.5) * 0.07
    if second - first < 1 then facet = facet + 0.32 end
    local goes = clamp(order[i] * 0.55 + fine[i] * 0.35 + rand() * 0.1, 0.02, 0.98)
    img:drawPixel(x, y, pc.rgba(math.floor(clamp(veins[i], 0, 1) * 255), math.floor(goes * 255), math.floor(clamp(facet, 0, 1) * 255), 255))
  end
end
local sprite = Sprite(SIZE, SIZE, ColorMode.RGB)
sprite.cels[1].image = img
sprite:saveAs(out .. "/quickening.png")
sprite:close()
print("quickening.png")
