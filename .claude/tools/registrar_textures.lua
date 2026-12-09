-- Draws the Registrar, the Archive's warden, its catalogue drawers and its trophy ledger.
--   entity/registrar.png          128x64 skin: a dark voidstone card cabinet on bronze limbs, card drawers down its sides with brass label plates,
--                                 an oxblood ledger chained to its chest, a brass stamp in its right hand
--   entity/registrar_glow.png     the amber of its lenses
--   block/catalogue_drawer_front.png       polished voidstone with a drawer set in it at (3..12, 5..10), a brass pull under where its label holder stands
--   block/catalogue_drawer_front_open.png  the same with the drawer pulled out, a dark hole where it was
--   block/catalogue_drawer_label.png       the label holder: a dull card at (0..3, 0..1), the lit card at (0..3, 4..5), its brass at (8..11, 0..1)
--   block/catalogue_drawer_inside.png      the pulled drawer's top at (3..12, 0..5) with its cards, its underside at (3..12, 10..15), its sides at (0..5, 10..15)
--   block/registrar_ledger.png    the trophy's cover at (0..9, 0..9), its page edges at (0..9, 10..13), its spine at (10..13, 0..9)
--   block/registrar_stamp.png     the stamp's foot at (0..3, 0..5), its stem at (4..5, 0..2), its knob at (8..11, 0..5)
--   item/registrar_spawn_egg.png
-- The boxes follow RegistrarModel's texOffs; faces are laid out as on a skin: top, bottom, then right, front, left, back.
--
-- Run from the repository root:
--   Aseprite.exe -b --script-param "out=src/main/resources/assets/voidheart/textures" --script .claude/tools/registrar_textures.lua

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
local BRONZE = { hex("#3E2A1A"), hex("#5A3C22"), hex("#6E4628"), hex("#7E4A2C"), hex("#8A5638"), hex("#A06A42") }
local BRASS = { hex("#4E3A1C"), hex("#6A5026"), hex("#866630"), hex("#A07E3A"), hex("#B8964A"), hex("#D0B062") }
local LEATHER = { hex("#241012"), hex("#341818"), hex("#47201E"), hex("#5A2A24"), hex("#6E342A") }
local PAPER = { hex("#7A705E"), hex("#958A72"), hex("#B0A486"), hex("#C8BC9C"), hex("#DCD2B8") }
local WOOD = { hex("#24160E"), hex("#342014"), hex("#462C1A"), hex("#5A3A22") }
local AMBER = { hex("#5A3410"), hex("#A0601C"), hex("#E09A3A"), hex("#FFD27A") }
local INK = hex("#2A1E2E")
local SEAL = { hex("#3A1414"), hex("#5E2020"), hex("#7A2A2A") }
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
local function bronze(salt, base) return function(px, py) return pick(BRONZE, px, py, salt, base or 4) end end
local function brass(salt, base) return function(px, py) return pick(BRASS, px, py, salt, base or 4) end end
local function leather(salt, base) return function(px, py) return pick(LEATHER, px, py, salt, base or 3) end end
local function wood(salt, base) return function(px, py) return pick(WOOD, px, py, salt, base or 3) end end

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

-- A bank of card drawers, each `dw` wide and three high: a lit top, a brass label plate round a card, a dark pull and gap below
local function drawers(salt, dw, from)
  return function(px, py, lx, ly, w, h)
    if ly < from then return pick(VOID, px, py, salt, 5) end
    local row = (ly - from) % 3
    local col = lx % dw
    if col == dw - 1 and dw > 2 then return VOID[2] end
    if row == 0 then return pick(VOID, px, py, salt + 1, 8) end
    if row == 1 then
      local mid = (dw - 1) / 2
      if math.abs(col - (mid - 0.5)) < 0.6 then return (hash(px, py, salt + 2) < 0.5) and PAPER[3] or PAPER[2] end
      if math.abs(col - (mid - 0.5)) < 1.6 then return BRASS[3] end
      return pick(VOID, px, py, salt + 3, 7)
    end
    if col == math.floor((dw - 2) / 2) then return BRASS[2] end
    return pick(VOID, px, py, salt + 4, 4)
  end
end

-- Torso (0,0) 10x17x8: a card cabinet. Its front shows two banks of drawers under the ledger, its sides drawers top to bottom, its back plates
box(0, 0, 10, 17, 8, {
  top = stone(1, 5),
  bottom = stone(2, 3),
  side = drawers(3, 4, 2),
  front = function(px, py, lx, ly, w, h)
    if ly < 10 then
      -- Behind and beside the ledger: plain plate, a bronze edge down each side
      if lx == 0 or lx == w - 1 then return bronze(4, 3)(px, py) end
      return pick(VOID, px, py, 5, 5)
    end
    if ly == h - 1 then return bronze(6, 3)(px, py) end
    return drawers(7, 5, 10)(px, py, lx, ly, w, h)
  end,
  back = function(px, py, lx, ly, w, h)
    if lx == 4 or lx == 5 then return (ly % 3 == 1) and BRONZE[5] or VOID[2] end
    if ly == 8 then return BRONZE[3] end
    -- A keyhole plate between the shoulders
    if ly >= 3 and ly <= 5 and (lx == 2 or lx == 7) then return ly == 4 and DARK or BRASS[3] end
    return pick(VOID, px, py, 8, 6)
  end,
})

-- Pelvis (0,25) 9x3x7: a bronze girdle, riveted, dark beneath
local function girdle(salt)
  return function(px, py, lx, ly)
    if ly == 0 then return bronze(salt, 5)(px, py) end
    if ly == 1 then return lx % 3 == 1 and BRASS[5] or bronze(salt + 1, 3)(px, py) end
    return pick(VOID, px, py, salt + 2, 3)
  end
end
box(0, 25, 9, 3, 7, { top = stone(11, 4), bottom = stone(12, 2), side = girdle(13) })

-- Yoke (36,0) 13x3x9: a bronze shoulder plate, rivets round its rim, the chain's rings under its front
box(36, 0, 13, 3, 9, {
  top = function(px, py, lx, ly, w, h)
    if (lx == 0 or ly == 0 or lx == w - 1 or ly == h - 1) and (lx + ly) % 2 == 0 then return BRASS[5] end
    if lx == 6 then return BRONZE[2] end
    return bronze(21, 4)(px, py)
  end,
  bottom = bronze(22, 2),
  side = function(px, py, lx, ly)
    if ly == 1 and lx % 2 == 1 then return BRASS[5] end
    return bronze(23, 4)(px, py)
  end,
  front = function(px, py, lx, ly, w)
    if ly == 2 and (lx == 3 or lx == w - 4) then return BRASS[6] end
    if ly == 1 and lx % 2 == 1 then return BRASS[5] end
    return bronze(24, 4)(px, py)
  end,
})

-- Head (80,0) 6x5x7: a stooped voidstone hood, a bronze brow, a grille below the lenses, a gear for an ear
box(80, 0, 6, 5, 7, {
  top = function(px, py, lx, ly)
    if lx == 2 or lx == 3 then return bronze(31, 4)(px, py) end
    return stone(32, 6)(px, py)
  end,
  bottom = stone(33, 3),
  side = function(px, py, lx, ly, w, h)
    local dx, dy = lx - 3, ly - 2
    if dx * dx + dy * dy <= 2 then return (dx == 0 and dy == 0) and DARK or ((dx + dy) % 2 == 0 and BRONZE[5] or BRONZE[3]) end
    return stone(34, 6)(px, py)
  end,
  front = function(px, py, lx, ly, w, h)
    if ly == 0 then return bronze(35, 5)(px, py) end
    if ly <= 2 then return VOID[2] end
    if ly == 3 then return lx % 2 == 0 and DARK or BRONZE[3] end
    return stone(36, 5)(px, py)
  end,
  back = stone(37, 5),
})

-- Lenses (106,0) 2x2x1: amber glass in a brass rim
box(106, 0, 2, 2, 1, {
  top = brass(41, 4), bottom = brass(42, 2), side = brass(43, 3), back = brass(44, 2),
  front = function(px, py, lx, ly)
    if lx == 0 and ly == 0 then return AMBER[4] end
    return (lx + ly) == 2 and AMBER[1] or AMBER[2]
  end,
})
for y = 1, 2 do
  for x = 107, 108 do
    local lx, ly = x - 107, y - 1
    glow:drawPixel(x, y, (lx == 0 and ly == 0) and AMBER[4] or AMBER[3])
  end
end

-- Ledger (36,12) 8x9x3: its first page under the cover, page edges round it, its spine on the hinge side and its back cover against the chest
local function pageEdges(salt)
  return function(px, py, lx, ly)
    return (ly % 2 == 0) and PAPER[4] or pick(PAPER, px, py, salt, 3)
  end
end
box(36, 12, 8, 9, 3, {
  top = function(px, py, lx, ly, w, h)
    -- The chain's links come down onto the top corners
    if (lx <= 1 or lx >= w - 2) and ly == 1 then return (lx + ly) % 2 == 0 and BRASS[4] or BRASS[2] end
    if ly == h - 1 then return LEATHER[3] end
    return (lx % 2 == 0) and PAPER[4] or PAPER[3]
  end,
  bottom = function(px, py, lx, ly, w, h)
    if ly == h - 1 then return LEATHER[2] end
    return (lx % 2 == 0) and PAPER[3] or PAPER[2]
  end,
  side = function(px, py, lx, ly)
    if ly % 3 == 1 then return BRASS[3] end
    return leather(51, 4)(px, py)
  end,
  left = function(px, py, lx, ly, w, h)
    if lx == w - 1 then return LEATHER[3] end
    return pageEdges(52)(px, py, lx, ly)
  end,
  front = function(px, py, lx, ly, w, h)
    -- A ruled page of entries, each ended with a little seal
    if ly == 0 or ly == h - 1 then return PAPER[3] end
    if ly % 2 == 0 then return PAPER[4] end
    if lx == 0 or lx == w - 1 then return PAPER[4] end
    if lx == w - 2 then return (ly % 4 == 1) and SEAL[3] or PAPER[4] end
    return hash(px, py, 53) < 0.6 and INK or PAPER[4]
  end,
  back = leather(54, 3),
})

-- Cover (58,12) 8x9x1: oxblood leather, brass corners, a gilt-ruled label; its inside a dark marbled endpaper
box(58, 12, 8, 9, 1, {
  top = leather(61, 3),
  bottom = leather(62, 2),
  side = leather(63, 3),
  front = function(px, py, lx, ly, w, h)
    local cornerX, cornerY = lx == 0 or lx == w - 1, ly == 0 or ly == h - 1
    if cornerX and cornerY then return BRASS[5] end
    if (cornerX and (ly == 1 or ly == h - 2)) or (cornerY and (lx == 1 or lx == w - 2)) then return BRASS[3] end
    if lx >= 2 and lx <= 5 and ly >= 2 and ly <= 4 then
      if lx == 2 or lx == 5 or ly == 2 or ly == 4 then return BRASS[4] end
      return PAPER[2]
    end
    if ly == 6 and lx >= 2 and lx <= 5 then return BRASS[2] end
    return leather(64, 4)(px, py)
  end,
  back = function(px, py, lx, ly)
    local n = hash(px + ly, py - lx, 65)
    if n < 0.25 then return hex("#2E2A44") end
    if n < 0.4 then return hex("#3E2A3A") end
    return hex("#1E1C2C")
  end,
})

-- Arms (76,12) 3x15x3: voidstone sleeves on bronze joints, a garter above the elbow
box(76, 12, 3, 15, 3, {
  top = bronze(71, 4),
  bottom = bronze(72, 2),
  side = function(px, py, lx, ly, w, h)
    if ly <= 1 then return bronze(73, 5)(px, py) end
    if ly == 5 then return BRASS[3] end
    if ly == 8 or ly == 9 then return bronze(74, ly == 8 and 4 or 3)(px, py) end
    if ly == h - 1 then return BRONZE[3] end
    return stone(75, ly < 8 and 6 or 5)(px, py)
  end,
})

-- Stamp handle (100,12) 2x3x2: dark lacquered wood
box(100, 12, 2, 3, 2, { top = wood(81, 3), side = function(px, py, lx, ly) return ly == 0 and WOOD[4] or pick(WOOD, px, py, 82, 2) end })

-- Stamp foot (100,17) 5x2x5: a brass block, its face a dark red seal
box(100, 17, 5, 2, 5, {
  top = function(px, py, lx, ly, w, h)
    if lx == 0 or ly == 0 or lx == w - 1 or ly == h - 1 then return BRASS[3] end
    return brass(91, 5)(px, py)
  end,
  bottom = function(px, py, lx, ly, w, h)
    local dx, dy = lx - 2, ly - 2
    if dx == 0 and dy == 0 then return SEAL[1] end
    if math.abs(dx) + math.abs(dy) == 2 or (math.abs(dx) == 1 and math.abs(dy) == 1) then return SEAL[3] end
    return SEAL[2]
  end,
  side = function(px, py, lx, ly)
    if ly == 1 then return SEAL[1] end
    return brass(92, 4)(px, py)
  end,
})

-- Left hand (100,24) 4x3x4: a bronze gauntlet, studs over the knuckles
box(100, 24, 4, 3, 4, {
  top = bronze(101, 3),
  bottom = function(px, py, lx, ly) return (lx + ly) % 2 == 0 and BRONZE[3] or BRONZE[2] end,
  side = function(px, py, lx, ly, w, h)
    if ly == 1 and lx % 2 == 1 then return BRASS[5] end
    return bronze(102, 4)(px, py)
  end,
})

-- Legs (0,35) 3x19x3: long voidstone shins on bronze knees and ankles
box(0, 35, 3, 19, 3, {
  top = stone(111, 4),
  bottom = bronze(112, 2),
  side = function(px, py, lx, ly, w, h)
    if ly == 8 or ly == 9 then return bronze(113, ly == 8 and 5 or 3)(px, py) end
    if ly >= h - 2 then return bronze(114, 3)(px, py) end
    if ly == 12 then return VOID[2] end
    return stone(115, ly < 8 and 6 or 5)(px, py)
  end,
})

-- Feet (12,35) 4x3x6: bronze shoes on a dark sole
box(12, 35, 4, 3, 6, {
  top = function(px, py, lx, ly) return ly <= 1 and BRONZE[5] or bronze(121, 4)(px, py) end,
  bottom = function(px, py, lx, ly) return (lx + ly) % 3 == 0 and VOID[2] or VOID[1] end,
  side = function(px, py, lx, ly, w, h)
    if ly == h - 1 then return VOID[1] end
    return bronze(122, 4)(px, py)
  end,
})

skin:saveAs(out .. "/entity/registrar.png")
glow:saveAs(out .. "/entity/registrar_glow.png")

-- Blocks ------------------------------------------------------------------

local polished = load(out .. "/block/voidstone_polished.png")

local function block(fill)
  local img = canvas(16)
  for y = 0, 15 do
    for x = 0, 15 do img:drawPixel(x, y, fill(x, y)) end
  end
  return img
end

-- The drawer's face, as it stands in the wall and as the pulled drawer shows it: a lighter polished panel, lit along its top, a brass pull
local function drawerFace(x, y)
  local lx, ly = x - 3, y - 5
  if ly == 0 then return pick(VOID, x, y, 201, 8) end
  if ly == 5 then return VOID[4] end
  if (lx == 0 or lx == 9) and (ly == 1 or ly == 4) then return BRONZE[3] end
  if ly == 4 and (lx == 4 or lx == 5) then return BRASS[4] end
  if ly == 3 and (lx == 4 or lx == 5) then return BRASS[2] end
  return pick(VOID, x, y, 202, 7)
end

local function inFace(x, y) return x >= 3 and x <= 12 and y >= 5 and y <= 10 end
local function onGap(x, y) return (x == 2 or x == 13) and y >= 4 and y <= 11 or (y == 4 or y == 11) and x >= 2 and x <= 13 end

local front = block(function(x, y)
  if inFace(x, y) then return drawerFace(x, y) end
  if onGap(x, y) then return VOID[2] end
  return polished:getPixel(x, y)
end)
front:saveAs(out .. "/block/catalogue_drawer_front.png")

local open = block(function(x, y)
  if inFace(x, y) then
    -- The hole: dark, its floor catching a little light from the room
    if y == 10 then return VOID[3] end
    if x == 3 or x == 12 then return VOID[1] end
    return DARK
  end
  if onGap(x, y) then return VOID[2] end
  return polished:getPixel(x, y)
end)
open:saveAs(out .. "/block/catalogue_drawer_front_open.png")

-- The label holder: dull while empty, a lit card with a line of ink once it holds something; brass round it
local label = block(function(x, y)
  if y <= 1 and x <= 3 then
    if x == 0 or x == 3 then return BRASS[2] end
    return (x == 1 and y == 1) and PAPER[1] or PAPER[2]
  end
  if y >= 4 and y <= 5 and x <= 3 then
    if x == 0 or x == 3 then return BRASS[5] end
    return (x == 1 and y == 5) and hex("#9A5A20") or (y == 4 and hex("#FFE2A8") or hex("#F2C878"))
  end
  if y <= 1 and x >= 8 and x <= 11 then return y == 0 and BRASS[4] or BRASS[3] end
  return pick(VOID, x, y, 211, 6)
end)
label:saveAs(out .. "/block/catalogue_drawer_label.png")

-- The pulled drawer: from above a stone rim round rows of cards standing on edge; plain stone beneath and down its sides
local inside = block(function(x, y)
  if y <= 5 and x >= 3 and x <= 12 then
    local lx, ly = x - 3, y
    if lx == 0 or lx == 9 or ly == 0 or ly == 5 then return pick(VOID, x, y, 221, ly == 0 and 8 or 7) end
    if lx % 2 == 1 then return (hash(x, y, 222) < 0.3) and PAPER[3] or PAPER[2] end
    return VOID[1]
  end
  if y >= 10 and x <= 5 then
    if y == 10 then return pick(VOID, x, y, 223, 8) end
    if y == 15 then return VOID[3] end
    return pick(VOID, x, y, 224, 6)
  end
  return pick(VOID, x, y, 225, 5)
end)
inside:saveAs(out .. "/block/catalogue_drawer_inside.png")

-- The trophy ledger: the oxblood cover with brass corners, a gilt label and a clasp on its fore-edge; ruled page edges between the covers;
-- a spine with raised bands
local ledger = block(function(x, y)
  if x <= 9 and y <= 9 then
    local cornerX, cornerY = x <= 1 or x >= 8, y <= 1 or y >= 8
    if cornerX and cornerY then return (x == 0 or x == 9) and (y == 0 or y == 9) and BRASS[5] or BRASS[3] end
    if x == 9 and (y == 4 or y == 5) then return BRASS[y == 4 and 5 or 4] end
    if x >= 3 and x <= 6 and y >= 3 and y <= 6 then
      if x == 3 or x == 6 or y == 3 or y == 6 then return BRASS[4] end
      return PAPER[2]
    end
    if x == 0 then return LEATHER[2] end
    return pick(LEATHER, x, y, 231, 4)
  end
  if x <= 9 and y >= 10 and y <= 13 then
    if y == 10 or y == 13 then return LEATHER[y == 10 and 4 or 2] end
    return (x % 2 == 0) and PAPER[5] or PAPER[4]
  end
  if x >= 10 and x <= 13 and y <= 9 then
    if x == 10 or x == 13 then return LEATHER[2] end
    if y == 2 or y == 5 or y == 8 then return BRASS[3] end
    return pick(LEATHER, x, y, 232, x == 11 and 5 or 4)
  end
  return pick(LEATHER, x, y, 233, 3)
end)
ledger:saveAs(out .. "/block/registrar_ledger.png")

-- The stamp: a brass foot with its seal's ink along its lower edge, a dark wooden stem and knob ringed in brass
local stamp = block(function(x, y)
  if x <= 3 and y <= 3 then
    if x == 0 or y == 0 or x == 3 or y == 3 then return BRASS[3] end
    return pick(BRASS, x, y, 241, 5)
  end
  if x <= 3 and y >= 4 and y <= 5 then return y == 5 and SEAL[1] or pick(BRASS, x, y, 242, 4) end
  if x >= 4 and x <= 5 and y <= 2 then return x == 4 and WOOD[3] or WOOD[2] end
  if x >= 8 and x <= 11 and y <= 3 then
    if (x == 9 or x == 10) and (y == 1 or y == 2) then return y == 1 and WOOD[4] or WOOD[3] end
    return WOOD[2]
  end
  if x >= 8 and x <= 11 and y >= 4 and y <= 5 then return y == 5 and BRASS[4] or pick(WOOD, x, y, 243, 3) end
  return pick(WOOD, x, y, 244, 2)
end)
stamp:saveAs(out .. "/block/registrar_stamp.png")

-- Spawn egg: the Dragoon's egg in the Archive's colours, oxblood spotted with paper and an amber glint
local egg = load(out .. "/item/kernacian_dragoon_spawn_egg.png")
local recolour = {
  [hex("#37303A")] = hex("#5A2A24"),
  [hex("#1A1420")] = hex("#241012"),
  [hex("#261B29")] = hex("#C8BC9C"),
  [hex("#8A3DF0")] = hex("#E09A3A"),
}
for it in egg:pixels() do
  local v = it()
  if pc.rgbaA(v) > 0 then
    local key = pc.rgba(pc.rgbaR(v), pc.rgbaG(v), pc.rgbaB(v), 255)
    if recolour[key] then it(recolour[key]) end
  end
end
egg:saveAs(out .. "/item/registrar_spawn_egg.png")
print("registrar textures written to " .. out)
