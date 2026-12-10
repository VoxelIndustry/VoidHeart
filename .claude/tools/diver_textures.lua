-- Draws the Diver, the Cistern's warden, and its trophy helmet.
--   entity/diver.png          128x64 skin: weathered copper sheets streaked with verdigris, a brass helmet and corselet, lead weights and boots, rubber hoses
--   entity/diver_fogged.png   the same with its portholes fogged milky, from the hose's first hiss until it lets go
--   entity/diver_glow.png     a faint teal light behind its portholes while they are clear
--   block/diver_helmet.png    the trophy's hammered brass, mapped by where each face lies in the block
--   block/diver_helmet_collar.png  its darker collar, valve, coupling and porthole rings, bolted
--   block/diver_helmet_porthole.png  the collar's brass with a porthole where the rings' outer faces take pixels (5..10, 6..11)
--   item/diver_spawn_egg.png
-- The boxes follow DiverModel's texOffs; faces are laid out as on a skin: top, bottom, then right, front, left, back.
--
-- Run from the repository root:
--   Aseprite.exe -b --script-param "out=src/main/resources/assets/voidheart/textures" --script .claude/tools/diver_textures.lua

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
local COPPER = { hex("#3A2418"), hex("#563322"), hex("#74452C"), hex("#8E5A36"), hex("#A8703F"), hex("#C48A52") }
local BRASS = { hex("#4E3A1C"), hex("#6A5026"), hex("#866630"), hex("#A07E3A"), hex("#B8964A"), hex("#D0B062") }
local VERDIGRIS = { hex("#2F5249"), hex("#3E6B5E"), hex("#55897A"), hex("#6FA592") }
local LEAD = { hex("#2A2D33"), hex("#363A41"), hex("#444951"), hex("#535962"), hex("#646B75") }
local RUBBER = { hex("#1A1416"), hex("#241B1E"), hex("#2E2326"), hex("#3A2C2F") }
local GLASS = { hex("#0E1F1D"), hex("#14302C"), hex("#1E4640"), hex("#7FB8A8") }
local FOG = { hex("#8C9A96"), hex("#A8B6B2"), hex("#C4D0CC"), hex("#DCE4E0") }
-- Ley teal, faint
local LIGHT = { pc.rgba(0x14, 0x50, 0x37, 255), pc.rgba(0x27, 0x7D, 0x63, 255) }
local DARK = hex("#130D0E")
local SEAM = hex("#1B1017")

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

-- Metal long under water: short runs of verdigris down it from a few points, as well as spots
local function weathered(ramp, salt, base, streaks)
  return function(px, py)
    local column = hash(px, 0, salt + 700)
    local start = math.floor(hash(px, 1, salt + 703) * 64)
    local length = 2 + math.floor(hash(px, 2, salt + 704) * 4)
    local into = (py - start) % 32
    if column < (streaks or 0) and into < length and hash(px, py, salt + 701) < 0.8 then
      return VERDIGRIS[into == 0 and 2 or 1]
    end
    if hash(px, py, salt + 500) < 0.04 then return VERDIGRIS[hash(px, py, salt + 501) < 0.5 and 2 or 3] end
    return pick(ramp, px, py, salt, base)
  end
end

local function copper(salt, base) return weathered(COPPER, salt, base or 4, 0.12) end
local function brass(salt, base) return weathered(BRASS, salt, base or 4, 0.08) end
local function lead(salt, base) return function(px, py) return pick(LEAD, px, py, salt, base or 3) end end

local function canvas(w, h)
  local img = Image(w, h or w, ColorMode.RGB)
  img:clear(pc.rgba(0, 0, 0, 0))
  return img
end

local skin = canvas(128, 64)
local glow = canvas(128, 64)
-- Where the portholes' glass lies on the skin, so the fogged skin can cloud it
local glass = {}

-- One face: fill(px, py, lx, ly, w, h) gives the colour at face-local (lx, ly), then an upright face's top row is lit and its bottom one darkened
local function face(x, y, w, h, fill, upright)
  w, h = math.floor(w + 0.5), math.floor(h + 0.5)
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

-- Faces on a skin take whole texels however long the box, so a half-texel box is drawn a texel longer
local function box(u, v, w, h, d, fills)
  if w % 1 ~= 0 or h % 1 ~= 0 or d % 1 ~= 0 then
    -- A fractional box's faces fall between texels: its whole patch is filled first, so none of them takes a clear one
    for y = v, v + math.ceil(d + h) - 1 do
      for x = u, u + math.ceil(2 * d + 2 * w) - 1 do skin:drawPixel(x, y, fills.side(x, y, 0, 0, 1, 1)) end
    end
  end
  w, h, d = math.ceil(w), math.ceil(h), math.ceil(d)
  face(u + d, v, w, d, fills.top, false)
  face(u + d + w, v, w, d, fills.bottom or fills.top, false)
  face(u, v + d, d, h, fills.side, true)
  face(u + d, v + d, w, h, fills.front or fills.side, true)
  face(u + d + w, v + d, d, h, fills.left or fills.side, true)
  face(u + d + w + d, v + d, w, h, fills.back or fills.side, true)
end

-- Glass: a dark pane with a highlight in its upper corner, noted so it can be fogged and lit
local function pane(px, py, lx, ly, w, h)
  glass[py * 128 + px] = { lx = lx, ly = ly, w = w, h = h }
  if lx == 0 and ly == 0 or lx == 1 and ly == 0 or lx == 0 and ly == 1 then return GLASS[4] end
  return GLASS[(lx + ly) % 3 == 0 and 3 or (ly >= h / 2 and 1 or 2)]
end

-- Torso: copper sheets in vertical strakes parted by seams, rivet rows along them, verdigris run down from the corselet
local function torsoFill(salt)
  return function(px, py, lx, ly, w, h)
    if lx % 5 == 4 then return ly % 3 == 1 and BRASS[5] or COPPER[1] end
    return copper(salt, ly < 3 and 5 or 4)(px, py)
  end
end
box(0, 0, 14, 13, 10, {
  top = copper(1, 3),
  bottom = function(px, py) return pick(COPPER, px, py, 2, 2) end,
  side = torsoFill(3),
  front = function(px, py, lx, ly, w, h)
    -- A brass pressure gauge on its chest
    local dx, dy = lx - 6.5, ly - 4.5
    local r = dx * dx + dy * dy
    if r <= 2.5 then return (lx == 7 and ly == 3 or lx == 6 and ly == 4) and SEAM or hex("#D8D0B8") end
    if r <= 6.5 then return BRASS[5] end
    return torsoFill(4)(px, py, lx, ly, w, h)
  end,
  back = torsoFill(5),
})

-- Belt: rubbered leather with a brass buckle on the front
box(0, 23, 15, 3, 11, {
  top = function(px, py) return pick(RUBBER, px, py, 11, 2) end,
  side = function(px, py, lx, ly) return pick(RUBBER, px, py, 12, ly == 1 and 3 or 2) end,
  front = function(px, py, lx, ly, w, h)
    if lx >= 6 and lx <= 8 then return ly == 1 and lx == 7 and BRASS[2] or BRASS[5] end
    return pick(RUBBER, px, py, 13, ly == 1 and 3 or 2)
  end,
})

-- Lead weights hung from the belt: dull, scored, a ring at the top
box(110, 0, 3, 4, 1, {
  top = lead(21, 3),
  side = lead(22, 3),
  front = function(px, py, lx, ly)
    if ly == 0 and lx == 1 then return BRASS[3] end
    if ly == 2 then return LEAD[1] end
    return pick(LEAD, px, py, 23, 3)
  end,
})

-- Corselet: brass, bolted all round with wing nuts every third pixel
local function bolted(salt)
  return function(px, py, lx, ly)
    if ly == 1 and lx % 3 == 1 then return BRASS[6] end
    if ly == 1 and lx % 3 == 2 then return BRASS[2] end
    return brass(salt, 4)(px, py)
  end
end
box(0, 37, 15, 3, 11, {
  top = function(px, py, lx, ly, w, h)
    if (lx == 0 or ly == 0 or lx == w - 1 or ly == h - 1) and (lx + ly) % 3 == 0 then return BRASS[6] end
    return brass(31, 4)(px, py)
  end,
  bottom = function(px, py) return pick(BRASS, px, py, 32, 2) end,
  side = bolted(33),
})

-- Helmet: a hammered dome, darker toward its foot, rivet rows round its brow and foot, the hose's coupling on its back
local function helmetFill(salt)
  return function(px, py, lx, ly, w, h)
    if (ly == 1 or ly == h - 2) and lx % 2 == 0 then return BRASS[6] end
    return brass(salt, ly < 3 and 5 or (ly > h - 4 and 3 or 4))(px, py)
  end
end
box(48, 0, 10, 10, 10, {
  top = function(px, py, lx, ly, w, h)
    local dx, dy = lx - 4.5, ly - 4.5
    local r = dx * dx + dy * dy
    if r > 16 then return brass(41, 3)(px, py) end
    if r > 9 and (lx + ly) % 2 == 0 then return BRASS[6] end
    return brass(42, 5)(px, py)
  end,
  bottom = function(px, py) return BRASS[1] end,
  side = helmetFill(43),
  front = helmetFill(44),
  back = function(px, py, lx, ly, w, h)
    if lx >= 4 and lx <= 5 and ly >= 6 and ly <= 7 then return RUBBER[1] end
    if lx >= 3 and lx <= 6 and ly >= 5 and ly <= 8 then return BRASS[2] end
    return helmetFill(45)(px, py, lx, ly, w, h)
  end,
})

-- Front porthole: a heavy brass ring round its pane, bolted at the corners
box(88, 0, 6, 6, 1, {
  top = brass(51, 5), bottom = brass(52, 3), side = brass(53, 4), back = brass(54, 3),
  front = function(px, py, lx, ly, w, h)
    if lx == 0 or ly == 0 or lx == w - 1 or ly == h - 1 then
      return ((lx == 0 or lx == w - 1) and (ly == 0 or ly == h - 1)) and BRASS[6] or BRASS[4]
    end
    return pane(px, py, lx - 1, ly - 1, w - 2, h - 2)
  end,
})
-- Side portholes: a pane in a brass ring on each square face, one of which lies against the dome
local function sidePane(px, py, lx, ly, w, h)
  if lx == 0 or ly == 0 or lx == w - 1 or ly == h - 1 then return BRASS[4] end
  return pane(px, py, lx - 1, ly - 1, w - 2, h - 2)
end
box(88, 7, 1, 4, 4, { top = brass(55, 5), bottom = brass(56, 3), side = sidePane, front = brass(57, 4), back = brass(58, 4) })

-- Valve: a brass knob, dark in its vent
box(102, 0, 2, 2.5, 2, {
  top = function(px, py, lx, ly) return (lx + ly) % 2 == 0 and DARK or BRASS[3] end,
  side = function(px, py, lx, ly) return ly == 0 and BRASS[6] or BRASS[4] end,
})

-- Tank: dark iron in two brass bands, a stencilled seam down its back
box(52, 20, 8, 10, 4, {
  top = function(px, py, lx, ly) return (lx == 3 or lx == 4) and ly >= 1 and ly <= 2 and BRASS[4] or pick(LEAD, px, py, 61, 3) end,
  bottom = lead(62, 1),
  side = function(px, py, lx, ly)
    if ly == 2 or ly == 7 then return BRASS[ly == 2 and 5 or 4] end
    return pick(LEAD, px, py, 63, 3)
  end,
  back = function(px, py, lx, ly)
    if ly == 2 or ly == 7 then return BRASS[ly == 2 and 5 or 4] end
    if lx == 3 then return LEAD[1] end
    return pick(LEAD, px, py, 64, 3)
  end,
})

-- Hoses: ribbed rubber
local function ribbed(salt)
  return function(px, py, lx, ly) return ly % 2 == 0 and RUBBER[4] or pick(RUBBER, px, py, salt, 2) end
end
box(76, 20, 2, 5.5, 2, { top = ribbed(71), side = ribbed(72) })
box(98, 7, 1.8, 1.8, 2.5, {
  top = function(px, py, lx) return lx % 2 == 0 and RUBBER[4] or RUBBER[2] end,
  side = function(px, py, lx) return lx % 2 == 0 and RUBBER[4] or RUBBER[2] end,
  front = function() return RUBBER[2] end,
})

-- Pauldrons: brass domes, a rivet ring, verdigris at the seam
box(76, 34, 6, 4, 6, {
  top = function(px, py, lx, ly, w, h)
    if (lx == 0 or ly == 0 or lx == w - 1 or ly == h - 1) and (lx + ly) % 2 == 0 then return BRASS[6] end
    return brass(81, 4)(px, py)
  end,
  bottom = function(px, py) return pick(BRASS, px, py, 82, 1) end,
  side = function(px, py, lx, ly, w, h)
    if ly == h - 1 then return VERDIGRIS[2] end
    return brass(83, 4)(px, py)
  end,
})

-- Sleeves: copper, an elbow seam and a cuff
local function sleeve(salt, elbow)
  return function(px, py, lx, ly, w, h)
    if ly == elbow then return SEAM end
    if ly == h - 1 then return BRASS[3] end
    return copper(salt, ly < elbow and 4 or 3)(px, py)
  end
end
box(52, 34, 4, 8, 4, { top = copper(91, 3), bottom = function() return RUBBER[1] end, side = sleeve(92, 4) })
box(52, 46, 4, 9, 4, { top = copper(93, 3), bottom = function() return LEAD[1] end, side = sleeve(94, 4) })

-- The hose hand: ribbed rubber into a bell mouth, brass outside, dark down its throat
box(100, 34, 3, 5, 3, { top = ribbed(101), side = ribbed(102) })
box(100, 20, 6, 3, 6, {
  top = function(px, py) return pick(BRASS, px, py, 103, 3) end,
  bottom = function(px, py, lx, ly, w, h)
    local r = math.min(lx, ly, w - 1 - lx, h - 1 - ly)
    if r == 0 then return BRASS[5] end
    if r == 1 then return SEAM end
    return DARK
  end,
  side = function(px, py, lx, ly, w, h)
    if ly == h - 1 then return BRASS[6] end
    return brass(104, 4)(px, py)
  end,
})

-- The fist: a heavy lead gauntlet, studded across the knuckles
box(68, 46, 5, 5, 5, {
  top = lead(111, 3),
  bottom = function(px, py, lx, ly) return ly % 2 == 0 and lx % 2 == 1 and LEAD[5] or LEAD[2] end,
  side = function(px, py, lx, ly, w, h)
    if ly == 0 then return BRASS[3] end
    if ly == h - 2 and lx % 2 == 1 then return LEAD[5] end
    return pick(LEAD, px, py, 112, 3)
  end,
})

-- Legs: copper, a knee seam
box(0, 51, 5, 8, 5, { top = copper(121, 3), bottom = copper(122, 1), side = sleeve(123, 3) })
-- Ankle rings: lead, scored
box(20, 51, 7, 2, 6, {
  top = lead(131, 4), bottom = lead(132, 2),
  side = function(px, py, lx, ly) return lx % 2 == 0 and LEAD[2] or LEAD[4] end,
})
-- Boots: weighted lead, a brass toe cap and a dark sole
box(88, 44, 6, 4, 8, {
  top = function(px, py, lx, ly) return ly <= 1 and BRASS[4] or pick(LEAD, px, py, 141, 3) end,
  bottom = function(px, py, lx, ly) return (lx + ly) % 3 == 0 and LEAD[2] or LEAD[1] end,
  side = function(px, py, lx, ly, w, h)
    if ly == h - 1 then return LEAD[1] end
    return pick(LEAD, px, py, 142, 3)
  end,
  front = function(px, py, lx, ly, w, h)
    if ly == h - 1 then return LEAD[1] end
    if ly <= 1 then return BRASS[ly == 0 and 5 or 4] end
    return pick(LEAD, px, py, 143, 3)
  end,
})

skin:saveAs(out .. "/entity/diver.png")

-- Fogged: the panes go milky, thickest in their middle
local fogged = skin:clone()
for key, at in pairs(glass) do
  local x, y = key % 128, key // 128
  local edge = math.min(at.lx, at.ly, at.w - 1 - at.lx, at.h - 1 - at.ly)
  local c = edge == 0 and FOG[2] or FOG[hash(x, y, 151) < 0.3 and 4 or 3]
  fogged:drawPixel(x, y, c)
end
fogged:saveAs(out .. "/entity/diver_fogged.png")

-- Glow: a faint teal behind the clear panes, brighter in their middle
for key, at in pairs(glass) do
  local x, y = key % 128, key // 128
  local edge = math.min(at.lx, at.ly, at.w - 1 - at.lx, at.h - 1 - at.ly)
  glow:drawPixel(x, y, edge == 0 and LIGHT[1] or LIGHT[2])
end
glow:saveAs(out .. "/entity/diver_glow.png")

-- The trophy's dome: hammered brass, rivet rows round the brow and foot, darker toward the foot, verdigris run down it
local dome = canvas(16)
for y = 0, 15 do
  for x = 0, 15 do
    local c = brass(161, y > 11 and 3 or 4)(x, y)
    if (y == 5 or y == 12) and x % 2 == 1 then c = BRASS[6] end
    dome:drawPixel(x, y, c)
  end
end
dome:saveAs(out .. "/block/diver_helmet.png")

-- The collar and rings: darker brass, bolts along the collar's side at rows 14..15
local collar = canvas(16)
for y = 0, 15 do
  for x = 0, 15 do
    local c = brass(171, 3)(x, y)
    if y == 14 and x % 3 == 1 then c = BRASS[6] end
    if y == 15 then c = shade(c, -1) end
    collar:drawPixel(x, y, c)
  end
end
collar:saveAs(out .. "/block/diver_helmet_collar.png")

-- A porthole on the collar's brass, where the rings' outer faces take pixels (5..10, 6..11): a bright ring round a dark pane
local porthole = collar:clone()
for y = 6, 11 do
  for x = 5, 10 do
    local lx, ly = x - 5, y - 6
    local c
    if lx == 0 or ly == 0 or lx == 5 or ly == 5 then
      c = ((lx == 0 or lx == 5) and (ly == 0 or ly == 5)) and BRASS[6] or BRASS[5]
    elseif (lx == 1 and ly == 1) or (lx == 2 and ly == 1) or (lx == 1 and ly == 2) then
      c = GLASS[4]
    else
      c = GLASS[(lx + ly) % 3 == 0 and 3 or (ly >= 3 and 1 or 2)]
    end
    porthole:drawPixel(x, y, c)
  end
end
porthole:saveAs(out .. "/block/diver_helmet_porthole.png")

-- Spawn egg: the Dragoon's egg in the Cistern's colours, copper spotted with verdigris and a teal glint
local egg = load(out .. "/item/kernacian_dragoon_spawn_egg.png")
local recolour = {
  [hex("#37303A")] = hex("#74452C"),
  [hex("#1A1420")] = hex("#3A2418"),
  [hex("#261B29")] = hex("#55897A"),
  [hex("#8A3DF0")] = hex("#7FB8A8"),
}
for it in egg:pixels() do
  local v = it()
  if pc.rgbaA(v) > 0 then
    local key = pc.rgba(pc.rgbaR(v), pc.rgbaG(v), pc.rgbaB(v), 255)
    if recolour[key] then it(recolour[key]) end
  end
end
egg:saveAs(out .. "/item/diver_spawn_egg.png")
print("diver textures written to " .. out)
