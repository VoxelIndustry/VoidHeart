-- Draws what a Changeling's graft lays over its host and the bud it looks with, into textures/entity/overgrowth.
-- Params: out=<folder>
local pc = app.pixelColor
local out = app.params["out"]
local seed = 7
local function rnd(n) seed = (seed * 1103515245 + 12345) % 2147483648; return math.floor(seed / 65536) % n end
local function hex(s) return pc.rgba(tonumber(s:sub(1,2),16), tonumber(s:sub(3,4),16), tonumber(s:sub(5,6),16), 255) end

-- Pale roots under a hide: lit along the top, darkening as they run out
local ROOT = { hex("B8AE82"), hex("A0966B"), hex("877D57") }

local function put(img, x, y, c) if x >= 0 and y >= 0 and x < img.width and y < img.height then img:drawPixel(x, y, c) end end

-- A root through points on one face, each pixel joined to the last by a side, never a corner, or it reads as a net
local function root(img, face, points, faded)
  local laid = {}
  local x, y = points[1][1], points[1][2]
  laid[1] = { x, y }
  for i = 2, #points do
    local tx, ty = points[i][1], points[i][2]
    while x ~= tx or y ~= ty do
      local dx, dy = tx - x, ty - y
      if math.abs(dx) > math.abs(dy) then x = x + (dx > 0 and 1 or -1) else y = y + (dy > 0 and 1 or -1) end
      laid[#laid + 1] = { x, y }
    end
  end
  for i, p in ipairs(laid) do
    local along = faded and i / #laid or 0
    put(img, p[1], p[2], along > 0.7 and ROOT[3] or along > 0.35 and ROOT[2] or ROOT[1])
  end
 end

local LEG = { 0, 20, 16, 12 }

-- A cow: its back runs neck to rump down u 50 to 61, each flank from its dorsal edge
do
  local img = Image(64, 64, ColorMode.RGB)
  local back, east, west, crown, front = { 50, 14, 12, 18 }, { 40, 14, 10, 18 }, { 18, 14, 10, 18 }, { 6, 0, 8, 6 }, { 6, 6, 8, 8 }
  root(img, back, { { 55, 17 }, { 54, 20 }, { 55, 23 }, { 53, 26 }, { 54, 30 } }, true)
  root(img, back, { { 55, 18 }, { 50, 20 } })
  root(img, back, { { 57, 18 }, { 58, 21 }, { 61, 23 } })
  root(img, back, { { 56, 16 }, { 56, 14 } })
  root(img, east, { { 49, 20 }, { 48, 18 }, { 46, 19 }, { 44, 17 }, { 42, 18 }, { 40, 16 } }, true)
  root(img, east, { { 47, 19 }, { 46, 22 }, { 47, 24 }, { 44, 27 }, { 42, 26 } }, true)
  root(img, west, { { 18, 23 }, { 20, 21 }, { 21, 22 }, { 23, 19 }, { 25, 18 }, { 27, 16 } }, true)
  root(img, west, { { 20, 22 }, { 21, 25 }, { 23, 26 }, { 24, 29 } }, true)
  -- Down the outside of the legs
  root(img, LEG, { { 1, 20 }, { 2, 24 }, { 2, 28 } }, true)
  root(img, LEG, { { 9, 20 }, { 10, 25 } }, true)
  -- Over its crown to its eyes
  root(img, crown, { { 9, 0 }, { 9, 2 }, { 7, 3 }, { 7, 5 } }, true)
  root(img, crown, { { 11, 0 }, { 12, 2 }, { 12, 5 } }, true)
  for _, x in ipairs({ 7, 12 }) do put(img, x, 6, ROOT[3]); put(img, x, 7, ROOT[3]) end
  img:saveAs(out .. "/changeling_cow_roots.png")
end
-- Its shut eyes, apart from the roots so that they can open
local function cow(name, lid, lash)
  local img = Image(64, 64, ColorMode.RGB)
  for _, x in ipairs({ 6, 7, 12, 13 }) do put(img, x, 8, lid); put(img, x, 9, lash) end
  img:saveAs(out .. "/changeling_cow_lids_" .. name .. ".png")
end
cow("normal", hex("595046"), hex("15100C"))
cow("warm", hex("954C37"), hex("3A130C"))
cow("cold", hex("A35E2C"), hex("3E1E10"))

-- A villager: over the shoulders and back of its robe, up its neck to its eyes, and out along its hands
do
  seed = 11
  local img = Image(64, 64, ColorMode.RGB)
  local robe, shoulders, right, left = { 20, 44, 8, 20 }, { 6, 38, 8, 6 }, { 0, 44, 6, 20 }, { 14, 44, 6, 20 }
  local nape, headRight, headLeft, face = { 24, 8, 8, 10 }, { 0, 8, 8, 10 }, { 16, 8, 8, 10 }, { 8, 8, 8, 10 }
  root(img, robe, { { 23, 45 }, { 22, 49 }, { 23, 53 }, { 22, 57 }, { 22, 60 } }, true)
  root(img, robe, { { 25, 45 }, { 25, 50 }, { 26, 54 }, { 25, 58 } }, true)
  root(img, robe, { { 23, 47 }, { 20, 49 } })
  root(img, robe, { { 25, 46 }, { 27, 48 } })
  root(img, left, { { 19, 49 }, { 17, 50 }, { 15, 53 }, { 15, 56 } }, true)
  root(img, right, { { 0, 48 }, { 2, 49 }, { 4, 52 }, { 3, 55 } }, true)
  root(img, shoulders, { { 9, 38 }, { 8, 41 }, { 8, 43 } })
  root(img, shoulders, { { 11, 38 }, { 12, 40 }, { 12, 43 } })
  root(img, nape, { { 27, 17 }, { 26, 14 }, { 24, 13 } })
  root(img, nape, { { 28, 17 }, { 29, 14 }, { 31, 13 } })
  root(img, nape, { { 28, 15 }, { 27, 11 }, { 28, 9 } }, true)
  root(img, headLeft, { { 23, 13 }, { 20, 12 }, { 18, 14 }, { 16, 14 } })
  root(img, headRight, { { 0, 13 }, { 3, 13 }, { 5, 14 }, { 7, 14 } })
  root(img, headLeft, { { 20, 12 }, { 18, 10 } }, true)
  root(img, headRight, { { 3, 13 }, { 5, 11 } }, true)
  -- Down each arm to the hand
  root(img, { 44, 26, 16, 8 }, { { 46, 26 }, { 45, 29 }, { 46, 33 } }, true)
  root(img, { 44, 26, 16, 8 }, { { 50, 26 }, { 49, 30 }, { 50, 32 } }, true)
  put(img, 8, 14, ROOT[2]); put(img, 15, 14, ROOT[2])
  img:saveAs(out .. "/changeling_villager_roots.png")
  -- Shut eyes: skin, with the lashes' crease under it
  local lids = Image(64, 64, ColorMode.RGB)
  for _, x in ipairs({ 9, 10, 13, 14 }) do put(lids, x, 14, hex("A56B52")); put(lids, x, 15, hex("5A3426")) end
  lids:saveAs(out .. "/changeling_villager_lids.png")
end

-- A sheep, bare and in its fleece: over the fleece the roots run as they do over a hide, on its own sheet, as the fleece hides those under it
do
  local crown, back, east, west = { 8, 0, 6, 8 }, { 48, 14, 8, 16 }, { 42, 14, 6, 16 }, { 28, 14, 6, 16 }
  local function body(img)
    root(img, back, { { 51, 17 }, { 50, 19 }, { 50, 22 }, { 51, 25 }, { 51, 28 } }, true)
    root(img, back, { { 50, 21 }, { 48, 22 } })
    root(img, back, { { 52, 17 }, { 53, 20 }, { 55, 22 } })
    root(img, back, { { 52, 16 }, { 52, 14 } })
    root(img, east, { { 47, 18 }, { 45, 17 }, { 44, 15 }, { 43, 15 } }, true)
    root(img, east, { { 46, 17 }, { 45, 21 }, { 46, 24 }, { 44, 27 } }, true)
    root(img, west, { { 28, 19 }, { 30, 18 }, { 31, 20 }, { 33, 21 } }, true)
    root(img, west, { { 28, 23 }, { 29, 25 }, { 31, 26 } }, true)
  end
  local bare = Image(64, 32, ColorMode.RGB)
  body(bare)
  root(bare, crown, { { 10, 0 }, { 10, 3 }, { 9, 5 }, { 9, 7 } }, true)
  root(bare, crown, { { 12, 0 }, { 12, 4 }, { 13, 7 } }, true)
  for _, x in ipairs({ 9, 12 }) do put(bare, x, 8, ROOT[3]); put(bare, x, 9, ROOT[3]) end
  root(bare, LEG, { { 1, 20 }, { 2, 24 }, { 2, 28 } }, true)
  root(bare, LEG, { { 9, 20 }, { 10, 25 } }, true)
  bare:saveAs(out .. "/changeling_sheep_roots.png")

  local fleece = Image(64, 32, ColorMode.RGB)
  body(fleece)
  root(fleece, { 6, 0, 6, 6 }, { { 8, 0 }, { 8, 3 }, { 7, 5 } }, true)
  root(fleece, { 6, 0, 6, 6 }, { { 10, 0 }, { 10, 2 }, { 11, 5 } }, true)
  root(fleece, { 0, 20, 16, 6 }, { { 1, 20 }, { 2, 23 }, { 2, 25 } }, true)
  root(fleece, { 0, 20, 16, 6 }, { { 9, 20 }, { 10, 24 } }, true)
  fleece:saveAs(out .. "/changeling_sheep_fleece_roots.png")

  local lids = Image(64, 32, ColorMode.RGB)
  for _, x in ipairs({ 8, 9, 12, 13 }) do put(lids, x, 10, hex("5E4433")) end
  lids:saveAs(out .. "/changeling_sheep_lids.png")
end

-- A pig: over its hide, and again over the coat a cold one wears, which the others' models have no face for
do
  local img = Image(64, 64, ColorMode.RGB)
  for _, down in ipairs({ 0, 24 }) do
    local back, east, west = { 54, 16 + down, 10, 16 }, { 46, 16 + down, 8, 16 }, { 28, 16 + down, 8, 16 }
    local function over(face, points, faded)
      for _, point in ipairs(points) do point[2] = point[2] + down end
      root(img, face, points, faded)
    end
    over(back, { { 58, 18 }, { 57, 21 }, { 58, 24 }, { 56, 27 }, { 57, 30 } }, true)
    over(back, { { 58, 19 }, { 55, 20 }, { 54, 22 } })
    over(back, { { 60, 19 }, { 61, 22 }, { 63, 23 } })
    over(back, { { 59, 18 }, { 59, 16 } })
    over(east, { { 53, 22 }, { 51, 20 }, { 49, 20 }, { 47, 18 } }, true)
    over(east, { { 52, 21 }, { 51, 25 }, { 49, 28 } }, true)
    over(west, { { 28, 23 }, { 30, 21 }, { 32, 21 }, { 34, 18 } }, true)
    over(west, { { 29, 22 }, { 31, 26 }, { 32, 29 } }, true)
  end
  root(img, LEG, { { 1, 20 }, { 2, 24 } }, true)
  root(img, LEG, { { 9, 20 }, { 10, 23 } }, true)
  root(img, { 8, 0, 8, 8 }, { { 11, 0 }, { 11, 3 }, { 9, 5 }, { 9, 7 } }, true)
  root(img, { 8, 0, 8, 8 }, { { 13, 0 }, { 13, 4 }, { 14, 7 } }, true)
  for _, x in ipairs({ 9, 14 }) do put(img, x, 8, ROOT[3]); put(img, x, 9, ROOT[3]); put(img, x, 10, ROOT[3]) end
  img:saveAs(out .. "/changeling_pig_roots.png")
end
local function pig(name, lash)
  local img = Image(64, 64, ColorMode.RGB)
  for _, x in ipairs({ 8, 9, 14, 15 }) do put(img, x, 11, lash) end
  img:saveAs(out .. "/changeling_pig_lids_" .. name .. ".png")
end
pig("temperate", hex("8E423F"))
pig("warm", hex("64290F"))
pig("cold", hex("6A4238"))

-- A zombie: down its back and over its shirt from the nape, up to its eyes, and out along its arms
do
  local img = Image(64, 64, ColorMode.RGB)
  local back, nape = { 32, 20, 8, 12 }, { 24, 8, 8, 8 }
  root(img, back, { { 35, 21 }, { 34, 24 }, { 35, 27 }, { 34, 30 } }, true)
  root(img, back, { { 37, 21 }, { 37, 25 }, { 38, 28 } }, true)
  root(img, back, { { 35, 23 }, { 32, 24 } })
  root(img, back, { { 37, 22 }, { 39, 23 } })
  root(img, { 28, 20, 4, 12 }, { { 31, 24 }, { 29, 25 }, { 28, 28 } }, true)
  root(img, { 16, 20, 4, 12 }, { { 16, 23 }, { 18, 24 }, { 19, 27 } }, true)
  root(img, { 16, 16, 24, 4 }, { { 22, 19 }, { 22, 16 } })
  root(img, { 16, 16, 24, 4 }, { { 25, 19 }, { 25, 16 } })
  root(img, { 20, 20, 8, 12 }, { { 22, 20 }, { 22, 22 }, { 20, 24 }, { 21, 28 } }, true)
  root(img, { 20, 20, 8, 12 }, { { 25, 20 }, { 26, 22 }, { 26, 25 } }, true)
  root(img, nape, { { 27, 15 }, { 26, 13 }, { 24, 12 } })
  root(img, nape, { { 28, 15 }, { 29, 13 }, { 31, 12 } })
  root(img, nape, { { 28, 13 }, { 27, 10 }, { 28, 8 } }, true)
  root(img, { 16, 8, 8, 8 }, { { 23, 12 }, { 20, 11 }, { 18, 12 }, { 16, 12 } })
  root(img, { 0, 8, 8, 8 }, { { 0, 12 }, { 3, 12 }, { 5, 11 }, { 7, 12 } })
  root(img, { 16, 8, 8, 8 }, { { 20, 11 }, { 18, 9 } }, true)
  root(img, { 0, 8, 8, 8 }, { { 3, 12 }, { 5, 14 } }, true)
  put(img, 8, 12, ROOT[2]); put(img, 15, 12, ROOT[2])
  -- Down the back and the outside of each arm to the hand
  root(img, { 52, 20, 4, 12 }, { { 54, 20 }, { 53, 24 }, { 54, 30 } }, true)
  root(img, { 40, 20, 4, 12 }, { { 41, 20 }, { 42, 24 }, { 41, 28 } }, true)
  root(img, LEG, { { 1, 20 }, { 2, 23 }, { 1, 27 } }, true)
  img:saveAs(out .. "/changeling_zombie_roots.png")
  local lids = Image(64, 64, ColorMode.RGB)
  for _, x in ipairs({ 9, 10, 13, 14 }) do put(lids, x, 12, hex("567A44")); put(lids, x, 13, hex("26361C")) end
  lids:saveAs(out .. "/changeling_zombie_lids.png")
end

-- The collar and the bud, by box
local img = Image(64, 32, ColorMode.RGB)
local glow = Image(64, 32, ColorMode.RGB)
local function shade(ramp, k) return ramp[math.max(1, math.min(#ramp, k))] end
local HUSK = { hex("2F4A24"), hex("3F6530"), hex("55803A"), hex("6F9A46"), hex("8DB45A") }
local PALE = { hex("6E6545"), hex("8F8559"), hex("AFA574"), hex("C9C093"), hex("DDD6B0") }

-- One face: speckled by about a pixel in five, lit along its top row and darkened along its foot
local function panel(x, y, w, h, ramp, base)
  for j = 0, h - 1 do for i = 0, w - 1 do
    local k = base + (j == 0 and 1 or 0) - (j == h - 1 and h > 1 and 1 or 0)
    local r = rnd(10)
    if r == 0 then k = k + 1 elseif r == 1 then k = k - 1 end
    put(img, x + i, y + j, shade(ramp, k))
  end end
end
-- The six faces of a box as a model unwraps it: top, bottom, then right, front, left and back
local function box(u, v, w, h, d, ramp, base)
  panel(u + d, v, w, d, ramp, base + 1)
  panel(u + d + w, v, w, d, ramp, base - 1)
  panel(u, v + d, d, h, ramp, base)
  panel(u + d, v + d, w, h, ramp, base)
  panel(u + d + w, v + d, d, h, ramp, base)
  panel(u + d * 2 + w, v + d, w, h, ramp, base)
end
-- A petal's stretch: husk with a paler midrib and rim outside, its lining within, dark at the foot
local LINING = { hex("3A1420"), hex("571D2A"), hex("7A2B35"), hex("96403F") }
local function petal(u, v, w, d, base, tipped)
  box(u, v, w, 1, d, HUSK, base)
  for j = 0, d - 1 do
    local mid = u + d + math.floor(w / 2)
    if w % 2 == 1 then put(img, mid, v + j, shade(HUSK, base + 2)) end
    put(img, u + d, v + j, shade(HUSK, base - 1)); put(img, u + d + w - 1, v + j, shade(HUSK, base - 1))
  end
  panel(u + d + w, v, w, d, LINING, tipped and 3 or 2)
  if tipped then for i = 0, w - 1 do put(img, u + d + i, v + d - 1, hex("7A4A34")); put(img, u + d + i, v + d, hex("5E3228")) end end
end
petal(0, 0, 5, 4, 2, false); petal(18, 0, 3, 3, 3, false); petal(30, 0, 1, 2, 3, true)
petal(0, 5, 6, 4, 3, false); petal(20, 5, 4, 3, 4, false); petal(34, 5, 2, 1, 3, true)

-- The eye: a dull ball sunk in the dark, an amber iris round an upright slit
box(0, 10, 4, 4, 4, LINING, 1)
local ex, ey = 4, 14
local iris = { "RGGR", "GOKG", "GOKG", "RGGR" }
local INK = { R = "6B4A2A", G = "B3852F", O = "E6C878", K = "140D0A" }
for j = 0, 3 do for i = 0, 3 do
  local k = iris[j + 1]:sub(i + 1, i + 1)
  put(img, ex + i, ey + j, hex(INK[k]))
  if k == "G" or k == "O" then glow:drawPixel(ex + i, ey + j, hex(INK[k])) end
end end

-- The throat behind it, darker still
box(30, 10, 5, 5, 3, { hex("240C15"), hex("32111B"), hex("3A1420") }, 2)

-- The cup, scaled
box(16, 10, 4, 4, 3, HUSK, 2)
for j = 0, 3 do for i = 0, 13 do if (i + j * 2) % 4 == 0 then put(img, 16 + i, 13 + j, HUSK[1]) end end end
-- A sepal, narrowing to its tip
local SEPAL = { ".O.", "OLO", "OLO", "OLO", ".LO", ".O." }
for j = 0, 5 do for i = 0, 2 do
  local k = SEPAL[j + 1]:sub(i + 1, i + 1)
  if k ~= "." then put(img, 58 + i, j, k == "L" and HUSK[4] or HUSK[2]) end
end end

-- The collar, swollen, greening toward the stem and sore where it has split the hide
local CALLUS = { hex("5C5638"), hex("776F4A"), hex("928A5E"), hex("A99F70"), hex("BDB486") }
box(0, 18, 4, 3, 4, CALLUS, 3); box(16, 18, 3, 2, 3, CALLUS, 3); box(28, 18, 2, 1, 5, CALLUS, 3)
for i = 0, 3 do for j = 0, 3 do if rnd(3) > 0 then put(img, 4 + i, 18 + j, hex("7D8650")) end end end
for i = 0, 15 do if rnd(2) == 0 then put(img, i, 24, hex("5B2B33")) end end
for i = 0, 11 do if rnd(2) == 0 then put(img, 16 + i, 22, hex("5B2B33")) end end

img:saveAs(out .. "/changeling_bud.png")
glow:saveAs(out .. "/changeling_bud_glow.png")

-- The same bud dead: every texel dried to straw and bark by how light it was, its eye clouded
local DEAD = { hex("2E1E12"), hex("4A321C"), hex("694A28"), hex("8A6638"), hex("AB8650"), hex("C6A670") }
local withered = Image(64, 32, ColorMode.RGB)
for px in img:pixels() do
  local v = px()
  if pc.rgbaA(v) > 0 then
    local light = (pc.rgbaR(v) * 3 + pc.rgbaG(v) * 5 + pc.rgbaB(v)) / 9
    withered:drawPixel(px.x, px.y, shade(DEAD, 1 + math.floor(light / 34)))
  end
end
withered:saveAs(out .. "/changeling_bud_withered.png")
