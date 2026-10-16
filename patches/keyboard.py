"""Guarded system-IME substitution; keep the app-owned T9 page and its suggestions intact."""
import hashlib
import json
import re

BRIDGE = "Lcom/xx/blbl/rayneo/KeyboardBridge;"
EXPECTED = {
    "smali/androidx/appcompat/widget/AppCompatEditText.smali": "402faf09a4ffc2b5a27eaa1218d126a18ca66ccc00023bd8ebe5fdad798f629a",
    "smali/androidx/appcompat/widget/s.1.smali": "9bcaecca5d4f3e1cae35dc8391510e26d6759e3cb6768ffabe4df7595dd0f6da",
    "smali/androidx/appcompat/widget/B.smali": "086148f534cc4884c8eac2860e6e5ac19ab48f8521ae8d12d59eb102c516d6cf",
    "smali/com/xx/blbl/ui/fragment/main/r.smali": "c15480b3edeb5c1af08a995cb33e75b674f5be13f05201191030a00d9c177f99",
    "smali/A4/c.smali": "9071d2eaedc8408534fb395fd83f03ad2458f621a003a7980835c9aec252eae5",
    "smali/C5/a.smali": "26396195bbe716da22c7e1f26ba66e13830d59a92394ede303571c8662244733",
    "smali/androidx/appcompat/widget/SearchView$SearchAutoComplete.smali": "ec9bb94c168925eae4c6865896a92f7aaf7b81a978cfe04ae2089b8e3f13a48c",
    "smali/com/xx/blbl/ui/fragment/main/J.smali": "4eb665ec10c63714120c231ca73ceb15b2d7b4e0b0d8f0a463f75c24f249cbe2",
    "smali/com/xx/blbl/ui/fragment/user/d.smali": "d2f3a8eb69ecf4a1fce997379e0eb9d94d9474ea2e0a36183335365cbb7729b0",
    "smali/com/xx/blbl/ui/fragment/user/c.smali": "03e2442ed9d3ccbc9400a4be0085ac15f4b35b9da3d7012f6fb2dc2227e08405",
}


def sha(data): return hashlib.sha256(data).hexdigest()


def once(text, old, new):
    if text.count(old) != 1: raise ValueError(f"Keyboard expected one match: {old[:100]}")
    return text.replace(old, new, 1)


def method(text, signature):
    found = re.findall(r"(?m)^\.method [^\r\n]* " + re.escape(signature) + r"\r?\n[\s\S]*?^\.end method", text)
    if len(found) != 1: raise ValueError(f"Keyboard method count {signature}: {len(found)}")
    return found[0]


def apply(tree):
    marker = tree / "keyboard-patches.json"
    if marker.exists():
        report = json.loads(marker.read_text(encoding="utf-8"))
        for path, expected in report["output_hashes"].items():
            if sha((tree / path).read_bytes()) != expected: raise ValueError("Keyboard patched tree drift: " + path)
        return report
    originals = {}
    for path, expected in EXPECTED.items():
        data = (tree / path).read_bytes()
        if sha(data) != expected: raise ValueError("Keyboard input hash mismatch: " + path)
        originals[path] = data.decode("utf-8")
    outputs = dict(originals)
    widgets = [
        (list(EXPECTED)[0], "Landroid/widget/EditText;", "<init>(Landroid/content/Context;Landroid/util/AttributeSet;I)V"),
        (list(EXPECTED)[1], "Landroid/widget/AutoCompleteTextView;", "<init>(Landroid/content/Context;Landroid/util/AttributeSet;I)V"),
        (list(EXPECTED)[2], "Landroid/widget/MultiAutoCompleteTextView;", "<init>(Landroid/content/Context;Landroid/util/AttributeSet;)V"),
    ]
    for path, parent, constructor in widgets:
        text = outputs[path]; old = method(text, constructor)
        new = once(old, "    return-void", f"    invoke-static {{p0}}, {BRIDGE}->bind(Landroid/widget/EditText;)V\n\n    return-void")
        text = once(text, old, new)
        for name in ["performClick()Z", "dispatchKeyEvent(Landroid/view/KeyEvent;)Z"]:
            if re.search(r"(?m)^\.method .* " + re.escape(name) + r"$", text): raise ValueError("Existing widget override: " + name)
        text += f"""
.method public performClick()Z
    .locals 2
    invoke-super {{p0}}, {parent}->performClick()Z
    move-result v0
    invoke-static {{p0}}, {BRIDGE}->open(Landroid/view/View;)Z
    move-result v1
    or-int/2addr v0, v1
    return v0
.end method

.method public dispatchKeyEvent(Landroid/view/KeyEvent;)Z
    .locals 1
    invoke-static {{p0, p1}}, {BRIDGE}->key(Landroid/widget/EditText;Landroid/view/KeyEvent;)Z
    move-result v0
    if-eqz v0, :original
    return v0
    :original
    invoke-super {{p0, p1}}, {parent}->dispatchKeyEvent(Landroid/view/KeyEvent;)Z
    move-result v0
    return v0
.end method
"""
        outputs[path] = text
    for path in list(EXPECTED)[3:7]:
        text = outputs[path]
        pattern = r"invoke-virtual (\{[^}]+\}), Landroid/view/inputmethod/InputMethodManager;->showSoftInput\(Landroid/view/View;I\)Z"
        text, count = re.subn(pattern, lambda m: f"invoke-static {m[1]}, {BRIDGE}->showSoftInput(Landroid/view/inputmethod/InputMethodManager;Landroid/view/View;I)Z", text)
        if count != 1: raise ValueError("Unexpected IME request count: " + path)
        outputs[path] = text
    path = list(EXPECTED)[7]; old = method(outputs[path], "i0(Landroid/view/View;)V")
    new, count = re.subn(r"(?m)^(    \.locals \d+\r?\n)", lambda m: m[0] + f"\n    invoke-static/range {{p1 .. p1}}, {BRIDGE}->keepAppKeyboard(Landroid/view/View;)V\n", old, count=1)
    if count != 1: raise ValueError("Missing app keyboard initialization")
    outputs[path] = once(outputs[path], old, new)
    path = list(EXPECTED)[8]
    outputs[path] = once(outputs[path], "new-instance v0, Landroid/webkit/WebView;", "new-instance v0, Lcom/xx/blbl/rayneo/LoginKeyboardWebView;")
    outputs[path] = once(outputs[path], "invoke-direct {v0, p1}, Landroid/webkit/WebView;-><init>(Landroid/content/Context;)V", "invoke-direct {v0, p1}, Lcom/xx/blbl/rayneo/LoginKeyboardWebView;-><init>(Landroid/content/Context;)V")
    path = list(EXPECTED)[9]; old = method(outputs[path], "onPageFinished(Landroid/webkit/WebView;Ljava/lang/String;)V")
    new = once(old, "    return-void", "    invoke-static/range {p1 .. p1}, Lio/github/wayneshao/rayneo/ime/EmbeddedWebView;->pageFinished(Landroid/webkit/WebView;)V\n\n    return-void")
    outputs[path] = once(outputs[path], old, new)
    report = {"edits": list(outputs), "system_ime_requests": 4, "app_keyboard": "main.J preserved; opt-out tag only",
              "webview": "user.d construction and user.c page-finished; login callbacks retained", "output_hashes": {}}
    for path, text in outputs.items():
        data = text.encode("utf-8"); (tree / path).write_bytes(data); report["output_hashes"][path] = sha(data)
    marker.write_text(json.dumps(report, indent=2), encoding="utf-8")
    return report
