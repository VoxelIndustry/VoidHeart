-- Draws the Glebe Pot: the sheet its model reads and its icons, empty and planted. It is turned from the Grafting Bench's dark voidstone, its rim bronze.
--   Aseprite.exe -b --script-param "out=src/main/resources/assets/voidheart/textures" --script .claude/tools/glebe_pot_textures.lua
local pc = app.pixelColor
local out = app.params["out"]
local function hex(s) return pc.rgba(tonumber(s:sub(2, 3), 16), tonumber(s:sub(4, 5), 16), tonumber(s:sub(6, 7), 16), 255) end
local STONE = { hex("#261B29"), hex("#312C38"), hex("#37303A"), hex("#3B353E"), hex("#3E3C45"), hex("#45464B") }
local BRONZE = { hex("#4A3220"), hex("#6A4A2E"), hex("#8A6238"), hex("#B48A58") }
local SOIL = { hex("#2A1F17"), hex("#3D2D20"), hex("#55402C") }

local function hash(x, y, k)
  local n = math.sin(x * 127.1 + y * 311.7 + k * 74.7) * 43758.5453
  return n - math.floor(n)
end
-- Stone speckled in small clumps, as polished voidstone is
local function stone(x, y, k, shade)
  local n = hash(math.floor(x / 2), y, k) * 0.6 + hash(x, y, k + 3) * 0.4
  return STONE[math.max(1, math.min(6, 2 + math.floor(n * 4) + shade))]
end

local sheet = Image(32, 32, ColorMode.RGB)
-- Its side, 10 by 7: lit under the rim's edge least, worn paler at the shoulder and dark at its foot
for y = 0, 6 do for x = 0, 9 do
  local shade = 0
  if y == 0 or y == 6 or x == 0 or x == 9 then shade = -1 end
  if y == 1 and x > 0 and x < 9 then shade = 1 end
  sheet:drawPixel(x, y, stone(x, y, 1, shade))
end end
-- The rim's side, 12 by 2, a glint at its middle as the bench's has
for x = 0, 11 do
  sheet:drawPixel(x, 8, (x == 5 or x == 6) and BRONZE[4] or BRONZE[3])
  sheet:drawPixel(x, 9, x % 5 == 2 and BRONZE[1] or BRONZE[2])
end
-- Its inside, in its own shadow
for x = 0, 9 do sheet:drawPixel(12 + x, 8, BRONZE[2]); sheet:drawPixel(12 + x, 9, BRONZE[1]) end
-- Its top, 12 by 12, only the ring read
for y = 0, 11 do for x = 0, 11 do sheet:drawPixel(x, 12 + y, hash(x, y, 5) > 0.8 and BRONZE[2] or BRONZE[3]) end end
-- Its underside, 12 by 12
for y = 0, 11 do for x = 0, 11 do sheet:drawPixel(12 + x, 12 + y, stone(x, y, 9, -1)) end end
sheet:saveAs(out .. "/block/glebe_pot.png")

local function pot(img)
  for y = 9, 14 do
    local inset = y >= 13 and 1 or 0
    for x = 4 + inset, 11 - inset do
      local shade = (x == 11 - inset or y == 14) and -1 or (x == 5 and 1 or 0)
      img:drawPixel(x, y, stone(x, y, 1, shade))
    end
  end
  for x = 3, 12 do
    img:drawPixel(x, 7, x == 5 and BRONZE[4] or BRONZE[3])
    img:drawPixel(x, 8, x > 10 and BRONZE[1] or BRONZE[2])
  end
  for x = 4, 11 do img:drawPixel(x, 6, SOIL[1 + math.floor(hash(x, 6, 2) * 3)]) end
end

local empty = Image(16, 16, ColorMode.RGB)
pot(empty)
empty:saveAs(out .. "/item/glebe_pot.png")

-- A small thistle: two spined leaves, a cane, its cup and its red tuft
local LEAF = { P = hex("#5A3663"), L = hex("#7A4E82"), H = hex("#9C6EA2"), R = hex("#8E2E40"), T = hex("#C8485A"), W = hex("#E88A92") }
local rows = {
  "......W.T.W.....",
  ".....T.TTT.T....",
  "......TTRTT.....",
  "...H..PLHLP..H..",
  "...LH..PLP..HL..",
  "....LL..P..LL...",
}
local planted = Image(16, 16, ColorMode.RGB)
pot(planted)
for y, row in ipairs(rows) do for x = 1, #row do
  local c = LEAF[row:sub(x, x)]
  if c then planted:drawPixel(x - 1, y - 1, c) end
end end
for x = 6, 10 do if x ~= 8 then planted:drawPixel(x, 6, LEAF.P) end end
planted:drawPixel(8, 6, LEAF.L)
planted:saveAs(out .. "/item/glebe_pot_planted.png")
