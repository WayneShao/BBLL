#!/usr/bin/env python3
"""Stage ``src/tvcore/res`` into a resource tree that AGP can merge.

Why a staged tree exists
------------------------
``src/tvcore/res`` is the canonical standalone AAPT2 baseline.  It was rebuilt
from a shipped APK, so two things in it cannot be handed to AGP unchanged:

* ``values/public.xml`` pins 6,531 resource ids of the original APK.  AGP
  allocates ids itself for the application and every library, and a pinned
  table from a different dependency set is not a valid input.
* ``values/attrs.xml`` re-declares attributes that the resolved AARs also
  declare.  AAPT2 tolerates a *weak* duplicate (an ``<attr>`` with no format and
  no ``enum``/``flag`` children) but not two *strong* definitions of the same
  name.  The dump's declarations are also not faithful: many of its
  ``enum``/``flag`` symbol sets differ from the Material/AppCompat originals.
  The AAR is the owner of an attribute it defines, so the app declaration is
  dropped and the library definition (and its symbols) wins.

Everything else is copied byte-for-byte, except for the library-owned
duplicates described below: app-only attributes (``yt_*``), the app's own
``declare-styleable``, app-only layouts, drawables, mipmaps, fonts and raw
files, every ``values-*`` configuration bucket and every DPI bucket.  The
canonical tree stays the source of truth for ``tools/compile_tv_resources.py``;
this output is a generated, derived view.

Ownership rules
---------------
An app ``<attr>`` is dropped only when a library *defines* the same name
strongly (it has a ``format`` or at least one ``enum``/``flag`` child).  A
library that merely references an attribute inside a ``declare-styleable`` does
not own it and does not cause a drop, because a weak library declaration and a
strong app declaration coexist.  Nested ``<attr>`` references inside the app's
own ``declare-styleable`` are never touched.

The dump also contains complete copies of library *styles* and library
*resource files*.  AGP merges the AAR originals, so an identical app copy is a
duplicate definition that shadows the library and can make lint see parent
cycles between two spellings of the same style (``Base.V14.*`` in
``values-v24``/``values-hdpi``) or a configuration-only fork with no base
resource (``layout-land/material_clock_period_toggle_land.xml``).  Therefore:

* an app ``<style>`` is dropped when the library defines the same name in the
  same configuration bucket and the app declaration is *covered* by every
  library definition: same parent and no app item that the library lacks or
  spells differently.  This covers exact copies and lossy copies that only
  lost items; a style that adds or changes an item is an app override and is
  kept.
* a non-``values`` app resource file is dropped when every library that ships
  the same relative path has semantically the same file (XML compared without
  comments, whitespace, attribute order or ``tools:`` build-time attributes;
  binaries compared byte-for-byte).  A file that differs is kept as an app
  override.

Configuration buckets are matched with redundant ``-v1``..``-v4`` qualifiers
ignored, so the dump's ``values-hdpi`` copy is recognised as the library's
``values-hdpi-v4`` definition.  A configuration-specific app copy is compared
with the library's same bucket and falls back to the library base bucket; it is
never compared with an unrelated bucket.

AGP uses non-transitive R classes, so the app's ``R`` only exposes resources
declared in this tree.  A duplicate is therefore kept when the app's own
Java/Kotlin references it (``R.layout.x``, ``R.style.X``, or an ``R.id`` the
file declares): dropping it would delete the R symbol and break compilation.
The source roots are read as siblings of ``--src`` (``src/tvcore/java`` and
``src/tvcore/kotlin`` for the canonical tree).

A default-configuration file is also kept when a configuration-specific
sibling of the same resource name survives as a real app override.  Lint's
``MissingDefaultResource`` only sees app declarations, so dropping the default
while the override stays is a fatal error even though the AAR supplies it.

Usage
-----
    python tools/stage_app_resources.py --out-dir out/app-res \
        --library-res-file app/build/intermediates/source_set_path_map/tvDebug/\
mapTvDebugSourceSetPaths/file-map.txt

    python tools/stage_app_resources.py --out-dir out/app-res \
        --library-res C:/.../transformed/material-1.12.0/res \
        --library-res C:/.../transformed/appcompat-1.7.0/res

    python tools/stage_app_resources.py --out-dir out/app-res --check ...

``--library-res-file`` accepts Gradle's ``file-map.txt`` (``<name> <path>`` per
line).  Only extracted AAR resource directories are taken from it: a path whose
last component is ``res`` below a ``transformed`` cache directory.  The map also
lists the app's own resource dirs, generated resource dirs and intermediate
merged directories; those must never be treated as library owners, so they are
filtered out structurally, not by a list of names.  Explicit ``--library-res``
directories are always used as given.

The output directory is owned by this tool.  A non-empty directory without the
sibling ``<out>.stage.json`` marker is refused unless ``--force`` is given, so a
mistyped path cannot delete the canonical tree.  ``--check`` stages into a
temporary directory and compares the result with ``--out-dir`` without writing
anything, exiting non-zero on drift.
"""

from __future__ import annotations

import argparse
import hashlib
import json
import os
import re
import shutil
import sys
import tempfile
import xml.etree.ElementTree as ET
import xml.parsers.expat

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
MARKER_SUFFIX = ".stage.json"


class StageError(Exception):
    """A staging input or destination is not safe to use."""


def local_name(tag):
    """ElementTree expands namespaces; the resource tags are unqualified."""
    return tag.rsplit("}", 1)[-1]


def normalize_format(value):
    """``reference|color`` and ``color|reference`` are the same declaration."""
    if not value:
        return ""
    return "|".join(sorted({part.strip() for part in value.split("|")
                            if part.strip()}))


def attr_fingerprint(element):
    """``(format, ((enum|flag, name, value), ...))`` for an ``<attr>``."""
    children = tuple(sorted(
        (local_name(child.tag), child.get("name") or "", child.get("value") or "")
        for child in element
        if local_name(child.tag) in ("enum", "flag")))
    return (normalize_format(element.get("format")), children)


def is_strong(element):
    """A declaration defines the attribute; a bare reference does not."""
    return bool(normalize_format(element.get("format"))) or any(
        local_name(child.tag) in ("enum", "flag") for child in element)


def attr_definitions(paths):
    """Map attr name -> set of strong fingerprints across ``paths``."""
    definitions = {}
    for path in paths:
        try:
            root = ET.parse(path).getroot()
        except ET.ParseError as exc:
            raise StageError("%s is not well-formed XML: %s" % (path, exc))
        for element in root.iter():
            if local_name(element.tag) != "attr" or not element.get("name"):
                continue
            if not is_strong(element):
                continue
            definitions.setdefault(element.get("name"), set()).add(
                attr_fingerprint(element))
    return definitions


VERSION_QUALIFIER = re.compile(r"^v\d+$")
TOOLS_NS = "http://schemas.android.com/tools"
DIMENSION = re.compile(r"^(-?\d*\.?\d+)(dp|dip|sp|px|pt|in|mm|%|%p)?$")
COLOR = re.compile(r"^#([0-9a-fA-F]{3,8})$")


def normalize_color(value):
    """Canonicalise the colour spellings AAPT2 resolves identically.

    ``#RGB``/``#ARGB`` are expanded, ``#RRGGBB`` gains an opaque alpha and the
    dump's 7-digit ``#ARRGGBB`` is completed.  A fully opaque colour is emitted
    without its alpha channel so ``#ffffffff`` and ``#ffffff`` compare equal.
    """
    match = COLOR.match(value)
    if not match:
        return value
    digits = match.group(1).lower()
    if len(digits) == 3:
        digits = "f" + "".join(ch * 2 for ch in digits)
    elif len(digits) == 4:
        digits = "".join(ch * 2 for ch in digits)
    elif len(digits) == 6:
        digits = "ff" + digits
    elif len(digits) == 7:
        digits = "f" + digits
    elif len(digits) != 8:
        return value
    if digits.startswith("ff"):
        return "#" + digits[2:]
    return "#" + digits


def normalize_value(value):
    """Fold only spellings that AAPT2 resolves to the same value.

    ``@+id``/``@id``, ``?attr/``/``?``, ``dip``/``dp``, numeric formatting,
    flag order, colour notation and ``fill_parent``/``match_parent``.
    """
    value = (value or "").strip()
    value = re.sub(r"@\+id/", "@id/", value)
    if value.startswith("?android:attr/"):
        value = "?android:" + value[len("?android:attr/"):]
    elif value.startswith("?attr/"):
        value = "?" + value[len("?attr/"):]
    value = normalize_color(value)
    if value == "fill_parent":
        return "match_parent"
    match = DIMENSION.match(value)
    if match:
        number = float(match.group(1))
        number = int(number) if number == int(number) else number
        unit = match.group(2) or ""
        if unit == "dip":
            unit = "dp"
        return "%s%s" % (number, unit)
    if "|" in value:
        return "|".join(sorted({part.strip() for part in value.split("|")
                                if part.strip()}))
    return value


def normalize_attribute(name, value):
    """Normalise an XML attribute value; ``name`` is kept for call symmetry."""
    del name
    return normalize_value(value)


def normalize_parent(value):
    """``@style/X``, ``@android:style/X`` and bare ``X`` are the same parent."""
    if value is None:
        return None
    value = value.strip()
    if value.startswith("@style/"):
        value = value[len("@style/"):]
    elif value.startswith("@android:style/"):
        value = "android:" + value[len("@android:style/"):]
    elif value.startswith("@android:"):
        value = "android:" + value[len("@android:"):]
    return value


def parse_styles(path):
    """Map style name -> (effective parent, {item name: raw value}).

    A style without an explicit ``parent`` inherits from the dot-prefix of its
    own name, so ``A.B`` implicitly parents ``A``.  Both the app copy and the
    library copy use the same name, which makes the implicit spelling and an
    explicit ``parent="A"`` comparable.
    """
    styles = {}
    root = ET.parse(path).getroot()
    for element in root:
        if local_name(element.tag) != "style" or not element.get("name"):
            continue
        name = element.get("name")
        parent = normalize_parent(element.get("parent"))
        if parent is None and "." in name:
            parent = name.rsplit(".", 1)[0]
        items = {}
        for child in element:
            if local_name(child.tag) == "item" and child.get("name"):
                items[child.get("name")] = (child.text or "").strip()
        styles[name] = (parent, items)
    return styles


def values_bucket(dirname):
    """``values`` -> ``""``; ``values-hdpi-v4`` -> ``"hdpi"``.

    Version qualifiers are dropped because the dump's ``values-vNN`` buckets are
    reconstructions of the final APK, not the library's own buckets.
    """
    return "-".join(part for part in dirname.split("-")[1:]
                    if not VERSION_QUALIFIER.match(part))


def style_covers(app_style, library_style):
    """True when the library declaration is a superset with equal values."""
    app_parent, app_items = app_style
    library_parent, library_items = library_style
    if app_parent != library_parent:
        return False
    for name, value in app_items.items():
        if name not in library_items:
            return False
        if normalize_value(value) != normalize_value(library_items[name]):
            return False
    return True


def split_tag(tag):
    if tag.startswith("{"):
        uri, local = tag[1:].split("}", 1)
        return uri, local
    return "", tag


def canonical_xml(path):
    """Comment/whitespace/attribute-order-insensitive XML identity.

    ``tools:`` attributes are build-time only and are ignored.  Child order is
    preserved because layouts depend on it.
    """
    def element(node):
        uri, local = split_tag(node.tag)
        attributes = []
        for key, value in node.attrib.items():
            attribute_uri, attribute_local = split_tag(key)
            if attribute_uri == TOOLS_NS:
                continue
            attributes.append((attribute_uri, attribute_local,
                               normalize_attribute(attribute_local, value)))
        attributes.sort()
        return (uri, local, tuple(attributes), (node.text or "").strip(),
                tuple(element(child) for child in node))

    return element(ET.parse(path).getroot())


def declared_ids(path):
    """Resource ids a file *creates* with ``@+id/``.

    Dropping an app file must not remove the only declaration of an id, so a
    file is only treated as a duplicate when the library copy declares at least
    the same ids.
    """
    ids = set()
    for element in ET.parse(path).getroot().iter():
        for value in element.attrib.values():
            ids.update(re.findall(r"@\+id/([A-Za-z0-9_.]+)", value))
    return ids


def files_equivalent(app_path, library_path, relative):
    """Semantic equality for a shared non-``values`` resource path.

    ``raw/`` payloads are opaque, so they are compared byte-for-byte; compiled
    resource XML is compared structurally.  An app file that declares an id the
    library copy does not declare is kept, because the declaration would
    disappear with it.
    """
    if relative.lower().endswith(".xml") and not relative.startswith("raw/"):
        try:
            if not declared_ids(app_path) <= declared_ids(library_path):
                return False
            return canonical_xml(app_path) == canonical_xml(library_path)
        except ET.ParseError:
            return False
    with open(app_path, "rb") as left, open(library_path, "rb") as right:
        return left.read() == right.read()


def is_aar_resource_dir(path):
    """True for a Gradle transform's extracted ``.../transformed/<aar>/res``."""
    parts = os.path.normpath(path).split(os.sep)
    return len(parts) >= 3 and parts[-1] == "res" and "transformed" in parts


def library_dirs_from_file_maps(file_maps, source_dir):
    """Library res dirs recorded in Gradle ``file-map.txt`` files.

    App source dirs, generated dirs and intermediate merge dirs are skipped by
    shape (also see ``is_aar_resource_dir``); the configured source directory is
    excluded explicitly in case it sits in a transform-shaped path.
    """
    source_real = os.path.realpath(source_dir)
    dirs = []
    for file_map in file_maps:
        if not os.path.isfile(file_map):
            raise StageError("library file map does not exist: %s" % file_map)
        with open(file_map, encoding="utf-8", errors="replace") as handle:
            for line in handle:
                parts = line.strip().split(None, 1)
                if len(parts) != 2:
                    continue
                path = parts[1].strip()
                if not os.path.isdir(path) or not is_aar_resource_dir(path):
                    continue
                if os.path.realpath(path) == source_real:
                    continue
                dirs.append(os.path.abspath(path))
    return sorted(set(dirs))


def resolve_library_dirs(args, source_dir):
    dirs = []
    for path in args.library_res or []:
        if not os.path.isdir(path):
            raise StageError("--library-res is not a directory: %s" % path)
        dirs.append(os.path.abspath(path))
    dirs.extend(library_dirs_from_file_maps(args.library_res_file or [],
                                            source_dir))
    if not dirs:
        raise StageError(
            "no library resources given: pass --library-res DIR or "
            "--library-res-file FILE so the tool knows which attributes the "
            "AARs own")
    return sorted(set(dirs))


def library_resources(dirs):
    """Relative path -> ``[(library label, absolute path)]`` for every AAR file."""
    index = {}
    for directory in dirs:
        label = os.path.basename(os.path.dirname(directory)) or directory
        for root, _dirnames, filenames in os.walk(directory):
            for filename in filenames:
                path = os.path.join(root, filename)
                relative = os.path.relpath(path, directory).replace(os.sep, "/")
                index.setdefault(relative, []).append((label, path))
    return index


def values_resource_files(index):
    return [path for relative, entries in index.items()
            if relative.split("/")[0].startswith("values")
            and relative.endswith(".xml")
            for _label, path in entries]


def library_styles(index):
    """``(bucket, name)`` -> definitions, plus the plain ``values`` definitions.

    Every definition is kept so a drop can require that *all* library copies
    agree; otherwise removing the app copy could change which library
    definition wins.
    """
    by_bucket = {}
    base = {}
    for relative, entries in index.items():
        parts = relative.split("/")
        if (len(parts) != 2 or not parts[0].startswith("values")
                or not parts[1].endswith(".xml")):
            continue
        dirname = parts[0]
        bucket = values_bucket(dirname)
        for label, path in entries:
            try:
                declarations = parse_styles(path)
            except ET.ParseError:
                continue
            for name, style in declarations.items():
                definition = (label, dirname, style)
                by_bucket.setdefault((bucket, name), []).append(definition)
                if dirname == "values":
                    base.setdefault(name, []).append(definition)
    return by_bucket, base


def style_candidates(by_bucket, base, dirname, name):
    """Library declarations that can apply where this app declaration applies.

    A bucket-specific app style is compared with the library's same bucket and
    falls back to the library base.  A plain ``values`` app style is compared
    only with the library's plain ``values`` definition, so a library-only
    ``values-vNN`` style can never make a base declaration disappear.  A
    version-only app bucket (``values-v24``) is compared with every library
    definition in the base bucket, which is conservative but cannot drop a
    declaration the library does not cover at every API level it applies to.
    """
    bucket = values_bucket(dirname)
    if bucket:
        return by_bucket.get((bucket, name), []) or base.get(name, [])
    if dirname == "values":
        return base.get(name, [])
    return by_bucket.get(("", name), [])


def relative_path(source_dir, path):
    return os.path.relpath(path, source_dir).replace(os.sep, "/")


R_REFERENCE = re.compile(r"\bR\.([a-z_]+)\.([A-Za-z0-9_]+)")


def app_references(source_dir):
    """``(type, name)`` pairs the app's own Java/Kotlin compiles against.

    AGP uses non-transitive R classes, so ``com.xx.blbl.R`` only exposes
    resources declared in the app tree.  A library duplicate that app code
    references therefore cannot be dropped even when the library copy is
    identical: the R symbol would disappear with the file.  The canonical
    source roots are siblings of the resource tree (``src/tvcore/java`` and
    ``src/tvcore/kotlin``).
    """
    root = os.path.dirname(source_dir)
    references = set()
    for name in ("java", "kotlin"):
        base = os.path.join(root, name)
        for directory, _dirnames, filenames in os.walk(base):
            for filename in filenames:
                if not filename.endswith((".java", ".kt")):
                    continue
                path = os.path.join(directory, filename)
                with open(path, encoding="utf-8", errors="replace") as handle:
                    references.update(R_REFERENCE.findall(handle.read()))
    return references


def resource_stem(filename):
    """``foo.9.png`` -> ``foo``; ``bar.xml`` -> ``bar``."""
    stem = os.path.splitext(filename)[0]
    if stem.endswith(".9"):
        stem = stem[:-2]
    return stem


def plan_style_drops(source_dir, by_bucket, base, references):
    """Per-file style names that the library fully covers.

    A style is dropped only when *every* library declaration that can apply in
    that configuration covers it, so removing the app copy cannot change which
    library definition wins.  A style that adds or changes an item stays as an
    app override, and a style the app code references through ``R.style`` stays
    so its R symbol survives.
    """
    drops = {}
    overrides = {}
    for path in app_values_files(source_dir):
        relative = relative_path(source_dir, path)
        dirname = os.path.basename(os.path.dirname(path))
        try:
            declarations = parse_styles(path)
        except ET.ParseError as exc:
            raise StageError("%s is not well-formed XML: %s" % (path, exc))
        for name, style in declarations.items():
            if ("style", name.replace(".", "_")) in references:
                continue
            candidates = style_candidates(by_bucket, base, dirname, name)
            if not candidates:
                continue
            if all(style_covers(style, definition[2])
                   for definition in candidates):
                drops.setdefault(relative, []).append(name)
            else:
                overrides.setdefault(relative, []).append(name)
    return ({path: sorted(names) for path, names in drops.items()},
            {path: sorted(names) for path, names in overrides.items()})


def resource_type(relative):
    """``layout-land/foo.xml`` -> ``layout``; resource types never contain '-'."""
    return relative.split("/")[0].split("-")[0]


def resource_family(relative):
    """``layout-land/foo.xml`` -> ``("layout", "foo")``.

    Every configuration of one resource name shares a family; lint's
    ``MissingDefaultResource`` is about that family, not one file.
    """
    return resource_type(relative), resource_stem(relative.split("/")[-1])


def is_base_resource(relative):
    """True for the default-configuration file, ``layout/foo.xml``."""
    return relative.count("/") == 1


def app_resource_files(source_dir):
    """Relative paths of every non-``values`` file in the app tree."""
    files = []
    for name in sorted(os.listdir(source_dir)):
        directory = os.path.join(source_dir, name)
        if not os.path.isdir(directory) or name.startswith("values"):
            continue
        for root, _dirnames, filenames in os.walk(directory):
            for filename in filenames:
                files.append(relative_path(source_dir,
                                           os.path.join(root, filename)))
    return files


def plan_file_drops(source_dir, index, references):
    """Relative non-``values`` paths whose library copies are all equivalent.

    A file is kept when app code references its resource name (including ids it
    declares), because non-transitive R classes would lose the symbol.

    A base file is also kept when any configuration-specific sibling of the
    same resource name survives as a real app override.  Lint rejects a
    qualified layout/color with no default declaration (the library's copy is
    not visible to that check), and a qualified override without a base is
    fragile anyway; the base duplicate is the app's declaration of the family.
    """
    referenced_ids = {name for kind, name in references if kind == "id"}
    drops = []
    for relative, entries in sorted(index.items()):
        if relative.split("/")[0].startswith("values"):
            continue
        app_path = os.path.join(source_dir, relative.replace("/", os.sep))
        if not os.path.isfile(app_path):
            continue
        if resource_family(relative) in references:
            continue
        if relative.lower().endswith(".xml"):
            try:
                if declared_ids(app_path) & referenced_ids:
                    continue
            except ET.ParseError:
                continue
        if all(files_equivalent(app_path, path, relative)
               for _label, path in entries):
            drops.append(relative)

    dropped = set(drops)
    surviving = {resource_family(relative)
                 for relative in app_resource_files(source_dir)
                 if relative not in dropped}
    return [relative for relative in drops
            if not (is_base_resource(relative)
                    and resource_family(relative) in surviving)]


def app_values_files(source_dir):
    files = []
    for name in sorted(os.listdir(source_dir)):
        values_dir = os.path.join(source_dir, name)
        if not os.path.isdir(values_dir) or not name.startswith("values"):
            continue
        for entry in sorted(os.listdir(values_dir)):
            path = os.path.join(values_dir, entry)
            if entry.endswith(".xml") and os.path.isfile(path):
                files.append(path)
    return files


def top_level_element_spans(path, element_tag):
    """Byte spans and names of direct ``<resources><TAG>`` children.

    Expat reports byte offsets, so removals are exact even though the file is
    mostly a hand-reconstructed dump: comments, whitespace and every other
    element stay byte-identical.  Nested elements (``<attr>`` inside a
    ``declare-styleable``, ``<item>`` inside a ``<style>``) are at depth 3 and
    are deliberately not reported.
    """
    with open(path, "rb") as handle:
        data = handle.read()
    parser = xml.parsers.expat.ParserCreate()
    depth = 0
    pending = []
    spans = []

    def start(tag, attrs):
        nonlocal depth
        depth += 1
        if depth == 2 and tag == element_tag and attrs.get("name"):
            pending.append((parser.CurrentByteIndex, attrs["name"]))

    def end(tag):
        nonlocal depth
        if depth == 2 and tag == element_tag and pending:
            begin, name = pending.pop()
            index = parser.CurrentByteIndex
            if data[max(0, index - 2):index] == b"/>":
                finish = index
            elif data[index:index + 2] == b"</":
                finish = data.index(b">", index) + 1
            else:  # expat points just past the end of a self-closing tag
                finish = index
            spans.append((begin, finish, name))
        depth -= 1

    parser.StartElementHandler = start
    parser.EndElementHandler = end
    try:
        parser.Parse(data, True)
    except xml.parsers.expat.ExpatError as exc:
        raise StageError("%s is not well-formed XML: %s" % (path, exc))
    return data, spans


def top_level_attr_spans(path):
    return top_level_element_spans(path, "attr")


def _own_line_bounds(data, begin, finish):
    """Widen a span to its whole line when nothing else shares that line."""
    line_start = data.rfind(b"\n", 0, begin) + 1
    if data[line_start:begin].strip(b" \t\r"):
        return begin, finish
    newline = data.find(b"\n", finish)
    line_end = len(data) if newline < 0 else newline + 1
    if data[finish:line_end].strip(b" \t\r\n"):
        return begin, finish
    return line_start, line_end


def strip_owned_elements(data, spans, owned):
    """Remove the given top-level declarations, leaving all other bytes alone."""
    removed = []
    for begin, finish, name in sorted(spans, reverse=True):
        if name not in owned:
            continue
        begin, finish = _own_line_bounds(data, begin, finish)
        data = data[:begin] + data[finish:]
        removed.append(name)
    return data, removed


def tree_hashes(root):
    """Relative path -> SHA-256 for a byte-exact tree comparison."""
    hashes = {}
    for directory, _, filenames in os.walk(root):
        for filename in filenames:
            path = os.path.join(directory, filename)
            relative = os.path.relpath(path, root).replace(os.sep, "/")
            with open(path, "rb") as handle:
                hashes[relative] = hashlib.sha256(handle.read()).hexdigest()
    return hashes


def display_path(path):
    """Project-relative when on the same drive, absolute otherwise."""
    try:
        relative = os.path.relpath(path, ROOT)
    except ValueError:
        return os.path.abspath(path).replace(os.sep, "/")
    if relative.startswith(".."):
        return os.path.abspath(path).replace(os.sep, "/")
    return relative.replace(os.sep, "/")


def prepare_destination(destination, force):
    marker = destination + MARKER_SUFFIX
    if not os.path.exists(destination):
        return
    if not os.path.isdir(destination):
        raise StageError("--out-dir exists and is not a directory: %s"
                         % destination)
    if not os.listdir(destination):
        os.rmdir(destination)
        return
    if not os.path.isfile(marker) and not force:
        raise StageError(
            "--out-dir is not empty and is not owned by this tool (no %s); "
            "pass --force only if you are sure: %s"
            % (os.path.basename(marker), destination))
    shutil.rmtree(destination)


def stage(source_dir, destination, owned, dropped_public, style_drops,
          file_drops):
    """Copy the canonical tree and rewrite only the owned declarations."""
    shutil.copytree(source_dir, destination)

    for relative in dropped_public:
        path = os.path.join(destination, relative)
        if os.path.isfile(path):
            os.remove(path)

    removed = []
    for path in app_values_files(destination):
        data, spans = top_level_attr_spans(path)
        if not spans:
            continue
        new_data, names = strip_owned_elements(data, spans, owned)
        if names:
            with open(path, "wb") as handle:
                handle.write(new_data)
            removed.extend(names)

    dropped_styles = {}
    for relative, names in sorted(style_drops.items()):
        path = os.path.join(destination, relative.replace("/", os.sep))
        data, spans = top_level_element_spans(path, "style")
        new_data, stripped = strip_owned_elements(data, spans, set(names))
        if stripped:
            with open(path, "wb") as handle:
                handle.write(new_data)
            dropped_styles[relative] = sorted(stripped)

    for relative in file_drops:
        path = os.path.join(destination, relative.replace("/", os.sep))
        if os.path.isfile(path):
            os.remove(path)

    kept = []
    for path in app_values_files(destination):
        for _begin, _finish, name in top_level_attr_spans(path)[1]:
            kept.append(name)
    return removed, kept, dropped_styles


def check(source_dir, destination, owned, dropped_public, style_drops,
          file_drops):
    """Stage into a temporary directory and compare, writing nothing."""
    if not os.path.isdir(destination):
        return ["--out-dir does not exist: %s" % destination]
    with tempfile.TemporaryDirectory(prefix="bbll-stage-") as tmp:
        staged = os.path.join(tmp, "res")
        stage(source_dir, staged, owned, dropped_public, style_drops,
              file_drops)
        expected = tree_hashes(staged)
    actual = tree_hashes(destination)
    problems = []
    for relative in sorted(set(expected) - set(actual)):
        problems.append("missing: %s" % relative)
    for relative in sorted(set(actual) - set(expected)):
        problems.append("unexpected: %s" % relative)
    for relative in sorted(set(expected) & set(actual)):
        if expected[relative] != actual[relative]:
            problems.append("differs: %s" % relative)
    return problems


def parse_args(argv):
    parser = argparse.ArgumentParser(
        description="Stage src/tvcore/res for AGP: drop pinned public.xml and "
                    "attribute declarations owned by resolved AARs.")
    parser.add_argument("--src", default=os.path.join(ROOT, "src", "tvcore",
                                                      "res"),
                        help="canonical resource tree (default: %(default)s)")
    parser.add_argument("--out-dir", required=True,
                        help="staged tree to create (owned by this tool)")
    parser.add_argument("--library-res", action="append", metavar="DIR",
                        help="extracted AAR res directory; repeatable")
    parser.add_argument("--library-res-file", action="append", metavar="FILE",
                        help="Gradle file-map.txt listing library res dirs; "
                             "repeatable")
    parser.add_argument("--check", action="store_true",
                        help="compare --out-dir with a fresh staging, no writes")
    parser.add_argument("--force", action="store_true",
                        help="replace a non-empty --out-dir without a marker")
    parser.add_argument("--report", metavar="FILE",
                        help="write a JSON report of what was dropped/kept")
    return parser.parse_args(argv)


def main(argv=None):
    args = parse_args(argv)
    source_dir = os.path.abspath(args.src)
    destination = os.path.abspath(args.out_dir)
    if not os.path.isdir(source_dir):
        raise StageError("--src is not a directory: %s" % source_dir)
    if source_dir == destination or destination.startswith(
            source_dir + os.sep) or source_dir.startswith(destination + os.sep):
        raise StageError("--src and --out-dir must not contain each other: "
                         "%s / %s" % (source_dir, destination))

    library_dirs = resolve_library_dirs(args, source_dir)
    index = library_resources(library_dirs)
    library = attr_definitions(values_resource_files(index))
    references = app_references(source_dir)
    by_bucket, base = library_styles(index)
    style_drops, style_overrides = plan_style_drops(
        source_dir, by_bucket, base, references)
    file_drops = plan_file_drops(source_dir, index, references)
    app_files = app_values_files(source_dir)
    app = attr_definitions(app_files)
    app_top_level = set()
    for path in app_files:
        app_top_level.update(name for _b, _f, name
                             in top_level_attr_spans(path)[1])
    owned = app_top_level & set(library)
    divergent = sorted(name for name in owned
                       if not (app[name] & library[name]))
    dropped_public = []
    for path in app_files:
        relative = relative_path(source_dir, path)
        if os.path.basename(path) == "public.xml":
            dropped_public.append(relative)

    if args.check:
        problems = check(source_dir, destination, owned, dropped_public,
                         style_drops, file_drops)
        if problems:
            print("staged tree is stale: %s" % destination, file=sys.stderr)
            for problem in problems:
                print("  " + problem, file=sys.stderr)
            return 1
        print("staged tree is current: %s" % destination)
        return 0

    prepare_destination(destination, force=args.force)
    removed, kept, dropped_styles = stage(
        source_dir, destination, owned, dropped_public, style_drops,
        file_drops)
    files = sum(len(names) for _, _, names in os.walk(destination))
    dropped = sorted(set(removed))
    style_count = sum(len(names) for names in dropped_styles.values())

    report = {
        "tool": "stage_app_resources",
        "source": display_path(source_dir),
        "library_res": [display_path(p) for p in library_dirs],
        "library_attr_names": len(library),
        "dropped_public": dropped_public,
        "dropped_attr_count": len(dropped),
        "dropped_attrs": dropped,
        "kept_attrs": sorted(kept),
        "divergent_attrs": divergent,
        "dropped_style_count": style_count,
        "dropped_styles": dropped_styles,
        "style_overrides": style_overrides,
        "dropped_file_count": len(file_drops),
        "dropped_files": file_drops,
        "files": files,
    }
    if args.report:
        with open(args.report, "w", encoding="utf-8", newline="\n") as handle:
            json.dump(report, handle, indent=2, sort_keys=True)
            handle.write("\n")
    with open(destination + MARKER_SUFFIX, "w", encoding="utf-8",
              newline="\n") as handle:
        json.dump(report, handle, indent=2, sort_keys=True)
        handle.write("\n")

    print("staged %d files -> %s" % (files, destination))
    for relative in dropped_public:
        print("dropped %s (AGP assigns resource ids)" % relative)
    print("library attr definitions: %d names in %d dirs"
          % (len(library), len(library_dirs)))
    print("dropped %d app attr declarations (the AAR owns them)" % len(dropped))
    print("kept %d app-defined attrs" % len(kept))
    if divergent:
        print("%d dropped attrs differ from the library declaration "
              "(library wins); see --report" % len(divergent))
    print("dropped %d library-owned app style declarations in %d files"
          % (style_count, len(dropped_styles)))
    if style_overrides:
        print("kept %d app style overrides that differ from the library"
              % sum(len(names) for names in style_overrides.values()))
    print("dropped %d library-owned app resource files" % len(file_drops))
    return 0


if __name__ == "__main__":
    try:
        sys.exit(main())
    except StageError as exc:
        print("error: %s" % exc, file=sys.stderr)
        sys.exit(2)
