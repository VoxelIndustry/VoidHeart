-- Draws the Cap Mother's textures and its sprout's and spore's: a pallid villager-shaped host in a stained smock, its belly swollen through it, under a
-- charred crimson cap cracked with embers, smouldering along its rim and in its gills. cap_mother_glow.png lights the embers, its eyes and the pustules
-- on its belly, for an eyes layer that flickers. cap_sprout(.png, _glow.png) is a small cap like hers on a pale stem; cap_spore.png is a burning mote.
-- Run with Aseprite: --script-param "out=<folder>" --script this file.
-- Each box is painted where its texOffs unwraps it: top and bottom side by side, then right, front, left and back in a row.
local out = app.params["out"]
local pc = app.pixelColor

local function hash(x, y, seed)
  local n = (x * 73856093) ~ (y * 19349663) ~ (seed * 83492791)
  n = (n ~ (n >> 13)) * 1274126177
  return ((n ~ (n >> 16)) & 0xFFFF) / 0xFFFF
end

local function clamp(v) return math.max(0, math.min(255, math.floor(v + 0.5))) end

-- Charred crimson, dark to light
local CAP = { { 46, 12, 11 }, { 70, 18, 14 }, { 96, 26, 17 }, { 124, 36, 20 }, { 152, 50, 24 }, { 178, 72, 32 } }
local GILL = { { 34, 20, 16 }, { 50, 30, 22 }, { 68, 42, 28 }, { 86, 54, 34 } }
local SKIN = { { 92, 84, 66 }, { 110, 100, 78 }, { 128, 117, 92 }, { 146, 134, 106 }, { 162, 150, 120 } }
local ROBE = { { 42, 30, 23 }, { 56, 40, 29 }, { 70, 50, 35 }, { 86, 62, 43 }, { 100, 74, 51 } }
local TROUSERS = { { 36, 32, 36 }, { 47, 42, 47 }, { 58, 52, 57 }, { 69, 63, 68 } }
local HYPHA = { 140, 38, 36 }
local HYPHA_DARK = { 96, 26, 26 }
local CRACK = { 214, 92, 30 }
local CRACK_DARK = { 150, 52, 22 }
local SOCKET = { 20, 12, 10 }
local MOUTH = { 44, 22, 18 }
-- The glow's embers, dim to white-hot
local EMBER_DIM = { 120, 40, 10 }
local EMBER = { 220, 96, 24 }
local EMBER_LIGHT = { 255, 160, 60 }
local EMBER_WHITE = { 255, 222, 140 }

local function canvas(w, h)
  local img = Image(w, h, ColorMode.RGB)
  for y = 0, h - 1 do for x = 0, w - 1 do img:drawPixel(x, y, pc.rgba(0, 0, 0, 0)) end end
  return img
end

local img, glow

local function put(x, y, c) img:drawPixel(x, y, pc.rgba(c[1], c[2], c[3], 255)) end
local function lit(x, y, c) glow:drawPixel(x, y, pc.rgba(c[1], c[2], c[3], 255)) end

-- A face filled from a ramp, about two pixels in five a shade up or down, its top row lit and its bottom row darkened
local function face(x0, y0, w, h, ramp, base, seed, top, bottom)
  for y = y0, y0 + h - 1 do
    for x = x0, x0 + w - 1 do
      local r = hash(x, y, seed)
      local i = base
      if r < 0.2 then i = i - 1 elseif r > 0.8 then i = i + 1 end
      if top and y == y0 then i = i + 1 end
      if bottom and y == y0 + h - 1 then i = i - 1 end
      i = math.max(1, math.min(#ramp, i))
      put(x, y, ramp[i])
    end
  end
end

-- Every face of a box from one ramp, the top a shade lighter and the bottom a shade darker
local function box(u, v, w, h, d, ramp, base, seed)
  face(u + d, v, w, d, ramp, base + 1, seed, false, false)
  face(u + d + w, v, w, d, ramp, base - 1, seed + 1, false, false)
  face(u, v + d, d, h, ramp, base, seed + 2, true, true)
  face(u + d, v + d, w, h, ramp, base, seed + 3, true, true)
  face(u + d + w, v + d, d, h, ramp, base, seed + 4, true, true)
  face(u + d + w + d, v + d, w, h, ramp, base, seed + 5, true, true)
end

-- A crack wandering across a face along an angle, a pixel at a time, glowing
local function crack(x0, y0, w, h, sx, sy, length, seed, glowColor, angle)
  local fx, fy = sx + 0.5, sy + 0.5
  for i = 1, length do
    local x, y = math.floor(fx), math.floor(fy)
    if x < x0 or x >= x0 + w or y < y0 or y >= y0 + h then return end
    put(x, y, i % 3 == 0 and CRACK_DARK or CRACK)
    lit(x, y, (i % 4 == 0) and EMBER_LIGHT or glowColor)
    local turn = angle + (hash(x, y, seed + i) - 0.5) * 1.6
    fx = fx + math.cos(turn)
    fy = fy + math.sin(turn)
  end
end

-- A thread of crimson hyphae climbing a face from its top, branching now and then
local function hypha(x0, y0, w, h, sx, length, seed)
  local x, y = sx, y0
  for i = 1, length do
    if x < x0 or x >= x0 + w or y >= y0 + h then return end
    put(x, y, (i % 2 == 0) and HYPHA_DARK or HYPHA)
    local r = hash(x, y, seed + i)
    y = y + 1
    if r < 0.3 then x = x - 1 elseif r > 0.7 then x = x + 1 end
  end
end

-- The Cap Mother ----------------------------------------------------------------------------------------------------------------------------------------

img = canvas(128, 64)
glow = canvas(128, 64)

-- The cap: 22 x 4 x 22 at (0, 0)
box(0, 0, 22, 4, 22, CAP, 3, 10)
-- Its top, charred and cracked through to the embers, a few cracks from the middle out to the rim
for i = 0, 6 do
  local angle = i / 7 * math.pi * 2 + hash(i, 0, 11) * 0.6
  local sx = 22 + 11 + math.floor(math.cos(angle) * 3)
  local sy = 11 + math.floor(math.sin(angle) * 3)
  crack(22, 0, 22, 22, sx, sy, 7 + math.floor(hash(i, 1, 12) * 4), 13 + i * 17, EMBER, angle)
end
for i = 0, 18 do
  local x = 22 + math.floor(hash(i, 3, 14) * 22)
  local y = math.floor(hash(i, 4, 15) * 22)
  put(x, y, CAP[6])
end
-- Its gills underneath, run from the middle to the rim, smouldering between them
for y = 0, 21 do
  for x = 0, 21 do
    local dx, dy = x - 10.5, y - 10.5
    local angle = math.atan(dy, dx)
    local gill = math.floor((angle + math.pi) / (math.pi * 2) * 28) % 2 == 0
    local r = hash(x, y, 16)
    local c = gill and GILL[3] or GILL[1]
    if r > 0.85 then c = GILL[gill and 4 or 2] end
    put(44 + x, y, c)
    local far = math.sqrt(dx * dx + dy * dy)
    if not gill and far > 5 then
      lit(44 + x, y, far > 9 and EMBER or EMBER_DIM)
    end
  end
end
-- Its rim, charred darker, embers licking along its lower edge
for _, x0 in ipairs({ 0, 22, 44, 66 }) do
  face(x0, 22, 22, 4, CAP, 2, 17 + x0, true, false)
  for x = x0, x0 + 21 do
    local r = hash(x, 25, 18)
    if r < 0.55 then
      put(x, 25, r < 0.2 and CRACK or CRACK_DARK)
      lit(x, 25, r < 0.2 and EMBER_LIGHT or EMBER)
    end
    if hash(x, 24, 19) < 0.18 then
      put(x, 24, CRACK_DARK)
      lit(x, 24, EMBER_DIM)
    end
  end
end

-- The crown: 14 x 3 x 14 at (0, 26), hotter, its middle burnt through
box(0, 26, 14, 3, 14, CAP, 3, 30)
for y = 0, 13 do
  for x = 0, 13 do
    local dx, dy = x - 6.5, y - 6.5
    local far = math.sqrt(dx * dx + dy * dy)
    local r = hash(x, y, 31)
    if far < 3.2 then
      put(14 + x, 26 + y, r < 0.5 and CAP[1] or CAP[2])
      if r < 0.35 then lit(14 + x, 26 + y, far < 1.8 and EMBER_WHITE or EMBER_LIGHT) elseif r < 0.6 then lit(14 + x, 26 + y, EMBER) end
    elseif far < 4.5 and r < 0.3 then
      put(14 + x, 26 + y, CRACK)
      lit(14 + x, 26 + y, EMBER)
    end
  end
end
for _, x0 in ipairs({ 0, 14, 28, 42 }) do
  for x = x0, x0 + 13 do
    if hash(x, 42, 32) < 0.45 then
      put(x, 42, CRACK)
      lit(x, 42, EMBER)
    end
  end
end

-- The head: 8 x 10 x 8 at (88, 0), pallid, hyphae climbing down from the cap
box(88, 0, 8, 10, 8, SKIN, 3, 40)
for i, x0 in ipairs({ 88, 96, 104, 112 }) do
  hypha(x0, 8, 8, 10, x0 + 1 + math.floor(hash(i, 0, 41) * 6), 4 + math.floor(hash(i, 1, 42) * 4), 43 + i)
end
-- Its face: a heavy brow, sunken sockets with an ember in each, a slack mouth
local fx, fy = 96, 8
for x = fx, fx + 7 do put(x, fy + 3, SKIN[2]) end
for _, ex in ipairs({ 1, 5 }) do
  put(fx + ex, fy + 4, SOCKET)
  put(fx + ex + 1, fy + 4, SOCKET)
  put(fx + ex + (ex == 1 and 1 or 0), fy + 4, EMBER)
  lit(fx + ex + (ex == 1 and 1 or 0), fy + 4, EMBER_WHITE)
  put(fx + ex, fy + 5, SKIN[1])
  put(fx + ex + 1, fy + 5, SKIN[1])
end
for x = fx + 2, fx + 5 do put(x, fy + 8, MOUTH) end
put(fx + 1, fy + 7, SKIN[1])
put(fx + 6, fy + 7, SKIN[1])

-- The nose: 2 x 4 x 2 at (120, 0)
box(120, 0, 2, 4, 2, SKIN, 3, 50)
put(122, 5, SKIN[2])
put(123, 5, SKIN[2])

-- The body: 10 x 12 x 9 at (56, 26), a stained smock, fungus breaking through it
box(56, 26, 10, 12, 9, ROBE, 3, 60)
-- The smock's paler middle down its front and back, as a villager's robe has
for y = 35, 46 do
  for _, x in ipairs({ 69, 70, 88, 89 }) do
    put(x, y, ROBE[(hash(x, y, 61) < 0.3) and 4 or 5])
  end
end
-- Crimson growth bursting through the cloth in patches
for i = 0, 9 do
  local x = 56 + math.floor(hash(i, 0, 62) * 38)
  local y = 35 + math.floor(hash(i, 1, 63) * 12)
  for dy = 0, 1 do
    for dx = 0, 1 do
      if hash(x + dx, y + dy, 64) < 0.7 and x + dx < 94 and y + dy < 47 then put(x + dx, y + dy, (dx + dy) % 2 == 0 and HYPHA or HYPHA_DARK) end
    end
  end
end
-- A cord round the waist
for x = 56, 93 do put(x, 43, ROBE[1]) end

-- The belly: 8 x 6 x 2 at (94, 26), skin stretched taut, veined, a few glowing pustules
box(94, 26, 8, 6, 2, SKIN, 4, 70)
for i = 0, 3 do hypha(96, 28, 8, 6, 96 + math.floor(hash(i, 0, 71) * 8), 4, 72 + i) end
for _, p in ipairs({ { 98, 30 }, { 101, 29 }, { 102, 32 } }) do
  put(p[1], p[2], CRACK)
  lit(p[1], p[2], EMBER_LIGHT)
end

-- The arms: 4 x 11 x 4 at (94, 34), the smock's sleeves over the upper arm, bare skin below
box(94, 34, 4, 11, 4, SKIN, 3, 80)
for _, x0 in ipairs({ 94, 98, 102, 106 }) do face(x0, 38, 4, 4, ROBE, 3, 81 + x0, true, false) end
face(98, 34, 4, 4, ROBE, 3, 82, false, false)
for _, x0 in ipairs({ 94, 98, 102, 106 }) do hypha(x0, 42, 4, 7, x0 + math.floor(hash(x0, 0, 83) * 4), 3, 84) end

-- The legs: 4 x 9 x 4 at (110, 34)
box(110, 34, 4, 9, 4, TROUSERS, 2, 90)
for _, x0 in ipairs({ 110, 114, 118, 122 }) do
  for x = x0, x0 + 3 do put(x, 46, TROUSERS[1]) end
end

img:saveAs(out .. "/cap_mother.png")
glow:saveAs(out .. "/cap_mother_glow.png")

-- A sprout ------------------------------------------------------------------------------------------------------------------------------------------------

img = canvas(32, 32)
glow = canvas(32, 32)
-- The stem: 2 x 5 x 2 at (0, 0)
box(0, 0, 2, 5, 2, SKIN, 4, 100)
-- The cap: 6 x 3 x 6 at (0, 8)
box(0, 8, 6, 3, 6, CAP, 4, 110)
for _, p in ipairs({ { 7, 9 }, { 10, 10 }, { 8, 12 }, { 11, 13 } }) do
  put(p[1], p[2], CRACK)
  lit(p[1], p[2], EMBER_LIGHT)
end
for y = 8, 13 do
  for x = 12, 17 do
    local edge = x == 12 or x == 17 or y == 8 or y == 13
    put(x, y, edge and GILL[2] or GILL[(x + y) % 2 == 0 and 3 or 1])
    lit(x, y, edge and EMBER or ((x + y) % 2 == 0 and EMBER_LIGHT or EMBER_DIM))
  end
end
for x = 0, 23 do
  if hash(x, 16, 111) < 0.6 then
    put(x, 16, CRACK)
    lit(x, 16, EMBER)
  end
end
img:saveAs(out .. "/cap_sprout.png")
glow:saveAs(out .. "/cap_sprout_glow.png")

-- A spore in flight -----------------------------------------------------------------------------------------------------------------------------------------

img = canvas(16, 16)
for y = 0, 15 do
  for x = 0, 15 do
    local dx, dy = x - 7.5, y - 7.5
    local far = math.sqrt(dx * dx + dy * dy) + (hash(x, y, 120) - 0.5) * 0.8
    if far < 2 then
      img:drawPixel(x, y, pc.rgba(EMBER_WHITE[1], EMBER_WHITE[2], EMBER_WHITE[3], 255))
    elseif far < 3.5 then
      img:drawPixel(x, y, pc.rgba(EMBER_LIGHT[1], EMBER_LIGHT[2], EMBER_LIGHT[3], 255))
    elseif far < 5 then
      img:drawPixel(x, y, pc.rgba(EMBER[1], EMBER[2], EMBER[3], 200))
    elseif far < 6.5 then
      img:drawPixel(x, y, pc.rgba(EMBER_DIM[1], EMBER_DIM[2], EMBER_DIM[3], 110))
    end
  end
end
img:saveAs(out .. "/cap_spore.png")
