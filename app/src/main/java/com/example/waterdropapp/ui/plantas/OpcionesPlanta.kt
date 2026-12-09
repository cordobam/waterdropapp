package com.example.waterdropapp.ui.plantas

import android.content.Context
import com.example.waterdropapp.R

object OpcionesPlanta {

    val UBICACIONES = listOf("interior", "exterior")
    val EXPOSICIONES = listOf("sol", "media_sombra", "sombra")

    fun etiquetasUbicacion(context: Context): List<String> = listOf(
        context.getString(R.string.plantas_location_indoor),
        context.getString(R.string.plantas_location_outdoor)
    )

    fun etiquetasExposicion(context: Context): List<String> = listOf(
        context.getString(R.string.plantas_exposure_sun),
        context.getString(R.string.plantas_exposure_partial),
        context.getString(R.string.plantas_exposure_shade)
    )

    fun posicionUbicacion(valor: String?): Int =
        UBICACIONES.indexOf(valor).takeIf { it >= 0 } ?: 0

    fun posicionExposicion(valor: String?): Int =
        EXPOSICIONES.indexOf(valor).takeIf { it >= 0 } ?: 1

    fun etiquetaUbicacion(context: Context, valor: String?): String =
        when (valor) {
            "exterior" -> context.getString(R.string.plantas_location_outdoor)
            else -> context.getString(R.string.plantas_location_indoor)
        }

    fun etiquetaExposicion(context: Context, valor: String?): String =
        when (valor) {
            "sol" -> context.getString(R.string.plantas_exposure_sun)
            "sombra" -> context.getString(R.string.plantas_exposure_shade)
            else -> context.getString(R.string.plantas_exposure_partial)
        }
}
