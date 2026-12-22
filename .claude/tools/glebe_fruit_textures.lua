-- Draws the harsh strains' fruit from the plain one, each marked by its temper, and the sheet its bait's model reads.
--   Aseprite.exe -b --script-param "out=src/main/resources/assets/voidheart/textures" --script .claude/tools/glebe_fruit_textures.lua
local pc = app.pixelColor
local out = app.params["out"]
local function hex(s) return pc.rgba(tonumber(s:sub(2, 3), 16), tonumber(s:sub(4, 5), 16), tonumber(s:sub(6, 7), 16), 255) end

local plain = Image { fromFile = out .. "/item/glebe_fruit.png" }
if plain.colorMode ~= ColorMode.RGB then
  local sprite = Sprite { fromFile = out .. "/item/glebe_fruit.png" }
  app.command.ChangePixelFormat { format = "rgb" }
  plain = Image(16, 16, ColorMode.RGB)
  plain:drawSprite(sprite, 1)
end

-- Lays rows of letters over a copy of the plain fruit: a dot leaves its pixel, an underscore clears it
local function mark(name, palette, rows)
  local image = plain:clone()
  for y, row in ipairs(rows) do
    for x = 1, #row do
      local letter = row:sub(x, x)
      if letter == "_" then image:drawPixel(x - 1, y - 1, 0)
      elseif letter ~= "." then image:drawPixel(x - 1, y - 1, palette[letter]) end
    end
  end
  image:saveAs(out .. "/item/glebe_fruit_" .. name .. ".png")
end

-- Pale thorns standing out all round it, their feet darker
mark("barbed", { p = hex("#F2EADC"), t = hex("#CDBFAC"), f = hex("#8F7F78") }, {
  "................",
  "................",
  "................",
  "................",
  ".....p.....p....",
  "......t...t.....",
  "..p...........p.",
  "...t.........t..",
  "......p.........",
  ".......tf.p.....",
  ".p........t....p",
  "..t..p...f....t.",
  "......tf........",
  "................",
  ".....t.....t....",
  "....p.......p...",
})

-- Sticky strands wound over it and hanging off it in drops
mark("clinging", { h = hex("#D9B978"), s = hex("#A9824A"), d = hex("#6B4C28") }, {
  "................",
  "................",
  "................",
  "................",
  "................",
  "................",
  "......s.........",
  ".....hsd........",
  "....s..hsd...s..",
  "...hd....hssd...",
  "...s.........s..",
  "..hsd......s.d..",
  "...ds.hssshd....",
  "....sds..ds.....",
  "...h.s....h.....",
  ".....h....s.....",
})

-- A pale dust lying thick on its shoulders and thinning down it
mark("drowsy", { w = hex("#DDE2F8"), b = hex("#B4BEEC"), d = hex("#8A8CC4"), v = hex("#6C5C94") }, {
  "................",
  "................",
  "................",
  "................",
  "................",
  "................",
  "......b..wb.....",
  "....bwb..bwb....",
  "....vbv.dbdv....",
  ".....v...vd.....",
  "....b..b..v.....",
  "....dbd...wb....",
  "...dv.v..vbv....",
  "................",
  "................",
  "................",
})

-- Split across the middle, two rows of teeth either side of the dark
mark("gaping", { p = hex("#F0E6D2"), t = hex("#C9B79C"), k = hex("#1C0A14"), r = hex("#7A2234"), R = hex("#B04052"), o = hex("#3E2446") }, {
  "................",
  "................",
  "................",
  "................",
  "................",
  "................",
  "................",
  "....orrrrrrro...",
  "...orptptptpro..",
  "...rkpkpkpkpkr..",
  "...rkkkkkkkkkr..",
  "...rkpkpkpkpkr..",
  "...orptptptpro..",
  "....oRRrRRrRo...",
  "................",
  "................",
})

-- The bait: 64 by 32
local SKIN = { hex("#3E2446"), hex("#5A3663"), hex("#7A4E82"), hex("#9C6EA2") }
local FLESH = { hex("#4A1424"), hex("#7A2234"), hex("#9A3244"), hex("#B84A5A") }
local function hash(x, y, k)
  local n = math.sin(x * 127.1 + y * 311.7 + k * 74.7) * 43758.5453
  return n - math.floor(n)
end
local sheet = Image(64, 32, ColorMode.RGB)
local function fill(x0, y0, w, h, ramp, k, base, edge)
  for y = 0, h - 1 do for x = 0, w - 1 do
    local n = hash(math.floor(x / 2), math.floor(y / 2), k) * 0.6 + hash(x, y, k + 3) * 0.4
    local shade = base + (n > 0.68 and 1 or n < 0.3 and -1 or 0)
    if edge then shade = shade + edge(x, y, w, h) end
    sheet:drawPixel(x0 + x, y0 + y, ramp[math.max(1, math.min(#ramp, shade))])
  end end
end
local function side(x, y, w, h) return y == 0 and 1 or y == h - 1 and -1 or 0 end
-- The inside of a jaw: its cut skin round it, darkening to the throat at the back, the last row of the picture
local function mouth(x0, y0, deep)
  fill(x0, y0, 8, 8, FLESH, 11, 3, function(x, y) local back = deep and y or 7 - y; return back > 5 and -2 or back > 3 and -1 or 0 end)
  for i = 0, 7 do
    for _, at in ipairs({ { i, 0 }, { i, 7 }, { 0, i }, { 7, i } }) do sheet:drawPixel(x0 + at[1], y0 + at[2], SKIN[3]) end
  end
end
-- The lower jaw, 8 by 3 by 8, and the upper, 8 by 4 by 8: top, underside, then the four sides
fill(16, 0, 8, 8, SKIN, 2, 1)
fill(0, 8, 32, 3, SKIN, 3, 2, side)
fill(8, 11, 8, 8, SKIN, 5, 3)
fill(0, 19, 32, 4, SKIN, 6, 2, side)
mouth(8, 0, false)
mouth(16, 11, false)
-- The tongue, 3 by 1 by 5
fill(0, 23, 16, 6, FLESH, 8, 4)
-- The stem and its leaf
for y = 23, 26 do for x = 16, 19 do sheet:drawPixel(x, y, hash(x, y, 4) > 0.6 and hex("#7A5836") or hex("#5E4127")) end end
sheet:drawPixel(20, 24, hex("#6FD6C4")); sheet:drawPixel(21, 24, hex("#6FD6C4")); sheet:drawPixel(22, 24, hex("#4AA898")); sheet:drawPixel(21, 23, hex("#6FD6C4")); sheet:drawPixel(22, 23, hex("#6FD6C4"))
-- Rows of teeth, 7 wide and 2 tall: the lower standing points up, the upper hanging points down
local TOOTH, ROOT = hex("#F0E6D2"), hex("#C9B79C")
local function teeth(x0, y0, up, from)
  for x = 0, 6 do
    if (x + from) % 2 == 0 then sheet:drawPixel(x0 + x, y0 + (up and 0 or 1), TOOTH) end
    sheet:drawPixel(x0 + x, y0 + (up and 1 or 0), (x + from) % 2 == 0 and ROOT or FLESH[2])
  end
end
teeth(33, 0, true, 0)
teeth(33, 3, false, 1)
teeth(33, 13, true, 0); teeth(40, 13, true, 0)
teeth(33, 15, false, 1); teeth(40, 15, false, 1)
sheet:saveAs(out .. "/entity/gaping_bait.png")
