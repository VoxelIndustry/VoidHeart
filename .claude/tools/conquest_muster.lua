-- Draws what leads and guides a squad: entity/conquest/commanding_skull.png with what of it glows, whose tiles CommandingSkullRender picks by kind and side,
-- the leather of a skull's perch and the four tops of a waymark, its chevrons a sixteenth of a turn further round in each, with the glint of each.
-- Aseprite.exe -b --script-param "out=src/main/resources/assets/voidheart/textures" --script .claude/tools/conquest_muster.lua

local out = app.params["out"]
local pc = app.pixelColor
math.randomseed(67)

local function hex(value, alpha)
  return pc.rgba(tonumber(value:sub(1, 2), 16), tonumber(value:sub(3, 4), 16), tonumber(value:sub(5, 6), 16), alpha or 255)
end

local function pick(ramp, shade)
  return hex(ramp[math.max(1, math.min(#ramp, math.floor(shade + 0.5)))])
end

local sheet, glow = Image(128, 128, ColorMode.RGB), Image(128, 128, ColorMode.RGB)

-- A tile's rows climb: row 8 of a bone's is the height its eyes stand on, row 0 of a hood's its hem
local function tile(index, image, paint)
  for y = 0, 15 do
    for x = 0, 15 do
      local value = paint(x, y)
      if value then
        image:drawPixel(index % 8 * 16 + x, index // 8 * 16 + y, value)
      end
    end
  end
end

local BONE = { "1D1C25", "2A2A33", "33333D", "3A3A45", "41414D", "4B4B59", "585868" }

-- Old casting: darker toward its foot, worn pale along its brow and crown, its seams and cracks near black
local function bone(cracks, seams)
  local dark = {}
  for _, line in ipairs(cracks) do
    for i = 1, #line - 1 do
      local a, b = line[i], line[i + 1]
      local steps = math.max(math.abs(b[1] - a[1]), math.abs(b[2] - a[2]), 1)
      for s = 0, steps do
        local x, y = math.floor(a[1] + (b[1] - a[1]) * s / steps + 0.5), math.floor(a[2] + (b[2] - a[2]) * s / steps + 0.5)
        dark[(y + 8) * 16 + x + 8] = true
      end
    end
  end
  return function(x, y)
    local at = y * 16 + x
    if dark[at] then
      return pick(BONE, 1 + math.random() * 0.8)
    end
    local up = y - 8
    local shade = 3.6 + up * 0.17 + (math.random() - 0.5) * 1.5
    if up == 3 or up == 6 then
      shade = shade + 0.9
    end
    if dark[at - 16] or dark[at - 1] then
      shade = shade + 0.8
    end
    for _, seam in ipairs(seams) do
      if up == seam then
        shade = shade - 1.4
      end
    end
    return pick(BONE, shade)
  end
end
tile(0, sheet, bone({ { { 2, 6 }, { 2, 5 }, { 3, 4 } }, { { -4, -1 }, { -4, -1 } }, { { -2, -2 }, { -1, -3 } } }, { 2 }))
tile(1, sheet, bone({ { { -1, 6 }, { 0, 5 }, { -1, 3 }, { 0, 2 }, { -1, 0 } }, { { -4, 3 }, { -3, 2 } } }, { -1 }))
tile(2, sheet, bone({ { { -4, -1 }, { -2, 0 }, { 0, -1 }, { 2, 0 }, { 4, -1 } }, { { 0, 0 }, { 0, 1 }, { 1, 2 }, { 0, 4 } } }, {}))
tile(3, sheet, bone({ { { -4, 3 }, { -2, 5 }, { 0, 6 }, { 2, 5 }, { 4, 3 } }, { { 0, 5 }, { 0, 6 } } }, { 0 }))

-- Hide cut in panels, dark along its hems
local LEATHER = { "35211A", "4A2E20", "5A3826", "67412C", "744B33", "835840" }
local function leather(ramp, base, hem)
  return function(x, y)
    local blotch = math.sin(x * 0.8 + y * 0.4) + math.cos(y * 0.9 - x * 0.3)
    local shade = base + blotch * 0.45 + (math.random() - 0.5) * 1.2
    if hem and (y == 7 or y == 1) then
      shade = shade + (y == 7 and 0.9 or -0.9)
    end
    if hem and x % 3 == 0 and y == 1 then
      return hex("9B8262")
    end
    return pick(ramp, shade)
  end
end
for side = 4, 7 do
  tile(side, sheet, leather(LEATHER, 3.6, side ~= 6))
end
tile(17, sheet, leather(LEATHER, 2.5, false))
tile(18, sheet, leather({ "1E1411", "2A1B15", "35221A", "402A20" }, 2.4, false))

-- Teeth stand a pixel wide, every other one a shade back, dark at the gum and worn at the tip
local IVORY = { "8E8468", "AFA486", "C8BD9C", "DAD0AF", "E9E1C4" }
local function teeth(x, y)
  local shade = (x % 2 == 0 and 4.4 or 3.1) + (math.random() - 0.5) * 0.6
  if y == 3 then
    shade = shade - 1.3
  elseif y == 1 then
    shade = shade + 0.5
  end
  return pick(IVORY, shade)
end
tile(8, sheet, teeth)
tile(9, sheet, teeth)
tile(19, sheet, function(x, y)
  return pick(IVORY, (x == 7 and 2.6 or 4.2) + (math.random() - 0.5))
end)

-- Lead gone dull, a rivet every third pixel of the band
local LEAD = { "3E4250", "4E5363", "5E6475", "707789", "8C94A6" }
tile(10, sheet, function(x, y)
  if y == 12 and x % 3 == 1 then
    return hex("A3ABBB")
  end
  return pick(LEAD, 2.8 + (math.random() - 0.5) * 1.6)
end)

local SOCKET = { "08070C", "0C0B11", "121019" }
local function socket()
  return pick(SOCKET, 1 + math.random() * 2)
end
tile(11, sheet, socket)
tile(12, sheet, socket)
tile(13, sheet, socket)

-- The Experience Skull's own greens, its pale heart kept for the eyes
local SPARKS = { [14] = "A9EE86", [15] = "3F9F86", [16] = "4C8F40" }
for index, value in pairs(SPARKS) do
  tile(index, sheet, function() return hex(value) end)
  tile(index, glow, function() return hex(value) end)
end
tile(12, glow, function() return hex("F2FFD0") end)
tile(13, glow, function() return hex("7BE65C") end)
-- What an eye throws on the dark round it, in flat steps
for y = 0, 4 do
  for x = 0, 4 do
    local out = math.abs(x - 2) + math.abs(y - 2)
    if out < 4 then
      glow:drawPixel(80 + x, 32 + y, hex("59C247", out == 3 and 34 or 68))
    end
  end
end

-- Card gone brown at its edges, a crease every fifth row, foxed here and there
local CARD = { "8F784E", "B0966A", "CBB388", "DDC89E", "E9D8B1", "F3E6C6" }
for y = 0, 19 do
  for x = 0, 7 do
    local shade = 4.7 + (math.random() - 0.5) * 0.9
    if x == 0 or x == 7 then
      shade = shade - 1.2
    end
    if y % 5 == 0 then
      shade = shade - 1.8
    end
    if math.random() < 0.05 then
      shade = shade - 1.4
    end
    sheet:drawPixel(64 + x, 32 + y, pick(CARD, shade))
    glow:drawPixel(72 + x, 32 + y, hex("8CF06A"))
  end
end
sheet:saveAs(out .. "/entity/conquest/commanding_skull.png")
glow:saveAs(out .. "/entity/conquest/commanding_skull_glow.png")

-- Strips of the same hide wound round a perch, one over the next
local wrap = Image(16, 16, ColorMode.RGB)
for y = 0, 15 do
  for x = 0, 15 do
    local across = (x + y // 3) % 4
    local shade = 3.2 + (across == 0 and -1.7 or across == 1 and 0.8 or 0) + (math.random() - 0.5) * 1.1
    wrap:drawPixel(x, y, pick(LEATHER, shade))
  end
end
wrap:saveAs(out .. "/block/conquest/perch_leather.png")

-- A plate's top: a rim, a sunken field, two chevrons let into it in bronze and the glint behind them
local function read(path)
  local sprite = app.open(out .. "/" .. path .. ".png")
  local image = Image(sprite.width, sprite.height, ColorMode.RGB)
  image:drawSprite(sprite, 1)
  sprite:close()
  return image
end
local stone = read("block/voidstone_polished")
local BRONZE = { "4B3A2A", "6A5238", "856A46", "9C7F55" }

for turn = 0, 3 do
  local yaw = math.rad(22.5 * turn)
  local fx, fy = -math.sin(yaw), math.cos(yaw)
  local top, lit = Image(16, 16, ColorMode.RGB), Image(16, 16, ColorMode.RGB)
  for y = 0, 15 do
    for x = 0, 15 do
      local px, py = x + 0.5, y + 0.5
      local v = stone:getPixel(x, y)
      local field = x >= 3 and x < 13 and y >= 3 and y < 13
      local share = field and (x == 3 or y == 3) and 55 or field and 78 or 108
      top:drawPixel(x, y, pc.rgba(math.min(255, pc.rgbaR(v) * share // 100), math.min(255, pc.rgbaG(v) * share // 100), math.min(255, pc.rgbaB(v) * share // 100), 255))
      local ahead, aside = (px - 8) * fx + (py - 8) * fy, math.abs((px - 8) * fy - (py - 8) * fx)
      local bent = ahead + aside
      if field and aside < 4.2 and (bent > 2.05 and bent <= 4.9 or bent > -2.2 and bent <= 0.3) then
        top:drawPixel(x, y, pick(BRONZE, 3 + (math.random() - 0.5) * 1.4))
      end
      if field and aside < 1 and ahead < -3 then
        top:drawPixel(x, y, hex("3B5A41"))
        lit:drawPixel(x, y, hex((x + y) % 2 == 0 and "A8F08A" or "7BE36A"))
      end
    end
  end
  top:saveAs(out .. "/block/conquest/waymark_" .. turn .. ".png")
  lit:saveAs(out .. "/block/conquest/waymark_glint_" .. turn .. ".png")
end
