-- Draws the Shores materials' item icons: black blood in the oils' stoppered bottle, its blue turned to the Weeping's black with a red cast, and a
-- torn fold of the Taken's pale hood cloth, frayed, stained and cut with a thread of their green rune.
-- Params: out=<dir> (a textures/item folder), bottle=<png> (the oil bottle to fill, item/arcane_oil.png)
local out = app.params["out"]
local pc = app.pixelColor

local function hex(h)
  return pc.rgba(tonumber(h:sub(2, 3), 16), tonumber(h:sub(4, 5), 16), tonumber(h:sub(6, 7), 16), 255)
end

local function save(img, name)
  local sprite = Sprite(16, 16, ColorMode.RGB)
  sprite.cels[1].image = img
  sprite:saveAs(out .. "/" .. name .. ".png")
  sprite:close()
end

local LIQUID = {
  ["272C78"] = hex("#0B0608"),
  ["3A55C9"] = hex("#10070A"),
  ["5E8BFF"] = hex("#1A0B10"),
  ["A8C4FF"] = hex("#4A2630"),
  ["E0EAFF"] = hex("#6E3A46"),
}
local MENISCUS = hex("#3A121B")

local function blackBlood()
  local sprite = app.open(app.params["bottle"])
  local img = Image(16, 16, ColorMode.RGB)
  img:drawSprite(sprite, 1)
  sprite:close()
  local top = {}
  for y = 0, 15 do
    for x = 0, 15 do
      local v = img:getPixel(x, y)
      if pc.rgbaA(v) > 0 then
        local key = string.format("%02X%02X%02X", pc.rgbaR(v), pc.rgbaG(v), pc.rgbaB(v))
        if LIQUID[key] then
          img:drawPixel(x, y, LIQUID[key])
          if top[x] == nil then top[x] = y end
        end
      end
    end
  end
  for x, y in pairs(top) do
    if pc.rgbaR(img:getPixel(x, y)) < 0x40 then img:drawPixel(x, y, MENISCUS) end
  end
  return img
end

local CLOTH = { hex("#5E594E"), hex("#8A8476"), hex("#A19B8C"), hex("#B4AE9E"), hex("#C8C2B2"), hex("#DAD5C6") }
local STAIN = { hex("#1A0E10"), hex("#2A1418") }
local RUNE = { hex("#3E9C7A"), hex("#8AF0BC") }

local function pilgrimCloth()
  local img = Image(16, 16, ColorMode.RGB)
  img:clear(pc.rgba(0, 0, 0, 0))
  local hem = { 13, 14, 12, 14, 13, 11, 14, 13, 12, 14, 13, 12 }
  for x = 2, 13 do
    local bottom = hem[x - 1]
    for y = 3, bottom do
      local shade = 4
      if y <= 4 then shade = 5 end
      if (x + y) % 7 == 0 and y > 5 then shade = 3 end
      if x >= 9 and y >= 6 then shade = shade - 1 end
      if y == bottom then shade = 2 end
      img:drawPixel(x, y, CLOTH[shade])
    end
  end
  for x = 3, 12 do img:drawPixel(x, 5, CLOTH[3]) end
  for x = 2, 13 do img:drawPixel(x, 2, CLOTH[1]) end
  for y = 3, 12 do
    img:drawPixel(1, y, CLOTH[1])
    img:drawPixel(14, y, CLOTH[1])
  end
  for x = 2, 13 do
    local bottom = hem[x - 1]
    img:drawPixel(x, bottom + 1, CLOTH[1])
    if bottom < 14 and (x == 4 or x == 9 or x == 12) then img:drawPixel(x, bottom + 2, CLOTH[2]) end
  end
  img:drawPixel(1, 13, CLOTH[1])
  img:drawPixel(14, 13, CLOTH[1])
  img:drawPixel(4, 15, CLOTH[1])
  for _, p in ipairs({ { 9, 11 }, { 10, 10 }, { 11, 9 }, { 12, 8 } }) do img:drawPixel(p[1], p[2], RUNE[1]) end
  img:drawPixel(10, 10, RUNE[2])
  for _, p in ipairs({ { 3, 10 }, { 3, 11 }, { 4, 11 }, { 3, 12 }, { 4, 12 }, { 3, 13 } }) do img:drawPixel(p[1], p[2], STAIN[1]) end
  img:drawPixel(4, 10, STAIN[2])
  return img
end

save(blackBlood(), "black_blood")
save(pilgrimCloth(), "pilgrim_cloth")
