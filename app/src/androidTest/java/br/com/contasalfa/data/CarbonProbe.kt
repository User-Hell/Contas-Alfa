package br.com.contasalfa.data

import android.app.Instrumentation
import android.graphics.Rect
import android.os.Bundle
import android.view.accessibility.AccessibilityNodeInfo

/** Report only on the disposable synthetic installation. Cropped nodes may
 * belong to a scroll viewport, so measurements require human interpretation. */
internal fun Instrumentation.inspectCarbon(route: String) {
    check(targetContext.packageName == "br.com.contasalfa.cadastros.test")
    val root = uiAutomation.rootInActiveWindow ?: return
    val scale = targetContext.resources.displayMetrics.density
    var focusable = 0
    var scrollable = 0
    var unnamed = 0
    val small = mutableListOf<String>()
    val labels = mutableListOf<String>()
    fun visit(node: AccessibilityNodeInfo): String {
        val descendants = (0 until node.childCount).mapNotNull { node.getChild(it)?.let(::visit) }
        val label = sequenceOf(node.contentDescription, node.text, node.hintText)
            .firstOrNull { !it.isNullOrBlank() }?.toString()?.replace('\n', ' ')
            ?: descendants.firstOrNull { it.isNotBlank() }.orEmpty()
        if (node.isVisibleToUser) {
            if (node.isScrollable) scrollable++
            if (node.isClickable && node.isEnabled) {
                focusable++
                if (label.isBlank()) unnamed++
                val rect = Rect().also { node.getBoundsInScreen(it) }
                if (minOf(rect.width(), rect.height()) < 48 * scale) {
                    small += "${label.take(24)}@${rect.width()}x${rect.height()}"
                }
            }
            if (node.isHeading && label.isNotBlank()) labels += label.take(40)
        }
        return label
    }
    visit(root)
    sendStatus(2, Bundle().apply {
        putString("CARBON", "$route actions=$focusable scroll=$scrollable unnamed=$unnamed headings=$labels small=$small")
    })
}
