-- Draws a keep's wyvern: a riveted iron hull on a dark iron keel and ribs, a plated neck to a blunt head with amber eyes and a sooted snout, a lower jaw on
-- a furnace throat, a jointed tail and its iron vane, iron legs with steel talons, and canvas wings on iron spars and battens, the canvas patched, stitched
-- in panels and ragged along its trailing edge. Its eyes and its throat each get a glow texture, lit by WyvernRender through eyes layers, with every texel
-- they don't light left clear. Also draws its spawn egg.
-- Run from the repository root:
--   "/c/Program Files (x86)/Steam/steamapps/common/Aseprite/Aseprite.exe" -b [--script-param "out=<folder>"] --script ".claude/tools/wyvern_textures.lua"
-- out defaults to src/main/resources/assets/voidheart/textures and gets entity/keep/wyvern.png, wyvern_eyes.png, wyvern_throat.png and
-- item/wyvern_spawn_egg.png. Each box of WyvernModel is painted where its texOffs unwraps it: top and bottom side by side, then right, front, left and back
-- in a row. Boxes a fraction wide are painted to the next whole texel. A flat canvas sheet shows only its top, whose first row is its trailing edge.

local OUT = app.params["out"] or "src/main/resources/assets/voidheart/textures"
local pc = app.pixelColor
local W, H = 256, 128

local function hash(x, y, seed)
  local n = (x * 73856093) ~ (y * 19349663) ~ (seed * 83492791)
  n = (n ~ (n >> 13)) * 1274126177
  return ((n ~ (n >> 16)) & 0xFFFF) / 0xFFFF
end

local function clamp(v) return math.max(0, math.min(255, math.floor(v + 0.5))) end
local function shade(c, d) return { clamp(c[1] + d), clamp(c[2] + d), clamp(c[3] + d) } end
local function hex(s) return { tonumber(s:sub(1, 2), 16), tonumber(s:sub(3, 4), 16), tonumber(s:sub(5, 6), 16) } end

-- The lost world's iron, as the keep's troops and engines
local IRON = hex("4A484C")
local IRON_DARK = hex("2E2D32")
local IRON_DEEP = hex("1F1E23")
local RIVET = hex("8A888E")
local RUST = hex("5C3A28")
local RUST_DARK = hex("432A1D")
local BRASS = hex("96764A")
local STEEL = hex("8E949A")
local EDGE = hex("C8CED2")
local LEATHER = hex("3A2A20")
local LEATHER_LIGHT = hex("4E3A2C")
-- Its canvas, sackcloth gone grey with soot, patched with a darker cloth
local CANVAS = hex("5E5548")
local CANVAS_DARK = hex("463F36")
local CANVAS_PATCH = hex("3E3A3A")
local STITCH = hex("2C2722")
-- The furnace: soot, a dark ember and the void fire at its heart
local SOOT = hex("141016")
local EMBER = hex("3A1C5C")
local VIOLET = hex("8A3DF0")
local VIOLET_HOT = hex("D9C8FF")
local SOCKET = hex("56381A")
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
  function p.clear(x, y) img:drawPixel(x, y, pc.rgba(0, 0, 0, 0)) end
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

-- The frame's iron: dark, a brass collar at each joint
local function spar(face, x, y, w, h, r)
  local along = (face == "top" or face == "bottom") and y or x
  if face == "front" or face == "back" then return speck(IRON_DEEP, r, 4) end
  if along % 7 == 3 then return r > 0.5 and BRASS or shade(BRASS, -14) end
  return speck(IRON_DARK, r, 5)
end

-- Riveted plate: lames of a few texels, a rivet at the start of each seam every few texels, rust bled down from a rivet now and then
local function plate(lame, every)
  return function(face, x, y, w, h, r)
    if face == "bottom" then return speck(IRON_DARK, r, 5) end
    if face == "top" then
      if x % every == 0 and y % lame == 1 then return RIVET end
      if y % lame == 0 then return IRON_DARK end
      return speck(shade(IRON, 6), r, 5)
    end
    local row = y % lame
    if row == lame - 1 and y < h - 1 then return IRON_DARK end
    if row == 0 and y > 0 then
      if x % every == 1 then return RIVET end
      return shade(IRON, 12)
    end
    -- Rust runs down from the rivet above it
    if x % every == 1 and r > 0.7 then return RUST end
    if r > 0.97 then return RUST_DARK end
    if r < 0.06 then return shade(IRON, -14) end
    return speck(IRON, r, 5)
  end
end

local hull = plate(4, 5)
local neckPlate = plate(3, 3)
local tailPlate = plate(3, 4)

local function trimmed(face, x, y, w, h, r)
  if face ~= "top" and face ~= "bottom" and (y == 0 or x == 0 or x == w - 1) then return BRASS end
  return plate(2, 3)(face, x, y, w, h, r)
end

local function saddle(face, x, y, w, h, r)
  if face == "top" then
    if x == 0 or x == w - 1 or y == 0 or y == h - 1 then return BRASS end
    if (x + y) % 5 == 0 then return LEATHER end
    return speck(LEATHER_LIGHT, r, 5)
  end
  if face == "bottom" then return IRON_DARK end
  return speck(LEATHER, r, 4)
end

local function ridge(face, x, y, w, h, r)
  if face == "top" then
    if y % 3 == 1 then return RIVET end
    return speck(shade(IRON, 8), r, 5)
  end
  return plate(3, 3)(face, x, y, w, h, r)
end

local function darkIron(face, x, y, w, h, r) return speck(IRON_DARK, r, 5) end

local function fin(face, x, y, w, h, r)
  if face == "top" then return EDGE end
  return speck(IRON_DARK, r, 5)
end

-- The head: plate, an eye socket either side high on its front, the snout under them sooted round a grille, and the roof of its mouth an ember
local function head(face, x, y, w, h, r)
  if face == "bottom" then
    if (x + y) % 3 == 0 then return SOOT end
    return speck(EMBER, r, 6)
  end
  if face == "front" then
    if y == 1 and (x == 1 or x == w - 2) then return SOCKET end
    if y >= 3 then
      if y == h - 1 then return SOOT end
      if x % 2 == 1 and y >= 4 then return IRON_DEEP end
      return speck(shade(SOOT, 18), r, 5)
    end
  end
  return plate(3, 4)(face, x, y, w, h, r)
end

-- The jaw: plate outside, a row of iron teeth along its front's top, and inside it the throat's grate over the fire
local function jaw(face, x, y, w, h, r)
  if face == "top" then
    if x == 0 or x == w - 1 then return IRON_DARK end
    if y % 2 == 0 then return SOOT end
    return speck(EMBER, r, 6)
  end
  if face == "front" and y == 0 then return x % 2 == 0 and STEEL or IRON_DEEP end
  return plate(2, 3)(face, x, y, w, h, r)
end

local function talons(face, x, y, w, h, r)
  if face == "front" then return (x % 2 == 0) and EDGE or STEEL end
  if face == "bottom" then return IRON_DEEP end
  return speck(STEEL, r, 6)
end

-- Canvas in panels stitched across the span, a darker patch here and there, ragged along the trailing edge between the battens
local function canvas(battens, seed)
  return function(face, x, y, w, h, r)
    if face ~= "top" then return CANVAS_DARK end
    local depth = y
    -- Notched in from the trailing edge, deepest midway between battens
    local nearest = 99
    for _, b in ipairs(battens) do nearest = math.min(nearest, math.abs(x - b)) end
    local notch = math.min(3, nearest // 2)
    if depth < notch then return nil end
    if depth == notch and hash(x, y, seed) > 0.55 then return nil end
    if x % 7 == 0 then return STITCH end
    local patch = hash(x // 5, y // 4, seed + 3)
    if patch > 0.86 then
      if x % 5 == 0 or y % 4 == 0 then return STITCH end
      return speck(CANVAS_PATCH, r, 4)
    end
    if y == h - 1 then return shade(CANVAS, 10) end
    return speck(patch < 0.3 and shade(CANVAS, -6) or CANVAS, r, 5)
  end
end

local function wyvern()
  local img = new()
  local eyes = new()
  local throat = new()
  local p = painter(img, 91)
  local e = painter(eyes, 92)
  local t = painter(throat, 93)

  -- The frame
  p.box(104, 0, 2, 2, 28, spar, 1)
  p.box(72, 22, 13, 1, 1, spar, 2)
  p.box(100, 22, 1, 9, 1, spar, 3)
  p.box(224, 0, 2, 2, 13, spar, 4)
  p.box(0, 52, 16, 2, 2, spar, 5)
  p.box(48, 52, 18, 1, 1, spar, 6)
  p.box(104, 52, 1, 1, 13, spar, 7)
  p.box(134, 52, 1, 1, 15, spar, 8)
  p.box(168, 52, 1, 1, 12, spar, 9)

  -- The plating
  p.box(0, 0, 14, 12, 22, hull, 10)
  p.box(190, 36, 3, 4, 6, trimmed, 11)
  p.box(72, 0, 8, 1, 7, saddle, 12)
  p.box(72, 8, 3, 3, 10, ridge, 13)
  p.box(188, 0, 6, 6, 12, neckPlate, 14)
  local h = p.box(0, 36, 8, 7, 9, head, 15)
  local j = p.box(34, 36, 7, 2, 7, jaw, 16)
  p.box(62, 36, 1, 2, 5, fin, 17)
  p.box(74, 36, 6, 5, 11, tailPlate, 18)
  p.box(108, 36, 4, 4, 11, tailPlate, 19)
  p.box(138, 36, 0, 6, 7, function(face, x, y, w, h2, r)
    if face == "right" then
      if y == 0 or x == w - 1 then return BRASS end
      if x % 3 == 1 and y % 2 == 1 then return RIVET end
      return speck(IRON_DARK, r, 5)
    end
    return IRON_DARK
  end, 20)
  p.box(152, 36, 3, 6, 3, plate(2, 3), 21)
  p.box(164, 36, 2, 5, 2, darkIron, 22)
  p.box(172, 36, 4, 2, 5, talons, 23)

  -- The canvas, its battens seven and thirteen texels out on the inner sheet and six and twelve on the outer
  for _, sheet in ipairs({ { 0, 70, 16, 14, { 7, 13 }, 31 }, { 72, 70, 18, 16, { 6, 12 }, 37 } }) do
    local u, v, w, d, battens, seed = sheet[1], sheet[2], sheet[3], sheet[4], sheet[5], sheet[6]
    local material = canvas(battens, seed)
    for y = 0, d - 1 do
      for x = 0, w - 1 do
        local c = material("top", x, y, w, d, hash(u + d + x, v + y, seed))
        if c then p.put(u + d + x, v + y, c) else p.clear(u + d + x, v + y) end
      end
    end
  end

  -- The eyes: amber, hotter at their middles, set in their sockets on the head's front
  for _, x in ipairs({ 1, h.front.w - 2 }) do
    e.put(h.front.x + x, h.front.y + 1, AMBER_HOT)
    e.put(h.front.x + x, h.front.y + 2, AMBER, 160)
  end

  -- The throat: the roof of its mouth and the grate in its jaw, void fire showing between the soot
  for y = 0, h.bottom.h - 1 do
    for x = 0, h.bottom.w - 1 do
      if (x + y) % 3 ~= 0 then
        local deep = y >= h.bottom.h - 3
        t.put(h.bottom.x + x, h.bottom.y + y, deep and VIOLET_HOT or VIOLET, deep and 255 or 170)
      end
    end
  end
  for y = 0, j.top.h - 1 do
    for x = 1, j.top.w - 2 do
      if y % 2 == 1 then t.put(j.top.x + x, j.top.y + y, (x >= 2 and x <= j.top.w - 3) and VIOLET_HOT or VIOLET, 220) end
    end
  end
  -- And a glimmer through the grille of its snout
  for y = 4, h.front.h - 2 do
    for x = 0, h.front.w - 1 do
      if x % 2 == 1 then t.put(h.front.x + x, h.front.y + y, VIOLET, 140) end
    end
  end
  return img, eyes, throat
end

-- A spawn egg: the plate's iron spotted with canvas, an amber fleck for an eye
local function egg()
  local img = Image(16, 16, ColorMode.RGB)
  img:clear(pc.rgba(0, 0, 0, 0))
  local cx, cy = 7.5, 8.5
  for y = 0, 15 do
    for x = 0, 15 do
      local dx, dy = (x - cx) / 6.2, (y - cy) / (y < cy and 7.6 or 6.6)
      local d = dx * dx + dy * dy
      if d <= 1 then
        local c = IRON
        if hash(x // 2, y // 2, 404) > 0.68 then c = CANVAS end
        if d > 0.72 then c = shade(c, -18) end
        if x - y > 4 and d < 0.6 then c = shade(c, 10) end
        img:drawPixel(x, y, pc.rgba(c[1], c[2], c[3], 255))
      end
    end
  end
  img:drawPixel(5, 6, pc.rgba(AMBER[1], AMBER[2], AMBER[3], 255))
  img:drawPixel(10, 6, pc.rgba(AMBER[1], AMBER[2], AMBER[3], 255))
  return img
end

local img, eyes, throat = wyvern()
img:saveAs(OUT .. "/entity/keep/wyvern.png")
eyes:saveAs(OUT .. "/entity/keep/wyvern_eyes.png")
throat:saveAs(OUT .. "/entity/keep/wyvern_throat.png")
egg():saveAs(OUT .. "/item/wyvern_spawn_egg.png")
print("wyvern written to " .. OUT)
