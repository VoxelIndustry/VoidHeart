-- Draws the Geode Reliquary's textures: the Nouveau city's pale limestone, its bricks, carved whiplash band and fluted pillar, green
-- bronze, leaded canopy glass, floral floor mosaic, the geodes' rind and their azurium and rubrum crystals (clusters with their
-- habits, resonant points, the two-block singing crystals and floor spikes), and the theme's particles.
-- Crystals use the plain crystals' own ramps, and habited clusters are made the way crystal_habits.lua makes habited bundles.
-- Params: out=<textures dir holding block/ and particle/>
--   Aseprite.exe -b --script-param "out=src/main/resources/assets/voidheart/textures" --script .claude/tools/geode_textures.lua
local out = app.params["out"]
local pc = app.pixelColor
local TAU = math.pi * 2

local seed = 1
local function rand()
  seed = (seed * 1103515245 + 12345) % 2147483648
  return seed / 2147483648
end
local function reseed(s) seed = s; rand(); rand() end
local function clamp(v, lo, hi) return math.max(lo, math.min(hi, v)) end
local function hash(x, y, s)
  local n = (x * 374761393 + y * 668265263 + s * 982451653) & 0xFFFFFFFF
  n = ((n ~ (n >> 13)) * 1274126177) & 0xFFFFFFFF
  n = n ~ (n >> 16)
  return (n & 0xFFFF) / 65536
end

local function hexA(h, a)
  return pc.rgba(tonumber(h:sub(2, 3), 16), tonumber(h:sub(4, 5), 16), tonumber(h:sub(6, 7), 16), a or 255)
end
local function ramp(list)
  local t = {}
  for i, h in ipairs(list) do t[i] = hexA(h) end
  return t
end
local function withAlpha(c, a) return pc.rgba(pc.rgbaR(c), pc.rgbaG(c), pc.rgbaB(c), a) end
local CLEAR = pc.rgba(0, 0, 0, 0)

local function newImage(w, h)
  local img = Image(w, h, ColorMode.RGB)
  img:clear(CLEAR)
  return img
end
local function put(img, x, y, c) img:drawPixel(x % img.width, y % img.height, c) end

local function save(img, folder, name)
  local sprite = Sprite(img.width, img.height, ColorMode.RGB)
  sprite.cels[1].image = img
  local path = out .. "/" .. folder .. "/" .. name .. ".png"
  sprite:saveAs(path)
  sprite:close()
  print(path)
end
local function saveMeta(folder, name, frametime)
  local f = io.open(out .. "/" .. folder .. "/" .. name .. ".png.mcmeta", "w")
  f:write('{\n  "animation": {\n    "frametime": ' .. frametime .. '\n  }\n}\n')
  f:close()
end

-- Smooth value noise on a wrapping lattice of nx by ny cells of cw by ch pixels, so anything drawn from it tiles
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

-- Paints a 16x16 table of ramp levels
local function paint(lv, pal, w, h)
  w, h = w or 16, h or 16
  local img = newImage(w, h)
  for y = 0, h - 1 do
    for x = 0, w - 1 do
      local l = lv[y * w + x]
      if l then put(img, x, y, pal[clamp(l, 1, #pal)]) end
    end
  end
  return img
end

-- Shapes, tested at pixel centres ------------------------------------------------------------------------------------

local function inEllipse(px, py, cx, cy, a, b, ang)
  local dx, dy = px - cx, py - cy
  local ca, sa = math.cos(ang), math.sin(ang)
  local u, v = dx * ca + dy * sa, -dx * sa + dy * ca
  return (u / a) ^ 2 + (v / b) ^ 2 <= 1
end
local function segDist(px, py, x1, y1, x2, y2)
  local dx, dy = x2 - x1, y2 - y1
  local l2 = dx * dx + dy * dy
  local t = l2 > 0 and clamp(((px - x1) * dx + (py - y1) * dy) / l2, 0, 1) or 0
  local qx, qy = x1 + dx * t, y1 + dy * t
  return math.sqrt((px - qx) ^ 2 + (py - qy) ^ 2)
end
-- A polyline sampled from f(t) for t in [0, 1]
local function sampled(f, n)
  local pts = {}
  for i = 0, n do
    local x, y = f(i / n)
    pts[#pts + 1] = { x, y }
  end
  return pts
end
local function polyDist(pts, px, py)
  local best = 1e9
  for i = 1, #pts - 1 do
    best = math.min(best, segDist(px, py, pts[i][1], pts[i][2], pts[i + 1][1], pts[i + 1][2]))
  end
  return best
end
local function bezier(x1, y1, cx, cy, x2, y2)
  return sampled(function(t)
    local u = 1 - t
    return u * u * x1 + 2 * u * t * cx + t * t * x2, u * u * y1 + 2 * u * t * cy + t * t * y2
  end, 24)
end

-- Limestone ----------------------------------------------------------------------------------------------------------

-- Pale cream limestone, its shadows cool grey-violet so it sits in the void's light
local LS = ramp({ "#4A4456", "#5E566A", "#7A7284", "#968E9C", "#ADA391", "#BFB298", "#CDC2AA", "#D9CFB9", "#E6DDC8", "#EFE8D8" })

-- Dressed stone: a quiet two-octave cloud around one shade
local function stoneField(s)
  reseed(s)
  local coarse = periodicNoise(8, 8, 2, 2)
  local fine = periodicNoise(4, 4, 4, 4)
  local lv = {}
  for y = 0, 15 do
    for x = 0, 15 do
      local n = coarse(x, y) * 0.15 + fine(x, y) * 0.15 + rand() * 0.7
      lv[y * 16 + x] = n > 0.7 and 9 or (n < 0.28 and 7 or 8)
    end
  end
  return lv
end

local function smoothStone(s)
  local lv = stoneField(s)
  for k = 0, 255 do
    local r = rand()
    if r < 0.018 then lv[k] = 6 elseif r < 0.024 then lv[k] = 5 elseif r < 0.03 then lv[k] = 10 end
  end
  return paint(lv, LS)
end

-- Running bond of 16 by 8 blocks, two courses to the block, the lower set over by half. Every variant shares the layout and the grain,
-- so the half block crossing the edge always meets its other half.
local function brickLevels()
  local lv = stoneField(211)
  for y = 0, 15 do
    for x = 0, 15 do
      local k = y * 16 + x
      local dy = y % 8
      local dx = (x - (y < 8 and 0 or 8)) % 16
      if dy == 7 or dx == 15 then
        lv[k] = 4
      else
        local l = lv[k]
        if dy == 0 then l = l + 1 elseif dy == 6 then l = l - 1 end
        if dx == 14 then l = l - 1 end
        lv[k] = clamp(l, 6, 10)
      end
    end
  end
  return lv
end

local function stoneBricks() return paint(brickLevels(), LS) end

-- A hairline crack wandering down through the upper block, lit along its upper lip
local function crackedBricks()
  local lv = brickLevels()
  for _, p in ipairs({ { 9, 1 }, { 10, 2 }, { 10, 3 }, { 11, 4 } }) do
    lv[p[2] * 16 + p[1]] = 5
    lv[p[2] * 16 + p[1] - 1] = math.min(10, lv[p[2] * 16 + p[1] - 1] + 1)
  end
  for _, p in ipairs({ { 3, 11 }, { 4, 12 } }) do lv[p[2] * 16 + p[1]] = 6 end
  return paint(lv, LS)
end

-- A chipped corner: the lower block's end by its joint broken off in a shaded facet
local function chippedBricks()
  local lv = brickLevels()
  for _, p in ipairs({ { 4, 8, 7 }, { 5, 8, 6 }, { 6, 8, 6 }, { 5, 9, 7 }, { 6, 9, 6 }, { 6, 10, 7 } }) do
    lv[p[2] * 16 + p[1]] = p[3]
  end
  for _, p in ipairs({ { 3, 8 }, { 4, 9 }, { 5, 10 }, { 6, 11 } }) do lv[p[2] * 16 + p[1]] = 5 end
  -- A small nick off the upper block's top
  lv[0 * 16 + 12] = 6
  lv[0 * 16 + 13] = 6
  return paint(lv, LS)
end

-- Carved band: one whiplash line in raised relief that leaves both edges at the same height, a fillet above and below, and a flourish of
-- its own in each variant
local function wave(x) return 8.2 + 2.4 * math.sin(TAU * x / 16) + 0.8 * math.sin(2 * TAU * x / 16 + 1.1) end
local WAVE = sampled(function(t) local x = -4 + t * 24; return x, wave(x) end, 240)

local function carvedBand(flourish)
  -- The band's field is sunk a shade below the wall, so the relief stands out of it
  local lv = stoneField(223)
  for k = 0, 255 do lv[k] = lv[k] == 9 and 8 or 7 end
  local raised, groove = {}, {}
  for y = 0, 15 do
    for x = 0, 15 do
      local px, py = x + 0.5, y + 0.5
      if y >= 2 and y <= 13 and polyDist(WAVE, px, py) < 0.78 then raised[y * 16 + x] = true end
    end
  end
  if flourish then flourish(raised, groove) end
  for y = 0, 15 do
    for x = 0, 15 do
      local k = y * 16 + x
      if y == 0 then lv[k] = 10
      elseif y == 1 then lv[k] = 6
      elseif y == 14 then lv[k] = 9
      elseif y == 15 then lv[k] = 5
      elseif raised[k] then
        if groove[k] then lv[k] = 7
        elseif not raised[(y - 1) * 16 + x] then lv[k] = 10
        elseif not raised[(y + 1) * 16 + x] then lv[k] = 8
        else lv[k] = 9 end
      elseif raised[(y - 1) * 16 + x] then
        lv[k] = 5
      elseif raised[(y - 1) * 16 + (x - 1) % 16] then
        lv[k] = 6
      end
    end
  end
  return paint(lv, LS)
end

local function addShape(raised, test)
  for y = 2, 13 do
    for x = 0, 15 do
      if test(x + 0.5, y + 0.5) then raised[y * 16 + x] = true end
    end
  end
end

-- A leaf springing up from the line's trough, its midrib cut in
local function leafFlourish(raised, groove)
  local stem = bezier(6.2, wave(6.2), 6.0, 6.5, 4.8, 5.6)
  addShape(raised, function(px, py) return polyDist(stem, px, py) < 0.55 end)
  addShape(raised, function(px, py) return inEllipse(px, py, 3.4, 4.5, 2.9, 1.5, math.rad(28)) end)
  groove[4 * 16 + 3] = true
end

-- A bud hanging under the crest on a short stem, split down its middle
local function budFlourish(raised, groove)
  local stem = bezier(10.4, wave(10.4), 10.6, 9.5, 11.8, 10.2)
  addShape(raised, function(px, py) return polyDist(stem, px, py) < 0.55 end)
  addShape(raised, function(px, py) return inEllipse(px, py, 12.4, 11.4, 1.7, 1.35, math.rad(20)) end)
  groove[12 * 16 + 12] = raised[12 * 16 + 12]
  groove[11 * 16 + 12] = raised[11 * 16 + 12]
end

-- A tendril curling up out of the trough in a spiral
local function spiralFlourish(raised, groove)
  local cx, cy = 4.0, 5.2
  local curl = sampled(function(t)
    local a = math.rad(80) - t * TAU * 1.1
    local r = 3.2 - t * 2.2
    return cx + math.cos(a) * r, cy + math.sin(a) * r
  end, 60)
  local root = bezier(5.8, wave(5.8), 5.2, 8.0, cx + math.cos(math.rad(80)) * 3.0, cy + math.sin(math.rad(80)) * 3.0)
  addShape(raised, function(px, py) return polyDist(curl, px, py) < 0.5 or polyDist(root, px, py) < 0.5 end)
end

-- A lily on a stem from the trough: an upright petal between two that curl outward, and a small leaf under the crest
local function lilyFlourish(raised, groove)
  local stem = bezier(5.0, wave(5.0), 4.4, 8.0, 4.6, 6.2)
  addShape(raised, function(px, py) return polyDist(stem, px, py) < 0.5 end)
  addShape(raised, function(px, py)
    return inEllipse(px, py, 4.6, 4.0, 1.9, 0.8, math.rad(90))
      or inEllipse(px, py, 2.6, 5.0, 1.7, 0.75, math.rad(-35))
      or inEllipse(px, py, 6.6, 5.0, 1.7, 0.75, math.rad(35))
  end)
  addShape(raised, function(px, py) return inEllipse(px, py, 12.6, 10.6, 1.6, 0.7, math.rad(25)) end)
  groove[4 * 16 + 4] = raised[4 * 16 + 4]
end

-- A fluted column: four concave flutes between narrow lit fillets, the grain running with the shaft so it stacks without a seam
local function pillarSide()
  reseed(241)
  local streak = periodicNoise(2, 8, 8, 2)
  local profile = { [0] = 9, 6, 7, 8, 9, 6, 7, 8, 9, 6, 7, 8, 9, 6, 7, 8 }
  local lv = {}
  for y = 0, 15 do
    for x = 0, 15 do
      local l = profile[x]
      local n = streak(x, y) + (rand() - 0.5) * 0.4
      if n > 0.72 then l = l + 1 elseif n < 0.22 then l = l - 1 end
      if x == 15 then l = l - 1 end
      lv[y * 16 + x] = clamp(l, 5, 10)
    end
  end
  return paint(lv, LS)
end

-- The column's cut end: a bevelled rim, the flutes' scallops round it and a small boss in the middle
local function pillarTop()
  local lv = stoneField(251)
  for y = 0, 15 do
    for x = 0, 15 do
      local k = y * 16 + x
      local dx, dy = x - 7.5, y - 7.5
      local r = math.sqrt(dx * dx + dy * dy)
      local a = math.atan(dy, dx)
      if x == 0 or y == 0 then lv[k] = 9
      elseif x == 15 or y == 15 then lv[k] = 6
      elseif r > 6.2 and r < 7.3 then lv[k] = (dy < 0 and 7 or 6)
      elseif r >= 5.0 and r <= 6.2 and math.cos(a * 8) > 0.2 then lv[k] = 7
      elseif r < 1.5 then lv[k] = 9
      elseif r < 2.4 then lv[k] = (dy < 0) and 10 or 6 end
    end
  end
  return paint(lv, LS)
end

-- Green bronze ---------------------------------------------------------------------------------------------------------

local BZ = ramp({ "#17130F", "#211C17", "#2B241D", "#362D24", "#43382B", "#524433", "#66553D" })
local VG = ramp({ "#2C463F", "#37594F", "#446C5F", "#548170", "#6A9886" })
local BRONZE_GLINT = hexA("#93805A")

-- Dark bronze plate with verdigris running down it in streaks, thickest under seams and rivets. Each block is one course of plate with its
-- seam along the foot; withJoint adds an upright joint so courses break into plates of different widths.
local function bronze(s, withJoint)
  reseed(s)
  local coarse = periodicNoise(8, 8, 2, 2)
  local fine = periodicNoise(2, 2, 8, 8)
  local streak = periodicNoise(1, 8, 16, 2)
  local column = periodicNoise(2, 16, 8, 1)
  local img = newImage(16, 16)
  local rivets = { { 3, 13 }, { 12, 13 } }
  if withJoint then rivets[#rivets + 1] = { 9, 3 }; rivets[#rivets + 1] = { 9, 9 } end
  local function nearRivet(x, y)
    for _, r in ipairs(rivets) do
      if x == r[1] and y > r[2] + 1 and y <= r[2] + 4 then return true end
    end
    return false
  end
  for y = 0, 15 do
    for x = 0, 15 do
      local n = coarse(x, y) * 0.6 + fine(x, y) * 0.4 + (rand() - 0.5) * 0.3
      local l = clamp(math.floor(4 + (n - 0.5) * 3 + 0.5), 3, 5)
      if y == 0 then l = l + 1 elseif y == 14 then l = l - 1 end
      if withJoint then
        if x == 8 then l = l + 1 elseif x == 6 then l = l - 1 end
      end
      local c = BZ[clamp(l, 2, 6)]
      local v = streak(x, y) * 0.6 + column(x, 0) * 0.4
      if nearRivet(x, y) then v = v + 0.25 end
      if v > 0.66 and rand() < 0.85 then c = VG[clamp(1 + math.floor((v - 0.66) / 0.3 * 4), 1, 4)] end
      if y == 15 or (withJoint and x == 7) then c = BZ[1] end
      put(img, x, y, c)
    end
  end
  for i, r in ipairs(rivets) do
    put(img, r[1], r[2], (i == 1 and not withJoint) and BRONZE_GLINT or BZ[7])
    put(img, r[1] + 1, r[2], BZ[5])
    put(img, r[1], r[2] + 1, BZ[2])
    put(img, r[1] + 1, r[2] + 1, BZ[1])
  end
  return img
end

-- Canopy glass ---------------------------------------------------------------------------------------------------------

local LEAD, LEAD_LIT = hexA("#211D28"), hexA("#4A4458")
local AQUA = { { 120, 190, 188 }, { 150, 210, 204 }, { 186, 232, 224 } }
local AMBER = { { 214, 180, 120 }, { 232, 206, 150 }, { 246, 228, 184 } }
local CORNERS = { { 0, 0 }, { 16, 0 }, { 0, 16 }, { 16, 16 } }

-- Lead cames in arcs about each corner that cross the edges only at their midpoints, so the blocks join into rings of aqua panes round
-- pale amber stars, and an amber petal in each corner of a ring, four petals making a flower where four blocks meet
local function glassRegion(px, py)
  for _, c in ipairs(CORNERS) do
    local r = math.sqrt((px - c[1]) ^ 2 + (py - c[2]) ^ 2)
    if math.abs(r - 8) < 0.62 then return "lead" end
  end
  for _, c in ipairs(CORNERS) do
    local sx, sy = c[1] == 0 and 1 or -1, c[2] == 0 and 1 or -1
    local cx, cy = c[1] + sx * 2.7, c[2] + sy * 2.7
    local ang = math.atan(sy, sx)
    if inEllipse(px, py, cx, cy, 2.9, 1.75, ang) then
      if not inEllipse(px, py, cx, cy, 2.1, 0.95, ang) then return "lead" end
      return "petal"
    end
  end
  for _, c in ipairs(CORNERS) do
    if math.sqrt((px - c[1]) ^ 2 + (py - c[2]) ^ 2) < 8 then return "ring" end
  end
  return "star"
end

local function canopyGlass(cracks)
  reseed(271)
  local ripple = periodicNoise(4, 4, 4, 4)
  local img = newImage(16, 16)
  local region = {}
  for y = 0, 15 do
    for x = 0, 15 do region[y * 16 + x] = glassRegion(x + 0.5, y + 0.5) end
  end
  for y = 0, 15 do
    for x = 0, 15 do
      local k = y * 16 + x
      local reg = region[k]
      if reg == "lead" then
        local up, left = region[((y - 1) % 16) * 16 + x], region[y * 16 + (x - 1) % 16]
        put(img, x, y, (up ~= "lead" or left ~= "lead") and LEAD_LIT or LEAD)
      else
        local n = ripple(x, y) + (rand() - 0.5) * 0.2
        local step = clamp(math.floor(n * 2.6) + 1, 1, 3)
        local pal = (reg == "ring") and AQUA or AMBER
        local c = pal[step]
        local a = (reg == "petal") and 150 or (reg == "star" and 125 or 105)
        a = a + (step - 2) * 12
        -- A faint sheen running diagonally across the panes
        if (x + y) % 11 == 3 and n > 0.45 then c = pal[3]; a = a + 20 end
        put(img, x, y, pc.rgba(c[1], c[2], c[3], clamp(a, 90, 150)))
      end
    end
  end
  if cracks then
    for _, crack in ipairs(cracks) do
      for _, p in ipairs(crack) do
        local reg = region[p[2] * 16 + p[1]]
        if reg ~= "lead" then put(img, p[1], p[2], pc.rgba(244, 250, 248, 205)) end
      end
    end
  end
  return img
end

local CANOPY_CRACKS = {
  { { 5, 6 }, { 6, 6 }, { 7, 7 }, { 8, 7 }, { 9, 8 }, { 10, 9 } },
  { { 7, 7 }, { 7, 8 }, { 6, 9 } },
  { { 13, 11 }, { 12, 12 }, { 12, 13 }, { 11, 14 } },
}

-- The pane's thin edge: a lead strip with a lit fillet down its middle and a few solder blobs
local function canopyPaneTop()
  local img = newImage(16, 16)
  local MID = hexA("#2E2938")
  for y = 0, 15 do
    for x = 0, 15 do
      local c = LEAD
      if x == 7 or x == 8 then c = MID end
      if x == 7 then c = LEAD_LIT end
      put(img, x, y, c)
    end
  end
  for _, y in ipairs({ 3, 11 }) do
    put(img, 7, y, hexA("#5E5870"))
    put(img, 8, y, LEAD_LIT)
  end
  return img
end

-- Mosaic floor ---------------------------------------------------------------------------------------------------------

-- Each tessera is 2 by 2, three pixels of its colour and its lower right a step darker for the grout
local CREAM = ramp({ "#B6AA90", "#CDC1A6", "#D8CDB4", "#E2D8C2", "#EAE2CF" })
local TEAL = ramp({ "#2F5753", "#3F6F6A", "#5A8C85", "#79A69E" })
local OCHRE = ramp({ "#7A5828", "#9A7234", "#B98E46", "#CFA862" })
local ROSE = ramp({ "#734847", "#93605F", "#B5797A", "#C99594" })
local GRIT = ramp({ "#3E3846", "#4E4752", "#5E5660", "#726A70" })

local function tessera(img, i, j, pal, l)
  local c, d = pal[l], pal[l - 1]
  put(img, i * 2, j * 2, c)
  put(img, i * 2 + 1, j * 2, c)
  put(img, i * 2, j * 2 + 1, c)
  put(img, i * 2 + 1, j * 2 + 1, d)
end

local function mosaic(s, figure, scatter)
  reseed(s)
  local img = newImage(16, 16)
  local fig = {}
  if figure then for _, f in ipairs(figure) do fig[f[2] * 8 + f[1]] = f end end
  for j = 0, 7 do
    for i = 0, 7 do
      local f = fig[j * 8 + i]
      if f then
        tessera(img, i, j, f[3], f[4])
      else
        local r = rand()
        if r < scatter then
          local pick = rand()
          local pal = pick < 0.4 and TEAL or (pick < 0.72 and OCHRE or ROSE)
          tessera(img, i, j, pal, 2 + math.floor(rand() * 2))
        else
          tessera(img, i, j, CREAM, 3 + math.floor(rand() * 2.6))
        end
      end
    end
  end
  return img
end

-- A small flower: rose petals round an ochre heart, two teal leaves under it
local FLOWER = {
  { 3, 3, OCHRE, 4 }, { 3, 2, ROSE, 3 }, { 2, 3, ROSE, 3 }, { 4, 3, ROSE, 3 }, { 3, 4, ROSE, 3 },
  { 2, 2, ROSE, 4 }, { 4, 2, ROSE, 4 }, { 2, 4, ROSE, 2 }, { 4, 4, ROSE, 2 },
  { 3, 5, TEAL, 3 }, { 4, 6, TEAL, 3 }, { 2, 6, TEAL, 2 }, { 5, 6, TEAL, 2 },
}
-- A tendril curling across the tile to an ochre bud
local TENDRIL = {
  { 0, 5, TEAL, 3 }, { 1, 5, TEAL, 3 }, { 2, 4, TEAL, 3 }, { 3, 4, TEAL, 3 }, { 4, 3, TEAL, 3 }, { 5, 2, TEAL, 3 },
  { 5, 1, TEAL, 2 }, { 4, 1, TEAL, 2 }, { 3, 2, TEAL, 2 },
  { 6, 3, TEAL, 2 }, { 7, 4, OCHRE, 3 }, { 2, 6, TEAL, 2 },
}

-- Tesserae gone from a patch, leaving the dark grit they were set in, a few loose ones still lying at its edge
local function brokenMosaic()
  local img = mosaic(311, nil, 0.08)
  reseed(317)
  -- The patch spreads from two points, the nearest tesserae gone first
  local order = {}
  for j = 0, 7 do
    for i = 0, 7 do
      local d1 = math.sqrt((i - 4.6) ^ 2 + (j - 3.4) ^ 2)
      local d2 = math.sqrt((i - 2.4) ^ 2 + (j - 5.2) ^ 2) + 0.8
      order[#order + 1] = { i = i, j = j, n = -math.min(d1, d2) + hash(i, j, 319) * 1.4 }
    end
  end
  table.sort(order, function(a, b) return a.n > b.n end)
  for rank, t in ipairs(order) do
    if rank <= 20 then
      for dy = 0, 1 do
        for dx = 0, 1 do put(img, t.i * 2 + dx, t.j * 2 + dy, GRIT[1 + math.floor(rand() * 3)]) end
      end
      if rand() < 0.2 then put(img, t.i * 2 + math.floor(rand() * 2), t.j * 2 + math.floor(rand() * 2), GRIT[4]) end
    elseif rank <= 28 then
      put(img, t.i * 2 + 1, t.j * 2 + 1, GRIT[2])
      put(img, t.i * 2 + (rand() < 0.5 and 1 or 0), t.j * 2, GRIT[3])
    end
  end
  return img
end

-- Geode rind -----------------------------------------------------------------------------------------------------------

local R = ramp({ "#221F2C", "#2F2B3C", "#3E3A4C", "#4D485E", "#5C5670", "#6F6884", "#847C98", "#9890AA" })

-- Lumpy crust: the nearest of a few wrapping seeds picks each lump, lit on its upper left, a crevice where two lumps meet
local function rind(s)
  reseed(s)
  local seeds = {}
  for i = 1, 9 do seeds[i] = { rand() * 16, rand() * 16, rand() < 0.3 and 1 or 0 } end
  local fine = periodicNoise(2, 2, 8, 8)
  local lv = {}
  for y = 0, 15 do
    for x = 0, 15 do
      local best, second, bs = 1e9, 1e9, nil
      for _, sd in ipairs(seeds) do
        for oy = -16, 16, 16 do
          for ox = -16, 16, 16 do
            local dx, dy = x + 0.5 - sd[1] - ox, y + 0.5 - sd[2] - oy
            local d = math.sqrt(dx * dx + dy * dy)
            if d < best then second = best; best = d; bs = { dx, dy, sd[3] }
            elseif d < second then second = d end
          end
        end
      end
      local l
      if second - best < 0.7 then
        l = 2
      else
        local light = -(bs[1] + bs[2]) / 4.5
        l = 4 + light - best / 4 + bs[3] + (fine(x, y) - 0.5) * 1.4
        l = clamp(math.floor(l + 0.5), 2, 7)
      end
      lv[y * 16 + x] = l
    end
  end
  return paint(lv, R)
end

-- The shell broken across: agate bands arching over a hollow at the foot, its crystal lining just showing, the crust in the top corners
local AGATE = { 7, 3, 8, 5, 2, 6, 8, 4, 7, 3 }
local AGATE_PALE = hexA("#B4ACC4")
local HOLLOW = hexA("#16131F")
local AZ_LINING = ramp({ "#2C56B8", "#3D7ED9", "#68BBF7", "#9EECFF" })
local function rindBanded()
  reseed(331)
  local img = newImage(16, 16)
  local fine = periodicNoise(2, 2, 8, 8)
  local wob = periodicNoise(4, 4, 4, 4)
  for y = 0, 15 do
    for x = 0, 15 do
      local dx, dy = x + 0.5 - 8, y + 0.5 - 22
      local d = math.sqrt(dx * dx + dy * dy) + (wob(x, y) - 0.5) * 1.3
      local c
      if d > 17.2 then
        c = R[clamp(math.floor(4 + (fine(x, y) - 0.5) * 4 + (rand() - 0.5) + 0.5), 2, 7)]
      elseif d > 16.3 then
        c = R[2]
      elseif d > 8.5 then
        local band = AGATE[clamp(math.floor((16.3 - d) / 0.8) + 1, 1, #AGATE)]
        c = band == 8 and AGATE_PALE or R[band]
      elseif d > 7.5 then
        c = AZ_LINING[(x % 3 == 0) and 4 or 3]
      else
        c = (hash(x, y, 7) < 0.18) and AZ_LINING[2] or HOLLOW
      end
      put(img, x, y, c)
    end
  end
  return img
end

-- Crystals ---------------------------------------------------------------------------------------------------------------

local RAMPS = {
  azurium = { 0x223A99, 0x2C56B8, 0x3D7ED9, 0x68BBF7, 0x9EECFF, 0xCCFFF2, 0xFFFFE0 },
  rubrum  = { 0x7A1637, 0xAD1A2E, 0xE0361F, 0xFF5926, 0xFF9238, 0xFFD580, 0xFFF9D9 },
}
local function rgb(h) return { (h >> 16) & 0xFF, (h >> 8) & 0xFF, h & 0xFF } end
local function mixT(a, b, f) return { a[1] + (b[1] - a[1]) * f, a[2] + (b[2] - a[2]) * f, a[3] + (b[3] - a[3]) * f } end

-- One crystal point into a table of ramp steps 0..6: lit face on the left, a bright line down its middle, the far face and edge dark on
-- the right, its tip brightest. blunt keeps the point's width up to that share of its height, as rubrum grows, then cuts it off.
local function point(lv, W, baseY, cx, w, h, lean, opts)
  opts = opts or {}
  local depth = opts.depth or 0
  for r = 0, h - 1 do
    local y = baseY - r
    local t = h > 1 and r / (h - 1) or 1
    local hw
    if opts.blunt then
      hw = t < opts.blunt and w / 2 or (w / 2) * (1 - (t - opts.blunt) / (1 - opts.blunt) * 0.85)
    else
      local taper = opts.taper or 0.45
      hw = t < taper and w / 2 or 0.5 + (w / 2 - 0.5) * (1 - (t - taper) / (1 - taper))
    end
    hw = math.max(hw, 0.5)
    local c = cx + lean * r
    local x0 = math.ceil(c - hw - 0.5 + 0.001)
    local x1 = math.floor(c + hw - 0.5 - 0.001)
    if x1 < x0 then x0 = math.floor(c); x1 = x0 end
    local n = x1 - x0 + 1
    local mid = math.floor(c)
    for x = x0, x1 do
      if x >= 0 and x < W and y >= 0 then
        local l
        if n == 1 then
          l = r >= h - 2 and 6 or 4
        elseif x == x0 then
          l = 3 + (opts.litFace or 0)
        elseif x == x1 then
          l = 1
        elseif x == mid then
          l = opts.core or 4
        elseif x < mid then
          l = 3
        else
          l = 2
        end
        if r == h - 1 then l = math.max(l, 5) end
        if r <= 1 and n > 1 then l = l - 1 end
        lv[y * W + x] = clamp(l - depth, 0, 6)
      end
    end
  end
end

local function rampImage(lv, kind, W, H, alpha)
  local img = newImage(W, H)
  local R7 = RAMPS[kind]
  for y = 0, H - 1 do
    for x = 0, W - 1 do
      local l = lv[y * W + x]
      if l then
        local c = rgb(R7[l + 1])
        put(img, x, y, pc.rgba(c[1], c[2], c[3], alpha or 255))
      end
    end
  end
  return img
end

-- Several points, the tall ones behind, short ones crowding the front
local function clusterLevels(kind)
  local lv = {}
  if kind == "azurium" then
    point(lv, 16, 15, 4.0, 3, 10, -0.28, { depth = 1 })
    point(lv, 16, 15, 11.5, 3, 11, 0.24, { depth = 1 })
    point(lv, 16, 15, 7.6, 5, 15, 0.0, { litFace = 1, core = 5 })
    point(lv, 16, 15, 2.5, 3, 6, -0.45, {})
    point(lv, 16, 15, 13.4, 3, 7, 0.5, {})
    point(lv, 16, 15, 10.0, 3, 9, 0.12, {})
    point(lv, 16, 15, 5.4, 3, 7, -0.15, {})
  else
    point(lv, 16, 15, 4.5, 4, 10, -0.22, { blunt = 0.55, depth = 1 })
    point(lv, 16, 15, 11.5, 4, 11, 0.2, { blunt = 0.6, depth = 1 })
    point(lv, 16, 15, 7.8, 6, 14, 0.0, { blunt = 0.62, litFace = 1 })
    point(lv, 16, 15, 2.6, 4, 6, -0.4, { blunt = 0.5 })
    point(lv, 16, 15, 13.2, 4, 7, 0.38, { blunt = 0.5 })
    point(lv, 16, 15, 10.2, 4, 8, 0.1, { blunt = 0.5 })
  end
  return lv
end

-- A floor of small points along the bottom
local function spikeLevels(kind)
  local lv = {}
  if kind == "azurium" then
    point(lv, 16, 15, 1.6, 3, 4, -0.2, {})
    point(lv, 16, 15, 5.0, 3, 7, -0.1, {})
    point(lv, 16, 15, 8.0, 2, 3, 0.0, {})
    point(lv, 16, 15, 10.6, 3, 6, 0.15, {})
    point(lv, 16, 15, 13.8, 3, 4, 0.25, {})
  else
    point(lv, 16, 15, 2.2, 3, 4, -0.2, { blunt = 0.5 })
    point(lv, 16, 15, 6.0, 4, 7, 0.0, { blunt = 0.55 })
    point(lv, 16, 15, 10.0, 3, 5, 0.1, { blunt = 0.5 })
    point(lv, 16, 15, 13.4, 3, 3, 0.2, { blunt = 0.5 })
  end
  return lv
end

-- Habits, as crystal_habits.lua lays them over the plain crystals' ramp steps ---------------------------------------------

local CLEAR_GLASS = {
  { 45, 120, 215, 105 }, { 65, 150, 230, 125 }, { 95, 185, 245, 150 }, { 160, 225, 255, 195 },
  { 205, 245, 255, 225 }, { 240, 255, 255, 255 }, { 250, 255, 255, 255 },
}
local CLEAR_RIM, CLEAR_RIM_MIX, CLEAR_RIM_ALPHA = { 150, 220, 255 }, 0.35, 185
local CHAR = rgb(0x2A1612)
local EMBERS = { rgb(0xFFF6C0), rgb(0xFFC447), rgb(0xF27A1F), rgb(0xB8401A) }
local FROST = { rgb(0x1F4650), rgb(0x386E7A), rgb(0x6FA3AD), rgb(0xAED3DA), rgb(0xDDF0F3) }
local RIME, GLINT = rgb(0xF6FCFD), rgb(0xFFFFFF)
local STILL_FRAMES = 8

local function rimDistances(lv, w, h)
  local dist = {}
  local queue, head = {}, 1
  local dirs = { { -1, 0 }, { 1, 0 }, { 0, -1 }, { 0, 1 } }
  for y = 0, h - 1 do
    for x = 0, w - 1 do
      local k = y * w + x
      if lv[k] then
        local rim = false
        for _, d in ipairs(dirs) do
          local nx, ny = x + d[1], y + d[2]
          if nx < 0 or ny < 0 or nx >= w or ny >= h or not lv[ny * w + nx] then rim = true end
        end
        if rim then dist[k] = 1; queue[#queue + 1] = k end
      end
    end
  end
  while head <= #queue do
    local k = queue[head]; head = head + 1
    local x, y = k % w, k // w
    for _, d in ipairs(dirs) do
      local nx, ny = x + d[1], y + d[2]
      local nk = ny * w + nx
      if nx >= 0 and ny >= 0 and nx < w and ny < h and lv[nk] and not dist[nk] then
        dist[nk] = dist[k] + 1
        queue[#queue + 1] = nk
      end
    end
  end
  return dist
end
local function above(lv, w, x, y)
  local n, yy = 0, y - 1
  while yy >= 0 and lv[yy * w + x] do n = n + 1; yy = yy - 1 end
  return n
end

local function habitImage(habit, kind, lv, w, h)
  local frames = habit == "still" and STILL_FRAMES or 1
  local img = newImage(w, h * frames)
  local dist = rimDistances(lv, w, h)
  local R7 = RAMPS[kind]
  local spots = {}
  if habit == "still" then
    for y = 0, h - 1 do
      for x = 0, w - 1 do
        local k = y * w + x
        if lv[k] and lv[k] >= 3 and above(lv, w, x, y) <= 2 then spots[#spots + 1] = { x = x, y = y, s = hash(x, y, 61) } end
      end
    end
    table.sort(spots, function(a, b) return a.s < b.s end)
  end
  for f = 0, frames - 1 do
    local o = {}
    for y = 0, h - 1 do
      for x = 0, w - 1 do
        local k = y * w + x
        local idx = lv[k]
        if idx then
          local base = rgb(R7[idx + 1])
          local t = idx / 6
          local d = dist[k]
          local c
          if habit == "clear" then
            local g = CLEAR_GLASS[idx + 1]
            c = { g[1], g[2], g[3], g[4] }
            if d == 1 then
              local rim = mixT(c, CLEAR_RIM, CLEAR_RIM_MIX)
              c = { math.floor(rim[1]), math.floor(rim[2]), math.floor(rim[3]), math.max(g[4], CLEAR_RIM_ALPHA) }
            end
          elseif habit == "searing" then
            c = mixT(base, CHAR, 0.5)
            local a = above(lv, w, x, y)
            if a <= 3 then c = mixT(c, EMBERS[a + 1], a == 3 and 0.5 or 1) end
          elseif habit == "still" then
            c = mixT(base, FROST[1 + math.floor(t * 2 + 0.5)], 0.65)
            if above(lv, w, x, y) == 0 then
              c = mixT(c, RIME, 0.85)
            elseif d == 1 and hash(x, y, 41) < 0.3 then
              c = mixT(c, RIME, 0.6)
            end
          end
          o[k] = c
        end
      end
    end
    if habit == "still" then
      local shown = nil
      if f == 2 or f == 3 then shown = spots[1] elseif f == 5 or f == 6 then shown = spots[2] end
      if shown then
        o[shown.y * w + shown.x] = GLINT
        if f == 2 or f == 5 then
          for _, dd in ipairs({ { -1, 0 }, { 1, 0 }, { 0, -1 }, { 0, 1 } }) do
            local nx, ny = shown.x + dd[1], shown.y + dd[2]
            if nx >= 0 and ny >= 0 and nx < w and ny < h then o[ny * w + nx] = RIME end
          end
        end
      end
    end
    for k, c in pairs(o) do
      img:drawPixel(k % w, k // w + f * h, pc.rgba(math.floor(clamp(c[1], 0, 255)), math.floor(clamp(c[2], 0, 255)), math.floor(clamp(c[3], 0, 255)), c[4] or 255))
    end
  end
  return img
end

-- The resonant crystal: one tall slim point, paler than a cluster, a pale vein down its heart, and a glint sliding up it over eight frames
local function resonantImage(kind)
  local lv = {}
  point(lv, 16, 15, 7.5, 5, 15, 0.0, { core = 6, litFace = 1, taper = 0.55 })
  -- Paler and clearer than a cluster: everything a step up, the dark edge kept for its outline
  for k, l in pairs(lv) do
    if l >= 2 then lv[k] = math.min(6, l + 1) end
  end
  -- Small foot points so it stands on its rock
  point(lv, 16, 15, 5.4, 2, 3, -0.3, { depth = 1 })
  point(lv, 16, 15, 10.6, 2, 2, 0.3, { depth = 1 })
  local frames = 8
  local img = newImage(16, 16 * frames)
  local R7 = RAMPS[kind]
  local WHITE = { 255, 255, 250 }
  for f = 0, frames - 1 do
    local gy = 13 - f * 2
    for y = 0, 15 do
      for x = 0, 15 do
        local l = lv[y * 16 + x]
        if l then
          local c = rgb(R7[l + 1])
          local dy = math.abs(y - gy)
          if f < 7 and l >= 2 then
            if dy == 0 then c = mixT(c, WHITE, 0.6) elseif dy == 1 then c = mixT(c, WHITE, 0.25) end
          end
          img:drawPixel(x, y + f * 16, pc.rgba(math.floor(c[1]), math.floor(c[2]), math.floor(c[3]), 255))
        end
      end
    end
  end
  return img
end

-- The singing crystal: one broad point two blocks tall, three faces lit left to right, a bright core rising through it and a couple of
-- small points at its foot. level 0 is its dim pulse, 2 its brightest, with the core and edges lit.
local function singingImage(kind, level)
  local W, H = 16, 32
  local R7 = RAMPS[kind]
  local img = newImage(W, H)
  local cx = 8.0
  local shift = level - 1
  local coreCol = rgb(R7[({ 5, 6, 7 })[level + 1]])
  local WHITE = { 255, 255, 250 }
  local body = {}
  for y = 1, 31 do
    local hw
    if y < 14 then hw = 0.5 + (y - 1) / 13 * 5.5
    elseif y >= 29 then hw = 6.5
    else hw = 6.0 end
    local x0 = math.ceil(cx - hw - 0.5 + 0.001)
    local x1 = math.floor(cx + hw - 0.5 - 0.001)
    if x1 < x0 then x0 = math.floor(cx); x1 = x0 end
    for x = x0, x1 do
      local u = (x + 0.5 - cx) / math.max(hw, 0.5)
      local l
      if x == x0 then l = 5
      elseif x == x1 then l = 1
      elseif u < -0.36 then l = 4
      elseif u < 0.36 then l = 3
      else l = 2 end
      -- Facet lines converging on the tip
      if x ~= x0 and x ~= x1 and (math.abs(u + 0.36) < 0.12 or math.abs(u - 0.36) < 0.12) and y > 3 then l = l + (u < 0 and 1 or -1) end
      if y <= 2 then l = 6 end
      if y >= 30 then l = l - 1 end
      body[y * W + x] = { l = l, u = u, x0 = x0, x1 = x1 }
    end
  end
  for k, b in pairs(body) do
    local x, y = k % W, k // W
    local l = b.l
    local edge = (x == b.x0 or x == b.x1)
    if not edge then l = l + shift end
    if level == 2 and edge then l = (x == b.x0) and 6 or 3 end
    if level == 0 and edge and x == b.x0 then l = 4 end
    local c = rgb(R7[clamp(l, 0, 6) + 1])
    -- The core: a bright column through the body, fading out toward the faces and the tip
    local cd = math.abs(x + 0.5 - cx)
    if y > 5 and y < 30 and not edge then
      local glow = 0
      if cd < 1.1 then glow = 0.9 elseif cd < 2.1 then glow = 0.5 end
      if y < 10 then glow = glow * (y - 5) / 5 end
      glow = glow * (0.65 + 0.175 * level)
      c = mixT(c, coreCol, glow)
      if level == 2 and cd < 1.1 and y % 5 ~= 0 then c = mixT(c, WHITE, 0.35) end
    end
    img:drawPixel(x, y, pc.rgba(math.floor(c[1]), math.floor(c[2]), math.floor(c[3]), 255))
  end
  -- Small points at the foot, outside the body
  local foot = {}
  point(foot, W, 31, 1.6, 3, 6, -0.3, { depth = 1, blunt = kind == "rubrum" and 0.5 or nil })
  point(foot, W, 31, 14.4, 3, 5, 0.3, { depth = 1, blunt = kind == "rubrum" and 0.5 or nil })
  for k, l in pairs(foot) do
    if not body[k] then
      local c = rgb(R7[clamp(l + shift, 0, 6) + 1])
      img:drawPixel(k % W, k // W, pc.rgba(c[1], c[2], c[3], 255))
    end
  end
  return img
end

local function crop(img, y0, h)
  local part = newImage(img.width, h)
  for y = 0, h - 1 do
    for x = 0, img.width - 1 do part:drawPixel(x, y, img:getPixel(x, y0 + y)) end
  end
  return part
end

-- Particles --------------------------------------------------------------------------------------------------------------

local function sparkle()
  local img = newImage(8, 8)
  local W = hexA("#FFFFFF")
  put(img, 3, 3, W)
  for _, p in ipairs({ { 3, 2 }, { 3, 4 }, { 2, 3 }, { 4, 3 } }) do put(img, p[1], p[2], W) end
  for _, p in ipairs({ { 3, 1 }, { 3, 5 }, { 1, 3 }, { 5, 3 } }) do put(img, p[1], p[2], withAlpha(W, 200)) end
  for _, p in ipairs({ { 3, 0 }, { 3, 6 }, { 0, 3 }, { 6, 3 } }) do put(img, p[1], p[2], withAlpha(W, 110)) end
  for _, p in ipairs({ { 2, 2 }, { 4, 2 }, { 2, 4 }, { 4, 4 } }) do put(img, p[1], p[2], withAlpha(W, 70)) end
  return img
end

local SHARD = ramp({ "#B4BECC", "#D8E0EA", "#FFFFFF" })
local SHARDS = {
  -- A thin sliver lying aslant
  { { 5, 1, 3 }, { 4, 2, 3 }, { 5, 2, 2 }, { 3, 3, 3 }, { 4, 3, 2 }, { 2, 4, 2 }, { 3, 4, 1 }, { 2, 5, 1 }, { 1, 6, 1 } },
  -- A triangular chip
  { { 3, 2, 3 }, { 3, 3, 3 }, { 4, 3, 2 }, { 2, 4, 3 }, { 3, 4, 2 }, { 4, 4, 2 }, { 2, 5, 2 }, { 3, 5, 1 }, { 4, 5, 1 }, { 5, 5, 1 } },
  -- A small rhomb
  { { 4, 2, 3 }, { 3, 3, 3 }, { 4, 3, 2 }, { 5, 3, 2 }, { 3, 4, 2 }, { 4, 4, 1 }, { 4, 5, 1 } },
}
local function shard(i)
  local img = newImage(8, 8)
  for _, p in ipairs(SHARDS[i]) do put(img, p[1], p[2], SHARD[p[3]]) end
  return img
end

-- Writing ----------------------------------------------------------------------------------------------------------------

save(smoothStone(201), "block", "nouveau_stone")
save(smoothStone(205), "block", "nouveau_stone_1")
save(stoneBricks(), "block", "nouveau_stone_bricks")
save(crackedBricks(), "block", "nouveau_stone_bricks_1")
save(chippedBricks(), "block", "nouveau_stone_bricks_2")
save(carvedBand(leafFlourish), "block", "carved_nouveau_stone")
save(carvedBand(budFlourish), "block", "carved_nouveau_stone_1")
save(carvedBand(spiralFlourish), "block", "carved_nouveau_stone_2")
save(carvedBand(lilyFlourish), "block", "carved_nouveau_stone_3")
save(pillarSide(), "block", "nouveau_stone_pillar_side")
save(pillarTop(), "block", "nouveau_stone_pillar_top")

save(bronze(261, false), "block", "green_bronze")
save(bronze(263, true), "block", "green_bronze_1")

save(canopyGlass(nil), "block", "canopy_glass")
save(canopyGlass(CANOPY_CRACKS), "block", "canopy_glass_cracked")
save(canopyPaneTop(), "block", "canopy_glass_pane_top")

save(mosaic(301, nil, 0.09), "block", "mosaic_tile")
save(mosaic(303, nil, 0.07), "block", "mosaic_tile_1")
save(mosaic(305, FLOWER, 0.03), "block", "mosaic_tile_2")
save(mosaic(307, TENDRIL, 0.03), "block", "mosaic_tile_3")
save(brokenMosaic(), "block", "broken_mosaic_tile")

save(rind(321), "block", "geode_rind")
save(rind(323), "block", "geode_rind_1")
save(rindBanded(), "block", "geode_rind_banded")

for _, kind in ipairs({ "azurium", "rubrum" }) do
  local cl = clusterLevels(kind)
  save(rampImage(cl, kind, 16, 16), "block", "geode_cluster_" .. kind)
  local habits = kind == "azurium" and { "clear", "searing", "still" } or { "searing", "still" }
  for _, habit in ipairs(habits) do
    local name = "geode_cluster_" .. kind .. "_" .. habit
    save(habitImage(habit, kind, cl, 16, 16), "block", name)
    if habit == "still" then saveMeta("block", name, 8) end
  end
  save(resonantImage(kind), "block", "resonant_crystal_" .. kind)
  saveMeta("block", "resonant_crystal_" .. kind, 3)
  for level = 0, 2 do
    local full = singingImage(kind, level)
    save(crop(full, 16, 16), "block", "singing_crystal_" .. kind .. "_lower_" .. level)
    save(crop(full, 0, 16), "block", "singing_crystal_" .. kind .. "_upper_" .. level)
  end
  save(rampImage(spikeLevels(kind), kind, 16, 16), "block", "crystal_spikes_" .. kind)
end

save(sparkle(), "particle", "geode_sparkle")
for i = 1, 3 do save(shard(i), "particle", "crystal_shard_" .. (i - 1)) end
print("geode textures drawn to " .. out)
