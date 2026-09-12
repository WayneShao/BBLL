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

    NavigationFocus(View host) { this.host = host; }

    void remember() {
        if (host.isInTouchMode()) return;
        View focused = host.findFocus();
        if (!usable(focused)) return;
        previous = new WeakReference<>(focused);
        if (focused instanceof ListView) {
            ListView list = (ListView) focused;
            ListAdapter adapter = list.getAdapter();
            int position = list.getSelectedItemPosition();
            if (enabled(adapter, position)) {
                previousList = new WeakReference<>(list);
                previousAdapter = new WeakReference<>(adapter);
                previousPosition = position;
                previousId = adapter.getItemId(position);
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
            for (View candidate : host.getFocusables(View.FOCUS_FORWARD)) {
                if (usable(candidate)) { chosen = candidate; break; }
            }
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
        if (list == previousList.get() && adapter == previousAdapter.get() && enabled(adapter, previousPosition)
                && (!adapter.hasStableIds() || adapter.getItemId(previousPosition) == previousId)) return previousPosition;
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

    private boolean usable(View view) {
        if (view == null || view == host || !view.isAttachedToWindow() || !view.isShown()
                || !view.isEnabled() || !view.isFocusable() || !view.getGlobalVisibleRect(new Rect())) return false;
        View ancestor = view;
        while (ancestor != host && ancestor.getParent() instanceof View) ancestor = (View) ancestor.getParent();
        return ancestor == host;
    }
}
