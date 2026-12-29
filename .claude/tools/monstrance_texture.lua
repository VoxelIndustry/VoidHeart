-- Draws a Monstrance's own sheet, 128 by 128, laid out as MonstranceRender reads it: the iris, the white and the dark of its eye, the crimson dark its rings
-- stand in, its lids, its two kinds of filament and the bead on their ends. Its husk and stem are garden_bud_texture.lua's.
-- Params: out=<png>
local pc = app.pixelColor
local img = Image(128, 128, ColorMode.RGB)
local function hex(s) return pc.rgba(tonumber(s:sub(1,2),16), tonumber(s:sub(3,4),16), tonumber(s:sub(5,6),16), 255) end
local function hash(x, y, salt)
  local h = (x * 374761393 + y * 668265263 + salt * 2246822519) % 4294967296
  h = ((h ~ (h >> 13)) * 1274126177) % 4294967296
  return (h ~ (h >> 16)) % 1000 / 1000
end
local function pick(ramp, at) return ramp[math.max(1, math.min(#ramp, math.floor(at)))] end

-- The iris: dull amber fibres running out from its middle, darker toward its edge
local AMBER = { hex("5E3612"), hex("7E4E18"), hex("A06C22"), hex("C08A30"), hex("D8A848") }
for y = 0, 31 do for x = 0, 31 do
  local dx, dy = x - 15.5, y - 15.5
  local far, way = math.sqrt(dx * dx + dy * dy), math.atan(dy, dx)
  local fibre = hash(math.floor((way + math.pi) * 7), 1, 7) * 1.8 + hash(x, y, 9) * 0.7
  img:drawPixel(x, y, pick(AMBER, 5.6 - far * 0.36 + fibre - 0.6))
end end

-- The white: old ivory with thin veins coming in from the sides
local IVORY = { hex("8E7C62"), hex("A6947A"), hex("BCAC90"), hex("CCBEA4") }
for y = 0, 31 do for x = 0, 31 do
  img:drawPixel(32 + x, y, pick(IVORY, 2.3 + hash(x // 2, y // 2, 11) * 1.6 + hash(x, y, 13) * 0.6))
end end
for i = 0, 8 do
  local x, y = hash(i, 0, 17) < 0.5 and 0 or 31, math.floor(hash(i, 1, 19) * 32)
  local step = x == 0 and 1 or -1
  for _ = 1, 6 + math.floor(hash(i, 2, 23) * 8) do
    if x >= 0 and x < 32 and y >= 0 and y < 32 then img:drawPixel(32 + x, y, hex(hash(x, y, 29) < 0.5 and "8C3A3C" or "A05450")) end
    x = x + step
    local r = hash(x, i, 31) if r < 0.3 then y = y - 1 elseif r > 0.7 then y = y + 1 end
  end
end

-- The dark of its pupil
local DARK = { hex("0C0508"), hex("14080C"), hex("1E0C12") }
for y = 0, 31 do for x = 0, 31 do
  img:drawPixel(64 + x, y, pick(DARK, 1.3 + hash(x, y, 37) * 2))
  -- And once more for its lids' edges, which don't cloud over with it
  img:drawPixel(x, 80 + y, pick(DARK, 1.3 + hash(x, y, 37) * 2))
end end

-- What its rings stand in: folds of crimson running out from its middle, darkest there
local CRIMSON = { hex("1E060C"), hex("340A14"), hex("50101E"), hex("70182A"), hex("8E2438") }
for y = 0, 47 do for x = 0, 47 do
  local dx, dy = x - 23.5, y - 23.5
  local far, way = math.sqrt(dx * dx + dy * dy), math.atan(dy, dx)
  local fold = math.sin(way * 14 + math.sin(far / 4) * 0.8)
  img:drawPixel(x, 32 + y, pick(CRIMSON, 1 + far / 8.5 + fold * 0.9 + hash(x, y, 41) * 0.9))
end end

-- Its lids: thin crimson skin in creases that run along their edges, paler over the ball
local LID = { hex("3E0E18"), hex("561624"), hex("70202E"), hex("88303A"), hex("9C4244") }
for y = 0, 47 do for x = 0, 47 do
  local dx, dy = x - 23.5, y - 23.5
  local crease = math.sin(math.abs(dy) * 1.05 + math.cos(dx / 9) * 2.2)
  img:drawPixel(48 + x, 32 + y, pick(LID, 4.4 - math.sqrt(dx * dx + dy * dy) / 9 + crease * 0.8 + hash(x // 2, y, 47) * 0.9))
end end

-- Filaments, 4 wide and 32 long, foot first: banded crimson and ivory, one kind mostly each
local BANDS = {
  { "3A0A16", "5A1020", "7A1A2E", "8E2438", "C8B490", "7A1A2E", "8E2438", "6A1426" },
  { "3A0A16", "6A1426", "B8A480", "CDBB98", "7A1A2E", "C8B490", "B8A480", "7A5A34" } }
for kind = 0, 1 do for y = 0, 31 do for x = 0, 3 do
  local c = hex(BANDS[kind + 1][y // 4 + 1])
  if (x == 3 or hash(x, y, 43 + kind) > 0.8) then c = pc.rgba(pc.rgbaR(c) * 5 // 6, pc.rgbaG(c) * 5 // 6, pc.rgbaB(c) * 5 // 6, 255) end
  img:drawPixel(96 + kind * 4 + x, y, c)
end end end

-- The bead on their ends
for y = 0, 3 do for x = 0, 3 do img:drawPixel(112 + x, y, hex((x + y) % 3 == 0 and "E0B45C" or (x + y) % 3 == 1 and "C08A30" or "A06C22")) end end
img:saveAs(app.params["out"])
