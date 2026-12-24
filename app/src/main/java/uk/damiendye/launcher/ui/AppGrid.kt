// SPDX-License-Identifier: GPL-2.0-only
package uk.damiendye.launcher.ui

import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.BaseAdapter
import android.widget.EditText
import android.widget.GridView
import android.widget.TextView
import java.util.Locale
import uk.damiendye.launcher.R
import uk.damiendye.launcher.core.AppCell
import uk.damiendye.launcher.core.AppFilter
import uk.damiendye.launcher.core.AppSections
import uk.damiendye.launcher.core.GridConfig
import uk.damiendye.launcher.data.AppEntry
import uk.damiendye.launcher.data.IconCache

/** The searchable grid in app_list.xml, used for the app list and for choosing a shortcut (F34 to F38). */
class AppGrid(
    private val root: View,
    private val icons: IconCache,
    onClick: (AppEntry, View) -> Unit,
    onLongClick: ((AppEntry) -> Unit)? = null,
) {
    private val search = root.findViewById<EditText>(R.id.app_search)
    private val grid = root.findViewById<GridView>(R.id.app_grid)
    private val strip = root.findViewById<LetterStrip>(R.id.letter_strip)
    private val none = root.findViewById<View>(R.id.app_none)
    private val adapter = AppGridAdapter(icons)
    private var apps: List<AppEntry> = emptyList()
    private var columns = GridConfig.DEFAULT_COLUMNS

    init {
        grid.adapter = adapter
        grid.setOnItemClickListener { _, view, position, _ ->
            adapter.appAt(position)?.let { onClick(it, view) }
        }
        if (onLongClick != null) {
            grid.setOnItemLongClickListener { _, _, position, _ ->
                adapter.appAt(position)?.let(onLongClick) != null
            }
        }
        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                show()
                grid.setSelection(0)
            }
        })
        search.setOnEditorActionListener { view, _, _ ->
            adapter.firstApp()?.let { onClick(it, view) }
            true
        }
        // Not setSelectionFromTop: a GridView ignores that in touch mode.
        strip.onLetter = { grid.setSelection(adapter.positionOf(it)) }
    }

    fun setColumns(columns: Int) {
        val resources = root.resources
        this.columns = columns
        grid.numColumns = columns
        val iconDp = GridConfig.iconSizeDp((resources.configuration.screenWidthDp - STRIP_DP) / columns)
        adapter.iconPx = (iconDp * resources.displayMetrics.density).toInt()
        show()
    }

    fun setApps(apps: List<AppEntry>) {
        this.apps = apps
        show()
    }

    /** Back to the top with no search text, and the keyboard put away. */
    fun reset() {
        if (search.text.isNotEmpty()) search.text.clear()
        grid.setSelection(0)
        root.context.getSystemService(InputMethodManager::class.java)
            .hideSoftInputFromWindow(root.windowToken, 0)
    }

    /** Groups under letters, or plain results while searching (F37). */
    private fun show() {
        val query = search.text.toString()
        if (query.isBlank()) {
            val sections = AppSections.group(apps, Locale.getDefault()) { it.label }
            strip.letters = sections.map { it.letter }
            strip.visibility = View.VISIBLE
            adapter.cells = AppSections.cells(sections, columns)
            none.visibility = View.GONE
        } else {
            val found = AppFilter.search(apps, query) { it.label }
            strip.visibility = View.GONE
            adapter.cells = found.map { AppCell.App(it) }
            none.visibility = if (found.isEmpty()) View.VISIBLE else View.GONE
        }
    }

    private companion object {
        /** The strip's width in app_list.xml, plus the grid's padding. */
        const val STRIP_DP = 40
    }
}

private class AppGridAdapter(private val icons: IconCache) : BaseAdapter() {
    var iconPx = 0
    var cells: List<AppCell<AppEntry>> = emptyList()
        set(value) {
            field = value
            notifyDataSetChanged()
        }

    fun appAt(position: Int): AppEntry? = (cells.getOrNull(position) as? AppCell.App)?.app
    fun firstApp(): AppEntry? = cells.firstNotNullOfOrNull { (it as? AppCell.App)?.app }
    fun positionOf(letter: String): Int = cells.indexOf(AppCell.Heading(letter)).coerceAtLeast(0)

    override fun getCount() = cells.size
    override fun getItem(position: Int) = cells[position]
    override fun getItemId(position: Int) = position.toLong()

    // Headings and empty cells cannot be pressed.
    override fun areAllItemsEnabled() = false
    override fun isEnabled(position: Int) = cells[position] is AppCell.App

    override fun getViewTypeCount() = 2
    override fun getItemViewType(position: Int) = when (cells[position]) {
        is AppCell.Heading, AppCell.HeadingSpace -> 1
        is AppCell.App, AppCell.Space -> 0
    }

    /** Empty cells use the same views as their neighbours, so that every row has one height. */
    override fun getView(position: Int, recycled: View?, parent: ViewGroup): View {
        val cell = cells[position]
        val layout = if (getItemViewType(position) == 1) R.layout.item_heading else R.layout.item_app
        val view = recycled as TextView?
            ?: LayoutInflater.from(parent.context).inflate(layout, parent, false) as TextView
        when (cell) {
            is AppCell.Heading -> view.text = cell.letter
            AppCell.HeadingSpace -> view.text = null
            is AppCell.App -> {
                view.text = cell.app.label
                icons.bind(view, cell.app, iconPx) { view.setIcon(it) }
            }
            AppCell.Space -> {
                view.text = null
                view.setTag(R.id.icon_key, null) // An icon still loading for this view is not wanted now.
                view.setIcon(null)
            }
        }
        val empty = cell is AppCell.HeadingSpace || cell is AppCell.Space
        view.visibility = if (empty) View.INVISIBLE else View.VISIBLE
        return view
    }

    /** An empty drawable keeps the space while the icon loads, so nothing jumps. */
    private fun TextView.setIcon(bitmap: Bitmap?) {
        val icon: Drawable = if (bitmap == null) ColorDrawable(0) else BitmapDrawable(resources, bitmap)
        icon.setBounds(0, 0, iconPx, iconPx)
        setCompoundDrawables(null, icon, null, null)
    }
}
