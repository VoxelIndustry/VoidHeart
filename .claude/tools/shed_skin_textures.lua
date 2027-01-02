-- What a Shed Skin leaves bare and behind it, all but the seam on a player's 64x64 skin layout: the raw body of whoever is out of theirs, for wide and slim
-- arms; where the standing skin opens, read by shed_skin.fsh; and the reds of the seam down a bearer's back.
-- Run: Aseprite.exe -b --script-param "dir=src/main/resources/assets/voidheart/textures/entity/body" --script .claude/tools/shed_skin_textures.lua
local pc = app.pixelColor
local dir = app.params["dir"]

local function hex(h)
  return pc.rgba(tonumber(h:sub(1, 2), 16), tonumber(h:sub(3, 4), 16), tonumber(h:sub(5, 6), 16), 255)
end

local function hash(x, y, seed)
  local n = (x * 374761393 + y * 668265263 + seed * 1274126177) & 0xFFFFFFFF
  n = ((n ~ (n >> 13)) * 1274126177) & 0xFFFFFFFF
  return ((n ~ (n >> 16)) & 0xFFFF) / 65536
end

local function blank()
  local img = Image(64, 64, ColorMode.RGB)
  img:clear(pc.rgba(0, 0, 0, 0))
  return img
end

local FLESH = { hex("35101A"), hex("521924"), hex("6E2630"), hex("8A3438"), hex("A34B46") }
local GROOVE, TENDON, FASCIA = hex("240A12"), hex("B98A74"), hex("94625A")
local WHITE, PUPIL = hex("DCCDB6"), hex("160A0E")
local TEETH, GAP = { hex("CFC2A2"), hex("B4A584") }, hex("2A0C14")

-- Muscle running down a face, or across it, in bundles two or three pixels wide with a groove between, paling into tendon toward their ends
local function muscle(img, x0, y0, w, h, seed, across)
  local side, sides, bundle, first = 0, across and h or w, 0, 1 + math.floor(hash(seed, 2, 3) * 2)
  local widths, left = {}, first
  while side < sides do
    widths[side] = { bundle, left == 0 }
    if left == 0 then
      bundle, left = bundle + 1, 2 + math.floor(hash(bundle, seed, 4) * 2)
    else
      left = left - 1
    end
    side = side + 1
  end
  for y = 0, h - 1 do
    for x = 0, w - 1 do
      local along, length = across and x or y, across and w or h
      local of, groove = table.unpack(widths[across and y or x])
      local tone = hash(of, seed, 5)
      local fromEnd = math.min(along, length - 1 - along)
      local c = FLESH[math.max(1, math.min(5, math.floor(2.4 + tone * 1.8 + (hash(x, y, seed) - 0.5) * 1.6 + 0.5)))]
      if groove then
        c = (fromEnd > 0 and hash(along, of, seed) > 0.15) and GROOVE or FLESH[2]
      elseif tone > 0.55 and fromEnd < length * (0.1 + tone * 0.16) then
        c = hash(x, y, seed + 9) > 0.3 and TENDON or FASCIA
      end
      img:drawPixel(x0 + x, y0 + y, c)
    end
  end
end

-- A box of the layout: top and bottom, then its four sides in a row
local function box(img, u, v, w, h, d, seed)
  muscle(img, u + d, v, w, d, seed, true)
  muscle(img, u + d + w, v, w, d, seed + 1, true)
  local x = u
  for i, width in ipairs({ d, w, d, w }) do
    muscle(img, x, v + d, width, h, seed + 1 + i, false)
    x = x + width
  end
end

local function put(img, x, y, c)
  img:drawPixel(x, y, c)
end

local function raw(slim)
  local img, arm = blank(), slim and 3 or 4
  box(img, 0, 0, 8, 8, 8, 11)
  box(img, 16, 16, 8, 12, 4, 23)
  box(img, 40, 16, arm, 12, 4, 31)
  box(img, 32, 48, arm, 12, 4, 47)
  box(img, 0, 16, 4, 12, 4, 53)
  box(img, 16, 48, 4, 12, 4, 61)
  -- The scalp is all fascia, thin over the bone
  for y = 0, 7 do
    for x = 8, 15 do
      local n = hash(x, y, 71)
      put(img, x, y, n > 0.62 and TENDON or n > 0.25 and FASCIA or FLESH[4])
    end
  end
  -- Lidless eyes, no nose, and every tooth bare
  muscle(img, 8, 8, 8, 3, 83, true)
  for _, eye in ipairs({ { 9, 10 }, { 14, 13 } }) do
    for x = math.min(eye[1], eye[2]), math.max(eye[1], eye[2]) do put(img, x, 11, GROOVE) end
    put(img, eye[1], 12, WHITE)
    put(img, eye[2], 12, PUPIL)
  end
  put(img, 11, 12, FASCIA) put(img, 12, 12, FASCIA)
  put(img, 11, 13, GAP) put(img, 12, 13, GAP)
  for x = 9, 14 do
    put(img, x, 14, TEETH[x % 2 + 1])
    put(img, x, 15, x % 2 == 0 and GAP or TEETH[2])
  end
  -- The chest's two plates over the belly's, parted down the middle
  for y = 20, 23 do
    for x = 20, 27 do
      local fan = math.abs(x - 23.5) * 0.5 + (y - 20)
      put(img, x, y, FLESH[math.max(2, 5 - math.floor(fan * 0.7 + hash(x, y, 5)))])
    end
  end
  for y = 20, 30 do put(img, 23 + (y > 23 and hash(y, 1, 6) > 0.7 and 1 or 0), y, y % 4 == 0 and FASCIA or GROOVE) end
  for _, y in ipairs({ 24, 27, 30 }) do
    for x = 20, 27 do if hash(x, y, 8) > 0.25 then put(img, x, y, GROOVE) end end
  end
  -- The spine's knuckles between the long muscles of the back
  for y = 20, 31 do
    put(img, 35, y, y % 2 == 0 and TENDON or GROOVE)
    put(img, 36, y, y % 2 == 0 and FASCIA or GROOVE)
  end
  img:saveAs(dir .. "/" .. (slim and "raw_slim" or "raw_wide") .. ".png")
end

-- The standing skin's holes. Red is how far gone it must be for a pixel to open, 1 first and 255 last, none at all never; green how raw the edge left there is
local OPENS = {}
-- What is open on a skin nothing struck yet, and when its last pixel goes
local SETTLED, LAST = 50, 240
local function opens(x, y, at, rawness)
  local key = y * 64 + x
  if not OPENS[key] or at < OPENS[key][1] then OPENS[key] = { at, rawness } end
end

-- The same hole through the skin and the layer worn over it
local function both(x, y, dx, dy, at, rawness)
  opens(x, y, at, rawness)
  opens(x + dx, y + dy, at, rawness)
end

local function wander(seed, y)
  return (hash(y, seed, 1) - 0.5) * 0.9
end

local function holes()
  for _, x in ipairs({ 9, 10, 13, 14 }) do
    both(x, 12, 32, 0, 12, 60)
    both(x, 13, 32, 0, (x == 10 or x == 13) and 90 or 20, 60)
  end
  for x = 10, 13 do both(x, 14, 32, 0, 16, 90) end
  both(11, 15, 32, 0, 24, 90)
  both(12, 15, 32, 0, 24, 90)
  both(9, 14, 32, 0, 120, 90)
  -- From the crown, down the back of the head, to the waist: a slit at first, its middle gaping, wider the more of it is gone
  local function slit(x0, x1, middle, y, dx, dy, half, seed)
    for x = x0, x1 do
      local off = math.abs(x + 0.5 - middle - wander(seed, y))
      if off < half then
        both(x, y, dx, dy, 4 + math.floor(off * 14), 255)
      elseif off < half + 2.6 then
        both(x, y, dx, dy, math.floor(70 + (off - half) * 62 + hash(x, y, seed) * 45), 255)
      end
    end
  end
  for y = 0, 3 do slit(8, 15, 12, y, 32, 0, 1.35 - y * 0.25, 3) end
  for y = 8, 15 do slit(24, 31, 28, y, 32, 0, 1.25, 4) end
  local HALF = { 1.3, 1.6, 2, 2.1, 2.1, 2, 2, 1.7, 1.4, 1.1, 0.7 }
  for y = 1, #HALF do slit(32, 39, 36, 19 + y, 0, 16, HALF[y], 5) end
  -- Then it goes to tatters: rips that run down it, and its ends fraying
  local function tatter(u, v, w, h, dx, dy, seed)
    for y = 0, h - 1 do
      for x = 0, w - 1 do
        local rip = hash(x, math.floor((y + hash(x, seed, 2) * 4) / 4), seed)
        local end_ = y / (h - 1)
        local at = 250 - rip * 150 * (0.55 + 0.45 * end_) - hash(x, y, seed + 1) * 40
        if rip > 0.55 then both(u + x, v + y, dx, dy, math.max(80, math.floor(at)), 200) end
      end
    end
  end
  tatter(0, 8, 8, 8, 32, 0, 101)
  tatter(16, 8, 8, 8, 32, 0, 102)
  tatter(16, 20, 24, 12, 0, 16, 103)
  tatter(40, 20, 16, 12, 0, 16, 104)
  tatter(32, 52, 16, 12, 16, 0, 105)
  tatter(0, 20, 16, 12, 0, 16, 106)
  tatter(16, 52, 16, 12, -16, 0, 107)
  -- Every blow has to take about as much of it as the last
  local tatters = {}
  for key, hole in pairs(OPENS) do
    if hole[1] > SETTLED then table.insert(tatters, key) end
  end
  table.sort(tatters, function(a, b)
    if OPENS[a][1] ~= OPENS[b][1] then return OPENS[a][1] < OPENS[b][1] end
    return a < b
  end)
  for rank, key in ipairs(tatters) do OPENS[key][1] = math.floor(SETTLED + 4 + (LAST - SETTLED - 4) * rank / #tatters) end
  local img = blank()
  img:clear(pc.rgba(0, 0, 0, 255))
  for key, hole in pairs(OPENS) do
    img:drawPixel(key % 64, key // 64, pc.rgba(math.max(1, math.min(255, hole[1])), hole[2], 0, 255))
  end
  img:saveAs(dir .. "/shed_skin_holes.png")
end

local function seam()
  local img = Image(16, 16, ColorMode.RGB)
  local reds = { hex("260910"), hex("43101A"), hex("651D24"), hex("7E2C2E") }
  for y = 0, 15 do
    for x = 0, 15 do
      img:drawPixel(x, y, reds[1 + math.floor(hash(x, y, 13) * 4)])
    end
  end
  img:saveAs(dir .. "/seam.png")
end

raw(false)
raw(true)
holes()
seam()
