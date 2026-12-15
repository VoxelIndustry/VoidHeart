-- The rune effects' icons, in the style of the other mob effects: 18x18, a few flat shades, a dark outline.
--   gui/sprites/mob_effect/folded.png   a sheet of void, its corner folded over along a crease
--   gui/sprites/mob_effect/stilled.png  a still ripple with a chevron pressing down on it
--   gui/sprites/mob_effect/pinned.png   the same ripple with a nail driven through it
--
-- Run from the repository root:
--   Aseprite.exe -b --script-param "out=src/main/resources/assets/voidheart/textures" --script .claude/tools/rune_effect_icons.lua

local out = app.params["out"] or "src/main/resources/assets/voidheart/textures"
local pc = app.pixelColor

local function hex(s)
  return pc.rgba(tonumber(s:sub(2, 3), 16), tonumber(s:sub(4, 5), 16), tonumber(s:sub(6, 7), 16), 255)
end

local OUTLINE = hex("#1B1017")
local VOID = { hex("#2D1A4A"), hex("#5B22A8"), hex("#7A4FE0"), hex("#BFA9E8"), hex("#D9C8FF") }
local STILL = { hex("#1E3A66"), hex("#3F6FB0"), hex("#7FB8FF"), hex("#CFE6FF") }
local STEEL = { hex("#4A5060"), hex("#8A93A6"), hex("#C9D2E0") }

local function canvas()
  local img = Image(18, 18, ColorMode.RGB)
  img:clear(pc.rgba(0, 0, 0, 0))
  return img
end

local function outline(img)
  local fill = {}
  for y = 0, 17 do
    for x = 0, 17 do
      fill[y * 18 + x] = pc.rgbaA(img:getPixel(x, y)) > 0
    end
  end
  for y = 0, 17 do
    for x = 0, 17 do
      if not fill[y * 18 + x] then
        local near = false
        for _, d in ipairs({ { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) do
          local nx, ny = x + d[1], y + d[2]
          if nx >= 0 and nx < 18 and ny >= 0 and ny < 18 and fill[ny * 18 + nx] then near = true end
        end
        if near then img:drawPixel(x, y, OUTLINE) end
      end
    end
  end
end

-- Folded: the sheet spans 3..14; the corner past x - y = 5 is folded down over the face along that crease
do
  local img = canvas()
  for y = 3, 14 do
    for x = 3, 14 do
      local d = x - y
      if d < 5 then
        local c = VOID[1]
        if (x + y) % 2 == 0 and x - y < -6 then c = VOID[1] end
        if x == 3 or y == 14 then c = VOID[2] end
        img:drawPixel(x, y, c)
      end
    end
  end
  -- a few stars on the face
  for _, s in ipairs({ { 5, 11, 4 }, { 7, 8, 3 }, { 10, 12, 4 }, { 4, 6, 3 }, { 12, 13, 3 } }) do
    img:drawPixel(s[1], s[2], VOID[s[3]])
  end
  -- the flap: the corner (8..14, 3..) mirrored over the crease, its back lighter
  for y = 3, 14 do
    for x = 3, 14 do
      local mx, my = y + 5, x - 5
      if x - y < 5 and mx >= 3 and mx <= 14 and my >= 3 and my <= 14 and mx - my >= 5 then
        local c = VOID[4]
        if y == 9 then c = VOID[3] end
        if x - y == 4 then c = VOID[5] end
        img:drawPixel(x, y, c)
      end
    end
  end
  outline(img)
  img:saveAs(out .. "/gui/sprites/mob_effect/folded.png")
end

-- A still ripple: two flat rings round the point where it is held
local function ripple(img)
  for y = 10, 16 do
    for x = 1, 16 do
      local ex, ey = (x - 8.5) / 6.5, (y - 13) / 3
      local r = ex * ex + ey * ey
      if r <= 1 then
        local c = STILL[2]
        if r > 0.62 then c = STILL[3] end
        if r > 0.62 and y < 13 then c = STILL[4] end
        if r < 0.22 then c = STILL[1] end
        img:drawPixel(x, y, c)
      end
    end
  end
end

-- Stilled: a chevron pressing down on the ripple, so no jump leaves it
do
  local img = canvas()
  ripple(img)
  for i = 0, 4 do
    for t = 0, 2 do
      local y = 2 + i + t
      local c = t == 0 and STILL[4] or (t == 1 and STILL[3] or STILL[2])
      img:drawPixel(4 + i, y, c)
      img:drawPixel(13 - i, y, c)
    end
  end
  outline(img)
  img:saveAs(out .. "/gui/sprites/mob_effect/stilled.png")
end

-- Pinned: a nail driven through the ripple's heart, so no step leaves it either
do
  local img = canvas()
  ripple(img)
  for x = 6, 11 do
    img:drawPixel(x, 2, x < 9 and STEEL[3] or STEEL[2])
    img:drawPixel(x, 3, STEEL[1])
  end
  for y = 4, 12 do
    img:drawPixel(8, y, STEEL[3])
    img:drawPixel(9, y, STEEL[2])
  end
  img:drawPixel(8, 13, STEEL[2])
  img:drawPixel(9, 13, STEEL[1])
  outline(img)
  img:saveAs(out .. "/gui/sprites/mob_effect/pinned.png")
end

print("rune effect icons written to " .. out)
