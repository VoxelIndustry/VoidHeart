-- Emergency Back Portal item textures: a voidstone oval with a bronze inlay holding a tear, shut (unbound) or open and lit teal (bound).
-- Run: Aseprite.exe -b --script-param "dir=src/main/resources/assets/voidheart/textures/item" --script .claude/tools/back_portal_textures.lua
local pc = app.pixelColor
local function hex(h, a)
  return pc.rgba(tonumber(h:sub(2, 3), 16), tonumber(h:sub(4, 5), 16), tonumber(h:sub(6, 7), 16), a or 255)
end

local OUTLINE = hex("#130D0E")
local STONE = { hex("#261B29"), hex("#2D262F"), hex("#312C38"), hex("#3B353E"), hex("#45464B") }
local BRONZE_DARK = hex("#6A4A2A")
local BRONZE = hex("#9C7444")
local BRONZE_LIGHT = hex("#C89D5E")
local TEAL = { hex("#145037"), hex("#277D63"), hex("#36C5B0"), hex("#6BDBC0"), hex("#C9F5EA") }
local INNER = hex("#0A0710")

local function draw(open, out)
  local img = Image(16, 16, ColorMode.RGB)
  local cx, cy = 7.5, 7.5
  local rx, ry = 6.2, 7.6
  for y = 0, 15 do
    for x = 0, 15 do
      local dx, dy = (x - cx) / rx, (y - cy) / ry
      local d = dx * dx + dy * dy
      -- the tear: a lens narrowing to points at top and bottom
      local half = (open and 3.0 or 1.0) * (1 - ((y - cy) / 6.3) ^ 2)
      local inTear = math.abs(x - cx) < half and math.abs(y - cy) < 6 and (open or math.abs(y - cy) < 5)
      if d <= 1.0 then
        local c
        if d > 0.78 then
          c = OUTLINE
        elseif d > 0.62 then
          -- bronze inlay ring, lit from the top left
          if dx + dy < -0.3 then c = BRONZE_LIGHT elseif dx + dy > 0.4 then c = BRONZE_DARK else c = BRONZE end
        else
          -- voidstone face, lighter to the top left, a little speckle
          local shade = 3 - math.floor((dx + dy) * 1.6 + 0.5)
          if (x * 7 + y * 13) % 5 == 0 then shade = shade - 1 end
          c = STONE[math.max(1, math.min(5, shade))]
        end
        if inTear then
          local edge = half - math.abs(x - cx)
          if open then
            if edge < 0.9 then c = (y < cy) and TEAL[4] or TEAL[3]
            else c = INNER end
            if (x == 7 and y == 5) or (x == 8 and y == 9) then c = TEAL[5] end
            if (x == 8 and y == 7) then c = TEAL[2] end
          else
            c = (x == 7) and ((y % 3 == 0) and TEAL[2] or TEAL[1]) or OUTLINE
          end
        elseif open and math.abs(x - cx) < half + 1 and math.abs(y - cy) < 6 and d <= 0.62 then
          c = TEAL[1]
        end
        img:drawPixel(x, y, c)
      end
    end
  end
  img:saveAs(out)
end

draw(false, app.params["dir"] .. "/emergency_back_portal.png")
draw(true, app.params["dir"] .. "/emergency_back_portal_bound.png")
