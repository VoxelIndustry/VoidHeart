-- Draws the Cantor's texture: a tall Fallen in its dark hooded robe under a choir cope of oxblood wool, the cope's orphreys and mantle hem worked in
-- tarnished gold thread, a gold morse with a dull red stone at its chest. Its skull is the Fallen's grey bone; its hymnal is boarded in pale bone over
-- yellowed pages of dark neumes and red rubrics; its staff is dark wood under a tarnished silver knop.
-- Run with Aseprite: --script-param "out=<folder>" --script this file. Writes cantor.png.
-- Each box of CantorModel is painted where its texOffs unwraps it: top and bottom side by side, then right, front, left and back in a row.
local out = app.params["out"]
local pc = app.pixelColor
local W, H = 128, 128

local function hash(x, y, seed)
  local n = (x * 73856093) ~ (y * 19349663) ~ (seed * 83492791)
  n = (n ~ (n >> 13)) * 1274126177
  return ((n ~ (n >> 16)) & 0xFFFF) / 0xFFFF
end

local function clamp(v) return math.max(0, math.min(255, math.floor(v + 0.5))) end
local function shade(c, d) return { clamp(c[1] + d), clamp(c[2] + d), clamp(c[3] + d) } end
local function mix(a, b, t) return { clamp(a[1] + (b[1] - a[1]) * t), clamp(a[2] + (b[2] - a[2]) * t), clamp(a[3] + (b[3] - a[3]) * t) } end

-- The Fallen's own robe and bone, as the Elder wears them
local ROBE = { 44, 36, 48 }
local ROBE_DARK = { 36, 28, 41 }
local ROBE_DEEP = { 27, 21, 32 }
local BONE = { 90, 89, 98 }
local BONE_DARK = { 69, 70, 75 }
local SOCKET = { 8, 6, 10 }
-- The cope
local WOOL = { 78, 26, 36 }
local WOOL_DARK = { 54, 18, 27 }
local GOLD = { 140, 112, 56 }
local GOLD_DARK = { 96, 76, 38 }
local GOLD_LIGHT = { 184, 150, 82 }
local STONE = { 112, 30, 34 }
-- The hymnal and staff
local BOARD = { 184, 174, 150 }
local BOARD_DARK = { 146, 136, 114 }
local PAGE = { 206, 194, 162 }
local INK = { 70, 58, 46 }
local RUBRIC = { 128, 40, 38 }
local STAFF = { 58, 42, 32 }
local STAFF_DARK = { 40, 28, 22 }
local SILVER = { 122, 122, 132 }
local SILVER_LIGHT = { 160, 160, 170 }

local img = Image(W, H, ColorMode.RGB)
for y = 0, H - 1 do for x = 0, W - 1 do img:drawPixel(x, y, pc.rgba(0, 0, 0, 0)) end end
local function put(x, y, c) if x >= 0 and x < W and y >= 0 and y < H then img:drawPixel(x, y, pc.rgba(c[1], c[2], c[3], 255)) end end
local function get(x, y) local c = img:getPixel(x, y) return { pc.rgbaR(c), pc.rgbaG(c), pc.rgbaB(c) } end
local function painted_at(x, y) return pc.rgbaA(img:getPixel(x, y)) > 0 end

local function fill(x0, y0, w, h, c, seed, spread)
  spread = spread or 6
  for y = y0, y0 + h - 1 do
    for x = x0, x0 + w - 1 do
      local d = 0
      local r = hash(x, y, seed)
      if r < 0.2 then d = -spread elseif r > 0.8 then d = spread - 1 end
      put(x, y, shade(c, d))
    end
  end
end

-- The faces of a box at u, v as { x, y, w, h } by name
local function faces(u, v, w, h, d)
  return {
    top = { u + d, v, w, d }, bottom = { u + d + w, v, w, d },
    right = { u, v + d, d, h }, front = { u + d, v + d, w, h }, left = { u + d + w, v + d, d, h }, back = { u + d + w + d, v + d, w, h },
  }
end

-- A box lit from above: top light, bottom dark, sides under the front, each upright face lit along its top row and darkened along its bottom
local function box(u, v, w, h, d, c, seed, spread)
  local f = faces(u, v, w, h, d)
  fill(f.top[1], f.top[2], f.top[3], f.top[4], shade(c, 10), seed, spread)
  fill(f.bottom[1], f.bottom[2], f.bottom[3], f.bottom[4], shade(c, -12), seed + 1, spread)
  fill(f.right[1], f.right[2], f.right[3], f.right[4], shade(c, -5), seed + 2, spread)
  fill(f.front[1], f.front[2], f.front[3], f.front[4], c, seed + 3, spread)
  fill(f.left[1], f.left[2], f.left[3], f.left[4], shade(c, -5), seed + 4, spread)
  fill(f.back[1], f.back[2], f.back[3], f.back[4], shade(c, -8), seed + 5, spread)
  if h > 1 then
    for x = u, u + 2 * (w + d) - 1 do
      put(x, v + d, shade(get(x, v + d), 8))
      put(x, v + d + h - 1, shade(get(x, v + d + h - 1), -10))
    end
  end
  return f
end

-- Rough wool: darker felted flecks and the odd moth hole gone black
local function wool(u, v, w, h, d, seed, base)
  local f = box(u, v, w, h, d, base or WOOL, seed, 5)
  for x = u, u + 2 * (w + d) - 1 do
    for y = v, v + d + h - 1 do
      if painted_at(x, y) then
        local c = get(x, y)
        if hash(x, y, seed + 9) < 0.12 then put(x, y, mix(c, WOOL_DARK, 0.6)) end
        if hash(x, y, seed + 11) < 0.012 then put(x, y, ROBE_DEEP) end
      end
    end
  end
  return f
end

-- Robe cloth, with long folds running down it
local function robe(u, v, w, h, d, seed)
  local f = box(u, v, w, h, d, ROBE, seed, 4)
  for _, name in ipairs({ "right", "front", "left", "back" }) do
    local r = f[name]
    for x = r[1], r[1] + r[3] - 1 do
      local fold = hash(x, 3, seed + 17)
      for y = r[2], r[2] + r[4] - 1 do
        local c = get(x, y)
        if fold < 0.25 then c = mix(c, ROBE_DEEP, 0.45) elseif fold > 0.85 then c = shade(c, 6) end
        put(x, y, c)
      end
    end
  end
  return f
end

-- A band of gold thread: a running vine of darker stitches, a lit edge, the gold rubbed dull here and there
local function orphrey_band(x0, y0, w, h, seed)
  for y = y0, y0 + h - 1 do
    for x = x0, x0 + w - 1 do
      local c = GOLD
      local r = hash(x, y, seed)
      if r < 0.15 then c = GOLD_DARK elseif r > 0.9 then c = GOLD_LIGHT end
      -- A vine: a stitch every other row, swaying across the band
      local sway = math.floor((math.sin(y * 0.9) + 1) * 0.5 * (w - 1) + 0.5)
      if w > 1 and x - x0 == sway and y % 2 == 0 then c = GOLD_DARK end
      if hash(x, y, seed + 3) < 0.05 then c = mix(c, WOOL_DARK, 0.5) end
      put(x, y, c)
    end
  end
end

-- Head ------------------------------------------------------------------------------------------------------------------------------------
-- Skull, 7x5x7 at 0,0
do
  local f = box(0, 0, 7, 5, 7, BONE, 11, 5)
  local fr = f.front
  -- Two deep sockets and the nose hollow; the teeth sit on the jaw
  for _, s in ipairs({ { 1, 1 }, { 4, 1 } }) do
    put(fr[1] + s[1], fr[2] + s[2], SOCKET)
    put(fr[1] + s[1] + 1, fr[2] + s[2], SOCKET)
    put(fr[1] + s[1], fr[2] + s[2] + 1, SOCKET)
    put(fr[1] + s[1] + 1, fr[2] + s[2] + 1, mix(SOCKET, BONE_DARK, 0.4))
  end
  put(fr[1] + 3, fr[2] + 3, SOCKET)
  -- The upper teeth along its bottom row
  for x = 1, 5 do put(fr[1] + x, fr[2] + 4, (x % 2 == 0) and shade(BONE, 18) or BONE_DARK) end
  -- Cracks across the crown
  for i = 0, 3 do put(f.top[1] + 2 + i, f.top[2] + 1 + (i % 2), BONE_DARK) end
end
-- Jaw, 6x2x6 at 0,12: lower teeth over the dark of its open mouth
do
  local f = box(0, 12, 6, 2, 6, BONE_DARK, 13, 4)
  local fr = f.front
  for x = 0, 5 do put(fr[1] + x, fr[2], (x % 2 == 1) and shade(BONE, 14) or BONE_DARK) end
  -- Inside of the mouth, seen from over the jaw when it drops
  fill(f.top[1], f.top[2], f.top[3], f.top[4], SOCKET, 14, 2)
  for x = 0, 5 do put(f.top[1] + x, f.top[2] + 5, shade(BONE, 10)) end
end
-- Hood: top, sides and back of the robe's cloth, its rim lined in the cope's gold
robe(28, 0, 10, 1, 11, 21)
do
  local f = robe(70, 0, 1, 9, 11, 23)
  -- The hood's opening edge, toward the face
  for y = f.right[2], f.right[2] + f.right[4] - 1 do put(f.right[1], y, GOLD_DARK) end
  for y = f.left[2], f.left[2] + f.left[4] - 1 do put(f.left[1] + f.left[3] - 1, y, GOLD_DARK) end
  for y = f.front[2], f.front[2] + f.front[4] - 1 do put(f.front[1], y, GOLD) end
end
do
  local f = faces(28, 0, 10, 1, 11)
  -- The top's front rim
  for x = f.top[1], f.top[1] + f.top[3] - 1 do put(x, f.top[2], GOLD_DARK) end
  for x = f.front[1], f.front[1] + f.front[3] - 1 do put(x, f.front[2], GOLD) end
end
robe(94, 0, 10, 9, 1, 25)
robe(94, 10, 8, 8, 1, 27)

-- Robe -----------------------------------------------------------------------------------------------------------------------------------
robe(0, 20, 14, 4, 8, 31)
robe(44, 20, 11, 13, 7, 33)
do
  local f = robe(0, 32, 13, 16, 9, 35)
  -- A frayed hem
  for _, name in ipairs({ "right", "front", "left", "back" }) do
    local r = f[name]
    for x = r[1], r[1] + r[3] - 1 do
      put(x, r[2] + r[4] - 1, ROBE_DEEP)
      if hash(x, 1, 37) < 0.4 then put(x, r[2] + r[4] - 2, ROBE_DEEP) end
    end
  end
end
-- Hem strips, 4x6x0 at 80,20, front face only: rags, torn at the bottom
do
  for y = 0, 5 do
    for x = 0, 7 do
      local c = shade(ROBE_DARK, (hash(x, y, 41) < 0.3) and -5 or 0)
      if y == 5 and hash(x, y, 43) < 0.5 then c = ROBE_DEEP end
      put(80 + x, 20 + y, c)
    end
  end
end
-- Sleeves, forearms, hands, fingers and feet: robe and bare bone
robe(88, 20, 5, 12, 5, 45)
do
  local f = faces(88, 20, 5, 12, 5)
  -- The cuff, edged in gold where the cope's thread was turned back
  for x = 88, 88 + 2 * (5 + 5) - 1 do put(x, f.front[2] + f.front[4] - 1, GOLD_DARK) end
end
box(108, 20, 2, 10, 2, BONE_DARK, 47, 4)
box(116, 20, 3, 2, 3, BONE_DARK, 49, 4)
box(116, 25, 1, 4, 1, BONE, 51, 4)
box(88, 37, 3, 2, 5, BONE_DARK, 53, 4)

-- Cope -----------------------------------------------------------------------------------------------------------------------------------
-- Back, 15x27x1 at 0,57: oxblood wool with a broad gold hem and a hood-shield of gold at its top
do
  local f = wool(0, 57, 15, 27, 1, 61)
  for _, name in ipairs({ "front", "back" }) do
    local r = f[name]
    orphrey_band(r[1], r[2] + r[4] - 3, r[3], 2, 63)
  end
  -- The shield hung under the hood, on its outward face
  local r = f.back
  for y = 0, 7 do
    local half = math.floor(5 - y * 0.6)
    for x = -half, half do
      local c = (math.abs(x) == half or y == 0) and GOLD or WOOL_DARK
      if math.abs(x) < half and y > 0 and hash(x, y, 65) < 0.2 then c = mix(WOOL_DARK, GOLD_DARK, 0.5) end
      put(r[1] + 7 + x, r[2] + 1 + y, c)
    end
  end
  -- A cross worked in the shield
  for y = 2, 5 do put(r[1] + 7, r[2] + 1 + y, GOLD_LIGHT) end
  for x = -1, 1 do put(r[1] + 7 + x, r[2] + 3, GOLD_LIGHT) end
end
-- Orphreys down the front, 2x27x1 at 32,57: gold thread over all their faces
do
  local f = faces(32, 57, 2, 27, 1)
  for _, name in ipairs({ "top", "bottom", "right", "front", "left", "back" }) do
    local r = f[name]
    orphrey_band(r[1], r[2], r[3], r[4], 67 + #name)
  end
  -- Saints' roundels stitched down the band, one every few blocks
  local r = f.front
  for y = 4, r[4] - 3, 7 do
    put(r[1], r[2] + y, GOLD_LIGHT)
    put(r[1] + 1, r[2] + y, GOLD_LIGHT)
    put(r[1], r[2] + y + 1, WOOL_DARK)
    put(r[1] + 1, r[2] + y + 1, WOOL_DARK)
  end
end
-- Mantle over the shoulders, 16x3x10 at 38,57: wool with a gold hem along its bottom edge
do
  local f = wool(38, 57, 16, 3, 10, 71)
  for _, name in ipairs({ "right", "front", "left", "back" }) do
    local r = f[name]
    orphrey_band(r[1], r[2] + r[4] - 1, r[3], 1, 73)
  end
end
-- Morse, 3x3x1 at 28,12: gold clasp, a dull red stone in its middle
do
  local f = box(28, 12, 3, 3, 1, GOLD, 75, 8)
  local r = f.front
  put(r[1] + 1, r[2] + 1, STONE)
  put(r[1], r[2], GOLD_LIGHT)
end

-- Staff ----------------------------------------------------------------------------------------------------------------------------------
do
  local f = box(90, 57, 1, 38, 1, STAFF, 81, 5)
  for _, name in ipairs({ "right", "front", "left", "back" }) do
    local r = f[name]
    for y = r[2], r[2] + r[4] - 1 do
      if hash(1, y, 83) < 0.2 then put(r[1], y, STAFF_DARK) end
    end
    -- A silver ferrule at its foot
    put(r[1], r[2] + r[4] - 1, SILVER)
    put(r[1], r[2] + r[4] - 2, SILVER)
  end
end
do
  local f = box(94, 57, 3, 4, 3, SILVER, 85, 8)
  for _, name in ipairs({ "right", "front", "left", "back" }) do
    local r = f[name]
    put(r[1] + 1, r[2] + 1, SILVER_LIGHT)
    for x = r[1], r[1] + r[3] - 1 do put(x, r[2] + 2, mix(SILVER, ROBE_DEEP, 0.4)) end
  end
end

-- Hymnal ---------------------------------------------------------------------------------------------------------------------------------
-- Each leaf, 5x1x7 at 0,85: its top is a page of neumes on staves with a red initial, its bottom and edges the bone board
do
  local f = box(0, 85, 5, 1, 7, BOARD, 91, 6)
  local t = f.top
  fill(t[1], t[2], t[3], t[4], PAGE, 93, 5)
  for y = 1, t[4] - 2, 2 do
    for x = 0, t[3] - 1 do
      if hash(x, y, 95) < 0.55 then put(t[1] + x, t[2] + y, INK) end
    end
  end
  put(t[1] + 3, t[2] + 1, RUBRIC)
  put(t[1] + 3, t[2] + 2, RUBRIC)
  local b = f.bottom
  fill(b[1], b[2], b[3], b[4], BOARD, 97, 6)
  -- The board is carved bone: a raised frame and knuckle-like bosses
  for x = 0, b[3] - 1 do put(b[1] + x, b[2], BOARD_DARK) put(b[1] + x, b[2] + b[4] - 1, BOARD_DARK) end
  for y = 0, b[4] - 1 do put(b[1], b[2] + y, BOARD_DARK) put(b[1] + b[3] - 1, b[2] + y, BOARD_DARK) end
  put(b[1] + 2, b[2] + 3, shade(BOARD, 16))
  put(b[1] + 2, b[2] + 1, BOARD_DARK)
  put(b[1] + 2, b[2] + 5, BOARD_DARK)
  -- Page edges along the sides, under a bone rim
  for _, name in ipairs({ "right", "front", "left", "back" }) do
    local r = f[name]
    for x = r[1], r[1] + r[3] - 1 do put(x, r[2], mix(PAGE, BOARD_DARK, 0.3)) end
  end
end

img:saveAs(out .. "/cantor.png")
print("wrote " .. out .. "/cantor.png")
