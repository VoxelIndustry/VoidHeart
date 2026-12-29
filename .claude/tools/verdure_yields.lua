-- Draws what the Verdure's plants bear at twice a glebe's size, on one 64 by 16 sheet of 8 by 8 tiles: greys for the tint of what the strain yields above,
-- with the eye some of them have, and below the marks of its temper in their own colours. VerdureGrowth.Sprite says where each lies.
-- Params: out, the folder of block textures to write into.
local pc = app.pixelColor
local function hex(s) return pc.rgba(tonumber(s:sub(1, 2), 16), tonumber(s:sub(3, 4), 16), tonumber(s:sub(5, 6), 16), 255) end

local INK = {
  -- Greys, light to dark
  W = "FFFFFF", w = "F0F0F0", l = "DCDCDC", m = "C2C2C2", s = "A2A2A2", d = "808080", k = "5C5C5C", j = "3C3C3C",
  -- The eye: pale gold, gold, dark gold, the slit and the wet round it
  Y = "E6C878", y = "C2922F", g = "8A6026", x = "140D0A", r = "3A1420", R = "6A2434",
  -- Bone
  B = "FBF6EA", b = "E6D8B8", t = "CDB98F", n = "A88B62", f = "866A49", e = "54452F",
  -- Ochre
  O = "E2B95C", o = "BE8C38", D = "5C4820",
  -- Blue
  L = "DCE4FF", C = "A3B3F4", c = "7583D8", M = "39407E",
  -- Pink
  P = "FFD3DE", p = "F59DB6", q = "C9647F", G = "F2CB55",
  -- Red, and a trap's green back
  T = "EE5F70", u = "C23A50", v = "83203A", V = "7FA452", z = "547A3C",
}

local TILES = {
  -- A fruit's side and its top
  { [[.wWwllm.]], [[wWWwllms]], [[wWwllmms]], [[wwllmmsd]], [[llllmmsd]], [[llmmmssd]], [[mmmmssdd]], [[.msssdd.]] },
  { [[.lwwwll.]], [[lwWWwwll]], [[wWwllwwl]], [[wWlkjlwl]], [[wwljkllm]], [[wwwllllm]], [[lwwlllmm]], [[.lllmmm.]] },
  { [[..rrrr..]], [[.rYyyyr.]], [[rYyxxygr]], [[rYyxxygr]], [[ryyxxygr]], [[ryyxxggr]], [[.rygggr.]], [[..RRRR..]] },
  -- A burr's spines
  { [[W.lW.l.W]], [[.mwlmwl.]], [[lwmswmsl]], [[.mswmsw.]], [[Wwmsdmwl]], [[.sdmsdm.]], [[lmsdmsdl]], [[.l.s.l.s]] },
  -- A crystal's facet, a lantern berry and a hooded pod
  { [[...WW...]], [[..WWlm..]], [[..WWlm..]], [[.WWwlms.]], [[.WWwlms.]], [[.Wwwlms.]], [[.wwlmms.]], [[.wwlmms.]] },
  { [[.kddddk.]], [[kWWWWWWd]], [[dWWWWWWd]], [[kWWWWWwd]], [[dWWWWWwd]], [[kWWWWwwd]], [[dwwwwwwd]], [[.kddddk.]] },
  { [[..wwll..]], [[.wwwlll.]], [[wwwllmml]], [[wwlmssmm]], [[wlmjjjsm]], [[lmjjjjjm]], [[lmjjjjjs]], [[msjjjjsd]] },
  -- A shut bud, for a strain yielding nothing
  { [[...WW...]], [[..Wwlm..]], [[..wlWm..]], [[.wwlwls.]], [[.wlmwls.]], [[wwlmwlms]], [[wllmwlms]], [[.llmllm.]] },
}
local MARKS = {
  { [[...B....]], [[...b....]], [[...bt...]], [[...tn...]], [[..ttn...]], [[..tnf...]], [[..tnf...]], [[.ttnfe..]] },
  { [[..OOOo..]], [[.ODDDDo.]], [[OD.ooDDo]], [[OD.ODDDo]], [[OD.OOooD]], [[.oD....D]], [[..ooDDD.]], [[....oD..]] },
  { [[...zz...]], [[..LCc...]], [[.LCCcc..]], [[.LCCcc..]], [[LCCCccc.]], [[LCMMMcc.]], [[C.GMM.c.]], [[........]] },
  { [[...PP...]], [[.PPppPP.]], [[.PppppP.]], [[PppGGppP]], [[PppGGppP]], [[.PpqqpP.]], [[.PPppPP.]], [[...PP...]] },
  { [[B.B..B.B]], [[TTTTTTTT]], [[TuTuuTuT]], [[uuvvvvuu]], [[vvvvvvvv]], [[B.bVVb.B]], [[VVVzzVVV]], [[.zVzzVz.]] },
  { [[........]], [[..WWll..]], [[.WWwlms.]], [[.Wwllms.]], [[.wllmms.]], [[.llmmsd.]], [[..msdd..]], [[........]] },
}

local img = Image(64, 16, ColorMode.RGB)
for row, tiles in ipairs({ TILES, MARKS }) do
  for i, tile in ipairs(tiles) do
    for y, line in ipairs(tile) do
      for x = 1, #line do
        local ink = INK[line:sub(x, x)]
        if ink then img:drawPixel((i - 1) * 8 + x - 1, (row - 1) * 8 + y - 1, hex(ink)) end
      end
    end
  end
end
img:saveAs(app.params["out"] .. "/verdure_yields.png")
