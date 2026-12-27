-- Sigils of the star page's constellations: draws them into the research atlas at v=132 (u=90, 100, 110, 120), then lays the
-- research font's second sigil sheet, sigils_more.png, from the atlas sigils u=60..120 (glyphs E111-E117, see ResearchText).
-- Run: Aseprite.exe -b --script-param "dir=src/main/resources/assets/voidheart/textures" --script .claude/tools/star_sigils.lua
local pc = app.pixelColor
local BODY = pc.rgba(255, 255, 255, 255)
local OUTLINE = pc.rgba(8, 5, 12, 255)
local CLEAR = pc.rgba(0, 0, 0, 0)

-- 7x7 strokes, set one pixel in from the 9x9 cell so the outline fits round them
local SIGILS = {
  [90] = { -- Wayfaring: a map folded to the way ahead
    "#####..",
    "#...##.",
    "#...#.#",
    "#...###",
    "#.....#",
    "#.....#",
    "#######",
  },
  [100] = { -- The Host: a horned mask over ranked teeth
    "#.....#",
    "##...##",
    ".#####.",
    ".#.#.#.",
    ".#####.",
    ".#.#.#.",
    "..###..",
  },
  [110] = { -- Ascension: rising from a floor
    "...#...",
    "..###..",
    ".#.#.#.",
    "...#...",
    "...#...",
    ".......",
    "#######",
  },
  [120] = { -- Astra Husbandry: a star held over a cradle
    "...#...",
    "..###..",
    "...#...",
    "#.....#",
    "#.....#",
    ".##.##.",
    "...#...",
  },
}

local dir = app.params["dir"]
local atlasPath = dir .. "/gui/research.png"
local atlas = Image{ fromFile = atlasPath }
local V = 132

for u, rows in pairs(SIGILS) do
  local function body(x, y)
    if x < 1 or y < 1 or x > 7 or y > 7 then return false end
    return rows[y]:sub(x, x) == "#"
  end
  for y = 0, 8 do
    for x = 0, 8 do
      local c = CLEAR
      if body(x, y) then
        c = BODY
      else
        for dy = -1, 1 do
          for dx = -1, 1 do
            if body(x + dx, y + dy) then c = OUTLINE end
          end
        end
      end
      atlas:drawPixel(u + x, V + y, c)
    end
  end
end
atlas:saveAs(atlasPath)

local sheet = Image(63, 9, ColorMode.RGB)
sheet:clear(CLEAR)
for i = 0, 6 do
  local u = 60 + i * 10
  for y = 0, 8 do
    for x = 0, 8 do
      sheet:drawPixel(i * 9 + x, y, atlas:getPixel(u + x, V + y))
    end
  end
end
sheet:saveAs(dir .. "/font/sigils_more.png")
