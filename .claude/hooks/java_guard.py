"""PostToolUse hook: flags Java edits that bring back a bug this mod has already hit."""
import json
import re
import sys

KNOWN_BUGS = [
    (re.compile(r"switch \((?:[\w.]+\.)?(?:element|form|trigger|temper|glyph|opposed|shape|carrier|holder)(?:\(\))?\.kind\(\)\)(?![^\n]*java_guard: ok)"
                r"(?![\s\S]{0,1500}?case null)"),
     "switch over a glyph's or carrier's kind with no case null. An addon's glyph or carrier has no kind, so this throws on it: ask its "
     "behaviour (glyph.element(), glyph.temper()) in a case null, or let case null, default take it. Tell forms apart "
     "by glyph.delivery(), which every form has, not by kind. If the glyph can only be the mod's own, end the line "
     "with // java_guard: ok."),
    (re.compile(r"\.button\(\)\s*[=!]=\s*\d"),
     "literal mouse button number. 26.3 renumbered them (left is 1, right is 3), so compare with "
     "InputConstants.MOUSE_BUTTON_LEFT and friends. See 6137f55."),
    (re.compile(r"RenderTypes\.lightning\("),
     "RenderTypes.lightning() writes depth and re-sorts its quads, which flickers as the camera moves. "
     "Use VoidHeartRenderTypes.GLOW. See 27f73ad."),
    (re.compile(r"System\.(nanoTime|currentTimeMillis)\(\)"),
     "wall clock. If this times an animation, fade or glide, use Util.getNanos() or Util.getMillis(): client game "
     "tests run on a virtual clock through Util, and a wall-clock animation falls behind there. Measuring real cost "
     "is fine."),
    (re.compile(r"(?:\bgetGameTime\(\)|\bgameTime)\s*\+\s*(?!\(double\))[\w.()]*(?:[pP]artial|getGameTimeDelta)"),
     "game time added to a partial tick as it is. The sum is a float, which past 8.4 million ticks holds no part of a "
     "tick, so in an old world the animation moves in 20 steps a second or fewer. Use GameClock.looping for what repeats, "
     "GameClock.exact for what is measured from a kept game time, or subtract that time before adding the partial tick."),
    (re.compile(r"addBox\([^()]*,\s*0F?(,\s*[\d.]+F?){0,2}\)"),
     "flat model box drawing all its faces. Entity cutout culls nothing since 26.3, so both faces of a flat box show "
     "in one plane and fight. Pass the one face to keep, such as ModelBoxes.FRONT. MobModelGeometryTest checks this."),
    (re.compile(r"addOrUpdateTransientModifier\("),
     "AttributeInstance.addOrUpdateTransientModifier keeps the old modifier counted under its old operation when the "
     "operation changes, so the attribute stays wrong though getModifiers() looks right. If one id ever changes "
     "operation, removeModifier(id) first, as ArmorWear.set does."),
    (re.compile(r"(\w+)\.getStack\(\)\.copyWithCount\(1\)[\s\S]{0,300}?\b\1\.setStack\(ItemStack\.EMPTY\)"),
     "one item moved, then the whole source emptied. A Shatter Forge output can hold two items, and the Inventory "
     "Inserter lost one of every pair this way. Shrink the source by what was moved instead."),
    (re.compile(r"setInvulnerableTime\(\s*0\s*\)(?![^\n]*java_guard: ok)"),
     "setInvulnerableTime(0) clears Entity.invulnerableTime, the full-invulnerability timer, not "
     "LivingEntity.damageCooldownTime, which hurtServer checks in 26.3: while that cooldown is over 10 ticks a second "
     "hit lands only if it does more than the last. To let a second hit land, clear damageCooldownTime, as "
     "KernacianMess's Twin Cut does. If clearing full invulnerability is meant, end the line with // java_guard: ok."),
    (re.compile(r"(?<!return )\bisInDaedalus\(\)[^;{]{0,80}?(\)|&&|\|\|)[\s\S]{0,200}?DaedalusFence\."),
     "Daedalus fence gated on isInDaedalus(). The Underway and the atelier lie under the districts' floor in the same "
     "dimension, and a fence there stops a mob falling, walking and striking: the Kernacian Mess never walked. Gate it "
     "on VoidMonster.isInDistricts()."),
    (re.compile(r"return\s+\w+Category\.IDENTIFIER\s*;"),
     "REI display reading its category's id. REI marks DisplayCategory client only, and a dedicated server builds the "
     "displays and can't load it, so every one of them failed to fill and no VoidHeart recipe showed. Keep the id on "
     "the display, as AltarRecipeDisplay.CATEGORY."),
    (re.compile(r"\bset(?:States)?\(\s*[A-Z_]+\s*,[^;]*?(?:Blocks\.(?:WAXED_)?(?:IRON|GOLD|COPPER|COAL|LAPIS|REDSTONE|DIAMOND|EMERALD|NETHERITE|RAW_[A-Z]+)_BLOCK\b"
                r"|vanilla\(\s*\"(?:waxed_)?(?:iron|gold|copper|coal|lapis|redstone|diamond|emerald|netherite|raw_[a-z]+)_block\"\s*\))"),
     "storage block of a vanilla resource in a generated palette. It crafts back into ingots, and the Foundry's iron "
     "floors and copper tanks made a mine of every dungeon. Use a block that doesn't turn back into a resource, such as "
     "cut copper or basalt."),
]

CLASS_HEADER = re.compile(r"\b(?:class|interface|enum|record)\s+\w+[^{;]*\{")
BLOCK_ITEM_HEADER = re.compile(r"\bextends\s+(?:\w+\s*\.\s*)*BlockItem\b")
TYPE_ARGUMENTS = re.compile(r"<[^<>]*>")


def extends_block_item(header):
    """Whether a class header names BlockItem, plain or qualified, as its superclass, leaving out bounds such as <T extends BlockItem>"""
    previous = None
    while previous != header:
        previous, header = header, TYPE_ARGUMENTS.sub(" ", header)
    return BLOCK_ITEM_HEADER.search(header) is not None


def own_members(source, start):
    """The text of a class body opened just before start, without the bodies nested in it"""
    depth, kept = 1, []
    for char in source[start:]:
        if char == "{":
            depth += 1
        elif char == "}":
            depth -= 1
            if depth == 0:
                break
        elif depth == 1:
            kept.append(char)
    return "".join(kept)


COMMENT_OR_LITERAL = re.compile(r'//[^\n]*|/\*[\s\S]*?\*/|"""(?:\\[\s\S]|[^\\])*?"""|"(?:\\.|[^"\\\n])*"|\'(?:\\.|[^\'\\\n])*\'')


def blank_comments_and_literals(source):
    """Comments and literals turned to spaces, keeping every other character where it was"""
    return COMMENT_OR_LITERAL.sub(lambda match: re.sub(r"[^\n]", " ", match.group()), source)


def block_items_without_register(source):
    """How many BlockItem subclasses lack the override. Each is checked on its own members, so neither an enclosing nor
    a sibling class's registerBlocks hides it"""
    code = blank_comments_and_literals(source)
    count = 0
    for header in CLASS_HEADER.finditer(code):
        line_end = source.find("\n", header.start())
        line = source[header.start():line_end if line_end >= 0 else len(source)]
        if not extends_block_item(header.group()) or "java_guard: ok" in line:
            continue
        if not re.search(r"\bvoid\s+registerBlocks\s*\(", own_members(code, header.end())):
            count += 1
    return count


GOAL_HEADER = re.compile(r"\bclass\s+\w+[^{;]*?\bextends\s+(?:\w+\s*\.\s*)*Goal\b[^{;]*\{")
EVERY_TICK = re.compile(r"\bboolean\s+requiresUpdateEveryTick\s*\(\s*\)\s*\{\s*return\s+true\s*;")
TICK_OPEN = re.compile(r"\bvoid\s+tick\s*\(\s*\)\s*\{")


def body(source, start):
    """The text of a block opened just before start, nested blocks included"""
    depth = 1
    for index in range(start, len(source)):
        if source[index] == "{":
            depth += 1
        elif source[index] == "}":
            depth -= 1
            if depth == 0:
                return source[start:index]
    return source[start:]


def opens_with_guard(code):
    """Whether a method body's first statement is an if whose statement is a bare return"""
    match = re.match(r"\s*if\s*\(", code)
    if not match:
        return False
    depth, index = 1, match.end()
    while index < len(code) and depth:
        depth += {"(": 1, ")": -1}.get(code[index], 0)
        index += 1
    # A null check alone lets the extra tick act on a target already dead, so it doesn't count as a guard
    only_null = re.fullmatch(r"\s*[\w.()]+\s*==\s*null\s*", code[match.end():index - 1])
    return not only_null and re.match(r"\s*(?:\{\s*)?return\s*;", code[index:]) is not None


def unguarded_every_tick_goals(source):
    """How many goals ticked every tick open tick() with anything but a guard. Between the checks that would stop it, the
    goal selector still ticks such a goal, so a tick() that steps a move on from where it ended starts it again"""
    code = blank_comments_and_literals(source)
    count = 0
    for header in GOAL_HEADER.finditer(code):
        members = body(code, header.end())
        tick = TICK_OPEN.search(members)
        if not EVERY_TICK.search(members) or not tick:
            continue
        line_start = source.rfind("\n", 0, header.end() + tick.start()) + 1
        line_end = source.find("\n", header.end() + tick.start())
        if "java_guard: ok" in source[line_start:line_end if line_end >= 0 else len(source)]:
            continue
        if not opens_with_guard(body(code, header.end() + tick.end())):
            count += 1
    return count


def added(check, tool_input, text, after):
    """Whether the edit brought in a problem the file-wide check counts. An Edit is compared with the file before it,
    rebuilt by putting its new string back to the old one; a deletion, which leaves nothing to find, counts when what
    it removed names BlockItem or registerBlocks; a whole-file Write counts any"""
    old, new = tool_input.get("old_string"), tool_input.get("new_string")
    if old is None or new is None:
        return check(after) > 0
    if new and new in after:
        if tool_input.get("replace_all"):
            return check(after) > check(after.replace(new, old))
        # Where the new string occurs more than once, any of them may be the edit: it counts if putting any one back
        # gives fewer
        starts = [match.start() for match in re.finditer(re.escape(new), after)]
        return any(check(after) > check(after[:start] + old + after[start + len(new):]) for start in starts)
    touched = text + old
    if check is block_items_without_register:
        return ("BlockItem" in touched or "registerBlocks" in touched) and check(after) > 0
    # A goal's guard taken out leaves only its if and return in what was removed
    return (any(word in touched for word in ("tick", "requiresUpdateEveryTick", "Goal")) or re.search(r"\bif\b[\s\S]*\breturn\b", old)) \
        and check(after) > 0


# Rules about a whole class, counted on the file as it stands after any edit and as it stood before, since an edit
# to one part of a class, such as removing an override or a word of its superclass, doesn't show the rest of it. One
# is reported when the edit adds to its count, so editing a file that already had one, such as a block's only item,
# doesn't report it
FILE_WIDE_BUGS = [
    (unguarded_every_tick_goals,
     "goal ticked every tick whose tick() doesn't open with a guard. On every other tick the goal selector ticks running "
     "goals that ask for it without first asking canContinueToUse(), so tick() runs once more after its move ended: "
     "stepping a counter on from 0 starts the move again past its cooldown, and it can chain for good, as the Dragoon's "
     "kick and the Boulder's slam did. Open tick() with a guard such as if (kickTicks() == 0) return; or "
     "if (!canContinueToUse()) return;. If an extra tick is harmless, end the tick() line with // java_guard: ok."),
    (block_items_without_register,
     "BlockItem subclass without registerBlocks. Every BlockItem registers itself as its block's item, so a second "
     "item for a block that already has one, such as a filled or upgraded variant, takes over block.asItem() and "
     "new ItemStack(block): recipes, datagen and tests then get the variant. Boundless columns and coalesced "
     "essences both did. Override registerBlocks to do nothing, or, if it is the block's only item, end the class "
     "line with // java_guard: ok."),
]


def main():
    payload = json.loads(sys.stdin.buffer.read().decode("utf-8"))
    tool_input = payload.get("tool_input", {})
    if not str(tool_input.get("file_path", "")).endswith(".java"):
        return 0

    # Only the new text is checked, so editing near an old problem doesn't report it
    text = tool_input.get("new_string") or tool_input.get("content") or ""
    problems = [message for pattern, message in KNOWN_BUGS if pattern.search(text)]
    try:
        with open(tool_input["file_path"], encoding="utf-8") as source:
            whole = source.read()
    except OSError:
        whole = text
    problems += [message for check, message in FILE_WIDE_BUGS if added(check, tool_input, text, whole)]
    if not problems:
        return 0

    print(tool_input["file_path"] + ":", file=sys.stderr)
    for problem in problems:
        print("- " + problem, file=sys.stderr)
    return 2


if __name__ == "__main__":
    sys.exit(main())
