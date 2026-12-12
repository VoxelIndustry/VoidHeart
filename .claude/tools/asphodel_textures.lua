-- Draws the asphodel's two cross textures: pale star flowers with a rose-brown midvein up a bare stalk, over grey-green grassy leaves.
local pc = app.pixelColor
-- Run: Aseprite.exe -b --script .claude/tools/asphodel_textures.lua, or pass --script-param out=<folder>
local out = app.params["out"] or "src/main/resources/assets/voidheart/textures/block"

local colors = {
  W = pc.rgba(0xF2, 0xEE, 0xE8, 255), -- petal
  S = pc.rgba(0xD2, 0xC8, 0xC4, 255), -- petal in shade
  V = pc.rgba(0x8E, 0x5A, 0x52, 255), -- midvein, the flower's eye
  B = pc.rgba(0xC9, 0xA9, 0xA0, 255), -- bud
  b = pc.rgba(0x8C, 0x6E, 0x66, 255), -- bud sheath
  s = pc.rgba(0x7A, 0x86, 0x5E, 255), -- stalk
  d = pc.rgba(0x56, 0x62, 0x44, 255), -- stalk in shade
  L = pc.rgba(0x8E, 0xA4, 0x78, 255), -- leaf lit
  M = pc.rgba(0x62, 0x7E, 0x56, 255), -- leaf
  D = pc.rgba(0x40, 0x58, 0x3C, 255), -- leaf in shade
}

local spikes = {
  {
    ".......B........",
    "......bBb.......",
    ".....B.s.B......",
    "....SWVs.b......",
    ".....W.sW.......",
    ".......sVW......",
    "...W...sW.......",
    "..WVSdds........",
    "...W..Ws.SW.....",
    "......VsdWVW....",
    "......Ws..W.....",
    "..L....s.....L..",
    "...M...s....M...",
    ".L..D..d..D.M.L.",
    "..LMD.Md.MD.MD..",
    "...MDDMdMMDDM...",
  },
  {
    ".........B......",
    "........bBb.....",
    ".......B.s.B....",
    "...B..SWVs.b....",
    "..bBb..W.sW.....",
    "...s.....sVW....",
    "..SWV...WsW.....",
    "...Ws..WVs......",
    "...sWS..Ws.W....",
    "...sVW...sWVS...",
    ".W.sW....s.W....",
    "WVWs.L...s...L..",
    ".W.s..M..d..M...",
    ".L.dD.M..d.DM.L.",
    "..LdD.MD.dMD.MD.",
    "...dDDM.MdDDM...",
  },
}

for index, rows in ipairs(spikes) do
  local img = Image(16, 16, ColorMode.RGB)
  img:clear(pc.rgba(0, 0, 0, 0))
  for y, row in ipairs(rows) do
    assert(#row == 16, "row " .. y .. " of spike " .. index .. " is " .. #row .. " wide")
    for x = 1, 16 do
      local key = row:sub(x, x)
      if key ~= "." then
        img:drawPixel(x - 1, y - 1, assert(colors[key], key))
      end
    end
  end
  img:saveAs(out .. "/asphodel_" .. (index - 1) .. ".png")
end
