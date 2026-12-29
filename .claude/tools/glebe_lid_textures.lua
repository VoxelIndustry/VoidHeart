-- Draws the eyes a Teeming strain's harvest opens: the marks of a lid, grey for the colour of what it lies on, and the eye under it at every place it looks,
-- on a sheet `LidRender` draws from; and for `GlebeLids` a block sprite of the shut lids and the husk an eye sits in where its strain bears nothing to hold it.
--   Aseprite.exe -b --script-param "out=src/main/resources/assets/voidheart/textures" --script .claude/tools/glebe_lid_textures.lua
local pc = app.pixelColor
local out = app.params["out"]
local function hex(s) return pc.rgba(tonumber(s:sub(1, 2), 16), tonumber(s:sub(3, 4), 16), tonumber(s:sub(5, 6), 16), 255) end

-- m the crease of a lid, l its lashes; then as the Changelings' bud: the dark under a lid, its lining, an iris lit from over it and its slit
local INK = {
  m = hex("A89C9C"), l = hex("4E4646"),
  s = hex("1E0A10"), S = hex("3A1420"), O = hex("E6C878"), G = hex("C2922F"), R = hex("8A6026"), K = hex("140D0A"),
  a = hex("2F4A24"), b = hex("3F6530"), c = hex("55803A"), d = hex("6F9A46"), e = hex("8DB45A"), x = hex("7A2B35"), y = hex("571D2A"),
}
local function draw(image, x0, y0, rows)
  for y, row in ipairs(rows) do
    for x = 1, #row do
      local ink = INK[row:sub(x, x)]
      if ink then image:drawPixel(x0 + x - 1, y0 + y - 1, ink) end
    end
  end
end

local LIDS = { [4] = { { "mmmm", "....", "llll", ".mm." }, { "mmmm", "llll" }, { "llll" }, { "llll" } }, [3] = { { "mmm", "lll" }, { "lll" }, { "lll" } } }
-- The eye's opening, by how many rows of it show
local OPENINGS = { [4] = { { "....", "....", "ssss" }, { "....", "ssss", "SSSS" }, { "....", "ssss", "SSSS", ".SS." } }, [3] = { { "...", "sss" }, { "...", "sss", "SSS" } } }
local IRIS = { "OKG", "GKR" }

local sheet = Image(32, 16, ColorMode.RGB)
for i, rows in ipairs(LIDS[4]) do draw(sheet, (i - 1) * 4, 0, rows) end
for i, rows in ipairs(LIDS[3]) do draw(sheet, (i - 1) * 4, 4, rows) end

-- An opening with the iris over it, cut to what is open
local function eye(size, place, opening, across, down)
  local x0, y0 = place * 4, size == 4 and 8 or 12
  draw(sheet, x0, y0, opening)
  for j, row in ipairs(IRIS) do
    local under = opening[down + j]
    for i = 1, 3 do
      local x = across + i
      if under and x >= 1 and x <= size and under:sub(x, x) ~= "." then
        sheet:drawPixel(x0 + x - 1, y0 + down + j - 1, INK[row:sub(i, i)])
      end
    end
  end
end
local wide = OPENINGS[4]
eye(4, 0, wide[1], 0, 2); eye(4, 1, wide[1], 1, 2)
eye(4, 2, wide[2], 0, 1); eye(4, 3, wide[2], 1, 1)
eye(4, 4, wide[3], 0, 1); eye(4, 5, wide[3], 1, 1); eye(4, 6, wide[3], 0, 2); eye(4, 7, wide[3], 1, 2)
for i = 0, 2 do
  eye(3, i, OPENINGS[3][1], i - 1, 1)
  eye(3, 3 + i, OPENINGS[3][2], i - 1, 1)
end
sheet:saveAs(out .. "/entity/glebe_lids.png")

local block = Image(16, 16, ColorMode.RGB)
draw(block, 0, 0, LIDS[4][1])
draw(block, 4, 0, LIDS[3][1])
-- The husk's sides, ribbed, and its crown, where its sepals part on their lining
draw(block, 8, 0, { "cdec", "bdcb", "bccb", "abba" })
draw(block, 12, 0, { "bdcb", "dcxc", "cxcd", "bcdb" })
block:saveAs(out .. "/block/glebe_lids.png")
