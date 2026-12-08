-- The Salt Pits' glyph on the armillary's bubbles: a miner's pick, its head arched over the haft. Like the others it is a white
-- silhouette in a one-pixel dark outline, tinted by the screen, in theme id 9's cell.
-- Usage: Aseprite.exe -b --script-param "sheet=src/main/resources/assets/voidheart/textures/gui/armillary.png" --script .claude/tools/armillary_salt_pits_glyph.lua
local path = app.params["sheet"]
local pc = app.pixelColor

local source = app.open(path)
local img = Image(source.width, source.height, ColorMode.RGB)
img:drawSprite(source, 1)
source:close()

local U, V = 9 * 16, 104
local WHITE = pc.rgba(255, 255, 255, 255)
local DARK = pc.rgba(0x0B, 0x08, 0x10, 255)

-- A pick laid corner to corner: its haft from the lower left, its head a curved blade across the upper right, as an asymmetric
-- silhouette that can't read as the mycosis glyph's cap and stem
local CENTRE_X, CENTRE_Y = 3.5, 12.5
local function filled(x, y)
  if x < 0 or x > 15 or y < 0 or y > 15 then return false end
  -- The haft, two pixels thick along x + y = 15
  local s = x + y
  if (s == 15 or s == 16) and x >= 2 and x <= 10 then return true end
  -- The head, an arc round the haft's foot, thinning toward its points
  local dx, dy = x + 0.5 - CENTRE_X, y + 0.5 - CENTRE_Y
  local d = math.sqrt(dx * dx + dy * dy)
  if dx < 1 or dy > -1 then return false end
  local along = math.abs(math.atan(-dy, dx) - math.pi / 4)
  local thick = along < 0.35 and 1.4 or 0.8
  return math.abs(d - 9.6) <= thick
end

for y = 0, 15 do
  for x = 0, 15 do
    local c = pc.rgba(0, 0, 0, 0)
    if filled(x, y) then c = WHITE
    else
      for dy = -1, 1 do
        for dx = -1, 1 do
          if filled(x + dx, y + dy) then c = DARK end
        end
      end
    end
    img:drawPixel(U + x, V + y, c)
  end
end

local sprite = Sprite(img.width, img.height, ColorMode.RGB)
sprite.cels[1].image = img
sprite:saveAs(path)
sprite:close()
print("salt pits glyph drawn at " .. U .. "," .. V)
