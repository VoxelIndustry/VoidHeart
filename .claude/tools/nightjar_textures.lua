-- Draws the Nightjar: entity/palatine/nightjar.png, a 256x256 skin of barred ink down, webs and feathers worn ragged at their hind edges, a pale hinged mask
-- and the raw mouth it covers; nightjar_glow.png, the violet down its throat and in its mask's eyes; its spawn egg; and the icon of the lift it steals,
-- gui/sprites/mob_effect/stolen_lift.png.
-- The boxes follow NightjarModel's texOffs; faces are laid out as on a skin: top, bottom, then side, front, side, back.
--
-- Run from the repository root:
--   Aseprite.exe -b --script-param "out=src/main/resources/assets/voidheart/textures" --script .claude/tools/nightjar_textures.lua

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

-- The keepers' ramps, dark to light, as verger_textures.lua has them
local INK   = { hex("#0C0910"), hex("#130E19"), hex("#1A1423"), hex("#221A2E"), hex("#2C223B"), hex("#382B4C") }
local EDGE  = { hex("#43325E"), hex("#554078"), hex("#6A5193") }
local BAR   = { hex("#4A4058"), hex("#5E526C"), hex("#756883") }
local BONE  = { hex("#6E6678"), hex("#918998"), hex("#ACA4B0"), hex("#C4BDC6"), hex("#D8D2D8"), hex("#E8E3E6") }
local RAW   = { hex("#1E1230"), hex("#2B1945"), hex("#3B225E"), hex("#4E2F7A"), hex("#6A44A8") }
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

-- The one face a flat box keeps, on its top; row 0 lies furthest back
local function sheet(u, v, w, d, fill)
  for ly = 0, d - 1 do
    for lx = 0, w - 1 do
      put(skin, u + d + lx, v + ly, fill(lx, ly, w, d, u + d + lx, v + ly))
    end
  end
end

-- Down laid in short overlapping vanes, their tips paler, broken bars across them like a nightjar's back
local function down(salt, across, along, px, py, base)
  local row = math.floor(along / 4)
  local shift = (row % 2) * 2.5
  local vane = (across + shift) % 5
  local tip = along % 4
  local i = base
  if tip >= 3 then i = base + 2 elseif vane < 1 then i = base - 1 end
  if tip >= 2 and hash(math.floor((across + shift) / 5), row, salt) < 0.16 then return pick(BAR, px, py, salt + 1, tip >= 3 and 2 or 1) end
  if (row * 7 + math.floor(across / 6)) % 11 == 0 then i = i + 1 end
  return pick(INK, px, py, salt + 2, i)
end

box(0, 0, 16, 12, 38, function(lx, ly, w, h, kind, px, py)
  if kind == "front" or kind == "back" then return pick(INK, px, py, 11, 2) end
  if kind == "top" then return down(12, lx, ly, px, py, 3) end
  if kind == "bottom" then
    -- A keel of raw ink, light deep in its seam
    local off = math.abs(lx - 7.5)
    if off < 1 then
      if ly > 4 and ly < 33 then shine(px, py, 70 + math.floor(60 * hash(px, py, 13))) end
      return RAW[4]
    end
    return pick(off < 3 and RAW or INK, px, py, 14, off < 3 and 2 or 2)
  end
  return down(15, ly, kind == "side" and lx or 37 - lx, px, py, 3 - (ly > 8 and 1 or 0))
end)

box(110, 0, 10, 8, 10, function(lx, ly, w, h, kind, px, py)
  if kind == "bottom" then return pick(RAW, px, py, 21, 1) end
  return down(22, lx, ly, px, py, 2)
end)

-- The skull: down over it, a raw gullet in front, a ridged palate under it, and the nape behind
box(0, 52, 20, 10, 9, function(lx, ly, w, h, kind, px, py)
  if kind == "front" then
    local x, y = (lx - 9.5) / 8.5, (ly - 5.5) / 4
    local r = math.sqrt(x * x + y * y)
    if r > 1 then return pick(INK, px, py, 31, 2) end
    -- Rings of throat, each darker toward its rim, closing on a light far down
    local ring = r * 4 % 1
    if r < 0.3 then shine(px, py, 255, PALE) return RAW[5] end
    if ring > 0.62 then return pick(INK, px, py, 32, 1) end
    shine(px, py, math.floor(210 - 190 * r))
    return RAW[math.max(1, 5 - math.floor(r * 4))]
  end
  if kind == "bottom" then
    if lx < 2 or lx > 17 then return pick(INK, px, py, 33, 2) end
    if ly % 3 == 0 then return RAW[3] end
    return pick(RAW, px, py, 34, 1)
  end
  return down(35, lx, kind == "top" and ly or ly + 1, px, py, 3)
end)
box(0, 108, 14, 8, 8, function(lx, ly, w, h, kind, px, py)
  if kind == "front" then return INK[1] end
  return down(36, lx, ly, px, py, kind == "bottom" and 2 or 3)
end)

-- Its tufts: barred, worn to threads at the ends
sheet(60, 108, 5, 16, function(lx, ly, w, d, px, py)
  local off = math.abs(lx - 2)
  if ly < off * 2.5 + hash(lx, 2, 37) * 2 then return CLEAR end
  if off == 0 then return BAR[ly < 6 and 3 or 2] end
  if (ly + off) % 5 < 2 then return pick(BAR, px, py, 38, 1) end
  return pick(INK, px, py, 39, 5)
end)

-- The lower jaw, raw inside, its light only at the root, a rim of small worn teeth
local function jaw(front)
  return function(lx, ly, w, h, kind, px, py)
    if kind == "top" then
      -- Row 0 lies at the hinge
      local deep = front and ly + 8 or ly
      if lx < 1 or lx > w - 2 or (front and ly > h - 2) then return pick(BONE, px, py, 41, (lx + ly) % 2 == 0 and 3 or 1) end
      local off = math.abs(lx - (w - 1) / 2)
      if deep < 7 then shine(px, py, math.floor(110 - deep * 14)) end
      if off < 1 then return INK[2] end
      return pick(RAW, px, py, 42, deep < 5 and 3 or off < 3 and 2 or 1)
    end
    if kind == "bottom" then return down(43, lx, ly, px, py, 3) end
    if ly == 0 then return pick(BONE, px, py, 44, 2) end
    return pick(INK, px, py, 45, 4)
  end
end
box(74, 52, 18, 3, 8, jaw(false))
box(74, 66, 12, 2, 7, jaw(true))

-- The mask, in three pieces narrowing to a short hooked chin: a broad pale face asleep, light under the two long lids of its shut eyes. Its texels are
-- counted over the whole of it, from its brow's left corner
local LID = { [0] = 7, 7, 6, 5 }
local function lid(x)
  local dx = x < 9 and x - 4 or x - 13
  return LID[math.abs(dx)] or 0, math.abs(dx)
end
local function mask(x, y, px, py)
  local under, side = lid(x)
  if side <= 3 then
    -- Each step of the arc laps the next, so the light runs unbroken
    if y == under or (side >= 2 and y == under - (side == 3 and 1 or 0)) then
      shine(px, py, 255, PALE)
      return hex("#B79CF0")
    end
    if y == under + 1 then return BONE[2] end
    -- The lid itself, a shade darker than the brow, creased
    if y < under and y > 1.5 then return pick(BONE, px, py, 52, y < 3 and 2 or 4) end
  end
  -- A crack down from the brow, and stains run from the lids' outer corners
  if (x == 9 and y < 4) or (x == 8 and y >= 3 and y < 7) then return y % 3 == 0 and BONE[2] or CRACK end
  if (x == 2 or x == 15) and y > 6 and hash(x, y, 53) < 0.7 then return EDGE[2] end
  if y > 9 and (x == 8 or x == 9) then return BONE[x == 8 and 6 or 3] end
  local i = y == 0 and 6 or y > 9 and 3 or 5
  if x == 0 or x == 17 then i = 3 end
  return pick(BONE, px, py, 54, i)
end
for _, piece in ipairs({ { 142, 52, 18, 6, 2, 0, 0 }, { 142, 62, 16, 5, 2, 1, 6 }, { 142, 72, 8, 4, 2, 5, 11 } }) do
  box(piece[1], piece[2], piece[3], piece[4], piece[5], function(lx, ly, w, h, kind, px, py)
    if kind == "front" then return mask(lx + piece[6], ly + piece[7], px, py) end
    if kind == "back" then return pick(RAW, px, py, 51, 1) end
    return pick(BONE, px, py, 55, 2)
  end)
end

-- The bones of its wings, worn pale at the joints
box(110, 20, 36, 3, 3, function(lx, ly, w, h, kind, px, py)
  if kind == "side" or kind == "far" then return pick(BONE, px, py, 61, 2) end
  local t = kind == "back" and w - 1 - lx or lx
  if t > 32 then return pick(BONE, px, py, 62, 2) end
  return pick(INK, px, py, 63, (t + ly) % 6 == 0 and 3 or 5)
end)
box(110, 28, 28, 2, 2, function(lx, ly, w, h, kind, px, py)
  if kind == "side" or kind == "far" then return pick(BONE, px, py, 64, 2) end
  local t = kind == "back" and w - 1 - lx or lx
  if t < 2 or t > 25 then return pick(BONE, px, py, 65, 2) end
  return pick(INK, px, py, 66, (t + ly) % 6 == 0 and 3 or 5)
end)

-- The webs: coverts in rows behind the bone, then long vanes parting toward a ragged hem
local function web(salt, vane, phase)
  return function(lx, ly, w, d, px, py)
    local back = d - 1 - ly
    local n = math.floor((lx + phase) / vane)
    local across = (lx + phase) % vane
    local tip = d - 2 - 3.5 * hash(n, 3, salt) - math.abs(across - (vane - 1) / 2) * 1.1
    if back > tip then return CLEAR end
    -- Two vanes torn out a way
    if hash(n, 5, salt) < 0.14 and back > tip - 6 and across > 1 then return CLEAR end
    if back < 9 then return down(salt + 1, lx, back, px, py, 3) end
    if across == 0 then return INK[1] end
    if back > tip - 1 then return pick(EDGE, px, py, salt + 2, 2) end
    if across == math.floor(vane / 2) then return pick(INK, px, py, salt + 3, 6) end
    if (back + n * 2) % 7 < 2 and hash(n, back, salt + 4) < 0.8 then return pick(BAR, px, py, salt + 5, 1) end
    return pick(INK, px, py, salt + 6, 4)
  end
end
sheet(0, 80, 36, 26, web(71, 6, 0))
sheet(64, 80, 28, 26, web(81, 6, 3))

-- The feathers at a wing's end: a pale shaft, barred vanes, a tip worn to a point
local function feather(salt)
  return function(lx, ly, w, d, px, py)
    local off = math.abs(ly - 3)
    local left = w - 1 - lx
    if left < off * 2.4 + hash(ly, 1, salt) * 1.5 then return CLEAR end
    if off == 3 and hash(math.floor(lx / 2), ly, salt) < 0.22 then return CLEAR end
    if ly == 3 then return left < 7 and EDGE[3] or BAR[lx % 5 == 0 and 1 or 2] end
    if left < off * 2.4 + 3 then return pick(EDGE, px, py, salt + 1, 2) end
    if (lx + off) % 8 < 2 then return pick(BAR, px, py, salt + 2, 1) end
    return pick(INK, px, py, salt + 3, ly > 3 and 5 or 4)
  end
end
for n, long in ipairs({ 34, 34, 31, 27, 22 }) do sheet(120, 80 + (n - 1) * 8, long, 7, feather(90 + n * 5)) end

-- The tail's, laid the other way
sheet(170, 80, 8, 30, function(lx, ly, w, d, px, py)
  local off = math.abs(lx - 3.5)
  if ly < off * 1.4 + hash(lx, 1, 131) * 1.5 then return CLEAR end
  if off < 1 then return BAR[lx == 3 and 2 or 1] end
  if ly < off * 1.4 + 3 then return pick(EDGE, px, py, 132, 2) end
  if (ly + math.floor(off)) % 7 < 2 then return pick(BAR, px, py, 133, 1) end
  return pick(INK, px, py, 134, 4)
end)

-- Its legs, scaled, and claws of bone
box(190, 0, 3, 3, 21, function(lx, ly, w, h, kind, px, py)
  local t = (kind == "top" or kind == "bottom") and ly or lx
  if kind == "front" or kind == "back" then return pick(INK, px, py, 141, 3) end
  if t % 3 == 0 then return INK[2] end
  return pick(INK, px, py, 142, 6)
end)
box(152, 0, 2, 2, 6, function(lx, ly, w, h, kind, px, py) return pick(BONE, px, py, 143, 3) end)
box(170, 0, 1, 1, 9, function(lx, ly, w, h, kind, px, py) return pick(EDGE, px, py, 144, 1) end)

app.fs.makeAllDirectories(out .. "/entity/palatine")
skin:saveAs(out .. "/entity/palatine/nightjar.png")
glow:saveAs(out .. "/entity/palatine/nightjar_glow.png")

-- The egg keeps the Wraith Scarab's shape, its shades ranked onto the down's ink and bars and its spots turned to the mask's bone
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
local ramp = { INK[1], INK[3], INK[5], BAR[1], BAR[3], BONE[3], BONE[5] }
local rank = {}
for i, v in ipairs(shades) do rank[v] = ramp[1 + math.floor((i - 1) * (#ramp - 1) / math.max(1, #shades - 1) + 0.5)] end
for px in src:pixels() do
  local v = px()
  if pc.rgbaA(v) > 0 then px(rank[v]) end
end
src:saveAs(out .. "/item/nightjar_spawn_egg.png")

-- The icon, in the style of the other mob effects: a feather falling, its vane snapped, ink running off its tip
local OUTLINE = hex("#1B1017")
local icon = canvas(18, 18)
local rows = {
  "..................",
  "..................",
  "...........555....",
  ".........44535....",
  "........443344....",
  ".......4433443....",
  "......44334433....",
  ".....443.4433.....",
  ".....33.44332.....",
  "....33.443322.....",
  "....2.4433.2......",
  ".....443322.......",
  "....43322.........",
  "....32............",
  "...1....v.........",
  "...1....V.........",
  "..................",
  "..................",
}
local shade = { ["1"] = BAR[1], ["2"] = EDGE[1], ["3"] = EDGE[3], ["4"] = hex("#8E76BE"), ["5"] = BONE[5], ["v"] = hex("#8A5CE0"), ["V"] = hex("#5B22A8") }
for y, row in ipairs(rows) do
  for x = 1, 18 do
    local c = shade[row:sub(x, x)]
    if c then icon:drawPixel(x - 1, y - 1, c) end
  end
end
local plain = icon:clone()
for y = 0, 17 do
  for x = 0, 17 do
    if pc.rgbaA(plain:getPixel(x, y)) == 0 then
      for _, d in ipairs({ { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) do
        local nx, ny = x + d[1], y + d[2]
        if nx >= 0 and ny >= 0 and nx < 18 and ny < 18 and pc.rgbaA(plain:getPixel(nx, ny)) > 0 then icon:drawPixel(x, y, OUTLINE) end
      end
    end
  end
end
icon:saveAs(out .. "/gui/sprites/mob_effect/stolen_lift.png")
