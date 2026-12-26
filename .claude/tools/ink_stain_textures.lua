-- The Wraith Ink stains of the shroud gate's trails: splats of the ink's violet-black with bright violet rims so they read on dark stone, the faint
-- ones of the far ends brightest. Four shapes of each size.
-- Run from the repository root: aseprite -b --script .claude/tools/ink_stain_textures.lua
local pc = app.pixelColor
local function rgb(hex)
  return pc.rgba(tonumber(hex:sub(1, 2), 16), tonumber(hex:sub(3, 4), 16), tonumber(hex:sub(5, 6), 16), 255)
end
local body, deep = rgb("1E1128"), rgb("050307")
local dim = { body = body, deep = deep, rim = rgb("5B22A8"), glint = rgb("8A3DF0") }
local bright = { body = rgb("8A3DF0"), deep = rgb("5B22A8"), rim = rgb("B06CFF"), glint = rgb("E0C4FF") }

-- blots as {centre x, centre y, radius}
local sizes = {
  ink_stain_faint = { colors = bright, shapes = {
    { { 5, 6, 1.8 }, { 10, 9, 1.4 }, { 12, 4, 0.7 }, { 4, 12, 0.7 } },
    { { 11, 5, 1.8 }, { 7, 8, 0.8 }, { 4, 11, 1.4 }, { 12, 13, 0.6 } },
    { { 3, 3, 0.8 }, { 6, 6, 1.0 }, { 9, 9, 1.6 }, { 13, 12, 1.0 } },
    { { 8, 4, 1.2 }, { 4, 9, 1.6 }, { 11, 11, 1.2 }, { 13, 7, 0.6 }, { 7, 14, 0.6 } },
  } },
  ink_stain = { colors = dim, shapes = {
    { { 7, 8, 3.2 }, { 10, 10, 1.8 }, { 12, 4, 1.2 }, { 3, 13, 0.9 }, { 2, 4, 0.5 }, { 13, 13, 0.5 } },
    { { 9, 6, 2.6 }, { 6, 9, 2.0 }, { 3, 12, 1.3 }, { 13, 11, 0.8 }, { 4, 3, 0.7 } },
    { { 4, 5, 1.8 }, { 7, 7, 1.7 }, { 10, 10, 2.4 }, { 14, 14, 0.6 }, { 12, 3, 0.8 } },
    { { 8, 8, 2.4 }, { 8, 3, 0.9 }, { 8, 1, 0.5 }, { 13, 9, 1.1 }, { 4, 11, 1.4 }, { 2, 7, 0.5 } },
  } },
  ink_stain_pooled = { colors = dim, shapes = {
    { { 7, 7, 4.6 }, { 10, 10, 3.0 }, { 4, 11, 2.0 }, { 13, 3, 1.2 }, { 2, 2, 0.8 }, { 14, 14, 0.9 } },
    { { 9, 8, 4.2 }, { 5, 6, 3.0 }, { 7, 13, 1.4 }, { 14, 4, 0.9 }, { 2, 12, 0.8 } },
    { { 6, 10, 3.6 }, { 9, 6, 3.4 }, { 12, 4, 1.8 }, { 13, 12, 1.0 }, { 2, 3, 1.0 } },
    { { 8, 8, 3.8 }, { 3, 7, 1.7 }, { 12, 11, 2.3 }, { 9, 2, 1.3 }, { 4, 14, 0.8 }, { 14, 7, 0.6 } },
  } },
}

for name, size in pairs(sizes) do
  local colors = size.colors
  for index, blots in ipairs(size.shapes) do
    local img = Image(16, 16, ColorMode.RGB)
    local function inked(x, y)
      for _, blot in ipairs(blots) do
        local dx, dy = x - blot[1], y - blot[2]
        -- A fixed wobble ragged enough that no blot reads as a disc
        local wobble = ((x * 7 + y * 13 + index * 3) % 5 - 2) * 0.22
        if math.sqrt(dx * dx + dy * dy) <= blot[3] + wobble then return true end
      end
      return false
    end
    for y = 0, 15 do
      for x = 0, 15 do
        if inked(x, y) then
          local edge = not (inked(x - 1, y) and inked(x + 1, y) and inked(x, y - 1) and inked(x, y + 1))
          local color = colors.body
          if edge then
            color = ((x * 3 + y * 5) % 7 == 0) and colors.glint or colors.rim
          elseif (x + y * 2) % 5 == 0 then
            color = colors.deep
          end
          img:drawPixel(x, y, color)
        end
      end
    end
    img:saveAs("src/main/resources/assets/voidheart/textures/block/" .. name .. "_" .. (index - 1) .. ".png")
  end
end
