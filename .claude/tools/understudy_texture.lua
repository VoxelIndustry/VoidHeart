-- Draws the Understudy's texture: a tailor's dummy from the theatre's wardrobe. A blank head and a padded dress form of worn linen, seamed and pinned,
-- a tape measure hung round the shoulders; limbs of turned beech dowels with ball joints held by brass pins; and the gilded stage props it plays
-- back, painted wood that only looks like steel from the stalls.
-- Run with Aseprite: --script-param "out=<folder>" --script this file. Writes understudy.png.
-- Each box of UnderstudyModel is painted where its texOffs unwraps it: top and bottom side by side, then right, front, left and back in a row.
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

local LINEN = { 206, 192, 162 }
local LINEN_DARK = { 168, 150, 120 }
local SEAM = { 132, 114, 88 }
local WOOD = { 150, 104, 62 }
local WOOD_DARK = { 102, 66, 38 }
local WOOD_LIGHT = { 186, 138, 86 }
local BRASS = { 196, 156, 74 }
local BRASS_LIGHT = { 238, 206, 122 }
local TAPE = { 218, 190, 84 }
local TICK = { 40, 34, 28 }
local PIN_RED = { 176, 40, 44 }
local PIN_BLACK = { 30, 28, 34 }
local GILT = { 200, 158, 66 }
local GILT_LIGHT = { 240, 210, 126 }
local GILT_DARK = { 128, 92, 40 }
local SILVER = { 176, 180, 188 }
local SILVER_LIGHT = { 222, 226, 232 }
local RED = { 146, 36, 40 }
local LEATHER = { 96, 46, 34 }

local img = Image(W, H, ColorMode.RGB)
for y = 0, H - 1 do for x = 0, W - 1 do img:drawPixel(x, y, pc.rgba(0, 0, 0, 0)) end end
local function put(x, y, c) if x >= 0 and x < W and y >= 0 and y < H then img:drawPixel(x, y, pc.rgba(c[1], c[2], c[3], 255)) end end
local function get(x, y) local c = img:getPixel(x, y) return { pc.rgbaR(c), pc.rgbaG(c), pc.rgbaB(c) } end
local function painted_at(x, y) return pc.rgbaA(img:getPixel(x, y)) > 0 end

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
  fill(f.top[1], f.top[2], f.top[3], f.top[4], shade(c, 14), seed, spread)
  fill(f.bottom[1], f.bottom[2], f.bottom[3], f.bottom[4], shade(c, -24), seed + 1, spread)
  fill(f.right[1], f.right[2], f.right[3], f.right[4], shade(c, -8), seed + 2, spread)
  fill(f.front[1], f.front[2], f.front[3], f.front[4], c, seed + 3, spread)
  fill(f.left[1], f.left[2], f.left[3], f.left[4], shade(c, -8), seed + 4, spread)
  fill(f.back[1], f.back[2], f.back[3], f.back[4], shade(c, -14), seed + 5, spread)
  for x = u, u + 2 * (w + d) - 1 do
    put(x, v + d, shade(get(x, v + d), 12))
    put(x, v + d + h - 1, shade(get(x, v + d + h - 1), -14))
  end
  return f
end

-- Linen: a weave of faint crossing threads and darker wear
local function linen(u, v, w, h, d, seed)
  local f = box(u, v, w, h, d, LINEN, seed, 6)
  for x = u, u + 2 * (w + d) - 1 do
    for y = v, v + d + h - 1 do
      local c = get(x, y)
      if painted_at(x, y) then
        if (x + y) % 2 == 0 and hash(x, y, seed + 9) < 0.35 then put(x, y, shade(c, -6)) end
        if hash(x, y, seed + 13) < 0.04 then put(x, y, mix(c, LINEN_DARK, 0.7)) end
      end
    end
  end
  return f
end

-- Turned beech: grain running along the dowel, darker rings where the lathe cut
local function wood(u, v, w, h, d, seed, base)
  base = base or WOOD
  local f = box(u, v, w, h, d, base, seed, 6)
  for _, name in ipairs({ "right", "front", "left", "back" }) do
    local r = f[name]
    for x = r[1], r[1] + r[3] - 1 do
      local streak = hash(x, 0, seed + 21)
      for y = r[2], r[2] + r[4] - 1 do
        local c = get(x, y)
        if streak < 0.3 then c = mix(c, WOOD_DARK, 0.3) elseif streak > 0.8 then c = mix(c, WOOD_LIGHT, 0.3) end
        if hash(x, y, seed + 23) < 0.06 then c = shade(c, -14) end
        put(x, y, c)
      end
    end
  end
  return f
end

-- A ball joint: turned wood with a brass pin through its side faces
local function joint(u, v, seed)
  local f = wood(u, v, 3, 3, 3, seed, WOOD_LIGHT)
  for _, name in ipairs({ "right", "left" }) do
    local r = f[name]
    put(r[1] + 1, r[2] + 1, BRASS_LIGHT)
  end
  for _, name in ipairs({ "front", "back" }) do
    local r = f[name]
    put(r[1] + 1, r[2] + 1, mix(WOOD_LIGHT, WOOD_DARK, 0.5))
  end
end

local function gilt(u, v, w, h, d, seed)
  local f = box(u, v, w, h, d, GILT, seed, 10)
  for x = u, u + 2 * (w + d) - 1 do
    for y = v, v + d + h - 1 do
      local r = hash(x, y, seed + 31)
      if not painted_at(x, y) then r = 0.5 end
      if r < 0.08 then put(x, y, GILT_DARK) elseif r > 0.93 then put(x, y, GILT_LIGHT) end
      -- The gilt worn through to the wood here and there
      if painted_at(x, y) and hash(x, y, seed + 37) < 0.04 then put(x, y, WOOD) end
    end
  end
  return f
end

local function painted(u, v, w, h, d, c, light, seed)
  local f = box(u, v, w, h, d, c, seed, 8)
  for x = u, u + 2 * (w + d) - 1 do
    for y = v, v + d + h - 1 do
      local r = hash(x, y, seed + 41)
      if not painted_at(x, y) then r = 0.5 end
      if r > 0.9 then put(x, y, light) elseif r < 0.04 then put(x, y, WOOD) end
    end
  end
  return f
end

-- The head: a blank linen egg, seamed down its middle front and back, a small maker's label at the nape
do
  local f = linen(0, 0, 6, 8, 6, 10)
  for _, name in ipairs({ "front", "back" }) do
    local r = f[name]
    for y = r[2], r[2] + r[4] - 1 do put(r[1] + 3, y, mix(get(r[1] + 3, y), SEAM, 0.7)) end
  end
  local top = f.top
  for x = top[1], top[1] + top[3] - 1 do put(x, top[2] + 3, mix(get(x, top[2] + 3), SEAM, 0.5)) end
  local back = f.back
  for x = back[1] + 1, back[1] + 2 do for y = back[2] + 5, back[2] + 6 do put(x, y, { 232, 224, 204 }) end end
  put(back[1] + 1, back[2] + 6, { 120, 30, 40 })
end
-- The neck: a stub of turned wood
wood(24, 0, 3, 2, 3, 20)

-- The dress form: a padded linen chest seamed down front and back, a tape measure hung round the shoulders, and pins
do
  local f = linen(0, 16, 8, 6, 5, 30)
  for _, name in ipairs({ "front", "back" }) do
    local r = f[name]
    for _, sx in ipairs({ 2, 5 }) do
      for y = r[2], r[2] + r[4] - 1 do put(r[1] + sx, y, mix(get(r[1] + sx, y), SEAM, 0.55)) end
    end
  end
  -- The tape: over each shoulder and down the front, ticked every other pixel
  local front = f.front
  for y = front[2], front[2] + 4 do
    put(front[1] + 1, y, (y % 2 == 0) and TICK or TAPE)
    put(front[1] + 6, y + 1, (y % 2 == 1) and TICK or TAPE)
  end
  local top = f.top
  for z = top[2], top[2] + top[4] - 1 do
    put(top[1] + 1, z, TAPE)
    put(top[1] + 6, z, TAPE)
  end
  local back = f.back
  put(back[1] + 1, back[2], TAPE) put(back[1] + 6, back[2], TAPE)
  put(back[1] + 1, back[2] + 1, TICK) put(back[1] + 6, back[2] + 1, TAPE)
  -- Pins stuck in the padding
  put(front[1] + 3, front[2] + 2, PIN_RED)
  put(front[1] + 4, front[2] + 4, PIN_BLACK)
  put(f.left[1] + 2, f.left[2] + 1, PIN_RED)
  put(back[1] + 4, back[2] + 3, PIN_BLACK)
end
-- The waist, drawn in and darker where hands have held it, with a brass band
do
  local f = linen(26, 16, 6, 3, 4, 40)
  for x = 26, 26 + 2 * (6 + 4) - 1 do
    put(x, 16 + 4, mix(get(x, 16 + 4), LINEN_DARK, 0.6))
    put(x, 16 + 4 + 2, BRASS)
  end
  for x = 26 + 4, 26 + 4 + 6 - 1 do put(x, 16 + 4 + 2, (x % 3 == 0) and BRASS_LIGHT or BRASS) end
end
-- The hips, a corded hem along their foot
do
  local f = linen(0, 28, 8, 3, 5, 50)
  for x = 0, 2 * (8 + 5) - 1 do put(x, 28 + 5 + 2, (x % 2 == 0) and SEAM or LINEN_DARK) end
end

-- Limbs: ball joints, dowels and hands of beech, feet as plain blocks
joint(48, 0, 60)
wood(48, 6, 2, 9, 2, 70)
do
  local f = wood(60, 0, 3, 3, 3, 80, WOOD_LIGHT)
  -- Knuckles cut across the front of the hand
  local front = f.front
  for x = front[1], front[1] + 2 do put(x, front[2] + 1, mix(WOOD_LIGHT, WOOD_DARK, 0.5)) end
end
joint(72, 0, 90)
wood(56, 6, 2, 9, 2, 100)
do
  local f = wood(64, 6, 3, 1, 4, 110, WOOD_DARK)
  for _, r in pairs(f) do put(r[1], r[2], shade(get(r[1], r[2]), 10)) end
end

-- Props --------------------------------------------------------------------------------------------------------------

-- Sword: a leather grip, gilt pommel and guard, a blade of silvered wood
painted(0, 40, 1, 1, 4, LEATHER, shade(LEATHER, 20), 200)
gilt(10, 40, 2, 2, 1, 210)
gilt(16, 40, 4, 2, 1, 220)
do
  local f = painted(0, 45, 1, 2, 10, SILVER, SILVER_LIGHT, 230)
  -- A fuller of darker silver down each flat
  for _, name in ipairs({ "right", "left" }) do
    local r = f[name]
    for x = r[1], r[1] + r[3] - 1 do put(x, r[2], mix(get(x, r[2]), SILVER_LIGHT, 0.4)) end
  end
end

-- Axe: a red-banded haft and a silvered head edged in gilt
do
  local f = wood(26, 40, 1, 1, 15, 240)
  for _, name in ipairs({ "right", "front", "left", "back" }) do
    local r = f[name]
    for x = r[1], r[1] + r[3] - 1 do
      if (x - r[1]) % 5 == 2 then for y = r[2], r[2] + r[4] - 1 do put(x, y, RED) end end
    end
  end
  local top = f.top
  for x = top[1], top[1] + top[3] - 1 do
    for y = top[2], top[2] + top[4] - 1 do if (y - top[2]) % 5 == 2 then put(x, y, RED) end end
  end
  local bottom = f.bottom
  for x = bottom[1], bottom[1] + bottom[3] - 1 do
    for y = bottom[2], bottom[2] + bottom[4] - 1 do if (y - bottom[2]) % 5 == 2 then put(x, y, RED) end end
  end
end
do
  local f = painted(58, 40, 2, 5, 4, SILVER, SILVER_LIGHT, 250)
  for _, name in ipairs({ "right", "left" }) do
    local r = f[name]
    -- The cutting edge forward, gilt along the spine behind it
    for y = r[2], r[2] + r[4] - 1 do
      put(r[1], y, SILVER_LIGHT)
      put(r[1] + r[3] - 1, y, GILT)
    end
  end
end

-- Trident: all gilt, the haft wound with red cord
do
  local f = gilt(90, 0, 1, 1, 17, 260)
  for _, name in ipairs({ "right", "front", "left", "back" }) do
    local r = f[name]
    for x = r[1], r[1] + r[3] - 1 do
      if (x - r[1]) % 4 == 0 and x - r[1] > 11 then for y = r[2], r[2] + r[4] - 1 do put(x, y, RED) end end
    end
  end
end
gilt(104, 40, 5, 1, 1, 270)
gilt(104, 42, 1, 1, 4, 280)
gilt(114, 42, 1, 1, 3, 290)

-- Mace: a plain haft and a gilt head studded dark
wood(70, 40, 1, 1, 10, 300)
do
  local f = gilt(92, 40, 3, 3, 3, 310)
  for _, r in pairs(f) do
    put(r[1] + 1, r[2] + 1, GILT_DARK)
  end
end

-- Bow: gilt limbs on a red grip
painted(104, 48, 1, 1, 4, RED, shade(RED, 30), 320)
gilt(114, 48, 1, 1, 5, 330)
gilt(104, 54, 1, 1, 1, 340)

img:saveAs(out .. "/understudy.png")
