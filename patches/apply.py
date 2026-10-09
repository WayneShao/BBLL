"""Exact, transactional patches for the pinned cursor-v4 APK decoded by apktool 2.10.0."""
import hashlib
import json
import re
from pathlib import Path

EXPECTED = {
    "smali/com/xx/blbl/ui/MainActivity.smali": "624659e1da287e2d4d1378c5d5f8043702fe24b9eb5c49ed4ff386dde32c2ad8",
    "smali/androidx/appcompat/app/B.smali": "3614eb41706b4494ff2d4a8fd65e7dbe18b5660d700a747fcfcecb88e5672e65",
    "smali/com/xx/blbl/ui/view/exoplayer/MyPlayerControlView.smali": "eea0262bb9e13c0f8e69b381e023d5e6a636459e3151bc97b430ec84cc708d44",
    "smali_classes3/com/xx/blbl/x3/RayneoMirrorHelper.smali": "2afb50f3b08d49824b85a6908749fabcf659036476a7c5c35e2c43529c11cab2",
    "smali_classes3/com/xx/blbl/x3/RayneoMirrorHelper$MirrorController.smali": "ee1d0edb7d2dee2a55163eecb78e1f4189257c74c6ae1afb274d0b76a4074db9",
    "smali/com/xx/blbl/ui/fragment/k.smali": "c0805fed6cfb054510596bd6e97fc2eb0d928158f1e4eed52372ac865b0ac30f",
    "smali/androidx/viewpager/widget/ViewPager.smali": "040af0243bd22f9b494c12081c35403a595551dc23271fac4ee5ecb2c6ed6b8f",
    "smali/com/microsoft/appcenter/distribute/Distribute.smali": "d9c2c6e022389fa1f4b82d936aef3945106a4bf4685c3daebc33491342cc3a91",
    "smali/com/microsoft/appcenter/distribute/b.smali": "f5bdfdb0a2974dac7467a22c5b332ec3c19baaecb961d379c0141989ac49c768",
    "smali/com/microsoft/appcenter/distribute/d.smali": "849d418b4b1cd7f7c5b992f23c29c67deecd25d21e276e06a217bd1b344b8df1",
    "smali/com/microsoft/appcenter/distribute/k.smali": "2e59f1d6e569a64ac648aaaaecb2ef65e9a569c9f42820becb9a1ad1a7e0d85e",
    "smali/com/microsoft/appcenter/distribute/l.smali": "c59d7d272e49a8054dd39b449a9d0d509e29e62eec9d57fee627d5653524bc12",
    "smali/m3.1/b.smali": "e05092ade45b79a67ccfb7d2affdd074b8caeeb0d1cb4e77cadd566089420ee2",
    "smali/o2.1/c.smali": "7143873d29b3a50da5d408bf028ab942e13dc6dcda937796cac304b700e5652d",
    "smali/androidx/recyclerview/widget/E.smali": "00443662352a683a6516113ab89fc46ecd230c06f768dac96100b54fb8a97b61"
}
RUNTIME = "Lcom/xx/blbl/rayneo/RayNeoRuntime;"
HELPER = "Lcom/xx/blbl/x3/RayneoMirrorHelper;"
CONTROLLER = "Lcom/xx/blbl/x3/RayneoMirrorHelper$MirrorController;"


def digest(data):
    return hashlib.sha256(data).hexdigest()


def once(text, old, new):
    if text.count(old) != 1:
        raise ValueError(f"Expected exactly one match, found {text.count(old)}: {old[:120]}")
    return text.replace(old, new, 1)


def method(text, signature):
    matches = [m for m in re.finditer(r"(?m)^\.method [^\r\n]+\r?\n[\s\S]*?^\.end method", text)
               if m[0].splitlines()[0].rsplit(" ", 1)[-1] == signature]
    if len(matches) != 1:
        raise ValueError(f"Expected one method {signature}; found {len(matches)}")
    return matches[0].group()


def body(text, signature, instructions):
    old = method(text, signature)
    declaration = old.splitlines()[0]
    return once(text, old, declaration + "\n" + instructions.strip("\n") + "\n.end method")


def entry(text, signature, instructions):
    old = method(text, signature)
    new, count = re.subn(r"(?m)^(    \.locals [0-9]+\r?\n)", lambda m: m[0] + "\n" + instructions + "\n", old, count=1)
    if count != 1:
        raise ValueError(f"Missing locals in {signature}")
    return once(text, old, new)


def apply(tree):
    tree = Path(tree)
    marker = tree / "bbll-patches.json"
    if marker.exists():
        report = json.loads(marker.read_text())
        for path, expected in report["output_hashes"].items():
            if digest((tree / path).read_bytes()) != expected:
                raise ValueError("Previously patched tree has drifted: " + path)
        return report
    texts = {}
    # Validate every input before writing any output.
    for path, expected in EXPECTED.items():
        data = (tree / path).read_bytes()
        if digest(data) != expected:
            raise ValueError("Source identity mismatch: " + path)
        texts[path] = data.decode("utf-8")
    paths = list(EXPECTED)
    main, dialog, player, helper, controller, settings, pager = [texts[p] for p in paths[:7]]
    extras = {p: texts[p] for p in paths[7:]}
    distribute_path = paths[7]
    old = method(extras[distribute_path], "J(Landroid/app/AlertDialog;)V")
    new = once(old, "    invoke-virtual {p1}, Landroid/app/Dialog;->show()V",
               "    invoke-virtual {p1}, Landroid/app/Dialog;->show()V\n\n"
               f"    invoke-static {{p1}}, {RUNTIME}->installDialog(Landroid/app/Dialog;)V")
    extras[distribute_path] = once(extras[distribute_path], old, new)
    # SDK Toast factories have no shared original helper. Retain makeText -> show and resource IDs.
    factory = "Landroid/widget/Toast;->makeText(Landroid/content/Context;II)Landroid/widget/Toast;"
    for path, count in zip(paths[7:12], [1, 2, 2, 1, 1]):
        if extras[path].count(factory) != count:
            raise ValueError("SDK Toast factory count mismatch: " + path)
        extras[path] = extras[path].replace(factory, "Lcom/xx/blbl/rayneo/WindowMessages;->makeText(Landroid/content/Context;II)Landroid/widget/Toast;")
    message_path = paths[12]
    old = method(extras[message_path], "r(ILandroid/content/Context;Ljava/lang/String;)V")
    extras[message_path] = once(extras[message_path], old, once(old,
        "Lcom/xx/blbl/ui/view/InAppToast;->show", "Lcom/xx/blbl/rayneo/WindowMessages;->show"))
    # GMS supplies a Dialog before DialogFragment attaches it; runtime retries after public layout/attach.
    extras[paths[13]] = entry(extras[paths[13]], "e(Landroid/app/Activity;Landroid/app/AlertDialog;Ljava/lang/String;Landroid/content/DialogInterface$OnCancelListener;)V",
        f"    invoke-static {{p1}}, {RUNTIME}->installDialog(Landroid/app/Dialog;)V")
    extras[paths[14]] = entry(extras[paths[14]], "bindViewHolder(Landroidx/recyclerview/widget/e0;I)V",
        "    iget-object v0, p1, Landroidx/recyclerview/widget/e0;->itemView:Landroid/view/View;\n"
        "    invoke-static {v0}, Lcom/xx/blbl/rayneo/ViewIdentity;->bound(Landroid/view/View;)V")
    settings = entry(settings, "i0(Landroid/view/View;)V", "    invoke-static/range {p1 .. p1}, Lcom/xx/blbl/rayneo/RayNeoSettings;->install(Landroid/view/View;)V")
    old_pager_method = method(pager, "dispatchKeyEvent(Landroid/view/KeyEvent;)Z")
    pager_method = once(old_pager_method, "    if-nez v0, :cond_8", f"""    if-nez v0, :cond_8

    invoke-static {{p0, p1}}, {RUNTIME}->deferPagerArrow(Landroid/view/View;Landroid/view/KeyEvent;)Z
    move-result v0
    if-eqz v0, :rayneo_original_pager
    const/4 v0, 0x0
    return v0
    :rayneo_original_pager""")
    pager = once(pager, old_pager_method, pager_method)
    hook = f"    invoke-static {{p0}}, {HELPER}->install(Landroid/app/Activity;)V"
    main = once(main, hook, hook + f"\n\n    invoke-static {{p0}}, {RUNTIME}->installMain(Landroid/app/Activity;)V")
    main = entry(main, "onDestroy()V", f"    invoke-static {{p0}}, {RUNTIME}->destroyMain(Landroid/app/Activity;)V")
    for signature, value in [("onPause()V", 1), ("onResume()V", 0)]:
        main = entry(main, signature, f"    const/4 v0, 0x{value}\n\n    invoke-static {{p0, v0}}, {RUNTIME}->pause(Landroid/app/Activity;Z)V")
    if re.search(r"(?m)^\.method .* show\(\)V", dialog):
        raise ValueError("Dialog already overrides show")
    dialog += f"\n.method public show()V\n    .locals 0\n    invoke-super {{p0}}, Landroid/app/Dialog;->show()V\n    invoke-static {{p0}}, {RUNTIME}->installDialog(Landroid/app/Dialog;)V\n    return-void\n.end method\n"
    popup = "Lcom/xx/blbl/rayneo/StereoPopupWindow;"
    popup_new = re.findall(r"new-instance (\w+), Landroid/widget/PopupWindow;", player)
    popup_init = re.findall(r"invoke-direct[^\n]+Landroid/widget/PopupWindow;-><init>\(Landroid/view/View;IIZ\)V", player)
    if len(popup_new) != 1 or len(popup_init) != 1:
        raise ValueError("Player PopupWindow constructor count mismatch")
    player = once(player, f"new-instance {popup_new[0]}, Landroid/widget/PopupWindow;", f"new-instance {popup_new[0]}, {popup}")
    player = once(player, popup_init[0], popup_init[0].replace("Landroid/widget/PopupWindow;", popup))
    # Public Window.Callback now owns recognition. Original Activity fallbacks still run.
    for signature in ["handleMotionEvent(Landroid/app/Activity;Landroid/view/MotionEvent;)Z",
                      "handleGenericMotionEvent(Landroid/app/Activity;Landroid/view/MotionEvent;)Z",
                      "handleKeyEvent(Landroid/app/Activity;Landroid/view/KeyEvent;)Z"]:
        helper = body(helper, signature, "    .locals 1\n    const/4 v0, 0x0\n    return v0")
    for signature, target, args in [("applyBridgeClick()V", "bridgeClick()V", ""),
                                    ("applyBridgeBack()V", "bridgeBack()V", ""),
                                    ("applyBridgeShowCursor()V", "bridgeShow()V", ""),
                                    ("applyBridgeMove(FF)V", "bridgeMove(FF)V", "p0, p1")]:
        helper = body(helper, signature, f"    .locals 0\n    invoke-static {{{args}}}, {RUNTIME}->{target}\n    return-void")
    helper += f"""
.method public static rayneoCursor(Landroid/app/Activity;FFZ)V
    .locals 1
    sget-object v0, {HELPER}->CONTROLLERS:Ljava/util/WeakHashMap;
    invoke-virtual {{v0, p0}}, Ljava/util/WeakHashMap;->get(Ljava/lang/Object;)Ljava/lang/Object;
    move-result-object v0
    check-cast v0, {CONTROLLER}
    if-eqz v0, :done
    invoke-virtual {{v0, p1, p2, p3}}, {CONTROLLER}->rayneoCursor(FFZ)V
    :done
    return-void
.end method
"""
    controller += f"""
.method rayneoCursor(FFZ)V
    .locals 1
    if-eqz p3, :hide
    invoke-virtual {{p0}}, {CONTROLLER}->onTempleInteraction()V
    invoke-virtual {{p0, p1, p2}}, {CONTROLLER}->moveCursorTo(FF)V
    return-void
    :hide
    const/4 v0, 0x1
    iput-boolean v0, p0, {CONTROLLER}->cursorTemporarilyHidden:Z
    const/4 v0, 0x0
    invoke-virtual {{p0, v0}}, {CONTROLLER}->updateCursorViews(Z)V
    return-void
.end method
"""
    controller = entry(controller, "destroy()V", f"""    iget-object v0, p0, {CONTROLLER}->handler:Landroid/os/Handler;
    iget-object v1, p0, {CONTROLLER}->cursorHideRunnable:Ljava/lang/Runnable;
    invoke-virtual {{v0, v1}}, Landroid/os/Handler;->removeCallbacks(Ljava/lang/Runnable;)V""")
    controller = entry(controller, "updateCursorViews(Z)V", f"""    iget-object v0, p0, {CONTROLLER}->activity:Landroid/app/Activity;
    invoke-static {{v0}}, Lcom/xx/blbl/rayneo/RayNeoSettings;->television(Landroid/content/Context;)Z
    move-result v0
    if-eqz v0, :rayneo_cursor_mode_allowed
    const/4 p1, 0x0
    :rayneo_cursor_mode_allowed""")
    # The known-working renderer methods must remain byte-for-byte unchanged.
    preserved = ["install()V", "copyLeftEye()V", "requestPixelCopy()V", "drawFromSourceRoot()V",
                 "drawTextureView(Landroid/graphics/Canvas;Landroid/view/TextureView;)V", "start()V", "stop()V"]
    for signature in preserved:
        if method(texts[paths[4]], signature) != method(controller, signature):
            raise ValueError("Unexpected media renderer change: " + signature)
    output_hashes = {}
    outputs = dict(zip(paths[:7], [main, dialog, player, helper, controller, settings, pager]))
    outputs.update(extras)
    for path, text in outputs.items():
        data = text.encode("utf-8")
        (tree / path).write_bytes(data)
        output_hashes[path] = digest(data)
    report = {"changed_dex": ["classes.dex", "classes3.dex"], "edits": paths,
              "resources": [], "manifest": [], "preserved_renderer_methods": preserved, "output_hashes": output_hashes}
    marker.write_text(json.dumps(report, indent=2), encoding="utf-8")
    return report
