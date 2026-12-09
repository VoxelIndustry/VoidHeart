-- Draws the Penitent's textures: its robe soaked, its robe dried by a burn, and the two glow sheets laid over it, its lamp's flame low and yellow or,
-- near gas, tall and blue, each with the faint glint of its eyes deep in the hood.
-- Run with Aseprite: --script-param "out=<folder>" --script this file. Writes penitent.png, penitent_dry.png, penitent_lamp.png and penitent_lamp_gas.png.
-- Each box of PenitentModel is painted where its texOffs unwraps it: top and bottom side by side, then right, front, left and back in a row.
local out = app.params["out"]
local pc = app.pixelColor
local W, H = 64, 64

local function hash(x, y, seed)
  local n = (x * 73856093) ~ (y * 19349663) ~ (seed * 83492791)
  n = (n ~ (n >> 13)) * 1274126177
  return ((n ~ (n >> 16)) & 0xFFFF) / 0xFFFF
end

local function clamp(v) return math.max(0, math.min(255, math.floor(v + 0.5))) end
local function shade(c, d) return { clamp(c[1] + d), clamp(c[2] + d), clamp(c[3] + d) } end
local function mix(a, b, t) return { clamp(a[1] + (b[1] - a[1]) * t), clamp(a[2] + (b[2] - a[2]) * t), clamp(a[3] + (b[3] - a[3]) * t) } end

local function blank()
  local img = Image(W, H, ColorMode.RGB)
  for y = 0, H - 1 do for x = 0, W - 1 do img:drawPixel(x, y, pc.rgba(0, 0, 0, 0)) end end
  return img
end

local SHADOW = { 14, 12, 14 }
local WOOD = { 84, 64, 44 }
local IRON = { 70, 72, 78 }
local BRASS = { 150, 116, 58 }
local GLASS = { 58, 50, 36 }
local SALT = { 222, 218, 208 }
local CHAR = { 34, 28, 24 }

local function paint(dry)
  local img = blank()
  local function put(x, y, c) if x >= 0 and x < W and y >= 0 and y < H then img:drawPixel(x, y, pc.rgba(c[1], c[2], c[3], 255)) end end
  local function get(x, y) local c = img:getPixel(x, y) return { pc.rgbaR(c), pc.rgbaG(c), pc.rgbaB(c) } end

  -- Soaked sackcloth is dark and cool, dried it is pale and crusted with salt
  local SACK = dry and { 140, 124, 98 } or { 82, 74, 64 }
  local SACK_DARK = dry and { 104, 90, 70 } or { 56, 50, 46 }
  local ROPE = dry and { 160, 140, 100 } or { 98, 86, 66 }
  local SKIN = { 92, 84, 80 }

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
    fill(u + d, v, w, d, shade(c, 12), seed)
    fill(u + d + w, v, w, d, shade(c, -22), seed + 1)
    fill(u, v + d, d, h, shade(c, -8), seed + 2)
    fill(u + d, v + d, w, h, c, seed + 3)
    fill(u + d + w, v + d, d, h, shade(c, -8), seed + 4)
    fill(u + d + w + d, v + d, w, h, shade(c, -12), seed + 5)
    for x = u, u + 2 * (w + d) - 1 do
      put(x, v + d, shade(get(x, v + d), 10))
      put(x, v + d + h - 1, shade(get(x, v + d + h - 1), -12))
    end
    return u + d, v + d
  end

  -- The weave of sackcloth: every other texel a shade apart, in crossing rows
  local function weave(x0, y0, w, h)
    for y = y0, y0 + h - 1 do
      for x = x0, x0 + w - 1 do
        if (x + y) % 2 == 0 then put(x, y, shade(get(x, y), -6)) end
      end
    end
  end

  -- Soaked: dark wet streaks running down from where water gathers. Dry: salt left in white tide lines and crust, charred at its edges.
  local function weather(x0, y0, w, h, seed)
    for x = x0, x0 + w - 1 do
      if dry then
        local line = y0 + math.floor(hash(x, 0, seed) * h)
        for y = y0, y0 + h - 1 do
          local r = hash(x, y, seed + 1)
          if y == line or r < 0.06 then put(x, y, mix(get(x, y), SALT, 0.65)) end
        end
      elseif hash(x, 0, seed) < 0.3 then
        local from = y0 + math.floor(hash(x, 1, seed) * h * 0.5)
        for y = from, y0 + h - 1 do put(x, y, mix(get(x, y), SACK_DARK, 0.55)) end
      end
    end
  end

  local function band(u, v, w, d, row0, row1, c, seed)
    fill(u, v + d + row0, 2 * (w + d), row1 - row0 + 1, c, seed, 6)
  end

  -- Trunk: sackcloth over a bowed back, a seam down its spine.
  box(0, 0, 8, 12, 5, SACK, 1)
  weave(0, 5, 26, 12)
  weather(0, 5, 26, 12, 2)
  for y = 5, 16 do put(18 + 4, y, shade(SACK_DARK, -8)) end

  -- Skirt: the robe's lower half, a rope cincture at its top, its hem ragged and, dried, white with salt.
  local fx, fy = box(26, 0, 9, 9, 6, SACK, 10)
  weave(26, 6, 30, 9)
  weather(26, 6, 30, 9, 11)
  band(26, 0, 9, 6, 0, 0, ROPE, 12)
  for x = 26, 55, 2 do put(x, 6, shade(ROPE, 18)) end
  -- the cord's knotted ends hanging at its front
  for y = fy + 1, fy + 4 do put(fx + 2, y, ROPE) end
  put(fx + 2, fy + 5, shade(ROPE, -20))
  for x = 26, 55 do
    if hash(x, 99, 13) < 0.4 then put(x, 14, dry and mix(SACK, SALT, 0.8) or SHADOW) end
  end

  -- Hood: deep and drooping, its face a hollow of shadow with the cloth's edge lit round it.
  fx, fy = box(0, 17, 9, 8, 8, SACK, 20)
  weave(0, 25, 34, 8)
  weather(0, 25, 34, 8, 21)
  for y = fy + 1, fy + 7 do
    for x = fx + 1, fx + 7 do
      local edge = (x == fx + 1 or x == fx + 7 or y == fy + 1)
      put(x, y, edge and mix(SHADOW, SACK_DARK, 0.5) or SHADOW)
    end
  end
  for x = fx, fx + 8 do put(x, fy, shade(SACK, 14)) end
  if dry then
    -- the burn that dried it scorched its brim
    for x = fx, fx + 8 do if hash(x, 5, 22) < 0.6 then put(x, fy, CHAR) end end
    for x = 8, 16 do if hash(x, 6, 23) < 0.5 then put(x, 17 + 7, mix(SACK, CHAR, 0.6)) end end
  end

  -- Cowl: the hood's drape down its back.
  box(34, 17, 7, 7, 3, SACK_DARK, 30)
  weave(34, 20, 20, 7)
  weather(34, 20, 20, 7, 31)

  -- Arms: sackcloth sleeves, bare grey hands at their ends.
  box(0, 33, 3, 11, 3, SACK, 40)
  box(12, 33, 3, 11, 3, SACK, 41)
  weave(0, 36, 24, 11)
  band(0, 33, 3, 3, 8, 10, SKIN, 42)
  band(12, 33, 3, 3, 8, 10, SKIN, 43)
  fill(6, 33, 3, 3, SKIN, 44)
  fill(18, 33, 3, 3, SKIN, 45)
  for x = 0, 23 do put(x, 36 + 7, shade(SACK_DARK, -10)) end

  -- Legs: wrapped in rags to the knee, bare feet below.
  box(24, 33, 3, 12, 3, SACK_DARK, 50)
  for y = 36, 44, 2 do for x = 24, 35 do put(x, y, shade(get(x, y), -10)) end end
  band(24, 33, 3, 3, 9, 11, SKIN, 51)
  fill(30, 33, 3, 3, shade(SKIN, -20), 52)

  -- The pole: grey, salt-bleached wood, banded with iron where it is gripped.
  box(60, 0, 1, 40, 1, WOOD, 60)
  for y = 1, 40 do
    for x = 60, 63 do
      if hash(x, y, 61) < 0.15 then put(x, y, shade(WOOD, -14)) end
      if dry and hash(x, y, 62) < 0.08 then put(x, y, mix(WOOD, SALT, 0.5)) end
    end
  end
  for x = 60, 63 do put(x, 1, IRON) put(x, 2, shade(IRON, -12)) put(x, 30, IRON) put(x, 31, IRON) end

  -- The hook: dark iron, rusting.
  box(36, 33, 1, 1, 4, IRON, 70)
  box(46, 33, 1, 3, 1, IRON, 71)
  put(46 + 1, 34 + 2, { 104, 60, 38 }) put(36 + 4 + 1, 37, { 96, 56, 36 })

  -- The lamp: a brass cage round smoked glass, its cap and bail brass.
  fx, fy = box(36, 40, 3, 4, 3, BRASS, 80)
  for x = 36, 47 do
    for y = 43, 46 do
      local col = (x - 36) % 3
      if col == 1 and y >= 44 and y <= 45 then put(x, y, GLASS) end
    end
  end
  box(48, 40, 2, 1, 2, shade(BRASS, -10), 81)
  box(48, 43, 1, 2, 1, shade(BRASS, -20), 82)
  return img
end

-- The glow sheets: clear but for the flame in each of the lamp's panes and the eyes in the hood.
local function glow(gas)
  local img = blank()
  local function put(x, y, c, a) img:drawPixel(x, y, pc.rgba(c[1], c[2], c[3], a or 255)) end
  -- The lamp's four sides are rows 43 to 46 of x 36 to 47, three texels a side; the flame burns in each side's middle column
  for side = 0, 3 do
    local x = 36 + side * 3 + 1
    if gas then
      put(x, 43, { 120, 200, 255 })
      put(x, 44, { 90, 170, 255 })
      put(x, 45, { 60, 130, 240 })
      put(x, 46, { 40, 90, 200 })
      put(x - 1, 45, { 40, 90, 200 }, 160)
      put(x + 1, 45, { 40, 90, 200 }, 160)
    else
      put(x, 45, { 255, 210, 110 })
      put(x, 46, { 230, 140, 50 })
    end
  end
  -- The eyes, two dim points deep in the hood's hollow
  local eyes = gas and { 130, 180, 220 } or { 210, 190, 150 }
  put(8 + 2, 25 + 4, eyes, 150)
  put(8 + 6, 25 + 4, eyes, 150)
  return img
end

paint(false):saveAs(out .. "/penitent.png")
paint(true):saveAs(out .. "/penitent_dry.png")
glow(false):saveAs(out .. "/penitent_lamp.png")
glow(true):saveAs(out .. "/penitent_lamp_gas.png")
