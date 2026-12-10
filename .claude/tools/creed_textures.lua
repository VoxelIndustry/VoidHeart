-- Draws the creed's glimpse: a voidstone corridor seen in one-point perspective through a doorway, 16x32 for a door two blocks tall. Brick walls,
-- a tiled floor and a low ceiling run dark from the doorway to a pale caged lamp at the far end, quantised to the voidstone ramp with a Bayer dither.
-- Run from the repository root:
--   "/c/Program Files (x86)/Steam/steamapps/common/Aseprite/Aseprite.exe" -b --script-param "out=src/main/resources/assets/voidheart/textures/entity/curse_creed.png" --script .claude/tools/creed_textures.lua

local pc = app.pixelColor
local out = app.params["out"] or "curse_creed.png"

local W, H = 16, 32
-- The far end of the corridor, as a rectangle in the picture. It sits toward the picture's right, the side the door opens on, so the narrow gap
-- of an ajar door shows the lit end
local FAR = { left = 9, right = 13, top = 5, bottom = 13 }
local LAMP_X = 11

-- Voidstone, darkest first, then the lamp's tones
local RAMP = {
  { 0x14, 0x0E, 0x18 },
  { 0x1D, 0x15, 0x21 },
  { 0x26, 0x1B, 0x29 },
  { 0x2D, 0x26, 0x2F },
  { 0x31, 0x2C, 0x38 },
  { 0x3B, 0x35, 0x3E },
  { 0x45, 0x46, 0x4B },
  { 0x57, 0x52, 0x5E },
  { 0x6E, 0x68, 0x78 },
}
local LAMP = { 0xF2, 0xEA, 0xD6 }

local BAYER = {
  { 0, 8, 2, 10 },
  { 12, 4, 14, 6 },
  { 3, 11, 1, 9 },
  { 15, 7, 13, 5 },
}

local function lerp(a, b, t)
  return a + (b - a) * t
end

-- Which surface a pixel lies on, and how far down the corridor: the edge of the shrinking frame it meets first
local function surface(x, y)
  local tl = x / FAR.left
  local tr = (W - x) / (W - FAR.right)
  local tt = y / FAR.top
  local tb = (H - y) / (H - FAR.bottom)
  local t, name = tl, "left"
  if tr < t then t, name = tr, "right" end
  if tt < t then t, name = tt, "ceiling" end
  if tb < t then t, name = tb, "floor" end
  return math.min(t, 1), name
end

local img = Image(W, H, ColorMode.RGB)
for y = 0, H - 1 do
  for x = 0, W - 1 do
    local cx, cy = x + 0.5, y + 0.5
    local level
    if cx > FAR.left and cx < FAR.right and cy > FAR.top and cy < FAR.bottom then
      -- The far wall, lit by the lamp hung over it
      local d = math.sqrt((cx - LAMP_X) ^ 2 + (cy - 7) ^ 2)
      level = 8.4 - d * 0.8
    else
      local t, name = surface(cx, cy)
      local base = name == "floor" and 6.4 or name == "ceiling" and 3.6 or 5.4
      -- Brick courses along the walls and tile joints across the floor, in perspective
      local top = lerp(0, FAR.top, t)
      local bottom = lerp(H, FAR.bottom, t)
      local left = lerp(0, FAR.left, t)
      local right = lerp(W, FAR.right, t)
      if name == "left" or name == "right" then
        local up = (bottom - cy) / (bottom - top) * 6
        if up - math.floor(up) < 0.22 then base = base - 1.6 end
      elseif name == "floor" then
        local across = (cx - left) / (right - left) * 3
        local deep = 1 / (1.08 - t)
        if across - math.floor(across) < 0.12 or deep - math.floor(deep) < 0.14 then base = base - 1.3 end
      end
      -- Dark by the doorway, lighter toward the lamp
      level = base * (0.55 + 0.45 * t)
      -- Darker where two surfaces meet, so the corridor's corners read
      local second = math.huge
      for _, other in ipairs({ x / FAR.left, (W - x) / (W - FAR.right), y / FAR.top, (H - y) / (H - FAR.bottom) }) do
        if other > t + 1e-6 and other < second then second = other end
      end
      if second - t < 0.06 then level = level - 1.5 end
    end
    local dither = ((BAYER[y % 4 + 1][x % 4 + 1] + 0.5) / 16 - 0.5) * 0.6
    local index = math.max(1, math.min(#RAMP, math.floor(level + dither + 0.5)))
    local c = RAMP[index]
    img:drawPixel(x, y, pc.rgba(c[1], c[2], c[3], 255))
  end
end

-- The lamp: a pale cage hung just under the ceiling at the far end
for _, x in ipairs({ LAMP_X - 1, LAMP_X }) do
  img:drawPixel(x, 6, pc.rgba(LAMP[1], LAMP[2], LAMP[3], 255))
  img:drawPixel(x, 7, pc.rgba(0xC8, 0xBE, 0xA6, 255))
  img:drawPixel(x, 5, pc.rgba(0x45, 0x46, 0x4B, 255))
end

img:saveAs(out)
print("Saved " .. out)
