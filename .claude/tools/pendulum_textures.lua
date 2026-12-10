-- Draws the Pendulum, the Stairwell's warden, and its trophy.
--   entity/pendulum.png        128x64 skin: a heavy bob of dark voidstone girt with a scored bronze band, a bronze cap, tip and shackle, one eye set in
--                              the band's front; long folded arms ending in blades of seething steel; the winch's bronze hangers and its drum wound with chain
--   entity/pendulum_glow.png   the ember of its eye
--   block/pendulum_eye.png     the trophy: the bob's sides at (0..7, 0..8), its top at (8..15, 0..5), the cap's sides at (8..13, 6..7) and top at
--                              (8..13, 8..11), the point's sides at (0..3, 9..10) and foot at (0..3, 11..14), the link's sides at (4..5, 9..11) and top at
--                              (4..5, 12..13), the eye's rim at (6..7, 9..15), the eye shut at (8..11, 12..15) and lit at (12..15, 12..15)
--   item/pendulum_spawn_egg.png
-- The boxes follow PendulumModel's texOffs; faces are laid out as on a skin: top, bottom, then right, front, left, back.
--
-- Run from the repository root:
--   Aseprite.exe -b --script-param "out=src/main/resources/assets/voidheart/textures" --script .claude/tools/pendulum_textures.lua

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
local VOID = { hex("#1B1017"), hex("#261B29"), hex("#2D262F"), hex("#312C38"), hex("#37303A"), hex("#3B353E"), hex("#3E3C45"), hex("#45464B"), hex("#544A5E") }
local BRONZE = { hex("#2E1E14"), hex("#3E2A1A"), hex("#5A3C22"), hex("#6E4628"), hex("#7E4A2C"), hex("#8A5638"), hex("#A06A42"), hex("#B88458") }
local PATINA = { hex("#2A3A32"), hex("#36503E"), hex("#4A6A52") }
local STEEL = { hex("#1E0A0E"), hex("#270C10"), hex("#2E181C"), hex("#3D1D1C"), hex("#64272A"), hex("#7A302F"), hex("#A04A3E"), hex("#C87A62") }
local CHAIN = { hex("#1E1E26"), hex("#2E2E38"), hex("#44444E"), hex("#5E5E68"), hex("#7A7A84") }
local EMBER = { hex("#4A140C"), hex("#8A2C16"), hex("#D0522A"), hex("#FF9A5A"), hex("#FFD2A8") }
local DARK = hex("#130D0E")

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

local function stone(salt, base) return function(px, py) return pick(VOID, px, py, salt, base or 6) end end
local function bronze(salt, base) return function(px, py) return pick(BRONZE, px, py, salt, base or 5) end end
local function steel(salt, base) return function(px, py) return pick(STEEL, px, py, salt, base or 4) end end

-- Bronze gone green in its hollows: a few pixels in the lower rows of a face take patina
local function weathered(salt, base)
  return function(px, py, lx, ly, w, h)
    if h and ly >= h - 2 and hash(px, py, salt + 50) < 0.3 then return PATINA[(hash(px, py, salt + 51) < 0.5) and 1 or 2] end
    return pick(BRONZE, px, py, salt, base or 5)
  end
end

local function canvas(w, h)
  local img = Image(w, h or w, ColorMode.RGB)
  img:clear(pc.rgba(0, 0, 0, 0))
  return img
end

local skin = canvas(128, 64)
local glow = canvas(128, 64)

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

local function box(u, v, w, h, d, fills)
  face(u + d, v, w, d, fills.top, false)
  face(u + d + w, v, w, d, fills.bottom or fills.top, false)
  face(u, v + d, d, h, fills.side, true)
  face(u + d, v + d, w, h, fills.front or fills.side, true)
  face(u + d + w, v + d, d, h, fills.left or fills.side, true)
  face(u + d + w + d, v + d, w, h, fills.back or fills.side, true)
end

-- Voidstone with thin bronze inlays running down it, every `every` pixels across
local function inlaid(salt, every, base)
  return function(px, py, lx, ly, w, h)
    if (lx + 2) % every == 0 then return (ly % 4 == 1) and BRONZE[6] or BRONZE[4] end
    return pick(VOID, px, py, salt, base or 6)
  end
end

-- Shackle (116,0) 2x3x2: a worn bronze loop, the chain's last link through a dark eye in its top
box(116, 0, 2, 3, 2, {
  top = function(px, py, lx, ly) return (lx + ly) % 2 == 0 and DARK or BRONZE[3] end,
  bottom = bronze(1, 3),
  side = function(px, py, lx, ly) return ly == 1 and DARK or bronze(2, 6)(px, py) end,
})

-- Cap (52,24) 8x3x8: a bronze crown, rivets round its rim, worn bright where the chain rubs at its middle
box(52, 24, 8, 3, 8, {
  top = function(px, py, lx, ly, w, h)
    local rim = lx == 0 or ly == 0 or lx == w - 1 or ly == h - 1
    if rim and (lx + ly) % 2 == 1 then return BRONZE[7] end
    if (lx == 3 or lx == 4) and (ly == 3 or ly == 4) then return BRONZE[8] end
    if rim then return BRONZE[4] end
    return bronze(11, 5)(px, py)
  end,
  bottom = bronze(12, 2),
  side = function(px, py, lx, ly, w, h)
    if ly == 1 and lx % 2 == 1 then return BRONZE[7] end
    return weathered(13, 5)(px, py, lx, ly, w, h)
  end,
})

-- Upper bob (64,0) 14x6x12: voidstone shoulders with bronze inlays running down to the band, seams radiating on its top
box(64, 0, 14, 6, 12, {
  top = function(px, py, lx, ly, w, h)
    local cx, cy = lx - (w - 1) / 2, ly - (h - 1) / 2
    if math.abs(cx) < 0.6 or math.abs(cy) < 0.6 then return VOID[3] end
    if math.abs(math.abs(cx) - math.abs(cy)) < 0.6 then return BRONZE[4] end
    return stone(21, 7)(px, py)
  end,
  bottom = stone(22, 3),
  side = inlaid(23, 4, 6),
  front = inlaid(24, 5, 6),
  back = inlaid(25, 5, 6),
})

-- Band (0,0) 18x10x14: the bob's heavy girth, bronze scored by its own swings: rims riveted top and bottom, long scratches across, green in its hollows;
-- on its front a dark socket for the eye with lines cut round it
local function band(salt, socket)
  return function(px, py, lx, ly, w, h)
    if ly == 0 or ly == h - 1 then
      if lx % 3 == 1 then return BRONZE[8] end
      return BRONZE[ly == 0 and 6 or 3]
    end
    if ly == 1 or ly == h - 2 then return BRONZE[ly == 1 and 4 or 2] end
    if socket then
      -- The eye stands over columns 6..11 and rows 2..7: a dark ring round it, cut lines running out from its corners
      local inX, inY = lx >= 5 and lx <= 12, ly >= 1 and ly <= 8
      if inX and inY and (lx == 5 or lx == 12 or ly == 8) then return VOID[1] end
      if (lx == 3 or lx == 14) and (ly == 3 or ly == 6) then return BRONZE[2] end
      if (lx == 4 or lx == 13) and (ly == 4 or ly == 5) then return BRONZE[2] end
    end
    -- Scratches: a short bright streak here and there along the swing
    if hash(math.floor(px / 3), py, salt + 7) < 0.12 then return BRONZE[7] end
    if hash(px, py, salt + 8) < 0.08 then return PATINA[2] end
    return pick(BRONZE, px, py, salt, 5)
  end
end
box(0, 0, 18, 10, 14, {
  top = function(px, py, lx, ly, w, h)
    if ly == 0 or ly == h - 1 or lx == 0 or lx == w - 1 then return BRONZE[6] end
    -- Where the upper bob stands on it, voidstone; round that, the band's upper face
    if lx >= 2 and lx <= w - 3 and ly >= 1 and ly <= h - 2 then return stone(31, 4)(px, py) end
    return bronze(32, 5)(px, py)
  end,
  bottom = function(px, py, lx, ly, w, h)
    if lx >= 2 and lx <= w - 3 and ly >= 1 and ly <= h - 2 then return stone(33, 2)(px, py) end
    return bronze(34, 2)(px, py)
  end,
  side = band(35, false),
  front = band(36, true),
  left = band(37, false),
  back = function(px, py, lx, ly, w, h)
    -- The band's two halves meet down its back in a riveted strap
    if lx == 8 or lx == 9 then return (ly % 2 == 0) and BRONZE[7] or BRONZE[3] end
    return band(38, false)(px, py, lx, ly, w, h)
  end,
})

-- Lower bob (0,24) 14x7x12: the voidstone narrowing to the tip, its inlays running on down
box(0, 24, 14, 7, 12, {
  top = stone(41, 3),
  bottom = function(px, py, lx, ly, w, h)
    local cx, cy = lx - (w - 1) / 2, ly - (h - 1) / 2
    if math.abs(math.abs(cx) - math.abs(cy)) < 0.6 then return BRONZE[3] end
    return stone(42, 3)(px, py)
  end,
  side = inlaid(43, 4, 5),
  front = inlaid(44, 5, 5),
  back = inlaid(45, 5, 5),
})

-- Tip (84,25) 8x4x8: a bronze collar weighting the bob's foot
box(84, 25, 8, 4, 8, {
  top = bronze(51, 4),
  bottom = function(px, py, lx, ly, w, h)
    if lx >= 2 and lx <= 5 and ly >= 2 and ly <= 5 then return BRONZE[3] end
    return bronze(52, 4)(px, py)
  end,
  side = function(px, py, lx, ly, w, h)
    if ly == 0 and lx % 2 == 0 then return BRONZE[8] end
    return weathered(53, 5)(px, py, lx, ly, w, h)
  end,
})

-- Point (64,18) 4x2x4: scraped bright where it has struck stone
box(64, 18, 4, 2, 4, {
  top = bronze(61, 4),
  bottom = function(px, py, lx, ly) return ((lx == 1 or lx == 2) and (ly == 1 or ly == 2)) and BRONZE[8] or BRONZE[7] end,
  side = function(px, py, lx, ly) return ly == 1 and BRONZE[8] or BRONZE[6] end,
})

-- Eye (96,18) 6x6x1: a bronze rim round a dark ball, an ember iris cut by a slit
local function eyeFront(px, py, lx, ly, w, h)
  local rim = lx == 0 or ly == 0 or lx == w - 1 or ly == h - 1
  local corner = (lx == 0 or lx == w - 1) and (ly == 0 or ly == h - 1)
  if corner then return BRONZE[3] end
  if rim then return (ly == 0) and BRONZE[7] or BRONZE[5] end
  if (lx == 2 or lx == 3) and ly >= 1 and ly <= 4 then return (ly == 1 or ly == 4) and EMBER[2] or DARK end
  if ly >= 2 and ly <= 3 and (lx == 1 or lx == 4) then return EMBER[3] end
  return VOID[1]
end
box(96, 18, 6, 6, 1, {
  top = bronze(71, 6), bottom = bronze(72, 3), side = bronze(73, 5), back = stone(74, 2),
  front = eyeFront,
})
-- Its glow: the iris round the slit and the slit's ends
for ly = 0, 5 do
  for lx = 0, 5 do
    local x, y = 97 + lx, 19 + ly
    if ly >= 2 and ly <= 3 and (lx == 1 or lx == 4) then glow:drawPixel(x, y, (ly == 2) and EMBER[5] or EMBER[4]) end
    if (lx == 2 or lx == 3) and (ly == 1 or ly == 4) then glow:drawPixel(x, y, EMBER[3]) end
  end
end

-- Upper arms (0,43) 3x15.5x3: voidstone sleeves on bronze shoulder and elbow rings
box(0, 43, 3, 16, 3, {
  top = bronze(81, 5),
  bottom = bronze(82, 3),
  side = function(px, py, lx, ly, w, h)
    if ly <= 1 then return bronze(83, ly == 0 and 7 or 5)(px, py) end
    if ly >= 12 and ly <= 13 then return bronze(84, ly == 12 and 6 or 4)(px, py) end
    if ly == 6 then return VOID[3] end
    return stone(85, 6)(px, py)
  end,
})

-- Forearms (12,43) 2x15x2: bronze rods, grooved
box(12, 43, 2, 15, 2, {
  top = bronze(91, 5),
  bottom = bronze(92, 3),
  side = function(px, py, lx, ly, w, h)
    if ly % 4 == 3 then return BRONZE[3] end
    return weathered(93, 5)(px, py, lx, ly, w, h)
  end,
})

-- Blades (20,43) 1x7x4: seething steel, its flats dark red, its edges honed bright
box(20, 43, 1, 7, 4, {
  top = steel(101, 5),
  bottom = function(px, py) return STEEL[8] end,
  side = function(px, py, lx, ly, w, h)
    if lx == 0 then return STEEL[7] end
    if lx == w - 1 then return STEEL[3] end
    if ly == h - 1 then return STEEL[6] end
    return steel(102, 4)(px, py)
  end,
  left = function(px, py, lx, ly, w, h)
    if lx == w - 1 then return STEEL[7] end
    if lx == 0 then return STEEL[3] end
    if ly == h - 1 then return STEEL[6] end
    return steel(103, 4)(px, py)
  end,
  front = function(px, py, lx, ly) return ly % 2 == 0 and STEEL[8] or STEEL[7] end,
  back = steel(104, 3),
})

-- Hangers (30,43) 2x10x4: bronze brackets, riveted where they meet the ceiling and the drum's axle
box(30, 43, 2, 10, 4, {
  top = bronze(111, 3),
  bottom = bronze(112, 3),
  side = function(px, py, lx, ly, w, h)
    if (ly == 1 or ly == h - 2) and (lx == 1 or lx == w - 2) then return BRONZE[7] end
    return weathered(113, 5)(px, py, lx, ly, w, h)
  end,
})

-- Drum (42,43) 12x6x6: wound with chain, each strand of links side by side, the links alternating face-on and edge-on; its ends bronze discs on a hub
local function wound(salt)
  return function(px, py, lx, ly, w, h)
    if lx == 0 or lx == w - 1 then return BRONZE[4] end
    local strand = lx % 2
    local link = (ly + strand) % 2
    if link == 0 then return (hash(px, py, salt) < 0.3) and CHAIN[4] or CHAIN[3] end
    return CHAIN[strand == 0 and 2 or 1]
  end
end
box(42, 43, 12, 6, 6, {
  top = wound(121), bottom = wound(122), front = wound(123), back = wound(124),
  side = function(px, py, lx, ly, w, h)
    local cx, cy = lx - 2.5, ly - 2.5
    if math.abs(cx) < 1 and math.abs(cy) < 1 then return (lx + ly) % 2 == 0 and DARK or BRONZE[3] end
    if math.abs(cx) < 0.6 or math.abs(cy) < 0.6 then return BRONZE[4] end
    return bronze(125, 6)(px, py)
  end,
})

skin:saveAs(out .. "/entity/pendulum.png")
glow:saveAs(out .. "/entity/pendulum_glow.png")

-- Block ------------------------------------------------------------------

local trophy = canvas(16)
local function region(x0, y0, w, h, fill)
  for ly = 0, h - 1 do
    for lx = 0, w - 1 do trophy:drawPixel(x0 + lx, y0 + ly, fill(x0 + lx, y0 + ly, lx, ly, w, h)) end
  end
end

-- Everything not drawn below is plain voidstone
region(0, 0, 16, 16, stone(201, 5))

-- The bob's sides: voidstone above and below the riveted band its eye stands on
region(0, 0, 8, 9, function(x, y, lx, ly, w, h)
  if ly <= 1 then return pick(VOID, x, y, 202, ly == 0 and 8 or 6) end
  if ly == 2 or ly == 6 then return (lx % 3 == 1) and BRONZE[8] or BRONZE[ly == 2 and 6 or 3] end
  if ly >= 3 and ly <= 5 then
    if hash(x, y, 203) < 0.15 then return BRONZE[7] end
    return pick(BRONZE, x, y, 204, 5)
  end
  return pick(VOID, x, y, 205, ly == h - 1 and 3 or 5)
end)

-- Its top: voidstone, a bronze rim and seams to the link
region(8, 0, 8, 6, function(x, y, lx, ly, w, h)
  if lx == 0 or ly == 0 or lx == w - 1 or ly == h - 1 then return BRONZE[4] end
  if lx == 3 or lx == 4 then return VOID[3] end
  return pick(VOID, x, y, 206, 7)
end)

-- The cap: riveted bronze sides, a worn crown
region(8, 6, 6, 2, function(x, y, lx, ly) return (ly == 0 and lx % 2 == 1) and BRONZE[8] or pick(BRONZE, x, y, 207, ly == 0 and 6 or 4) end)
region(8, 8, 6, 4, function(x, y, lx, ly, w, h)
  if (lx == 2 or lx == 3) and (ly == 1 or ly == 2) then return BRONZE[8] end
  if lx == 0 or ly == 0 or lx == w - 1 or ly == h - 1 then return BRONZE[4] end
  return pick(BRONZE, x, y, 208, 6)
end)

-- The point: scraped bright
region(0, 9, 4, 2, function(x, y, lx, ly) return ly == 1 and BRONZE[8] or BRONZE[6] end)
region(0, 11, 4, 4, function(x, y, lx, ly) return ((lx == 1 or lx == 2) and (ly == 1 or ly == 2)) and BRONZE[8] or BRONZE[7] end)

-- The link: the chain's last, dark iron
region(4, 9, 2, 3, function(x, y, lx, ly) return ly == 1 and CHAIN[1] or CHAIN[(lx == 0) and 4 or 3] end)
region(4, 12, 2, 2, function(x, y, lx, ly) return (lx + ly) % 2 == 0 and CHAIN[1] or CHAIN[3] end)

-- The eye's rim, seen from the side
region(6, 9, 2, 7, function(x, y, lx, ly) return pick(BRONZE, x, y, 209, lx == 0 and 6 or 4) end)

-- The eye, 4x4: shut, its lid of bronze drawn over it with a dark seam; open, the ember iris round its slit
region(8, 12, 4, 4, function(x, y, lx, ly)
  if ly == 2 then return (lx == 0 or lx == 3) and BRONZE[3] or DARK end
  if lx == 0 or lx == 3 or ly == 0 or ly == 3 then return BRONZE[ly == 0 and 7 or 4] end
  return BRONZE[ly == 1 and 6 or 5]
end)
region(12, 12, 4, 4, function(x, y, lx, ly)
  local corner = (lx == 0 or lx == 3) and (ly == 0 or ly == 3)
  if corner then return BRONZE[4] end
  if lx == 1 or lx == 2 then
    if ly == 1 or ly == 2 then return lx == 1 and DARK or EMBER[2] end
    return EMBER[3]
  end
  return (ly == 1) and EMBER[5] or EMBER[4]
end)

trophy:saveAs(out .. "/block/pendulum_eye.png")

-- Spawn egg: the Dragoon's egg in the Pendulum's colours, bronze spotted with voidstone and an ember glint
local egg = load(out .. "/item/kernacian_dragoon_spawn_egg.png")
local recolour = {
  [hex("#37303A")] = hex("#7E4A2C"),
  [hex("#1A1420")] = hex("#3E2A1A"),
  [hex("#261B29")] = hex("#261B29"),
  [hex("#8A3DF0")] = hex("#D0522A"),
}
for it in egg:pixels() do
  local v = it()
  if pc.rgbaA(v) > 0 then
    local key = pc.rgba(pc.rgbaR(v), pc.rgbaG(v), pc.rgbaB(v), 255)
    if recolour[key] then it(recolour[key]) end
  end
end
egg:saveAs(out .. "/item/pendulum_spawn_egg.png")
print("pendulum textures written to " .. out)
