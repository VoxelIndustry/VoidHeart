-- Draws the Underway's surge door: two leaves of the fort's dark steel plate, three blocks tall, dogged shut against the water behind them,
-- with ribs, brass dogs, a pressure gauge standing in the red on the left leaf, a stencilled water mark, and wet streaks weeping down from
-- the seams to a soaked sill. The picture is 32x48 and is cut into one 16x16 face per block of the door.
--
--   Aseprite.exe -b --script .claude/tools/surge_door_textures.lua
--
-- Writes textures/block/underway/surge_door_leaf<0|1>_row<0..2>.png (row 0 at the sill, leaf 0 on the left as seen from the gallery), and
-- surge_door_gauge_spin.png, the gauge's block with its needle spinning, for a bursting door. Its .mcmeta plays a frame a tick.

local dir = "src/main/resources/assets/voidheart/textures/block/underway/"
local W, H = 32, 48

local function rgb(hex)
  return app.pixelColor.rgba(tonumber(hex:sub(1, 2), 16), tonumber(hex:sub(3, 4), 16), tonumber(hex:sub(5, 6), 16), 255)
end

-- The blast gate's and steel plate's steel, the dials' brass and face
local PLATE = { rgb("3C3C46"), rgb("3E3E48"), rgb("3D3D47"), rgb("40404A"), rgb("3B3B45"), rgb("3F3F49") }
local LIGHT = rgb("4E4E58")
local BRIGHT = rgb("565660")
local SHADE = rgb("2C2C36")
local DEEP = rgb("20202A")
local DEEPEST = rgb("1C1C26")
local BRASS = rgb("B8A064")
local BRASS_LIT = rgb("C4A25C")
local BRASS_DARK = rgb("745E34")
local BRASS_DEEP = rgb("544226")
local BEZEL = rgb("967C46")
local FACE = rgb("C6C2B0")
local RED = rgb("96322C")
local NEEDLE = rgb("28282C")
-- Water on steel: darker and a little blue, a sheen here and there, and the green of what it left on the brass
local WET = { rgb("2A2E38"), rgb("2C313B"), rgb("282C36") }
local SHEEN = rgb("5E7486")
local SHEEN_DIM = rgb("4A5C6C")
local VERDIGRIS = rgb("3E5A5C")
local RUST = rgb("5A3E2E")

-- The same door every run
local seed = 20261211
local function random(n)
  seed = (seed * 1103515245 + 12345) % 2147483648
  return seed % n
end

local picture = Image(W, H, ColorMode.RGB)
local function set(x, y, color)
  if x >= 0 and x < W and y >= 0 and y < H then picture:drawPixel(x, y, color) end
end
local function get(x, y) return picture:getPixel(x, y) end

-- Plate, speckled
for y = 0, H - 1 do
  for x = 0, W - 1 do
    set(x, y, PLATE[random(#PLATE) + 1])
  end
end

-- Each leaf a raised panel: lit along its top and left, shaded along its bottom and right
local function panel(x0, x1)
  for y = 0, H - 1 do
    set(x0, y, LIGHT)
    set(x1, y, SHADE)
  end
  for x = x0, x1 do
    set(x, 0, LIGHT)
    set(x, H - 1, SHADE)
  end
end
panel(0, 15)
panel(16, 31)
-- The doorway's jambs and the seam between the leaves
for y = 0, H - 1 do
  set(0, y, DEEP)
  set(31, y, DEEP)
  set(15, y, DEEPEST)
  set(16, y, DEEP)
end
for x = 0, W - 1 do set(x, 0, DEEP) end

-- Ribs across each leaf, a lit edge over a shadow
local RIBS = { 12, 35 }
for _, y in ipairs(RIBS) do
  for x = 1, 30 do
    if x ~= 15 and x ~= 16 then
      set(x, y, BRIGHT)
      set(x, y + 1, LIGHT)
      set(x, y + 2, SHADE)
    end
  end
end

-- Rivets along the jambs and the lintel, lit on their top left
local function rivet(x, y)
  set(x, y, BRASS_DARK)
  set(x, y - 1, BRASS)
end
for y = 4, H - 4, 6 do
  rivet(2, y)
  rivet(29, y)
end
for x = 5, 27, 6 do
  if x < 14 or x > 17 then rivet(x, 3) end
end

-- Dogs: brass clamps holding the leaves at the jambs and across the seam
local function dog(x0, x1, y)
  for x = x0, x1 do
    set(x, y, BRASS)
    set(x, y + 1, BRASS_DARK)
    set(x, y + 2, BRASS_DEEP)
  end
  set(x0, y, BRASS_LIT)
end
for _, y in ipairs({ 6, 23, 41 }) do
  dog(1, 3, y)
  dog(28, 30, y)
  dog(13, 18, y)
end

-- The gauge on the left leaf, at a hand's height: a brass bezel, a pale face, its red zone, the needle well into it
local GX, GY = 8, 23
for dy = -4, 4 do
  for dx = -4, 4 do
    local d = dx * dx + dy * dy
    if d <= 16 then set(GX + dx, GY + dy, d >= 10 and (dy < 0 and BEZEL or BRASS_DARK) or FACE) end
  end
end
for _, p in ipairs({ { 2, -2 }, { 3, -1 }, { 3, 0 }, { 2, -1 } }) do set(GX + p[1], GY + p[2], RED) end
-- Its marks round the dial, faint so the needle reads
for _, p in ipairs({ { -3, 0 }, { -2, -2 }, { 0, -3 }, { -2, 2 } }) do set(GX + p[1], GY + p[2], BEZEL) end
local GAUGE_FACE = {}
for dy = -3, 3 do
  for dx = -3, 3 do
    if dx * dx + dy * dy < 10 then GAUGE_FACE[#GAUGE_FACE + 1] = { dx, dy, get(GX + dx, GY + dy) } end
  end
end
local function needle(turn)
  set(GX, GY, NEEDLE)
  set(GX + turn[1], GY + turn[2], NEEDLE)
  set(GX + 2 * turn[1], GY + 2 * turn[2], RED)
end
needle({ 1, -1 })

-- A stencilled plate on the right leaf: the water mark, two red waves on cream
for y = 18, 23 do
  for x = 19, 28 do
    set(x, y, (y == 18 or y == 23 or x == 19 or x == 28) and RED or FACE)
  end
end
local WAVE = { 1, 0, 0, 1, 1, 0, 0, 1 }
for i, low in ipairs(WAVE) do
  set(19 + i, 19 + low, RED)
  set(19 + i, 21 + low, RED)
end

-- Rust where the dogs bite
for _, y in ipairs({ 9, 26, 44 }) do
  set(2, y, RUST)
  set(29, y, RUST)
  if random(2) == 0 then set(14, y, RUST) end
end

-- Weeping: streaks running down from the seam and from under the lintel, the wet darkening the plate and glinting
local function streak(x, y0, length)
  for y = y0, math.min(H - 2, y0 + length) do
    local here = get(x, y)
    if here ~= FACE and here ~= RED and here ~= BEZEL and here ~= NEEDLE then
      if y == y0 + length or random(9) == 0 then
        set(x, y, random(3) == 0 and SHEEN or SHEEN_DIM)
      elseif here == BRASS or here == BRASS_DARK or here == BRASS_DEEP or here == BRASS_LIT then
        set(x, y, VERDIGRIS)
      else
        set(x, y, WET[random(#WET) + 1])
      end
    end
  end
end
for _, x in ipairs({ 14, 17 }) do
  for _, y0 in ipairs({ 2, 15, 27, 38 }) do streak(x, y0 + random(4), 5 + random(8)) end
end
for _, x in ipairs({ 4, 10, 19, 24 }) do streak(x, 1, 3 + random(10)) end
streak(13, 30, 14)
streak(18, 8, 18)

-- The sill soaked through, a sheen of standing water along its foot
for y = H - 5, H - 2 do
  for x = 1, 30 do
    if x ~= 15 and x ~= 16 and random(5) > (H - 2 - y) then set(x, y, WET[random(#WET) + 1]) end
  end
end
for x = 1, 30 do
  if x ~= 15 and x ~= 16 then set(x, H - 2, random(3) == 0 and SHEEN or SHEEN_DIM) end
end

-- Cut into faces: row 0 at the sill, leaf 0 on the left
local function face(leaf, row)
  local out = Image(16, 16, ColorMode.RGB)
  local left = leaf * 16
  local top = (2 - row) * 16
  for y = 0, 15 do
    for x = 0, 15 do out:drawPixel(x, y, get(left + x, top + y)) end
  end
  return out
end
for leaf = 0, 1 do
  for row = 0, 2 do
    face(leaf, row):saveAs(dir .. "surge_door_leaf" .. leaf .. "_row" .. row .. ".png")
  end
end

-- The gauge's block, its needle spinning round an eighth a frame
local TURNS = { { 0, -1 }, { 1, -1 }, { 1, 0 }, { 1, 1 }, { 0, 1 }, { -1, 1 }, { -1, 0 }, { -1, -1 } }
local spin = Image(16, 16 * #TURNS, ColorMode.RGB)
for frame, turn in ipairs(TURNS) do
  for _, p in ipairs(GAUGE_FACE) do set(GX + p[1], GY + p[2], p[3]) end
  -- Clear the needle drawn at rest, keeping the red zone
  for dy = -2, 2 do
    for dx = -2, 2 do
      if get(GX + dx, GY + dy) == NEEDLE then set(GX + dx, GY + dy, FACE) end
    end
  end
  needle(turn)
  local tile = face(0, 1)
  for y = 0, 15 do
    for x = 0, 15 do spin:drawPixel(x, (frame - 1) * 16 + y, tile:getPixel(x, y)) end
  end
end
spin:saveAs(dir .. "surge_door_gauge_spin.png")
