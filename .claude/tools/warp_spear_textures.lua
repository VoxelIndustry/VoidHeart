-- Run: Aseprite -b --script-param "items=<repo>/src/main/resources/assets/voidheart/textures/item" --script .claude/tools/warp_spear_textures.lua
-- Abyssal Horizon: the void spear with the back corners of its head drawn out into barbs and the shard set where head meets haft, on its flat sprite and its larger
-- held one, and its seeping sprite for screens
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
local tip    = Color{ r = 0x12, g = 0x0A, b = 0x18, a = 255 }

-- Flat: head up and right, haft down and left
local spear = load("void_blight_spear.png")
spear:drawPixel(9, 6, pale)
spear:drawPixel(10, 6, violet)
spear:drawPixel(7, 5, barb)
spear:drawPixel(12, 9, barb)
save(spear, itemDir .. "/warp_blight_spear.png")

-- Held: head up and left, haft down and right
local held = load("void_blight_spear_in_hand.png")
held:drawPixel(6, 6, pale)
held:drawPixel(5, 6, violet)
held:drawPixel(8, 5, barb)
held:drawPixel(4, 9, barb)
save(held, itemDir .. "/warp_blight_spear_in_hand.png")

-- In screens, one pixel of ink beads on the head's flank, lifts off and frays: four frames stacked
local seeping = Image(16, 64, ColorMode.RGB)
for f = 0, 3 do seeping:drawImage(spear, Point(0, f * 16)) end
seeping:drawPixel(6, 16 + 3, Color{ r = 0x07, g = 0x05, b = 0x0B, a = 255 })
seeping:drawPixel(6, 32 + 2, Color{ r = 0x12, g = 0x0A, b = 0x18, a = 255 })
seeping:drawPixel(5, 48 + 1, Color{ r = 0x1E, g = 0x11, b = 0x28, a = 255 })
save(seeping, itemDir .. "/warp_blight_spear_seeping.png")
