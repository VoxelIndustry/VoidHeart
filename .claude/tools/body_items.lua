-- The items a body is extended with, 16x16, one letter a pixel. Far Hand: a pale hand held up, its wrist gone into the
-- dark. Shed Skin: an empty skin hung up by nothing, split down its middle. The Bearing: black splinters
-- standing in a ring with a stretch missing, one lit from within. Unfinished Flesh: a raw lump with two horns coming and
-- an eye already open.
-- Run: Aseprite.exe -b --script-param "dir=src/main/resources/assets/voidheart/textures/item" --script .claude/tools/body_items.lua
local pc = app.pixelColor
local function hex(h)
  return pc.rgba(tonumber(h:sub(2, 3), 16), tonumber(h:sub(4, 5), 16), tonumber(h:sub(6, 7), 16), 255)
end

local COLOURS = {
  K = hex("#2A1620"),
  d = hex("#7A4B50"),
  f = hex("#A8716C"),
  F = hex("#C99587"),
  L = hex("#E4BBA6"),
  N = hex("#F2DCCB"),
  O = hex("#07050C"),
  o = hex("#191128"),
  V = hex("#5B22A8"),
  W = hex("#8A3DF0"),
  R = hex("#7E2430"),
  b = hex("#0E0B14"),
  s = hex("#231D30"),
  S = hex("#3F3652"),
  h = hex("#6A5E86"),
  g = hex("#C67F26"),
  G = hex("#F6C453"),
  Y = hex("#FFF0B4"),
  q = hex("#5C1A24"),
  r = hex("#8A3038"),
  p = hex("#B45C50"),
  H = hex("#D2C0A0"),
  j = hex("#86725E"),
  e = hex("#E6DAC4"),
  x = hex("#D8401E"),
  Z = hex("#16060A"),
}

local ITEMS = {
  far_hand = {
    "......KK........",
    ".....KNLK.KK....",
    "..KK.KLFKKNLK...",
    ".KNLKKLFKKLFK...",
    ".KLFKKFfKKFfKKK.",
    "..KLFKFfKFfKKNLK",
    "..KFfKFfKFfKKLFK",
    "...KFfFFFFfKKFfK",
    "...KFLLFFFFKFfK.",
    "...KFLFFFfFFfK..",
    "...KfFFFffFfK...",
    "....KfFffddK....",
    "....WKddddKV....",
    "...V.OoOOoO.W...",
    "....OO.oO.OO....",
    "......O..O......",
  },
  shed_skin = {
    ".....KKKKKK.....",
    "....KFLLLNFK....",
    "....KLLLLNLK....",
    "....KOOLLOOK....",
    "....KfLLLLfK....",
    ".....KfOOfK.....",
    "...KKKFORFKKK...",
    "..KFLLFOOFLLFK..",
    "..KLFKFROFKFLK..",
    "..KLK.KORK.KfK..",
    "..KfK.KFRFKKfK..",
    "..KdK.KFfFK.KdK.",
    "...K..KfKfK..K..",
    ".....KFfKFfK....",
    ".....KfdKKdfK...",
    "......KK...KK...",
  },
  bearing = {
    ".......bb.......",
    "..b....gY.......",
    "..bSb..GYb...b..",
    "...sSb.gGb..bS..",
    "...bsSbGgb.bhs..",
    "b....bs.gbbSsb..",
    "bSSb.......sb...",
    ".bshSb..........",
    "...bbb..........",
    "..........bbb...",
    ".bSSsb....bsSSb.",
    "bhsbb......bbsSb",
    ".bb..bs........b",
    "....bSb..bb.....",
    "...bhsb..bSs....",
    "...bb.....bb....",
  },
  unfinished_flesh = {
    "................",
    "...KK...........",
    "...KHK....KK....",
    "...KHHK..KHK....",
    "....KHjK.KHK....",
    "...KKjjKKjjKK...",
    "..KrrqjrrqjrrK..",
    ".KrprrrrrrrrrqK.",
    ".KrrKKKKrrprrqK.",
    "KrrKeexxKrrrrrqK",
    "KrpKeexZKrrqqrqK",
    "KrrrKKKKrrqKKqqK",
    ".KrrrprrrrqKrqK.",
    ".KqrrrrqqrrrqqK.",
    "..KKqqqqqqqqKK..",
    "....KKKKKKKK....",
  },
}

for name, rows in pairs(ITEMS) do
  local img = Image(16, 16, ColorMode.RGB)
  img:clear(pc.rgba(0, 0, 0, 0))
  for y, row in ipairs(rows) do
    for x = 1, 16 do
      local c = COLOURS[row:sub(x, x)]
      if c then img:drawPixel(x - 1, y - 1, c) end
    end
  end
  img:saveAs(app.params["dir"] .. "/" .. name .. ".png")
end
