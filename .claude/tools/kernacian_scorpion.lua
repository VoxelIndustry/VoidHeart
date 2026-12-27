-- Paints the Kernacian Scorpion's texture and the glow of its core and sting into textures/entity, each box of KernacianScorpionModel in turn: every face
-- speckled a shade up or down, lit along its top edge, dark along its bottom one, and riveted where it is plate. Run from the repository root:
--   Aseprite.exe -b --script ".claude/tools/kernacian_scorpion.lua"

local pc = app.pixelColor
local OUT = app.params["out"] or "src/main/resources/assets/voidheart/textures/entity"

local function hex(h, a)
  return pc.rgba(tonumber(h:sub(1, 2), 16), tonumber(h:sub(3, 4), 16), tonumber(h:sub(5, 6), 16), a or 255)
end

local function ramp(list)
  local colors = {}
  for i, h in ipairs(list) do colors[i] = hex(h) end
  return colors
end

local state = 20261227
local function random(n)
  state = (state * 1103515245 + 12345) % 2147483648
  return (state // 65536) % n
end

-- The Mess's own metals
local VOID = ramp({ "0E0B13", "130F19", "18131F", "1E1827", "251E2F", "2D2438", "362B43" })
local BRASS = ramp({ "3E2C14", "52391A", "664820", "7C5A28", "926C30", "A88038", "BC9444", "CEA854", "DEBC68" })
local IRON = ramp({ "141418", "1A1A20", "212128", "282830", "303039", "393943", "43434E" })
local STEEL = ramp({ "707780", "868D96", "9DA4AC", "B4BAC1", "CBD0D5", "E2E6E9", "F2F4F5" })
local PEWTER = ramp({ "3E444B", "4A5058", "5C636B", "6F767E", "838A92", "959CA4", "A4ABB2", "B2B9C0", "C0C6CC" })
local LEATHER = ramp({ "1E120C", "2A1A10", "362215", "432B1B", "513522", "5F402A" })
local GLASS = ramp({ "1C0F2C", "26143C", "321A4E", "422466" })
local SLIT = ramp({ "0A0710", "120C1A", "1A1124" })
local SOOT = hex("2A2A2E")

local img = Image(256, 256, ColorMode.RGB)
img:clear(pc.rgba(0, 0, 0, 0))
local glow = Image(256, 256, ColorMode.RGB)
glow:clear(pc.rgba(0, 0, 0, 0))

local function pick(colors, tone) return colors[math.max(1, math.min(#colors, tone))] end

--- One face. Options: rivets along its rim, a seam across a large one, soot run down from its top, scars bitten out of its edges.
local function face(x0, y0, w, h, colors, base, opts, shade)
  for y = 0, h - 1 do
    for x = 0, w - 1 do
      local tone = base + shade
      local roll = random(100)
      if roll < 7 then tone = tone - 1 elseif roll < 14 then tone = tone + 1 end
      if w > 3 and h > 3 then
        if y == 0 then tone = tone + 2 elseif y == h - 1 then tone = tone - 2
        elseif x == 0 or x == w - 1 then tone = tone - 1 end
      end
      img:drawPixel(x0 + x, y0 + y, pick(colors, tone))
    end
  end
  if opts.seam and w >= 16 and h >= 9 then
    -- One plate lapped over another, not always in its middle
    local at = w // 2 + random(5) - 2
    for y = 1, h - 2 do
      img:drawPixel(x0 + at, y0 + y, pick(colors, base + shade - 3))
      img:drawPixel(x0 + at + 1, y0 + y, pick(colors, base + shade + 1))
    end
  end
  if opts.rivets and w >= 8 and h >= 7 then
    -- Set in a rim beaten a shade darker, evenly from both ends
    local rows = h >= 9 and { 2, h - 3 } or { 2 }
    for _, y in ipairs(rows) do
      for x = 2, (w - 1) // 2, 5 do
        for _, at in ipairs({ x, w - 1 - x }) do
          img:drawPixel(x0 + at, y0 + y, pick(colors, base + shade + 4))
          img:drawPixel(x0 + at, y0 + y + 1, pick(colors, base + shade - 3))
        end
      end
    end
  end
  if opts.worn and w >= 8 and h >= 7 then
    -- A long scratch or two down to bright metal, and grime gathered over the bottom edge
    for _ = 1, w * h // 260 + random(2) do
      local x, y, length = 1 + random(w - 2), 3 + random(math.max(1, h - 5)), 4 + random(5)
      for i = 0, length - 1 do
        if x + i < w - 1 then img:drawPixel(x0 + x + i, y0 + math.max(1, y - i // 3), pick(colors, base + shade + 2)) end
      end
    end
    for x = 1, w - 2 do
      if random(3) > 0 then img:drawPixel(x0 + x, y0 + h - 2, pick(colors, base + shade - 1)) end
    end
  end
  if opts.soot then
    for x = 0, w - 1 do
      for y = 0, 1 + random(3) do if y < h then img:drawPixel(x0 + x, y0 + y, SOOT) end end
    end
  end
end

--- One box, laid out on the texture as the game unfolds it.
local function box(u, v, w, h, d, colors, base, opts)
  opts = opts or {}
  face(u + d, v, w, d, colors, base, opts, 1)
  face(u + d + w, v, w, d, colors, base, {}, -2)
  face(u, v + d, d, h, colors, base, opts, 0)
  face(u + d, v + d, w, h, colors, base, opts, 0)
  face(u + d + w, v + d, d, h, colors, base, opts, 0)
  face(u + 2 * d + w, v + d, w, h, colors, base, opts, 0)
end

local PLATE = { rivets = true, seam = true, worn = true }

box(0, 43, 24, 7, 30, VOID, 4)
box(0, 80, 20, 6, 40, VOID, 4)
box(0, 0, 34, 11, 32, PEWTER, 5, PLATE)
box(0, 148, 28, 9, 8, GLASS, 2)
box(72, 148, 2, 12, 10, BRASS, 5)
box(132, 0, 34, 12, 13, PEWTER, 5, PLATE)
box(132, 25, 32, 12, 13, PEWTER, 4, PLATE)
-- One plate was lost and made again in brass
box(132, 50, 28, 11, 13, BRASS, 4, PLATE)
box(132, 74, 22, 10, 12, PEWTER, 5, PLATE)
box(132, 96, 3, 10, 26, PEWTER, 5, PLATE)
box(0, 127, 22, 9, 12, PEWTER, 4, PLATE)
box(68, 127, 16, 3, 1, SLIT, 2)
box(68, 131, 4, 7, 5, STEEL, 3)
box(0, 170, 12, 3, 12, LEATHER, 4)
box(48, 170, 11, 12, 2, LEATHER, 3)
box(90, 127, 11, 5, 2, LEATHER, 3)
box(178, 148, 22, 4, 9, PEWTER, 4, { rivets = true })
box(178, 168, 1, 6, 1, BRASS, 7)
box(186, 168, 4, 12, 4, IRON, 5)
box(90, 134, 3, 5, 10, STEEL, 4)
box(200, 100, 10, 16, 10, BRASS, 4, { rivets = true })
box(120, 170, 5, 12, 5, IRON, 4, { soot = true })
box(0, 190, 6, 20, 6, PEWTER, 5, { rivets = false, worn = true })
box(24, 190, 4, 26, 4, VOID, 5)
box(40, 190, 7, 7, 7, BRASS, 5)
box(68, 190, 3, 8, 3, STEEL, 4)
box(140, 148, 9, 9, 9, BRASS, 4)
box(88, 190, 8, 8, 18, PEWTER, 4, { rivets = true, worn = true })
box(140, 190, 9, 9, 16, PEWTER, 5, { rivets = true, worn = true })
box(190, 190, 14, 10, 14, PEWTER, 5, PLATE)
box(0, 220, 5, 7, 20, STEEL, 3, { worn = true })
box(50, 220, 4, 6, 20, STEEL, 3, { worn = true })
box(98, 220, 11, 10, 13, PEWTER, 5, { rivets = true, worn = true })
box(146, 220, 6, 6, 6, VOID, 4)
box(170, 216, 12, 12, 14, PEWTER, 4, { rivets = true, worn = true })
box(222, 214, 3, 3, 12, STEEL, 4)

-- The core's light, paling here and there as though something burns in it, over all its faces
for y = 148, 164 do
  for x = 0, 71 do
    local roll = random(100)
    if pc.rgbaA(img:getPixel(x, y)) > 0 then
      glow:drawPixel(x, y, roll < 14 and hex("F0E8FF") or roll < 50 and hex("C49CFF") or hex("8A3DF0"))
    end
  end
end
-- The sting's far half, brightest at its tip: its length runs along the faces beside its front one, and up the top's and bottom's
local function tip(x, y, far)
  if far < 6 then glow:drawPixel(x, y, far < 2 and hex("F0E8FF") or far < 4 and hex("C49CFF") or hex("8A3DF0", 170)) end
end
for i = 0, 11 do
  for j = 0, 2 do
    -- The spike grows toward +z, the model's back: that end is the outer edge of each side and the top row of its top and bottom
    tip(222 + i, 226 + j, i)
    tip(222 + 12 + 3 + 11 - i, 226 + j, i)
    tip(222 + 12 + j, 214 + i, i)
    tip(222 + 15 + j, 214 + i, i)
  end
end
for y = 0, 2 do for x = 0, 2 do glow:drawPixel(222 + 27 + x, 226 + y, hex("F0E8FF")) end end

-- The rods its tail slides out on, painted last so that nothing before them changes
box(224, 26, 4, 4, 12, IRON, 5)

img:saveAs(OUT .. "/kernacian_scorpion.png")
glow:saveAs(OUT .. "/kernacian_scorpion_glow.png")
