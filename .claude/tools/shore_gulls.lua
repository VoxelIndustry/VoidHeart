-- Draws the coast's gulls on one 32x16 sheet laid out as GullRender's boxes unwrap: a bone-white bird with an ash-grey back, a dull ochre beak and legs,
-- a dark eye on each side of its head, and wings ash-grey at the shoulder running out to soot-black tips. Every face takes a shade up or down here and
-- there, its top edge a little lighter and its bottom a little darker, so the bird doesn't read as plastic even this small.
-- Params: out=<png> (textures/entity/shores/gull.png)
local out = app.params["out"]
local pc = app.pixelColor

local function hex(h)
  return pc.rgba(tonumber(h:sub(2, 3), 16), tonumber(h:sub(4, 5), 16), tonumber(h:sub(6, 7), 16), 255)
end

-- Each colour from its shadow to its light
local WHITE  = { hex("#B9B4A6"), hex("#CEC9BB"), hex("#DED9CB"), hex("#EAE6D9") }
local MANTLE = { hex("#8C887F"), hex("#9C988E"), hex("#ABA79D"), hex("#BAB6AC") }
local SOOT   = { hex("#1C1A17"), hex("#262420"), hex("#302D29"), hex("#3B3833") }
local OCHRE  = { hex("#7E6840"), hex("#9C8250"), hex("#B79A5E"), hex("#C8AC6E") }
local LEG    = { hex("#5E5546"), hex("#6E6452"), hex("#7D725D"), hex("#8A7F68") }
local EYE    = hex("#141210")

local img = Image(32, 16, ColorMode.RGB)
for y = 0, 15 do
  for x = 0, 31 do img:drawPixel(x, y, pc.rgba(0, 0, 0, 0)) end
end

-- A scatter that never repeats in step with the faces
local function noise(x, y)
  local n = (x * 73 + y * 151 + x * y * 17) % 97
  return n
end

-- Fills a face with a colour, its top row lit and its bottom row shaded when it has more than one, and a speck a shade off now and then
local function face(x0, y0, w, h, ramp, flat)
  for y = 0, h - 1 do
    for x = 0, w - 1 do
      local shade = 3
      if not flat and h > 1 then
        if y == 0 then shade = 4 elseif y == h - 1 then shade = 2 end
      end
      local n = noise(x0 + x, y0 + y)
      if n < 14 then shade = math.max(1, shade - 1) elseif n > 88 then shade = math.min(4, shade + 1) end
      img:drawPixel(x0 + x, y0 + y, ramp[shade])
    end
  end
end

-- The faces of a box as entity models unwrap it: top and bottom over the four sides
local function box(u, v, w, h, d, ramps)
  face(u + d, v, w, d, ramps.top, true)
  face(u + d + w, v, w, d, ramps.bottom, true)
  face(u, v + d, d, h, ramps.side)
  face(u + d, v + d, w, h, ramps.back or ramps.side)
  face(u + d + w, v + d, d, h, ramps.side)
  face(u + 2 * d + w, v + d, w, h, ramps.front or ramps.side)
end

-- Body: the ash-grey back on top, white below and round it
box(0, 0, 2, 2, 4, { top = MANTLE, bottom = WHITE, side = WHITE })
-- Its sides grey along their top row, where the back folds down
for x = 0, 3 do
  img:drawPixel(x, 4, MANTLE[3])
  img:drawPixel(6 + x, 4, MANTLE[3])
end
-- Tail: white, its tip a shade darker
box(0, 6, 2, 1, 2, { top = WHITE, bottom = WHITE, side = WHITE, back = MANTLE })
-- Legs
box(8, 6, 1, 1, 1, { top = LEG, bottom = LEG, side = LEG })
-- Head: white, an eye on each side at its front upper corner
box(12, 0, 2, 2, 2, { top = WHITE, bottom = WHITE, side = WHITE })
img:drawPixel(12, 2, EYE)
img:drawPixel(17, 2, EYE)
-- Beak: ochre, its tip darker
box(20, 0, 1, 1, 1, { top = OCHRE, bottom = OCHRE, side = OCHRE, front = { OCHRE[1], OCHRE[1], OCHRE[1], OCHRE[2] } })
-- Wing, drawn on its top face only: ash grey from the shoulder, soot-black over its outer two pixels, a pale trailing edge
for y = 0, 2 do
  for x = 0, 3 do
    local n = noise(3 + x, 10 + y)
    local ramp, shade
    if x >= 2 then
      ramp = SOOT
      shade = (n < 30) and 2 or 3
    else
      ramp = MANTLE
      shade = (y == 0) and 4 or 3
      if n < 18 then shade = 2 end
    end
    img:drawPixel(3 + x, 10 + y, ramp[shade])
  end
end
-- The wing's trailing edge pale where it is grey
img:drawPixel(3, 12, WHITE[3])
img:drawPixel(4, 12, WHITE[2])

local sprite = Sprite(32, 16, ColorMode.RGB)
sprite.cels[1].image = img
sprite:saveAs(out)
