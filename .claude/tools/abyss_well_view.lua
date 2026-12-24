-- The threshold an Abyss Well's portal shows, textures/misc/palatine_threshold.png, from captures of it taken in the game.
-- ABYSS_WELL_VIEW=true ./gradlew runClientGameTest -PgameTest=AbyssWell takes them, abyss-well-view-0 to 2, from the dais where the mirror's middle
-- stands, 110 degrees wide. Params: files=a.png;b.png;c.png, out=palatine_threshold.png.
-- The darkest of the captures at each pixel has no mote in it. The halls are lit for eyes used to their dark, so what is seen from a lit base is raised,
-- the dark parts more than the lines, and four pixels made one, keeping a line as bright as its brightest pixel.

local pc = app.pixelColor
local SIZE = 512
local LIFT = 0.62
local GAIN = 1.25

local views = {}
for file in app.params["files"]:gmatch("[^;]+") do
  local sprite = app.open(file)
  local img = Image(sprite.width, sprite.height, ColorMode.RGB)
  img:drawSprite(sprite, 1)
  sprite:close()
  views[#views + 1] = img
end

local function seen(x, y)
  local r, g, b = 255, 255, 255
  for _, view in ipairs(views) do
    local v = view:getPixel(x, y)
    r, g, b = math.min(r, pc.rgbaR(v)), math.min(g, pc.rgbaG(v)), math.min(b, pc.rgbaB(v))
  end
  return r, g, b
end

local out = Image(SIZE, SIZE, ColorMode.RGB)
local step = views[1].width // SIZE
for y = 0, SIZE - 1 do
  for x = 0, SIZE - 1 do
    local br, bg, bb, brightest = 0, 0, 0, -1
    for dy = 0, step - 1 do
      for dx = 0, step - 1 do
        local r, g, b = seen(x * step + dx, y * step + dy)
        if r + g + b > brightest then
          br, bg, bb, brightest = r, g, b, r + g + b
        end
      end
    end
    local most = math.max(br, bg, bb) / 255
    -- One factor for all three, so nothing changes hue
    local raise = most > 0 and math.min(1 / most, most ^ LIFT * GAIN / most) or 0
    out:drawPixel(x, y, pc.rgba(math.floor(br * raise + 0.5), math.floor(bg * raise + 0.5), math.floor(bb * raise + 0.5), 255))
  end
end
out:saveAs(app.params["out"])
