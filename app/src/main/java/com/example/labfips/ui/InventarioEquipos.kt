package com.example.labfips.ui

// Inventario local de demostración; no representa el inventario oficial de la UNSA.
object InventarioEquipos {

    private val equipos = buildMap {

        // Lab. Computación IV - 20 equipos
        for (i in 1..20) {
            put("20241103${i.toString().padStart(4, '0')}", "Lab. Computación IV")
        }

        // Lab. Redes - 20 equipos
        for (i in 21..40) {
            put("20241103${i.toString().padStart(4, '0')}", "Lab. Redes")
        }

        // Lab. Computación III - 20 equipos
        for (i in 41..60) {
            put("20241103${i.toString().padStart(4, '0')}", "Lab. Computación III")
        }

        // Lab. Computación II - 20 equipos
        for (i in 61..80) {
            put("20241103${i.toString().padStart(4, '0')}", "Lab. Computación II")
        }

        // Lab. Computación I - 20 equipos
        for (i in 81..100) {
            put("20241103${i.toString().padStart(4, '0')}", "Lab. Computación I")
        }

        // Conservar las asignaciones originales
        put("202411030014", "Lab. Redes")
        put("202411030027", "Lab. Computación III")
    }

    fun laboratorio(codigo: String): String? = equipos[codigo.trim()]
}