-- Draws the Grand Theatre's block textures: cream lime plaster and its panels, cornice and pilasters in Ravenous Gold
-- gilding, the painted ceiling, crimson velvet, the worn stage boards with their trap and lift, the fly tower's pale
-- timber, the foyer's marble and its rosso inlay. Also the materials of the theatre's box-built props (block/theatre)
-- and the Ravenous Gold nugget (item).
--
-- Variants of one surface share their outer pixels and differ inside, so any of them may sit beside any other.
-- Prop materials are shown a texel to a sixteenth wherever a box sits in its block, so they tile and carry no lit or
-- darkened block edges.
--
-- Run from the repository root:
--   Aseprite.exe -b --script ".claude/tools/theatre_textures.lua"
-- Optional: --script-param "out=<textures folder>" to write elsewhere (it needs block/, block/theatre/ and item/).
local out = app.params["out"] or "src/main/resources/assets/voidheart/textures"
local pc = app.pixelColor
local TAU = math.pi * 2

local seed = 1
local function rand()
  seed = (seed * 1103515245 + 12345) % 2147483648
  return seed / 2147483648
end
local function reseed(s) seed = s; rand(); rand() end

local function hex(h, a)
  return pc.rgba(tonumber(h:sub(2, 3), 16), tonumber(h:sub(4, 5), 16), tonumber(h:sub(6, 7), 16), a or 255)
end
local function ramp(list)
  local t = {}
  for i, h in ipairs(list) do t[i] = hex(h) end
  return t
end
local CLEAR = pc.rgba(0, 0, 0, 0)

local function clamp(v, lo, hi) return math.max(lo, math.min(hi, v)) end
local function round(v) return math.floor(v + 0.5) end
local function smooth(t) t = clamp(t, 0, 1); return t * t * (3 - 2 * t) end
-- Shifts a ramp index a shade down or up on about p of the pixels each, so no face reads as flat plastic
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

local function saveAs(img, path)
  local sprite = Sprite(img.width, img.height, ColorMode.RGB)
  sprite.cels[1].image = img
  sprite:saveAs(out .. "/" .. path .. ".png")
  sprite:close()
end
local function save(img, name) saveAs(img, "block/" .. name) end
local function saveProp(img, name) saveAs(img, "block/theatre/" .. name) end

local function grid(w, h, v)
  local g = {}
  for y = 0, h - 1 do
    g[y] = {}
    for x = 0, w - 1 do g[y][x] = v end
  end
  return g
end

local function paint(lv, pal, w, h)
  w, h = w or 16, h or 16
  local img = newImage(w, h)
  for y = 0, h - 1 do
    for x = 0, w - 1 do put(img, x, y, pal[clamp(lv[y][x], 1, #pal)]) end
  end
  return img
end

-- Smooth value noise on a wrapping lattice of nx by ny cells, so anything drawn from it tiles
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
    local tx, ty = smooth(fx - i0), smooth(fy - j0)
    local a = at(i0, j0) + (at(i0 + 1, j0) - at(i0, j0)) * tx
    local b = at(i0, j0 + 1) + (at(i0 + 1, j0 + 1) - at(i0, j0 + 1)) * tx
    return a + (b - a) * ty
  end
end

-- Coarse and fine tiling noise over a 16 block
local function blockNoise(coarseWeight)
  local coarse = periodicNoise(8, 8, 2, 2)
  local mid = periodicNoise(4, 4, 4, 4)
  local fine = periodicNoise(2, 2, 8, 8)
  return function(x, y)
    return coarse(x, y) * coarseWeight + mid(x, y) * (1 - coarseWeight) * 0.6 + fine(x, y) * (1 - coarseWeight) * 0.4
  end
end

-- 0 on a block's outer ring, rising to 1 band pixels in: what lets variants keep one shared edge
local function inner(x, y, band)
  local d = math.min(x, 15 - x, y, 15 - y)
  return smooth(d / band)
end

-- Distance on a wrapping square of side size
local function wrapDelta(a, b, size)
  local d = (a - b) % size
  if d > size / 2 then d = d - size end
  return d
end

local function segDist(px, py, x1, y1, x2, y2)
  local dx, dy = x2 - x1, y2 - y1
  local l2 = dx * dx + dy * dy
  local t = 0
  if l2 > 0 then t = clamp(((px - x1) * dx + (py - y1) * dy) / l2, 0, 1) end
  local qx, qy = x1 + t * dx - px, y1 + t * dy - py
  return math.sqrt(qx * qx + qy * qy), t
end

-- A walk of one pixel per step that keeps to one general heading, for cracks and veins drawn by hand
local function walk(x, y, steps, dx, dy, wobble, fn)
  for i = 1, steps do
    fn(x, y, i)
    if rand() < wobble then
      if dx ~= 0 then y = y + (rand() < 0.5 and -1 or 1) else x = x + (rand() < 0.5 and -1 or 1) end
    else
      x, y = x + dx, y + dy
    end
  end
end

----------------------------------------------------------------------------------------------------------------------
-- Palettes

-- Cream lime plaster, dark to light
local P = ramp({ "#6E604C", "#8A7C64", "#A3967C", "#B8AB90", "#C8BCA0", "#D5CAAF", "#E1D7BE", "#EBE3CD", "#F4EEDC" })
-- The same plaster where water once ran: yellower and a touch darker
local STAIN = ramp({ "#6A5A40", "#85745A", "#9C8C6C", "#AFA07E", "#BEAF8C", "#CABC9A", "#D5C9A8", "#DFD4B6", "#E8DFC4" })
-- Ravenous Gold laid as gilding: warm where the leaf lies thin over its bole, the metal's green-gold where it catches light
local G = ramp({ "#2E1E0C", "#4C3412", "#6E5418", "#90761E", "#AE9626", "#C6B032", "#DACA48", "#EAE074", "#F8F4B4" })
-- Crimson velvet
local V = ramp({ "#1A0407", "#28070C", "#380A11", "#4A0E17", "#5C121D", "#701824", "#86202D", "#9E2C38", "#B8424A" })
-- Velvet worn bare: faded, browner, the backing showing through
local VW = ramp({ "#2A1012", "#3A1719", "#4C2022", "#5E2A2A", "#703634", "#82443E", "#94544A" })
-- Dark stage boards
local B = ramp({ "#100A07", "#1A110C", "#231811", "#2D1F16", "#37271C", "#423022", "#4E3A2A", "#5C4634", "#6C5440" })
local CHALK = ramp({ "#4E483E", "#625C50", "#767062" })
local NAIL = hex("#5A5048")
local PAINT_LINE = ramp({ "#463E34", "#585044", "#686052" })
-- Dark iron
local IR = ramp({ "#111114", "#18181C", "#202026", "#2A2A31", "#35353D", "#42424B", "#52525C" })
-- Pale pine of the fly tower
local FT = ramp({ "#4A3A28", "#64503A", "#7E684C", "#968060", "#AA9472", "#BCA784", "#CCB896", "#DAC8A8", "#E6D8BC" })
local DUST = ramp({ "#A49C8E", "#B8B2A6" })
-- White marble, grey veins
local M = ramp({ "#6A6C70", "#828488", "#9A9C9E", "#B0B0B0", "#C4C3C0", "#D5D3CF", "#E2E0DC", "#ECEAE6", "#F5F4F1" })
-- Rosso marble, red-black
local R = ramp({ "#0E0506", "#180809", "#240C0E", "#321214", "#41181A", "#521F1F", "#652826", "#79342E", "#8E4538" })
local R_VEIN = ramp({ "#8A625A", "#A88278" })

----------------------------------------------------------------------------------------------------------------------
-- Plaster

-- Lime plaster: a soft wash of tone, faint trowel arcs (a lit lip over a shaded hollow) and a speckle a shade up or down.
-- Returns a float field around 0.5.
local function plasterField(s)
  reseed(s)
  local n = blockNoise(0.55)
  local arcs = {}
  for i = 1, 4 do arcs[i] = { rand() * 16, rand() * 16, 5 + rand() * 6, rand() < 0.5 and 1 or -1 } end
  local f = grid(16, 16, 0.5)
  for y = 0, 15 do
    for x = 0, 15 do
      local v = 0.5 + (n(x, y) - 0.5) * 0.6
      for _, a in ipairs(arcs) do
        local dx, dy = wrapDelta(x + 0.5, a[1], 16), wrapDelta(y + 0.5, a[2], 16)
        -- Only the upper half of each arc: the trowel's sweep
        if dy * a[4] < 0.5 then
          local d = math.sqrt(dx * dx + dy * dy) - a[3]
          if math.abs(d) < 0.6 then v = v + 0.08 elseif d > 0.6 and d < 1.5 then v = v - 0.06 end
        end
      end
      f[y][x] = v
    end
  end
  return f
end

local PLASTER_EDGE = plasterField(101)

local function plasterLevels(s)
  local own = plasterField(s)
  reseed(s + 7)
  local lv = grid(16, 16, 6)
  for y = 0, 15 do
    for x = 0, 15 do
      local w = inner(x, y, 3)
      local v = PLASTER_EDGE[y][x] * (1 - w) + own[y][x] * w
      lv[y][x] = clamp(round(6 + (v - 0.5) * 3.6), 4, 8)
    end
  end
  -- A speckle a shade up or down; it needn't match across the sides, only the smooth tone must
  for y = 0, 15 do
    for x = 0, 15 do
      local r = rand()
      if r < 0.07 then lv[y][x] = lv[y][x] - 1 elseif r < 0.13 then lv[y][x] = lv[y][x] + 1 end
      lv[y][x] = clamp(lv[y][x], 4, 8)
    end
  end
  return lv
end

local function theatrePlaster() return paint(plasterLevels(111), P) end

-- A hairline crack wandering down from the upper left, its lower lip catching the light
local function theatrePlaster1()
  local lv = plasterLevels(121)
  reseed(123)
  local pts = { { 3, 4 }, { 4, 4 }, { 5, 5 }, { 6, 5 }, { 7, 6 }, { 7, 7 }, { 8, 8 }, { 9, 8 }, { 10, 9 }, { 10, 10 }, { 11, 11 }, { 12, 11 } }
  for i, p in ipairs(pts) do
    lv[p[2]][p[1]] = (i <= 2 or i >= #pts - 1) and 4 or (rand() < 0.6 and 3 or 4)
  end
  -- A short spur off its middle
  lv[9][7] = 4; lv[10][7] = 4
  return paint(lv, P)
end

-- An old water stain: a broad faint yellow bloom, its tide line a shade darker in places
local function theatrePlaster2()
  local lv = plasterLevels(131)
  reseed(133)
  local warp = periodicNoise(4, 4, 4, 4)
  local stained = grid(16, 16, 0)
  for y = 0, 15 do
    for x = 0, 15 do
      local dx, dy = (x + 0.5 - 8.5) / 6.2, (y + 0.5 - 7.5) / 6.6
      local d = math.sqrt(dx * dx + dy * dy) + (warp(x, y) - 0.5) * 0.7
      if d < 0.8 then stained[y][x] = 1 elseif d < 0.93 and rand() < 0.5 then stained[y][x] = 2 end
    end
  end
  local img = newImage(16, 16)
  for y = 0, 15 do
    for x = 0, 15 do
      local i = lv[y][x]
      if stained[y][x] == 1 then put(img, x, y, STAIN[clamp(i + 1, 1, 9)])
      elseif stained[y][x] == 2 then put(img, x, y, STAIN[clamp(i, 1, 9)])
      else put(img, x, y, P[i]) end
    end
  end
  return img
end

-- Gilt moulding pixels: lit on its upper and left faces, darker on its lower and right ones
local function giltAt(lv, x, y, i) lv[y][x] = -i end

-- Draws mixed plaster (positive levels into P) and gilt (negative levels into G) layers
local function paintMixed(lv)
  local img = newImage(16, 16)
  for y = 0, 15 do
    for x = 0, 15 do
      local i = lv[y][x]
      if i < 0 then put(img, x, y, G[clamp(-i, 1, #G)]) else put(img, x, y, P[clamp(i, 1, #P)]) end
    end
  end
  return img
end

-- A box front's panel: a two pixel stile all round, a thin gilt frame, and a sunk field whose top and left lips are in
-- shadow and whose lower and right lips catch the light
local function plasterPanel()
  local lv = plasterLevels(141)
  reseed(143)
  for y = 2, 13 do
    for x = 2, 13 do
      if x == 2 or x == 13 or y == 2 or y == 13 then
        local i = (y == 2 or x == 2) and 7 or 4
        if (x == 2 and y == 13) or (x == 13 and y == 2) then i = 5 end
        giltAt(lv, x, y, jit(i, 3, 8, 0.12))
      elseif y == 3 or x == 3 then
        lv[y][x] = clamp(lv[y][x] - 2, 3, 8)
      elseif y == 12 or x == 12 then
        lv[y][x] = clamp(lv[y][x] + 1, 4, 8)
      else
        lv[y][x] = clamp(lv[y][x] - 1, 4, 7)
      end
    end
  end
  -- The stile's shadow under the frame's foot
  for x = 3, 13 do lv[14][x] = clamp(lv[14][x] - 1, 4, 8) end
  return paintMixed(lv)
end

-- A cornice band: a gilt fillet, egg-and-dart on an eight pixel repeat, a bead, then a dentil course of plaster over
-- its shadow and plain plaster to the foot. Every row repeats on 16, so the band runs on round a room.
local EGG = {
  -- 0-7 across one repeat; L light, l light-mid, M mid, D dark, S shadow
  "lMDMMMDM",
  "LSMLlMDS",
  "lSMLMMDS",
  "MSDlMDDS",
  "DSSDMDSS",
  "SSSSDSSS",
}
local EGG_LEVEL = { L = 8, l = 7, M = 6, D = 4, S = 3 }

local function giltCornice()
  local lv = plasterLevels(151)
  reseed(153)
  for x = 0, 15 do
    giltAt(lv, x, 0, jit(7, 6, 8, 0.15))
    giltAt(lv, x, 1, 3)
    for r = 1, #EGG do
      local ch = EGG[r]:sub(x % 8 + 1, x % 8 + 1)
      local i = EGG_LEVEL[ch]
      if i > 4 then i = jit(i, 5, 9, 0.12) end
      giltAt(lv, x, r + 1, i)
    end
    -- Bead: round beads two pixels long, lit on their left
    giltAt(lv, x, 8, (x % 2 == 0) and 7 or 4)
    giltAt(lv, x, 9, 2)
    -- Dentils three wide with a one pixel gap in shadow
    local d = x % 4
    for y = 10, 12 do
      if d == 3 then lv[y][x] = 3
      elseif y == 10 then lv[y][x] = clamp(lv[y][x] + 1, 6, 8)
      elseif d == 2 then lv[y][x] = clamp(lv[y][x] - 1, 4, 6)
      end
    end
    lv[13][x] = d == 3 and 2 or 3
    lv[14][x] = clamp(lv[14][x] - 1, 4, 7)
  end
  return paintMixed(lv)
end

-- A pilaster's shaft: a lit arris, three flutes four wide parted by gilt fillets, a shaded arris. Tiles upward.
local FLUTE = { [0] = -3, -1, 0, 1 }
local function plasterPilaster()
  reseed(161)
  local n = periodicNoise(4, 8, 4, 2)
  local lv = grid(16, 16, 6)
  for y = 0, 15 do
    for x = 0, 15 do
      local base = 6 + round((n(x, y) - 0.5) * 2)
      if x == 0 then lv[y][x] = jit(8, 7, 8, 0.15)
      elseif x == 15 then lv[y][x] = jit(4, 4, 5, 0.15)
      elseif x == 5 or x == 10 then giltAt(lv, x, y, jit(x == 5 and 6 or 5, 4, 8, 0.2))
      else
        local c = (x - 1) % 5
        lv[y][x] = jit(clamp(base + FLUTE[c], 3, 8), 3, 8, 0.12)
      end
    end
  end
  return paintMixed(lv)
end

-- The pilaster's end: plain cream with a gilt ring, lit on its upper left
local function plasterPilasterTop()
  local lv = plasterLevels(171)
  for y = 0, 15 do
    for x = 0, 15 do
      local dx, dy = x - 7.5, y - 7.5
      local r = math.sqrt(dx * dx + dy * dy)
      if r > 5.0 and r < 6.1 then
        local lit = -(dx + dy) / math.max(r, 0.01)
        giltAt(lv, x, y, clamp(round(5 + lit * 2), 3, 8))
      elseif r >= 6.1 and r < 6.9 then
        lv[y][x] = clamp(lv[y][x] - ((dx + dy) > 0 and 2 or 0), 3, 8)
      end
    end
  end
  return paintMixed(lv)
end

----------------------------------------------------------------------------------------------------------------------
-- The painted ceiling: a 128 square fresco that repeats across a ceiling

local SKY = ramp({ "#341A1E", "#46242A", "#5A2E32", "#6E3A3C", "#844844", "#9A584C", "#AE6A54", "#C0805E", "#CE9668", "#DAAE78", "#E4C48E", "#EED8A8" })
local CLOUD = ramp({ "#3C2A30", "#523840", "#6A4A50", "#825E60", "#9A7470", "#B08A80", "#C4A290", "#D4B8A2", "#E2CCB4", "#ECDDC6" })
local FLESH = ramp({ "#8A6458", "#A07868", "#B48C78", "#C4A088", "#D2B498" })
local DRAPE_BLUE = ramp({ "#46465C", "#585A70", "#6C6E84", "#828296", "#9896A6" })
local DRAPE_RED = ramp({ "#663234", "#7A4040", "#8E524C", "#A2665C", "#B47C6C" })
local DRAPE_OCHRE = ramp({ "#765C3E", "#8A704C", "#9E845C", "#B0986E", "#C0AA82" })
local WING = ramp({ "#B09884", "#C4AC96", "#D6C0A8", "#E4D2BA", "#EEE0CA" })
local CRACK = hex("#4A2826")

local BAYER = { [0] = { 0, 8, 2, 10 }, { 12, 4, 14, 6 }, { 3, 11, 1, 9 }, { 15, 7, 13, 5 } }
local function dither(x, y) return (BAYER[y % 4][x % 4 + 1] + 0.5) / 16 - 0.5 end

local function fbm(size, octaves)
  local layers = {}
  local cell = size / 4
  for o = 1, octaves do
    local n = size / cell
    layers[o] = { periodicNoise(cell, cell, n, n), 0.5 ^ (o - 1) }
    cell = cell / 2
  end
  return function(x, y)
    local v, total = 0, 0
    for _, l in ipairs(layers) do
      v = v + l[1](x, y) * l[2]
      total = total + l[2]
    end
    return v / total
  end
end

-- Figures among the clouds, as tapered capsules around an origin: { part, x1, y1, x2, y2, r1, r2 }
-- part f is skin, w wings, b, r and o are blue, red and ochre drapery
local FIGURE_SCALE = 1.8
local FIGURES = {
  -- A reclining figure on a cloud bank, her blue mantle under her and trailing off to the left
  { 40, 78, {
    { "b", -16, 8, -4, 5, 0.5, 1.8 }, { "b", -4, 5, 6, 4, 1.8, 2.2 },
    { "f", 0, 2, 8, 1, 1.5, 1.7 }, { "f", 10, -1, 10, -1, 1.5, 1.5 },
    { "f", 7, 1, 4, -5, 0.6, 0.5 }, { "f", 0, 3, -7, 5, 1.0, 0.6 },
  } },
  -- A winged figure rising toward the glow, a red veil streaming behind
  { 86, 44, {
    { "w", 0, 1, 7, -5, 1.4, 0.4 }, { "w", 0, 1, 8, -1, 1.2, 0.3 },
    { "r", 1, 4, 6, 9, 0.8, 1.5 }, { "r", 6, 9, 12, 8, 1.5, 0.4 }, { "r", 1, 4, -5, 10, 0.8, 0.3 },
    { "f", 0, 0, 1, 7, 1.4, 1.1 }, { "f", -1, -3, -1, -3, 1.3, 1.3 },
    { "f", 0, 1, -4, -5, 0.6, 0.5 }, { "f", 1, 7, 3, 13, 0.9, 0.5 },
  } },
  -- A small putto with an ochre sash
  { 100, 98, {
    { "w", 0, 0, -3, -3, 1.0, 0.3 },
    { "f", 0, 0, 1, 3, 1.3, 1.1 }, { "f", 0, -2.5, 0, -2.5, 1.2, 1.2 },
    { "f", 1, 3, 3, 5, 0.6, 0.5 }, { "f", 0, 1, 3, -1, 0.5, 0.4 },
    { "o", -2, 2, 4, 1, 0.4, 0.6 }, { "o", 4, 1, 8, 3, 0.6, 0.3 },
  } },
  -- A loose swirl of ochre drapery near the corner, no one in it
  { 14, 20, {
    { "o", -6, 0, 3, -2, 0.4, 1.4 }, { "o", 3, -2, 8, 2, 1.4, 0.8 }, { "o", 8, 2, 7, 7, 0.8, 0.3 },
  } },
}

local function paintedCeiling()
  local W = 128
  reseed(2001)
  local skyN = fbm(W, 5)
  reseed(2002)
  local cloudN = fbm(W, 5)
  reseed(2003)
  local soot = fbm(W, 4)
  local img = newImage(W, W)

  local function glow(x, y)
    local dx, dy = wrapDelta(x, 64, W), wrapDelta(y, 64, W)
    return clamp(1 - math.sqrt(dx * dx + dy * dy) / 80, 0, 1)
  end
  local function cloudAt(x, y)
    return cloudN(x % W, y % W) + glow(x % W, y % W) * 0.12
  end

  local CLOUD_EDGE = 0.53
  local kind = grid(W, W, 0)
  for y = 0, W - 1 do
    for x = 0, W - 1 do
      local g = glow(x, y)
      local age = (soot(x, y) - 0.5) * 0.5
      local c = cloudAt(x, y)
      if c > CLOUD_EDGE then
        -- Toward the glow the billows are lit, away from it they turn to shadowed mauve
        local dx, dy = wrapDelta(64, x, W), wrapDelta(64, y, W)
        local len = math.max(math.sqrt(dx * dx + dy * dy), 1)
        local ux, uy = dx / len, dy / len
        local lit = (c - cloudAt(x + ux * 3, y + uy * 3)) * 6
        local inside = clamp((c - CLOUD_EDGE) * 5, 0, 1)
        local v = 0.25 + g * 0.45 + lit * 0.5 + inside * 0.15 + age * 0.6
        put(img, x, y, CLOUD[clamp(round(1 + v * 9 + dither(x, y) * 0.9), 1, #CLOUD)])
        kind[y][x] = 1
      else
        local v = 0.12 + g ^ 1.4 * 0.75 + (skyN(x, y) - 0.5) * 0.3 + age * 0.55
        put(img, x, y, SKY[clamp(round(1 + v * 11 + dither(x, y) * 0.9), 1, #SKY)])
      end
    end
  end

  local parts = { f = FLESH, b = DRAPE_BLUE, r = DRAPE_RED, o = DRAPE_OCHRE, w = WING }
  for _, fig in ipairs(FIGURES) do
    local ox, oy = fig[1], fig[2]
    for y = -44, 44 do
      for x = -44, 44 do
        local hit, light
        for _, s in ipairs(fig[3]) do
          local k = FIGURE_SCALE
          local d, t = segDist(x + 0.5, y + 0.5, s[2] * k, s[3] * k, s[4] * k, s[5] * k)
          local r = (s[6] + (s[7] - s[6]) * t) * k
          if d <= r then
            hit = s[1]
            -- Lit on the side facing the glow, a fold's shade away from it
            local cx = (s[2] + (s[4] - s[2]) * t) * k
            local cy = (s[3] + (s[5] - s[3]) * t) * k
            local gx, gy = wrapDelta(64, ox + cx, W), wrapDelta(64, oy + cy, W)
            local gl = math.max(math.sqrt(gx * gx + gy * gy), 1)
            local nx, ny = (x + 0.5 - cx) / math.max(r, 0.5), (y + 0.5 - cy) / math.max(r, 0.5)
            light = (nx * gx + ny * gy) / gl
          end
        end
        if hit then
          local px, py = (ox + x) % W, (oy + y) % W
          local age = (soot(px, py) - 0.5) * 0.4
          local i = clamp(round(3 + light * 1.4 + age * 3 + dither(px, py) * 0.9), 1, 5)
          put(img, px, py, parts[hit][i])
        end
      end
    end
  end

  -- Old cracks across the plaster
  reseed(2011)
  for _, c in ipairs({ { 20, 104, 30, 1, -1 }, { 70, 10, 24, 1, 1 }, { 112, 64, 26, -1, 1 } }) do
    local x, y = c[1], c[2]
    for _ = 1, c[3] do
      put(img, x, y, CRACK)
      if rand() < 0.55 then x = x + c[4] end
      if c[5] ~= 0 and rand() < 0.55 then y = y + c[5] elseif c[5] == 0 and rand() < 0.3 then y = y + (rand() < 0.5 and 1 or -1) end
    end
  end
  return img
end

----------------------------------------------------------------------------------------------------------------------
-- Velvet

local function velvetField(s)
  reseed(s)
  local sheen = periodicNoise(8, 8, 2, 2)
  local crush = periodicNoise(4, 4, 4, 4)
  local f = grid(16, 16, 0.5)
  for y = 0, 15 do
    for x = 0, 15 do
      f[y][x] = sheen(x, y) * 0.65 + crush(x, y) * 0.35
    end
  end
  return f
end

local VELVET_EDGE = velvetField(301)

local function velvetLevels(s)
  local own = velvetField(s)
  local lv = grid(16, 16, 5)
  for y = 0, 15 do
    for x = 0, 15 do
      local w = inner(x, y, 3)
      local v = VELVET_EDGE[y][x] * (1 - w) + own[y][x] * w
      lv[y][x] = clamp(round(3.7 + v * 2.6), 4, 7)
    end
  end
  reseed(s + 3)
  for y = 0, 15 do
    for x = 0, 15 do
      local r = rand()
      if r < 0.08 then lv[y][x] = lv[y][x] - 1 elseif r < 0.15 then lv[y][x] = lv[y][x] + 1 end
      -- The odd glint of pile catching light, only where the sheen is already high
      if lv[y][x] >= 7 and rand() < 0.25 then lv[y][x] = 8 end
      lv[y][x] = clamp(lv[y][x], 2, 8)
    end
  end
  return lv
end

local function crimsonVelvet() return paint(velvetLevels(311), V) end

-- A patch rubbed thin by years of elbows: faded and browner, a few bald threads
local function crimsonVelvet1()
  local lv = velvetLevels(321)
  reseed(323)
  local warp = periodicNoise(4, 4, 4, 4)
  local img = newImage(16, 16)
  for y = 0, 15 do
    for x = 0, 15 do
      local dx, dy = (x + 0.5 - 8.5) / 6.4, (y + 0.5 - 8) / 5.6
      local d = math.sqrt(dx * dx + dy * dy) + (warp(x, y) - 0.5) * 0.7
      if d < 0.6 then
        local i = clamp(lv[y][x] - 1 + (rand() < 0.08 and 1 or 0), 1, 7)
        put(img, x, y, (rand() < 0.55) and VW[i] or V[lv[y][x]])
      elseif d < 0.95 then
        put(img, x, y, (rand() < 0.2) and VW[clamp(lv[y][x] - 1, 1, 7)] or V[lv[y][x]])
      else
        put(img, x, y, V[lv[y][x]])
      end
    end
  end
  return img
end

----------------------------------------------------------------------------------------------------------------------
-- Stage boards: four boards of three pixels over a one pixel gap, running along x. Each row's grain and tone at the
-- block's sides are the same in every variant, so boards run on from block to block; joints, the tone of a board set
-- between two joints, nails, scuffs and chalk differ.

local ROW_EDGE = {}
reseed(401)
for r = 0, 3 do
  ROW_EDGE[r] = { tone = ({ -1, 0, 0, 1 })[r + 1], grain = periodicNoise(4, 1, 4, 3), streak = periodicNoise(2, 1, 8, 3) }
end

local function boardLevels(joints, s)
  reseed(s)
  local lv = grid(16, 16, 5)
  for r = 0, 3 do
    local js = joints[r + 1]
    local edge = ROW_EDGE[r]
    -- Segments: those touching a side keep the row's edge grain and tone
    local seg = {}
    for x = 0, 15 do
      local k = 0
      for _, j in ipairs(js) do if x >= j then k = k + 1 end end
      seg[x] = k
    end
    local ownTone, ownShift = {}, {}
    for k = 0, #js do
      ownTone[k] = ({ -1, 0, 1, 1, -1 })[math.floor(rand() * 5) + 1]
      ownShift[k] = math.floor(rand() * 8) + 3
    end
    for dy = 0, 3 do
      local y = r * 4 + dy
      for x = 0, 15 do
        local k = seg[x]
        local interior = k > 0 and k < #js
        local tone = interior and ownTone[k] or edge.tone
        local gx = interior and (x + ownShift[k]) or x
        if dy == 3 then
          lv[y][x] = 1 + (((x * 7 + r * 3) % 5 == 0) and 1 or 0)
        else
          local v = edge.grain(gx, dy) * 0.6 + edge.streak(gx, dy) * 0.4
          local i = 5 + tone + round((v - 0.5) * 3)
          if dy == 0 then i = i + 1 elseif dy == 2 then i = i - 1 end
          lv[y][x] = clamp(i, 3, 8)
        end
      end
      for _, j in ipairs(js) do
        if dy < 3 then
          lv[y][j] = 2
          lv[y][(j + 1) % 16] = clamp(lv[y][(j + 1) % 16] + (dy == 0 and 1 or 0), 3, 8)
        end
      end
    end
    -- A nail beside each joint, on alternate sides from row to row
    for _, j in ipairs(js) do
      lv[r * 4 + 1][(j + ((r % 2 == 0) and -1 or 2)) % 16] = -1
    end
  end
  -- Dark grain dashes, kept off the sides
  for _ = 1, 6 do
    local y = math.floor(rand() * 4) * 4 + math.floor(rand() * 3)
    local x0 = 2 + math.floor(rand() * 9)
    for k = 0, 1 + math.floor(rand() * 4) do
      if x0 + k <= 13 and lv[y][x0 + k] > 2 then lv[y][x0 + k] = clamp(lv[y][x0 + k] - 1, 3, 8) end
    end
  end
  -- Speckle a shade up or down, from a seed shared by every variant so the sides match
  reseed(499)
  for y = 0, 15 do
    for x = 0, 15 do
      local r = rand()
      if lv[y][x] > 2 then
        if r < 0.1 then lv[y][x] = lv[y][x] - 1 elseif r < 0.18 then lv[y][x] = lv[y][x] + 1 end
      end
    end
  end
  return lv
end

-- Scuffs dragged along the boards by sets and feet: short pale dashes inside the block
local function scuff(lv, x, y, len)
  for i = 0, len - 1 do
    if lv[y][x + i] > 2 then lv[y][x + i] = clamp(lv[y][x + i] + 2, 3, 9) end
  end
end

local function paintBoards(lv, extra)
  local img = newImage(16, 16)
  for y = 0, 15 do
    for x = 0, 15 do
      local i = lv[y][x]
      if i == -1 then put(img, x, y, NAIL) else put(img, x, y, B[clamp(i, 1, #B)]) end
    end
  end
  if extra then extra(img) end
  return img
end

local BOARD_JOINTS = { { 5 }, { 12 }, { 3, 9 }, { 7 } }
local function stageBoards()
  local lv = boardLevels(BOARD_JOINTS, 411)
  scuff(lv, 8, 5, 3)
  return paintBoards(lv)
end
local function stageBoards1()
  local lv = boardLevels({ { 10 }, { 3, 11 }, { 13 }, { 4 } }, 421)
  scuff(lv, 5, 13, 4)
  scuff(lv, 12, 1, 2)
  return paintBoards(lv)
end
-- The rare one: a chalk cross left by a stage manager, half rubbed out
local function stageBoards2()
  local lv = boardLevels({ { 2, 8 }, { 6 }, { 12 }, { 9, 12 } }, 431)
  return paintBoards(lv, function(img)
    for _, p in ipairs({ { 9, 8, 2 }, { 11, 8, 3 }, { 10, 9, 3 }, { 9, 10, 1 }, { 11, 10, 2 }, { 12, 10, 1 } }) do
      put(img, p[1], p[2], CHALK[p[3]])
    end
  end)
end

-- A trap in the stage: the main boards, with a seam a shade darker than a joint's lit lip around all four sides
local function stageTrap()
  local lv = boardLevels(BOARD_JOINTS, 411)
  scuff(lv, 8, 5, 3)
  for i = 0, 15 do
    if lv[0][i] > 2 then lv[0][i] = clamp(lv[0][i] - 2, 3, 8) end
    for _, x in ipairs({ 0, 15 }) do
      if lv[i][x] > 2 then lv[i][x] = clamp(lv[i][x] - 2, 2, 6) end
    end
  end
  return paintBoards(lv)
end

-- A lift platform: boards held at each corner by a small iron bracket, and a faint painted line two pixels in
local function stageLift()
  local lv = boardLevels({ { 6 }, { 11 }, { 4, 10 }, { 8 } }, 441)
  return paintBoards(lv, function(img)
    reseed(443)
    for i = 2, 13 do
      for _, p in ipairs({ { i, 2 }, { i, 13 }, { 2, i }, { 13, i } }) do
        if rand() < 0.75 then
          local gap = (p[2] % 4 == 3)
          put(img, p[1], p[2], PAINT_LINE[gap and 1 or (rand() < 0.6 and 2 or 3)])
        end
      end
    end
    for _, c in ipairs({ { 0, 0, 1, 1 }, { 15, 0, -1, 1 }, { 0, 15, 1, -1 }, { 15, 15, -1, -1 } }) do
      local x, y, sx, sy = c[1], c[2], c[3], c[4]
      for k = 0, 3 do
        put(img, x + sx * k, y, IR[k == 0 and 3 or 2])
        put(img, x, y + sy * k, IR[k == 0 and 3 or 2])
      end
      put(img, x + sx, y + sy, IR[3])
      -- A rivet catching light
      put(img, x + sx * 2, y, IR[6])
      put(img, x, y + sy * 2, IR[5])
    end
  end)
end

----------------------------------------------------------------------------------------------------------------------
-- Fly tower timber

-- Pale pine boards four wide, staggered, a knot, rope-polished streaks and dust settled along the gaps
local function flyTimber()
  reseed(501)
  local lv = grid(16, 16, 6)
  local joints = { { 9 }, { 3 }, { 13 }, { 6 } }
  local dusty = {}
  for r = 0, 3 do
    local grain = periodicNoise(4, 1, 4, 3)
    local fine = periodicNoise(2, 1, 8, 3)
    local tone = ({ 0, -1, 1, 0 })[r + 1]
    for dy = 0, 3 do
      local y = r * 4 + dy
      for x = 0, 15 do
        if dy == 3 then
          lv[y][x] = 4 - (rand() < 0.25 and 1 or 0)
          if rand() < 0.15 then dusty[#dusty + 1] = { x, y - 1 } end
        else
          local v = grain(x, dy) * 0.6 + fine(x, dy) * 0.4
          local i = 6 + tone + round((v - 0.5) * 3.2)
          if dy == 0 then i = i + 1 end
          lv[y][x] = jit(clamp(i, 4, 8), 3, 9, 0.12)
        end
      end
      for _, j in ipairs(joints[r + 1]) do
        if dy < 3 then lv[y][j] = 4; lv[y][j + 1] = clamp(lv[y][j + 1] + 1, 4, 9) end
      end
    end
    -- Long grain lines along the board, a shade down
    for _ = 1, 2 do
      local y = r * 4 + math.floor(rand() * 3)
      local x0 = math.floor(rand() * 16)
      for k = 0, 3 + math.floor(rand() * 6) do
        local x = (x0 + k) % 16
        if lv[y][x] > 4 then lv[y][x] = lv[y][x] - 1 end
      end
    end
  end
  -- Rope polish: a smooth pale streak where a line ran over the boards
  for x = 10, 13 do lv[5][x] = clamp(lv[5][x] + 1, 6, 9) end
  local img = paint(lv, FT)
  for _, d in ipairs(dusty) do put(img, d[1], d[2], DUST[1]) end
  for _, d in ipairs({ { 2, 1 }, { 12, 10 }, { 7, 13 } }) do put(img, d[1], d[2], DUST[2]) end
  return img
end

-- A beam's side: grain running up it in broken streaks
local function flyTimberBeam()
  reseed(511)
  local col = periodicNoise(2, 8, 8, 2)
  local tone = periodicNoise(8, 16, 2, 1)
  local lv = grid(16, 16, 6)
  for y = 0, 15 do
    for x = 0, 15 do
      local v = col(x, y) * 0.6 + tone(x, y) * 0.4
      lv[y][x] = jit(clamp(round(6 + (v - 0.5) * 4), 4, 8), 3, 9, 0.14)
    end
  end
  -- Grain streaks, broken now and then
  for _, x in ipairs({ 2, 5, 8, 13 }) do
    for y = 0, 15 do if rand() < 0.8 then lv[y][x] = clamp(lv[y][x] - 1, 3, 8) end end
  end
  for _, x in ipairs({ 6, 11 }) do
    for y = 0, 15 do if rand() < 0.7 then lv[y][x] = clamp(lv[y][x] + 1, 3, 9) end end
  end
  return paint(lv, FT)
end

-- The beam's sawn end: rings around a darker pith and a check from the heart to the edge
local function flyTimberBeamTop()
  reseed(521)
  local warp = periodicNoise(4, 4, 4, 4)
  local lv = grid(16, 16, 6)
  for y = 0, 15 do
    for x = 0, 15 do
      local dx, dy = x + 0.5 - 7.2, y + 0.5 - 8.4
      local r = math.sqrt(dx * dx + dy * dy) + (warp(x, y) - 0.5) * 1.2
      local ring = math.floor(r / 1.6)
      local i = (ring % 2 == 0) and 7 or 4
      if r < 1.2 then i = 3 end
      lv[y][x] = jit(i, 3, 8, 0.12)
      if x == 0 or y == 0 then lv[y][x] = clamp(lv[y][x] + 1, 4, 8) end
      if x == 15 or y == 15 then lv[y][x] = clamp(lv[y][x] - 1, 3, 8) end
    end
  end
  for _, p in ipairs({ { 8, 8 }, { 9, 7 }, { 10, 7 }, { 11, 6 }, { 12, 5 }, { 13, 5 }, { 14, 4 } }) do lv[p[2]][p[1]] = 2 end
  return paint(lv, FT)
end

----------------------------------------------------------------------------------------------------------------------
-- Marble

-- One vein: the zero line of a warped wave, periodic on 16 for whole number a and b. Returns about how many pixels
-- (x, y) lies from the vein's line, and how strongly the vein shows there: veins thin out and come back along their length.
local function veinField(a, b, s, amount, cell)
  reseed(s)
  local warp = periodicNoise(cell, cell, 16 / cell, 16 / cell)
  local warp2 = periodicNoise(cell / 2, cell / 2, 32 / cell, 32 / cell)
  local show = periodicNoise(8, 8, 2, 2)
  local phase = rand() * math.pi
  local function t(x, y)
    return math.pi * (a * x + b * y) / 16 + phase + (warp(x, y) - 0.5) * amount + (warp2(x, y) - 0.5) * amount * 0.4
  end
  return function(x, y)
    local c = t(x + 0.5, y + 0.5)
    local gx = t(x + 1, y + 0.5) - t(x, y + 0.5)
    local gy = t(x + 0.5, y + 1) - t(x + 0.5, y)
    local g = math.max(math.sqrt(gx * gx + gy * gy), 0.05)
    return math.abs(math.sin(c)) / g, show(x, y)
  end
end

-- Carrara: veins are the zero lines of a diagonal wave bent by a smooth tiling field, and they show where a second
-- field says so. Each variant's fields are the shared ones at its sides and its own inside, blended smoothly, so a vein
-- reaching a side always runs on into the next block, whichever variant lies there, and the interior differs.
local function marbleField(s)
  reseed(s)
  local a = periodicNoise(8, 8, 2, 2)
  local b = periodicNoise(4, 4, 4, 4)
  local f = grid(16, 16, 0.5)
  for y = 0, 15 do
    for x = 0, 15 do f[y][x] = a(x, y) * 0.7 + b(x, y) * 0.3 end
  end
  return f
end

local MARBLE_BAND = 2.5
local MARBLE_BEND = marbleField(601)
local MARBLE_SHOW = marbleField(603)
reseed(602)
local MARBLE_CLOUD = blockNoise(0.7)

-- bend: how far the field bends the veins. A faint vein network runs on across every side; strong, when given, is
-- the core level of a darker vein of the variant's own that thins out before the sides.
local function marble(s, bend, strong)
  local ownBend = marbleField(s)
  local ownShow = marbleField(s + 1)
  reseed(s + 2)
  local cloud = blockNoise(0.6)
  local function at(fld, edge, x, y)
    local w = inner(x % 16, y % 16, MARBLE_BAND)
    return edge[y % 16][x % 16] * (1 - w) + fld[y % 16][x % 16] * w
  end
  -- The wave's phase. Whole steps of x + y keep it periodic on 16 up to its sign, and veins only use its size.
  local function phase(x, y) return math.pi * (x + y) / 16 + (at(ownBend, MARBLE_BEND, x, y) - 0.5) * bend end
  local lv = grid(16, 16, 8)
  for y = 0, 15 do
    for x = 0, 15 do
      local w = inner(x, y, MARBLE_BAND)
      local i = clamp(round(8 + ((MARBLE_CLOUD(x, y) * (1 - w) + cloud(x, y) * w) - 0.5) * 2.4), 7, 9)
      local t = phase(x, y)
      local gx = (phase(x + 1, y) - phase(x - 1, y)) / 2
      local gy = (phase(x, y + 1) - phase(x, y - 1)) / 2
      local d = math.abs(math.sin(t)) / math.max(math.sqrt(gx * gx + gy * gy), 0.05)
      local show = at(ownShow, MARBLE_SHOW, x, y)
      if show > 0.5 and d < 0.45 then i = math.min(i, show > 0.62 and 6 or 7) end
      if strong then
        local own = (math.pi * (x - y) / 16 + (ownBend[y][x] - 0.5) * bend)
        local ogx = math.pi / 16 + (ownBend[y][(x + 1) % 16] - ownBend[y][(x + 15) % 16]) / 2 * bend
        local ogy = -math.pi / 16 + (ownBend[(y + 1) % 16][x] - ownBend[(y + 15) % 16][x]) / 2 * bend
        local od = math.abs(math.sin(own)) / math.max(math.sqrt(ogx * ogx + ogy * ogy), 0.05)
        local k = inner(x, y, 3.5) * smooth((ownShow[y][x] - 0.2) * 3)
        if od < 0.5 * k then i = math.min(i, strong)
        elseif od < 1.1 * k then i = math.min(i, strong + 2) end
      end
      lv[y][x] = i
    end
  end
  for y = 0, 15 do
    for x = 0, 15 do
      local r = rand()
      if lv[y][x] >= 7 then
        if r < 0.07 then lv[y][x] = lv[y][x] - 1 elseif r < 0.13 then lv[y][x] = lv[y][x] + 1 end
      end
      lv[y][x] = clamp(lv[y][x], 2, 9)
    end
  end
  return paint(lv, M)
end

local function theatreMarble() return marble(611, 4, nil) end
local function theatreMarble1() return marble(621, 5, 5) end
local function theatreMarble2() return marble(631, 4.5, 4) end

-- Rosso: dark red mottled with black, a thin pale vein now and then
local function marbleInlay()
  reseed(701)
  local n = blockNoise(0.5)
  local blot = periodicNoise(4, 4, 4, 4)
  local vein = veinField(1, 2, 703, 2.6, 8)
  local lv = grid(16, 16, 5)
  for y = 0, 15 do
    for x = 0, 15 do
      local i = round(5 + (n(x, y) - 0.5) * 5)
      if blot(x, y) > 0.72 then i = i - 3 end
      lv[y][x] = jit(clamp(i, 1, 9), 1, 9, 0.14)
    end
  end
  local img = paint(lv, R)
  for y = 0, 15 do
    for x = 0, 15 do
      local d, showing = vein(x, y)
      if showing > 0.5 then
        if d < 0.45 then put(img, x, y, showing > 0.62 and R_VEIN[1] or R[8]) end
      end
    end
  end
  return img
end

----------------------------------------------------------------------------------------------------------------------
-- Prop materials

-- A material from tiling noise: base level, spread, and grain stretched along x (sx) and y (sy)
local function material(pal, s, base, spread, sx, sy, p)
  reseed(s)
  local a = periodicNoise(sx, sy, 16 / sx, 16 / sy)
  local b = periodicNoise(math.max(sx / 2, 1), math.max(sy / 2, 1), 16 / math.max(sx / 2, 1), 16 / math.max(sy / 2, 1))
  local lv = grid(16, 16, base)
  for y = 0, 15 do
    for x = 0, 15 do
      local v = a(x, y) * 0.6 + b(x, y) * 0.4
      lv[y][x] = jit(clamp(round(base + (v - 0.5) * spread), 1, #pal), 1, #pal, p or 0.15)
    end
  end
  return lv
end

local VELVET_PROP = V
local WOOD = ramp({ "#1E0E0A", "#2A140E", "#361A12", "#422016", "#4E281A", "#5C3020", "#6A3A26", "#7A462E" })
local WOOD_DARK = ramp({ "#0C0909", "#120E0D", "#191311", "#201816", "#281E1B", "#302520", "#3A2D27" })
local BRASS = ramp({ "#3A2A12", "#55401C", "#705626", "#8C6E32", "#A8883E", "#C2A050", "#D8BA6C", "#EAD498" })
local PIPE = ramp({ "#4E4E52", "#626266", "#78787A", "#8C8C8C", "#A09E9A", "#B4B2AC", "#C6C4BC", "#D8D6CE" })
local IVORY = ramp({ "#8E8676", "#A89F8A", "#C2B9A0", "#D6CEB4", "#E6DFC8", "#F0EBD8" })
local EBONY = ramp({ "#0C0A0A", "#16120F", "#221C18", "#3A322C" })
local PAPER = ramp({ "#8C7E62", "#A49678", "#B8AA8A", "#C8BB9A", "#D6CAAA", "#E2D8BA" })
local MIRROR = ramp({ "#2E3234", "#454A4C", "#5E6466", "#7A8082", "#969C9C", "#B2B6B4", "#CCD0CC", "#E4E6E0" })
local COSTUME_RED = ramp({ "#2C0A0C", "#440F12", "#5E1618", "#781E1E", "#902A26", "#A83A30", "#C04E3C" })
local COSTUME_BLUE = ramp({ "#0E1430", "#152044", "#1E2C5A", "#283A70", "#344A86", "#465E9C", "#5C74B0" })
local COSTUME_GOLD = ramp({ "#3E2C0E", "#5A4216", "#76581E", "#927028", "#AC8834", "#C4A044", "#DABA60" })
local CANVAS = ramp({ "#7E7258", "#928670", "#A49880", "#B4A88E", "#C2B69C", "#CEC4AA" })
local LAMP = ramp({ "#C8823A", "#DC9C4A", "#EAB45E", "#F4CA78", "#FADE9A", "#FEEEC2", "#FFF8E4" })
local WAX = ramp({ "#9A8C70", "#B0A286", "#C4B79A", "#D4C9AC", "#E2D8BE", "#EEE6D0" })
local ROPE = ramp({ "#4A3A24", "#5E4A2E", "#74603C", "#8A744A", "#9E885A", "#B29C6C" })
local SANDBAG = ramp({ "#3E3222", "#52432E", "#66563A", "#786848", "#8A7A56", "#9C8C66" })
local LEATHER = ramp({ "#1E0E0A", "#2A1510", "#381C14", "#46241A", "#542C20", "#623628" })
local BOTTLE = ramp({ "#081208", "#0E1C0E", "#142814", "#1C361A", "#264622", "#38602E", "#6C9A58" })
local CLOTH = ramp({ "#121114", "#18171B", "#1E1D22", "#25242A", "#2D2B32" })
local CRYSTAL = ramp({ "#8A8CA4", "#A4A6BC", "#BEC0D2", "#D4D6E2", "#E6E8F0", "#F6F8FC" })
local LENS = ramp({ "#D89648", "#E6AE5C", "#F0C478", "#F8D896", "#FCE8B8", "#FFF4DA", "#FFFCF2" })
local IRON_DARK = ramp({ "#141416", "#1A1A1D", "#212125", "#28282D", "#303036", "#3A3A41" })
local RUST = ramp({ "#3E2016", "#5A2E1C" })

local function velvetProp() return paint(velvetLevels(331), VELVET_PROP) end

local function giltProp()
  local lv = material(G, 801, 5, 3, 8, 8, 0.12)
  reseed(803)
  for y = 0, 15 do
    for x = 0, 15 do
      -- Burnished high points, and leaf worn through to the bole beneath here and there
      if lv[y][x] >= 7 and rand() < 0.2 then lv[y][x] = 8 end
      if rand() < 0.025 then lv[y][x] = 3 end
    end
  end
  return paint(lv, G)
end

local function woodProp(pal, s, base)
  local lv = material(pal, s, base, 3, 8, 1, 0.12)
  reseed(s + 1)
  for y = 0, 15 do
    -- Grain lines along x, broken here and there
    if y % 3 == 1 then
      for x = 0, 15 do if rand() < 0.7 then lv[y][x] = clamp(lv[y][x] - 1, 1, #pal) end end
    end
  end
  return paint(lv, pal)
end

local function brassProp()
  local lv = material(BRASS, 811, 5, 3, 1, 8, 0.15)
  reseed(813)
  for x = 0, 15 do
    if x % 5 == 2 then for y = 0, 15 do if rand() < 0.75 then lv[y][x] = clamp(lv[y][x] + 1, 1, 8) end end end
  end
  for _ = 1, 4 do lv[math.floor(rand() * 16)][math.floor(rand() * 16)] = 2 end
  return paint(lv, BRASS)
end

-- Spotted organ pipe metal: pale tin, brushed upward, with the dull round spots of the alloy
local function pipeProp()
  local lv = material(PIPE, 821, 5, 2.5, 1, 8, 0.15)
  reseed(823)
  for _ = 1, 7 do
    local cx, cy = math.floor(rand() * 16), math.floor(rand() * 16)
    local big = rand() < 0.5
    lv[cy][cx] = 3
    if big then
      lv[cy][(cx + 1) % 16] = 3; lv[(cy + 1) % 16][cx] = 3; lv[(cy + 1) % 16][(cx + 1) % 16] = 4
    end
  end
  for x = 0, 15 do
    if x % 4 == 1 then for y = 0, 15 do lv[y][x] = clamp(lv[y][x] + 1, 1, 8) end end
  end
  return paint(lv, PIPE)
end

-- Organ keys from above, running along x: white keys two pixels wide parted by a grey line, black keys over the back
-- ten rows in groups of two and three
local function ivoryProp()
  reseed(831)
  local img = newImage(16, 16)
  local blacks = { [1] = true, [3] = true, [7] = true, [9] = true, [11] = true, [15] = false }
  for y = 0, 15 do
    for x = 0, 15 do
      local i
      if x % 2 == 1 then i = 2 else i = jit(5, 4, 6, 0.15) end
      if y == 15 then i = math.min(i, 3) end
      put(img, x, y, IVORY[i])
      if blacks[x] and y < 10 then
        put(img, x, y, EBONY[(y == 9) and 1 or ((y < 2) and 4 or (rand() < 0.2 and 3 or 2))])
      end
    end
  end
  return img
end

-- Aged paper: fibres, a little foxing
local function paperProp()
  local lv = material(PAPER, 841, 5, 2, 4, 4, 0.14)
  reseed(843)
  for _ = 1, 5 do lv[math.floor(rand() * 16)][math.floor(rand() * 16)] = 2 end
  for _ = 1, 3 do
    local y = math.floor(rand() * 16)
    local x = math.floor(rand() * 12)
    for k = 0, 3 do lv[y][x + k] = 6 end
  end
  return paint(lv, PAPER)
end

-- Aged silvered glass: a cool sheen in diagonal bands, the silvering gone dark in blooms and specks
local function mirrorProp()
  reseed(851)
  local n = blockNoise(0.6)
  local bloom = periodicNoise(4, 4, 4, 4)
  local img = newImage(16, 16)
  for y = 0, 15 do
    for x = 0, 15 do
      local band = math.sin(TAU * (x + y) / 16) * 0.5 + 0.5
      local i = round(4 + band * 2.5 + (n(x, y) - 0.5) * 2)
      if bloom(x, y) > 0.8 then i = i - 2 end
      if rand() < 0.03 then i = 3 end
      put(img, x, y, MIRROR[jit(clamp(i, 1, 8), 1, 8, 0.1)])
    end
  end
  return img
end

-- Costume cloth hanging in soft folds down y, with a fine weave
local function costume(pal, s, brocade)
  reseed(s)
  local fold = periodicNoise(4, 16, 4, 1)
  local lv = grid(16, 16, 4)
  for y = 0, 15 do
    for x = 0, 15 do
      local i = round(4 + (fold(x, y) - 0.5) * 5)
      if (x + y) % 2 == 0 and rand() < 0.3 then i = i + 1 end
      lv[y][x] = jit(clamp(i, 1, #pal), 1, #pal, 0.1)
    end
  end
  if brocade then
    -- A small lozenge repeat stitched in brighter thread
    for y = 0, 15 do
      for x = 0, 15 do
        local u, v = x % 8, y % 8
        if math.abs(u - 4) + math.abs(v - 4) == 2 then lv[y][x] = clamp(lv[y][x] + 2, 1, #pal) end
      end
    end
  end
  return paint(lv, pal)
end

-- Canvas: an even plain weave, warp and weft a shade apart
local function canvasProp()
  reseed(861)
  local n = blockNoise(0.6)
  local lv = grid(16, 16, 4)
  for y = 0, 15 do
    for x = 0, 15 do
      local i = round(4 + (n(x, y) - 0.5) * 2) + (((x + y) % 2 == 0) and 1 or 0)
      lv[y][x] = jit(clamp(i, 1, 6), 1, 6, 0.1)
    end
  end
  return paint(lv, CANVAS)
end

-- A painted flat: a faded sky in broad strokes, far blue hills, a dark wood and an ochre foreground. The horizon wraps
-- along x, so flats may stand side by side.
local SCENE_SKY = ramp({ "#6E7C8A", "#7E8C98", "#909CA4", "#A4ACB0", "#B8BCB8" })
local SCENE_HILL = ramp({ "#4E5E6A", "#5C6C74" })
local SCENE_TREE = ramp({ "#1E2A1E", "#283626", "#344430", "#40523A" })
local SCENE_GROUND = ramp({ "#5E4A2C", "#725C36", "#8A7244", "#9E8452" })
local function sceneryProp()
  reseed(871)
  local hill = periodicNoise(8, 1, 2, 1)
  local trees = periodicNoise(2, 1, 8, 1)
  local cloud = periodicNoise(8, 2, 2, 8)
  local img = newImage(16, 16)
  for y = 0, 15 do
    for x = 0, 15 do
      local hy = 7 + round((hill(x, 0) - 0.5) * 4)
      local ty = 10 + round((trees(x, 0) - 0.5) * 3)
      local c
      if y >= 13 then
        c = SCENE_GROUND[jit(3 - (y == 13 and 1 or 0), 1, 4, 0.2)]
      elseif y >= ty then
        c = SCENE_TREE[jit(y == ty and 4 or 2, 1, 4, 0.25)]
      elseif y >= hy then
        c = SCENE_HILL[(rand() < 0.3) and 2 or 1]
      else
        local v = 1 + y * 0.45 + (cloud(x, y) > 0.62 and 1.6 or 0)
        c = SCENE_SKY[clamp(round(v + (rand() - 0.5) * 0.8), 1, 5)]
      end
      put(img, x, y, c)
    end
  end
  return img
end

local function lampProp()
  local lv = material(LAMP, 881, 5, 2.5, 4, 4, 0.14)
  reseed(883)
  for _ = 1, 6 do lv[math.floor(rand() * 16)][math.floor(rand() * 16)] = 7 end
  return paint(lv, LAMP)
end

-- Candle wax with drips run down it
local function waxProp()
  local lv = material(WAX, 891, 4, 2, 4, 4, 0.12)
  reseed(893)
  for x = 0, 15 do
    if rand() < 0.35 then
      local y0 = math.floor(rand() * 16)
      local len = 3 + math.floor(rand() * 6)
      for k = 0, len - 1 do lv[(y0 + k) % 16][x] = clamp(lv[(y0 + k) % 16][x] + 1, 1, 6) end
      lv[(y0 + len) % 16][x] = 3
    end
  end
  return paint(lv, WAX)
end

-- Laid rope: strands twisting on a four pixel diagonal, each lit along one side
local function ropeProp()
  reseed(901)
  local img = newImage(16, 16)
  for y = 0, 15 do
    for x = 0, 15 do
      local k = (x + y) % 4
      local i = ({ 2, 4, 5, 3 })[k + 1]
      put(img, x, y, ROPE[jit(i, 1, 6, 0.12)])
    end
  end
  return img
end

-- Sacking: a coarse open weave, two pixel threads
local function sandbagProp()
  reseed(911)
  local n = blockNoise(0.6)
  local img = newImage(16, 16)
  for y = 0, 15 do
    for x = 0, 15 do
      local over = ((x // 2) + (y // 2)) % 2 == 0
      local i = round(3 + (n(x, y) - 0.5) * 2) + (over and 1 or 0)
      if (x % 2 == 1 and not over) or (y % 2 == 1 and over) then i = i - 1 end
      put(img, x, y, SANDBAG[jit(clamp(i, 1, 6), 1, 6, 0.12)])
    end
  end
  return img
end

-- Rope wound on a drum: turns two pixels high along x, a dark line between them, the twist showing on each
local function ropeDrumProp()
  reseed(921)
  local img = newImage(16, 16)
  for y = 0, 15 do
    for x = 0, 15 do
      local turn, row = y // 2, y % 2
      local twist = (x + turn * 3) % 4
      local i = row == 0 and ({ 5, 4, 3, 4 })[twist + 1] or ({ 3, 3, 2, 2 })[twist + 1]
      if row == 1 and twist == 3 then i = 1 end
      put(img, x, y, ROPE[jit(i, 1, 6, 0.1)])
    end
  end
  return img
end

local function leatherProp()
  local lv = material(LEATHER, 931, 4, 2.5, 4, 4, 0.16)
  reseed(933)
  -- Crazing: short dark breaks in the finish
  for _ = 1, 7 do
    local x, y = math.floor(rand() * 16), math.floor(rand() * 16)
    lv[y][x] = 1
    lv[y][(x + 1) % 16] = 2
  end
  for _ = 1, 5 do lv[math.floor(rand() * 16)][math.floor(rand() * 16)] = 6 end
  return paint(lv, LEATHER)
end

-- Dark green glass: deep inside, a lighter swirl, a few glints
local function bottleProp()
  local lv = material(BOTTLE, 941, 3, 3, 4, 8, 0.1)
  reseed(943)
  for _, p in ipairs({ { 3, 2 }, { 11, 7 }, { 6, 12 } }) do
    lv[p[2]][p[1]] = 7
    lv[p[2] + 1][p[1]] = 6
  end
  for y = 0, 15 do lv[y][9] = clamp(lv[y][9] + 1, 1, 6) end
  return paint(lv, BOTTLE)
end

-- Stage blacks: a heavy, almost black wool with a quiet weave
local function clothProp()
  reseed(951)
  local n = blockNoise(0.5)
  local img = newImage(16, 16)
  for y = 0, 15 do
    for x = 0, 15 do
      local i = round(3 + (n(x, y) - 0.5) * 2.5) + (((x + y) % 2 == 0 and rand() < 0.4) and 1 or 0)
      put(img, x, y, CLOTH[jit(clamp(i, 1, 5), 1, 5, 0.1)])
    end
  end
  return img
end

-- Chandelier drops: pale cut crystal, facets on diagonals, white glints and a fleck of colour split from the light
local function crystalProp()
  reseed(961)
  local img = newImage(16, 16)
  local prism = { hex("#E8C8D8"), hex("#C8E0F0"), hex("#F0E4B8") }
  for y = 0, 15 do
    for x = 0, 15 do
      local f = ((x + y) % 4 < 2) and 1 or 0
      local g = ((x - y) % 8 == 0) and 1 or 0
      local i = 3 + f + g - (((x - y) % 8 == 4) and 2 or 0)
      put(img, x, y, CRYSTAL[jit(clamp(i, 1, 6), 1, 6, 0.12)])
    end
  end
  for _ = 1, 5 do put(img, math.floor(rand() * 16), math.floor(rand() * 16), CRYSTAL[6]) end
  for k = 1, 3 do put(img, math.floor(rand() * 16), math.floor(rand() * 16), prism[k]) end
  return img
end

-- A limelight's lens: warm and bright, faint rings of the moulded glass
local function lensProp()
  reseed(971)
  local n = blockNoise(0.6)
  local img = newImage(16, 16)
  for y = 0, 15 do
    for x = 0, 15 do
      local dx, dy = wrapDelta(x + 0.5, 8, 16), wrapDelta(y + 0.5, 8, 16)
      local r = math.sqrt(dx * dx + dy * dy)
      local i = round(4 + (n(x, y) - 0.5) * 2) + ((math.floor(r) % 3 == 0) and 1 or 0)
      put(img, x, y, LENS[jit(clamp(i, 2, 7), 2, 7, 0.1)])
    end
  end
  return img
end

local function ironDarkProp()
  local lv = material(IRON_DARK, 981, 3, 2.5, 4, 4, 0.16)
  local img = paint(lv, IRON_DARK)
  reseed(983)
  for _ = 1, 5 do put(img, math.floor(rand() * 16), math.floor(rand() * 16), RUST[(rand() < 0.5) and 1 or 2]) end
  return img
end

----------------------------------------------------------------------------------------------------------------------
-- Item: a nugget of Ravenous Gold, a few lumps outlined in the ingot's darkest shade, lit from the upper left

local RG = ramp({ "#495214", "#818F24", "#A5BC10", "#CCE817", "#DFF939", "#FDF55F", "#FFFDE0" })
local function ravenousGoldNugget()
  local img = newImage(16, 16)
  local lumps = { { 5.5, 9.8, 3.0, 2.5 }, { 10.4, 4.6, 2.3, 1.9 }, { 12.0, 10.9, 1.9, 1.7 } }
  local fill = grid(16, 16, 0)
  for y = 0, 15 do
    for x = 0, 15 do
      for _, l in ipairs(lumps) do
        local nx, ny = (x + 0.5 - l[1]) / l[3], (y + 0.5 - l[2]) / l[4]
        local d = nx * nx + ny * ny
        if d <= 1 then
          local lit = -(nx + ny) * 0.75
          local i = clamp(round(4 + lit * 2.2 - (d > 0.7 and 0.6 or 0)), 2, 7)
          fill[y][x] = math.max(fill[y][x], i)
        end
      end
    end
  end
  for y = 0, 15 do
    for x = 0, 15 do
      if fill[y][x] > 0 then
        put(img, x, y, RG[fill[y][x]])
      else
        for _, d in ipairs({ { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) do
          local nx, ny = x + d[1], y + d[2]
          if nx >= 0 and ny >= 0 and nx < 16 and ny < 16 and fill[ny][nx] > 0 then put(img, x, y, RG[1]); break end
        end
      end
    end
  end
  return img
end

----------------------------------------------------------------------------------------------------------------------

save(theatrePlaster(), "theatre_plaster")
save(theatrePlaster1(), "theatre_plaster_1")
save(theatrePlaster2(), "theatre_plaster_2")
save(plasterPanel(), "plaster_panel")
save(giltCornice(), "gilt_cornice")
save(plasterPilaster(), "plaster_pilaster")
save(plasterPilasterTop(), "plaster_pilaster_top")
save(paintedCeiling(), "painted_ceiling")
save(crimsonVelvet(), "crimson_velvet")
save(crimsonVelvet1(), "crimson_velvet_1")
save(stageBoards(), "stage_boards")
save(stageBoards1(), "stage_boards_1")
save(stageBoards2(), "stage_boards_2")
save(stageTrap(), "stage_trap")
save(stageLift(), "stage_lift")
save(flyTimber(), "fly_timber")
save(flyTimberBeam(), "fly_timber_beam")
save(flyTimberBeamTop(), "fly_timber_beam_top")
save(theatreMarble(), "theatre_marble")
save(theatreMarble1(), "theatre_marble_1")
save(theatreMarble2(), "theatre_marble_2")
save(marbleInlay(), "marble_inlay")

saveProp(velvetProp(), "velvet")
saveProp(giltProp(), "gilt")
saveProp(woodProp(WOOD, 815, 5), "wood")
saveProp(woodProp(WOOD_DARK, 817, 4), "wood_dark")
saveProp(brassProp(), "brass")
saveProp(pipeProp(), "pipe")
saveProp(ivoryProp(), "ivory")
saveProp(paperProp(), "paper")
saveProp(mirrorProp(), "mirror")
saveProp(costume(COSTUME_RED, 855, false), "costume_red")
saveProp(costume(COSTUME_BLUE, 857, false), "costume_blue")
saveProp(costume(COSTUME_GOLD, 859, true), "costume_gold")
saveProp(canvasProp(), "canvas")
saveProp(sceneryProp(), "scenery")
saveProp(lampProp(), "lamp")
saveProp(waxProp(), "wax")
saveProp(ropeProp(), "rope")
saveProp(sandbagProp(), "sandbag")
saveProp(ropeDrumProp(), "rope_drum")
saveProp(leatherProp(), "leather")
saveProp(bottleProp(), "bottle")
saveProp(clothProp(), "cloth")
saveProp(crystalProp(), "crystal")
saveProp(lensProp(), "lens")
saveProp(ironDarkProp(), "iron_dark")

saveAs(ravenousGoldNugget(), "item/ravenous_gold_nugget")
print("theatre textures drawn to " .. out)
