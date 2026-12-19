-- Paints the Chthonian and Firmament armour, their item icons, the Salvaged Plating, the Chthonian Plate and the Chthonian upgrade template.
--
-- Every armour texture starts from vanilla netherite's, so its cut and UV layout stay exactly netherite's: each pixel is recoloured by its luminance
-- onto a void-dark violet ramp, its lower rims are laid in Seething Steel and rivets set. Channels are cut through each piece, a violet lip below and
-- right of each and a shadow above and left, and the void is painted in them as a still fallback. Firmament is the Chthonian plate chased with
-- orichalcum along its edges, with a strip of pilgrim cloth at the shoulders and hips, and its power lines run in the channels.
--
-- Each equipment layer also gets a channel map in entity/equipment/channels/, which armour_void.fsh draws the moving void and the lines from: alpha
-- marks a channel, green a line in it (its strength), red how far along the lines from the heart it lies.
--
-- The vanilla PNGs come from the Minecraft client jar (assets/minecraft/textures/...), extracted flat into one folder as
-- item_netherite_<piece>.png, item_netherite_upgrade_smithing_template.png, entity_equipment_humanoid_netherite.png and
-- entity_equipment_humanoid_leggings_netherite.png.
--
--   Aseprite.exe -b --script-param "vanilla=<folder>" [--script-param "out=<textures folder>"] --script .claude/tools/chthonian_armour.lua
--
-- out defaults to src/main/resources/assets/voidheart/textures, relative to the current directory.

local pc = app.pixelColor
local VANILLA = app.params["vanilla"]
local OUT = app.params["out"] or "src/main/resources/assets/voidheart/textures"
if not VANILLA then error("pass --script-param vanilla=<folder of extracted netherite textures>") end

local function load(path)
  local sprite = app.open(path)
  if not sprite then error("missing " .. path) end
  local img = Image(sprite.width, sprite.height, ColorMode.RGB)
  img:drawSprite(sprite, 1)
  sprite:close()
  return img
end

local function save(img, path)
  img:saveAs(OUT .. "/" .. path)
end

local function rgb(hex)
  return { (hex >> 16) & 0xFF, (hex >> 8) & 0xFF, hex & 0xFF }
end

local function lum(v)
  return pc.rgbaR(v) * 0.3 + pc.rgbaG(v) * 0.59 + pc.rgbaB(v) * 0.11
end

local function opaque(img, x, y)
  return x >= 0 and y >= 0 and x < img.width and y < img.height and pc.rgbaA(img:getPixel(x, y)) > 0
end

-- A ramp is a list of { luminance, colour }, read by linear interpolation of the source pixel's luminance
local function ramp(stops)
  local out = {}
  for _, s in ipairs(stops) do out[#out + 1] = { s[1], rgb(s[2]) } end
  return out
end

local function read(r, l)
  if l <= r[1][1] then local c = r[1][2] return pc.rgba(c[1], c[2], c[3], 255) end
  for i = 2, #r do
    if l <= r[i][1] then
      local a, b = r[i - 1], r[i]
      local t = (l - a[1]) / (b[1] - a[1])
      local c = {}
      for k = 1, 3 do c[k] = math.floor(a[2][k] + (b[2][k] - a[2][k]) * t + 0.5) end
      return pc.rgba(c[1], c[2], c[3], 255)
    end
  end
  local c = r[#r][2]
  return pc.rgba(c[1], c[2], c[3], 255)
end

-- Netherite's luminances run from about 17 to 118; each ramp covers that span
local PLATE  = ramp({ { 17, 0x0D0A12 }, { 30, 0x17121E }, { 42, 0x211A2A }, { 55, 0x2C2437 }, { 68, 0x382F46 }, { 82, 0x453B55 },
                      { 98, 0x554B67 }, { 118, 0x6A607E } })
-- The channels' lip, the Void-Hardened Plate's violet edge, darker where the plate is
local LIP    = ramp({ { 17, 0x24143F }, { 55, 0x3A1C6E }, { 90, 0x5B22A8 }, { 118, 0x7438C0 } })
local LIP_SHIFT    = 10
local SHADOW_SHIFT = -16
-- The void as it is painted, for the item icons and wherever the channels' own pass doesn't draw: the tide glass's dark and stars
local VOID   = { 0x0B0715, 0x0B0715, 0x0E091A, 0x0B0715, 0x140D24, 0x0B0715, 0x0E091A, 0x0B0715, 0x2E1A52 }
local STAR   = 0x8061B3
local BRIGHT_STAR = 0xC8B8F0
-- The lines as painted: the shader's rest colour, and the heart's knot paler
local LINE   = 0xE0B058
local KNOT   = 0xF4ECC8
-- Strength of a line in the channel map's green, the knot full
local LINE_STRENGTH = 205
local KNOT_STRENGTH = 255
local SEETHE = ramp({ { 17, 0x270C10 }, { 40, 0x4D221C }, { 60, 0x64272A }, { 85, 0x7A302F }, { 118, 0x8C362B } })
local ORI    = ramp({ { 17, 0x3A2A16 }, { 40, 0x5E4724 }, { 60, 0x846C42 }, { 85, 0xA68B52 }, { 118, 0xC6A138 } })
local CLOTH  = ramp({ { 17, 0x2A2620 }, { 40, 0x5E594E }, { 60, 0x8A8476 }, { 85, 0xA19B8C }, { 118, 0xB4AE9E } })

-- Gold sits at the plate's own value; cloth a little paler than the plate under it, as the pilgrims' cloth is
local GOLD_SHIFT  = 0
local CLOTH_SHIFT = 8

local RIVET  = pc.rgba(0x86, 0x84, 0x91, 255)
local SHADOW = pc.rgba(0x16, 0x11, 0x1A, 255)
local GLINT  = pc.rgba(0xA8, 0x48, 0x3A, 255)
-- The template's arrow, brighter than an inlay since it is the template's one mark
local ARROW  = ramp({ { 60, 0x64272A }, { 90, 0x8C362B }, { 120, 0xA8483A }, { 150, 0xC4604A } })

-- Recolours every opaque pixel onto the plate ramp, keeping the source's alpha (netherite has no partial alpha, so none appears)
local function plate(src)
  local img = Image(src.width, src.height, ColorMode.RGB)
  for y = 0, src.height - 1 do
    for x = 0, src.width - 1 do
      local v = src:getPixel(x, y)
      if pc.rgbaA(v) > 0 then
        local c = read(PLATE, lum(v))
        img:drawPixel(x, y, pc.rgba(pc.rgbaR(c), pc.rgbaG(c), pc.rgbaB(c), pc.rgbaA(v)))
      end
    end
  end
  return img
end

-- Paints a pixel from a ramp by the source pixel's luminance, shifted, only where the source is opaque
local function paint(img, src, x, y, r, shift)
  if opaque(src, x, y) then img:drawPixel(x, y, read(r, lum(src:getPixel(x, y)) + (shift or 0))) end
end

local function rivet(img, src, x, y)
  if not opaque(src, x, y) then return end
  img:drawPixel(x, y, RIVET)
  if opaque(src, x, y + 1) then img:drawPixel(x, y + 1, SHADOW) end
end

local function row(img, src, y, x0, x1, r, shift)
  for x = x0, x1 do paint(img, src, x, y, r, shift) end
end

-- The topmost or bottommost opaque pixel of each column in a box
local function edge(img, src, x0, y0, x1, y1, fromTop, r, shift)
  for x = x0, x1 do
    local a, b, s = y0, y1, 1
    if not fromTop then a, b, s = y1, y0, -1 end
    for y = a, b, s do
      if opaque(src, x, y) then
        paint(img, src, x, y, r, shift)
        break
      end
    end
  end
end

local function box(img, src, x0, y0, x1, y1, r, shift)
  for y = y0, y1 do row(img, src, y, x0, x1, r, shift) end
end

local function points(img, src, list, fn)
  for _, p in ipairs(list) do fn(img, src, p[1], p[2]) end
end

local function cloth(img, src, x, y) paint(img, src, x, y, CLOTH, CLOTH_SHIFT) end
local function gold(img, src, x, y) paint(img, src, x, y, ORI, GOLD_SHIFT) end

-- Channels --------------------------------------------------------------------------------------------------------------------------------------

-- A channel is a set of cells; each cell is { x, y, phase } for a power line in Firmament (phase how far from the heart), or { x, y } for void alone.
-- Both sets share their channels; Firmament only lights the line cells. A line cell's shift, half a texel on either axis, moves where its wire runs
-- off the cell's centre: to the middle of a channel two cells wide, or to where the knot's four core cells meet.
local function cells()
  return { list = {}, at = {} }
end

local function put(set, x, y, phase, sx, sy)
  local key = x .. "," .. y
  local cell = set.at[key]
  if not cell then
    cell = { x = x, y = y }
    set.at[key] = cell
    set.list[#set.list + 1] = cell
  end
  if phase then cell.phase = phase end
  if sx or sy then cell.sx, cell.sy = sx or 0, sy or 0 end
end

-- A straight run of cells from (x0, y0) to (x1, y1), one axis fixed; with phases, they run from p0 to p1 along it
local function run(set, x0, y0, x1, y1, p0, p1)
  p1 = p1 or p0
  local n = math.max(math.abs(x1 - x0), math.abs(y1 - y0))
  for i = 0, n do
    local t = n == 0 and 0 or i / n
    local x = x0 + (x1 - x0 == 0 and 0 or (x1 > x0 and i or -i))
    local y = y0 + (y1 - y0 == 0 and 0 or (y1 > y0 and i or -i))
    put(set, x, y, p0 and (p0 + (p1 - p0) * t) or nil)
  end
end

-- The same run, two cells wide to the right or below. A line in it is held by one cell of the two, the first or, with second set, the other, and
-- shifted half a texel toward its partner, so its wire runs down the channel's middle with void either side
local function wide(set, x0, y0, x1, y1, p0, p1, second)
  local dx, dy = 0, 0
  if x0 == x1 then dx = 1 else dy = 1 end
  local toward = second and -0.5 or 0.5
  run(set, x0, y0, x1, y1, (not second) and p0 or nil, p1)
  run(set, x0 + dx, y0 + dy, x1 + dx, y1 + dy, second and p0 or nil, p1)
  if p0 then
    local n = math.max(math.abs(x1 - x0), math.abs(y1 - y0))
    for i = 0, n do
      local x = x0 + (x1 - x0 == 0 and 0 or (x1 > x0 and i or -i)) + (second and dx or 0)
      local y = y0 + (y1 - y0 == 0 and 0 or (y1 > y0 and i or -i)) + (second and dy or 0)
      put(set, x, y, nil, dx * toward, dy * toward)
    end
  end
end

local function path(set, points, p0, p1)
  for i, p in ipairs(points) do
    local t = #points == 1 and 0 or (i - 1) / (#points - 1)
    put(set, p[1], p[2], p0 and (p0 + (p1 - p0) * t) or nil)
  end
end

-- The 64x32 humanoid layer: helmet, chestplate (body and pauldrons) and boots. The heart's knot sits mid-chest, lines leave it up to each shoulder
-- and down to the hem; the back carries a spine crossed at the shoulder blades, the pauldrons a stripe down their outer face, the helmet a crest from
-- nape to nose guard, the boots a stripe down their fronts. Firmament's cloth covers the pauldrons' first two rows, so their stripe starts below it.
local function humanoidChannels(firmament)
  local set = cells()
  -- Helmet: the crest over the crown, then down the back to the nape and down the brow to the nose guard's tip
  wide(set, 27, 13, 27, 8, 0.30, 0.42)
  wide(set, 11, 0, 11, 7, 0.42, 0.55, true)
  wide(set, 11, 8, 11, 12, 0.55, 0.62, true)
  -- Chest: the knot, a void ring round its core with the lines leaving it at three points
  for y = 24, 27 do for x = 22, 25 do put(set, x, y) end end
  for y = 25, 26 do for x = 23, 24 do put(set, x, y, 0.0, x == 23 and 0.5 or -0.5, y == 25 and 0.5 or -0.5) end end
  path(set, { { 22, 24 }, { 22, 23 }, { 22, 22 }, { 21, 22 }, { 21, 21 }, { 21, 20 } }, 0.03, 0.16)
  path(set, { { 25, 24 }, { 25, 23 }, { 25, 22 }, { 26, 22 }, { 26, 21 }, { 26, 20 } }, 0.03, 0.16)
  wide(set, 23, 27, 23, 31, 0.04, 0.20, true)
  -- Back: the spine, pulsing out from heart height, and the bar crossing it
  wide(set, 35, 24, 35, 20, 0.06, 0.14)
  wide(set, 35, 25, 35, 31, 0.08, 0.20)
  run(set, 34, 23, 33, 23, 0.10, 0.13)
  run(set, 36, 23, 38, 23, 0.10, 0.13)
  -- Pauldrons: down the outer face
  if not firmament then wide(set, 41, 20, 41, 21) end
  wide(set, 41, 22, 41, 25, 0.30, 0.42)
  -- Boots: down the front from the cuff
  wide(set, 5, 27, 5, 30, 0.82, 0.95)
  return set
end

-- The 64x32 leggings layer: a stripe down each leg's outer face with a branch round onto the front at the knee, and at the waist the chest's line
-- carried on down the front and a girdle of void round it
local function leggingsChannels()
  local set = cells()
  wide(set, 1, 20, 1, 27, 0.48, 0.68)
  run(set, 2, 24, 5, 24, 0.62, 0.66)
  run(set, 16, 30, 39, 30)
  wide(set, 23, 28, 23, 31, 0.22, 0.30, true)
  return set
end

local function lineColour(cell)
  if cell.phase == 0 then return rgb(KNOT) end
  return rgb(LINE)
end

-- A cell's still void, by a hash of its place so neighbours differ and stars stay rare
local function voidColour(x, y)
  local h = (x * 73856093 ~ y * 19349663) % 97
  if h == 3 then return rgb(BRIGHT_STAR) end
  if h % 11 == 5 then return rgb(STAR) end
  return rgb(VOID[(h % #VOID) + 1])
end

-- Lips and shadows round the channels, on the plate only: a lip below and right of a channel, a shadow above and left
local function cutChannels(img, src, set)
  local function shade(x, y, r, shift)
    if set.at[x .. "," .. y] or not opaque(src, x, y) then return end
    img:drawPixel(x, y, read(r, lum(src:getPixel(x, y)) + shift))
  end
  for _, c in ipairs(set.list) do
    shade(c.x, c.y - 1, PLATE, SHADOW_SHIFT)
    shade(c.x - 1, c.y, PLATE, SHADOW_SHIFT)
  end
  for _, c in ipairs(set.list) do
    shade(c.x, c.y + 1, LIP, LIP_SHIFT)
    shade(c.x + 1, c.y, LIP, LIP_SHIFT)
  end
end

local function fillChannels(img, src, set, firmament)
  for _, c in ipairs(set.list) do
    if opaque(src, c.x, c.y) then
      local col = (firmament and c.phase) and lineColour(c) or voidColour(c.x, c.y)
      img:drawPixel(c.x, c.y, pc.rgba(col[1], col[2], col[3], 255))
    end
  end
end

-- A line cell's shift as armour_void.fsh reads it from blue: two bits an axis, 1 back half a texel and 2 on
local function shiftBits(c)
  local function bits(v) return (v or 0) < 0 and 1 or ((v or 0) > 0 and 2 or 0) end
  return bits(c.sx) + 4 * bits(c.sy)
end

-- The map armour_void.fsh reads: only where the armour has a pixel, so the pass never draws past the plate
local function channelMap(src, set, firmament, path)
  local img = Image(src.width, src.height, ColorMode.RGB)
  for _, c in ipairs(set.list) do
    if opaque(src, c.x, c.y) then
      if firmament and c.phase then
        local strength = c.phase == 0 and KNOT_STRENGTH or LINE_STRENGTH
        img:drawPixel(c.x, c.y, pc.rgba(math.floor(c.phase * 255 + 0.5), strength, shiftBits(c), 255))
      else
        img:drawPixel(c.x, c.y, pc.rgba(0, 0, 0, 255))
      end
    end
  end
  save(img, "entity/equipment/channels/" .. path .. ".png")
end

-- Item icons ----------------------------------------------------------------------------------------------------------------------------------

-- Per piece: rivets and the Seething Steel rim, then the Firmament's gold chasing and cloth, all in netherite's own pixels, and the channels, the
-- same ones the piece shows worn, with the knot on the chestplate
local ICONS = {
  helmet = {
    rim = { { 10, 4, 5 }, { 10, 10, 11 } },
    rivets = { { 4, 8 }, { 11, 8 } },
    gold = { { 5, 4 }, { 6, 4 }, { 9, 4 }, { 10, 4 }, { 3, 10 }, { 4, 10 }, { 11, 10 }, { 12, 10 } },
    cloth = {},
    channels = function(set) run(set, 7, 4, 7, 8) run(set, 8, 4, 8, 8, 0.4) end,
  },
  chestplate = {
    rim = { { 12, 5, 10 } },
    rivets = { { 2, 4 }, { 13, 4 } },
    gold = { { 2, 6 }, { 3, 6 }, { 4, 6 }, { 11, 6 }, { 12, 6 }, { 13, 6 }, { 5, 13 }, { 6, 13 }, { 9, 13 }, { 10, 13 } },
    cloth = { { 2, 3 }, { 3, 3 }, { 4, 3 }, { 2, 4 }, { 3, 4 }, { 4, 4 }, { 11, 3 }, { 12, 3 }, { 13, 3 }, { 11, 4 }, { 12, 4 }, { 13, 4 } },
    channels = function(set)
      for y = 8, 11 do for x = 6, 9 do put(set, x, y) end end
      for y = 9, 10 do for x = 7, 8 do put(set, x, y, 0.0) end end
      path(set, { { 6, 8 }, { 5, 7 } }, 0.1, 0.1)
      path(set, { { 9, 8 }, { 10, 7 } }, 0.1, 0.1)
      run(set, 7, 11, 7, 13) run(set, 8, 11, 8, 13, 0.1)
    end,
  },
  leggings = {
    rim = { { 12, 4, 11 } },
    rivets = { { 5, 8 }, { 10, 8 } },
    gold = { { 4, 2 }, { 5, 2 }, { 6, 2 }, { 7, 2 }, { 8, 2 }, { 9, 2 }, { 10, 2 }, { 11, 2 }, { 4, 12 }, { 5, 12 }, { 10, 12 }, { 11, 12 } },
    cloth = { { 3, 5 }, { 3, 6 }, { 3, 7 }, { 12, 5 }, { 12, 6 }, { 12, 7 } },
    channels = function(set) run(set, 4, 4, 4, 11, 0.5) run(set, 11, 4, 11, 11, 0.5) end,
  },
  boots = {
    rim = { { 11, 2, 5 }, { 11, 10, 13 } },
    rivets = {},
    gold = { { 4, 4 }, { 11, 4 }, { 2, 11 }, { 3, 11 }, { 12, 11 }, { 13, 11 } },
    cloth = {},
    channels = function(set) run(set, 4, 5, 4, 9, 0.9) run(set, 11, 5, 11, 9, 0.9) end,
  },
}

local function icon(piece, firmament)
  local src = load(VANILLA .. "/item_netherite_" .. piece .. ".png")
  local spec = ICONS[piece]
  local set = cells()
  spec.channels(set)
  local img = plate(src)
  for _, seg in ipairs(spec.rim) do row(img, src, seg[1], seg[2], seg[3], SEETHE) end
  points(img, src, spec.rivets, rivet)
  cutChannels(img, src, set)
  if firmament then
    points(img, src, spec.gold, gold)
    points(img, src, spec.cloth, cloth)
  end
  fillChannels(img, src, set, firmament)
  save(img, "item/" .. (firmament and "firmament_" or "chthonian_") .. piece .. ".png")
end

-- Equipment layers ----------------------------------------------------------------------------------------------------------------------------

-- 64x32, netherite's layout: head 0..31 x 0..15 (sides from y 8), body 16..39 x 20..31, arms 40..55 x 16..25, boots on the legs 0..15 x 26..31
local function humanoid(firmament)
  local src = load(VANILLA .. "/entity_equipment_humanoid_netherite.png")
  local set = humanoidChannels(firmament)
  local img = plate(src)
  -- Seething Steel along the helmet's lower rim, the chest's hem, the pauldrons' lower edge and the boots' cuff
  edge(img, src, 0, 8, 31, 15, false, SEETHE)
  edge(img, src, 16, 20, 39, 31, false, SEETHE)
  edge(img, src, 40, 20, 55, 25, false, SEETHE)
  row(img, src, 27, 0, 15, SEETHE)
  for _, x in ipairs({ 1, 4, 18, 21, 26, 29 }) do rivet(img, src, x, 11) end
  for _, x in ipairs({ 45, 49, 53 }) do rivet(img, src, x, 23) end
  for _, x in ipairs({ 17, 21, 26, 30, 33, 38 }) do rivet(img, src, x, 29) end
  for _, x in ipairs({ 2, 9, 14 }) do rivet(img, src, x, 29) end
  cutChannels(img, src, set)
  if firmament then
    -- Orichalcum along the helmet's rim and crown edge, the pauldrons' lower edge, the chest's collar and hem, and the boots' cuff
    row(img, src, 8, 0, 31, ORI, GOLD_SHIFT)
    edge(img, src, 0, 8, 31, 15, false, ORI, GOLD_SHIFT)
    edge(img, src, 40, 20, 55, 25, false, ORI, GOLD_SHIFT)
    edge(img, src, 16, 20, 39, 31, true, ORI, GOLD_SHIFT)
    edge(img, src, 16, 20, 39, 31, false, ORI, GOLD_SHIFT)
    edge(img, src, 0, 26, 15, 31, true, ORI, GOLD_SHIFT)
    -- Pilgrim cloth over the shoulders: the pauldrons' tops and their first two rows
    box(img, src, 44, 16, 47, 19, CLOTH, CLOTH_SHIFT)
    box(img, src, 40, 20, 55, 21, CLOTH, CLOTH_SHIFT)
  end
  fillChannels(img, src, set, firmament)
  local name = firmament and "firmament" or "chthonian"
  save(img, "entity/equipment/humanoid/" .. name .. ".png")
  channelMap(src, set, firmament, name)
end

-- 64x32, netherite's layout: legs 0..15 x 16..26, the waist on the body 16..39 x 27..31
local function leggings(firmament)
  local src = load(VANILLA .. "/entity_equipment_humanoid_leggings_netherite.png")
  local set = leggingsChannels()
  local img = plate(src)
  edge(img, src, 0, 20, 15, 28, false, SEETHE)
  edge(img, src, 16, 27, 39, 31, false, SEETHE)
  for _, x in ipairs({ 5, 9, 13 }) do rivet(img, src, x, 22) end
  cutChannels(img, src, set)
  if firmament then
    edge(img, src, 16, 27, 39, 31, true, ORI, GOLD_SHIFT)
    edge(img, src, 0, 20, 15, 28, false, ORI, GOLD_SHIFT)
    -- Pilgrim cloth at the hips, on the waist's side faces
    box(img, src, 16, 28, 19, 29, CLOTH, CLOTH_SHIFT)
    box(img, src, 28, 28, 31, 29, CLOTH, CLOTH_SHIFT)
  end
  fillChannels(img, src, set, firmament)
  local name = firmament and "firmament" or "chthonian"
  save(img, "entity/equipment/humanoid_leggings/" .. name .. ".png")
  channelMap(src, set, firmament, name .. "_leggings")
end

-- Template --------------------------------------------------------------------------------------------------------------------------------

local function template()
  local src = load(VANILLA .. "/item_netherite_upgrade_smithing_template.png")
  local img = Image(16, 16, ColorMode.RGB)
  for y = 0, 15 do
    for x = 0, 15 do
      local v = src:getPixel(x, y)
      if pc.rgbaA(v) > 0 then
        -- Netherite's cyan arrow becomes a Seething Steel one, its red plate voidstone
        if pc.rgbaB(v) > pc.rgbaR(v) then
          img:drawPixel(x, y, read(ARROW, lum(v) * 0.8))
        else
          img:drawPixel(x, y, read(PLATE, lum(v) * 1.15))
        end
      end
    end
  end
  -- The arrow's brightest pixel keeps a glint
  local best, bx, by = -1, 0, 0
  for y = 0, 15 do
    for x = 0, 15 do
      local v = src:getPixel(x, y)
      if pc.rgbaA(v) > 0 and pc.rgbaB(v) > pc.rgbaR(v) and lum(v) > best then best, bx, by = lum(v), x, y end
    end
  end
  img:drawPixel(bx, by, GLINT)
  save(img, "item/chthonian_upgrade_smithing_template.png")
end

-- Drawn from nothing ------------------------------------------------------------------------------------------------------------------------

local function grid(rows, palette, path)
  local img = Image(16, 16, ColorMode.RGB)
  for y, line in ipairs(rows) do
    if #line ~= 16 then error(path .. " row " .. y .. " is " .. #line .. " wide") end
    for x = 1, 16 do
      local ch = line:sub(x, x)
      if ch ~= "." then
        local hex = palette[ch]
        if not hex then error(path .. ": no colour for " .. ch) end
        local c = rgb(hex)
        img:drawPixel(x - 1, y - 1, pc.rgba(c[1], c[2], c[3], 255))
      end
    end
  end
  save(img, path)
end

-- A plate torn off an automaton: bent along a crease, its right edge torn bright, a strip of brass along its left
local SALVAGE = {
  o = 0x120E15, a = 0x2A2330, b = 0x36303D, c = 0x47434F, d = 0x5E5C69, t = 0x7E7C89,
  r = 0x86848F, s = 0x16111A, y = 0x5E4520, Y = 0x93702F, Z = 0xBF9446,
}
local function salvaged()
  grid({
    "................",
    "....oooooo......",
    "...oZYddccoo....",
    "...oZYcbbbccoo..",
    "..oZYyrbbbbccto.",
    "..oZYysbbbrbcto.",
    "..oYybbbbbsbbto.",
    ".oZYybbbbbbbcto.",
    ".oYyaaaaaaaaato.",
    ".oZYyrdcccccdto.",
    "oZYyasccbbbbcto.",
    "oYyabbbbbrbbto..",
    "oyyaabbbbsbto...",
    ".ooaaabbbbto....",
    "...oooaaato.....",
    "......ooo.......",
  }, SALVAGE, "item/salvaged_plating.png")
end

-- A thick forged plate seen from above its front edge: bevelled top, rivets at the corners, one Seething Steel inlay, and two rows of its edge
local CPLATE = {
  o = 0x120E15, d = 0x63626F, c = 0x514F5B, b = 0x433F4C, a = 0x36303D, e = 0x64272A, E = 0x8C362B,
  r = 0x86848F, s = 0x16111A, f = 0x2A2330, g = 0x1E1722,
}
local function chthonianPlate()
  grid({
    "................",
    "................",
    "..oooooooooooo..",
    ".oddddddddddddo.",
    ".odcccccccccccdo",
    ".ocrbbcbbabbrbco",
    ".ocsbabbbbcbsbco",
    ".ocbbbbcbbbbabco",
    ".oeeeeeEeeeeeeeo",
    ".ocbabbbbcbbbbco",
    ".ocrbbbcbbbarbco",
    ".oasaaafaaaasaao",
    ".offffffffffffo.",
    ".oggggggggggggo.",
    "..oooooooooooo..",
    "................",
  }, CPLATE, "item/chthonian_plate.png")
end

for _, piece in ipairs({ "helmet", "chestplate", "leggings", "boots" }) do
  icon(piece, false)
  icon(piece, true)
end
humanoid(false)
humanoid(true)
leggings(false)
leggings(true)
template()
salvaged()
chthonianPlate()
print("chthonian_armour: wrote 19 textures into " .. OUT)
