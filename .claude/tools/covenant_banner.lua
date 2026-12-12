-- Draws the Covenant Banner: the army's planted banner (entity/shores/standard.png's banner boxes, painted by taken_texture.lua) re-made by a player,
-- its pole in voidstone capped in ravenous gold and its rune two linked rings in violet, with the rune's glow; and its item icon.
-- Run with Aseprite after taken_texture.lua: --script-param "out=src/main/resources/assets/voidheart/textures" --script this file.
-- Writes entity/shores/covenant_banner.png, entity/shores/covenant_banner_glow.png and item/covenant_banner.png.
local out = app.params["out"]
local pc = app.pixelColor
local W, H = 128, 64

local function hex(s) return { tonumber(s:sub(1, 2), 16), tonumber(s:sub(3, 4), 16), tonumber(s:sub(5, 6), 16) } end
local function clamp(v) return math.max(0, math.min(255, math.floor(v + 0.5))) end
local function shade(c, d) return { clamp(c[1] + d), clamp(c[2] + d), clamp(c[3] + d) } end
local function rgba(c, a) return pc.rgba(c[1], c[2], c[3], a or 255) end
local function lightOf(v) return (pc.rgbaR(v) + pc.rgbaG(v) + pc.rgbaB(v)) / 3 end

local CLOTH = hex("B4AE9E")
local CLOTH_DARK = hex("8A8476")
local CLOTH_LIGHT = hex("C8C2B2")
local ARMY_RUNE = hex("3E9C7A")
local VOIDSTONE = { hex("1E1A20"), hex("261B29"), hex("2D262F"), hex("37303A"), hex("3E3C45") }
local GOLD = hex("C9A040")
local GOLD_DARK = hex("8E6E2A")
local RUNE = hex("5B22A8")
local RUNE_LIGHT = hex("CBB8F2")

-- The rune on the 9-wide cloth, by row from its top: two rings linked at their middle over a stave, its foot splayed where it stands
local BANNER_RUNE = {
  [3] = "..##.##..", [4] = ".#..#..#.", [5] = "..##.##..", [6] = "....#....", [7] = "...###...",
  [8] = "....#....", [9] = "....#....", [10] = "....#....", [11] = "....#....", [12] = "...#.#...", [13] = "..#...#..",
}

local sprite = app.open(out .. "/entity/shores/standard.png")
local src = Image(sprite.width, sprite.height, ColorMode.RGB)
src:drawSprite(sprite, 1)
sprite:close()

local img = Image(W, H, ColorMode.RGB)
local glow = Image(W, H, ColorMode.RGB)
for y = 0, H - 1 do
  for x = 0, W - 1 do
    img:drawPixel(x, y, pc.rgba(0, 0, 0, 0))
    glow:drawPixel(x, y, pc.rgba(0, 0, 0, 0))
  end
end

-- Wood ranked onto voidstone by its light, the pale caps onto gold
local function copy(x0, y0, w, h, recolour)
  for y = y0, y0 + h - 1 do
    for x = x0, x0 + w - 1 do
      local v = src:getPixel(x, y)
      if pc.rgbaA(v) > 0 then img:drawPixel(x, y, recolour(v)) end
    end
  end
end
local function metalOrWood(v)
  local l = lightOf(v)
  if l > 140 then return rgba(GOLD) end
  if l > 110 then return rgba(GOLD_DARK) end
  return rgba(VOIDSTONE[math.max(1, math.min(#VOIDSTONE, math.floor((l - 30) / 10) + 2))])
end
copy(64, 0, 4, 42, metalOrWood)
copy(70, 0, 24, 3, metalOrWood)
copy(70, 4, 4, 4, metalOrWood)

-- The cloth as it was, the army's rune taken out of it and the player's cut in
local function same(v, c) return pc.rgbaR(v) == c[1] and pc.rgbaG(v) == c[2] and pc.rgbaB(v) == c[3] end
for side = 0, 1 do
  local x0 = 96 + side * 9
  local base = side == 0 and CLOTH or shade(CLOTH, -6)
  copy(x0, 0, 9, 18, function(v) return same(v, ARMY_RUNE) and rgba(base) or v end)
  for row, line in pairs(BANNER_RUNE) do
    for k = 1, 9 do
      if line:sub(k, k) == "#" then
        img:drawPixel(x0 + k - 1, row, rgba(RUNE))
        glow:drawPixel(x0 + k - 1, row, rgba(RUNE_LIGHT, 230))
      end
    end
  end
end

app.fs.makeAllDirectories(out .. "/entity/shores")
img:saveAs(out .. "/entity/shores/covenant_banner.png")
glow:saveAs(out .. "/entity/shores/covenant_banner_glow.png")

-- The icon: the banner hung from its crossbar, gold-capped, the cloth's foot cut into a swallowtail, the pole showing under it
local icon = Image(16, 16, ColorMode.RGB)
for y = 0, 15 do for x = 0, 15 do icon:drawPixel(x, y, pc.rgba(0, 0, 0, 0)) end end
local function put(x, y, c) icon:drawPixel(x, y, rgba(c)) end
put(7, 0, GOLD) put(8, 0, GOLD_DARK)
for x = 2, 13 do put(x, 1, VOIDSTONE[3]) end
put(2, 1, GOLD) put(13, 1, GOLD_DARK)
for y = 2, 12 do
  for x = 4, 11 do
    local c = CLOTH
    if x == 4 then c = CLOTH_LIGHT elseif x == 11 then c = CLOTH_DARK end
    if y == 2 then c = CLOTH_DARK end
    put(x, y, c)
  end
end
for _, cut in ipairs({ { 11, 7, 8 }, { 12, 6, 9 } }) do
  for x = cut[2], cut[3] do icon:drawPixel(x, cut[1], pc.rgba(0, 0, 0, 0)) end
  put(cut[2] - 1, cut[1], CLOTH_DARK) put(cut[3] + 1, cut[1], CLOTH_DARK)
end
for x = 4, 5 do put(x, 12, CLOTH_DARK) end
for x = 10, 11 do put(x, 12, CLOTH_DARK) end
local ICON_RUNE = { [3] = ".#.#.", [4] = "#.#.#", [5] = ".#.#.", [6] = "..#..", [7] = ".###.", [8] = "..#..", [9] = "..#..", [10] = ".#.#." }
for row, line in pairs(ICON_RUNE) do
  for k = 1, 5 do
    if line:sub(k, k) == "#" then put(4 + k, row, RUNE) end
  end
end
put(7, 13, VOIDSTONE[2]) put(8, 13, VOIDSTONE[4])
put(7, 14, VOIDSTONE[2]) put(8, 14, VOIDSTONE[4])
put(7, 15, GOLD_DARK) put(8, 15, GOLD_DARK)
icon:saveAs(out .. "/item/covenant_banner.png")
