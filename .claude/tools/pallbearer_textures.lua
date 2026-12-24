-- Draws the Pallbearer: entity/palatine/pallbearer.png, a 256x256 skin of dried ink over a gaunt frame, a threadbare pall with a worn hem and a pale
-- mask with no eyes; pallbearer_glow.png, the violet deep in the mask's crack and the seams between its plates; its spawn egg;
-- and keeper_fade.png, the order every keeper's ink runs out of its shape in.
-- The boxes follow PallbearerModel's texOffs; faces are laid out as on a skin: top, bottom, then side, front, side, back.
--
-- Run from the repository root:
--   Aseprite.exe -b --script-param "out=src/main/resources/assets/voidheart/textures" --script .claude/tools/pallbearer_textures.lua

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

-- Ramps, dark to light: ink, the violet an edge of it takes, the pall's cloth and the mask's bone
local INK   = { hex("#0C0910"), hex("#130E19"), hex("#1A1423"), hex("#221A2E"), hex("#2C223B"), hex("#382B4C") }
local EDGE  = { hex("#43325E"), hex("#554078"), hex("#6A5193") }
local CLOTH = { hex("#0F0C13"), hex("#16121C"), hex("#1D1825"), hex("#262030"), hex("#30283C") }
local HEM   = { hex("#4A4058"), hex("#5E526C"), hex("#756883") }
local BONE  = { hex("#6E6678"), hex("#918998"), hex("#ACA4B0"), hex("#C4BDC6"), hex("#D8D2D8"), hex("#E8E3E6") }
local CRACK = hex("#1A1222")
local GLOW  = { 0x8A, 0x5C, 0xE0 }

local function canvas(w, h)
  local img = Image(w, h, ColorMode.RGB)
  img:clear(pc.rgba(0, 0, 0, 0))
  return img
end

local skin, glow = canvas(W, H), canvas(W, H)

local function pick(ramp, x, y, salt, base)
  local n = hash(x, y, salt)
  local i = base
  if n < 0.2 then i = i - 1 elseif n > 0.8 then i = i + 1 end
  return ramp[math.max(1, math.min(#ramp, i))]
end

local function put(img, x, y, color)
  if x >= 0 and y >= 0 and x < W and y < H then img:drawPixel(x, y, color) end
end

local function shine(x, y, alpha)
  put(glow, x, y, pc.rgba(GLOW[1], GLOW[2], GLOW[3], alpha))
end

-- Calls fill(lx, ly, w, h, kind, px, py) on every texel of a box at texOffs (u, v) sized (w, h, d)
local function box(u, v, w, h, d, fill)
  local list = {
    { u + d, v, w, d, "top" }, { u + d + w, v, w, d, "bottom" },
    { u, v + d, d, h, "side" }, { u + d, v + d, w, h, "front" }, { u + d + w, v + d, d, h, "side" }, { u + d + w + d, v + d, w, h, "back" },
  }
  for _, f in ipairs(list) do
    for ly = 0, f[4] - 1 do
      for lx = 0, f[3] - 1 do
        put(skin, f[1] + lx, f[2] + ly, fill(lx, ly, f[3], f[4], f[5], f[1] + lx, f[2] + ly))
      end
    end
  end
end

-- Dried ink: streaked down the uprights, lit along the top edge with violet and dark at the foot, plates parted by seams every so many texels
local function ink(salt, base, seam)
  return function(lx, ly, w, h, kind, px, py)
    local i = base
    if kind ~= "top" and kind ~= "bottom" then
      -- Runs of ink, each column a shade of its own that wanders a little on the way down
      local run = hash(px, 0, salt + 7)
      if run < 0.25 then i = i - 1 elseif run > 0.86 then i = i + 1 end
      if ly == 0 then return EDGE[hash(px, py, salt + 1) < 0.35 and 2 or 1] end
      if ly == h - 1 then return INK[1] end
      if ly > h * 0.75 then i = i - 1 end
      if (lx == 0 or lx == w - 1) and hash(px, py, salt + 2) < 0.55 then return EDGE[1] end
    elseif kind == "bottom" then
      i = i - 1
    end
    if seam and kind ~= "front" and kind ~= "back" then
      local at = (lx + math.floor(hash(ly, 3, salt) * 2)) % seam
      if at == 0 then return INK[1] end
      if at == 1 then return INK[math.min(#INK, base + 2)] end
    end
    return pick(INK, px, py, salt, i)
  end
end

-- The body, plated, and its legs, long bones wound in dried ink
box(0, 0, 36, 22, 28, ink(11, 3, 9))
box(128, 0, 20, 18, 36, ink(12, 3, 9))
box(0, 50, 30, 20, 24, ink(13, 3, 8))
box(108, 54, 10, 10, 28, ink(14, 3, 7))
local function bone(salt)
  local under = ink(salt, 3)
  return function(lx, ly, w, h, kind, px, py)
    if kind ~= "top" and kind ~= "bottom" then
      -- Wrappings wound slantwise, every fifth row a dark one
      local wind = (ly * 2 + lx) % 11
      if wind == 0 then return INK[1] end
      if wind == 1 and hash(px, py, salt + 9) < 0.7 then return INK[5] end
    end
    return under(lx, ly, w, h, kind, px, py)
  end
end
box(224, 84, 8, 64, 8, bone(21))
box(196, 92, 7, 60, 7, bone(22))
box(176, 92, 5, 62, 5, bone(23))
box(100, 92, 11, 11, 11, ink(24, 4))
box(144, 92, 8, 6, 8, ink(25, 3))
-- Talons, ink at the root worn to bone at the point: along a side face the root is at one end, on the top it is at the other
box(100, 114, 3, 3, 18, function(lx, ly, w, h, kind, px, py)
  local t = 0.4
  if kind == "side" then t = px < 118 and 1 - lx / (w - 1) or lx / (w - 1) end
  if kind == "top" or kind == "bottom" then t = ly / (h - 1) end
  if kind == "front" then t = 0 elseif kind == "back" then t = 1 end
  local n = t + (hash(px, py, 31) - 0.5) * 0.3
  if n < 0.45 then return pick(INK, px, py, 32, 4) end
  if n < 0.65 then return BONE[1] end
  return pick(BONE, px, py, 33, 3)
end)
box(144, 106, 2, 12, 4, function(lx, ly, w, h, kind, px, py)
  if kind == "top" or ly < 3 then return pick(BONE, px, py, 34, 2) end
  return pick(INK, px, py, 35, 4)
end)
box(156, 106, 2, 20, 3, function(lx, ly, w, h, kind, px, py)
  if ly > h - 4 then return pick(BONE, px, py, 36, 1) end
  return pick(INK, px, py, 37, 4)
end)

-- The hood: folds falling from its crown
box(0, 94, 26, 28, 24, function(lx, ly, w, h, kind, px, py)
  local fold = math.sin((lx + math.sin(ly * 0.22) * 1.2) * 0.9)
  local i = fold > 0.55 and 4 or fold < -0.5 and 2 or 3
  if kind == "front" then
    -- The dark the mask is set in
    if lx > 1 and lx < w - 2 and ly > 2 then return pick(INK, px, py, 41, 1) end
    return HEM[hash(px, py, 42) < 0.5 and 1 or 2]
  end
  if kind == "side" and ly == h - 1 then return CLOTH[1] end
  return pick(CLOTH, px, py, 43, i)
end)

-- The mask: a long pale oval in the dark of the hood, blind. Where eyes would be the bone is only hollowed, and worn grooves run down from there
local MU, MV, MW, MH = 184, 54, 18, 26
local HALF = { 4, 6, 7, 8, 8, 9, 9, 9, 9, 9, 9, 9, 9, 8, 8, 8, 7, 7, 7, 6, 6, 5, 5, 4, 3, 2 }
box(MU, MV, MW, MH, 3, function(lx, ly, w, h, kind, px, py)
  if kind ~= "front" then return pick(INK, px, py, 51, 2) end
  local off = lx - (w - 1) / 2
  local side, half = math.abs(off), HALF[ly + 1]
  if side > half then return pick(INK, px, py, 52, 1) end
  local i = 5
  if side > half - 1 then i = off < 0 and 3 or 2 elseif side > half - 2.5 then i = 4 end
  if ly <= 5 and side < 4 then i = 6 end
  -- A hollow each side of a thin straight nose, deepest under the brow
  if ly >= 9 and ly <= 14 and side >= 2 and side <= 6.5 then
    i = (ly == 9 or ly == 14 or side > 6) and 3 or (ly <= 11 and 1 or 2)
  end
  if ly >= 8 and ly <= 16 and side < 1 then i = off < 0 and 6 or 4 end
  -- The cheeks drawn in and the chin in shadow
  if ly > 15 and ly < 21 and side > 3.5 then i = i - 1 end
  if ly > 22 then i = i - 1 end
  return pick(BONE, px, py, 53, i)
end)
do
  local fx, fy = MU + 3, MV + 3
  -- The floor of each hollow gone to the dark behind it, and the grooves worn down from them
  for _, side in ipairs({ 1, -1 }) do
    for n = 3, 5 do
      put(skin, fx + math.floor(8.5 + side * n), fy + 10, CRACK)
    end
    local groove = math.floor(8.5 + side * 4)
    for y = 14, 21 do put(skin, fx + groove, fy + y, y < 19 and BONE[1] or BONE[2]) end
  end
  -- A narrow shut mouth
  for x = 7, 10 do put(skin, fx + x, fy + 20, CRACK) end
  -- The crack from the crown past a hollow to the jaw, light deep in it
  local x = 12
  for y = 1, 18 do
    put(skin, fx + x, fy + y, CRACK)
    shine(fx + x, fy + y, 90 + math.floor(hash(x, y, 54) * 120))
    if y == 4 or y == 7 or y == 13 or y == 16 then x = x + 1 elseif y == 5 or y == 11 then x = x - 1 end
  end
end

-- One hanging of cloth: threads down it, folds, a worn hem band over the last whole rows, and a ragged edge eaten up from below
local function cloth(x0, y0, w, h, salt, rag, hemmed)
  for lx = 0, w - 1 do
    local slow = math.sin(lx * 0.33 + salt) * 0.5 + math.sin(lx * 0.81 + salt * 2) * 0.5
    local torn = math.floor(rag * (0.35 + 0.35 * slow + 0.45 * hash(lx, 0, salt)))
    local last = h - 1 - math.max(0, torn)
    for ly = 0, last do
      local fold = math.sin(lx * 0.55 + math.sin(ly * 0.09 + salt) * 1.6)
      local i = fold > 0.5 and 4 or fold < -0.45 and 2 or 3
      local color = pick(CLOTH, x0 + lx, y0 + ly, salt, i)
      local hem = ly - (h - rag - 7)
      if hemmed and (hem == 0 or hem == 4) then color = HEM[hash(lx, ly, salt + 3) < 0.6 and 1 or 2] end
      if hemmed and hem == 2 and lx % 4 < 2 then color = HEM[hash(lx, ly, salt + 4) < 0.4 and 1 or 3] end
      if ly == last then color = CLOTH[1] end
      -- Moth holes toward the hem
      if ly > h * 0.55 and hash(math.floor(lx / 2), math.floor(ly / 3), salt + 5) < 0.05 then
        color = pc.rgba(0, 0, 0, 0)
      end
      put(skin, x0 + lx, y0 + ly, color)
    end
  end
end
for i = 0, 2 do cloth(i * 40, 160, 40, 52, 61 + i, 14, true) end
cloth(120, 160, 30, 40, 71, 0, false)
cloth(150, 160, 36, 60, 72, 20, true)
cloth(186, 160, 20, 34, 73, 12, false)
cloth(206, 160, 24, 40, 74, 14, false)

app.fs.makeAllDirectories(out .. "/entity/palatine")
skin:saveAs(out .. "/entity/palatine/pallbearer.png")
glow:saveAs(out .. "/entity/palatine/pallbearer_glow.png")

-- What every keeper's ink runs out of its shape by: how whole it must still be for a texel to show, in soft blots with finer grain over them
local FADE = 128
local function noise(x, y, cell, salt)
  local wrap = FADE / cell
  local gx, gy = math.floor(x / cell), math.floor(y / cell)
  local tx, ty = x / cell - gx, y / cell - gy
  tx, ty = tx * tx * (3 - 2 * tx), ty * ty * (3 - 2 * ty)
  local function at(i, j) return hash((gx + i) % wrap, (gy + j) % wrap, salt) end
  local top = at(0, 0) + (at(1, 0) - at(0, 0)) * tx
  local low = at(0, 1) + (at(1, 1) - at(0, 1)) * tx
  return top + (low - top) * ty
end
local fade = canvas(FADE, FADE)
for y = 0, FADE - 1 do
  for x = 0, FADE - 1 do
    local n = noise(x, y, 8, 81) * 0.55 + noise(x, y, 2, 82) * 0.25 + hash(x, y, 83) * 0.2
    n = math.max(0, math.min(1, (n - 0.2) / 0.6))
    fade:drawPixel(x, y, pc.rgba(255, 255, 255, math.floor(4 + n * 250)))
  end
end
fade:saveAs(out .. "/entity/palatine/keeper_fade.png")

-- The egg keeps the Wraith Beast's shape, its shades ranked onto the ink and its spots turned to the mask's bone
local sprite = app.open(out .. "/item/wraith_beast_spawn_egg.png")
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
local ramp = { INK[1], INK[2], INK[4], INK[6], EDGE[1], BONE[2], BONE[4] }
local rank = {}
for i, v in ipairs(shades) do rank[v] = ramp[1 + math.floor((i - 1) * (#ramp - 1) / math.max(1, #shades - 1) + 0.5)] end
for px in src:pixels() do
  local v = px()
  if pc.rgbaA(v) > 0 then px(rank[v]) end
end
src:saveAs(out .. "/item/pallbearer_spawn_egg.png")
