-- Draws the Wreckbound, the last of a fallen world bound inside its wreck, once for each world a wreck is torn from: a hulk laid in courses of that world's
-- stone, cracked, a slab of its building stuff grown into its back and a beam through its shoulder, heavy fists, a broken iron chain from each; and one
-- glow shared by all, the last light of its world in the crack down its chest and its two eye slits; and its spawn egg.
-- Run with Aseprite: --script-param "out=src/main/resources/assets/voidheart/textures" --script this file.
-- Writes entity/shores/wreckbound/<world>.png and glow.png, and item/wreckbound_spawn_egg.png. Each box of WreckboundModel is painted where its texOffs
-- unwraps it: top and bottom side by side, then right, front, left and back in a row. The worlds are TakenOrigin's, in its order.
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

local CRACK = hex("120E10")
local LIGHT = hex("F2E2A8")
local IRON = hex("5A5450")
local IRON_LIGHT = hex("8A847C")
local RUST = hex("6E4A34")

-- Each world's stuff: its stone and that stone's dark, a trim the world wore, the slab grown into its back and the beam through its shoulder, and how
-- the slab is worked
local WORLDS = {
  { id = "overworld", stone = hex("7C7A76"), dark = hex("5A5854"), trim = hex("5E7A3A"), slab = hex("A0804A"), beam = hex("6A5030"), work = "planks" },
  { id = "daedalus", stone = hex("8A8E96"), dark = hex("5E626A"), trim = hex("3E9C8E"), slab = hex("6A707C"), beam = hex("4A4E58"), work = "plate" },
  { id = "cathedral", stone = hex("8A8292"), dark = hex("5E5668"), trim = hex("C8B070"), slab = hex("5E4A78"), beam = hex("3A3040"), work = "plate" },
  { id = "foundry", stone = hex("5A4038"), dark = hex("3A2824"), trim = hex("D07A3A"), slab = hex("6A6A6E"), beam = hex("3A3230"), work = "plate" },
  { id = "palace", stone = hex("CEC6BA"), dark = hex("A0968A"), trim = hex("D8B458"), slab = hex("8A2A34"), beam = hex("4A2A22"), work = "planks" },
  { id = "temple", stone = hex("4A4058"), dark = hex("2E2640"), trim = hex("8A6AC8"), slab = hex("3E3050"), beam = hex("2A2234"), work = "plate" },
  { id = "forest", stone = hex("5C4630"), dark = hex("3C2C1E"), trim = hex("6E8E44"), slab = hex("8A6A44"), beam = hex("5A4228"), work = "planks" },
  { id = "mycosis", stone = hex("8E6A70"), dark = hex("62464C"), trim = hex("D8C8A8"), slab = hex("7A5E62"), beam = hex("4E3A36"), work = "planks" },
  { id = "depths", stone = hex("3E5A62"), dark = hex("263C44"), trim = hex("D8D0BC"), slab = hex("9A9282"), beam = hex("3A4448"), work = "plate" },
  { id = "rime", stone = hex("8AAAC0"), dark = hex("5E7E96"), trim = hex("EAF4FA"), slab = hex("A8C4D6"), beam = hex("4A5866"), work = "plate" },
  { id = "glassed", stone = hex("A88A5A"), dark = hex("7A623E"), trim = hex("C8E0E8"), slab = hex("2A2630"), beam = hex("5A4632"), work = "plate" },
  { id = "salt_pits", stone = hex("9A9080"), dark = hex("6E6658"), trim = hex("ECE8DE"), slab = hex("D8D2C4"), beam = hex("5E5040"), work = "plate" },
  { id = "geode", stone = hex("5A4E6A"), dark = hex("3E3446"), trim = hex("D8B8FA"), slab = hex("9A72C8"), beam = hex("3E3446"), work = "plate" },
  { id = "theatre", stone = hex("701E2A"), dark = hex("48121A"), trim = hex("D0A848"), slab = hex("1E1A1E"), beam = hex("2A2226"), work = "planks" },
  { id = "monastery", stone = hex("B09A70"), dark = hex("7E6C4C"), trim = hex("D8C090"), slab = hex("8E8678"), beam = hex("5A4A36"), work = "planks" },
}

local function blank(w, h)
  local img = Image(w, h, ColorMode.RGB)
  for y = 0, h - 1 do for x = 0, w - 1 do img:drawPixel(x, y, pc.rgba(0, 0, 0, 0)) end end
  return img
end

local img
local function put(x, y, c) if x >= 0 and x < W and y >= 0 and y < H then img:drawPixel(x, y, pc.rgba(c[1], c[2], c[3], 255)) end end
local function get(x, y) local c = img:getPixel(x, y) return { pc.rgbaR(c), pc.rgbaG(c), pc.rgbaB(c) } end

-- Speckled: about two texels in five a shade up or down
local function fill(x0, y0, w, h, c, seed)
  for y = y0, y0 + h - 1 do
    for x = x0, x0 + w - 1 do
      local d = 0
      local r = hash(x, y, seed)
      if r < 0.2 then d = -9 elseif r > 0.8 then d = 8 end
      put(x, y, shade(c, d))
    end
  end
end

-- A box's six faces, each upright face lit along its top row and darkened along its bottom one
local function box(u, v, w, h, d, c, seed)
  fill(u + d, v, w, d, shade(c, 12), seed)
  fill(u + d + w, v, w, d, shade(c, -24), seed + 1)
  fill(u, v + d, d, h, shade(c, -10), seed + 2)
  fill(u + d, v + d, w, h, c, seed + 3)
  fill(u + d + w, v + d, d, h, shade(c, -10), seed + 4)
  fill(u + d + w + d, v + d, w, h, shade(c, -6), seed + 5)
  for x = u, u + 2 * (w + d) - 1 do
    put(x, v + d, shade(get(x, v + d), 12))
    put(x, v + d + h - 1, shade(get(x, v + d + h - 1), -14))
  end
end

-- Courses of stone round the upright faces: a seam every four rows, the joints between stones six apart and shifted each course, so it reads as laid
-- stone without one block repeating
local function courses(u, v, w, h, d, seam, seed)
  local around = 2 * (w + d)
  for y = v + d, v + d + h - 1 do
    local row = y - (v + d)
    local course = row // 4
    if row % 4 == 3 then
      for x = u, u + around - 1 do put(x, y, mix(get(x, y), seam, 0.7)) end
    else
      local shift = (course * 3 + math.floor(hash(course, 1, seed) * 3)) % 6
      for x = u, u + around - 1 do
        if (x - u + shift) % 6 == 0 then put(x, y, mix(get(x, y), seam, 0.55)) end
      end
    end
  end
end

-- A few cracks wandering down the upright faces
local function cracks(u, v, w, h, d, count, seed)
  local around = 2 * (w + d)
  for i = 1, count do
    local x = math.floor(hash(i, 1, seed) * around)
    local from = v + d + math.floor(hash(i, 2, seed) * h * 0.5)
    local len = 3 + math.floor(hash(i, 3, seed) * 5)
    for y = from, math.min(from + len, v + d + h - 1) do
      if hash(i, y, seed + 5) < 0.35 then x = x + ((hash(i, y, seed + 7) < 0.5) and -1 or 1) end
      x = x % around
      put(u + x, y, CRACK)
    end
  end
end

local function chain(u, v, phase)
  for y = 0, 11 do
    local r = (y + phase) % 4
    if r == 0 or r == 2 then
      put(u, v + y, IRON) put(u + 2, v + y, IRON)
    elseif r == 1 then
      put(u, v + y, IRON_LIGHT) put(u + 1, v + y, IRON) put(u + 2, v + y, IRON)
    else
      put(u + 1, v + y, (hash(u, y, 3) < 0.4) and RUST or IRON_LIGHT)
    end
  end
  -- Broken off at its end
  img:drawPixel(u, v + 11, pc.rgba(0, 0, 0, 0))
  img:drawPixel(u + 2, v + 11, pc.rgba(0, 0, 0, 0))
end

local function paint(world, seed)
  img = blank(W, H)
  -- The body: courses of its world's stone, cracked, a band of its world's trim fallen askew across the chest
  box(0, 0, 12, 13, 7, world.stone, seed)
  courses(0, 0, 12, 13, 7, world.dark, seed + 1)
  cracks(0, 0, 12, 13, 7, 5, seed + 2)
  for x = 7, 18 do
    local y = 7 + 9 + math.floor((x - 7) / 4)
    if hash(x, 1, seed + 3) > 0.15 then put(x, y, world.trim) end
  end
  -- The crack down its chest that its last light shows through
  local cx = 7 + 6
  for y = 7 + 2, 7 + 10 do
    put(cx, y, CRACK)
    if y % 3 == 0 then put(cx - 1, y, CRACK) end
    if y % 4 == 1 then put(cx + 1, y, CRACK) end
  end
  -- The head: the same stone, darker, two eye slits
  box(38, 0, 6, 6, 6, shade(world.stone, -10), seed + 10)
  courses(38, 0, 6, 6, 6, world.dark, seed + 11)
  put(44 + 1, 6 + 2, CRACK) put(44 + 2, 6 + 2, CRACK) put(44 + 4, 6 + 2, CRACK) put(44 + 3, 6 + 2, CRACK)
  put(44 + 1, 6 + 3, shade(world.dark, -20)) put(44 + 4, 6 + 3, shade(world.dark, -20))
  -- The arms and legs: stone in courses; the fists darker, their knuckles lit
  box(0, 20, 5, 15, 5, world.stone, seed + 20)
  courses(0, 20, 5, 15, 5, world.dark, seed + 21)
  cracks(0, 20, 5, 15, 5, 3, seed + 22)
  box(20, 20, 6, 5, 6, shade(world.dark, 6), seed + 30)
  for x = 26, 31 do if x % 2 == 0 then put(x, 26, shade(world.stone, 10)) end end
  box(44, 20, 5, 12, 5, shade(world.stone, -8), seed + 40)
  courses(44, 20, 5, 12, 5, world.dark, seed + 41)
  -- The slab of its wreck grown into its back: its world's building stuff, worked as boards or plate
  box(0, 40, 10, 9, 3, world.slab, seed + 50)
  if world.work == "planks" then
    for y = 43, 51 do
      if (y - 43) % 3 == 2 then for x = 0, 25 do put(x, y, shade(world.slab, -26)) end end
    end
  else
    for x = 3, 12, 3 do put(x, 44, shade(world.slab, 30)) put(x, 50, shade(world.slab, 30)) end
    for x = 16, 25, 3 do put(x, 44, shade(world.slab, 30)) put(x, 50, shade(world.slab, 30)) end
  end
  -- The beam through its shoulder: grain along its length, its ends darker
  box(26, 40, 2, 2, 12, world.beam, seed + 60)
  for y = 40, 51 do if hash(1, y, seed + 61) < 0.3 then put(38, y, shade(world.beam, -18)) put(40, y, shade(world.beam, -18)) end end
  for x = 26, 53 do if (x - 26) % 4 == 1 then put(x, 52, shade(world.beam, -16)) end end
  -- The chains, the second plane's links a step out of the first's
  chain(54, 40, 0)
  chain(57, 40, 2)
  img:saveAs(out .. "/entity/shores/wreckbound/" .. world.id .. ".png")
end

app.fs.makeAllDirectories(out .. "/entity/shores/wreckbound")
for i, world in ipairs(WORLDS) do paint(world, i * 100) end

-- The glow: the crack down its chest and its eye slits, dim at the crack's ends, the rest clear
local glow = blank(W, H)
local function lit(x, y, a) glow:drawPixel(x, y, pc.rgba(LIGHT[1], LIGHT[2], LIGHT[3], a)) end
local cx = 7 + 6
for y = 7 + 2, 7 + 10 do
  local a = (y == 9 or y == 17) and 120 or 220
  lit(cx, y, a)
  if y % 3 == 0 then lit(cx - 1, y, 160) end
  if y % 4 == 1 then lit(cx + 1, y, 160) end
end
lit(45, 8, 230) lit(46, 8, 200) lit(48, 8, 230) lit(47, 8, 200)
glow:saveAs(out .. "/entity/shores/wreckbound/glow.png")

-- The egg keeps the Legionary's shape and spots, recoloured: its shades ranked onto a ramp of overworld stone, spotted with its light and the dark crack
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
local stone = WORLDS[1].stone
local ramp = { CRACK, WORLDS[1].dark, stone, shade(stone, 16) }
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
      if isSpot(v) then col = (hash(x, y, 7) < 0.6) and LIGHT or CRACK else col = rank[v] end
      egg:drawPixel(x, y, pc.rgba(col[1], col[2], col[3], a))
    end
  end
end
egg:saveAs(out .. "/item/wreckbound_spawn_egg.png")
