-- Draws the Conductor, the Gallery's warden, and its trophy coil.
--   entity/conductor.png          128x128 skin: voidstone plates on a slender frame, thin gilt trim, a copper mast and windings, a lightning-rod staff
--   entity/conductor_glow.png     always lit: its visor, a dim filament wound up its mast, the finial's glint
--   entity/conductor_coil_1..3.png  one winding lit each, for each charge it holds: right shoulder, left shoulder, the one round the mast
--   entity/conductor_flare.png    every winding and the mast blazing, while it plants its staff and the ring runs
--   block/conductor_coil.png      the trophy: a copper winding under a gilt cap and finial; block/conductor_coil_lit.png the same, powered
--   item/conductor_spawn_egg.png
-- The boxes follow ConductorModel's texOffs; faces are laid out as on a skin: top, bottom, then right, front, left, back.
--
-- Run from the repository root:
--   Aseprite.exe -b --script-param "out=src/main/resources/assets/voidheart/textures" --script .claude/tools/conductor_textures.lua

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
local COPPER = { hex("#4A3220"), hex("#6A4A2E"), hex("#7E4A2C"), hex("#8A5638"), hex("#9A6444"), hex("#B48A58") }
local GILT = { hex("#5E4A24"), hex("#7A6230"), hex("#8E7034"), hex("#AE8A44"), hex("#C2A060") }
local DARK = hex("#130D0E")
local SEAM = hex("#1B1017")
-- Lights, as the arc collars draw them
local FILAMENT = { pc.rgba(0x1E, 0x34, 0x52, 255), pc.rgba(0x2C, 0x4C, 0x78, 255) }
local CHARGE = { hex("#5C8CC8"), hex("#8CC4FF"), hex("#CFE8FF") }
local FLARE = { hex("#A8D4FF"), hex("#BFE0FF"), hex("#EAF6FF") }
local VISOR = { hex("#5C8CC8"), hex("#CFE8FF") }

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

local function canvas(size)
  local img = Image(size, size, ColorMode.RGB)
  img:clear(pc.rgba(0, 0, 0, 0))
  return img
end

local skin = canvas(128)
local glow = canvas(128)
local coils = { canvas(128), canvas(128), canvas(128) }
local flare = canvas(128)

-- One face: fill(px, py, lx, ly, w, h) gives the colour at face-local (lx, ly), then an upright face's top row is lit and its bottom one darkened
local function face(x, y, w, h, fill, upright)
  for ly = 0, h - 1 do
    for lx = 0, w - 1 do
      local color = fill(x + lx, y + ly, lx, ly, w, h)
      if upright then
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

-- Torso: a chest plate in three courses parted by seams, rivets at its shoulders, a gilt band at the waist
local function torsoFill(salt, rivets)
  return function(px, py, lx, ly, w, h)
    if ly == 6 or ly == 10 then return SEAM end
    if ly == 12 then return pick(GILT, px, py, salt, 3) end
    if rivets and ly == 3 and (lx == 1 or lx == w - 2) then return GILT[4] end
    return pick(PLATE, px, py, salt, ly < 6 and 4 or 3)
  end
end
box(0, 0, 8, 14, 5, {
  top = plate(1, 2), bottom = plate(2, 1),
  side = torsoFill(3, false),
  front = function(px, py, lx, ly, w, h)
    -- A copper bus down the breastbone, from collar to waist
    if (lx == 3 or lx == 4) and ly >= 2 and ly <= 11 and ly ~= 6 and ly ~= 10 then
      return pick(COPPER, px, py, 4, lx == 3 and 4 or 3)
    end
    return torsoFill(5, true)(px, py, lx, ly, w, h)
  end,
  back = function(px, py, lx, ly, w, h)
    -- The mast's seat: a dark channel down the spine
    if lx == 3 or lx == 4 then return PLATE[1] end
    return torsoFill(6, false)(px, py, lx, ly, w, h)
  end,
})

-- Pelvis: dark plates under a thin gilt rim
box(28, 0, 7, 4, 4, {
  top = plate(11, 2), bottom = plate(12, 1),
  side = function(px, py, lx, ly)
    if ly == 0 then return GILT[3] end
    return pick(PLATE, px, py, 13, 2)
  end,
})

-- Yoke: gilt plates across the shoulders, parted every few pixels
local function yokeFill(salt)
  return function(px, py, lx, ly, w, h)
    if lx % 4 == 3 then return GILT[1] end
    return pick(GILT, px, py, salt, 3)
  end
end
box(52, 0, 11, 2, 6, {
  top = yokeFill(21), bottom = plate(22, 2),
  side = function(px, py, lx, ly) return ly == 1 and GILT[2] or pick(GILT, px, py, 23, 3) end,
  front = yokeFill(24), back = yokeFill(25),
})

-- Mast: copper wound with darker wire every third row; a filament runs up it, its turns glowing faintly
local function mastFill(px, py, lx, ly)
  if ly % 3 == 0 then return COPPER[1] end
  return pick(COPPER, px, py, 31, lx == 0 and 4 or 3)
end
box(88, 0, 2, 28, 2, {
  top = function(px, py) return COPPER[4] end, bottom = function() return COPPER[1] end,
  side = mastFill,
})
faces(88, 0, 2, 28, 2, function(x, y, lx, ly, w, h, kind)
  if kind ~= "top" and kind ~= "bottom" then
    if ly % 3 ~= 0 and lx == (ly // 3) % 2 then glow:drawPixel(x, y, FILAMENT[ly % 3]) end
    flare:drawPixel(x, y, ly % 3 == 0 and FLARE[1] or FLARE[(lx + ly) % 2 + 2])
  else
    flare:drawPixel(x, y, FLARE[2])
  end
end)

-- Finial: a gilt cap with a copper point, glinting
box(98, 0, 3, 3, 3, {
  top = function(px, py, lx, ly) return (lx == 1 and ly == 1) and COPPER[6] or GILT[4] end,
  bottom = function() return GILT[1] end,
  side = function(px, py, lx, ly) return ly == 2 and GILT[2] or pick(GILT, px, py, 41, 4) end,
})
glow:drawPixel(98 + 3 + 1, 0 + 1, VISOR[2])
for _, x in ipairs({ 98 + 1, 98 + 3 + 1, 98 + 6 + 1, 98 + 9 + 1 }) do
  glow:drawPixel(x, 3, FILAMENT[2])
end
faces(98, 0, 3, 3, 3, function(x, y) flare:drawPixel(x, y, FLARE[3]) end)

-- A winding: rims at top and bottom, diagonal turns of wire between; the top and bottom show the turns end-on round a dark core
local function windingFill(salt)
  return function(px, py, lx, ly, w, h)
    if ly == 0 or ly == h - 1 then return COPPER[2] end
    if (lx + ly) % 3 == 0 then return COPPER[1] end
    if hash(lx, ly, salt) < 0.15 then return COPPER[6] end
    return pick(COPPER, px, py, salt, 4)
  end
end
local function windingEnd(px, py, lx, ly, w, h)
  local edge = math.min(lx, ly, w - 1 - lx, h - 1 - ly)
  if edge == 0 then return COPPER[3] end
  if edge == 1 then return COPPER[1] end
  return PLATE[1]
end

-- Lights a winding on an overlay: its turns in the middle, glints brightest, the rims and core dark
local function lightWinding(img, ramp, u, v, w, h, d, salt)
  faces(u, v, w, h, d, function(x, y, lx, ly, fw, fh, kind)
    if kind == "top" or kind == "bottom" then
      if math.min(lx, ly, fw - 1 - lx, fh - 1 - ly) == 0 then img:drawPixel(x, y, ramp[1]) end
      return
    end
    if ly == 0 or ly == fh - 1 then
      img:drawPixel(x, y, ramp[1])
    elseif (lx + ly) % 3 ~= 0 then
      img:drawPixel(x, y, hash(lx, ly, salt) < 0.15 and ramp[3] or ramp[2])
    end
  end)
end

local WINDINGS = { { 14, 40, 5, 5, 5, 51 }, { 14, 52, 5, 5, 5, 52 }, { 28, 10, 4, 5, 4, 53 } }
for i, c in ipairs(WINDINGS) do
  local u, v, w, h, d, salt = table.unpack(c)
  box(u, v, w, h, d, { top = windingEnd, side = windingFill(salt) })
  lightWinding(coils[i], CHARGE, u, v, w, h, d, salt)
  lightWinding(flare, FLARE, u, v, w, h, d, salt)
end

-- Head: a narrow helm, a gilt crest from brow to nape, a visor slit and a grille of breath holes below it
box(0, 20, 6, 7, 6, {
  top = function(px, py, lx, ly)
    if lx == 2 or lx == 3 then return pick(GILT, px, py, 61, 3) end
    return pick(PLATE, px, py, 62, 4)
  end,
  bottom = plate(63, 1),
  side = function(px, py, lx, ly)
    if ly == 3 and (lx == 2 or lx == 3) then return COPPER[4] end
    return pick(PLATE, px, py, 64, 4)
  end,
  front = function(px, py, lx, ly, w, h)
    if ly == 1 then return GILT[3] end
    if ly == 3 and lx >= 1 and lx <= 4 then return DARK end
    if ly == 5 and lx >= 2 and lx <= 3 then return SEAM end
    return pick(PLATE, px, py, 65, 4)
  end,
  back = plate(66, 3),
})
for x = 7, 10 do
  glow:drawPixel(x, 29, (x == 8 or x == 9) and VISOR[2] or VISOR[1])
end

-- Arms: a plate upper arm, a dark elbow with a copper pin, a plate forearm with a gilt cuff
local function armFill(salt)
  return function(px, py, lx, ly)
    if ly == 7 then return SEAM end
    if ly == 8 then return lx == 1 and COPPER[5] or PLATE[1] end
    if ly == 13 then return pick(GILT, px, py, salt, 3) end
    return pick(PLATE, px, py, salt, ly < 7 and 4 or 3)
  end
end
box(0, 40, 3, 16, 3, { top = plate(71, 3), bottom = plate(72, 1), side = armFill(73), front = armFill(74), back = armFill(75) })

-- Hands: dark, knuckled
local function handFill(px, py, lx, ly, w, h)
  if ly == h - 1 and lx % 2 == 1 then return DARK end
  return pick(PLATE, px, py, 81, 2)
end
box(36, 40, 4, 3, 4, { top = plate(82, 2), bottom = function() return PLATE[1] end, side = handFill })

-- Staff: a copper rod banded in gilt, a dark wrapped grip where the hand holds it, a gilt ferrule at its foot
box(112, 0, 1, 42, 1, {
  top = function() return COPPER[4] end, bottom = function() return GILT[2] end,
  side = function(px, py, lx, ly, w, h)
    if ly >= h - 2 then return GILT[3] end
    if ly >= 22 and ly <= 28 then return ly % 2 == 0 and PLATE[1] or PLATE[2] end
    if ly % 8 == 4 then return GILT[4] end
    return pick(COPPER, px, py, 91, 4)
  end,
})
box(98, 8, 4, 1, 1, { top = function() return GILT[4] end, side = function(px, py) return pick(GILT, px, py, 92, 3) end })
box(98, 12, 2, 2, 2, {
  top = function(px, py, lx, ly) return (lx + ly == 0) and COPPER[6] or COPPER[5] end,
  bottom = function() return COPPER[2] end,
  side = function(px, py, lx, ly) return (lx == 0 and ly == 0) and COPPER[6] or COPPER[4] end,
})
faces(98, 12, 2, 2, 2, function(x, y, lx, ly) flare:drawPixel(x, y, FLARE[3]) end)
faces(98, 8, 4, 1, 1, function(x, y) flare:drawPixel(x, y, FLARE[1]) end)

-- Legs: a plate thigh, a dark knee, a shin under the greave
local function legFill(salt)
  return function(px, py, lx, ly)
    if ly == 8 then return SEAM end
    return pick(PLATE, px, py, salt, ly < 8 and 4 or 3)
  end
end
box(0, 64, 3, 17, 3, { top = plate(101, 3), bottom = plate(102, 1), side = legFill(103), front = legFill(104), back = legFill(105) })
-- Greaves: a plate with a ridge down its middle under a gilt rim
box(14, 64, 4, 6, 4, {
  top = function(px, py) return GILT[3] end, bottom = plate(111, 1),
  side = function(px, py, lx, ly)
    if ly == 0 then return GILT[3] end
    return pick(PLATE, px, py, 112, 4)
  end,
  front = function(px, py, lx, ly)
    if ly == 0 then return GILT[3] end
    if lx == 1 or lx == 2 then return pick(PLATE, px, py, 113, 5) end
    return pick(PLATE, px, py, 114, 3)
  end,
})
-- Feet: dark sabatons with a gilt toe
box(32, 64, 4, 2, 6, {
  top = function(px, py, lx, ly) return ly == 0 and GILT[3] or pick(PLATE, px, py, 121, 3) end,
  bottom = function() return PLATE[1] end,
  side = function(px, py, lx, ly) return pick(PLATE, px, py, 122, 2) end,
  front = function(px, py, lx, ly) return ly == 0 and GILT[3] or PLATE[2] end,
})

skin:saveAs(out .. "/entity/conductor.png")
glow:saveAs(out .. "/entity/conductor_glow.png")
for i = 1, 3 do coils[i]:saveAs(out .. "/entity/conductor_coil_" .. i .. ".png") end
flare:saveAs(out .. "/entity/conductor_flare.png")

-- The trophy: one 16x16 sheet the block model maps by patches. Winding side (0,0)-(8,9), winding top (8,0)-(16,8), cap side (0,9)-(6,10),
-- cap top (0,10)-(6,16), rod side (6,9)-(8,12), rod top (8,8)-(10,10); the rest is voidstone, so the sheet stays opaque.
local polished = load(out .. "/block/voidstone_polished.png")
local function trophy(lit)
  local img = polished:clone()
  for y = 0, 8 do
    for x = 0, 7 do
      local c
      if y == 0 or y == 8 then c = COPPER[2]
      elseif (x + y) % 3 == 0 then c = COPPER[1]
      elseif lit and (x * 5 + y * 3) % 7 == 0 then c = CHARGE[3]
      elseif lit and (x + y) % 3 == 1 then c = CHARGE[1]
      else c = pick(COPPER, x, y, 131, 4) end
      if y == 1 and not lit then c = shade(c, 1) end
      img:drawPixel(x, y, c)
    end
  end
  for y = 0, 7 do
    for x = 0, 7 do
      local edge = math.min(x, y, 7 - x, 7 - y)
      local c = edge == 0 and COPPER[3] or (edge == 1 and COPPER[1] or PLATE[1])
      if lit and edge == 0 then c = CHARGE[2] end
      img:drawPixel(8 + x, y, c)
    end
  end
  for x = 0, 5 do img:drawPixel(x, 9, x % 2 == 0 and GILT[4] or GILT[3]) end
  for y = 0, 5 do
    for x = 0, 5 do
      local edge = math.min(x, y, 5 - x, 5 - y)
      img:drawPixel(x, 10 + y, edge == 0 and GILT[2] or (edge == 1 and GILT[4] or COPPER[4]))
    end
  end
  for y = 9, 11 do
    for x = 6, 7 do img:drawPixel(x, y, (x == 6) and (lit and CHARGE[3] or COPPER[6]) or COPPER[4]) end
  end
  for y = 8, 9 do
    for x = 8, 9 do img:drawPixel(x, y, (lit and (x + y) % 2 == 0) and CHARGE[3] or COPPER[6]) end
  end
  return img
end
trophy(false):saveAs(out .. "/block/conductor_coil.png")
trophy(true):saveAs(out .. "/block/conductor_coil_lit.png")

-- Spawn egg: the Dragoon's egg in the Gallery's colours, plates spotted with copper and a pale blue glint
local egg = load(out .. "/item/kernacian_dragoon_spawn_egg.png")
local recolour = {
  [hex("#37303A")] = hex("#3E3C45"),
  [hex("#1A1420")] = hex("#2D262F"),
  [hex("#261B29")] = hex("#7E4A2C"),
  [hex("#8A3DF0")] = hex("#8CC4FF"),
}
for it in egg:pixels() do
  local v = it()
  if pc.rgbaA(v) > 0 then
    local key = pc.rgba(pc.rgbaR(v), pc.rgbaG(v), pc.rgbaB(v), 255)
    if recolour[key] then it(recolour[key]) end
  end
end
egg:saveAs(out .. "/item/conductor_spawn_egg.png")
print("conductor textures written to " .. out)
