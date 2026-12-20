-- Draws the Unraised Husk, a void-walker dried to ash in their gear: grey ash skin, a hood and long coat of faded void-walker cloth under the coast's
-- dust, a belt with a muted bronze clasp, boots worn pale at the toes, a shielding apparatus's frame of dark metal with thin bronze edges and a dim break
-- core on the back, the face a dark hollow under the hood; its glow, two dim points in the hollow; and its spawn egg.
-- Run with Aseprite: --script-param "out=src/main/resources/assets/voidheart/textures" --script this file.
-- Writes entity/shores/unraised_husk.png, entity/shores/unraised_husk_glow.png and item/unraised_husk_spawn_egg.png. Each box of UnraisedHuskModel is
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
local function mix(a, b, t) return { clamp(a[1] + (b[1] - a[1]) * t), clamp(a[2] + (b[2] - a[2]) * t), clamp(a[3] + (b[3] - a[3]) * t) } end
local function hex(s) return { tonumber(s:sub(1, 2), 16), tonumber(s:sub(3, 4), 16), tonumber(s:sub(5, 6), 16) } end

local ASH = hex("8C8982")
local ASH_DARK = hex("625F5A")
local CLOTH = hex("4C4656")
local CLOTH_DARK = hex("332E3C")
local LINING = hex("1E1A24")
local DUST = hex("9A9284")
local HOLLOW = hex("0E0B12")
local BRONZE = hex("8A7450")
local BELT = hex("3A3029")
local BOOT = hex("2E2824")
local TROUSER = hex("3C3740")
local METAL = hex("3A3B44")
local CORE = hex("5E4A7E")
local EYE = hex("2C3440")
local GLOW = hex("BCE6EE")
local GLOW_ALPHA = 176

local function blank(w, h)
  local img = Image(w, h, ColorMode.RGB)
  for y = 0, h - 1 do for x = 0, w - 1 do img:drawPixel(x, y, pc.rgba(0, 0, 0, 0)) end end
  return img
end

local img = blank(W, H)
local function put(x, y, c) if x >= 0 and x < W and y >= 0 and y < H then img:drawPixel(x, y, pc.rgba(c[1], c[2], c[3], 255)) end end
local function clear(x, y) img:drawPixel(x, y, pc.rgba(0, 0, 0, 0)) end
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
  fill(u + d, v, w, d, shade(c, 10), seed)
  fill(u + d + w, v, w, d, shade(c, -22), seed + 1)
  fill(u, v + d, d, h, shade(c, -9), seed + 2)
  fill(u + d, v + d, w, h, c, seed + 3)
  fill(u + d + w, v + d, d, h, shade(c, -9), seed + 4)
  fill(u + d + w + d, v + d, w, h, shade(c, -5), seed + 5)
  for x = u, u + 2 * (w + d) - 1 do
    put(x, v + d, shade(get(x, v + d), 9))
    put(x, v + d + h - 1, shade(get(x, v + d + h - 1), -11))
  end
end

-- The coast's dust settled into the cloth: pale specks, thicker toward the top of each face, where it lies on the shoulders and hood
local function dust(u, v, w, h, d, amount, seed)
  local around = 2 * (w + d)
  for y = v + d, v + d + h - 1 do
    local row = (y - v - d) / math.max(1, h - 1)
    for x = u, u + around - 1 do
      if hash(x, y, seed) < amount * (1.2 - row * 0.7) then put(x, y, mix(get(x, y), DUST, 0.35 + hash(x, y, seed + 1) * 0.25)) end
    end
  end
  for y = v, v + d - 1 do
    for x = u + d, u + d + w - 1 do
      if hash(x, y, seed + 2) < amount * 1.6 then put(x, y, mix(get(x, y), DUST, 0.45)) end
    end
  end
end

-- Worn ash: cracks a shade darker wandering down the skin
local function cracks(u, v, w, h, d, count, seed)
  local around = 2 * (w + d)
  for i = 1, count do
    local x = math.floor(hash(i, 1, seed) * around)
    local from = v + d + math.floor(hash(i, 2, seed) * h * 0.5)
    for y = from, math.min(from + 2 + math.floor(hash(i, 3, seed) * 4), v + d + h - 1) do
      if hash(i, y, seed + 4) < 0.3 then x = (x + ((hash(i, y, seed + 5) < 0.5) and -1 or 1)) % around end
      put(u + x, y, mix(get(u + x, y), ASH_DARK, 0.7))
    end
  end
end

-- The head: under the hood only the face shows, a dark hollow with two dim points where the eyes were, ringed by the ash of the brow and cheeks
box(0, 0, 8, 8, 8, LINING, 1)
local FACE_X, FACE_Y = 8, 8
for y = 0, 7 do
  for x = 0, 7 do
    local edge = math.min(x, 7 - x, y, 7 - y)
    local c = edge == 0 and ASH_DARK or HOLLOW
    if edge == 1 and y < 3 then c = mix(ASH_DARK, HOLLOW, 0.5) end
    if edge >= 1 then c = shade(c, (hash(x, y, 2) < 0.25) and 4 or 0) end
    put(FACE_X + x, FACE_Y + y, c)
  end
end
put(FACE_X + 2, FACE_Y + 3, EYE)
put(FACE_X + 5, FACE_Y + 3, EYE)

-- The hood over it: cloth, a seam down the back, dust thick on the crown, open at the face where its lining turns over the rim
local HAT_U = 32
box(HAT_U, 0, 8, 8, 8, CLOTH, 3)
dust(HAT_U, 0, 8, 8, 8, 0.22, 4)
for y = 8, 15 do put(HAT_U + 8 + 8 + 8 + 3, y, shade(CLOTH_DARK, -4)) end
for y = 8, 15 do
  for x = 40, 47 do
    local fx, fy = x - 40, y - 8
    if fx >= 1 and fx <= 6 and fy >= 1 and fy <= 6 then
      clear(x, y)
    elseif fx >= 0 and fx <= 7 and fy >= 0 and fy <= 7 and (fx == 0 or fx == 7 or fy == 0 or fy == 7) then
      local rim = (fy == 7) and CLOTH_DARK or LINING
      if fy == 0 then rim = mix(LINING, CLOTH_DARK, 0.4) end
      put(x, y, shade(rim, (hash(x, y, 5) < 0.3) and 5 or 0))
    end
  end
end

-- The body under the coat, never seen but for the seams
box(16, 16, 8, 12, 4, CLOTH_DARK, 6)

-- The arms: ash, cracked, the hands showing below the sleeves
box(40, 16, 4, 12, 4, ASH, 7)
cracks(40, 16, 4, 12, 4, 6, 8)
for x = 40, 55 do put(x, 16 + 4 + 11, shade(ASH_DARK, -6)) end

-- The legs: trousers into worn boots, their toes rubbed pale
box(0, 16, 4, 12, 4, TROUSER, 9)
for y = 16 + 4 + 7, 16 + 4 + 11 do
  for x = 0, 15 do put(x, y, shade(BOOT, (hash(x, y, 10) < 0.25) and 6 or 0)) end
end
for x = 0, 15 do put(x, 16 + 4 + 7, shade(BOOT, 12)) end
for x = 4, 7 do put(x, 16 + 4 + 11, mix(BOOT, DUST, 0.35)) end
fill(8, 16, 4, 4, shade(BOOT, -10), 11)
dust(0, 16, 4, 12, 4, 0.12, 12)

-- The coat: two panels meeting down the front, clasped at the chest, a belt across at the waist with a bronze buckle, dust on the shoulders
local CU, CV, CW, CH, CD = 16, 32, 8, 12, 4
box(CU, CV, CW, CH, CD, CLOTH, 13)
dust(CU, CV, CW, CH, CD, 0.2, 14)
local FRONT = CU + CD
for y = CV + CD, CV + CD + CH - 1 do put(FRONT + 4, y, shade(CLOTH_DARK, -6)) end
put(FRONT + 3, CV + CD + 2, BRONZE) put(FRONT + 4, CV + CD + 2, shade(BRONZE, -20))
put(FRONT + 3, CV + CD + 5, BRONZE) put(FRONT + 4, CV + CD + 5, shade(BRONZE, -20))
local BELT_ROW = CV + CD + 9
for x = CU, CU + 2 * (CW + CD) - 1 do
  put(x, BELT_ROW, shade(BELT, (hash(x, BELT_ROW, 15) < 0.3) and 6 or 0))
  put(x, BELT_ROW + 1, shade(BELT, -8))
end
put(FRONT + 3, BELT_ROW, BRONZE) put(FRONT + 4, BELT_ROW, BRONZE) put(FRONT + 3, BELT_ROW + 1, shade(BRONZE, -24)) put(FRONT + 4, BELT_ROW + 1, shade(BRONZE, -24))
-- The straps the frame hangs by, over the shoulders and down the chest
for y = CV + CD, CV + CD + 8 do
  put(FRONT + 1, y, shade(BELT, 4))
  put(FRONT + 6, y, shade(BELT, 4))
end
for x = CU + CD, CU + CD + CW - 1 do if x == FRONT + 1 or x == FRONT + 6 then for y = CV, CV + CD - 1 do put(x, y, BELT) end end end

-- The sleeves: cloth to a dark cuff, the hands bare below it
local SU, SV, SW, SH, SD = 40, 32, 4, 12, 4
box(SU, SV, SW, SH, SD, CLOTH, 16)
dust(SU, SV, SW, SH, SD, 0.2, 17)
for x = SU, SU + 2 * (SW + SD) - 1 do
  put(x, SV + SD + 8, shade(CLOTH_DARK, -8))
  for y = SV + SD + 9, SV + SD + SH - 1 do clear(x, y) end
end

-- The skirt of the coat: to the knee, its hem frayed darker and dust caught in it, open at the top and the hem
local KU, KV, KW, KH, KD = 0, 48, 8, 6, 4
box(KU, KV, KW, KH, KD, CLOTH, 18)
dust(KU, KV, KW, KH, KD, 0.16, 19)
for x = KU, KU + 2 * (KW + KD) - 1 do
  local hem = KV + KD + KH - 1
  put(x, hem, (hash(x, hem, 20) < 0.5) and shade(CLOTH_DARK, -10) or mix(CLOTH_DARK, DUST, 0.3))
  if hash(x, hem - 1, 21) < 0.3 then put(x, hem - 1, shade(CLOTH_DARK, -6)) end
end
-- Its front split up the middle, where the coat's panels part
for y = KV + KD, KV + KD + KH - 1 do put(KU + KD + 4, y, shade(LINING, 4)) end
for y = KV, KV + KD - 1 do for x = KU + KD, KU + KD + 2 * KW - 1 do clear(x, y) end end

-- The frame: dark metal, a thin bronze edge down each rail and along each bar, the break core dim violet between them
box(56, 32, 1, 10, 1, METAL, 22)
for y = 33, 42 do put(57, y, mix(METAL, BRONZE, 0.55)) end
box(24, 48, 5, 1, 1, METAL, 23)
for x = 25, 29 do put(x, 49, mix(METAL, BRONZE, 0.55)) end
box(24, 52, 2, 2, 1, METAL, 24)
put(25, 53, CORE) put(26, 53, shade(CORE, -16)) put(25, 54, shade(CORE, -16)) put(26, 54, shade(CORE, -30))
put(29, 53, shade(CORE, -24)) put(30, 53, shade(CORE, -34)) put(29, 54, shade(CORE, -34)) put(30, 54, shade(CORE, -40))

app.fs.makeAllDirectories(out .. "/entity/shores")
img:saveAs(out .. "/entity/shores/unraised_husk.png")

-- Its glow: the two points in the hollow
local glow = blank(W, H)
for _, at in ipairs({ { FACE_X + 2, FACE_Y + 3 }, { FACE_X + 5, FACE_Y + 3 } }) do
  glow:drawPixel(at[1], at[2], pc.rgba(GLOW[1], GLOW[2], GLOW[3], GLOW_ALPHA))
end
glow:saveAs(out .. "/entity/shores/unraised_husk_glow.png")

-- The egg keeps the Legionary's shape and spots, recoloured: its shades ranked onto a ramp from the hollow's dark to the ash, spotted with cloth and glow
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
local ramp = { HOLLOW, ASH_DARK, ASH, shade(ASH, 16) }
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
      if isSpot(v) then col = (hash(x, y, 7) < 0.7) and CLOTH or GLOW else col = rank[v] end
      egg:drawPixel(x, y, pc.rgba(col[1], col[2], col[3], a))
    end
  end
end
egg:saveAs(out .. "/item/unraised_husk_spawn_egg.png")
