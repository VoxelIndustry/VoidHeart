-- Draws the Glassed Wastes' block textures: sun sandstone and its bricks, glazed turquoise and lapis tile, the fused
-- and brittle street glass with its crack and mend stages, the burned shadows on bleached stone and glass, void sand,
-- the sinking sand, the sandfall and the crab's mound.
-- Params: out=<dir>
local out = app.params["out"]
local pc = app.pixelColor
local TAU = math.pi * 2

local seed = 1
local function rand()
  seed = (seed * 1103515245 + 12345) % 2147483648
  return seed / 2147483648
end
local function reseed(s) seed = s; rand(); rand() end

local function hexA(h, a)
  return pc.rgba(tonumber(h:sub(2, 3), 16), tonumber(h:sub(4, 5), 16), tonumber(h:sub(6, 7), 16), a or 255)
end
local function ramp(list)
  local t = {}
  for i, h in ipairs(list) do t[i] = hexA(h) end
  return t
end
local function withAlpha(c, a) return pc.rgba(pc.rgbaR(c), pc.rgbaG(c), pc.rgbaB(c), a) end
local function mix(c1, c2)
  return pc.rgba((pc.rgbaR(c1) + pc.rgbaR(c2)) // 2, (pc.rgbaG(c1) + pc.rgbaG(c2)) // 2, (pc.rgbaB(c1) + pc.rgbaB(c2)) // 2, 255)
end
local CLEAR = pc.rgba(0, 0, 0, 0)

-- Sun sandstone, dark to light
local SS = ramp({ "#5E4636", "#7A5A44", "#957055", "#AE8664", "#C49C76", "#D6B28A", "#E6C9A0" })
-- The same stone bleached by the flash: lighter and greyer
local BL = ramp({ "#9A8574", "#AE9A86", "#C2AE98", "#D2C0AA", "#DFCFBA", "#EADDCA", "#F2E8D8" })
-- Turquoise and lapis glaze
local T = ramp({ "#0E3B3F", "#17605F", "#23857E", "#3BA79A", "#6FCBB8", "#B8EEE0" })
local L = ramp({ "#101A44", "#1A2A6C", "#263E92", "#3A57B4", "#6A85D6", "#B4C4F0" })
-- A tile the flash scorched
local SCORCH = ramp({ "#21170F", "#2E2017", "#3D2B1F", "#4E3A2C" })
-- Fused glass, smoky amber
local G = ramp({ "#2A1A12", "#3E2818", "#5A3A1E", "#7A5226", "#A0702E", "#C89850", "#F0D08A" })
-- The still glowing rim of a mending plate
local RIM = ramp({ "#E0A050", "#E8B060", "#F0C070" })
-- Void sand, pale rose sand
local VS = ramp({ "#A78B78", "#B89C86", "#C8AE96", "#D6BFA6", "#E3CFB7" })
-- The corrupted crab's carapace
local CR = ramp({ "#120D14", "#17121A", "#1E1820", "#261B29", "#2D262F", "#312C38", "#37303A", "#3E3C45", "#4A4552" })
-- One step past the carapace's lightest, for the very tip of a claw
local CLAW_TIP = hexA("#5A5664")

local function clamp(v, lo, hi) return math.max(lo, math.min(hi, v)) end
-- Shifts a ramp index a shade down or up on about p of the pixels each
local function jit(i, lo, hi, p)
  p = p or 0.2
  local r = rand()
  if r < p then i = i - 1 elseif r < 2 * p then i = i + 1 end
  return clamp(i, lo, hi)
end

local function newImage(w, h)
  local img = Image(w, h, ColorMode.RGB)
  img:clear(CLEAR)
  return img
end
local function put(img, x, y, c) img:drawPixel(x % img.width, y % img.height, c) end
local function get(img, x, y) return img:getPixel(x % img.width, y % img.height) end

local function save(img, name)
  local sprite = Sprite(img.width, img.height, ColorMode.RGB)
  sprite.cels[1].image = img
  sprite:saveAs(out .. "/" .. name .. ".png")
  sprite:close()
end

local function saveMeta(name, frametime)
  local f = io.open(out .. "/" .. name .. ".png.mcmeta", "w")
  f:write('{\n  "animation": {\n    "frametime": ' .. frametime .. ',\n    "interpolate": false\n  }\n}\n')
  f:close()
end

local function grid(w, h, v)
  local g = {}
  for y = 0, h - 1 do
    g[y] = {}
    for x = 0, w - 1 do g[y][x] = v end
  end
  return g
end

-- Smooth value noise on a lattice of nx by ny cells, wrapping, so anything drawn from it tiles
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

local function paint(lv, pal)
  local img = newImage(16, 16)
  for y = 0, 15 do
    for x = 0, 15 do put(img, x, y, pal[lv[y][x]]) end
  end
  return img
end

-- Figures and smears are unions of tapered capsules ("c" x1 y1 x2 y2 r1 r2), ellipses ("e" cx cy rx ry) and
-- pixel rectangles ("r" x0 y0 x1 y1), tested at pixel centres
local function segDist(px, py, x1, y1, x2, y2)
  local dx, dy = x2 - x1, y2 - y1
  local l2 = dx * dx + dy * dy
  local t = 0
  if l2 > 0 then t = clamp(((px - x1) * dx + (py - y1) * dy) / l2, 0, 1) end
  local qx, qy = x1 + t * dx - px, y1 + t * dy - py
  return math.sqrt(qx * qx + qy * qy), t
end
local function inShape(sh, px, py)
  if sh[1] == "c" then
    local d, t = segDist(px, py, sh[2], sh[3], sh[4], sh[5])
    return d <= sh[6] + (sh[7] - sh[6]) * t
  elseif sh[1] == "e" then
    local ex, ey = (px - sh[2]) / sh[4], (py - sh[3]) / sh[5]
    return ex * ex + ey * ey <= 1
  else
    return px >= sh[2] and px <= sh[4] + 1 and py >= sh[3] and py <= sh[5] + 1
  end
end
local function maskOf(shapes, w, h)
  local m = grid(w, h, false)
  for y = 0, h - 1 do
    for x = 0, w - 1 do
      for _, sh in ipairs(shapes) do
        if inShape(sh, x + 0.5, y + 0.5) then m[y][x] = true; break end
      end
    end
  end
  return m
end
local function nearMask(m, x, y, w, h)
  for _, d in ipairs({ { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) do
    local nx, ny = x + d[1], y + d[2]
    if nx >= 0 and ny >= 0 and nx < w and ny < h and m[ny][nx] then return true end
  end
  return false
end

----------------------------------------------------------------------------------------------------------------------
-- Sandstone

-- Raw sun sandstone: soft strata that wander a little, and grain
local function sunSandstone()
  reseed(1001)
  local s1 = periodicNoise(16, 4, 1, 4)
  local s2 = periodicNoise(16, 2, 1, 8)
  local wob = periodicNoise(4, 16, 4, 1)
  local img = newImage(16, 16)
  for y = 0, 15 do
    for x = 0, 15 do
      local yy = y + (wob(x, 0) - 0.5) * 3
      local v = s1(x, yy) * 0.7 + s2(x, yy) * 0.3
      local i = clamp(4 + math.floor((v - 0.2) * 4.2), 4, 6)
      i = jit(i, 3, 7, 0.18)
      local g = rand()
      if g < 0.04 then i = 3 elseif g < 0.065 then i = 7 end
      put(img, x, y, SS[i])
    end
  end
  return img
end

-- Running bond of 8 by 4 bricks, the odd courses offset half a brick. Returns whether (x, y) is mortar, the brick's
-- id (bricks cut by the block's edge keep one id across it) and the pixel's place in its brick.
local function brickAt(x, y)
  local course = y // 4
  local sx = (x + (course % 2) * 4) % 16
  local col, row = sx % 8, y % 4
  return row == 3 or col == 7, course * 2 + sx // 8, col, row
end

local function brickLevels(s, toneWeights)
  reseed(s)
  local tone = {}
  for id = 0, 7 do
    local r = rand()
    tone[id] = r < toneWeights[1] and -1 or (r < toneWeights[2] and 0 or 1)
  end
  local lv = grid(16, 16, 5)
  for y = 0, 15 do
    for x = 0, 15 do
      local mortar, id, col, row = brickAt(x, y)
      if mortar then
        lv[y][x] = rand() < 0.7 and 3 or 2
      else
        local i = 5 + tone[id]
        if row == 0 then i = i + 1 end
        if col == 6 and rand() < 0.5 then i = i - 1 end
        lv[y][x] = jit(clamp(i, 4, 7), 3, 7, 0.17)
      end
    end
  end
  return lv
end

local BRICK_TONES = { 0.3, 1.0 }

local function sunBricks()
  return paint(brickLevels(1101, BRICK_TONES), SS)
end

-- A chipped corner and a crack
local function sunBricks1()
  local lv = brickLevels(1201, BRICK_TONES)
  -- The top right corner of the brick at x 0-6 in course 2 has broken off, showing its broken face
  for _, p in ipairs({ { 6, 8, 1 }, { 5, 8, 2 }, { 4, 8, 3 }, { 6, 9, 2 }, { 5, 9, 3 }, { 6, 10, 3 } }) do lv[p[2]][p[1]] = p[3] end
  lv[9][4] = 6; lv[10][5] = 6
  -- A crack running down and across two courses, its far lip catching the light
  for _, p in ipairs({ { 9, 0 }, { 10, 1 }, { 10, 2 }, { 11, 4 }, { 12, 5 }, { 12, 6 }, { 13, 8 } }) do
    lv[p[2]][p[1]] = 1
    if not brickAt(p[1] + 1, p[2]) then lv[p[2]][p[1] + 1] = 6 end
  end
  return paint(lv, SS)
end

-- Worn by blowing sand: rounded top corners, streaked and pitted faces, sand settled in the joints
local function sunBricks2()
  local lv = brickLevels(1301, BRICK_TONES)
  for y = 0, 15 do
    for x = 0, 15 do
      local mortar, _, col, row = brickAt(x, y)
      if mortar then
        if rand() < 0.15 then lv[y][x] = 4 end
      else
        if (col == 0 or col == 6) and row == 0 and rand() < 0.6 then lv[y][x] = 4 end
        local r = rand()
        if r < 0.04 then lv[y][x] = 3 elseif r < 0.22 and row == 1 then lv[y][x] = 6 end
      end
    end
  end
  return paint(lv, SS)
end

-- Large dressed blocks: one joint along the bottom, its lip lit along the top, a very quiet face
local function cutLevels(s)
  reseed(s)
  local lv = grid(16, 16, 5)
  for y = 0, 15 do
    for x = 0, 15 do
      local i = jit(5, 4, 6, 0.17)
      if y == 15 then i = rand() < 0.75 and 3 or 4 elseif y == 0 then i = rand() < 0.7 and 6 or 7 end
      lv[y][x] = i
    end
  end
  return lv
end

local function cutSunSandstone() return paint(cutLevels(1401), SS) end

-- An eight-pointed star centred on the block: a square of half side s laid over one turned by 45 degrees, whose
-- points lie d from the centre
local function inStar(x, y, s, d)
  local dx, dy = math.abs(x + 0.5 - 8), math.abs(y + 0.5 - 8)
  return (dx <= s and dy <= s) or dx + dy <= d
end

-- Trim: a raised eight-pointed star with a turquoise star glazed in its heart. Its points come near the block's
-- edges, so a row of them leaves the recessed crosses between of the star-and-cross tiling.
local function carvedSunSandstone()
  reseed(1501)
  local img = newImage(16, 16)
  local star, heart = grid(16, 16, false), grid(16, 16, false)
  for y = 0, 15 do
    for x = 0, 15 do
      star[y][x] = inStar(x, y, 4.5, 7)
      heart[y][x] = inStar(x, y, 1.5, 3)
    end
  end
  local function isStar(x, y) return x >= 0 and y >= 0 and x < 16 and y < 16 and star[y][x] end
  local function isHeart(x, y) return x >= 0 and y >= 0 and x < 16 and y < 16 and heart[y][x] end
  for y = 0, 15 do
    for x = 0, 15 do
      local c
      if heart[y][x] then
        local i = jit(4, 3, 4, 0.2)
        if not isHeart(x, y - 1) or not isHeart(x - 1, y) then i = 5 end
        if not isHeart(x, y + 1) or not isHeart(x + 1, y) then i = 3 end
        c = T[i]
      elseif star[y][x] then
        local i = jit(6, 5, 6, 0.2)
        if not isStar(x, y - 1) or not isStar(x - 1, y) then i = 7
        elseif not isStar(x, y + 1) or not isStar(x + 1, y) then i = 4 end
        -- The glaze is set in a groove
        if isHeart(x + 1, y) or isHeart(x, y + 1) or isHeart(x - 1, y) or isHeart(x, y - 1) then i = 2 end
        c = SS[i]
      else
        -- The recessed field, in the star's shadow below and right of it
        local i = jit(4, 3, 4, 0.2)
        if isStar(x - 1, y) or isStar(x, y - 1) then i = 2 end
        c = SS[i]
      end
      put(img, x, y, c)
    end
  end
  return img
end

-- The face ran in the flash: glossy dark amber runs over bleached, blistered stone. Runs wrap top to bottom so a wall
-- of it stacks without a band.
local function glassedSandstone()
  reseed(2101)
  local mot = periodicNoise(4, 4, 4, 4)
  local img = newImage(16, 16)
  for y = 0, 15 do
    for x = 0, 15 do
      local i = mot(x, y) < 0.45 and 4 or 5
      put(img, x, y, BL[jit(i, 3, 6, 0.2)])
    end
  end
  -- Blisters: a pit lit on its upper left lip
  for _ = 1, 9 do
    local x, y = math.floor(rand() * 16), math.floor(rand() * 16)
    put(img, x, y, BL[2]); put(img, x - 1, y - 1, BL[7])
    if rand() < 0.5 then put(img, x + 1, y, BL[3]) end
  end
  -- Drips of glass, wrapping top to bottom: each starts as a thread, thickens and ends in a drop with
  -- a glint on its shoulder and a dark underside
  -- x is each drip's centre line; widths are odd so a drip hangs straight
  local drips = {
    { x = 1, top = 0, len = 10, w = 3 },
    { x = 5, top = 8, len = 6, w = 1 },
    { x = 8, top = 1, len = 7, w = 1 },
    { x = 9, top = 11, len = 5, w = 1 },
    { x = 12, top = 4, len = 11, w = 3 },
    { x = 15, top = 12, len = 7, w = 1 },
  }
  for _, d in ipairs(drips) do
    for k = 0, d.len - 1 do
      local y = d.top + k
      local bulb = k == d.len - 1
      local w = k < 3 and 1 or d.w
      if bulb then w = 3 end
      local x0 = d.x - w // 2
      for i = 0, w - 1 do
        local c = G[jit(3, 3, 4, 0.3)]
        if w > 1 and i == 0 and rand() < 0.45 then c = G[5] end
        if w > 1 and i == w - 1 and rand() < 0.5 then c = G[2] end
        if w == 1 and k % 3 == 2 then c = G[5] end
        if bulb and i == 0 then c = G[6] end
        if bulb and i == 1 then c = G[4] end
        put(img, x0 + i, y, c)
      end
      if bulb then
        put(img, d.x - 1, y - 1, G[7])
        put(img, d.x, y + 1, G[2])
      end
    end
  end
  -- Beads of glass that ran no further
  for _, b in ipairs({ { 5, 4 }, { 13, 11 } }) do
    put(img, b[1], b[2], G[6]); put(img, b[1] + 1, b[2], G[3]); put(img, b[1], b[2] + 1, G[3]); put(img, b[1] + 1, b[2] + 1, G[2])
  end
  return img
end

-- From above, a glazed crust: dark glass pooled over the stone, bleached stone breaking through, bubbles in the glaze
local function glassedSandstoneTop()
  reseed(2201)
  local fine = periodicNoise(4, 4, 4, 4)
  local fl = periodicNoise(8, 8, 2, 2)
  local img = newImage(16, 16)
  for y = 0, 15 do
    for x = 0, 15 do
      local n = fine(x, y) * 0.6 + rand() * 0.4
      if n > 0.78 then
        put(img, x, y, BL[jit(5, 4, 6, 0.2)])
      elseif n > 0.72 then
        put(img, x, y, G[jit(5, 5, 6, 0.25)])
      else
        put(img, x, y, G[jit(fl(x, y) < 0.5 and 3 or 4, 2, 5, 0.2)])
      end
    end
  end
  for _ = 1, 5 do
    local x, y = math.floor(rand() * 16), math.floor(rand() * 16)
    if pc.rgbaR(get(img, x, y)) < 0xB0 then
      put(img, x, y, G[2]); put(img, x - 1, y - 1, G[7])
    end
  end
  for _ = 1, 6 do
    local x, y = math.floor(rand() * 16), math.floor(rand() * 16)
    if pc.rgbaR(get(img, x, y)) < 0xB0 then put(img, x, y, G[6]) end
  end
  return img
end

----------------------------------------------------------------------------------------------------------------------
-- Glazed tile: 3 by 3 tiles on a grid of 4, the grout line on their lower right, a glint on their upper left corner

local function tileField(P, s, crazed)
  reseed(s)
  local base = {}
  for t = 0, 15 do
    local r = rand()
    base[t] = r < 0.28 and 3 or (r < 0.9 and 4 or 5)
  end
  -- One tile burned through, and the corner of another singed
  local scorched, singed = {}, {}
  if crazed then scorched[6] = true; singed[13] = true end
  local crack = grid(16, 16, false)
  if crazed then
    for _ = 1, 6 do
      local x, y = math.floor(rand() * 16), math.floor(rand() * 16)
      local dx = rand() < 0.5 and 1 or -1
      local dy = rand() < 0.5 and 1 or -1
      for _ = 1, 9 + math.floor(rand() * 6) do
        crack[y % 16][x % 16] = true
        local r = rand()
        if r < 0.4 then x = x + dx elseif r < 0.8 then y = y + dy else x = x + dx; y = y + dy end
      end
    end
  end
  local img = newImage(16, 16)
  for y = 0, 15 do
    for x = 0, 15 do
      local lx, ly = x % 4, y % 4
      local t = (y // 4) * 4 + x // 4
      if lx == 3 or ly == 3 then
        put(img, x, y, SS[jit(2, 1, 3, 0.18)])
      elseif scorched[t] or (singed[t] and lx + ly >= 3) then
        local i = jit(2, 1, 4, 0.25)
        if lx == 0 and ly == 0 then i = 4 end
        if singed[t] and lx + ly == 3 then i = 4 end
        put(img, x, y, SCORCH[i])
      else
        local b = base[t]
        local i
        if lx == 0 and ly == 0 then i = math.min(b + 2, 6)
        elseif lx == 2 and ly == 2 then i = b - 1
        else i = jit(b, b - 1, b + 1, 0.15) end
        if crack[y][x] then i = math.max(b - 2, 1) end
        put(img, x, y, P[i])
      end
    end
  end
  return img
end

----------------------------------------------------------------------------------------------------------------------
-- Glass. Its body keeps a few flat steps of alpha; debris caught in it is opaque.

local function glassAlpha(i)
  if i <= 2 then return 232 elseif i == 3 then return 222 elseif i == 4 then return 212 else return 202 end
end
local function glassPx(i) return withAlpha(G[i], glassAlpha(i)) end

-- Smoky amber with flow lines swirled through it, sand grains and dark debris. Returns the image and its levels.
local function glassBase(s)
  reseed(s)
  local tone = periodicNoise(8, 8, 2, 2)
  local lv = grid(16, 16, 3)
  for y = 0, 15 do
    for x = 0, 15 do lv[y][x] = jit(tone(x, y) < 0.5 and 3 or 4, 3, 4, 0.1) end
  end
  -- Flow lines: curving streaks that wrap, pale ones where the melt thinned and dark ones where grit was dragged
  local function streak(delta, steps)
    local x, y = rand() * 16, rand() * 16
    local a = rand() * TAU
    local turn = (rand() < 0.5 and -1 or 1) * (0.06 + rand() * 0.12)
    for _ = 1, steps do
      local px, py = math.floor(x) % 16, math.floor(y) % 16
      lv[py][px] = clamp(lv[py][px] + delta, 2, 5)
      a = a + turn + (rand() - 0.5) * 0.15
      x, y = x + math.cos(a), y + math.sin(a)
    end
  end
  for _ = 1, 4 do streak(1, 10 + math.floor(rand() * 8)) end
  for _ = 1, 2 do streak(-1, 7 + math.floor(rand() * 5)) end
  local img = newImage(16, 16)
  for y = 0, 15 do
    for x = 0, 15 do put(img, x, y, glassPx(lv[y][x])) end
  end
  -- Sand grains, a little dark grit and a bubble caught in it, all opaque
  for _ = 1, 4 do
    local x, y = math.floor(rand() * 16), math.floor(rand() * 16)
    put(img, x, y, rand() < 0.6 and VS[3] or VS[5])
  end
  for _ = 1, 2 do
    local x, y = math.floor(rand() * 16), math.floor(rand() * 16)
    put(img, x, y, G[1])
    if rand() < 0.7 then put(img, x + 1, y, hexA("#1A110C")) end
    if rand() < 0.4 then put(img, x, y + 1, G[1]) end
  end
  local bx, by = math.floor(rand() * 16), math.floor(rand() * 16)
  put(img, bx, by, withAlpha(G[7], 215)); put(img, bx + 1, by + 1, glassPx(2))
  return img, lv
end

local FUSED_SEED = 3101

local function fusedGlass(s) return (glassBase(s)) end

-- Hair-fine paler cracks two steps above the glass they cross, faint until looked for
local function brittleGlass()
  local img, lv = glassBase(3301)
  reseed(3302)
  for _ = 1, 3 do
    local x, y = rand() * 16, rand() * 16
    local a = rand() * TAU
    for _ = 1, 5 + math.floor(rand() * 5) do
      local px, py = math.floor(x) % 16, math.floor(y) % 16
      local i = math.min(lv[py][px] + 2, 6)
      put(img, px, py, glassPx(i))
      a = a + (rand() - 0.5) * 0.8
      x, y = x + math.cos(a), y + math.sin(a)
    end
  end
  return img, lv
end

-- The crack web spreading from the middle, grown from one set of rays, rings and branches so the stages agree
local CRACK = hexA("#F6EEDF", 242)
local CRACK_DIM = hexA("#DCC39C", 232)
local CRACK_HEART = hexA("#FFFBF2", 255)

local function crackWeb()
  reseed(3401)
  local rays = {}
  local n = 7
  for k = 0, n - 1 do
    local base = k * TAU / n + (rand() - 0.5) * 0.5
    local x, y = 7.5, 7.5
    local pts, seen = {}, {}
    for _ = 1, 16 do
      local a = base + (rand() - 0.5) * 0.7
      x, y = x + math.cos(a), y + math.sin(a)
      local px, py = math.floor(x), math.floor(y)
      if px < 0 or px > 15 or py < 0 or py > 15 then break end
      local key = py * 16 + px
      if not seen[key] then seen[key] = true; table.insert(pts, { px, py }) end
    end
    rays[k + 1] = { angle = base, pts = pts, len1 = 2 + math.floor(rand() * 2), len2 = 5 + math.floor(rand() * 2) }
  end
  table.sort(rays, function(a, b) return a.angle < b.angle end)
  -- Rings join neighbouring rays; some arcs never formed
  local rings = {}
  for ri, r in ipairs({ 3.2, 5.8, 8.6 }) do
    for k = 1, n do
      local a0, a1 = rays[k].angle, rays[k % n + 1].angle
      if a1 < a0 then a1 = a1 + TAU end
      local keep = rand() < (ri == 1 and 0.75 or 0.6)
      local jr = (rand() - 0.5) * 0.8
      if keep then
        local pts = {}
        local a = a0
        while a <= a1 do
          local px, py = math.floor(7.5 + (r + jr) * math.cos(a)), math.floor(7.5 + (r + jr) * math.sin(a))
          if px >= 0 and px <= 15 and py >= 0 and py <= 15 then table.insert(pts, { px, py }) end
          a = a + 0.06
        end
        table.insert(rings, { ring = ri, pts = pts })
      end
    end
  end
  -- Branches off the rays further out
  local branches = {}
  for k = 1, n do
    local ray = rays[k]
    if #ray.pts > 6 then
      local from = ray.pts[4 + math.floor(rand() * 3)]
      local a = ray.angle + (rand() < 0.5 and 0.8 or -0.8)
      local x, y = from[1] + 0.5, from[2] + 0.5
      local pts = {}
      for _ = 1, 3 + math.floor(rand() * 2) do
        x, y = x + math.cos(a), y + math.sin(a)
        local px, py = math.floor(x), math.floor(y)
        if px >= 0 and px <= 15 and py >= 0 and py <= 15 then table.insert(pts, { px, py }) end
      end
      table.insert(branches, pts)
    end
  end
  return rays, rings, branches
end

local function brittleCrack(stage)
  local img = brittleGlass()
  local rays, rings, branches = crackWeb()
  local crack = grid(16, 16, false)
  local function mark(p, c) put(img, p[1], p[2], c); crack[p[2]][p[1]] = true end
  for _, ray in ipairs(rays) do
    local len = stage == 1 and ray.len1 or (stage == 2 and ray.len2 or #ray.pts)
    for i = 1, math.min(len, #ray.pts) do mark(ray.pts[i], CRACK) end
  end
  for _, ring in ipairs(rings) do
    if ring.ring < stage then
      for _, p in ipairs(ring.pts) do mark(p, CRACK_DIM) end
    end
  end
  if stage == 3 then
    for _, b in ipairs(branches) do
      for _, p in ipairs(b) do mark(p, CRACK_DIM) end
    end
    -- Chips about to fall out, between the cracks near the heart
    reseed(3501)
    local chips = 0
    local tries = 0
    while chips < 5 and tries < 200 do
      tries = tries + 1
      local x, y = 3 + math.floor(rand() * 10), 3 + math.floor(rand() * 10)
      local dx, dy = x + 0.5 - 8, y + 0.5 - 8
      if not crack[y][x] and dx * dx + dy * dy < 30 and nearMask(crack, x, y, 16, 16) then
        put(img, x, y, CLEAR)
        crack[y][x] = true
        chips = chips + 1
      end
    end
  end
  put(img, 7, 7, CRACK_HEART)
  return img
end

-- The plate regrowing over a broken cell, from above: glass round a clear square hole whose rim still glows
local function mendPlate(size, s)
  local img = glassBase(FUSED_SEED)
  reseed(s)
  local lo, hi = 8 - size // 2, 8 + size // 2 - 1
  local hole = grid(16, 16, false)
  for y = lo, hi do
    for x = lo, hi do hole[y][x] = true end
  end
  -- An uneven edge: a pixel in or out here and there, never closing the hole
  for y = lo, hi do
    for x = lo, hi do
      local edge = x == lo or x == hi or y == lo or y == hi
      local corner = (x == lo or x == hi) and (y == lo or y == hi)
      if edge and not corner and size > 4 and rand() < 0.18 then hole[y][x] = false end
    end
  end
  for y = lo - 1, hi + 1 do
    for x = lo - 1, hi + 1 do
      local outside = x < lo or x > hi or y < lo or y > hi
      local corner = (x == lo - 1 or x == hi + 1) and (y == lo - 1 or y == hi + 1)
      if outside and not corner and rand() < 0.16 then hole[y][x] = true end
    end
  end
  for y = 0, 15 do
    for x = 0, 15 do
      if hole[y][x] then
        put(img, x, y, CLEAR)
      elseif nearMask(hole, x, y, 16, 16) then
        put(img, x, y, withAlpha(RIM[jit(2, 1, 3, 0.3)], 235))
      else
        local diag = false
        for _, d in ipairs({ { 1, 1 }, { -1, 1 }, { 1, -1 }, { -1, -1 }, { 2, 0 }, { -2, 0 }, { 0, 2 }, { 0, -2 } }) do
          local nx, ny = x + d[1], y + d[2]
          if nx >= 0 and ny >= 0 and nx < 16 and ny < 16 and hole[ny][nx] then diag = true end
        end
        if diag and rand() < 0.55 then put(img, x, y, glassPx(6)) end
      end
    end
  end
  return img
end

----------------------------------------------------------------------------------------------------------------------
-- Burned shadows: the stone round a figure is bleached, the figure keeps the stone's darker colour

local SHADOW_SEED = 4001
-- Flatter than the stone, so the lit lip of a joint doesn't cut the figure in two
local FIG = { [2] = SS[2], [3] = SS[3], [4] = SS[3], [5] = SS[4], [6] = SS[4], [7] = SS[4] }

-- Figures are 16 wide and 32 tall, facing right, feet on the bottom row: rows 0-15 are the upper block, 16-31 the lower
local POSES = {
  walk = {
    { "e", 9.2, 6.4, 1.9, 2.3 },
    { "c", 8.7, 8.6, 8.5, 10.2, 0.9, 0.9 },
    { "c", 8.6, 11.6, 8.1, 17.8, 2.0, 1.6 },
    { "c", 7.4, 11.4, 5.6, 15.4, 0.8, 0.75 }, { "c", 5.6, 15.4, 4.8, 18.6, 0.75, 0.7 },
    { "c", 9.6, 11.6, 10.8, 15.2, 0.8, 0.75 }, { "c", 10.8, 15.2, 12.2, 17.8, 0.75, 0.7 },
    { "c", 8.8, 18.4, 10.4, 24.2, 1.4, 1.1 }, { "c", 10.4, 24.2, 11.6, 30.6, 1.0, 0.85 }, { "c", 11.2, 31.3, 13.4, 31.4, 0.6, 0.6 },
    { "c", 7.6, 18.6, 6.2, 24.6, 1.4, 1.1 }, { "c", 6.2, 24.6, 4.2, 30.2, 1.0, 0.85 }, { "c", 4.2, 30.2, 5.2, 31.4, 0.7, 0.6 },
  },
  reach = {
    { "e", 9.6, 6.6, 1.9, 2.3 },
    { "c", 9.0, 8.8, 8.8, 10.4, 0.9, 0.9 },
    { "c", 8.9, 11.8, 8.0, 17.8, 2.0, 1.6 },
    { "c", 9.8, 11.4, 12.0, 10.9, 0.85, 0.75 }, { "c", 12.0, 10.9, 14.4, 10.2, 0.75, 0.6 },
    { "c", 7.6, 11.8, 7.0, 15.6, 0.8, 0.75 }, { "c", 7.0, 15.6, 7.3, 19.0, 0.75, 0.65 },
    { "c", 8.6, 18.4, 9.8, 24.4, 1.4, 1.1 }, { "c", 9.8, 24.4, 10.4, 30.6, 1.0, 0.85 }, { "c", 10.0, 31.3, 12.2, 31.4, 0.6, 0.6 },
    { "c", 7.4, 18.6, 6.6, 24.6, 1.4, 1.1 }, { "c", 6.6, 24.6, 5.8, 30.6, 1.0, 0.85 }, { "c", 5.4, 31.3, 7.4, 31.4, 0.6, 0.6 },
  },
  sit = {
    { "r", 1, 28, 8, 31 },
    { "c", 5.4, 26.6, 10.6, 26.2, 1.4, 1.15 },
    { "c", 10.8, 26.8, 11.4, 30.6, 0.95, 0.8 }, { "c", 11.0, 31.3, 13.2, 31.4, 0.6, 0.6 },
    { "c", 5.2, 26.4, 5.8, 18.4, 1.5, 1.8 },
    { "c", 6.2, 17.0, 6.6, 15.6, 0.9, 0.9 },
    { "e", 7.1, 13.6, 1.9, 2.2 },
    { "c", 6.6, 18.6, 7.8, 22.4, 0.75, 0.7 }, { "c", 7.8, 22.4, 9.8, 23.6, 0.7, 0.65 },
  },
  pair = {
    { "e", 5.6, 6.4, 1.8, 2.2 },
    { "c", 5.2, 8.6, 5.0, 10.2, 0.85, 0.85 },
    { "c", 5.1, 11.6, 4.8, 17.8, 1.9, 1.5 },
    { "c", 4.0, 11.6, 3.0, 15.0, 0.75, 0.7 }, { "c", 3.0, 15.0, 2.6, 18.0, 0.7, 0.65 },
    { "c", 6.0, 11.8, 7.4, 15.4, 0.75, 0.7 }, { "c", 7.4, 15.4, 9.0, 18.4, 0.7, 0.65 },
    { "c", 5.4, 18.4, 6.4, 24.4, 1.35, 1.05 }, { "c", 6.4, 24.4, 6.8, 30.6, 0.95, 0.8 }, { "c", 6.6, 31.3, 8.4, 31.4, 0.6, 0.6 },
    { "c", 4.4, 18.6, 3.6, 24.6, 1.35, 1.05 }, { "c", 3.6, 24.6, 2.4, 30.4, 0.95, 0.8 }, { "c", 2.2, 30.6, 3.2, 31.4, 0.65, 0.6 },
    -- The child
    { "e", 11.6, 17.4, 1.6, 1.8 },
    { "c", 11.2, 19.4, 11.1, 20.2, 0.7, 0.7 },
    { "c", 11.2, 21.2, 11.0, 25.0, 1.5, 1.3 },
    { "c", 10.4, 21.4, 9.2, 18.8, 0.65, 0.6 },
    { "c", 12.0, 21.6, 13.0, 24.2, 0.65, 0.6 },
    { "c", 11.4, 25.4, 12.6, 28.4, 1.0, 0.85 }, { "c", 12.6, 28.4, 13.2, 30.8, 0.8, 0.7 }, { "c", 13.0, 31.3, 14.2, 31.4, 0.55, 0.55 },
    { "c", 10.8, 25.4, 10.2, 28.4, 1.0, 0.85 }, { "c", 10.2, 28.4, 9.8, 30.8, 0.8, 0.7 }, { "c", 9.6, 31.3, 10.6, 31.4, 0.55, 0.55 },
  },
  kneel = {
    { "e", 9.9, 17.0, 1.9, 2.0 },
    { "c", 8.4, 18.6, 9.2, 18.0, 0.9, 0.9 },
    { "c", 5.8, 26.0, 7.8, 19.4, 1.7, 1.9 },
    { "c", 5.4, 26.6, 10.0, 29.4, 1.5, 1.3 },
    { "c", 4.4, 28.4, 5.6, 27.0, 1.4, 1.4 },
    { "c", 10.2, 30.4, 3.8, 31.0, 1.0, 0.9 },
    { "c", 8.4, 19.8, 9.6, 23.2, 0.8, 0.75 }, { "c", 9.6, 23.2, 11.0, 24.0, 0.75, 0.7 },
  },
  raised = {
    { "e", 9.0, 6.8, 1.9, 2.3 },
    { "c", 8.6, 9.0, 8.4, 10.4, 0.9, 0.9 },
    { "c", 8.4, 11.8, 8.2, 17.8, 2.0, 1.6 },
    { "c", 9.4, 11.4, 12.2, 8.6, 0.85, 0.75 }, { "c", 12.2, 8.6, 9.8, 3.6, 0.75, 0.65 },
    { "c", 7.4, 11.6, 5.0, 14.8, 0.8, 0.75 }, { "c", 5.0, 14.8, 3.8, 17.4, 0.75, 0.65 },
    { "c", 8.6, 18.4, 10.0, 24.4, 1.4, 1.1 }, { "c", 10.0, 24.4, 10.8, 30.6, 1.0, 0.85 }, { "c", 10.6, 31.3, 12.8, 31.4, 0.6, 0.6 },
    { "c", 7.6, 18.6, 6.4, 24.6, 1.4, 1.1 }, { "c", 6.4, 24.6, 5.4, 30.6, 1.0, 0.85 }, { "c", 5.0, 31.3, 7.0, 31.4, 0.6, 0.6 },
  },
}
local POSE_ORDER = { "walk", "reach", "sit", "pair", "kneel", "raised" }

local function shadowBlock(mask, oy)
  local lv = cutLevels(SHADOW_SEED)
  local img = newImage(16, 16)
  for y = 0, 15 do
    for x = 0, 15 do
      local i = lv[y][x]
      local c = BL[i]
      if mask then
        local Y = y + oy
        if mask[Y][x] then c = FIG[i]
        elseif nearMask(mask, x, Y, 16, 32) then c = mix(BL[i], FIG[i]) end
      end
      put(img, x, y, c)
    end
  end
  return img
end

-- A shadow thrown across the street, from above: long and smeared along its length
local SMEARS = {
  {
    dir = { -1, 1 },
    shapes = {
      { "e", 12.4, 3.6, 1.5, 1.3 },
      { "c", 11.4, 4.6, 8.2, 8.8, 1.4, 1.2 },
      { "c", 8.2, 8.8, 4.2, 11.6, 0.9, 0.8 }, { "c", 8.4, 9.2, 5.6, 13.6, 0.9, 0.8 },
      { "c", 10.8, 5.2, 13.0, 7.8, 0.6, 0.55 }, { "c", 10.4, 4.8, 8.0, 3.4, 0.6, 0.55 },
    },
  },
  {
    dir = { 0, 1 },
    shapes = {
      { "e", 7.0, 2.8, 1.3, 1.4 },
      { "c", 7.2, 4.2, 7.8, 9.0, 1.4, 1.2 },
      { "c", 7.8, 9.0, 6.2, 14.0, 0.9, 0.75 }, { "c", 8.0, 9.2, 9.8, 13.8, 0.9, 0.75 },
      { "c", 6.6, 4.6, 3.8, 2.2, 0.6, 0.55 }, { "c", 8.0, 4.8, 9.6, 7.6, 0.6, 0.55 },
    },
  },
  {
    dir = { -1, 0 },
    shapes = {
      { "e", 12.6, 8.0, 1.4, 1.3 },
      { "c", 11.4, 8.2, 6.6, 8.6, 1.4, 1.2 },
      { "c", 6.6, 8.6, 2.0, 7.4, 0.9, 0.75 }, { "c", 6.6, 8.8, 2.4, 10.6, 0.9, 0.75 },
      { "c", 11.0, 7.4, 14.0, 5.8, 0.6, 0.5 }, { "c", 10.6, 9.0, 12.6, 11.2, 0.6, 0.5 },
    },
  },
}

local function shadowedGlass(k)
  local img = glassBase(FUSED_SEED)
  local sm = SMEARS[k + 1]
  reseed(5001 + k)
  local m = maskOf(sm.shapes, 16, 16)
  -- Drag the shadow along its length: pixels off its trailing edge darken into streaks
  local smear = grid(16, 16, false)
  for y = 0, 15 do
    for x = 0, 15 do
      if m[y][x] and rand() < 0.4 then
        local reach = rand() < 0.5 and 1 or 2
        for s = 1, reach do
          local nx, ny = x + sm.dir[1] * s, y + sm.dir[2] * s
          if nx >= 1 and ny >= 1 and nx <= 14 and ny <= 14 and not m[ny][nx] then smear[ny][nx] = true end
        end
      end
    end
  end
  for y = 0, 15 do
    for x = 0, 15 do
      if m[y][x] then
        put(img, x, y, withAlpha(G[rand() < 0.75 and 1 or 2], 246))
      elseif smear[y][x] or nearMask(m, x, y, 16, 16) then
        put(img, x, y, withAlpha(G[2], 238))
      end
    end
  end
  return img
end

----------------------------------------------------------------------------------------------------------------------
-- Sand

local function voidSandLevels(s)
  reseed(s)
  local n = periodicNoise(4, 4, 4, 4)
  local lv = grid(16, 16, 4)
  for y = 0, 15 do
    for x = 0, 15 do
      local v = n(x, y) * 0.6 + rand() * 0.4
      local i = v < 0.42 and 3 or 4
      i = jit(i, 2, 5, 0.17)
      if rand() < 0.035 then i = 1 end
      lv[y][x] = i
    end
  end
  return lv
end

local function voidSand(s) return paint(voidSandLevels(s), VS) end

-- Void sand with faint rings drifting out from the middle, a wavelength each loop
local SINK_FRAMES = 16
local function sinkingSand()
  local lv = voidSandLevels(6001)
  -- Only some grains take the ring, so it reads as a stir in the sand rather than a drawn circle
  local takes = grid(16, 16, false)
  reseed(6002)
  for y = 0, 15 do
    for x = 0, 15 do takes[y][x] = rand() < 0.55 end
  end
  local img = newImage(16, 16 * SINK_FRAMES)
  local wave = 16 / 3
  for f = 0, SINK_FRAMES - 1 do
    for y = 0, 15 do
      for x = 0, 15 do
        local dx, dy = x + 0.5 - 8, y + 0.5 - 8
        local r = math.sqrt(dx * dx + dy * dy)
        local w = math.sin(TAU * (r / wave - f / SINK_FRAMES))
        local i = lv[y][x]
        if i > 1 and takes[y][x] then
          if w > 0.85 then i = math.min(i + 1, 5) elseif w < -0.9 then i = math.max(i - 1, 2) end
        end
        put(img, x, f * 16 + y, VS[i])
      end
    end
  end
  return img
end

-- The island's underside where a sandfall pours out: a dark ragged slot, grains hanging at its lip
local SLOT = ramp({ "#2A1F22", "#3F3030", "#5E4A44", "#7E685C" })
local function sandfallSource()
  local lv = voidSandLevels(6101)
  local img = paint(lv, VS)
  reseed(6102)
  -- A slot a little ragged along both lips, rounded at its ends
  local top, bot = {}, {}
  for x = 0, 15 do
    top[x] = math.floor(rand() * 2)
    bot[x] = math.floor(rand() * 2)
  end
  local slot = grid(16, 16, 0)
  for x = 3, 12 do
    local half = (x == 3 or x == 12) and 0 or ((x == 4 or x == 11) and 1 or 2)
    for y = 8 - half - top[x], 7 + half + bot[x] do
      local inner = y > 8 - half - top[x] and y < 7 + half + bot[x]
      slot[y][x] = inner and 3 or 2
    end
  end
  for y = 0, 15 do
    for x = 0, 15 do
      if slot[y][x] == 3 then
        put(img, x, y, SLOT[rand() < 0.8 and 1 or 2])
      elseif slot[y][x] == 2 then
        put(img, x, y, SLOT[rand() < 0.7 and 2 or 3])
      end
    end
  end
  -- The lip: sand overhanging the slot in shadow, single grains hanging into the dark
  for y = 0, 15 do
    for x = 0, 15 do
      if slot[y][x] == 0 then
        local near = false
        for _, d in ipairs({ { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) do
          local nx, ny = x + d[1], y + d[2]
          if nx >= 0 and ny >= 0 and nx < 16 and ny < 16 and slot[ny][nx] > 0 then near = true end
        end
        if near then put(img, x, y, rand() < 0.5 and SLOT[4] or VS[1]) end
      elseif slot[y][x] == 2 and rand() < 0.22 then
        put(img, x, y, VS[rand() < 0.5 and 3 or 4])
      end
    end
  end
  return img
end

-- 32 by 64 of falling sand, drawn 2 blocks wide and 4 tall and scrolled by the renderer: opaque streaks in the middle,
-- ragged half-clear outer columns, wrapping top to bottom
local function sandfallSheet()
  reseed(7001)
  local tone = periodicNoise(2, 16, 16, 4)
  local cover = periodicNoise(2, 8, 16, 8)
  local img = newImage(32, 64)
  for y = 0, 63 do
    for x = 0, 31 do
      local t = tone(x, y)
      local i = t < 0.36 and 2 or (t < 0.64 and 3 or 4)
      i = jit(i, 1, 5, 0.16)
      local e = x < 3 and (3 - x) or (x > 28 and (x - 28) or 0)
      local a = 255
      if e > 0 then
        local c = cover(x, y) + (rand() - 0.5) * 0.25
        local p = 1 - e * 0.2
        if c < p - 0.22 then a = 255 elseif c < p then a = 176 elseif c < p + 0.14 then a = 96 else a = 0 end
      end
      if a > 0 then put(img, x, y, withAlpha(VS[i], a)) end
    end
  end
  return img
end

-- The crab's mound: finer, darker sand, scuffed into little ridges
local function crabMound()
  reseed(8001)
  local n = periodicNoise(2, 2, 8, 8)
  local img = newImage(16, 16)
  for y = 0, 15 do
    for x = 0, 15 do
      local i = n(x, y) < 0.5 and 2 or 3
      i = jit(i, 1, 4, 0.24)
      put(img, x, y, VS[i])
    end
  end
  for _ = 1, 7 do
    local x, y = math.floor(rand() * 16), math.floor(rand() * 16)
    local w = 2 + math.floor(rand() * 2)
    for i = 0, w - 1 do
      put(img, x + i, y, VS[4]); put(img, x + i, y + 1, VS[1])
    end
  end
  return img
end

-- Carapace for the claw tips poking from the mound. The renderer takes each claw box's sides pixel for pixel from the
-- bottom-left corner (up to 3 by 6) and its top face from the top-left 3 by 3, so those rows carry the tip: the top
-- rows are the tip's end, and the bottom rows run from the tip at row 10 down to the darker shell at the mound.
local function crabMoundClaw()
  reseed(8101)
  local img = newImage(16, 16)
  for y = 0, 15 do
    for x = 0, 15 do
      local i
      if y < 3 then i = 10
      elseif y < 10 then i = 6
      elseif y < 12 then i = 10
      elseif y < 13 then i = 9
      elseif y < 15 then i = 8
      else i = 7 end
      i = jit(i, 5, 10, 0.2)
      put(img, x, y, i == 10 and CLAW_TIP or CR[i])
    end
  end
  -- A glint on the very tip
  put(img, 1, 1, hexA("#6C687A")); put(img, 1, 10, hexA("#6C687A"))
  return img
end

----------------------------------------------------------------------------------------------------------------------

save(sunSandstone(), "sun_sandstone")
save(sunBricks(), "sun_sandstone_bricks")
save(sunBricks1(), "sun_sandstone_bricks_1")
save(sunBricks2(), "sun_sandstone_bricks_2")
save(cutSunSandstone(), "cut_sun_sandstone")
save(carvedSunSandstone(), "carved_sun_sandstone")
save(glassedSandstone(), "glassed_sandstone")
save(glassedSandstoneTop(), "glassed_sandstone_top")

save(tileField(T, 2301, false), "turquoise_tile")
save(tileField(T, 2302, true), "turquoise_tile_crazed")
save(tileField(L, 2401, false), "lapis_tile")
save(tileField(L, 2402, true), "lapis_tile_crazed")

save(fusedGlass(FUSED_SEED), "fused_glass")
save(fusedGlass(3201), "fused_glass_1")
save((brittleGlass()), "brittle_glass")
for s = 1, 3 do save(brittleCrack(s), "brittle_glass_crack_" .. s) end
save(mendPlate(12, 3601), "brittle_glass_mend_1")
save(mendPlate(8, 3602), "brittle_glass_mend_2")
save(mendPlate(4, 3603), "brittle_glass_mend_3")

save(shadowBlock(nil, 0), "shadowed_sandstone")
for _, pose in ipairs(POSE_ORDER) do
  local m = maskOf(POSES[pose], 16, 32)
  save(shadowBlock(m, 16), "shadow_" .. pose .. "_lower")
  save(shadowBlock(m, 0), "shadow_" .. pose .. "_upper")
end
for k = 0, 2 do save(shadowedGlass(k), "shadowed_glass_" .. k) end

save(voidSand(6001), "void_sand")
save(voidSand(6201), "void_sand_1")
save(sinkingSand(), "sinking_sand"); saveMeta("sinking_sand", 4)
save(sandfallSource(), "sandfall_source")
save(sandfallSheet(), "sandfall_sheet")
save(crabMound(), "crab_mound")
save(crabMoundClaw(), "crab_mound_claw")
print("done")
