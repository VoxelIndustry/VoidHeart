-- The violet a lit Void Lamp turns to near a working altar or forge: its lit sheets with their ley teal moved onto violet, the pink of corruption kept.
-- Run from the repository root: Aseprite.exe -b --script .claude/tools/lamp_working.lua
local folder = "src/main/resources/assets/voidheart/textures/block/lamp"
local pc = app.pixelColor
local VIOLET = {
  [0x103C26] = 0x25103F, [0x145037] = 0x3B1772, [0x277D63] = 0x5B22A8, [0x36C5B0] = 0x8A3DF0, [0x73D1DF] = 0xC49BFF
}
for _, name in ipairs({ "voidlamp", "voidlamp_corrupted1", "voidlamp_corrupted2", "voidlamp_corrupted3", "voidlamp_corrupted4" }) do
  local sprite = app.open(folder .. "/" .. name .. "_on.png")
  local img = Image(sprite.width, sprite.height, ColorMode.RGB)
  img:drawSprite(sprite, 1)
  sprite:close()
  for px in img:pixels() do
    local v = px()
    local r, g, b = pc.rgbaR(v), pc.rgbaG(v), pc.rgbaB(v)
    local to = VIOLET[(r << 16) | (g << 8) | b]
    if to then
      px(pc.rgba(to >> 16, (to >> 8) & 255, to & 255, pc.rgbaA(v)))
    elseif g > r + 8 then
      error(string.format("%s has a green left as it was: #%02X%02X%02X", name, r, g, b))
    end
  end
  img:saveAs(folder .. "/" .. name .. "_working.png")
end
