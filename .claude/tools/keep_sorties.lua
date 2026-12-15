-- Draws what a keep's sorties bring: the siege ram, a shed of dark timber on spoked iron-shod wheels under a roof of riveted iron plates, an iron-headed beam
-- hung under it on chains; and the sapper's charge, an iron casing banded in brass with an amber lens and a fuse stub, lit in a glow texture.
-- Run from the repository root:
--   "/c/Program Files (x86)/Steam/steamapps/common/Aseprite/Aseprite.exe" -b [--script-param "out=<folder>"] --script ".claude/tools/keep_sorties.lua"
-- out defaults to src/main/resources/assets/voidheart/textures and gets entity/keep/keep_siege_ram.png, sapper_charge.png and sapper_charge_glow.png.
-- Each box of KeepSiegeRamModel and SapperChargeModel is painted where its texOffs unwraps it: top and bottom side by side, then right, front, left and back
-- in a row. Each --script-param must come before --script.

local OUT = app.params["out"] or "src/main/resources/assets/voidheart/textures"
local pc = app.pixelColor

local function hash(x, y, seed)
  local n = (x * 73856093) ~ (y * 19349663) ~ (seed * 83492791)
  n = (n ~ (n >> 13)) * 1274126177
  return ((n ~ (n >> 16)) & 0xFFFF) / 0xFFFF
end

local function clamp(v) return math.max(0, math.min(255, math.floor(v + 0.5))) end
local function shade(c, d) return { clamp(c[1] + d), clamp(c[2] + d), clamp(c[3] + d) } end
local function hex(s) return { tonumber(s:sub(1, 2), 16), tonumber(s:sub(3, 4), 16), tonumber(s:sub(5, 6), 16) } end

-- The same iron, wood and amber as the keep's engines
local IRON = hex("4A484C")
local IRON_DARK = hex("2E2D32")
local RIVET = hex("8A888E")
local RUST = hex("5C3A28")
local BRASS = hex("96764A")
local WOOD = hex("3E2E22")
local WOOD_DARK = hex("2A1E16")
local WOOD_LIGHT = hex("58432F")
local SOOT = hex("141016")
local SLIT = hex("56381A")
local AMBER = hex("FFB040")
local AMBER_HOT = hex("FFE296")

local function speck(c, r, spread)
  spread = spread or 6
  if r < 0.2 then return shade(c, -spread) elseif r > 0.8 then return shade(c, spread) end
  return c
end

local function painter(W, H, seed)
  local img = Image(W, H, ColorMode.RGB)
  img:clear(pc.rgba(0, 0, 0, 0))
  local p = { img = img }
  function p.put(x, y, c, a)
    if x >= 0 and x < W and y >= 0 and y < H then img:drawPixel(x, y, pc.rgba(c[1], c[2], c[3], a or 255)) end
  end
  function p.get(x, y) local c = img:getPixel(x, y) return { pc.rgbaR(c), pc.rgbaG(c), pc.rgbaB(c) } end
  -- A box's six faces from a material, each upright face lit along its top row and darkened along its bottom
  function p.box(u, v, w, h, d, material, s, plain)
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
      if not plain and name ~= "top" and name ~= "bottom" and fh > 2 then
        for x = 0, fw - 1 do
          p.put(x0 + x, y0, shade(p.get(x0 + x, y0), 10))
          p.put(x0 + x, y0 + fh - 1, shade(p.get(x0 + x, y0 + fh - 1), -12))
        end
      end
    end
  end
  return p
end

-- Timber whose grain runs along a box's length (its depth), bound in iron now and then
local function timber(bandEvery)
  return function(face, x, y, w, h, r)
    local along, across
    if face == "top" or face == "bottom" then along, across = y, x
    elseif face == "right" or face == "left" then along, across = x, y
    else
      -- End grain: rings round the heart
      local cx, cy = (w - 1) / 2, (h - 1) / 2
      local ring = math.floor(math.sqrt((x - cx) ^ 2 + (y - cy) ^ 2) * 1.6)
      return ring % 2 == 0 and WOOD_LIGHT or WOOD
    end
    if bandEvery and along % bandEvery == bandEvery // 2 then return (across == 0) and RIVET or IRON end
    local streak = hash(across, along // 5, 31)
    local base = streak < 0.3 and WOOD_DARK or (streak > 0.85 and WOOD_LIGHT or WOOD)
    if face == "bottom" then base = shade(base, -8) end
    return speck(base, r, 5)
  end
end

-- An upright post: grain up its height, an iron cap at its top
local function post(face, x, y, w, h, r)
  if face == "top" or face == "bottom" then return IRON_DARK end
  if y < 2 then return y == 0 and RIVET or IRON end
  local streak = hash(x, y // 4, 13)
  return speck(streak < 0.3 and WOOD_DARK or WOOD, r, 5)
end

-- A spoked wheel on its flat faces, its iron tyre round the rim and on its tread
local function wheel(face, x, y, w, h, r)
  if face ~= "right" and face ~= "left" then
    if y % 3 == 0 then return RIVET end
    return speck(IRON_DARK, r, 5)
  end
  local cx, cy = (w - 1) / 2, (h - 1) / 2
  local dx, dy = x - cx, y - cy
  local dist = math.sqrt(dx * dx + dy * dy)
  if dist > 5.2 then return SOOT end
  if dist > 4.2 then return speck(IRON, r, 6) end
  if dist < 1.3 then return RIVET end
  if dist < 2 then return IRON_DARK end
  -- Six spokes
  local angle = math.atan(dy, dx)
  local spoke = (angle / (math.pi / 3)) % 1
  if spoke < 0.22 or spoke > 0.78 then return speck(WOOD_LIGHT, r, 5) end
  return SOOT
end

-- Riveted iron plates in lames along the roof's run, rust bled from the odd rivet; planks under it
local function roof(face, x, y, w, h, r)
  if face == "bottom" then
    if x % 4 == 3 then return WOOD_DARK end
    return speck(WOOD, r, 4)
  end
  if face == "top" then
    local lame = y % 10
    if lame == 9 then return IRON_DARK end
    if lame == 0 then
      if x % 4 == 1 then return RIVET end
      return shade(IRON, 12)
    end
    if lame == 1 and x % 4 == 1 and hash(x, y, 3) > 0.7 then return RUST end
    -- Rain has run down the plates from the ridge
    if x > w - 3 then return shade(IRON, -10) end
    if r > 0.96 then return RUST end
    return speck(IRON, r, 5)
  end
  return x % 10 == 0 and RIVET or IRON_DARK
end

-- The ram's iron head: a hood riveted round its face, a boss at its heart
local function head(face, x, y, w, h, r)
  if face == "front" then
    if x == 0 or y == 0 or x == w - 1 or y == h - 1 then return (x + y) % 2 == 0 and RIVET or IRON end
    if (x == 2 or x == 3) and (y == 2 or y == 3) then return shade(IRON, 22) end
    return speck(IRON_DARK, r, 5)
  end
  if face == "top" or face == "bottom" then return speck(IRON, r, 6) end
  if y == 0 or y == h - 1 then return IRON_DARK end
  if r > 0.94 then return RUST end
  return speck(IRON, r, 6)
end

local function ironBand(face, x, y, w, h, r)
  if face == "right" or face == "left" or face == "front" or face == "back" then return (x % 2 == 0) and RIVET or IRON end
  return IRON
end

local function chain(face, x, y, w, h, r)
  if face == "top" or face == "bottom" then return IRON_DARK end
  return (y % 2 == 0) and IRON or IRON_DARK
end

local function ridge(face, x, y, w, h, r)
  if face == "top" then return y % 10 == 0 and RIVET or shade(IRON, 8) end
  return speck(IRON_DARK, r, 5)
end

-- The ram
local ram = painter(256, 128, 5)
ram.box(0, 0, 2, 2, 36, timber(12), 1, true)
ram.box(106, 0, 2, 16, 2, post, 2)
ram.box(80, 0, 2, 10, 10, wheel, 3, true)
ram.box(0, 40, 2, 2, 40, ridge, 4, true)
ram.box(0, 84, 15, 1, 38, roof, 5, true)
ram.box(116, 0, 1, 10, 1, chain, 6, true)
ram.box(110, 84, 4, 4, 40, timber(nil), 7)
ram.box(122, 0, 6, 6, 6, head, 8)
ram.box(146, 0, 4, 4, 1, ironBand, 9, true)
ram.img:saveAs(OUT .. "/entity/keep/keep_siege_ram.png")

-- The sapper's charge: dark iron casing with brass corners, banded in brass, its lens dark amber
local function casing(face, x, y, w, h, r)
  if face == "top" then
    if x == 0 or y == 0 or x == w - 1 or y == h - 1 then return BRASS end
    return speck(IRON_DARK, r, 5)
  end
  if face == "bottom" then return SOOT end
  if (x == 0 or x == w - 1) and (y == 0 or y == h - 1) then return BRASS end
  if face == "front" and y == h // 2 and (x == 0 or x == w - 1) then return RIVET end
  if r > 0.93 then return SOOT end
  return speck(IRON_DARK, r, 6)
end
local function band(face, x, y, w, h, r)
  return (x % 3 == 1) and shade(BRASS, 18) or BRASS
end
local function lens(face, x, y, w, h, r)
  if face == "front" then return (x + y) % 2 == 0 and SLIT or shade(SLIT, 14) end
  return IRON
end
local function fuse(face, x, y, w, h, r)
  if face == "top" then return shade(SLIT, 20) end
  return y == 0 and shade(SLIT, 10) or hex("3A3228")
end

local charge = painter(32, 32, 11)
charge.box(0, 0, 6, 7, 4, casing, 1)
charge.box(0, 12, 6, 1, 4, band, 2, true)
charge.box(22, 0, 2, 2, 1, lens, 3, true)
charge.box(22, 4, 1, 2, 1, fuse, 4, true)
charge.img:saveAs(OUT .. "/entity/keep/sapper_charge.png")

-- Its glow: the lens and the fuse's tip, nothing else
local glow = painter(32, 32, 12)
local function clear() return nil end
local lensFront = { x = 22 + 1, y = 0 + 1 }
for y = 0, 1 do
  for x = 0, 1 do
    glow.put(lensFront.x + x, lensFront.y + y, (x + y) % 2 == 0 and AMBER or AMBER_HOT)
  end
end
-- The fuse's top face and the top row of its sides
glow.put(22 + 1, 4, AMBER_HOT)
for _, x in ipairs({ 22, 22 + 1, 22 + 2, 22 + 3 }) do glow.put(x, 4 + 1, AMBER) end
glow.img:saveAs(OUT .. "/entity/keep/sapper_charge_glow.png")
