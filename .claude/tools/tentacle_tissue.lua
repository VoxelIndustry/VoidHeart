-- Draws Tentacle Tissue, the reagent a severed sky tentacle's fallen length rots into: a ragged hunk of dark meat, lit along its upper left, a white
-- spur of bone through it and a raw, wet cut face, in the rapture mass's palette. A 16 x 16 item sprite, opaque inside its outline.
-- Run from the repository root:
--   "/c/Program Files (x86)/Steam/steamapps/common/Aseprite/Aseprite.exe" -b [--script-param "out=<folder>"] --script ".claude/tools/tentacle_tissue.lua"
local OUT = app.params["out"] or "src/main/resources/assets/voidheart/textures/item"
local pc = app.pixelColor

local function hex(h)
  return pc.rgba(tonumber(h:sub(1, 2), 16), tonumber(h:sub(3, 4), 16), tonumber(h:sub(5, 6), 16), 255)
end

local OUTLINE = hex("1C0608")
local MEAT = { hex("3A0E14"), hex("54161E"), hex("6E2028"), hex("862A32"), hex("A23C42") }
local RAW = { hex("B04A50"), hex("CC6A6C") }
local BONE = { hex("C9BFA8"), hex("E6DDC8") }

local img = Image(16, 16, ColorMode.RGB)
-- The hunk: a lumpy blob from its rows' extents
local rows = { [3] = { 6, 10 }, [4] = { 4, 11 }, [5] = { 3, 12 }, [6] = { 2, 13 }, [7] = { 2, 13 }, [8] = { 2, 13 }, [9] = { 2, 12 },
  [10] = { 3, 12 }, [11] = { 3, 11 }, [12] = { 4, 10 }, [13] = { 6, 9 } }
for y, span in pairs(rows) do
  for x = span[1], span[2] do
    local lit = (13 - x) + (13 - y)
    local shade = lit > 16 and 5 or (lit > 12 and 4 or (lit > 8 and 3 or (lit > 5 and 2 or 1)))
    if (x * 7 + y * 3) % 11 == 0 then shade = math.max(1, shade - 1) end
    img:drawPixel(x, y, MEAT[shade])
  end
end
-- The cut face, raw and wet, on its lower right
for _, p in ipairs({ { 10, 9 }, { 11, 9 }, { 10, 10 }, { 11, 10 }, { 9, 11 }, { 10, 11 } }) do img:drawPixel(p[1], p[2], RAW[1]) end
img:drawPixel(10, 9, RAW[2])
-- A spur of bone through it, aslant
for i = 0, 4 do
  img:drawPixel(4 + i, 7 - i // 2, BONE[i % 2 + 1])
end
-- Outline round whatever is filled
local filled = {}
for y = 0, 15 do for x = 0, 15 do filled[y * 16 + x] = pc.rgbaA(img:getPixel(x, y)) > 0 end end
for y = 0, 15 do
  for x = 0, 15 do
    if not filled[y * 16 + x] then
      for _, d in ipairs({ { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) do
        local nx, ny = x + d[1], y + d[2]
        if nx >= 0 and nx < 16 and ny >= 0 and ny < 16 and filled[ny * 16 + nx] then
          img:drawPixel(x, y, OUTLINE)
          break
        end
      end
    end
  end
end
local sprite = Sprite(16, 16, ColorMode.RGB)
sprite.cels[1].image = img
sprite:saveAs(OUT .. "/tentacle_tissue.png")
sprite:close()
