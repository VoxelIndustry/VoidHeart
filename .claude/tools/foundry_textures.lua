-- The Foundry's machines: the drop press's housing, hammer and ram, the die it beats on, and the running belt.
-- Dark cast steel in smooth basalt's greys, with Seething Steel's red-brown for the paint and the worn spots polished bright.
--
-- "C:/Program Files (x86)/Steam/steamapps/common/Aseprite/Aseprite.exe" -b --script-param "out=src/main/resources/assets/voidheart/textures/block" --script .claude/tools/foundry_textures.lua

local out = app.params["out"] or "."
local pc = app.pixelColor

local function hex(h)
  return pc.rgba(tonumber(h:sub(2, 3), 16), tonumber(h:sub(4, 5), 16), tonumber(h:sub(6, 7), 16), 255)
end

local DEEP = hex("#1B2632")
local DARK = hex("#32333D")
local STEEL = hex("#3A3B48")
local MID = hex("#4F4B4F")
local LIGHT = hex("#5C5C5C")
local PALE = hex("#696969")
local SHINE = hex("#747474")
local POLISH = hex("#8E8E92")
local RUST_DARK = hex("#2E181C")
local RUST = hex("#512124")
local PAINT = hex("#7A302F")
local PAINT_LIT = hex("#93403C")
local BELT_GROOVE = hex("#1A1612")
local BELT = hex("#2E2822")
local BELT_RIDGE = hex("#463C30")
local BELT_WORN = hex("#54483A")

-- A fixed scatter, so a texture comes out the same every run
local seed = 1337
local function rand(n)
  seed = (seed * 1103515245 + 12345) % 2147483648
  return seed % n
end

local function canvas(h)
  return Image(16, h or 16, ColorMode.RGB)
end

local function mottled(img, a, b, c, y0, y1)
  for y = y0 or 0, (y1 or img.height - 1) do
    for x = 0, 15 do
      local r = rand(10)
      img:drawPixel(x, y, r < 2 and c or (r < 6 and a or b))
    end
  end
end

local function rivet(img, x, y)
  img:drawPixel(x, y, SHINE)
  img:drawPixel(x + 1, y + 1, DEEP)
  img:drawPixel(x + 1, y, MID)
  img:drawPixel(x, y + 1, DARK)
end

local function frame(img, colour)
  for i = 0, 15 do
    img:drawPixel(i, 0, colour)
    img:drawPixel(i, 15, DEEP)
    img:drawPixel(0, i, colour)
    img:drawPixel(15, i, DEEP)
  end
end

-- Housing sides: riveted cast plate crossed by a band of Seething Steel paint, worn at its edges
local function housing()
  local img = canvas()
  mottled(img, STEEL, MID, DARK)
  for y = 6, 9 do
    for x = 1, 14 do
      local colour = (y == 6) and PAINT_LIT or ((y == 9) and RUST or PAINT)
      if rand(9) == 0 then colour = RUST_DARK end
      img:drawPixel(x, y, colour)
    end
  end
  frame(img, LIGHT)
  rivet(img, 2, 2)
  rivet(img, 12, 2)
  rivet(img, 2, 12)
  rivet(img, 12, 12)
  img:saveAs(out .. "/drop_press.png")
end

-- Underside: the slot the ram runs through, its rim polished by the stroke
local function housingBottom()
  local img = canvas()
  mottled(img, STEEL, MID, DARK)
  frame(img, LIGHT)
  for y = 4, 11 do
    for x = 4, 11 do
      local rim = x == 4 or x == 11 or y == 4 or y == 11
      img:drawPixel(x, y, rim and ((x + y) % 3 == 0 and POLISH or PALE) or DEEP)
    end
  end
  img:saveAs(out .. "/drop_press_bottom.png")
end

local function housingTop()
  local img = canvas()
  mottled(img, DARK, STEEL, DEEP)
  frame(img, MID)
  rivet(img, 7, 7)
  img:saveAs(out .. "/drop_press_top.png")
end

-- The hammer's sides: heavy dark steel with Seething Steel rust creeping up from where it lands
local function hammer()
  local img = canvas()
  mottled(img, MID, LIGHT, STEEL)
  for y = 11, 15 do
    for x = 0, 15 do
      if rand(16 - y + 1) < 2 then img:drawPixel(x, y, (rand(2) == 0) and RUST or RUST_DARK) end
    end
  end
  for x = 0, 15 do
    img:drawPixel(x, 0, SHINE)
    img:drawPixel(x, 15, DEEP)
  end
  img:saveAs(out .. "/drop_press_hammer.png")
end

-- Its striking face, polished by every blow and scored across
local function hammerFace()
  local img = canvas()
  mottled(img, PALE, SHINE, LIGHT)
  for i = 1, 5 do
    local y = rand(14) + 1
    local x0 = rand(8)
    for x = x0, x0 + 4 + rand(5) do
      if x < 16 then img:drawPixel(x, y, POLISH) end
    end
  end
  frame(img, LIGHT)
  img:saveAs(out .. "/drop_press_hammer_face.png")
end

-- The ram: a turned rod, light down one side and dark down the other
local function ram()
  local img = canvas()
  local columns = { DEEP, DARK, STEEL, MID, LIGHT, PALE, SHINE, POLISH, SHINE, PALE, LIGHT, MID, STEEL, DARK, DEEP, DEEP }
  for y = 0, 15 do
    for x = 0, 15 do
      local colour = columns[x + 1]
      if rand(12) == 0 then colour = (x > 4 and x < 10) and PALE or STEEL end
      img:drawPixel(x, y, colour)
    end
  end
  img:saveAs(out .. "/drop_press_ram.png")
end

-- The die's top: a bolted plate, bright and scored in the middle where the hammer lands
local function dieTop()
  local img = canvas()
  mottled(img, MID, LIGHT, STEEL)
  for y = 4, 11 do
    for x = 4, 11 do
      local r = rand(7)
      img:drawPixel(x, y, r == 0 and POLISH or (r < 4 and SHINE or PALE))
    end
  end
  for i = 1, 3 do
    local y = 5 + rand(6)
    for x = 4, 11 do
      if rand(3) > 0 then img:drawPixel(x, y, POLISH) end
    end
  end
  frame(img, PALE)
  rivet(img, 1, 1)
  rivet(img, 13, 1)
  rivet(img, 1, 13)
  rivet(img, 13, 13)
  img:saveAs(out .. "/press_die.png")
end

-- Its sides: the plate's edge over the basalt bed it is set into
local function dieSide()
  local img = canvas()
  mottled(img, STEEL, DARK, MID, 4, 15)
  for x = 0, 15 do
    img:drawPixel(x, 0, SHINE)
    img:drawPixel(x, 1, LIGHT)
    img:drawPixel(x, 2, (rand(4) == 0) and PALE or MID)
    img:drawPixel(x, 3, DEEP)
  end
  img:saveAs(out .. "/press_die_side.png")
end

-- The belt, eight frames scrolling a block toward the top of the texture, which a block facing north carries north.
-- Slats every four pixels between steel rails, with scuffs that ride along with the belt.
local FRAMES = 8
local function beltTop()
  local img = canvas(16 * FRAMES)
  local scuffs = {}
  for i = 1, 6 do
    scuffs[#scuffs + 1] = { x = 2 + rand(12), v = rand(16) }
  end
  for frame = 0, FRAMES - 1 do
    for y = 0, 15 do
      local v = (y + frame * 2) % 16
      for x = 0, 15 do
        local colour
        if x <= 1 or x >= 14 then
          colour = (x == 0 or x == 15) and DARK or ((v % 8 == 3) and SHINE or MID)
        else
          local slat = v % 4
          colour = slat == 0 and BELT_GROOVE or (slat == 1 and BELT_RIDGE or BELT)
          for _, scuff in ipairs(scuffs) do
            if scuff.x == x and scuff.v == v and slat ~= 0 then colour = BELT_WORN end
          end
        end
        img:drawPixel(x, frame * 16 + y, colour)
      end
    end
  end
  img:saveAs(out .. "/conveyor_top.png")
  local meta = io.open(out .. "/conveyor_top.png.mcmeta", "w")
  meta:write('{\n  "animation": {\n    "frametime": 1\n  }\n}\n')
  meta:close()
end

-- The belt's frame: a steel rail over dark side plates, with the rollers' axles showing
local function beltSide()
  local img = canvas()
  mottled(img, DARK, STEEL, DEEP, 2, 15)
  for x = 0, 15 do
    img:drawPixel(x, 0, BELT_RIDGE)
    img:drawPixel(x, 1, LIGHT)
    img:drawPixel(x, 2, MID)
    img:drawPixel(x, 15, DEEP)
  end
  for _, cx in ipairs({ 3, 11 }) do
    for dy = -2, 2 do
      for dx = -2, 2 do
        local d = dx * dx + dy * dy
        if d <= 5 then img:drawPixel(cx + dx, 8 + dy, d <= 1 and SHINE or (d <= 2 and PALE or MID)) end
      end
    end
    img:drawPixel(cx, 8, DEEP)
  end
  img:saveAs(out .. "/conveyor_side.png")
end

housing()
housingBottom()
housingTop()
hammer()
hammerFace()
ram()
dieTop()
dieSide()
beltTop()
beltSide()
print("foundry textures written to " .. out)
