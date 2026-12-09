package com.example.waterdropapp.data.local.dto

data class CatalogoCuidados(
    val version: Int? = null,
    val provincias_zonas: Map<String, String>? = null,
    val plantas: List<PlantaCuidadoCatalogo>? = null
)

data class PlantaCuidadoCatalogo(
    val nombre: String? = null,
    val alias: List<String>? = null,
    val nombre_cientifico: String? = null,
    val riego: RiegoCatalogo? = null,
    val factor_zona: Map<String, Double>? = null,
    val cuidados: TextosCuidadoCatalogo? = null
)

data class RiegoCatalogo(
    val interior: RiegoUbicacionCatalogo? = null,
    val exterior: RiegoUbicacionCatalogo? = null
)

data class RiegoUbicacionCatalogo(
    val base_dias: Map<String, Int>? = null,
    val factor_exposicion: Map<String, Double>? = null
)

data class TextosCuidadoCatalogo(
    val luz: String? = null,
    val temperatura: String? = null,
    val humedad: String? = null,
    val abono: String? = null,
    val poda: String? = null,
    val sustrato: String? = null,
    val toxicidad: String? = null,
    val problemas_comunes: List<String>? = null,
    val notas: String? = null
)
