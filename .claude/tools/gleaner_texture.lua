-- Draws the Gleaner, a native of the coast that picks over the wrecks: grey-brown sailcloth bound in tarred net, a bone-pale mask with two dark eye holes
-- and a crack, a bundle of salvage on its back (canvas, rope, a plank end, a stone, rusted iron), arms in dark rags ending in rusted hooks; two dim amber
-- points behind the mask; and its spawn egg.
-- Run with Aseprite: --script-param "out=src/main/resources/assets/voidheart/textures" --script this file.
-- Writes entity/shores/gleaner.png and gleaner_glow.png, and item/gleaner_spawn_egg.png. Each box of GleanerModel is painted where its texOffs unwraps it:
-- top and bottom side by side, then right, front, left and back in a row.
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

local CLOTH = hex("7A7062")
local CLOTH_DARK = hex("5A5246")
local TAR = hex("2A2622")
local BONE = hex("D2CAB6")
local BONE_SHADE = hex("A8A08C")
local HOLE = hex("16120F")
local CANVAS = hex("8C7A5A")
local ROPE = hex("6A5434")
local PLANK = hex("8A6C44")
local STONE = hex("6E6C6A")
local RUST = hex("7A4A30")
local RUST_LIGHT = hex("9A6440")
local RAG = hex("4A4238")
local EYE = hex("F0C070")

local function blank(w, h)
  local img = Image(w, h, ColorMode.RGB)
  for y = 0, h - 1 do for x = 0, w - 1 do img:drawPixel(x, y, pc.rgba(0, 0, 0, 0)) end end
  return img
end

local img = blank(W, H)
local glow = blank(W, H)
local function put(x, y, c) if x >= 0 and x < W and y >= 0 and y < H then img:drawPixel(x, y, pc.rgba(c[1], c[2], c[3], 255)) end end
local function get(x, y) local c = img:getPixel(x, y) return { pc.rgbaR(c), pc.rgbaG(c), pc.rgbaB(c) } end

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

-- Tarred net over the upright faces of a box: a diamond lattice three texels apart, broken here and there
local function net(u, v, w, h, d, seed)
  for y = v + d, v + d + h - 1 do
    for x = u, u + 2 * (w + d) - 1 do
      local a, b = (x + y) % 4, (x - y) % 4
      if (a == 0 or b == 0) and hash(x, y, seed) > 0.18 then put(x, y, TAR) end
    end
  end
end

-- The body: sailcloth under net, a ragged dark hem
box(0, 0, 8, 10, 6, CLOTH, 1)
net(0, 0, 8, 10, 6, 2)
for x = 0, 27 do
  if hash(x, 3, 3) < 0.5 then put(x, 6 + 9, CLOTH_DARK) end
end

-- The head: a hood of the same cloth, darker, mostly hidden behind the mask
box(28, 0, 6, 5, 6, CLOTH_DARK, 10)

-- The mask: bone, two eye holes, a crack down from the left one, its edge shaded
box(52, 0, 5, 5, 1, BONE, 20)
local mx, my = 53, 1
for y = 0, 4 do put(mx, my + y, BONE_SHADE) put(mx + 4, my + y, BONE_SHADE) end
for x = 0, 4 do put(mx + x, my + 4, BONE_SHADE) end
put(mx + 1, my + 2, HOLE) put(mx + 3, my + 2, HOLE)
put(mx + 1, my + 1, shade(BONE, -30))
put(mx + 1, my + 3, BONE_SHADE) put(mx + 2, my + 4, shade(BONE_SHADE, -20))
glow:drawPixel(mx + 1, my + 2, pc.rgba(EYE[1], EYE[2], EYE[3], 150))
glow:drawPixel(mx + 3, my + 2, pc.rgba(EYE[1], EYE[2], EYE[3], 150))

-- The sack: canvas lashed with rope, salvage poking out of it
box(0, 16, 10, 9, 6, CANVAS, 30)
for y = 16 + 6, 16 + 6 + 8 do
  for x = 0, 31 do
    if (y - 22) % 4 == 2 then put(x, y, ROPE) end
  end
end
-- a plank end, a stone and a rusted plate on its top and back
for x = 7, 12 do for y = 1, 2 do put(x, 16 + y, PLANK) end end
for x = 7, 12 do put(x, 16 + 3, shade(PLANK, -24)) end
for x = 11, 14 do for y = 3, 5 do put(x, 16 + y, STONE) end end
put(11, 19, shade(STONE, 14))
local back = 6 + 10 + 6
for x = back + 2, back + 5 do for y = 23, 25 do put(x, y, RUST) end end
put(back + 2, 23, RUST_LIGHT) put(back + 5, 25, shade(RUST, -16))
for x = back + 6, back + 8 do for y = 27, 29 do put(x, y, PLANK) end end

-- The arms: dark rags wound round them, the bands of each turn a shade apart
box(32, 16, 3, 14, 3, RAG, 40)
for y = 16 + 3, 16 + 3 + 13 do
  if (y % 3) == 0 then for x = 32, 43 do put(x, y, shade(RAG, -12)) end end
end
-- The legs: the same, thinner bands
box(44, 16, 3, 12, 3, shade(RAG, -6), 50)
for y = 16 + 3, 16 + 3 + 11 do
  if (y % 4) == 1 then for x = 44, 55 do put(x, y, shade(RAG, -18)) end end
end
-- The hooks: rusted iron, lit along their tops
box(56, 16, 1, 3, 3, RUST, 60)
for x = 56, 63 do put(x, 16 + 3, RUST_LIGHT) end

app.fs.makeAllDirectories(out .. "/entity/shores")
img:saveAs(out .. "/entity/shores/gleaner.png")
glow:saveAs(out .. "/entity/shores/gleaner_glow.png")

-- The egg keeps the Legionary's shape and spots, recoloured: its shades ranked onto a ramp of the sailcloth, spotted with bone and rust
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
local ramp = { TAR, CLOTH_DARK, CLOTH, shade(CLOTH, 14) }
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
      if isSpot(v) then col = (hash(x, y, 7) < 0.6) and BONE or RUST else col = rank[v] end
      egg:drawPixel(x, y, pc.rgba(col[1], col[2], col[3], a))
    end
  end
end
egg:saveAs(out .. "/item/gleaner_spawn_egg.png")
