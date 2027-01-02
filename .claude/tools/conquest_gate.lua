-- Draws what a conquest portal's ring wears: the inlay laid along the edge of each brick nearest the opening, with the vein that wakes in it, the core's
-- socket and its gem, asleep and lit, and the plain sheets its opening shows where its own shaders can't run.
-- Aseprite.exe -b --script-param "out=src/main/resources/assets/voidheart/textures" --script .claude/tools/conquest_gate.lua

local out = app.params["out"]
local pc = app.pixelColor
math.randomseed(41)

local function hex(value, alpha)
  return pc.rgba(tonumber(value:sub(1, 2), 16), tonumber(value:sub(3, 4), 16), tonumber(value:sub(5, 6), 16), alpha or 255)
end

local function pick(ramp, shade)
  return hex(ramp[math.max(1, math.min(#ramp, math.floor(shade + 0.5)))])
end

local function draw(name, paint)
  local image = Image(16, 16, ColorMode.RGB)
  for y = 0, 15 do
    for x = 0, 15 do
      local value = paint(x, y)
      if value then
        image:drawPixel(x, y, value)
      end
    end
  end
  image:saveAs(out .. "/block/conquest/" .. name .. ".png")
end

local BRONZE = { "33271F", "4B3A2A", "6A5238", "856A46", "9C7F55" }
local HOLLOW = { "0A080F", "120E1A", "1A1526" }

-- Row 0 is the edge nearest the opening. The line runs on from block to block, worn duller in places, over a groove that only shows as a shade
draw("gate_inlay", function(x, y)
  if y == 1 then
    return pick(BRONZE, ((x >= 4 and x <= 6) or x == 12) and 1.6 or 3 + (math.random() - 0.5) * 0.9)
  elseif y == 2 then
    return hex(HOLLOW[3])
  end
end)
draw("gate_inlay_lit", function(x, y)
  if y == 2 then
    return hex(x == 9 and "B48CF5" or (x == 8 or x == 10) and "6B46B8" or "33225C")
  end
end)

draw("gate_metal", function(x, y)
  local shade = 3 + (y % 8 == 0 and 1.2 or y % 8 == 7 and -1.2 or 0) + (math.random() - 0.5) * 1.5
  return pick(BRONZE, shade)
end)
draw("gate_hollow", function(x, y)
  return pick(HOLLOW, 1.8 + (math.random() - 0.5) * 1.6)
end)

-- Cut in facets: a table, four slopes round it, light from over the left
local function gem(ramp)
  return function(x, y)
    local gx, gy = x % 4, y % 4
    local shade = 3
    if gx == 0 or gy == 0 then
      shade = 4
    end
    if gx == 3 or gy == 3 then
      shade = 1.8
    end
    if gx == 1 and gy == 1 then
      shade = 5
    end
    return pick(ramp, shade)
  end
end
draw("gate_gem", gem({ "1B1430", "251B40", "33265A", "433273", "5A4694" }))
draw("gate_gem_lit", gem({ "5B2FC0", "7D4AE0", "9A66F2", "BF97FF", "F0E6FF" }))

local function sheet(ramp, alpha)
  return function(x, y)
    local wave = math.sin((x + 2 * y) * math.pi / 8) + math.sin((2 * x - y) * math.pi / 8 + 1) + math.cos(x * math.pi / 4 + y * math.pi / 8)
    local shade = ramp[math.max(1, math.min(#ramp, math.floor(2.5 + wave * 0.6)))]
    return hex(shade, alpha)
  end
end
draw("gate_veil_day", sheet({ "93B8DE", "A5C6E8", "B9D5F0", "D3E6F7" }, 215))
draw("gate_veil_night", sheet({ "120B22", "1B1033", "281848", "3A2466" }, 235))
