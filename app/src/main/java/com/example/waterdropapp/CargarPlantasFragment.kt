package com.example.waterdropapp

import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.fragment.app.Fragment
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
import com.example.waterdropapp.data.local.model.DBHelper
import com.example.waterdropapp.ui.plantas.AdapterPlantas
import com.example.waterdropapp.ui.plantas.OpcionesPlanta
import com.google.android.material.card.MaterialCardView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.io.File
import com.example.waterdropapp.ui.plantas.PlantasBottomSheet
import com.google.android.material.snackbar.Snackbar
import com.example.waterdropapp.data.repository.PlantaRepository
import com.example.waterdropapp.data.repository.GrupoRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext


class CargarPlantasFragment : Fragment(R.layout.fragment_cargar_plantas) {

    private lateinit var plantaRepo: PlantaRepository
    private lateinit var grupoRepo: GrupoRepository
    private lateinit var plantasAdapterAct: AdapterPlantas
    private var imagenPathGuardado: String? = null
    private lateinit var imgPreview: ImageView
    private lateinit var layoutPlaceholder: LinearLayout
    private lateinit var cardFoto: MaterialCardView
    private var imagenNuevaPath: String? = null
    private var imageViewActual: ImageView? = null
    private lateinit var safeContext: Context

    private val pickImage =
        registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            uri?.let {
                val path = guardarImagenInterna(it)
                imagenNuevaPath = path

                // Cambiamos visibilidad solo para la carga inicial (cuando no hay imageViewActual)
                if (imageViewActual == null) {
                    imgPreview.visibility = View.VISIBLE
                    layoutPlaceholder.visibility = View.GONE
                }

                // Determinamos cuál es el destino
                val targetImageView = imageViewActual ?: imgPreview

                // CARGA LA IMAGEN SIEMPRE (Quitamos el imageViewActual?.let)
                Glide.with(this)
                    .load(File(path))
                    .centerCrop()
                    .into(targetImageView)
            }
        }

    @RequiresApi(Build.VERSION_CODES.O)
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        //carga spinner con datos
        safeContext = requireContext()
        val helper = DBHelper(safeContext)
        plantaRepo = PlantaRepository(helper, safeContext)
        grupoRepo = GrupoRepository(helper)

        val spinnerGrupos = view.findViewById<Spinner>(R.id.spinnerGrupos)
        val grupos = grupoRepo.getGrupos()
        val nombresGrupos = grupos.map{it.nombre}
        val adapter = ArrayAdapter(
            requireContext(),
            android.R.layout.simple_spinner_item,
            nombresGrupos
        )

        adapter.setDropDownViewResource(androidx.appcompat.R.layout.support_simple_spinner_dropdown_item)
        spinnerGrupos.adapter = adapter

        val spinnerUbicacion = view.findViewById<Spinner>(R.id.spinnerUbicacion)
        val spinnerExposicion = view.findViewById<Spinner>(R.id.spinnerExposicion)
        configurarSpinner(spinnerUbicacion, OpcionesPlanta.etiquetasUbicacion(safeContext), 0)
        configurarSpinner(spinnerExposicion, OpcionesPlanta.etiquetasExposicion(safeContext), 1)

        // carga de foto
        layoutPlaceholder = view.findViewById<LinearLayout>(R.id.layoutPlaceholder)
        imgPreview = view.findViewById(R.id.imgPreview)
        cardFoto = view.findViewById<MaterialCardView>(R.id.cardSeleccionarFoto)

        cardFoto.setOnClickListener {
            imageViewActual = null
            pickImage.launch("image/*")
        }

        view.findViewById<Button>(R.id.btnGuardar).setOnClickListener {
            // seleccion de spinner
            val posicion = spinnerGrupos.selectedItemPosition
            if (posicion == AdapterView.INVALID_POSITION) {
                Toast.makeText(requireContext(), getString(R.string.plantas_select_group), Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val grupoSeleccionado = grupos[posicion]
            val codigoGrupo = grupoSeleccionado.grupo_id

            // plantas
            val nombre = view.findViewById<EditText>(R.id.etNombre).text.toString()
            val diasString = view.findViewById<EditText>(R.id.etDiasMax).text.toString()
            val dias = diasString.toIntOrNull() ?: 0
            val diasString_inv = view.findViewById<EditText>(R.id.etDiasMaxInvierno).text.toString()
            val dias_inv = diasString_inv.toIntOrNull() ?: 0
            val ubicacion = OpcionesPlanta.UBICACIONES[spinnerUbicacion.selectedItemPosition]
            val exposicion = OpcionesPlanta.EXPOSICIONES[spinnerExposicion.selectedItemPosition]
            //insert plantas
            val values = plantaRepo.putPlantas(nombre, dias, imagenNuevaPath, dias_inv, ubicacion, exposicion)

            // insert gruposplantas
            val valueInt: Int = values.toInt()
            val grupo_plantas = grupoRepo.putGruposPlantas(valueInt,codigoGrupo)

            Toast.makeText(
                requireContext(),
                getString(R.string.plantas_loaded_ok, nombre),
                Toast.LENGTH_SHORT
            ).show()
        }

        plantasAdapterAct = AdapterPlantas(
            modo = AdapterPlantas.Modo.ACTUALIZAR_PLANTAS,
            onEditarPlanta = { id -> editarPlantas(id) },
            onEliminarPlanta = { id -> eliminarPlantas(id) }
        )

        val botonverplantas = view.findViewById<Button>(R.id.btnVerPlantas)

        botonverplantas.setOnClickListener {
            viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                // 1. Obtenemos los DTOs de la base de datos
                val plantasDTO = plantaRepo.obtenerEstadoPlantas()

                withContext(Dispatchers.Main) {
                    // 2. Mostramos el Bottom Sheet
                    val sheet = PlantasBottomSheet(
                        listaPlantas = plantasDTO,
                        onEditar = { id -> editarPlantas(id) },
                        onEliminar = { id, vistaSheet -> eliminarPlantas(id,vistaSheet) }
                    )
                    sheet.show(parentFragmentManager, "PlantasSheet")
                }
            }
        }
    }

    @RequiresApi(Build.VERSION_CODES.O)
    fun editarPlantas(id:Int) {

        val dialogView = layoutInflater.inflate(
            R.layout.dialog_editar_planta,
            null
        )

        val etNombre = dialogView.findViewById<EditText>(R.id.etNombre)
        val etDias = dialogView.findViewById<EditText>(R.id.etDias)
        val etDiasInv = dialogView.findViewById<EditText>(R.id.etDiasInv)
        val spGrupos = dialogView.findViewById<Spinner>(R.id.spGrupos)
        val spUbicacion = dialogView.findViewById<Spinner>(R.id.spUbicacion)
        val spExposicion = dialogView.findViewById<Spinner>(R.id.spExposicion)
        val imgPlanta = dialogView.findViewById<ImageView>(R.id.imgPlantaEditar)
        val btnCambiarFoto = dialogView.findViewById<Button>(R.id.btnCambiarFoto)

        val plantaActual = plantaRepo.getPlantasPorId(id)

        etNombre.setText(plantaActual?.nombre)
        etDias.setText(plantaActual?.dias_max_sin_riego.toString())
        etDiasInv.setText(plantaActual?.dias_max_sin_riego_invierno.toString())

        configurarSpinner(
            spUbicacion,
            OpcionesPlanta.etiquetasUbicacion(requireContext()),
            OpcionesPlanta.posicionUbicacion(plantaActual?.ubicacion)
        )
        configurarSpinner(
            spExposicion,
            OpcionesPlanta.etiquetasExposicion(requireContext()),
            OpcionesPlanta.posicionExposicion(plantaActual?.exposicion)
        )

        imagenNuevaPath = plantaActual?.imagen_path

        // Mostrar imagen si tiene
        plantaActual?.imagen_path?.let { path ->
            Glide.with(requireContext())
                .load(File(path))
                .into(imgPlanta)
        }
        // Botón cambiar foto
        btnCambiarFoto.setOnClickListener {
            imageViewActual = imgPlanta
            pickImage.launch("image/*")
        }

        val grupos = grupoRepo.getGrupos()
        val nombresGrupos = grupos.map{it.nombre}

        val adapterSpinner = ArrayAdapter(
            requireContext(),
            android.R.layout.simple_spinner_item,
            nombresGrupos
        )

        adapterSpinner.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spGrupos.adapter = adapterSpinner

        // posicion del grupo actual
        val posicionGrupoActual = grupos.indexOfFirst {
            it.grupo_id == plantaActual?.grupo_id
        }

        if (posicionGrupoActual >= 0) {
            spGrupos.setSelection(posicionGrupoActual)
        }

        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setView(dialogView)
            .create()

        dialogView.findViewById<Button>(R.id.btnGuardar).setOnClickListener {

            // seleccion de spinner
            val posicion = spGrupos.selectedItemPosition

            val grupoSeleccionado = grupos[posicion]
            val codigoGrupo = grupoSeleccionado.grupo_id

            val nombre = etNombre.text.toString()
            val diasInt = etDias.text.toString().toIntOrNull() ?: 0
            val diasInt_inv = etDiasInv.text.toString().toIntOrNull() ?: 0
            val ubicacion = OpcionesPlanta.UBICACIONES[spUbicacion.selectedItemPosition]
            val exposicion = OpcionesPlanta.EXPOSICIONES[spExposicion.selectedItemPosition]

            // insert gruposplantas
            val grupo_plantas = grupoRepo.actualizarGrupoPlanta(id,codigoGrupo)

            plantaRepo.actualizarPlantas(id, nombre, diasInt, imagenNuevaPath, diasInt_inv, ubicacion, exposicion)
            Toast.makeText(requireContext(), getString(R.string.common_saved), Toast.LENGTH_SHORT).show()
            viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                val lista = plantaRepo.obtenerEstadoPlantas()
                withContext(Dispatchers.Main) {
                    plantasAdapterAct.submitList(lista)
                }
            }
            dialog.dismiss()
        }

        dialogView.findViewById<Button>(R.id.btnCancelar).setOnClickListener { dialog.dismiss() }

        dialog.show()
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private fun eliminarPlantas(id: Int, view: View? = null) {

        val filas = plantaRepo.softDeletePlanta(id, activo = false)

        if (filas > 0) {

            // Refrescamos primero la lista
            //plantasAdapterAct.submitList(db.obtenerEstadoPlantas())
            val snackbarView = view ?: requireView()
            viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                val listaActualizada = plantaRepo.obtenerEstadoPlantas()
                withContext(Dispatchers.Main) {
                    if (!isAdded) return@withContext
                    plantasAdapterAct.submitList(listaActualizada)

                Snackbar.make(snackbarView, safeContext.getString(R.string.common_plant_deleted), Snackbar.LENGTH_LONG)
                    .setAction(safeContext.getString(R.string.common_undo)) {
                            viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                                plantaRepo.softDeletePlanta(id, true)
                                val listaReactivada = plantaRepo.obtenerEstadoPlantas()
                                withContext(Dispatchers.Main) {
                                    plantasAdapterAct.submitList(listaReactivada)
                                }
                            }
                        }
                        .show()
                }
            }

        } else {
            Toast.makeText(requireContext(), getString(R.string.common_delete_failed), Toast.LENGTH_SHORT).show()
        }
    }

    private fun configurarSpinner(spinner: Spinner, etiquetas: List<String>, seleccion: Int) {
        val adapter = ArrayAdapter(
            requireContext(),
            android.R.layout.simple_spinner_item,
            etiquetas
        )
        adapter.setDropDownViewResource(androidx.appcompat.R.layout.support_simple_spinner_dropdown_item)
        spinner.adapter = adapter
        spinner.setSelection(seleccion.coerceIn(0, (etiquetas.size - 1).coerceAtLeast(0)))
    }

    fun guardarImagenInterna(uri: Uri): String {
        val inputStream = requireContext().contentResolver.openInputStream(uri)
        val fileName = "planta_${System.currentTimeMillis()}.jpg"
        val file = File(requireContext().filesDir, fileName)

        inputStream?.use { input ->
            file.outputStream().use { output ->
                input.copyTo(output)
            }
        }

        return file.absolutePath
    }
}