-- The Windward Monastery's glyph on the armillary's bubbles: two rock pillars, each with a chapel under a pitched roof on its top, white fill (tinted by the theme) in
-- the other glyphs' dark outline
local sprite = app.open(app.params["src"])
local img = Image(sprite.width, sprite.height, ColorMode.RGB)
img:drawSprite(sprite, 1)
sprite:close()
local pc = app.pixelColor
local U, V = 192, 104
local WHITE = pc.rgba(255, 255, 255, 255)
local DARK = pc.rgba(0x0B, 0x08, 0x10, 255)

local mask = {}
local function set(x, y) mask[y * 16 + x] = true end
-- Two pillars of rock, the left one taller, each with a chapel under a pitched roof on its top and a dark door in its wall
local function chapelOnPillar(cx, top)
  -- A roof with eaves wider than the chapel, so it reads as a house and not the pillar's tip
  set(cx, top)
  for x = cx - 1, cx + 1 do set(x, top + 1) end
  for x = cx - 2, cx + 2 do set(x, top + 2) end
  for y = top + 3, top + 4 do for x = cx - 1, cx + 1 do if not (x == cx and y == top + 4) then set(x, y) end end end
  for y = top + 5, 12 do for x = cx - 1, cx + 1 do set(x, y) end end
  for x = cx - 2, cx + 2 do set(x, 13) end
end
chapelOnPillar(4, 1)
chapelOnPillar(11, 4)

for y = 0, 15 do
  for x = 0, 15 do
    img:drawPixel(U + x, V + y, pc.rgba(0, 0, 0, 0))
  end
end
for y = 0, 15 do
  for x = 0, 15 do
    if mask[y * 16 + x] then
      img:drawPixel(U + x, V + y, WHITE)
    else
      local edge = false
      for dy = -1, 1 do
        for dx = -1, 1 do
          local nx, ny = x + dx, y + dy
          if nx >= 0 and nx < 16 and ny >= 0 and ny < 16 and mask[ny * 16 + nx] then edge = true end
        end
      end
      if edge then img:drawPixel(U + x, V + y, DARK) end
    end
  end
end
img:saveAs(app.params["out"])
