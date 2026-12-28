package com.luisell.bestmind

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView

/** Panel que sube desde abajo. Se cierra tocando fuera, con la X o con Atrás. */
class Hoja(private val raiz: FrameLayout, titulo: String, color: Int, abajo: Int, tope: Int, llenar: (LinearLayout) -> Unit, private val alCerrar: () -> Unit) {
    private val c: Context = raiz.context
    private val velo = View(c).apply { setBackgroundColor(0xB3000000.toInt()); alpha = 0f; isClickable = true }
    private val panel = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL; isClickable = true }
    private var cerrando = false
    init {
        val r = panel.dp(28f)
        panel.background = GradientDrawable().apply { setColor(color); cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f) }
        val cab = LinearLayout(c).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(dp(24), dp(14), dp(12), dp(4)) }
        cab.addView(texto(c, titulo, 22f, CREMA, SERIF), LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        val x = ImageView(c).apply { setImageDrawable(icono(R.drawable.ic_cerrar, CREMA)); scaleType = ImageView.ScaleType.CENTER; contentDescription = "Cerrar" }
        x.alTocar { cerrar() }
        cab.addView(x, panel.dp(48), panel.dp(48))
        panel.addView(cab)
        val dentro = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(24), dp(4), dp(24), abajo + dp(28)) }
        llenar(dentro)
        val sc = ScrollView(c).apply { isVerticalScrollBarEnabled = false; addView(dentro) }
        panel.addView(sc, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT, 1f))
        velo.setOnClickListener { cerrar() }
        raiz.addView(velo, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        raiz.addView(panel, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT, Gravity.BOTTOM).apply { topMargin = tope })
        panel.translationY = raiz.height.toFloat().coerceAtLeast(1500f)
        velo.animate().alpha(1f).setDuration(250).start()
        panel.animate().translationY(0f).setDuration(420).setInterpolator(SUAVE).start()
    }
    fun cerrar() {
        if (cerrando) return
        cerrando = true
        velo.animate().alpha(0f).setDuration(220).start()
        panel.animate().translationY(panel.height.toFloat()).setDuration(240).withEndAction { raiz.removeView(velo); raiz.removeView(panel) }.start()
        alCerrar()
    }
}
