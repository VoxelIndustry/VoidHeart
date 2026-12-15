-- Draws a keep's army: the Fallen Guard, Hallebardier and Knight, a Fallen's skull and thin limbs inside the worn, riveted plate of the lost world,
-- a tabard of its dark cloth front and back, and one texture of each's helm slit, lit amber, for its glow layer, a second of the slit burning
-- white-hot and bled over the plate round it for the Apostle's fervour; and their spawn eggs.
-- Run from the repository root:
--   "/c/Program Files (x86)/Steam/steamapps/common/Aseprite/Aseprite.exe" -b [--script-param "out=<folder>"] --script ".claude/tools/keep_troops.lua"
-- out defaults to src/main/resources/assets/voidheart/textures and gets entity/keep/<rank>.png, entity/keep/<rank>_glow.png,
-- entity/keep/<rank>_fervent.png and
-- item/<rank>_spawn_egg.png. Each box of FallenSoldierModel is painted where its texOffs unwraps it: top and bottom side by side, then right, front,
-- left and back in a row. Only the tabard, a flat plate, may hold clear texels; the glow textures are clear but for the slits.
-- Each --script-param must come before --script, or the script runs without it.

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

-- The Fallen's bone, the grey of their stone skulls
local BONE = hex("4A4852")
local SOCKET = hex("120E14")
-- The lost world's plate: worn iron, darker in its joints, rivets catching the light, rust where it has bled, and a brass edge on an officer's
local IRON = hex("4A484C")
local IRON_DARK = hex("2E2D32")
local RIVET = hex("8A888E")
local RUST = hex("5C3A28")
local BRASS = hex("96764A")
-- Steel kept bright along the edge
local STEEL = hex("8E949A")
local EDGE = hex("C8CED2")
-- Its cloth, as the atelier's velvet, gone dull; a padded coat of quilted linen; wood
local CLOTH = hex("4A1A2E")
local CLOTH_LIGHT = hex("5C2238")
local CLOTH_DARK = hex("2E1020")
local COAT = hex("5A4E42")
local COAT_DARK = hex("3E342C")
local WOOD = hex("4A3828")
local WOOD_DARK = hex("33261C")
local ROBE = hex("2A2430")
-- The slit: dark amber in the plate, and the light behind it
local SLIT = hex("56381A")
local AMBER = hex("FFB040")
local AMBER_HOT = hex("FFE296")
-- Fervour's light: the slit white-hot, bleeding a row up and down in amber
local FERVENT_HOT = hex("FFF6D8")

local function new()
  local img = Image(W, H, ColorMode.RGB)
  img:clear(pc.rgba(0, 0, 0, 0))
  return img
end

local function painter(img, seed)
  local p = {}
  function p.put(x, y, c) if x >= 0 and x < W and y >= 0 and y < H then img:drawPixel(x, y, pc.rgba(c[1], c[2], c[3], 255)) end end
  function p.clear(x, y) img:drawPixel(x, y, pc.rgba(0, 0, 0, 0)) end
  function p.get(x, y) local c = img:getPixel(x, y) return { pc.rgbaR(c), pc.rgbaG(c), pc.rgbaB(c) } end
  -- Speckled: about two texels in five a shade up or down
  function p.fill(x0, y0, w, h, c, s, spread)
    spread = spread or 6
    for y = y0, y0 + h - 1 do
      for x = x0, x0 + w - 1 do
        local r = hash(x, y, seed + (s or 0))
        local d = 0
        if r < 0.2 then d = -spread elseif r > 0.8 then d = spread end
        p.put(x, y, shade(c, d))
      end
    end
  end
  -- A box's six faces from a material, each upright face lit along its top row and darkened along its bottom
  function p.box(u, v, w, h, d, material, s)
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

-- Materials, each giving a colour for a texel of a face from its place and a random number
local function speck(c, r, spread)
  spread = spread or 6
  if r < 0.2 then return shade(c, -spread) elseif r > 0.8 then return shade(c, spread) end
  return c
end

-- Plate in lames: a dark joint every few rows, the row under it lit, a rivet at each end of a lame, and rare rust bled down from a rivet
local function plate(lame, trim)
  return function(face, x, y, w, h, r)
    if face == "top" or face == "bottom" then return speck(face == "top" and shade(IRON, 8) or IRON_DARK, r) end
    local row = y % lame
    if row == lame - 1 and y < h - 1 then return IRON_DARK end
    if row == 0 and y > 0 then
      if (x == 0 or x == w - 1) and w > 2 then return RIVET end
      return shade(IRON, 12)
    end
    if trim and (x == 0 or x == w - 1) and face == "front" then return BRASS end
    if r > 0.97 then return RUST end
    if r < 0.06 then return shade(IRON, -14) end
    return speck(IRON, r, 5)
  end
end

local function bone(face, x, y, w, h, r) return speck(face == "bottom" and shade(BONE, -14) or BONE, r, 7) end
local function robe(face, x, y, w, h, r) return speck(ROBE, r, 5) end
local function wood(face, x, y, w, h, r)
  if (x + y * 3) % 5 == 0 and r < 0.5 then return WOOD_DARK end
  return speck(WOOD, r, 5)
end
local function steel(face, x, y, w, h, r)
  if face == "front" or face == "back" then
    if x == 0 then return EDGE end
  end
  return speck(STEEL, r, 6)
end
-- Quilted linen: a diamond of seams
local function coat(face, x, y, w, h, r)
  if face == "top" or face == "bottom" then return speck(COAT_DARK, r) end
  if (x + y) % 4 == 0 or (x - y) % 4 == 0 then return COAT_DARK end
  return speck(COAT, r, 5)
end
local function cloth(face, x, y, w, h, r) return speck(CLOTH, r, 5) end

-- The skull's face, on the front of its head: sockets, a nose and two rows of teeth
local function skullFace(p, rect)
  local x0, y0 = rect.x, rect.y
  for _, s in ipairs({ { 1, 3 }, { 2, 3 }, { 1, 4 }, { 2, 4 }, { 5, 3 }, { 6, 3 }, { 5, 4 }, { 6, 4 }, { 3, 5 }, { 4, 5 } }) do
    p.put(x0 + s[1], y0 + s[2], SOCKET)
  end
  for x = 2, 5 do
    p.put(x0 + x, y0 + 6, x % 2 == 0 and shade(BONE, 18) or SOCKET)
  end
end

-- A slit across a helm's front at a row, dark amber, its light in the glow texture, and in the fervent one burning white-hot, its light
-- bled a row up and down short of its ends
local function slit(p, glow, rect, row, x0, x1, bar, fervent)
  for x = x0, x1 do
    if not (bar and x == bar) then
      p.put(rect.x + x, rect.y + row, SLIT)
      glow.put(rect.x + x, rect.y + row, (x == x0 or x == x1) and AMBER or AMBER_HOT)
      fervent.put(rect.x + x, rect.y + row, (x == x0 or x == x1) and AMBER_HOT or FERVENT_HOT)
    end
    if x > x0 and x < x1 then
      fervent.put(rect.x + x, rect.y + row - 1, AMBER)
      fervent.put(rect.x + x, rect.y + row + 1, AMBER)
    end
  end
  fervent.put(rect.x + x0 - 1, rect.y + row, AMBER)
  fervent.put(rect.x + x1 + 1, rect.y + row, AMBER)
end

-- A tabard, front and back alike, its hem ragged
local function tabard(p, u, v, seed)
  for side = 0, 1 do
    local x0 = u + side * 6
    for y = 0, 14 do
      for x = 0, 5 do
        local r = hash(x0 + x, v + y, seed)
        local c = speck(CLOTH, r, 5)
        if x == 0 or x == 5 then c = CLOTH_DARK end
        if y == 0 then c = CLOTH_LIGHT end
        -- A pale band across the breast, all the lost world's soldiers alike
        if y == 3 or y == 4 then c = shade(CLOTH_LIGHT, 14) end
        p.put(x0 + x, v + y, c)
        if y >= 13 and hash(x0 + x, v + y, seed + 9) < (y == 14 and 0.55 or 0.25) then p.clear(x0 + x, v + y) end
      end
    end
  end
end

-- A limb: dark cloth over thin bone, the bone showing at the wrist
local function arm(face, x, y, w, h, r)
  if face == "bottom" or (face ~= "top" and y >= h - 3) then return speck(BONE, r, 6) end
  return speck(ROBE, r, 5)
end
local function leg(face, x, y, w, h, r)
  -- Iron sabatons over the feet
  if face == "bottom" then return IRON_DARK end
  if face ~= "top" and y >= h - 3 then
    if y == h - 3 then return shade(IRON, 12) end
    return speck(IRON, r, 5)
  end
  return speck(ROBE, r, 5)
end

local function figure(p)
  local head = p.box(0, 0, 8, 8, 8, bone, 1)
  skullFace(p, head.front)
  p.box(0, 16, 8, 12, 4, robe, 2)
  p.box(64, 16, 3, 12, 3, arm, 3)
  p.box(0, 32, 4, 12, 4, leg, 4)
end

local RANKS = {
  hallebardier = function(p, glow, fervent)
    local helm = p.box(32, 0, 9, 5, 9, plate(3, false), 10)
    slit(p, glow, helm.front, 3, 1, 7, nil, fervent)
    p.box(68, 0, 7, 1, 3, plate(4, false), 11)
    p.box(24, 16, 9, 13, 5, coat, 12)
    p.box(76, 16, 4, 7, 4, coat, 13)
    p.box(124, 0, 1, 30, 1, wood, 14)
    p.box(88, 0, 1, 5, 4, steel, 15)
    p.box(98, 0, 1, 2, 2, steel, 16)
    p.box(104, 0, 1, 3, 1, steel, 17)
  end,
  guard = function(p, glow, fervent)
    local helm = p.box(32, 0, 9, 8, 9, plate(4, false), 20)
    slit(p, glow, helm.front, 2, 1, 7, nil, fervent)
    local snout = p.box(68, 0, 5, 4, 2, plate(5, false), 21)
    -- Breaths through the snout
    for _, h in ipairs({ { 1, 1 }, { 3, 1 }, { 2, 2 }, { 1, 3 }, { 3, 3 } }) do p.put(snout.front.x + h[1], snout.front.y + h[2], IRON_DARK) end
    local breast = p.box(24, 16, 9, 9, 5, plate(3, false), 22)
    for y = 0, breast.front.h - 2 do p.put(breast.front.x + 4, breast.front.y + y, shade(IRON, 16)) end
    p.box(76, 16, 5, 4, 5, plate(2, false), 23)
    p.box(88, 0, 1, 3, 1, wood, 24)
    p.box(92, 0, 5, 1, 1, plate(9, false), 25)
    p.box(104, 0, 1, 8, 2, steel, 26)
    p.box(110, 0, 1, 1, 1, steel, 27)
    -- The tower shield: the cloth's field on its face, iron round its rim and down its middle, planks behind
    local shield = p.box(36, 36, 10, 17, 1, function(face, x, y, w, h, r)
      if face == "front" then
        if x == 0 or x == w - 1 or y == 0 or y == h - 1 then return (y == 0 or x == 0) and shade(IRON, 10) or IRON_DARK end
        if x == 4 or x == 5 then return y % 4 == 2 and RIVET or IRON end
        if y == 3 or y == 4 then return shade(CLOTH_LIGHT, 14) end
        return speck(CLOTH, r, 5)
      elseif face == "back" then
        return wood(face, x, y, w, h, r)
      end
      return speck(IRON_DARK, r, 4)
    end, 28)
    p.box(58, 36, 3, 3, 1, plate(9, false), 29)
  end,
  knight = function(p, glow, fervent)
    local helm = p.box(32, 0, 9, 9, 9, plate(5, true), 30)
    slit(p, glow, helm.front, 3, 1, 7, 4, fervent)
    for _, h in ipairs({ { 6, 6 }, { 7, 6 }, { 6, 7 }, { 7, 7 } }) do p.put(helm.front.x + h[1], helm.front.y + h[2], IRON_DARK) end
    -- The crest, a ridge of the cloth stood on the crown
    p.box(68, 0, 1, 3, 7, function(face, x, y, w, h, r)
      if face == "bottom" then return CLOTH_DARK end
      if y == 0 or face == "top" then return CLOTH_LIGHT end
      return speck(CLOTH, r, 6)
    end, 31)
    local breast = p.box(24, 16, 9, 10, 5, plate(3, true), 32)
    for y = 0, breast.front.h - 2 do p.put(breast.front.x + 4, breast.front.y + y, shade(IRON, 16)) end
    p.box(76, 16, 5, 4, 5, plate(2, true), 33)
    p.box(96, 16, 4, 5, 4, plate(3, false), 34)
    p.box(16, 32, 4, 7, 5, plate(3, false), 35)
    p.box(88, 0, 1, 4, 1, wood, 36)
    p.box(92, 0, 7, 1, 1, function(face, x, y, w, h, r) return speck(BRASS, r, 6) end, 37)
    p.box(108, 0, 1, 14, 2, steel, 38)
    p.box(114, 0, 1, 1, 1, steel, 39)
    -- The lance it couches on a wyvern: a long wooden shaft, an iron vamplate edged in brass round the fist and a steel head
    p.box(124, 0, 1, 30, 1, wood, 41)
    p.box(92, 4, 4, 2, 4, function(face, x, y, w, h, r)
      if face ~= "top" and face ~= "bottom" then return y == 0 and BRASS or speck(IRON, r, 5) end
      if x == 0 or y == 0 or x == w - 1 or y == h - 1 then return BRASS end
      return speck(IRON_DARK, r, 5)
    end, 42)
    p.box(118, 0, 1, 3, 1, steel, 43)
    p.box(36, 36, 7, 10, 1, function(face, x, y, w, h, r)
      if face == "front" then
        if x == 0 or x == w - 1 or y == 0 then return BRASS end
        if y == h - 1 then return (x >= 2 and x <= w - 3) and BRASS or CLOTH_DARK end
        -- A pale chevron
        if y - 2 == math.abs(x - 3) or y - 3 == math.abs(x - 3) then return shade(CLOTH_LIGHT, 14) end
        return speck(CLOTH, r, 5)
      elseif face == "back" then
        return wood(face, x, y, w, h, r)
      end
      return speck(IRON_DARK, r, 4)
    end, 40)
  end,
}

-- A spawn egg: an egg of the plate's iron spotted with the cloth, and an amber fleck
local function egg(seed)
  local img = Image(16, 16, ColorMode.RGB)
  img:clear(pc.rgba(0, 0, 0, 0))
  for y = 0, 15 do
    for x = 0, 15 do
      local dx, dy = (x - 7.5) / 5.2, (y - 8.6) / 6.6
      if y < 8 then dy = (y - 8.6) / 7.2 end
      local d = dx * dx + dy * dy
      if d <= 1 then
        local c = d > 0.78 and IRON_DARK or speck(IRON, hash(x, y, seed), 6)
        if d <= 0.78 and hash(x // 2, y // 2, seed + 5) > 0.72 then c = CLOTH end
        if x < 6 and y < 7 and d < 0.5 then c = shade(c, 16) end
        img:drawPixel(x, y, pc.rgba(c[1], c[2], c[3], 255))
      end
    end
  end
  img:drawPixel(8, 9, pc.rgba(AMBER[1], AMBER[2], AMBER[3], 255))
  return img
end

local seeds = { guard = 101, hallebardier = 202, knight = 303 }
for name, paint in pairs(RANKS) do
  local img = new()
  local glowImg = new()
  local p = painter(img, seeds[name])
  local glow = painter(glowImg, seeds[name])
  local ferventImg = new()
  local fervent = painter(ferventImg, seeds[name])
  figure(p)
  tabard(p, 52, 16, seeds[name] + 7)
  paint(p, glow, fervent)
  img:saveAs(OUT .. "/entity/keep/fallen_" .. name .. ".png")
  glowImg:saveAs(OUT .. "/entity/keep/fallen_" .. name .. "_glow.png")
  ferventImg:saveAs(OUT .. "/entity/keep/fallen_" .. name .. "_fervent.png")
  egg(seeds[name]):saveAs(OUT .. "/item/fallen_" .. name .. "_spawn_egg.png")
end
