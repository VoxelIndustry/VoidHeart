-- Draws the Novice, a pilgrim in the making: a tall pale hood empty inside, a pale robe over nothing with black blood run down it, three green runes on
-- its chest; the runes' light, the hood's light while it acts, the rune it lays on the ground, and its spawn egg.
-- Run with Aseprite: --script-param "out=src/main/resources/assets/voidheart/textures" --script this file.
-- Writes entity/shores/novice.png, novice_glow.png, novice_acting.png and novice_rune.png, and item/novice_spawn_egg.png. Each box of NoviceModel is
-- painted where its texOffs unwraps it: top and bottom side by side, then right, front, left and back in a row.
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
local function hex(s) return { tonumber(s:sub(1, 2), 16), tonumber(s:sub(3, 4), 16), tonumber(s:sub(5, 6), 16) } end

-- The pilgrims' cloth, the hollow of the hood, black blood and the runes' green
local CLOTH = hex("B4AE9E")
local CLOTH_DARK = hex("8A8476")
local SHADOW = hex("0C0A0D")
local SHADOW_RIM = hex("1E1A20")
local BLOOD = hex("1A0E10")
local BLOOD_WET = hex("2A1418")
local RUNE = hex("3E9C7A")
local RUNE_LIGHT = hex("8AF0BC")

local function blank(w, h)
  local img = Image(w, h, ColorMode.RGB)
  for y = 0, h - 1 do for x = 0, w - 1 do img:drawPixel(x, y, pc.rgba(0, 0, 0, 0)) end end
  return img
end

local img = blank(W, H)
local glow = blank(W, H)
local acting = blank(W, H)
local function put(x, y, c) if x >= 0 and x < W and y >= 0 and y < H then img:drawPixel(x, y, pc.rgba(c[1], c[2], c[3], 255)) end end
local function get(x, y) local c = img:getPixel(x, y) return { pc.rgbaR(c), pc.rgbaG(c), pc.rgbaB(c) } end
local function lit(layer, x, y, a) layer:drawPixel(x, y, pc.rgba(RUNE_LIGHT[1], RUNE_LIGHT[2], RUNE_LIGHT[3], a)) end

-- Speckled: about two texels in five a shade up or down
local function fill(x0, y0, w, h, c, seed)
  for y = y0, y0 + h - 1 do
    for x = x0, x0 + w - 1 do
      local d = 0
      local r = hash(x, y, seed)
      if r < 0.2 then d = -8 elseif r > 0.8 then d = 7 end
      put(x, y, shade(c, d))
    end
  end
end

-- A box's six faces, each upright face lit along its top row and darkened along its bottom one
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
end

-- A run of black blood down an upright face from a row, a texel wide, wet at its head
local function run(x, y0, len)
  for y = y0, y0 + len - 1 do put(x, y, (y == y0) and BLOOD_WET or BLOOD) end
end

-- The hood: tall, its face a hollow of shadow coming to a point, the cloth's edge lit round it, and the two tiers of its crown
box(0, 0, 7, 8, 7, CLOTH, 1)
local fx, fy = 7, 7
for y = 0, 7 do
  local inset = (y == 0) and 2 or 1
  for x = inset, 6 - inset do
    local deep = math.min(x - inset, 6 - inset - x, 7 - y)
    put(fx + x, fy + y, deep >= 1 and SHADOW or SHADOW_RIM)
  end
end
for y = 1, 7 do put(fx, fy + y, shade(CLOTH, 14)) put(fx + 6, fy + y, shade(CLOTH, 14)) end
-- Black blood run from under the hollow's lip, as from a face that isn't there
run(fx + 2, fy + 7, 1)
box(28, 0, 5, 2, 5, CLOTH, 2)
box(48, 0, 3, 2, 3, shade(CLOTH, 6), 3)
-- In the hollow while it acts: a dim green, and two points brighter where eyes would be
for y = 2, 7 do
  for x = 2, 4 do
    if math.min(x - 1, 5 - x, 7 - y) >= 1 then acting:drawPixel(fx + x, fy + y, pc.rgba(RUNE_LIGHT[1], RUNE_LIGHT[2], RUNE_LIGHT[3], 70)) end
  end
end
lit(acting, fx + 2, fy + 4, 230)
lit(acting, fx + 4, fy + 4, 230)

-- The robe: the same cloth to the ground, black blood run down it from the hood and the runes
box(0, 16, 8, 15, 6, CLOTH, 10)
for x = 0, 27 do
  if hash(x, 5, 11) < 0.45 then put(x, 16 + 6 + 14, CLOTH_DARK) end
end
local front = { x = 6, y = 22 }
-- three runes down the chest: an eye, a fork, a bar crossed
local runes = {
  { {3, 2}, {4, 2}, {2, 3}, {5, 3}, {3, 4}, {4, 4} },
  { {3, 6}, {4, 6}, {2, 7}, {5, 7}, {3, 8}, {4, 8}, {3, 9}, {4, 9} },
  { {2, 11}, {3, 11}, {4, 11}, {5, 11}, {3, 12}, {4, 12} },
}
for _, glyph in ipairs(runes) do
  for _, p in ipairs(glyph) do
    put(front.x + p[1], front.y + p[2], RUNE)
    lit(glow, front.x + p[1], front.y + p[2], 220)
  end
end
run(front.x + 1, front.y + 1, 6)
run(front.x + 6, front.y + 5, 5)
run(front.x + 3, front.y + 13, 2)
-- and down its back and sides
run(6 + 8 + 6 + 2, 22 + 2, 7)
run(6 + 8 + 6 + 5, 22 + 6, 4)
run(2, 22 + 3, 5)

-- The hem: wider, ragged, dark with what has soaked into it
box(0, 38, 10, 3, 8, shade(CLOTH, -10), 20)
for x = 0, 35 do
  put(x, 38 + 8 + 2, (hash(x, 7, 21) < 0.5) and BLOOD or CLOTH_DARK)
  if hash(x, 9, 22) < 0.3 then put(x, 38 + 8 + 1, BLOOD) end
end

-- The sleeves: the same cloth, their ends dark
box(28, 16, 3, 10, 3, shade(CLOTH, -4), 30)
for x = 28, 39 do put(x, 16 + 3 + 9, CLOTH_DARK) put(x, 16 + 3 + 8, shade(CLOTH_DARK, 8)) end
-- the hands' end, a shadow under the cuff
for x = 31, 33 do for y = 16, 18 do put(x + 3, y, SHADOW_RIM) end end

app.fs.makeAllDirectories(out .. "/entity/shores")
img:saveAs(out .. "/entity/shores/novice.png")
glow:saveAs(out .. "/entity/shores/novice_glow.png")
acting:saveAs(out .. "/entity/shores/novice_acting.png")

-- The rune it lays, three blocks across: an outer ring broken at six points, an inner ring, six spokes between them at the breaks, and in the middle a
-- stave under a chevron, a diamond on it and its foot forked
local R = 48
local rune = blank(R, R)
local c = (R - 1) / 2
for y = 0, R - 1 do
  for x = 0, R - 1 do
    local dx, dy = x - c, y - c
    local d = math.sqrt(dx * dx + dy * dy)
    local spoke = false
    for k = 0, 5 do
      local a = k * math.pi / 3
      local along = dx * math.cos(a) + dy * math.sin(a)
      local across = -dx * math.sin(a) + dy * math.cos(a)
      if along > 0 and math.abs(across) < 1.05 then spoke = true end
    end
    if d >= 21 and d < 23 and not spoke then lit(rune, x, y, 255) end
    if d >= 15 and d < 16.2 then lit(rune, x, y, 230) end
    if spoke and d >= 16.2 and d < 20 then lit(rune, x, y, 200) end
  end
end
for y = 15, 33 do lit(rune, 23, y, 255) lit(rune, 24, y, 255) end
for k = 0, 4 do lit(rune, 22 - k, 15 + k, 255) lit(rune, 25 + k, 15 + k, 255) end
for _, p in ipairs({ {23, 21}, {24, 21}, {22, 22}, {25, 22}, {21, 23}, {26, 23}, {22, 24}, {25, 24}, {23, 25}, {24, 25} }) do lit(rune, p[1], p[2], 255) end
for k = 0, 3 do lit(rune, 22 - k, 31 + k, 255) lit(rune, 25 + k, 31 + k, 255) end
rune:saveAs(out .. "/entity/shores/novice_rune.png")

-- The egg keeps the Legionary's shape and spots, recoloured: its shades ranked onto a ramp of the cloth, spotted with green and black blood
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
local ramp = { SHADOW_RIM, CLOTH_DARK, shade(CLOTH, -8), shade(CLOTH, 10) }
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
      if isSpot(v) then col = (hash(x, y, 7) < 0.6) and RUNE or BLOOD else col = rank[v] end
      egg:drawPixel(x, y, pc.rgba(col[1], col[2], col[3], a))
    end
  end
end
egg:saveAs(out .. "/item/novice_spawn_egg.png")
