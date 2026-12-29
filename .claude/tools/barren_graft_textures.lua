-- What a Barren graft on a Monstrance is drawn with. dull=1..4 greys the flower's own sheet, its eye clouded over further each time; dull=whole greys any
-- other sheet, the bud's its sepals and stem are drawn off and the leaves' at its foot; dull=lit has one near white, for the light that climbs its stem
-- and knits its wound; dull=graft draws the graft's own, 128 by 128, laid out as BarrenGraftRender reads it.
-- Rerun after monstrance_texture.lua, garden_bud_texture.lua or glebe_leaves.lua.
-- Params: src=<the sheet to grey> out=<png> dull=<1|2|3|4|whole|lit|graft>
local pc = app.pixelColor
local dull = app.params["dull"]
local function hash(x, y, salt)
  local h = (x * 374761393 + y * 668265263 + salt * 2246822519) % 4294967296
  h = ((h ~ (h >> 13)) * 1274126177) % 4294967296
  return (h ~ (h >> 16)) % 1000 / 1000
end

if dull ~= "graft" then
  local src = Image{ fromFile = app.params["src"] }
  local img = Image(src.width, src.height, ColorMode.RGB)
  local step = tonumber(dull)
  for y = 0, src.height - 1 do for x = 0, src.width - 1 do
    local c = src:getPixel(x, y)
    if pc.rgbaA(c) > 0 then
      local r, g, b = pc.rgbaR(c), pc.rgbaG(c), pc.rgbaB(c)
      local v = (r + g + b) / 3
      -- Its threads turn one by one, all else by patches of two pixels
      if dull == "lit" then
        v = 206 + v * 0.19
        c = pc.rgba(math.floor(v), math.floor(v * 0.985), math.floor(math.min(255, v * 1.02)), pc.rgbaA(c))
      end
      local turned = dull ~= "lit" and not step or step and x >= 96 or step and hash(x // 2, y // 2, 61) < step / 4
      if turned then
        local iris, pupil = step and y < 32 and x < 32, step and y < 32 and x >= 64 and x < 96
        if iris or pupil then
          -- A cataract: milk over the iris, thinner over the pupil so the slit still shows through
          v = (iris and 184 or 146) + hash(x, y, 67) * 18 + (iris and v * 0.1 or 0)
        else v = v * 0.56 + 78 end
        c = pc.rgba(math.floor(v), math.floor(v * 0.975), math.floor(math.min(255, v * 1.03)), pc.rgbaA(c))
      end
      img:drawPixel(x, y, c)
    end
  end end
  img:saveAs(app.params["out"])
  return
end

local img = Image(128, 128, ColorMode.RGB)
local function hex(s) return pc.rgba(tonumber(s:sub(1,2),16), tonumber(s:sub(3,4),16), tonumber(s:sub(5,6),16), 255) end
local function patch(px, py, at) for y = 0, 31 do for x = 0, 31 do img:drawPixel(px + x, py + y, at(x % 8, y % 8, x, y)) end end end
local function ramp(colors, v) return hex(colors[math.max(1, math.min(#colors, math.floor(v)))]) end
-- Linen: a coarse weave of two threads, worn darker here and there
patch(0, 0, function(x, y) return ramp({ "8C7C62", "A69678", "BDAE90", "D2C5A8", "E2D8BE" }, 3.4 + ((x + y) % 2 == 0 and 0.8 or -0.6) + (hash(x, y, 3) - 0.5) * 2) end)
-- Its bark: pale, mauve in the shade, ringed at its nodes
patch(32, 0, function(x, y) return ramp({ "6E6672", "8A8290", "A49CA8", "BCB4BE", "D0C9D0" }, 3 + (x % 4 == 0 and -1 or 0) + (y == 3 and 1.4 or 0) + (hash(x, y, 7) - 0.5) * 1.6) end)
-- Its leaves: the same pallor, thin enough to show a vein
patch(64, 0, function(x, y) return ramp({ "7C7884", "9A96A0", "B4B0B8", "CAC6CC", "DCD8DC" }, 3.6 + (x == 3 and -1.4 or 0) + (hash(x, y, 11) - 0.5) * 1.8) end)
-- The bud on its tip, the one bit of colour it has
patch(96, 0, function(x, y) return ramp({ "8E4A66", "B06A86", "CC8AA2", "E0A8BA" }, 2.6 + (hash(x, y, 13) - 0.5) * 2.4) end)
-- The cut: dark wet wood, and the pale pith at its lips
patch(0, 32, function(x, y) return ramp({ "1C1418", "2A1E22", "3A2A2C" }, 1.4 + hash(x, y, 17) * 2) end)
patch(32, 32, function(x, y) return ramp({ "8E9468", "A8AC7C", "C2C294" }, 1.4 + hash(x, y, 19) * 2) end)
img:saveAs(app.params["out"])
