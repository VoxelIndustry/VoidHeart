-- Draws the Glebe's leaves in their own colours, a set of sheets per feed: each feed has a green, a cut of leaf and a trim of its own. The sheets lie as
-- GlebeFoliage's sprites do, tip up, and GlebeCellModel shows a cell the ones of its feed. The plain leaves of a bed keep to the feed's greens; the
-- crown's, the few standing over the others, carry its trim, so a bed reads as one green with its trim picked out rather than as noise.
-- A copy in greys is what the models name, and what shows wherever a feed isn't known.
local pc = app.pixelColor
local out = app.params["out"]

local function hex(s)
  return pc.rgba(tonumber(s:sub(1, 2), 16), tonumber(s:sub(3, 4), 16), tonumber(s:sub(5, 6), 16), 255)
end

local function hash(x, y, salt)
  local h = (x * 374761393 + y * 668265263 + salt * 2246822519) % 4294967296
  h = ((h ~ (h >> 13)) * 1274126177) % 4294967296
  return (h ~ (h >> 16)) % 1000 / 1000
end

-- d, m, l: a feed's dark, middle and light green. s: its shade, between dark and middle. t: its trim, T the trim's darker half. u: a second mark.
local PALETTES = {
  light   = { d = "3F6B2A", s = "4F8231", m = "5E9638", l = "8FBF55", t = "E8D66A", T = "BFAE4A", u = "8FBF55" },
  water   = { d = "24512F", s = "2D6139", m = "367143", l = "5A9A62", t = "8FE0E6", T = "5CB4BC", u = "5A9A62" },
  dark    = { d = "1F3F22", s = "28502A", m = "316033", l = "4C8048", t = "A884D2", T = "6A4A94", u = "4C8048" },
  ley     = { d = "2A6A28", s = "347D30", m = "3F9039", l = "6DB858", t = "7CF5DC", T = "4CC8B0", u = "6DB858" },
  void    = { d = "13231B", s = "192E23", m = "1F382B", l = "2F5040", t = "A868F6", T = "6A3EA8", u = "2F5040" },
  seep    = { d = "3A4420", s = "495528", m = "566329", l = "77863A", t = "C23A46", T = "8A2A34", u = "77863A" },
  carrion = { d = "55592F", s = "6A6D3C", m = "7C7F48", l = "A3A468", t = "E6DCC0", T = "B8AE90", u = "6A4632" },
  blood   = { d = "1B3A24", s = "234A2C", m = "2A5633", l = "40784A", t = "B0243A", T = "7A1A2C", u = "40784A" },
  grey    = { d = "626262", s = "727272", m = "808080", l = "B4B4B4", t = "A2A2A2", T = "808080", u = "626262" },
}

-- What a plain leaf shows for each mark of its cut: a shade down from a crown's, so the crown stands out over the bed, and a green in its trim's place
local PLAIN = { d = "d", s = "d", m = "s", l = "m", t = "m", T = "s", u = "d" }

local function rows(text)
  local lines = {}
  for line in text:gmatch("%S+") do lines[#lines + 1] = line end
  return lines
end

-- The one leaf each feed is known by, 11 by 14, and a young one, 5 by 7: the crown's, with all of its trim
local CROWNS = {
  light = {
    grown = rows [[ ...ttttt... ..tmmlmmt.. .tmmmlmmmt. .tmdmlmdmt. tmmmdldmmmt tmmmmlmmmmt tmdmmlmmdmt tmmdmlmdmmt tmmmdldmmmt .tmmmlmmmt. .tmmmlmmmt.
      ..tmmlmmt.. ...ttltt... .....d..... ]],
    young = rows [[ .ttt. tmlmt tmlmt mmlmm mmlmm .mlm. ..d.. ]],
  },
  water = {
    grown = rows [[ .....t..... ....tlt.... ....mlm.... ...mmlmm... ...tmlmt... ..mtmlmtm.. ..mtmlmtm.. ..mtmlmtm.. ..mtmlmtm.. ..mtmlmtm.. ..dmmlmmd..
      ...dmlmd... ...ddldd... .....d..... ]],
    young = rows [[ ..t.. .mlm. .mlm. mtltm mtltm .dld. ..d.. ]],
  },
  dark = {
    grown = rows [[ .....t..... ....mlm.... ...t.l.t... ...mmlmm... ..t..l..t.. ..mmmlmmm.. .t...l...t. .mmmmlmmmm. t....l....t mmmmmlmmmmm .t...l...t.
      ..mmmdmmm.. .....d..... .....d..... ]],
    young = rows [[ ..t.. .mlm. t.l.t mmlmm t.l.t .mdm. ..d.. ]],
  },
  ley = {
    grown = rows [[ .....m..... ....mtm.... ...mmtmm... ..mmmtmmm.. ..mtmtmtm.. .mmmtttmmm. .mmmmtmmmm. mmmmmtmmmmm mmtmmtmmtmm mmmtmtmtmmm mmmmtttmmmm
      .mmmmtmmmm. ..mm.d.mm.. .....d..... ]],
    young = rows [[ ..m.. .mtm. mmtmm mtttm mmtmm .mtm. ..d.. ]],
  },
  void = {
    grown = rows [[ t.........t tm.......mt dm..t.t..md tmm.m.m.mmt .dmmm.mmmd. .tmmm.mmmt. ..dmmdmmd.. ..tmmdmmt.. ...dmdmd... ...tmdmt... ....ddd....
      ....tdt.... .....d..... .....d..... ]],
    young = rows [[ t...t m...m mm.mm mm.mm .mdm. .mdm. ..d.. ]],
  },
  seep = {
    grown = rows [[ .....m..... ...mmtmm... ..mmmtmmm.. .mm.mtm.mm. .m..ttt..m. mmmmmtmmmmm mm.mtttm.mm mt..mtm..tm mmtttttttmm mm..mtm..mm .mm.mtm.mm.
      .mmtttttmm. ..mmmtmmm.. .....t..... ]],
    young = rows [[ .mmm. mmtmm m.t.m mtttm m.t.m .mtm. ..t.. ]],
  },
  carrion = {
    grown = rows [[ ..m.....t.. ..mm.m.mm.. .tmmmmmmmt. .mmmummmm.. mmmmmmmtmm. mutmmmmmmmt .mmmmumm... tmmmmmmmm.. .mmtmmmmumm mmmmmutmmmt .dummmmmmd.
      ..dmmmmmd.. ....dmd.... .....d..... ]],
    young = rows [[ m..t. mm.mm mmmm. .mumt tmmm. .mmd. ..d.. ]],
  },
  blood = {
    grown = rows [[ .....t..... .....t..... ....mtm.... ....mtm.... ...mmtmm... ...mtttm... ...mmtmm... ..mmmtmmm.. ..mmtttmm.. ..mmmtmmm.. ...mmtmm...
      ...dmtmd... ....dtd.... .....t..... ]],
    young = rows [[ ..t.. ..t.. .mtm. .mtm. mmtmm .dtd. ..t.. ]],
  },
}

-- The cuts of a bed's other leaves, each feed's own. BROAD is 9 by 10, WIDE 7 by 10, MEDIUM 7 by 6, SMALL 5 by 5 and SPROUT 3 by 3.
local LEAVES = {
  -- Round and full, edged all round
  light = {
    broad = rows [[ ...ttt... ..tmlmt.. .tmmlmmt. tmmmlmmmt tmdmlmdmt tmmdldmmt tmmmlmmmt .tmmlmmt. ..ttltt.. ....d.... ]],
    wide = rows [[ ..ttt.. .tmlmt. tmmlmmt tmdldmt tmmlmmt tmdldmt tmmlmmt .tmlmt. ..tlt.. ...d... ]],
    medium = rows [[ ..ttt.. .mmlmm. mmmlmmm mmdldmm .mmlmm. ...d... ]],
    small = rows [[ .mlm. mmlmm mmlmm .mlm. ..d.. ]],
  },
  -- Long, ribbed down its length
  water = {
    broad = rows [[ ....t.... ...mtm... ..mmtmm.. ..tmtmt.. .mtmtmtm. .mtmtmtm. .mtmtmtm. .dtmtmtd. ..dmtmd.. ....d.... ]],
    wide = rows [[ ...t... ..mtm.. ..mtm.. .mtmtm. .mtmtm. .mtmtm. .mtmtm. .dtmtd. ..dtd.. ...d... ]],
    medium = rows [[ ...t... ..mlm.. .mlmlm. .mlmlm. .dmlmd. ...d... ]],
    small = rows [[ ..l.. .mlm. .mlm. .mlm. ..d.. ]],
  },
  -- A fern, its leaflets tipped
  dark = {
    broad = rows [[ ....t.... ...mlm... ..t.l.t.. ..mmlmm.. .t..l..t. .mmmlmmm. t...l...t .mmmlmmm. ..t.d.t.. ....d.... ]],
    wide = rows [[ ...t... ..mlm.. .t.l.t. .mmlmm. t..l..t .mmlmm. t..l..t .mmlmm. ...d... ...d... ]],
    medium = rows [[ ...t... .m.l.m. ..mlm.. m..l..m .mmlmm. ...d... ]],
    small = rows [[ ..l.. m.l.m .mlm. m.l.m ..d.. ]],
  },
  -- Heart shaped, veined
  ley = {
    broad = rows [[ ....t.... ...mtm... ..mmtmm.. .mtmtmtm. .mmtttmm. mmmmtmmmm mtmmtmmtm .mtttttm. ..mmtmm.. ....d.... ]],
    wide = rows [[ ...t... ..mtm.. .mmtmm. .tmtmt. mmtttmm mmmtmmm tmmtmmt mtttttm .mmtmm. ...d... ]],
    medium = rows [[ ...t... ..mlm.. .mltlm. mmmlmmm .mlllm. ...d... ]],
    small = rows [[ ..l.. .mlm. mmlmm .lll. ..d.. ]],
  },
  -- Forked like a stag's horn, near black, a thin rim catching at its tips
  void = {
    broad = rows [[ t.......t tm.....mt dm.....md tmm...mmt .dmm.mmd. .tmmdmmt. ..dmdmd.. ..tmdmt.. ...ddd... ....d.... ]],
    wide = rows [[ t.....t tm...mt dm...md .tm.mt. .dmdmd. .tmdmt. ..dmd.. ..tdt.. ..ddd.. ...d... ]],
    medium = rows [[ t.....t m.....m mm...mm .mm.mm. ..mdm.. ...d... ]],
    small = rows [[ m...m mm.mm .mdm. ..d.. ..d.. ]],
  },
  -- Holed, its veins showing in the gaps
  seep = {
    broad = rows [[ ....m.... ..mmtmm.. .mm.t.mm. .mmmtmmm. mm.mtm.mm mttmtmttm mm.mtm.mm .mmtttmm. ..mmtmm.. ....t.... ]],
    wide = rows [[ ...m... .mmtmm. .m.t.m. mmmtmmm m.mtm.m mtttttm mm.t.mm .mmtmm. ..mtm.. ...t... ]],
    medium = rows [[ ..mmm.. .m.l.m. mmmtmmm m.mtm.m .mmtmm. ...t... ]],
    small = rows [[ .mlm. mmlmm m.l.m .mlm. ..d.. ]],
  },
  -- Ragged and bitten, flecked with bone
  carrion = {
    broad = rows [[ ..m...m.. ..mm.mmt. .tmmmmm.. mmmutmmm. .mmmmmumt tmutmmmm. .mmmmtmmm .dmmummd. ..dmmmd.. ....d.... ]],
    wide = rows [[ .m...t. .mm.mm. mmmumm. .tmmmmm mmmtmm. mummmmt .mmmtm. dmmumd. .dmmd.. ...d... ]],
    medium = rows [[ .m...m. .mm.mm. mmtmmm. .mmmumm ..mmmd. ...d... ]],
    small = rows [[ m..m. mmmm. .mmmm ..mm. ..d.. ]],
  },
  -- A lance, its midrib red
  blood = {
    broad = rows [[ ....t.... ....t.... ...mtm... ...mtm... ..mmtmm.. ..mtttm.. ..mmtmm.. ..dmtmd.. ...dtd... ....t.... ]],
    wide = rows [[ ...t... ...t... ..mtm.. ..mtm.. .mmtmm. .mtttm. .mmtmm. ..mtm.. ..dtd.. ...t... ]],
    medium = rows [[ ...t... ...l... ..mtm.. ..mtm.. ..dtd.. ...t... ]],
    small = rows [[ ..l.. ..l.. .mlm. .mlm. ..d.. ]],
  },
}
LEAVES.grey, CROWNS.grey = LEAVES.light, CROWNS.light
local SPROUT = rows [[ .m. mlm .d. ]]

-- Lays a cut on a sheet in a feed's colours, its middle greens flecked a shade darker so no leaf is a flat fill
local function lay(img, x0, y0, cut, feed, plain, salt)
  local palette = PALETTES[feed]
  for y, row in ipairs(cut) do
    for x = 1, #row do
      local c = row:sub(x, x)
      if c ~= "." then
        if c == "m" and hash(x, y, salt) < 0.2 then c = "s" end
        if plain and feed ~= "grey" then c = PLAIN[c] end
        img:drawPixel(x0 + x - 1, y0 + y - 1, hex(palette[c]))
      end
    end
  end
end

local function name(sheet, feed)
  return out .. "/glebe_" .. sheet .. (feed == "grey" and "" or "_" .. feed) .. ".png"
end

-- A sheet's trim alone, for the feeds whose trim lights itself: GlebeSheets lays it over the leaf
local LIT = { ley = true, void = true }
local function lit(img, sheet, feed)
  if not LIT[feed] then return end
  local trim = hex(PALETTES[feed].t)
  local over = Image(16, 16, ColorMode.RGB)
  for px in img:pixels() do
    if px() == trim then over:drawPixel(px.x, px.y, trim) end
  end
  over:saveAs(name(sheet, feed .. "_lit"))
end

-- The other habits' leaves are cut to any size by their feed's own rule, so a frond, a climbing leaf and a strap of one feed are all its leaf. Each rule
-- says what a pixel shows by its distance from the midrib, its row from the tip, the leaf's half width and its last row but the stem's.
local function round(half, y, last, fullness)
  local u = y / last
  return half * math.max(0, 1 - math.abs(u * 2 - 1) ^ 2.6) ^ 0.5 * (fullness or 1)
end
local CUT = {
  light = function(dx, y, half, last)
    local wide = math.max(half > 1 and 1 or 0, round(half, y + 0.6, last + 1.2))
    if dx > wide + 0.4 then return end
    if y == 0 or y == last or dx + 1 > wide + 0.4 then return "t" end
    if dx == 0 then return "l" end
    return (y + dx) % 3 == 0 and "d" or "m"
  end,
  water = function(dx, y, half, last)
    local wide = math.floor(half * math.min(1, (y + 0.4) / (last * 0.45), (last - y + 1.2) / (last * 0.25)) + 0.35)
    if dx > wide then return end
    if y == 0 then return "t" end
    if half < 1.5 then return dx == 0 and "t" or "m" end
    if dx == 0 then return "l" end
    local rib = half >= 4 and 2 or 1
    if dx == rib and y < last - 1 then return "t" end
    return dx == wide and y > last - 2 and "d" or "m"
  end,
  dark = function(dx, y, half, last)
    local wide = math.floor(math.min(half, 0.7 + y * half / (last * 0.62), 1 + (last - y) * 1.6) + 0.3)
    if y == 0 then return dx == 0 and "t" or nil end
    if dx == 0 then return y == last and "d" or "l" end
    if y % 2 == 1 then return dx < wide and "m" or nil end
    return dx == wide and "t" or nil
  end,
  ley = function(dx, y, half, last)
    local wide = math.floor(math.min(half, 0.3 + y * half / (last * 0.55), half - 0.4 + (last - y) * 0.7) + 0.35)
    if dx > wide then return end
    if y == last and dx == 1 then return end
    if dx == 0 then return y == 0 and "m" or "t" end
    if (y + dx) % 4 == 3 and y > 1 then return "t" end
    return "m"
  end,
  void = function(dx, y, half, last)
    local fork = math.max(2, math.floor(last * 0.5))
    if y < fork then
      local inner = math.max(1, half - 1 - math.floor(y * half / fork * 0.6 + 0.2))
      if dx < inner or half < 1 then return half < 1 and "m" or nil end
      if y == 0 then return dx == half and "t" or nil end
      return dx == half and (y % 4 == 1 and "t" or "m") or dx == inner and "d" or "m"
    end
    local wide = math.max(1, math.floor(half * (1 - (y - fork) / (last - fork + 1) * 0.75) + 0.4))
    if dx > math.min(wide, half) then return end
    if dx == wide and (y - fork) % 4 == 1 then return "t" end
    return dx == 0 and "d" or "m"
  end,
  seep = function(dx, y, half, last)
    local wide = math.max(half > 1 and 1 or 0, round(half, y + 0.7, last + 1.4))
    if dx > wide + 0.4 then return end
    if dx == 0 then return y == 0 and "m" or "t" end
    if half >= 2 and dx == math.max(1, math.floor(half / 2)) and y % 3 == 1 and y > 0 and y < last then return end
    if y % 3 == 0 and y > 1 and dx < wide - 0.6 then return "t" end
    return "m"
  end,
  carrion = function(dx, y, half, last, side)
    local wide = math.max(half > 1 and 1 or 0, round(half, y + 0.7, last + 1.4))
    if dx > wide + 0.4 then return end
    local n = hash(dx * side + 9, y, 71 + half * 7)
    if dx > 0 and dx + 1 > wide + 0.4 and n < 0.42 then return n < 0.12 and "t" or nil end
    if n > 0.9 then return "t" elseif n > 0.82 then return "u" end
    return y > last - 2 and "d" or "m"
  end,
  blood = function(dx, y, half, last)
    local u = y / last
    local wide = math.floor(half * math.min(1, math.max(0, u - 0.1) * 1.9, (1.12 - u) * 2.6) * 0.85 + 0.4)
    if dx > wide then return end
    if dx == 0 then return "t" end
    if dx == 1 and y % 4 == 2 and wide > 1 then return "t" end
    return y > last - 2 and "d" or "m"
  end,
}
CUT.grey = CUT.light

-- A leaf of a feed's, tip up, an odd number of pixels wide, its stem on its bottom row
local function cut(feed, w, h)
  local half, lines = (w - 1) // 2, {}
  for y = 0, h - 2 do
    local line = ""
    for x = 0, w - 1 do
      local dx = x - half
      line = line .. (CUT[feed](math.abs(dx), y, half, h - 2, dx < 0 and -1 or 1) or ".")
    end
    lines[#lines + 1] = line
  end
  lines[#lines + 1] = ("."):rep(half) .. (feed == "blood" and "t" or feed == "seep" and "t" or "d") .. ("."):rep(half)
  return lines
end

-- A blade two pixels wide, its trim at its tip alone
local function sliver(h)
  local lines = { "t." }
  for _ = 2, h - 1 do lines[#lines + 1] = "lm" end
  lines[#lines + 1] = "dd"
  return lines
end

-- A thistle's leaves keep their own cut whatever feeds it, notched between spines that carry its trim: a small head's, 7 by 12, and a great one's
local SPINED = rows [[ ...t... ...l... t.mlm.t .mmlmm. ..dml.. t.mlm.t .mmlmm. ..dml.. t.mlm.t .dmlmd. ..dld.. ...d... ]]
local GREAT_LEAF = rows [[ ....t.... ....l.... ...mlm... t..mlm..t .mmmlmmm. ..mmlmm.. ...mlm... t..mlm..t .mmmlmmm. dmmmlmmmd ..mmlmm.. t..mlm..t
  .mmmlmmm. .dmmlmmd. ...dld... ...ddd... ]]

for feed, cuts in pairs(LEAVES) do
  local leaves = Image(16, 16, ColorMode.RGB)
  lay(leaves, 0, 0, cuts.broad, feed, true, 211)
  lay(leaves, 9, 0, cuts.wide, feed, true, 223)
  lay(leaves, 0, 10, cuts.medium, feed, true, 227)
  lay(leaves, 7, 10, cuts.small, feed, true, 229)
  lay(leaves, 12, 10, SPROUT, feed, false, 233)
  leaves:saveAs(name("leaves", feed))

  local crown = Image(16, 16, ColorMode.RGB)
  lay(crown, 0, 0, CROWNS[feed].grown, feed, false, 239)
  lay(crown, 11, 0, CROWNS[feed].young, feed, false, 241)
  crown:saveAs(name("crown", feed))
  lit(crown, "crown", feed)

  -- A root's straps and a stalk's fronds, then the fronds and straps of theirs that carry the trim
  local blades = Image(16, 16, ColorMode.RGB)
  lay(blades, 0, 0, cut(feed, 3, 11), feed, true, 251)
  lay(blades, 3, 0, sliver(10), feed, false, 257)
  lay(blades, 5, 0, cut(feed, 5, 15), feed, true, 263)
  blades:saveAs(name("blades", feed))
  local tuft = Image(16, 16, ColorMode.RGB)
  lay(tuft, 0, 0, cut(feed, 7, 15), feed, false, 269)
  lay(tuft, 7, 0, cut(feed, 5, 13), feed, false, 271)
  tuft:saveAs(name("tuft", feed))
  lit(tuft, "tuft", feed)

  -- A canopy's two fronds and a creeper's climbing leaves, then those of theirs that carry it
  local fronds = Image(16, 16, ColorMode.RGB)
  lay(fronds, 0, 0, cut(feed, 9, 11), feed, true, 277)
  lay(fronds, 9, 0, cut(feed, 5, 12), feed, true, 281)
  lay(fronds, 0, 11, cut(feed, 7, 5), feed, true, 283)
  lay(fronds, 7, 11, SPROUT, feed, false, 293)
  fronds:saveAs(name("fronds", feed))
  local roof = Image(16, 16, ColorMode.RGB)
  lay(roof, 0, 0, cut(feed, 9, 11), feed, false, 307)
  lay(roof, 9, 0, cut(feed, 7, 8), feed, false, 311)
  lay(roof, 9, 8, cut(feed, 5, 6), feed, false, 313)
  roof:saveAs(name("roof", feed))
  lit(roof, "roof", feed)

  local spined = Image(16, 16, ColorMode.RGB)
  lay(spined, 0, 0, GREAT_LEAF, feed, false, 317)
  lay(spined, 9, 0, SPINED, feed, false, 331)
  spined:saveAs(name("spined", feed))
end
