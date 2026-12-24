-- Draws the Gisant: entity/palatine/gisant.png, a 512x256 skin of the halls' steel, taken from the very plates block/palatine/metal_* its figure is built of
-- so that it opens on its own seams, over a lean body of ink with a long pale mask; gisant_glow.png, the violet under its lids and down the inside of its
-- steel; and its spawn egg.
-- The boxes follow GisantModel's texOffs. Every texel of the steel is worked out from where it lies on the closed figure, its middle at 0, its foot at 0.
--
-- Run from the repository root, after palatine_textures.lua:
--   Aseprite.exe -b --script-param "out=src/main/resources/assets/voidheart/textures" --script .claude/tools/gisant_textures.lua

local out = app.params["out"] or "src/main/resources/assets/voidheart/textures"
local pc = app.pixelColor
local W, H = 512, 256

local function hex(s)
  return pc.rgba(tonumber(s:sub(2, 3), 16), tonumber(s:sub(4, 5), 16), tonumber(s:sub(6, 7), 16), 255)
end

local function hash(x, y, salt)
  local h = (x * 374761393 + y * 668265263 + (salt or 0) * 2147483647) % 4294967296
  h = ((h ~ (h >> 13)) * 1274126177) % 4294967296
  return (h ~ (h >> 16)) % 1000 / 1000
end

-- The keepers' ramps, dark to light, as verger_textures.lua has them, and the halls' gunmetal
local INK   = { hex("#0C0910"), hex("#130E19"), hex("#1A1423"), hex("#221A2E"), hex("#2C223B"), hex("#382B4C") }
local EDGE  = { hex("#43325E"), hex("#554078"), hex("#6A5193") }
local BONE  = { hex("#6E6678"), hex("#918998"), hex("#ACA4B0"), hex("#C4BDC6"), hex("#D8D2D8"), hex("#E8E3E6") }
local RAW   = { hex("#1E1230"), hex("#2B1945"), hex("#3B225E"), hex("#4E2F7A"), hex("#6A44A8") }
local STEEL = { hex("#0B0D0F"), hex("#111417"), hex("#171B1F"), hex("#1E2328"), hex("#262C32"), hex("#30383F"), hex("#3E4851"), hex("#56626C"), hex("#7D8B95") }
local CRACK = hex("#1A1222")
local CLEAR = pc.rgba(0, 0, 0, 0)
local GLOW  = { 0x8A, 0x5C, 0xE0 }
local PALE  = { 0xD6, 0xC2, 0xFF }

local function canvas(w, h)
  local img = Image(w or W, h or H, ColorMode.RGB)
  img:clear(CLEAR)
  return img
end
local skin, glow = canvas(), canvas()

local function load(path)
  local sprite = app.open(path)
  local img = Image(sprite.width, sprite.height, ColorMode.RGB)
  img:drawSprite(sprite, 1)
  sprite:close()
  return img
end

local function pick(ramp, x, y, salt, base)
  local n = hash(x, y, salt)
  local i = base
  if n < 0.2 then i = i - 1 elseif n > 0.8 then i = i + 1 end
  return ramp[math.max(1, math.min(#ramp, i))]
end

local function put(img, x, y, color)
  if x >= 0 and y >= 0 and x < W and y < H then img:drawPixel(x, y, color) end
end

local function shine(x, y, alpha, color)
  color = color or GLOW
  put(glow, x, y, pc.rgba(color[1], color[2], color[3], math.max(0, math.min(255, math.floor(alpha)))))
end

-- Calls fill(x, y, z, face, px, py) on every texel of a box at texOffs (u, v) sized (w, h, d), x, y and z counted from its low corner, y downward
local function box(u, v, w, h, d, fill)
  local list = {
    { u + d, v, w, d, "top" }, { u + d + w, v, w, d, "bottom" },
    { u, v + d, d, h, "right" }, { u + d, v + d, w, h, "front" }, { u + d + w, v + d, d, h, "left" }, { u + d + w + d, v + d, w, h, "back" },
  }
  for _, f in ipairs(list) do
    for ly = 0, f[4] - 1 do
      for lx = 0, f[3] - 1 do
        local face = f[5]
        local x, y, z
        if face == "top" or face == "bottom" then x, y, z = lx, face == "top" and 0 or h - 1, d - 1 - ly
        elseif face == "right" then x, y, z = 0, ly, d - 1 - lx
        elseif face == "left" then x, y, z = w - 1, ly, lx
        elseif face == "front" then x, y, z = lx, ly, 0
        else x, y, z = w - 1 - lx, ly, d - 1 end
        put(skin, f[1] + lx, f[2] + ly, fill(x, y, z, face, f[1] + lx, f[2] + ly))
      end
    end
  end
end

-- Steel

local tiles = {}
for tx = 0, 1 do
  tiles[tx] = {}
  for ty = 0, 1 do tiles[tx][ty] = load(out .. "/block/palatine/metal_" .. tx .. "_" .. ty .. ".png") end
end
-- A plate two blocks wide, x along and up from the foot
local function plate(x, up)
  local bx, by = math.floor(x / 16), math.floor(up / 16)
  return tiles[bx % 2][by % 2]:getPixel(x % 16, 15 - up % 16)
end

-- One plate of the figure at texOffs (u, v) sized (w, h, d), its low corner at (ox, oz) and its top so far up. A face on the figure's hull is the halls'
-- own steel, one within it raw, ink run down it, and its cut edges bright
local function steel(u, v, w, h, d, ox, top, oz, salt)
  local head = top > 96
  local halfX, foot = head and 8 or 24, head and 96 or 0
  box(u, v, w, h, d, function(x, y, z, face, px, py)
    local sx, up, sz = ox + x, top - 1 - y, oz + z
    local hull = face == "front" and oz == -16 or face == "back" and oz + d == 16 or face == "right" and ox == -halfX or face == "left" and ox + w == halfX
        or face == "top" and (top == 96 or top == 128)
    if hull then
      if face == "top" then return plate(sx + 24, sz + 16) end
      return plate((face == "front" or face == "back") and sx + 24 or sz + 16, up)
    end
    -- How near the rim of its own face
    local a = (face == "right" or face == "left") and math.min(z, d - 1 - z) or math.min(x, w - 1 - x)
    local b = (face == "top" or face == "bottom") and math.min(z, d - 1 - z) or math.min(y, h - 1 - y)
    local rim = math.min(a, b)
    local thin = math.min((face == "top" or face == "bottom") and d or h, (face == "right" or face == "left") and d or w) <= 8
    if rim == 0 then return pick(STEEL, px, py, salt, thin and 7 or 6) end
    if thin then return pick(STEEL, px, py, salt + 1, 5) end
    -- Ink down the inside, in runs that thin as they fall, a light left in the longest
    local along = (face == "right" or face == "left") and z or x
    local run = hash(math.floor(along / 2), 1, salt) * h * 1.15
    if y < run then
      if along % 2 == 0 and hash(math.floor(along / 2), 2, salt) > 0.72 then
        shine(px, py, 120 * (1 - y / math.max(1, run)) + 20)
        return RAW[3]
      end
      return pick(INK, px, py, salt + 2, 3)
    end
    return pick(STEEL, px, py, salt + 3, (up % 16 == 0) and 2 or 3)
  end)
end

for n = 0, 3 do steel(n * 64, 0, 24, 56, 8, n % 2 == 1 and -24 or 0, 56, n >= 2 and 8 or -16, 200 + n * 10) end
for side = 0, 1 do steel(256 + side * 48, 0, 8, 56, 16, side == 1 and -24 or 16, 56, -8, 250 + side * 10) end
steel(0, 72, 24, 40, 8, -12, 96, -16, 270)
steel(64, 72, 24, 40, 8, -12, 96, 8, 280)
for n = 0, 3 do steel(128 + n * 56, 72, 12, 40, 16, n % 2 == 1 and -24 or 12, 96, n >= 2 and 0 or -16, 290 + n * 10) end
steel(352, 72, 16, 32, 16, -8, 128, 0, 340)
steel(416, 72, 8, 32, 16, 0, 128, -16, 350)
steel(464, 72, 8, 32, 16, -8, 128, -16, 360)

-- Its body

-- Ink drawn tight over bone, in long strands
local function flesh(salt, base)
  return function(x, y, z, face, px, py)
    if face == "top" or face == "bottom" then return pick(INK, px, py, salt, 2) end
    local along = (face == "front" or face == "back") and x or z
    local strand = hash(along, math.floor((y + along * 3) / 9), salt + 1)
    if strand > 0.9 then return pick(EDGE, px, py, salt + 2, 1) end
    return pick(INK, px, py, salt + 3, base + (strand < 0.3 and -1 or 0))
  end
end

-- A narrow chest: ribs bowed to either side of a seam alight, a waist drawn in
box(0, 128, 22, 42, 14, function(x, y, z, face, px, py)
  if face == "top" or face == "bottom" then return pick(INK, px, py, 11, 2) end
  local along = (face == "front" or face == "back") and math.abs(x - 10.5) or 11 + z
  if (face == "front" or face == "back") and along < 1 then
    if face == "front" and y > 3 and y < 30 then
      shine(px, py, 190 - math.abs(y - 13) * 8, PALE)
      return RAW[5]
    end
    return (y % 4 == 0) and EDGE[2] or INK[1]
  end
  if y < 27 then
    local bow = (y + math.floor(along * along / 40)) % 5
    if bow == 0 then return pick(EDGE, px, py, 12, 2) end
    if bow == 1 then return pick(EDGE, px, py, 13, 1) end
    if bow == 4 then return INK[1] end
    return pick(INK, px, py, 14, 3)
  end
  return flesh(15, 4)(x, y, z, face, px, py)
end)
box(196, 128, 7, 12, 7, function(x, y, z, face, px, py)
  if y % 3 == 0 then return pick(EDGE, px, py, 21, 1) end
  return pick(INK, px, py, 22, y % 3 == 1 and 4 or 2)
end)
box(72, 128, 7, 26, 8, flesh(31, 4))
box(102, 128, 6, 26, 7, function(x, y, z, face, px, py)
  -- A greave of its steel over the shin
  if face == "front" and x > 0 and x < 5 and y > 3 then return x == 1 and STEEL[8] or x == 4 and STEEL[4] or pick(STEEL, px, py, 32, 6) end
  return flesh(33, 4)(x, y, z, face, px, py)
end)
box(128, 128, 6, 34, 6, flesh(41, 5))
box(152, 128, 5, 34, 5, function(x, y, z, face, px, py)
  -- Bound at the wrist by three rings
  if y > 21 and y < 31 and y % 3 ~= 0 then return pick(STEEL, px, py, 42, y % 3 == 1 and 8 or 6) end
  return flesh(43, 5)(x, y, z, face, px, py)
end)
box(172, 128, 6, 7, 6, function(x, y, z, face, px, py) return pick(INK, px, py, 51, y < 2 and 6 or 5) end)
box(172, 142, 2, 6, 2, function(x, y, z, face, px, py) return y > 3 and pick(BONE, px, py, 52, 2) or pick(INK, px, py, 53, 6) end)

box(224, 128, 10, 22, 9, function(x, y, z, face, px, py)
  if face == "front" then return pick(RAW, px, py, 61, 1) end
  return flesh(62, 4)(x, y, z, face, px, py)
end)

-- The mask: a long narrow face asleep, its lids drawn out to its temples as a king's painted eyes, light under them, a straight plaited beard for a chin
local MASK = {
  "..45554..",
  ".4566654.",
  "456666654",
  "456656654",
  "455655654",
  "433656334",
  "422454224",
  "4LL454LL4",
  "L4545454L",
  "354565453",
  "354565453",
  "344565443",
  "334464433",
  ".3444443.",
  ".32cCc23.",
  "..34443..",
  "...343...",
  "...2b2...",
  "...b2b...",
  "...2b2...",
}
box(262, 128, 9, 20, 2, function(x, y, z, face, px, py)
  local c = MASK[y + 1]:sub(x + 1, x + 1)
  if c == "." then return CLEAR end
  if face == "back" then return pick(RAW, px, py, 71, 1) end
  if face ~= "front" then return pick(BONE, px, py, 72, 2) end
  if c == "L" then
    shine(px, py, 255, PALE)
    return hex("#B79CF0")
  end
  if c == "c" then return CRACK end
  if c == "C" then shine(px, py, 120) return RAW[4] end
  if c == "b" then return pick(INK, px, py, 73, 5) end
  -- Cracked down from the brow past one eye
  if (x == 6 and y < 4) or (x == 5 and y >= 4 and y < 6) then return y % 3 == 1 and BONE[2] or CRACK end
  return pick(BONE, px, py, 74, tonumber(c))
end)

-- The cloth of ink that hangs behind it, worn to strips
box(0, 190, 20, 54, 0, function(x, y, z, face, px, py)
  if face ~= "front" then return CLEAR end
  local n = math.floor(x / 4)
  local across = x % 4
  local hem = 52 - 16 * hash(n, 1, 81) - math.abs(across - 1.5) * 3
  if y > hem or (across == 3 and y > 20 + 20 * hash(n, 2, 81)) then return CLEAR end
  if y > hem - 2 then return pick(EDGE, px, py, 82, 1) end
  if across == 0 then return pick(INK, px, py, 83, 2) end
  return pick(INK, px, py, 84, 3 + (across == 1 and 1 or 0))
end)

-- The glaive: a dark shaft bound at every hand's breadth, a socket, and a broad blade of steel with a violet edge

box(352, 0, 3, 3, 69, function(x, y, z, face, px, py)
  if face == "front" or face == "back" then return STEEL[7] end
  local band = z % 23
  if band < 3 then return pick(STEEL, px, py, 91, band == 1 and 9 or 7) end
  local off = (face == "top" or face == "bottom") and x or y
  if (z + off * 2) % 6 == 0 then return pick(EDGE, px, py, 92, 1) end
  return pick(INK, px, py, 93, off == 1 and 5 or 3)
end)
box(284, 128, 5, 5, 8, function(x, y, z, face, px, py)
  return pick(STEEL, px, py, 94, (z == 0 or z == 7) and 9 or z % 3 == 0 and 4 or 6)
end)

-- What of the blade there is so far along it and so far down from its spine, tall at that place
local function blade(down, tall, along, px, py, salt)
  if down >= tall then return CLEAR end
  local edge = tall - 1 - down
  if edge < 1 then
    shine(px, py, 210, PALE)
    return hex("#B79CF0")
  end
  if edge < 2 then return pick(STEEL, px, py, salt, 9) end
  if edge < 4 then return pick(STEEL, px, py, salt, 8) end
  if down < 1 then return STEEL[8] end
  -- A groove along it, inked
  if down >= 3 and down < 5 then return down == 3 and STEEL[2] or RAW[2] end
  return pick(STEEL, px, py, salt + 1, (along + down) % 9 == 0 and 5 or 6)
end
box(310, 128, 2, 16, 22, function(x, y, z, face, px, py)
  -- It widens from the socket
  local tall = math.min(16, 7 + math.floor((21 - z) * 0.7 + 0.5))
  if face == "bottom" then return z < 9 and hex("#B79CF0") or CLEAR end
  if face == "back" then return y < 7 and STEEL[6] or CLEAR end
  return blade(y, tall, z, px, py, 95)
end)
box(358, 128, 2, 13, 24, function(x, y, z, face, px, py)
  local t = (23 - z) / 23
  local tall = math.max(1, math.floor(13 * math.sqrt(math.max(0, 1 - t * t)) + 0.5))
  if face == "bottom" then return tall >= 13 and hex("#B79CF0") or CLEAR end
  if face == "front" then return y < 1 and STEEL[9] or CLEAR end
  return blade(y, tall, z + 5, px, py, 97)
end)
box(410, 128, 2, 6, 12, function(x, y, z, face, px, py)
  local tall = math.floor((12 - z) * 0.5 + 0.5)
  if 5 - y >= tall then return CLEAR end
  return pick(STEEL, px, py, 99, 5 - y == tall - 1 and 9 or 7)
end)

app.fs.makeAllDirectories(out .. "/entity/palatine")
skin:saveAs(out .. "/entity/palatine/gisant.png")
glow:saveAs(out .. "/entity/palatine/gisant_glow.png")

-- The egg keeps the Wraith Scarab's shape, its shades ranked onto the steel and its spots turned to the mask's bone
local src = load(out .. "/item/wraith_scarab_spawn_egg.png")
local shades, seen = {}, {}
local function light(v) return pc.rgbaR(v) + pc.rgbaG(v) + pc.rgbaB(v) end
for px in src:pixels() do
  local v = px()
  if pc.rgbaA(v) > 0 and not seen[v] then seen[v] = true shades[#shades + 1] = v end
end
table.sort(shades, function(a, b) return light(a) < light(b) end)
local ramp = { STEEL[1], STEEL[3], STEEL[5], STEEL[7], STEEL[8], BONE[3], BONE[5] }
local rank = {}
for i, v in ipairs(shades) do rank[v] = ramp[1 + math.floor((i - 1) * (#ramp - 1) / math.max(1, #shades - 1) + 0.5)] end
for px in src:pixels() do
  local v = px()
  if pc.rgbaA(v) > 0 then px(rank[v]) end
end
src:saveAs(out .. "/item/gisant_spawn_egg.png")
