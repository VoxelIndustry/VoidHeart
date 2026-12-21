-- Draws the cliff tombs' sarcophagi in the pilgrims' pale stone: a smooth slab side with a band of runes cut along it, the head end with a cut
-- roundel and the foot end with a plain ledge, the dark inside with the ash the walker left, and the two halves of the lid carved as an effigy, a
-- hooded head and crossed hands at the head and a staff laid down the foot.
-- Params: out=<dir> (a textures/block/shores folder)
-- Writes pale_sarcophagus_side, _end_head, _end_foot, _inside, _lid_head and _lid_foot. The lid's
-- textures run with the sarcophagus built facing north: the top row is the north edge, toward the head.
local out = app.params["out"]
local pc = app.pixelColor

local function hex(h)
  return { tonumber(h:sub(2, 3), 16), tonumber(h:sub(4, 5), 16), tonumber(h:sub(6, 7), 16) }
end

local function hash(x, y, seed)
  local n = (x * 73856093) ~ (y * 19349663) ~ (seed * 83492791)
  n = (n ~ (n >> 13)) * 1274126177
  return ((n ~ (n >> 16)) & 0xFFFF) / 0xFFFF
end

-- The pilgrims' pale stone, dark joint to lit edge, as shores_citadel.lua has it
local PALE = { hex("#6C675C"), hex("#86806F"), hex("#9F998A"), hex("#B4AE9E"), hex("#C4BEAE"), hex("#D1CBBB"), hex("#DCD7C8"), hex("#E7E3D5"), hex("#F1EEE2") }
local BASE = 6
local CUT = { hex("#3D4A40"), hex("#56655A") }
local HOLLOW = { hex("#1C1916"), hex("#2A2622"), hex("#38332D"), hex("#4A443C") }
local ASH = hex("#77736C")

local function clampi(v, lo, hi) return math.max(lo, math.min(hi, v)) end
local function pale(i) return PALE[clampi(i, 1, #PALE)] end

local function newImage()
  local img = Image(16, 16, ColorMode.RGB)
  return img
end
local function put(img, x, y, c) img:drawPixel(x, y, pc.rgba(c[1], c[2], c[3], 255)) end

local function save(img, name)
  img:saveAs(out .. "/" .. name .. ".png")
end

-- Smooth dressed stone: the base shade, a shade up or down here and there, a few hairline flaws
local function stone(img, seed)
  for y = 0, 15 do
    for x = 0, 15 do
      local r = hash(x, y, seed)
      local i = BASE
      if r < 0.16 then i = BASE - 1 elseif r > 0.86 then i = BASE + 1 end
      if hash(x // 3, y // 2, seed + 1) < 0.12 then i = i - 1 end
      put(img, x, y, pale(i))
    end
  end
end

-- A cut line: the incision dark, its lower lip catching the light
local function cut(img, x, y) put(img, x, y, CUT[1]) end
local function lip(img, x, y) put(img, x, y, pale(BASE + 2)) end

-- The side: lit along its top, shadowed along its foot, and a band of runes cut along it between two ruled lines
local side = newImage()
stone(side, 1)
for x = 0, 15 do
  put(side, x, 0, pale(BASE + 2))
  put(side, x, 15, pale(BASE - 2))
  put(side, x, 14, pale(BASE - 1))
  cut(side, x, 5)
  lip(side, x, 6)
  cut(side, x, 10)
  lip(side, x, 11)
end
-- The runes between: short strokes, each its own shape, a gap between them, tiling along the box
local x = 1
local glyph = 0
while x < 15 do
  local w = 1 + math.floor(hash(glyph, 1, 3) * 2)
  for gx = x, math.min(14, x + w - 1) do
    for gy = 7, 9 do
      if hash(gx, gy, 4 + glyph) < 0.55 or gx == x and gy == 8 then cut(side, gx, gy) end
    end
  end
  x = x + w + 1
  glyph = glyph + 1
end
save(side, "pale_sarcophagus_side")

-- The head end: a roundel cut in the middle, a hollow ring with a rune at its heart
local headEnd = newImage()
stone(headEnd, 5)
for i = 0, 15 do put(headEnd, i, 0, pale(BASE + 2)) put(headEnd, i, 15, pale(BASE - 2)) end
for y = 0, 15 do
  for x = 0, 15 do
    local dx, dy = x - 7.5, y - 8.5
    local d = math.sqrt(dx * dx + dy * dy)
    if d > 3.6 and d < 4.6 then put(headEnd, x, y, dy > 0 and pale(BASE + 2) or CUT[1]) end
  end
end
cut(headEnd, 7, 7) cut(headEnd, 8, 7) cut(headEnd, 7, 8) cut(headEnd, 7, 9) cut(headEnd, 8, 10)
save(headEnd, "pale_sarcophagus_end_head")

-- The foot end: plain but for a ledge cut across it
local footEnd = newImage()
stone(footEnd, 6)
for i = 0, 15 do
  put(footEnd, i, 0, pale(BASE + 2))
  put(footEnd, i, 15, pale(BASE - 2))
  cut(footEnd, i, 4)
  lip(footEnd, i, 5)
end
save(footEnd, "pale_sarcophagus_end_foot")

-- The inside: dark, a little lighter toward the rim, with the grey ash the walker left in its bottom
local inside = newImage()
for y = 0, 15 do
  for x = 0, 15 do
    local i = 1 + ((hash(x, y, 7) < 0.3) and 1 or 0)
    local c = HOLLOW[i]
    if hash(x, y, 8) < 0.12 then c = { (c[1] + ASH[1]) // 2, (c[2] + ASH[2]) // 2, (c[3] + ASH[3]) // 2 } end
    put(inside, x, y, c)
  end
end
save(inside, "pale_sarcophagus_inside")

-- The lid: a raised border round each half, open where the halves meet
local function lid(img, seed, headward)
  stone(img, seed)
  for i = 0, 15 do
    put(img, 0, i, pale(BASE + 1))
    put(img, 15, i, pale(BASE - 1))
    put(img, 1, i, pale(BASE - 3))
    put(img, 14, i, pale(BASE - 2))
  end
  local edge = headward and 0 or 15
  local inner = headward and 1 or 14
  for i = 1, 14 do
    put(img, i, edge, headward and pale(BASE + 2) or pale(BASE - 1))
    put(img, i, inner, pale(BASE - 3))
  end
end

-- The head half: a hooded head, the hollow of its face cut deep, and hands crossed on its chest
local lidHead = newImage()
lid(lidHead, 9, true)
for y = 3, 8 do
  for x = 5, 10 do
    local dx, dy = x - 7.5, y - 6
    if dx * dx / 7.5 + dy * dy / 9 < 1 then put(lidHead, x, y, pale(BASE + 1)) end
  end
end
for y = 5, 7 do for x = 7, 8 do put(lidHead, x, y, HOLLOW[2]) end end
for x = 5, 10 do put(lidHead, x, 9, pale(BASE + 1)) end
for i = 0, 3 do
  put(lidHead, 5 + i, 11 + i // 2, pale(BASE + 2))
  put(lidHead, 10 - i, 11 + i // 2, pale(BASE + 2))
end
cut(lidHead, 7, 12) cut(lidHead, 8, 12)
save(lidHead, "pale_sarcophagus_lid_head")

-- The foot half: the staff laid down its middle, its head a small cut ring near the meeting edge
local lidFoot = newImage()
lid(lidFoot, 10, false)
for y = 0, 12 do
  cut(lidFoot, 7, y)
  lip(lidFoot, 8, y)
end
cut(lidFoot, 6, 1) cut(lidFoot, 9, 1) cut(lidFoot, 6, 2) cut(lidFoot, 9, 2)
save(lidFoot, "pale_sarcophagus_lid_foot")
