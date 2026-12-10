-- Draws the Crier, the Warren's warden, its trophy bell-mouth and the Deafened icon.
--   entity/crier.png          128x128 skin: voidstone plates on a hunched frame, a brass bell-mouth spotted with verdigris, leather bellows on its back
--   entity/crier_glow.png     always lit: a faint violet deep in its throat
--   entity/crier_cry.png      its throat burning violet and the bellows' seams lit, from its first breath until the cry leaves it
--   block/crier_bell.png      the trophy's hammered brass, mapped by where each face lies in the block
--   block/crier_bell_mouth.png  the trophy's mouth, dark in its throat; block/crier_bell_mouth_lit.png the same, powered, lit violet
--   item/crier_spawn_egg.png
--   gui/sprites/mob_effect/deafened.png
-- The boxes follow CrierModel's texOffs; faces are laid out as on a skin: top, bottom, then right, front, left, back.
--
-- Run from the repository root:
--   Aseprite.exe -b --script-param "out=src/main/resources/assets/voidheart/textures" --script .claude/tools/crier_textures.lua

local out = app.params["out"] or "src/main/resources/assets/voidheart/textures"
local pc = app.pixelColor

local function hex(s)
  return pc.rgba(tonumber(s:sub(2, 3), 16), tonumber(s:sub(4, 5), 16), tonumber(s:sub(6, 7), 16), 255)
end

local function hash(x, y, salt)
  local h = (x * 374761393 + y * 668265263 + (salt or 0) * 2147483647) % 4294967296
  h = ((h ~ (h >> 13)) * 1274126177) % 4294967296
  return (h ~ (h >> 16)) % 1000 / 1000
end

local function load(path)
  local sprite = app.open(path)
  local img = Image(sprite.width, sprite.height, ColorMode.RGB)
  img:drawSprite(sprite, 1)
  sprite:close()
  return img
end

-- Ramps, dark to light
local PLATE = { hex("#261B29"), hex("#2D262F"), hex("#312C38"), hex("#37303A"), hex("#3E3C45"), hex("#45464B") }
local BRASS = { hex("#4E3A1C"), hex("#6A5026"), hex("#866630"), hex("#A07E3A"), hex("#B8964A"), hex("#D0B062") }
local VERDIGRIS = { hex("#3A5A4C"), hex("#4E7464") }
local LEATHER = { hex("#24171A"), hex("#33201F"), hex("#432B26"), hex("#55372E") }
local DARK = hex("#130D0E")
local SEAM = hex("#1B1017")
-- Violet, as the beholder's eye
local EMBER = { pc.rgba(0x2D, 0x1A, 0x4A, 255), pc.rgba(0x3E, 0x22, 0x6A, 255) }
local CRY = { hex("#5B22A8"), hex("#8A3DF0"), hex("#BFA9E8"), hex("#D9C8FF") }

local function shade(color, steps)
  local r, g, b = pc.rgbaR(color), pc.rgbaG(color), pc.rgbaB(color)
  local f = 1 + 0.14 * steps
  local function c(v) return math.max(0, math.min(255, math.floor(v * f + 0.5))) end
  return pc.rgba(c(r), c(g), c(b), 255)
end

local function pick(ramp, x, y, salt, base)
  -- Two pixels in five a shade up or down the ramp
  local n = hash(x, y, salt)
  local i = base
  if n < 0.2 then i = i - 1 elseif n > 0.8 then i = i + 1 end
  return ramp[math.max(1, math.min(#ramp, i))]
end

-- Brass hammered and spotted with verdigris here and there
local function brass(salt, base)
  return function(px, py)
    if hash(px, py, salt + 500) < 0.035 then return VERDIGRIS[hash(px, py, salt + 501) < 0.5 and 1 or 2] end
    return pick(BRASS, px, py, salt, base or 4)
  end
end

local function canvas(w, h)
  local img = Image(w, h or w, ColorMode.RGB)
  img:clear(pc.rgba(0, 0, 0, 0))
  return img
end

local skin = canvas(128)
local glow = canvas(128)
local cry = canvas(128)

-- One face: fill(px, py, lx, ly, w, h) gives the colour at face-local (lx, ly), then an upright face's top row is lit and its bottom one darkened
local function face(x, y, w, h, fill, upright)
  for ly = 0, h - 1 do
    for lx = 0, w - 1 do
      local color = fill(x + lx, y + ly, lx, ly, w, h)
      if upright and h > 2 then
        if ly == 0 then color = shade(color, 1) elseif ly == h - 1 then color = shade(color, -1) end
      end
      skin:drawPixel(x + lx, y + ly, color)
    end
  end
end

-- Calls each(x, y, lx, ly, w, h, kind) on every face of a box at texOffs (u, v) sized (w, h, d)
local function faces(u, v, w, h, d, each)
  local list = {
    { u + d, v, w, d, "top" }, { u + d + w, v, w, d, "bottom" },
    { u, v + d, d, h, "side" }, { u + d, v + d, w, h, "front" }, { u + d + w, v + d, d, h, "side" }, { u + d + w + d, v + d, w, h, "back" },
  }
  for _, f in ipairs(list) do
    for ly = 0, f[4] - 1 do
      for lx = 0, f[3] - 1 do
        each(f[1] + lx, f[2] + ly, lx, ly, f[3], f[4], f[5])
      end
    end
  end
end

local function box(u, v, w, h, d, fills)
  face(u + d, v, w, d, fills.top, false)
  face(u + d + w, v, w, d, fills.bottom or fills.top, false)
  face(u, v + d, d, h, fills.side, true)
  face(u + d, v + d, w, h, fills.front or fills.side, true)
  face(u + d + w, v + d, d, h, fills.side, true)
  face(u + d + w + d, v + d, w, h, fills.back or fills.side, true)
end

local function plate(salt, base)
  return function(px, py) return pick(PLATE, px, py, salt, base or 3) end
end

-- Torso: plates in courses parted by seams, a brass band across the chest where the bell's neck seats, rivets at the shoulders
local function torsoFill(salt, rivets)
  return function(px, py, lx, ly, w, h)
    if ly == 4 or ly == 9 then return SEAM end
    if ly == 1 then return brass(salt, 3)(px, py) end
    if rivets and ly == 2 and (lx == 1 or lx == w - 2) then return BRASS[5] end
    return pick(PLATE, px, py, salt, ly < 4 and 4 or 3)
  end
end
box(0, 0, 10, 13, 7, {
  top = function(px, py, lx, ly, w, h)
    -- The neck's seat: a dark socket in a brass collar
    if lx >= 3 and lx <= 6 and ly >= 1 and ly <= 4 then return DARK end
    if lx >= 2 and lx <= 7 and ly >= 0 and ly <= 5 then return brass(1, 3)(px, py) end
    return pick(PLATE, px, py, 2, 4)
  end,
  bottom = plate(3, 1),
  side = torsoFill(4, false),
  front = function(px, py, lx, ly, w, h)
    -- A grille of breath slots low on its chest
    if ly >= 6 and ly <= 7 and lx >= 2 and lx <= 7 and lx % 2 == 0 then return DARK end
    return torsoFill(5, true)(px, py, lx, ly, w, h)
  end,
  back = function(px, py, lx, ly, w, h)
    -- The bellows' mounting: two brass straps across the back
    if ly == 2 or ly == 10 then return brass(6, 3)(px, py) end
    return torsoFill(7, false)(px, py, lx, ly, w, h)
  end,
})

-- Pelvis: dark plates under a brass rim
box(36, 0, 8, 4, 6, {
  top = plate(11, 2), bottom = plate(12, 1),
  side = function(px, py, lx, ly)
    if ly == 0 then return BRASS[3] end
    return pick(PLATE, px, py, 13, 2)
  end,
})

-- Bellows: leather pleats between brass boards; the board faces out the back, the pleats fold at its sides, top and bottom
local function pleat(px, py, lx, ly, w, h, across)
  local fold = across and lx or ly
  if fold % 3 == 0 then return LEATHER[1] end
  if fold % 3 == 1 then return pick(LEATHER, px, py, 21, 4) end
  return pick(LEATHER, px, py, 22, 3)
end
box(64, 0, 7, 9, 3, {
  top = function(px, py, lx, ly, w, h) return pleat(px, py, lx, ly, w, h, false) end,
  side = function(px, py, lx, ly, w, h) return pleat(px, py, lx, ly, w, h, true) end,
  front = plate(23, 1),
  back = function(px, py, lx, ly, w, h)
    -- The board: brass, its edge darker, a dark nozzle near its foot
    local edge = math.min(lx, ly, w - 1 - lx, h - 1 - ly)
    if lx == 3 and ly >= h - 3 and ly <= h - 2 then return DARK end
    if edge == 0 then return BRASS[2] end
    return brass(24, 4)(px, py)
  end,
})
faces(64, 0, 7, 9, 3, function(x, y, lx, ly, w, h, kind)
  if kind == "side" and lx % 3 == 0 then cry:drawPixel(x, y, CRY[1]) end
  if kind == "top" or kind == "bottom" then
    if ly % 3 == 0 then cry:drawPixel(x, y, CRY[1]) end
  end
end)

-- Neck: dark plates ringed with brass
box(108, 0, 4, 3, 4, {
  top = plate(31, 2), bottom = plate(32, 1),
  side = function(px, py, lx, ly) return ly == 1 and BRASS[3] or pick(PLATE, px, py, 33, 3) end,
})

-- Throat: a brass tube, banded where it meets the flare
box(88, 0, 5, 5, 5, {
  top = brass(41, 4), bottom = brass(42, 3),
  side = function(px, py, lx, ly, w, h)
    if lx == 0 then return BRASS[2] end
    return brass(43, 4)(px, py)
  end,
  front = function() return DARK end,
  back = function(px, py, lx, ly, w, h)
    local edge = math.min(lx, ly, w - 1 - lx, h - 1 - ly)
    return edge == 0 and BRASS[3] or PLATE[2]
  end,
})

-- Flare: brass widening to the rim; its front is the mouth seen through the rim, darkening into the throat
local function ring(lx, ly, w, h)
  return math.min(lx, ly, w - 1 - lx, h - 1 - ly)
end
box(0, 22, 8, 8, 3, {
  top = brass(51, 4), bottom = brass(52, 3),
  side = function(px, py, lx, ly, w, h)
    if lx == w - 1 then return BRASS[3] end
    return brass(53, 4)(px, py)
  end,
  front = function(px, py, lx, ly, w, h)
    local r = ring(lx, ly, w, h)
    if r == 0 then return BRASS[2] end
    if r == 1 then return BRASS[1] end
    if r == 2 then return SEAM end
    return DARK
  end,
  back = function(px, py, lx, ly, w, h)
    if ring(lx, ly, w, h) == 0 then return BRASS[3] end
    return brass(54, 4)(px, py)
  end,
})
faces(0, 22, 8, 8, 3, function(x, y, lx, ly, w, h, kind)
  if kind ~= "front" then return end
  local r = ring(lx, ly, w, h)
  if r == 3 then glow:drawPixel(x, y, EMBER[2]) elseif r == 2 then glow:drawPixel(x, y, EMBER[1]) end
  if r >= 1 then cry:drawPixel(x, y, CRY[r + 1] or CRY[4]) end
end)

-- Rim: heavy brass bars, riveted, their mouth-facing edge bright where the cry wears it
local function rimFill(salt)
  return function(px, py, lx, ly, w, h)
    if (lx + ly) % 4 == 1 and hash(lx, ly, salt) < 0.5 then return BRASS[6] end
    return brass(salt, 5)(px, py)
  end
end
box(24, 22, 11, 2, 2, { top = rimFill(61), bottom = brass(62, 3), side = brass(63, 4), front = rimFill(64), back = brass(65, 3) })
box(52, 22, 2, 7, 2, { top = brass(66, 4), side = brass(67, 4), front = rimFill(68), back = brass(69, 3) })

-- Pauldrons: brass domes with a rivet ring and verdigris in the seams
box(64, 22, 5, 4, 5, {
  top = function(px, py, lx, ly, w, h)
    if ring(lx, ly, w, h) == 0 and (lx + ly) % 2 == 0 then return BRASS[6] end
    return brass(71, 4)(px, py)
  end,
  bottom = plate(72, 1),
  side = function(px, py, lx, ly, w, h)
    if ly == h - 1 then return VERDIGRIS[1] end
    return brass(73, 4)(px, py)
  end,
})

-- Arms: a plate upper arm, a dark elbow, a long plate forearm
local function armFill(salt)
  return function(px, py, lx, ly)
    if ly == 6 then return SEAM end
    if ly == 7 then return lx == 1 and BRASS[5] or PLATE[1] end
    return pick(PLATE, px, py, salt, ly < 6 and 4 or 3)
  end
end
box(0, 36, 3, 14, 3, { top = plate(81, 3), bottom = plate(82, 1), side = armFill(83), front = armFill(84), back = armFill(85) })

-- Hands: dark, knuckled, a brass knuckle plate
box(14, 36, 4, 3, 4, {
  top = plate(91, 2), bottom = function() return PLATE[1] end,
  side = function(px, py, lx, ly, w, h)
    if ly == 0 then return BRASS[3] end
    if ly == h - 1 and lx % 2 == 1 then return DARK end
    return pick(PLATE, px, py, 92, 2)
  end,
})
-- Claws: dark iron, brass-tipped
box(32, 36, 1, 4, 1, {
  top = function() return PLATE[2] end, bottom = function() return BRASS[5] end,
  side = function(px, py, lx, ly, w, h) return ly == h - 1 and BRASS[4] or PLATE[ly < 2 and 3 or 2] end,
})

-- Legs: short thick plates, a dark knee, a brass band at the shin
local function legFill(salt)
  return function(px, py, lx, ly)
    if ly == 4 then return SEAM end
    if ly == 7 then return brass(salt, 3)(px, py) end
    return pick(PLATE, px, py, salt, ly < 4 and 4 or 3)
  end
end
box(0, 56, 4, 10, 4, { top = plate(101, 3), bottom = plate(102, 1), side = legFill(103), front = legFill(104), back = legFill(105) })
-- Feet: broad dark sabatons with a brass toe
box(18, 56, 5, 2, 6, {
  top = function(px, py, lx, ly) return ly == 0 and BRASS[4] or pick(PLATE, px, py, 111, 3) end,
  bottom = function() return PLATE[1] end,
  side = function(px, py) return pick(PLATE, px, py, 112, 2) end,
  front = function(px, py, lx, ly) return ly == 0 and BRASS[4] or PLATE[2] end,
})

skin:saveAs(out .. "/entity/crier.png")
glow:saveAs(out .. "/entity/crier_glow.png")
cry:saveAs(out .. "/entity/crier_cry.png")

-- The trophy's brass: hammered, rivet rows at a few heights, verdigris speckled through it
local brassSheet = canvas(16)
for y = 0, 15 do
  for x = 0, 15 do
    local c = brass(121, 4)(x, y)
    if (y == 2 or y == 13) and x % 3 == 1 then c = BRASS[6] end
    if y == 3 or y == 14 then c = shade(c, -1) end
    brassSheet:drawPixel(x, y, c)
  end
end
brassSheet:saveAs(out .. "/block/crier_bell.png")

-- The trophy's mouth: on the rim's north face, which takes pixels (2..13, 1..12); a brass ring two wide round a mouth darkening into the throat
local function mouth(lit)
  local img = brassSheet:clone()
  for y = 1, 12 do
    for x = 2, 13 do
      local r = math.min(x - 2, y - 1, 13 - x, 12 - y)
      local c
      if r == 0 then c = brass(131, 5)(x, y)
      elseif r == 1 then c = BRASS[3]
      elseif r == 2 then c = lit and CRY[1] or BRASS[1]
      elseif r == 3 then c = lit and CRY[2] or SEAM
      elseif r == 4 then c = lit and CRY[3] or DARK
      else c = lit and CRY[4] or DARK end
      img:drawPixel(x, y, c)
    end
  end
  return img
end
mouth(false):saveAs(out .. "/block/crier_bell_mouth.png")
mouth(true):saveAs(out .. "/block/crier_bell_mouth_lit.png")

-- Spawn egg: the Dragoon's egg in the Warren's colours, plates spotted with brass and a violet glint
local egg = load(out .. "/item/kernacian_dragoon_spawn_egg.png")
local recolour = {
  [hex("#37303A")] = hex("#37303A"),
  [hex("#1A1420")] = hex("#2D262F"),
  [hex("#261B29")] = hex("#A07E3A"),
  [hex("#8A3DF0")] = hex("#BFA9E8"),
}
for it in egg:pixels() do
  local v = it()
  if pc.rgbaA(v) > 0 then
    local key = pc.rgba(pc.rgbaR(v), pc.rgbaG(v), pc.rgbaB(v), 255)
    if recolour[key] then it(recolour[key]) end
  end
end
egg:saveAs(out .. "/item/crier_spawn_egg.png")

-- Deafened: a bell-mouth seen side on, its sound broken off into jagged ringing, dark-outlined as the other icons are
local icon = canvas(18)
local OUTLINE = hex("#1B1017")
local function put(x, y, c) if x >= 0 and x < 18 and y >= 0 and y < 18 then icon:drawPixel(x, y, c) end end
-- The horn: a tube from the left widening into a flare at x 8
for x = 1, 8 do
  local half = x <= 4 and 1 or (x - 3)
  for y = 9 - half, 9 + half - 1 do
    local edge = y == 9 - half or y == 9 + half - 1
    put(x, y, edge and BRASS[2] or (y < 9 and BRASS[5] or BRASS[4]))
  end
end
for y = 4, 13 do put(9, y, BRASS[6]) end
-- Ringing: a whole arc by the mouth, a second broken off in the middle, as the sound is
for _, p in ipairs({ { 11, 6 }, { 12, 7 }, { 12, 8 }, { 12, 9 }, { 12, 10 }, { 11, 11 } }) do put(p[1], p[2], CRY[3]) end
for _, p in ipairs({ { 13, 3 }, { 14, 4 }, { 15, 5 }, { 15, 6 }, { 15, 11 }, { 15, 12 }, { 14, 13 }, { 13, 14 } }) do put(p[1], p[2], CRY[2]) end
-- Outline everything drawn
local drawn = {}
for y = 0, 17 do for x = 0, 17 do drawn[y * 18 + x] = pc.rgbaA(icon:getPixel(x, y)) > 0 end end
for y = 0, 17 do
  for x = 0, 17 do
    if not drawn[y * 18 + x] then
      local near = false
      for _, d in ipairs({ { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) do
        local nx, ny = x + d[1], y + d[2]
        if nx >= 0 and nx < 18 and ny >= 0 and ny < 18 and drawn[ny * 18 + nx] then near = true end
      end
      if near then icon:drawPixel(x, y, OUTLINE) end
    end
  end
end
icon:saveAs(out .. "/gui/sprites/mob_effect/deafened.png")
print("crier textures written to " .. out)
