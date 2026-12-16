-- A made creature's graft (AbominationRender.submitGraft): the growth sheet, whose GROWTH region (64,160 64x32) is pale leaf and moss the strain's feed
-- tints, and the root veins, pale branching veins over the HIDE and LIMB regions that show under a root graft's hide, tinted the same way.
-- Run: Aseprite.exe -b --script-param "out=src/main/resources/assets/voidheart/textures/entity/abomination/graft" --script .claude/tools/graft_textures.lua
local pc = app.pixelColor
local out = app.params["out"] or "."
local W, H = 128, 192

local seed = 7
local function rand()
  seed = (seed * 1103515245 + 12345) % 2147483648
  return seed / 2147483648
end
local function irand(n) return math.floor(rand() * n) end

local function grey(v, a)
  v = math.max(0, math.min(255, math.floor(v)))
  return pc.rgba(v, v, v, a or 255)
end

-- Growth: leaf clusters over a darker moss ground, never clear, so every face of a box reads as growth
local growth = Image(W, H, ColorMode.RGB)
growth:clear(pc.rgba(0, 0, 0, 0))
local gx, gy, gw, gh = 64, 160, 64, 32
for y = gy, gy + gh - 1 do
  for x = gx, gx + gw - 1 do
    local v = 150 + irand(40)
    if (x + y) % 3 == 0 then v = v - 22 end
    growth:drawPixel(x, y, grey(v))
  end
end
-- Leaves: small lozenges, lit on their upper edge and shaded on their lower
for _ = 1, 90 do
  local cx, cy = gx + irand(gw), gy + irand(gh)
  local len = 2 + irand(3)
  for i = 0, len - 1 do
    local x = cx + i
    if x < gx + gw then
      growth:drawPixel(x, cy, grey(225 + irand(25)))
      if cy + 1 < gy + gh then growth:drawPixel(x, cy + 1, grey(120 + irand(20))) end
    end
  end
end
-- A few dark gaps between clumps
for _ = 1, 40 do
  local x, y = gx + irand(gw), gy + irand(gh)
  growth:drawPixel(x, y, grey(80 + irand(20)))
end
growth:saveAs(out .. "/growth.png")

-- Root veins: wandering branches, each a pale line with a darker rim, over the hide and limb regions
local veins = Image(W, H, ColorMode.RGB)
veins:clear(pc.rgba(0, 0, 0, 0))
local function vein(x0, y0, x1, y1, region)
  local x, y = x0, y0
  local steps = 0
  while steps < 200 do
    steps = steps + 1
    if x < region[1] or x >= region[1] + region[3] or y < region[2] or y >= region[2] + region[4] then return end
    veins:drawPixel(x, y, grey(235))
    -- A darker rim below each vein pixel where it is clear
    if y + 1 < region[2] + region[4] and pc.rgbaA(veins:getPixel(x, y + 1)) == 0 then
      veins:drawPixel(x, y + 1, grey(110, 255))
    end
    if rand() < 0.08 then
      vein(x, y, x + irand(9) - 4, y + 6, region)
    end
    local dx = x1 > x and 1 or (x1 < x and -1 or 0)
    local dy = y1 > y and 1 or (y1 < y and -1 or 0)
    if rand() < 0.45 then dx = irand(3) - 1 end
    if dx == 0 and dy == 0 then return end
    x, y = x + dx, y + dy
  end
end
local regions = { { 0, 0, 128, 64 }, { 0, 64, 64, 32 } }
for _, region in ipairs(regions) do
  local count = math.floor(region[3] * region[4] / 260)
  for _ = 1, count do
    local x0 = region[1] + irand(region[3])
    local y0 = region[2] + irand(region[4])
    vein(x0, y0, x0 + irand(17) - 8, y0 + 10 + irand(10), region)
  end
end
veins:saveAs(out .. "/root_veins.png")
-- In flesh: the growth is sinew and knotted meat in its own colours, and the veins stand dark and raised against the red hide
local function rgb(r, g, b, a)
  return pc.rgba(r, g, b, a or 255)
end
local meat = Image(W, H, ColorMode.RGB)
meat:clear(pc.rgba(0, 0, 0, 0))
for y = gy, gy + gh - 1 do
  for x = gx, gx + gw - 1 do
    local v = rand()
    local c = v < 0.3 and rgb(74, 22, 30) or (v < 0.75 and rgb(104, 30, 40) or rgb(132, 42, 52))
    meat:drawPixel(x, y, c)
  end
end
-- Sinew: pale strands running along the region, lit on top and shaded under
for _ = 1, 26 do
  local x, y = gx + irand(gw), gy + irand(gh)
  local len = 4 + irand(8)
  for i = 0, len - 1 do
    local px = x + i
    local py = y + ((i // 3) % 2)
    if px < gx + gw and py < gy + gh then
      meat:drawPixel(px, py, rgb(214, 160, 150))
      if py + 1 < gy + gh then meat:drawPixel(px, py + 1, rgb(60, 16, 22)) end
    end
  end
end
-- Knots: small round swellings, a bright rim over a dark core
for _ = 1, 18 do
  local cx, cy = gx + 1 + irand(gw - 2), gy + 1 + irand(gh - 2)
  meat:drawPixel(cx, cy, rgb(58, 14, 20))
  meat:drawPixel(cx - 1, cy, rgb(160, 64, 70))
  meat:drawPixel(cx, cy - 1, rgb(188, 92, 96))
  meat:drawPixel(cx + 1, cy, rgb(120, 36, 46))
end
meat:saveAs(out .. "/growth_flesh.png")

local raised = Image(W, H, ColorMode.RGB)
raised:clear(pc.rgba(0, 0, 0, 0))
seed = 7
local function rvein(x, y, x1, y1, region)
  local steps = 0
  while steps < 200 do
    steps = steps + 1
    if x < region[1] or x >= region[1] + region[3] or y < region[2] or y >= region[2] + region[4] then return end
    raised:drawPixel(x, y, rgb(46, 14, 34))
    -- Lit on its upper edge, as a vein standing proud of the hide
    if y - 1 >= region[2] and pc.rgbaA(raised:getPixel(x, y - 1)) == 0 then raised:drawPixel(x, y - 1, rgb(176, 96, 110)) end
    if rand() < 0.08 then rvein(x, y, x + irand(9) - 4, y + 6, region) end
    local dx = x1 > x and 1 or (x1 < x and -1 or 0)
    local dy = y1 > y and 1 or (y1 < y and -1 or 0)
    if rand() < 0.45 then dx = irand(3) - 1 end
    if dx == 0 and dy == 0 then return end
    x, y = x + dx, y + dy
  end
end
for _, region in ipairs(regions) do
  local count = math.floor(region[3] * region[4] / 220)
  for _ = 1, count do
    local x0 = region[1] + irand(region[3])
    local y0 = region[2] + irand(region[4])
    rvein(x0, y0, x0 + irand(17) - 8, y0 + 10 + irand(10), region)
  end
end
raised:saveAs(out .. "/root_veins_flesh.png")
print("wrote the graft sheets to " .. out)
