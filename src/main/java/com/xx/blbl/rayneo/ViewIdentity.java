package com.xx.blbl.rayneo;

import android.view.View;
import android.view.ViewGroup;
import java.lang.ref.WeakReference;
import java.util.ArrayList;

/** Item bind epochs are injected at RecyclerView.Adapter's single shared bind method. */
public final class ViewIdentity {
    private static final int BIND_TAG = 0x7e00bb02;
    private final ArrayList<WeakReference<View>> path = new ArrayList<>();
    private final ArrayList<Object> binds = new ArrayList<>();
    private final ArrayList<WeakReference<View>> emptyTree = new ArrayList<>();

    public static void bound(View item) { item.setTag(BIND_TAG, new Object()); }

    ViewIdentity(View host, View target) {
        if (target == null) collect(host, emptyTree);
        View view = target == null ? host : target;
        while (view != null) {
            path.add(new WeakReference<>(view)); binds.add(view.getTag(BIND_TAG));
            if (view == host) break;
            view = view.getParent() instanceof View ? (View) view.getParent() : null;
        }
    }
    boolean matches(View host) {
        if (path.isEmpty() || path.get(path.size() - 1).get() != host) return false;
        if (!emptyTree.isEmpty()) {
            ArrayList<WeakReference<View>> current = new ArrayList<>(); collect(host, current);
            if (current.size() != emptyTree.size()) return false;
            for (int i = 0; i < current.size(); i++) if (current.get(i).get() != emptyTree.get(i).get()) return false;
        }
        for (int i = 0; i < path.size(); i++) {
            View view = path.get(i).get();
            if (view == null || !view.isAttachedToWindow() || !view.isShown() || !view.isEnabled()
                    || view.getTag(BIND_TAG) != binds.get(i)) return false;
            if (i + 1 < path.size() && view.getParent() != path.get(i + 1).get()) return false;
        }
        return true;
    }
    private static void collect(View view, ArrayList<WeakReference<View>> output) {
        output.add(new WeakReference<>(view));
        if (view instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) view).getChildCount(); i++)
            collect(((ViewGroup) view).getChildAt(i), output);
    }
}
