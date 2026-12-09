package com.example.waterdropapp.data.local.model

data class CuidadoPlanta(
    val cuidadoId: Int,
    val plantaId: Int,
    val nombreCientifico: String?,
    val zonaProvincia: String,
    val riegoPrimaveraDias: Int,
    val riegoVeranoDias: Int,
    val riegoOtonoDias: Int,
    val riegoInviernoDias: Int,
    val luz: String?,
    val temperatura: String?,
    val humedad: String?,
    val abono: String?,
    val poda: String?,
    val sustrato: String?,
    val toxicidad: String?,
    val problemasComunes: List<String>,
    val notas: String?,
    val esGenerico: Boolean,
    val catalogoVersion: Int,
    val fechaGeneracion: String?
)
