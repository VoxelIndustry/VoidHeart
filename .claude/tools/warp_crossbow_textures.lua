-- Run: Aseprite -b --script-param "items=<repo>/src/main/resources/assets/voidheart/textures/item" --script .claude/tools/warp_crossbow_textures.lua
-- Totality: the void crossbow with the tips of its limbs flicked out and the shard set in the stock where the limbs meet it, on its sprite idle,
-- pulled and loaded, and its seeping sprite for screens
local itemDir = app.params["items"]
local function save(img, path)
  local spr = Sprite(img.width, img.height, ColorMode.RGB)
  spr.cels[1].image = img
  spr:saveAs(path)
  spr:close()
end
local function load(name)
  local base = app.open(itemDir .. "/" .. name)
  local img = Image(base.spec); img:drawSprite(base, 1)
  base:close()
  return img
end
local pale   = Color{ r = 0xD9, g = 0xC8, b = 0xFF, a = 255 }
local violet = Color{ r = 0x5B, g = 0x22, b = 0xA8, a = 255 }
local barb   = Color{ r = 0x3B, g = 0x31, b = 0x46, a = 255 }

local function grow(img)
  img:drawPixel(6, 6, pale)
  img:drawPixel(7, 6, violet)
  img:drawPixel(14, 1, barb)
  img:drawPixel(1, 14, barb)
  return img
end

local idle
for _, suffix in ipairs({ "", "_arrow", "_pulling_0", "_pulling_1", "_pulling_2" }) do
  local img = grow(load("void_blight_crossbow" .. suffix .. ".png"))
  save(img, itemDir .. "/warp_blight_crossbow" .. suffix .. ".png")
  if suffix == "" then idle = img end
end

-- In screens, one pixel of ink beads off the outside of the lower limb, lifts off and frays: four frames stacked
local seeping = Image(16, 64, ColorMode.RGB)
for f = 0, 3 do seeping:drawImage(idle, Point(0, f * 16)) end
seeping:drawPixel(0, 16 + 10, Color{ r = 0x07, g = 0x05, b = 0x0B, a = 255 })
seeping:drawPixel(0, 32 + 9, Color{ r = 0x12, g = 0x0A, b = 0x18, a = 255 })
seeping:drawPixel(0, 48 + 7, Color{ r = 0x1E, g = 0x11, b = 0x28, a = 255 })
save(seeping, itemDir .. "/warp_blight_crossbow_seeping.png")
