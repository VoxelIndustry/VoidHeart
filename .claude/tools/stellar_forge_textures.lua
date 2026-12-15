-- Draws the Stellar Shatter Forge and the Stellar Corona that makes it: the forge as it was, with the corona fitted round its anvil.
--
--   block/stellar_shatter_forge_inactive   the forge's idle sheet, with the corona's band, rays and star drawn into its unused corners
--   block/stellar_shatter_forge            its lit sheet: the forge's lit eye, the corona a shade brighter and its star alight
--   item/stellar_corona                    the corona alone, a circlet of voidstone metal crowned with pale white-gold rays and a star
--
-- The corona's places on the 32x32 sheets, which models/block/stellar_shatter_forge*.json map onto its elements:
--   band   x 0-15, y 16-17   (uv 0-8, 8-9)       front row, then the top and underside
--   ray    x 24-25, y 16-17  (uv 12-13, 8-9)     tip, then shaft
--   star   x 24-26, y 19-21  (uv 12-13.5, 9.5-11) a four-point star, its corners clear
--
-- Run from the repository root:
--   Aseprite.exe -b --script-param "dir=src/main/resources/assets/voidheart/textures" --script .claude/tools/stellar_forge_textures.lua

local dir = app.params["dir"]
local pc = app.pixelColor

local function hex(text)
  return pc.rgba(tonumber(text:sub(1, 2), 16), tonumber(text:sub(3, 4), 16), tonumber(text:sub(5, 6), 16), 255)
end
local CLEAR = pc.rgba(0, 0, 0, 0)

-- Pale white-gold, kept muted on the block so the forge stays quiet: dark to light, then the star's white
local GOLD = { hex("6F6348"), hex("9A8C66"), hex("C2B68E"), hex("E2DAB8") }
local GOLD_LIT = { hex("8A7C56"), hex("B8AA7E"), hex("DCD2AA"), hex("F4EED6") }
local WHITE = hex("FFFDF4")

-- Voidstone metal of the item, dark to light, and its outline
local V = { hex("261B29"), hex("2D262F"), hex("37303A"), hex("45464B"), hex("5A5862") }
local OUTLINE = hex("150F14")

local function load(path)
  local sprite = app.open(path)
  local img = Image(sprite.width, sprite.height, ColorMode.RGB)
  img:drawSprite(sprite, 1)
  sprite:close()
  return img
end

local function save(img, path)
  local sprite = Sprite(img.width, img.height, ColorMode.RGB)
  sprite.cels[1].image = img
  sprite:saveAs(path)
  sprite:close()
end

-- The corona's pieces on a forge sheet
local function corona(img, lit)
  local g = lit and GOLD_LIT or GOLD

  -- The band: a pale front row broken by a brighter mark every few pixels, and a darker row for its top and underside
  for x = 0, 15 do
    local front = g[2]
    if x % 4 == 2 then front = g[3] end
    if x == 0 or x == 15 then front = g[1] end
    img:drawPixel(x, 16, front)
    img:drawPixel(x, 17, g[1])
  end

  -- A ray: pale tip over a mid shaft, its side a shade darker
  img:drawPixel(24, 16, g[4])
  img:drawPixel(24, 17, g[3])
  img:drawPixel(25, 16, g[3])
  img:drawPixel(25, 17, g[2])

  -- The star, a plus with its corners left clear: dull gold idle, white with pale arms lit
  for y = 19, 21 do
    for x = 24, 26 do
      img:drawPixel(x, y, CLEAR)
    end
  end
  local centre = lit and WHITE or g[3]
  local arm = lit and g[4] or g[2]
  img:drawPixel(25, 20, centre)
  img:drawPixel(25, 19, arm)
  img:drawPixel(25, 21, arm)
  img:drawPixel(24, 20, arm)
  img:drawPixel(26, 20, arm)
end

local idle = load(dir .. "/block/shatter_forge_inactive.png")
corona(idle, false)
save(idle, dir .. "/block/stellar_shatter_forge_inactive.png")

local active = load(dir .. "/block/shatter_forge.png")
corona(active, true)
save(active, dir .. "/block/stellar_shatter_forge.png")

-- The item: a crown of pale white-gold set on a circlet of voidstone metal, its tallest point carrying the star.
-- p l m d pale to dark gold, e c b a voidstone light to dark, h its highlight; the outline is added round it
local ITEM = {
  "................",
  "................",
  "................",
  ".......pl.......",
  "..pl...pm...lm..",
  ".pllm.plmd.llmd.",
  ".plllpllmmlllmd.",
  ".lmpmmmmmmmmpmd.",
  ".heeeeeeeeeeeec.",
  ".hcccccccccccca.",
  ".bbbbbbmlbbbbba.",
  "..aaaaaaaaaaaa..",
  "....aaaaaaaa....",
  "................",
  "................",
  "................",
}
local KEY = {
  p = GOLD_LIT[4], l = GOLD_LIT[3], m = GOLD_LIT[2], d = GOLD_LIT[1],
  e = V[4], c = V[3], b = V[2], a = V[1], h = V[5],
}

local item = Image(16, 16, ColorMode.RGB)
item:clear(CLEAR)
local filled = {}
for y = 0, 15 do
  for x = 0, 15 do
    local c = KEY[ITEM[y + 1]:sub(x + 1, x + 1)]
    if c then
      item:drawPixel(x, y, c)
      filled[y * 16 + x] = true
    end
  end
end

-- Outline every clear pixel touching the piece
local edge = {}
for y = 0, 15 do
  for x = 0, 15 do
    if not filled[y * 16 + x] then
      for _, d in ipairs({ { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) do
        local nx, ny = x + d[1], y + d[2]
        if nx >= 0 and nx <= 15 and ny >= 0 and ny <= 15 and filled[ny * 16 + nx] then
          edge[y * 16 + x] = true
        end
      end
    end
  end
end
for k in pairs(edge) do
  item:drawPixel(k % 16, k // 16, OUTLINE)
end

-- The star on the tallest point, a four-point glint with no outline, as an Epiphany's
local STAR = {
  { 7, 0, GOLD_LIT[3] }, { 8, 0, GOLD_LIT[3] },
  { 5, 1, GOLD_LIT[2] }, { 6, 1, GOLD_LIT[4] }, { 7, 1, WHITE }, { 8, 1, WHITE }, { 9, 1, GOLD_LIT[4] }, { 10, 1, GOLD_LIT[2] },
  { 7, 2, WHITE }, { 8, 2, GOLD_LIT[4] },
}
for _, s in ipairs(STAR) do
  item:drawPixel(s[1], s[2], s[3])
end

save(item, dir .. "/item/stellar_corona.png")
