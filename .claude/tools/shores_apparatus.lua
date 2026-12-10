-- The sealed apparatus's frame sheet (rows 0-79 steel, 80-111 brass, 112-127 black blood, which SealedApparatusModel's boxes take their pixels from)
-- and its foot's block texture. Run from the repository root: Aseprite.exe -b --script ".claude/tools/shores_apparatus.lua" [--script-param "out=..."]

local pc = app.pixelColor
local OUT = app.params["out"] or "src/main/resources/assets/voidheart"

local function hex(h)
  return pc.rgba(tonumber(h:sub(1, 2), 16), tonumber(h:sub(3, 4), 16), tonumber(h:sub(5, 6), 16), 255)
end

local function ramp(list)
  local colors = {}
  for i, h in ipairs(list) do colors[i] = hex(h) end
  return colors
end

local function random(seed)
  local state = seed * 2654435761 % 4294967296
  return function(n)
    state = (state * 1103515245 + 12345) % 2147483648
    local value = state // 65536
    if n then return value % n end
    return value / 32768
  end
end

local IRON  = ramp({ "16161C", "1C1C23", "23232B", "2A2A33", "32323B", "3B3B45", "46464F" })
local BRASS = ramp({ "3E2C14", "52391A", "664820", "7C5A28", "926C30", "A88038", "BC9444" })
local PATINA = hex("3D3F2A")
local BLOOD = ramp({ "070405", "0B0709", "140A0E", "2E1E24" })

local function grain(img, x0, y0, x1, y1, colors, base, r, fleck, odd)
  for y = y0, y1 do
    local row = r(3) - 1
    for x = x0, x1 do
      local shade = base + (r(5) < 2 and row or 0)
      if r(5) < 2 then shade = shade + (r(2) == 0 and -1 or 1) end
      if r(fleck) == 0 then shade = shade + (r(2) == 0 and -2 or 2) end
      shade = math.max(1, math.min(#colors, shade))
      local color = colors[shade]
      if odd and r(odd[2]) == 0 then color = odd[1] end
      img:drawPixel(x, y, color)
    end
  end
end

local sheet = Image(128, 128, ColorMode.RGB)
local r = random(77)
grain(sheet, 0, 0, 127, 79, IRON, 3, r, 14)
grain(sheet, 0, 80, 127, 111, BRASS, 4, r, 9, { PATINA, 23 })
grain(sheet, 0, 112, 127, 127, BLOOD, 2, r, 6)
for y = 112, 127 do
  for x = 0, 127 do
    if (x + y) % 7 == 0 and r(3) == 0 then sheet:drawPixel(x, y, BLOOD[4]) end
  end
end
sheet:saveAs(OUT .. "/textures/entity/shores/sealed_apparatus.png")

-- The foot: a blackened plate inlaid with a thin brass line a pixel in from its edge, and one glint
local foot = Image(16, 16, ColorMode.RGB)
r = random(31)
grain(foot, 0, 0, 15, 15, IRON, 3, r, 12)
for i = 2, 13 do
  for _, at in ipairs({ { i, 2 }, { i, 13 }, { 2, i }, { 13, i } }) do
    foot:drawPixel(at[1], at[2], BRASS[3 + r(2)])
  end
end
foot:drawPixel(4, 2, BRASS[6])
foot:drawPixel(5, 2, BRASS[7])
foot:saveAs(OUT .. "/textures/block/shores/sealed_apparatus.png")
print("drew the sealed apparatus")
