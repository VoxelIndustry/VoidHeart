-- What hangs behind the head of whoever has The Bearing: the splinters' black stone, the gold lit in them on the same
-- layout with the stone between only warmed by it, and the soft light round a lit one.
-- Run: Aseprite.exe -b --script-param "dir=src/main/resources/assets/voidheart/textures/entity/body" --script .claude/tools/bearing_textures.lua
local pc = app.pixelColor
local function hex(h, a)
  return pc.rgba(tonumber(h:sub(2, 3), 16), tonumber(h:sub(4, 5), 16), tonumber(h:sub(6, 7), 16), a or 255)
end

math.randomseed(73)
local SIZE = 32
local STONE = { hex("#0E0B14"), hex("#15111D"), hex("#1D1828"), hex("#272135"), hex("#383049"), hex("#51476A") }
local WARMED = hex("#7C4415", 190)
local GOLD = { hex("#A8651F"), hex("#D58F2C"), hex("#F3BC48"), hex("#FFDE7C"), hex("#FFF3BE") }

local function pick(t, weights)
  local sum = 0
  for _, w in ipairs(weights) do sum = sum + w end
  local r = math.random() * sum
  for i, w in ipairs(weights) do
    r = r - w
    if r <= 0 then return t[i] end
  end
  return t[#t]
end

local stone, gold = Image(SIZE, SIZE, ColorMode.RGB), Image(SIZE, SIZE, ColorMode.RGB)
stone:clear(pc.rgba(0, 0, 0, 0))
gold:clear(pc.rgba(0, 0, 0, 0))
for y = 0, SIZE - 1 do
  for x = 0, SIZE - 1 do
    stone:drawPixel(x, y, pick(STONE, { 5, 9, 9, 6, 3, 1 }))
    gold:drawPixel(x, y, math.random() < 0.78 and pick(GOLD, { 2, 4, 6, 5, 2 }) or WARMED)
  end
end
stone:saveAs(app.params["dir"] .. "/splinters.png")
gold:saveAs(app.params["dir"] .. "/splinters_lit.png")

local HALO = 16
local STEPS = { 0, 0.1, 0.2, 0.34, 0.5, 0.66 }
local halo = Image(HALO, HALO, ColorMode.RGB)
for y = 0, HALO - 1 do
  for x = 0, HALO - 1 do
    local dx, dy = (x - 7.5) / 7.5, (y - 7.5) / 7.5
    local near = 1 - math.sqrt(dx * dx + dy * dy) + (math.random() - 0.5) * 0.06
    local step = STEPS[math.max(1, math.min(#STEPS, math.floor(near * #STEPS) + 1))]
    if near <= 0 then step = 0 end
    local v = math.floor(step * 255)
    halo:drawPixel(x, y, pc.rgba(255, 255, 255, v))
  end
end
halo:saveAs(app.params["dir"] .. "/splinters_halo.png")
