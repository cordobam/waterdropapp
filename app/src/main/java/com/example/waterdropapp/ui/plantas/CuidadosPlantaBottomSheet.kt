package com.example.waterdropapp.ui.plantas

import android.graphics.Color
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.annotation.RequiresApi
import androidx.lifecycle.lifecycleScope
import com.example.waterdropapp.R
import com.example.waterdropapp.data.local.dto.toDTO
import com.example.waterdropapp.data.local.model.CuidadoPlanta
import com.example.waterdropapp.data.local.model.DBHelper
import com.example.waterdropapp.data.local.model.Plantas
import com.example.waterdropapp.data.repository.CuidadoRepository
import com.example.waterdropapp.data.repository.PlantaRepository
import com.example.waterdropapp.domain.model.Estacion
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.button.MaterialButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.util.Locale

class CuidadosPlantaBottomSheet(
    private val plantaId: Int,
    private val nombrePlanta: String
) : BottomSheetDialogFragment() {

    @RequiresApi(Build.VERSION_CODES.O)
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val view = inflater.inflate(R.layout.layout_bottom_sheet_cuidados, container, false)
        view.findViewById<TextView>(R.id.tvCuidadosTitulo).text = nombrePlanta

        cargar(view, forzar = false)

        return view
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private fun cargar(view: View, forzar: Boolean) {
        val ctx = context ?: return
        val helper = DBHelper(ctx)
        val cuidadoRepository = CuidadoRepository(helper, ctx)
        val plantaRepository = PlantaRepository(helper, ctx)

        viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
            val planta = plantaRepository.getPlantasPorId(plantaId)
            val cuidado = try {
                if (forzar) {
                    cuidadoRepository.generarDesdeCatalogo(
                        plantaId = plantaId,
                        nombre = planta?.nombre ?: nombrePlanta,
                        ubicacion = planta?.ubicacion ?: "interior",
                        exposicion = planta?.exposicion ?: "media_sombra"
                    )
                } else {
                    cuidadoRepository.obtenerOCrearCuidado(plantaId)
                }
            } catch (e: Exception) {
                null
            }

            withContext(Dispatchers.Main) {
                if (!isAdded) return@withContext
                render(view, cuidado, planta)
            }
        }
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private fun render(view: View, cuidado: CuidadoPlanta?, planta: Plantas?) {
        val contenido = view.findViewById<View>(R.id.layoutContenido)
        val vacio = view.findViewById<View>(R.id.layoutVacio)
        val avisoGenerico = view.findViewById<TextView>(R.id.tvCuidadosGenerico)
        val btnGenerar = view.findViewById<MaterialButton>(R.id.btnGenerarCuidado)

        view.findViewById<TextView>(R.id.tvCuidadosTitulo).text = planta?.nombre ?: nombrePlanta

        val subtitulo = view.findViewById<TextView>(R.id.tvCuidadosSubtitulo)
        if (cuidado?.nombreCientifico.isNullOrBlank()) {
            subtitulo.visibility = View.GONE
        } else {
            subtitulo.visibility = View.VISIBLE
            subtitulo.text = cuidado?.nombreCientifico
        }

        val meta = view.findViewById<TextView>(R.id.tvCuidadosMeta)
        if (planta != null) {
            meta.text = getString(
                R.string.cuidados_meta,
                OpcionesPlanta.etiquetaUbicacion(requireContext(), planta.ubicacion),
                OpcionesPlanta.etiquetaExposicion(requireContext(), planta.exposicion),
                zonaLegible(cuidado?.zonaProvincia)
            )
        } else {
            meta.text = ""
        }

        if (cuidado == null) {
            contenido.visibility = View.GONE
            vacio.visibility = View.VISIBLE
            avisoGenerico.visibility = View.GONE
            view.findViewById<TextView>(R.id.tvCuidadosVacio).text = getString(R.string.cuidados_empty)
            btnGenerar.isEnabled = true
            btnGenerar.setOnClickListener { cargar(view, forzar = true) }
            return
        }

        contenido.visibility = View.VISIBLE
        vacio.visibility = View.GONE
        avisoGenerico.visibility = if (cuidado.esGenerico) View.VISIBLE else View.GONE

        val dto = cuidado.toDTO()
        val actual = Estacion.porMes(LocalDate.now())

        view.findViewById<TextView>(R.id.tvDiasPrimavera).text =
            dto.riegoPorEstacion[Estacion.PRIMAVERA]?.toString() ?: "-"
        view.findViewById<TextView>(R.id.tvDiasVerano).text =
            dto.riegoPorEstacion[Estacion.VERANO]?.toString() ?: "-"
        view.findViewById<TextView>(R.id.tvDiasOtono).text =
            dto.riegoPorEstacion[Estacion.OTONO]?.toString() ?: "-"
        view.findViewById<TextView>(R.id.tvDiasInvierno).text =
            dto.riegoPorEstacion[Estacion.INVIERNO]?.toString() ?: "-"

        destacar(
            view.findViewById(R.id.tvDiasPrimavera),
            view.findViewById(R.id.tvLabelPrimavera),
            actual == Estacion.PRIMAVERA
        )
        destacar(
            view.findViewById(R.id.tvDiasVerano),
            view.findViewById(R.id.tvLabelVerano),
            actual == Estacion.VERANO
        )
        destacar(
            view.findViewById(R.id.tvDiasOtono),
            view.findViewById(R.id.tvLabelOtono),
            actual == Estacion.OTONO
        )
        destacar(
            view.findViewById(R.id.tvDiasInvierno),
            view.findViewById(R.id.tvLabelInvierno),
            actual == Estacion.INVIERNO
        )

        view.findViewById<TextView>(R.id.tvLuz).text = texto(dto.luz)
        view.findViewById<TextView>(R.id.tvTemperatura).text = texto(dto.temperatura)
        view.findViewById<TextView>(R.id.tvHumedad).text = texto(dto.humedad)
        view.findViewById<TextView>(R.id.tvAbono).text = texto(dto.abono)
        view.findViewById<TextView>(R.id.tvPoda).text = texto(dto.poda)
        view.findViewById<TextView>(R.id.tvSustrato).text = texto(dto.sustrato)
        view.findViewById<TextView>(R.id.tvToxicidad).text = texto(dto.toxicidad)
        view.findViewById<TextView>(R.id.tvProblemas).text =
            if (dto.problemasComunes.isEmpty()) {
                getString(R.string.cuidados_no_data)
            } else {
                dto.problemasComunes.joinToString("\n") { "• $it" }
            }
        view.findViewById<TextView>(R.id.tvNotas).text = texto(dto.notas)
    }

    private fun destacar(diasView: TextView, labelView: TextView, activa: Boolean) {
        if (activa) {
            diasView.setTextColor(Color.parseColor("#3A7D44"))
            labelView.setTextColor(Color.parseColor("#3A7D44"))
            labelView.setTypeface(null, Typeface.BOLD)
        } else {
            diasView.setTextColor(Color.parseColor("#1A3A1F"))
            labelView.setTextColor(Color.parseColor("#888888"))
            labelView.setTypeface(null, Typeface.NORMAL)
        }
    }

    private fun texto(valor: String?): String =
        valor?.takeIf { it.isNotBlank() } ?: getString(R.string.cuidados_no_data)

    private fun zonaLegible(zona: String?): String = when (zona) {
        "calido" -> "cálido"
        "frio" -> "frío"
        "arido" -> "árido"
        "templado", null, "" -> "templado"
        else -> zona.replaceFirstChar {
            if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString()
        }
    }
}
