-- Paints the channel maps that show Chthonian and Firmament armour worn under the Void Armor, on the frame's own skin layout, for armour_void.fsh.
-- Params: layout=build/void-armor-skin/layout.json (VoidArmorSkinTest, DUNGEON_PREVIEW=true), out=<folder for the maps>
-- The channel is each plate's lacing row, the row void_armor_skin.lua laces its cords along, cut as a void channel. One map per region of the frame
-- (head, body, arms, legs), so a partial set lights only the plates over the pieces seated. Firmament's maps mark the same row as a power line, its
-- red how far from the chest's heart the plate lies, so the pulse runs out from the chest.

local pc = app.pixelColor

local layout
do
  local file = io.open(app.params["layout"], "r")
  layout = json.decode(file:read("a"))
  file:close()
end

local W, H = layout.width, layout.height

-- Which map each of the model's parts falls on
local REGION = { head = "head", body = "body", left_arm = "arms", right_arm = "arms", left_leg = "legs", right_leg = "legs" }
-- How far along the lines from the heart each region starts and how far it runs on, 0 at the heart and 1 at the toes
local REACH = { body = { 0.05, 0.15 }, head = { 0.25, 0.15 }, arms = { 0.45, 0.25 }, legs = { 0.6, 0.35 } }
-- A power line's green: any line pixel, never the heart's boss (full green), which the frame has none of
local LINE = 140

local maps = {}
for _, region in pairs(REGION) do
  if not maps[region] then
    local chthonian = Image(W, H, ColorMode.RGB)
    local firmament = Image(W, H, ColorMode.RGB)
    chthonian:clear(pc.rgba(0, 0, 0, 0))
    firmament:clear(pc.rgba(0, 0, 0, 0))
    maps[region] = { chthonian = chthonian, firmament = firmament }
  end
end

local function span(a, b) return math.floor(a), math.ceil(b) end

local cut = 0
for _, box in ipairs(layout.boxes) do
  local region = REGION[box.part]
  if region and (box.material == "plate" or box.material == "lacquer") then
    local u, v, w, h, d = box.u, box.v, box.w, box.h, box.d
    local sy0, sy1 = span(v + d, v + d + h)
    -- The broad faces, front and back, as void_armor_skin.lua laces them
    local broad = { { span(u + d, u + d + w) }, { span(u + 2 * d + w, u + 2 * d + 2 * w) } }
    if sy1 - sy0 >= 3 then
      for side, rect in ipairs(broad) do
        local x0, x1 = rect[1], rect[2]
        if x1 - x0 >= 4 then
          local reach = REACH[region]
          for x = x0 + 1, x1 - 2 do
            -- Further from the heart toward the plate's outer end, mirrored on the back face
            local along = (x - x0) / math.max(1, x1 - x0 - 1)
            if side == 2 then along = 1 - along end
            local red = math.floor(255 * math.min(1, reach[1] + reach[2] * math.abs(along - 0.5) * 2) + 0.5)
            maps[region].chthonian:drawPixel(x, sy0, pc.rgba(0, 0, 0, 255))
            maps[region].firmament:drawPixel(x, sy0, pc.rgba(red, LINE, 0, 255))
            cut = cut + 1
          end
        end
      end
    end
  end
end

local out = app.params["out"]
for region, pair in pairs(maps) do
  pair.chthonian:saveAs(out .. "/chthonian_" .. region .. ".png")
  pair.firmament:saveAs(out .. "/firmament_" .. region .. ".png")
end
print("cut " .. cut .. " seam texels")
