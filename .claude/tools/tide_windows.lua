-- Draws what tide glass is worked into: the tide-glass pane's edge and its item, a window of the starry dark in a thin violet frame, and the Tide Lens,
-- the Memoriam Lens's disc re-made in arrogant iron round a pane of the tide's dark.
-- Run with Aseprite: --script-param "out=src/main/resources/assets/voidheart/textures" --script this file.
local out = app.params["out"]
local pc = app.pixelColor

local function hex(s) return { tonumber(s:sub(1, 2), 16), tonumber(s:sub(3, 4), 16), tonumber(s:sub(5, 6), 16) } end
local function rgba(c) return pc.rgba(c[1], c[2], c[3], 255) end
local function hash(x, y, seed)
  local n = (x * 73856093) ~ (y * 19349663) ~ (seed * 83492791)
  n = (n ~ (n >> 13)) * 1274126177
  return ((n ~ (n >> 16)) & 0xFFFF) / 0xFFFF
end

-- Tide glass's own shades, deepest first, and its stars, faint to bright
local TIDE = { hex("090612"), hex("0E091A"), hex("140D24"), hex("1F0F38") }
local FRAME_LIGHT = hex("2E1A52")
local STARS = { hex("4A3570"), hex("8061B3"), hex("C8B8F0") }
local IRON = { hex("3E4654"), hex("5E6878"), hex("A9B6C8") }

local function blank()
  local img = Image(16, 16, ColorMode.RGB)
  for y = 0, 15 do for x = 0, 15 do img:drawPixel(x, y, pc.rgba(0, 0, 0, 0)) end end
  return img
end

-- The edge: the pane's narrow top and sides, read from its middle columns, a deep rim lit along one side with a mote now and then
local edge = blank()
for y = 0, 15 do
  for x = 0, 15 do
    local c = TIDE[2]
    if x == 7 then c = TIDE[4] elseif x == 8 then c = TIDE[3] end
    if x >= 7 and x <= 8 and hash(x, y, 11) < 0.08 then c = STARS[1] end
    edge:drawPixel(x, y, rgba(c))
  end
end
app.fs.makeAllDirectories(out .. "/block/shores")
edge:saveAs(out .. "/block/shores/tide_glass_pane_top.png")

-- The pane's icon: a window of the dark in its violet frame with stars at several depths
local pane = blank()
for y = 0, 15 do
  for x = 0, 15 do
    local c
    if x == 0 or y == 0 then c = FRAME_LIGHT
    elseif x == 15 or y == 15 then c = TIDE[3]
    else c = (hash(x, y, 5) < 0.3) and TIDE[2] or TIDE[1] end
    pane:drawPixel(x, y, rgba(c))
  end
end
for _, star in ipairs({ { 4, 4, 3 }, { 11, 6, 2 }, { 7, 10, 2 }, { 12, 12, 1 }, { 3, 12, 1 }, { 9, 3, 1 } }) do
  pane:drawPixel(star[1], star[2], rgba(STARS[star[3]]))
end
pane:drawPixel(5, 4, rgba(STARS[1])) pane:drawPixel(4, 5, rgba(STARS[1]))
app.fs.makeAllDirectories(out .. "/item")
pane:saveAs(out .. "/item/tide_glass_pane.png")

-- The lens: the Memoriam Lens's shape, its copper turned to iron and its glow to the tide's dark, with a few stars caught in it
local sprite = app.open(out .. "/item/memoriam_lens.png")
local src = Image(sprite.width, sprite.height, ColorMode.RGB)
src:drawSprite(sprite, 1)
sprite:close()
local RECOLOUR = {
  ["6A3425"] = IRON[2], ["C3713F"] = IRON[3], ["A63C1C"] = IRON[1],
  ["CC5A18"] = TIDE[4], ["FFB433"] = TIDE[2], ["FFE173"] = TIDE[1], ["FFFAC2"] = TIDE[1],
}
local lens = blank()
for y = 0, 15 do
  for x = 0, 15 do
    local v = src:getPixel(x, y)
    if pc.rgbaA(v) > 0 then
      local key = string.format("%02X%02X%02X", pc.rgbaR(v), pc.rgbaG(v), pc.rgbaB(v))
      local c = RECOLOUR[key]
      lens:drawPixel(x, y, c and rgba(c) or v)
    end
  end
end
for _, star in ipairs({ { 7, 6, 3 }, { 9, 9, 2 }, { 6, 9, 1 }, { 10, 6, 1 } }) do
  lens:drawPixel(star[1], star[2], rgba(STARS[star[3]]))
end
lens:saveAs(out .. "/item/tide_lens.png")
