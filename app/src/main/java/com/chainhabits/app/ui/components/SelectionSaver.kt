package com.chainhabits.app.ui.components

import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver

/** A `Set` is not something a `Bundle` holds, so a selection survives rotation as a list. */
val selectionSaver: Saver<Set<Long>, Any> =
    listSaver<Set<Long>, Long>(save = { it.toList() }, restore = { it.toSet() })
