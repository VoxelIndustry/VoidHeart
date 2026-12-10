-- Draws an archive's rolling stacks: the rail set in the floor under a bay, and the ends of its carriages.
-- The rail is a thin bronze bar in a dark groove down the middle of the archive's small floor tiles, running the texture's height so rails join
-- from block to block. A carriage's end is a panel of polished voidstone; its crank wheel and its label holder each span the two blocks of the end,
-- drawn once on a 32 wide sheet and cut into a left and a right half.
-- Usage: Aseprite -b --script-param "tile=<voidstone_tile_small.png>" --script-param "polished=<voidstone_polished.png>" --script-param "out=<folder>" --script stack_textures.lua
local pc = app.pixelColor

local function hex(value)
  return pc.rgba((value >> 16) & 0xFF, (value >> 8) & 0xFF, value & 0xFF, 255)
end

local GROOVE = hex(0x1B1017)
local SHADOW = hex(0x261B29)
local SEAM = hex(0x2D262F)
local LIGHT = hex(0x45464B)
local BRONZE_HIGH = hex(0x8A6238)
local BRONZE = hex(0x6A4A2E)
local BRONZE_DARK = hex(0x4A3220)
local GLINT = hex(0xB48A58)
local CARD = hex(0x6E6458)
local CARD_DARK = hex(0x5A5148)
local INK = hex(0x3B353E)

local function load(path)
  local sprite = app.open(path)
  local img = Image(sprite.width, sprite.height, ColorMode.RGB)
  img:drawSprite(sprite, 1)
  sprite:close()
  return img
end

local out = app.params["out"]

local function save(img, name)
  img:saveAs(out .. "/" .. name .. ".png")
end

-- The rail: a groove down the middle, the bar in it lit on one side, a bolt now and then holding it down
local function rail(tile)
  local img = tile:clone()
  for y = 0, 15 do
    img:drawPixel(6, y, GROOVE)
    img:drawPixel(9, y, GROOVE)
    img:drawPixel(7, y, (y == 5 or y == 13) and GLINT or BRONZE_HIGH)
    img:drawPixel(8, y, BRONZE)
  end
  for _, y in ipairs({ 3, 11 }) do
    img:drawPixel(5, y, BRONZE_DARK)
    img:drawPixel(10, y, BRONZE_DARK)
  end
  return img
end

-- A plain stretch of the end: polished stone, a dark course at its foot and a lit one at its head, so the panels stack as courses
local function panel(polished)
  local img = polished:clone()
  for x = 0, 15 do
    img:drawPixel(x, 15, SHADOW)
    img:drawPixel(x, 0, LIGHT)
  end
  return img
end

-- Two panels side by side, the outer edges of the end darkened so the pair reads as one end
local function pair(polished)
  local sheet = Image(32, 16, ColorMode.RGB)
  local half = panel(polished)
  sheet:drawImage(half, Point(0, 0))
  sheet:drawImage(half, Point(16, 0))
  for y = 0, 15 do
    sheet:drawPixel(0, y, SEAM)
    sheet:drawPixel(31, y, SEAM)
  end
  return sheet
end

local CX, CY = 15.5, 7.5

-- The crank wheel: a bronze rim, four spokes, a hub glinting where the halves meet and a knob to turn it by
local function wheel(polished)
  local sheet = pair(polished)
  local spokes = { math.rad(45), math.rad(135), math.rad(225), math.rad(315) }
  local parts = {}
  for y = 0, 15 do
    for x = 0, 31 do
      local dx, dy = x + 0.5 - CX - 0.5, y + 0.5 - CY - 0.5
      local d = math.sqrt(dx * dx + dy * dy)
      local color = nil
      if d >= 4.6 and d <= 6.2 then
        -- Lit from the upper left
        if dx + dy < -1.5 then
          color = BRONZE_HIGH
        elseif dx + dy > 2.5 then
          color = BRONZE_DARK
        else
          color = BRONZE
        end
      elseif d < 1.4 then
        color = GLINT
      elseif d < 4.6 then
        for _, angle in ipairs(spokes) do
          local ux, uy = math.cos(angle), -math.sin(angle)
          local along = dx * ux + dy * uy
          local across = math.abs(dx * uy - dy * ux)
          if along > 0 and across < 0.62 then
            color = BRONZE
          end
        end
      end
      if color then
        parts[#parts + 1] = { x, y, color }
      end
    end
  end
  -- A shadow a pixel down and to the right, then the wheel over it
  for _, part in ipairs(parts) do
    local x, y = part[1] + 1, part[2] + 1
    if x <= 31 and y <= 15 then
      sheet:drawPixel(x, y, SHADOW)
    end
  end
  for _, part in ipairs(parts) do
    sheet:drawPixel(part[1], part[2], part[3])
  end
  -- The knob, out on the rim at the upper right
  for _, at in ipairs({ { 20, 3 }, { 21, 3 }, { 20, 2 } }) do
    sheet:drawPixel(at[1], at[2], GLINT)
  end
  sheet:drawPixel(21, 4, BRONZE_DARK)
  return sheet
end

-- The label holder: a thin bronze frame round a faded card, a line of shelfmarks on it
local function label(polished)
  local sheet = pair(polished)
  local x0, y0, x1, y1 = 10, 4, 21, 9
  for x = x0 + 1, x1 + 1 do
    sheet:drawPixel(x, y1 + 1, SHADOW)
  end
  for y = y0 + 1, y1 + 1 do
    sheet:drawPixel(x1 + 1, y, SHADOW)
  end
  for x = x0, x1 do
    sheet:drawPixel(x, y0, BRONZE_HIGH)
    sheet:drawPixel(x, y1, BRONZE_DARK)
  end
  for y = y0, y1 do
    sheet:drawPixel(x0, y, BRONZE_HIGH)
    sheet:drawPixel(x1, y, BRONZE)
  end
  for y = y0 + 1, y1 - 1 do
    for x = x0 + 1, x1 - 1 do
      sheet:drawPixel(x, y, (x + y) % 7 == 0 and CARD_DARK or CARD)
    end
  end
  for _, x in ipairs({ 12, 13, 15, 17, 18, 19 }) do
    sheet:drawPixel(x, 6, INK)
  end
  for _, x in ipairs({ 12, 14, 15, 16 }) do
    sheet:drawPixel(x, 7, INK)
  end
  sheet:drawPixel(x0 + 1, y0 + 1, GLINT)
  return sheet
end

local function halves(sheet, name)
  local left = Image(16, 16, ColorMode.RGB)
  local right = Image(16, 16, ColorMode.RGB)
  left:drawImage(sheet, Point(0, 0))
  right:drawImage(sheet, Point(-16, 0))
  save(left, name .. "_left")
  save(right, name .. "_right")
end

local tile = load(app.params["tile"])
local polished = load(app.params["polished"])
save(rail(tile), "stack_rail_top")
save(panel(polished), "stack_end")
halves(wheel(polished), "stack_end_wheel")
halves(label(polished), "stack_end_label")
