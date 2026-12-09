package com.example.waterdropapp.data.local.dto

import com.example.waterdropapp.data.local.model.CuidadoPlanta
import com.example.waterdropapp.domain.model.Estacion

data class CuidadoPlantaDTO(
    val plantaId: Int,
    val nombreCientifico: String?,
    val zonaProvincia: String,
    val riegoPorEstacion: Map<Estacion, Int>,
    val luz: String?,
    val temperatura: String?,
    val humedad: String?,
    val abono: String?,
    val poda: String?,
    val sustrato: String?,
    val toxicidad: String?,
    val problemasComunes: List<String>,
    val notas: String?,
    val esGenerico: Boolean
)

fun CuidadoPlanta.toDTO(): CuidadoPlantaDTO = CuidadoPlantaDTO(
    plantaId = plantaId,
    nombreCientifico = nombreCientifico,
    zonaProvincia = zonaProvincia,
    riegoPorEstacion = mapOf(
        Estacion.PRIMAVERA to riegoPrimaveraDias,
        Estacion.VERANO to riegoVeranoDias,
        Estacion.OTONO to riegoOtonoDias,
        Estacion.INVIERNO to riegoInviernoDias
    ),
    luz = luz,
    temperatura = temperatura,
    humedad = humedad,
    abono = abono,
    poda = poda,
    sustrato = sustrato,
    toxicidad = toxicidad,
    problemasComunes = problemasComunes,
    notas = notas,
    esGenerico = esGenerico
)
