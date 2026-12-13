-- Draws a breach's worm and its heart on the box layouts of JormungandrModel, WormSegmentModel, MawGateModel and JormungandrHeartModel:
--   jormungandr.png, 128 x 128: the body's slick flesh, dark along its back and pale along its belly, creased into rings, with a darker ridged band,
--     dark ribbed fins, the head's hide laced with veins, its round maw ringed in rows of pale teeth round a dark throat, its jaws toothed inside, and
--     the maw gate's puckered lips round a dark gullet glinting with bile.
--   jormungandr_heart.png, 64 x 64: a dark red heart of muscle streaked with fat, its coronary veins standing out, its vessels pale.
-- Run from the repository root:
--   "/c/Program Files (x86)/Steam/steamapps/common/Aseprite/Aseprite.exe" -b [--script-param "dir=<folder>"] --script ".claude/tools/jormungandr_textures.lua"
local DIR = app.params["dir"] or "src/main/resources/assets/voidheart/textures/entity"
local pc = app.pixelColor

local function hex(h) return pc.rgba(tonumber(h:sub(1, 2), 16), tonumber(h:sub(3, 4), 16), tonumber(h:sub(5, 6), 16), 255) end
local function ramp(list)
  local colors = {}
  for i, h in ipairs(list) do colors[i] = hex(h) end
  return colors
end
local function random(seed)
  local state = seed * 2654435761 % 4294967296
  return function(n)
    state = (state * 1103515245 + 12345) % 2147483648
    local value = state // 65536
    if n then return value % n end
    return value / 32768
  end
end
local r = random(53)

-- The breach's flesh, as the lamprey's, a shade warmer for a land thing as much as a sea one
local BACK   = ramp({ "1E1216", "2A181E", "362026", "42272E", "4C2E36" })
local FLANK  = ramp({ "522A32", "5E323A", "6A3A42", "76424A", "844C54" })
local BELLY  = ramp({ "84525A", "946066", "A46E72", "B47E80", "C49090" })
local BAND   = ramp({ "2A1418", "361A20", "422028", "4E2830" })
local FIN    = ramp({ "1A0E12", "26141A", "321A22", "3E222A" })
local RAY    = ramp({ "5A343C", "6A3E46", "7A4A52" })
local VEIN   = hex("5E1028")
local GUM    = ramp({ "3A0A14", "5A1420", "7A2030", "94303E" })
local TOOTH  = ramp({ "B8A888", "CCBEA0", "E0D4B8", "F0E8D4" })
local THROAT = ramp({ "08040A", "140810", "220C16" })
local BILE   = ramp({ "3A4A08", "5A6E10", "8A9A1C" })
local SHINE  = hex("C0989E")

local function pick(pal, t)
  t = math.max(0, math.min(0.999, t))
  return pal[math.floor(t * #pal) + 1]
end

local function new(w, h)
  local img = Image(w, h, ColorMode.RGB)
  img:clear(pc.rgba(0, 0, 0, 0))
  return img
end

local function fill(img, x0, y0, w, h, paint)
  for y = 0, math.ceil(h) - 1 do
    for x = 0, math.ceil(w) - 1 do
      local color = paint(x, y, math.ceil(w), math.ceil(h))
      if color then img:drawPixel(x0 + x, y0 + y, color) end
    end
  end
end

-- Grain from one palette, lighter by lean, and now and then a wet glint
local function grain(pal, lean, glints)
  return function()
    if glints and r() < glints then return SHINE end
    return pick(pal, lean + (r() - 0.5) * 0.45)
  end
end

-- A flank running from the back at its top to the belly at its bottom, a highlight on the top row and a shade on the bottom one
local function flank(creases)
  return function(x, y, w, h)
    local t = (y + 0.5) / h
    local pal = t < 0.3 and BACK or t < 0.72 and FLANK or BELLY
    local lean = 0.5 + (r() - 0.5) * 0.5
    if y == 0 then lean = lean + 0.25 elseif y == h - 1 then lean = lean - 0.3 end
    if creases and x % creases == 0 then return pick(pal, lean - 0.35) end
    if t < 0.5 and r() < 0.03 then return SHINE end
    return pick(pal, lean)
  end
end

-- A box's faces in a model's layout: its back where the layout's first top face is, its belly beside it, its four sides below
local function cube(img, u, v, w, h, d, faces)
  w, h, d = math.ceil(w), math.ceil(h), math.ceil(d)
  fill(img, u + d, v, w, d, faces.top)
  fill(img, u + d + w, v, w, d, faces.bottom)
  fill(img, u, v + d, d, h, faces.side)
  fill(img, u + d, v + d, w, h, faces.front or faces.side)
  fill(img, u + d + w, v + d, d, h, faces.side)
  fill(img, u + d + w + d, v + d, w, h, faces.back or faces.side)
end

local function veins(img, x0, y0, w, h, count)
  for _ = 1, count do
    local x, y = x0 + r(w), y0 + r(h)
    for _ = 1, 4 + r(6) do
      if x >= x0 and x < x0 + w and y >= y0 and y < y0 + h then img:drawPixel(x, y, VEIN) end
      x = x + (r(3) - 1)
      y = y + (r(2) == 0 and 1 or 0)
    end
  end
end

-- Rows of teeth in rings round a dark throat, as a lamprey's mouth on a far bigger scale
local function maw(cx, cy, radius)
  return function(x, y)
    local dx, dy = x - cx, y - cy
    local dist = math.sqrt(dx * dx + dy * dy) / radius
    if dist < 0.32 then return pick(THROAT, r()) end
    if dist < 0.95 then
      local ring = math.floor(dist * 6)
      local angle = math.atan(dy, dx)
      local around = math.floor((angle + math.pi) / (2 * math.pi) * (10 + ring * 4) + ring * 0.5)
      if around % 2 == 0 then return pick(TOOTH, 0.3 + r() * 0.6) end
      return pick(GUM, 0.1 + r() * 0.4)
    end
    return pick(GUM, 0.6 + (r() - 0.5) * 0.3)
  end
end

local function finFace(x)
  if x % 2 == 0 then return pick(RAY, 0.4 + r() * 0.5) end
  return pick(FIN, 0.4 + r() * 0.5)
end

-- jormungandr.png
local sheet = new(128, 128)
local skin = { top = grain(BACK, 0.45, 0.04), bottom = grain(BELLY, 0.5), side = flank(4) }
-- Segment body, 16 x 16 x 13
cube(sheet, 0, 0, 16, 16, 13, skin)
-- Band, 17 x 17 x 3, a ridge of darker flesh
cube(sheet, 0, 30, 17, 17, 3, { top = grain(BAND, 0.5), bottom = grain(BAND, 0.6), side = function(x, y, w, h)
  if y == 0 then return pick(BAND, 0.95) end
  return pick(BAND, 0.4 + r() * 0.4)
end })
-- Dorsal fin, two boxes
cube(sheet, 60, 0, 1, 4.5, 9, { top = function(x) return finFace(x) end, bottom = function(x) return finFace(x) end, side = function(x) return finFace(x) end })
cube(sheet, 60, 16, 0.8, 3.2, 5, { top = function(x) return finFace(x) end, bottom = function(x) return finFace(x) end, side = function(x) return finFace(x) end })
-- Side fin, 7.5 x 1 x 7
cube(sheet, 42, 30, 7.5, 1, 7, { top = function(x) return finFace(x) end, bottom = function(x) return finFace(x) end, side = function(x) return finFace(x) end })
-- Head, 17 x 17 x 13: hide laced with veins
cube(sheet, 0, 52, 17, 17, 13, { top = grain(BACK, 0.5, 0.05), bottom = grain(BELLY, 0.45), side = flank(nil), front = grain(GUM, 0.5) })
veins(sheet, 0, 52, 60, 30, 26)
-- Maw plate, 12 x 12 x 1: its front ringed in teeth
cube(sheet, 60, 52, 12, 12, 1, { top = grain(GUM, 0.5), bottom = grain(GUM, 0.4), side = grain(GUM, 0.5), front = maw(5.5, 5.5, 6) })
-- Jaws, 17 x 8.4 x 1.5: hide outside, a row of teeth along the inside
local function jaw(edgeAtTop)
  return { top = grain(GUM, 0.4), bottom = grain(GUM, 0.5), side = flank(nil), front = flank(nil), back = function(x, y, w, h)
    local fromEdge = edgeAtTop and y or (h - 1 - y)
    if fromEdge < 3 and (x + fromEdge) % 2 == 0 then return pick(TOOTH, 0.3 + r() * 0.6) end
    return pick(GUM, 0.2 + r() * 0.5)
  end }
end
cube(sheet, 60, 66, 17, 8.4, 1.5, jaw(false))
cube(sheet, 60, 78, 17, 8.4, 1.5, jaw(true))
-- Maw gate lip, 8 x 5 x 4: puckered gum
cube(sheet, 0, 84, 8, 5, 4, { top = grain(GUM, 0.6, 0.05), bottom = grain(GUM, 0.3), side = grain(FLANK, 0.5), front = function(x, y, w, h)
  if y == h - 1 and x % 2 == 0 then return pick(TOOTH, 0.5 + r() * 0.4) end
  return pick(GUM, 0.4 + r() * 0.4)
end })
-- Maw gate gullet, 16 x 16 x 1: a dark throat glinting with bile, swirling inward
cube(sheet, 0, 96, 16, 16, 1, { top = grain(THROAT, 0.5), bottom = grain(THROAT, 0.5), side = grain(THROAT, 0.5), front = function(x, y)
  local dx, dy = x - 7.5, y - 7.5
  local dist = math.sqrt(dx * dx + dy * dy)
  local angle = math.atan(dy, dx)
  local swirl = math.sin(angle * 3 + dist * 0.7)
  if dist > 2 and swirl > 0.7 and r() < 0.7 then return pick(BILE, (dist / 8) + r() * 0.3) end
  return pick(THROAT, r())
end })
sheet:saveAs(DIR .. "/jormungandr.png")

-- jormungandr_heart.png
local MUSCLE = ramp({ "3A060E", "4E0A14", "62101C", "761824", "88202C" })
local FAT    = ramp({ "A08A4A", "B8A060", "CCB478" })
local VESSEL = ramp({ "8A5A60", "A06E72", "B48486", "C49898" })
local CORONARY = hex("2A0410")
local heart = new(64, 64)
local muscle = function(x, y, w, h)
  local lean = 0.5 + (r() - 0.5) * 0.6
  if y == 0 then lean = lean + 0.3 elseif y == h - 1 then lean = lean - 0.3 end
  if r() < 0.04 then return pick(FAT, r()) end
  return pick(MUSCLE, lean)
end
cube(heart, 0, 0, 18, 20, 14, { top = muscle, bottom = muscle, side = muscle })
-- Streaks of fat along the grooves, and the coronary veins winding over it
for _ = 1, 10 do
  local x, y = r(64), 14 + r(20)
  for _ = 1, 6 + r(6) do
    heart:drawPixel(x % 64, math.min(33, y), pick(FAT, r()))
    x = x + 1
    y = y + (r(3) - 1)
  end
end
for _ = 1, 14 do
  local x, y = r(64), r(34)
  for _ = 1, 8 + r(8) do
    heart:drawPixel(x % 64, math.max(0, math.min(33, y)), CORONARY)
    x = x + (r(3) - 1)
    y = y + 1
  end
end
cube(heart, 0, 34, 8, 6, 8, { top = muscle, bottom = muscle, side = muscle })
local vessel = function(x, y, w, h)
  local lean = 0.5 + (r() - 0.5) * 0.5
  if x % 4 == 0 then lean = lean - 0.3 end
  return pick(VESSEL, lean)
end
cube(heart, 32, 34, 4, 10, 4, { top = function() return pick(THROAT, r()) end, bottom = vessel, side = vessel })
cube(heart, 0, 48, 3, 3, 10, { top = vessel, bottom = vessel, side = vessel, front = function() return pick(THROAT, r()) end })
heart:saveAs(DIR .. "/jormungandr_heart.png")
