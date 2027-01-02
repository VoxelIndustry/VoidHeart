-- Draws the skins of those a conquered world sends that no creature of the game lends one: automaton.png, giant.png and oldest.png, laid on the iron golem's
-- boxes, and flier.png on the phantom's. Run with Aseprite: --script-param "out=src/main/resources/assets/voidheart/textures" --script this file.
-- Each box is painted where its texOffs unwraps it: top and bottom side by side, then right, front, left and back in a row.
local out = app.params["out"]
local pc = app.pixelColor
local img

local function hash(x, y, seed)
  local n = (x * 73856093) ~ (y * 19349663) ~ (seed * 83492791)
  n = (n ~ (n >> 13)) * 1274126177
  return ((n ~ (n >> 16)) & 0xFFFF) / 0xFFFF
end

local function clamp(v) return math.max(0, math.min(255, math.floor(v + 0.5))) end
local function shade(c, d) return { clamp(c[1] + d), clamp(c[2] + d), clamp(c[3] + d) } end
local function mix(a, b, t) return { clamp(a[1] + (b[1] - a[1]) * t), clamp(a[2] + (b[2] - a[2]) * t), clamp(a[3] + (b[3] - a[3]) * t) } end
local function hex(s) return { tonumber(s:sub(1, 2), 16), tonumber(s:sub(3, 4), 16), tonumber(s:sub(5, 6), 16) } end
local function put(x, y, c) img:drawPixel(x, y, pc.rgba(c[1], c[2], c[3], 255)) end

-- Every face of a box, each pixel told its face, its place on it and the face's size
local function box(b, paint)
  local u, v, w, h, d = b[1], b[2], b[3], b[4], b[5]
  local faces = { { "top", u + d, v, w, d }, { "bottom", u + d + w, v, w, d }, { "right", u, v + d, d, h }, { "front", u + d, v + d, w, h },
    { "left", u + d + w, v + d, d, h }, { "back", u + d + w + d, v + d, w, h } }
  for _, f in ipairs(faces) do
    for y = 0, f[5] - 1 do
      for x = 0, f[4] - 1 do
        local c = paint(f[1], x, y, f[4], f[5], f[2] + x, f[3] + y)
        if f[1] == "top" then c = shade(c, 8) elseif f[1] == "bottom" then c = shade(c, -22) end
        put(f[2] + x, f[3] + y, c)
      end
    end
  end
end

local GOLEM = { head = { 0, 0, 8, 10, 8 }, nose = { 24, 0, 2, 4, 2 }, body = { 0, 40, 18, 12, 11 }, waist = { 0, 70, 9, 5, 6 },
  rightArm = { 60, 21, 4, 30, 6 }, leftArm = { 60, 58, 4, 30, 6 }, rightLeg = { 37, 0, 6, 16, 5 }, leftLeg = { 60, 0, 6, 16, 5 } }

local function save(name)
  img:saveAs(app.fs.joinPath(out, "entity", "conquest", name .. ".png"))
end

-- Automaton --------------------------------------------------------------------------------------------------------

local BRASS, BRASS_DARK, IRON, SOOT = hex("A9803E"), hex("6E5128"), hex("54565E"), hex("2A2624")
local FIRE, FIRE_HIGH = hex("E8701E"), hex("FFC65A")

-- A riveted plate: lit at its top edge, dark at its foot, speckled, soot gathering low
local function plate(c, x, y, w, h, px, py, seed)
  local p = shade(c, (hash(px, py, seed) - 0.5) * 16)
  if hash(px // 2, py // 2, seed + 5) < 0.14 then p = mix(p, SOOT, 0.32) end
  if y == 0 then p = shade(p, 26) elseif y == h - 1 then p = shade(p, -30) end
  if x == 0 or x == w - 1 then p = shade(p, -12) end
  return p
end

local function automaton()
  img = Image(128, 128, ColorMode.RGB)
  box(GOLEM.head, function(f, x, y, w, h, px, py)
    if f == "front" and y >= 4 and y <= 5 then
      if x >= 1 and x <= 6 then return y == 4 and FIRE_HIGH or FIRE end
      return SOOT
    end
    if f == "front" and y >= 7 and x >= 1 and x <= 6 then return x % 2 == 1 and SOOT or shade(IRON, 10) end
    if f ~= "top" and f ~= "bottom" and (y == 2 or y == 6) then return plate(IRON, x, 1, w, 3, px, py, 3) end
    return plate(BRASS, x, y, w, h, px, py, 1)
  end)
  box(GOLEM.nose, function(_, x, y, w, h, px, py) return plate(IRON, x, y, w, h, px, py, 4) end)
  box(GOLEM.body, function(f, x, y, w, h, px, py)
    if f == "front" and x >= 5 and x <= 12 and y >= 3 and y <= 9 then
      if x == 5 or x == 12 or y == 3 or y == 9 then return plate(IRON, x, y, 18, 12, px, py, 8) end
      if x % 2 == 0 then return shade(IRON, -18) end
      return mix(FIRE, FIRE_HIGH, math.max(0, (y - 5) / 4) * (0.6 + 0.4 * hash(px, py, 9)))
    end
    if f == "back" and (x == 4 or x == 5 or x == 12 or x == 13) then return plate(IRON, x % 2, y, 2, h, px, py, 10) end
    if f ~= "top" and f ~= "bottom" then
      if y == 0 or y == h - 1 then return plate(IRON, x, y, w, h, px, py, 11) end
      if (y == 2 or y == h - 3) and x % 4 == 1 then return shade(BRASS, 46) end
    end
    return plate(BRASS, x, y, w, h, px, py, 12)
  end)
  box(GOLEM.waist, function(_, x, y, w, h, px, py) return plate(y % 2 == 0 and IRON or SOOT, x, 1, w, 3, px, py, 14) end)
  for side, name in ipairs({ "rightArm", "leftArm" }) do
    box(GOLEM[name], function(f, x, y, w, h, px, py)
      if f == "top" or f == "bottom" then return plate(IRON, x, y, w, h, px, py, 20) end
      if y < 7 then return plate(BRASS, x, y, w, 7, px, py, 20 + side) end
      if y < 13 then return (x == 1 or x == w - 2) and plate(IRON, 1, 1, 3, 3, px, py, 22) or shade(SOOT, 6) end
      if y < 15 then return plate(IRON, x, y - 13, w, 2, px, py, 23) end
      if y < 24 then return plate(BRASS, x, y - 15, w, 9, px, py, 24 + side) end
      return (x % 2 == 1 and y > 26) and SOOT or plate(IRON, x, y - 24, w, 6, px, py, 26)
    end)
  end
  for side, name in ipairs({ "rightLeg", "leftLeg" }) do
    box(GOLEM[name], function(f, x, y, w, h, px, py)
      if f == "top" or f == "bottom" then return plate(IRON, x, y, w, h, px, py, 30) end
      if y < 6 then return plate(BRASS_DARK, x, y, w, 6, px, py, 30 + side) end
      if y < 8 then return plate(IRON, x, y - 6, w, 2, px, py, 32) end
      if y < 13 then return plate(BRASS, x, y - 8, w, 5, px, py, 33 + side) end
      return plate(IRON, x, y - 13, w, 3, px, py, 35)
    end)
  end
  save("automaton")
end

-- Giants -----------------------------------------------------------------------------------------------------------

local function giant(name, look)
  img = Image(128, 128, ColorMode.RGB)
  local function skin(px, py, seed, d)
    local c = shade(look.skin, (d or 0) + (hash(px, py, seed) - 0.5) * 9)
    if hash(px // 3, py // 2, seed + 3) < look.blotched then c = mix(c, look.blotch, 0.4) end
    return c
  end
  local function hair(px, py, seed) return shade(look.hair, (hash(px, py // 2, seed) - 0.5) * 34) end
  local function hide(px, py, y, h, seed)
    local c = shade(look.hide, (hash(px, py, seed) - 0.5) * 26 - y * 2)
    return y >= h - 1 and shade(c, -18) or c
  end
  box(GOLEM.head, function(f, x, y, w, h, px, py)
    if f == "top" or f ~= "front" and f ~= "bottom" and y < 5 + hash(px, 0, 41) * 2 then return hair(px, py, 40) end
    if f == "back" then return y < 9 and hair(px, py, 40) or skin(px, py, 42) end
    if f == "front" then
      if y < 2 then return hair(px, py, 40) end
      if y == 3 then return skin(px, py, 42, (x == 3 or x == 4) and 2 or -20) end
      if y == 4 and (x == 1 or x == 2 or x == 5 or x == 6) then return (x == 2 or x == 5) and look.eye or hex("E4DCCB") end
      if y >= 7 then return (y == 7 and x >= 3 and x <= 4) and hex("4A1E1C") or hair(px, py, 43) end
    elseif f ~= "bottom" and y >= 7 then return hair(px, py, 43) end
    return skin(px, py, 42)
  end)
  box(GOLEM.nose, function(_, _, y, _, _, px, py) return skin(px, py, 44, 10 - y * 6) end)
  box(GOLEM.body, function(f, x, y, w, h, px, py)
    if f == "top" then return hide(px, py, 1, 9, 50) end
    if f == "front" or f == "back" then
      -- A hide slung over one shoulder, its edge ragged, on a strap
      local edge = (f == "front" and x or w - 1 - x) * 0.75 + hash(px, 1, 51) * 1.5
      if y < 9 - edge then return hide(px, py, y, 30, 50) end
      if y < 11 - edge then return shade(look.hide, -34) end
      if f == "front" then
        local d = 0
        if y >= 2 and y <= 6 then d = (y == 6 or x == 8 or x == 9) and -20 or (y <= 3 and 9 or 3) end
        if y > 6 and (x == 8 or x == 9 or y % 3 == 0) and x > 4 and x < 13 then d = -12 end
        if look.marked and (x + y * 2) % 7 == 0 and x > 10 then return look.mark end
        return skin(px, py, 52, d)
      end
      return skin(px, py, 52, (x == 8 or x == 9) and -16 or 0)
    end
    return y < 3 and hide(px, py, y, 4, 50) or skin(px, py, 52, -8)
  end)
  box(GOLEM.waist, function(f, x, y, w, h, px, py)
    if y == 0 and f ~= "top" then return x % 3 == 1 and look.trim or shade(look.hide, -40) end
    return hide(px, py, y, h, 54)
  end)
  for side, part in ipairs({ "rightArm", "leftArm" }) do
    box(GOLEM[part], function(f, x, y, w, h, px, py)
      if f == "bottom" then return skin(px, py, 62, -6) end
      if f == "top" then return side == 1 and hide(px, py, 1, 9, 50) or skin(px, py, 60, 6) end
      if y < 4 and side == 1 then return hide(px, py, y, 4, 50) end
      if y >= 16 and y < 23 then return (y == 16 or y == 22 or (x + y) % 4 == 0) and look.trim or shade(look.hide, -24 + (hash(px, py, 61) - 0.5) * 14) end
      if y >= 26 then return skin(px, py, 62, x % 2 == 1 and -22 or 2) end
      if look.marked and y >= 7 and y <= 13 and (y + x) % 3 == 0 then return look.mark end
      return skin(px, py, 60 + side, (y >= 5 and y <= 9) and 7 or y == 13 and -14 or 0)
    end)
  end
  for side, part in ipairs({ "rightLeg", "leftLeg" }) do
    box(GOLEM[part], function(f, x, y, w, h, px, py)
      if f == "top" then return hide(px, py, 1, 6, 70) end
      if f == "bottom" then return shade(look.hide, -40) end
      if y < 6 + hash(px, 2, 71) * 2 then return hide(px, py, y, 8, 70) end
      if y >= 12 then return (y == 12 or (x + y) % 3 == 0) and shade(look.hide, -38) or hide(px, py, y - 12, 5, 72) end
      return skin(px, py, 73 + side, f == "front" and y == 8 and 9 or -4)
    end)
  end
  save(name)
end

-- Flier ------------------------------------------------------------------------------------------------------------

local DOWN, FEATHER, BAR, QUILL, BEAK = hex("E6DCC4"), hex("B89A6C"), hex("6A4C32"), hex("3C2A20"), hex("E0A030")

-- Rows of feathers, each a pale shaft with a darker tip, the rows set off from one another
local function feathers(px, py, along, rows, seed)
  local row = along // rows
  local tip = along % rows == rows - 1
  local c = mix(FEATHER, DOWN, 0.55 - 0.16 * row + (hash(px, py, seed) - 0.5) * 0.16)
  if tip then c = mix(c, BAR, 0.62) end
  if (px + row) % 2 == 0 then c = shade(c, -10) end
  return c
end

local function flier()
  img = Image(64, 64, ColorMode.RGB)
  box({ 0, 8, 5, 3, 9 }, function(f, x, y, w, h, px, py)
    if f == "bottom" then return shade(mix(DOWN, FEATHER, hash(px, py, 1) * 0.3), 20) end
    if f == "top" then return feathers(px, py, y, 3, 2) end
    return y == h - 1 and mix(DOWN, FEATHER, 0.2) or feathers(px, py, x, 3, 2)
  end)
  box({ 3, 20, 3, 2, 6 }, function(f, x, y, _, _, px, py) return feathers(px, py, f == "top" and y or x, 3, 3) end)
  box({ 4, 29, 1, 1, 6 }, function(_, x, y, _, _, px, py) return (x + y) % 2 == 0 and BAR or FEATHER end)
  box({ 23, 12, 6, 2, 9 }, function(f, x, y, w, h, px, py)
    if f == "top" then return y < 2 and shade(mix(DOWN, FEATHER, 0.3), (hash(px, py, 4) - 0.5) * 12) or feathers(px, py, y, 3, 4) end
    if f == "bottom" then return shade(feathers(px, py, y, 3, 4), 34) end
    return mix(FEATHER, DOWN, 0.4)
  end)
  box({ 16, 24, 13, 1, 9 }, function(f, x, y, w, h, px, py)
    if f ~= "top" and f ~= "bottom" then return BAR end
    local far = f == "top" and x or w - 1 - x
    if y >= 7 or far >= 10 then return shade(x % 2 == 0 and QUILL or BAR, (hash(px, py, 5) - 0.5) * 10) end
    local c = y < 2 and mix(DOWN, FEATHER, 0.35) or feathers(px, py, y, 3, 6)
    return f == "bottom" and shade(c, 30) or c
  end)
  box({ 0, 0, 7, 3, 5 }, function(f, x, y, w, h, px, py)
    if f == "front" then
      if x >= 2 and x <= 4 then return y == 0 and shade(BEAK, 24) or y == 1 and BEAK or shade(BEAK, -50) end
      return y == 1 and (x == 1 or x == 5) and hex("161010") or shade(DOWN, (hash(px, py, 7) - 0.5) * 10)
    end
    if (f == "right" or f == "left") and y == 1 and (f == "right" and x == 3 or f == "left" and x == 1) then return hex("161010") end
    return shade(DOWN, (hash(px, py, 7) - 0.5) * 14 - (f == "top" and y > 3 and 14 or 0))
  end)
  save("flier")
end

automaton()
giant("giant", { skin = hex("B98A66"), blotch = hex("9A6448"), blotched = 0.12, hair = hex("5A3822"), eye = hex("2C4A5E"), hide = hex("7A6248"), trim = hex("D8CDB4") })
giant("oldest", { skin = hex("8E8C80"), blotch = hex("5F7048"), blotched = 0.3, hair = hex("D4D0C4"), eye = hex("D89A2C"), hide = hex("4C4034"), trim = hex("E6DEC8"),
  marked = true, mark = hex("34506A") })
flier()
