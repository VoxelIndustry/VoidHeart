-- Draws the Verger: entity/palatine/verger.png, a 256x256 skin of plates of dried ink over a raw core, small worn hands, a hood and a long mask with two
-- slits for eyes; verger_glow.png, the violet in the core its plates cover and in the eyes its fingers do; and its spawn egg.
-- The boxes follow VergerModel's texOffs; faces are laid out as on a skin: top, bottom, then side, front, side, back.
--
-- Run from the repository root:
--   Aseprite.exe -b --script-param "out=src/main/resources/assets/voidheart/textures" --script .claude/tools/verger_textures.lua

local out = app.params["out"] or "src/main/resources/assets/voidheart/textures"
local pc = app.pixelColor
local W, H = 256, 256

local function hex(s)
  return pc.rgba(tonumber(s:sub(2, 3), 16), tonumber(s:sub(4, 5), 16), tonumber(s:sub(6, 7), 16), 255)
end

local function hash(x, y, salt)
  local h = (x * 374761393 + y * 668265263 + (salt or 0) * 2147483647) % 4294967296
  h = ((h ~ (h >> 13)) * 1274126177) % 4294967296
  return (h ~ (h >> 16)) % 1000 / 1000
end

-- The keepers' ramps, dark to light, as pallbearer_textures.lua has them, and the raw ink under the plates
local INK   = { hex("#0C0910"), hex("#130E19"), hex("#1A1423"), hex("#221A2E"), hex("#2C223B"), hex("#382B4C") }
local EDGE  = { hex("#43325E"), hex("#554078"), hex("#6A5193") }
local CLOTH = { hex("#0F0C13"), hex("#16121C"), hex("#1D1825"), hex("#262030"), hex("#30283C") }
local HEM   = { hex("#4A4058"), hex("#5E526C"), hex("#756883") }
local BONE  = { hex("#6E6678"), hex("#918998"), hex("#ACA4B0"), hex("#C4BDC6"), hex("#D8D2D8"), hex("#E8E3E6") }
local RAW   = { hex("#1E1230"), hex("#2B1945"), hex("#3B225E"), hex("#4E2F7A") }
local CRACK = hex("#1A1222")
local GLOW  = { 0x8A, 0x5C, 0xE0 }
local PALE  = { 0xD6, 0xC2, 0xFF }

local function canvas()
  local img = Image(W, H, ColorMode.RGB)
  img:clear(pc.rgba(0, 0, 0, 0))
  return img
end
local skin, glow = canvas(), canvas()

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
  put(glow, x, y, pc.rgba(color[1], color[2], color[3], alpha))
end

-- Calls fill(lx, ly, w, h, kind, px, py) on every texel of a box at texOffs (u, v) sized (w, h, d); "side" is the one to its left, "far" to its right
local function box(u, v, w, h, d, fill)
  local list = {
    { u + d, v, w, d, "top" }, { u + d + w, v, w, d, "bottom" },
    { u, v + d, d, h, "side" }, { u + d, v + d, w, h, "front" }, { u + d + w, v + d, d, h, "far" }, { u + d + w + d, v + d, w, h, "back" },
  }
  for _, f in ipairs(list) do
    for ly = 0, f[4] - 1 do
      for lx = 0, f[3] - 1 do
        put(skin, f[1] + lx, f[2] + ly, fill(lx, ly, f[3], f[4], f[5], f[1] + lx, f[2] + ly))
      end
    end
  end
end

-- The core under the plates: raw ink wound in strands along it, light running in the gaps between them
box(0, 0, 20, 16, 26, function(lx, ly, w, h, kind, px, py)
  if kind == "front" or kind == "back" then return pick(INK, px, py, 11, 2) end
  if kind == "bottom" then return pick(INK, px, py, 12, 3) end
  -- Strands run the length of the body: across the top they part along x, down the sides along y
  local across, along = lx, ly
  if kind ~= "top" then across, along = ly, lx end
  local wander = math.sin(along * 0.45 + across * 0.15) * 1.3 + math.sin(along * 0.19) * 1.1
  local strand = (across + wander) % 5
  if kind ~= "top" and ly > 10 then return pick(INK, px, py, 13, 3) end
  if strand < 1.1 then
    local strength = 0.55 + 0.45 * math.sin(along * 0.5 + across)
    shine(px, py, math.floor(110 + 120 * strength * (kind == "top" and 1 or 0.7)))
    return RAW[4]
  end
  return pick(RAW, px, py, 14, strand < 2.2 and 3 or strand < 3.6 and 2 or 1)
end)

-- A plate: dried ink in growth rings from its hinge, a worn pale lip along its hind edge and a few old scratches
local function plate(salt, hingeRight)
  return function(lx, ly, w, h, kind, px, py)
    if kind == "bottom" then return pick(RAW, px, py, salt, 1) end
    local along = kind == "top" and ly or (kind == "front" or kind == "back") and 13 or lx
    local fromHinge = kind == "top" and (hingeRight and w - 1 - lx or lx) or 14 + ly
    if kind == "top" then
      -- The front of a plate slides under the one ahead of it, its hind lip shows
      if ly == h - 1 then return EDGE[hash(px, py, salt + 1) < 0.4 and 3 or 2] end
      if ly == h - 2 then return pick(INK, px, py, salt + 2, 6) end
      if ly < 3 then return INK[1] end
    elseif kind ~= "front" and kind ~= "back" then
      if ly == h - 1 then return EDGE[hash(px, py, salt + 3) < 0.4 and 2 or 1] end
    end
    local ring = (fromHinge + math.sin(along * 0.24) * 2.2) % 5
    local i = ring < 1 and 2 or ring < 2 and 5 or 4
    if hash(math.floor((lx + ly) / 7), math.floor((lx - ly) / 2), salt + 4) < 0.02 then i = 6 end
    return pick(INK, px, py, salt + 5, i)
  end
end
box(92, 0, 15, 4, 27, plate(21, true))
box(178, 0, 4, 11, 26, plate(22, true))

-- The blades along its back, ink worn to bone at the tips
local function blade(tall)
  return function(lx, ly, w, h, kind, px, py)
    if kind == "top" then return pick(BONE, px, py, 31, 2) end
    if ly < tall * 0.2 then return pick(BONE, px, py, 32, 2) end
    if ly < tall * 0.32 then return BONE[1] end
    return pick(INK, px, py, 33, ly < tall * 0.6 and 5 or 3)
  end
end
box(92, 31, 2, 11, 5, blade(11))
box(108, 31, 2, 16, 6, blade(16))

-- Its arms, thin and wound, and hands worn pale by the stone
box(128, 40, 2, 13, 2, function(lx, ly, w, h, kind, px, py)
  if (ly * 2 + lx) % 7 == 0 then return INK[1] end
  return pick(INK, px, py, 41, ly > 9 and 6 or 5)
end)
box(138, 40, 4, 1, 5, function(lx, ly, w, h, kind, px, py)
  if kind == "top" or kind == "bottom" then
    if ly < 3 and lx % 2 == 1 then return INK[2] end
    return pick(BONE, px, py, 42, ly < 3 and 3 or 2)
  end
  return pick(BONE, px, py, 43, 1)
end)

-- The hood
box(0, 60, 26, 26, 20, function(lx, ly, w, h, kind, px, py)
  local fold = math.sin((lx + math.sin(ly * 0.22) * 1.2) * 0.9)
  local i = fold > 0.55 and 4 or fold < -0.5 and 2 or 3
  if kind == "front" then
    if lx > 1 and lx < w - 2 and ly > 1 then return pick(INK, px, py, 51, 1) end
    return HEM[hash(px, py, 52) < 0.5 and 1 or 2]
  end
  return pick(CLOTH, px, py, 53, i)
end)

-- The mask, narrower toward the chin: a shut face with two long slits aslant, and a seam down it from the brow
local MU, MV, MW, MH = 92, 60, 18, 30
local function halfAt(ly)
  if ly < 3 then return 5 + ly end
  if ly < 14 then return 9 end
  return 9 - (ly - 14) * 0.42
end
local function slit(off, ly)
  -- Rising outward, two texels tall at the middle
  local side = math.abs(off)
  if side < 1.5 or side > 6.5 then return false end
  local middle = 12 - (side - 1.5) * 0.7
  return math.abs(ly - middle) < 0.95
end
box(MU, MV, MW, MH, 3, function(lx, ly, w, h, kind, px, py)
  if kind ~= "front" then return pick(INK, px, py, 61, 2) end
  local off = lx - (w - 1) / 2
  local side, half = math.abs(off), halfAt(ly)
  if side > half then return pick(INK, px, py, 62, 1) end
  if slit(off, ly) then
    shine(px, py, 255, PALE)
    return hex("#B79CF0")
  end
  if slit(off, ly - 1) or slit(off, ly + 1) then return BONE[1] end
  local i = 5
  if side > half - 1 then i = off < 0 and 3 or 2 elseif side > half - 2.5 then i = 4 end
  if side < 1 and ly > 2 and ly < 9 then return ly % 3 == 0 and BONE[2] or CRACK end
  if ly > 13 and ly < 20 and side < 1 then i = off < 0 and 6 or 4 end
  if ly > 15 and side > half - 3.5 then i = i - 1 end
  -- A mouth sewn shut
  if ly == 23 and side < 3.6 then return CRACK end
  if (ly == 22 or ly == 24) and side < 3.6 and lx % 2 == 0 then return BONE[1] end
  return pick(BONE, px, py, 63, i)
end)

-- Its fingers: long, jointed, pale at the tips. The hand they are drawn for is the left, whose tips are on the right
box(140, 60, 15, 2, 2, function(lx, ly, w, h, kind, px, py)
  local t = (kind == "front" or kind == "top" or kind == "bottom") and lx / (w - 1) or kind == "back" and 1 - lx / (w - 1) or kind == "far" and 1 or 0
  local joint = math.floor(t * 14 + 0.5)
  if joint == 5 or joint == 10 then return INK[4] end
  if t > 0.75 then return pick(BONE, px, py, 71, 4) end
  return pick(BONE, px, py, 72, t > 0.35 and 2 or 1)
end)

-- The spines behind the hood
box(180, 60, 2, 20, 2, function(lx, ly, w, h, kind, px, py)
  if kind == "top" or ly < 5 then return pick(BONE, px, py, 73, 3) end
  return pick(INK, px, py, 74, ly < 9 and 6 or 4)
end)

app.fs.makeAllDirectories(out .. "/entity/palatine")
skin:saveAs(out .. "/entity/palatine/verger.png")
glow:saveAs(out .. "/entity/palatine/verger_glow.png")

-- The egg keeps the Wraith Scarab's shape, its shades ranked onto the plates' ink and its spots turned to the core's light
local sprite = app.open(out .. "/item/wraith_scarab_spawn_egg.png")
local src = Image(sprite.width, sprite.height, ColorMode.RGB)
src:drawSprite(sprite, 1)
sprite:close()
local shades, seen = {}, {}
local function light(v) return pc.rgbaR(v) + pc.rgbaG(v) + pc.rgbaB(v) end
for px in src:pixels() do
  local v = px()
  if pc.rgbaA(v) > 0 and not seen[v] then seen[v] = true shades[#shades + 1] = v end
end
table.sort(shades, function(a, b) return light(a) < light(b) end)
local ramp = { INK[1], INK[3], INK[5], EDGE[1], EDGE[3], hex("#8A5CE0"), BONE[4] }
local rank = {}
for i, v in ipairs(shades) do rank[v] = ramp[1 + math.floor((i - 1) * (#ramp - 1) / math.max(1, #shades - 1) + 0.5)] end
for px in src:pixels() do
  local v = px()
  if pc.rgbaA(v) > 0 then px(rank[v]) end
end
src:saveAs(out .. "/item/verger_spawn_egg.png")
