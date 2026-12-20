-- Draws the tarred rope a coffle's captives are tied by, wrist to wrist: two strips, each two pixels wide down the block, for the rope's two crossed faces.
-- Three strands twist along it, laid in tar near black, the grooves between them darkest and a dull sheen on each strand's crown where the tar has worn,
-- the second strip a third of a twist on so the faces don't match. It shares the captives' wrist cord's brown, darkened under the tar.
-- Params: out=<png> (textures/entity/taken/coffle_rope.png)
local out = app.params["out"]
local pc = app.pixelColor

local function hex(h)
  return pc.rgba(tonumber(h:sub(2, 3), 16), tonumber(h:sub(4, 5), 16), tonumber(h:sub(6, 7), 16), 255)
end

-- From the grooves to the worn sheen
local TAR = { hex("#120E0B"), hex("#1C1612"), hex("#271F19"), hex("#332820"), hex("#43362A") }
-- How many pixels along one strand's twist runs before the next begins
local TWIST = 3

local img = Image(16, 16, ColorMode.RGB)
for y = 0, 15 do
  for x = 0, 15 do img:drawPixel(x, y, pc.rgba(0, 0, 0, 0)) end
end

local function strip(left, offset)
  for y = 0, 15 do
    for x = 0, 1 do
      -- Strands lean across the strip; each pixel lies somewhere on its strand from groove to crown
      local along = (y + x + offset) % TWIST
      local shade
      if along == 0 then shade = 1 elseif along == 1 then shade = 3 else shade = 2 end
      -- A worn crown now and then, never two together
      if along == 1 and (y * 7 + x * 3 + offset) % 5 == 0 then shade = 5 end
      if along == 1 and (y * 5 + x + offset) % 7 == 3 then shade = 4 end
      img:drawPixel(left + x, y, TAR[shade])
    end
  end
end

strip(0, 0)
strip(2, 1)

local sprite = Sprite(16, 16, ColorMode.RGB)
sprite.cels[1].image = img
sprite:saveAs(out)
