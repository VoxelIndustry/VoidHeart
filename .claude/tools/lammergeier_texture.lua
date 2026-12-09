-- Draws the Lammergeier: lammergeier.png, a bearded vulture's skin for its 128x64 model, and lammergeier_shadow.png, the shadow of its spread wings cast on
-- the ground under it.
-- The bird: a cream head with a black mask from the eye to the beak, a red ring round a pale eye and a black beard; a rust-stained ruff and breast; a
-- slate back; long slate wings with pale feather shafts, lighter coverts along the leading edge and fingered tips; a dark wedge of a tail; feathered legs.
-- Run with Aseprite: --script-param "out=<folder>" --script this file.
-- Each box is painted where its texOffs unwraps it: top and bottom side by side, then right, front, left and back in a row.
local out = app.params["out"]
local pc = app.pixelColor

local function hash(x, y, seed)
  local n = (x * 73856093) ~ (y * 19349663) ~ (seed * 83492791)
  n = (n ~ (n >> 13)) * 1274126177
  return ((n ~ (n >> 16)) & 0xFFFF) / 0xFFFF
end

local BONE = { { 168, 156, 138 }, { 194, 182, 162 }, { 216, 206, 186 }, { 234, 226, 208 }, { 246, 240, 226 } }
local RUST = { { 116, 56, 30 }, { 146, 76, 40 }, { 174, 98, 52 }, { 198, 122, 70 }, { 216, 148, 96 } }
local SLATE = { { 34, 34, 40 }, { 48, 48, 56 }, { 64, 64, 72 }, { 84, 84, 92 }, { 108, 106, 112 } }
local COVERT = { { 70, 70, 78 }, { 92, 90, 98 }, { 116, 114, 120 }, { 140, 136, 138 } }
local SHAFT = { 172, 164, 150 }
local BLACK = { { 14, 12, 14 }, { 26, 24, 26 }, { 40, 36, 38 } }
local HORN = { { 84, 82, 78 }, { 112, 108, 100 }, { 142, 136, 126 } }
local EYE_RING = { 196, 40, 34 }
local EYE = { 236, 220, 160 }
local TALON = { 20, 18, 20 }
local FOOT = { { 86, 84, 86 }, { 110, 106, 106 } }

local function canvas(w, h)
  local img = Image(w, h, ColorMode.RGB)
  for y = 0, h - 1 do for x = 0, w - 1 do img:drawPixel(x, y, pc.rgba(0, 0, 0, 0)) end end
  return img
end

local img = canvas(128, 64)

local function put(x, y, c, a) img:drawPixel(x, y, pc.rgba(c[1], c[2], c[3], a or 255)) end
local function clear(x, y) img:drawPixel(x, y, pc.rgba(0, 0, 0, 0)) end

-- A shade picked from a ramp, about two pixels in five a shade up or down
local function shade(ramp, base, x, y, seed)
  local r = hash(x, y, seed)
  local i = base
  if r < 0.2 then i = i - 1 elseif r > 0.8 then i = i + 1 end
  return ramp[math.max(1, math.min(#ramp, i))]
end

local function faces(u, v, w, h, d)
  return {
    top = { u + d, v, w, d },
    bottom = { u + d + w, v, w, d },
    right = { u, v + d, d, h },
    front = { u + d, v + d, w, h },
    left = { u + d + w, v + d, d, h },
    back = { u + d + w + d, v + d, w, h },
  }
end

-- Paints one face with a function of its own column and row and its size. A box of fractional size samples every texel its face touches, so paint
-- out to them all
local function paint(r, fn)
  local x0, y0 = math.floor(r[1]), math.floor(r[2])
  local w, h = math.ceil(r[1] + r[3]) - x0, math.ceil(r[2] + r[4]) - y0
  for y = 0, h - 1 do
    for x = 0, w - 1 do
      fn(x0 + x, y0 + y, x, y, w, h)
    end
  end
end

-- A side lit along its top row and darkened along its bottom one
local function side(ramp, base, seed)
  return function(px, py, x, y, w, h)
    local i = base
    if y == 0 then i = i + 1 elseif y == h - 1 then i = i - 1 end
    put(px, py, shade(ramp, i, px, py, seed))
  end
end

-- Body 8x7x16 ---------------------------------------------------------------------------------------------------------
do
  local f = faces(0, 0, 8, 7, 16)
  -- Its back slate, streaked pale down the shafts of its mantle feathers
  paint(f.top, function(px, py, x, y)
    local c = shade(SLATE, 3, px, py, 11)
    if x % 3 == 1 and hash(x, y // 2, 12) > 0.45 then c = SHAFT end
    put(px, py, c)
  end)
  -- Its belly rust, paler toward the tail
  paint(f.bottom, function(px, py, x, y, w, h)
    put(px, py, shade(RUST, y > h * 0.6 and 4 or 3, px, py, 13))
  end)
  -- Its flanks rust under a slate back
  for _, name in ipairs({ "right", "left" }) do
    paint(f[name], function(px, py, x, y, w, h)
      if y <= 1 then put(px, py, shade(SLATE, y == 0 and 4 or 3, px, py, 14))
      elseif y == h - 1 then put(px, py, shade(RUST, 2, px, py, 15))
      else put(px, py, shade(RUST, 3 + (hash(x, y, 16) > 0.7 and 1 or 0), px, py, 15)) end
    end)
  end
  -- Its breast, under the ruff, deep rust; its rump slate
  paint(f.front, function(px, py, x, y, w, h) put(px, py, shade(RUST, y < 2 and 4 or 3, px, py, 17)) end)
  paint(f.back, side(SLATE, 3, 18))
end

-- Ruff 6x6x4, a stained collar ------------------------------------------------------------------------------------------
do
  local f = faces(48, 0, 6, 6, 4)
  for name, r in pairs(f) do
    paint(r, function(px, py, x, y, w, h)
      local base = 3
      if name == "top" then base = 4 elseif name == "bottom" then base = 2 end
      if y == h - 1 and name ~= "top" and name ~= "bottom" then base = 2 end
      -- Ragged pale tips where it meets the head
      if name ~= "top" and name ~= "bottom" and y == 0 and hash(x, y, 21) > 0.5 then
        put(px, py, shade(BONE, 4, px, py, 22))
      else
        put(px, py, shade(RUST, base, px, py, 23))
      end
    end)
  end
end

-- Head 5x5x5: cream, a black mask from the eye forward, a red ring round a pale eye ------------------------------------------
do
  local f = faces(68, 0, 5, 5, 5)
  for name, r in pairs(f) do
    paint(r, function(px, py, x, y, w, h)
      local base = name == "top" and 5 or (name == "bottom" and 3 or 4)
      if (name == "right" or name == "left") and y == h - 1 then base = 3 end
      put(px, py, shade(BONE, base, px, py, 31))
    end)
  end
  for _, name in ipairs({ "right", "left" }) do
    local r = f[name]
    -- The eye two columns in from the front, ringed red, and the mask running from it to the beak
    local front = name == "right" and r[3] - 1 or 0
    local step = name == "right" and -1 or 1
    local ex = r[1] + front + step * 2
    local ey = r[2] + 1
    for i = 0, 2 do put(r[1] + front + step * i, ey + 1, BLACK[2]) end
    put(ex, ey, EYE)
    put(ex + step, ey, EYE_RING)
    put(ex - step, ey, EYE_RING)
    put(ex, ey - 1, EYE_RING)
    put(r[1] + front, ey, BLACK[1])
  end
  -- Black bristles over the front, round where the beak sinks in
  paint(f.front, function(px, py, x, y, w, h)
    if y >= 2 and x >= 1 and x <= 3 then put(px, py, BLACK[2]) end
  end)
end

-- Beak 2x2x4, horn grey, its hooked tip dark; beard 2x2x1, black bristles -------------------------------------------------
do
  local f = faces(88, 0, 2, 2, 4.2)
  for name, r in pairs(f) do
    paint(r, side(HORN, name == "top" and 3 or 2, 41))
  end
  paint(f.front, function(px, py) put(px, py, BLACK[2]) end)
  local b = faces(100, 0, 2.2, 2.4, 1.1)
  for _, r in pairs(b) do
    paint(r, function(px, py, x, y) put(px, py, shade(BLACK, 2, px, py, 42)) end)
  end
end

-- Tail 9x1x13, a long diamond: widest at its middle, where it leaves the rump, and pointed at both ends. Its edges are opaque only where the diamond reaches
-- them, at their middles, so they bridge no cut-out corner whichever way they run
do
  local W, D = 9, 13
  local function inside(x, y) return math.abs(x - (W - 1) / 2) / (W / 2) + math.abs(y - (D - 1) / 2) / (D / 2) <= 1 end
  local f = faces(0, 46, W, 1, D)
  for _, name in ipairs({ "top", "bottom" }) do
    paint(f[name], function(px, py, x, y)
      if not inside(x, y) then clear(px, py) return end
      local c = shade(SLATE, name == "top" and 3 or 2, px, py, 51)
      if x == (W - 1) / 2 then c = name == "top" and SLATE[5] or SLATE[1] end
      put(px, py, c)
    end)
  end
  paint(f.right, function(px, py, x) if x == (D - 1) / 2 then put(px, py, SLATE[2]) else clear(px, py) end end)
  paint(f.left, function(px, py, x) if x == (D - 1) / 2 then put(px, py, SLATE[2]) else clear(px, py) end end)
  paint(f.front, function(px, py, x) if x == (W - 1) / 2 then put(px, py, SLATE[2]) else clear(px, py) end end)
  paint(f.back, function(px, py, x) if x == (W - 1) / 2 then put(px, py, SLATE[2]) else clear(px, py) end end)
end

-- Wings: coverts along the leading edge, slate flight feathers with pale shafts, fingered tips ------------------------------------
local function wing(u, v, w, h, d, seed, fingers)
  local f = faces(u, v, w, h, d)
  -- The tip's primaries part beyond this share of its length, every other row of its odd depth a finger, so the pattern reads the same from either edge
  local PART = 0.45
  local function open(x, y, wd)
    return fingers and x / (wd - 1) > PART and y % 2 == 1
  end
  for _, name in ipairs({ "top", "bottom" }) do
    paint(f[name], function(px, py, x, y, wd, dd)
      if open(x, y, wd) then clear(px, py) return end
      local c
      if y < 2 and not fingers then
        c = shade(COVERT, name == "top" and 3 or 2, px, py, seed)
      else
        -- Feathers three pixels wide, each darker along its trailing side, a faint pale shaft down the middle on the upper side only
        local within = (x + (seed % 2)) % 3
        c = shade(SLATE, (name == "top" and 3 or 2) - (within == 2 and not fingers and 1 or 0), px, py, seed + 1)
        if name == "top" and within == 1 and y > 2 and not fingers and hash(x, y, seed + 2) > 0.35 then c = SLATE[5] end
        if fingers and name == "top" and x % 3 == 0 then c = SLATE[4] end
      end
      if y == dd - 1 and not fingers then c = SLATE[1] end
      put(px, py, c)
    end)
  end
  -- Its ends: a finger's end where a finger runs out, open between them
  for _, name in ipairs({ "right", "left" }) do
    paint(f[name], function(px, py, x, y)
      if fingers and x % 2 == 1 then clear(px, py) else put(px, py, SLATE[2]) end
    end)
  end
  for _, name in ipairs({ "front", "back" }) do
    paint(f[name], function(px, py) put(px, py, name == "back" and SLATE[1] or SLATE[3]) end)
  end
end

wing(0, 35, 14, 1, 10, 61, false)
wing(48, 24, 13, 1, 9, 63, false)
wing(48, 35, 10, 1, 7, 65, true)

-- Legs 2x4x2, feathered rust trousers; feet 3x1x3, grey with black talons ---------------------------------------------------
do
  local f = faces(100, 6, 2, 4, 2)
  for name, r in pairs(f) do paint(r, side(RUST, 3, 71)) end
  local g = faces(108, 6, 3, 1, 3.2)
  for name, r in pairs(g) do
    paint(r, function(px, py, x, y, w, h)
      if name == "front" then put(px, py, TALON) else put(px, py, shade(FOOT, 2, px, py, 72)) end
    end)
  end
end

img:saveAs(out .. "/lammergeier.png")

-- The shadow: spread wings seen from below, body down the middle, fingered tips and a wedge tail ------------------------------
local W, H = 64, 32
local shadow = canvas(W, H)
local function dark(x, y, a) shadow:drawPixel(x, y, pc.rgba(8, 8, 12, a)) end
for y = 0, H - 1 do
  for x = 0, W - 1 do
    local cx = math.abs(x + 0.5 - W / 2)
    local inside = false
    -- Wings: a band across, its leading edge straight, thinning toward the tips
    local span = cx / (W / 2)
    local front = 10 + span * 2
    local back = 21 - span * 5
    if y >= front and y <= back and span < 0.97 then inside = true end
    -- Fingered tips
    if span > 0.78 and span < 0.97 and (y % 3 == 0) then inside = false end
    -- Body and head
    if cx < 2.5 and y >= 4 and y <= 24 then inside = true end
    -- The wedge of the tail
    if y > 22 and y < 31 and cx < (31 - y) * 0.45 + 1 then inside = true end
    if inside then dark(x, y, 255) end
  end
end
-- A softer rim round it, so it lies on the ground rather than over it
local rim = {}
for y = 0, H - 1 do
  for x = 0, W - 1 do
    if pc.rgbaA(shadow:getPixel(x, y)) == 0 then
      local near = false
      for dy = -1, 1 do for dx = -1, 1 do
        local nx, ny = x + dx, y + dy
        if nx >= 0 and ny >= 0 and nx < W and ny < H and pc.rgbaA(shadow:getPixel(nx, ny)) == 255 then near = true end
      end end
      if near then rim[#rim + 1] = { x, y } end
    end
  end
end
for _, p in ipairs(rim) do dark(p[1], p[2], 110) end
shadow:saveAs(out .. "/lammergeier_shadow.png")
