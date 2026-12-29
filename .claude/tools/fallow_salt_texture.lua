-- Fallow Salt, out of plain salt: the same heap gone dark and dull, with a few grains still lit by the Contravoid gone through it.
--   Aseprite.exe -b --script .claude/tools/fallow_salt_texture.lua
local ITEM = "src/main/resources/assets/voidheart/textures/item/"
local pc = app.pixelColor
local function hex(v) return pc.rgba(v >> 16, (v >> 8) & 255, v & 255, 255) end

local DULLS = { [0x6E675C] = 0x2A2622, [0xB8B1A3] = 0x5B534C, [0xD9D4C8] = 0x7F766C, [0xF4F1EA] = 0xA79C8E }
local LIT, HALO = hex(0xE9DDFF), hex(0x8A6BB8)

local sprite = app.open(ITEM .. "salt.png")
local img = Image(sprite.width, sprite.height, ColorMode.RGB)
img:drawSprite(sprite, 1)
sprite:close()
for px in img:pixels() do
  local v = px()
  for from, to in pairs(DULLS) do
    if v == hex(from) then
      px(hex(to))
      break
    end
  end
end
-- Grains that kept some of its light, each beside a dimmer one
for _, g in ipairs({ { 8, 8, 9, 8 }, { 3, 12, 3, 13 }, { 12, 11, 11, 12 }, { 6, 13, 7, 13 } }) do
  if pc.rgbaA(img:getPixel(g[1], g[2])) > 0 then img:drawPixel(g[3], g[4], HALO); img:drawPixel(g[1], g[2], LIT) end
end
img:saveAs(ITEM .. "fallow_salt.png")
