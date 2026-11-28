-- Draws the Kernacian Mess's texture and its glow, heat, core, swish, steam and vent glow layers into textures/entity.
-- Each part of the model draws from one 64 x 64 swatch of its material (KernacianMessModel), speckled and never flat, and each layer is
-- clear but for the swatch it lights. Run from the repository root:
--   Aseprite.exe -b --script ".claude/tools/kernacian_mess.lua"

local pc = app.pixelColor
local OUT = app.params["out"] or "src/main/resources/assets/voidheart/textures/entity"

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

local VOID = ramp({ "0E0B13", "130F19", "18131F", "1E1827", "251E2F", "2D2438", "362B43" })
local BRASS = ramp({ "3E2C14", "52391A", "664820", "7C5A28", "926C30", "A88038", "BC9444", "CEA854", "DEBC68" })
local IRON = ramp({ "141418", "1A1A20", "212128", "282830", "303039", "393943", "43434E" })
local VERDIGRIS = ramp({ "24483C", "2F5C4E", "3D7262", "4E8C78", "62A08A", "79B49C" })
local STEEL = ramp({ "707780", "868D96", "9DA4AC", "B4BAC1", "CBD0D5", "E2E6E9", "F2F4F5" })
local PEWTER = ramp({ "4A5058", "5C636B", "6F767E", "838A92", "959CA4", "A4ABB2", "B2B9C0", "C0C6CC" })
local WALNUT = ramp({ "1E130B", "26180E", "2E1E12", "372516", "402C1B", "4A3320", "543B26" })
local CABLE = ramp({ "0F0D0E", "151213", "1B1719", "221D20", "2A2428" })
local VIOLET = hex("6B3DB0")

local img = Image(256, 256, ColorMode.RGB)
img:clear(pc.rgba(0, 0, 0, 0))

--- Fills a swatch with a speckled material, seams every so many rows and rivets along them. A calm material speckles one pixel in five.
local function swatch(sx, sy, colors, base, seed, opts)
  opts = opts or {}
  local r = random(seed)
  local speckle = opts.calm and 10 or 20
  for y = 0, 63 do
    for x = 0, 63 do
      local tone = base
      local roll = r(100)
      if roll < speckle then tone = tone - 1 elseif roll < speckle * 2 then tone = tone + 1 end
      if opts.streaks and (y % 6 == 0) and r(3) > 0 then tone = tone + 1 end
      img:drawPixel(sx + x, sy + y, colors[clamp(tone, 1, #colors)])
    end
  end
  if opts.seam then
    for y = opts.seam, 63, opts.seam do
      for x = 0, 63 do
        img:drawPixel(sx + x, sy + y, colors[clamp(base - 2, 1, #colors)])
        if y + 1 <= 63 then img:drawPixel(sx + x, sy + y + 1, colors[clamp(base + 1, 1, #colors)]) end
      end
      for x = 2, 63, 7 do img:drawPixel(sx + x, sy + y - 2, colors[clamp(base + 2, 1, #colors)]) end
    end
  end
  if opts.glints then
    for i = 1, opts.glints do img:drawPixel(sx + r(64), sy + r(64), opts.glintColor or colors[#colors]) end
  end
end

-- The frame: the Dragoons' void metal, plated in courses, violet showing in its seams here and there
swatch(0, 0, VOID, 4, 101, { seam = 9, glints = 14, glintColor = VIOLET })
swatch(64, 0, BRASS, 6, 102, { seam = 11, glints = 10 })
swatch(128, 0, IRON, 4, 103, { seam = 10 })
swatch(192, 0, VERDIGRIS, 3, 104, { seam = 12, glints = 8, glintColor = hex("9A6648") })
swatch(0, 64, STEEL, 5, 105, { streaks = true })
swatch(64, 64, WALNUT, 5, 106, { streaks = true })
swatch(128, 64, CABLE, 3, 107, { seam = 5 })
-- The eye slit, unlit: dark glass
swatch(192, 64, ramp({ "0A0710", "120C1A", "1A1124" }), 2, 108)
-- The plate over the frame, in courses riveted along their seams
swatch(0, 128, PEWTER, 6, 110, { seam = 8, calm = true })
-- The hammer's head: plain worked steel a shade darker than the plate, so its heat shows, with a few straw temper marks
swatch(64, 128, PEWTER, 4, 111, { calm = true, glints = 12, glintColor = hex("8C744E") })
-- The core, unlit: dark violet glass
swatch(128, 128, ramp({ "1C0F2C", "26143C", "321A4E", "422466" }), 2, 114)

img:saveAs(OUT .. "/kernacian_mess.png")

local glow = Image(256, 256, ColorMode.RGB)
glow:clear(pc.rgba(0, 0, 0, 0))
-- The slit's front face is columns 193 to 198: white-violet in the middle, dimming to its ends, so it reads as one hard glare
for y = 0, 63 do
  for x = 0, 63 do
    local fromMiddle = math.abs(x - 3.5)
    glow:drawPixel(192 + x, 64 + y, fromMiddle < 1 and hex("ECE2FF") or fromMiddle < 2 and hex("B98CFF") or hex("7442D0"))
  end
end
glow:saveAs(OUT .. "/kernacian_mess_glow.png")

local heat = Image(256, 256, ColorMode.RGB)
heat:clear(pc.rgba(0, 0, 0, 0))
local hr = random(112)
for y = 0, 63 do
  for x = 0, 63 do
    local roll = hr(100)
    heat:drawPixel(64 + x, 128 + y, roll < 25 and hex("FFC060") or roll < 75 and hex("FF6A1C") or hex("B8280C"))
  end
end
heat:saveAs(OUT .. "/kernacian_mess_heat.png")

-- The core lit: the void's violet, paling to white here and there as though something burns in it
local core = Image(256, 256, ColorMode.RGB)
core:clear(pc.rgba(0, 0, 0, 0))
local cr = random(115)
for y = 0, 63 do
  for x = 0, 63 do
    local roll = cr(100)
    core:drawPixel(128 + x, 128 + y, roll < 20 and hex("F0E8FF") or roll < 60 and hex("C49CFF") or hex("8A3DF0"))
  end
end
core:saveAs(OUT .. "/kernacian_mess_core.png")

-- The swish: brightest along its leading edge and towards the blade's tip, streaked along the arc
local swish = Image(16, 16, ColorMode.RGB)
swish:clear(pc.rgba(0, 0, 0, 0))
local sr = random(113)
for y = 0, 15 do
  local level = y < 5 and 70 or y < 11 and 140 or 210
  local streak = y % 3 == 1
  for x = 0, 15 do
    local alpha = level
    if streak and sr(4) > 0 then alpha = math.min(255, alpha + 45) end
    local color = hex("CFDAE6")
    if x < 2 then
      color = hex("F4F8FF")
      alpha = math.min(255, alpha + 40)
    elseif streak then
      color = hex("E6EEF8")
    end
    swish:drawPixel(x, y, pc.rgba(pc.rgbaR(color), pc.rgbaG(color), pc.rgbaB(color), alpha))
  end
end
swish:saveAs(OUT .. "/kernacian_mess_swish.png")

-- A vent's jet of steam: white streaks climbing, soft at its edges, in a few flat steps of alpha. Drawn on crossed planes and scrolled up
local steamJet = Image(16, 32, ColorMode.RGB)
steamJet:clear(pc.rgba(0, 0, 0, 0))
local jr = random(116)
for y = 0, 31 do
  for x = 0, 15 do
    local edge = math.min(x, 15 - x)
    local alpha = edge < 2 and 60 or edge < 4 and 120 or 160
    steamJet:drawPixel(x, y, pc.rgba(232, 236, 242, alpha))
  end
end
for streak = 1, 9 do
  local x, y0, length = 3 + jr(10), jr(32), 4 + jr(8)
  for y = y0, y0 + length do steamJet:drawPixel(x, y % 32, pc.rgba(250, 252, 255, 215)) end
end
steamJet:saveAs(OUT .. "/atelier_steam.png")

-- A vent's glow: a round light, white for the renderer to colour, bright in its middle and fading out in steps
local ventGlow = Image(16, 16, ColorMode.RGB)
ventGlow:clear(pc.rgba(0, 0, 0, 0))
for y = 0, 15 do
  for x = 0, 15 do
    local d = math.sqrt((x - 7.5) ^ 2 + (y - 7.5) ^ 2)
    if d < 2.5 then ventGlow:drawPixel(x, y, pc.rgba(255, 255, 255, 255))
    elseif d < 4.5 then ventGlow:drawPixel(x, y, pc.rgba(220, 220, 220, 190))
    elseif d < 6.5 then ventGlow:drawPixel(x, y, pc.rgba(170, 170, 170, 110))
    elseif d < 8 then ventGlow:drawPixel(x, y, pc.rgba(120, 120, 120, 45)) end
  end
end
ventGlow:saveAs(OUT .. "/atelier_vent_glow.png")

