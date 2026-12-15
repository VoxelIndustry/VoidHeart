-- Draws a keep's engines: the ballista, a voidstone turntable under an iron post, a long stock of dark wood bound in iron with its winch, iron arms, a
-- cord and the bolt in its groove; and the void-fire turret, a voidstone drum with iron cheeks and a column under a riveted iron head with a furnace maw, amber slits
-- either side of it, lit with the maw's violet in a glow texture. The ballista's bolt in flight is drawn from the same texture.
-- Run from the repository root:
--   "/c/Program Files (x86)/Steam/steamapps/common/Aseprite/Aseprite.exe" -b [--script-param "out=<folder>"] --script ".claude/tools/keep_engines.lua"
-- out defaults to src/main/resources/assets/voidheart/textures and gets entity/keep/keep_ballista.png, keep_turret.png and keep_turret_glow.png.
-- Each box of KeepBallistaModel, KeepTurretModel and BallistaBoltRender is painted where its texOffs unwraps it: top and bottom side by side, then right,
-- front, left and back in a row. Boxes a fraction wide are painted to the next whole texel. Each --script-param must come before --script.

local OUT = app.params["out"] or "src/main/resources/assets/voidheart/textures"
local pc = app.pixelColor
local W, H = 128, 64

local function hash(x, y, seed)
  local n = (x * 73856093) ~ (y * 19349663) ~ (seed * 83492791)
  n = (n ~ (n >> 13)) * 1274126177
  return ((n ~ (n >> 16)) & 0xFFFF) / 0xFFFF
end

local function clamp(v) return math.max(0, math.min(255, math.floor(v + 0.5))) end
local function shade(c, d) return { clamp(c[1] + d), clamp(c[2] + d), clamp(c[3] + d) } end
local function hex(s) return { tonumber(s:sub(1, 2), 16), tonumber(s:sub(3, 4), 16), tonumber(s:sub(5, 6), 16) } end

-- Voidstone, as the keep's masonry
local STONE = hex("37303A")
local STONE_DARK = hex("261B29")
local STONE_LIGHT = hex("3E3C45")
-- The lost world's iron, as the troops' plate
local IRON = hex("4A484C")
local IRON_DARK = hex("2E2D32")
local RIVET = hex("8A888E")
local RUST = hex("5C3A28")
local BRASS = hex("96764A")
local STEEL = hex("8E949A")
local EDGE = hex("C8CED2")
local WOOD = hex("3E2E22")
local WOOD_DARK = hex("2A1E16")
local WOOD_LIGHT = hex("58432F")
local CORD = hex("4A4236")
-- The furnace maw: soot, a dark ring and the violet at its heart
local SOOT = hex("141016")
local MAW = hex("3A1C5C")
local VIOLET = hex("8A3DF0")
local VIOLET_HOT = hex("D9C8FF")
local SLIT = hex("56381A")
local AMBER = hex("FFB040")
local AMBER_HOT = hex("FFE296")

local function new()
  local img = Image(W, H, ColorMode.RGB)
  img:clear(pc.rgba(0, 0, 0, 0))
  return img
end

local function speck(c, r, spread)
  spread = spread or 6
  if r < 0.2 then return shade(c, -spread) elseif r > 0.8 then return shade(c, spread) end
  return c
end

local function painter(img, seed)
  local p = {}
  function p.put(x, y, c, a)
    if x >= 0 and x < W and y >= 0 and y < H then img:drawPixel(x, y, pc.rgba(c[1], c[2], c[3], a or 255)) end
  end
  function p.get(x, y) local c = img:getPixel(x, y) return { pc.rgbaR(c), pc.rgbaG(c), pc.rgbaB(c) } end
  -- A box's six faces from a material, each upright face lit along its top row and darkened along its bottom
  function p.box(u, v, w, h, d, material, s)
    w, h, d = math.ceil(w), math.ceil(h), math.ceil(d)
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
      if name ~= "top" and name ~= "bottom" and fh > 1 then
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

-- Voidstone in courses two texels high, its joints offset course by course, the odd brick a shade apart
local function voidstone(face, x, y, w, h, r)
  if face == "top" or face == "bottom" then
    if (x % 7 == 0) or (y % 7 == 0) then return STONE_DARK end
    return speck(face == "top" and STONE_LIGHT or STONE, r, 5)
  end
  local course = y // 2
  if y % 2 == 1 and y < h - 1 then return STONE_DARK end
  if (x + course * 3) % 6 == 0 then return STONE_DARK end
  local brick = hash((x + course * 3) // 6, course, 7)
  local base = brick < 0.25 and shade(STONE, -5) or (brick > 0.8 and STONE_LIGHT or STONE)
  return speck(base, r, 4)
end

-- Plate in lames, riveted at the ends, rust bled from a rivet now and then
local function plate(lame, trim)
  return function(face, x, y, w, h, r)
    if face == "top" or face == "bottom" then return speck(face == "top" and shade(IRON, 8) or IRON_DARK, r) end
    local row = y % lame
    if row == lame - 1 and y < h - 1 then return IRON_DARK end
    if row == 0 and y > 0 then
      if (x == 0 or x == w - 1) and w > 2 then return RIVET end
      return shade(IRON, 12)
    end
    if trim and (x == 0 or x == w - 1) then return BRASS end
    if r > 0.97 then return RUST end
    if r < 0.06 then return shade(IRON, -14) end
    return speck(IRON, r, 5)
  end
end

local function darkIron(face, x, y, w, h, r) return speck(IRON_DARK, r, 5) end
local function cord(face, x, y, w, h, r) return speck(CORD, r, 4) end
local function steel(face, x, y, w, h, r)
  if face == "front" then return EDGE end
  return speck(STEEL, r, 6)
end

-- The stock: dark wood with its grain along the stock, bound in iron every few texels, the groove down its top
local function stock(face, x, y, w, h, r)
  if face == "top" then
    if x == w // 2 - 1 or x == w // 2 then return WOOD_DARK end
    if y % 8 == 3 then return IRON end
    return speck(WOOD, r, 5)
  end
  if face == "bottom" then return speck(WOOD_DARK, r, 4) end
  if face == "right" or face == "left" then
    if x % 8 == 3 then return y == 0 and RIVET or IRON end
    if (y + x // 5) % 3 == 0 and r < 0.4 then return WOOD_DARK end
    return speck(WOOD, r, 5)
  end
  -- The ends, an iron cap
  return speck(IRON, r, 4)
end

local function shaft(face, x, y, w, h, r)
  if (x + y) % 6 == 0 then return WOOD end
  return speck(WOOD_LIGHT, r, 5)
end

local function winch(face, x, y, w, h, r)
  if face == "front" or face == "back" or face == "top" or face == "bottom" then
    if x == 0 or x == w - 1 then return BRASS end
    if x % 2 == 0 then return IRON_DARK end
  end
  return speck(IRON, r, 5)
end

local function ballista()
  local img = new()
  local p = painter(img, 31)
  p.box(0, 0, 14, 4, 14, voidstone, 1)
  p.box(56, 0, 3, 12, 3, plate(4, false), 2)
  p.box(0, 20, 4, 3, 24, stock, 3)
  p.box(72, 0, 10, 2, 2, plate(5, false), 4)
  p.box(56, 18, 24, 1, 1, cord, 5)
  p.box(60, 24, 1, 1, 18, shaft, 6)
  p.box(100, 24, 2, 2, 3, steel, 7)
  p.box(60, 44, 8, 3, 3, winch, 8)
  p.box(84, 44, 3, 0.8, 3, darkIron, 9)
  p.box(84, 50, 0.8, 3, 3, darkIron, 10)
  return img
end

-- The turret's head: riveted plate, an amber slit either side of the maw on its front
local function head(face, x, y, w, h, r)
  local base = plate(3, false)(face, x, y, w, h, r)
  if face == "front" and y == 3 and (x == 1 or x == 2 or x == w - 2 or x == w - 3) then return SLIT end
  if face == "front" and (y >= h - 2) then return shade(SOOT, 8) end
  return base
end

-- The maw: soot round a dark ring, the violet at its heart
local function snout(face, x, y, w, h, r)
  if face == "front" then
    local cx, cy = (w - 1) / 2, (h - 1) / 2
    local d = math.max(math.abs(x - cx), math.abs(y - cy))
    if d < 1 then return VIOLET end
    if d < 2 then return MAW end
    return SOOT
  end
  if face == "top" then return speck(shade(IRON, 6), r) end
  if x == 0 or x == w - 1 then return RIVET end
  return speck(shade(SOOT, 22), r, 5)
end

local function turret()
  local img = new()
  local glow = new()
  local p = painter(img, 57)
  local g = painter(glow, 58)
  p.box(0, 0, 14, 3, 14, voidstone, 1)
  p.box(56, 0, 1.5, 10.5, 6, plate(3, true), 2)
  local h = p.box(0, 20, 9.8, 9, 11, head, 3)
  local s = p.box(44, 20, 6, 6, 4, snout, 4)
  p.box(66, 20, 2, 2, 8, darkIron, 5)
  p.box(88, 0, 4, 8, 4, plate(2, false), 6)
  -- Lit through the glow layer: the slits amber, brighter at their middles, and the maw's heart violet over a dim ring
  for _, x in ipairs({ 1, 2, h.front.w - 3, h.front.w - 2 }) do
    local hot = (x == 2 or x == h.front.w - 3)
    g.put(h.front.x + x, h.front.y + 3, hot and AMBER_HOT or AMBER)
  end
  local cx, cy = (s.front.w - 1) / 2, (s.front.h - 1) / 2
  for y = 0, s.front.h - 1 do
    for x = 0, s.front.w - 1 do
      local d = math.max(math.abs(x - cx), math.abs(y - cy))
      if d < 1 then g.put(s.front.x + x, s.front.y + y, VIOLET_HOT)
      elseif d < 2 then g.put(s.front.x + x, s.front.y + y, VIOLET, 150) end
    end
  end
  return img, glow
end

ballista():saveAs(OUT .. "/entity/keep/keep_ballista.png")
local img, glow = turret()
img:saveAs(OUT .. "/entity/keep/keep_turret.png")
glow:saveAs(OUT .. "/entity/keep/keep_turret_glow.png")
print("keep engines written to " .. OUT)
