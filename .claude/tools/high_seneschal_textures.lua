-- Draws the High Seneschal: entity/palatine/high_seneschal.png and _glow, the 512x256 skin it stands in; seneschal_stone.png, the halls' ashlar in one sheet for
-- the arms it draws out of a statue; seneschal_ink.png, what they are strung on; seneschal_veins.png and _seam.png, the light in them; seneschal_face.png and _glow, the mask it sets on the statue's head, at a
-- pixel to a sixteenth of a block; seneschal_socket.png, the light in the statue's chest; seneschal_light.png, the light it is knelt to; and its spawn egg.
-- The skin's boxes follow HighSeneschalModel's texOffs.
--
-- Run from the repository root, after palatine_textures.lua:
--   Aseprite.exe -b --script-param "out=src/main/resources/assets/voidheart/textures" --script .claude/tools/high_seneschal_textures.lua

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

-- The keepers' ramps, as gisant_textures.lua has them, and the halls' ashlar
local INK   = { hex("#0C0910"), hex("#130E19"), hex("#1A1423"), hex("#221A2E"), hex("#2C223B"), hex("#382B4C") }
local EDGE  = { hex("#43325E"), hex("#554078"), hex("#6A5193") }
local BONE  = { hex("#4C4456"), hex("#6E6678"), hex("#918998"), hex("#ACA4B0"), hex("#C4BDC6"), hex("#D8D2D8"), hex("#E8E3E6") }
local RAW   = { hex("#1E1230"), hex("#2B1945"), hex("#3B225E"), hex("#4E2F7A"), hex("#6A44A8") }
local STEEL = { hex("#111417"), hex("#171B1F"), hex("#1E2328"), hex("#262C32"), hex("#30383F"), hex("#3E4851"), hex("#56626C"), hex("#7D8B95") }
local CLEAR = pc.rgba(0, 0, 0, 0)
local PALE  = { 0xD6, 0xC2, 0xFF }
local GREEN = { 0x9E, 0xFF, 0xC7 }

local function canvas(w, h)
  local img = Image(w or W, h or H, ColorMode.RGB)
  img:clear(CLEAR)
  return img
end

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

local function shade(v, by)
  return pc.rgba(math.max(0, math.min(255, math.floor(pc.rgbaR(v) * by))), math.max(0, math.min(255, math.floor(pc.rgbaG(v) * by))), math.max(0, math.min(255, math.floor(pc.rgbaB(v) * by))), 255)
end

local dir = out .. "/entity/palatine/"
app.fs.makeAllDirectories(out .. "/entity/palatine")

-- Its arms' stone: the ashlar's eight by four tiles in one

local stone = canvas(128, 64)
for tx = 0, 7 do
  for ty = 0, 3 do
    local tile = load(out .. "/block/palatine/ashlar_" .. tx .. "_" .. ty .. ".png")
    for y = 0, 15 do
      for x = 0, 15 do stone:drawPixel(tx * 16 + x, (3 - ty) * 16 + y, tile:getPixel(x, y)) end
    end
  end
end
stone:saveAs(dir .. "seneschal_stone.png")
local function ashlar(x, y) return stone:getPixel(x % 128, y % 64) end

-- What they are strung on: ink drawn in strands along the arm, tiling

local ink = canvas(64, 64)
for y = 0, 63 do
  local row = hash(y, 0, 5)
  for x = 0, 63 do
    local strand = hash(math.floor(((x + y * 5) % 64) / 8), y, 6)
    local v = pick(INK, x, y, 7, row > 0.6 and 4 or 3)
    if strand > 0.86 then v = pick(EDGE, x, y, 8, 1) elseif strand < 0.2 then v = INK[1] end
    ink:drawPixel(x, y, v)
  end
end
ink:saveAs(dir .. "seneschal_ink.png")

-- The light in its arms: cracks through the ashlar over the same sheet, and what shows between their pieces, both grey, coloured as they are drawn

-- Cells of a wrapped net, its lines wandering and broken off in places, so no way along the sheet shows
local veins = canvas(128, 64)
local seeds = {}
for j = 0, 3 do
  for i = 0, 7 do
    seeds[#seeds + 1] = { i * 16 + (j % 2) * 8 + (hash(i, j, 31) - 0.5) * 15, j * 16 + 8 + (hash(i, j, 32) - 0.5) * 13 }
  end
end
local function smooth(x, y, salt, wide)
  local fx, fy = x / wide, y / wide
  local ix, iy = math.floor(fx), math.floor(fy)
  local tx, ty = fx - ix, fy - iy
  tx, ty = tx * tx * (3 - 2 * tx), ty * ty * (3 - 2 * ty)
  local function at(i, j) return hash(i % (128 // wide), j % (64 // wide), salt) end
  local top, low = at(ix, iy) * (1 - tx) + at(ix + 1, iy) * tx, at(ix, iy + 1) * (1 - tx) + at(ix + 1, iy + 1) * tx
  return top * (1 - ty) + low * ty
end
for y = 0, 63 do
  for x = 0, 127 do
    local wx, wy = x + (smooth(x, y, 33, 8) - 0.5) * 9, y + (smooth(x, y, 34, 8) - 0.5) * 9
    local first, second = 1e9, 1e9
    for _, seed in ipairs(seeds) do
      local dx, dy = math.abs(wx - seed[1]) % 128, math.abs(wy - seed[2]) % 64
      dx, dy = math.min(dx, 128 - dx), math.min(dy, 64 - dy)
      local d = math.sqrt(dx * dx + dy * dy)
      if d < first then first, second = d, first elseif d < second then second = d end
    end
    local off = second - first
    local strong = smooth(x, y, 35, 16)
    local wide = 0.3 + 1.5 * math.max(0, strong - 0.3)
    if strong > 0.36 then
      if off < wide then veins:drawPixel(x, y, pc.rgba(255, 255, 255, 255))
      elseif off < wide + 1.1 then veins:drawPixel(x, y, pc.rgba(255, 255, 255, 90)) end
    end
  end
end
veins:saveAs(dir .. "seneschal_veins.png")

local seam = canvas(64, 64)
for y = 0, 63 do
  for x = 0, 63 do
    local strand = hash(math.floor(((x + y * 5) % 64) / 8), y, 6)
    seam:drawPixel(x, y, pc.rgba(255, 255, 255, strand > 0.6 and 255 or strand > 0.25 and 170 or 90))
  end
end
seam:saveAs(dir .. "seneschal_seam.png")

-- The mask on a statue's head: 144 by 208, a long face asleep, drawn as relief lit from above

local FW, FH = 144, 208
local face, faceGlow = canvas(FW, FH), canvas(FW, FH)

-- How far the mask reaches to either side of its middle at a height, 0 the top
local function reach(y)
  local t = y / FH
  if t < 0.12 then return 52 + 14 * math.sin(t / 0.12 * math.pi / 2) end
  if t < 0.5 then return 66 + 3 * math.sin((t - 0.12) / 0.38 * math.pi) end
  if t < 0.86 then local k = (t - 0.5) / 0.36 return 66 - 38 * k * k end
  local k = (t - 0.86) / 0.14
  return 28 - 15 * k
end

local function bump(d, wide) d = math.abs(d) / wide return d >= 1 and 0 or (1 - d * d) end
-- The middle of a lid at a place across: low at the nose, drawn up and out to the temple
local function lid(ax) return 92 - 0.0065 * (ax - 34) * (ax - 34) - (ax > 40 and 0.026 * (ax - 40) * (ax - 40) or 0) end

local function height(x, y)
  local mx = x - FW / 2 + 0.5
  local ax = math.abs(mx)
  local h = 18 * math.sqrt(math.max(0, 1 - (ax / 74) ^ 2))
  -- A brow in one ridge, the nose falling from it, the eyes sunk to either side, cheekbones, lips and a cleft chin
  h = h + 7 * bump(y - (70 + 0.004 * ax * ax - (ax > 40 and (ax - 40) * 0.5 or 0)), 11) * (ax < 62 and 1 or 0.4)
  if y > 66 and y < 140 then h = h + (5 + 9 * (y - 66) / 74) * bump(mx, 7 + 7 * (y - 66) / 74) end
  h = h - 6 * bump(ax - 34, 26) * bump(y - 90, 20)
  h = h + 5 * bump(ax - 34, 21) * bump(y - lid(ax) + 7, 10)
  h = h + 5 * bump(ax - 42, 20) * bump(y - 124, 24)
  h = h + 4 * bump(mx, 19) * bump(y - 156, 6) + 3 * bump(mx, 15) * bump(y - 166, 6)
  h = h + 5 * bump(mx, 18) * bump(y - 186, 16)
  return h
end

for y = 0, FH - 1 do
  for x = 0, FW - 1 do
    local mx = x - FW / 2 + 0.5
    local ax = math.abs(mx)
    local edge = reach(y) - ax + 2 * hash(math.floor(y / 5), mx > 0 and 1 or 0, 21)
    -- A piece gone from its temple, and a notch out of the jaw
    local gone = (mx > 40 and y < 46 and (mx - 40) * 1.1 + (46 - y) > 44 + 5 * hash(math.floor(x / 4), math.floor(y / 4), 22)) or (mx < -20 and y > 172 and -mx - 20 + (y - 172) * 0.6 > 14)
    if edge > 0 and not gone then
      local dx, dy = height(x + 1, y) - height(x - 1, y), height(x, y + 1) - height(x, y - 1)
      -- Lit from above and a little to one side, in flat steps
      local light = 4.6 + dy * 1.15 + dx * 0.35 - ax / 74 * 1.1
      if edge < 3 then light = light - 1.4 end
      local v = pick(BONE, x, y, 23, math.floor(light + 0.5))
      -- Script cut down the brow in columns, and one line of it down either cheek
      local script = (y > 14 and y < 56 and ax < 46 and math.floor(mx + 200) % 12 < 6 and math.floor(y / 3) % 5 ~= 0) or (y > 108 and y < 150 and ax > 46 and ax < 52)
      if script and hash(math.floor((mx + 200) / 2), math.floor(y / 2), 24) > 0.52 then v = pick(BONE, x, y, 25, math.max(1, math.floor(light - 1.6))) end
      -- Its lids are shut on a light
      local slit = y - lid(ax)
      if ax > 10 and ax < 62 and slit >= 0 then
        local wide = 4.5 * math.sqrt(math.max(0, 1 - ((ax - 32) / 30) ^ 2)) + 1
        if slit < wide then
          v = hex("#CDB8F4")
          faceGlow:drawPixel(x, y, pc.rgba(PALE[1], PALE[2], PALE[3], 255))
        elseif slit < wide + 2 then v = RAW[3]
          faceGlow:drawPixel(x, y, pc.rgba(0x8A, 0x5C, 0xE0, 90))
        end
      elseif ax > 10 and ax < 62 and slit > -2 then v = INK[3] end
      -- The line between its lips
      if ax < 20 and y >= 160 and y < 162 then v = INK[2] elseif ax < 16 and y == 162 then v = BONE[2] end
      if ax < 7 and ax > 2 and y >= 137 and y < 140 then v = INK[3] end
      -- Cracked from where the piece is gone, down past one eye to the jaw
      local crack = 46 - (y - 40) * 0.12 + 4 * math.sin(y * 0.21) + 3 * hash(math.floor(y / 6), 3, 26)
      if y > 40 and y < 178 and math.abs(mx - crack) < 1 then v = INK[2] elseif y > 40 and y < 178 and math.abs(mx - crack - 1.5) < 0.8 then v = pick(BONE, x, y, 27, 6) end
      face:drawPixel(x, y, v)
    end
  end
end
face:saveAs(dir .. "seneschal_face.png")
faceGlow:saveAs(dir .. "seneschal_face_glow.png")

-- The socket's light, and the wall and band of the light it is knelt to

local socket = canvas(64, 64)
for y = 0, 63 do
  for x = 0, 63 do
    local dx, dy = x - 31.5, y - 31.5
    local far, turn = math.sqrt(dx * dx + dy * dy) / 32, math.atan(dy, dx)
    local ray = hash(math.floor((turn / math.pi + 1) * 24), 1, 31)
    local a = math.max(0, 1 - far) ^ 1.6 * (0.65 + 0.5 * ray * math.min(1, far * 3))
    a = math.floor(a * 6 + hash(x, y, 32) * 0.7) / 6
    if a > 0 then socket:drawPixel(x, y, pc.rgba(255, 255, 255, math.min(255, math.floor(a * 255)))) end
  end
end
socket:saveAs(dir .. "seneschal_socket.png")

local lightSheet = canvas(48, 48)
for x = 0, 47 do
  -- Each ray is as tall as its own hash, the shorter ones brighter, wrapping at the sheet's sides
  local tall = 0.35 + 0.65 * hash(math.floor(x / 2), 2, 41)
  for y = 0, 35 do
    local up = (35 - y) / 36
    if up < tall then
      local a = (1 - up / tall) ^ 1.4 * (0.55 + 0.45 * hash(math.floor(x / 2), 3, 41))
      if up < 0.07 then a = 1 end
      a = math.floor(a * 7 + 0.5) / 7
      lightSheet:drawPixel(x, y, pc.rgba(255, 255, 255, math.floor(a * 255)))
    end
  end
  for y = 36, 47 do
    local off = math.abs(y - 41.5) / 6
    local a = math.floor((1 - off) ^ 1.5 * (0.7 + 0.3 * hash(x, y, 42)) * 6 + 0.5) / 6
    if a > 0 then lightSheet:drawPixel(x, y, pc.rgba(255, 255, 255, math.floor(a * 255))) end
  end
end
lightSheet:saveAs(dir .. "seneschal_light.png")

-- Its own skin

local skin, glow = canvas(), canvas()
local function put(img, x, y, color)
  if x >= 0 and y >= 0 and x < W and y < H then img:drawPixel(x, y, color) end
end
local function shine(x, y, alpha, color)
  color = color or PALE
  put(glow, x, y, pc.rgba(color[1], color[2], color[3], math.max(0, math.min(255, math.floor(alpha)))))
end

-- Calls fill(x, y, z, face, px, py) on every texel of a box at texOffs (u, v) sized (w, h, d), counted from its low corner, y downward
local function box(u, v, w, h, d, fill)
  local list = {
    { u + d, v, w, d, "top" }, { u + d + w, v, w, d, "bottom" },
    { u, v + d, d, h, "right" }, { u + d, v + d, w, h, "front" }, { u + d + w, v + d, d, h, "left" }, { u + d + w + d, v + d, w, h, "back" },
  }
  for _, f in ipairs(list) do
    for ly = 0, f[4] - 1 do
      for lx = 0, f[3] - 1 do
        local name = f[5]
        local x, y, z
        if name == "top" or name == "bottom" then x, y, z = lx, name == "top" and 0 or h - 1, d - 1 - ly
        elseif name == "right" then x, y, z = 0, ly, d - 1 - lx
        elseif name == "left" then x, y, z = w - 1, ly, lx
        elseif name == "front" then x, y, z = lx, ly, 0
        else x, y, z = w - 1 - lx, ly, d - 1 end
        put(skin, f[1] + lx, f[2] + ly, fill(x, y, z, name, f[1] + lx, f[2] + ly))
      end
    end
  end
end

-- A slab of the halls' ashlar, its rim dressed, script cut down it if it is broad, its foot broken and gone to ink
local function slab(u, v, w, h, d, salt, script)
  box(u, v, w, h, d, function(x, y, z, name, px, py)
    local broad = (name == "front" or name == "back") and w or (name == "left" or name == "right") and d or 0
    local across = (name == "front" or name == "back") and x or z
    if name == "top" or name == "bottom" then return shade(ashlar(px, py), name == "top" and 1.5 or 0.7) end
    if broad <= 4 then return pick(STEEL, px, py, salt, y == 0 and 6 or 4) end
    local rim = math.min(across, broad - 1 - across, y)
    if rim == 0 then return pick(STEEL, px, py, salt, y == 0 and 7 or 6) end
    if rim == 1 then return shade(ashlar(px, py), 0.7) end
    local foot = h - 1 - y
    if foot < 5 * hash(math.floor(across / 2), 1, salt) then return pick(INK, px, py, salt, 3) end
    if script and name ~= "back" and y > 7 and foot > 9 then
      local column, middle = math.floor((across - 3) / 5), (across - 3) % 5
      if column >= 0 and across < broad - 3 and middle < 3 and y % 6 < 4 and hash(column * 9 + middle, math.floor(y / 6) * 5 + y % 6, salt + 1) > 0.5 then
        local lit = hash(column, math.floor(y / 6), salt + 2)
        if lit > 0.6 then
          shine(px, py, 70 + 90 * lit, GREEN)
          return hex("#5FA583")
        end
        return pick(STEEL, px, py, salt + 3, 2)
      end
    end
    return shade(ashlar(px + salt, y + salt), 1.25)
  end)
end

local function flesh(salt, base)
  return function(x, y, z, name, px, py)
    if name == "top" or name == "bottom" then return pick(INK, px, py, salt, 2) end
    local along = (name == "front" or name == "back") and x or z
    local strand = hash(along, math.floor((y + along * 3) / 11), salt + 1)
    if strand > 0.92 then return pick(EDGE, px, py, salt + 2, 1) end
    return pick(INK, px, py, salt + 3, base + (strand < 0.3 and -1 or 0))
  end
end

for n = 0, 3 do slab(n * 36, 0, 15, 74, 3, 100 + n * 10, true) end
for side = 0, 1 do slab(144 + side * 42, 0, 3, 74, 18, 150 + side * 10, true) end
box(228, 0, 22, 72, 16, flesh(171, 3))
box(304, 0, 22, 36, 14, function(x, y, z, name, px, py)
  -- A breast of dressed stone, a square socket let into it as in its statues, dark
  if name == "top" or name == "bottom" then return pick(INK, px, py, 181, 2) end
  local mx = (name == "front" or name == "back") and math.abs(x - 10.5) or 11
  if name == "front" and y > 6 and y < 19 and mx < 6 then
    if y == 7 or y == 18 or mx > 5 then return pick(STEEL, px, py, 182, 7) end
    if mx < 3 and y > 9 and y < 16 then shine(px, py, 200, PALE) return RAW[5] end
    return INK[1]
  end
  if y % 12 == 0 then return pick(STEEL, px, py, 183, 2) end
  return shade(ashlar(px, py), 1.15)
end)
for side = 0, 1 do
  slab(304 + side * 74, 52, 17, 5, 20, 200 + side * 10, false)
  slab(304 + side * 56, 78, 4, 24, 18, 220 + side * 10, true)
end
box(456, 60, 7, 16, 7, function(x, y, z, name, px, py) return y % 4 == 0 and pick(EDGE, px, py, 231, 1) or pick(INK, px, py, 232, y % 4 == 1 and 4 or 3) end)
box(448, 0, 14, 20, 14, function(x, y, z, name, px, py)
  if name == "front" then return pick(INK, px, py, 241, 1) end
  if name == "bottom" then return INK[1] end
  if name ~= "top" and y % 7 == 0 then return pick(STEEL, px, py, 242, 5) end
  return shade(ashlar(px, py + 40), 1.1)
end)
-- Its mask is the statue's, an eleventh of the size, its outline cut by the model
box(448, 36, 12, 22, 2, function(x, y, z, name, px, py)
  local half = ({ 4, 5, 5, 6, 6, 6, 6, 6, 6, 6, 6, 6, 5, 5, 5, 4, 4, 4, 3, 3, 2, 2 })[y + 1]
  local mx = math.abs(x - 5.5)
  if name == "back" then return pick(RAW, px, py, 251, 1) end
  if name ~= "front" or mx > half then return pick(BONE, px, py, 252, 3) end
  if y == 9 and mx > 1 and mx < 5.6 or y == 8 and mx > 4 then
    shine(px, py, 255)
    return hex("#CDB8F4")
  end
  if y == 10 and mx > 1 and mx < 5 then shine(px, py, 80, { 0x8A, 0x5C, 0xE0 }) return RAW[3] end
  if y == 16 and mx < 2 then return INK[3] end
  if x == 9 and y > 2 and y < 15 and y ~= 7 then return INK[3] end
  local v = 6
  if y == 7 and mx > 1 then v = 7 elseif y == 8 or y == 11 then v = 5 end
  if mx < 1 and y > 6 and y < 15 then v = 7 elseif mx < 2 and y > 10 and y < 15 then v = 4 end
  if y > 11 and mx > 3 then v = v - 1 end
  if y > 17 or mx > half - 1 then v = v - 1 end
  return pick(BONE, px, py, 253, v)
end)
for n = 0, 2 do
  box(476 + n * 12, 36, 4, 20, 2, function(x, y, z, name, px, py)
    if name == "front" and y > 2 and y < 16 and (x == 1 or x == 2) and hash(x, y, 260 + n) > 0.45 then shine(px, py, 170, GREEN) return hex("#5FA583") end
    return y == 0 and STEEL[8] or pick(STEEL, px, py, 263 + n, (x == 0 or x == 3) and 6 or 4)
  end)
end

box(0, 96, 7, 34, 7, flesh(271, 4))
box(28, 96, 5, 34, 5, function(x, y, z, name, px, py)
  if y > 26 and y < 33 and y % 3 ~= 0 then return pick(STEEL, px, py, 281, y % 3 == 1 and 7 or 5) end
  return flesh(282, 4)(x, y, z, name, px, py)
end)
box(52, 96, 6, 8, 6, function(x, y, z, name, px, py) return pick(INK, px, py, 291, y < 2 and 6 or 5) end)
box(52, 112, 2, 8, 2, function(x, y, z, name, px, py) return y > 5 and pick(BONE, px, py, 292, 3) or pick(INK, px, py, 293, 6) end)
slab(80, 96, 8, 25, 12, 300, true)

-- The cloth of ink behind it, worn to strips
box(0, 144, 22, 78, 0, function(x, y, z, name, px, py)
  if name ~= "back" then return CLEAR end
  local n, across = math.floor(x / 4), x % 4
  local hem = 75 - 22 * hash(n, 1, 311) - math.abs(across - 1.5) * 3
  if y > hem or (across == 3 and y > 28 + 26 * hash(n, 2, 311)) then return CLEAR end
  if y > hem - 2 then return pick(EDGE, px, py, 312, 1) end
  return pick(INK, px, py, 313, across == 0 and 2 or 3 + (across == 1 and 1 or 0))
end)

-- Its staff
box(120, 96, 3, 3, 74, function(x, y, z, name, px, py)
  if name == "front" or name == "back" then return STEEL[6] end
  local band = z % 24
  if band < 3 then return pick(STEEL, px, py, 321, band == 1 and 8 or 6) end
  local off = (name == "top" or name == "bottom") and x or y
  if off == 1 and z % 8 > 2 then return pick(STEEL, px, py, 322, 3) end
  return pick(STEEL, px, py, 323, 4)
end)
box(280, 124, 3, 4, 20, function(x, y, z, name, px, py)
  if (name == "top" or name == "bottom") and x == 1 and z % 5 < 3 then shine(px, py, 150, GREEN) return hex("#5FA583") end
  return pick(STEEL, px, py, 331, (x == 0 or y == 0) and 7 or 5)
end)
box(330, 124, 20, 4, 3, function(x, y, z, name, px, py) return pick(STEEL, px, py, 332, y == 0 and 8 or (x % 6 == 0) and 3 or 5) end)
box(380, 124, 8, 8, 8, function(x, y, z, name, px, py)
  local a, b = (name == "left" or name == "right") and z or x, (name == "top" or name == "bottom") and z or y
  local rim = math.min(a, b, 7 - a, 7 - b)
  if rim == 0 then return pick(STEEL, px, py, 341, 7) end
  shine(px, py, rim == 1 and 150 or 255, rim == 1 and GREEN or PALE)
  return rim == 1 and hex("#5FA583") or hex("#CDB8F4")
end)
box(414, 124, 2, 2, 16, function(x, y, z, name, px, py) return pick(STEEL, px, py, 351, z < 4 and 8 or 6) end)

skin:saveAs(dir .. "high_seneschal.png")
glow:saveAs(dir .. "high_seneschal_glow.png")

-- The egg keeps the Gisant's, its steel ranked onto the statue's stone
local src = load(out .. "/item/gisant_spawn_egg.png")
for px in src:pixels() do
  local v = px()
  if pc.rgbaA(v) > 0 then
    local light = pc.rgbaR(v) + pc.rgbaG(v) + pc.rgbaB(v)
    if light < 330 then px(light > 170 and hex("#5FA583") or light > 110 and STEEL[5] or light > 60 and INK[5] or INK[2]) end
  end
end
src:saveAs(out .. "/item/high_seneschal_spawn_egg.png")
