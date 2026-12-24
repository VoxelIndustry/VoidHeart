-- Draws the marks a strain's temper shows on its stems, one sheet for all of them, each at the place GlebeFoliage reads it from: a Thorned one's pale
-- spike, a Snaring one's tendril, a Soporific one's bell, a Nourishing one's blossom and a Hungry one's trap, all in their own colours, and the knob an
-- addon's temper shows, left pale for its tint. A mark's top row is its far end from the plant.
-- Params: out, the folder of textures to write into (its `block` is used).
local pc = app.pixelColor
local out = app.params["out"]

local function hex(s) return pc.rgba(tonumber(s:sub(2, 3), 16), tonumber(s:sub(4, 5), 16), tonumber(s:sub(6, 7), 16), 255) end

local INK = {
  -- Bone, tip to foot
  w = hex("#FBF6EA"), b = hex("#E6DCC8"), n = hex("#BFAE90"), f = hex("#8D7A58"), e = hex("#6F7F42"),
  -- The green stem a mark stands on
  g = hex("#5D8C4C"), h = hex("#46703C"),
  -- Ochre
  O = hex("#F2C76E"), o = hex("#D49A3E"), d = hex("#91602A"),
  -- Blue, and the dark in a bell's mouth
  L = hex("#DCE4FF"), B = hex("#A3B3F4"), c = hex("#7583D8"), m = hex("#39407E"), y = hex("#F6E08A"),
  -- Pink, and the gold at a blossom's heart
  P = hex("#FFD3DE"), p = hex("#F59DB6"), q = hex("#C9647F"), G = hex("#F2CB55"), a = hex("#C78F2C"),
  -- Red, and the green of a trap's back
  R = hex("#EE5F70"), r = hex("#C23A50"), k = hex("#83203A"), V = hex("#7FA452"), v = hex("#547A3C"),
  -- Pale, for a tint
  W = hex("#FFFFFF"), l = hex("#D8D8D8"), s = hex("#A8A8A8"),
}

local img = Image(16, 16, ColorMode.RGB)
local function at(x0, y0, rows)
  for j, row in ipairs(rows) do
    for i = 1, #row do
      local ink = INK[row:sub(i, i)]
      if ink then img:drawPixel(x0 + i - 1, y0 + j - 1, ink) end
    end
  end
end

at(0, 0, { "w", "b", "n", "n", "f", "f", "e", "e" })
-- The foot it steps down to
at(4, 12, { "nf", "ev" })
at(1, 0, { "g", "g", "h", "g", "g", "h", "g", "h" })
at(2, 0, {
  ".OOo..",
  "O...o.",
  "O.Oo.o",
  "o.d..o",
  "o..do.",
  ".o....",
  "..o...",
  "..od..",
})
-- Its bottom row is the shoulder, by the stem
at(8, 0, { "LBL", "BcB", "ccc" })
at(11, 0, { ".LLL." })
at(11, 1, { ".LBL.", "LmmmL", "BmymB", "LmmmL", ".LBL." })
at(0, 8, { ".P.", "PPp", "pPp", ".q." })
at(3, 8, { "GG", "Ga" })
at(5, 8, { "Wll", "WWl", "lls" })
at(8, 6, { "w.w.w.w", "RRRRRRR", "RrRrRrR", ".rRrRr.", "..kkk.." })
at(8, 11, { "b.b.b.b", "RVRVRVR", "VVvVvVV", ".VvVvV.", "..vvv.." })
at(0, 12, { ".Oo.", "O..o", "o.d.", ".o.." })

img:saveAs(out .. "/block/glebe_marks.png")
