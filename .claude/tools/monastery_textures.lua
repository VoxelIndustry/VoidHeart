-- Draws the Windward Monastery's block textures: the pillars' conglomerate and its crumbling edge, flagstones, whitewash plain, stained and
-- flaking, each stone in several drawings for MonasteryModels to lay at random, curved red roof tiles, weathered gallery timber, painted icons, rope netting and the bell yoke's lashed beam.
-- Also its particles (in ../particle): the gust's streak and a streamer's scrap of cloth.
-- Params: out=<dir> (a textures/block folder)
local out = app.params["out"]
local pc = app.pixelColor

local seed = 1
local function rand()
  seed = (seed * 1103515245 + 12345) % 2147483648
  return seed / 2147483648
end
local function reseed(s) seed = s; rand(); rand() end

local function hex(h, a)
  return pc.rgba(tonumber(h:sub(2, 3), 16), tonumber(h:sub(4, 5), 16), tonumber(h:sub(6, 7), 16), a or 255)
end
local CLEAR = pc.rgba(0, 0, 0, 0)

-- Conglomerate, a warm grey-brown, dark to light
local R = { hex("#3E352E"), hex("#4A4038"), hex("#5A4E44"), hex("#6A5D50"), hex("#7A6C5D"), hex("#8A7B6A"), hex("#9B8C78"), hex("#AD9E89") }
-- The river pebbles cemented in it
local P = { hex("#55504A"), hex("#665F56"), hex("#787064"), hex("#8C8476"), hex("#A09888") }
-- Lime wash, shadowed to bright
local W = { hex("#C9C0AC"), hex("#D6CEBB"), hex("#E1DACA"), hex("#EAE4D6"), hex("#F2EEE4"), hex("#F8F6F0") }
-- Damp and lichen staining the wash
local STAIN = { hex("#A79E86"), hex("#948C74"), hex("#8A8A6E"), hex("#B8A888") }
-- Fired clay, dark to light
local T = { hex("#5A2218"), hex("#6E2A1E"), hex("#8A3624"), hex("#A4452C"), hex("#BC5836"), hex("#CF6E46"), hex("#DE8A60") }
-- Weathered timber, dark to light
local B = { hex("#2E241C"), hex("#3E3024"), hex("#4E3E2E"), hex("#5E4C38"), hex("#6E5A44"), hex("#7E6A52"), hex("#8E7A62") }
-- Rope
local ROPE = { hex("#5E4E36"), hex("#7E6A48"), hex("#A08A64"), hex("#BCA87E") }
-- Iron
local IRON = { hex("#2A2828"), hex("#3E3A38"), hex("#5A5654"), hex("#7A7470") }
-- Icon paint
local GOLD = { hex("#7A5A20"), hex("#9A7428"), hex("#C8A040"), hex("#E0BC5A") }
local SKIN = { hex("#7A5234"), hex("#A07048"), hex("#C08C5E") }
local RED = { hex("#4E1814"), hex("#7A2620"), hex("#9A3428") }
local BLUE = { hex("#18203E"), hex("#24305A"), hex("#34487A") }
local GREEN = { hex("#1E3626"), hex("#2E4E36"), hex("#44684A") }
local DARK = hex("#1A1410")

local function newImage(w, h)
  local img = Image(w, h, ColorMode.RGB)
  img:clear(CLEAR)
  return img
end
local function put(img, x, y, c) img:drawPixel(x % img.width, y % img.height, c) end

local function save(img, name)
  local sprite = Sprite(img.width, img.height, ColorMode.RGB)
  sprite.cels[1].image = img
  sprite:saveAs(out .. "/" .. name .. ".png")
  sprite:close()
end

local function clamp(v, lo, hi) return math.max(lo, math.min(hi, v)) end

-- Smooth value noise on a wrapping lattice, so anything drawn from it tiles
local function periodicNoise(cw, ch, nx, ny)
  local lat = {}
  for j = 0, ny - 1 do
    lat[j] = {}
    for i = 0, nx - 1 do lat[j][i] = rand() end
  end
  local function at(i, j) return lat[j % ny][i % nx] end
  return function(x, y)
    local fx, fy = x / cw, y / ch
    local i0, j0 = math.floor(fx), math.floor(fy)
    local tx, ty = fx - i0, fy - j0
    tx = tx * tx * (3 - 2 * tx)
    ty = ty * ty * (3 - 2 * ty)
    local a = at(i0, j0) + (at(i0 + 1, j0) - at(i0, j0)) * tx
    local b = at(i0, j0 + 1) + (at(i0 + 1, j0 + 1) - at(i0, j0 + 1)) * tx
    return a + (b - a) * ty
  end
end

local function ramp(colors, base, spread)
  local coarse = periodicNoise(8, 8, 2, 2)
  local fine = periodicNoise(2, 2, 8, 8)
  return function(x, y)
    local n = coarse(x, y) * 0.6 + fine(x, y) * 0.4 + (rand() - 0.5) * 0.3
    return clamp(math.floor(base + (n - 0.5) * spread * 2 + 0.5), 1, #colors)
  end
end

-- A pebble cemented in the rock: a lit top-left, a shadowed foot, a dark rim where the cement holds it
local function pebble(img, cx, cy, r, shade)
  for dy = -r, r do
    for dx = -r, r do
      local d = dx * dx + dy * dy
      if d <= r * r + 0.5 then
        local lit = (dx + dy) < -r * 0.5 and 1 or (dx + dy) > r * 0.6 and -1 or 0
        put(img, cx + dx, cy + dy, P[clamp(shade + lit, 1, #P)])
      elseif d <= (r + 1) * (r + 1) and dy >= 0 then
        put(img, cx + dx, cy + dy, R[2])
      end
    end
  end
end

-- The pillars' conglomerate: sandy cement full of rounded pebbles of every size. Each drawing scatters its own pebbles, so the rock's random
-- variants never line up into a grid.
local FIRST_PEBBLES = { { 3, 3, 1 }, { 12, 2, 0 }, { 8, 9, 1 }, { 13, 12, 0 }, { 1, 11, 0 }, { 6, 14, 0 } }

local function scatterPebbles(count)
  local stones = {}
  local tries = 0
  while #stones < count and tries < 200 do
    tries = tries + 1
    local x, y = math.floor(rand() * 16), math.floor(rand() * 16)
    local r = rand() < 0.35 and 1 or 0
    local clear = true
    for _, o in ipairs(stones) do
      -- Measured across the wrap, as a pebble near one edge sits beside one near the other
      local dx = math.min(math.abs(o[1] - x), 16 - math.abs(o[1] - x))
      local dy = math.min(math.abs(o[2] - y), 16 - math.abs(o[2] - y))
      if dx * dx + dy * dy < 16 then clear = false end
    end
    if clear then stones[#stones + 1] = { x, y, r } end
  end
  return stones
end

local function conglomerate(seedValue, stones)
  reseed(seedValue)
  local img = newImage(16, 16)
  local g = ramp(R, 5, 2.2)
  for y = 0, 15 do
    for x = 0, 15 do put(img, x, y, R[g(x, y)]) end
  end
  -- Few and small, uneven in size and spacing, so a cliff of it doesn't grid
  stones = stones or FIRST_PEBBLES
  for _, s in ipairs(stones) do
    pebble(img, s[1] + math.floor(rand() * 2), s[2] + math.floor(rand() * 2), s[3], 2 + math.floor(rand() * 2))
  end
  return img
end

local function rockVariant(seedValue, count)
  reseed(seedValue * 7 + 3)
  return conglomerate(seedValue, scatterPebbles(count))
end

-- The rare drawing: one cobble far bigger than the rest, broken across its face where it weathered out
local function rockCobble()
  local img = rockVariant(27, 3)
  reseed(29)
  local cx, cy, r = 9, 7, 3
  for dy = -r - 1, r + 1 do
    for dx = -r - 1, r + 1 do
      local d = math.sqrt(dx * dx + (dy * 1.2) * (dy * 1.2))
      if d <= r then
        local lit = (dx + dy) < -r * 0.6 and 1 or (dx + dy) > r * 0.7 and -1 or 0
        local n = rand() < 0.2 and -1 or 0
        put(img, cx + dx, cy + dy, P[clamp(3 + lit + n, 1, #P)])
      elseif d <= r + 1 and dy >= -1 then
        put(img, cx + dx, cy + dy, R[2])
      end
    end
  end
  for i = -2, 2 do put(img, cx + i, cy + (i > 0 and 1 or 0), P[1]) end
  return img
end

-- Cracks splitting a face along the joins between pebbles, with grit fallen out of them
local function crack(img, x, y, len, wander)
  for _ = 1, len do
    put(img, x, y, R[1])
    if rand() < 0.35 then put(img, x + 1, y, DARK) end
    if rand() < wander then x = x + (rand() < 0.5 and -1 or 1) else y = y + 1 end
  end
end

local function crumblingSide()
  local img = conglomerate(31)
  crack(img, 4, 0, 9, 0.4)
  crack(img, 12, 3, 8, 0.45)
  crack(img, 8, 9, 7, 0.5)
  return img
end

-- The top of a ledge about to go: a web of cracks to the edge, a few pebbles already missing
local function crumblingTop()
  local img = conglomerate(33)
  local function line(x0, y0, x1, y1)
    local steps = math.max(math.abs(x1 - x0), math.abs(y1 - y0))
    for i = 0, steps do
      local x = math.floor(x0 + (x1 - x0) * i / steps + 0.5 + (rand() - 0.5) * 0.8)
      local y = math.floor(y0 + (y1 - y0) * i / steps + 0.5 + (rand() - 0.5) * 0.8)
      put(img, x, y, (i % 3 == 0) and DARK or R[1])
    end
  end
  line(7, 7, 0, 4)
  line(7, 7, 14, 2)
  line(7, 7, 4, 15)
  line(10, 5, 13, 11)
  for _, hole in ipairs({ { 4, 9 }, { 12, 6 }, { 9, 12 } }) do
    put(img, hole[1], hole[2], DARK)
    put(img, hole[1] + 1, hole[2], R[1])
    put(img, hole[1], hole[2] + 1, R[2])
  end
  return img
end

-- Flagstones dressed from the same rock: courses 8 high, stones of two lengths, set over each course. Each drawing cuts its courses in other
-- places, so the joints never run in a grid across a terrace.
local FIRST_CUTS = { { 0, 10 }, { 5, 13 } }

local function flagstones(seedValue, cuts)
  reseed(seedValue or 41)
  local img = newImage(16, 16)
  local g = ramp(R, 6, 1.2)
  local JOINT = R[2]
  cuts = cuts or FIRST_CUTS
  for course = 0, 1 do
    local y0 = course * 8
    local a, b = cuts[course + 1][1], cuts[course + 1][2]
    local shades = { 0, ({ -1, 0, 1 })[math.floor(rand() * 3) + 1] }
    for y = y0, y0 + 7 do
      for x = 0, 15 do
        local inSecond = ((x - a) % 16) >= ((b - a) % 16)
        local idx = g(x, y) + (inSecond and shades[2] or shades[1])
        if y == y0 + 7 or x == a or x == b then
          put(img, x, y, JOINT)
        else
          if y == y0 then idx = idx + 1 end
          if y == y0 + 6 then idx = idx - 1 end
          put(img, x, y, R[clamp(idx, 3, #R)])
        end
      end
    end
  end
  for _ = 1, 6 do put(img, math.floor(rand() * 16), math.floor(rand() * 16), R[3]) end
  return img
end

-- The rare drawing: a stone split across by frost, the corner of another chipped where something heavy struck it
local function crackedFlagstones()
  local img = flagstones(47, { { 3, 11 }, { 7, 15 } })
  reseed(49)
  local x = 5
  for y = 1, 6 do
    put(img, x, y, rand() < 0.7 and R[2] or R[1])
    if rand() < 0.4 then x = x + 1 end
  end
  put(img, 8, 8, R[3])
  put(img, 9, 8, R[3])
  put(img, 8, 9, R[3])
  return img
end

-- Lime wash laid on in horizontal strokes, a little uneven
local function wash(seedValue)
  reseed(seedValue)
  local img = newImage(16, 16)
  local g = ramp(W, 4, 1.1)
  local streak = periodicNoise(16, 2, 1, 8)
  for y = 0, 15 do
    for x = 0, 15 do
      local idx = g(x, y) + ((streak(x, y) > 0.85 and y % 16 > 1 and y % 16 < 14) and 1 or 0)
      put(img, x, y, W[clamp(idx, 2, #W)])
    end
  end
  return img
end

-- The rare drawing: a hairline crack where the wall settled, run through the lime
local function crackedWash()
  local img = wash(55)
  reseed(56)
  local x, y = 2 + math.floor(rand() * 3), 3
  while y < 14 and x < 15 do
    put(img, x, y, W[1])
    if rand() < 0.3 then put(img, x + 1, y, W[2]) end
    if rand() < 0.55 then x = x + 1 end
    y = y + 1
  end
  return img
end

-- Damp run down from above and lichen gathered low, never quite reaching the bottom edge so wall courses don't stripe
local function stainedWash(seedValue, runs)
  local img = wash(seedValue or 53)
  for _, run in ipairs(runs or { { 3, 0, 9 }, { 4, 0, 6 }, { 11, 0, 12 }, { 12, 2, 5 } }) do
    local x = run[1]
    for y = run[2], run[2] + run[3] - 1 do
      local c = STAIN[(y < run[2] + 2) and 2 or 1]
      if rand() < 0.85 then put(img, x, y, c) end
      if rand() < 0.15 then x = x + (rand() < 0.5 and -1 or 1) end
    end
  end
  for _ = 1, 9 do
    local x, y = math.floor(rand() * 16), 10 + math.floor(rand() * 5)
    put(img, x, y, STAIN[3])
    if rand() < 0.5 then put(img, x + 1, y, STAIN[4]) end
  end
  return img
end

-- Wash flaked away in patches, showing the rubble wall under it, with a dark lip where the lime has lifted
local function flakingWash(seedValue, patches)
  local img = wash(seedValue or 57)
  local rubble = conglomerate(59)
  patches = patches or { { 5, 5, 3.2 }, { 12, 11, 2.4 }, { 2, 13, 1.6 } }
  for y = 0, 15 do
    for x = 0, 15 do
      for _, p in ipairs(patches) do
        local dx, dy = x - p[1], (y - p[2]) * 1.3
        local d = math.sqrt(dx * dx + dy * dy) + (rand() - 0.5) * 0.9
        if d < p[3] then
          put(img, x, y, rubble:getPixel(x, y))
        elseif d < p[3] + 0.9 and dy > -p[3] * 0.4 then
          put(img, x, y, W[1])
        end
      end
    end
  end
  return img
end

-- Byzantine roof tiles: rows of half-round tiles 4 wide, each row lapping over the one below, so the run reads from eave to ridge
local function roofTiles()
  reseed(61)
  local img = newImage(16, 16)
  for row = 0, 3 do
    local y0 = row * 4
    local offset = (row % 2) * 2
    for tile = 0, 3 do
      local x0 = tile * 4 + offset
      local shade = ({ -1, 0, 0, 1 })[math.floor(rand() * 4) + 1]
      for dy = 0, 3 do
        for dx = 0, 3 do
          -- Rounded across: lit crown, dark troughs
          local idx = ({ 3, 5, 5, 3 })[dx + 1] + shade
          if dx == 1 and dy < 2 then idx = idx + 1 end
          if dy == 3 then idx = idx - 2 end
          if rand() < 0.12 then idx = idx + (rand() < 0.5 and -1 or 1) end
          put(img, x0 + dx, y0 + dy, T[clamp(idx, 1, #T)])
        end
      end
      put(img, x0 + 3, y0 + 3, T[1])
    end
  end
  return img
end

-- Weathered planks laid in boards 4 wide, grain running along them, butt joints staggered
local function planks()
  reseed(71)
  local img = newImage(16, 16)
  local grain = periodicNoise(8, 1, 2, 16)
  for board = 0, 3 do
    local y0 = board * 4
    local joint = ({ 5, 13, 1, 9 })[board + 1]
    local shade = ({ 0, 1, -1, 0 })[board + 1]
    for dy = 0, 3 do
      for x = 0, 15 do
        local idx = 4 + shade + (grain(x, y0 + dy) > 0.6 and 1 or 0) - (grain(x, y0 + dy) < 0.25 and 1 or 0)
        if dy == 0 then idx = idx + 1 end
        if dy == 3 then idx = 1 end
        put(img, x, y0 + dy, B[clamp(idx, 1, #B)])
      end
    end
    for dy = 0, 2 do put(img, joint, y0 + dy, B[1]) end
    put(img, joint + 1, y0 + 1, B[2])
  end
  return img
end

-- A beam's side, grain running its length with a dark check split along it
local function beamSide()
  reseed(73)
  local img = newImage(16, 16)
  local grain = periodicNoise(1, 8, 16, 2)
  for y = 0, 15 do
    for x = 0, 15 do
      local idx = 4 + (grain(x, y) > 0.6 and 1 or 0) - (grain(x, y) < 0.3 and 1 or 0)
      if x == 0 or x == 15 then idx = idx - 1 end
      put(img, x, y, B[clamp(idx, 2, #B)])
    end
  end
  local x = 6
  for y = 2, 11 do
    put(img, x, y, B[1])
    if rand() < 0.2 then x = x + 1 end
  end
  return img
end

-- A beam's end: growth rings around the heart, a radial check
local function beamTop()
  reseed(75)
  local img = newImage(16, 16)
  for y = 0, 15 do
    for x = 0, 15 do
      local dx, dy = x - 7.5, y - 7.5
      local d = math.sqrt(dx * dx + dy * dy)
      local idx = (math.floor(d) % 3 == 0) and 3 or 5
      if x == 0 or y == 0 or x == 15 or y == 15 then idx = 2 end
      put(img, x, y, B[idx])
    end
  end
  for i = 1, 6 do put(img, 8 + i, 7 + math.floor(i / 3), B[1]) end
  return img
end

-- Icons: a gold ground in a dark wooden frame, a haloed figure, the varnish darkened and crazed with age
local function iconGround(seedValue)
  reseed(seedValue)
  local img = newImage(16, 16)
  for y = 0, 15 do
    for x = 0, 15 do
      if x == 0 or y == 0 or x == 15 or y == 15 then
        put(img, x, y, B[2])
      elseif x == 1 or y == 1 or x == 14 or y == 14 then
        put(img, x, y, B[4])
      else
        put(img, x, y, GOLD[rand() < 0.25 and 2 or 3])
      end
    end
  end
  return img
end

local function halo(img, cx, cy)
  for dy = -2, 2 do
    for dx = -2, 2 do
      local d = dx * dx + dy * dy
      if d <= 5 then put(img, cx + dx, cy + dy, GOLD[4]) end
      if d > 3 and d <= 5 then put(img, cx + dx, cy + dy, GOLD[1]) end
    end
  end
end

local function face(img, cx, cy)
  put(img, cx, cy, SKIN[3]); put(img, cx + 1, cy, SKIN[2])
  put(img, cx, cy + 1, SKIN[2]); put(img, cx + 1, cy + 1, SKIN[1])
  put(img, cx - 1, cy, DARK); put(img, cx + 2, cy, DARK)
end

local function robe(img, x0, y0, x1, y1, colors, mantle)
  for y = y0, y1 do
    local half = math.floor((y - y0) / 3)
    for x = x0 - half, x1 + half do
      if x >= 2 and x <= 13 and y <= 13 then
        local idx = 2
        if x == x0 - half then idx = 1 end
        if (x + y) % 4 == 0 then idx = 3 end
        put(img, x, y, colors[idx])
      end
    end
  end
  if mantle then
    for y = y0, y1 - 2 do put(img, x0 + 1, y, mantle[2]) end
  end
end

local function age(img)
  for _ = 1, 10 do
    local x, y = 2 + math.floor(rand() * 12), 2 + math.floor(rand() * 12)
    put(img, x, y, GOLD[1])
  end
end

-- A saint standing, blue robe under a red mantle, a hand raised in blessing
local function iconSaint()
  local img = iconGround(81)
  halo(img, 7, 4)
  face(img, 7, 4)
  robe(img, 6, 6, 9, 13, BLUE, RED)
  put(img, 10, 7, SKIN[2]); put(img, 11, 6, SKIN[3])
  age(img)
  return img
end

-- A mother in a dark red veil, the child held before her with a halo of his own
local function iconMother()
  local img = iconGround(83)
  halo(img, 6, 4)
  for y = 3, 6 do for x = 4, 9 do if (x == 4 or x == 9 or y == 3) then put(img, x, y, RED[1]) end end end
  face(img, 6, 4)
  robe(img, 5, 6, 8, 13, RED, nil)
  put(img, 9, 8, GOLD[4]); put(img, 10, 8, GOLD[4]); put(img, 9, 9, SKIN[3]); put(img, 10, 9, SKIN[2])
  robe(img, 9, 10, 10, 11, GREEN, nil)
  age(img)
  return img
end

-- A bust holding a closed gospel book against a green robe
local function iconBook()
  local img = iconGround(85)
  halo(img, 7, 5)
  face(img, 7, 5)
  for x = 7, 8 do put(img, x, 7, SKIN[1]) end
  robe(img, 5, 8, 10, 13, GREEN, RED)
  for y = 9, 12 do for x = 8, 10 do put(img, x, y, RED[3]) end end
  for y = 9, 12 do put(img, 9, y, GOLD[4]) end
  put(img, 8, 10, GOLD[3]); put(img, 10, 10, GOLD[3])
  age(img)
  return img
end

-- An angel, wings spread behind a red robe
local function iconAngel()
  local img = iconGround(87)
  for y = 5, 11 do
    local reach = 5 - math.floor((y - 5) / 2)
    for x = 7 - reach - 1, 7 + reach + 1 do
      if x >= 2 and x <= 13 then put(img, x, y, ((x + y) % 3 == 0) and W[2] or W[4]) end
    end
  end
  halo(img, 7, 4)
  face(img, 7, 4)
  robe(img, 6, 6, 9, 13, RED, BLUE)
  age(img)
  return img
end

-- Netting: knotted rope in a square mesh, open between, for a cutout layer
local function netting()
  reseed(91)
  local img = newImage(16, 16)
  for y = 0, 15 do
    for x = 0, 15 do
      local onX, onY = x % 4 == 1, y % 4 == 1
      if onX or onY then
        local idx = ((x + y) % 2 == 0) and 3 or 2
        if onX and onY then idx = 1 end
        put(img, x, y, ROPE[idx])
      end
    end
  end
  return img
end

-- The net seen edge on: a cord along its rim
local function nettingEdge()
  local img = newImage(16, 16)
  for x = 0, 15 do
    put(img, x, 0, ROPE[(x % 2 == 0) and 3 or 2])
    put(img, x, 1, ROPE[(x % 4 == 1) and 1 or 2])
  end
  return img
end

-- The bell yoke's sheet: the beam's side lashed with rope near each post (rows 0-5), its top (rows 6-11) and the iron strap the bell hangs from
-- (rows 12-15)
local function bellYoke()
  local img = newImage(16, 16)
  local side = beamSide()
  for y = 0, 11 do
    for x = 0, 15 do put(img, x, y, side:getPixel(x, y + 2)) end
  end
  for _, lash in ipairs({ { 1, 2 }, { 13, 2 } }) do
    for x = lash[1], lash[1] + lash[2] - 1 do
      for y = 0, 5 do put(img, x, y, ROPE[((x + y) % 2 == 0) and 3 or 2]) end
      for y = 6, 11 do put(img, x, y, ROPE[((x + y) % 2 == 0) and 4 or 3]) end
    end
  end
  for x = 0, 15 do
    for y = 12, 15 do
      local idx = (y == 12) and 4 or (y == 15) and 1 or ((x % 4 == 0) and 2 or 3)
      put(img, x, y, IRON[idx])
    end
  end
  return img
end

-- The gust's streak, a faint white line fading from its head
local function gustStreak()
  local img = newImage(16, 16)
  for x = 1, 14 do
    local a = math.floor(60 + 180 * (x / 14))
    put(img, x, 7, pc.rgba(0xF4, 0xF4, 0xF0, a))
    if x > 6 then put(img, x, 8, pc.rgba(0xE8, 0xE8, 0xE4, math.floor(a * 0.5))) end
  end
  return img
end

-- A streamer's scrap of cloth, pale to be dyed, folded across
local function streamer()
  local img = newImage(8, 8)
  local shades = { hex("#9A9A9A"), hex("#C8C8C8"), hex("#F0F0F0") }
  for y = 1, 6 do
    for x = 0, 7 do
      if not (x == 7 and (y == 1 or y == 6)) and not (x == 6 and y == 3) then
        local idx = (y <= 2) and 3 or (y >= 5) and 1 or 2
        if x % 3 == 2 then idx = math.max(1, idx - 1) end
        put(img, x, y, shades[idx])
      end
    end
  end
  return img
end

save(conglomerate(21), "pillar_rock")
save(rockVariant(22, 6), "pillar_rock_1")
save(rockVariant(23, 5), "pillar_rock_2")
save(rockCobble(), "pillar_rock_3")
save(crumblingSide(), "crumbling_rock")
save(crumblingTop(), "crumbling_rock_top")
save(flagstones(), "pillar_flagstones")
save(flagstones(43, { { 2, 9 }, { 6, 14 } }), "pillar_flagstones_1")
save(flagstones(45, { { 4, 12 }, { 0, 7 } }), "pillar_flagstones_2")
save(crackedFlagstones(), "pillar_flagstones_3")
save(wash(51), "whitewash")
save(wash(52), "whitewash_1")
save(wash(54), "whitewash_2")
save(crackedWash(), "whitewash_3")
save(stainedWash(), "stained_whitewash")
save(stainedWash(58, { { 6, 0, 11 }, { 7, 1, 4 }, { 13, 0, 7 } }), "stained_whitewash_1")
save(flakingWash(), "flaking_whitewash")
save(flakingWash(61, { { 10, 4, 2.8 }, { 4, 11, 3.0 } }), "flaking_whitewash_1")
save(roofTiles(), "roof_tiles")
save(planks(), "gallery_planks")
save(beamSide(), "gallery_beam_side")
save(beamTop(), "gallery_beam_top")
save(iconSaint(), "icon_panel_0")
save(iconMother(), "icon_panel_1")
save(iconBook(), "icon_panel_2")
save(iconAngel(), "icon_panel_3")
save(netting(), "netting")
save(nettingEdge(), "netting_edge")
save(bellYoke(), "bell_yoke")
save(gustStreak(), "../particle/gust_streak")
save(streamer(), "../particle/streamer")
