package com.xx.blbl.rayneo;

import android.graphics.Rect;
import android.view.View;
import android.widget.ListAdapter;
import android.widget.ListView;
import java.lang.ref.WeakReference;

/** A window's keyboard focus and list selection are separate pieces of state. */
final class NavigationFocus {
    private final View host;
    private WeakReference<View> previous = new WeakReference<>(null);
    private WeakReference<View> prepared = new WeakReference<>(null);
    private WeakReference<ListView> previousList = new WeakReference<>(null);
    private WeakReference<ListAdapter> previousAdapter = new WeakReference<>(null);
    private int previousPosition = -1;
    private long previousId;
    private Object previousItem;
    private final java.util.ArrayList<WeakReference<View>> region = new java.util.ArrayList<>();

    NavigationFocus(View host) { this.host = host; }

    void remember() {
        if (host.isInTouchMode()) return;
        View focused = host.findFocus();
        if (!usable(focused)) return;
        previous = new WeakReference<>(focused);
        region.clear();
        View parent = focused;
        while (parent.getParent() instanceof View && parent.getParent() != host) {
            parent = (View) parent.getParent(); region.add(new WeakReference<>(parent));
        }
        if (focused instanceof ListView) {
            ListView list = (ListView) focused;
            ListAdapter adapter = list.getAdapter();
            int position = list.getSelectedItemPosition();
            if (enabled(adapter, position)) {
                previousList = new WeakReference<>(list);
                previousAdapter = new WeakReference<>(adapter);
                previousPosition = position;
                previousId = adapter.getItemId(position);
                previousItem = adapter.getItem(position);
            }
        }
    }

    boolean prepare() {
        prepared = new WeakReference<>(null);
        boolean touchMode = host.isInTouchMode();
        View current = host.findFocus(), saved = previous.get();
        View chosen = touchMode && usable(saved) ? saved : usable(current) ? current : saved;
        if (!usable(chosen)) {
            chosen = null;
            for (WeakReference<View> ancestor : region) {
                View scope = ancestor.get();
                if (belongs(scope)) chosen = firstFocusable(scope);
                if (chosen != null) break;
            }
            if (chosen == null) chosen = firstFocusable(host);
        }
        if (!usable(chosen)) return false;

        ListView list = chosen instanceof ListView ? (ListView) chosen : null;
        // Select a recovery position before exiting touch mode, which may choose a default row.
        int restore = list == null ? -1 : recoveryPosition(list);
        boolean selectionMissing = list != null && !enabled(list.getAdapter(), list.getSelectedItemPosition());
        if (touchMode) {
            boolean old = chosen.isFocusableInTouchMode();
            chosen.setFocusableInTouchMode(true);
            try {
                if (!chosen.requestFocus()) return false;
                chosen.requestFocusFromTouch();
            } finally { chosen.setFocusableInTouchMode(old); }
        } else if (!chosen.hasFocus() && !chosen.requestFocus()) return false;

        // Focus callbacks may remove the target or switch windows/pages synchronously.
        if (!host.hasWindowFocus() || !usable(chosen) || !chosen.hasFocus()) return false;
        if (list != null) {
            if (restore < 0) return false;
            if (selectionMissing || !enabled(list.getAdapter(), list.getSelectedItemPosition()))
                list.setSelection(restore);
        }
        if (!usable(chosen) || host.findFocus() != chosen) return false;
        prepared = new WeakReference<>(chosen);
        // ListView applies the selected row in layout. A key sent sooner only resurrects it.
        if (list != null && list.isLayoutRequested()) return false;
        remember();
        return true;
    }

    View target() {
        View view = prepared.get();
        return usable(view) && host.findFocus() == view ? view : null;
    }

    private int recoveryPosition(ListView list) {
        ListAdapter adapter = list.getAdapter();
        int current = list.getSelectedItemPosition();
        if (enabled(adapter, current)) return current;
        if (list == previousList.get() && adapter != null && adapter == previousAdapter.get()) {
            if (enabled(adapter, previousPosition) && sameItem(adapter, previousPosition)) return previousPosition;
            // Reordering must re-resolve the item, rather than confirming a different row at the old index.
            int found = -1;
            for (int i = 0; i < adapter.getCount(); i++) if (enabled(adapter, i) && sameItem(adapter, i)) {
                if (found != -1) { found = -1; break; }
                found = i;
            }
            if (found >= 0) return found;
        }
        int checked = list.getCheckedItemPosition();
        if (enabled(adapter, checked)) return checked;
        if (adapter == null) return -1;
        int first = Math.max(0, list.getFirstVisiblePosition());
        for (int i = first; i < adapter.getCount(); i++) if (adapter.isEnabled(i)) return i;
        for (int i = 0; i < first && i < adapter.getCount(); i++) if (adapter.isEnabled(i)) return i;
        return -1;
    }

    private static boolean enabled(ListAdapter adapter, int position) {
        return adapter != null && position >= 0 && position < adapter.getCount() && adapter.isEnabled(position);
    }

    private boolean sameItem(ListAdapter data, int position) {
        return data.hasStableIds() ? data.getItemId(position) == previousId
                : java.util.Objects.equals(data.getItem(position), previousItem);
    }
    private View firstFocusable(View root) {
        for (View candidate : root.getFocusables(View.FOCUS_FORWARD)) if (usable(candidate)) return candidate;
        return null;
    }
    boolean valid() {
        View focus = host.findFocus();
        return usable(focus) && (!(focus instanceof ListView)
                || enabled(((ListView) focus).getAdapter(), ((ListView) focus).getSelectedItemPosition()));
    }
    static final class Snapshot {
        final WeakReference<View> focus;
        final WeakReference<ListAdapter> adapter;
        final int direction, position, first, top, scrollX, scrollY;
        final Object item;
        final long id;
        final ViewIdentity identity;
        Snapshot(View view, int key) {
            focus = new WeakReference<>(view);
            identity = view == null ? null : new ViewIdentity(view.getRootView(), view);
            direction = key == 19 ? View.FOCUS_UP : key == 20 ? View.FOCUS_DOWN : key == 21 ? View.FOCUS_LEFT : View.FOCUS_RIGHT;
            ListView list = view instanceof ListView ? (ListView) view : null;
            ListAdapter data = list == null ? null : list.getAdapter(); adapter = new WeakReference<>(data);
            position = list == null ? -1 : list.getSelectedItemPosition();
            item = enabled(data, position) ? data.getItem(position) : null;
            id = enabled(data, position) ? data.getItemId(position) : -1;
            first = list == null ? -1 : list.getFirstVisiblePosition();
            top = list == null || list.getChildCount() == 0 ? 0 : list.getChildAt(0).getTop();
            scrollX = view == null ? 0 : view.getScrollX(); scrollY = view == null ? 0 : view.getScrollY();
        }
    }
    Snapshot snapshot(int key) { return new Snapshot(host.findFocus(), key); }
    String outcome(Snapshot before) {
        if (!valid()) return "lost";
        View focus = host.findFocus();
        if (before == null) return "current";
        if (!belongs(before.focus.get())) return "content-changed";
        if (before.identity != null && !before.identity.matches(host.getRootView())) return "content-changed";
        Snapshot now = snapshot(19);
        if (before.adapter.get() != now.adapter.get()) return "data-changed";
        if (before.focus.get() != focus || before.position != now.position || before.id != now.id
                || !java.util.Objects.equals(before.item, now.item) || before.first != now.first || before.top != now.top
                || before.scrollX != now.scrollX || before.scrollY != now.scrollY) return "moved";
        if (focus.isLayoutRequested()) return "layout-wait";
        // A handled key may deliberately stay put. Never synthesize a second direction here.
        if (focus instanceof ListView) {
            ListView list = (ListView) focus;
            int step = before.direction == View.FOCUS_UP ? -1 : before.direction == View.FOCUS_DOWN ? 1 : 0;
            if (step != 0) for (int i = now.position + step; i >= 0 && i < list.getCount(); i += step)
                if (enabled(list.getAdapter(), i)) return "unchanged";
        }
        View next = focus.focusSearch(before.direction);
        return next != null && next != focus && belongs(next) && next.isShown() && next.isEnabled() && next.hasFocusable()
                ? "unchanged" : "boundary";
    }

    private boolean usable(View view) {
        if (view == null || view == host || !view.isAttachedToWindow() || !view.isShown()
                || !view.isEnabled() || !view.isFocusable() || !view.getGlobalVisibleRect(new Rect())) return false;
        return belongs(view);
    }
    private boolean belongs(View view) {
        if (view == null || !view.isAttachedToWindow()) return false;
        View ancestor = view;
        while (ancestor != host && ancestor.getParent() instanceof View) ancestor = (View) ancestor.getParent();
        return ancestor == host;
    }
}
