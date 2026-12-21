#!/usr/bin/env python3
"""Turn vanilla shading back on for Rainbow's Foliage (vanilla edition) v2.2.

Every leaf in the pack is built from tilted planes whose template models set "shade": false, so without
shaders every plane is drawn at full brightness and the undersides of trees are as bright as the tops.
This copies the pack and sets "shade": true in those templates; nothing else changes.

usage: python3 patch_rainbows_foliage.py rainbows-foliage-vanilla-edition-v2.2.zip [output.zip]
"""
import re
import sys
import zipfile


def main():
    if len(sys.argv) < 2:
        sys.exit(__doc__)
    src = sys.argv[1]
    dst = sys.argv[2] if len(sys.argv) > 2 else src.replace(".zip", "") + "-shaded.zip"
    changed = 0
    with zipfile.ZipFile(src) as zi, zipfile.ZipFile(dst, "w", zipfile.ZIP_DEFLATED) as zo:
        for info in zi.infolist():
            data = zi.read(info.filename)
            if "/template_leaves" in info.filename and info.filename.endswith(".json"):
                new = re.sub(rb'"shade"\s*:\s*false', b'"shade": true', data)
                changed += new != data
                data = new
            elif info.filename == "pack.mcmeta":
                data = data.replace(b"vanilla edition", b"vanilla edition (shaded)")
            zo.writestr(info, data)
    print(f"patched {changed} template models -> {dst}")


if __name__ == "__main__":
    main()
