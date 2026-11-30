"""Checks java_guard.py's file-wide BlockItem rule on hand-written classes and edits. Run with python .claude/hooks/java_guard_test.py"""
import importlib.util
import json
import pathlib
import subprocess
import sys
import tempfile

HOOK = pathlib.Path(__file__).with_name("java_guard.py")
spec = importlib.util.spec_from_file_location("java_guard", HOOK)
guard = importlib.util.module_from_spec(spec)
spec.loader.exec_module(guard)

# Classes, and whether one lacks the override
CLASSES = {
    "plain": ("class V extends BlockItem {\n}\n", True),
    "qualified": ("class V extends net.minecraft.world.item.BlockItem {\n}\n", True),
    "generic bound": ("class Holder<T extends BlockItem> {\n}\n", False),
    "bound then superclass": ("class Holder<T extends Map<K, BlockItem>> extends BlockItem {\n}\n", True),
    "enclosing override": ("class Outer {\n void registerBlocks(Map m) { }\n static class A extends BlockItem {\n void x() { if (y) { } }\n }\n}\n", True),
    "sibling override": ("class A extends BlockItem {\n}\nclass B extends Item {\n void registerBlocks(Map m) {}\n}\n", True),
    "own override": ("class A extends BlockItem {\n public void registerBlocks(Map m, Item i) { }\n}\n", False),
    "only item": ("class A extends BlockItem // java_guard: ok\n{\n}\n", False),
    "brace in a comment": ("class Outer {\n static class V extends BlockItem {\n // {\n }\n void registerBlocks(Map m, Item i) {}\n}\n", True),
    "brace in a string": ("class Outer {\n static class V extends BlockItem {\n String s = \"{\"; char c = '{';\n }\n void registerBlocks(Map m) {}\n}\n", True),
    "override in a text block": ('class V extends BlockItem {\n String e = """\n \\"""\n void registerBlocks() {}\n """;\n}\n', True),
}

# Edits, as the file after them, the tool's input and the exit code expected
EDITS = [
    ("write a qualified subclass", CLASSES["qualified"][0], {"content": CLASSES["qualified"][0]}, 2),
    ("write a generic bound", CLASSES["generic bound"][0], {"content": CLASSES["generic bound"][0]}, 0),
    ("Item to BlockItem", "class V extends BlockItem {\n}\n", {"old_string": "Item {", "new_string": "BlockItem {"}, 2),
    ("override replaced", "class V extends BlockItem {\n void x() {}\n}\n", {"old_string": "void registerBlocks(Map m) {}", "new_string": "void x() {}"}, 2),
    ("override deleted", "class V extends BlockItem {\n}\n", {"old_string": "  void registerBlocks(Map m) {}\n", "new_string": ""}, 2),
    ("a later class after an earlier BlockItem", "class A extends BlockItem {\n void registerBlocks(Map m) {}\n}\nclass B extends BlockItem {\n}\n",
     {"old_string": "extends Item", "new_string": "extends BlockItem"}, 2),
    ("an earlier class before a later BlockItem", "class B extends BlockItem {\n}\nclass A extends BlockItem {\n void registerBlocks(Map m) {}\n}\n",
     {"old_string": "extends Item", "new_string": "extends BlockItem"}, 2),
    ("edit elsewhere in an only item", "class V extends BlockItem {\n void y() {}\n}\n", {"old_string": "void x() {}", "new_string": "void y() {}"}, 0),
    ("delete elsewhere in an only item", "class V extends BlockItem {\n}\n", {"old_string": "  int unused;\n", "new_string": ""}, 0),
]


def main():
    failures = []
    for name, (source, lacking) in CLASSES.items():
        if (guard.block_items_without_register(source) > 0) != lacking:
            failures.append("class: " + name)
    with tempfile.TemporaryDirectory() as scratch:
        path = pathlib.Path(scratch) / "Case.java"
        for name, after, edit, expected in EDITS:
            path.write_text(after, encoding="utf-8")
            payload = json.dumps({"tool_input": dict(edit, file_path=str(path))}).encode()
            code = subprocess.run([sys.executable, str(HOOK)], input=payload, capture_output=True).returncode
            if code != expected:
                failures.append("edit: %s exited %d, expected %d" % (name, code, expected))
    for failure in failures:
        print("FAIL " + failure)
    print("%d of %d passed" % (len(CLASSES) + len(EDITS) - len(failures), len(CLASSES) + len(EDITS)))
    return 1 if failures else 0


if __name__ == "__main__":
    sys.exit(main())
