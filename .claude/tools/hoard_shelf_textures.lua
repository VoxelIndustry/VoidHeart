-- Draws the Hoard Shelf's back and edges from the polished voidstone its boards are cut from.
--
--   hoard_shelf_back           the recessed panel behind what stands on it, darker than the boards
--   hoard_shelf_back_covenant  the same with two linked diamonds in copper between the upper places, _covenant_lit in the mate green, and
--                              _covenant_glow only that sigil, laid over at full light
--   hoard_shelf_edge           the front of its boards and posts: a thin copper inlay along the upper board with a teal glint, _dim with it dimmed
--
-- Run from the repository root:
--   Aseprite.exe -b --script-param "dir=src/main/resources/assets/voidheart/textures/block" --script .claude/tools/hoard_shelf_textures.lua

local dir = app.params["dir"]
local pc = app.pixelColor

local function hex(text)
  return pc.rgba(tonumber(text:sub(1, 2), 16), tonumber(text:sub(3, 4), 16), tonumber(text:sub(5, 6), 16), 255)
end

local COPPER, COPPER_DARK = hex("7A3F2A"), hex("57301F")
local MATE = hex("3FC89A")
local TEAL, TEAL_DIM, TEAL_BRIGHT = hex("2A7C69"), hex("1D4A40"), hex("7CE8D6")
local SHADOW, DEEP = hex("261B29"), hex("221A26")
local SIGIL = { { 1, 0 }, { 0, 1 }, { 2, 1 }, { 1, 2 }, { 0, 3 }, { 2, 3 }, { 1, 4 } }
-- Where the sigil stands: on the middle of the back over the upper board, whose top lies at row 6
local SIGIL_X, SIGIL_Y = 7, 1

local function load(name)
  local sprite = app.open(dir .. "/" .. name .. ".png")
  local img = Image(sprite.width, sprite.height, ColorMode.RGB)
  img:drawSprite(sprite, 1)
  sprite:close()
  return img
end

local function save(img, name)
  img:saveAs(dir .. "/" .. name .. ".png")
end

local stone = load("voidstone_polished")

-- The back: the stone taken well down, darkest right under each board and along its foot
local back = stone:clone()
for px in back:pixels() do
  local v = px()
  px(pc.rgba(math.floor(pc.rgbaR(v) * 0.68), math.floor(pc.rgbaG(v) * 0.62), math.floor(pc.rgbaB(v) * 0.70), 255))
end
for x = 0, 15 do
  back:drawPixel(x, 8, DEEP)
  back:drawPixel(x, 9, SHADOW)
end
save(back, "hoard_shelf_back")

local function sigil(img, color)
  for _, p in ipairs(SIGIL) do
    img:drawPixel(SIGIL_X + p[1], SIGIL_Y + p[2], color)
  end
end
local copper, green = back:clone(), back:clone()
sigil(copper, COPPER)
sigil(green, MATE)
save(copper, "hoard_shelf_back_covenant")
save(green, "hoard_shelf_back_covenant_lit")
local glow = Image(16, 16, ColorMode.RGB)
glow:clear(pc.rgba(0, 0, 0, 0))
sigil(glow, MATE)
save(glow, "hoard_shelf_back_covenant_glow")

-- The edges are read off the block's front: the upper board at row 7, the lower one at row 15, the posts at columns 0 and 15
local function edge(name, glint, bright)
  local img = stone:clone()
  for x = 2, 13 do
    img:drawPixel(x, 7, (x == 2 or x == 13) and COPPER_DARK or COPPER)
  end
  img:drawPixel(7, 7, bright)
  img:drawPixel(8, 7, glint)
  save(img, name)
end
edge("hoard_shelf_edge", TEAL, TEAL_BRIGHT)
edge("hoard_shelf_edge_dim", TEAL_DIM, TEAL_DIM)
