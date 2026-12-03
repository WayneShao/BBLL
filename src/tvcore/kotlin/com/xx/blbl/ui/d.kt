package com.xx.blbl.ui

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers

/**
 * Lazily created {@code Dispatchers.IO} scopes shared by the base fragment and
 * the host activity.
 *
 * <p>Both properties are lazy factories rather than eager scopes so that a
 * screen which never touches its cache never creates a dispatcher-backed scope.
 * They are exposed as Java fields because {@code MainActivity} and the base
 * fragment take them directly.</p>
 */
object d {

    /** Scope factory for [j]'s cache reads and writes. */
    @JvmField
    val b: () -> CoroutineScope = { CoroutineScope(Dispatchers.IO) }

    /** Scope factory for MainActivity's startup work. */
    @JvmField
    val c: () -> CoroutineScope = { CoroutineScope(Dispatchers.IO) }
}
