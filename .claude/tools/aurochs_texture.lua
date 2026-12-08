-- Draws the Aurochs's texture and the light held in its horns' void-ice.
-- Run with Aseprite: --script-param "out=<folder>" --script this file. Writes aurochs.png and aurochs_ice.png.
-- Each box of AurochsModel is painted where its texOffs unwraps it: top and bottom side by side, then right, front, left and back in a row.
-- The ice layer is clear but for the horns: the eyes pass adds whatever is there over them, so its alpha is how much they glow.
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
local function hex(s) return { tonumber(s:sub(2, 3), 16), tonumber(s:sub(4, 5), 16), tonumber(s:sub(6, 7), 16) } end

local img = Image(W, H, ColorMode.RGB)
local ice = Image(W, H, ColorMode.RGB)
for y = 0, H - 1 do for x = 0, W - 1 do img:drawPixel(x, y, pc.rgba(0, 0, 0, 0)) ice:drawPixel(x, y, pc.rgba(0, 0, 0, 0)) end end

local function put(x, y, c) if x >= 0 and x < W and y >= 0 and y < H then img:drawPixel(x, y, pc.rgba(c[1], c[2], c[3], 255)) end end
local function get(x, y) local c = img:getPixel(x, y) return { pc.rgbaR(c), pc.rgbaG(c), pc.rgbaB(c) } end
local function glow(x, y, c, a) if x >= 0 and x < W and y >= 0 and y < H then ice:drawPixel(x, y, pc.rgba(c[1], c[2], c[3], a)) end end

-- A dark hide, warm black-brown; the frost of the bastion's own palette caught in its hair; void-ice as the Rime's
local HIDE = hex("#3A2C26")
local HIDE_DARK = hex("#261C19")
local HIDE_LIGHT = hex("#4E3B31")
local MUZZLE = hex("#6E5D52")
local NOSE = hex("#1B1414")
local HOOF = hex("#1E1A1C")
local FROST = { hex("#8E9DAD"), hex("#A9B8C6"), hex("#C4D2DE"), hex("#DDE8F0") }
local ICE = { hex("#121826"), hex("#1A2335"), hex("#263349"), hex("#3A4D6A"), hex("#6F8DB4"), hex("#93AFD0") }
local EYE = hex("#0B0809")

-- A surface speckled a shade up or down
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

-- The six faces of a box, each upright face lit along its top row and darkened along its bottom one. Returns where its front face starts.
local function box(u, v, w, h, d, c, seed)
  fill(u + d, v, w, d, shade(c, 10), seed)
  fill(u + d + w, v, w, d, shade(c, -16), seed + 1)
  fill(u, v + d, d, h, shade(c, -6), seed + 2)
  fill(u + d, v + d, w, h, c, seed + 3)
  fill(u + d + w, v + d, d, h, shade(c, -6), seed + 4)
  fill(u + d + w + d, v + d, w, h, shade(c, -10), seed + 5)
  for x = u, u + 2 * (w + d) - 1 do
    put(x, v + d, shade(get(x, v + d), 10))
    put(x, v + d + h - 1, shade(get(x, v + d + h - 1), -10))
  end
  return u + d, v + d
end

-- Hair: short vertical streaks a shade apart, so the hide reads as a coat, not leather
local function hair(x0, y0, w, h, seed)
  for x = x0, x0 + w - 1 do
    if hash(x, y0, seed) < 0.45 then
      local len = 2 + math.floor(hash(x, y0, seed + 1) * 3)
      local start = y0 + math.floor(hash(x, y0, seed + 2) * h)
      local d = hash(x, y0, seed + 3) < 0.5 and -8 or 7
      for y = start, math.min(y0 + h - 1, start + len - 1) do put(x, y, shade(get(x, y), d)) end
    end
  end
end

-- Frost caught in the hair: thickest at a face's top, thinning to nothing by `depth` rows down
local function frost(x0, y0, w, h, depth, seed)
  for y = y0, y0 + h - 1 do
    for x = x0, x0 + w - 1 do
      local t = (y - y0) / depth
      if t < 1 and hash(x, y, seed) > 0.35 + t * 0.6 then
        put(x, y, FROST[1 + math.floor(hash(x, y, seed + 1) * 3.99 * (1 - t * 0.6))])
      end
    end
  end
end

-- Trunk 14x12x24 at 0,0: the back frosted all over, the flanks frosted along their top, the belly dark
local fx, fy = box(0, 0, 14, 12, 24, HIDE, 1)
hair(0, 24, 76, 12, 2)
frost(24, 0, 14, 24, 99, 3)
for y = 0, 23 do for x = 24, 37 do if hash(x, y, 4) < 0.25 then put(x, y, shade(HIDE_LIGHT, -4)) end end end
frost(0, 24, 76, 12, 4, 5)
fill(38, 0, 14, 24, HIDE_DARK, 6, 5)
-- The rump's back face: the tail's root darker
for y = 25, 28 do put(68, y, HIDE_DARK) put(69, y, HIDE_DARK) end

-- Hump 12x4x10 at 76,0: the most frost of all, its top nearly white
box(76, 0, 12, 4, 10, HIDE_LIGHT, 10)
frost(86, 0, 12, 10, 99, 11)
frost(86, 0, 12, 10, 99, 12)
frost(76, 10, 44, 4, 3, 13)

-- Shag 15x9x7 at 76,14: long rough hair down the chest, streaked with rime toward its tips
box(76, 14, 15, 9, 7, HIDE_DARK, 20)
for x = 76, 119 do
  local len = 4 + math.floor(hash(x, 14, 21) * 5)
  for y = 21, 29 do
    local c = get(x, y)
    if (x % 2 == 0) then c = shade(c, -6) else c = shade(c, 6) end
    if y - 21 >= len and hash(x, y, 22) < 0.5 then c = FROST[1 + math.floor(hash(x, y, 23) * 2.99)] end
    put(x, y, c)
  end
end
frost(83, 14, 15, 7, 99, 24)

-- Skull 8x7x8 at 0,36: a broad brow with a frosted poll between the horns, small dark eyes set wide
fx, fy = box(0, 36, 8, 7, 8, HIDE, 30)
hair(0, 44, 32, 7, 31)
frost(8, 36, 8, 8, 5, 32)
frost(0, 44, 32, 7, 2, 33)
-- Brow: a darker band above the eyes on the front face, then the face lightening toward the muzzle
for x = fx, fx + 7 do put(x, fy + 1, shade(get(x, fy + 1), -10)) end
for y = fy + 4, fy + 6 do for x = fx + 1, fx + 6 do put(x, y, mix(get(x, y), MUZZLE, (y - fy - 3) * 0.2)) end end
-- Eyes on the sides' front edge, each with one wet glint
put(6, 46, EYE) put(7, 46, EYE) put(7, 47, EYE) put(6, 46, shade(EYE, 60))
put(16, 46, EYE) put(17, 46, EYE) put(16, 47, EYE) put(17, 46, shade(EYE, 60))

-- Muzzle 6x5x4 at 32,36: pale and bare, nostrils dark and flared at its front
fx, fy = box(32, 36, 6, 5, 4, MUZZLE, 40)
for y = fy, fy + 4 do for x = 32, 51 do put(x, y, shade(get(x, y), -(y - fy) * 3)) end end
put(fx + 1, fy + 1, NOSE) put(fx + 1, fy + 2, NOSE) put(fx + 4, fy + 1, NOSE) put(fx + 4, fy + 2, NOSE)
put(fx + 2, fy + 1, shade(MUZZLE, -14)) put(fx + 3, fy + 1, shade(MUZZLE, -14))
-- The mouth's line along the front's bottom
for x = fx, fx + 5 do put(x, fy + 4, shade(MUZZLE, -30)) end

-- Horns: bone at the root, sheathed past it in void-ice, dark and clear, its light held at the edges and the tips
local function horn(u, v, w, h, d, seed, root)
  for y = v, v + d + h - 1 do
    for x = u, u + 2 * (w + d) - 1 do
      local r = hash(x, y, seed)
      local c = ICE[2 + math.floor(r * 2.99)]
      if r > 0.9 then c = ICE[5] end
      put(x, y, c)
    end
  end
  if root then
    -- Its root's bone shows where the ice has not reached: the inner end of the base's sides
    for y = v + d, v + d + h - 1 do for x = u, u + 1 do put(x, y, shade(hex("#B8AE98"), (hash(x, y, seed + 3) - 0.5) * 16)) end end
  end
end
horn(52, 36, 5, 2, 2, 50, true)
horn(66, 36, 2, 6, 2, 51, false)
horn(72, 36, 1, 3, 1, 52, false)

-- The ice's light: faint along the base, brighter up the rise, brightest at the points
local function icelight(u, v, w, h, d, a0, a1, seed)
  for y = v, v + d + h - 1 do
    for x = u, u + 2 * (w + d) - 1 do
      local t = (y - v - d) / math.max(1, h - 1)
      if y < v + d then t = 0 end
      -- Rises run up the texture toward their top row, so the top of the unwrap is the tip
      local a = a1 + (a0 - a1) * math.max(0, math.min(1, t))
      if hash(x, y, seed) < 0.55 then
        glow(x, y, ICE[5 + (hash(x, y, seed + 1) < 0.4 and 1 or 0)], clamp(a * (0.7 + hash(x, y, seed + 2) * 0.3)))
      end
    end
  end
end
icelight(52, 36, 5, 2, 2, 40, 60, 60)
-- Keep the bone root clear of light
for y = 38, 39 do for x = 52, 53 do glow(x, y, { 0, 0, 0 }, 0) end end
icelight(66, 36, 2, 6, 2, 70, 150, 61)
icelight(72, 36, 1, 3, 1, 160, 220, 62)

-- Ears 2x1x1 at 76,36
box(76, 36, 2, 1, 1, HIDE, 70)
put(77, 37, MUZZLE)

-- Tail 1x10x1 at 82,36 and its tuft 2x3x2 at 86,36, the tuft rimed
box(82, 36, 1, 10, 1, HIDE_DARK, 80)
box(86, 36, 2, 3, 2, HIDE_DARK, 81)
for y = 38, 40 do for x = 86, 93 do if hash(x, y, 82) > 0.55 then put(x, y, FROST[1 + math.floor(hash(x, y, 83) * 2.99)]) end end end

-- Legs: upper 4x7.5x4 at 0,52 with frost only on its top; shin 3x5.5x3 at 16,52, darker toward the hoof; hoof 3.5x1.5x3.5 at 28,52
box(0, 52, 4, 8, 4, HIDE, 90)
hair(0, 56, 16, 8, 91)
box(16, 52, 3, 6, 3, HIDE_DARK, 92)
for y = 55, 60 do for x = 16, 27 do put(x, y, shade(get(x, y), -(y - 55) * 2)) end end
-- Hair hanging over the fetlock: a fringe at the shin's bottom
for x = 16, 27 do if hash(x, 60, 93) < 0.6 then put(x, 60, shade(HIDE_LIGHT, -6)) end end
-- The hoof is 3.5 wide, so its faces fall between texels: cover the whole unwrap first
fill(28, 52, 16, 6, shade(HOOF, -4), 95)
box(28, 52, 4, 2, 4, HOOF, 94)
for x = 28, 43 do put(x, 57, shade(HOOF, 14)) end

img:saveAs(out .. "/aurochs.png")
ice:saveAs(out .. "/aurochs_ice.png")
