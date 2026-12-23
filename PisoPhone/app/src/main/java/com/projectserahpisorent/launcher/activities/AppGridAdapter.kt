package com.projectserahpisorent.launcher.activities

import android.content.Context
import android.graphics.drawable.Drawable
import android.view.*
import android.widget.*
import com.projectserahpisorent.launcher.R

class AppGridAdapter(
    private val ctx: Context,
    private val apps: List<Triple<String, String, Drawable>>
) : BaseAdapter() {
    private val inflater = LayoutInflater.from(ctx)
    override fun getCount() = apps.size
    override fun getItem(pos: Int) = apps[pos]
    override fun getItemId(pos: Int) = pos.toLong()
    override fun getView(pos: Int, convert: View?, parent: ViewGroup): View {
        val v = convert ?: inflater.inflate(R.layout.item_app, parent, false)
        val (label, _, icon) = apps[pos]
        v.findViewById<ImageView>(R.id.iv_app_icon).setImageDrawable(icon)
        v.findViewById<TextView>(R.id.tv_app_label).text = label
        v.setOnTouchListener { view, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> view.animate().scaleX(0.90f).scaleY(0.90f).setDuration(80).start()
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                    view.animate().scaleX(1f).scaleY(1f).setDuration(120).start()
            }
            false
        }
        return v
    }
}
