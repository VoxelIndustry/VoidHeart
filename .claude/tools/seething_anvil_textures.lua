-- Draws the Seething Steel anvil's animated body and tops from the block's frames and vanilla's anvil textures. Run once per texture:
--   Aseprite.exe -b --script-param block=src/main/resources/assets/voidheart/textures/block/seething_steel_block.png
--     --script-param shape=<vanilla anvil.png, anvil_top.png, chipped_anvil_top.png or damaged_anvil_top.png>
--     --script-param out=<seething_steel_anvil.png, ...> --script .claude/tools/seething_anvil_textures.lua
-- and give each the block's .png.mcmeta.
-- Lays the seething steel block's animated frames over a vanilla anvil texture: each pixel takes the block's frame colour, moved up or
-- down the block's own ramp by how light or dark the vanilla anvil is there, so the anvil keeps its hammer marks and chips while its veins move.
local levels = { 0x38, 0x3D, 0x42, 0x4A, 0x52, 0x5A, 0x72 }
local step = tonumber(app.params["step"] or "2")

local function load(path)
  local s = app.open(path)
  local img = Image(s.width, s.height, ColorMode.RGB)
  img:drawSprite(s, 1)
  s:close()
  return img
end

local pc = app.pixelColor
local block = load(app.params["block"])
local shape = load(app.params["shape"])

local function lum(v)
  return pc.rgbaR(v) * 0.299 + pc.rgbaG(v) * 0.587 + pc.rgbaB(v) * 0.114
end

-- The block's ramp, every colour it uses from dark to light
local seen, ramp = {}, {}
for px in block:pixels() do
  local v = px()
  if not seen[v] then
    seen[v] = true
    ramp[#ramp + 1] = v
  end
end
table.sort(ramp, function(a, b) return lum(a) < lum(b) end)
local index = {}
for i, v in ipairs(ramp) do index[v] = i end

local frames = block.height // 16
local out = Image(16, block.height, ColorMode.RGB)
for f = 0, frames - 1 do
  for y = 0, 15 do
    for x = 0, 15 do
      local s = shape:getPixel(x, y)
      if pc.rgbaA(s) > 0 then
        local g = pc.rgbaR(s)
        local level, best = 4, 999
        for i, l in ipairs(levels) do
          if math.abs(l - g) < best then level, best = i, math.abs(l - g) end
        end
        -- The block's plate is bevelled two pixels in, so only its inside is drawn from, stretched to the whole face
        local i = index[block:getPixel(2 + x * 13 // 16, f * 16 + 2 + y * 13 // 16)] + (level - 4) * step
        i = math.max(1, math.min(#ramp, i))
        out:drawPixel(x, f * 16 + y, ramp[i])
      end
    end
  end
end
out:saveAs(app.params["out"])
print(#ramp .. " ramp colours, " .. frames .. " frames")
