-- Draws the pilgrims' pale stone: bone-white ashlar of tall narrow stones laid in running bond, each block row a half stone over from the one under it
-- (the "course" blockstate, from y), ashlar black blood has run down, the rune-cut panels whose incised lines glow green, the Tallyman's tally stones cut
-- and lit the same way, flagstones, lancet niches and the Precentor's grille.
-- Each has weighted variants; the weights are the same ones ShoresModels gives the blockstates, so the sample shows what the game will.
-- Params: out=<dir> (a textures/block folder), optional sample=<png> for a 10x10 wall and floor sample
local out = app.params["out"]
local samplePath = app.params["sample"]
local pc = app.pixelColor

local seed = 1
local function rand()
  seed = (seed * 1103515245 + 12345) % 2147483648
  return seed / 2147483648
end
local function reseed(s) seed = s; rand(); rand() end

local function hex(h)
  return pc.rgba(tonumber(h:sub(2, 3), 16), tonumber(h:sub(4, 5), 16), tonumber(h:sub(6, 7), 16), 255)
end
local CLEAR = pc.rgba(0, 0, 0, 0)

-- Pale ashlar, dark joint to lit edge
local PALE = { hex("#6C675C"), hex("#86806F"), hex("#9F998A"), hex("#B4AE9E"), hex("#C4BEAE"), hex("#D1CBBB"), hex("#DCD7C8"), hex("#E7E3D5"), hex("#F1EEE2") }
local BASE = 6
-- Black blood, near black with a little red in it
local BLOOD = { hex("#0E080B"), hex("#170D12"), hex("#22121A"), hex("#2F1A23"), hex("#46303A") }
-- The rune's incision and its light
local CUT = { hex("#3D4A40"), hex("#56655A") }
local GLOW = { hex("#5FD889"), hex("#9CF6B5"), hex("#D6FFE2") }
-- The niche's shadowed hollow
local HOLLOW = { hex("#2A2622"), hex("#38332D"), hex("#4A443C"), hex("#5E574D") }

local function clamp(v, lo, hi) return math.max(lo, math.min(hi, v)) end
local function col(ramp, index) return ramp[clamp(math.floor(index + 0.5), 1, #ramp)] end

local function newImage() return Image(16, 16, ColorMode.RGB) end
local function put(img, x, y, c) img:drawPixel(x % 16, y % 16, c) end

local function save(img, name)
  local sprite = Sprite(16, 16, ColorMode.RGB)
  sprite.cels[1].image = img
  sprite:saveAs(out .. "/" .. name .. ".png")
  sprite:close()
end

local function periodicNoise(cellW, cellH)
  local nx, ny = 16 // cellW, 16 // cellH
  local lattice = {}
  for j = 0, ny - 1 do
    lattice[j] = {}
    for i = 0, nx - 1 do lattice[j][i] = rand() end
  end
  local function at(i, j) return lattice[j % ny][i % nx] end
  return function(x, y)
    local fx, fy = x / cellW, y / cellH
    local i0, j0 = math.floor(fx), math.floor(fy)
    local tx, ty = fx - i0, fy - j0
    tx = tx * tx * (3 - 2 * tx)
    ty = ty * ty * (3 - 2 * ty)
    local a = at(i0, j0) + (at(i0 + 1, j0) - at(i0, j0)) * tx
    local b = at(i0, j0 + 1) + (at(i0 + 1, j0 + 1) - at(i0, j0 + 1)) * tx
    return a + (b - a) * ty
  end
end

-- A dressed face: soft shade with a few pores, lit a little toward the top
local function dressed(img, base, pores)
  local fine = periodicNoise(4, 4)
  for y = 0, 15 do
    for x = 0, 15 do
      local index = base + (fine(x, y) - 0.5) * 0.8 + (rand() - 0.5) * 0.7
      local roll = rand()
      if roll < pores then index = index - 1 elseif roll > 1 - pores * 0.6 then index = index + 0.8 end
      put(img, x, y, col(PALE, index))
    end
  end
end

-- Tall narrow stones, 8 wide and a block tall, their joints at 0 and 8 in course 0 and at 4 and 12 in course 1. A stone that runs over the block's
-- edge keeps the base shade in every variant, so it never changes shade at the edge.
local function ashlar(course, variant)
  reseed(100 + course * 17 + variant * 31)
  local img = newImage()
  dressed(img, BASE, 0.05)
  local offset = course == 0 and 0 or 4
  local shades = {}
  for stone = 0, 1 do
    local wraps = course == 1 and stone == 1
    shades[stone] = wraps and 0 or (rand() - 0.5) * 1.2
  end
  for y = 0, 15 do
    for x = 0, 15 do
      local lx = (x - offset) % 8
      local stone = ((x - offset) // 8) % 2
      local c = img:getPixel(x, y)
      local index = BASE + shades[stone]
      -- read the dressed shade back as an offset from the base
      for i, p in ipairs(PALE) do if p == c then index = i + shades[stone]; break end end
      if lx == 0 then index = 3
      elseif lx == 1 then index = index + 0.8
      elseif lx == 7 then index = index - 0.6 end
      if y == 15 then index = 3
      elseif y == 0 and lx ~= 0 then index = index + 1 end
      put(img, x, y, col(PALE, index))
    end
  end
  -- Rarer drawings: a chipped arris, a hairline, a weathered pit
  if variant == 3 then
    local x0 = (offset + 3 + math.floor(rand() * 3)) % 16
    local y = 5 + math.floor(rand() * 5)
    for step = 0, 3 do
      put(img, x0, y + step, PALE[4])
      if step == 1 then x0 = x0 + 1 end
    end
  end
  if variant == 2 then
    local x = (offset + 9 + math.floor(rand() * 4)) % 16
    put(img, x, 1, PALE[4]); put(img, x + 1, 1, PALE[5]); put(img, x, 2, PALE[5])
  end
  return img
end

-- Black blood run down from above: a main streak and a thinner one, wandering a pixel either way. The end drawing tapers and drips short of the
-- block's foot, for the lowest stone it reaches.
local STREAKS = { { x = 6, width = 2 }, { x = 11, width = 1 } }
local function bled(course, variant, ending)
  local img = ashlar(course, variant)
  reseed(400 + course * 7 + variant * 13 + (ending and 5 or 0))
  for index, streak in ipairs(STREAKS) do
    local x = streak.x
    local length = ending and (index == 1 and 11 or 6) or 16
    for y = 0, length - 1 do
      if not ending or y < length - 2 or index == 1 then
        local fade = ending and y > length - 5 and 1 or 0
        for w = 0, streak.width - 1 do
          put(img, x + w, y, col(BLOOD, 1 + w + fade + (rand() < 0.25 and 1 or 0)))
        end
        put(img, x + streak.width, y, col(BLOOD, 4))
      end
      -- wander a pixel only where the run would meet its neighbours' run at the edges
      if y > 2 and y < 12 and rand() < 0.08 then x = x + (rand() < 0.5 and -1 or 1) end
      if y >= 12 then x = streak.x end
    end
    if ending and index == 1 then
      put(img, streak.x, length + 1, BLOOD[2])
      put(img, streak.x, length + 2, BLOOD[3])
    end
  end
  return img
end

-- A rune: a stem and its staves, cut as one-pixel lines into a dressed face. The cut and the light are drawn apart: the face takes the cut, the glow
-- overlay its light on the same pixels and nothing else.
local function glyph(variant)
  reseed(700 + variant * 41)
  local lines = {}
  local function mark(x, y) lines[#lines + 1] = { x = x, y = y } end
  local stem = 6 + math.floor(rand() * 4)
  local top, bottom = 2 + math.floor(rand() * 2), 13 - math.floor(rand() * 2)
  for y = top, bottom do mark(stem, y) end
  local staves = 2 + math.floor(rand() * 2)
  local used = {}
  for _ = 1, staves do
    local from = top + 1 + math.floor(rand() * (bottom - top - 4))
    while used[from] or used[from - 1] or used[from + 1] do from = from + 2 end
    used[from] = true
    local side = rand() < 0.5 and -1 or 1
    local down = rand() < 0.5 and 1 or -1
    local length = 3 + math.floor(rand() * 2)
    for step = 1, length do mark(stem + side * step, from + down * step) end
  end
  if variant % 2 == 1 then
    for x = stem - 2, stem + 2 do mark(x, bottom - 1) end
  end
  return lines
end

local function rune(variant)
  reseed(600 + variant)
  local face = newImage()
  dressed(face, BASE + 0.6, 0.03)
  local glow = Image(16, 16, ColorMode.RGB)
  glow:clear(CLEAR)
  local lines = glyph(variant)
  local cut = {}
  for _, p in ipairs(lines) do cut[p.y * 16 + p.x] = true end
  for _, p in ipairs(lines) do
    put(face, p.x, p.y, CUT[1])
    if not cut[(p.y + 1) * 16 + p.x] and p.y < 15 then put(face, p.x, p.y + 1, PALE[8]) end
    local below = cut[(p.y + 1) * 16 + p.x] or cut[(p.y - 1) * 16 + p.x]
    glow:drawPixel(p.x, p.y, below and GLOW[2] or GLOW[1])
  end
  -- the brightest pixel where the stem meets a stave
  for _, p in ipairs(lines) do
    if cut[p.y * 16 + p.x - 1] and cut[p.y * 16 + p.x + 1] or (cut[(p.y - 1) * 16 + p.x] and (cut[(p.y + 1) * 16 + p.x - 1] or cut[(p.y + 1) * 16 + p.x + 1])) then
      glow:drawPixel(p.x, p.y, GLOW[3])
    end
  end
  return face, glow
end

-- A tally stone: a dressed face cut with tallies, two counts of four strokes and the one across them, cut and lit
-- as the runes are, the glow overlay lighting the cut pixels and nothing else
local function tallyLines()
  local lines = {}
  local seen = {}
  local function mark(x, y)
    if not seen[y * 16 + x] then
      seen[y * 16 + x] = true
      lines[#lines + 1] = { x = x, y = y }
    end
  end
  local function count(x0, y0)
    for stroke = 0, 3 do
      for y = y0, y0 + 5 do mark(x0 + stroke * 3, y) end
    end
    for step = 0, 11 do mark(x0 - 1 + step, y0 + 6 - math.floor(step * 7 / 11 + 0.5)) end
  end
  count(2, 1)
  count(3, 9)
  return lines
end

local function tally()
  reseed(800)
  local face = newImage()
  dressed(face, BASE + 0.6, 0.03)
  local glow = Image(16, 16, ColorMode.RGB)
  glow:clear(CLEAR)
  local lines = tallyLines()
  local cut = {}
  for _, p in ipairs(lines) do cut[p.y * 16 + p.x] = true end
  for _, p in ipairs(lines) do
    put(face, p.x, p.y, CUT[1])
    if not cut[(p.y + 1) * 16 + p.x] and p.y < 15 then put(face, p.x, p.y + 1, PALE[8]) end
    local neighbours = 0
    for _, d in ipairs({ { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) do
      if cut[(p.y + d[2]) * 16 + p.x + d[1]] then neighbours = neighbours + 1 end
    end
    glow:drawPixel(p.x, p.y, neighbours >= 3 and GLOW[3] or neighbours == 2 and GLOW[2] or GLOW[1])
  end
  return face, glow
end

-- Flagstones: a block-wide flag, or split in two or four, its joints faint and every flag its own shade
local function flagstone(variant)
  reseed(900 + variant * 3)
  local img = newImage()
  dressed(img, BASE - 0.4, 0.06)
  local splitX = variant == 1 or variant == 3
  local splitY = variant == 2 or variant == 3
  local shade = {}
  for i = 0, 3 do shade[i] = (rand() - 0.5) * 1.1 end
  for y = 0, 15 do
    for x = 0, 15 do
      local flag = (splitX and x >= 8 and 1 or 0) + (splitY and y >= 8 and 2 or 0)
      local c = img:getPixel(x, y)
      local index = BASE - 0.4
      for i, p in ipairs(PALE) do if p == c then index = i; break end end
      index = index + shade[flag]
      if x == 15 or y == 15 or (splitX and x == 7) or (splitY and y == 7) then index = 3
      elseif x == 0 or y == 0 or (splitX and x == 8) or (splitY and y == 8) then index = index + 0.8 end
      put(img, x, y, col(PALE, index))
    end
  end
  return img
end

-- A lancet niche three blocks tall: its sill, its shaft and its pointed head, a shadowed hollow four wide in a dressed face
local function niche(part)
  reseed(1100 + part)
  local img = newImage()
  dressed(img, BASE, 0.04)
  local x0, x1 = 6, 9
  for y = 0, 15 do
    local open
    if part == 0 then open = y < 12
    elseif part == 1 then open = true
    else
      local narrow = y < 5 and (5 - y) // 2 or 0
      open = y >= 2
      if open and narrow > 0 then
        for x = x0, x1 do
          if x >= x0 + narrow and x <= x1 - narrow then put(img, x, y, col(HOLLOW, 2)) end
        end
        open = false
      end
    end
    if open then
      for x = x0, x1 do
        local index = x == x0 and 1 or x == x1 and 3 or 2
        if part == 0 and y >= 10 then index = 4 end
        put(img, x, y, col(HOLLOW, index))
      end
      put(img, x0 - 1, y, PALE[4])
      put(img, x1 + 1, y, PALE[8])
    end
  end
  if part == 0 then
    for x = x0 - 1, x1 + 1 do put(img, x, 12, PALE[8]); put(img, x, 13, PALE[3]) end
  end
  return img
end

-- The Precentor's grille: hewn bar stone grained along its length, a shade darker than the walls so the bars stand out against the arch, with no
-- feature tied to a column or row, since its bars and crossbars each take any strip of it
local function grille()
  reseed(1100)
  local img = newImage()
  local grain = {}
  for x = 0, 15 do grain[x] = (rand() - 0.5) * 1.4 end
  for y = 0, 15 do
    for x = 0, 15 do
      local index = BASE - 1.2 + grain[x] + (rand() - 0.5) * 0.9
      if rand() < 0.05 then index = index - 1.2 end
      put(img, x, y, col(PALE, index))
    end
  end
  return img
end

local ASHLAR_WEIGHTS = { 10, 8, 4, 2 }
local FLAG_WEIGHTS = { 10, 8, 5, 3 }
local walls = { [0] = {}, [1] = {} }
for course = 0, 1 do
  for variant = 0, #ASHLAR_WEIGHTS - 1 do
    local img = ashlar(course, variant)
    walls[course][variant] = img
    save(img, "shores/pale_ashlar_c" .. course .. "_" .. variant)
  end
  for variant = 0, 1 do save(bled(course, variant, false), "shores/bled_ashlar_c" .. course .. "_" .. variant) end
  save(bled(course, 0, true), "shores/bled_ashlar_end_c" .. course)
end
local runes = {}
for variant = 0, 3 do
  local face, glow = rune(variant)
  runes[variant] = face
  save(face, "shores/pale_rune_" .. variant)
  save(glow, "shores/pale_rune_glow_" .. variant)
end
do
  local face, glow = tally()
  save(face, "shores/tally_stone")
  save(glow, "shores/tally_stone_glow")
end
save(grille(), "shores/precentor_grille")
local flags = {}
for variant = 0, #FLAG_WEIGHTS - 1 do
  flags[variant] = flagstone(variant)
  save(flags[variant], "shores/pale_flagstone_" .. variant)
end
local niches = {}
for part = 0, 2 do
  niches[part] = niche(part)
  save(niches[part], "shores/pale_niche_" .. ({ "base", "shaft", "arch" })[part + 1])
end

local function pick(weights)
  local total = 0
  for _, weight in ipairs(weights) do total = total + weight end
  local roll = rand() * total
  for i, weight in ipairs(weights) do
    if roll < weight then return i - 1 end
    roll = roll - weight
  end
  return #weights - 1
end

if samplePath then
  local tiles = 10
  local sheet = Image(tiles * 16 * 2 + 8, tiles * 16, ColorMode.RGB)
  sheet:clear(pc.rgba(255, 0, 255, 255))
  reseed(9001)
  -- A wall: running bond, a rune panel two wide and three tall bleeding from its foot, a niche
  for ty = 0, tiles - 1 do
    for tx = 0, tiles - 1 do
      local course = (tiles - 1 - ty) % 2
      local img = walls[course][pick(ASHLAR_WEIGHTS)]
      if tx >= 3 and tx <= 4 and ty >= 2 and ty <= 4 then img = runes[(tx + ty) % 4]
      elseif tx == 3 and ty == 5 then img = bled(course, 0, false)
      elseif tx == 3 and ty == 6 then img = bled(course, 0, true)
      elseif tx == 7 and ty >= 5 and ty <= 7 then img = niches[7 - ty] end
      sheet:drawImage(img, Point(tx * 16, ty * 16))
    end
  end
  for ty = 0, tiles - 1 do
    for tx = 0, tiles - 1 do
      sheet:drawImage(flags[pick(FLAG_WEIGHTS)], Point(tiles * 16 + 8 + tx * 16, ty * 16))
    end
  end
  local sprite = Sprite(sheet.width, sheet.height, ColorMode.RGB)
  sprite.cels[1].image = sheet
  sprite:saveAs(samplePath)
  sprite:close()
end
