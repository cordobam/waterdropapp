package com.example.waterdropapp.data.repository

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.util.Log
import com.example.waterdropapp.data.local.dto.CatalogoCuidados
import com.example.waterdropapp.data.local.dto.PlantaCuidadoCatalogo
import com.example.waterdropapp.data.local.dto.RiegoUbicacionCatalogo
import com.example.waterdropapp.data.local.model.CuidadoPlanta
import com.example.waterdropapp.data.local.model.DBHelper
import com.example.waterdropapp.data.local.model.DBHelper.Companion.TABLE_NAME_CUIDADOS
import com.example.waterdropapp.data.local.model.DBHelper.Companion.TABLE_NAME_PLANTAS
import com.example.waterdropapp.data.local.prefs.SeasonPrefs
import com.google.gson.Gson
import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

class CuidadoRepository(
    private val db: DBHelper,
    private val context: Context
) {

    private data class DatosPlanta(
        val nombre: String,
        val ubicacion: String,
        val exposicion: String
    )

    fun getCuidado(plantaId: Int): CuidadoPlanta? {
        val cursor = db.readableDatabase.rawQuery(
            "SELECT * FROM $TABLE_NAME_CUIDADOS WHERE planta_id = ?",
            arrayOf(plantaId.toString())
        )

        var cuidado: CuidadoPlanta? = null
        if (cursor.moveToFirst()) {
            cuidado = CuidadoPlanta(
                cuidadoId = cursor.getInt(cursor.getColumnIndexOrThrow("cuidado_id")),
                plantaId = cursor.getInt(cursor.getColumnIndexOrThrow("planta_id")),
                nombreCientifico = cursor.getString(cursor.getColumnIndexOrThrow("nombre_cientifico")),
                zonaProvincia = cursor.getString(cursor.getColumnIndexOrThrow("zona_provincia")) ?: ZONA_DEFAULT,
                riegoPrimaveraDias = cursor.getInt(cursor.getColumnIndexOrThrow("riego_primavera_dias")),
                riegoVeranoDias = cursor.getInt(cursor.getColumnIndexOrThrow("riego_verano_dias")),
                riegoOtonoDias = cursor.getInt(cursor.getColumnIndexOrThrow("riego_otono_dias")),
                riegoInviernoDias = cursor.getInt(cursor.getColumnIndexOrThrow("riego_invierno_dias")),
                luz = cursor.getString(cursor.getColumnIndexOrThrow("luz")),
                temperatura = cursor.getString(cursor.getColumnIndexOrThrow("temperatura")),
                humedad = cursor.getString(cursor.getColumnIndexOrThrow("humedad")),
                abono = cursor.getString(cursor.getColumnIndexOrThrow("abono")),
                poda = cursor.getString(cursor.getColumnIndexOrThrow("poda")),
                sustrato = cursor.getString(cursor.getColumnIndexOrThrow("sustrato")),
                toxicidad = cursor.getString(cursor.getColumnIndexOrThrow("toxicidad")),
                problemasComunes = splitProblemas(cursor.getString(cursor.getColumnIndexOrThrow("problemas_comunes"))),
                notas = cursor.getString(cursor.getColumnIndexOrThrow("notas")),
                esGenerico = cursor.getInt(cursor.getColumnIndexOrThrow("es_generico")) == 1,
                catalogoVersion = cursor.getInt(cursor.getColumnIndexOrThrow("catalogo_version")),
                fechaGeneracion = cursor.getString(cursor.getColumnIndexOrThrow("fecha_generacion"))
            )
        }
        cursor.close()
        return cuidado
    }

    /**
     * Devuelve el cuidado guardado. Si no existe, o si es genérico y ahora hay match
     * exacto en el catálogo, o si el catálogo tiene una versión más nueva, lo regenera.
     */
    fun obtenerOCrearCuidado(plantaId: Int): CuidadoPlanta? {
        val datos = datosPlanta(plantaId) ?: return null
        val actual = getCuidado(plantaId)
        val catalogo = cargarCatalogo()
        val versionCatalogo = catalogo?.version ?: 0

        if (actual == null) {
            return generarDesdeCatalogo(
                plantaId = plantaId,
                nombre = datos.nombre,
                ubicacion = datos.ubicacion,
                exposicion = datos.exposicion
            )
        }

        val hayMatchExacto = buscarPlanta(catalogo, datos.nombre) != null
        val versionNueva = versionCatalogo > 0 && actual.catalogoVersion < versionCatalogo
        val dejoDeSerGenerico = actual.esGenerico && hayMatchExacto

        return if (versionNueva || dejoDeSerGenerico) {
            generarDesdeCatalogo(
                plantaId = plantaId,
                nombre = datos.nombre,
                ubicacion = datos.ubicacion,
                exposicion = datos.exposicion
            )
        } else {
            actual
        }
    }

    fun generarDesdeCatalogo(
        plantaId: Int,
        nombre: String,
        ubicacion: String,
        exposicion: String,
        provincia: String? = null
    ): CuidadoPlanta? {
        return try {
            val catalogo = cargarCatalogo()
            val zona = resolverZona(catalogo, provincia ?: provinciaConfigurada())
            val entrada = buscarPlanta(catalogo, nombre)
            val esGenerico = entrada == null
            val entradaUsada = entrada ?: buscarGenerico(catalogo)

            val ubicacionNormalizada = normalizar(ubicacion).ifEmpty { UBICACION_DEFAULT }
            val exposicionNormalizada = normalizar(exposicion).ifEmpty { EXPOSICION_DEFAULT }

            val riegoUbicacion = riegoParaUbicacion(entradaUsada, ubicacionNormalizada)
            val dias = if (riegoUbicacion != null) {
                calcularDias(entradaUsada, riegoUbicacion, zona, exposicionNormalizada)
            } else {
                diasDesdePlanta(plantaId)
            }

            val textos = entradaUsada?.cuidados
            guardar(
                plantaId = plantaId,
                nombreCientifico = entradaUsada?.nombre_cientifico,
                zona = zona,
                dias = dias,
                luz = textos?.luz,
                temperatura = textos?.temperatura,
                humedad = textos?.humedad,
                abono = textos?.abono,
                poda = textos?.poda,
                sustrato = textos?.sustrato,
                toxicidad = textos?.toxicidad,
                problemasComunes = textos?.problemas_comunes ?: emptyList(),
                notas = textos?.notas,
                esGenerico = esGenerico,
                catalogoVersion = catalogo?.version ?: 0
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error al generar cuidado para la planta $plantaId", e)
            null
        }
    }

    fun eliminar(plantaId: Int) {
        db.writableDatabase.delete(
            TABLE_NAME_CUIDADOS,
            "planta_id = ?",
            arrayOf(plantaId.toString())
        )
    }

    private fun guardar(
        plantaId: Int,
        nombreCientifico: String?,
        zona: String,
        dias: Map<String, Int>,
        luz: String?,
        temperatura: String?,
        humedad: String?,
        abono: String?,
        poda: String?,
        sustrato: String?,
        toxicidad: String?,
        problemasComunes: List<String>,
        notas: String?,
        esGenerico: Boolean,
        catalogoVersion: Int
    ): CuidadoPlanta? {
        val values = ContentValues().apply {
            put("planta_id", plantaId)
            put("nombre_cientifico", nombreCientifico)
            put("zona_provincia", zona)
            put("riego_primavera_dias", dias[PRIMAVERA] ?: DIAS_DEFAULT)
            put("riego_verano_dias", dias[VERANO] ?: DIAS_DEFAULT)
            put("riego_otono_dias", dias[OTONO] ?: DIAS_DEFAULT)
            put("riego_invierno_dias", dias[INVIERNO] ?: DIAS_DEFAULT)
            put("luz", luz)
            put("temperatura", temperatura)
            put("humedad", humedad)
            put("abono", abono)
            put("poda", poda)
            put("sustrato", sustrato)
            put("toxicidad", toxicidad)
            put("problemas_comunes", problemasComunes.joinToString(SEPARADOR_PROBLEMAS))
            put("notas", notas)
            put("es_generico", if (esGenerico) 1 else 0)
            put("catalogo_version", catalogoVersion)
            put("fecha_generacion", SimpleDateFormat(FORMATO_FECHA, Locale.getDefault()).format(Date()))
        }

        db.writableDatabase.insertWithOnConflict(
            TABLE_NAME_CUIDADOS,
            null,
            values,
            SQLiteDatabase.CONFLICT_REPLACE
        )

        return getCuidado(plantaId)
    }

    private fun calcularDias(
        planta: PlantaCuidadoCatalogo?,
        riegoUbicacion: RiegoUbicacionCatalogo,
        zona: String,
        exposicion: String
    ): Map<String, Int> {
        val factorZona = valorMapa(planta?.factor_zona, zona) ?: 1.0
        val factorExposicion = valorMapa(riegoUbicacion.factor_exposicion, exposicion) ?: 1.0

        return ESTACIONES.associateWith { estacion ->
            val base = valorMapa(riegoUbicacion.base_dias, estacion) ?: DIAS_DEFAULT
            max(1, (base * factorZona * factorExposicion).roundToInt())
        }
    }

    private fun riegoParaUbicacion(
        planta: PlantaCuidadoCatalogo?,
        ubicacion: String
    ): RiegoUbicacionCatalogo? {
        if (planta?.riego == null) return null
        return if (ubicacion == EXTERIOR) {
            planta.riego.exterior ?: planta.riego.interior
        } else {
            planta.riego.interior ?: planta.riego.exterior
        }
    }

    private fun diasDesdePlanta(plantaId: Int): Map<String, Int> {
        val cursor = db.readableDatabase.rawQuery(
            "SELECT dias_max_sin_riego, dias_max_sin_riego_invierno FROM $TABLE_NAME_PLANTAS WHERE planta_id = ?",
            arrayOf(plantaId.toString())
        )

        var verano = DIAS_DEFAULT
        var invierno = DIAS_DEFAULT
        if (cursor.moveToFirst()) {
            verano = cursor.getInt(0).coerceAtLeast(1)
            invierno = cursor.getInt(1).coerceAtLeast(1)
        }
        cursor.close()

        return mapOf(
            PRIMAVERA to verano,
            VERANO to verano,
            OTONO to invierno,
            INVIERNO to invierno
        )
    }

    private fun datosPlanta(plantaId: Int): DatosPlanta? {
        val cursor = db.readableDatabase.rawQuery(
            "SELECT nombre, ubicacion, exposicion FROM $TABLE_NAME_PLANTAS WHERE planta_id = ?",
            arrayOf(plantaId.toString())
        )

        var datos: DatosPlanta? = null
        if (cursor.moveToFirst()) {
            datos = DatosPlanta(
                nombre = cursor.getString(0) ?: "",
                ubicacion = cursor.getString(1) ?: UBICACION_DEFAULT,
                exposicion = cursor.getString(2) ?: EXPOSICION_DEFAULT
            )
        }
        cursor.close()
        return datos
    }

    private fun resolverZona(catalogo: CatalogoCuidados?, provincia: String): String {
        val provinciaNormalizada = normalizar(provincia)
        val zona = catalogo?.provincias_zonas?.entries
            ?.firstOrNull { normalizar(it.key) == provinciaNormalizada }
            ?.value
        return normalizar(zona).ifEmpty { ZONA_DEFAULT }
    }

    private fun buscarPlanta(catalogo: CatalogoCuidados?, nombre: String): PlantaCuidadoCatalogo? {
        val buscado = normalizar(nombre)
        if (buscado.isEmpty() || buscado == normalizar(GENERICO)) return null

        return catalogo?.plantas?.firstOrNull { planta ->
            normalizar(planta.nombre) == buscado ||
                planta.alias?.any { normalizar(it) == buscado } == true
        }
    }

    private fun buscarGenerico(catalogo: CatalogoCuidados?): PlantaCuidadoCatalogo? {
        val buscado = normalizar(GENERICO)
        return catalogo?.plantas?.firstOrNull { planta ->
            normalizar(planta.nombre) == buscado ||
                planta.alias?.any { normalizar(it) == buscado } == true
        }
    }

    private fun cargarCatalogo(): CatalogoCuidados? {
        catalogoCache?.let { return it }

        return try {
            val json = context.assets.open(ASSET_CATALOGO).bufferedReader().use { it.readText() }
            val catalogo = GSON.fromJson(json, CatalogoCuidados::class.java)
            catalogoCache = catalogo
            catalogo
        } catch (e: Exception) {
            Log.e(TAG, "No se pudo leer $ASSET_CATALOGO", e)
            null
        }
    }

    private fun provinciaConfigurada(): String =
        runCatching { SeasonPrefs.create(context).load().ciudad }.getOrDefault("Córdoba")

    private fun splitProblemas(valor: String?): List<String> =
        valor?.split(SEPARADOR_PROBLEMAS)
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?: emptyList()

    private fun <T> valorMapa(mapa: Map<String, T>?, clave: String): T? {
        if (mapa == null) return null
        val buscada = normalizar(clave)
        return mapa.entries.firstOrNull { normalizar(it.key) == buscada }?.value
    }

    companion object {
        private const val TAG = "CuidadoRepository"
        private const val ASSET_CATALOGO = "cuidados_plantas.json"
        private const val ZONA_DEFAULT = "templado"
        private const val UBICACION_DEFAULT = "interior"
        private const val EXPOSICION_DEFAULT = "media_sombra"
        private const val EXTERIOR = "exterior"
        private const val GENERICO = "generico"
        private const val DIAS_DEFAULT = 7
        private const val SEPARADOR_PROBLEMAS = "||"
        private const val FORMATO_FECHA = "yyyy-MM-dd HH:mm:ss"

        private const val PRIMAVERA = "primavera"
        private const val VERANO = "verano"
        private const val OTONO = "otono"
        private const val INVIERNO = "invierno"
        private val ESTACIONES = listOf(PRIMAVERA, VERANO, OTONO, INVIERNO)

        private val GSON = Gson()

        @Volatile
        private var catalogoCache: CatalogoCuidados? = null
    }
}

private fun normalizar(valor: String?): String {
    if (valor.isNullOrBlank()) return ""

    val sinAcentos = Normalizer.normalize(valor, Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "")

    return sinAcentos.lowercase(Locale.ROOT)
        .replace(Regex("[^a-z0-9]+"), "_")
        .trim('_')
}
