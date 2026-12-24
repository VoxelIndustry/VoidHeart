-- Draws a fallen shard's crystal in the palatine halls: near-black glass cut in uneven facets, each a shade of its own with a faint ridge where two
-- meet, and a lit overlay of a few stars caught deep inside (shard_<k>, shard_<k>_glow), four tiles a block's faces are dealt from at random.
-- Params: out=<dir> (textures/block/palatine)
local out = app.params["out"]
local pc = app.pixelColor

local seed = 11
local function rand()
  seed = (seed * 1103515245 + 12345) % 2147483648
  return seed / 2147483648
end
local function reseed(s) seed = s; rand(); rand() end

local function hex(h, a)
  return pc.rgba(tonumber(h:sub(2, 3), 16), tonumber(h:sub(4, 5), 16), tonumber(h:sub(6, 7), 16), a or 255)
end
local function ramp(list)
  local r = {}
  for i, h in ipairs(list) do r[i] = hex(h) end
  return r
end
local function clamp(v, lo, hi) return math.max(lo, math.min(hi, v)) end
local function col(r, index) return r[clamp(math.floor(index + 0.5), 1, #r)] end

-- Black glass with a cold violet depth, darkest to the ridges' sheen
local K = ramp({ "#020104", "#040309", "#06050E", "#090713", "#0C0A19", "#110E21", "#17132B", "#201A37", "#2C2547" })
-- Stars: faint violet, cold blue-white, the halls' green, and a rare bright white
local STARS = { hex("#7F6BC4"), hex("#9AA8E8"), hex("#3A9A6E"), hex("#DCD8FF") }

local function save(img, path)
  local sprite = Sprite(img.width, img.height, ColorMode.RGB)
  sprite.cels[1].image = img
  sprite:saveAs(path)
  sprite:close()
end

local function shard(k)
  reseed(101 + k * 37)
  local img = Image(16, 16, ColorMode.RGB)
  local glow = Image(16, 16, ColorMode.RGB)
  glow:clear(pc.rgba(0, 0, 0, 0))
  -- Two or three cuts across the tile part it into facets
  local cuts = {}
  for c = 1, 2 + math.floor(rand() * 2) do
    local angle = rand() * math.pi
    cuts[c] = { nx = math.cos(angle), ny = math.sin(angle), d = (rand() - 0.5) * 9 }
  end
  local shades = {}
  for f = 0, 7 do shades[f] = 2.4 + rand() * 1.8 end
  for y = 0, 15 do
    for x = 0, 15 do
      local px, py = x - 7.5, y - 7.5
      local facet = 0
      local nearest = 99
      for c, cut in ipairs(cuts) do
        local side = px * cut.nx + py * cut.ny - cut.d
        if side > 0 then facet = facet + (1 << (c - 1)) end
        nearest = math.min(nearest, math.abs(side))
      end
      local shade = shades[facet] + (px * 0.05 - py * 0.07)
      if nearest < 0.6 then shade = shade + 1.1 end
      if rand() < 0.12 then shade = shade + (rand() < 0.5 and -1 or 1) end
      img:drawPixel(x, y, col(K, shade))
    end
  end
  -- A few stars, deep in the glass: most a single faint point, now and then a brighter one with a dim halo
  local count = 3 + math.floor(rand() * 3)
  for n = 1, count do
    local x = math.floor(rand() * 16)
    local y = math.floor(rand() * 16)
    local bright = rand() < 0.3
    local star = bright and STARS[4] or STARS[1 + math.floor(rand() * 3)]
    glow:drawPixel(x, y, star)
    if bright then
      local r, g, b = pc.rgbaR(star), pc.rgbaG(star), pc.rgbaB(star)
      for _, o in ipairs({ { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) do
        local hx, hy = (x + o[1]) % 16, (y + o[2]) % 16
        if pc.rgbaA(glow:getPixel(hx, hy)) == 0 then glow:drawPixel(hx, hy, pc.rgba(r, g, b, 90)) end
      end
    end
  end
  save(img, out .. "/shard_" .. k .. ".png")
  save(glow, out .. "/shard_" .. k .. "_glow.png")
  local meta = io.open(out .. "/shard_" .. k .. "_glow.png.mcmeta", "wb")
  meta:write('{\n  "texture": {\n    "mipmap_strategy": "mean"\n  }\n}\n')
  meta:close()
end

for k = 0, 3 do shard(k) end
print("Drew four shard tiles into " .. out)
