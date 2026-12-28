package com.luisell.bestmind

import android.app.Activity
import android.os.Build
import android.os.Bundle
import android.view.View

class MainActivity : Activity() {
    lateinit var pantalla: Pantalla

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
        fun leer(n: String) = assets.open(n).bufferedReader().use { it.readText() }
        pantalla = Pantalla(this, Progreso(this, Contenido.leer(leer("tarjetas.txt")), Extra(::leer)))
        setContentView(pantalla.raiz)
    }
    override fun onResume() { super.onResume(); pantalla.alMostrar() }
    override fun onPause() { pantalla.alOcultar(); super.onPause() }
    override fun onDestroy() { pantalla.voz.cerrar(); pantalla.sonido.cerrar(); super.onDestroy() }
    @Deprecated("Deprecated in Java")
    override fun onBackPressed() { if (!pantalla.atras()) @Suppress("DEPRECATION") super.onBackPressed() }
}
