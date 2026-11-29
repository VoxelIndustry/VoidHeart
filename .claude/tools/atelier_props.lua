-- Draws the Kernacian Atelier's prop materials into textures/block/atelier/prop.
--
-- Prop models show a texture a pixel to a sixteenth, at the place each box takes in its block, so these are materials
-- that tile, never pictures framed to a face: no lit or darkened block edges, which would stripe a large box every block.
-- Pictures (plans, dials, moulds) are drawn so any part of them reads.
--
-- Run from the repository root:
--   Aseprite.exe -b --script ".claude/tools/atelier_props.lua"
-- Optional: --script-param "out=<folder>" to write elsewhere.

local pc = app.pixelColor
local OUT = app.params["out"] or "src/main/resources/assets/voidheart/textures/block/atelier/prop"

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

local function clamp(value, low, high)
  if value < low then return low end
  if value > high then return high end
  return value
end

local BRASS = ramp({ "3E2C14", "52391A", "664820", "7C5A28", "926C30", "A88038", "BC9444", "CEA854", "DEBC68", "ECD088" })
local WALNUT = ramp({ "1E130B", "26180E", "2E1E12", "372516", "402C1B", "4A3320", "543B26", "5F442C" })
local IRON = ramp({ "16161C", "1C1C23", "23232B", "2A2A33", "32323B", "3B3B45", "46464F" })
local VOID = ramp({ "120E17", "17121E", "1D1725", "241C2D", "2C2236", "352940" })
local VERDIGRIS = ramp({ "2F5C4E", "3D7262", "4E8C78", "62A08A", "79B49C" })
local VELLUM = ramp({ "A89B78", "BCAE8A", "CBBD97", "D8CBA4", "E3D8B5" })
local NAVY = ramp({ "0B0A17", "0F0E1F", "131327", "17172F", "1B1B37", "202040", "25264A" })
local VELVET = ramp({ "2A0E1A", "3A1424", "4A1A2E", "5C2238", "6E2B44" })
local LINEN = ramp({ "9C927A", "B1A78E", "C1B79E", "CDC4AC", "D9D1BB" })
local STONE = ramp({ "5E5648", "6E6656", "7E7564", "8C8270", "9A907D" })
local SAND = ramp({ "1E1A15", "2A251E", "342E26", "3E372D", "494136" })
local STEEL = ramp({ "5E636B", "70767F", "848A93", "9AA0A8", "B4BAC1", "D2D7DC" })
local SLATE = ramp({ "1E2025", "24272D", "2A2D33", "31353C", "393D45" })
local INK = hex("2B3A5C")
local INK_DARK = hex("1A2440")
local VIOLET = hex("6B3DB0")
local VIOLET_BRIGHT = hex("8A3DF0")
local TEAL = hex("36C5B0")
local TEAL_DARK = hex("277D63")

local function save(img, name)
  img:saveAs(OUT .. "/" .. name .. ".png")
end

--- A speckled material: each pixel a tone of the ramp around base, two in five a step up or down.
local function material(colors, base, seed, opts)
  opts = opts or {}
  local r = random(seed)
  local img = Image(16, 16, ColorMode.RGB)
  for y = 0, 15 do
    for x = 0, 15 do
      local tone = base
      local roll = r(100)
      if roll < 20 then tone = tone - 1 elseif roll < 40 then tone = tone + 1 end
      if opts.fleck and r(100) < opts.fleck then tone = tone + (r(2) == 0 and 2 or -2) end
      img:drawPixel(x, y, colors[clamp(tone, 1, #colors)])
    end
  end
  return img, r
end

--- Wood with grain running along x: wavy darker lines and lighter streaks between them.
local function wood(base, seed)
  local img, r = material(WALNUT, base, seed)
  local rows = { 1, 5, 9, 12 }
  for _, row in ipairs(rows) do
    local y = row + r(2)
    for x = 0, 15 do
      if r(100) < 80 then img:drawPixel(x, (y + ((x + seed) // 6) % 2) % 16, WALNUT[clamp(base - 2, 1, #WALNUT)]) end
    end
  end
  for i = 1, 3 do
    local y, x0 = r(16), r(16)
    for x = x0, x0 + 3 + r(4) do img:drawPixel(x % 16, y, WALNUT[clamp(base + 1, 1, #WALNUT)]) end
  end
  return img
end

--- Polished metal: speckle, a few short bright streaks along x and darker ones under them.
local function polished(colors, base, seed)
  local img, r = material(colors, base, seed)
  for i = 1, 4 do
    local y, x0, len = r(16), r(16), 2 + r(4)
    for x = x0, x0 + len do
      img:drawPixel(x % 16, y, colors[clamp(base + 2, 1, #colors)])
      if r(2) == 0 then img:drawPixel(x % 16, (y + 1) % 16, colors[clamp(base - 1, 1, #colors)]) end
    end
  end
  return img
end

local function line(img, x0, y0, x1, y1, color)
  local dx, dy = math.abs(x1 - x0), -math.abs(y1 - y0)
  local sx, sy = x0 < x1 and 1 or -1, y0 < y1 and 1 or -1
  local err = dx + dy
  while true do
    img:drawPixel(x0, y0, color)
    if x0 == x1 and y0 == y1 then break end
    local e2 = 2 * err
    if e2 >= dy then err = err + dy; x0 = x0 + sx end
    if e2 <= dx then err = err + dx; y0 = y0 + sy end
  end
end

local function ring(img, cx, cy, radius, color)
  for a = 0, 63 do
    local t = a / 64 * math.pi * 2
    img:drawPixel(math.floor(cx + radius * math.cos(t) + 0.5), math.floor(cy + radius * math.sin(t) + 0.5), color)
  end
end

-- Metals and woods
save(polished(BRASS, 7, 11), "brass")
save(polished(BRASS, 5, 12), "brass_dark")
save(wood(6, 13), "walnut")
save(wood(4, 14), "walnut_dark")
save((material(IRON, 4, 15, { fleck = 6 })), "iron")
do
  local img, r = material(VOID, 3, 16, { fleck = 5 })
  for i = 1, 5 do
    local x, y = r(16), r(16)
    img:drawPixel(x, y, VIOLET)
    if r(3) == 0 then img:drawPixel((x + 1) % 16, y, VIOLET_BRIGHT) end
  end
  save(img, "void_metal")
end
do
  local img, r = material(VERDIGRIS, 3, 17, { fleck = 10 })
  for i = 1, 7 do img:drawPixel(r(16), r(16), hex("9A6648")) end
  save(img, "verdigris")
end
do
  local img, r = polished(STEEL, 4, 18)
  for x = 0, 15 do
    img:drawPixel(x, 0, STEEL[6])
    img:drawPixel(x, 7, STEEL[2])
    img:drawPixel(x, 8, STEEL[2])
  end
  save(img, "blade")
end
do
  local img = Image(16, 16, ColorMode.RGB)
  for y = 0, 15 do
    for x = 0, 15 do
      local band = (x + y) % 4
      img:drawPixel(x, y, band == 0 and IRON[2] or band == 1 and STEEL[2] or STEEL[3 + (x % 2)])
    end
  end
  save(img, "spring")
end

-- Cloth and paper
save((material(VELLUM, 4, 21, { fleck = 4 })), "vellum")
save((material(VELVET, 3, 22, { fleck = 4 })), "velvet")
do
  local img = material(LINEN, 3, 23)
  for y = 0, 15, 2 do for x = (y // 2) % 2, 15, 2 do img:drawPixel(x, y, LINEN[2]) end end
  save(img, "linen")
end
do
  -- Ruled sheets with a part drawn in ink: a gear's circle, its centre lines and a dimension line
  local img = material(VELLUM, 4, 24)
  for y = 2, 15, 4 do for x = 0, 15 do if x % 2 == 0 then img:drawPixel(x, y, VELLUM[2]) end end end
  ring(img, 9, 8, 5, INK)
  ring(img, 9, 8, 2, INK)
  line(img, 2, 8, 15, 8, INK_DARK)
  line(img, 9, 1, 9, 15, INK_DARK)
  line(img, 1, 14, 6, 14, INK)
  img:drawPixel(1, 13, INK)
  img:drawPixel(6, 13, INK)
  save(img, "plans")
end
do
  -- A plan of an automaton: head, shoulders, a long trunk and limbs, drawn in ink with its centre line
  local img = material(VELLUM, 4, 25)
  local figure = {
    { 7, 1, 9, 1 }, { 7, 1, 7, 3 }, { 9, 1, 9, 3 }, { 7, 3, 9, 3 },
    { 4, 5, 12, 5 }, { 5, 5, 5, 10 }, { 11, 5, 11, 10 }, { 5, 10, 11, 10 },
    { 3, 5, 2, 10 }, { 13, 5, 14, 10 }, { 6, 11, 6, 15 }, { 10, 11, 10, 15 },
  }
  for _, l in ipairs(figure) do line(img, l[1], l[2], l[3], l[4], INK) end
  line(img, 8, 0, 8, 15, VELLUM[2])
  ring(img, 8, 7, 1, INK_DARK)
  save(img, "automaton_plan")
end
do
  -- Spines of folios on a shelf, of several widths, leathers and heights, gilt bands near top and foot
  local leathers = { hex("4A2A1A"), hex("5C2A22"), hex("2E3A28"), hex("23263E"), hex("6A4A2E"), hex("3E2A30"), hex("54402A") }
  local r = random(26)
  local img = Image(16, 16, ColorMode.RGB)
  local x = 0
  while x < 16 do
    local width = 1 + r(3)
    local color = leathers[1 + r(#leathers)]
    local top = r(4)
    for sx = x, math.min(15, x + width - 1) do
      for y = 0, 15 do
        local shade = color
        if y < top then shade = hex("120C0A")
        elseif (y == top + 2 or y == 13) and r(3) > 0 then shade = BRASS[8]
        elseif sx == x and width > 1 then shade = hex("1A120E") end
        img:drawPixel(sx, y, shade)
      end
    end
    x = x + width
  end
  save(img, "folios")
end
do
  -- An open folio seen from above: two pages written in lines, the gutter between, the leather showing at the edges
  local img = material(VELLUM, 4, 27)
  local r = random(28)
  for y = 0, 15 do
    img:drawPixel(0, y, hex("4A2A1A"))
    img:drawPixel(15, y, hex("4A2A1A"))
    img:drawPixel(7, y, VELLUM[2])
    img:drawPixel(8, y, VELLUM[1])
  end
  for y = 2, 14, 2 do
    for x = 2, 13 do
      if x ~= 7 and x ~= 8 and r(100) < 70 then img:drawPixel(x, y, INK_DARK) end
    end
  end
  save(img, "folio_open")
end
do
  local img = material(SLATE, 3, 29)
  local chalk = hex("C8C8C0")
  for group = 0, 2 do
    local x0, y0 = 1 + group * 5, 2 + (group % 2) * 6
    for i = 0, 3 do line(img, x0 + i, y0, x0 + i, y0 + 4, chalk) end
    line(img, x0 - 1, y0 + 4, x0 + 4, y0, chalk)
  end
  save(img, "tally")
end

-- Astronomer's pictures
do
  -- Gilt stars on navy, joined here and there by faint lines
  local img, r = material(NAVY, 3, 31)
  local stars = { { 2, 3 }, { 6, 1 }, { 11, 4 }, { 14, 9 }, { 9, 11 }, { 4, 13 }, { 1, 8 }, { 12, 14 } }
  line(img, 2, 3, 6, 1, NAVY[6])
  line(img, 11, 4, 14, 9, NAVY[6])
  line(img, 14, 9, 9, 11, NAVY[6])
  for _, s in ipairs(stars) do img:drawPixel(s[1], s[2], BRASS[9]) end
  img:drawPixel(6, 1, BRASS[10])
  img:drawPixel(9, 11, BRASS[10])
  for i = 1, 6 do img:drawPixel(r(16), r(16), NAVY[7]) end
  save(img, "star_chart")
end
do
  -- An enamel dial with hour marks round its rim and a brass boss, centred where the clock's face box shows it
  local img = material(VELLUM, 5, 32)
  ring(img, 8, 5, 4, BRASS[5])
  for a = 0, 11 do
    local t = a / 12 * math.pi * 2
    img:drawPixel(math.floor(8 + 3 * math.cos(t) + 0.5), math.floor(5 + 3 * math.sin(t) + 0.5), INK_DARK)
  end
  line(img, 8, 5, 8, 2, IRON[2])
  line(img, 8, 5, 10, 6, IRON[2])
  img:drawPixel(8, 5, BRASS[8])
  save(img, "clock_face")
end
do
  local img = polished(BRASS, 7, 33)
  for i = 0, 15 do
    img:drawPixel(i, 0, BRASS[3])
    if i % 2 == 0 then img:drawPixel(i, 1, BRASS[3]) end
    if i % 4 == 0 then img:drawPixel(i, 2, BRASS[3]) end
    img:drawPixel(0, i, BRASS[3])
    if i % 2 == 0 then img:drawPixel(1, i, BRASS[3]) end
    if i % 4 == 0 then img:drawPixel(2, i, BRASS[3]) end
  end
  save(img, "scale")
end
do
  -- Clear glass with a few glints, cut out rather than see-through so a case stays in the solid layer
  local img = Image(16, 16, ColorMode.RGB)
  img:clear(pc.rgba(0, 0, 0, 0))
  local glint = hex("C8E0E4")
  line(img, 3, 13, 9, 7, glint)
  line(img, 4, 14, 6, 12, glint)
  line(img, 11, 5, 13, 3, glint)
  save(img, "glass")
end
do
  local img, r = material(ramp({ "6E9C9C", "86B2B0", "9FC8C8", "B8DAD6", "D6ECE8" }), 3, 34)
  img:drawPixel(4, 4, hex("F0FAF8"))
  img:drawPixel(5, 4, hex("F0FAF8"))
  img:drawPixel(4, 5, hex("E0F4F0"))
  img:drawPixel(11, 10, TEAL)
  img:drawPixel(12, 11, TEAL_DARK)
  save(img, "lens")
end
do
  local img = material(ramp({ "C98E3E", "D9A84E", "E8C266", "F2D27A", "FAE39A", "FFF2C0" }), 4, 35)
  for y = 4, 11 do for x = 5, 10 do img:drawPixel(x, y, (x + y) % 3 == 0 and hex("FFF8DC") or hex("FFF2C0")) end end
  save(img, "lamp_lit")
end
do
  -- The same glass unlit: smoky amber, the wick a dark shape inside, one dull glint
  local img = material(ramp({ "1E140C", "281A10", "321F13", "3C2617", "462E1C" }), 3, 37)
  for y = 6, 10 do img:drawPixel(7, y, hex("140D08")); img:drawPixel(8, y, hex("140D08")) end
  img:drawPixel(5, 4, hex("6A5038"))
  img:drawPixel(5, 5, hex("54402C"))
  save(img, "lamp_off")
end
do
  -- A dark glass where something moves: violet and ley-teal drifting in it
  local img, r = material(ramp({ "0A0812", "0E0B18", "120E1C", "171224", "1C162C" }), 3, 36)
  for i = 0, 15 do
    local y = math.floor(8 + 4 * math.sin(i / 3)) % 16
    img:drawPixel(i, y, hex("3A1E66"))
    if i % 3 == 0 then img:drawPixel(i, (y + 1) % 16, VIOLET) end
    local y2 = math.floor(4 + 3 * math.cos(i / 2.5)) % 16
    if i % 2 == 0 then img:drawPixel(i, y2, TEAL_DARK) end
  end
  img:drawPixel(5, 6, TEAL)
  img:drawPixel(11, 12, VIOLET_BRIGHT)
  save(img, "scrying")
end

-- Factory pictures
do
  -- Gear teeth round a hub, for the tops of loose gears
  local img = polished(BRASS, 6, 41)
  ring(img, 8, 8, 6, BRASS[4])
  for a = 0, 11 do
    local t = a / 12 * math.pi * 2
    img:drawPixel(math.floor(8 + 7 * math.cos(t) + 0.5) % 16, math.floor(8 + 7 * math.sin(t) + 0.5) % 16, BRASS[3])
  end
  ring(img, 8, 8, 2, BRASS[3])
  img:drawPixel(8, 8, IRON[2])
  save(img, "gear")
end
do
  -- Counting wheels side by side on an axle: dark brass, iron between the wheels, and on each wheel its figures engraved a shade
  -- lighter, two rows of them so any slice of a drum shows some
  local img = material(BRASS, 4, 42)
  local digits = {
    { "111", "101", "101", "101", "111" }, { "010", "110", "010", "010", "111" }, { "111", "001", "111", "100", "111" },
    { "111", "001", "011", "001", "111" }, { "101", "101", "111", "001", "001" }, { "111", "100", "111", "001", "111" },
    { "111", "100", "111", "101", "111" }, { "111", "001", "010", "010", "010" },
  }
  local r = random(43)
  local enamel = BRASS[7]
  for x = 0, 15 do
    if x % 4 == 0 then
      for y = 0, 15 do img:drawPixel(x, y, IRON[3]) end
    end
  end
  for wheel = 0, 3 do
    for _, top in ipairs({ 1, 9 }) do
      local glyph = digits[1 + r(#digits)]
      for row = 1, 5 do
        for col = 1, 3 do
          if glyph[row]:sub(col, col) == "1" then img:drawPixel(wheel * 4 + col, top + row - 1, enamel) end
        end
      end
    end
  end
  save(img, "gear_drum")
end
do
  local img, r = material(IRON, 3, 44)
  local bits = { BRASS[7], BRASS[5], hex("9A6648"), IRON[6], VERDIGRIS[3] }
  for i = 1, 14 do
    local x, y, c = r(15), r(15), bits[1 + r(#bits)]
    img:drawPixel(x, y, c)
    img:drawPixel(x + 1, y, c)
    if r(2) == 0 then img:drawPixel(x, y + 1, c) end
  end
  save(img, "parts")
end
save((material(STONE, 3, 45, { fleck = 8 })), "grindstone")
save((material(SAND, 3, 46, { fleck = 6 })), "sand")

--- A mould's sand with a shape pressed into it: darker inside, a lit lip on its far edges and a shadowed one on its near.
local function mould(name, seed, inside)
  local img = material(SAND, 3, seed)
  for y = 0, 15 do
    for x = 0, 15 do
      if inside(x, y) then
        img:drawPixel(x, y, (x + y) % 5 == 0 and SAND[2] or SAND[1])
        if not inside(x, y - 1) then img:drawPixel(x, y, hex("15110D")) end
        if not inside(x, y + 1) then img:drawPixel(x, y, SAND[5]) end
      end
    end
  end
  save(img, name)
end
mould("mould_blade", 47, function(x, y)
  if x < 2 or x > 13 then return false end
  if x <= 4 then return y >= 6 and y <= 9 end
  return y >= 7 and y <= 8 + (x < 11 and 1 or 0) and y <= 8 + (13 - x)
end)
mould("mould_hammer", 48, function(x, y)
  return (x >= 2 and x <= 7 and y >= 3 and y <= 12) or (x >= 8 and x <= 13 and y >= 7 and y <= 8)
end)
mould("mould_plate", 49, function(x, y)
  local inside = x >= 2 and x <= 13 and y >= 3 and y <= 12
  local hole = (x == 4 or x == 11) and (y == 5 or y == 10)
  return inside and not hole
end)
do
  local img, r = material(ramp({ "0C1216", "101820", "141E24", "1A262E", "22323A" }), 3, 50)
  for i = 1, 4 do
    local y, x0 = r(16), r(16)
    for x = x0, x0 + 3 do img:drawPixel(x % 16, y, hex("2A3C46")) end
  end
  img:drawPixel(r(16), r(16), hex("3E2A50"))
  save(img, "water_dark")
end

-- The Great Orrery's planets, each its own world, drawn as materials that repeat a block at a time over their faces
do
  -- An ember world: rust and ochre, darker patches
  local img, r = material(ramp({ "3A1A10", "5A2814", "7A3A1C", "964C24", "B0622E" }), 3, 61, { fleck = 12 })
  for i = 1, 6 do
    local x, y = r(16), r(16)
    for dx = 0, 2 do img:drawPixel((x + dx) % 16, y, hex("2A120C")) end
  end
  save(img, "planet_0")
  -- An ice world: pale blue with whiter streaks along it
  img, r = material(ramp({ "6E8CA0", "88A8BC", "A6C4D4", "C4DCE6", "E2F0F4" }), 3, 62)
  for y = 1, 15, 5 do for x = 0, 15 do if r(3) > 0 then img:drawPixel(x, y, hex("F0F8FA")) end end end
  save(img, "planet_1")
  -- A banded giant: cream, ochre and brown bands
  img = Image(16, 16, ColorMode.RGB)
  local bands = { hex("C8AC78"), hex("B08A52"), hex("E0CCA0"), hex("8A6438"), hex("C8AC78"), hex("D8BE88"), hex("9A7444"), hex("E0CCA0") }
  r = random(63)
  for y = 0, 15 do
    local band = bands[y // 2 + 1]
    for x = 0, 15 do
      img:drawPixel(x, y, r(100) < 15 and bands[(y // 2 + 1) % #bands + 1] or band)
    end
  end
  save(img, "planet_2")
  -- A verdigris world: teal green, mottled
  img = material(VERDIGRIS, 3, 64, { fleck = 18 })
  save(img, "planet_3")
  -- A void world: deep violet with ley glinting on it
  img, r = material(ramp({ "140A22", "1E1032", "2A1644", "381E58", "48286E" }), 3, 65, { fleck = 8 })
  for i = 1, 6 do img:drawPixel(r(16), r(16), TEAL) end
  for i = 1, 4 do img:drawPixel(r(16), r(16), VIOLET_BRIGHT) end
  save(img, "planet_4")
end

-- The grindery's target: rings painted on a pale board, red and black, centred where its box shows it
do
  local img = material(VELLUM, 4, 71)
  for y = 0, 15 do
    for x = 0, 15 do
      local d = math.sqrt((x - 7.5) ^ 2 + (y - 7.5) ^ 2)
      if d < 1.2 then img:drawPixel(x, y, hex("8A1E1E"))
      elseif d > 2.2 and d < 3.1 then img:drawPixel(x, y, hex("2A2420"))
      elseif d > 4.2 and d < 5.1 then img:drawPixel(x, y, hex("8A1E1E"))
      end
    end
  end
  save(img, "target")
end

-- The Mess's pewter plate, for its wreck: the ramp of its own texture, calm, in courses with a rivet or two
do
  local PEWTER = ramp({ "4A5058", "5C636B", "6F767E", "838A92", "959CA4", "A4ABB2", "B2B9C0", "C0C6CC" })
  local img = material(PEWTER, 6, 501)
  for x = 0, 15 do
    img:drawPixel(x, 7, PEWTER[4])
    img:drawPixel(x, 8, PEWTER[7])
  end
  for x = 2, 15, 7 do img:drawPixel(x, 5, PEWTER[8]) end
  save(img, "pewter")
end
