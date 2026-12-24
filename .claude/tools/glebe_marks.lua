-- Draws the marks a strain's temper shows on its stems, one sheet for all of them, each at the place GlebeFoliage reads it from: a Thorned one's pale
-- spike, a Snaring one's tendril, a Soporific one's bell, a Nourishing one's blossom and a Hungry one's trap, all in their own colours, and the knob an
-- addon's temper shows, left pale for its tint. A mark's top row is its far end from the plant.
-- Params: out, the folder of textures to write into (its `block` is used).
local pc = app.pixelColor
local out = app.params["out"]

local function hex(s) return pc.rgba(tonumber(s:sub(2, 3), 16), tonumber(s:sub(4, 5), 16), tonumber(s:sub(6, 7), 16), 255) end

local INK = {
  -- Bone, tip to foot
  w = hex("#FBF6EA"), b = hex("#E6D8B8"), t = hex("#CDB98F"), n = hex("#A88B62"), f = hex("#866A49"), j = hex("#6A523A"), e = hex("#54452F"),
  -- The green stem a mark stands on
  g = hex("#5D8C4C"), h = hex("#46703C"),
  -- Ochre
  O = hex("#E2B95C"), o = hex("#BE8C38"), d = hex("#5C4820"),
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

-- Pale at its very tip alone, or a clump of them reads as white blooms from afar
at(0, 0, { "t", "n", "f", "f", "j", "j", "e", "e" })
-- The foot it steps down to
at(4, 12, { "fj", "je", "jj", "ej" })
at(1, 0, { "g", "g", "h", "g", "g", "h", "g", "h" })
-- A tendril, and the coil it ends in, wound inward from its foot with the dark between its turns
at(15, 6, { "o", "O", "o", "o", "O", "o", "o", "d" })
at(2, 0, {
  ".OOO.",
  "OdddO",
  "OdOdo",
  "OdOdo",
  ".dOo.",
})
-- Its edges, over it and beside it
at(2, 6, { "OoO" })
at(7, 12, { "O", "o", "o" })
-- Its bottom row is the shoulder, by the stem
at(8, 0, { "LBL", "BcB", "ccc" })
at(11, 0, { ".LLL." })
at(11, 1, { ".LBL.", "LmmmL", "BmymB", "LmmmL", ".LBL." })
at(0, 8, { ".P.", "PPp", "pPp", ".q." })
at(3, 8, { "GG", "Ga" })
at(5, 8, { "Wll", "WWl", "lls" })
at(8, 6, { "w.w.w.w", "RRRRRRR", "RrRrRrR", ".rRrRr.", "..kkk.." })
at(8, 11, { "b.b.b.b", "RVRVRVR", "VVvVvVV", ".VvVvV.", "..vvv.." })
at(0, 12, { ".OO.", "OddO", "OdOo", ".do." })

img:saveAs(out .. "/block/glebe_marks.png")
