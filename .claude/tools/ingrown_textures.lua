-- Draws the Ingrown, the Writhing's warden, and its trophy knot.
--   entity/ingrown.png        128x128 skin: a slab and crag of the Writhing's living stone, a grey citizen grown into it at the waist
--   entity/ingrown_glow.png   its eyes and the veins where the stone took it, for the glow layer
--   block/ingrown_knot.png    the trophy's living stone, braided into a knot
--   block/ingrown_knot_rippling.png (+ .mcmeta)  the same, stirring, four frames
--   item/ingrown_spawn_egg.png
-- The boxes follow IngrownModel's texOffs; faces are laid out as on a skin: top, bottom, then right, front, left, back.
--
-- Run from the repository root:
--   Aseprite.exe -b --script-param "out=src/main/resources/assets/voidheart/textures" --script .claude/tools/ingrown_textures.lua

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
local STONE_VEIN = { hex("#3B2C43"), hex("#523654"), hex("#6F396B") }
local ROBE = { hex("#1B1520"), hex("#241C29"), hex("#2C2430"), hex("#352B3A"), hex("#3F3345") }
local SKIN = { hex("#37303A"), hex("#3E3C45"), hex("#45464B"), hex("#50505A"), hex("#5C5A66") }
local DARK = hex("#130D0E")
local MOUTH = hex("#030202")
local VEIN_GLOW = { pc.rgba(0xA4, 0x5B, 0xC9, 255), pc.rgba(0xBF, 0x8A, 0xE0, 255) }
local EYE_GLOW = { pc.rgba(0x8A, 0x3D, 0xF0, 255), pc.rgba(0xD9, 0xC8, 0xFF, 255) }

local writhing = load(out .. "/block/voidstone_writhing.png")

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

local skin = Image(128, 128, ColorMode.RGB)
local glow = Image(128, 128, ColorMode.RGB)
skin:clear(pc.rgba(0, 0, 0, 0))
glow:clear(pc.rgba(0, 0, 0, 0))

-- One face: fill(px, py, lx, ly) gives the colour at face-local (lx, ly), then the top row is lit and the bottom one darkened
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

-- Faces of a box at texOffs (u, v) sized (w, h, d)
local function box(u, v, w, h, d, fills)
  face(u + d, v, w, d, fills.top, false)
  face(u + d + w, v, w, d, fills.bottom, false)
  face(u, v + d, d, h, fills.side, true)
  face(u + d, v + d, w, h, fills.front, true)
  face(u + d + w, v + d, d, h, fills.side, true)
  face(u + d + w + d, v + d, w, h, fills.back, true)
end

-- Living stone: the Writhing's own block, sampled off-grid so the slab doesn't show the block's repeat
local function stone(ox, oy)
  return function(px, py)
    local c = writhing:getPixel((px + ox) % 16, (py + oy) % 16)
    if hash(px, py, 7) < 0.12 then c = shade(c, hash(px, py, 8) < 0.5 and 1 or -1) end
    return c
  end
end

local slabStone = stone(5, 3)
local cragStone = stone(11, 9)

-- Slab and crag
box(0, 0, 20, 11, 24, { top = slabStone, bottom = stone(2, 13), side = slabStone, front = slabStone, back = slabStone })
box(0, 35, 14, 5, 12, { top = cragStone, bottom = cragStone, side = cragStone, front = cragStone, back = cragStone })

-- Where the stone has taken the body: rows from the bottom of a torso face up to a ragged line
local function stoneLine(lx, salt)
  return 6 + math.floor(hash(lx, 0, salt) * 3) + (lx % 3 == 0 and 1 or 0)
end

local function torsoFill(salt, robeBase)
  return function(px, py, lx, ly, w, h)
    local fromBottom = h - 1 - ly
    local line = stoneLine(lx, salt)
    if fromBottom < line then
      return slabStone(px, py)
    elseif fromBottom == line then
      return STONE_VEIN[3]
    end
    -- A cord at the belly, then robe
    if ly == h - 1 - line - 3 then
      return ROBE[1]
    end
    return pick(ROBE, px, py, salt, robeBase)
  end
end

box(88, 0, 10, 19, 6, {
  top = function(px, py) return pick(SKIN, px, py, 3, 2) end,
  bottom = slabStone,
  side = torsoFill(11, 3),
  front = function(px, py, lx, ly, w, h)
    -- The robe falls open at the chest on grey skin, ribs showing
    local fromBottom = h - 1 - ly
    if fromBottom > stoneLine(lx, 12) and ly < 9 and lx >= 3 and lx <= 6 then
      if ly >= 3 and ly % 2 == 1 then return SKIN[1] end
      return pick(SKIN, px, py, 13, 3)
    end
    return torsoFill(12, 3)(px, py, lx, ly, w, h)
  end,
  back = torsoFill(14, 2),
})

-- Head: a grey hood over a sunken face
local function hood(px, py) return pick(ROBE, px, py, 21, 2) end
box(88, 25, 8, 8, 8, {
  top = hood,
  bottom = function(px, py) return pick(SKIN, px, py, 22, 1) end,
  side = hood,
  back = hood,
  front = function(px, py, lx, ly)
    if ly <= 1 or lx == 0 or lx == 7 then return hood(px, py) end
    if ly == 3 and (lx == 2 or lx == 5) then return DARK end
    if ly == 4 and (lx == 2 or lx == 5) then return SKIN[1] end
    if ly == 6 and lx >= 3 and lx <= 4 then return MOUTH end
    if ly == 7 and lx >= 2 and lx <= 5 then return SKIN[1] end
    return pick(SKIN, px, py, 23, 3)
  end,
})

-- Arms: a sleeve to the elbow, then long bare forearms
local function armFill(salt)
  return function(px, py, lx, ly)
    if ly < 9 then return pick(ROBE, px, py, salt, 3) end
    if ly == 9 then return ROBE[1] end
    return pick(SKIN, px, py, salt + 1, 3)
  end
end
box(0, 52, 4, 22, 4, {
  top = function(px, py) return pick(ROBE, px, py, 31, 3) end,
  bottom = function(px, py) return pick(SKIN, px, py, 32, 2) end,
  side = armFill(33), front = armFill(35), back = armFill(37),
})
-- Hands: knuckled, darker at the fingertips
local function handFill(px, py, lx, ly, w, h)
  if ly == h - 1 then return SKIN[1] end
  if ly == h - 2 and lx % 2 == 1 then return DARK end
  return pick(SKIN, px, py, 41, 2)
end
box(16, 52, 5, 5, 5, { top = handFill, bottom = function(px, py) return SKIN[1] end, side = handFill, front = handFill, back = handFill })

-- Veins of the stone climbing the torso and seams across the slab; the glow layer lights the same texels
local function vein(x, y, bright)
  skin:drawPixel(x, y, STONE_VEIN[3])
  glow:drawPixel(x, y, VEIN_GLOW[bright and 2 or 1])
end
-- Torso front, sides and back: a few veins up from the stone line
for _, f in ipairs({ { 94, 10, 12 }, { 88, 6, 11 }, { 104, 6, 11 }, { 110, 10, 14 } }) do
  local fx, w, salt = f[1], f[2], f[3]
  for lx = 1, w - 2, 3 do
    if hash(lx, fx, salt) < 0.7 then
      local line = stoneLine(lx, salt)
      local top = 6 + 19 - 1 - line
      local length = 2 + math.floor(hash(lx, 1, salt) * 4)
      local x = fx + lx
      for step = 1, length do
        vein(x, top - step + 1, step == length)
        if hash(step, lx, salt) < 0.35 then x = x + (hash(step, x, salt) < 0.5 and -1 or 1) end
        x = math.max(fx, math.min(fx + w - 1, x))
      end
    end
  end
end
-- The slab's top round the waist
for i = 0, 9 do
  local x = 24 + 5 + math.floor(hash(i, 2, 51) * 10)
  local y = 1 + math.floor(hash(i, 3, 51) * 6)
  vein(x, y, i % 3 == 0)
end
-- Seams down the slab's sides
for _, s in ipairs({ { 0, 24, 24 }, { 44, 24, 24 }, { 24, 24, 20 } }) do
  local fx, fy, w = s[1], s[2], s[3]
  for i = 0, 2 do
    local x = fx + 2 + math.floor(hash(i, fx, 61) * (w - 4))
    for y = fy, fy + 3 + math.floor(hash(i, fy, 62) * 5) do
      vein(x, y, false)
      if hash(y, x, 63) < 0.3 then x = x + 1 end
    end
  end
end

-- Eyes
for _, x in ipairs({ 96 + 2, 96 + 5 }) do
  glow:drawPixel(x, 33 + 3, EYE_GLOW[2])
  glow:drawPixel(x, 33 + 4, EYE_GLOW[1])
end

skin:saveAs(out .. "/entity/ingrown.png")
glow:saveAs(out .. "/entity/ingrown_glow.png")

-- The knot: the living stone braided over itself; stirring, the bright vein runs round the braid
local function knot(frame, stirring)
  local img = Image(16, 16, ColorMode.RGB)
  for y = 0, 15 do
    for x = 0, 15 do
      img:drawPixel(x, y, writhing:getPixel((x + 3) % 16, (y + 7) % 16))
    end
  end
  -- Two strands crossing over and under in diagonal bands
  for y = 0, 15 do
    for x = 0, 15 do
      local a = (x + y) % 8
      local b = (x - y + 16) % 8
      local over = ((x + y) // 8 + (x - y + 16) // 8) % 2 == 0
      if a == 0 or (b == 0 and not over) then
        img:drawPixel(x, y, STONE_VEIN[2])
      end
      if (a == 1 and over) or (b == 1 and not over) then
        img:drawPixel(x, y, hex("#130D0E"))
      end
    end
  end
  if stirring then
    for y = 0, 15 do
      for x = 0, 15 do
        local a = (x + y) % 8
        local b = (x - y + 16) % 8
        if (a == 0 or b == 0) and ((x * 3 + y * 5) // 4 + frame * 2) % 8 < 2 then
          img:drawPixel(x, y, STONE_VEIN[3])
        end
      end
    end
  end
  return img
end

knot(0, false):saveAs(out .. "/block/ingrown_knot.png")
local frames = 4
local strip = Image(16, 16 * frames, ColorMode.RGB)
for f = 0, frames - 1 do
  strip:drawImage(knot(f, true), Point(0, 16 * f))
end
strip:saveAs(out .. "/block/ingrown_knot_rippling.png")
local meta = io.open(out .. "/block/ingrown_knot_rippling.png.mcmeta", "w")
meta:write('{\n  "animation": {\n    "frametime": 3\n  }\n}\n')
meta:close()

-- Spawn egg: the Dragoon's egg in the Writhing's colours
local egg = load(out .. "/item/kernacian_dragoon_spawn_egg.png")
local recolour = {
  [hex("#37303A")] = hex("#3B2C43"),
  [hex("#1A1420")] = hex("#2B262F"),
  [hex("#261B29")] = hex("#221E18"),
  [hex("#8A3DF0")] = hex("#A45BC9"),
}
for it in egg:pixels() do
  local v = it()
  if pc.rgbaA(v) > 0 then
    local key = pc.rgba(pc.rgbaR(v), pc.rgbaG(v), pc.rgbaB(v), 255)
    if recolour[key] then it(recolour[key]) end
  end
end
egg:saveAs(out .. "/item/ingrown_spawn_egg.png")
print("ingrown textures written to " .. out)
