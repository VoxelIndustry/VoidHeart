-- Draws the Colony's bell textures. colony_bell.png is the solid heart drawn as a cutout: a deep blue nucleus and four lilac frills under the rim, and
-- colony_bell_glow.png lights the nucleus for an eyes layer that beats. colony_bell_sac.png is the bell itself, drawn see-through over it: a milky skirt
-- with paler ribs and a denser rim, open underneath, a dome and a knob for the stem; colony_bell_sac_glow.png lights a row of specks round the rim, the
-- ribs' tips and the knob.
-- Run with Aseprite: --script-param "out=<folder>" --script this file.
-- Each box is painted where its texOffs unwraps it: top and bottom side by side, then right, front, left and back in a row.
local out = app.params["out"]
local pc = app.pixelColor

local function hash(x, y, seed)
  local n = (x * 73856093) ~ (y * 19349663) ~ (seed * 83492791)
  n = (n ~ (n >> 13)) * 1274126177
  return ((n ~ (n >> 16)) & 0xFFFF) / 0xFFFF
end

-- Milky bell, dark to light
local SAC = { { 96, 150, 190 }, { 120, 175, 210 }, { 146, 200, 228 }, { 172, 222, 240 }, { 200, 238, 248 } }
local NUCLEUS = { { 20, 34, 80 }, { 30, 52, 112 }, { 44, 78, 146 }, { 64, 112, 176 }, { 92, 150, 204 } }
local FRILL = { { 92, 76, 146 }, { 116, 98, 172 }, { 142, 122, 198 }, { 168, 150, 220 } }
local SPECK = { 168, 240, 255 }
local SPECK_WHITE = { 226, 252, 255 }
local CORE_GLOW = { 110, 210, 255 }
local CORE_WHITE = { 200, 246, 255 }
local RIB_GLOW = { 96, 196, 240 }

-- How see-through each part of the bell is: thin skin, ribs, the rim and the knob; its underside is left open
local SKIN_ALPHA = 105
local RIB_ALPHA = 150
local RIM_ALPHA = 175
local TOP_ALPHA = 90
local KNOB_ALPHA = 205
local OPEN = 0

local function canvas(w, h)
  local img = Image(w, h, ColorMode.RGB)
  for y = 0, h - 1 do for x = 0, w - 1 do img:drawPixel(x, y, pc.rgba(0, 0, 0, 0)) end end
  return img
end

local img, glow

local function put(x, y, c, a) img:drawPixel(x, y, pc.rgba(c[1], c[2], c[3], a or 255)) end
local function lit(x, y, c) glow:drawPixel(x, y, pc.rgba(c[1], c[2], c[3], 255)) end

-- A shade picked from a ramp, about two pixels in five a shade up or down
local function shade(ramp, base, x, y, seed)
  local r = hash(x, y, seed)
  local i = base
  if r < 0.2 then i = i - 1 elseif r > 0.8 then i = i + 1 end
  return ramp[math.max(1, math.min(#ramp, i))]
end

-- Each face of a box, as x0, y0, width, height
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

local SIDES = { "right", "front", "left", "back" }

-- A solid box from one ramp, the top a shade lighter, each side lit along its top row and darkened along its bottom one
local function solid(u, v, w, h, d, ramp, base, seed)
  local f = faces(u, v, w, h, d)
  for name, r in pairs(f) do
    local b = base
    if name == "top" then b = base + 1 elseif name == "bottom" then b = base - 1 end
    for y = r[2], r[2] + r[4] - 1 do
      for x = r[1], r[1] + r[3] - 1 do
        local i = b
        if name ~= "top" and name ~= "bottom" then
          if y == r[2] then i = i + 1 elseif y == r[2] + r[4] - 1 then i = i - 1 end
        end
        put(x, y, shade(ramp, i, x, y, seed))
      end
    end
  end
  return f
end

-- The bell's sides: thin skin crossed by paler ribs every few pixels, denser toward the rim at the bottom row
local function skin(r, seed, rim)
  for y = r[2], r[2] + r[4] - 1 do
    for x = r[1], r[1] + r[3] - 1 do
      local column = x - r[1]
      local rib = column % 4 == 1
      local base, alpha = 2, SKIN_ALPHA
      if rib then base, alpha = 4, RIB_ALPHA end
      if rim and y == r[2] + r[4] - 1 then base, alpha = 3, RIM_ALPHA end
      if y == r[2] and not rim then base = base + 1 end
      put(x, y, shade(SAC, base, x, y, seed), alpha)
    end
  end
end

local function cap(r, seed, alpha)
  for y = r[2], r[2] + r[4] - 1 do
    for x = r[1], r[1] + r[3] - 1 do
      local rib = (x - r[1]) % 4 == 1 or (y - r[2]) % 4 == 1
      put(x, y, shade(SAC, rib and 4 or 3, x, y, seed), rib and RIB_ALPHA - 20 or alpha)
    end
  end
end

local function open(r)
  for y = r[2], r[2] + r[4] - 1 do
    for x = r[1], r[1] + r[3] - 1 do put(x, y, SAC[1], OPEN) end
  end
end

-- The heart: nucleus and frills ---------------------------------------------------------------------------------------------------------------------

img = canvas(32, 32)
glow = canvas(32, 32)

local nucleus = solid(0, 0, 4, 4, 4, NUCLEUS, 3, 11)
for name, r in pairs(nucleus) do
  for y = r[2], r[2] + r[4] - 1 do
    for x = r[1], r[1] + r[3] - 1 do
      -- Brightest at the middle of each face, fading to its edges
      local cx = math.abs(x - r[1] - (r[3] - 1) / 2)
      local cy = math.abs(y - r[2] - (r[4] - 1) / 2)
      if cx < 1 and cy < 1 then lit(x, y, CORE_WHITE)
      elseif hash(x, y, 31) > 0.25 then lit(x, y, CORE_GLOW) end
    end
  end
end

for i = 0, 3 do
  local f = solid(0, 8 + i * 4, 1, 3, 1, FRILL, 3, 40 + i)
  -- Their tips catch a little of the light running down the threads
  local front = f.front
  lit(front[1], front[2] + front[4] - 1, RIB_GLOW)
end

img:saveAs(out .. "/colony_bell.png")
glow:saveAs(out .. "/colony_bell_glow.png")

-- The bell: skirt, dome and knob ------------------------------------------------------------------------------------------------------------------------

img = canvas(64, 64)
glow = canvas(64, 64)

local skirt = faces(0, 0, 14, 6, 14)
for _, name in ipairs(SIDES) do
  skin(skirt[name], 50, true)
  local r = skirt[name]
  -- A row of specks round the rim, every other pixel, and the ribs' feet
  local rimY = r[2] + r[4] - 1
  for x = r[1], r[1] + r[3] - 1 do
    if (x - r[1]) % 2 == 0 then lit(x, rimY, hash(x, rimY, 7) > 0.6 and SPECK_WHITE or SPECK) end
    if (x - r[1]) % 4 == 1 then lit(x, rimY - 1, RIB_GLOW) end
  end
end
cap(skirt.top, 51, TOP_ALPHA)
open(skirt.bottom)

local dome = faces(0, 20, 10, 4, 10)
for _, name in ipairs(SIDES) do
  skin(dome[name], 60, false)
  local r = dome[name]
  for x = r[1], r[1] + r[3] - 1 do
    if (x - r[1]) % 4 == 1 and hash(x, r[2], 3) > 0.3 then lit(x, r[2], RIB_GLOW) end
  end
end
cap(dome.top, 61, TOP_ALPHA + 15)
open(dome.bottom)

local knob = faces(40, 20, 4, 2, 4)
for name, r in pairs(knob) do
  for y = r[2], r[2] + r[4] - 1 do
    for x = r[1], r[1] + r[3] - 1 do
      put(x, y, shade(SAC, name == "top" and 5 or 4, x, y, 70), KNOB_ALPHA)
      if name == "top" or hash(x, y, 71) > 0.5 then lit(x, y, name == "top" and SPECK_WHITE or SPECK) end
    end
  end
end

img:saveAs(out .. "/colony_bell_sac.png")
glow:saveAs(out .. "/colony_bell_sac_glow.png")
