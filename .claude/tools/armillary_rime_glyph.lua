-- The Rime Bastion's glyph on the armillary's bubbles: icicles hanging from a ledge, white fill (tinted by the theme) in the other glyphs' dark outline
local sprite = app.open(app.params["src"])
local img = Image(sprite.width, sprite.height, ColorMode.RGB)
img:drawSprite(sprite, 1)
sprite:close()
local pc = app.pixelColor
local U, V = 112, 104
local WHITE = pc.rgba(255, 255, 255, 255)
local DARK = pc.rgba(0x0B, 0x08, 0x10, 255)

local mask = {}
local function set(x, y) mask[y * 16 + x] = true end
-- A ledge of the keep, two rows deep
for y = 3, 4 do for x = 3, 11 do set(x, y) end end
-- Three icicles under it, the middle one broad and longest
for y = 5, 6 do set(4, y); set(6, y); set(7, y); set(8, y); set(10, y) end
set(4, 7); set(7, 7); set(10, 7)
set(7, 8); set(10, 8)
set(7, 9); set(7, 10)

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
