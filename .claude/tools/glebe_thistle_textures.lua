-- Draws an Armed glebe's thistles: the sheets its heads' models take their sprites from, pale for their feed and yield to tint, and the sheet its strikes
-- are drawn with. Every sprite is at the place `GlebeFoliage` and `GlebeStrikeRender` read it from.
--   Aseprite.exe -b --script-param "out=src/main/resources/assets/voidheart/textures" --script .claude/tools/glebe_thistle_textures.lua
local pc = app.pixelColor
local out = app.params["out"]

local function hex(s) return pc.rgba(tonumber(s:sub(2, 3), 16), tonumber(s:sub(4, 5), 16), tonumber(s:sub(6, 7), 16), 255) end

local C = {
  -- Greys, tinted in the game: the leaf's five, and three brighter ones for tufts and spines
  ["1"] = hex("#464646"), ["2"] = hex("#626262"), ["3"] = hex("#808080"), ["4"] = hex("#A2A2A2"), ["5"] = hex("#C6C6C6"),
  ["6"] = hex("#D8D8D8"), ["7"] = hex("#EEEEEE"), ["8"] = hex("#FFFFFF"),
  -- Bone, never tinted, from a thorn's shaded foot to its tip
  a = hex("#7E705C"), b = hex("#A89A80"), c = hex("#CFC4A8"), d = hex("#EFE8D2"),
}

local function sprite(img, x0, y0, rows)
  for y, row in ipairs(rows) do
    for x = 1, #row do
      local c = C[row:sub(x, x)]
      if c then img:drawPixel(x0 + x - 1, y0 + y - 1, c) end
    end
  end
end

-- A spined leaf, tip up, notched between its spines
local SPINED = {
  "...8...",
  "...5...",
  "8.454.8",
  ".44544.",
  "..354..",
  "8.454.8",
  ".44544.",
  "..354..",
  "8.454.8",
  ".34543.",
  "..353..",
  "...3...",
}
-- A trap's lobe, broader, so a row of them shuts as one leaf, and its few spines alone, for the strike to colour by its temper
local LOBE = {
  "....5....",
  "...454...",
  "..44544..",
  ".3445443.",
  "..44544..",
  ".4445444.",
  "344454443",
  ".3445443.",
  ".4445444.",
  "344354433",
  ".3345433.",
  "..33533..",
}
local SPINES = {
  "....8....",
  "....7....",
  ".........",
  "8.......8",
  ".........",
  ".........",
  "8.......8",
  ".........",
  ".........",
  ".........",
  ".........",
  ".........",
}
-- A soft petal in the leaf's place, for a strike that mends
local PETAL = {
  "..8.8..",
  ".87778.",
  ".77677.",
  "8776778",
  "7756577",
  "7657567",
  "6657566",
  ".65456.",
  ".55455.",
  "..545..",
  "..434..",
  "...3...",
}

-- A head's leaf, its scaly cup, its cup's top and its tuft
local thistle = Image(16, 16, ColorMode.RGB)
sprite(thistle, 0, 0, SPINED)
local CUP = { "454545", "343434", "454545", "232323", "343434", "121212" }
local TUFT = { "..8...7..", "8..7.8..8", "7.878787.", ".6787776.", "..56565.." }
sprite(thistle, 7, 0, CUP)
sprite(thistle, 7, 6, TUFT)
sprite(thistle, 0, 12, { "6786", "7678", "8767", "6876" })
sprite(thistle, 4, 12, { "5454", "4343", "5454", "3434" })
thistle:saveAs(out .. "/block/glebe_thistle.png")

-- Two rings of thorns, seen square on, for the planes crossed through a burr: a small one's and a large one's
local small = Image(16, 16, ColorMode.RGB)
sprite(small, 0, 0, {
  "....d.....",
  ".d..c..d..",
  "..c.b.c...",
  "...baab..d",
  "..bbaabbc.",
  "dcbaaabb..",
  "...baabbc.",
  "..c.ab..d.",
  ".d..bc....",
  ".....d....",
})
small:saveAs(out .. "/block/glebe_burr_small.png")
local LARGE = {
  "......d.......",
  "..d...c...d...",
  "...c..b..c....",
  "....b.b.b...d.",
  ".d...aaaab.c..",
  "..c.aaaaaab...",
  "...baaaaaa....",
  "....aaaaaabbcd",
  "dcbbaaaaaa....",
  "....aaaaaab...",
  "...b.aaaa..c..",
  "..c..b.b.b..d.",
  ".d...c..b.c...",
  ".....d...d....",
}
local large = Image(16, 16, ColorMode.RGB)
sprite(large, 0, 0, LARGE)
large:saveAs(out .. "/block/glebe_burr_large.png")

-- A great plant's cup, wider at its middle than its ends, the tuft flaring over it, its broad leaf and the top of its tuft
local GREAT_CUP = {
  "4554455445", "3443344334", "2332233223", "5445544554", "4334433443", "3223322332", "4554455445", "3443344334", "2332233223", "1221122112",
}
local GREAT_TUFT = {
  "..8...8..7...8..",
  "8..7.8.78..8..7.",
  "7.8.78.87.87.8.8",
  ".78787878787878.",
  "..677676776776..",
  "...5656656565...",
}
local GREAT_TUFT_TOP = { "678676", "767867", "876786", "678678", "786767", "767876" }
local GREAT_LEAF = {
  "....8....",
  "....5....",
  "...454...",
  "8..454..8",
  ".4445444.",
  "..44544..",
  "...454...",
  "8..454..8",
  ".4445444.",
  "344454443",
  "..44544..",
  "8..454..8",
  ".4445444.",
  ".3445443.",
  "...353...",
  "...333...",
}
local cup = Image(16, 16, ColorMode.RGB)
sprite(cup, 0, 0, GREAT_CUP)
sprite(cup, 0, 10, GREAT_TUFT)
cup:saveAs(out .. "/block/glebe_thistle_cup.png")
local broad = Image(16, 16, ColorMode.RGB)
sprite(broad, 0, 0, GREAT_LEAF)
sprite(broad, 9, 0, GREAT_TUFT_TOP)
broad:saveAs(out .. "/block/glebe_thistle_leaf.png")

-- A quarter of a great burr's ring of thorns, its middle at the bottom right corner, for four to be laid about it mirrored: long thorns between short,
-- two pixels wide at the foot
local function quarter(img, x0, y0)
  for _, thorn in ipairs({ { 2, 12 }, { 21, 9.5 }, { 43, 12.5 }, { 66, 10 }, { 88, 11.5 } }) do
    local angle = math.rad(thorn[1])
    for step = 0, 40 do
      local r = 3 + (thorn[2] - 3) * step / 40
      local along = step / 40
      local c = along > 0.85 and "d" or along > 0.6 and "c" or along > 0.35 and "b" or "a"
      local x, y = 11.5 - math.cos(angle) * r, 11.5 - math.sin(angle) * r
      local wide = along < 0.45 and 1 or 0
      for w = 0, wide do
        local px, py = math.floor(x + math.sin(angle) * w + 0.5), math.floor(y - math.cos(angle) * w + 0.5)
        if px >= 0 and py >= 0 and px < 12 and py < 12 then img:drawPixel(x0 + px, y0 + py, C[c]) end
      end
    end
  end
end
local great = Image(16, 16, ColorMode.RGB)
quarter(great, 0, 0)
great:saveAs(out .. "/block/glebe_burr_great.png")

-- A creeper's runner, two pixels thick, the barbs standing off each side of it, and a root's spikes: a foot, a tip and a great plant's thicker foot
local RUNNER = { "54", "43", "43", "54", "43", "32", "43", "54", "43", "43", "32", "54", "43", "43", "54", "43" }
-- Each thorn hooks up from a foot two pixels long, so it stays joined to its runner from any side
local BARBS = { "dc....", ".c....", ".b....", "......", "....cd", "....c.", "....b.", "......", "dc....", ".c....", ".b....", "......", "....cd", "....c.",
  "....b.", "......" }
local briar = Image(16, 16, ColorMode.RGB)
sprite(briar, 0, 0, RUNNER)
sprite(briar, 2, 0, BARBS)
sprite(briar, 8, 0, { "cb", "cb", "ba", "ba" })
sprite(briar, 10, 0, { "d", "d", "c", "c", "b" })
sprite(briar, 11, 0, { "dcb", "ccb", "cbb", "cba", "bba", "bba", "baa" })
briar:saveAs(out .. "/block/glebe_briar.png")

-- What a broken thicket's crumbs are of, in its leaves' plain colour
local crumbs = Image(16, 16, ColorMode.RGB)
local shades = { hex("#4C3A54"), hex("#5E4A66"), hex("#735C7A"), hex("#8A7292") }
local seed = 7
for y = 0, 15 do
  for x = 0, 15 do
    seed = (seed * 1103515245 + 12345) % 2147483648
    crumbs:drawPixel(x, y, shades[math.floor(seed / 65536) % 4 + 1])
  end
end
crumbs:saveAs(out .. "/block/glebe_thicket.png")

-- What a strike is drawn with
local strike = Image(64, 64, ColorMode.RGB)
sprite(strike, 0, 0, LOBE)
sprite(strike, 9, 0, SPINES)
sprite(strike, 0, 17, PETAL)
-- A leaf's midrib, two pixels wide, repeating every four
for y = 0, 15 do
  sprite(strike, 21, y, { y % 4 == 0 and "54" or "43" })
end
-- A thorn's shaft, foot down, and its tip a pixel wide
sprite(strike, 23, 0, { "cd", "bc", "cd", "bc", "bc", "ab", "bc", "ab" })
sprite(strike, 25, 0, { "d", "d", "c", "c", "b", "b" })
-- Down adrift on the air, two flecks of it, and two petals
sprite(strike, 0, 12, { "8.7.8", ".878.", "78687", ".5.5.", "..4.." })
sprite(strike, 5, 12, { "7.8", ".8.", "6.7" })
sprite(strike, 8, 12, { "78.", "887", ".76" })
sprite(strike, 11, 12, { ".7", "87" })
-- A runner and its barbs, pale for the temper to tint, and a small leaf along a briar
sprite(strike, 32, 0, RUNNER)
local pale = {}
for i, row in ipairs(BARBS) do pale[i] = row:gsub("d", "8"):gsub("c", "7"):gsub("b", "6") end
sprite(strike, 34, 0, pale)
sprite(strike, 40, 0, { "..5..", ".454.", "44544", ".353.", "..3.." })
-- A thin cane's barbs, a pixel each side of it
sprite(strike, 0, 48, { "8..", "6..", "...", "...", "...", "..8", "..6", "...", "8..", "6..", "...", "...", "..8", "..6", "...", "..." })
-- A burr let go: its ring of thorns, its cup, its tuft and the tuft's top, then a great plant's
sprite(strike, 48, 0, LARGE)
sprite(strike, 32, 16, CUP)
sprite(strike, 38, 16, TUFT)
sprite(strike, 38, 21, { "6786", "7678", "8767", "6876" })
sprite(strike, 0, 32, GREAT_CUP)
sprite(strike, 0, 42, GREAT_TUFT)
sprite(strike, 42, 21, GREAT_TUFT_TOP)
quarter(strike, 16, 30)
-- A great plant's thorn: its shaft and its tip
local shaft = {}
for i = 1, 16 do shaft[i] = ({ "bccb", "bcdc", "accb", "abcb" })[(i - 1) % 4 + 1] end
sprite(strike, 28, 30, shaft)
sprite(strike, 32, 30, { "dd", "dd", "dc", "cc", "cc", "cb", "cb", "bb" })
strike:saveAs(out .. "/entity/glebe_strike.png")
