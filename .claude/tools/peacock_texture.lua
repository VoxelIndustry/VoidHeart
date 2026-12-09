-- Draws the Peacock's textures: an Art Nouveau bird of cloisonné enamel, teal over the body and wings and royal blue up the breast, neck and head,
-- every cell framed in gold wire, on legs and a beak of green bronze; its train of long teal feathers, each with an empty socket ringed in gold at
-- its eye; and the cut gems of azurium and rubrum that fill those sockets. Then the glow sheet laid over it, clear but for the gems, its eye and the
-- tips of its crest, and the two gems the volley throws.
-- Run with Aseprite: --script-param "out=<folder>" --script this file. Writes peacock.png, peacock_glow.png, peacock_gem_azurium.png and
-- peacock_gem_rubrum.png.
-- Each box of PeacockModel is painted where its texOffs unwraps it: top and bottom side by side, then right, front, left and back in a row.
local out = app.params["out"]
local pc = app.pixelColor
local W, H = 128, 64

local function hash(x, y, seed)
  local n = (x * 73856093) ~ (y * 19349663) ~ (seed * 83492791)
  n = (n ~ (n >> 13)) * 1274126177
  return ((n ~ (n >> 16)) & 0xFFFF) / 0xFFFF
end

local function clamp(v) return math.max(0, math.min(255, math.floor(v + 0.5))) end
local function shade(c, d) return { clamp(c[1] + d), clamp(c[2] + d), clamp(c[3] + d) } end
local function mix(a, b, t) return { clamp(a[1] + (b[1] - a[1]) * t), clamp(a[2] + (b[2] - a[2]) * t), clamp(a[3] + (b[3] - a[3]) * t) } end

local TEAL = { 30, 108, 100 }
local TEAL_LIGHT = { 64, 164, 144 }
local GREEN = { 46, 120, 70 }
local BLUE = { 34, 74, 160 }
local BLUE_LIGHT = { 74, 122, 210 }
local GOLD = { 198, 158, 70 }
local GOLD_LIGHT = { 236, 206, 120 }
local GOLD_DARK = { 128, 94, 40 }
local BRONZE = { 88, 118, 90 }
local BRONZE_DARK = { 54, 76, 60 }
local SOCKET = { 26, 18, 32 }
local WHITE = { 226, 232, 236 }
local PUPIL = { 16, 14, 24 }
local AZURE = { 95, 184, 240 }
local AZURE_LIGHT = { 196, 236, 255 }
local AZURE_DARK = { 38, 98, 168 }
local RUBY = { 236, 78, 124 }
local RUBY_LIGHT = { 255, 182, 202 }
local RUBY_DARK = { 146, 28, 70 }

local function blank(w, h)
  local img = Image(w, h, ColorMode.RGB)
  for y = 0, h - 1 do for x = 0, w - 1 do img:drawPixel(x, y, pc.rgba(0, 0, 0, 0)) end end
  return img
end

local img = blank(W, H)
local function put(x, y, c) if x >= 0 and x < W and y >= 0 and y < H then img:drawPixel(x, y, pc.rgba(c[1], c[2], c[3], 255)) end end
local function get(x, y) local c = img:getPixel(x, y) return { pc.rgbaR(c), pc.rgbaG(c), pc.rgbaB(c) } end

-- A face's rectangle with a speckle of one shade up or down
local function fill(x0, y0, w, h, c, seed, spread)
  spread = spread or 8
  for y = y0, y0 + h - 1 do
    for x = x0, x0 + w - 1 do
      local d = 0
      local r = hash(x, y, seed)
      if r < 0.2 then d = -spread elseif r > 0.8 then d = spread - 1 end
      put(x, y, shade(c, d))
    end
  end
end

-- A box's six faces, lit from above: the top light, the bottom dark, the sides a little under the front; the top row of each upright face lit
-- and its bottom row darkened
local function box(u, v, w, h, d, c, seed)
  fill(u + d, v, w, d, shade(c, 14), seed)
  fill(u + d + w, v, w, d, shade(c, -24), seed + 1)
  fill(u, v + d, d, h, shade(c, -8), seed + 2)
  fill(u + d, v + d, w, h, c, seed + 3)
  fill(u + d + w, v + d, d, h, shade(c, -8), seed + 4)
  fill(u + d + w + d, v + d, w, h, shade(c, -14), seed + 5)
  for x = u, u + 2 * (w + d) - 1 do
    put(x, v + d, shade(get(x, v + d), 12))
    put(x, v + d + h - 1, shade(get(x, v + d + h - 1), -14))
  end
end

-- Cloisonné: the enamel split into cells by gold wire, each cell a shade of its own, bricked so no line runs on
local function cloisonne(x0, y0, w, h, base, light, seed, cellW, cellH)
  cellW, cellH = cellW or 4, cellH or 3
  for y = y0, y0 + h - 1 do
    local row = (y - y0) // cellH
    local offset = (row % 2) * (cellW // 2)
    for x = x0, x0 + w - 1 do
      local col = (x - x0 + offset) // cellW
      local onWire = (y - y0) % cellH == 0 or (x - x0 + offset) % cellW == 0
      if onWire then
        -- Thin wire sunk among the enamel: dull gold, catching the light only here and there
        local r = hash(x, y, seed + 7)
        put(x, y, r < 0.12 and GOLD_LIGHT or mix(base, GOLD_DARK, 0.55 + r * 0.3))
      else
        local t = hash(col, row, seed)
        local c = mix(base, light, t * 0.7)
        if hash(x, y, seed + 3) < 0.15 then c = shade(c, -10) end
        -- Light pools toward the top of each cell, as glass enamel catches it
        if (y - y0) % cellH == 1 then c = shade(c, 10) end
        put(x, y, c)
      end
    end
  end
end

local function enamelBox(u, v, w, h, d, base, light, seed, cellW, cellH)
  box(u, v, w, h, d, base, seed)
  local faces = {
    { u + d, v, w, d, 14 }, { u + d + w, v, w, d, -24 },
    { u, v + d, d, h, -8 }, { u + d, v + d, w, h, 0 }, { u + d + w, v + d, d, h, -8 }, { u + d + w + d, v + d, w, h, -14 },
  }
  for i, f in ipairs(faces) do
    cloisonne(f[1], f[2], f[3], f[4], shade(base, f[5]), shade(light, f[5]), seed + i * 11, cellW, cellH)
  end
  for x = u, u + 2 * (w + d) - 1 do
    put(x, v + d + h - 1, shade(get(x, v + d + h - 1), -16))
  end
end

local function metalBox(u, v, w, h, d, seed)
  box(u, v, w, h, d, BRONZE, seed)
  for x = u, u + 2 * (w + d) - 1 do
    for y = v, v + d + h - 1 do
      local r = hash(x, y, seed + 5)
      if r < 0.1 then put(x, y, BRONZE_DARK) elseif r > 0.95 then put(x, y, mix(BRONZE, GOLD_LIGHT, 0.5)) end
    end
  end
end

-- Body, rump and wings in teal; breast, neck and head in blue
enamelBox(0, 0, 9, 9, 13, TEAL, TEAL_LIGHT, 10, 5, 4)
enamelBox(44, 10, 6, 6, 4, TEAL, GREEN, 20, 4, 3)
enamelBox(44, 0, 7, 7, 3, BLUE, BLUE_LIGHT, 30, 4, 3)
enamelBox(64, 0, 3, 11, 3, BLUE, BLUE_LIGHT, 40, 3, 3)
enamelBox(76, 0, 4, 4, 6, BLUE, BLUE_LIGHT, 50, 4, 3)
-- Wings: long cells running back like flight feathers, gold edged
enamelBox(0, 22, 1, 6, 10, TEAL, GREEN, 60, 5, 2)
do
  local u, v, w, h, d = 0, 22, 1, 6, 10
  -- The outer side's bottom rows are the primaries' gold-tipped ends
  for x = u, u + d - 1 do put(x, v + d + h - 1, GOLD_DARK) end
  for x = u + d + w, u + d + w + d - 1 do put(x, v + d + h - 1, GOLD_DARK) end
end

-- Legs, feet and beak: green bronze; the crest's stalks bronze with a pale bead at each tip
metalBox(118, 0, 2, 11, 2, 70)
metalBox(96, 6, 3, 1, 5, 80)
metalBox(96, 0, 2, 1, 3, 90)
for x = 98, 99 do put(x, 3, GOLD) end
metalBox(106, 0, 1, 4, 1, 100)
for x = 106, 109 do put(x, 1, WHITE) end

-- The head's eyes, on both sides: a white ring round a dark pupil with a glint
local function eye(x, y)
  put(x, y, WHITE) put(x + 1, y, WHITE)
  put(x, y + 1, WHITE) put(x + 1, y + 1, PUPIL)
end
-- Right side face (u .. u+d), left side face (u+d+w .. u+2d+w), both at v+d; the eye toward the front of each
eye(76 + 1, 6 + 1)
eye(76 + 6 + 4 + 3, 6 + 1)

-- Feathers: a gold-bronze quill down the middle, teal vanes deepening to green toward the root, barbs every other row, and at the eye a dark socket
-- ringed in gold with a blue halo, where a gem sits
do
  local u, v, w, h, d = 22, 22, 3, 1, 18
  box(u, v, w, h, d, TEAL, 110)
  local function vane(x0, y0, along)
    -- along: 0 at the root, 1 at the tip
    local base = mix(GREEN, TEAL_LIGHT, along)
    return base
  end
  for face = 0, 1 do
    local x0 = u + d + face * w
    local dim = face == 1 and -26 or 0
    for z = 0, d - 1 do
      local along = z / (d - 1)
      for x = 0, w - 1 do
        local c = vane(x0, v, along)
        if x == 1 then c = mix(GOLD_DARK, GOLD, along) end
        if z % 2 == 1 and x ~= 1 then c = shade(c, -10) end
        put(x0 + x, v + z, shade(c, dim))
      end
    end
  end
  -- The eye, two from the tip: socket, ring and halo on the top face
  local eyeZ = 15
  for dz = -2, 2 do
    for x = 0, w - 1 do
      local z = eyeZ + dz
      if z >= 0 and z < d then
        local c
        if math.abs(dz) <= 1 and x >= 0 then c = (math.abs(dz) == 1 or x ~= 1) and GOLD or SOCKET else c = BLUE end
        put(u + d + x, v + z, c)
      end
    end
  end
  -- The edges of the feather, a teal line with a gold glint toward the tip
  for x = u, u + 2 * (w + d) - 1 do
    put(x, v + d, mix(TEAL, GOLD, hash(x, 0, 120) * 0.5))
  end
end

-- Gems: cut stones, a bright table, dark pavilion edges, a glint at one corner
local function gem(u, v, base, light, dark)
  local w, h, d = 2, 2, 2
  for x = u, u + 2 * (w + d) - 1 do
    for y = v, v + d + h - 1 do
      local c = base
      local r = hash(x, y, 130)
      if r < 0.3 then c = dark elseif r > 0.75 then c = light end
      put(x, y, c)
    end
  end
  put(u + d, v, light)
  put(u + d, v + d, light)
end
gem(64, 22, AZURE, AZURE_LIGHT, AZURE_DARK)
gem(64, 26, RUBY, RUBY_LIGHT, RUBY_DARK)

img:saveAs(out .. "/peacock.png")

-- The glow: the gems whole, the eyes' glints and the crest's beads
local glow = blank(W, H)
local function glowPut(x, y, c, a) glow:drawPixel(x, y, pc.rgba(c[1], c[2], c[3], a or 255)) end
for x = 64, 71 do
  for y = 22, 29 do
    local c = img:getPixel(x, y)
    glowPut(x, y, { pc.rgbaR(c), pc.rgbaG(c), pc.rgbaB(c) })
  end
end
for x = 106, 109 do glowPut(x, 1, WHITE) end
glowPut(76 + 2, 6 + 2, { 120, 120, 140 })
glowPut(76 + 6 + 4 + 4, 6 + 2, { 120, 120, 140 })
glow:saveAs(out .. "/peacock_glow.png")

-- The volley's gems: an 8 by 8 cut stone, its outline clear
local function flung(name, base, light, dark)
  local g = blank(8, 8)
  local shape = {
    "..XXXX..",
    ".XLLLLX.",
    "XLLBBBBX",
    "XLBBBBDX",
    "XBBBBDDX",
    ".XBBDDX.",
    "..XDDX..",
    "...XX...",
  }
  for y = 1, 8 do
    for x = 1, 8 do
      local ch = shape[y]:sub(x, x)
      local c
      if ch == "X" then c = dark elseif ch == "L" then c = light elseif ch == "B" then c = base elseif ch == "D" then c = mix(base, dark, 0.5) end
      if c then g:drawPixel(x - 1, y - 1, pc.rgba(c[1], c[2], c[3], 255)) end
    end
  end
  g:drawPixel(2, 2, pc.rgba(255, 255, 255, 255))
  g:saveAs(out .. "/peacock_gem_" .. name .. ".png")
end
flung("azurium", AZURE, AZURE_LIGHT, AZURE_DARK)
flung("rubrum", RUBY, RUBY_LIGHT, RUBY_DARK)
