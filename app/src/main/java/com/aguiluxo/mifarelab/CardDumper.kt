package com.aguiluxo.mifarelab

import android.nfc.tech.MifareClassic
import java.io.IOException

/**
 * Resultado del volcado de un sector.
 */
data class SectorResult(
    val sector: Int,
    val keyType: String?,      // "A", "B" o null si no se pudo autenticar
    val key: ByteArray?,       // la clave que funcionó
    val blocks: List<ByteArray>, // bloques en crudo (16 bytes cada uno); vacío si falló auth
    val firstBlock: Int,
    val blockCount: Int
)

/**
 * Volcado completo de una tarjeta.
 */
data class CardDump(
    val uid: ByteArray,
    val sakType: String,
    val sizeLabel: String,
    val sectorCount: Int,
    val sectors: List<SectorResult>,
    val timestamp: Long = System.currentTimeMillis()
) {
    /** Devuelve los datos en crudo como un único array lineal (bloques en orden). */
    fun toLinearBytes(): ByteArray {
        val out = ArrayList<Byte>()
        for (s in sectors) {
            for (b in s.blocks) out.addAll(b.toList())
        }
        return out.toByteArray()
    }
}

object CardDumper {

    /**
     * Vuelca una tarjeta MifareClassic ya conectada por Android.
     * Prueba cada clave del diccionario (A y luego B) por sector.
     */
    fun dump(mfc: MifareClassic, uid: ByteArray): CardDump {
        mfc.connect()
        try {
            val sizeLabel = when (mfc.size) {
                MifareClassic.SIZE_1K -> "Classic 1K"
                MifareClassic.SIZE_2K -> "Classic 2K"
                MifareClassic.SIZE_4K -> "Classic 4K"
                MifareClassic.SIZE_MINI -> "Classic Mini"
                else -> "Classic (${mfc.size} B)"
            }
            val sectorCount = mfc.sectorCount
            val sectors = ArrayList<SectorResult>(sectorCount)

            for (sector in 0 until sectorCount) {
                val first = mfc.sectorToBlock(sector)
                val count = mfc.getBlockCountInSector(sector)

                var usedKey: ByteArray? = null
                var usedType: String? = null

                // Probar clave A
                for (k in KeyDictionary.KEYS) {
                    if (tryAuth(mfc, sector, k, true)) {
                        usedKey = k; usedType = "A"; break
                    }
                }
                // Si A falla, probar B
                if (usedType == null) {
                    for (k in KeyDictionary.KEYS) {
                        if (tryAuth(mfc, sector, k, false)) {
                            usedKey = k; usedType = "B"; break
                        }
                    }
                }

                val blocks = ArrayList<ByteArray>()
                if (usedType != null) {
                    for (b in 0 until count) {
                        val blockIndex = first + b
                        try {
                            blocks.add(mfc.readBlock(blockIndex))
                        } catch (e: IOException) {
                            blocks.add(ByteArray(16)) // bloque ilegible -> ceros
                        }
                    }
                }

                sectors.add(
                    SectorResult(
                        sector = sector,
                        keyType = usedType,
                        key = usedKey,
                        blocks = blocks,
                        firstBlock = first,
                        blockCount = count
                    )
                )
            }

            return CardDump(
                uid = uid,
                sakType = sizeLabel,
                sizeLabel = sizeLabel,
                sectorCount = sectorCount,
                sectors = sectors
            )
        } finally {
            try { mfc.close() } catch (_: IOException) {}
        }
    }

    private fun tryAuth(mfc: MifareClassic, sector: Int, key: ByteArray, isKeyA: Boolean): Boolean {
        return try {
            if (isKeyA) mfc.authenticateSectorWithKeyA(sector, key)
            else mfc.authenticateSectorWithKeyB(sector, key)
        } catch (e: IOException) {
            false
        }
    }
}
