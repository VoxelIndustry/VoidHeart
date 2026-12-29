-- What a Nuncio is drawn with besides the hides it wears. part=sheet draws its own sheet, 128 by 128, laid out as NuncioRender reads it: the old ivory of its
-- hands and what their fingers end in, the green of its arms and neck, the dark under its robe, the eyes in its palms, the pith its neck is cut through and
-- the light in a ripe egg's seam. part=icon draws the Blessed effect's icon, a palm with an eye in it.
-- Params: part=<sheet|icon> out=<png>
local pc = app.pixelColor
local function hex(s) return pc.rgba(tonumber(s:sub(1,2),16), tonumber(s:sub(3,4),16), tonumber(s:sub(5,6),16), 255) end
local function hash(x, y, salt)
  local h = (x * 374761393 + y * 668265263 + salt * 2246822519) % 4294967296
  h = ((h ~ (h >> 13)) * 1274126177) % 4294967296
  return (h ~ (h >> 16)) % 1000 / 1000
end
local function ramp(colors, at) return hex(colors[math.max(1, math.min(#colors, math.floor(at)))]) end

if app.params["part"] == "icon" then
  local icon = Image(18, 18, ColorMode.RGB)
  local rows = {
    "..................",
    "......oo.oo.......",
    ".....oIIoIIoo.....",
    "...oooIhoIhoIo....",
    "..oIIoIhoIhoIo....",
    "..oIhoIhoIhoIo....",
    "..oIhoIhoIhoIo.oo.",
    "..oIhIIIIIIIIooIIo",
    "..oIIIIIIIIIIooIho",
    "..oIIIooooIIIoIIo.",
    "..oIIoAaPAoIIIIIo.",
    "..oIoAaPPaAoIIIo..",
    "..oIIoAaPAoIIIo...",
    "..ohIIooooIIIo....",
    "...ohIIIIIIho.....",
    "....ohhhhhho......",
    ".....oGgGgo.......",
    ".....oooooo......." }
  local colors = { o = "2A1E1C", I = "CCBEA4", h = "A6947A", A = "D8A848", a = "A06C22", P = "14080C", G = "6E8A6A", g = "4E6A52" }
  for y = 0, 17 do for x = 0, 17 do
    local c = colors[rows[y + 1]:sub(x + 1, x + 1)]
    if c then icon:drawPixel(x, y, hex(c)) end
  end end
  icon:saveAs(app.params["out"])
  return
end

local img = Image(128, 128, ColorMode.RGB)
local function patch(px, py, size, at) for y = 0, size - 1 do for x = 0, size - 1 do img:drawPixel(px + x, py + y, at(x, y)) end end end

-- Old ivory, worn in cloudy patches with green creeping in the cracks between them
local IVORY = { "7E6C54", "8E7C62", "A6947A", "BCAC90", "CCBEA4", "D8CCB4" }
patch(0, 0, 32, function(x, y)
  local cloud = hash(x // 4, y // 4, 3) * 1.6 + hash(x // 2, y // 2, 5) * 1.2
  local crack = math.abs((x * 0.7 + math.sin(y * 0.55) * 3.2) % 11 - 5.5) < 0.45
  if crack and hash(x, y, 7) > 0.3 then return hex(hash(x, y, 9) > 0.45 and "76806A" or "8E8468") end
  return ramp(IVORY, 2.9 + cloud + (hash(x, y, 11) - 0.5) * 1.2)
end)
-- What its fingers end in: the same, stained dark as by what they have handled
patch(32, 32, 32, function(x, y) return ramp({ "3E2620", "54342A", "6E4A38", "8A6A50", "A08466" }, 1.8 + hash(x // 2, y // 2, 13) * 2 + hash(x, y, 15) * 1.6) end)
-- Its arms and neck: a stem gone to verdigris, fibres down its length
patch(32, 0, 32, function(x, y)
  local fibre = hash(x, y // 7, 17) * 2.2 + (x % 5 == 0 and -1.1 or 0)
  return ramp({ "2E4238", "3E5748", "527060", "6A8A74", "88A48A" }, 1.9 + fibre + (hash(x, y, 19) - 0.5) * 1.2)
end)
-- The dark its robe hangs over, folds in it
patch(64, 0, 32, function(x, y) return ramp({ "140C10", "1C1216", "281A1E", "342226" }, 1.4 + math.sin(x * 0.8 + hash(0, y // 6, 21)) * 0.8 + hash(x, y, 23) * 1.4) end)
-- The eyes in its palms: amber fibres round, dark slits
patch(96, 0, 16, function(x, y)
  local dx, dy = x - 7.5, y - 7.5
  local far, way = math.sqrt(dx * dx + dy * dy), math.atan(dy, dx)
  return ramp({ "5E3612", "7E4E18", "A06C22", "C08A30", "D8A848" }, 5.4 - far * 0.55 + hash(math.floor((way + math.pi) * 3), 1, 25) * 1.4 + hash(x, y, 27) * 0.6)
end)
patch(112, 0, 16, function(x, y) return ramp({ "0C0508", "14080C", "1E0C12" }, 1.3 + hash(x, y, 29) * 2) end)
-- The white round them, bloodshot
patch(112, 16, 16, function(x, y) return hash(x, y // 3, 31) > 0.86 and hex("A05450") or ramp({ "A6947A", "BCAC90", "CCBEA4" }, 1.6 + hash(x, y, 33) * 2) end)
-- What shows through a seam about to part
patch(96, 16, 16, function(x, y) return ramp({ "E07A28", "F0A03C", "FFC860", "FFE49A" }, 1.4 + hash(x, y, 35) * 3) end)
-- Pith, ringed about its middle, wet
patch(0, 32, 16, function(x, y)
  local dx, dy = x - 7.5, y - 7.5
  local far = math.sqrt(dx * dx + dy * dy)
  return ramp({ "5E7A5C", "8E9468", "B4B888", "D6D6AC", "8A3A3C" }, (far < 1.2 and 5 or 1.6 + (math.floor(far * 1.1) % 2) * 1.5 + hash(x, y, 37) * 1.2))
end)
-- The threads its eggs hang by
patch(16, 32, 16, function(x, y) return ramp({ "8E8A68", "AEA886", "C8C2A2" }, 1.2 + hash(x, y, 39) * 2.4) end)
img:saveAs(app.params["out"])
