package com.example.waterdropapp

import android.content.Context
import android.graphics.Rect
import android.icu.text.SimpleDateFormat
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.fragment.app.Fragment
import android.view.View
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
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.waterdropapp.data.local.dto.EstadoPlantasDTO
import com.example.waterdropapp.data.local.model.DBHelper
import com.example.waterdropapp.domain.model.FiltroRiego
import com.example.waterdropapp.domain.model.TipoActividad
import com.example.waterdropapp.ui.grupos.AdapterGrupos
import com.example.waterdropapp.ui.plantas.AdapterPlantas
import com.google.android.material.chip.ChipGroup
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.android.material.tabs.TabLayout
import java.util.Date
import java.util.Locale
import com.example.waterdropapp.data.repository.ActividadRepository
import com.example.waterdropapp.data.repository.PlantaRepository
import com.example.waterdropapp.data.repository.GrupoRepository
import com.example.waterdropapp.ui.grupos.GruposBottomSheet
import com.example.waterdropapp.ui.plantas.CuidadosPlantaBottomSheet
import com.example.waterdropapp.ui.plantas.OpcionesPlanta
import com.example.waterdropapp.ui.plantas.PlantasAccionesSheet
import com.example.waterdropapp.ui.plantas.PlantasBottomSheet
import com.google.android.material.snackbar.Snackbar
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext


class PlantasFragment : Fragment(R.layout.fragment_plantas) {

    private lateinit var plantasAdapter: AdapterPlantas
    private lateinit var gruposAdapter: AdapterGrupos
    private lateinit var plantaRepo: PlantaRepository
    private lateinit var grupoRepo: GrupoRepository
    private lateinit var actividadRepo: ActividadRepository
    private lateinit var safeContext: Context
    private var fechaHoy: String = ""
    private var imagenNuevaPath: String? = null
    private var imageViewActual: ImageView? = null
    private lateinit var imgPreview: ImageView
    private lateinit var layoutPlaceholder: LinearLayout
    private var cargaPorGrupoPendiente = false

    private var filtroActual = FiltroRiego.TODAS
    private var currentTab = 0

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

        //db = DBHelper(requireContext())
        safeContext = requireContext()
        val helper = DBHelper(safeContext)
        plantaRepo = PlantaRepository(helper, safeContext)
        grupoRepo = GrupoRepository(helper)
        actividadRepo = ActividadRepository(helper, safeContext)

        // Dentro de tu Fragment, por ejemplo en onViewCreated:
        val fab = view.findViewById<FloatingActionButton>(R.id.fabPrincipal)

        fab.setOnClickListener {
            val args = Bundle().apply { putInt("targetTab", currentTab) }
            val fragment = CargasVariasFragment().apply { arguments = args }
            requireActivity().supportFragmentManager.beginTransaction()
                .replace(R.id.container, fragment)
                .addToBackStack(null)  // permite volver con el botón atrás
                .commit()
        }

        fechaHoy = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())

        plantasAdapter = AdapterPlantas (
            modo = AdapterPlantas.Modo.MOSTRAR_PLANTAS,
            onAccionesClick = { dto ->
                abrirAcciones(dto)
            },
            onEditarClick = {plantaId ->
                viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                    val estado = plantaRepo.obtenerEstadoPlantasxId(plantaId)
                    withContext(Dispatchers.Main) {
                        val sheet = PlantasBottomSheet(
                            listaPlantas = if(estado != null) listOf(estado) else emptyList(),
                            onEditar = {id -> editarPlantas(id)},
                            onEliminar = {id , view -> eliminarPlantas(id, view) },
                            mostrarBuscador = false
                        )
                        sheet.show(parentFragmentManager, "EditarPlantaSheet")
                    }
                }
            },
            onCuidadosClick = { dto ->
                val sheet = CuidadosPlantaBottomSheet(dto.plantaId, dto.nombre)
                sheet.show(parentFragmentManager, "CuidadosPlantaSheet")
            }
        )


        // me sirve para tener dos botones y que cada uno haga algo
        gruposAdapter = AdapterGrupos(
            modo = AdapterGrupos.Modo.MOSTRAR_GRUPOS,
            onVerGrupo = {grupoId ->

                cargarPlantasPorGrupo(grupoId)
            },
            onRegarGrupo = {grupoId ->
                viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                    actividadRepo.putRiegoPorGrupo(grupoId, fechaHoy)
                    withContext(Dispatchers.Main) {
                        if (!isAdded) return@withContext
                        cargarGrupos()
                        Toast.makeText(safeContext, safeContext.getString(R.string.plantas_toast_group_watered), Toast.LENGTH_SHORT).show()
                    }
                }
            },
            onEditarClick = {grupoId ->
                val estado = grupoRepo.getGruposxId(grupoId)
                val sheet = GruposBottomSheet(
                    listaGrupos = if(estado != null) listOf(estado) else emptyList(),
                    onEditar = {id -> editarGrupo(id)},
                    onEliminar = {id , view -> eliminarGrupo(id, view) },
                    mostrarBuscador = false
                )
                sheet.show(parentFragmentManager, "EditarPlantaSheet")
            }
        )

        // recycler view
        val recyclerView = view.findViewById<RecyclerView>(R.id.rvPlantas)
        recyclerView.layoutManager = LinearLayoutManager(requireContext())
        recyclerView.adapter = plantasAdapter

        // para hacer el filtro de la plantas

        val chipGroup = view.findViewById<ChipGroup>(R.id.chipGroupFiltro)

        chipGroup.setOnCheckedStateChangeListener  { group, checkedIds  ->
            val chipId = checkedIds.firstOrNull()

            filtroActual  = when (chipId) {
                R.id.chipTodas -> FiltroRiego.TODAS
                R.id.chipProximas -> FiltroRiego.PROXIMAS
                R.id.chipVencidas -> FiltroRiego.VENCIDAS
                else -> FiltroRiego.TODAS
            }

            viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                val lista = plantaRepo.obtenerEstadoPlantasXRiego(filtroActual)
                val listaOrdenada = lista.sortedByDescending { it.diasSinRegar }

                withContext(Dispatchers.Main) {
                    plantasAdapter.submitList(listaOrdenada)
                }
            }
        }

        // para el espaciado
        recyclerView.addItemDecoration(
            object : RecyclerView.ItemDecoration() {
                override fun getItemOffsets(outRect: Rect, view: View,
                                            parent: RecyclerView, state: RecyclerView.State) {
                    outRect.bottom = 16
                }
            }
        )

        // carga principal
        cargarPlantas()
        chipGroup.visibility = View.VISIBLE

        // tabs
        val tabLayout = view.findViewById<TabLayout>(R.id.tabLayout)
        tabLayout.getTabAt(0)?.select()
        currentTab = 0

        tabLayout.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab) {
                currentTab = tab.position
                when (tab.position) {
                    0 -> {
                        recyclerView.adapter = plantasAdapter
                        chipGroup.visibility = View.VISIBLE
                        if (cargaPorGrupoPendiente) {
                            cargaPorGrupoPendiente = false
                        } else {
                            cargarPlantas()
                        }
                    }
                    1 -> {
                        recyclerView.adapter = gruposAdapter
                        chipGroup.visibility = View.GONE
                        cargarGrupos()
                    }
                }
            }

            override fun onTabUnselected(tab: TabLayout.Tab) {}
            override fun onTabReselected(tab: TabLayout.Tab) {}
        })

    }

    @RequiresApi(Build.VERSION_CODES.O)
    fun cargarPlantas() {
        viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
            val lista = plantaRepo.obtenerEstadoPlantas()
            val listaOrdenada = lista.sortedByDescending { it.diasSinRegar }
            withContext(Dispatchers.Main) {
                plantasAdapter.submitList(listaOrdenada)
            }
        }
    }

    private fun cargarGrupos() {
        val grupos = grupoRepo.getEstadosGrupos()
        gruposAdapter.submitList(grupos)
    }

    // me sirve para seleccionar el otro tab y mostrar las plantas ahi
    @RequiresApi(Build.VERSION_CODES.O)
    private fun cargarPlantasPorGrupo(grupoId: Int) {
        //val plantas = db.obtenerEstadoPlantasPorGrupo(grupoId)
        //plantasAdapter.submitList(plantas)
        cargaPorGrupoPendiente = true

        val tabLayout = view?.findViewById<TabLayout>(R.id.tabLayout)
        tabLayout?.getTabAt(0)?.select()   // tab Plantas

        viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
            val plantas = plantaRepo.obtenerEstadoPlantasPorGrupo(grupoId)
            withContext(Dispatchers.Main) {
                plantasAdapter.submitList(plantas)
            }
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
            recargarConFiltro()
            dialog.dismiss()
        }

        dialogView.findViewById<Button>(R.id.btnCancelar).setOnClickListener { dialog.dismiss() }

        dialog.show()
    }

    fun editarGrupo(id:Int) {
        val dialogView = layoutInflater.inflate(R.layout.dialog_editar_grupo, null)

        val etNombreGrupo = dialogView.findViewById<EditText>(R.id.etNombreGrupoEdit)
        etNombreGrupo.setText(grupoRepo.getGrupos().firstOrNull { it.grupo_id == id }?.nombre.orEmpty())

        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setView(dialogView)
            .create()

        dialogView.findViewById<Button>(R.id.btnGuardarGrupo).setOnClickListener {
            val nombre = etNombreGrupo.text.toString()
            grupoRepo.actualizarGrupos(id, nombre)
            Toast.makeText(requireContext(), getString(R.string.common_saved), Toast.LENGTH_SHORT).show()
            gruposAdapter.submitList(grupoRepo.getEstadosGrupos())
            dialog.dismiss()
        }

        dialogView.findViewById<Button>(R.id.btnCancelarGrupo).setOnClickListener { dialog.dismiss() }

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
                val listaActualizada = plantaRepo.obtenerEstadoPlantasXRiego(filtroActual)
                withContext(Dispatchers.Main) {
                    if (!isAdded) return@withContext
                    plantasAdapter.submitList(listaActualizada)

                    Snackbar.make(snackbarView, safeContext.getString(R.string.common_plant_deleted), Snackbar.LENGTH_LONG)
                        .setAction(safeContext.getString(R.string.common_undo)) {
                            viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                                plantaRepo.softDeletePlanta(id, true)
                                val listaReactivada = plantaRepo.obtenerEstadoPlantasXRiego(filtroActual)
                                withContext(Dispatchers.Main) {
                                    plantasAdapter.submitList(listaReactivada)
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

    private fun eliminarGrupo(id: Int , view: View? = null) {

        val filas = grupoRepo.softDeleteGrupo(id,false)

        if (filas > 0) {

            // Refrescamos la lista primero
            //gruposAdapterAct.submitList(db.getEstadosGrupos())
            val snackbarView = view ?: requireView()
            val listaActualizada = grupoRepo.getEstadosGrupos()

            gruposAdapter.submitList(listaActualizada)

            Snackbar.make(snackbarView, getString(R.string.common_group_deleted), Snackbar.LENGTH_LONG)
                .setAction(getString(R.string.common_undo)) {

                    grupoRepo.softDeleteGrupo(id , true)
                    val listaReactivada = grupoRepo.getEstadosGrupos()
                    gruposAdapter.submitList(listaReactivada)
                }
                .show()

        } else {
            Toast.makeText(requireContext(), getString(R.string.common_delete_failed), Toast.LENGTH_SHORT).show()
        }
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

    @RequiresApi(Build.VERSION_CODES.O)
    private fun recargarConFiltro() {
        viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
            val lista = plantaRepo.obtenerEstadoPlantasXRiego(filtroActual)
            val listaOrdenada = lista.sortedByDescending { it.diasSinRegar }
            withContext(Dispatchers.Main) {
                plantasAdapter.submitList(listaOrdenada)
            }
        }
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private fun abrirAcciones(dto: EstadoPlantasDTO) {
        val sheet = PlantasAccionesSheet(
            plantaId = dto.plantaId,
            nombrePlanta = dto.nombre,
            onAccion = { id, tipo -> confirmarActividad(id, tipo) }
        )
        sheet.show(parentFragmentManager, "AccionesPlantaSheet")
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private fun confirmarActividad(plantaId: Int, tipo: TipoActividad) {
        val verbo = getString(verboRes(tipo))

        MaterialAlertDialogBuilder(requireContext())
            .setTitle(getString(R.string.plantas_confirm_title, getString(tipoRes(tipo))))
            .setMessage(getString(R.string.plantas_confirm_message, verbo))
            .setPositiveButton(getString(R.string.common_yes)) { _, _ ->
                viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                    actividadRepo.putActividad(plantaId, tipo, fechaHoy)
                    withContext(Dispatchers.Main) {
                        if (!isAdded) return@withContext
                        recargarConFiltro()
                        Toast.makeText(
                            safeContext,
                            mensajeRegistrado(tipo, safeContext),
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
            .setNegativeButton(getString(R.string.common_cancel), null)
            .show()
    }

    private fun verboRes(tipo: TipoActividad): Int = when (tipo) {
        TipoActividad.RIEGO -> R.string.verb_water
        TipoActividad.ABONADO -> R.string.verb_fertilize
        TipoActividad.PODADO -> R.string.verb_prune
    }

    private fun tipoRes(tipo: TipoActividad): Int = when (tipo) {
        TipoActividad.RIEGO -> R.string.tipo_riego
        TipoActividad.ABONADO -> R.string.tipo_abonado
        TipoActividad.PODADO -> R.string.tipo_podado
    }

    private fun mensajeRegistrado(tipo: TipoActividad, ctx: Context): String {
        return when (tipo) {
            TipoActividad.RIEGO -> ctx.getString(R.string.plantas_msg_watered_done)
            TipoActividad.ABONADO -> ctx.getString(R.string.plantas_msg_fertilized_done)
            TipoActividad.PODADO -> ctx.getString(R.string.plantas_msg_pruned_done)
        }
    }
}