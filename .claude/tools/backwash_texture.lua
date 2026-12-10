-- Draws the Backwash, a long pale arm of the surf: drowned skin, grey with a cold green under it, blue-grey veins running down it, wet streaks, dark
-- nails on its fingers and thumb, creases across the palm and knuckles, and the upper arm fading down into the tide's starry dark where it stands in the
-- sheet; and its spawn egg.
-- Run with Aseprite: --script-param "out=src/main/resources/assets/voidheart/textures" --script this file.
-- Writes entity/shores/backwash.png and item/backwash_spawn_egg.png. Each box of BackwashModel is painted where its texOffs unwraps it: top and bottom side
-- by side, then right, front, left and back in a row. The model's boxes stand upright, so each face's top row is the end nearest the fingers.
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
local function hex(s) return { tonumber(s:sub(1, 2), 16), tonumber(s:sub(3, 4), 16), tonumber(s:sub(5, 6), 16) } end

local SKIN = hex("C4C8BC")
local SKIN_DARK = hex("98A098")
local VEIN = hex("6E7E92")
local CREASE = hex("848A84")
local SHEEN = hex("E2E8E2")
local NAIL = hex("2A2430")
local NAIL_EDGE = hex("4A4054")
local DARK = hex("140F1C")
local STAR = hex("A898D0")

local function blank(w, h)
  local img = Image(w, h, ColorMode.RGB)
  for y = 0, h - 1 do for x = 0, w - 1 do img:drawPixel(x, y, pc.rgba(0, 0, 0, 0)) end end
  return img
end

local img = blank(W, H)
local function put(x, y, c) if x >= 0 and x < W and y >= 0 and y < H then img:drawPixel(x, y, pc.rgba(c[1], c[2], c[3], 255)) end end
local function get(x, y) local c = img:getPixel(x, y) return { pc.rgbaR(c), pc.rgbaG(c), pc.rgbaB(c) } end

-- Speckled: about two texels in five a shade up or down
local function fill(x0, y0, w, h, c, seed)
  for y = y0, y0 + h - 1 do
    for x = x0, x0 + w - 1 do
      local d = 0
      local r = hash(x, y, seed)
      if r < 0.2 then d = -9 elseif r > 0.8 then d = 7 end
      put(x, y, shade(c, d))
    end
  end
end

-- A box's six faces, each upright face lit along its top row and darkened along its bottom one
local function box(u, v, w, h, d, c, seed)
  fill(u + d, v, w, d, shade(c, 10), seed)
  fill(u + d + w, v, w, d, shade(c, -24), seed + 1)
  fill(u, v + d, d, h, shade(c, -10), seed + 2)
  fill(u + d, v + d, w, h, c, seed + 3)
  fill(u + d + w, v + d, d, h, shade(c, -10), seed + 4)
  fill(u + d + w + d, v + d, w, h, shade(c, -6), seed + 5)
  for x = u, u + 2 * (w + d) - 1 do
    put(x, v + d, shade(get(x, v + d), 10))
    put(x, v + d + h - 1, shade(get(x, v + d + h - 1), -12))
  end
end

-- Veins: a few wandering lines down the upright faces, each stepping a texel aside now and then
local function veins(u, v, w, h, d, count, seed)
  local around = 2 * (w + d)
  for i = 1, count do
    local x = math.floor(hash(i, 1, seed) * around)
    local from = v + d + math.floor(hash(i, 2, seed) * h * 0.3)
    local to = from + math.floor(h * (0.4 + hash(i, 3, seed) * 0.5))
    for y = from, math.min(to, v + d + h - 1) do
      if hash(i, y, seed + 7) < 0.25 then x = x + ((hash(i, y, seed + 9) < 0.5) and -1 or 1) end
      x = x % around
      if hash(x, y, seed + 11) > 0.12 then put(u + x, y, mix(get(u + x, y), VEIN, 0.75)) end
    end
  end
end

-- Wet streaks: short pale runs down the faces where the tide still slides off it
local function sheen(u, v, w, h, d, count, seed)
  local around = 2 * (w + d)
  for i = 1, count do
    local x = u + math.floor(hash(i, 4, seed) * around)
    local y0 = v + d + math.floor(hash(i, 5, seed) * (h - 3))
    local len = 2 + math.floor(hash(i, 6, seed) * 3)
    for y = y0, math.min(y0 + len - 1, v + d + h - 1) do put(x, y, mix(get(x, y), SHEEN, 0.7)) end
  end
end

-- The upper arm: skin down to where it stands in the sheet, fading there into the tide's dark with a few faint stars in it
local U, UV, UW, UH, UD = 0, 0, 4, 24, 4
box(U, UV, UW, UH, UD, SKIN, 1)
veins(U, UV, UW, UH, UD, 5, 2)
sheen(U, UV, UW, UH, UD, 6, 3)
-- It stands half a block into the sheet, so the dark meets the tide where it comes out of it
local FADE_FROM, FADE_TO = 7, 16
for y = UV + UD, UV + UD + UH - 1 do
  local row = y - (UV + UD)
  local t = math.max(0, math.min(1, (row - FADE_FROM) / (FADE_TO - FADE_FROM)))
  for x = U, U + 2 * (UW + UD) - 1 do
    -- The edge of the dark frays upward, so it never ends on a ruled line
    local tt = math.max(0, math.min(1, t + (hash(x, y, 5) - 0.5) * 0.5))
    if tt > 0 then
      local c = mix(get(x, y), DARK, tt)
      if tt > 0.85 and hash(x, y, 6) > 0.93 then c = mix(DARK, STAR, 0.6 + hash(x, y, 7) * 0.4) end
      put(x, y, c)
    end
  end
end
-- Its foot, under the sheet, is dark through
fill(U + UD + UW, UV, UW, UD, DARK, 8)

-- The forearm: thinner, the veins closer, two creases at the elbow
local F, FV, FW, FH, FD = 16, 0, 3, 19, 3
box(F, FV, FW, FH, FD, SKIN, 10)
veins(F, FV, FW, FH, FD, 4, 11)
sheen(F, FV, FW, FH, FD, 4, 12)
for x = F, F + 2 * (FW + FD) - 1 do
  if hash(x, 1, 13) > 0.3 then put(x, FV + FD + FH - 3, mix(get(x, FV + FD + FH - 3), CREASE, 0.7)) end
end
-- The wrist, a band a shade darker under the hand
for x = F, F + 2 * (FW + FD) - 1 do put(x, FV + FD, shade(get(x, FV + FD), -14)) end

-- The hand: the palm is the front, creased; the back carries the knuckles and two veins down to the wrist
local P, PV, PW, PH, PD = 28, 0, 5, 6, 2
box(P, PV, PW, PH, PD, SKIN, 20)
local front, back = P + PD, P + PD + PW + PD
for x = front, front + PW - 1 do
  put(x, PV + PD + 2, mix(get(x, PV + PD + 2), CREASE, 0.8))
end
put(front + 1, PV + PD + 3, CREASE) put(front + 2, PV + PD + 4, CREASE) put(front + 3, PV + PD + 3, CREASE)
for x = back, back + PW - 1 do
  if x % 2 == 0 then put(x, PV + PD, shade(SKIN, 14)) put(x, PV + PD + 1, SKIN_DARK) end
end
put(back + 1, PV + PD + 3, VEIN) put(back + 1, PV + PD + 4, VEIN) put(back + 3, PV + PD + 2, VEIN) put(back + 3, PV + PD + 3, VEIN)

-- A jointed finger: its first joint plain skin with a crease where it bends, its tip ending in a dark nail on its back and top
local function finger(u, v, h, seed)
  box(u, v, 1, h, 1, SKIN, seed)
  put(u + 1, v + 1 + h - 2, CREASE) put(u + 3, v + 1 + h - 2, CREASE)
end
local function tip(u, v, h, seed)
  box(u, v, 1, h, 1, shade(SKIN, -6), seed)
  -- The nail: across the top, down the back two texels and over the sides' top
  put(u + 1, v, NAIL)
  put(u + 3, v + 1, NAIL) put(u + 3, v + 2, NAIL) put(u + 3, v + 3, NAIL_EDGE)
  put(u, v + 1, NAIL_EDGE) put(u + 2, v + 1, NAIL_EDGE)
  put(u + 1, v + 1, shade(SKIN, -30))
end
finger(28, 10, 6, 30)
tip(32, 10, 5, 31)
finger(36, 10, 5, 32)
tip(40, 10, 4, 33)

app.fs.makeAllDirectories(out .. "/entity/shores")
img:saveAs(out .. "/entity/shores/backwash.png")

-- The egg keeps the Legionary's shape and spots, recoloured: its shades ranked onto a ramp from the tide's dark to the pale skin, spotted with vein
local function lightOf(v) return (pc.rgbaR(v) + pc.rgbaG(v) + pc.rgbaB(v)) / 3 end
local function isSpot(v) return math.max(pc.rgbaR(v), pc.rgbaG(v), pc.rgbaB(v)) - math.min(pc.rgbaR(v), pc.rgbaG(v), pc.rgbaB(v)) > 50 end
local sprite = app.open(out .. "/item/legionary_spawn_egg.png")
local src = Image(sprite.width, sprite.height, ColorMode.RGB)
src:drawSprite(sprite, 1)
sprite:close()
local shades, seen = {}, {}
for y = 0, src.height - 1 do
  for x = 0, src.width - 1 do
    local v = src:getPixel(x, y)
    if pc.rgbaA(v) > 0 and not isSpot(v) and not seen[v] then
      seen[v] = true
      shades[#shades + 1] = v
    end
  end
end
table.sort(shades, function(a, b) return lightOf(a) < lightOf(b) end)
local ramp = { DARK, SKIN_DARK, SKIN, shade(SKIN, 14) }
local rank = {}
for i, v in ipairs(shades) do rank[v] = ramp[math.min(#ramp, i)] end
local egg = Image(src.width, src.height, ColorMode.RGB)
for y = 0, src.height - 1 do
  for x = 0, src.width - 1 do
    local v = src:getPixel(x, y)
    local a = pc.rgbaA(v)
    if a == 0 then
      egg:drawPixel(x, y, pc.rgba(0, 0, 0, 0))
    else
      local col
      if isSpot(v) then col = (hash(x, y, 7) < 0.6) and VEIN or NAIL else col = rank[v] end
      egg:drawPixel(x, y, pc.rgba(col[1], col[2], col[3], a))
    end
  end
end
egg:saveAs(out .. "/item/backwash_spawn_egg.png")
