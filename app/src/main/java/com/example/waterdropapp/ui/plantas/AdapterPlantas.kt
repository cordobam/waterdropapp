package com.example.waterdropapp.ui.plantas

import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.waterdropapp.R
import com.example.waterdropapp.data.local.dto.EstadoPlantasDTO
import java.io.File
import com.bumptech.glide.Glide
import com.google.android.material.card.MaterialCardView


class AdapterPlantas(
    private val modo: Modo,
    private val onAccionesClick: ((EstadoPlantasDTO) -> Unit)? = null,
    private val onEditarPlanta: ((Int) -> Unit)? = null,
    private val onEliminarPlanta: ((Int) -> Unit)? = null,
    private val onEditarClick: ((Int) -> Unit)? = null,
    private val onCuidadosClick: ((EstadoPlantasDTO) -> Unit)? = null
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    enum class Modo {
        MOSTRAR_PLANTAS,
        ACTUALIZAR_PLANTAS
    }
    private val items = mutableListOf<EstadoPlantasDTO>()

    fun submitList(lista: List<EstadoPlantasDTO>) {
        items.clear()
        items.addAll(lista)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)

        return when(viewType) {

            1 -> {
                val view = inflater.inflate(R.layout.item_plantas, parent, false)
                PlantaViewHolder(view)
            }

            else -> {
                val view = inflater.inflate(R.layout.item_planta_act, parent, false)
                PlantaActViewHolder(view)
            }
        }
    }

    override fun getItemViewType(position: Int): Int {
        return when(modo) {
             Modo.MOSTRAR_PLANTAS-> 1
            Modo.ACTUALIZAR_PLANTAS -> 2
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        val plantas = items[position]

        when(holder) {
            is  PlantaViewHolder-> holder.bind(plantas)
            is  PlantaActViewHolder-> holder.bind(plantas)
        }
    }

    override fun getItemCount() = items.size

    inner class PlantaViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val tvNombre = itemView.findViewById<TextView>(R.id.tvNombre)
        private val tvDias = itemView.findViewById<TextView>(R.id.tvDias)
        private val tvGruposNombres  = itemView.findViewById<TextView>(R.id.tvGruposNombres)

        private val imgPlanta = itemView.findViewById<ImageView>(R.id.imgPlanta)
        private val btnRegar = itemView.findViewById<MaterialCardView>(R.id.btnRegar)

        private val btnEditar = itemView.findViewById<MaterialCardView>(R.id.btnEditar)
        private val btnCuidados = itemView.findViewById<MaterialCardView>(R.id.btnCuidados)

        fun bind(dto: EstadoPlantasDTO) {
            tvNombre.text = dto.nombre


            if (dto.necesitaRiego) {
                tvDias.setTextColor(Color.parseColor("#C62828"))
                tvDias.text = itemView.context.getString(R.string.plantas_days_without_watering, dto.diasSinRegar)
            } else {
                tvDias.setTextColor(Color.parseColor("#2E7D32"))
                tvDias.text = itemView.context.getString(R.string.plantas_last_watering, dto.diasSinRegar)
            }

            tvGruposNombres.text = "${dto.nombreGrupos}"

            if (!dto.imagen_path.isNullOrEmpty()) {
                Glide.with(itemView.context)
                    .load(File(dto.imagen_path))
                    .placeholder(R.drawable.ic_planta)
                    .centerCrop()
                    .into(imgPlanta)
            } else {
                imgPlanta.setImageResource(R.drawable.ic_planta)
            }

            btnRegar.setOnClickListener {
                onAccionesClick?.invoke(dto)
            }

            btnEditar.setOnClickListener { onEditarClick?.invoke(dto.plantaId) }

            btnCuidados.visibility = if (onCuidadosClick != null) View.VISIBLE else View.GONE
            btnCuidados.setOnClickListener { onCuidadosClick?.invoke(dto) }
        }
    }

    inner class PlantaActViewHolder(itemView: View): RecyclerView.ViewHolder(itemView){
        private val nombrePlanta = itemView.findViewById<TextView>(R.id.tvNombrePlantaAct)
        private val nombreGrupo = itemView.findViewById<TextView>(R.id.tvGrupoAct)
        private val botonActualizarPlanta = itemView.findViewById<Button>(R.id.btnActualizarPlantaAct)
        private val botonEliminarPlanta = itemView.findViewById<Button>(R.id.btnEliminarPlanta)
        fun bind(dto: EstadoPlantasDTO){
            nombrePlanta.text = dto.nombre
            nombreGrupo.text = dto.nombreGrupos
            botonActualizarPlanta.setOnClickListener {
                onEditarPlanta?.invoke(dto.plantaId)
            }
            botonEliminarPlanta.setOnClickListener {
                onEliminarPlanta?.invoke(dto.plantaId)
            }

        }
    }
}