-- Draws a garden's bud's sheet, 128 by 128, laid out as GardenBudRender reads it: the husk in greys for its strains' greens to tint, the amber of its seams,
-- the crimson its split opens on, and its stem in greys, 8 by 48 a side for four sides.
-- Params: out=<png>
local pc = app.pixelColor
local img = Image(128, 128, ColorMode.RGB)
local function hex(s) return pc.rgba(tonumber(s:sub(1,2),16), tonumber(s:sub(3,4),16), tonumber(s:sub(5,6),16), 255) end
local function grey(v) return pc.rgba(v, v, v, 255) end
local function hash(x, y, salt)
  local h = (x * 374761393 + y * 668265263 + salt * 2246822519) % 4294967296
  h = ((h ~ (h >> 13)) * 1274126177) % 4294967296
  return (h ~ (h >> 16)) % 1000 / 1000
end

-- Husk: ribs down its length wandering a pixel, each lit on one side, with short pale hairs between them
local HUSK = { 112, 138, 160, 178, 200 }
local ribs = {}
do local x = 0; local k = 0; while x < 48 do ribs[#ribs + 1] = x; k = k + 1; x = x + 5 + math.floor(hash(k, 3, 5) * 4) end end
for y = 0, 47 do
  for x = 0, 47 do
    local shade = 4
    for i, r in ipairs(ribs) do
      local at = r + math.floor(math.sin(y / 9 + i * 1.7) * 1.2 + 0.5)
      if x == at then shade = 2 elseif x == at + 1 then shade = 5 elseif x == at - 1 then shade = 3 end
    end
    local n = hash(x, y, 17)
    if n < 0.14 then shade = math.max(1, shade - 1) elseif n > 0.9 then shade = math.min(5, shade + 1) end
    img:drawPixel(x, y, grey(HUSK[shade]))
  end
end
for i = 1, 70 do
  local x, y = math.floor(hash(i, 1, 23) * 48), math.floor(hash(i, 2, 29) * 46)
  img:drawPixel(x, y, grey(236)); img:drawPixel(x, y + 1, grey(214))
end

-- Seams: dull amber, brightest in patches
local AMBER = { hex("7A4A16"), hex("96601C"), hex("B47A26"), hex("D09A3C") }
for y = 0, 47 do
  for x = 0, 47 do
    local glow = math.sin(x / 5 + y / 8) + math.sin(y / 5 - x / 11) + (hash(x, y, 31) - 0.5) * 1.6
    img:drawPixel(48 + x, y, AMBER[glow > 1.1 and 4 or glow > 0.1 and 3 or glow > -0.9 and 2 or 1])
  end
end

-- What shows in the split: folded crimson, dark in its folds
local CRIMSON = { hex("2A060C"), hex("540C18"), hex("8A1426"), hex("B81E34"), hex("DA3A4A") }
for y = 0, 47 do
  for x = 0, 47 do
    local fold = math.sin((x + math.sin(y / 6) * 2) * 1.05) * 1.3 + (hash(x, y, 41) - 0.5)
    img:drawPixel(x, 48 + y, CRIMSON[math.max(1, math.min(5, math.floor(fold * 1.1 + 3.1)))])
  end
end

-- The stem: fibres along it, darker at its edges, with a hair here and there
for side = 0, 3 do
  for y = 0, 47 do
    for x = 0, 7 do
      local v = (x == 0 or x == 7) and 92 or x == 1 and 110 or x == 3 and 134 or 120
      local n = hash(x + side * 8, y // 3, 53)
      if n < 0.2 then v = v - 14 elseif n > 0.85 then v = v + 16 end
      if hash(x + side * 8, y, 59) > 0.965 then v = 170 end
      img:drawPixel(48 + side * 8 + x, 48 + y, grey(v))
    end
  end
end
img:saveAs(app.params["out"])
