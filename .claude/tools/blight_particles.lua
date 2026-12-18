-- Draws the warp blights' particles: three sizes of ink drop and a pale glint.
-- Run: Aseprite -b --script-param "out=<repo>/src/main/resources/assets/voidheart/textures/particle" --script .claude/tools/blight_particles.lua
local out = app.params["out"]

local function px(hex, a)
  local r = tonumber(hex:sub(1, 2), 16)
  local g = tonumber(hex:sub(3, 4), 16)
  local b = tonumber(hex:sub(5, 6), 16)
  return app.pixelColor.rgba(r, g, b, a or 255)
end

local palette = {
  ["#"] = px("07050B"),
  ["o"] = px("120A18"),
  ["+"] = px("1E1128"),
  ["v"] = px("3B2152"),
  ["*"] = px("F4EEFF"),
  ["g"] = px("D9C8FF"),
  ["t"] = px("A98BE0", 190),
}

local function draw(name, rows)
  local h = #rows
  local w = #rows[1]
  local sprite = Sprite(w, h, ColorMode.RGB)
  local img = sprite.cels[1].image
  for y = 1, h do
    for x = 1, w do
      local c = rows[y]:sub(x, x)
      if palette[c] then img:drawPixel(x - 1, y - 1, palette[c]) end
    end
  end
  sprite:saveAs(out .. "/" .. name .. ".png")
  sprite:close()
end

-- Ink: dark drops with a violet sheen on the upper edge, largest first, since a drop shrinks through them in turn
draw("blight_ink_0", {
  ".v..",
  "v+o.",
  "+o##",
  ".##.",
})
draw("blight_ink_1", {
  "....",
  ".v+.",
  ".+o#",
  "..#.",
})
draw("blight_ink_2", {
  "....",
  ".+..",
  ".o#.",
  "....",
})
-- Glint: a pale four-pointed star
draw("blight_glint", {
  "..t..",
  "..g..",
  "tg*gt",
  "..g..",
  "..t..",
})
