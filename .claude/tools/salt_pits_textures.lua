-- Draws the Salt Pits' textures: rock salt banded and set with halite cubes, the dark pit rock between the halls, salt bricks, dressed
-- and fluted salt, the turned pillar, salt glowing from a lamp behind it, the firedamp seep, rotten scaffolding in its three stages,
-- the ore cart's copper-banded staves and wheels, spilled ore and the salt chandelier.
-- Also the covetous copper nugget (in ../item) and the hazards' particles (in ../particle), drawn near white since the particle tints them.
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
local function withAlpha(c, a) return pc.rgba(pc.rgbaR(c), pc.rgbaG(c), pc.rgbaB(c), a) end

-- Rock salt, grey with a rose cast, dark to light
local R = { hex("#5E5458"), hex("#74686C"), hex("#8A7D80"), hex("#A09296"), hex("#B6A8AB"), hex("#CBBEC0"), hex("#DED3D4"), hex("#EEE7E6") }
local MORTAR = hex("#4A4044")
-- Pit rock, near black
local P = { hex("#1A1617"), hex("#221D1E"), hex("#2A2426"), hex("#332C2E"), hex("#3D3537"), hex("#483F41") }
-- Salt with a lamp behind it, warm and bright, with its veins brightest
local G = { hex("#8C6A5E"), hex("#A8806E"), hex("#C49C86"), hex("#D8B49C"), hex("#E8C6B0"), hex("#F6E2C8"), hex("#FFF1DC") }
-- Rotten wood, and the pale fungus on it
local W = { hex("#1E1712"), hex("#2B2018"), hex("#3A2B1F"), hex("#4A3826"), hex("#5C4630"), hex("#6E573C") }
local FUNGUS = { hex("#7A7464"), hex("#9C9480") }
-- Sound spruce for the cart
local S = { hex("#2E2016"), hex("#3B2A1C"), hex("#4E3824"), hex("#62472E"), hex("#75573A"), hex("#86663F") }
-- Covetous copper and its patina
local C = { hex("#38201E"), hex("#6A3425"), hex("#A85A34"), hex("#C3713F"), hex("#DB8C50"), hex("#F8CB9A") }
local PATINA = { hex("#1E5A50"), hex("#2A7C69"), hex("#3AA085") }

local function newImage(w, h)
  local img = Image(w, h, ColorMode.RGB)
  img:clear(CLEAR)
  return img
end
local function put(img, x, y, c) img:drawPixel(x % img.width, y % img.height, c) end

local function saveTo(img, folder, name)
  local sprite = Sprite(img.width, img.height, ColorMode.RGB)
  sprite.cels[1].image = img
  sprite:saveAs(out .. "/../" .. folder .. "/" .. name .. ".png")
  sprite:close()
end
local function save(img, name) saveTo(img, "block", name) end

local function clamp(v, lo, hi) return math.max(lo, math.min(hi, v)) end
local function col(ramp, idx) return ramp[clamp(math.floor(idx + 0.5), 1, #ramp)] end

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

-- A shade index around base: two octaves of tiling noise and a little speckle
local function field(base, spread, speckle)
  local coarse = periodicNoise(8, 8, 2, 2)
  local fine = periodicNoise(2, 2, 8, 8)
  speckle = speckle or 0.35
  return function(x, y)
    local n = coarse(x, y) * 0.6 + fine(x, y) * 0.4 + (rand() - 0.5) * speckle
    return base + (n - 0.5) * spread * 2
  end
end

-- A halite cube seen face on: lit along its top and left, shaded along its foot and right, its face a step above the rock
local function crystal(img, ramp, x0, y0, size, face)
  for dy = 0, size - 1 do
    for dx = 0, size - 1 do
      local idx = face + (rand() < 0.2 and 1 or 0)
      if dy == 0 or dx == 0 then idx = face + 1 end
      if dy == 0 and dx == 0 then idx = face + 2 end
      if dy == size - 1 or dx == size - 1 then idx = face - 2 end
      put(img, x0 + dx, y0 + dy, col(ramp, idx))
    end
  end
end

-- Salt -------------------------------------------------------------------------------------------------------------

-- Rock salt laid down in wavy strata, a few cubes catching the light. feature: "clay" runs a grey band of clay through it,
-- "cube" sets one big crystal in it.
local function rockSalt(seedValue, feature)
  reseed(seedValue)
  local img = newImage(16, 16)
  local f = field(4.3, 1.5)
  local warp = periodicNoise(8, 8, 2, 2)
  for y = 0, 15 do
    for x = 0, 15 do
      local band = math.sin((y + warp(x, y) * 4) / 8 * 2 * math.pi) * 0.7
      put(img, x, y, col(R, f(x, y) + band))
    end
  end
  if feature == "clay" then
    local y0 = 5 + math.floor(rand() * 6)
    for x = 0, 15 do
      local y = y0 + math.floor(warp(x, 3) * 3)
      put(img, x, y, col(R, 1 + rand() * 1.2))
      if rand() < 0.6 then put(img, x, y + 1, col(R, 2 + rand())) end
    end
  end
  for _ = 1, 2 do
    crystal(img, R, math.floor(rand() * 16), math.floor(rand() * 16), 3, 6)
  end
  if feature == "cube" then crystal(img, R, math.floor(rand() * 16), math.floor(rand() * 16), 5, 6) end
  return img
end

-- The pit rock the halls are cut through: dark and fine, a fleck of salt here and there. seam lays a thin salt seam across it.
local function pitRock(seedValue, seam)
  reseed(seedValue)
  local img = newImage(16, 16)
  local f = field(3.4, 1.6, 0.5)
  for y = 0, 15 do
    for x = 0, 15 do
      put(img, x, y, col(P, f(x, y)))
      if rand() < 0.03 then put(img, x, y, col(R, 2 + rand() * 1.5)) end
    end
  end
  if seam then
    local y = math.floor(rand() * 16)
    for x = 0, 15 do
      put(img, x, y, col(R, 2.5 + rand()))
      if rand() < 0.35 then y = y + (rand() < 0.5 and 1 or -1) end
    end
  end
  return img
end

-- Courses 4 high of bricks 8 long, every other course set over by half. Each brick has a shade of its own, lit along its top and
-- shaded along its foot. crack splits one brick.
local function saltBricks(seedValue, crack)
  reseed(seedValue)
  local img = newImage(16, 16)
  local f = field(5, 0.9)
  for course = 0, 3 do
    local offset = (course % 2) * 4
    for block = 0, 1 do
      local shade = ({ -1, 0, 0, 0.5, 1 })[math.floor(rand() * 5) + 1]
      local x0 = block * 8 + offset
      for dy = 0, 2 do
        for dx = 0, 6 do
          local idx = f(x0 + dx, course * 4 + dy) + shade
          if dy == 0 and rand() < 0.75 then idx = idx + 1 end
          if dy == 2 or dx == 6 then idx = idx - 1 end
          put(img, x0 + dx, course * 4 + dy, col(R, clamp(idx, 2, 7)))
        end
      end
      for dy = 0, 3 do put(img, x0 + 7, course * 4 + dy, MORTAR) end
      for dx = 0, 7 do put(img, x0 + dx, course * 4 + 3, MORTAR) end
    end
  end
  if crack then
    local x, y = 3 + math.floor(rand() * 4), 4
    for _ = 1, 4 do
      put(img, x, y, R[2])
      x = x + (rand() < 0.5 and 1 or 0)
      y = y + 1
      if y % 4 == 3 then break end
    end
  end
  return img
end

-- Salt dressed smooth: soft banding, the drag of the chisel in faint lighter streaks. crack runs a hairline through it.
local function cutSalt(seedValue, crack)
  reseed(seedValue)
  local img = newImage(16, 16)
  local f = field(5.2, 0.7, 0.2)
  local warp = periodicNoise(16, 8, 1, 2)
  for y = 0, 15 do
    for x = 0, 15 do
      local band = math.sin((y + warp(x, y) * 3) / 16 * 2 * math.pi) * 0.4
      put(img, x, y, col(R, f(x, y) + band))
    end
  end
  for _ = 1, 2 do
    local x, y, n = math.floor(rand() * 16), math.floor(rand() * 16), 2 + math.floor(rand() * 3)
    for i = 0, n - 1 do put(img, x + i, y, R[6]) end
  end
  if crack then
    local x, y = math.floor(rand() * 16), 0
    for _ = 1, 16 do
      put(img, x, y, R[3])
      if rand() < 0.4 then x = x + (rand() < 0.5 and 1 or -1) end
      y = y + 1
    end
  end
  return img
end

-- Salt carved in flutes four pixels apart, each a groove, its shaded side, its lit side and its face, the way the chapel's walls are
-- cut. rosette carves a flower over the flutes.
local function carvedSalt(seedValue, rosette)
  reseed(seedValue)
  local img = newImage(16, 16)
  local f = field(0, 0.5, 0.25)
  local flute = { 2.8, 4, 6.4, 5.2 }
  for y = 0, 15 do
    for x = 0, 15 do
      put(img, x, y, col(R, flute[x % 4 + 1] + f(x, y)))
    end
  end
  if rosette then
    local cx, cy = 7.5, 7.5
    for y = 2, 13 do
      for x = 2, 13 do
        local dx, dy = x - cx, y - cy
        local r = math.sqrt(dx * dx + dy * dy)
        local a = math.atan(dy, dx)
        local petal = 3.6 + math.cos(a * 6) * 1.6
        if r < 1.5 then put(img, x, y, R[3])
        elseif r < petal then
          -- Petals lit from the top left
          local lit = (-dx - dy) / (r + 0.01)
          put(img, x, y, col(R, 5.5 + lit * 1.2))
        elseif r < petal + 1 and r < 6.2 then put(img, x, y, R[2]) end
      end
    end
  end
  return img
end

-- A turned salt column: four flutes round it, darker toward its edges where it turns away
local function pillarSide()
  reseed(61)
  local img = newImage(16, 16)
  local f = field(0, 0.5, 0.25)
  local flute = { 2.8, 4, 6.4, 5.2 }
  for y = 0, 15 do
    for x = 0, 15 do
      local turn = -math.abs(x - 7.5) / 7.5 * 1.3
      put(img, x, y, col(R, flute[x % 4 + 1] + f(x, y) + turn + 0.6))
    end
  end
  return img
end

local function pillarTop()
  reseed(67)
  local img = newImage(16, 16)
  local f = field(0, 0.5, 0.3)
  for y = 0, 15 do
    for x = 0, 15 do
      local dx, dy = x - 7.5, y - 7.5
      local r = math.sqrt(dx * dx + dy * dy)
      local idx = 6 - r * 0.25 + f(x, y)
      if math.floor(r) == 3 or math.floor(r) == 6 then idx = idx - 2 end
      if r > 7.5 then idx = 3 + f(x, y) end
      put(img, x, y, col(R, idx))
    end
  end
  return img
end

-- Salt lit from behind by a lamp: warm, its strata soft, bright veins running through it where the light comes through thinnest
local function saltGlow(seedValue, wideVein)
  reseed(seedValue)
  local img = newImage(16, 16)
  local f = field(4.2, 1.2)
  local warp = periodicNoise(8, 8, 2, 2)
  local vein = periodicNoise(8, 8, 2, 2)
  local wiggle = periodicNoise(4, 4, 4, 4)
  local width = wideVein and 0.05 or 0.035
  for y = 0, 15 do
    for x = 0, 15 do
      local band = math.sin((y + warp(x, y) * 4) / 8 * 2 * math.pi) * 0.5
      local idx = f(x, y) + band
      local v = math.abs(vein(x, y) * 0.55 + wiggle(x, y) * 0.45 - 0.5)
      if v < width then idx = 7
      elseif v < width * 2 then idx = math.max(idx, 6) end
      put(img, x, y, col(G, idx))
    end
  end
  for _ = 1, 2 do crystal(img, G, math.floor(rand() * 16), math.floor(rand() * 16), 3, 5) end
  return img
end

-- The firedamp seep: rock salt split by a dark fissure the gas breathes out of, its lips stained a sickly grey-yellow
local STAIN = { hex("#7E7A60"), hex("#9A9576") }
local function firedampSeep()
  local img = rockSalt(71)
  reseed(73)
  local x, y = 2, 6
  local path = {}
  for _ = 1, 22 do
    path[#path + 1] = { x, y }
    if rand() < 0.65 then x = x + 1 else y = y + (rand() < 0.5 and 1 or -1) end
    if x > 13 then break end
    y = clamp(y, 3, 12)
  end
  for _, p in ipairs(path) do
    for _, d in ipairs({ { 0, -1 }, { 0, 1 }, { -1, 0 }, { 1, 0 } }) do
      if rand() < 0.55 then put(img, p[1] + d[1], p[2] + d[2], STAIN[1 + math.floor(rand() * 2)]) end
    end
  end
  for _, p in ipairs(path) do
    put(img, p[1], p[2], P[1 + math.floor(rand() * 2)])
  end
  return img
end

-- Timber -----------------------------------------------------------------------------------------------------------

-- Scaffold boards four high, long grain, soft rot eating dark holes into them and pale fungus in the gaps. stage 1 splits one board
-- across, stage 2 splits it through and cracks its neighbours.
local function rottenTimber(stage)
  reseed(79)
  local img = newImage(16, 16)
  local grain = periodicNoise(8, 2, 2, 8)
  local f = field(0, 0.5, 0.3)
  for board = 0, 3 do
    local shade = ({ -0.5, 0, 0.5, 0 })[math.floor(rand() * 4) + 1]
    for dy = 0, 3 do
      for x = 0, 15 do
        local y = board * 4 + dy
        local idx = 3.6 + (grain(x, y) - 0.5) * 2.4 + f(x, y) + shade
        if dy == 0 then idx = idx + 0.8 end
        if dy == 3 then idx = 1 end
        put(img, x, y, col(W, idx))
      end
    end
  end
  -- Rot holes, then fungus, mostly along the gaps
  for _ = 1, 5 do
    local x, y = math.floor(rand() * 16), math.floor(rand() * 16)
    put(img, x, y, W[1]); put(img, x + 1, y, W[2])
  end
  for _ = 1, 9 do
    local x, y = math.floor(rand() * 16), math.floor(rand() * 4) * 4 + (rand() < 0.7 and 2 or 1)
    put(img, x, y, FUNGUS[1 + math.floor(rand() * 2)])
  end
  local SPLINTER = hex("#8A714E")
  local function split(x, y0, y1, gape)
    for y = y0, y1 do
      put(img, x, y, W[1])
      if gape then put(img, x + 1, y, W[1]) end
      put(img, x + (gape and 2 or 1), y, SPLINTER)
      if rand() < 0.5 then x = x + (rand() < 0.5 and 1 or -1) end
    end
  end
  if stage >= 1 then split(6, 4, 11, stage >= 2) end
  if stage >= 2 then
    split(12, 0, 6, false)
    split(2, 9, 15, false)
  end
  return img
end

-- The cart's staves run up its sides, banded twice in covetous copper and riveted, the bands' copper turning to patina here and there.
-- The model takes each face's pixels from where it lies, so the bands sit where the tub's walls are.
local function cartWood()
  reseed(83)
  local img = newImage(16, 16)
  local grain = periodicNoise(2, 8, 8, 2)
  local f = field(0, 0.4, 0.3)
  for y = 0, 15 do
    for x = 0, 15 do
      local idx = 3.6 + (grain(x, y) - 0.5) * 2 + f(x, y)
      if x % 4 == 3 then idx = 1.4 end
      if x % 4 == 0 then idx = idx + 0.6 end
      put(img, x, y, col(S, idx))
    end
  end
  for _, band in ipairs({ 5, 11 }) do
    for x = 0, 15 do
      put(img, x, band, C[5])
      put(img, x, band + 1, C[3])
      if rand() < 0.12 then put(img, x, band + 1, PATINA[2]) end
      if x % 4 == 1 then put(img, x, band, C[6]) end
    end
    for x = 0, 15 do put(img, x, band + 2, S[1]) end
  end
  return img
end

-- Iron-shod wheels with copper hubs, laid out so each wheel's four-pixel face lands on one hub
local IRON = { hex("#1E1A1C"), hex("#2A2426"), hex("#3D3537"), hex("#544A4C") }
local function cartWheel()
  reseed(89)
  local img = newImage(16, 16)
  for y = 0, 15 do
    for x = 0, 15 do
      local lu, lv = (x - 2) % 4, y % 4
      local c
      if lu == 0 or lu == 3 or lv == 0 or lv == 3 then
        c = IRON[2 + math.floor(rand() * 2)]
        if lv == 0 and lu ~= 3 then c = IRON[4] end
      else
        c = (lu == 1 and lv == 1) and C[5] or C[3]
      end
      put(img, x, y, c)
    end
  end
  return img
end

-- Spilled ore: broken lumps of rock and copper ore, each lump shaded from its top left, the copper ones flecked with patina
local function spilledOre()
  reseed(97)
  local img = newImage(16, 16)
  local points = {}
  for _ = 1, 11 do
    points[#points + 1] = { rand() * 16, rand() * 16, rand() < 0.6 }
  end
  local function nearest(x, y)
    local best, second, which = 1e9, 1e9, nil
    for _, p in ipairs(points) do
      for oy = -16, 16, 16 do
        for ox = -16, 16, 16 do
          local dx, dy = x - p[1] - ox, y - p[2] - oy
          local d = dx * dx + dy * dy
          if d < best then second = best; best = d; which = { p, dx, dy }
          elseif d < second then second = d end
        end
      end
    end
    return which, math.sqrt(second) - math.sqrt(best)
  end
  for y = 0, 15 do
    for x = 0, 15 do
      local n, edge = nearest(x + 0.5, y + 0.5)
      local p, dx, dy = n[1], n[2], n[3]
      local lit = (-dx - dy) / 4
      if edge < 0.5 then put(img, x, y, P[1])
      elseif p[3] then
        local c = col(C, 3.5 + lit + (rand() - 0.5) * 0.8)
        if rand() < 0.07 then c = PATINA[1 + math.floor(rand() * 3)] end
        put(img, x, y, c)
      else
        put(img, x, y, col(R, 1.6 + lit + (rand() - 0.5) * 0.8))
      end
    end
  end
  return img
end

-- Chandelier ------------------------------------------------------------------------------------------------------

-- Clear salt drops and crown, faceted, brightest along the facets' ridges
local function chandelierSalt()
  reseed(101)
  local img = newImage(16, 16)
  for y = 0, 15 do
    for x = 0, 15 do
      local facet = ((x + y) % 4 == 0) and 1.2 or (((x - y) % 6 == 0) and -1 or 0)
      put(img, x, y, col(R, 6.2 + facet + (rand() - 0.5) * 0.8))
    end
  end
  return img
end

local function chandelierStem()
  reseed(103)
  local img = newImage(16, 16)
  local ramp = { C[1], hex("#4E2A20"), C[2], C[3] }
  for y = 0, 15 do
    for x = 0, 15 do
      local idx = ({ 2, 3, 4, 2 })[x % 4 + 1] + (rand() < 0.2 and -1 or 0)
      local c = ramp[clamp(idx, 1, 4)]
      if rand() < 0.05 then c = PATINA[1] end
      put(img, x, y, c)
    end
  end
  return img
end

-- Salt candles: tallow-pale, their top row alight where the model's candles end
local FLAME = { hex("#FFC36B"), hex("#FFE7A8") }
local function chandelierCandle()
  reseed(107)
  local img = newImage(16, 16)
  for y = 0, 15 do
    for x = 0, 15 do
      local c = (rand() < 0.3) and G[6] or R[8]
      if y == 6 then c = FLAME[1 + math.floor(rand() * 2)] end
      if y == 7 and rand() < 0.4 then c = FLAME[1] end
      put(img, x, y, c)
    end
  end
  return img
end

-- Item and particles ----------------------------------------------------------------------------------------------

-- Three nuggets of covetous copper, outlined dark, lit from the top left, one patinated
local function nugget()
  local img = newImage(16, 16)
  local lumps = { { 3, 8, 5, 4, false }, { 8, 5, 5, 5, true }, { 7, 10, 4, 3, false } }
  local mask = {}
  for i, l in ipairs(lumps) do
    for dy = 0, l[4] - 1 do
      for dx = 0, l[3] - 1 do
        local corner = (dx == 0 or dx == l[3] - 1) and (dy == 0 or dy == l[4] - 1)
        if not corner then mask[(l[2] + dy) * 16 + l[1] + dx] = { i, dx, dy } end
      end
    end
  end
  for y = 0, 15 do
    for x = 0, 15 do
      local m = mask[y * 16 + x]
      if m then
        local l = lumps[m[1]]
        local idx = 4
        if m[2] <= 1 and m[3] <= 1 then idx = 6 elseif m[2] == 0 or m[3] == 0 then idx = 5 end
        if m[2] == l[3] - 1 or m[3] == l[4] - 1 then idx = 3 end
        local c = C[idx]
        if l[5] and m[2] >= 2 and m[3] >= 2 and (m[2] + m[3]) % 3 == 0 then c = PATINA[2] end
        put(img, x, y, c)
      else
        local edge = false
        for dy = -1, 1 do
          for dx = -1, 1 do
            if x + dx >= 0 and x + dx < 16 and y + dy >= 0 and y + dy < 16 and mask[(y + dy) * 16 + x + dx] then edge = true end
          end
        end
        if edge then put(img, x, y, C[1]) end
      end
    end
  end
  return img
end

local WHITE = hex("#FFFFFF")
local function dust()
  local img = newImage(4, 4)
  for _, p in ipairs({ { 1, 1 }, { 2, 1 }, { 1, 2 }, { 2, 2 } }) do put(img, p[1], p[2], WHITE) end
  for _, p in ipairs({ { 1, 0 }, { 3, 1 }, { 0, 2 }, { 2, 3 } }) do put(img, p[1], p[2], withAlpha(WHITE, 130)) end
  return img
end

-- Bent air: a long faint streak wavering across, brightest in its middle, a second fainter one under it
local function shimmer()
  local img = newImage(16, 16)
  for _, row in ipairs({ { 7, 0, 1 }, { 10, 2, 0.55 } }) do
    for x = 0, 15 do
      local y = row[1] + math.floor(math.sin((x + row[2]) / 16 * 2 * math.pi * 2) * 1.2 + 0.5)
      local fall = 1 - math.abs(x - 7.5) / 8
      local a = math.floor(200 * fall * row[3])
      if a > 20 then put(img, x, y, withAlpha(WHITE, a)) end
      if a > 60 then put(img, x, y + 1, withAlpha(WHITE, math.floor(a * 0.35))) end
    end
  end
  return img
end

-- A wisp of burning gas: soft all round, thickest a little below its middle, its top torn into a few tongues.
-- Drawn added to what is behind it, so its alpha is its brightness.
local function flame()
  reseed(109)
  local img = newImage(16, 16)
  -- A tongue of gas flame standing upright: a rounded foot, drawn to a point at the top, brightest in a thin rim round a dimmer heart
  -- the way a gas flame's mantle burns, and fading toward its tip
  for y = 0, 15 do
    local h = (15.5 - y) / 15
    local half = 6.5 * math.sqrt(math.max(0, 1 - h)) * math.min(1, h * 4)
    for x = 0, 15 do
      local d = math.abs(x - 7.5)
      if d < half then
        local edge = 1 - d / half
        local rim = edge < 0.35 and 1 or 0.55
        local a = rim * (1 - h * 0.7) * math.min(1, edge * 4)
        a = a + (rand() - 0.5) * 0.06
        if a > 0.05 then put(img, x, y, withAlpha(WHITE, clamp(math.floor(a * 255), 0, 255))) end
      end
    end
  end
  return img
end

local function spark()
  local img = newImage(3, 3)
  put(img, 1, 1, WHITE)
  for _, p in ipairs({ { 1, 0 }, { 1, 2 }, { 0, 1 }, { 2, 1 } }) do put(img, p[1], p[2], withAlpha(WHITE, 170)) end
  return img
end

save(rockSalt(11), "rock_salt")
save(rockSalt(13, "clay"), "rock_salt_1")
save(rockSalt(17, "cube"), "rock_salt_2")
save(pitRock(19), "pit_rock")
save(pitRock(23, true), "pit_rock_1")
save(saltBricks(29), "salt_bricks")
save(saltBricks(31, true), "salt_bricks_1")
save(cutSalt(37), "cut_salt")
save(cutSalt(41, true), "cut_salt_1")
save(carvedSalt(43), "carved_salt")
save(carvedSalt(47, true), "carved_salt_1")
save(pillarSide(), "salt_pillar_side")
save(pillarTop(), "salt_pillar_top")
save(saltGlow(53), "salt_glow")
save(saltGlow(59, true), "salt_glow_1")
save(firedampSeep(), "firedamp_seep")
save(rottenTimber(0), "rotten_timber")
save(rottenTimber(1), "rotten_timber_split_1")
save(rottenTimber(2), "rotten_timber_split_2")
save(cartWood(), "ore_cart_wood")
save(cartWheel(), "ore_cart_wheel")
save(spilledOre(), "spilled_ore")
save(chandelierSalt(), "salt_chandelier")
save(chandelierStem(), "salt_chandelier_stem")
save(chandelierCandle(), "salt_chandelier_candle")
saveTo(nugget(), "item", "covetous_copper_nugget")
saveTo(dust(), "particle", "salt_dust")
saveTo(shimmer(), "particle", "firedamp_shimmer")
saveTo(flame(), "particle", "firedamp_flame")
saveTo(spark(), "particle", "cart_spark")
print("salt pits textures drawn to " .. out)
