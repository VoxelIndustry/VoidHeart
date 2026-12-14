-- Draws the Apostle: the Fallen Bishop's robe, arms, feet and crozier, its gem turned amber, under a deep hood of the keep's dull velvet, its
-- opening edged in brass thread and its inside dark, holding a crown of five yellowed skulls; and its glow layer, clear but for the gem and the
-- speaking face's eyes, which are a plane of their own, clear on the skin; and its spawn egg.
-- Run from the repository root:
--   "/c/Program Files (x86)/Steam/steamapps/common/Aseprite/Aseprite.exe" -b [--script-param "out=<folder>"] --script ".claude/tools/apostle_texture.lua"
-- out defaults to src/main/resources/assets/voidheart/textures and gets entity/keep/apostle.png, entity/keep/apostle_glow.png and
-- item/apostle_spawn_egg.png. The body is copied from entity/fallen_bishop.png at the texOffs ApostleModel shares with FallenBishopModel, so
-- rerun it after changing the Bishop. Each new box is painted where its texOffs unwraps it: top and bottom side by side, then right, front,
-- left and back in a row. Each --script-param must come before --script, or the script runs without it.

local OUT = app.params["out"] or "src/main/resources/assets/voidheart/textures"
local SRC = "src/main/resources/assets/voidheart/textures/entity/"
local pc = app.pixelColor
local W, H = 128, 128

local function hash(x, y, seed)
  local n = (x * 73856093) ~ (y * 19349663) ~ (seed * 83492791)
  n = (n ~ (n >> 13)) * 1274126177
  return ((n ~ (n >> 16)) & 0xFFFF) / 0xFFFF
end

local function clamp(v) return math.max(0, math.min(255, math.floor(v + 0.5))) end
local function shade(c, d) return { clamp(c[1] + d), clamp(c[2] + d), clamp(c[3] + d) } end
local function hex(s) return { tonumber(s:sub(1, 2), 16), tonumber(s:sub(3, 4), 16), tonumber(s:sub(5, 6), 16) } end

-- Old bone gone yellow, its cracks and sockets
local BONE = hex("8A8070")
local BONE_DARK = hex("5E5648")
local CRACK = hex("3A3228")
local SOCKET = hex("120E14")
-- The keep's velvet, as the troops' tabards, dark inside the hood, and the brass thread edging its opening
local CLOTH = hex("4A1A2E")
local CLOTH_LIGHT = hex("5C2238")
local CLOTH_DARK = hex("2E1020")
local INSIDE = hex("170A10")
local BRASS = hex("96764A")
-- The keep's amber, for the gem and the eyes
local AMBER_DARK = hex("56381A")
local AMBER = hex("FFB040")
local AMBER_HOT = hex("FFE296")

-- The Bishop's boxes the Apostle shares, as texture rectangles: robe, skirt, hem strip, arm, forearm, hand, finger, shoulder, foot, crozier
local SHARED = {
  { 0, 14, 44, 12 }, { 44, 20, 36, 20 }, { 0, 26, 44, 25 }, { 80, 20, 4, 6 },
  { 88, 20, 20, 17 }, { 108, 20, 8, 12 }, { 116, 20, 12, 5 }, { 116, 25, 4, 4 }, { 64, 40, 28, 11 }, { 44, 40, 16, 7 },
  { 0, 70, 8, 35 }, { 8, 70, 12, 5 }, { 20, 70, 8, 6 }, { 28, 70, 14, 4 }, { 42, 70, 8, 6 }, { 50, 70, 12, 6 },
}

local function load(path)
  local sprite = app.open(path)
  local img = Image(sprite.width, sprite.height, ColorMode.RGB)
  img:drawSprite(sprite, 1)
  sprite:close()
  return img
end

local function new()
  local img = Image(W, H, ColorMode.RGB)
  img:clear(pc.rgba(0, 0, 0, 0))
  return img
end

local function painter(img, seed)
  local p = {}
  function p.put(x, y, c) if x >= 0 and x < W and y >= 0 and y < H then img:drawPixel(x, y, pc.rgba(c[1], c[2], c[3], 255)) end end
  function p.get(x, y) local c = img:getPixel(x, y) return { pc.rgbaR(c), pc.rgbaG(c), pc.rgbaB(c) } end
  -- A box's six faces from a material, each upright face lit along its top row and darkened along its bottom, unless the material says not to
  function p.box(u, v, w, h, d, material, s, flat)
    local faces = {
      { "top", u + d, v, w, d }, { "bottom", u + d + w, v, w, d },
      { "right", u, v + d, d, h }, { "front", u + d, v + d, w, h }, { "left", u + d + w, v + d, d, h }, { "back", u + d + w + d, v + d, w, h },
    }
    for i, f in ipairs(faces) do
      local name, x0, y0, fw, fh = f[1], f[2], f[3], f[4], f[5]
      for y = 0, fh - 1 do
        for x = 0, fw - 1 do
          p.put(x0 + x, y0 + y, material(name, x, y, fw, fh, hash(x0 + x, y0 + y, seed + (s or 0) + i)))
        end
      end
      if not flat and name ~= "top" and name ~= "bottom" and fh > 2 then
        for x = 0, fw - 1 do
          p.put(x0 + x, y0, shade(p.get(x0 + x, y0), 10))
          p.put(x0 + x, y0 + fh - 1, shade(p.get(x0 + x, y0 + fh - 1), -12))
        end
      end
    end
    local rect = {}
    for _, f in ipairs(faces) do rect[f[1]] = { x = f[2], y = f[3], w = f[4], h = f[5] } end
    return rect
  end
  return p
end

local function speck(c, r, spread)
  spread = spread or 6
  if r < 0.2 then return shade(c, -spread) elseif r > 0.8 then return shade(c, spread) end
  return c
end

-- Velvet hanging in folds: a darker crease every few columns, wandering a little, and rare worn spots of the lighter nap
local function velvet(base, x, y, r, seed)
  local fold = (x + (hash(0, y // 3, seed) > 0.5 and 1 or 0)) % 4
  if fold == 0 then return shade(base, -8) end
  if fold == 1 and r > 0.7 then return shade(base, 6) end
  if r > 0.96 then return shade(CLOTH_LIGHT, 4) end
  return speck(base, r, 4)
end

-- Inside the hood, darker the deeper
local function inside(x, y, h, r)
  local c = INSIDE
  if y < 2 then c = shade(CLOTH_DARK, -6) end
  return speck(c, r, 3)
end

local function bone(face, x, y, w, h, r)
  if face == "bottom" then return speck(BONE_DARK, r, 5) end
  if face == "top" and r > 0.9 then return CRACK end
  if r < 0.06 then return BONE_DARK end
  return speck(BONE, r, 7)
end

local function egg(seed)
  local img = Image(16, 16, ColorMode.RGB)
  img:clear(pc.rgba(0, 0, 0, 0))
  for y = 0, 15 do
    for x = 0, 15 do
      local dx, dy = (x - 7.5) / 5.2, (y - 8.6) / 6.6
      if y < 8 then dy = (y - 8.6) / 7.2 end
      local d = dx * dx + dy * dy
      if d <= 1 then
        local c = d > 0.78 and CLOTH_DARK or speck(CLOTH, hash(x, y, seed), 6)
        if d <= 0.78 and hash(x // 2, y // 2, seed + 5) > 0.7 then c = speck(BONE, hash(x, y, seed + 9), 8) end
        if x < 6 and y < 7 and d < 0.5 then c = shade(c, 14) end
        img:drawPixel(x, y, pc.rgba(c[1], c[2], c[3], 255))
      end
    end
  end
  img:drawPixel(7, 9, pc.rgba(AMBER[1], AMBER[2], AMBER[3], 255))
  img:drawPixel(9, 9, pc.rgba(AMBER[1], AMBER[2], AMBER[3], 255))
  return img
end

local SEED = 404
local bishop = load(SRC .. "fallen_bishop.png")
local bishopGlow = load(SRC .. "fallen_bishop_glow.png")
local img = new()
local glowImg = new()
local p = painter(img, SEED)
local glow = painter(glowImg, SEED)

-- The shared body, the crozier's teal turned to the keep's amber: dark amber on the skin, the light in the glow
for _, rect in ipairs(SHARED) do
  for y = rect[2], rect[2] + rect[4] - 1 do
    for x = rect[1], rect[1] + rect[3] - 1 do
      local c = bishop:getPixel(x, y)
      if pc.rgbaA(c) > 0 then
        local col = { pc.rgbaR(c), pc.rgbaG(c), pc.rgbaB(c) }
        if col[2] > col[1] + 60 then col = AMBER_DARK end
        p.put(x, y, col)
      end
      local g = bishopGlow:getPixel(x, y)
      if pc.rgbaA(g) > 0 then glow.put(x, y, pc.rgbaR(g) > 100 and AMBER_HOT or AMBER) end
    end
  end
end

-- A skull, five times over the crown: sockets two tall either side of a nasal pit, a row of teeth, cracks over the crown
local skull = p.box(0, 0, 5, 5, 4, bone, 1)
for _, s in ipairs({ { 1, 1 }, { 1, 2 }, { 3, 1 }, { 3, 2 }, { 2, 3 } }) do p.put(skull.front.x + s[1], skull.front.y + s[2], SOCKET) end
for x = 0, 4 do p.put(skull.front.x + x, skull.front.y + 4, x % 2 == 0 and shade(BONE, 16) or CRACK) end
p.put(skull.front.x + 2, skull.front.y, CRACK)
-- Its jaw, a row of lower teeth along its front
local jaw = p.box(20, 0, 4, 2, 4, bone, 2, true)
for x = 0, 3 do p.put(jaw.front.x + x, jaw.front.y, x % 2 == 1 and shade(BONE, 16) or CRACK) end
-- The speaking face's eyes, a plane before its sockets: clear on the skin, lit in the glow
for _, e in ipairs({ 0, 2 }) do
  glow.put(36 + e, 0, AMBER_HOT)
  glow.put(36 + e, 1, AMBER)
end

-- The hood: velvet outside, dark inside, brass along the opening
local function hood(innerFaces, edge)
  return function(face, x, y, w, h, r)
    if innerFaces[face] then return inside(x, y, h, r) end
    if edge and edge(face, x, y, w, h) then return (r > 0.85) and shade(BRASS, -18) or BRASS end
    return velvet(CLOTH, x, y, r, SEED)
  end
end
-- Its back, the inside facing forward onto the crown
p.box(44, 0, 18, 10, 1, hood({ front = true }), 10)
-- The drape falling behind the shoulders, ragged in its folds at the hem
p.box(82, 0, 14, 10, 1, function(face, x, y, w, h, r)
  if face == "back" and y >= h - 2 and hash(x, 0, SEED + 3) > 0.55 then return CLOTH_DARK end
  return velvet(face == "front" and CLOTH_DARK or CLOTH, x, y, r, SEED + 1)
end, 11)
-- Its sides, the inner face toward the crown, brass on the opening's own face and the outer and top faces' edges along it, which their
-- unwraps put next to the front
p.box(64, 56, 1, 10, 16, hood({ left = true }, function(face, x, y, w, h)
  return face == "front" or (face == "right" and x == w - 1) or (face == "top" and y == h - 1)
end), 12)
-- Its top, the inside under it, brass along its front
p.box(0, 106, 18, 1, 16, hood({ bottom = true }, function(face, x, y, w, h)
  return face == "front" or (face == "top" and y == h - 1)
end), 13, true)
-- The peak drawn up over the crown
p.box(68, 106, 12, 2, 12, hood({}), 14, true)

img:saveAs(OUT .. "/entity/keep/apostle.png")
glowImg:saveAs(OUT .. "/entity/keep/apostle_glow.png")
egg(SEED):saveAs(OUT .. "/item/apostle_spawn_egg.png")
